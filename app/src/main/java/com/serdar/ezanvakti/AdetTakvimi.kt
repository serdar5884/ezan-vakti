package com.serdar.ezanvakti

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Kadınlara özel takvim: hayız (adet) ve temizlik takibi, Hanefî olculeriyle.
 * Hayız en az 3, en çok 10 gün; iki hayız arasında en az 15 gün temizlik.
 * Veriler yalnız bu cihazda tutulur (SharedPreferences), hiçbir sunucuya gönderilmez.
 */
object AdetTakvimi {
    const val HAYIZ_MIN = 3
    const val HAYIZ_MAX = 10
    const val TEMIZ_MIN = 15
    const val TEMIZ_VARSAYILAN = 20
    const val NIFAS_MAX = 40
    private const val K_NIFAS = "nifasBas"
    private const val K_SAYILAN = "ramSayilan"

    private fun sp(c: Context) = c.getSharedPreferences("adet_takvimi", Context.MODE_PRIVATE)

    class Ayar(val hayizGun: Int, val temizGun: Int, val gecmis: List<LocalDate>, val kuruldu: Boolean) {
        val sonBaslangic: LocalDate? get() = gecmis.lastOrNull()
    }

    /** Durum: evre "Hayız" / "Temiz", bugünkü gün, kalan gün ve tahmini sonraki başlangıç. */
    class Durum(val evre: String, val gun: Int, val kalan: Int, val sonraki: LocalDate) {
        /** Bildirim günü: tahmini başlangıçtan 2 gün önce. */
        fun takdir(): LocalDate? = if (evre == "Hayız") null else sonraki.minusDays(2)
    }

    fun ayar(c: Context): Ayar {
        val p = sp(c)
        val gecmis = (p.getString("gecmis", "") ?: "").split(',').filter { it.isNotBlank() }
            .map { LocalDate.ofEpochDay(it.toLong()) }.sorted()
        return Ayar(p.getInt("hayiz", 7), p.getInt("temiz", TEMIZ_VARSAYILAN), gecmis, p.getBoolean("kuruldu", false))
    }

    /** Ölçüleri kaydeder; başlangıç verilirse geçmişe ekler. */
    fun kaydet(c: Context, hayiz: Int, temiz: Int, baslangic: LocalDate?) {
        val mevcut = ayar(c)
        val gecmis = (mevcut.gecmis + listOfNotNull(baslangic)).toSortedSet()
        sp(c).edit()
            .putInt("hayiz", hayiz.coerceIn(HAYIZ_MIN, HAYIZ_MAX))
            .putInt("temiz", temiz.coerceAtLeast(TEMIZ_MIN))
            .putBoolean("kuruldu", true)
            .putString("gecmis", gecmis.joinToString(",") { it.toEpochDay().toString() })
            .apply()
        runCatching { KadinHatirlatici.planla(c) }
    }

    /** Yeni adet başladı: bugünü başlangıç olarak kaydeder. */
    fun yeniAdet(c: Context, bugun: LocalDate = LocalDate.now()) {
        val a = ayar(c)
        kaydet(c, a.hayizGun, a.temizGun, bugun)
    }

    /** İki başlangıç arasındaki ortalama döngü; geçmiş yoksa olculerden hesaplanır. */
    fun dongu(a: Ayar): Int {
        val olcu = a.hayizGun + a.temizGun
        val farklar = a.gecmis.zipWithNext { x, y -> ChronoUnit.DAYS.between(x, y).toInt() }
            .filter { it in 21..60 }
        return if (farklar.isEmpty()) olcu else farklar.average().toInt().coerceAtLeast(HAYIZ_MIN + TEMIZ_MIN)
    }

    fun durum(c: Context, bugun: LocalDate = LocalDate.now()): Durum? {
        val a = ayar(c)
        val s = a.sonBaslangic ?: return null
        val gecen = ChronoUnit.DAYS.between(s, bugun).toInt().coerceAtLeast(0)
        val d = dongu(a)
        return when {
            gecen < a.hayizGun -> Durum("Hayız", gecen + 1, a.hayizGun - gecen, s.plusDays(d.toLong()))
            gecen < d -> Durum("Temiz", gecen - a.hayizGun + 1, d - gecen, s.plusDays(d.toLong()))
            else -> {
                val tur = gecen / d + 1
                val sonraki = s.plusDays((d * tur).toLong())
                Durum("Tahmin", 0, ChronoUnit.DAYS.between(bugun, sonraki).toInt(), sonraki)
            }
        }
    }

    /** Nifas (doğum sonrası) başlangıcı; başlarken özel gün modu açılır. */
    fun nifasBas(c: Context): LocalDate? = sp(c).getLong(K_NIFAS, 0L).takeIf { it > 0 }?.let { LocalDate.ofEpochDay(it) }

