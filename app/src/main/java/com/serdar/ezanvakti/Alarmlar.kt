package com.serdar.ezanvakti

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

object Alarmlar {
    const val KANAL = "vakit_bildirim"
    private const val REQ_VAKIT = 100
    private const val REQ_HATIRLAT = 101
    private const val REQ_GECE = 102
    private const val REQ_DUYURU = 104
    private const val REQ_KERAHAT = 105
    private const val REQ_OKUMA = 106
    private const val REQ_SAHUR = 107
    private const val REQ_IFTAR = 108
    private const val REQ_TERAVIH = 109

    fun saat(ms: Long): String = SimpleDateFormat("HH:mm", Locale("tr")).format(ms)

    private fun sesSp(ctx: Context) = ctx.getSharedPreferences("bildirim_ses", Context.MODE_PRIVATE)

    /** Vakit bildirim kanalının kimliği. Android'de kanal sesi sonradan değişmediği için
     *  ses her seçildiğinde yeni sürümlü bir kanal açılır. */
    fun kanal(ctx: Context): String {
        val s = sesSp(ctx).getInt("surum", 0)
        return if (s == 0) KANAL else "${KANAL}_$s"
    }

    /** Seçili bildirim sesi: null = telefonun varsayılanı, "" = sessiz (yalnız titreşim) */
    fun bildirimSesi(ctx: Context): String? = sesSp(ctx).getString("ses", null)

    fun bildirimSesiAd(ctx: Context): String {
        val s = bildirimSesi(ctx) ?: return "Varsayılan"
        if (s.isEmpty()) return "Sessiz (titreşim)"
        return runCatching { android.media.RingtoneManager.getRingtone(ctx, android.net.Uri.parse(s))?.getTitle(ctx) }.getOrNull() ?: "Seçili ses"
    }

    fun bildirimSesiAyarla(ctx: Context, ses: String?) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val eski = kanal(ctx)
        val sp = sesSp(ctx)
        val e = sp.edit().putInt("surum", sp.getInt("surum", 0) + 1)
        if (ses == null) e.remove("ses") else e.putString("ses", ses)
        e.commit()
        runCatching { nm.deleteNotificationChannel(eski) }
        kanalOlustur(ctx)
    }

    fun kanalOlustur(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val id = kanal(ctx)
        if (nm.getNotificationChannel(id) == null) {
            val k = NotificationChannel(id, "Vakit bildirimleri", NotificationManager.IMPORTANCE_HIGH)
            k.description = "Namaz vakitleri ve hatırlatmalar"
            k.enableVibration(true)
            k.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            val ses = bildirimSesi(ctx)
            if (ses != null) {
                val aa = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                k.setSound(if (ses.isEmpty()) null else android.net.Uri.parse(ses), aa)
            }
            nm.createNotificationChannel(k)
        }
    }

    fun tamZamanliIzinVar(ctx: Context): Boolean {
        val am = ctx.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun kur(ctx: Context, req: Int, zaman: Long, intent: Intent, kesin: Boolean = true, alarmSaati: Boolean = false) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, req, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
        try {
            if (alarmSaati && tamZamanliIzinVar(ctx)) {
                // Alarm saati türü: pil tasarrufu ve üretici kısıtlamalarından en az etkilenen alarm
                val ac = PendingIntent.getActivity(ctx, 900, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                am.setAlarmClock(AlarmManager.AlarmClockInfo(zaman, ac), pi)
            } else if (kesin && tamZamanliIzinVar(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        }
    }

    /** 15 dakikada bir widget'ı yenileyen ve alarmları tazeleyen yedek iş (alarm kaçarsa bile widget güncel kalsın). */
    fun yedekIsPlanla(ctx: Context) {
        runCatching {
            val js = ctx.getSystemService(android.app.job.JobScheduler::class.java)
            if (js.getPendingJob(WidgetIsi.ID) != null) return
            js.schedule(android.app.job.JobInfo.Builder(WidgetIsi.ID, android.content.ComponentName(ctx, WidgetIsi::class.java))
                .setPeriodic(15 * 60_000L).setPersisted(true).build())
        }
    }

    private fun durumSp(ctx: Context) = ctx.getSharedPreferences("alarm_durum", Context.MODE_PRIVATE)

    /** En son işlenen (bildirimi/ezanı verilmiş) vaktin zamanı. İlk çalıştırmada şimdiki zaman kabul edilir. */
    fun sonVakit(ctx: Context): Long {
        val sp = durumSp(ctx)
        if (!sp.contains("sonVakit")) sp.edit().putLong("sonVakit", System.currentTimeMillis()).apply()
        return sp.getLong("sonVakit", System.currentTimeMillis())
    }

    /** Saat elle ileri alınıp sonra geri getirilirse "son işlenen vakit" gelecekte kalır ve o zamana kadar
     *  hiçbir vakitte ezan okunmaz. Vakit yalnız zamanında (en fazla 2 dk erken) işlendiği için kayıt
     *  şimdiden 10 dk'dan fazla ilerideyse saat geri alınmış demektir: kayıt şimdiye çekilir. */
    fun saatGeriKontrol(ctx: Context) {
        val simdi = System.currentTimeMillis()
        if (sonVakit(ctx) > simdi + 10 * 60_000L) durumSp(ctx).edit().putLong("sonVakit", simdi).commit()
    }

    /** Vakit işlenmeye uygunsa (daha önce işlenmemişse) işaretler ve true döner: çift ezanı önler. */
    fun vakitIsle(ctx: Context, t: Long): Boolean {
        if (t <= sonVakit(ctx)) return false
        durumSp(ctx).edit().putLong("sonVakit", t).commit()
        return true
    }

    /** Bir sonraki vakit, hatırlatma ve gece yarısı yenilemesi için alarm kurar. */
    fun planla(ctx: Context) {
        yedekIsPlanla(ctx)
        saatGeriKontrol(ctx)
        runCatching { KadinHatirlatici.planla(ctx) }
        runCatching { HatimHatirlatici.planla(ctx) }
        val p = Ayarlar(ctx)
        val simdi = System.currentTimeMillis()
        val bugun = LocalDate.now()
        val gunler = (0..2).map { bugun.plusDays(it.toLong()) }
        val vakitler = gunler.map { Vakit.bugunIcin(ctx, it) }

        // 1) Sonraki vakit (bildirim + widget yenileme)
        // Girmiş ama alarmı henüz işlenmemiş bir vakit varsa (son 10 dk) üzerine yazılmaz: önce o işlensin
        val sonIslenen = sonVakit(ctx)
        val bekleyen = vakitler.flatMapIndexed { gi, v -> (0 until 6).map { Triple(gi, it, v[it]) } }
            .filter { (_, _, t) -> t in (simdi - 10 * 60_000L)..(simdi + 1000) && t > sonIslenen }
            .maxByOrNull { it.third }
        if (bekleyen != null) {
            val (gi, i, t) = bekleyen
            val ni = Intent(ctx, VakitAlarmReceiver::class.java).apply {
                action = "VAKIT"; putExtra("i", i); putExtra("t", t)
                putExtra("cuma", gunler[gi].dayOfWeek == DayOfWeek.FRIDAY)
            }
            kur(ctx, REQ_VAKIT, simdi + 2000, ni, alarmSaati = true)
        } else loop@ for ((gi, v) in vakitler.withIndex()) {
            for (i in 0 until 6) if (v[i] > simdi + 1000) {
                val ni = Intent(ctx, VakitAlarmReceiver::class.java).apply {
                    action = "VAKIT"; putExtra("i", i); putExtra("t", v[i])
                    putExtra("cuma", gunler[gi].dayOfWeek == DayOfWeek.FRIDAY)
                }
                kur(ctx, REQ_VAKIT, v[i], ni, alarmSaati = true)
                break@loop
            }
        }

        // 2) En yakın hatırlatma
        var enYakin: Long = Long.MAX_VALUE
        var metin = ""
        var hv = -1; var hdk = 0   // hatırlatmanın vakti ve süresi (sesli uyarı için)
        for ((gi, v) in vakitler.withIndex()) {
            for (i in 0 until 6) {
                val dk = p.onceDk(i)
                if (dk > 0) {
                    val t = v[i] - dk * 60_000L
                    if (t > simdi + 1000 && t < enYakin) {
                        enYakin = t; metin = "${VakitHesap.ADLAR[i]} · $dk dk kaldı · ${saat(v[i])}"; hv = i; hdk = dk
                    }
                }
            }
            if (p.cumaHatirlat && gunler[gi].dayOfWeek == DayOfWeek.FRIDAY) {
                val t = v[2] - 45 * 60_000L
                if (t > simdi + 1000 && t < enYakin) {
                    enYakin = t; metin = "Cuma namazına 45 dakika kaldı (${saat(v[2])}). Hayırlı Cumalar."; hv = -1; hdk = 0
                }
            }
        }
        if (enYakin != Long.MAX_VALUE) {
            val ni = Intent(ctx, VakitAlarmReceiver::class.java).apply {
                action = "HATIRLAT"; putExtra("metin", metin); putExtra("t", enYakin)
                putExtra("vakit", hv); putExtra("dk", hdk)
            }
            kur(ctx, REQ_HATIRLAT, enYakin, ni)
        }

        // 2b) Kerahat vakti bildirimi (güneş doğarken ve batmadan önce)
        if (p.kerahatBildirim) {
            var kt = Long.MAX_VALUE; var km = ""
            val u = p.kerahatUyariDk
            for (v in vakitler) {
                // Kerahat: güneş doğunca ve akşamdan 45 dk önce başlar; uyarı u dk önce gelir
                val adaylar = listOf(
                    (v[1] - u * 60_000L) to "Güneş doğmak üzere. ${u} dakika sonra ${p.kerahatDk} dakikalık kerahat vakti başlayacak: bu sürede namaz kılınmaz.",
                    (v[4] - (p.kerahatDk + u) * 60_000L) to "${u} dakika sonra kerahat vakti başlayacak. İkindi namazını kılmadıysanız geciktirmeyin.")
                for ((t, m) in adaylar) if (t > simdi + 1000 && t < kt) { kt = t; km = m }
            }
            if (kt != Long.MAX_VALUE) kur(ctx, REQ_KERAHAT, kt, Intent(ctx, VakitAlarmReceiver::class.java).apply {
                action = "KERAHAT"; putExtra("metin", km); putExtra("t", kt)
            })
        }

        // 3) Dini gün duyurusu (o gün saat 10:00)
        if (p.duyuru) {
            val zone = ZoneId.systemDefault()
            val dg = Takvim.diniGunler(bugun, p.hicriFark)
                .firstOrNull { it.tarih.atTime(10, 0).atZone(zone).toInstant().toEpochMilli() > simdi }
            if (dg != null) {
                val t = dg.tarih.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
                val metin = if (dg.gece) "Bu gece ${dg.ad}. Hayırlı kandiller." else "Bugün ${dg.ad}. Hayırlı olsun."
                kur(ctx, REQ_DUYURU, t, Intent(ctx, VakitAlarmReceiver::class.java).apply {
                    action = "DUYURU"; putExtra("metin", metin); putExtra("baslik", dg.ad)
                }, false)
            }
        }

        // 3b) Okuma planı hatırlatması: yatsıdan 1 saat sonra (bugün okunmadıysa bildirir)
        if (OkumaPlani.aktif(ctx) && OkumaPlani.bildirim(ctx)) {
            val t = vakitler.map { it[5] + 60 * 60_000L }.firstOrNull { it > simdi + 1000 }
            if (t != null) kur(ctx, REQ_OKUMA, t, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "OKUMA" }, false)
        }

        // 3c) Ramazan: sahur, iftar ve teravih hatırlatmaları (yalnız Ramazan günlerinde)
        for ((req, ac) in listOf(REQ_SAHUR to "SAHUR", REQ_IFTAR to "IFTAR", REQ_TERAVIH to "TERAVIH"))
            ctx.getSystemService(AlarmManager::class.java).cancel(PendingIntent.getBroadcast(ctx, req, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = ac },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        if (Oruc.hatirlatmaAcik(ctx)) {
            fun ilk(sec: (Int) -> Long?): Long? = gunler.indices.mapNotNull { gi -> if (Oruc.ramazanMi(ctx, gunler[gi])) sec(gi) else null }.firstOrNull { it > simdi + 1000 }
            val sd = Oruc.sahurDk(ctx); val idk = Oruc.iftarDk(ctx)
            if (sd > 0) ilk { vakitler[it][0] - sd * 60_000L }?.let { t ->
                kur(ctx, REQ_SAHUR, t, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "SAHUR"; putExtra("t", t); putExtra("dk", sd) }, true) }
            if (idk > 0) ilk { vakitler[it][4] - idk * 60_000L }?.let { t ->
                kur(ctx, REQ_IFTAR, t, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "IFTAR"; putExtra("t", t); putExtra("dk", idk) }, false) }
            if (Oruc.teravihHatirlat(ctx)) ilk { vakitler[it][5] + 10 * 60_000L }?.let { t ->
                kur(ctx, REQ_TERAVIH, t, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "TERAVIH"; putExtra("t", t) }, false) }
        }

        // 4) Cuma / vakit sessizliği
        Sessiz.planla(ctx)

        // 5) Gece yarısı widget yenilemesi
        val geceYarisi = bugun.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000
        kur(ctx, REQ_GECE, geceYarisi, Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "GECE" })
    }

    /** Okunmayan bildirim ne kadar sonra kendiliğinden kalkar (null: kalmaya devam eder). */
    private fun zamanAsimi(id: Int): Long? {
        val gunSonu = java.time.LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - System.currentTimeMillis()
        return when (id) {
            in 10..15, 51 -> 60 * 60_000L     // vakit girdi: okunmazsa 1 saat sonra kalkar
            20 -> 30 * 60_000L                // hatırlatma: vakit girince anlamı kalmaz
            43, 44 -> 60 * 60_000L            // sahur, iftar
            45 -> 3 * 3600_000L               // teravih
            21 -> 50 * 60_000L                // kerahat
            30, 42 -> gunSonu.coerceAtLeast(60 * 60_000L) // dini gün, okuma planı: gün bitince
            99 -> 10 * 60_000L                // deneme bildirimi
            40, 41, 60 -> null                // sessiz mod, indirme: kalır
            else -> BildirimTemizlik.SURE     // diğerleri (güncelleme, kadın hatırlatıcıları): okunmazsa 3 saat sonra
        }
    }

    fun bildir(ctx: Context, id: Int, baslik: String, metin: String, sessiz: Boolean = false, uzun: String? = null, acilis: String? = null) {
        kanalOlustur(ctx); DurumBildirimi.kanal(ctx)
        val n = bildirimKur(ctx, id, baslik, metin, if (sessiz) DurumBildirimi.KANAL else kanal(ctx), uzun, acilis)
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (_: SecurityException) { }
    }

    /** Bildirimi hazırlar (göstermez) */
    fun bildirimKur(ctx: Context, id: Int, baslik: String, metin: String, kanalId: String, uzun: String? = null, acilis: String? = null): Notification {
        val ac = PendingIntent.getActivity(ctx, if (acilis != null) id else 0, Intent(ctx, MainActivity::class.java).apply { if (acilis != null) putExtra("ac", acilis) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(ctx, kanalId)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setStyle(Notification.BigTextStyle().bigText(uzun ?: metin))
            .setColor(0xFF0B4A3C.toInt())
            .setAutoCancel(true)
            .setContentIntent(ac)
            .setCategory(Notification.CATEGORY_REMINDER)
            .apply { zamanAsimi(id)?.let { setTimeoutAfter(it) } }
            .build()
    }
}

class VakitAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            "DAKIKA" -> { WidgetGuncelle.hepsi(ctx); return }
            "SESSIZ_BASLA" -> {
                val b = intent.getLongExtra("b", 0); val s = intent.getLongExtra("s", 0)
                if (System.currentTimeMillis() < s) Sessiz.uygula(ctx, Sessiz.Pencere(b, s, intent.getStringExtra("n") ?: "Namaz"))
                Sessiz.planla(ctx); return
            }
            "SESSIZ_BITIR" -> { Sessiz.geriAl(ctx); Sessiz.planla(ctx); return }
        }
        // Ağır iş (vakit tablosu, planlama) ana iş parçacığını bekletmesin: alıcı açık tutulup arka planda yapılır
        val bekle = goAsync()
        Thread {
            try {
                val p = Ayarlar(ctx)
                // Önce bu alarmın işi (planla aynı PendingIntent'in içeriğini bir sonraki hatırlatmayla değiştirir)
                runCatching { islem(ctx, intent, p) }
                runCatching { Alarmlar.planla(ctx) }
                runCatching { WidgetGuncelle.hepsi(ctx) }
            } finally { bekle.finish() }
        }.start()
    }

    /** Alarm kendi zamanında mı tetiklendi? Bazı telefonlarda geciken alarm, sonradan güncellenmiş
     *  (bir sonraki hatırlatmanın) içeriğiyle gelebiliyor: ör. perşembe akşamı "Cuma'ya 45 dk kaldı".
     *  Hedef zamandan en fazla 2 dk önce, en fazla [gec] sonra ise geçerli sayılır. */
    private fun zamanindaMi(intent: Intent, gec: Long): Boolean {
        val t = intent.getLongExtra("t", 0L)
        if (t <= 0L) return false
        val fark = System.currentTimeMillis() - t
        return fark > -2 * 60_000L && fark < gec
    }

    private fun islem(ctx: Context, intent: Intent, p: Ayarlar) {
        when (intent.action) {
            "VAKIT" -> {
                val i = intent.getIntExtra("i", 0)
                val t = intent.getLongExtra("t", 0)
                // Geç tetiklenmişse (10 dk'dan fazla) bildirim gösterme
                if (!zamanindaMi(intent, 10 * 60_000L)) return
                // Aynı vakit ikinci kez gelirse (saat geri alındı, saat dilimi değişti) tekrar okunmaz
                if (!Alarmlar.vakitIsle(ctx, t)) return
                if (p.ozelGun) return   // özel gün modu: bildirim ve ezan yok
                if (p.bildirim(i)) {
                    val cuma = intent.getBooleanExtra("cuma", false) && i == 2
                    val baslik = when {
                        cuma -> "Cuma vakti"
                        i == 1 -> "Güneş doğdu"
                        else -> "${VakitHesap.ADLAR[i]} vakti girdi"
                    }
                    val metin = when (i) {
                        0 -> "İmsak vakti: ${Alarmlar.saat(t)} • ${p.konumAdi}. Sabah namazı vakti başladı."
                        1 -> "Güneş: ${Alarmlar.saat(t)} • ${p.konumAdi}. Sabah namazının vakti çıktı."
                        else -> "${VakitHesap.ADLAR[i]}: ${Alarmlar.saat(t)} • ${p.konumAdi}"
                    }
                    val sehir = p.konumAdi.replace(" (Konumum)", "").substringBefore(",").trim()
                    val bas = if (p.sozVar(i)) "${if (cuma) "Cuma" else VakitHesap.ADLAR[i]} · ${Alarmlar.saat(t)} · $sehir" else baslik
                    val soz = if (p.sozVar(i)) Hadisler.kisaSoz(i * 2) else null
                    val kisa = soz ?: metin
                    val ek = StringBuilder(kisa)
                    if (soz != null && i <= 1) ek.append("\n\n").append(if (i == 0) "Sabah namazı vakti başladı." else "Sabah namazının vakti çıktı.")
                    if (p.ezanDuasi && i != 1) ek.append("\n\nEzan Duası: ").append(Dualar.EZAN_DUASI.okunus)
                    // Ezan okunacaksa bildirim sessiz gelsin (iki ses üst üste binmesin)
                    Alarmlar.bildir(ctx, 10 + i, bas, kisa, sessiz = EzanServisi.okunacak(ctx, i), uzun = ek.toString())
                }
                EzanServisi.vakitGirdi(ctx, i)
            }
            "HATIRLAT" -> {
                if (!zamanindaMi(intent, 15 * 60_000L) || p.ozelGun) return
                val m = intent.getStringExtra("metin") ?: ""
                val alt = if (p.sozSiklik == 3) Hadisler.kisaSoz(java.time.LocalTime.now().hour + 1) else "Namaza hazırlanma vakti"
                // Sesli uyarı açıksa kalan süre söylenir; söylenemeyecekse (sessiz mod, görüşme...) normal bildirim gelir
                if (!SesliUyari.hatirlat(ctx, intent.getIntExtra("vakit", -1), intent.getIntExtra("dk", 0), intent.getLongExtra("t", 0L), m, alt))
                    Alarmlar.bildir(ctx, 20, m, alt)
            }
            "KERAHAT" -> if (p.kerahatBildirim && zamanindaMi(intent, 15 * 60_000L)) Alarmlar.bildir(ctx, 21, "Kerahat vakti", intent.getStringExtra("metin") ?: "")
            "OKUMA" -> if (OkumaPlani.aktif(ctx) && OkumaPlani.bildirim(ctx) && !OkumaPlani.bugunTamam(ctx)) {
                val k = OkumaPlani.kalan(ctx)
                val m = if (OkumaPlani.bugun(ctx) == 0) "Bugün ${(OkumaPlani.basSayfa(ctx) - 1).coerceAtLeast(1)}. sayfadan ${(OkumaPlani.bitisSayfa(ctx) - 1).coerceAtLeast(1)}. sayfaya okuyacaktın. Birkaç dakikan var mı?"
                        else "Bugünkü okumandan $k sayfa kaldı. Hedefi tamamla, serin bozulmasın."
                Alarmlar.bildir(ctx, 42, "Bugünkü Kur'an okuman bekliyor 📖", m, uzun = m + "\n\nTamamlayınca +25 puan · Hayır Kapısı", acilis = "okuma")
            }
            "SAHUR" -> if (zamanindaMi(intent, 20 * 60_000L)) {
                val dk = intent.getIntExtra("dk", 45)
                Alarmlar.bildir(ctx, 43, "Sahur vakti 🌙", "İmsaka $dk dakika kaldı. Sahurunuz bereketli olsun.", acilis = "ramazan")
            }
            "IFTAR" -> if (zamanindaMi(intent, 15 * 60_000L)) {
                val dk = intent.getIntExtra("dk", 15)
                Alarmlar.bildir(ctx, 44, "İftara $dk dakika kaldı", "Allah'ım! Senin rızan için oruç tuttum… İftar duası uygulamada.", acilis = "ramazan")
            }
            "TERAVIH" -> if (zamanindaMi(intent, 30 * 60_000L) && !Oruc.teravih(ctx, java.time.LocalDate.now()))
                Alarmlar.bildir(ctx, 45, "Teravih vakti", "Yatsı ile birlikte teravih namazını kılmayı unutma.", acilis = "ramazan")
            "DUYURU" -> if (p.duyuru) Alarmlar.bildir(ctx, 30, intent.getStringExtra("baslik") ?: "Dini gün", intent.getStringExtra("metin") ?: "")
        }
    }
}

/** Yedek periyodik iş: widget ve alarmlar (JobScheduler). */
class WidgetIsi : android.app.job.JobService() {
    companion object { const val ID = 4711 }
    override fun onStartJob(params: android.app.job.JobParameters?): Boolean {
        runCatching { WidgetGuncelle.hepsi(this) }
        runCatching { Alarmlar.planla(this) }
        // Yeni sürüm kontrolü (6 saatte bir; ağ isteği ana iş parçacığında yapılmaz)
        val uc = applicationContext
        Thread { runCatching { Guncelleme.kontrol(uc) } }.start()
        return false
    }
    override fun onStopJob(params: android.app.job.JobParameters?) = false
}

class SystemEventReceiver : BroadcastReceiver() {
    private val gecerli = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
        Intent.ACTION_DATE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED, "android.intent.action.QUICKBOOT_POWERON",
        "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED", Intent.ACTION_LOCKED_BOOT_COMPLETED)
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action !in gecerli) return
        val bekle = goAsync()
        Thread {
            try {
                runCatching { Alarmlar.planla(ctx) }
                runCatching { WidgetGuncelle.hepsi(ctx) }
            } finally { bekle.finish() }
        }.start()
    }
}