    fun nifasBaslat(c: Context, bugun: LocalDate = LocalDate.now()) {
        sp(c).edit().putLong(K_NIFAS, bugun.toEpochDay()).apply()
        Ayarlar(c).ozelGun = true
        runCatching { KadinHatirlatici.planla(c) }
    }

    /** Nifas bitti: özel gün modu kapanır ve gusül hatırlatması hemen gösterilir. */
    fun nifasBitir(c: Context) {
        sp(c).edit().remove(K_NIFAS).apply()
        Ayarlar(c).ozelGun = false
        runCatching { Alarmlar.bildir(c, KadinHatirlatici.ID_GUSUL_HEMEN, "Gusül zamanı", "Nifas süreniz sona erdi; gusül alıp namaza dönebilirsiniz.") }
        runCatching { KadinHatirlatici.planla(c) }
    }

    /**
     * Son hayız ve nifas döneminde Ramazan'a denk gelen, henüz sayılmamış günleri kaza borcuna ekler.
     * Her gün bir kez sayılır. Dönen değer eklenen gün sayısıdır.
     */
    fun ramazanKazaEkle(c: Context, bugun: LocalDate = LocalDate.now()): Int {
        val p = sp(c)
        val sayilan = (p.getStringSet(K_SAYILAN, emptySet()) ?: emptySet()).toMutableSet()
        val a = ayar(c)
        val donemler = mutableListOf<Pair<LocalDate, Int>>()
        a.sonBaslangic?.let { donemler += it to a.hayizGun }
        nifasBas(c)?.let { donemler += it to NIFAS_MAX }
        var ek = 0
        for ((bas, uzun) in donemler) for (i in 0 until uzun) {
            val t = bas.plusDays(i.toLong())
            if (t.isAfter(bugun)) break
            val anahtar = t.toEpochDay().toString()
            if (anahtar !in sayilan && Oruc.ramazanMi(c, t)) { sayilan += anahtar; ek++ }
        }
        if (ek > 0) Oruc.kazaBorcuAyarla(c, Oruc.kazaBorcu(c) + ek)
        p.edit().putStringSet(K_SAYILAN, sayilan).apply()
        return ek
    }
}

/**
 * Kadınlara özel bildirimler: âdet başlamadan 2 gün önce ve hayız bitince gusül hatırlatması.
 * Yalnız kadın cinsiyeti, kurulmuş takvim ve özel gün modu kapalıyken planlanır.
 */
object KadinHatirlatici {
    const val ID_YAKLASAN = 320
    const val ID_GUSUL = 321
    const val ID_GUSUL_HEMEN = 322
    private const val REQ_YAKLASAN = 330
    private const val REQ_GUSUL = 331
    private const val ACTION = "KADIN_HATIRLAT"
    private val SAAT = LocalTime.of(9, 0)

    fun planla(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val p = Ayarlar(ctx)
        val a = AdetTakvimi.ayar(ctx)
        val acik = p.cinsiyet == 2 && a.kuruldu && !p.ozelGun
        val simdi = LocalDateTime.now()
        val d = AdetTakvimi.durum(ctx)
        val yaklasan = d?.takdir()?.let { LocalDateTime.of(it, SAAT) }?.takeIf { acik && it.isAfter(simdi) }
        val gusul = a.sonBaslangic?.let { LocalDateTime.of(it.plusDays(a.hayizGun.toLong()), SAAT) }?.takeIf { acik && it.isAfter(simdi) }
        kur(ctx, am, REQ_YAKLASAN, yaklasan, "yaklasan")
        kur(ctx, am, REQ_GUSUL, gusul, "gusul")
    }

    private fun kur(ctx: Context, am: AlarmManager, req: Int, zaman: LocalDateTime?, tip: String) {
        val pi = PendingIntent.getBroadcast(ctx, req,
            Intent(ctx, KadinAlarmReceiver::class.java).apply { action = ACTION; putExtra("tip", tip) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (zaman == null) { am.cancel(pi); return }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }
}

class KadinAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (Ayarlar(ctx).ozelGun) return
        when (intent.getStringExtra("tip")) {
            "yaklasan" -> Alarmlar.bildir(ctx, KadinHatirlatici.ID_YAKLASAN, "Âdet yaklaşıyor", "Tahmini âdet başlangıcınıza 2 gün kaldı.")
            "gusul" -> Alarmlar.bildir(ctx, KadinHatirlatici.ID_GUSUL, "Gusül zamanı", "Hayız süreniz tamamlandı; gusül alıp namaza dönebilirsiniz.")
        }
    }
}
