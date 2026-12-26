package com.serdar.ezanvakti

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class MainActivity : Activity(), SensorEventListener {

    enum class Sayfa { VAKIT, IMSAKIYE, ZIKIR, DUALAR, AYAR, BILDIRIM, DINI, KIBLE, IZIN, KURAN, SURE, TAKIP, EZAN, TEBRIK, ESMA, EZBER, EZBER_CALIS, ZEKAT, ORTAK, TAKVIM, HUTBE, HUTBE_OKU, HATIM_LISTE, HADISLER, MEKANLAR, DUYURULAR, MAHREC, OGREN, DERS, NAMAZ, KADIN_TAKVIM, KELIME, FIHRIST, ANA_DUZEN, KUTUPHANE, ESER, DUA_EZBER, CAMILER, WIDGET_EKLE, HATIM_ISTAT, HARF }

    private lateinit var ayar: Ayarlar
    private lateinit var tema: Tema
    private lateinit var kok: FrameLayout
    private lateinit var arka: ArkaPlanView
    private lateinit var icerik: FrameLayout
    private lateinit var altMenu: LinearLayout
    private var sistemUst = 0
    private var sistemAlt = 0

    /**
     * Android 15+ (hedef API 35+) tam ekran pencereler ve örtüler sistem çubuklarının altına uzanır;
     * alt gezinme tuşları olan telefonlarda alttaki düğmeler tuşların altında kalır. Bu, görünümün
     * kendi dolgusuna sistem çubuğu boşluğunu ekler (arka plan yine tüm ekranı kaplar).
     */
    private fun sistemBoslugu(v: View, ust: Boolean = true) {
        if (Build.VERSION.SDK_INT < 35) return
        val l = v.paddingLeft; val t = v.paddingTop; val r = v.paddingRight; val b = v.paddingBottom
        v.setOnApplyWindowInsetsListener { w, ins ->
            val s = ins.getInsets(android.view.WindowInsets.Type.systemBars())
            w.setPadding(l + s.left, t + (if (ust) s.top else 0), r + s.right, b + s.bottom)
            ins
        }
        if (v.isAttachedToWindow) v.requestApplyInsets()
        else v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) { x.removeOnAttachStateChangeListener(this); x.requestApplyInsets() }
            override fun onViewDetachedFromWindow(x: View) {}
        })
    }
    private fun boslukUygula() {
        val menuVar = altMenu.visibility == View.VISIBLE
        icerik.setPadding(0, sistemUst, 0, if (menuVar) 0 else sistemAlt)
        altMenu.setPadding(dp(6), dp(8), dp(6), dp(8) + sistemAlt)
        karsilamaOrtu?.getChildAt(1)?.let { it.setPadding(it.paddingLeft, dp(40) + sistemUst, it.paddingRight, dp(24) + sistemAlt) }
    }
    private var sayfa = Sayfa.VAKIT
    private var geriSayfa = Sayfa.VAKIT
    private var seciliGun: LocalDate = LocalDate.now()
    private var imsakiyeAy: YearMonth = YearMonth.now()

    // Ana sayfa canlı alanları
    private var sayacEtiket: TextView? = null
    private var sayacYazi: TextView? = null
    /** Sayaç yazısının normal rengi (fotoğraflı üst bölümde beyaz) */
    private var sayacRenk = Color.BLACK
    private var sayacAlt: TextView? = null
    private var halka: HalkaView? = null
    /** Üst bölümdeki cami fotoğraflı görünümler */
    private var fotoGorunumler: List<FotoVakitView> = emptyList()
    private var cizilenVakit = -2
    private var cizilenGun: LocalDate? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tik = object : Runnable {
        override fun run() { sayacGuncelle(); handler.postDelayed(this, 1000) }
    }

    // Kıble
    private var sensorYoneticisi: SensorManager? = null
    private var pusula: PusulaView? = null
    private var kibleDurum: TextView? = null
    private var yumusakAci = 0f

    // Tema renkleri
    private val YAZI get() = tema.yazi
    private val YAZI2 get() = tema.yazi2
    private val VURGU get() = tema.vurgu
    private val VURGU_YAZI get() = tema.vurguYazi
    private val KART get() = tema.kart
    private val CIZGI get() = tema.kartCizgi
    private val UYARI get() = if (tema.koyu) Color.parseColor("#FFE08A") else Color.parseColor("#9A6A00")
    private val HATA get() = if (tema.koyu) Color.parseColor("#FFB4A2") else Color.parseColor("#B3261E")

    // ------------------------------------------------------------------ yaşam döngüsü

    override fun attachBaseContext(base: android.content.Context) {
        val o = runCatching { Ayarlar(base).yaziOlcek }.getOrDefault(1.12f)
        if (o == 1f) { super.attachBaseContext(base); return }
        val c = android.content.res.Configuration(base.resources.configuration)
        c.fontScale = c.fontScale * o
        super.attachBaseContext(base.createConfigurationContext(c))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ayar = Ayarlar(this)
        // Büyük metin dosyaları arka planda önceden hazırlansın (sayfalar açılırken takılmasın)
        val uc = applicationContext
        Thread {
            VakitTablo.onYukle(uc)
            runCatching { Kuran.diyanetVar(uc, 1, 1) }
            runCatching { Guncelleme.kontrol(uc) }
        }.apply { priority = Thread.MIN_PRIORITY }.start()
        OrtakHatim.baslat(this)
        tema = Temalar.secili(this)
        Alarmlar.kanalOlustur(this)
        DurumBildirimi.kanal(this)

        kok = FrameLayout(this)
        arka = ArkaPlanView(this, tema)
        kok.addView(arka, FrameLayout.LayoutParams(-1, -1))
        val dikey = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        icerik = FrameLayout(this)
        dikey.addView(icerik, LinearLayout.LayoutParams(-1, 0, 1f))
        altMenu = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        dikey.addView(altMenu, LinearLayout.LayoutParams(-1, -2))
        kok.addView(dikey, FrameLayout.LayoutParams(-1, -1))
        setContentView(kok)
        // Android 15+ (hedef API 35+): uygulama sistem çubuklarının altına uzanır; içerik çubukların altında kalmasın
        if (Build.VERSION.SDK_INT >= 35) kok.setOnApplyWindowInsetsListener { _, ins ->
            val b = ins.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            sistemUst = b.top; sistemAlt = b.bottom
            boslukUygula()
            ins
        }
        temaUygula()

        // Açılış ekranı yalnızca simgeden açılınca gösterilir (widget/bildirimden değil). Telefon uygulamayı
        // arka planda kapattıysa kayıtlı durumla açılır; o da yeni açılıştır. recreate() (dil, yazı boyu) değildir.
        val karsila = karsilamaIste || ((savedInstanceState == null || !surecAcildi) && simgeden(intent) && karsilamaZamani())
        surecAcildi = true; karsilamaIste = false
        if (ayar.ilkAcilis) {
            // Yeni kurulumda ana sayfa Işıklı minareler görünümüyle açılır; eskiden beri kullananın görünümü değişmez
            if (ayar.anaGorunum.isEmpty()) ayar.anaGorunum = "minareler"
            karsilamaGoster()
        } else if (savedInstanceState == null && ayar.karsilamaSurum < surumKodu()) {
            // Güncellemeden sonraki ilk açılış: kurulum adımları olmadan yalnız "Hayırla Geldiniz" ekranı
            karsilamaGoster(guncelleme = true)
        } else if (karsila) acilisGoster()
        Duyurular.kanal(this); Duyurular.abone(this)
        if (savedInstanceState == null) handler.postDelayed({ davetIsle(intent); duyuruIsle(intent); okumaIsle(intent) }, 500)
    }

    override fun onNewIntent(yeni: Intent) {
        super.onNewIntent(yeni)
        setIntent(yeni)
        hedefliGeldi = hedefli(yeni); simgeGeldi = simgeden(yeni)
        davetIsle(yeni)
        duyuruIsle(yeni)
        okumaIsle(yeni)
    }

    // ---- Yeniden açılış: uygulamadan çıkılıp en az 5 dakika sonra dönülünce ana sayfadan başlar

    companion object {
        private const val YENI_ACILIS_MS = 5 * 60_000L
        /** Karşılama ekranı uygulamadan en az bu kadar uzak kalınınca yeniden görünür */
        private const val KARSILAMA_ARA_MS = 60 * 60_000L
        /** Bu süreçte pencere daha önce açıldı mı */
        private var surecAcildi = false
        /** recreate() sonrası karşılama gösterilsin */
        private var karsilamaIste = false
        /** Açık pencere (sesli uyarı, uygulamada Kur'an ya da hutbe dinlenirken üstüne konuşmasın diye bakar) */
        private var acikPencere: java.lang.ref.WeakReference<MainActivity>? = null
        fun okumaSuruyor(): Boolean = acikPencere?.get()?.let { it.sesCaliyor() || it.hazirOynatici != null } ?: false
    }

    /** Bildirim ya da davet bağlantısı belirli bir sayfayı mı açıyor */
    private fun hedefli(i: Intent?): Boolean = i != null && (i.data != null ||
        listOf("ac", "sayfa", "link", "duyuru", "google.message_id").any { i.hasExtra(it) })
    private fun simgeden(i: Intent?): Boolean = i?.hasCategory(Intent.CATEGORY_LAUNCHER) == true && !hedefli(i)

    /** Kullanıcının uygulamadan çıktığı an (elapsedRealtime; telefon uykudayken de sayar). 0: çıkmadı */
    private var cikisZamani = 0L
    private var hedefliGeldi = false
    private var simgeGeldi: Boolean? = null
    private var sonucGeldi = false

    /** Ekran kapanması ve telefon görüşmesi çıkış sayılmaz: okuyan kişi kaldığı yere döner */
    private fun cikisNotu() {
        val ekranAcik = (getSystemService(POWER_SERVICE) as android.os.PowerManager).isInteractive
        val gorusme = (getSystemService(AUDIO_SERVICE) as android.media.AudioManager).mode != android.media.AudioManager.MODE_NORMAL
        cikisZamani = if (ekranAcik && !gorusme) SystemClock.elapsedRealtime() else 0L
    }

    private fun sesCaliyor() = listOf(medya, hutbeMedya).any { m -> m != null && runCatching { m.isPlaying }.getOrDefault(false) }

    /** Son kullanımdan bu yana 1 saat geçti mi (uygulama kapatılmış olsa da kayıttan bilinir; telefon saati geri alındıysa evet) */
    private fun karsilamaZamani() = System.currentTimeMillis() - ayar.sonGorulme !in 0 until KARSILAMA_ARA_MS

    /** 5 dakikadan uzun aradan sonra ana sayfaya döner; simgeden (ya da son uygulamalardan) gelindiyse ve 1 saat geçtiyse karşılama da gösterilir */
    private fun yenidenAcilis() {
        val cikis = cikisZamani; val hedef = hedefliGeldi; val simge = simgeGeldi != false && karsilamaZamani(); val sonuc = sonucGeldi
        cikisZamani = 0L; hedefliGeldi = false; simgeGeldi = null; sonucGeldi = false
        if (cikis == 0L || SystemClock.elapsedRealtime() - cikis < YENI_ACILIS_MS) return
        if (hedef || sonuc || karsilamaOrtu != null || sesCaliyor()) return
        // Açık kalmış pencere (menü, seçim kutusu) ana sayfanın üstünde durmasın: ekran baştan kurulur
        if (Build.VERSION.SDK_INT >= 29 && android.view.inspector.WindowInspector.getGlobalWindowViews().size > 1) {
            karsilamaIste = simge; recreate(); return
        }
        hikayeKapat(); tanitimOrtu?.let { kok.removeView(it) }; tanitimOrtu = null
        geriSayfa = Sayfa.VAKIT; seciliGun = LocalDate.now(); takipGun = LocalDate.now()
        goster(Sayfa.VAKIT)
        if (simge) acilisGoster()
    }

    /** Okuma planı bildirimine dokunulunca kaldığı sayfayı aç */
    /** YALNIZ EKRAN TESTİ (main'e birleştirilmez): gerçek kontrol motorunu hazır okunuşlarla çalıştırır */
    private fun ezTest(t: String) {
        val p = t.split(":"); val ad = p[0]
        p.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { ayar.tema = it.replace('_', ' '); temaUygula() }
        if (ad == "hazirla") { Thread { val h = KuranModel.indir(applicationContext) { _, _ -> }; runOnUiThread { toast("model: ${h ?: "hazır"}"); android.util.Log.i("EZTEST", "model ${h ?: "hazir"}") } }.start(); return }
        if (ad == "dua" || ad == "duatam") {
            duaId = "subhaneke"; duaParca = 0; duaGizli = true; duaDurum = IntArray(0); goster(Sayfa.DUA_EZBER)
            val d = DuaEzber.bul(duaId)!!
            duaDegerlendi = HashSet(); duaOturumSonuc = ArrayList(); duaDilim = HashMap(); duaDilimOkunan = HashMap(); duaBasMs = System.currentTimeMillis() - 21000; duaSegBas = 0; duaDinliyor = true
            val tum = d.parcalar.joinToString(" ") { it.arapca }; val k = Ezber.kelimeler(tum).map { Ezber.normal(it) }.toMutableList()
            if (ad == "dua") { k[3] = k[6]; k.removeAt(8) }
            duaBitir(Ezber.karsilastir(tum, k.joinToString(" "), true)); return
        }
        ayar.ezberBilgiGor = true; ayar.ezberSeviye = 1
        ezberSure = 109; ezberAyet = 0; ezberMod = 0; ezGizli = ad != "bakarak"; ezSureDurumu = -1; ezTekrarNolar = null; goster(Sayfa.EZBER_CALIS)
        handler.postDelayed({
            val ref = Fonetik.sure(this, 109)
            if (ref == null) { toast("fonetik yok"); return@postDelayed }
            ezModelRef = ref; ezModelRefSure = 109; ezEsle.clear()
            dinliyor = true; ezBaslangic = System.currentTimeMillis() - 42000; ezDinlemeBas = ezBaslangic; ezYeniOturum = false
            for (a in 1..(if (ad == "yarim") 3 else 6)) {
                var h = ref[a]!!.ph
                if (ad != "hatasiz") h = when (a) {
                    1 -> h.replace("يَااااءَييُ", "يَءَييُ")
                    2 -> h.replace("تَعبُدُ", "تَعبَدُ")
                    3 -> h.replace("ںںںتُم", "ںتُم")
                    4 -> h.replace("ءَنَعَاابِدُ", "ءَںںںتُمعَاابِدُ")
                    5 -> h.replace("عَاابِدُۥۥنَ", "")
                    else -> h
                }
                modelIsle(Duyulan(h, FloatArray(h.length) { 0.97f }, FloatArray(h.length + 1) { it * 0.12f }), ezModelSira, FloatArray((h.length * 0.12f * 16000).toInt()) { (Math.sin(it * 0.1) * 0.1).toFloat() })
            }
            android.util.Log.i("EZTEST", "durum ${ezDurum.toList()} imlec $ezImlec okunan ${ezOkunan.toList()} not ${ezTecvidNot.map { l -> l?.map { it.kural + "/" + it.mesaj } }}")
            if (ad == "yarim") tanimaDurdur()
        }, 3000)
    }

    private fun okumaIsle(i: Intent?) {
        i?.getStringExtra("ezt")?.let { i.removeExtra("ezt"); ezTest(it); return }
        val ac = i?.getStringExtra("ac") ?: return
        if (ac == "guncelle") { i.removeExtra("ac"); Guncelleme.ac(this); return }
        if (ac == "takvim" || ac == "takvim_ay") {
            i.removeExtra("ac"); ayar.takvimListe = ac == "takvim"
            takvimAy = YearMonth.now(); takvimSecili = LocalDate.now(); altSayfa(Sayfa.TAKVIM); return
        }
        if (ac.startsWith("hatim:")) {
            i.removeExtra("ac"); val kod = OrtakHatim.normalKod(ac.removePrefix("hatim:"))
            if (kod.length == 6) { ortakKod = kod; ortakVeri = null; ortakDonus = null; altSayfa(Sayfa.ORTAK) }
            return
        }
        if (ac != "okuma" && ac != "ramazan") return
        i.removeExtra("ac")
        if (ac == "ramazan") ramazanKosesi() else okuAc(Hatim.ilkOkunmamis(this))
    }

    /** ezanvakti://hatim?kod=XXXXXX[&cuz=N][&uye=ID][&oku=N][&kimlik=J] — davet sayfasındaki düğmeler */
    private fun davetIsle(i: Intent?) {
        val u = i?.data ?: return
        if (u.scheme != "ezanvakti" || u.host != "hatim") return
        i.data = null
        val kod = OrtakHatim.normalKod(u.getQueryParameter("kod") ?: "")
        if (kod.length != 6) { toast("Davet bağlantısı geçersiz"); return }
        val istenen = u.getQueryParameter("cuz")?.toIntOrNull() ?: 0
        val uyeId = u.getQueryParameter("uye") ?: ""
        val oku = u.getQueryParameter("oku")?.toIntOrNull() ?: 0
        ortakKod = kod; ortakVeri = null; ortakDonus = null
        altSayfa(Sayfa.ORTAK)
        val kimlik = u.getQueryParameter("kimlik") ?: ""
        val tani = u.getQueryParameter("tani") == "1"
        if (kimlik.isNotEmpty()) { tarayiciTani(kod, kimlik) { if (oku in 1..30) okuAc(Mushaf.CUZ_SAYFA[oku - 1]) else if (!tani) davetAc(kod, istenen, uyeId) }; return }
        if (oku in 1..30) { okuAc(Mushaf.CUZ_SAYFA[oku - 1]); return }
        if (!tani) davetAc(kod, istenen, uyeId)
    }

    /** Web sayfasından gelen tarayıcı kimliği: bu telefonun kişisiyle aynı kişi mi diye sorar, onaylanırsa bağlar.
     *  Bağlantıyı başka bir sayfa da açabileceği için onaysız hiçbir şey değişmez. */
    private fun tarayiciTani(kod: String, kimlik: String, sonra: () -> Unit) {
        val uc = applicationContext
        Thread {
            val r = runCatching {
                val w = OrtakHatim.tarayiciKim(kimlik)
                OrtakHatim.girisYap(uc)
                w to OrtakHatim.getir(kod)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val (w, h) = r.getOrNull() ?: run { toast(if (r.exceptionOrNull() is java.io.IOException) "İnternet bağlantısı gerekli" else "Tarayıcı tanınamadı, sayfayı yenileyip tekrar deneyin"); return@runOnUiThread }
                if (h == null || OrtakHatim.tarayiciBagliMi(uc, w)) { sonra(); return@runOnUiThread }
                val ben = OrtakHatim.benler(uc)
                val web = (1..30).filter { h.cuzler[it]?.cihaz == w }
                val bende = (1..30).filter { h.cuzler[it]?.cihaz in ben }
                if (web.isEmpty() && bende.isEmpty()) { toast("Uygulamada bu halkada aldığınız cüz yok"); sonra(); return@runOnUiThread }
                val webAd = web.firstOrNull()?.let { h.cuzler[it]?.isim }.orEmpty()
                AlertDialog.Builder(this, diyalogTema()).setTitle("Bu siz misiniz?")
                    .setMessage((if (web.isNotEmpty()) "Tarayıcıda ${web.joinToString(", ")}. cüz “$webAd” adına alınmış. Sizseniz uygulama da sizi tanısın, cüzünüzde Oku ve Okudum çıksın."
                        else "${bende.joinToString(", ")}. cüzü uygulamadan aldınız. Tarayıcıda açtığınız hatim sayfası da sizi tanısın mı?") +
                        "\n\nHatim sayfasındaki düğmeye siz dokunmadıysanız Vazgeç deyin.")
                    .setPositiveButton("Evet, benim") { _, _ ->
                        if (OrtakHatim.isim(uc).isBlank() && webAd.isNotBlank()) OrtakHatim.setIsim(uc, webAd)
                        ortakIs("Tanındınız ✓") {
                            OrtakHatim.tarayiciBagla(uc, w, kimlik); OrtakHatim.ekle(uc, kod, h.ad); OrtakHatim.esitle(uc, h)
                            Thread { OrtakHatim.hepsiniEsitle(uc) }.start()
                            runOnUiThread { sonra() }
                        }
                    }.setNegativeButton("Vazgeç", null).show()
            }
        }.start()
    }

    private fun davetAc(kod: String, istenen: Int, uyeId: String) {
        val uc = applicationContext
        Thread {
            val r = runCatching { OrtakHatim.getir(kod) }
            runOnUiThread {
                val h = r.getOrNull()
                if (h == null) { toast(if (r.isFailure) "İnternet bağlantısı gerekli" else "Halka bulunamadı"); return@runOnUiThread }
                OrtakHatim.ekle(uc, kod, h.ad)
                val ben = OrtakHatim.benler(uc)
                val bende = (1..30).filter { h.cuzler[it]?.cihaz in ben }
                // Aynı bağlantıyla dönen kişi: cüzü ekranda, yeniden seçtirme / yeni cüz verme
                if (bende.isNotEmpty() && (istenen !in 1..30 || istenen in bende || h.cuzler[istenen] != null)) { toast("Hoş geldiniz. ${bende.joinToString(", ")}. cüz sizde"); return@runOnUiThread }
                fun serbestAl() = isimSor {
                    ortakIs(null) {
                        val g = OrtakHatim.getir(kod) ?: return@ortakIs
                        val benim = (1..30).filter { g.cuzler[it]?.cihaz in ben }
                        val mesaj = when {
                            istenen in benim -> "$istenen. cüz zaten sizde"
                            benim.size >= OrtakHatim.EN_FAZLA -> "Halkaya katıldınız. Zaten ${benim.size} cüzünüz var"
                            g.kilit && !OrtakHatim.yetkili(uc, g) -> "Bu grup kilitli, yeni cüz alınamıyor"
                            else -> {
                                val adaylar = (if (istenen in 1..30) listOf(istenen) else emptyList()) + (1..30).filter { g.cuzler[it] == null && it != istenen }
                                adaylar.firstOrNull { g.cuzler[it] == null && OrtakHatim.cuzAl(uc, kod, it) == 1 }?.let { "$it. cüz sizin. Allah kabul etsin" } ?: "Halkaya katıldınız. Boş cüz kalmadı"
                            }
                        }
                        runOnUiThread { toast(mesaj) }
                    }
                }
                when (h.tur) {
                    OrtakHatim.ATAMA -> {
                        val hedef = h.uyeler.firstOrNull { it.id == uyeId }
                        when {
                            hedef != null && hedef.uid in ben -> toast("Bu cüzler zaten sizde")
                            hedef != null && hedef.uid.isEmpty() -> AlertDialog.Builder(this, diyalogTema())
                                .setMessage("${hedef.isim} olarak ${hedef.cuzler.joinToString(", ")}. cüzleri kabul ediyor musunuz?")
                                .setPositiveButton("Cüzlerimi Kabul Et") { _, _ -> ortakIs("Cüzleriniz size ayrıldı. Allah kabul etsin") { OrtakHatim.uyeSahiplen(uc, h, hedef) } }
                                .setNegativeButton("Vazgeç", null).show()
                            h.uyeler.any { it.uid in ben } -> toast("Bu halkada cüzleriniz zaten var")
                            else -> uyeSecPenceresi(h, if (h.serbest) ({ serbestAl() }) else null)
                        }
                    }
                    OrtakHatim.DAVET -> {
                        if (h.uyeler.any { it.uid in ben } && bende.size >= OrtakHatim.EN_FAZLA) toast("Bu halkaya zaten katıldınız")
                        else davetKatil(h, if (istenen in 1..30) listOf(istenen) else emptyList())
                    }
                    else -> serbestAl()
                }
            }
        }.start()
    }

    private var zikirKutu: View? = null

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (sayfa == Sayfa.ZIKIR && ayar.sesTusuZikir && zikirKutu != null &&
            (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event?.repeatCount == 0) zikirKutu?.performClick()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private var ilkCizim = true
    private var durakZaman = 0L

    override fun onResume() {
        super.onResume()
        onPlanda = true; acikPencere = java.lang.ref.WeakReference(this)
        // Uygulama açıkken duyuru gelirse rozet hemen güncellensin
        Duyurular.dinleyici = { if (onPlanda && !isFinishing && (sayfa == Sayfa.VAKIT)) goster(Sayfa.VAKIT); panelCiz?.invoke() }
        Duyurular.topla(this)
        yenidenAcilis()
        val gunDegisti = cizilenGun != null && cizilenGun != LocalDate.now()
        if (gunDegisti) { seciliGun = LocalDate.now(); takipGun = LocalDate.now() }
        // Sayfayı yalnızca gerektiğinde yeniden kur (ezber dinlemesi, ses, kaydırma yeri bozulmasın)
        val uzunAra = SystemClock.uptimeMillis() - durakZaman > 5 * 60_000L
        val yenile = ilkCizim || gunDegisti ||
            sayfa in setOf(Sayfa.IZIN, Sayfa.KIBLE, Sayfa.AYAR, Sayfa.BILDIRIM, Sayfa.EZAN) ||
            (uzunAra && sayfa in setOf(Sayfa.VAKIT, Sayfa.TAKIP, Sayfa.KURAN, Sayfa.EZBER))
        ilkCizim = false
        if (yenile) goster(sayfa)
        handler.removeCallbacks(tik); handler.post(tik)
        val uc = applicationContext
        Thread { runCatching { WidgetGuncelle.hepsi(uc); Alarmlar.planla(uc) } }.start()
        senkronBaslat(false)
    }

    /** Google hesabıyla giriliyse bulutla eşitle (açılışta en çok 30 sn'de bir; kapanışta her zaman) */
    private var senkronSon = 0L
    private fun senkronBaslat(kapanis: Boolean) {
        if (!Hesap.girisli(this)) return
        if (!kapanis && SystemClock.uptimeMillis() - senkronSon < 30_000L) return
        senkronSon = SystemClock.uptimeMillis()
        val uc = applicationContext
        Thread {
            val geldi = runCatching { Hesap.senkron(uc) }.getOrDefault(false)
            if (geldi) {
                runCatching { WidgetGuncelle.hepsi(uc); Alarmlar.planla(uc) }
                if (!kapanis) runOnUiThread {
                    if (isFinishing || isDestroyed || !onPlanda) return@runOnUiThread
                    if (sayfa in setOf(Sayfa.VAKIT, Sayfa.AYAR, Sayfa.TAKIP, Sayfa.KURAN, Sayfa.HATIM_LISTE)) goster(sayfa)
                }
            }
        }.start()
    }

    override fun onStop() {
        super.onStop()
        cikisNotu()
        // Kur'an dinlerken ekran kapanınca okuma sürsün (uyku zamanlayıcısı için)
        if (sayfa != Sayfa.SURE) medyaDurdur()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        medyaDurdur(); hutbeSesDurdur()
        tts?.shutdown(); tts = null; trTts?.shutdown(); trTts = null
        hazirOynatici?.release(); hazirOynatici = null
        tanima?.let { runCatching { it.destroy() } }; tanima = null
        ezKayit?.durdur(); ezKayit = null
        ezModelIsV?.let { e -> ezCozucu?.let { c -> e.execute { c.kapat() } }; e.shutdown() }
        ezCozucu = null; ezModelIsV = null
        super.onDestroy()
    }

    /** Uygulama ön planda mı (kayan menü gibi animasyonlar arka planda durur) */
    private var onPlanda = false

    override fun onPause() {
        super.onPause()
        senkronBaslat(true)
        EzberKayit.durdur()
        onPlanda = false
        Duyurular.dinleyici = null
        // Arka plana geçince ders anlatımı ve sıralı dinleme sussun
        // (hafızdan sûre dinleniyorsa ekran kapansa da devam etsin)
        if (medya == null) siraliDur()
        runCatching { tts?.stop(); trTts?.stop() }
        tanimaDurdur()
        acilisKaldir(); havaIpucuKapat()
        handler.removeCallbacks(tik)
        sensorKapat()
        durakZaman = SystemClock.uptimeMillis()
        ayar.sonGorulme = System.currentTimeMillis()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (tanitimOrtu != null) { tanitimKapat(); return }
        if (karsilamaOrtu != null) { if (karsilamaGuncelleme) karsilamaBitir() else if (karsilamaAdim > 0) { karsilamaAdim--; karsilamaCiz() } else finish(); return }
        if (havaIpucu != null) { havaIpucuKapat(1000); return }
        if (hikayeKapat()) return
        if (oynaticiKapat()) return
        if (yatayKapat()) return
        ezOrtuGeri?.let { it(); return }
        when (sayfa) {
            Sayfa.VAKIT -> super.onBackPressed()
            Sayfa.BILDIRIM, Sayfa.DINI, Sayfa.IZIN, Sayfa.FIHRIST -> goster(geriSayfa)
            Sayfa.SURE, Sayfa.EZBER -> goster(Sayfa.KURAN)
            Sayfa.DUA_EZBER -> goster(Sayfa.EZBER)
            Sayfa.HUTBE_OKU -> goster(Sayfa.HUTBE)
            Sayfa.ESER -> goster(Sayfa.KUTUPHANE)
            Sayfa.HATIM_ISTAT -> goster(Sayfa.HATIM_LISTE)
            Sayfa.ORTAK -> if (ortakKod != null) { ortakKod = null; ortakVeri = null; val d = ortakDonus; ortakDonus = null; if (d != null && d != Sayfa.ORTAK) goster(d) else { acikListe = null; goster(Sayfa.HATIM_LISTE) } } else goster(if (geriSayfa != sayfa) geriSayfa else Sayfa.KURAN)
            Sayfa.EZBER_CALIS -> if (ezberOkumadan) { ezberOkumadan = false; goster(Sayfa.SURE) } else goster(Sayfa.EZBER)
            Sayfa.NAMAZ -> if (namazSecim != -1) { namazSecim = -1; goster(Sayfa.NAMAZ) } else goster(if (geriSayfa != sayfa) geriSayfa else Sayfa.VAKIT)
            Sayfa.DERS -> { siraliDur(); medyaDurdur(); tts?.stop(); trTts?.stop(); anlatilanDers = -1; goster(Sayfa.OGREN) }
            Sayfa.HARF -> { tts?.stop(); trTts?.stop(); val y = harfKaydirma; goster(harfDonus); ilkKaydirma(icerik)?.let { sv -> sv.post { sv.scrollTo(0, y) } } }
            Sayfa.KELIME -> { siraliDur(); tts?.stop(); trTts?.stop(); kelimeTest = null; goster(Sayfa.OGREN) }
            else -> goster(if (geriSayfa != sayfa) geriSayfa else Sayfa.VAKIT)
        }
    }

    /** Durum ve gezinme çubuğu renkleri (varsayılan: temanın renkleri) */
    @Suppress("DEPRECATION")
    private fun cubukRenkleri(ust: Int = tema.ust, alt: Int = if (tema.koyu) tema.menu else Color.WHITE, koyu: Boolean = tema.koyu) {
        window.statusBarColor = ust
        window.navigationBarColor = alt
        var bayrak = window.decorView.systemUiVisibility
        bayrak = if (koyu) bayrak and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        else bayrak or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = bayrak
    }

    private fun temaUygula() {
        tema = Temalar.secili(this)
        kok.removeView(arka)
        arka = ArkaPlanView(this, tema)
        kok.addView(arka, 0, FrameLayout.LayoutParams(-1, -1))
        // Pencere zemini de temanın rengi olsun (arka plan çizilmeden önce bile doğru renk)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(tema.orta))
        cubukRenkleri()
        altMenu.background = GradientDrawable().apply {
            setColor(if (tema.koyu) (tema.menu and 0x00FFFFFF) or 0xF2000000.toInt() else Color.WHITE)
            cornerRadii = floatArrayOf(dpf(24), dpf(24), dpf(24), dpf(24), 0f, 0f, 0f, 0f)
            if (!tema.koyu) setStroke(dp(1), CIZGI)
        }
        altMenu.elevation = dpf(10)
        altMenu.setPadding(dp(6), dp(8), dp(6), dp(8) + sistemAlt)
    }

    // ------------------------------------------------------------------ yardımcılar

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Int) = v * resources.displayMetrics.density

    private fun yuvarlak(renk: Int, r: Float, cizgi: Int = 0, cizgiRenk: Int = 0) = GradientDrawable().apply {
        setColor(renk); cornerRadius = r
        if (cizgi > 0) setStroke(cizgi, cizgiRenk)
    }

    // Yazı tipleri: başlıklar Cormorant Garamond, diğer her şey Plus Jakarta Sans
    private fun fontYukle(id: Int, yedek: Typeface): Typeface = runCatching { resources.getFont(id) }.getOrNull() ?: yedek
    private val yaziNormal by lazy { fontYukle(R.font.jakarta, Typeface.DEFAULT) }
    private val yaziKalin by lazy { fontYukle(R.font.jakarta_kalin, Typeface.DEFAULT_BOLD) }
    private val yaziCokKalin by lazy { fontYukle(R.font.jakarta_cokkalin, Typeface.DEFAULT_BOLD) }
    private val yaziBaslik by lazy { fontYukle(R.font.cormorant_baslik, Typeface.create(Typeface.SERIF, Typeface.BOLD)) }

    private fun yazi(metin: String, sp: Float, renk: Int = YAZI, kalin: Boolean = false) = TextView(this).apply {
        text = metin; setTextColor(renk)
        val baslikMi = kalin && sp >= 19f && metin.isNotBlank() && metin.none { it.isDigit() }
        if (baslikMi) { typeface = yaziBaslik; textSize = sp * 1.08f }
        else { typeface = if (kalin) yaziKalin else yaziNormal; textSize = sp * 0.93f }
        if (metin.count { it in '\u0621'..'\u064A' } >= 2) typeface = trHat
        includeFontPadding = false
    }

    private fun etiket(metin: String) = yazi(metin.uppercase(java.util.Locale("tr")), 11f, VURGU, true).apply { letterSpacing = 0.16f }

    private fun lp(w: Int = -1, h: Int = -2, ust: Int = 0, alt: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = dp(ust); bottomMargin = dp(alt) }

    private fun kolon() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(28))
    }

    private fun kaydirma(v: View) = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        isFillViewport = true
        addView(v)
    }

    private fun baslik(metin: String, alt: String = "", geri: Boolean = false): View {
        val satir = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val ust = FrameLayout(this)
        ust.addView(yazi(metin, 22f, YAZI, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        if (geri) {
            ust.addView(okDaire(YAZI, yuvarlak(KART, dpf(20), dp(1), CIZGI), "Geri") { onBackPressed() },
                FrameLayout.LayoutParams(dp(40), dp(40), Gravity.START or Gravity.CENTER_VERTICAL))
        }
        satir.addView(ust)
        if (alt.isNotEmpty()) satir.addView(yazi(alt, 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        satir.layoutParams = lp(ust = 4, alt = 16)
        return satir
    }

    private fun kart(dolgu: Int = 16) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = yuvarlak(KART, dpf(20), dp(1), CIZGI)
        setPadding(dp(dolgu), dp(dolgu - 2), dp(dolgu), dp(dolgu - 2))
        layoutParams = lp(alt = 12)
        if (!tema.koyu) elevation = dpf(2)
    }

    /** Bölüm resimleri: başlığa göre ilgili görsel */
    private fun bolumResmi(baslik: String): Int? {
        val b = baslik.lowercase(java.util.Locale("tr"))
        return when {
            "ramazan" in b || "oruç" in b -> R.drawable.bolum_ramazan
            "uyumadan" in b -> R.drawable.bolum_uyku
            "tarih çevir" in b -> R.drawable.bolum_tarih
            "hâlime" in b || "halime" in b -> R.drawable.bolum_halim
            "namaz rehber" in b -> R.drawable.bolum_namaz
            "hatme" in b || "ortak hatim" in b || b == "hatim" -> R.drawable.bolum_hatim
            "kadınlara" in b -> R.drawable.bolum_kadin
            "okuma planı" in b -> R.drawable.bolum_okuma
            "kütüphane" in b -> R.drawable.bolum_okuma
            "öğreniyorum" in b -> R.drawable.bolum_ogren
            b.startsWith("kur'an") || b.startsWith("kuran") -> R.drawable.bolum_kuran
            "tebrik" in b -> R.drawable.bolum_tebrik
            b.startsWith("dua") -> R.drawable.bolum_dua
            "zikir" in b -> R.drawable.bolum_zikir
            "imsakiye" in b -> R.drawable.bolum_imsakiye
            "takip" in b || "takib" in b || "kaza" in b -> R.drawable.bolum_takip
            "dini gün" in b || "dinî gün" in b -> R.drawable.bolum_dini
            "takvim" in b -> R.drawable.bolum_takvim
            "zekât" in b || "zekat" in b -> R.drawable.bolum_zekat
            "kıble" in b -> R.drawable.bolum_kible
            "esmâ" in b || "esma" in b -> R.drawable.bolum_esma
            "hadis" in b -> R.drawable.bolum_hadis
            "hutbe" in b -> R.drawable.bolum_hutbe
            "fıkıh" in b || "ilmihal" in b -> R.drawable.bolum_fikih
            "duyuru" in b -> R.drawable.bolum_duyuru
            "kutsal" in b || "mekân" in b || "mekan" in b -> R.drawable.bolum_mekan
            "ezber" in b -> R.drawable.bolum_ezber
            "izin" in b -> R.drawable.bolum_izin
            "gizlilik" in b -> R.drawable.bolum_gizlilik
            "bildirim" in b -> R.drawable.bolum_bildirim
            "alarm" in b -> R.drawable.bolum_alarm
            "hafız" in b -> R.drawable.bolum_hafiz
            else -> null
        }
    }

    private fun bolumGorsel(res: Int) = ImageView(this).apply {
        setImageResource(res); scaleType = ImageView.ScaleType.FIT_CENTER
        elevation = dpf(3); outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        background = yuvarlak(Color.TRANSPARENT, dpf(13))
        // Temaya uyan ince çerçeve
        foreground = yuvarlak(Color.TRANSPARENT, dpf(13), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
    }

    private fun menuSatiri(ikon: String, metin: String, aciklama: String = "", tikla: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
        setPadding(dp(14), dp(14), dp(16), dp(14))
        if (!tema.koyu) elevation = dpf(2)
        val resim = bolumResmi(metin)
        if (resim != null) addView(bolumGorsel(resim), LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) })
        else addView(yazi(ikon, 18f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(14))
        }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(14) })
        val k = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        k.addView(yazi(metin, 16.5f, YAZI, true))
        if (aciklama.isNotEmpty()) k.addView(yazi(aciklama, 12.5f, YAZI2), lp(ust = 3))
        addView(k, LinearLayout.LayoutParams(0, -2, 1f))
        addView(yazi("›", 24f, YAZI2))
        setOnClickListener { tikla() }
        layoutParams = lp(alt = 10)
    }

    private fun anaButon(metin: String, tikla: () -> Unit) = yazi(metin, 16f, VURGU_YAZI, true).apply {
        gravity = Gravity.CENTER
        background = yuvarlak(VURGU, dpf(16))
        setPadding(dp(12), dp(14), dp(12), dp(14))
        setOnClickListener { tikla() }
    }

    private fun ikinciButon(metin: String, tikla: () -> Unit) = yazi(metin, 15f, YAZI, true).apply {
        gravity = Gravity.CENTER
        background = yuvarlak(Color.TRANSPARENT, dpf(16), dp(1), if (tema.koyu) Color.parseColor("#55FFFFFF") else CIZGI)
        setPadding(dp(12), dp(13), dp(12), dp(13))
        setOnClickListener { tikla() }
    }

    private fun anahtar(metin: String, aciklama: String, acik: Boolean, degis: (Boolean) -> Unit): View {
        val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(yazi(metin, 15.5f, YAZI, true))
        if (aciklama.isNotEmpty()) k.addView(yazi(aciklama, 12.5f, YAZI2), lp(ust = 3))
        s.addView(k, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
        s.addView(Switch(this).apply {
            isChecked = acik
            thumbTintList = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(VURGU, Color.parseColor("#BDBDBD")))
            trackTintList = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf((VURGU and 0x00FFFFFF) or 0x88000000.toInt(), Color.parseColor("#55888888")))
            setOnCheckedChangeListener { _, b -> degis(b) }
        })
        return s
    }

    private fun secimSeridi(secenekler: List<String>, secili: Int, sec: (Int) -> Unit): View {
        val s = LinearLayout(this).apply {
            background = if (tema.resim != null) yuvarlak(KART, dpf(14), dp(1), CIZGI)
                else yuvarlak(if (tema.koyu) Color.parseColor("#14FFFFFF") else Color.parseColor("#0F000000"), dpf(14))
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val ogeler = mutableListOf<TextView>()
        fun boya(sec: Int) = ogeler.forEachIndexed { i, t ->
            t.setTextColor(if (i == sec) VURGU_YAZI else YAZI)
            t.typeface = if (i == sec) yaziKalin else yaziNormal
            t.background = if (i == sec) yuvarlak(VURGU, dpf(11)) else null
        }
        secenekler.forEachIndexed { i, m ->
            val t = yazi(m, 13f, YAZI).apply {
                gravity = Gravity.CENTER; maxLines = 1
                setPadding(dp(2), dp(10), dp(2), dp(10))
                setOnClickListener { boya(i); sec(i) }
            }
            ogeler += t
            s.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        boya(secili)
        return s
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun degisti() {
        WidgetGuncelle.hepsi(this)
        Alarmlar.planla(this)
    }

    // ------------------------------------------------------------------ açılış ekranı

    /** Kısa "Hayırla Geldiniz" ekranı: yaklaşık 1 saniye görünür, dokununca hemen geçer */
    private fun acilisGoster() {
        acilisKaldir()
        val ortu = AcilisEkrani(this, yaziBaslik, yaziKalin)
        Ceviri.uygula(this, ortu.baslik)
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        acilisOrtu = ortu
        cubukRenkleri(AcilisEkrani.UST, AcilisEkrani.ALT, true)
        ortu.canlandir()
        fun kapat(sure: Long) {
            if (acilisOrtu !== ortu) return
            ortu.animate().alpha(0f).setDuration(sure).withEndAction { if (acilisOrtu === ortu) acilisKaldir() }.start()
        }
        ortu.setOnClickListener { kapat(200) }
        // Süre ekran gerçekten çizilince başlar (yavaş telefonda karşılama kısalmasın)
        ortu.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                kok.viewTreeObserver.removeOnPreDrawListener(this)
                handler.postDelayed({ kapat(250) }, 950)
                return true
            }
        })
    }

    // ------------------------------------------------------------------ İLK KURULUM (karşılama)

    private var karsilamaOrtu: FrameLayout? = null
    private var karsilamaAdim = 0
    /** Güncelleme sonrası gösterim: yalnız son adım, geri/ileri kurulum adımı yok */
    private var karsilamaGuncelleme = false

    private fun surumKodu(): Long = runCatching {
        val p = packageManager.getPackageInfo(packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()
    }.getOrDefault(0L)

    /** Karşılama ekranı rengi: erkek seçiliyken yeşil, kadın seçiliyken gül kurusu */
    private fun karsilamaTema() = Temalar.liste.first { it.ad == if (ayar.cinsiyet == 2) "Gül Kurusu" else "Zümrüt Gece" }

    private fun karsilamaGoster(guncelleme: Boolean = false) {
        val ortu = FrameLayout(this).apply { isClickable = true }
        ortu.addView(ArkaPlanView(this, karsilamaTema()), FrameLayout.LayoutParams(-1, -1))
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        karsilamaOrtu = ortu
        karsilamaGuncelleme = guncelleme
        karsilamaAdim = if (guncelleme) 3 else 0
        karsilamaCiz()
    }

    private fun karsilamaCiz() {
        val ortu = karsilamaOrtu ?: return
        while (ortu.childCount > 1) ortu.removeViewAt(1)
        val altin = Color.parseColor(if (ayar.cinsiyet == 2) "#F6C1CC" else "#F2CC6B"); val beyaz = Color.WHITE; val soluk = Color.parseColor("#CCFFFFFF")
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(26), dp(24), dp(26), dp(20)) }
        fun dugme(m: String, ana: Boolean = true, boy: Float = 17f, dik: Int = 15, f: () -> Unit) = yazi(m, boy, if (ana) Color.parseColor("#1B2A22") else beyaz, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(dik), dp(12), dp(dik))
            background = if (ana) yuvarlak(altin, dpf(28)) else yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(28), dp(1), Color.parseColor("#55FFFFFF"))
            setOnClickListener { f() }
        }
        fun ilerle() { karsilamaAdim++; karsilamaCiz() }
        val icerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        when (karsilamaAdim) {
            0 -> {
                icerik.addView(ImageView(this).apply { setImageResource(R.drawable.logo); elevation = dpf(12) }, LinearLayout.LayoutParams(dp(120), dp(120)))
                icerik.addView(yazi("السَّلَامُ عَلَيْكُمْ", 30f, altin, true).apply { typeface = trHat; gravity = Gravity.CENTER }, lp(ust = 22))
                icerik.addView(yazi("Esselâmu Aleyküm", 26f, beyaz, true).apply { typeface = yaziBaslik; gravity = Gravity.CENTER }, lp(ust = 6))
                icerik.addView(yazi("Ezan Vaktim'e hoş geldiniz", 17f, soluk).apply { gravity = Gravity.CENTER }, lp(ust = 8))
                icerik.addView(yazi("Namaz vakitleri, ezan ve hatırlatmalar, Kur'an, dualar, hadisler ve ortak hatim bir arada.", 14f, soluk).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 14))
                val ciftler = listOf(
                    listOf("◷  Canlı vakit sayacı", "🔔︎  Ezan ve hatırlatma"),
                    listOf("📖︎  Diyanet Kur'an metni", "🕋  Ortak hatim"),
                    listOf("◎  Zikirmatik, 4 görünüm", "☾  Ramazan & Oruç"),
                    listOf("☀︎  Hava durumu", "🔍︎  Arama ve namaz rehberi"))
                for (cift in ciftler) {
                    val s = LinearLayout(this).apply { gravity = Gravity.CENTER }
                    for (m in cift) s.addView(yazi(m, 12.5f, beyaz).apply {
                        background = yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(16), dp(1), Color.parseColor("#33FFFFFF")); setPadding(dp(12), dp(8), dp(12), dp(8))
                    }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
                    icerik.addView(s, lp(ust = if (cift === ciftler.first()) 18 else 0))
                }
            }
            1 -> {
                icerik.addView(yazi("📍", 30f, beyaz).apply { gravity = Gravity.CENTER })
                icerik.addView(yazi("Konumunuz", 23f, beyaz, true).apply { gravity = Gravity.CENTER }, lp(ust = 2))
                icerik.addView(yazi("Vakitlerin doğru hesaplanması için bulunduğunuz il ve ilçeyi seçin.", 13.5f, soluk).apply { gravity = Gravity.CENTER }, lp(ust = 4, alt = 10))
                icerik.addView(dugme("📍  İl / ilçe seç", true, 20f, 20) { yeniKonumSec(true) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                icerik.addView(dugme("⌖  GPS ile bul", false, 15f, 13) { gpsBul() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                icerik.addView(yazi(ayar.konumAdi.replace(" (Konumum)", ""), 15f, altin, true).apply { gravity = Gravity.CENTER }, lp(ust = 10))
                // Dil
                val dilSatir = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(10))
                    background = yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(20), dp(1), Color.parseColor("#44FFFFFF"))
                    addView(yazi("${Ceviri.bayrak(this@MainActivity)}  Dil / Language", 16f, beyaz, true), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi(Ceviri.dilAdi(this@MainActivity) + "  ›", 15f, altin, true))
                    setOnClickListener { dilSec() }
                }
                icerik.addView(yazi("Cinsiyet", 12.5f, soluk, true), lp(ust = 12, alt = 4))
                val cins = LinearLayout(this)
                listOf(1 to "Erkek", 2 to "Kadın").forEach { (kod, ad) ->
                    val sec = ayar.cinsiyet == kod
                    val kutu = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(8), dp(8), dp(8), dp(6))
                        background = if (sec) yuvarlak(Color.parseColor("#33F2CC6B"), dpf(20), dp(2), altin) else yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(20), dp(1), Color.parseColor("#44FFFFFF"))
                        setOnClickListener {
                            cinsiyetSec(kod)
                            karsilamaOrtu?.let { o -> o.removeViewAt(0); o.addView(ArkaPlanView(this@MainActivity, karsilamaTema()), 0, FrameLayout.LayoutParams(-1, -1)) }
                            karsilamaCiz()
                        }
                    }
                    val rid = resources.getIdentifier(if (kod == 1) "cins_erkek" else "cins_kadin", "drawable", packageName)
                    if (rid != 0) kutu.addView(ImageView(this).apply { setImageResource(rid); scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(-1, dp(92)))
                    kutu.addView(yazi(ad, 15f, if (sec) altin else beyaz, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(2)) })
                    cins.addView(kutu, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(if (kod == 1) 0 else 5), 0, dp(if (kod == 1) 5 else 0), 0) })
                }
                icerik.addView(cins, LinearLayout.LayoutParams(-1, -2))
                icerik.addView(yazi("Tema ve namaz rehberi buna göre ayarlanır.", 11.5f, soluk).apply { gravity = Gravity.CENTER }, lp(ust = 4))
                icerik.addView(yazi("Dil", 12.5f, soluk, true), lp(ust = 10, alt = 4))
                icerik.addView(dilSatir, LinearLayout.LayoutParams(-1, -2))
            }
            2 -> {
                icerik.addView(yazi("🔔︎", 42f, beyaz).apply { gravity = Gravity.CENTER })
                icerik.addView(yazi("Bildirimler", 26f, beyaz, true).apply { gravity = Gravity.CENTER }, lp(ust = 8))
                icerik.addView(yazi("Hangi vakitlerde haber verelim? Sonradan Ayarlar'dan değiştirebilirsiniz.", 14.5f, soluk).apply { gravity = Gravity.CENTER }, lp(ust = 6, alt = 14))
                val tablo = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(10), dp(10))
                    background = yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(20), dp(1), Color.parseColor("#44FFFFFF"))
                }
                val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                bas.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                bas.addView(yazi("Vaktinde", 12.5f, altin, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(78), -2))
                bas.addView(yazi("15 dk önce", 12.5f, altin, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(78), -2))
                tablo.addView(bas)
                fun anahtarim(acik: Boolean, f: (Boolean) -> Unit) = android.widget.Switch(this).apply {
                    isChecked = acik
                    thumbTintList = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(altin, Color.parseColor("#DDDDDD")))
                    trackTintList = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Color.parseColor("#88F2CC6B"), Color.parseColor("#55FFFFFF")))
                    setOnCheckedChangeListener { _, b -> f(b) }
                }
                for (i in 0 until 6) {
                    val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(2), 0, dp(2)) }
                    s.addView(yazi(VakitHesap.ADLAR[i], 16f, beyaz, true), LinearLayout.LayoutParams(0, -2, 1f))
                    s.addView(FrameLayout(this).apply { addView(anahtarim(ayar.bildirim(i)) { b -> ayar.setBildirim(i, b) }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)) }, LinearLayout.LayoutParams(dp(78), dp(44)))
                    s.addView(FrameLayout(this).apply { addView(anahtarim(ayar.onceDk(i) > 0) { b -> ayar.setOnceDk(i, if (b) 15 else 0) }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)) }, LinearLayout.LayoutParams(dp(78), dp(44)))
                    tablo.addView(s)
                }
                icerik.addView(tablo, LinearLayout.LayoutParams(-1, -2))
                val ez = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(10), dp(10), dp(10))
                    background = yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(20), dp(1), Color.parseColor("#44FFFFFF"))
                }
                val ezm = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                ezm.addView(yazi("Ezan sesi", 16f, beyaz, true))
                ezm.addView(yazi("Vakit girince ezan okunsun", 12.5f, soluk))
                ez.addView(ezm, LinearLayout.LayoutParams(0, -2, 1f))
                ez.addView(anahtarim(ayar.ezanAcik) { b -> ayar.ezanAcik = b })
                icerik.addView(ez, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
            else -> {
                icerik.addView(yazi("بِسْمِ اللّٰهِ", 36f, altin, true).apply { typeface = trHat; gravity = Gravity.CENTER })
                icerik.addView(yazi("Hayırla Geldiniz", 30f, beyaz, true).apply { typeface = yaziBaslik; gravity = Gravity.CENTER }, lp(ust = 14))
                icerik.addView(yazi(if (ayar.cinsiyet == 2) "Rabbim vakitlerinizi bereketli, ibadetlerinizi makbul, gönlünüzü huzurlu eylesin." else "Rabbim vakitlerinizi bereketli, namazlarınızı makbul, gönlünüzü huzurlu eylesin.", 16f, soluk).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) }, lp(ust = 12))
                val alinti = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(16))
                    background = yuvarlak(Color.parseColor("#1FFFFFFF"), dpf(20), dp(1), Color.parseColor("#44FFFFFF"))
                }
                alinti.addView(yazi("\"Allah katında amellerin en sevimlisi, vaktinde kılınan namazdır.\"", 15.5f, beyaz).apply { gravity = Gravity.CENTER; setTypeface(typeface, Typeface.ITALIC); setLineSpacing(0f, 1.15f) })
                alinti.addView(yazi("— Buhârî, Mevâkît 5; Müslim, Îmân 137", 12.5f, altin, true).apply { gravity = Gravity.CENTER }, lp(ust = 8))
                icerik.addView(alinti, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
                icerik.addView(yazi("📍 ${ayar.konumAdi.replace(" (Konumum)", "")} için vakitler hazır", 13.5f, soluk).apply { gravity = Gravity.CENTER }, lp(ust = 18))
            }
        }
        k.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; isFillViewport = true
            addView(FrameLayout(this@MainActivity).apply { addView(icerik, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) })
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        // Adım noktaları
        val noktalar = LinearLayout(this).apply { gravity = Gravity.CENTER }
        if (!karsilamaGuncelleme) for (i in 0 until 4) noktalar.addView(View(this).apply { background = yuvarlak(if (i == karsilamaAdim) altin else Color.parseColor("#55FFFFFF"), dpf(4)) },
            LinearLayout.LayoutParams(if (i == karsilamaAdim) dp(22) else dp(8), dp(8)).apply { setMargins(dp(3), 0, dp(3), 0) })
        k.addView(noktalar, lp(ust = 12, alt = 14))
        val alt = when (karsilamaAdim) {
            0 -> dugme("Başlayalım") { ilerle() }
            1 -> dugme("Devam") { ilerle() }
            2 -> dugme("Devam") {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                degisti(); ilerle()
            }
            else -> dugme("Bismillah, başlayalım") { karsilamaBitir() }
        }
        k.addView(alt, LinearLayout.LayoutParams(-1, -2))
        if (karsilamaAdim in 1..2) k.addView(yazi("‹ Geri", 14f, soluk, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0); setOnClickListener { karsilamaAdim--; karsilamaCiz() }
        })
        ortu.addView(k, FrameLayout.LayoutParams(-1, -1))
        Ceviri.uygula(this, k)
        if (Build.VERSION.SDK_INT >= 35) k.setPadding(k.paddingLeft, dp(24) + sistemUst, k.paddingRight, dp(20) + sistemAlt)
        icerik.alpha = 0f; icerik.translationX = dpf(30)
        icerik.animate().alpha(1f).translationX(0f).setDuration(350).start()
    }

    /** Cinsiyet seçilince: erkek → Zeytin Bahçesi, kadın → Papatya varsayılan teması; namaz rehberi resimleri de buna göre */
    private fun cinsiyetSec(kod: Int, temayiDegistir: Boolean = true) {
        val eski = ayar.cinsiyet
        ayar.cinsiyet = kod
        if (temayiDegistir && (eski == 0 || ayar.tema == Temalar.varsayilan(eski) || Temalar.eskiVarsayilanMi(ayar.tema))) { ayar.tema = Temalar.varsayilan(kod); temaUygula() }
    }

    private fun karsilamaBitir() {
        val o = karsilamaOrtu ?: return
        karsilamaOrtu = null
        karsilamaGuncelleme = false
        ayar.ilkAcilis = false
        ayar.karsilamaSurum = surumKodu()
        degisti(); goster(Sayfa.VAKIT)
        o.animate().alpha(0f).setDuration(450).withEndAction { kok.removeView(o) }.start()
    }

    // ------------------------------------------------------------------ ilk açılış tanıtım balonları
    private val tanitimHedef = mutableMapOf<String, View>()
    private var tanitimOrtu: FrameLayout? = null
    private fun tanitimGoruldu(ad: String) = getSharedPreferences("tanitim", MODE_PRIVATE).getBoolean(ad, false)
    private fun tanitimSifirla() = getSharedPreferences("tanitim", MODE_PRIVATE).edit().clear().apply()
    private fun tanitimKapat() {
        val o = tanitimOrtu ?: return
        tanitimOrtu = null
        o.animate().alpha(0f).setDuration(220).withEndAction { kok.removeView(o) }.start()
    }

    /** Karartılmış ekranda hedefi aydınlık bırakıp yanında balon gösterir. adimlar: (hedef anahtarı, başlık, açıklama) */
    private fun tanitimBaslat(ad: String, adimlar: List<Triple<String, String, String>>) {
        val liste = adimlar.filter { tanitimHedef[it.first]?.isAttachedToWindow == true }
        if (liste.isEmpty()) return
        getSharedPreferences("tanitim", MODE_PRIVATE).edit().putBoolean(ad, true).apply()
        val ortu = FrameLayout(this).apply { isClickable = true; alpha = 0f }
        val delik = RectF()
        val karartma = object : View(this) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val yol = Path()
            override fun onDraw(c: Canvas) {
                yol.reset(); yol.fillType = Path.FillType.EVEN_ODD
                yol.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
                if (!delik.isEmpty) yol.addRoundRect(delik, dpf(16), dpf(16), Path.Direction.CW)
                p.style = Paint.Style.FILL; p.color = Color.argb(165, 8, 16, 12); c.drawPath(yol, p)
                if (!delik.isEmpty) { p.style = Paint.Style.STROKE; p.strokeWidth = dpf(3); p.color = Color.parseColor("#E9C977"); c.drawRoundRect(delik, dpf(16), dpf(16), p) }
            }
        }
        ortu.addView(karartma, FrameLayout.LayoutParams(-1, -1))
        val balon = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = yuvarlak(KART, dpf(20)); setPadding(dp(18), dp(14), dp(18), dp(12)); elevation = dpf(8)
        }
        val sayi = yazi("", 11.5f, Color.parseColor("#B8862F"), true).apply { letterSpacing = 0.1f }
        val bas = yazi("", 17f, YAZI, true)
        val aciklama = yazi("", 14.5f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }
        balon.addView(sayi); balon.addView(bas, lp(ust = 2)); balon.addView(aciklama, lp(ust = 4))
        val alt = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val gec = yazi("Geç", 14.5f, YAZI2, true).apply { setPadding(0, dp(8), dp(16), dp(8)) }
        val ileri = anaButon("İleri") {}
        alt.addView(gec); alt.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)); alt.addView(ileri, LinearLayout.LayoutParams(-2, -2))
        balon.addView(alt, lp(ust = 10))
        ortu.addView(balon, FrameLayout.LayoutParams(-1, -2).apply { leftMargin = dp(20); rightMargin = dp(20) })
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        tanitimOrtu = ortu
        Ceviri.uygula(this, balon)
        var i = 0
        fun yerlestir() {
            val v = tanitimHedef[liste[i].first] ?: return
            val kokKonum = IntArray(2); kok.getLocationInWindow(kokKonum)
            val konum = IntArray(2); v.getLocationInWindow(konum)
            val pay = dpf(6)
            delik.set(konum[0] - kokKonum[0] - pay, konum[1] - kokKonum[1] - pay, konum[0] - kokKonum[0] + v.width + pay, konum[1] - kokKonum[1] + v.height + pay)
            karartma.invalidate()
            balon.measure(View.MeasureSpec.makeMeasureSpec(kok.width - dp(40), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val bh = balon.measuredHeight
            val y = if (delik.bottom + dp(14) + bh < kok.height - dp(16)) delik.bottom + dp(14) else (delik.top - dp(14) - bh).coerceAtLeast(dpf(24))
            balon.animate().translationY(y).setDuration(if (balon.translationY == 0f) 0 else 240).start()
        }
        fun goster() {
            val (anahtar, b, a) = liste[i]
            sayi.text = "${i + 1} / ${liste.size}"; bas.text = b; aciklama.text = a
            ileri.text = if (i == liste.lastIndex) "Başla" else "İleri"
            Ceviri.uygula(this, balon)
            val v = tanitimHedef[anahtar] ?: return
            // Hedef görünmüyorsa kaydırma alanında ortalanır
            var ata = v.parent
            while (ata != null && ata !is ScrollView) ata = ata.parent
            val sv = ata as? ScrollView
            if (sv != null) {
                var ust = 0; var x: View = v
                while (x !== sv) { ust += x.top; x = x.parent as? View ?: break }
                val hedefY = (ust - sv.height / 3).coerceAtLeast(0)
                sv.smoothScrollTo(0, hedefY)
                handler.postDelayed({ yerlestir() }, 320)
            } else yerlestir()
        }
        fun sonraki() { if (i < liste.lastIndex) { i++; goster() } else tanitimKapat() }
        ileri.setOnClickListener { sonraki() }
        karartma.setOnClickListener { sonraki() }
        gec.setOnClickListener { tanitimKapat() }
        ortu.post { goster(); ortu.animate().alpha(1f).setDuration(250).start() }
    }

    // ------------------------------------------------------------------ hava durumu ipucu (kurulumda bir kez)
    private var havaIpucu: View? = null
    /** Üst bölümün "Kaydır" ipucu bu ana kadar ekranda: iki ipucu üst üste gelmesin */
    private var kaydirIpucuBitis = 0L
    private var havaIpucuAni = 0L

    /** Hava yüklenince çağrılır: karşılama, tanıtım, izin pencereleri ve öteki ipucu bitene kadar bekler */
    private fun havaIpucuBekle(hedef: View) {
        if (tanitimGoruldu("hava")) return
        lateinit var bak: Runnable
        var hazir = 0
        bak = Runnable {
            if (tanitimGoruldu("hava") || havaIpucu != null || !hedef.isAttachedToWindow || isFinishing) return@Runnable
            val r = android.graphics.Rect()
            val uygun = sayfa == Sayfa.VAKIT && onPlanda && hasWindowFocus() && karsilamaOrtu == null && tanitimOrtu == null && acilisOrtu == null &&
                tanitimGoruldu("ana") && SystemClock.uptimeMillis() > kaydirIpucuBitis && hedef.width > 0 &&
                hedef.getGlobalVisibleRect(r) && r.height() >= hedef.height
            // Ekran bir an sakin kalsın, sonra göster
            if (uygun) hazir++ else hazir = 0
            if (hazir >= 3) havaIpucuGoster(hedef) else handler.postDelayed(bak, 600)
        }
        handler.postDelayed(bak, 600)
    }

    private fun havaIpucuGoster(hedef: View) {
        val zemin = Color.parseColor("#1F3A5F"); val ok = dp(9)
        val balon = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; elevation = dpf(10) }
        val ucgen = object : View(this) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zemin }
            override fun onDraw(c: Canvas) { c.drawPath(Path().apply { moveTo(0f, height.toFloat()); lineTo(width / 2f, 0f); lineTo(width.toFloat(), height.toFloat()); close() }, p) }
        }
        val metin = yazi("Yarının ve diğer günlerin havası için buraya dokun", 14.5f, Color.WHITE, true).apply {
            background = yuvarlak(zemin, dpf(14)); setPadding(dp(14), dp(11), dp(14), dp(11)); setLineSpacing(dpf(2), 1f)
            maxWidth = minOf(dp(250), kok.width - dp(32))
        }
        val okLp = LinearLayout.LayoutParams(ok * 2, ok)
        balon.addView(ucgen, okLp); balon.addView(metin, LinearLayout.LayoutParams(-2, -2))
        // Dokunuş alttaki sayfaya geçer, ipucu yalnızca kapanır: havaya dokunan doğrudan hava sayfasını açar
        val ortu = object : FrameLayout(this) {
            override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean {
                if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) havaIpucuKapat(1000)
                return false
            }
        }
        ortu.addView(balon, FrameLayout.LayoutParams(-2, -2))
        Ceviri.uygula(this, metin)
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        havaIpucu = ortu; havaIpucuAni = SystemClock.uptimeMillis()
        val a = IntArray(2); kok.getLocationInWindow(a); val b = IntArray(2); hedef.getLocationInWindow(b)
        balon.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val orta = b[0] - a[0] + hedef.paddingLeft + (hedef.width - hedef.paddingLeft) / 2
        val x = (orta - balon.measuredWidth / 2).coerceIn(dp(12), maxOf(dp(12), kok.width - dp(12) - balon.measuredWidth))
        okLp.leftMargin = (orta - x - ok).coerceIn(dp(14), maxOf(dp(14), balon.measuredWidth - dp(14) - 2 * ok))
        balon.translationX = x.toFloat(); balon.translationY = (b[1] - a[1] + hedef.height + dp(2)).toFloat()
        balon.alpha = 0f; balon.animate().alpha(1f).setDuration(250).start()
        balon.announceForAccessibility(metin.text)
    }

    /** okundu: ipucu en az bu kadar (ms) göründüyse bir daha çıkmaz; hemen kapandıysa sonraki açılışta yeniden çıkar */
    private fun havaIpucuKapat(okundu: Long = 3000) {
        val o = havaIpucu ?: return
        havaIpucu = null
        if (SystemClock.uptimeMillis() - havaIpucuAni > okundu) getSharedPreferences("tanitim", MODE_PRIVATE).edit().putBoolean("hava", true).apply()
        o.animate().alpha(0f).setDuration(160).withEndAction { kok.removeView(o) }.start()
    }

    private var acilisOrtu: View? = null

    // ------------------------------------------------------------------ reklam alanları
    // Şimdilik gizli (GONE): yer kaplamaz, kullanıcı görmez. İleride AdMob eklenince
    // Reklam.aktif açılır ve bu kaplara banner yerleştirilir. Kur'an, ezber, ders, kıble,
    // alarm ve ezan ekranlarına bilerek reklam alanı konmadı.
    private fun reklamAlani(yer: String): FrameLayout = FrameLayout(this).apply {
        tag = "reklam:$yer"
        visibility = if (Reklam.aktif(this@MainActivity, yer)) View.VISIBLE else View.GONE
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) }
        if (visibility == View.VISIBLE) Reklam.yukle(this@MainActivity, this, yer)
    }

    private fun acilisKaldir() {
        val o = acilisOrtu ?: return
        acilisOrtu = null
        o.animate().cancel(); kok.removeView(o)
        cubukRenkleri()
    }

    // ------------------------------------------------------------------ gezinme

    private fun ilkKaydirma(v: View): ScrollView? {
        if (v is ScrollView) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) ilkKaydirma(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun goster(s: Sayfa) {
        if (karsilamaOrtu != null) handler.post { if (karsilamaAdim == 1) karsilamaCiz() }
        if (sayfa == Sayfa.KIBLE && s != Sayfa.KIBLE) sensorKapat()
        if (s != Sayfa.SURE) { medyaDurdur(); oynaticiKapat(); yatayKapat() }
        if (s != Sayfa.EZBER_CALIS) { tanimaDurdur(); ezberOkumadan = false; ezTekrarNolar = null }
        ezOrtu = null; ezOrtuGeri = null; ezOrtuNo++
        if (s != Sayfa.DUA_EZBER) duaDinleDur()
        if (s != Sayfa.HUTBE_OKU) hutbeSesDurdur()
        // Aynı sayfa yenileniyorsa (ör. namaz işaretleme) kaydırma yeri korunur
        val ayniSayfa = s == sayfa && s != Sayfa.SURE && s != Sayfa.EZBER_CALIS
        val eskiKaydirma = if (ayniSayfa) ilkKaydirma(icerik)?.scrollY ?: 0 else 0
        sayfa = s
        when (s) {
            Sayfa.SURE -> HayirKapisi.gorev(this, "kuran")
            Sayfa.EZBER_CALIS, Sayfa.DERS -> HayirKapisi.gorev(this, "ders")
            Sayfa.DUALAR -> HayirKapisi.gorev(this, "dua")
            else -> {}
        }
        havaIpucuKapat()
        sayacEtiket = null; sayacYazi = null; sayacAlt = null; halka = null; fotoGorunumler = emptyList(); pusula = null; kibleDurum = null; zikirKutu = null
        icerik.removeAllViews()
        val v = when (s) {
            Sayfa.VAKIT -> anaSayfa()
            Sayfa.IMSAKIYE -> imsakiye()
            Sayfa.ZIKIR -> zikirmatik()
            Sayfa.DUALAR -> dualar()
            Sayfa.AYAR -> ayarlar()
            Sayfa.BILDIRIM -> bildirimAyarlari()
            Sayfa.DINI -> diniGunler()
            Sayfa.KIBLE -> kible()
            Sayfa.IZIN -> izinler()
            Sayfa.KURAN -> kuranListe()
            Sayfa.SURE -> sureSayfasi()
            Sayfa.TAKIP -> takipSayfasi()
            Sayfa.EZAN -> ezanSayfasi()
            Sayfa.TEBRIK -> tebrikSayfasi()
            Sayfa.ESMA -> esmaSayfasi()
            Sayfa.EZBER -> ezberSayfasi()
            Sayfa.EZBER_CALIS -> ezberCalis()
            Sayfa.DUA_EZBER -> duaEzberSayfasi()
            Sayfa.MAHREC -> mahrecSayfasi()
            Sayfa.NAMAZ -> namazSayfasi()
            Sayfa.KADIN_TAKVIM -> kadinTakvimSayfasi()
            Sayfa.OGREN -> ogrenSayfasi()
            Sayfa.HARF -> harfSayfasi()
            Sayfa.DERS -> dersSayfasi()
            Sayfa.KELIME -> kelimeSayfasi()
            Sayfa.FIHRIST -> fihristSayfasi()
            Sayfa.ANA_DUZEN -> anaDuzenSayfasi()
            Sayfa.ZEKAT -> zekatSayfasi()
            Sayfa.ORTAK -> ortakSayfasi()
            Sayfa.TAKVIM -> takvimSayfasi()
            Sayfa.HADISLER -> hadislerSayfasi()
            Sayfa.KUTUPHANE -> kutuphaneSayfasi()
            Sayfa.ESER -> eserSayfasi()
            Sayfa.MEKANLAR -> mekanlarSayfasi()
            Sayfa.CAMILER -> camilerSayfasi()
            Sayfa.WIDGET_EKLE -> widgetEkleSayfasi()
            Sayfa.DUYURULAR -> duyurularSayfasi()
            Sayfa.HATIM_LISTE -> hatimListesi()
            Sayfa.HATIM_ISTAT -> hatimIstatistikSayfasi()
            Sayfa.HUTBE -> hutbeSayfasi()
            Sayfa.HUTBE_OKU -> hutbeOku()
        }
        icerik.addView(v, FrameLayout.LayoutParams(-1, -1))
        if (Ceviri.acik(this)) {
            Ceviri.uygula(this, v); Ceviri.uygula(this, altMenu)
            handler.postDelayed({ if (sayfa == s) Ceviri.uygula(this, icerik) }, 1200)
        }
        altMenu.visibility = if (s == Sayfa.SURE) View.GONE else View.VISIBLE
        if (Build.VERSION.SDK_INT >= 35) boslukUygula()
        if (s != Sayfa.SURE) window.decorView.keepScreenOn = false
        if (s == Sayfa.EZBER_CALIS && ayar.ezberEkranAcik) window.decorView.keepScreenOn = true
        if (ayniSayfa) {
            // Aynı sayfa yenileniyor (ör. işaretleme): solma efekti yok, kaydırma yeri ilk çizimden önce ayarlanır
            if (eskiKaydirma > 0) ilkKaydirma(v)?.let { sv ->
                sv.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        sv.viewTreeObserver.removeOnPreDrawListener(this); sv.scrollTo(0, eskiKaydirma); return true
                    }
                })
            }
        } else { v.alpha = 0f; v.animate().alpha(1f).setDuration(180).start() }
        menuCiz()
        if (s == Sayfa.SURE && !tanitimGoruldu("kuran")) handler.postDelayed({
            if (sayfa == Sayfa.SURE && tanitimOrtu == null) tanitimBaslat("kuran", listOfNotNull(
                if (ayar.tecvidRenk) Triple("metin", "Tecvid renkleri", "Renkli bir harfe dokun: hangi tecvid kuralı olduğunu, açıklamasını ve okunuşunu gösterir.")
                else Triple("metin", "Ayet menüsü", "Bir ayete dokun: dinle, meal, kaydet ve paylaş seçenekleri çıkar."),
                Triple("sureAdi", "Sûre hakkında", "Sûre adına dokun: iniş yeri, ayet sayısı ve kısa tanıtım kartı açılır.")))
        }, 1500)
    }

    private fun altSayfa(s: Sayfa) { geriSayfa = sayfa; goster(s) }

    private fun menuCiz() {
        altMenu.removeAllViews()
        val ogeler = listOf(
            Triple("⌂", "Anasayfa", Sayfa.VAKIT),
            Triple("📖\uFE0E", "Kur'an", Sayfa.KURAN),
            Triple("◎", "Zikir", Sayfa.ZIKIR),
            Triple("➤", "Kıble", Sayfa.KIBLE),
            Triple("⚙", "Ayarlar", Sayfa.AYAR)
        )
        val aktif = when (sayfa) {
            Sayfa.BILDIRIM, Sayfa.DINI, Sayfa.IZIN -> geriSayfa
            Sayfa.FIHRIST -> Sayfa.KURAN
            Sayfa.ANA_DUZEN -> Sayfa.VAKIT
            Sayfa.SURE, Sayfa.EZBER, Sayfa.EZBER_CALIS, Sayfa.DUA_EZBER, Sayfa.MAHREC, Sayfa.OGREN, Sayfa.DERS, Sayfa.HARF, Sayfa.KELIME -> Sayfa.KURAN
            else -> sayfa
        }
        val navResim = mapOf(Sayfa.VAKIT to R.drawable.nav_ana, Sayfa.KURAN to R.drawable.nav_kuran, Sayfa.TAKIP to R.drawable.nav_takip,
            Sayfa.ZIKIR to R.drawable.nav_zikir, Sayfa.KIBLE to R.drawable.nav_kible, Sayfa.AYAR to R.drawable.nav_ayar)
        for ((ikon, ad, hedef) in ogeler) {
            val secili = hedef == aktif
            val oge = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { if (hedef == Sayfa.VAKIT) seciliGun = LocalDate.now(); if (hedef == Sayfa.TAKIP) takipGun = LocalDate.now(); geriSayfa = Sayfa.VAKIT; goster(hedef) }
            }
            oge.addView(FrameLayout(this).apply {
                background = if (secili) yuvarlak(VURGU, dpf(16)) else null
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(navResim[hedef] ?: R.drawable.nav_ana)
                    setColorFilter(if (secili) VURGU_YAZI else YAZI2)
                    contentDescription = ad
                }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            }, LinearLayout.LayoutParams(dp(54), dp(36)))
            oge.addView(yazi(ad, 10.5f, if (secili) YAZI else YAZI2, secili).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            if (hedef == Sayfa.KURAN) tanitimHedef["kuran"] = oge
            altMenu.addView(oge, LinearLayout.LayoutParams(0, -2, 1f))
        }
        if (Ceviri.acik(this)) Ceviri.uygula(this, altMenu)
    }

    // ------------------------------------------------------------------ VAKİTLER (ANA SAYFA)

    private val IKONLAR = arrayOf("☾︎", "◒︎", "☀︎", "◔︎", "◓︎", "☽︎")

    private fun paylas() {
        HayirKapisi.gorev(this, "paylas")
        val v = Vakit.bugunIcin(this, seciliGun)
        val m = buildString {
            append("📍 ${ayar.konumAdi} • ${Takvim.uzunTarih(seciliGun)}\n")
            append("${Takvim.hicri(seciliGun, ayar.hicriFark)}\n\n")
            for (i in 0 until 6) append("${VakitHesap.ADLAR[i]}: ${Alarmlar.saat(v[i])}\n")
            append("\nEzan Vaktim uygulaması ile paylaşıldı")
        }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, imzali(m))
        }, "Vakitleri paylaş"))
    }

    /** Üstteki paylaş düğmesi: kısa tanıtım + Play Store bağlantısı */
    private fun uygulamayiPaylas() {
        HayirKapisi.gorev(this, "paylas")
        val m = "Ezan Vaktim: namaz vakitleri, ezan, kıble, Kur'an-ı Kerim, hatim ve daha fazlası. Reklamsız ve ücretsiz.\n" +
            "https://play.google.com/store/apps/details?id=com.serdar.ezanvakti"
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, m)
        }, "Uygulamayı paylaş"))
    }

    /** Simge düğmelerin ekran okuyucu (TalkBack) açıklamaları */
    private fun simgeAciklama(m: String): String? = when (m.trim().take(2).trim()) {
        "‹" -> "Geri / önceki"; "›" -> "Sonraki"; "⟲" -> "Baştan başla"; "✗" -> "Hatalar"
        "⏰" -> "Ezan ve alarmlar"; "⚙" -> "Ayarlar"; "▶" -> "Oynat"; "■" -> "Durdur"; "＋", "+" -> "Artır"; "−" -> "Azalt"
        "↻" -> "Yenile"; "⇪" -> "Paylaş"; "☆", "🔖" -> "Yer imi"; "◌" -> "Metni gizle"
        else -> if (m.startsWith("👁")) "Metni göster veya gizle" else if (m.startsWith("🎙")) "Mikrofon" else null
    }

    /** Sağdan açılan ana menü: tüm bölümler ızgara halinde */
    private fun anaMenu(arama: Boolean = false) {
        val d = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        val g = resources.displayMetrics.widthPixels
        val kokM = FrameLayout(this).apply { setBackgroundColor(0x66000000) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; isClickable = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.alt)).apply {
                cornerRadii = floatArrayOf(dpf(26), dpf(26), 0f, 0f, 0f, 0f, dpf(26), dpf(26)) }
        }
        fun kapat() { panel.animate().translationX(g.toFloat()).setDuration(200).withEndAction { d.dismiss() }.start(); kokM.animate().alpha(0f).setDuration(200).start() }
        fun git(f: () -> Unit) { d.dismiss(); f() }
        kokM.setOnClickListener { kapat() }
        // Başlık
        val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(40), dp(12), dp(12)) }
        bas.addView(ImageView(this).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND; clipToOutline = true; background = yuvarlak(KART, dpf(14)) },
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })
        val bs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bs.addView(yazi("Ezan Vaktim", 21f, YAZI, true))
        bs.addView(yazi("${kisaKonum()} · ${Takvim.hicri(LocalDate.now(), ayar.hicriFark)}", 12.5f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
        bas.addView(bs, LinearLayout.LayoutParams(0, -2, 1f))
        bas.addView(yazi("✕", 17f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(19), dp(1), CIZGI); setOnClickListener { kapat() } },
            LinearLayout.LayoutParams(dp(38), dp(38)))
        panel.addView(bas)
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(4), dp(14), dp(18)) }
        data class O(val ikon: String, val ad: String, val f: () -> Unit)
        val tumO = mutableListOf<O>()
        // Arama kutusu + sonuç listesi (yazılınca bölümlerin yerini alır)
        fun sade(x: String) = x.lowercase(java.util.Locale("tr")).map { c ->
            when (c) { 'â' -> 'a'; 'î', 'ı' -> 'i'; 'û' -> 'u'; 'ş' -> 's'; 'ç' -> 'c'; 'ğ' -> 'g'; 'ö' -> 'o'; 'ü' -> 'u'; else -> c } }.joinToString("")
        val normal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sonuc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val aramaKutu = android.widget.EditText(this).apply {
            hint = "Ara: Kıble, zikir, imsakiye…"; setHintTextColor(YAZI2); setTextColor(YAZI); textSize = 15f
            setSingleLine(true); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) {
                    val q = sade(e?.toString().orEmpty().trim())
                    sonuc.removeAllViews()
                    if (q.isEmpty()) { sonuc.visibility = View.GONE; normal.visibility = View.VISIBLE; return }
                    normal.visibility = View.GONE; sonuc.visibility = View.VISIBLE
                    val bulunan = tumO.filter { q in sade(it.ad) }
                    if (bulunan.isEmpty()) sonuc.addView(yazi("Sonuç bulunamadı", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 20))
                    for (o in bulunan) sonuc.addView(LinearLayout(this@MainActivity).apply {
                        gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(12), dp(10), dp(12), dp(10))
                        val res = bolumResmi(o.ad)
                        if (res != null) addView(bolumGorsel(res), LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
                        else addView(yazi(o.ikon, 18f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(12)) },
                            LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
                        addView(yazi(o.ad, 15f, YAZI, true))
                        setOnClickListener { git(o.f) }
                    }, lp(ust = 6))
                }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        }
        // Hesap: girişsizse Google ile giriş, girişliyse ad ve eşitleme durumu (dokununca Ayarlar)
        ic.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(12), dp(10), dp(12), dp(10))
            val girisli = Hesap.girisli(this@MainActivity)
            val ad = Hesap.ad(this@MainActivity).ifEmpty { Hesap.eposta(this@MainActivity) }
            addView(yazi(if (girisli) (ad.firstOrNull()?.uppercase() ?: "✓") else "G", 18f, if (girisli) VURGU_YAZI else VURGU, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(if (girisli) VURGU else (VURGU and 0x00FFFFFF) or 0x22000000, dpf(20)) },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
            val m = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            m.addView(yazi(if (girisli) ad else "Google ile giriş yap", 15f, YAZI, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            m.addView(yazi(if (girisli) "Verilerin eşitleniyor" else "Verilerin tüm telefonlarında aynı olsun", 12f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
            addView(m, LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi("›", 22f, YAZI2, true))
            setOnClickListener { if (girisli) git { goster(Sayfa.AYAR) } else git { googleGiris() } }
        }, lp(ust = 6))
        ic.addView(aramaKutu, lp(ust = 10))
        ic.addView(normal); ic.addView(sonuc)
        fun bolum(baslik: String, ogeler: List<O>) {
            tumO.addAll(ogeler)
            normal.addView(etiket(baslik), lp(ust = 14, alt = 8))
            ogeler.chunked(3).forEach { sira ->
                val r = LinearLayout(this)
                for (o in sira) {
                    val h = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(4), dp(10), dp(4), dp(10))
                        setOnClickListener { git(o.f) }
                    }
                    val res = bolumResmi(o.ad)
                    if (res != null) h.addView(bolumGorsel(res), LinearLayout.LayoutParams(dp(40), dp(40)))
                    else h.addView(yazi(o.ikon, 18f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(12)) },
                        LinearLayout.LayoutParams(dp(40), dp(40)))
                    h.addView(yazi(o.ad, 12f, YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 2; minLines = 2 }, lp(ust = 6))
                    r.addView(h, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
                }
                repeat(3 - sira.size) { r.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }) }
                normal.addView(r)
            }
        }
        if (ayar.cinsiyet == 2) bolum("Kadınlara Özel", listOf(
            O("🌸", "Kadınlara Özel") { altSayfa(Sayfa.KADIN_TAKVIM) },
        ))
        bolum("Kur'an", listOf(
            O("📖\uFE0E", "Kur'an-ı Kerîm") { goster(Sayfa.KURAN) },
            O("✓", "Okuma planı") { goster(Sayfa.KURAN); okumaPlaniPenceresi() },
            O("🕋", "Hatme katıl") { acikListe = null; altSayfa(Sayfa.HATIM_LISTE) },
            O("ا", "Kur'an Öğreniyorum") { altSayfa(Sayfa.OGREN) },
            O("🎙\uFE0E", "Ezber") { altSayfa(Sayfa.EZBER) },
            O("☾", "Uyumadan önce") { uyumadanOnce() }))
        bolum("Namaz", listOf(
            O("🧎\uFE0E", "Namaz Rehberi") { namazSecim = -1; altSayfa(Sayfa.NAMAZ) },
            O("✓", "Namaz Takibi") { goster(Sayfa.TAKIP) },
            O("➤", "Kıble") { goster(Sayfa.KIBLE) },
            O("🕌\uFE0E", "En yakın camiler") { camiAc() },
            O("▦", "İmsakiye") { imsakiyeAy = YearMonth.now(); altSayfa(Sayfa.IMSAKIYE) },
            O("⏰", "Ezan alarmları") { altSayfa(Sayfa.EZAN) },
            O("◷", "Vakit bildirimleri") { altSayfa(Sayfa.BILDIRIM) }))
        bolum("Günler", listOf(
            O("▦", "Takvim") { takvimAy = YearMonth.now(); takvimSecili = LocalDate.now(); altSayfa(Sayfa.TAKVIM) },
            O("☾", "Dini Günler") { altSayfa(Sayfa.DINI) },
            O("🌙", "Ramazan & Oruç") { ramazanKosesi() },
            O("⇄", "Tarih çevirici") { tarihCevirici() },
            O("✉", "Tebrik kartları") { altSayfa(Sayfa.TEBRIK) },
            O("🕌\uFE0E", "Cuma hutbesi") { altSayfa(Sayfa.HUTBE) },
            O("📣\uFE0E", "Duyurular") { altSayfa(Sayfa.DUYURULAR) }))
        bolum("Daha fazla", listOf(
            O("❁", "Dualar") { altSayfa(Sayfa.DUALAR) },
            O("☙", "Hadisler") { hadisKonu = null; altSayfa(Sayfa.HADISLER) },
            O("📚\uFE0E", "Kütüphane") { altSayfa(Sayfa.KUTUPHANE) },
            O("☪", "Esmâ-ül Hüsnâ") { altSayfa(Sayfa.ESMA) },
            O("◎", "Zikirmatik") { goster(Sayfa.ZIKIR) },
            O("🌧\uFE0E", "Hâlime göre") { halimeGore() },
            O("⚖", "Zekât ve fitre") { altSayfa(Sayfa.ZEKAT) },
            O("🕋", "Kutsal Mekânlar") { altSayfa(Sayfa.MEKANLAR) },
            O("▣", "Widget ekle") { altSayfa(Sayfa.WIDGET_EKLE) },
            O("✒\uFE0E", "Fıkıh & İlmihal") { fikihAc() },
            O("🏅", "Rozetlerim") { rozetlerSayfasi() }))
        // Alt satır: küçük ayar simgeleri
        val alt = LinearLayout(this).apply { setPadding(0, dp(18), 0, 0) }
        fun kucuk(ikon: String, ad: String, f: () -> Unit) { tumO.add(O(ikon, ad, f)); alt.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(6), 0, dp(6))
            addView(yazi(ikon, 18f, VURGU).apply { gravity = Gravity.CENTER })
            addView(yazi(ad, 10.5f, YAZI2).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 3))
            setOnClickListener { git(f) }
        }, LinearLayout.LayoutParams(0, -2, 1f)) }
        kucuk("⌖", "Konum") { konumSec() }
        kucuk("♪", "Hafız") { hafizSec { goster(Sayfa.VAKIT) } }
        kucuk("✓", "İzinler") { altSayfa(Sayfa.IZIN) }
        kucuk("⚙", "Ayarlar") { goster(Sayfa.AYAR) }
        kucuk("↗", "Paylaş") { paylas() }
        ic.addView(alt)
        ic.addView(yazi("Ezan Vaktim · ${surumBilgisi()}", 11.5f, YAZI2).apply { gravity = Gravity.CENTER; alpha = 0.8f }, lp(ust = 10))
        Ceviri.uygula(this, ic)
        panel.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(ic) }, LinearLayout.LayoutParams(-1, 0, 1f))
        kokM.addView(panel, FrameLayout.LayoutParams((g * 0.88f).toInt(), -1, Gravity.END))
        sistemBoslugu(panel, ust = false)
        d.setContentView(kokM)
        d.window?.setLayout(-1, -1)
        d.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        panel.translationX = g.toFloat(); kokM.alpha = 0f
        d.show()
        if (arama) aramaKutu.postDelayed({
            aramaKutu.requestFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(aramaKutu, 0)
        }, 300)
        panel.animate().translationX(0f).setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
        kokM.animate().alpha(1f).setDuration(200).start()
    }

    /** Yuvarlak geri / ileri butonu: ok yazı karakteri değil çizim, böylece daireye tam ortalı sığar. */
    private fun okDaire(renk: Int, zemin: android.graphics.drawable.Drawable?, aciklama: String?, sol: Boolean = true,
                        golge: Boolean = false, tikla: () -> Unit): View = ImageView(this).apply {
        background = zemin
        setImageDrawable(OkSimge(renk, sol, golge))
        scaleType = ImageView.ScaleType.FIT_XY
        contentDescription = aciklama
        setOnClickListener { tikla() }
    }

    private fun yuvarlakIkon(m: String, tikla: () -> Unit): View =
        if (m == "‹" || m == "›") okDaire(YAZI, yuvarlak(KART, dpf(22), dp(1), CIZGI), simgeAciklama(m), m == "‹", tikla = tikla)
        else yazi(m, 18f, YAZI, true).apply {
        gravity = Gravity.CENTER
        background = yuvarlak(KART, dpf(22), dp(1), CIZGI)
        contentDescription = simgeAciklama(m)
        setOnClickListener { tikla() }
    }

    /**
     * Hava durumu sayfası (tam ekran): anlık durum, bugün-yarın saatlik tahmin, 5 günlük tahmin. Veri: MGM.
     * Üst kısım havaya ve gündüz/geceye göre değişen gökyüzü (HavaEfekt), alt kısım ve kartlar seçili temanın
     * renklerinde; böylece sayfa uygulamanın geri kalanıyla aynı görünür.
     */
    private fun havaSayfasi(v: Hava.Veri) {
        val d = android.app.Dialog(this, android.R.style.Theme_NoTitleBar_Fullscreen)
        val t = tema
        val beyaz = Color.WHITE
        val beyaz2 = 0xE6FFFFFF.toInt()
        // Gündüz mü gece mi: bugünün güneş doğuşu ile akşam vakti arası gündüz
        val gece = runCatching {
            val vk = Vakit.bugunIcin(this); val su = System.currentTimeMillis()
            su < vk[1] || su >= vk[4]
        }.getOrDefault(java.time.LocalTime.now().hour !in 6..18)
        // "Animasyonları kaldır" açıksa efekt tek kare çizilir (pil dostu)
        val animYok = runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)

        // Gökyüzü üstündeki yazılar beyaz ve hafif gölgeli: açık gök renklerinde de okunur
        fun gokYazi(s: String, boy: Float, r: Int = beyaz, kalin: Boolean = false) =
            yazi(s, boy, r, kalin).apply { setShadowLayer(dpf(4), 0f, dpf(1), 0x50000000) }
        // Kartlar temanın kendi renklerinde
        fun kart(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(t.kart, dpf(20), dp(1), t.kartCizgi)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        val kok = FrameLayout(this)
        val kaydir = android.widget.ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val icerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(36), dp(16), dp(28)) }
        kaydir.addView(icerik)
        // Zemin + havaya göre hareketli efekt (güneş, hilal, bulut, yağmur, şimşek, kar, dolu, sis, rüzgâr)
        kok.addView(HavaEfekt(this, v.kod, gece, v.ruzgar, t, !animYok), FrameLayout.LayoutParams(-1, -1))
        kok.addView(kaydir, FrameLayout.LayoutParams(-1, -1))

        // Üst çubuk: geri, başlık, yenile
        fun daire(m: String, aciklama: String, tikla: () -> Unit) = gokYazi(m, 20f, beyaz, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(0x30FFFFFF, dpf(22), dp(1), 0x55FFFFFF)
            contentDescription = aciklama
            setOnClickListener { tikla() }
        }
        val baslik = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        baslik.addView(okDaire(beyaz, yuvarlak(0x30FFFFFF, dpf(22), dp(1), 0x55FFFFFF), "Geri", golge = true) { d.dismiss() },
            LinearLayout.LayoutParams(dp(44), dp(44)))
        baslik.addView(gokYazi("Hava Durumu", 20f, beyaz, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        baslik.addView(daire("⟳", "Yenile") {
            Hava.temizle(); d.dismiss()
            Hava.yukle(this) { y -> if (y != null) runOnUiThread { havaSayfasi(y) } }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        icerik.addView(baslik)

        // Şu an: doğrudan gökyüzünün üstünde, büyük sıcaklık
        val ust = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(16), 0, dp(18)) }
        // Konum: dokununca konum seçimi açılır
        ust.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = yuvarlak(0x2EFFFFFF, dpf(18), dp(1), 0x45FFFFFF)
            addView(gokYazi("📍 ${v.yer}", 15f, beyaz, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            addView(gokYazi("  ·  Konumu Değiştir", 12.5f, beyaz2).apply { maxLines = 1 })
            contentDescription = "Konum ${v.yer}, konumu değiştir"
            setOnClickListener { d.dismiss(); konumSec() }
        }, LinearLayout.LayoutParams(-2, -2))
        val sicakSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sicakSatir.addView(gokYazi(Hava.simge(v.kod), 50f), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
        sicakSatir.addView(gokYazi("${v.sicak}°", 76f, beyaz, true).apply { maxLines = 1 })
        ust.addView(sicakSatir, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) })
        ust.addView(gokYazi(Hava.ad(v.kod), 26f, beyaz, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
        if (v.enDusuk != null && v.enYuksek != null)
            ust.addView(gokYazi("En yüksek ${v.enYuksek}°   ·   En düşük ${v.enDusuk}°", 14f, beyaz2, true).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        icerik.addView(ust, lp())

        // Instagram: günlük hava yorumları
        val instaPembe = 0xFFE1306C.toInt()
        val insta = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = yuvarlak(t.kart, dpf(18), dp(2), instaPembe)
            setPadding(dp(12), dp(8), dp(10), dp(8))
        }
        // @bugunhavanasil logosu (yuvarlak)
        insta.addView(ImageView(this).apply {
            setImageResource(R.drawable.hava_insta_logo); scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND; clipToOutline = true
            contentDescription = "Bugün hava nasıl logosu"
        }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) })
        val instaKol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        instaKol.addView(yazi("Bugün hava nasıl?", 14f, t.yazi, true))
        instaKol.addView(yazi("@bugun.hava.nasil", 12f, t.yazi2))
        insta.addView(instaKol, LinearLayout.LayoutParams(0, -2, 1f))
        insta.addView(yazi("Takip et", 12.5f, beyaz, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(14), dp(7), dp(14), dp(7))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFF77737.toInt(), instaPembe, 0xFFC13584.toInt())).apply { cornerRadius = dpf(12) }
        })
        insta.setOnClickListener {
            val u = android.net.Uri.parse("https://www.instagram.com/bugun.hava.nasil")
            try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) { toast("Bağlantı açılamadı") }
        }
        insta.getChildAt(2).setOnClickListener { insta.performClick() }
        icerik.addView(insta, lp(ust = 4))

        // Ayrıntı kutuları: hissedilen, nem, rüzgâr yan yana
        val kutular = ArrayList<Pair<String, String>>()
        v.hissedilen?.let { kutular.add("🌡️ Hissedilen" to "$it°") }
        v.nem?.let { kutular.add("💧 Nem" to "%$it") }
        v.ruzgar?.let { kutular.add("🌬️ Rüzgâr" to "$it km/s") }
        if (kutular.isNotEmpty()) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            kutular.forEachIndexed { i, (ad, deger) ->
                r.addView(kart().apply {
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    addView(yazi(ad, 12f, t.yazi2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    addView(yazi(deger, 19f, t.yazi, true).apply { maxLines = 1 }, lp(ust = 4))
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(8) })
            }
            icerik.addView(r, lp(ust = 12))
        }

        // Saatlik tahmin: bugün ve yarın
        val saatler = if (v.saatTumu.isNotEmpty()) v.saatTumu else v.saatlik
        val bugunSaat = saatler.filter { it.gun == 0 }
        val yarinSaat = saatler.filter { it.gun == 1 }
        if (bugunSaat.isNotEmpty() || yarinSaat.isNotEmpty()) {
            val saatKart = kart()
            saatKart.addView(etiket("Saatlik durum"))
            listOf("Bugün" to bugunSaat, "Yarın" to yarinSaat).forEach { (ad, liste) ->
                if (liste.isEmpty()) return@forEach
                saatKart.addView(yazi(ad, 15f, t.yazi, true), lp(ust = 10))
                val sira = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
                for (h in liste) sira.addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(10), 0, dp(10), 0)
                    addView(yazi(h.saat, 12.5f, t.yazi2))
                    addView(yazi(Hava.simge(h.kod), 22f, t.yazi).apply { gravity = Gravity.CENTER }, lp(ust = 4))
                    addView(yazi("${h.sicak}°", 16f, t.yazi, true), lp(ust = 4))
                })
                val yatay = android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sira) }
                saatKart.addView(yatay)
            }
            icerik.addView(saatKart, lp(ust = 12))
        }

        // 5 günlük tahmin
        if (v.gunler.isNotEmpty()) {
            val gunAdlari = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
            val gunKart = kart()
            gunKart.addView(etiket("5 günlük tahmin"))
            val ilkBes = v.gunler.take(5)
            ilkBes.forEachIndexed { i, gn ->
                val tarih = LocalDate.now().plusDays(i.toLong())
                val gunEtiket = when (i) { 0 -> "Bugün"; 1 -> "Yarın"; else -> gunAdlari[tarih.dayOfWeek.value - 1] }
                gunKart.addView(LinearLayout(this@MainActivity).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(9), 0, dp(9))
                    val tarihKol = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                    tarihKol.addView(yazi(gunEtiket, 15f, t.yazi, true))
                    tarihKol.addView(yazi("${tarih.dayOfMonth} ${Takvim.AYLAR[tarih.monthValue - 1]}", 12f, t.yazi2))
                    addView(tarihKol, LinearLayout.LayoutParams(dp(96), -2))
                    addView(yazi(Hava.simge(gn.kod), 22f, t.yazi), LinearLayout.LayoutParams(dp(36), -2))
                    addView(yazi(Hava.ad(gn.kod), 13.5f, t.yazi2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi("${gn.dusuk ?: "–"}° / ${gn.yuksek ?: "–"}°", 15f, t.yazi, true))
                })
                if (i < ilkBes.size - 1) gunKart.addView(View(this@MainActivity).apply { setBackgroundColor(t.kartCizgi) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
            icerik.addView(gunKart, lp(ust = 12))
        }

        icerik.addView(yazi("Kaynak: Meteoroloji Genel Müdürlüğü", 11f, t.yazi2).apply { gravity = Gravity.CENTER }, lp(ust = 16))
        sistemBoslugu(kaydir)
        d.setContentView(kok)
        d.window?.setLayout(-1, -1)
        d.show()
    }

    private var tamZamanUyariKapali = false

    private class KesfetOge(val ikon: String, val ad: String, val alt: String, val f: () -> Unit)

    /** Keşfet kısayolları: ana sayfadaki kartlar ve vakitlerin altındaki kayan menü aynı listeyi kullanır */
    private fun kesfetOgeleri(): List<KesfetOge> {
        val l = ArrayList<KesfetOge>()
            l.add(KesfetOge("📖\uFE0E", "Kur'an", "114 sure · Mushaf") { goster(Sayfa.KURAN) })
            l.add(KesfetOge("🕋", "Hatme Katıl & Başlat", "Halka kur, cüz al") { acikListe = null; altSayfa(Sayfa.HATIM_LISTE) })
            l.add(KesfetOge("☾", "Ramazan & Oruç", "İftar sayacı, oruç takibi") { ramazanKosesi() })
            l.add(KesfetOge("❁", "Dualar", "Sabah-akşam, günlük") { altSayfa(Sayfa.DUALAR) })
            l.add(KesfetOge("✉", "Tebrik Kartları", "Cuma, kandil, bayram") { altSayfa(Sayfa.TEBRIK) })
            l.add(KesfetOge("🕌\uFE0E", "Cuma Hutbesi", "Bu haftanın ve önceki hutbeler") { altSayfa(Sayfa.HUTBE) })
            l.add(KesfetOge("📅\uFE0E", "Takvim", "Miladi, hicri ve dini günler") { takvimAy = YearMonth.now(); takvimSecili = LocalDate.now(); altSayfa(Sayfa.TAKVIM) })
            if (ayar.cinsiyet == 2) l.add(KesfetOge("🌸", "Kadınlara Özel", "Adet takvimi ve takip") { altSayfa(Sayfa.KADIN_TAKVIM) })
            l.add(KesfetOge("🎙\uFE0E", "Ezber", "Sesli oku, hatanı gör") { altSayfa(Sayfa.EZBER) })
            l.add(KesfetOge("☙", "Hadisler", "${Hadisler.LISTE.size} hadis, ${Hadisler.KONULAR.size} konu") { hadisKonu = null; altSayfa(Sayfa.HADISLER) })
            l.add(KesfetOge("📚\uFE0E", "Kütüphane", "İndir, internetsiz oku ve ara") { altSayfa(Sayfa.KUTUPHANE) })
            l.add(KesfetOge("◎", "Zikirmatik", "Tesbih ve hedefler") { goster(Sayfa.ZIKIR) })
            l.add(KesfetOge("☪", "Esmâ-ül Hüsnâ", "99 isim ve anlamları") { altSayfa(Sayfa.ESMA) })
            l.add(KesfetOge("🧎\uFE0E", "Namaz Rehberi", "Adım adım kılınış") { namazSecim = -1; altSayfa(Sayfa.NAMAZ) })
            l.add(KesfetOge("✓", "Namaz Takibi", "Kılınanlar ve kaza") { goster(Sayfa.TAKIP) })
            l.add(KesfetOge("🕋", "Kutsal Mekânlar", "360° gez, canlı izle") { altSayfa(Sayfa.MEKANLAR) })
            l.add(KesfetOge("🕌\uFE0E", "En yakın camiler", "Harita, mesafe ve yol tarifi") { camiAc() })
            l.add(KesfetOge("▣", "Widget ekle", "Vakitleri ana ekrana ekle") { altSayfa(Sayfa.WIDGET_EKLE) })
            l.add(KesfetOge("ا", "Kur'an Öğreniyorum", "Elif-Bâ, harften ayete") { altSayfa(Sayfa.OGREN) })
            l.add(KesfetOge("▦", "İmsakiye", "Aylık vakit tablosu") { imsakiyeAy = YearMonth.from(seciliGun); altSayfa(Sayfa.IMSAKIYE) })
            l.add(KesfetOge("☾", "Dini Günler", "Kandil ve bayramlar") { altSayfa(Sayfa.DINI) })
            l.add(KesfetOge("⚖", "Zekât", "Zekât ve fitre hesabı") { altSayfa(Sayfa.ZEKAT) })
            l.add(KesfetOge("➤", "Kıble", "Pusula ve kıble saati") { goster(Sayfa.KIBLE) })
            l.add(KesfetOge("✒\uFE0E", "Fıkıh & İlmihal", "Fıkıhtan Bir Mesele kanalı") { fikihAc() })
        return l
    }

    /** Kayan menü öğesi: yuvarlak görsel + kısa ad */
    private fun kayanOge(o: KesfetOge): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(3), dp(2), dp(3), dp(2))
        val daire = FrameLayout(this@MainActivity).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(KART); setStroke(dp(2), VURGU) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND; clipToOutline = true
            if (!tema.koyu) elevation = dpf(2)
            tema.vurgu2?.let { v2 -> foreground = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), v2) } }
            val resim = bolumResmi(o.ad)
            if (resim != null) addView(ImageView(this@MainActivity).apply { setImageResource(resim); scaleType = ImageView.ScaleType.CENTER_CROP },
                FrameLayout.LayoutParams(-1, -1))
            else addView(yazi(o.ikon, 22f, VURGU, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
        }
        addView(daire, LinearLayout.LayoutParams(dp(58), dp(58)).apply { topMargin = dp(2) })
        addView(yazi(o.ad, 11f, YAZI, true).apply {
            gravity = Gravity.CENTER; maxLines = 2; setLineSpacing(0f, 0.95f)
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        setOnClickListener { o.f() }
    }

    /** Vakitlerin altında kendiliğinden yavaşça kayan, elle de kaydırılabilen yuvarlak kısayol menüsü */
    private fun kayanMenu(): View {
        val ogeler = kesfetOgeleri()
        val sira = LinearLayout(this)
        // Sonsuz döngü için liste iki kez eklenir; yarıya gelince başa sarılır
        repeat(2) { for (o in ogeler) sira.addView(kayanOge(o), LinearLayout.LayoutParams(dp(76), -2)) }
        val sv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            addView(sira, ViewGroup.LayoutParams(-2, -2))
        }
        // "Animasyonları kaldır" erişilebilirlik ayarı açıksa kendiliğinden kaymaz (elle kaydırılır)
        val animYok = runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
        if (animYok) return sv
        var bekle = 0L
        var konum = 0f
        var sonKare = 0L
        val hiz = 28f * resources.displayMetrics.density   // px / sn
        // Dokununca (parmak basar basmaz) durur, bıraktıktan 3 sn sonra devam eder
        sv.setOnTouchListener { _, _ -> bekle = android.os.SystemClock.uptimeMillis() + 3000; false }
        val adim = object : Runnable {
            override fun run() {
                if (!sv.isAttachedToWindow) return
                val simdi = android.os.SystemClock.uptimeMillis()
                val dt = if (sonKare == 0L) 0f else ((simdi - sonKare).coerceAtMost(50L)) / 1000f
                sonKare = simdi
                val yarim = sira.width / 2
                // Uygulama arka plandayken ya da menü ekranda görünmüyorken boşuna çalışmaz
                val gorunur = onPlanda && sv.getLocalVisibleRect(android.graphics.Rect())
                if (yarim > 0 && gorunur) {
                    if (simdi < bekle) {
                        if (sv.scrollX >= yarim) sv.scrollTo(sv.scrollX - yarim, 0)
                        konum = sv.scrollX.toFloat()
                    } else {
                        konum += hiz * dt
                        if (konum >= yarim) konum -= yarim
                        sv.scrollTo(konum.toInt(), 0)
                    }
                    sv.postOnAnimation(this)
                } else { sonKare = 0L; sv.postDelayed(this, 500) }
            }
        }
        sv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { sv.removeCallbacks(adim); sonKare = 0L; sv.postDelayed(adim, 800) }
            override fun onViewDetachedFromWindow(v: View) { sv.removeCallbacks(adim) }
        })
        return sv
    }

    private fun anaSayfa(): View {
        val k = kolon()
        // Koyu üst bölümlü tema (yumuşak görünüm): üst kısım koyu kutuda, renkleri basTema'dan
        val govdeTema = tema
        val basModu = tema.basKutu != null
        val basKutu = if (basModu) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(16)) } else k
        if (basModu) tema = Temalar.basTema(govdeTema)
        val bugun = LocalDate.now()
        val vakitler = Vakit.bugunIcin(this, seciliGun)
        val durum = Vakit.durum(this)
        cizilenVakit = durum.simdikiIndex
        cizilenGun = bugun
        val bugunMu = seciliGun == bugun

        // Üst bölüm: selam, konum, tarih; sağda ezan alarmı ve paylaş
        val saat = java.time.LocalTime.now().hour
        val selam = when (saat) { in 4..10 -> "Hayırlı sabahlar"; in 11..15 -> "Hayırlı günler"; in 16..19 -> "Hayırlı akşamlar"; else -> "Hayırlı geceler" }
        val ust = LinearLayout(this).apply { gravity = Gravity.TOP }
        val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setOnClickListener { konumSec() } }
        tanitimHedef.clear(); tanitimHedef["konum"] = sol
        sol.addView(yazi(selam, 15f, VURGU, true))
        sol.addView(yazi(kisaKonum() + " ⌄", 24f, YAZI, true).apply {
            setTag(R.id.ceviri_son, text.toString())
            setSingleLine(true); ellipsize = android.text.TextUtils.TruncateAt.END
            setAutoSizeTextTypeUniformWithConfiguration(14, 24, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(4) })
        val h = Takvim.hicri(seciliGun, ayar.hicriFark)

        ust.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
        // Paylaş / Bildirim / Widget / Menü (arama menünün içinde): hazır simgeler temanın renklerine boyanır (UstIkon)
        fun ustIkon(res: Int) = ImageView(this).apply { setImageBitmap(UstIkon.al(this@MainActivity, res, tema)); scaleType = ImageView.ScaleType.FIT_CENTER }
        // Paylaş: uygulamanın Play Store bağlantısını paylaşır
        ust.addView(ustIkon(R.drawable.ust_ikon_paylas).apply { contentDescription = "Uygulamayı paylaş"; setOnClickListener { uygulamayiPaylas() } },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginStart = dp(4) })
        ust.addView(FrameLayout(this).apply {
            addView(ustIkon(R.drawable.ust_ikon_duyuru), FrameLayout.LayoutParams(-1, -1))
            contentDescription = "Bildirimler ve alarm ayarları"
            setOnClickListener { bildirimPaneli() }
            // Okunmamış duyuru / yeni sürüm rozeti
            // Okunmamış bildirim sayısı simgenin hemen altında (1, 2, …)
            val sayi = Duyurular.okunmamis(this@MainActivity)
            clipChildren = false
            if (sayi > 0) addView(yazi(if (sayi > 99) "99+" else "$sayi", 10f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER; setPadding(dp(5), 0, dp(5), 0); minWidth = dp(18)
                background = yuvarlak(Color.parseColor("#D64545"), dpf(9), dp(1), Color.WHITE)
                translationY = dpf(11)
                contentDescription = "$sayi okunmamış bildirim"
                // Dikkat çeksin: kısa bir zıplama
                scaleX = 0.4f; scaleY = 0.4f
                animate().scaleX(1f).scaleY(1f).setDuration(350).setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
            }, FrameLayout.LayoutParams(-2, dp(18), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(6); marginStart = dp(6) })
        ust.clipChildren = false; ust.clipToPadding = false
        // Ana ekran sayacı (widget) ekle; dil seçimi Ayarlar'ın en üstünde
        ust.addView(ustIkon(R.drawable.ust_ikon_widget).apply { contentDescription = "Ana ekran sayacı ekle"; setOnClickListener { altSayfa(Sayfa.WIDGET_EKLE) } },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(6) })
        ust.addView(ustIkon(R.drawable.ust_ikon_menu).apply {
            contentDescription = "Menü"
            setOnClickListener { anaMenu() }
            tanitimHedef["menu"] = this
        }, LinearLayout.LayoutParams(dp(40), dp(40)))
        basKutu.addView(ust)
        val tarihSatiri = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        tarihSatiri.addView(yazi("${seciliGun.dayOfMonth} ${Takvim.AYLAR[seciliGun.monthValue - 1]} ${seciliGun.year}  •  $h", 13.5f, YAZI2).apply {
            maxLines = 1; setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }, LinearLayout.LayoutParams(0, -1, 1f))
        val havaYazi = yazi("", 13.5f, YAZI, true).apply { maxLines = 1; visibility = View.GONE; setPadding(dp(10), 0, 0, 0) }
        tarihSatiri.addView(havaYazi, LinearLayout.LayoutParams(-2, -1))
        fun havaGoster(v: Hava.Veri) {
            havaYazi.text = "${Hava.simge(v.kod)} ${v.sicak}° · ${Hava.ad(v.kod)}"
            havaYazi.visibility = View.VISIBLE
            havaYazi.setOnClickListener { havaIpucuKapat(1000); havaSayfasi(v) }
            havaIpucuBekle(havaYazi)
        }
        Hava.onbellek(this)?.let { havaGoster(it) } ?: Hava.yukle(this) { v ->
            if (v != null) runOnUiThread { if (havaYazi.isAttachedToWindow) havaGoster(v) }
        }
        basKutu.addView(tarihSatiri, LinearLayout.LayoutParams(-1, dp(22)).apply { topMargin = dp(2); bottomMargin = dp(6) })

        // 7 günlük şerit
        val serit = LinearLayout(this).apply {
            background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (i in -3..3) {
            val g = bugun.plusDays(i.toLong())
            val secili = g == seciliGun
            val hucre = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(0, dp(5), 0, dp(5))
                if (secili) background = yuvarlak(VURGU, dpf(14))
                setOnClickListener { seciliGun = g; goster(Sayfa.VAKIT) }
            }
            val renk = if (secili) VURGU_YAZI else YAZI
            hucre.addView(yazi(Takvim.GUNLER_KISA[g.dayOfWeek.value - 1], 11f, if (secili) VURGU_YAZI else YAZI2).apply { gravity = Gravity.CENTER })
            hucre.addView(yazi(g.dayOfMonth.toString(), 16f, renk, true).apply { gravity = Gravity.CENTER }, lp(ust = 1))
            if (g == bugun && !secili) hucre.addView(View(this).apply { background = yuvarlak(VURGU, dpf(3)) },
                LinearLayout.LayoutParams(dp(5), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(3) })
            serit.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f))
        }
        basKutu.addView(serit, lp(alt = 2))

        // Geri sayım halkası
        val halkaKutu = FrameLayout(this)
        halka = HalkaView(this, tema)
        // Fotoğraflı temada sayaç yazısı fotoğrafın üstünde kalmasın: kart renginde dolu daire
        if (tema.resim != null || basModu) halkaKutu.addView(View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(KART) }
        }, FrameLayout.LayoutParams(dp(180), dp(180), Gravity.CENTER))
        halkaKutu.addView(halka, FrameLayout.LayoutParams(dp(196), dp(196), Gravity.CENTER))
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        sayacEtiket = yazi("", 13f, YAZI2).apply { gravity = Gravity.CENTER; maxLines = 1; setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP) }
        sayacRenk = YAZI
        sayacYazi = yazi("", 50f, YAZI, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(22, 40, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            typeface = yaziCokKalin
            fontFeatureSettings = "tnum"
        }
        sayacAlt = yazi("", 12f, VURGU, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(12))
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }
        ic.addView(sayacEtiket, LinearLayout.LayoutParams(dp(130), dp(18)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        ic.addView(sayacYazi, LinearLayout.LayoutParams(dp(150), dp(50)).apply { topMargin = dp(1); gravity = Gravity.CENTER_HORIZONTAL })
        ic.addView(sayacAlt, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4); gravity = Gravity.CENTER_HORIZONTAL })
        halkaKutu.addView(ic, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        // Kıble düğmesi: halkanın sağ üstünde
        halkaKutu.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1F000000, dpf(18), dp(1), (VURGU and 0x00FFFFFF) or 0xCC000000.toInt())
            addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.ust_ok); setColorFilter(VURGU) }, LinearLayout.LayoutParams(dp(18), dp(18)))
            addView(yazi("Kıble", 9.5f, YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false }, lp(ust = 2))
            contentDescription = "Kıble pusulası"
            setOnClickListener { goster(Sayfa.KIBLE) }
        }, FrameLayout.LayoutParams(dp(48), dp(44), Gravity.TOP or Gravity.END).apply { topMargin = dp(10); marginEnd = dp(2) })
        // Sağa kaydırınca: günün zamanları (İşrak, Kuşluk, Evvâbîn, gece bölümleri, Seher)
        val ustKaydir = SayfaliKaydirici(this, Long.MAX_VALUE / 4, 0.5f, degisken = true)
        tanitimHedef["sayac"] = ustKaydir
        ustKaydir.ekle(FrameLayout(this).apply { addView(halkaKutu, FrameLayout.LayoutParams(-1, dp(200), Gravity.CENTER)) })
        ustKaydir.ekle(gunZamanlari(vakitler, bugunMu))
        // Cami fotoğraflı görünümler (aynı adlı widget'ların tasarımı)
        fotoGorunumler = listOf(FotoVakit.MINARELER, FotoVakit.HILAL).map { FotoVakitView(this, it) }
        fotoGorunumler.forEach { ustKaydir.ekle(it) }
        val fotolar = fotoGorunumler
        fun fotoKur() {
            val cevir: ((String) -> String)? = if (!Ceviri.acik(this)) null else { s -> Ceviri.t(this, s) { fotoKur() } }
            val v = YeniWidgetlar.veri(durum, ayar, ayar.konumAdi.replace(" (Konumum)", ""), if (bugunMu) null else seciliGun, if (bugunMu) null else vakitler, cevir)
            fotolar.forEach { it.kur(v) }
        }
        fotoKur()
        ustKaydir.kaydi = { fotolar.forEach { it.hazirla() } }
        // Son kalınan görünümle açılır
        ustKaydir.basla(FotoVakit.SIRA.indexOf(ayar.anaGorunum).coerceAtLeast(0))
        basKutu.addView(ustKaydir, LinearLayout.LayoutParams(-1, -2))
        // Sekmeler: başka sayfalar olduğunu açıkça gösterir, dokununca geçer
        val sekmeler = LinearLayout(this).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(20), dp(1), CIZGI); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        // Renkler şimdiden alınır: sekme sonradan değişince de üst bölümün renkleriyle çizilsin
        val sVurgu = VURGU; val sVurguYazi = VURGU_YAZI; val sYazi2 = YAZI2
        // Dar ekranda ya da büyük yazıda sekmeler satıra sığsın diye adlar kısalır
        val sekmeAlani = resources.displayMetrics.widthPixels - dp(if (basModu) 64 else 32) - dp(8) - 2 * dp(40)
        val sekmeAdlari = listOf(listOf("⏱  Vakit sayacı", "☾  Günün zamanları"), listOf("⏱  Sayaç", "☾  Zamanlar"), listOf("⏱", "☾")).let { l ->
            l.firstOrNull { ikisi -> ikisi.sumOf { ad -> (yazi(Ceviri.t(this, ad), 13f, sYazi2, true).let { it.paint.measureText(it.text.toString()) } + dp(24)).toInt() + 1 } <= sekmeAlani } ?: l.last()
        }
        fun sekmeCiz(s: Int) {
            sekmeler.removeAllViews()
            sekmeAdlari.forEachIndexed { i, ad ->
                sekmeler.addView(yazi(ad, 13f, if (i == s) sVurguYazi else sYazi2, i == s).apply {
                    gravity = Gravity.CENTER; setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = if (i == s) yuvarlak(sVurgu, dpf(16)) else null
                    if (sekmeAdlari[0].length < 3) contentDescription = if (i == 0) "Vakit sayacı" else "Günün zamanları"
                    setOnClickListener { ustKaydir.git(i) }
                })
            }
            // Fotoğraflı görünümler: küçük yuvarlak resim, seçilince çevresi boyanır
            fotolar.forEachIndexed { j, _ ->
                val i = 2 + j
                sekmeler.addView(FrameLayout(this).apply {
                    addView(ImageView(this@MainActivity).apply {
                        setImageBitmap(FotoVakit.kucuk(this@MainActivity, j == 0, dp(26)))
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                        if (i == s) background = yuvarlak(sVurgu, dpf(16))
                    }, FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER))
                    contentDescription = if (j == 0) "Işıklı minareler" else "Hilal ve cami"
                    isSelected = i == s
                    setOnClickListener { ustKaydir.git(i) }
                }, LinearLayout.LayoutParams(dp(40), dp(32)))
            }
        }
        sekmeCiz(ustKaydir.sayfa)
        ustKaydir.sayfaDegisti = { i -> sekmeCiz(i); FotoVakit.SIRA.getOrNull(i)?.let { if (it != ayar.anaGorunum) ayar.anaGorunum = it } }
        basKutu.addView(sekmeler, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(0); bottomMargin = dp(6) })
        // Koyu üst bölüm: yuvarlak köşeli kutu; gövde renklerine geri dönülür
        if (basModu) {
            tema = govdeTema
            basKutu.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, govdeTema.basKutu!!).apply { cornerRadius = dpf(26) }
            basKutu.setPadding(dp(16), dp(14), dp(16), dp(16))
            basKutu.elevation = dpf(6)
            k.addView(basKutu, 0, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
        // İlk 3 açılışta: çember hafifçe kayıp ikinci sayfayı gösterir, bir ipucu belirir
        if (bugunMu) {
            val ip = getSharedPreferences("ipuclari", MODE_PRIVATE); val n = ip.getInt("gunZamani", 0)
            if (n < 3 && !ipucuGosterildi && ustKaydir.sayfa == 0 && tanitimGoruldu("ana")) {
                kaydirIpucuBitis = SystemClock.uptimeMillis() + 7000
                ipucuGosterildi = true; ip.edit().putInt("gunZamani", n + 1).apply()
                val balon = yazi("Kaydır →  İşrak, Kuşluk, Teheccüd ve Seher vakitleri", 12.5f, VURGU_YAZI, true).apply {
                    gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(14)); setPadding(dp(14), dp(8), dp(14), dp(8)); alpha = 0f
                }
                k.addView(balon, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) })
                handler.postDelayed({
                    if (!ustKaydir.isAttachedToWindow || ustKaydir.sayfa != 0) return@postDelayed
                    balon.animate().alpha(1f).setDuration(300).start()
                    ustKaydir.smoothScrollTo((ustKaydir.width * 0.32f).toInt(), 0)
                    handler.postDelayed({ if (ustKaydir.sayfa == 0) ustKaydir.smoothScrollTo(0, 0) }, 900)
                    handler.postDelayed({ balon.animate().alpha(0f).setDuration(400).withEndAction { balon.visibility = View.GONE }.start() }, 5000)
                }, 1200)
            }
        }

        // Bölümler: sırası ve görünürlüğü "Ana sayfayı düzenle" ekranından gelir
        ramazanYazi = null
        cizilenKerahat = if (bugunMu) kerahatIndex(vakitler, System.currentTimeMillis()) else -1
        val izinKutu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var reklamKonuldu = false
        fun reklamKoy() { if (!reklamKonuldu) { reklamKonuldu = true; k.addView(reklamAlani("kesfet")) } }
        val bolum = HashMap<String, () -> Unit>()
        bolum["ramazan"] = {
            // Ramazan'da iftar / sahur kartı (kalan süre sayaçla her saniye güncellenir)
            if (bugunMu && Oruc.ramazanMi(this)) {
                val simdi = System.currentTimeMillis()
                val (etk, hedef) = when {
                    simdi < vakitler[0] -> "Sahura kalan" to vakitler[0]
                    simdi < vakitler[4] -> "İftara kalan" to vakitler[4]
                    else -> "Ramazan'ın ${Oruc.ramazanGunu(this)}. günü · Sahur" to Vakit.bugunIcin(this, LocalDate.now().plusDays(1))[0]
                }
                k.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#B4561E"), Color.parseColor("#7A3414"))).apply { cornerRadius = dpf(20) }
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                    addView(yazi("🌙", 26f, Color.WHITE).apply { setPadding(0, 0, dp(12), 0) })
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(yazi(etk, 12.5f, Color.parseColor("#FFE2B8"), true))
                        addView(yazi(WidgetGuncelle.kalanKisa(hedef - simdi) + "  ·  " + Alarmlar.saat(hedef), 19f, Color.WHITE, true).also {
                            ramazanYazi = it; ramazanHedef = hedef }, lp(ust = 2))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi("›", 22f, Color.WHITE, true))
                    setOnClickListener { ramazanKosesi() }
                }, lp(alt = 12))
            }
        }
        bolum["kerahat"] = {
            // Kerahat vakti uyarısı (başlayınca/bitince sayaç sayfayı yeniler)
            if (bugunMu) {
                val araliklar = kerahatAraliklari(vakitler)
                val simdi = System.currentTimeMillis()
                araliklar.firstOrNull { simdi in it.first until it.second }?.let { (b, e) ->
                    k.addView(yazi("⚠  Kerahat vakti: ${Alarmlar.saat(b)} – ${Alarmlar.saat(e)}\nBu sürede namaz kılmak mekruhtur.", 13.5f, UYARI, true).apply {
                        gravity = Gravity.CENTER
                        background = yuvarlak((UYARI and 0x00FFFFFF) or 0x22000000, dpf(14), dp(1), UYARI)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }, lp(alt = 12))
                }
            }
        }
        bolum["vakitler"] = {
            // Bugünün vakitleri: altı vakit tek satırda, sade bir şerit
            val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            bas.addView(yazi(if (bugunMu) "Bugünün Vakitleri" else "Vakitler", 15f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            bas.addView(yazi("İmsakiye ›", 13f, VURGU, true).apply { setOnClickListener { imsakiyeAy = YearMonth.from(seciliGun); altSayfa(Sayfa.IMSAKIYE) } })
            k.addView(bas, lp(ust = 2, alt = 6))
            val serit = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
                setPadding(dp(4), dp(4), dp(4), dp(4))
                if (!tema.koyu) elevation = dpf(2)
            }
            val sariCizgi = Color.parseColor("#DFC98A")
            for (i in 0 until 6) {
                val aktif = bugunMu && durum.simdikiIndex == i
                val siradaki = bugunMu && durum.sonrakiIndex == i && !aktif
                val adRenk = when { aktif -> VURGU_YAZI; siradaki && tema.vurgu2 != null -> Color.parseColor("#8A6514"); siradaki -> VURGU; else -> YAZI2 }
                val saatRenk = if (aktif) VURGU_YAZI else YAZI
                val hucre = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(2), dp(7), dp(2), dp(7))
                    background = when {
                        aktif -> yuvarlak(VURGU, dpf(14))
                        siradaki -> yuvarlak(Color.TRANSPARENT, dpf(14), dp(1) + dp(1) / 2, if (tema.vurgu2 != null) sariCizgi else VURGU)
                        else -> null
                    }
                    contentDescription = "${VakitHesap.ADLAR[i]} ${Alarmlar.saat(vakitler[i])}" +
                        (if (aktif) ", şimdi" else if (siradaki) ", sıradaki" else "")
                }
                if (aktif && tema.resim == null) {
                    // içinde bulunulan vakit yavaşça nefes alır (fotoğraflı temada zemin opak kalır)
                    val bg = hucre.background
                    val anim = android.animation.ValueAnimator.ofInt(255, 150).apply {
                        duration = 1300; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.REVERSE
                        addUpdateListener { bg.alpha = it.animatedValue as Int }
                    }
                    hucre.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) { anim.start() }
                        override fun onViewDetachedFromWindow(v: View) { anim.cancel() }
                    })
                }
                // Büyük yazıda dar ekranda taşmasın: yazı kendi kutusuna sığacak kadar küçülür
                fun sigdir(t: TextView) = t.apply {
                    maxLines = 1; gravity = Gravity.CENTER_HORIZONTAL
                    val enAz = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 8f, resources.displayMetrics).toInt()
                    setAutoSizeTextTypeUniformWithConfiguration(enAz, maxOf(enAz + 1, textSize.toInt()), 1, android.util.TypedValue.COMPLEX_UNIT_PX)
                }
                hucre.addView(sigdir(yazi(VakitHesap.ADLAR[i], 10.5f, adRenk, aktif || siradaki)), LinearLayout.LayoutParams(-1, -2))
                hucre.addView(sigdir(yazi(Alarmlar.saat(vakitler[i]), 15f, saatRenk, true).apply { fontFeatureSettings = "tnum" }),
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
                serit.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i < 5) marginEnd = dp(2) })
            }
            k.addView(serit, lp(alt = 10))
        }
        bolum["kisayol"] = {
            // Keşfet kısayolları: vakitlerin altında kendiliğinden kayan yuvarlak menü
            if (bugunMu) k.addView(kayanMenu(), lp(ust = 2, alt = 10))
        }
        bolum["namaz"] = {
            // Bugünün namazları (takip)
            if (bugunMu) k.addView(bugunNamazlari(durum, vakitler).also { tanitimHedef["namaz"] = it }, lp(ust = 4, alt = 12))
        }
        bolum["hayir"] = {
            // Hayır Kapısı · Bir Nefes
            if (bugunMu) k.addView(hayirKapisiKarti().also { tanitimHedef["hayir"] = it }, lp(ust = 4, alt = 12))
        }
        bolum["kuran"] = {
            // Kur'an: kaldığınız yerden devam (tek satırlık sade kart, dokununca açılır)
            val ks = ayar.kaldigiSayfa
            val sf = maxOf(ks, 1)
            val ust = when {
                OkumaPlani.bugunTamam(this) -> "✓ Bugünkü okuman tamam"
                OkumaPlani.aktif(this) -> "Okuma planı · ${OkumaPlani.bugun(this)}/${OkumaPlani.hedef(this)} sayfa"
                ks > 0 -> "Kaldığın yerden devam et"
                else -> "Kur'ân okumaya başla" }
            val sure = "${Kuran.sureler[Mushaf.sureOf(sf) - 1].ad} Sûresi · Cüz ${Mushaf.cuzOf(sf)} · s. $sf"
            k.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(KART, dpf(20), dp(1), CIZGI)
                if (!tema.koyu) elevation = dpf(2)
                setPadding(dp(12), dp(10), dp(14), dp(10))
                contentDescription = "$ust, $sure"
                addView(bolumGorsel(R.drawable.bolum_kuran), LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) })
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(yazi(ust, 12f, VURGU, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    addView(yazi(sure, 15f, YAZI, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(yazi(if (ks > 0) "Devam ›" else "Başla ›", 14f, VURGU, true).apply { setPadding(dp(10), 0, 0, 0) })
                setOnClickListener { okuAc(sf) }
            }, lp(ust = 2, alt = 12))
        }
        bolum["gunluk"] = {
            // Günün ayeti, duası, esması: kendiliğinden kayan kartlar
            val kaydirici = SayfaliKaydirici(this, degisken = true)
            val noktalar = LinearLayout(this).apply { gravity = Gravity.CENTER }
            fun sayfaEkle(v: View) {
                (v.layoutParams as? LinearLayout.LayoutParams)?.setMargins(0, 0, 0, 0)
                kaydirici.ekle(FrameLayout(this).apply { setPadding(dp(3), 0, dp(3), dp(4)); addView(v, FrameLayout.LayoutParams(-1, -1)) })
            }
            // Günlük ayet
            val ga = kart(16)
            ga.addView(yazi("Günlük ayet", 19f, YAZI, true))
            val gaAlt = yazi("Yükleniyor…", 13f, YAZI2)
            ga.addView(gaAlt, lp(ust = 3))
            val gaIc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            ga.addView(gaIc)
            sayfaEkle(ga)
            Thread {
                val ay = Mushaf.gununAyeti(applicationContext)
                runOnUiThread {
                    if (sayfa != Sayfa.VAKIT) return@runOnUiThread
                    if (ay == null) { gaAlt.text = "Günlük ayet için internet bağlantısı gerekli"; return@runOnUiThread }
                    val ad = Kuran.sureler[ay.sure - 1].ad
                    gaAlt.text = "$ad Sûresi · ${ay.ayet}. Ayet"
                    // uzun ayetler kartı (ve kayan şeridi) uzatmasın: kısaltılır, tamamı ayrı pencerede
                    gaIc.addView(TextView(this).apply {
                        text = ay.arapca; typeface = trHat; textSize = 20f; setTextColor(YAZI)
                        textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(10), 1f)
                        maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                    }, lp(ust = 12))
                    gaIc.addView(yazi(ay.meal, 15f, YAZI).apply { setLineSpacing(dpf(3), 1f); maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 10))
                    if (ay.arapca.length > 90 || ay.meal.length > 140) gaIc.addView(yazi("… Devamını oku ›", 13.5f, VURGU, true).apply {
                        setPadding(0, dp(6), 0, 0)
                        setOnClickListener {
                            val ic = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), dp(10)) }
                            ic.addView(TextView(this@MainActivity).apply { text = ay.arapca; typeface = trHat; textSize = 22f; setTextColor(YAZI); textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(8), 1f) })
                            ic.addView(yazi(ay.meal, 15f, YAZI).apply { setLineSpacing(dpf(3), 1f) }, lp(ust = 12))
                            AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("$ad Sûresi, ${ay.ayet}. ayet")
                                .setView(ScrollView(this@MainActivity).apply { addView(ic) }).setPositiveButton("Kapat", null).show()
                        }
                    }, lp(ust = 4))
                    gaIc.addView(paylasSatiri { hikayeGoster("GÜNLÜK AYET", ay.meal, ay.arapca, null, "$ad Sûresi, ${ay.ayet}. ayet") }, lp(ust = 12))
                }
            }.start()

            // Günün hadisi
            sayfaEkle(hadisKarti(Hadisler.gunun(seciliGun)))
            // Günün duası
            sayfaEkle(duaKarti(Dualar.gunun(seciliGun), "Günün Duası", kisa = true))
            // Günlük esma
            sayfaEkle(esmaKarti(Esmalar.gunun(esmaKaydir)))
            // Cuma sünnetleri
            if (seciliGun.dayOfWeek == DayOfWeek.FRIDAY) sayfaEkle(cumaKarti(kisa = true))
            k.addView(kaydirici, lp(-1, -2))
            for (i in 0 until kaydirici.ic.childCount) noktalar.addView(View(this), LinearLayout.LayoutParams(dp(7), dp(7)).apply { setMargins(dp(3), 0, dp(3), 0) })
            fun noktaBoya(sec: Int) {
                for (i in 0 until noktalar.childCount) {
                    val n = noktalar.getChildAt(i)
                    n.background = yuvarlak(if (i == sec) VURGU else (YAZI2 and 0x00FFFFFF) or 0x66000000, dpf(4))
                    n.layoutParams.width = if (i == sec) dp(20) else dp(7); n.requestLayout()
                }
            }
            noktaBoya(0)
            kaydirici.sayfaDegisti = { noktaBoya(it) }
            k.addView(noktalar, lp(ust = 6, alt = 12))
        }
        bolum["kadin"] = {
            // Kadınlara özel kısayolu (yalnız kadın cinsiyeti)
            if (ayar.cinsiyet == 2) k.addView(menuSatiri("🌸", "Kadınlara Özel", "Adet takvimi, nifas ve Ramazan kaza takibi") { altSayfa(Sayfa.KADIN_TAKVIM) }.apply { layoutParams = lp(ust = 2, alt = 10) })
        }
        bolum["tebrik"] = {
            // Tebrik kartları kısayolu
            k.addView(menuSatiri("✉", "Tebrik Kartları", "Cuma, kandil ve bayramlarda sevdiklerinize kart gönderin") { altSayfa(Sayfa.TEBRIK) }.apply { layoutParams = lp(ust = 2, alt = 10) })
        }
        bolum["uyku"] = {
            // Uyumadan önce kısayolu
            k.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(KART, dpf(20), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(14), dp(12))
                addView(bolumGorsel(R.drawable.bolum_uyku), LinearLayout.LayoutParams(dp(54), dp(54)))
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0)
                    addView(yazi("Uyumadan Önce", 16f, YAZI, true))
                    addView(yazi("Mülk, Âyetü'l-Kürsî ve son üç sûre · Gâmidî", 12.5f, YAZI2), lp(ust = 2))
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(yazi("›", 22f, YAZI2))
                setOnClickListener { uyumadanOnce() }
            }, lp(ust = 2, alt = 10))
        }
        bolum["kesfet"] = {
            // Keşfet: diğer bölümlere kısayol kartları (yatay kaydırılır)
            val kb = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
            kb.addView(yazi("Keşfet", 21f, YAZI, true).apply { typeface = yaziBaslik })
            kb.addView(TextView(this).apply { text = "اكتشف"; typeface = trHat; textSize = 20f; setTextColor(VURGU); setPadding(dp(10), 0, 0, 0) })
            k.addView(kb, lp(alt = 10))
            // Üç satır: kartlar sırayla üç satıra dağılır; ekranda üç kart tam, dördüncüsünün ucu görünür
            val kesfet = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val kesfetSatir = List(3) { LinearLayout(this) }
            kesfetSatir.forEachIndexed { i, sr -> kesfet.addView(sr, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) topMargin = dp(8) }) }
            val kesfetBosluk = dp(8)
            val kesfetGenislik = ((resources.displayMetrics.widthPixels - dp(32) - 3 * kesfetBosluk) / 3.3f).toInt().coerceIn(dp(86), dp(120))
            var kesfetSayi = 0
            fun kesfetKart(ikon: String, ad: String, alt: String, f: () -> Unit) {
                kesfetSatir[kesfetSayi++ % 3].addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = yuvarlak(KART, dpf(16), dp(1), CIZGI)
                    if (!tema.koyu) elevation = dpf(2)
                    setPadding(dp(9), dp(9), dp(9), dp(9))
                    val resim = bolumResmi(ad)
                    if (resim != null) addView(bolumGorsel(resim), LinearLayout.LayoutParams(dp(42), dp(42)))
                    else addView(yazi(ikon, 17f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(12)) },
                        LinearLayout.LayoutParams(dp(42), dp(42)))
                    addView(yazi(ad, 12.5f, YAZI, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 6))
                    addView(yazi(alt, 10f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 1))
                    setOnClickListener { f() }
                }, LinearLayout.LayoutParams(kesfetGenislik, -1).apply { marginEnd = kesfetBosluk })
            }
            for (o in kesfetOgeleri()) kesfetKart(o.ikon, o.ad, o.alt, o.f)
            k.addView(HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; clipToPadding = false
                setPadding(0, dp(2), 0, dp(6))
                addView(kesfet, ViewGroup.LayoutParams(-2, -2))
            }, lp(alt = 14))
            reklamKoy()
        }
        bolum["dinigun"] = {
            // Yaklaşan dini gün
            // Yalnız son 7 günde görünür
            Takvim.diniGunler(bugun, ayar.hicriFark).firstOrNull()?.takeIf { ChronoUnit.DAYS.between(bugun, it.tarih) <= 7 }?.let { dg ->
                val kalan = ChronoUnit.DAYS.between(bugun, dg.tarih)
                val kk = kart().apply { setOnClickListener { altSayfa(Sayfa.DINI) } }
                val sira = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                sira.addView(bolumGorsel(R.drawable.bolum_takvim), LinearLayout.LayoutParams(dp(60), dp(60)).apply { marginEnd = dp(14) })
                val sut = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                sut.addView(etiket("Yaklaşan özel gün"))
                sut.addView(yazi(dg.ad, 18f, YAZI, true), lp(ust = 4))
                val ne = if (kalan == 0L) "Bugün" else "$kalan gün sonra"
                sut.addView(yazi("${Takvim.uzunTarih(dg.tarih)}${if (dg.gece) " akşamı" else ""} • $ne", 13f, YAZI2), lp(ust = 3))
                sira.addView(sut, LinearLayout.LayoutParams(0, -2, 1f))
                kk.addView(sira)
                k.addView(kk)
            }
        }
        bolum["diger"] = {
            // En altta: sık kullanılan ayar ve bölümler
            k.addView(etiket("Diğer bölümler ve ayarlar"), lp(ust = 10, alt = 8))
            val kayandakiler = kesfetOgeleri().map { it.ad }.toSet()
            fun ks(ikon: String, ad: String, alt: String, f: () -> Unit) { if (ad !in kayandakiler) k.addView(menuSatiri(ikon, ad, alt) { f() }) }
            ks("🕌\uFE0E", "Cuma hutbesi", "Bu haftanın hutbesi; önceki haftaları indir, dinle") { altSayfa(Sayfa.HUTBE) }
            ks("❁", "Dualar", "Günün ve haftanın duası") { altSayfa(Sayfa.DUALAR) }
            ks("📣\uFE0E", "Duyurular", duyuruAlt()) { altSayfa(Sayfa.DUYURULAR) }
            ks("⏰", "Ezan ve vakit alarmları", "Vakit girince ezan okunsun") { altSayfa(Sayfa.EZAN) }
            ks("✒\uFE0E", "Fıkıh & İlmihal", "Fıkıhtan Bir Mesele · WhatsApp kanalı") { fikihAc() }
            ks("☙", "Hadisler", "Riyâzü's-Sâlihîn'den ${Hadisler.LISTE.size} hadis, ${Hadisler.KONULAR.size} konu") { hadisKonu = null; altSayfa(Sayfa.HADISLER) }
            ks("📚\uFE0E", "Kütüphane", "Riyâzü's-Sâlihîn ve diğer eserler: indir, internetsiz oku ve ara") { altSayfa(Sayfa.KUTUPHANE) }
            ks("♪", "Hafız seçimi", hafizAdi()) { hafizSec { goster(Sayfa.VAKIT) } }
            ks("🌧\uFE0E", "Hâlime göre", "Üzgün, endişeli, şükreden… hâline uygun ayet ve dualar") { halimeGore() }
            ks("▦", "İmsakiye", "Aylık vakit tablosu") { imsakiyeAy = YearMonth.now(); altSayfa(Sayfa.IMSAKIYE) }
            ks("✓", "İzinler", "Bildirim, tam zamanlı alarm, pil, konum") { altSayfa(Sayfa.IZIN) }
            ks("🌙", "Ramazan & Oruç", "İftar sayacı, oruç ve kaza takibi, imsakiye") { ramazanKosesi() }
            ks("ا", "Kur'an Öğreniyorum", "Elif-Bâ: harfler, harekeler, mahreçler") { altSayfa(Sayfa.OGREN) }
            ks("🕋", "Kutsal Mekânlar", "Kâbe, Medine, Kudüs ve İstanbul'u 360° gezin") { altSayfa(Sayfa.MEKANLAR) }
            ks("🧎\uFE0E", "Namaz Rehberi", "Beş vakit namaz, abdest ve namaz duaları adım adım") { namazSecim = -1; altSayfa(Sayfa.NAMAZ) }
            ks("▦", "Takvim", "Miladi ve hicri takvim, dini günler") { takvimAy = YearMonth.now(); takvimSecili = LocalDate.now(); altSayfa(Sayfa.TAKVIM) }
            ks("⇄", "Tarih çevirici", "Miladi ↔ Hicri") { tarihCevirici() }
            ks("✉", "Tebrik kartları", "Cuma, kandil ve bayram kartları") { altSayfa(Sayfa.TEBRIK) }
            ks("☾", "Uyumadan önce", "Âyetü'l-Kürsî, Mülk ve son üç sûre · Gâmidî") { uyumadanOnce() }
            ks("◷", "Vakit bildirimleri", "Ezan bildirimi, 5 dk – 2 saat önce hatırlatma") { altSayfa(Sayfa.BILDIRIM) }
            ks("⚖", "Zekât ve fitre hesapla", "Nisap, zekât miktarı ve fitre") { altSayfa(Sayfa.ZEKAT) }
        }
        // Namaz vakitlerinde hatırlatma daveti
        val bildirimIzni = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val hepsiKapali = Takip.VAKIT_INDEX.none { ayar.bildirim(it) }
        if (!ayar.hatirlatmaKartiKapali && (!bildirimIzni || hepsiKapali)) {
            val hk = kart(16)
            hk.addView(yazi("🔔", 26f, VURGU))
            hk.addView(yazi("Namaz vakitlerinde hatırlatma", 20f, YAZI, true), lp(ust = 8))
            hk.addView(yazi("Her vakitten 30 dakika önce ve vakit girince size hatırlatma gönderebiliriz.", 14f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 6, alt = 14))
            hk.addView(anaButon("Bildirimleri aç") {
                for (i in Takip.VAKIT_INDEX) { ayar.setBildirim(i, true); ayar.setOnceDk(i, 30) }
                ayar.hatirlatmaKartiKapali = true
                if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                degisti(); toast("Hatırlatmalar açıldı"); goster(Sayfa.VAKIT)
            })
            hk.addView(ikinciButon("Şimdi değil") { ayar.hatirlatmaKartiKapali = true; goster(Sayfa.VAKIT) }, lp(ust = 10))
            izinKutu.addView(hk)
        }

        // Tam zamanlı alarm izni yoksa (Android 12+; 14'te yeni kurulumda kapalı gelir) ezan/bildirim gecikebilir
        if (bugunMu && !tamZamanUyariKapali && (!hepsiKapali || ayar.ezanAcik) && !Alarmlar.tamZamanliIzinVar(this)) {
            val tz = kart(16)
            tz.addView(yazi("⏰ Ezan ve bildirimler gecikebilir", 17f, YAZI, true))
            tz.addView(yazi("Vakit bildirimlerinin ve ezanın dakikası dakikasına gelmesi için \"Alarmlar ve hatırlatıcılar\" iznini açın.", 14f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 6, alt = 12))
            tz.addView(anaButon("İzni aç") {
                if (Build.VERSION.SDK_INT >= 31) runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
            })
            tz.addView(ikinciButon("Şimdi değil") { tamZamanUyariKapali = true; goster(Sayfa.VAKIT) }, lp(ust = 8))
            izinKutu.addView(tz, lp(alt = 12))
        }

        val bolumBasi = k.childCount
        val gizli = AnaDuzen.gizli(this)
        // Basılı tutup sürükleyerek sıralama; kımıldatmadan bırakınca "Ana sayfadan kaldır"
        val surukle = AnaSurukle(k, { dp(it) }, { titret(30) }, { kap -> bolumMenusu(kap) }, { gorunenSirayiKaydet(it) })
        for (a in AnaDuzen.sira(this)) {
            if (a in gizli) continue
            val once = k.childCount
            bolum[a]?.invoke()
            // Bölümün eklediği görünümler tek kaba alınır
            val n = k.childCount - once
            if (n > 0) {
                val kap = BolumKap(this, a, surukle)
                repeat(n) { val v = k.getChildAt(once); k.removeViewAt(once); kap.addView(v, v.layoutParams ?: lp()) }
                k.addView(kap, once, LinearLayout.LayoutParams(-1, -2))
            }
            // İzin kartları namaz takibinin hemen altında kalır
            if (a == "namaz" && izinKutu.parent == null) k.addView(izinKutu)
        }
        if (izinKutu.parent == null && izinKutu.childCount > 0) k.addView(izinKutu, bolumBasi)
        reklamKoy()

        if (bugunMu && !tanitimGoruldu("ana") && karsilamaOrtu == null) handler.postDelayed({
            if (sayfa == Sayfa.VAKIT && tanitimOrtu == null && karsilamaOrtu == null) tanitimBaslat("ana", listOf(
                Triple("konum", "Konumun", "Konumunu buradan değiştir; ilçeni de seçebilirsin."),
                Triple("sayac", "Sıradaki vakit", "Sıradaki vakte kalan süre. Yana kaydırarak ya da alttaki sekmeden günün diğer zamanlarına ve cami fotoğraflı görünümlere geçebilirsin. Hangisinde kalırsan uygulama onunla açılır."),
                Triple("namaz", "Namazlarını işaretle", "Kıldığın vakte dokun. Basılı tutarsan kaza veya cemaatle seçeneği çıkar."),
                Triple("hayir", "Hayır Kapısı", "Her gün küçük iyiliklerle puan topla, seriyi sürdür, rozet kazan."),
                Triple("menu", "Menü", "Tüm bölümler burada: Ramazan, Namaz Rehberi, Kıble, Takvim ve diğerleri."),
                Triple("kuran", "Kur'an", "Kur'an oku, hafızdan dinle, okuma planı kur.")))
        }, 1200)
        if (bugunMu) handler.post { kutlamaKontrol() }

        // En altta: ana sayfayı düzenle (kesik çizgili buton)
        k.addView(yazi("✎  Ana sayfayı düzenle", 15f, YAZI, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(14), dp(22), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dpf(18)
                setStroke(dp(2), (YAZI2 and 0x00FFFFFF) or 0x99000000.toInt(), dpf(7), dpf(5))
            }
            contentDescription = "Ana sayfayı düzenle"
            setOnClickListener { altSayfa(Sayfa.ANA_DUZEN) }
        }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(16); bottomMargin = dp(4) })
        k.addView(yazi("Ezan Vaktim · ${surumBilgisi()}", 12f, YAZI2).apply { gravity = Gravity.CENTER; alpha = 0.8f }, lp(ust = 10))

        sayacGuncelle()
        return kaydirma(k)
    }

    /** Ana sayfada sürüklenen bölümlerin yeni sırası; gizli bölümler kayıttaki yerlerinde kalır */
    private fun gorunenSirayiKaydet(gorunen: List<String>) {
        val sira = AnaDuzen.sira(this).toMutableList()
        val yerler = sira.indices.filter { sira[it] in gorunen }
        if (yerler.size != gorunen.size) return
        yerler.forEachIndexed { i, y -> sira[y] = gorunen[i] }
        AnaDuzen.kaydet(this, sira, AnaDuzen.gizli(this))
    }

    /** Bölüme basılı tutup bırakınca: ana sayfadan kaldır veya düzenleme ekranı */
    private fun bolumMenusu(kap: BolumKap) {
        val ad = AnaDuzen.bolum(kap.anahtar)?.ad ?: return
        AlertDialog.Builder(this, diyalogTema()).setTitle(ad)
            .setItems(arrayOf("Ana sayfadan kaldır", "Ana sayfayı düzenle")) { _, i ->
                if (i == 0) {
                    AnaDuzen.kaydet(this, AnaDuzen.sira(this), AnaDuzen.gizli(this) + kap.anahtar)
                    kap.animate().alpha(0f).setDuration(180).withEndAction { (kap.parent as? ViewGroup)?.removeView(kap) }.start()
                    toast("Kaldırıldı. Ana sayfayı düzenle'den geri açabilirsin")
                } else altSayfa(Sayfa.ANA_DUZEN)
            }.setNegativeButton("Vazgeç", null).show()
    }

    /** Ana sayfayı düzenle: bölümleri aç/kapat, oklarla sırala */
    private fun anaDuzenSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Ana sayfayı düzenle", "Göstermek istediklerini aç, okla sırasını değiştir.", geri = true))
        k.addView(yazi("Üstteki tarih ve vakit sayacı her zaman görünür. Ana sayfada bir bölüme basılı tutup sürükleyerek de yerini değiştirebilirsin.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 14))
        val sira = AnaDuzen.sira(this).toMutableList()
        val gizli = AnaDuzen.gizli(this).toMutableSet()
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(liste)
        fun ciz() {
            liste.removeAllViews()
            // Kadınlara özel bölüm yalnız kadın seçiliyse listelenir
            val gorunen = sira.filter { it != "kadin" || ayar.cinsiyet == 2 }
            gorunen.forEachIndexed { i, a ->
                val b = AnaDuzen.bolum(a) ?: return@forEachIndexed
                val acik = a !in gizli
                val satir = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
                    if (!tema.koyu) elevation = dpf(2)
                    setPadding(dp(12), dp(10), dp(4), dp(10))
                    contentDescription = "${b.ad}, ${if (acik) "açık" else "kapalı"}"
                }
                satir.addView(yazi(if (acik) "✓" else "", 17f, VURGU_YAZI, true).apply {
                    gravity = Gravity.CENTER
                    background = if (acik) yuvarlak(VURGU, dpf(10)) else yuvarlak(Color.TRANSPARENT, dpf(10), dp(2), CIZGI)
                }, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(14) })
                val metin = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; alpha = if (acik) 1f else 0.55f }
                metin.addView(yazi(b.ad, 16f, YAZI, true))
                if (b.not.isNotEmpty()) metin.addView(yazi(b.not, 12f, YAZI2), lp(ust = 2))
                satir.addView(metin, LinearLayout.LayoutParams(0, -2, 1f))
                fun ok(simge: String, ad: String, hedef: Int) = yazi(simge, 20f, YAZI, true).apply {
                    gravity = Gravity.CENTER
                    val olur = hedef in gorunen.indices
                    alpha = if (olur) 1f else 0.25f
                    contentDescription = ad
                    if (olur) setOnClickListener {
                        val diger = gorunen[hedef]
                        val x = sira.indexOf(a); val y = sira.indexOf(diger)
                        sira[x] = diger; sira[y] = a
                        AnaDuzen.kaydet(this@MainActivity, sira, gizli); ciz()
                    }
                }
                satir.addView(ok("↑", "Yukarı taşı", i - 1), LinearLayout.LayoutParams(dp(44), dp(44)))
                satir.addView(ok("↓", "Aşağı taşı", i + 1), LinearLayout.LayoutParams(dp(44), dp(44)))
                satir.setOnClickListener {
                    if (!gizli.remove(a)) gizli.add(a)
                    AnaDuzen.kaydet(this@MainActivity, sira, gizli); ciz()
                }
                liste.addView(satir, lp(alt = 10))
            }
        }
        ciz()
        k.addView(anaButon("Bitti") { seciliGun = LocalDate.now(); geriSayfa = Sayfa.VAKIT; goster(Sayfa.VAKIT) }, lp(ust = 6))
        k.addView(ikinciButon("Varsayılana dön") { AnaDuzen.sifirla(this); goster(Sayfa.ANA_DUZEN) }, lp(ust = 10))
        return kaydirma(k)
    }

    private var cizilenKerahat = -1
    private var ramazanYazi: TextView? = null
    private var ramazanHedef = 0L

    private fun kerahatAraliklari(v: LongArray): List<Pair<Long, Long>> {
        val kd = ayar.kerahatDk * 60_000L
        return listOf(v[1] to v[1] + kd, v[2] - kd to v[2], v[4] - kd to v[4])
    }
    /** Şu an hangi kerahat aralığındayız (-1: değil) */
    private fun kerahatIndex(v: LongArray, simdi: Long) = kerahatAraliklari(v).indexOfFirst { simdi in it.first until it.second }

    private fun sayacGuncelle() {
        if (sayfa != Sayfa.VAKIT) return
        val d = Vakit.durum(this)
        if (d.simdikiIndex != cizilenVakit || cizilenGun != LocalDate.now()) {
            if (cizilenGun != LocalDate.now()) seciliGun = LocalDate.now()
            goster(Sayfa.VAKIT); return
        }
        val simdi = System.currentTimeMillis()
        if (seciliGun == LocalDate.now()) {
            // Kerahat vakti ortada başladı/bittiyse uyarı kartı güncellensin
            if (kerahatIndex(d.bugun, simdi) != cizilenKerahat) { goster(Sayfa.VAKIT); return }
            ramazanYazi?.let { r ->
                if (simdi >= ramazanHedef) { goster(Sayfa.VAKIT); return }
                r.text = WidgetGuncelle.kalanKisa(ramazanHedef - simdi) + "  ·  " + Alarmlar.saat(ramazanHedef)
            }
        }
        val e = sayacEtiket ?: return
        val ramazan = Takvim.hicri(LocalDate.now(), ayar.hicriFark).ay == 8
        e.text = Ceviri.t(this, when {
            ramazan && d.sonrakiIndex == 4 -> "İftara kalan süre"
            ramazan && d.sonrakiIndex == 0 -> "Sahura (imsaka) kalan süre"
            else -> "${VakitHesap.ADLAR[d.sonrakiIndex]} vaktine kalan süre"
        })
        sayacYazi?.text = WidgetGuncelle.kalanYazi(d.sonrakiZaman - simdi)
        sayacAlt?.text = "◷ ${Ceviri.t(this, VakitHesap.ADLAR[d.sonrakiIndex])} • ${Alarmlar.saat(d.sonrakiZaman)}"
        fotoGorunumler.forEach { it.guncelle(d.sonrakiZaman - simdi) }
        halka?.gece = d.sonrakiIndex == 0 || d.sonrakiIndex == 1 || d.simdikiIndex >= 4
        halka?.oran = (simdi - d.oncekiZaman).toFloat() / (d.sonrakiZaman - d.oncekiZaman).toFloat()
        halka?.let { h ->
            h.kalanDk = (d.sonrakiZaman - simdi) / 60_000f
            // son 15 dakikada sayaç yazısı da halkanın rengini alır
            sayacYazi?.setTextColor(if (h.kalanDk < 15f) h.halkaRengi() else sayacRenk)
        }
    }

    /** Günün zamanları: İşrak, Kuşluk, Evvâbîn, gecenin bölümleri, Teheccüd ve Seher + 24 saatlik şerit */
    private fun gunZamanlari(v0: LongArray, bugunMu: Boolean): View {
        val simdi = System.currentTimeMillis()
        // Gece yarısından sonra imsaka kadar önceki gecenin çizelgesi geçerli
        val dunGecesi = bugunMu && simdi < v0[0]
        val v = if (dunGecesi) runCatching { Vakit.bugunIcin(this, seciliGun.minusDays(1)) }.getOrDefault(v0) else v0
        val yarin = if (dunGecesi) v0[0] else runCatching { Vakit.bugunIcin(this, seciliGun.plusDays(1))[0] }.getOrDefault(v[0] + 24 * 3600_000L)
        val kd = ayar.kerahatDk * 60_000L
        val israk = v[1] + kd
        val kusluk = v[1] + (v[4] - v[1]) / 4
        val gece = yarin - v[4]
        val g13 = v[4] + gece / 3; val g12 = v[4] + gece / 2; val g23 = v[4] + gece * 2 / 3; val seher = v[4] + gece * 5 / 6
        val sehir = ayar.konumAdi.replace(" (Konumum)", "")
        val aciklama = mapOf(
            "İşrak" to "Güneş doğup kerahat vakti (${ayar.kerahatDk} dk) çıkınca başlar. İşrak namazı bu vakitte kılınır.",
            "Kuşluk" to "Gündüzün dörtte biri geçince. Kuşluk (duhâ) namazının en faziletli vaktidir; öğleden önceki kerahate kadar kılınabilir.",
            "Evvâbîn" to "Akşam namazından sonra. Evvâbîn namazı akşamın farz ve sünnetinden sonra, yatsıya kadar kılınır.",
            "Gece ⅓" to "Şer'î gece akşamdan imsaka kadardır. Gecenin ilk üçte biri burada biter; yatsıyı bu vakte kadar kılmak müstehaptır.",
            "Gece yarısı" to "Akşam ile imsakın tam ortası. Yatsı namazı gece yarısından önce kılınmalı, daha sonraya bırakmak mekruhtur.",
            "Gece ⅔" to "Gecenin son üçte biri başlar. Hadiste Allah'ın rahmetinin dünya semasına indiği vakit olarak geçer.",
            "Teheccüd" to "Gecenin son üçte biri (${Alarmlar.saat(g23)} – ${Alarmlar.saat(yarin)}). Teheccüd namazının en faziletli vaktidir; yatsıdan sonra biraz uyuyup kalkarak kılınır.",
            "Seher" to "Gecenin son altıda biri, imsaka kadar. Dua, istiğfar ve teheccüd için en kıymetli vakittir.")
        fun bilgi(ad: String) {
            AlertDialog.Builder(this, diyalogTema()).setTitle(ad).setMessage((aciklama[ad] ?: "") + "\n\nSaatler $sehir vakitlerine göre hesaplanır.")
                .setPositiveButton("Tamam", null).setNeutralButton("Tümü") { _, _ ->
                    AlertDialog.Builder(this, diyalogTema()).setTitle("Günün zamanları")
                        .setMessage(aciklama.entries.joinToString("\n\n") { "${it.key}: ${it.value}" }).setPositiveButton("Tamam", null).show()
                }.show()
        }
        val zamanlar = listOf("İşrak" to israk, "Kuşluk" to kusluk, "Evvâbîn" to v[4], "Gece ⅓" to g13,
            "Gece yarısı" to g12, "Gece ⅔" to g23, "Teheccüd" to g23, "Seher" to seher)
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(4)) }
        val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bas.addView(yazi("Günün zamanları", 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        bas.addView(yazi("ⓘ Nedir?", 13f, VURGU, true).apply {
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("Günün zamanları")
                    .setMessage(aciklama.entries.joinToString("\n\n") { "${it.key}: ${it.value}" } + "\n\nSaatler $sehir vakitlerine göre hesaplanır. Bir zamana dokunarak da açıklamasını görebilirsiniz.")
                    .setPositiveButton("Tamam", null).show()
            }
        })
        k.addView(bas, lp(alt = 6))
        // Şu an hangi vakitteyiz
        if (bugunMu) {
            val ana = when {
                simdi < v[0] -> "Gece"
                simdi < v[1] -> "Sabah namazı vakti"
                simdi < israk -> "Kerahat vakti (güneş doğuyor)"
                simdi < kusluk -> "İşrak vakti"
                simdi < v[2] - kd -> "Kuşluk vakti"
                simdi < v[2] -> "Kerahat vakti (istiva)"
                simdi < v[3] -> "Öğle namazı vakti"
                simdi < v[4] - kd -> "İkindi namazı vakti"
                simdi < v[4] -> "Kerahat vakti (güneş batıyor)"
                simdi < v[5] -> "Akşam namazı vakti · Evvâbîn"
                else -> "Yatsı namazı vakti"
            }
            val geceParca = when {
                simdi < v[4] || simdi >= yarin -> null
                simdi >= seher -> "Seher vakti · Teheccüd"
                simdi >= g23 -> "Gecenin son üçte biri · Teheccüd"
                simdi >= g12 -> "Gece yarısını geçti"
                simdi >= g13 -> "Gecenin ikinci üçte biri"
                else -> "Gecenin ilk üçte biri"
            }
            k.addView(yazi("● Şu an: $ana" + (geceParca?.let { "\n   $it" } ?: ""), 13.5f, VURGU, true).apply {
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(12), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
                setPadding(dp(12), dp(7), dp(12), dp(7))
            }, lp(alt = 8))
        }
        val siradaki = if (bugunMu) zamanlar.firstOrNull { it.second > simdi && it.first != "Teheccüd" }?.first else null
        val icindeTeheccud = bugunMu && simdi in g23 until yarin
        for (satir in listOf(zamanlar.take(4), zamanlar.drop(4))) {
            val s = LinearLayout(this)
            for ((ad, z) in satir) {
                val sec = ad == siradaki || (ad == "Teheccüd" && icindeTeheccud)
                s.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(2), dp(6), dp(2), dp(6))
                    background = yuvarlak(if (sec) (VURGU and 0x00FFFFFF) or 0x2E000000 else KART, dpf(12), dp(1), if (sec) VURGU else CIZGI)
                    addView(yazi(ad, 11.5f, if (sec) VURGU else YAZI2, sec).apply { gravity = Gravity.CENTER; maxLines = 1 })
                    if (ad == "Teheccüd") addView(yazi("${Alarmlar.saat(z)}–${Alarmlar.saat(yarin)}", 13f, YAZI, true).apply {
                        gravity = Gravity.CENTER; maxLines = 1; fontFeatureSettings = "tnum"
                        setAutoSizeTextTypeUniformWithConfiguration(8, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                    }, LinearLayout.LayoutParams(-1, dp(24)))
                    else addView(yazi(Alarmlar.saat(z), 16.5f, YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 1; fontFeatureSettings = "tnum" })
                    setOnClickListener { bilgi(ad) }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
            }
            k.addView(s, lp(alt = 6))
        }
        k.addView(GunSeridi(this, v, yarin, israk, kusluk, if (bugunMu) simdi else null, VURGU, YAZI, YAZI2, CIZGI, UYARI), lp(ust = 4))
        return k
    }

    // ------------------------------------------------------------------ Kartlar

    private fun hadisKarti(h: Hadis): View {
        val c = kart(16)
        val ur = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ur.addView(yazi("Günün hadisi · ${h.konu}", 13f, VURGU, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        ur.addView(yazi("Tüm hadisler ›", 13f, VURGU, true).apply { setPadding(dp(8), dp(4), 0, dp(4)); setOnClickListener { hadisKonu = h.konu; altSayfa(Sayfa.HADISLER) } })
        c.addView(ur)
        c.addView(TextView(this).apply {
            text = "“${h.metin}”"; textSize = if (h.metin.length > 150) 16f else if (h.metin.length > 90) 17.5f else 19f; setTextColor(YAZI); gravity = Gravity.CENTER
            setTypeface(Typeface.SERIF, Typeface.NORMAL); setLineSpacing(dpf(4), 1f)
        }, lp(ust = 12))
        c.addView(yazi("— ${h.kaynak}", 12.5f, VURGU).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        c.addView(paylasSatiri { hikayeGoster("GÜNÜN HADİSİ", h.metin, null, null, h.kaynak) }, lp(ust = 12))
        return c
    }

    private fun cumaKarti(kisa: Boolean = false): View {
        if (kisa) {
            // ana sayfa şeridi için kısa hâli
            val c = kart(14)
            c.addView(yazi("Cuma Gününün 6 Sünneti", 17f, YAZI, true).apply { gravity = Gravity.CENTER })
            Dualar.CUMA_SUNNETLERI.forEachIndexed { i, (metin, _) ->
                c.addView(yazi("${i + 1}.  $metin", 13.5f, YAZI).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 6))
            }
            c.addView(yazi("Tamamı ve kaynakları ›", 13f, VURGU, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setView(ScrollView(this@MainActivity).apply { addView(cumaKarti(false)) })
                        .setPositiveButton("Kapat", null).show()
                }
            })
            return c
        }
        val c = kart(14)
        c.addView(yazi("CUMA GÜNÜNÜN\n6 SÜNNETİ", 22f, YAZI, true).apply {
            gravity = Gravity.CENTER; letterSpacing = 0.02f
        }, lp(ust = 6))
        val ayrac = LinearLayout(this).apply { gravity = Gravity.CENTER }
        ayrac.addView(View(this).apply { setBackgroundColor(VURGU) }, LinearLayout.LayoutParams(dp(70), dp(1)))
        ayrac.addView(yazi(" ✿ ", 14f, VURGU))
        ayrac.addView(View(this).apply { setBackgroundColor(VURGU) }, LinearLayout.LayoutParams(dp(70), dp(1)))
        c.addView(ayrac, lp(ust = 8, alt = 12))
        Dualar.CUMA_SUNNETLERI.forEachIndexed { i, (metin, kaynak) ->
            val s = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(if (tema.koyu) Color.parseColor("#12FFFFFF") else Color.parseColor("#FFFFFDF8"), dpf(16), dp(1), CIZGI)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            s.addView(yazi("${i + 1}", 15f, VURGU_YAZI, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(VURGU) }
            }, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(12) })
            val ks = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            ks.addView(yazi(metin, 15.5f, YAZI))
            ks.addView(yazi(kaynak, 13f, VURGU, true), lp(ust = 3))
            s.addView(ks, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(s, lp(alt = 7))
        }
        c.addView(yazi("Rabbim Cumamızı bereketli, dualarımızı makbul eylesin. Âmin.", 13f, YAZI2).apply {
            gravity = Gravity.CENTER
        }, lp(ust = 6, alt = 4))
        c.addView(paylasSatiri {
            val metin = Dualar.CUMA_SUNNETLERI.mapIndexed { i, (m, k) -> "${i + 1}. $m\n     $k" }.joinToString("\n")
            hikayeGoster("CUMA GÜNÜNÜN 6 SÜNNETİ", metin, null, null, "Rabbim Cumamızı bereketli, dualarımızı makbul eylesin. Âmin.")
        }, lp(ust = 8))
        return c
    }

    private fun instagramAc() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Dualar.INSTAGRAM))) }
            .onFailure { toast("Bağlantı açılamadı") }
    }

    private fun paylasSatiri(paylas: () -> Unit): View {
        val s = LinearLayout(this).apply { gravity = Gravity.CENTER }
        s.addView(yazi("➦  Paylaş", 14f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(20)); setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { paylas() }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        s.addView(yazi("◎  Instagram'da Takip Et", 13f, YAZI, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            background = yuvarlak(Color.TRANSPARENT, dpf(20), dp(1), if (tema.koyu) Color.parseColor("#55FFFFFF") else CIZGI)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { instagramAc() }
        }, LinearLayout.LayoutParams(0, -2, 1.5f))
        return s
    }

    private var hikayeOrtu: View? = null
    private var ayarKaydirma = 0
    private var gelismisAcik = false

    /** Tam ekran paylaşım kartı (Instagram hikâyesi tarzı). */
    private var paylasStil = 2
    private var paylasKarartma = 0f
    private var paylasBulanik = 0f

    /** "Karart" ve "Bulanık" kaydırıcıları (0–100) */
    private fun kartAyarlari(yaziRenk: Int, uygula: () -> Unit): View {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(6), dp(16), 0) }
        fun kaydirici(ad: String, baslangic: Float, maks: Float, ata: (Float) -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            val etk = yazi("$ad %${(baslangic / maks * 100).toInt()}", 12f, yaziRenk, true)
            addView(etk, LinearLayout.LayoutParams(dp(78), -2))
            addView(android.widget.SeekBar(this@MainActivity).apply {
                max = 100; progress = (baslangic / maks * 100).toInt()
                progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#F2C94C"))
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#F2C94C"))
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: android.widget.SeekBar?, v: Int, kullanici: Boolean) {
                        etk.text = "$ad %$v"; ata(v / 100f * maks); uygula()
                    }
                    override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
                    override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        r.addView(kaydirici("Karart", paylasKarartma, 0.8f) { paylasKarartma = it }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        r.addView(kaydirici("Bulanık", paylasBulanik, 1f) { paylasBulanik = it }, LinearLayout.LayoutParams(0, -2, 1f))
        return r
    }

    /** Ayet, dua, esma vb. paylaşım kartı: tebrik kartlarıyla aynı 8 tasarım ve yazı tipleri */
    private fun hikayeGoster(ust: String, ana: String, arapca: String?, okunus: String?, alt: String) {
        hikayeOrtu?.let { kok.removeView(it) }
        val tr = java.util.Locale("tr")
        val esma = ust.startsWith("ESMÂ")
        // "GÜNLÜK AYET" → "Günlük Ayet"
        val baslikMetni = if (esma && !okunus.isNullOrEmpty()) okunus
            else ust.lowercase(tr).split(" ").joinToString(" ") { k -> k.replaceFirstChar { it.titlecase(tr) } }
        val okunusMetni = if (esma) "" else okunus ?: ""
        val kaynak = if (esma) "Esmâ-ül Hüsnâ · $alt" else alt
        val ortu = FrameLayout(this).apply { isClickable = true; setBackgroundColor(Color.parseColor("#F2101010")) }
        val dikey = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val kartAlan = FrameLayout(this).apply { setPadding(dp(14), dp(60), dp(14), dp(8)) }
        val kartKap = FrameLayout(this)
        fun kartCiz() {
            kartKap.removeAllViews()
            kartKap.addView(TebrikKarti(this, paylasStil, baslikMetni, ana, arapca ?: "", okunusMetni, kaynak, esma).apply {
                karartma = paylasKarartma; bulaniklik = paylasBulanik
            }, FrameLayout.LayoutParams(-1, -1))
        }
        kartCiz()
        kartAlan.addView(kartKap, FrameLayout.LayoutParams(-1, -1))
        dikey.addView(kartAlan, LinearLayout.LayoutParams(-1, 0, 1f))

        // tasarım seçici
        val serit = LinearLayout(this).apply { setPadding(dp(14), dp(10), dp(14), 0) }
        val kutular = ArrayList<LinearLayout>()
        TebrikKarti.STILLER.forEachIndexed { i, ad ->
            val kutu = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(3), dp(3), dp(3), dp(4))
                contentDescription = "$ad tasarımı"
            }
            kutu.addView(TebrikKarti(this, i, baslikMetni, "", if (esma) arapca ?: "" else ""), LinearLayout.LayoutParams(dp(56), dp(72)))
            kutu.addView(yazi(ad, 11f, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(ust = 3))
            kutular.add(kutu)
            serit.addView(kutu, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
        }
        fun secimGoster() = kutular.forEachIndexed { i, k ->
            k.background = if (i == paylasStil) yuvarlak(Color.TRANSPARENT, dpf(12), dp(2), Color.parseColor("#F2C94C")) else null
        }
        kutular.forEachIndexed { i, k -> k.setOnClickListener { paylasStil = i; secimGoster(); kartCiz() } }
        secimGoster()
        dikey.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(serit) })
        dikey.addView(kartAyarlari(Color.WHITE) {
            (kartKap.getChildAt(0) as? TebrikKarti)?.apply { karartma = paylasKarartma; bulaniklik = paylasBulanik }
        })

        val butonlar = LinearLayout(this).apply { setPadding(dp(18), dp(12), dp(18), dp(22)); gravity = Gravity.CENTER_VERTICAL }
        butonlar.addView(yazi("➦  Paylaş", 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.parseColor("#F26B2F"), dpf(28)); setPadding(0, dp(15), 0, dp(15))
            setOnClickListener { hikayePaylas(kartKap, listOfNotNull(arapca, ana, alt).joinToString("\n")) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
        butonlar.addView(yazi("◎  Instagram'da Takip Et", 14.5f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            background = yuvarlak(Color.TRANSPARENT, dpf(28), dp(1), Color.parseColor("#66FFFFFF")); setPadding(dp(6), dp(15), dp(6), dp(15))
            setOnClickListener { instagramAc() }
        }, LinearLayout.LayoutParams(0, -2, 1.45f))
        dikey.addView(butonlar)
        ortu.addView(dikey, FrameLayout.LayoutParams(-1, -1))
        ortu.addView(yazi("✕", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.parseColor("#33FFFFFF"), dpf(20))
            contentDescription = "Kapat"
            setOnClickListener { hikayeKapat() }
        }, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(12), dp(16), 0) })
        sistemBoslugu(ortu)
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        ortu.alpha = 0f; ortu.animate().alpha(1f).setDuration(200).start()
        hikayeOrtu = ortu
    }

    private fun hikayeKapat(): Boolean {
        val o = hikayeOrtu ?: return false
        kok.removeView(o); hikayeOrtu = null
        return true
    }

    /** Paylaşılan her yazının sonuna Kabul Kapısı Instagram bağlantısı eklenir (zaten varsa eklenmez) */
    private fun imzali(m: String): String {
        if (m.contains(Dualar.INSTAGRAM)) return m
        val imza = "— Ezan Vaktim · Kabul Kapısı\n${Dualar.INSTAGRAM}"
        for (eski in listOf("— Ezan Vaktim · Instagram @kabulkapisi", "Ezan Vaktim · Instagram @kabulkapisi", "Instagram @kabulkapisi", "Instagram · @kabulkapisi"))
            if (m.contains(eski)) return m.replace(eski, imza)
        return m.trimEnd() + "\n\n" + imza
    }

    /** Bir görünümü başlıklı, tema zeminli resim olarak paylaşır */
    private fun gorunumPaylas(v: View, ustBaslik: String, metin: String) {
        HayirKapisi.gorev(this, "paylas")
        if (v.width <= 0) return
        if (Build.VERSION.SDK_INT < 29) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, imzali(metin)) }, "Paylaş")); return
        }
        val bas = dp(56); val alt = dp(34)
        val bmp = android.graphics.Bitmap.createBitmap(v.width + dp(24), v.height + bas + alt, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(if (tema.koyu) tema.orta else Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = YAZI; textSize = dpf(18); typeface = Typeface.DEFAULT_BOLD; textAlign = android.graphics.Paint.Align.CENTER }
        c.drawText(ustBaslik, bmp.width / 2f, dpf(36), p)
        c.save(); c.translate(dpf(12), bas.toFloat()); v.draw(c); c.restore()
        p.textSize = dpf(12); p.typeface = Typeface.DEFAULT; p.color = YAZI2
        c.drawText("Ezan Vaktim · Kabul Kapısı", bmp.width / 2f, bmp.height - dpf(12), p)
        try {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "imsakiye_${System.currentTimeMillis()}.png")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/KabulKapisi")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return toast("Resim kaydedilemedi")
            contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, imzali(metin))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Paylaş"))
        } catch (e: Exception) { toast("Paylaşılamadı") }
    }

    private fun hikayePaylas(kartAlan: View, metin: String) {
        HayirKapisi.gorev(this, "paylas")
        val yaziMetni = "$metin\n\n— Kabul Kapısı\n${Dualar.INSTAGRAM}"
        try {
            if (Build.VERSION.SDK_INT >= 29 && kartAlan.width > 0) {
                val bmp = android.graphics.Bitmap.createBitmap(kartAlan.width, kartAlan.height, android.graphics.Bitmap.Config.ARGB_8888)
                kartAlan.draw(android.graphics.Canvas(bmp))
                val cv = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "kabulkapisi_${System.currentTimeMillis()}.png")
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/KabulKapisi")
                }
                val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, imzali(yaziMetni))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }, "Paylaş"))
                    return
                }
            }
        } catch (_: Exception) { }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, imzali(yaziMetni))
        }, "Paylaş"))
    }

    private fun duaKarti(d: Dua, ust: String, kisa: Boolean = false): View {
        val c = kart()
        if (kisa) {
            // ana sayfa: "Tüm dualar" başlık satırında, kart kısa kalsın
            val ur = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ur.addView(etiket(ust), LinearLayout.LayoutParams(0, -2, 1f))
            ur.addView(yazi("Tüm dualar ›", 13f, VURGU, true).apply { setPadding(dp(8), dp(4), 0, dp(4)); setOnClickListener { altSayfa(Sayfa.DUALAR) } })
            c.addView(ur)
        } else c.addView(etiket(ust))
        c.addView(yazi(d.baslik, 17f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        if (d.arapca.isNotEmpty()) c.addView(TextView(this).apply {
            text = d.arapca; typeface = trHat; textSize = if (kisa) 18f else 23f; setTextColor(YAZI); gravity = Gravity.CENTER
            if (kisa) { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(dpf(6), 1f)
        }, lp(ust = 12))
        c.addView(yazi(d.okunus, 13.5f, YAZI2).apply {
            gravity = Gravity.CENTER; setTypeface(typeface, Typeface.ITALIC); setLineSpacing(dpf(2), 1f)
            if (kisa) { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        }, lp(ust = if (kisa) 8 else 12))
        c.addView(yazi(d.anlam, 14.5f, YAZI).apply {
            gravity = Gravity.CENTER; setLineSpacing(dpf(3), 1f)
            if (kisa) { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END }
        }, lp(ust = if (kisa) 8 else 10))
        c.addView(yazi(d.kaynak, 12f, VURGU, true).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        c.addView(paylasSatiri { hikayeGoster(d.baslik, d.anlam, d.arapca, d.okunus, d.kaynak) }, lp(ust = 12))
        return c
    }

    // ------------------------------------------------------------------ KONUM

    /** Açıklama + seçenek listesi birlikte gösteren pencere (AlertDialog'da mesaj listeyi gizlediği için). */
    private fun secenekPenceresi(baslik: String, aciklama: String?, secenekler: List<String>, sec: (Int) -> Unit) {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(if (tema.koyu) tema.orta else Color.WHITE, dpf(22))
            setPadding(dp(18), dp(18), dp(18), dp(12))
        }
        val yaziRenk = if (tema.koyu) Color.WHITE else Color.parseColor("#1E2622")
        val ikincil = if (tema.koyu) Color.parseColor("#B3FFFFFF") else Color.parseColor("#66706B")
        k.addView(yazi(baslik, 18f, yaziRenk, true))
        if (!aciklama.isNullOrEmpty()) k.addView(yazi(aciklama, 14f, ikincil).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 8))
        k.addView(View(this).apply { setBackgroundColor((yaziRenk and 0x00FFFFFF) or 0x22000000) }, lp(-1, dp(1), ust = 12, alt = 4))
        secenekler.forEachIndexed { i, m ->
            k.addView(yazi(m, 16f, yaziRenk).apply {
                setPadding(dp(6), dp(14), dp(6), dp(14))
                background = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((VURGU and 0x00FFFFFF) or 0x33000000), null,
                    android.graphics.drawable.ColorDrawable(Color.WHITE))
                setOnClickListener { dlg.dismiss(); sec(i) }
            })
        }
        k.addView(yazi("Kapat", 15f, VURGU, true).apply {
            gravity = Gravity.END; setPadding(dp(6), dp(12), dp(6), dp(6)); setOnClickListener { dlg.dismiss() }
        })
        dlg.setContentView(ScrollView(this).apply { addView(k) })
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(), -2)
        dlg.show()
    }

    private fun diyalogTema() = if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert

    private fun konumSec(ilk: Boolean = false) {
        if (!ilk) ayar.konumGecmiseEkle()
        val liste = ayar.sonKonumlar
        if (ilk || liste.isEmpty()) { yeniKonumSec(ilk); return }
        val ctw = android.view.ContextThemeWrapper(this, diyalogTema())
        val kap = LinearLayout(ctw).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(4), dp(16), dp(4)) }
        val d = AlertDialog.Builder(this, diyalogTema()).setTitle("Şehir seçin").setView(ScrollView(ctw).apply { addView(kap) })
            .setNegativeButton("Kapat", null).create()
        val simdiki = ayar.konumAdi.replace(" (Konumum)", "")
        fun doldur() {
            kap.removeAllViews()
            kap.addView(menuSatiri("＋", "Yeni şehir ekle", "İl/ilçe listesi, GPS ya da yurt dışı") { d.dismiss(); yeniKonumSec(false) }, lp(alt = 10))
            for (s in ayar.sonKonumlar) {
                val p = s.split('|'); val ad = p[0]; val sec = ad == simdiki
                val satir = LinearLayout(ctw).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = yuvarlak(if (sec) (VURGU and 0x00FFFFFF) or 0x33000000 else KART, dpf(14), dp(1), if (sec) VURGU else CIZGI)
                    setPadding(dp(14), dp(4), dp(4), dp(4))
                    setOnClickListener {
                        d.dismiss()
                        ayar.enlem = p[1].toDouble(); ayar.boylam = p[2].toDouble(); ayar.il = p[3]; ayar.konumAdi = ad
                        ayar.konumGecmiseEkle(); degisti(); goster(sayfa)
                    }
                }
                satir.addView(yazi((if (sec) "✓ " else "") + ad, 15.5f, YAZI, sec).apply { maxLines = 1 }, LinearLayout.LayoutParams(0, -2, 1f))
                if (!sec) satir.addView(yazi("✕", 16f, YAZI2, true).apply {
                    gravity = Gravity.CENTER; contentDescription = "$ad sil"
                    setOnClickListener { ayar.sonKonumlar = ayar.sonKonumlar.filter { it.substringBefore('|') != ad }; doldur() }
                }, LinearLayout.LayoutParams(dp(44), dp(44)))
                else satir.addView(View(ctw), LinearLayout.LayoutParams(dp(8), dp(44)))
                kap.addView(satir, lp(alt = 6))
            }
        }
        doldur(); d.show()
    }

    private fun yeniKonumSec(ilk: Boolean) {
        val adlar = mutableListOf("⌖  Konumumu bul (GPS)", "🌍︎  Yurt dışı şehir ara")
        adlar.addAll(Iller.liste.map { it.ad })
        aramaliListe(if (ilk) "Hoş geldiniz! İlinizi seçin" else "İl seçin", adlar) { i ->
            when (i) { 0 -> gpsBul(); 1 -> sehirAra(); else -> ilceSec(Iller.liste[i - 2]) }
        }
    }

    /** Arama kutulu liste penceresi; sec(asıl listedeki index) */
    private fun aramaliListe(baslik: String, ogeler: List<String>, sec: (Int) -> Unit) =
        secimPenceresi(baslik, null, ogeler, true, null, sec)

    /** Temaya uygun, kartlı seçim penceresi (il / ilçe / arama sonuçları). */
    private fun secimPenceresi(baslik: String, altBaslik: String?, ogeler: List<String>, aramali: Boolean,
                               geri: (() -> Unit)?, sec: (Int) -> Unit) {
        val d = android.app.Dialog(this)
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta)).apply {
                cornerRadius = dpf(26); setStroke(dp(1), (VURGU and 0x00FFFFFF) or 0x55000000)
            }
            setPadding(dp(18), dp(20), dp(18), dp(14))
        }
        // Başlık
        val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bas.addView(yazi("◈", 20f, VURGU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x26000000, dpf(14))
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val bk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        bk.addView(yazi(baslik, 20f, YAZI, true).apply { typeface = yaziBaslik; maxLines = 2 })
        if (altBaslik != null) bk.addView(yazi(altBaslik, 12.5f, YAZI2))
        bas.addView(bk, LinearLayout.LayoutParams(0, -2, 1f))
        bas.addView(yazi("✕", 17f, YAZI2, true).apply { gravity = Gravity.CENTER; setOnClickListener { d.dismiss() } },
            LinearLayout.LayoutParams(dp(40), dp(40)))
        kok.addView(bas, lp(alt = 14))
        // Arama
        val ara = EditText(this).apply {
            hint = "🔍︎  Ara…"; setSingleLine(); textSize = 15.5f
            setTextColor(YAZI); setHintTextColor(YAZI2)
            background = yuvarlak((Color.WHITE and 0x00FFFFFF) or (if (tema.koyu) 0x14000000 else 0x0A000000), dpf(16), dp(1), CIZGI)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        if (aramali) kok.addView(ara, lp(alt = 12))
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kok.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(liste) }, LinearLayout.LayoutParams(-1, 0, 1f))
        if (geri != null) kok.addView(yazi("‹  Geri", 15f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(2)); setOnClickListener { d.dismiss(); geri() }
        })
        fun tr(x: String) = x.lowercase(java.util.Locale("tr")).replace('ı', 'i').replace('ö', 'o').replace('ü', 'u').replace('ş', 's').replace('ç', 'c').replace('ğ', 'g').replace('â', 'a').replace('î', 'i').replace('û', 'u')
        fun doldur(q: String) {
            liste.removeAllViews()
            var sonHarf = ""
            for (i in ogeler.indices) {
                val m = ogeler[i]
                if (q.isNotEmpty() && !tr(m).contains(q)) continue
                val ozel = !m.first().isLetter()   // GPS, yurt dışı, il merkezi gibi özel satırlar
                val harf = if (ozel) "" else m.first().uppercase()
                if (!ozel && q.isEmpty() && aramali && harf != sonHarf) {
                    liste.addView(yazi(harf, 12f, VURGU, true).apply { setPadding(dp(6), dp(10), 0, dp(4)) })
                    sonHarf = harf
                }
                val satir = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = yuvarlak(if (ozel) (VURGU and 0x00FFFFFF) or 0x22000000 else KART, dpf(16), dp(1),
                        if (ozel) (VURGU and 0x00FFFFFF) or 0x66000000 else CIZGI)
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    setOnClickListener { d.dismiss(); sec(i) }
                }
                val ikon = if (ozel) m.substringBefore(' ').trim() else harf
                val metin = if (ozel) m.substringAfter(' ').trim() else m
                satir.addView(yazi(ikon, if (ozel) 16f else 14f, if (ozel) VURGU else YAZI, true).apply {
                    gravity = Gravity.CENTER
                    background = yuvarlak(if (ozel) (VURGU and 0x00FFFFFF) or 0x30000000 else (VURGU and 0x00FFFFFF) or 0x1E000000, dpf(11))
                }, LinearLayout.LayoutParams(dp(34), dp(34)))
                satir.addView(yazi(metin, 15.5f, YAZI, ozel).apply { setPadding(dp(12), 0, 0, 0); maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
                satir.addView(yazi("›", 20f, YAZI2))
                liste.addView(satir, lp(alt = 7))
            }
            if (liste.childCount == 0) liste.addView(yazi("Sonuç yok", 14f, YAZI2).apply { gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) })
        }
        ara.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) = doldur(tr(e?.toString()?.trim() ?: ""))
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}
        })
        doldur("")
        Ceviri.uygula(this, kok)
        d.setContentView(kok)
        d.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            val dm = resources.displayMetrics
            setLayout((dm.widthPixels * 0.92f).toInt(), (dm.heightPixels * 0.82f).toInt())
        }
        d.show()
    }

    /** Dünyadan şehir arama (Geocoder) */
    private fun sehirAra() {
        sayiSorMetin("Şehir ara", "Örn: Berlin, Amsterdam, Londra") { q ->
            if (q.isBlank()) return@sayiSorMetin
            toast("Aranıyor…")
            val uc = applicationContext
            Thread {
                @Suppress("DEPRECATION")
                val l = runCatching { android.location.Geocoder(uc, java.util.Locale("tr", "TR")).getFromLocationName(q, 5) }.getOrNull().orEmpty()
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (l.isEmpty()) { toast("Bulunamadı (internet gerekli)"); return@runOnUiThread }
                    val adlar = l.map { listOfNotNull(it.locality ?: it.featureName, it.adminArea, it.countryName).distinct().joinToString(", ") }
                    aramaliListe("Sonuçlar", adlar) { i ->
                        val a = l[i]
                        ayar.enlem = a.latitude; ayar.boylam = a.longitude
                        ayar.konumAdi = listOfNotNull(a.locality ?: a.featureName, a.countryName).distinct().joinToString(", ")
                        toast("Konum ayarlandı: ${ayar.konumAdi}")
                        degisti(); goster(sayfa)
                    }
                }
            }.start()
        }
    }

    private fun ilceSec(il: Il) {
        val ilceler = Iller.ilceler(this, il.ad).filter { it != "Merkez" }
        // İl merkezi hem en üstte (★) hem de harf sırasında (örn. Sivas → S harfi) görünür
        val merkezAd = "${il.ad} (il merkezi)"
        val trKarsilastir = java.text.Collator.getInstance(java.util.Locale("tr", "TR"))
        val harfli = (ilceler + merkezAd).sortedWith { x, y -> trKarsilastir.compare(x, y) }
        val secenekler = listOf("★ $merkezAd") + harfli
        secimPenceresi(il.ad, "İlçenizi seçin", secenekler, ilceler.size > 8, { yeniKonumSec(false) }) { i ->
            ayar.il = il.ad
            if (i == 0 || secenekler[i] == merkezAd) {
                ayar.konumAdi = il.ad; ayar.enlem = il.enlem; ayar.boylam = il.boylam
                degisti(); goster(sayfa); return@secimPenceresi
            }
            val ilce = secenekler[i]
            toast("$ilce konumu bulunuyor…")
            Thread {
                val k = Iller.ilceKonum(applicationContext, il.ad, ilce)
                runOnUiThread {
                    if (k != null) { ayar.enlem = k.first; ayar.boylam = k.second; ayar.konumAdi = "$ilce, ${il.ad}" }
                    else {
                        ayar.enlem = il.enlem; ayar.boylam = il.boylam; ayar.konumAdi = "$ilce, ${il.ad}"
                        toast("İlçe konumu bulunamadı (internet gerekli); il merkezi kullanıldı. GPS ile de bulabilirsiniz.")
                    }
                    degisti(); goster(sayfa)
                }
            }.start()
        }
    }

    private fun gpsBul() {
        // Sadece yaklaşık konum: vakit ve kıble için şehir/ilçe düzeyi yeterli (Play "minimum konum" politikası)
        val izin = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!izin) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)
            return
        }
        val lm = getSystemService(LocationManager::class.java)
        try {
            val son = (if (Build.VERSION.SDK_INT >= 31) listOf(LocationManager.FUSED_PROVIDER) else emptyList()).plus(listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER))
                .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            if (son != null && System.currentTimeMillis() - son.time < 60 * 60_000L) {
                konumUygula(son); return
            }
            val saglayici = when {
                Build.VERSION.SDK_INT >= 31 && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (saglayici == null) {
                if (son != null) konumUygula(son)
                else {
                    toast("Konum servisi kapalı. Lütfen açın.")
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                return
            }
            toast("Konum aranıyor…")
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(saglayici, object : LocationListener {
                override fun onLocationChanged(l: Location) { konumUygula(l) }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }, Looper.getMainLooper())
        } catch (e: SecurityException) {
            toast("Konum izni verilmedi")
        }
    }

    private fun konumUygula(l: Location) {
        val il = Iller.enYakin(l.latitude, l.longitude)
        ayar.enlem = l.latitude; ayar.boylam = l.longitude
        ayar.konumAdi = "${il.ad} (Konumum)"
        ayar.il = il.ad
        val uc = applicationContext
        Thread {
            @Suppress("DEPRECATION")
            val ad = runCatching {
                android.location.Geocoder(uc, java.util.Locale("tr", "TR")).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()
            }.getOrNull() ?: return@Thread
            val ilce = ad.subAdminArea ?: ad.locality
            val yeniAd = if (ad.countryCode != null && ad.countryCode != "TR") {
                // Yurt dışı: şehir, ülke
                listOfNotNull(ad.locality ?: ad.subAdminArea ?: ad.adminArea, ad.countryName).joinToString(", ")
            } else {
                val ilAd = ad.adminArea?.removeSuffix(" İli")?.removeSuffix(" Province") ?: il.ad
                if (!ilce.isNullOrBlank() && ilce != ilAd) "$ilce, $ilAd" else ilAd
            }
            if (yeniAd.isNotBlank()) runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                ayar.konumAdi = yeniAd; if (ad.countryCode == "TR") ad.adminArea?.let { ayar.il = it.removeSuffix(" İli") }
                degisti(); goster(sayfa)
            }
        }.start()
        toast("Konum ayarlandı: ${il.ad}")
        degisti(); goster(sayfa)
    }

    override fun onRequestPermissionsResult(code: Int, izinler: Array<out String>, sonuc: IntArray) {
        super.onRequestPermissionsResult(code, izinler, sonuc)
        if (code == 5 && sonuc.any { it == PackageManager.PERMISSION_GRANTED }) { dinlemeBaslat(); return }
        if (code == 15 && sonuc.any { it == PackageManager.PERMISSION_GRANTED }) { duaDinleBaslat(); return }
        if (code == 21) { camiKonum = null; camiAraniyor = false; camiListe = null; if (sayfa == Sayfa.CAMILER) goster(Sayfa.CAMILER); return }
        if (code == 2) {
            if (sonuc.any { it == PackageManager.PERMISSION_GRANTED }) gpsBul()
            else { toast("Konum izni verilmedi, listeden seçebilirsiniz"); konumSec() }
        } else if (sayfa == Sayfa.IZIN) goster(Sayfa.IZIN)
        degisti()
    }

    // ------------------------------------------------------------------ İMSAKİYE

    private fun imsakiye(): View {
        val k = kolon()
        k.addView(baslik("İmsakiye", ayar.konumAdi))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yuvarlakIkon("‹") { imsakiyeAy = imsakiyeAy.minusMonths(1); goster(Sayfa.IMSAKIYE) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        nav.addView(yazi("${Takvim.AYLAR[imsakiyeAy.monthValue - 1]} ${imsakiyeAy.year}", 19f, YAZI, true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yuvarlakIkon("›") { imsakiyeAy = imsakiyeAy.plusMonths(1); goster(Sayfa.IMSAKIYE) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        k.addView(nav, lp(alt = 14))

        val tablo = kart(6)
        fun satir(hucreler: List<String>, arka: Int?, renkler: List<Int>, kalin: Boolean): LinearLayout {
            val s = LinearLayout(this).apply {
                setPadding(dp(2), dp(9), dp(2), dp(9))
                if (arka != null) background = yuvarlak(arka, dpf(10))
            }
            hucreler.forEachIndexed { i, h ->
                s.addView(yazi(h, if (i == 0) 12f else 13f, renkler[i], kalin).apply {
                    gravity = Gravity.CENTER; fontFeatureSettings = "tnum"; maxLines = 1
                }, LinearLayout.LayoutParams(0, -2, if (i == 0) 1.3f else 1f))
            }
            return s
        }
        tablo.addView(satir(listOf("Gün") + VakitHesap.ADLAR.toList(), VURGU, List(7) { VURGU_YAZI }, true))
        val bugun = LocalDate.now()
        var bugunSatir: View? = null
        var ramazanVar = false
        val zebra = if (tema.koyu) Color.parseColor("#0DFFFFFF") else Color.parseColor("#08000000")
        for (g in 1..imsakiyeAy.lengthOfMonth()) {
            val t = imsakiyeAy.atDay(g)
            val v = Vakit.bugunIcin(this, t)
            val buMu = t == bugun
            val ramazan = Takvim.hicri(t, ayar.hicriFark).ay == 8
            if (ramazan) ramazanVar = true
            val temel = if (buMu) VURGU_YAZI else YAZI
            val renkler = List(7) { i -> if (ramazan && !buMu && (i == 1 || i == 5)) VURGU else temel }
            val s = satir(
                listOf("$g ${Takvim.GUNLER_KISA[t.dayOfWeek.value - 1]}") + v.map { Alarmlar.saat(it) },
                when { buMu -> VURGU; g % 2 == 0 -> zebra; else -> null },
                renkler, buMu || t.dayOfWeek == DayOfWeek.FRIDAY || ramazan
            )
            if (buMu) bugunSatir = s
            tablo.addView(s)
        }
        if (ramazanVar) k.addView(yazi("☾ Ramazan günlerinde İmsak (sahur) ve Akşam (iftar) vurgulanır.", 13f, VURGU, true).apply {
            gravity = Gravity.CENTER
        }, lp(alt = 10))
        k.addView(tablo)
        k.addView(yazi("Vakitler Diyanet İşleri Başkanlığı hesap yöntemiyle cihazınızda hesaplanır.", 12f, YAZI2).apply {
            gravity = Gravity.CENTER
        }, lp(ust = 4))
        k.addView(anaButon("➦  İmsakiyeyi resim olarak paylaş") {
            gorunumPaylas(tablo, "${ayar.konumAdi} · ${Takvim.AYLAR[imsakiyeAy.monthValue - 1]} ${imsakiyeAy.year} İmsakiyesi",
                "İmsakiye: ${ayar.konumAdi}, ${Takvim.AYLAR[imsakiyeAy.monthValue - 1]} ${imsakiyeAy.year}")
        }, lp(ust = 10))
        val sv = kaydirma(k)
        bugunSatir?.let { bs -> sv.post { sv.smoothScrollTo(0, (tablo.top + bs.top - dp(140)).coerceAtLeast(0)) } }
        return sv
    }

    // ------------------------------------------------------------------ ZİKİRMATİK

    /** Hazır zikirler: ad, Arapça, okunuş (sıra: İhlâs, Yûnus duası, Salavat, diğerleri) */
    private val ZIKIRLER = listOf(
        Triple("İhlâs", "قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ",
            "Kul hüvallâhü ehad. Allâhüssamed. Lem yelid ve lem yûled. Ve lem yekün lehû küfüven ehad."),
        Triple("Lâ ilâhe illâ ente", "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ",
            "Lâ ilâhe illâ ente sübhâneke innî küntü mine'z-zâlimîn."),
        Triple("Salavat", "اللَّهُمَّ صَلِّ عَلَى سَيِّدِنَا مُحَمَّدٍ", "Allâhümme salli alâ seyyidinâ Muhammed."),
        Triple("Sübhânallah", "سُبْحَانَ اللَّهِ", "Sübhânallah."),
        Triple("Elhamdülillah", "الْحَمْدُ لِلَّهِ", "Elhamdülillâh."),
        Triple("Allâhu Ekber", "اللَّهُ أَكْبَرُ", "Allâhu ekber."),
        Triple("Lâ ilâhe illallah", "لَا إِلَٰهَ إِلَّا اللَّهُ", "Lâ ilâhe illallâh."),
        Triple("Estağfirullah", "أَسْتَغْفِرُ اللَّهَ", "Estağfirullâh."),
        Triple("Serbest", "", "")
    )
    private val HEDEFLER = listOf(11, 33, 99, 100, 0)

    /** Diyaloglarda her temada okunur giriş kutusu: beyaz kutu, koyu yazı, renkli çerçeve. */
    private fun girdiKutusu(ipucu: String, sayi: Boolean) = EditText(this).apply {
        hint = ipucu
        setTextColor(Color.parseColor("#1E2622"))
        setHintTextColor(Color.parseColor("#8A8F8C"))
        textSize = if (sayi) 22f else 17f
        if (sayi) { inputType = android.text.InputType.TYPE_CLASS_NUMBER; gravity = Gravity.CENTER }
        else setSingleLine()
        background = yuvarlak(Color.WHITE, dpf(12), dp(2), if (tema.koyu) tema.vurgu else VURGU)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        highlightColor = (VURGU and 0x00FFFFFF) or 0x55000000
    }

    private fun sayiSor(baslik: String, mevcut: Int, kaydet: (Int) -> Unit) {
        val e = girdiKutusu("Sayı yazın", true).apply {
            setText(if (mevcut > 0) mevcut.toString() else ""); setSelection(text.length)
        }
        val kap = FrameLayout(this).apply { setPadding(dp(22), dp(12), dp(22), dp(4)); addView(e) }
        AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(baslik).setView(kap)
            .setPositiveButton("Kaydet") { _, _ -> e.text.toString().trim().toIntOrNull()?.let { if (it >= 0) kaydet(it) } }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun gizlilikGoster() {
        val m = """Ezan Vaktim hesap açtırmaz, reklam ve takip aracı içermez. Ortak hatim dışında kişisel verileriniz hiçbir sunucuya gönderilmez.

• Konum: Namaz vakitlerini ve kıble yönünü hesaplamak için yalnızca telefonda kullanılır. İlçe/şehir adı için telefonun konum hizmeti (Geocoder) kullanılabilir.
• Mikrofon: Yalnızca Kur'an Ezber bölümünde mikrofona dokunduğunuzda, okuduğunuzu kontrol etmek için açılır. Ses, telefonunuzun ses tanıma hizmetine (Google) iletilir; uygulama ses kaydı saklamaz.
• İnternet: Kur'an metni, meal ve hafız sesleri alquran.cloud ve everyayah.com'dan; kelime kelime meal Quran.com'dan; Türkçe sesli meal Açık Kuran'dan (acikkuran.com, CC BY-NC-SA 4.0) indirilir ve telefonda saklanır. ${KelimeSes.KAYNAK}.
• Ortak hatim: Halka adı, yöneticinin eklediği grup resmi, girdiğiniz görünen ad, üstlendiğiniz cüzler ve telefonunuza verilen anonim kimlik Google Firebase sunucusunda saklanır. Hesap ya da e-posta istenmez. Grup resmi küçültülerek yüklenir, fotoğraftaki konum bilgisi gönderilmez. Herkese açık hatimlerin adı ve resmi listede herkese görünür; diğer halkaları yalnızca bağlantısı ya da kodu olanlar görebilir.
• Bildirim, alarm ve Rahatsız Etmeyin izinleri: Vakit bildirimi, ezan ve namazda sessize alma için.
• Zikir, namaz takibi, ezber ilerlemesi ve ayarlar yalnızca telefonunuzda tutulur.

İletişim: instagram.com/kabulkapisi"""
        AlertDialog.Builder(this, diyalogTema()).setTitle("Gizlilik").setMessage(m).setPositiveButton("Tamam", null).show()
    }

    private fun sayiSorMetin(baslik: String, ipucu: String, kaydet: (String) -> Unit) {
        val e = girdiKutusu(ipucu, false)
        val kap = FrameLayout(this).apply { setPadding(dp(22), dp(12), dp(22), dp(4)); addView(e) }
        AlertDialog.Builder(this, diyalogTema()).setTitle(baslik).setView(kap)
            .setPositiveButton("Tamam") { _, _ -> kaydet(e.text.toString().trim()) }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun zikirEkle() {
        val ad = girdiKutusu("Zikrin adı (ör. Hasbünallah)", false)
        val hedef = girdiKutusu("Hedef sayı (boş bırakılabilir)", true)
        val kap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(10), dp(22), 0)
            addView(ad); addView(hedef, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Yeni zikir").setView(kap)
            .setPositiveButton("Ekle") { _, _ ->
                val isim = ad.text.toString().trim()
                if (isim.isEmpty()) { toast("Zikir adı boş olamaz"); return@setPositiveButton }
                if (ZIKIRLER.none { it.first == isim } && isim !in ayar.ozelZikirler) ayar.ozelZikirler = ayar.ozelZikirler + isim
                hedef.text.toString().trim().toIntOrNull()?.let { ayar.setZikirHedefi(isim, it) }
                ayar.seciliZikir = isim; goster(Sayfa.ZIKIR)
            }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun titret(ms: Long) {
        if (!ayar.titresim) return
        val v = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java).defaultVibrator
        else getSystemService(Vibrator::class.java)
        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    data class TesbihAdim(val ad: String, val arapca: String, val anlam: String, val hedef: Int)

    private val TESBIHAT = listOf(
        TesbihAdim("Estağfirullah", "أَسْتَغْفِرُ اللَّهَ", "Allah'tan bağışlanma dilerim", 3),
        TesbihAdim("Allâhümme ente's-selâm", "اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ",
            "Allah'ım! Sen selamsın, selamet sendendir. Ey celâl ve ikram sahibi, sen ne yücesin.", 1),
        TesbihAdim("Âyetü'l-Kürsî", "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَنْ ذَا الَّذِي يَشْفَعُ عِنْدَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ",
            "Bakara Sûresi, 255. ayet", 1),
        TesbihAdim("Sübhânallah", "سُبْحَانَ اللَّهِ", "Allah'ı tüm noksan sıfatlardan tenzih ederim", 33),
        TesbihAdim("Elhamdülillah", "الْحَمْدُ لِلَّهِ", "Hamd Allah'a mahsustur", 33),
        TesbihAdim("Allâhu Ekber", "اللَّهُ أَكْبَرُ", "Allah en büyüktür", 33),
        TesbihAdim("Tevhid", "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            "Allah'tan başka ilah yoktur; O tektir, ortağı yoktur. Mülk O'nundur, hamd O'nadır; O her şeye gücü yetendir.", 1),
        TesbihAdim("Dua", "", "Ellerinizi açıp dilediğiniz gibi dua edin", 1)
    )
    private var tesbihatModu = false
    private var tesbihAdim = 0
    private var tesbihSayi = 0

    private fun tesbihat(): View {
        val k = kolon()
        val geri = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        geri.addView(yazi("‹", 30f, VURGU).apply { setPadding(0, 0, dp(12), dp(4)); setOnClickListener { tesbihatModu = false; goster(Sayfa.ZIKIR) } })
        geri.addView(yazi("Zikirmatik'e dön", 13f, YAZI2).apply { setOnClickListener { tesbihatModu = false; goster(Sayfa.ZIKIR) } })
        k.addView(geri)
        k.addView(yazi("Namaz tesbihatı", 24f, YAZI, true).apply { typeface = yaziBaslik }, lp(ust = 6))
        k.addView(yazi("Farz namazdan sonra, adım adım", 13f, YAZI2), lp(ust = 4, alt = 14))
        val adim = TESBIHAT[tesbihAdim]
        k.addView(yazi("Adım ${tesbihAdim + 1} / ${TESBIHAT.size}", 13f, YAZI2, true))
        val cubuk = LinearLayout(this)
        for (i in TESBIHAT.indices) cubuk.addView(View(this).apply {
            background = yuvarlak(if (i <= tesbihAdim) VURGU else CIZGI, dpf(3))
        }, LinearLayout.LayoutParams(0, dp(5), 1f).apply { marginEnd = dp(4) })
        k.addView(cubuk, lp(ust = 6, alt = 16))
        k.addView(yazi(adim.ad, 20f, YAZI, true).apply { gravity = Gravity.CENTER })
        if (adim.arapca.isNotEmpty()) k.addView(TextView(this).apply {
            text = adim.arapca; typeface = trHat; textSize = if (adim.arapca.length > 120) 17f else 24f; setTextColor(VURGU); gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(5), 1f)
        }, lp(ust = 8))
        k.addView(yazi(adim.anlam, 13.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6, alt = 8))

        val kutu = FrameLayout(this)
        val zh = ZikirHalka(this, tema)
        zh.stil = ayar.zikirStil
        kutu.addView(zh, if (ayar.zikirStil == 3) FrameLayout.LayoutParams(-1, dp(230), Gravity.CENTER) else FrameLayout.LayoutParams(dp(230), dp(if (ayar.zikirStil == 1) 262 else 230), Gravity.CENTER))
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        if (ayar.zikirStil == 3) ic.translationY = -dp(34).toFloat()
        if (ayar.zikirStil == 1) ic.translationY = -dp(16).toFloat()
        val sayi = yazi("", 52f, YAZI, true).apply { gravity = Gravity.CENTER; fontFeatureSettings = "tnum" }
        ic.addView(sayi)
        ic.addView(yazi("/ ${adim.hedef}", 15f, YAZI2).apply { gravity = Gravity.CENTER })
        ic.addView(yazi("dokunarak say", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        kutu.addView(ic, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        fun yaz() { sayi.text = tesbihSayi.toString(); zh.oran = tesbihSayi.toFloat() / adim.hedef }
        yaz()
        kutu.isClickable = true
        var kilit = false
        zikirKutu = kutu
        kutu.setOnClickListener {
            if (kilit) return@setOnClickListener   // adım geçişi sırasında fazladan dokunuş sayılmasın
            tesbihSayi++
            yaz()
            if (tesbihSayi >= adim.hedef) {
                titret(400)
                if (tesbihAdim < TESBIHAT.size - 1) { kilit = true; tesbihAdim++; tesbihSayi = 0; handler.postDelayed({ if (sayfa == Sayfa.ZIKIR) goster(Sayfa.ZIKIR) }, 450) }
                else { toast("Tesbihat tamamlandı. Allah kabul etsin"); tesbihAdim = 0; tesbihSayi = 0; tesbihatModu = false; goster(Sayfa.ZIKIR) }
            } else titret(20)
        }
        k.addView(kutu, lp(-1, dp(240), ust = 4))
        k.addView(yazi("Halkaya her dokunuş bir sayar. Hedefe gelince telefon titrer ve siradaki adıma geçilir.", 12.5f, YAZI2).apply {
            gravity = Gravity.CENTER
        }, lp(ust = 10, alt = 14))
        val b = LinearLayout(this)
        b.addView(ikinciButon("Geri al") {
            if (tesbihSayi > 0) tesbihSayi-- else if (tesbihAdim > 0) { tesbihAdim--; tesbihSayi = 0 }
            goster(Sayfa.ZIKIR)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(ikinciButon("Adımı atla") {
            if (tesbihAdim < TESBIHAT.size - 1) { tesbihAdim++; tesbihSayi = 0 }; goster(Sayfa.ZIKIR)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(ikinciButon("Baştan") { tesbihAdim = 0; tesbihSayi = 0; goster(Sayfa.ZIKIR) }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(b)
        return kaydirma(k)
    }

    private fun zikirmatik(): View {
        if (tesbihatModu) return tesbihat()
        val k = kolon()
        k.addView(baslik("Zikirmatik", "Dokunarak sayın, hedefe ulaşınca titreşir"))
        k.addView(anaButon("📿\uFE0E  Namaz tesbihatı (adım adım)") { tesbihatModu = true; goster(Sayfa.ZIKIR) }, lp(alt = 14))
        val secili = ayar.seciliZikir

        val seritKaydir = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val serit = LinearLayout(this)
        fun cip(m: String, sec: Boolean, tikla: () -> Unit, uzun: (() -> Unit)? = null) {
            serit.addView(yazi(m, 14f, if (sec) VURGU_YAZI else YAZI, true).apply {
                background = if (sec) yuvarlak(VURGU, dpf(18)) else yuvarlak(KART, dpf(18), dp(1), CIZGI)
                setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener { tikla() }
                if (uzun != null) setOnLongClickListener { uzun(); true }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        val hazir = ZIKIRLER.filter { it.first != "Serbest" }
        for ((ad, _, _) in hazir) cip(ad, ad == secili, { ayar.seciliZikir = ad; goster(Sayfa.ZIKIR) })
        for (ad in ayar.ozelZikirler) cip("★ $ad", ad == secili, { ayar.seciliZikir = ad; goster(Sayfa.ZIKIR) }) {
            AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
                .setMessage("\"$ad\" zikri silinsin mi?")
                .setPositiveButton("Sil") { _, _ ->
                    ayar.ozelZikirler = ayar.ozelZikirler - ad
                    if (ayar.seciliZikir == ad) ayar.seciliZikir = "İhlâs"
                    goster(Sayfa.ZIKIR)
                }.setNegativeButton("Vazgeç", null).show()
        }
        cip("Serbest", secili == "Serbest", { ayar.seciliZikir = "Serbest"; goster(Sayfa.ZIKIR) })
        cip("＋ Yeni zikir", false, { zikirEkle() })
        seritKaydir.addView(serit)
        k.addView(seritKaydir, lp(alt = 12))
        if (ayar.ozelZikirler.isNotEmpty())
            k.addView(yazi("Eklediğiniz zikri silmek için üzerine basılı tutun.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 8))

        // Seçili zikrin Arapçası ve okunuşu
        ZIKIRLER.firstOrNull { it.first == secili && it.second.isNotEmpty() }?.let { (_, ar, ok) ->
            val c = kart(14)
            c.addView(TextView(this).apply {
                text = ar; typeface = trHat; textSize = 22f; setTextColor(YAZI); gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(5), 1f)
            })
            c.addView(yazi(ok, 13.5f, YAZI2).apply { gravity = Gravity.CENTER; setTypeface(typeface, Typeface.ITALIC) }, lp(ust = 8))
            k.addView(c)
        }

        val hedef = ayar.zikirHedefi(secili)
        val kutu = FrameLayout(this)
        val zh = ZikirHalka(this, tema)
        zh.stil = ayar.zikirStil
        kutu.addView(zh, if (ayar.zikirStil == 3) FrameLayout.LayoutParams(-1, dp(230), Gravity.CENTER) else FrameLayout.LayoutParams(dp(230), dp(if (ayar.zikirStil == 1) 262 else 230), Gravity.CENTER))
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        if (ayar.zikirStil == 3) ic.translationY = -dp(34).toFloat()
        if (ayar.zikirStil == 1) ic.translationY = -dp(16).toFloat()
        val sayi = yazi("", 54f, YAZI, true).apply { gravity = Gravity.CENTER; fontFeatureSettings = "tnum" }
        val hedefYazi = yazi("", 14f, YAZI2).apply { gravity = Gravity.CENTER }
        ic.addView(sayi, lp(ust = 4))
        ic.addView(hedefYazi)
        kutu.addView(ic, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val bilgi = yazi("", 13.5f, YAZI2).apply { gravity = Gravity.CENTER }
        fun yaz() {
            val s = ayar.zikirSayisi(secili)
            zh.tane = if (hedef in 2..99) hedef else 33; zh.sayac = s
            if (hedef > 0) {
                sayi.text = (if (s > 0 && s % hedef == 0) hedef else s % hedef).toString()
                hedefYazi.text = "/ $hedef"
                zh.oran = if (s > 0 && s % hedef == 0) 1f else (s % hedef).toFloat() / hedef
            } else { sayi.text = s.toString(); hedefYazi.text = "hedefsiz"; zh.oran = 0f }
            bilgi.text = "Bu zikir toplam: $s   •   Tamamlanan tur: ${if (hedef > 0) s / hedef else 0}\nTüm zikirler: ${ayar.zikirToplam}"
        }
        yaz()
        kutu.isClickable = true
        zikirKutu = kutu
        kutu.setOnClickListener {
            ayar.setZikirSayisi(secili, ayar.zikirSayisi(secili) + 1)
            ayar.zikirToplam = ayar.zikirToplam + 1
            HayirKapisi.zikirSay(this)
            yaz()
            kutu.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).withEndAction {
                kutu.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
            }.start()
            val s = ayar.zikirSayisi(secili)
            if (hedef > 0 && s % hedef == 0) { titret(450); toast("Tur tamamlandı ✓ (${s / hedef}. tur)") }
            else titret(20)
        }
        k.addView(kutu, lp(-1, dp(if (ayar.zikirStil == 1) 272 else 240)))
        val stilAdlari = listOf("Halka", "Tesbih", "Yay", "Boncuk dizisi")
        k.addView(ikinciButon("🎨  Görünümü değiştir · ${stilAdlari[ayar.zikirStil.coerceIn(0, 3)]}") {
            ayar.zikirStil = (ayar.zikirStil + 1) % 4; goster(Sayfa.ZIKIR)
        }, lp(ust = 6))
        k.addView(bilgi, lp(ust = 10, alt = 16))

        // Hedef
        k.addView(yazi("Hedef", 15.5f, YAZI, true), lp(alt = 8))
        val hs = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        hs.addView(secimSeridi(HEDEFLER.map { if (it == 0) "∞" else it.toString() }, HEDEFLER.indexOf(hedef)) {
            ayar.setZikirHedefi(secili, HEDEFLER[it]); goster(Sayfa.ZIKIR)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
        hs.addView(yazi(if (hedef !in HEDEFLER) "✎ $hedef" else "✎ Yaz", 13.5f, if (hedef !in HEDEFLER) VURGU_YAZI else YAZI, true).apply {
            gravity = Gravity.CENTER
            background = if (hedef !in HEDEFLER) yuvarlak(VURGU, dpf(14)) else yuvarlak(KART, dpf(14), dp(1), CIZGI)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { sayiSor("Hedef sayıyı yazın", hedef) { ayar.setZikirHedefi(secili, it); goster(Sayfa.ZIKIR) } }
        })
        k.addView(hs)

        // Sayıyı elle yaz / sıfırla
        val alt = LinearLayout(this)
        alt.addView(ikinciButon("✎  Sayıyı elle yaz") {
            sayiSor("Çektiğiniz sayıyı yazın", ayar.zikirSayisi(secili)) { yeni ->
                val fark = yeni - ayar.zikirSayisi(secili)
                ayar.setZikirSayisi(secili, yeni)
                if (fark > 0) ayar.zikirToplam = ayar.zikirToplam + fark   // toplam yalnız artar (sıfırlamayla tutarlı)
                goster(Sayfa.ZIKIR)
            }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        alt.addView(ikinciButon("↺  Sıfırla") {
            AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
                .setMessage("\"$secili\" sayacı sıfırlansın mı?")
                .setPositiveButton("Sıfırla") { _, _ -> ayar.setZikirSayisi(secili, 0); goster(Sayfa.ZIKIR) }
                .setNegativeButton("Vazgeç", null).show()
        }, LinearLayout.LayoutParams(0, -2, 0.8f))
        k.addView(alt, lp(ust = 14))
        k.addView(anahtar("Titreşim", "Her dokunuşta hafif titreşim", ayar.titresim) { ayar.titresim = it }, lp(ust = 10))
        k.addView(anahtar("Ses tuşuyla say", "Telefonun ses açma/kısma tuşu da bir sayar", ayar.sesTusuZikir) { ayar.sesTusuZikir = it }, lp(ust = 6))
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ NAMAZ TAKİBİ

    private var takipSekme = 0
    private var takipGun: LocalDate = LocalDate.now()
    private var sonKazaEkleme = 0

    private fun takipDurumAdi(d: Int) = when (d) { 1 -> "Kılındı"; 2 -> "Kılınmadı (kaza)"; else -> "İşaretlenmedi" }

    private fun takipSecenek(t: LocalDate, i: Int, sonra: () -> Unit) {
        AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("${Takip.VAKITLER[i]} namazı")
            .setItems(arrayOf("✓  Kıldım", "✕  Kılamadım (kazaya ekle)", "○  Temizle")) { _, w ->
                Takip.ayarla(this, t, i, when (w) { 0 -> 1; 1 -> 2; else -> 0 }); sonra()
            }.show()
    }

    private fun takipDaire(d: Int, girdi: Boolean, boyut: Int): TextView = yazi(
        when (d) { 1 -> "✓"; 2 -> "✕"; else -> "" }, 16f,
        when (d) { 1 -> VURGU_YAZI; 2 -> HATA; else -> YAZI2 }, true
    ).apply {
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            when (d) {
                1 -> setColor(VURGU)
                2 -> { setColor(Color.TRANSPARENT); setStroke(dp(2), HATA) }
                else -> { setColor(Color.TRANSPARENT); setStroke(dp(2), if (girdi) VURGU else CIZGI) }
            }
        }
        alpha = if (girdi || d != 0) 1f else 0.45f
        layoutParams = LinearLayout.LayoutParams(dp(boyut), dp(boyut))
    }

    /** Ana sayfadaki namaz kartı: işaretleyince sayfa yeniden çizilmez, yalnız kart yerinde güncellenir */
    private fun bugunNamazlari(durum: Durum, vakitler: LongArray): View {
        val kap = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        lateinit var ciz: (Int) -> Unit
        ciz = { efekt -> kap.removeAllViews(); kap.addView(namazKarti(durum, vakitler, efekt) { ciz(it) }) }
        ciz(-1)
        return kap
    }

    /** Dokunulan dairede küçük bir "pıt" efekti: dalga halkası ve yaylanma */
    private fun dokunmaEfekti(hedef: View, renk: Int) {
        hedef.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        hedef.scaleX = 0.7f; hedef.scaleY = 0.7f
        hedef.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
        val ebeveyn = hedef.parent as? FrameLayout ?: return
        val halka = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), renk) } }
        ebeveyn.addView(halka, FrameLayout.LayoutParams(hedef.layoutParams.width, hedef.layoutParams.height, Gravity.CENTER))
        halka.alpha = 0.8f
        halka.animate().scaleX(1.7f).scaleY(1.7f).alpha(0f).setDuration(520).withEndAction { ebeveyn.removeView(halka) }.start()
        // yayılan küçük parıltılar
        for (j in 0 until 6) {
            val nokta = View(this).apply { background = yuvarlak(renk, dpf(3)) }
            ebeveyn.addView(nokta, FrameLayout.LayoutParams(dp(5), dp(5), Gravity.CENTER))
            val aci = Math.toRadians(j * 60.0 + 30)
            nokta.animate().translationX((Math.cos(aci) * dp(30)).toFloat()).translationY((Math.sin(aci) * dp(30)).toFloat())
                .alpha(0f).setDuration(480).withEndAction { ebeveyn.removeView(nokta) }.start()
        }
    }

    private fun namazKarti(durum: Durum, vakitler: LongArray, efekt: Int, yenile: (Int) -> Unit): View {
        val bugun = LocalDate.now()
        val g = Takip.gun(this, bugun)
        val c = kart(14)
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi("Bugünün namazları", 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        val seri = Takip.seri(this)
        if (seri > 0) ust.addView(yazi("☪ $seri gün", 12f, VURGU, true).apply {
            background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(10)); setPadding(dp(8), dp(3), dp(8), dp(3))
        }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        ust.addView(yazi("${g.count { it == 1 }}/5", 16f, VURGU, true))
        c.addView(ust)
        val simdi = System.currentTimeMillis()
        c.clipChildren = false; c.clipToPadding = false
        val sira = LinearLayout(this).apply { gravity = Gravity.CENTER; clipChildren = false; clipToPadding = false }
        for (i in 0 until 5) {
            val girdi = vakitler[Takip.VAKIT_INDEX[i]] <= simdi
            val k = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; clipChildren = false; clipToPadding = false
                setOnClickListener {
                    if (!girdi) { toast("${Takip.VAKITLER[i]} vakti henüz girmedi"); return@setOnClickListener }
                    Takip.ayarla(this@MainActivity, bugun, i, if (g[i] == 1) 0 else 1); yenile(i)
                }
                setOnLongClickListener { takipSecenek(bugun, i) { yenile(i) }; true }
            }
            val daireKap = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
            val daire = takipDaire(g[i], girdi, 42)
            daireKap.addView(daire, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
            k.addView(daireKap, LinearLayout.LayoutParams(dp(42), dp(42)))
            if (efekt == i) daire.post { dokunmaEfekti(daire, VURGU) }
            k.addView(yazi(Takip.VAKITLER[i], 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 5))
            sira.addView(k, LinearLayout.LayoutParams(0, -2, 1f))
        }
        c.addView(sira, lp(ust = 12))
        // Şimdiki vakit için hızlı "Kıldım"
        val ti = Takip.VAKIT_INDEX.indexOf(durum.simdikiIndex)
        if (ti >= 0 && g[ti] == 0) {
            val h = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x18000000, dpf(14))
                setPadding(dp(12), dp(10), dp(10), dp(10))
            }
            val hk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            hk.addView(yazi("${VakitHesap.ADLAR[durum.simdikiIndex]} vakti girdi", 14f, YAZI, true))
            hk.addView(yazi("Kıldıysanız işaretleyin", 12f, YAZI2), lp(ust = 2))
            h.addView(hk, LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(anaButon("✓ Kıldım") { Takip.ayarla(this, bugun, ti, 1); yenile(ti) }.apply {
                setPadding(dp(16), dp(9), dp(16), dp(9))
            })
            c.addView(h, lp(ust = 12))
        }
        c.addView(yazi("Dokun: kıldım · Basılı tut: diğer seçenekler", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        return c
    }

    private fun takipSayfasi(): View {
        val k = kolon()
        val bugun = LocalDate.now()
        val bg = Takip.gun(this, bugun)
        k.addView(baslik("Namaz Takibi", "Bugün ${bg.count { it == 1 }}/5 · Seri ${Takip.seri(this)} gün"))
        k.addView(secimSeridi(listOf("Günlük", "Kaza"), takipSekme) { takipSekme = it; goster(Sayfa.TAKIP) }, lp(alt = 14))

        if (takipSekme == 0) {
            val t = takipGun
            val g = Takip.gun(this, t)
            val v = Vakit.bugunIcin(this, t)
            val simdi = System.currentTimeMillis()
            val c = kart(12)
            c.addView(yazi(if (t == bugun) "Bugün" else Takip.let { "${t.dayOfMonth} ${Takvim.AYLAR[t.monthValue - 1]} ${Takvim.GUNLER[t.dayOfWeek.value - 1]}" },
                16f, YAZI, true), lp(alt = 8))
            for (i in 0 until 5) {
                val vi = Takip.VAKIT_INDEX[i]
                val girdi = v[vi] <= simdi
                val satir = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = yuvarlak(if (tema.koyu) Color.parseColor("#0FFFFFFF") else Color.parseColor("#08000000"), dpf(14))
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    alpha = if (girdi || g[i] != 0) 1f else 0.5f
                    setOnClickListener {
                        if (!girdi) { toast("Vakit henüz girmedi"); return@setOnClickListener }
                        Takip.ayarla(this@MainActivity, t, i, if (g[i] == 1) 0 else 1); goster(Sayfa.TAKIP)
                    }
                    setOnLongClickListener { takipSecenek(t, i) { goster(Sayfa.TAKIP) }; true }
                }
                satir.addView(yazi(IKONLAR[vi], 18f, VURGU), LinearLayout.LayoutParams(dp(32), -2))
                val ks = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                ks.addView(yazi(Takip.VAKITLER[i], 16f, YAZI, true))
                ks.addView(yazi("${Alarmlar.saat(v[vi])} · ${if (!girdi && g[i] == 0) "Vakti girmedi" else takipDurumAdi(g[i])}", 12.5f,
                    if (g[i] == 2) HATA else VURGU), lp(ust = 2))
                satir.addView(ks, LinearLayout.LayoutParams(0, -2, 1f))
                satir.addView(yazi("⋯", 20f, YAZI2).apply {
                    setPadding(dp(10), 0, dp(12), 0)
                    setOnClickListener { takipSecenek(t, i) { goster(Sayfa.TAKIP) } }
                })
                satir.addView(takipDaire(g[i], girdi, 36))
                c.addView(satir, lp(alt = 7))
            }
            c.addView(yazi("Dokun: kıldım · Basılı tut veya ⋯: diğer seçenekler", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            k.addView(c)

            // Bu hafta
            val hk = kart(12)
            hk.addView(yazi("Bu hafta", 16f, YAZI, true), lp(alt = 10))
            val pzt = bugun.minusDays((bugun.dayOfWeek.value - 1).toLong())
            val sira = LinearLayout(this)
            for (j in 0 until 7) {
                val gun = pzt.plusDays(j.toLong())
                val gg = Takip.gun(this, gun)
                val n = gg.count { it == 1 }
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    setOnClickListener { if (!gun.isAfter(bugun)) { takipGun = gun; goster(Sayfa.TAKIP) } }
                }
                col.addView(yazi(Takvim.GUNLER_KISA[j], 11.5f, YAZI2).apply { gravity = Gravity.CENTER })
                col.addView(yazi(gun.dayOfMonth.toString(), 14f, if (n == 5) VURGU_YAZI else YAZI, true).apply {
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        when {
                            n == 5 -> setColor(VURGU)
                            n > 0 -> { setColor(Color.TRANSPARENT); setStroke(dp(2), VURGU) }
                            else -> setColor(Color.TRANSPARENT)
                        }
                        if (gun == takipGun) setStroke(dp(2), YAZI)
                    }
                }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { topMargin = dp(6) })
                col.addView(yazi(if (gun.isAfter(bugun)) "" else "$n/5", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
                sira.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            }
            hk.addView(sira)
            k.addView(hk)

            // Son 30 gün
            // Payda: yalnızca vakti girmiş ve işaretlenmiş (kılındı/kılınmadı) vakitler
            var kil = 0; var top = 0
            val simdiMs = System.currentTimeMillis()
            for (d in 0 until 30) {
                val t = bugun.minusDays(d.toLong()); val gg = Takip.gun(this, t)
                val vk = if (d == 0) Vakit.bugunIcin(this, t) else null
                for (i in 0 until 5) {
                    if (gg[i] == 1) { kil++; top++ }
                    else if (gg[i] == 2) top++
                    else if (d > 0 && gg.any { it != 0 }) top++               // o gün takip edilmiş ama bu vakit boş
                    else if (d == 0 && vk != null && vk[Takip.VAKIT_INDEX[i]] < simdiMs - 3 * 3600_000L && gg.any { it != 0 }) top++
                }
            }
            if (top == 0) top = 1
            val sk = kart(12)
            sk.addView(yazi("Son 30 gün", 16f, YAZI, true))
            sk.addView(yazi("$kil / $top vakit kılındı  (%${kil * 100 / top})", 14f, YAZI2), lp(ust = 4))
            val bar = FrameLayout(this).apply { background = yuvarlak(CIZGI, dpf(5)) }
            bar.addView(View(this).apply { background = yuvarlak(VURGU, dpf(5)) },
                FrameLayout.LayoutParams(0, -1).apply { width = 0 })
            sk.addView(bar, lp(-1, dp(10), ust = 10))
            bar.post { (bar.getChildAt(0).layoutParams as FrameLayout.LayoutParams).width = bar.width * kil / top; bar.getChildAt(0).requestLayout() }
            k.addView(sk)
        } else {
            val c = kart(12)
            var toplam = 0
            for (i in 0 until 6) toplam += Takip.kaza(this, i)
            c.addView(yazi("Kaza borcu", 16f, YAZI, true))
            c.addView(yazi("Toplam $toplam vakit · Kılınan kaza: ${Takip.kazaKilinan(this)}", 13f, YAZI2), lp(ust = 3, alt = 10))
            for (i in 0 until 7) {
                if (i == 6) c.addView(yazi("Oruç", 13f, YAZI2, true), lp(ust = 10))
                val satir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(7)) }
                satir.addView(yazi(Takip.KAZA_ADLARI[i], 15.5f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
                fun b(m: String, f: () -> Unit) = yazi(m, 17f, YAZI, true).apply {
                    gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(12), dp(1), CIZGI); setOnClickListener { f() }
                }
                satir.addView(b("−") { Takip.setKaza(this, i, Takip.kaza(this, i) - 1); goster(Sayfa.TAKIP) }, LinearLayout.LayoutParams(dp(44), dp(44)))
                satir.addView(yazi(Takip.kaza(this, i).toString(), 16f, YAZI, true).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener { sayiSor("${Takip.KAZA_ADLARI[i]} kaza sayısı", Takip.kaza(this@MainActivity, i)) { Takip.setKaza(this@MainActivity, i, it); goster(Sayfa.TAKIP) } }
                }, LinearLayout.LayoutParams(dp(58), -2))
                satir.addView(b("+") { Takip.setKaza(this, i, Takip.kaza(this, i) + 1); goster(Sayfa.TAKIP) }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) })
                satir.addView(yazi(if (i == 6) "Tuttum" else "Kıldım", 12.5f, VURGU_YAZI, true).apply {
                    gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(12)); setPadding(dp(10), dp(8), dp(10), dp(8))
                    setOnClickListener {
                        if (Takip.kaza(this@MainActivity, i) > 0) { Takip.kazaKildim(this@MainActivity, i); toast("Allah kabul etsin"); goster(Sayfa.TAKIP) }
                    }
                })
                c.addView(satir)
            }
            k.addView(c)
            val hc = kart(12)
            hc.addView(yazi("Kaza borcunu hesapla", 16f, YAZI, true))
            hc.addView(yazi("Kılamadığınız yıl sayısını girin; her vakte ve vitire yılda 365 kaza eklenir. Kılınmadı olarak işaretlediğiniz namazlar da otomatik eklenir.",
                12.5f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 4, alt = 10))
            hc.addView(anaButon("＋ Yıl olarak ekle") {
                sayiSor("Kaç yıllık kaza eklensin?", 0) { y ->
                    if (y <= 0) return@sayiSor
                    AlertDialog.Builder(this, diyalogTema()).setTitle("Emin misiniz?")
                        .setMessage("Her vakte ve vitire ${y * 365} kaza eklenecek (toplam ${y * 365 * 6}). Gerekirse geri alabilirsiniz.")
                        .setPositiveButton("Ekle") { _, _ ->
                            for (i in 0 until 6) Takip.setKaza(this, i, Takip.kaza(this, i) + y * 365)
                            goster(Sayfa.TAKIP)
                            android.widget.Toast.makeText(this, "$y yıllık kaza eklendi", android.widget.Toast.LENGTH_LONG).show()
                            sonKazaEkleme = y
                        }.setNegativeButton("Vazgeç", null).show()
                }
            })
            if (sonKazaEkleme > 0) hc.addView(ikinciButon("↶ Son eklemeyi geri al (${sonKazaEkleme} yıl)") {
                for (i in 0 until 6) Takip.setKaza(this, i, Takip.kaza(this, i) - sonKazaEkleme * 365)
                sonKazaEkleme = 0; goster(Sayfa.TAKIP)
            }, lp(ust = 8))
            k.addView(hc)
        }
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ KUR'AN

    private var secilenSure = 1
    private var kuranArama = ""
    private var medya: android.media.MediaPlayer? = null
    private var caliyor = -1
    private var hatimSayfa = 0
    private var donguBas = -1
    private var tekrarSayac = 0
    private val hatimSayac = Runnable {
        if (sayfa == Sayfa.SURE && okunanSayfa == hatimSayfa) {
            val bitti = Hatim.okundu(this, hatimSayfa)
            if (OkumaPlani.kontrol(this)) { toast("✓ Bugünkü okuman tamam · +25 puan"); handler.postDelayed({ kutlamaKontrol() }, 800) }
            if (bitti) hatimBitti()
        }
    }

    private fun hatimBitti() {
        kutla()
        AlertDialog.Builder(this, diyalogTema()).setTitle("🎉 Hatim tamamlandı!")
            .setMessage("Allah kabul etsin. Bu ${Hatim.tamamlanan(this) + 1}. hatminiz. Yeni hatme başlansın mı?")
            .setPositiveButton("Yeni hatim") { _, _ -> Hatim.yeniHatim(this, true) }
            .setNegativeButton("Sonra", null).show()
    }
    private var ayetKartlari = mutableListOf<View>()
    private var sureAyetleri: List<Ayet> = emptyList()

    private fun medyaDurdur(sonrakiDe: Boolean = true) {
        medya?.let { runCatching { it.stop() }; it.release() }
        medya = null; caliyor = -1; sesliMealSure = 0
        if (sonrakiDe) sonrakiBirak()
    }

    // ---- Kesintisiz dinleme: sonraki ayetin sesi, çalan ayet bitmeden hazırlanır
    private var sonrakiMp: android.media.MediaPlayer? = null
    private var sonrakiAnahtar = ""
    private var sonrakiHazir = false
    private fun sonrakiBirak() {
        sonrakiMp?.let { runCatching { it.release() } }
        sonrakiMp = null; sonrakiAnahtar = ""; sonrakiHazir = false
    }
    private fun sesAnahtar(sure: Int, ayet: Int) = "${ayar.hafiz}|$sure|$ayet"
    /** Okunacak bir sonraki ayeti önceden açar (çalmaz) */
    private fun sonrakiHazirla(sure: Int, ayet: Int) {
        val an = sesAnahtar(sure, ayet)
        if (an == sonrakiAnahtar && sonrakiMp != null) return
        sonrakiBirak()
        val mp = android.media.MediaPlayer()
        runCatching {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(SesOnbellek.kaynak(this, ayar.hafiz, sure, ayet))
            mp.setOnPreparedListener { if (sonrakiMp === mp) sonrakiHazir = true }
            mp.setOnErrorListener { _, _, _ -> if (sonrakiMp === mp) sonrakiBirak() else runCatching { mp.release() }; true }
            sonrakiMp = mp; sonrakiAnahtar = an; sonrakiHazir = false
            mp.prepareAsync()
        }.onFailure { runCatching { mp.release() }; if (sonrakiMp === mp) { sonrakiMp = null; sonrakiAnahtar = "" } }
    }
    /** i. ayetten sonra okunacak ayet (sayfa bitince sonraki sayfanın ilk ayeti) */
    private fun sonrakiAyet(i: Int): Pair<Int, Int>? {
        if (dinleModu == 1) return null
        val a = sayfaAyetleri.getOrNull(i) ?: return null
        if (dinleModu == 3 && a.ayet >= Kuran.sureler[a.sure - 1].ayetSayisi) return null
        sayfaAyetleri.getOrNull(i + 1)?.let { return it.sure to it.ayet }
        if (donguBas >= 0) return sayfaAyetleri.getOrNull(donguBas)?.let { it.sure to it.ayet }
        if (dinleModu == 2) return null
        return if (a.ayet < Kuran.sureler[a.sure - 1].ayetSayisi) a.sure to a.ayet + 1 else if (a.sure < 114) a.sure + 1 to 1 else null
    }

    private var kuranSekme = 0
    private var kuranSira = 0   // 0 Kur'an sırası, 1 nüzul, 2 harf
    private var girisYonu = 0
    private var okunanSayfa = 1
    private var hedefSure = 0
    private var hedefAyet = 0
    private var sayfaAyetleri: List<SayfaAyet> = emptyList()
    private var sesListesi: List<String> = emptyList()
    private val ayetYerleri = mutableMapOf<Int, Triple<TextView, Int, Int>>()
    private var vurguSpan: Any? = null
    private var vurguMetin: TextView? = null
    private var barAlt: TextView? = null

    private val medineYazi: Typeface? by lazy { runCatching { resources.getFont(R.font.amiri_quran) }.getOrNull() }
    private val bilgisayarYazi: Typeface? by lazy { runCatching { resources.getFont(R.font.scheherazade) }.getOrNull() }
    private val bilgisayarKalin: Typeface? by lazy { runCatching { resources.getFont(R.font.scheherazade_kalin) }.getOrNull() }
    /** Seçili Kur'an yazısı: Medine mushafı ya da bilgisayar yazısı */
    private val mushafYazi: Typeface?
        get() = when (ayar.kuranYazi) { 1 -> bilgisayarYazi; 2 -> bilgisayarKalin; 3 -> nesihYazi ?: bilgisayarYazi; else -> medineYazi }
    /** Kur'an okuyucu dışındaki tüm Arapça yazılar: Türkiye hattı (Scheherazade New temelli, değiştirilmiş) */
    private val trHat: Typeface by lazy { bilgisayarYazi ?: Typeface.DEFAULT }
    private val nesihYazi: Typeface? by lazy { runCatching { resources.getFont(R.font.noto_nesih) }.getOrNull() }

    /** Okuyucu temaları: (ad, zemin, yazı, ikincil, süs rengi) */
    private val KURAN_TEMALAR = listOf(
        listOf("Beyaz", "#FFFFFF", "#111111", "#555555", "#2E7D66"),
        listOf("Krem", "#FBF3DF", "#1E1A12", "#6B5E45", "#8A6A1F"),
        listOf("Gece", "#121417", "#ECE8DD", "#9AA0A6", "#C9A44C"),
        listOf("Yeşil", "#E9F4EC", "#0F241A", "#4C6B58", "#1F6B4F")
    )
    private fun kt(i: Int) = Color.parseColor(KURAN_TEMALAR[ayar.kuranTema.coerceIn(0, 3)][i])

    private fun okuAc(sayfa: Int, sure: Int = 0, ayet: Int = 0) {
        okunanSayfa = sayfa.coerceIn(1, Mushaf.SAYFA_SAYISI); hedefSure = sure; hedefAyet = ayet
        goster(Sayfa.SURE)
    }

    @Volatile private var indiriliyor = false
    /** 604 sayfanın metnini ve seçili meali indirir (internetsiz okuma için) */
    private fun tumunuIndir() {
        if (indiriliyor) { toast("İndirme zaten sürüyor"); return }
        indiriliyor = true
        val uc = applicationContext; val meal = ayar.mealKaynak; val sade = ayar.kuranYazi != 0; val tj = ayar.tecvidRenk && !sade
        toast("Kur'an indiriliyor… Bildirimden takip edebilirsiniz")
        Thread {
            var hata = 0
            for (p in 1..Mushaf.SAYFA_SAYISI) {
                if (runCatching { Mushaf.yukle(uc, p, meal, tj, sade) }.isFailure) { hata++; Thread.sleep(1500) }
                if (p % 20 == 0 || p == Mushaf.SAYFA_SAYISI)
                    Alarmlar.bildir(uc, 60, "Kur'an indiriliyor", "$p / ${Mushaf.SAYFA_SAYISI} sayfa", sessiz = true)
                if (hata > 40) break
            }
            indiriliyor = false
            Alarmlar.bildir(uc, 60, if (hata == 0) "Kur'an indirildi" else "İndirme tamamlanamadı",
                if (hata == 0) "Artık internetsiz okuyabilirsiniz." else "$hata sayfa indirilemedi. İnternet bağlantısını kontrol edip tekrar deneyin.", sessiz = true)
        }.start()
    }

    /** Kur'an sekmesinin başı: plan, hatim ve kaldığın yer tek kartta */
    private fun okumaKarti(): View {
        val c = kart(16)
        val plan = OkumaPlani.aktif(this)
        val hedef = if (plan) OkumaPlani.hedef(this) else Hatim.hedef(this)
        val bugun = Hatim.bugun(this)
        val tamam = bugun >= hedef
        val okunan = Hatim.okunanSayi(this)
        val sp = if (plan) OkumaPlani.basSayfa(this) else Hatim.ilkOkunmamis(this)
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(etiket("Bugünkü okuma"), LinearLayout.LayoutParams(0, -2, 1f))
        val seri = if (plan) OkumaPlani.seri(this) else 0
        if (seri > 0) ust.addView(yazi("📿 $seri gün", 13f, VURGU, true).apply { setPadding(0, 0, dp(10), 0) })
        ust.addView(yazi("⋯", 22f, YAZI2, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(10), 0, dp(4), dp(6)); contentDescription = "Okuma seçenekleri"
            setOnClickListener { okumaSecenekleri() }
        })
        c.addView(ust)
        c.addView(yazi(if (tamam) "✓ Bugünkü okuman tamam" else "${Kuran.sureler[Mushaf.sureOf(sp) - 1].ad} Sûresi", 23f, if (tamam) VURGU else YAZI, true).apply { typeface = yaziBaslik }, lp(ust = 6))
        c.addView(yazi(if (tamam) "İstersen ${if (sp <= 1) "baştan" else "${sp - 1}. sayfadan"} devam edebilirsin" else "${Mushaf.sayfaYazi(sp)} · Cüz ${Mushaf.cuzOf(sp)}", 13f, YAZI2), lp(ust = 2))
        val bar = FrameLayout(this).apply { background = yuvarlak(CIZGI, dpf(4)) }
        val dolu = View(this).apply { background = yuvarlak(VURGU, dpf(4)) }
        bar.addView(dolu, FrameLayout.LayoutParams(0, -1))
        c.addView(bar, lp(-1, dp(8), ust = 12))
        val oran = if (hedef > 0) minOf(bugun, hedef).toFloat() / hedef else 0f
        bar.post { dolu.layoutParams.width = (bar.width * oran).toInt(); dolu.requestLayout() }
        val alt = LinearLayout(this)
        alt.addView(yazi("Bugün $bugun / $hedef sayfa", 12.5f, YAZI2), LinearLayout.LayoutParams(0, -2, 1f))
        alt.addView(yazi("Hatim %${okunan * 100 / Mushaf.SAYFA_SAYISI}" + (Hatim.tamamlanan(this).takeIf { it > 0 }?.let { " · $it hatim" } ?: ""), 12.5f, YAZI2))
        c.addView(alt, lp(ust = 6))
        c.addView(anaButon(if (tamam || okunan > 0) "📖  Okumaya devam et" else "📖  Okumaya başla") { okuAc(sp) }, lp(ust = 12))
        val ks = ayar.kaldigiSayfa
        if (ks > 0 && ks != sp) c.addView(yazi("Son açtığın: ${Kuran.sureler[Mushaf.sureOf(ks) - 1].ad} Sûresi, ${Mushaf.sayfaYazi(ks)}  ›", 13f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(2))
            // Yazıdaki sûreye git (ör. Nâs; aynı sayfadaki İhlâs'ta kalmasın)
            setOnClickListener { val ksu = Mushaf.sureOf(ks); okuAc(ks, ksu, if (Mushaf.SURE_SAYFA[ksu - 1] == ks) 1 else 0) }
        })
        if (!plan) c.addView(yazi("Okuma planı kur  ›", 13f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(2)); setOnClickListener { okumaPlaniPenceresi() }
        })
        return c
    }

    /** ⋯ menüsü: plan, günlük hedef, yeni hatim */
    private fun okumaSecenekleri() {
        val plan = OkumaPlani.aktif(this)
        val ogeler = mutableListOf<Pair<String, () -> Unit>>()
        ogeler += (if (plan) "Okuma planını düzenle" else "Okuma planı kur") to { okumaPlaniPenceresi() }
        if (!plan) ogeler += "Günlük hedef: ${Hatim.hedef(this)} sayfa" to {
            val hs = listOf(1, 2, 5, 10, 20)
            AlertDialog.Builder(this, diyalogTema()).setTitle("Günlük hedef")
                .setSingleChoiceItems(hs.map { "$it sayfa" }.toTypedArray(), hs.indexOf(Hatim.hedef(this))) { d, i -> Hatim.setHedef(this, hs[i]); d.dismiss(); goster(Sayfa.KURAN) }
                .setNegativeButton("Vazgeç", null).show()
        }
        if (Hatim.okunanSayi(this) > 0) ogeler += "Yeni hatme başla" to {
            AlertDialog.Builder(this, diyalogTema()).setMessage("Okunan sayfalar sıfırlansın mı?")
                .setPositiveButton("Sıfırla") { _, _ -> Hatim.yeniHatim(this, false); goster(Sayfa.KURAN) }
                .setNegativeButton("Vazgeç", null).show()
        }
        AlertDialog.Builder(this, diyalogTema())
            .setItems(ogeler.map { it.first }.toTypedArray()) { _, i -> ogeler[i].second() }
            .setNegativeButton("Kapat", null).show()
    }

    /** Ezber, Öğreniyorum ve Ortak hatim: yan yana üç kutu */
    /** Çok okunan ayeti açar: okumada o ayete gider, ezberde o aralıkla ezber çalışmasını başlatır */
    private fun mesurAyetAc(a: MesurAyetler.Ayet, ezber: Boolean) {
        if (ezber) {
            ezAralikKur(a.sure, a.bas..a.son)
            ezberSure = a.sure; ezberAyet = 0; ezberBaslaAyet = if (Mushaf.kisaSure(this, a.sure) && a.bas > 1) a.bas else 0; ezSureDurumu = -1
            goster(Sayfa.EZBER_CALIS)
        } else okuAc(Mushaf.ayetSayfasi(this, a.sure, a.bas), a.sure, a.bas)
    }

    /** "Çok okunan ayetler": yatay kaydırılan kısayol şeridi (Âyetü'l-Kürsî, Âmenerrasûlü…) */
    private fun mesurAyetSeridi(ezber: Boolean, sonra: (() -> Unit)? = null): View {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kap.addView(yazi(if (ezber) "⭐ Çok okunan ayetleri ezberle" else "⭐ Çok okunan ayetler", 15.5f, YAZI, true), lp(alt = 8))
        val sira = LinearLayout(this)
        MesurAyetler.LISTE.forEach { a ->
            sira.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = yuvarlak(KART, dpf(14), dp(1), CIZGI)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                addView(yazi(a.ad, 14f, YAZI, true).apply { maxLines = 1 })
                addView(yazi(a.yer, 11.5f, VURGU).apply { maxLines = 1 }, lp(ust = 2))
                setOnClickListener { sonra?.invoke(); mesurAyetAc(a, ezber) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        kap.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sira) })
        return kap.apply { layoutParams = lp(alt = 14) }
    }

    private fun kuranKisayollari(): View {
        val r = LinearLayout(this)
        fun kutu(res: Int, ad: String, alt: String, tikla: () -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
            if (!tema.koyu) elevation = dpf(2)
            setPadding(dp(6), dp(12), dp(6), dp(12))
            addView(bolumGorsel(res), LinearLayout.LayoutParams(dp(52), dp(52)))
            addView(yazi(ad, 14.5f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 8))
            addView(yazi(alt, 11.5f, YAZI2).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 1))
            setOnClickListener { tikla() }
        }
        val lpk = { son: Boolean -> LinearLayout.LayoutParams(0, -2, 1f).apply { if (!son) marginEnd = dp(8) } }
        r.addView(kutu(R.drawable.bolum_ezber, "Ezber", Ezber.seri(this).let { if (it > 0) "Seri $it gün" else "Sesli oku" }) { goster(Sayfa.EZBER) }, lpk(false))
        r.addView(kutu(R.drawable.bolum_ogren, "Öğren", "${Ogren.tamamSayi(this)}/${Ogren.DERSLER.size} ders") { altSayfa(Sayfa.OGREN) }, lpk(false))
        r.addView(kutu(R.drawable.bolum_hatim, "Ortak hatim", "Cüz al, katıl") { acikListe = null; altSayfa(Sayfa.HATIM_LISTE) }, lpk(true))
        return r.apply { layoutParams = lp(alt = 14) }
    }

    /** Okuma planı seçimi (alttan açılan pencere) */
    private fun okumaPlaniPenceresi() {
        val d = android.app.Dialog(this)
        d.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
        }
        var tur = OkumaPlani.tur(this).takeIf { it != 0 } ?: 2
        var miktar = OkumaPlani.miktar(this)
        var bitis = OkumaPlani.bitis(this).takeIf { it.isAfter(LocalDate.now()) } ?: LocalDate.now().plusDays(60)
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(KART); cornerRadii = floatArrayOf(dpf(28), dpf(28), dpf(28), dpf(28), 0f, 0f, 0f, 0f) }
            setPadding(dp(22), dp(12), dp(22), dp(24))
        }
        k.addView(View(this).apply { background = yuvarlak(CIZGI, dpf(3)) }, LinearLayout.LayoutParams(dp(44), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16) })
        k.addView(yazi("Bir okuma planı", 26f, YAZI, true).apply { typeface = yaziBaslik; textSize = 28f })
        k.addView(yazi("Kaldığın yerden devam eder. Bir sayfada 15 saniye kalınca okunmuş sayılır.", 13.5f, YAZI2), lp(ust = 4, alt = 10))
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(liste)
        lateinit var ciz: () -> Unit
        fun satir(no: Int, baslik: String, alt: String, sag: View? = null) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(14), 0, dp(14))
            val s = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            s.addView(yazi(baslik, 16f, YAZI, true)); s.addView(yazi(alt, 13f, YAZI2), lp(ust = 3))
            addView(s, LinearLayout.LayoutParams(0, -2, 1f))
            if (sag != null && tur == no) addView(sag)
            else addView(View(this@MainActivity).apply {
                background = if (tur == no) GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(VURGU); setStroke(dp(6), KART) }.let {
                    android.graphics.drawable.LayerDrawable(arrayOf(GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), VURGU) }, it)) }
                    else GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), YAZI2) }
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(10) })
            setOnClickListener { tur = no; ciz() }
        }
        fun cizgi() = View(this).apply { setBackgroundColor(CIZGI) }
        ciz = {
            liste.removeAllViews()
            liste.addView(cizgi(), LinearLayout.LayoutParams(-1, 1))
            liste.addView(satir(1, "Her gün biraz oku", "Miktar yok, her gün en az bir sayfa"))
            liste.addView(cizgi(), LinearLayout.LayoutParams(-1, 1))
            val sayac = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                fun yuv(t: String, f: () -> Unit) = yazi(t, 20f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(0, dpf(22), dp(1), CIZGI); setOnClickListener { f(); ciz() } }
                addView(yuv("−") { miktar = (miktar - 1).coerceAtLeast(1) }, LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(yazi("$miktar", 22f, YAZI, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(44), -2))
                addView(yuv("+") { miktar = (miktar + 1).coerceAtMost(40) }, LinearLayout.LayoutParams(dp(44), dp(44)))
            }
            liste.addView(satir(2, "Kendi günlük miktarım", "Günde kaç sayfa", sayac))
            liste.addView(cizgi(), LinearLayout.LayoutParams(-1, 1))
            liste.addView(satir(3, "Kur'an'ı bir tarihe kadar bitir",
                "Günde yaklaşık ${OkumaPlani.tarihHedefi(this, bitis)} sayfa, ${Takvim.uzunTarih(bitis)} tarihine kadar" + if (tur == 3) "\nTarihi değiştirmek için tekrar dokun" else "").apply {
                setOnClickListener {
                    if (tur != 3) { tur = 3; ciz() }
                    else android.app.DatePickerDialog(this@MainActivity, { _, y, a, g -> bitis = LocalDate.of(y, a + 1, g).let { if (it.isAfter(LocalDate.now())) it else LocalDate.now().plusDays(1) }; ciz() },
                        bitis.year, bitis.monthValue - 1, bitis.dayOfMonth).apply { datePicker.minDate = System.currentTimeMillis() + 86_400_000L }.show()
                }
            })
            liste.addView(cizgi(), LinearLayout.LayoutParams(-1, 1))
            liste.addView(satir(4, "Ramazan hatmi", "Günde 1 cüz (20 sayfa), 30 günde hatim"))
            liste.addView(cizgi(), LinearLayout.LayoutParams(-1, 1))
        }
        ciz()
        k.addView(anahtar("Okumadığım gün hatırlat", "Yatsıdan 1 saat sonra, hedef tamamlanmadıysa bildirim", OkumaPlani.bildirim(this)) { OkumaPlani.setBildirim(this, it) }, lp(ust = 10))
        k.addView(yazi("Hedefi tamamladığın her gün Hayır Kapısı'nda +25 puan kazanırsın.", 12.5f, YAZI2), lp(ust = 8))
        k.addView(anaButon("Kaydet") {
            OkumaPlani.kaydet(this, tur, miktar, if (tur == 4) LocalDate.now().plusDays(29) else bitis)
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 77)
            d.dismiss(); toast("Okuma planı kaydedildi"); goster(Sayfa.KURAN)
        }, lp(ust = 16))
        if (OkumaPlani.aktif(this)) k.addView(yazi("Planı kaldır", 15f, YAZI2, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4))
            setOnClickListener { OkumaPlani.kaldir(this@MainActivity); d.dismiss(); goster(Sayfa.KURAN) }
        })
        Ceviri.uygula(this, k)
        d.setContentView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(k) })
        d.window?.setLayout(-1, -2)
        d.show()
    }

    private fun kuranListe(): View {
        val k = kolon()
        // Üst başlık: Serdar'ın akşam üstü cami fotoğrafı (hilal ve kubbeler), ortada başlık, solda ana sayfa düğmesi
        val bnr = FrameLayout(this).apply { clipToOutline = true; background = yuvarlak(Color.BLACK, dpf(22)) }
        bnr.addView(ImageView(this).apply {
            setImageResource(R.drawable.widget_foto_yan); scaleType = ImageView.ScaleType.MATRIX
            // Kare resmin hilalden başlayan yatay şeridi: genişliğe sığar, altta kalan avlu görünmez
            addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
                val d = drawable ?: return@addOnLayoutChangeListener
                val g = (r - l).toFloat(); val y = (b - t).toFloat(); val bw = d.intrinsicWidth.toFloat(); val bh = d.intrinsicHeight.toFloat()
                if (g <= 0 || y <= 0) return@addOnLayoutChangeListener
                val o = maxOf(g / bw, y / bh)
                imageMatrix = android.graphics.Matrix().apply { setScale(o, o); postTranslate((g - bw * o) / 2, -(bh * o * 0.105f).coerceIn(0f, bh * o - y)) }
            }
        }, FrameLayout.LayoutParams(-1, -1))
        // Cephe açık renk: başlık her temada okunsun diye perde ortada da koyu
        bnr.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.argb(35, 8, 12, 30), Color.argb(80, 8, 12, 30), Color.argb(125, 8, 12, 30))) }, FrameLayout.LayoutParams(-1, -1))
        val bt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        bt.addView(yazi("Kur'ân-ı Kerîm", 26f, Color.WHITE, true).apply { typeface = yaziBaslik; gravity = Gravity.CENTER; setShadowLayer(dpf(4), 0f, dpf(1), 0xB3000000.toInt()) })
        bt.addView(yazi("Mushaf · 604 sayfa · Diyanet meali", 12.5f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setShadowLayer(dpf(3), 0f, dpf(1), 0xB3000000.toInt()) }, lp(ust = 2))
        bnr.addView(bt, FrameLayout.LayoutParams(-1, -1))
        bnr.addView(yazi("⌂", 24f, Color.parseColor("#F2CC6B"), true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.argb(150, 10, 20, 40), dpf(22), dp(2), Color.parseColor("#F2CC6B"))
            setOnClickListener { seciliGun = LocalDate.now(); geriSayfa = Sayfa.VAKIT; goster(Sayfa.VAKIT) }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = dp(12) })
        k.addView(bnr, lp(-1, dp(108), alt = 14))
        k.addView(okumaKarti())
        k.addView(kuranKisayollari())
        k.addView(mesurAyetSeridi(false))

        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(secimSeridi(listOf("Sûreler", "Cüz", "Yer İmleri"), kuranSekme) { kuranSekme = it; goster(Sayfa.KURAN) },
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        ust.addView(yuvarlakIkon("♪") { hafizSec { goster(Sayfa.KURAN) } }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(6) })
        ust.addView(yuvarlakIkon("⌕") { sayfayaGit() }, LinearLayout.LayoutParams(dp(44), dp(44)))
        k.addView(ust, lp(alt = 12))

        fun satir(no: String, ad: String, alt: String, tikla: () -> Unit, sil: (() -> Unit)? = null) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = yuvarlak(KART, dpf(14), dp(1), CIZGI)
            setPadding(dp(12), dp(10), dp(14), dp(10))
            setOnClickListener { tikla() }
            addView(yazi(no, 13f, VURGU, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), VURGU)
            }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
            val rk = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            rk.addView(yazi(ad, 16f, YAZI, true))
            rk.addView(yazi(alt, 12f, YAZI2), lp(ust = 2))
            addView(rk, LinearLayout.LayoutParams(0, -2, 1f))
            if (sil != null) addView(yazi("✕", 16f, HATA, true).apply { setPadding(dp(12), dp(6), dp(4), dp(6)); setOnClickListener { sil() } })
            else addView(yazi("›", 22f, YAZI2))
            layoutParams = lp(alt = 7)
        }

        when (kuranSekme) {
            0 -> {
                val ara = girdiKutusu("Sure adı veya numarası", false).apply { setText(kuranArama) }
                k.addView(ara, lp(alt = 10))
                val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                fun doldur() {
                    liste.removeAllViews()
                    val tr = java.util.Locale("tr")
                    val q = aramaSade(kuranArama.trim())
                    // "kürsi", "amenerrasulu" gibi aramalarda ayet en üstte çıkar
                    for (a in MesurAyetler.ara(kuranArama)) {
                        val r = satir("★", a.ad, "${a.yer}. ayet" + if (a.bas != a.son) "ler" else "", { mesurAyetAc(a, false) })
                        (r.getChildAt(0) as TextView).apply { setTextColor(VURGU_YAZI); background = yuvarlak(VURGU, dpf(12)) }
                        liste.addView(r)
                    }
                    val sirali = when (kuranSira) {
                        1 -> Kuran.sureler.sortedBy { SureBilgi.INIS[it.no - 1] }
                        2 -> Kuran.sureler.sortedWith { a, b -> java.text.Collator.getInstance(tr).compare(a.ad, b.ad) }
                        else -> Kuran.sureler
                    }
                    // Tam eşleşen ad en üstte: "Nâs" aranınca önce Nâs, sonra Nasr
                    val siraliAra = if (q.isEmpty()) sirali else sirali.sortedBy { if (aramaSade(it.ad) == q || it.no.toString() == q) 0 else 1 }
                    for (su in siraliAra) {
                        if (q.isNotEmpty() && !aramaSade(su.ad).contains(q) && su.no.toString() != q) continue
                        val sp = Mushaf.SURE_SAYFA[su.no - 1]
                        val yer = if (SureBilgi.medineMi(su.no)) "Medenî" else "Mekkî"
                        val alt = "$yer · ${su.ayetSayisi} ayet" + if (kuranSira == 1) " · ${SureBilgi.INIS[su.no - 1]}. nüzul" else " · ${Mushaf.sayfaYazi(sp)}"
                        val r = satir(su.no.toString(), su.ad, alt, { okuAc(sp, su.no, 1) })
                        (r.getChildAt(0) as TextView).apply { setTextColor(VURGU_YAZI); background = yuvarlak(VURGU, dpf(12)) }
                        r.addView(yazi("سُورَةُ " + SureBilgi.ARAPCA[su.no - 1], 21f, YAZI, true).apply { typeface = trHat; setPadding(dp(8), 0, dp(4), 0) }, r.childCount - 1)
                        r.setOnLongClickListener { sureBilgiKarti(su.no); true }
                        liste.addView(r)
                    }
                }
                k.addView(secimSeridi(listOf("Kur'an", "Nüzul", "Harf"), kuranSira) { kuranSira = it; doldur() }, lp(alt = 12))
                                doldur()
                ara.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                    override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                    override fun afterTextChanged(e: android.text.Editable?) { kuranArama = e?.toString() ?: ""; doldur() }
                })
                k.addView(liste)
            }
            1 -> for (c in 1..30) {
                val sp = Mushaf.CUZ_SAYFA[c - 1]
                k.addView(satir(c.toString(), "$c. Cüz", "${Mushaf.sayfaYazi(sp)} · ${Kuran.sureler[Mushaf.sureOf(sp) - 1].ad} Sûresi", { okuAc(sp) }))
            }
            else -> {
                val l = Mushaf.yerImleri(this)
                if (l.isEmpty()) k.addView(yazi("Henüz yer imi yok. Okurken alt çubuktaki 🔖 simgesine ya da bir ayete dokunarak ekleyebilirsiniz.",
                    14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 20))
                val f = java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("tr"))
                for (y in l) {
                    k.addView(satir("🔖", "${Kuran.sureler[y.sure - 1].ad} Sûresi${if (y.ayet > 0) ", ${y.ayet}. ayet" else ""}",
                        "Cüz ${Mushaf.cuzOf(y.sayfa)} · ${Mushaf.sayfaYazi(y.sayfa)} · ${f.format(y.zaman)}",
                        { okuAc(y.sayfa, y.sure, y.ayet) }) { Mushaf.yerImiSil(this, y); goster(Sayfa.KURAN) })
                }
            }
        }
        k.addView(yazi("Metin ve mealler açık kaynaklı alquran.cloud servisinden sayfa sayfa indirilir; açılan sayfa internetsiz okunur.",
            11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        return kaydirma(k)
    }

    // ---- Sayfaya Git (Cüz / Sûre / Sayfa çarkları)
    private fun sayfayaGit(aramaOdak: Boolean = false) {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val zemin = kt(1); val yR = kt(2); val y2R = kt(3); val sus = kt(4)
        fun saydam(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)
        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(zemin, dpf(26), dp(1), saydam(sus, 0x66))
            setPadding(dp(14), dp(18), dp(14), dp(20))
        }
        val bas = FrameLayout(this)
        bas.addView(yazi("Sayfaya Git", 22f, yR, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -2))
        bas.addView(yazi("✕", 16f, y2R, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(saydam(yR, 0x0F), dpf(16))
            setOnClickListener { dlg.dismiss() }
        }, FrameLayout.LayoutParams(dp(32), dp(32), Gravity.END or Gravity.CENTER_VERTICAL))
        kok.addView(bas)
        kok.addView(View(this).apply { setBackgroundColor(saydam(sus, 0x80)) },
            LinearLayout.LayoutParams(dp(180), dp(1)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(12); bottomMargin = dp(14) })

        val sureAdlari = Kuran.sureler.map { it.ad }.toTypedArray()
        fun cark(min: Int, max: Int, adlar: Array<String>?) = NumberPicker(this).apply {
            minValue = min; maxValue = max; if (adlar != null) displayedValues = adlar
            wrapSelectorWheel = false
            descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
            if (Build.VERSION.SDK_INT >= 29) { textColor = yR; textSize = dpf(20) }
        }
        val cuz = cark(1, 30, null); val sure = cark(1, 114, sureAdlari); val sayfa = cark(1, Mushaf.SAYFA_SAYISI, Array(Mushaf.SAYFA_SAYISI) { Mushaf.etiket(it + 1) })
        var kilit = false
        fun sayfadan(p: Int) { kilit = true; sayfa.value = p; cuz.value = Mushaf.cuzOf(p); sure.value = Mushaf.sureOf(p); kilit = false }
        sayfadan(okunanSayfa)
        cuz.setOnValueChangedListener { _, _, v -> if (!kilit) sayfadan(Mushaf.CUZ_SAYFA[v - 1]) }
        sure.setOnValueChangedListener { _, _, v -> if (!kilit) { sayfadan(Mushaf.SURE_SAYFA[v - 1]); kilit = true; sure.value = v; kilit = false } }
        sayfa.setOnValueChangedListener { _, _, v -> if (!kilit) { kilit = true; cuz.value = Mushaf.cuzOf(v); sure.value = Mushaf.sureOf(v); kilit = false } }

        // Kutuya yazıp klavyede "Git"/Enter'a basınca doğrudan o yere gidilir
        fun git() { dlg.dismiss(); okuAc(sayfa.value, sure.value, if (Mushaf.SURE_SAYFA[sure.value - 1] == sayfa.value) 1 else 0) }
        fun aramaKutusu(ipucu: String, sayi: Boolean = false, ara: (String) -> Unit) = EditText(this).apply {
            hint = ipucu; setSingleLine(); textSize = 14f; gravity = Gravity.CENTER
            if (sayi) inputType = android.text.InputType.TYPE_CLASS_NUMBER
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { v, id, ev ->
                val enter = ev != null && ev.keyCode == android.view.KeyEvent.KEYCODE_ENTER && ev.action == android.view.KeyEvent.ACTION_DOWN
                if (id == android.view.inputmethod.EditorInfo.IME_ACTION_GO || id == android.view.inputmethod.EditorInfo.IME_ACTION_DONE || enter) {
                    val t = v.text?.toString()?.trim() ?: ""
                    if (t.isNotEmpty()) { ara(t); git() }
                    true
                } else false
            }
            setTextColor(yR); setHintTextColor(saydam(y2R, 0xB3))
            background = yuvarlak(saydam(sus, 0x12), dpf(12), dp(1), saydam(sus, 0x99))
            setPadding(dp(6), dp(10), dp(6), dp(10))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun afterTextChanged(e: android.text.Editable?) { val t = e?.toString()?.trim() ?: ""; if (t.isNotEmpty()) ara(t) }
            })
        }
        val sutunlar = LinearLayout(this)
        fun sutun(baslik: String, kutu: EditText, c: NumberPicker) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(yazi(baslik, 17f, sus, true).apply { gravity = Gravity.CENTER }, lp(alt = 8))
            addView(kutu, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(4), 0, dp(4), dp(6)) })
            addView(c, LinearLayout.LayoutParams(-1, dp(170)))
        }
        sutunlar.addView(sutun("Cüz", aramaKutusu("Cüz Ara", true) { t -> t.toIntOrNull()?.takeIf { it in 1..30 }?.let { sayfadan(Mushaf.CUZ_SAYFA[it - 1]) } }, cuz),
            LinearLayout.LayoutParams(0, -2, 1f))
        val sureAraFn: (String) -> Unit = { t ->
            val q = aramaSade(t)
            val n = t.toIntOrNull()?.takeIf { it in 1..114 } ?: Kuran.sureler.firstOrNull { aramaSade(it.ad) == q }?.no
                ?: Kuran.sureler.firstOrNull { aramaSade(it.ad).startsWith(q) }?.no
                ?: Kuran.sureler.firstOrNull { aramaSade(it.ad).contains(q) }?.no
            n?.let { sayfadan(Mushaf.SURE_SAYFA[it - 1]); kilit = true; sure.value = it; kilit = false }
        }
        // Üstte tek, büyük sûre arama kutusu (ad veya numara)
        val ustAra = aramaKutusu("🔍  Sûre ara (ad veya numara)", ara = sureAraFn).apply { textSize = 17f; setPadding(dp(10), dp(13), dp(10), dp(13)) }
        kok.addView(ustAra, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        if (aramaOdak) ustAra.post {
            ustAra.requestFocus()
            (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(ustAra, 0)
        }
        sutunlar.addView(sutun("Sûre", aramaKutusu("Sûre Ara", ara = sureAraFn), sure), LinearLayout.LayoutParams(0, -2, 1.3f))
        sutunlar.addView(sutun("Sayfa", aramaKutusu("Sayfa Ara", true) { t -> t.toIntOrNull()?.takeIf { it in 0 until Mushaf.SAYFA_SAYISI }?.let { sayfadan(it + 1) } }, sayfa),
            LinearLayout.LayoutParams(0, -2, 1f))
        kok.addView(sutunlar)
        kok.addView(yazi("Sayfaya Git", 17f, if (ayar.kuranTema == 2) Color.BLACK else Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(sus, dpf(14))
            setPadding(dp(30), dp(13), dp(30), dp(13))
            setOnClickListener { git() }
        }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(16) })
        dlg.setContentView(kok)
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
        dlg.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        dlg.show()
    }

    // ---- Kur'an ve meal ayarları
    /** Mushaf görünümü için PDF ekleme / değiştirme / kaldırma */
    private fun mushafPdfSor() {
        val var_ = MushafPdf.varMi(this)
        val b = AlertDialog.Builder(this, diyalogTema()).setTitle("Mushaf görünümü")
            .setMessage(if (var_) "Eklenmiş bir mushaf PDF'i var (${MushafPdf.sayfaSayisi(this)} sayfa). Değiştirebilir ya da kaldırabilirsiniz."
                else "Mushaf sayfalarını göstermek için telefonunuzdaki mushaf PDF'ini seçin (ör. Diyanet'in \"Kur'an-ı Kerim – Rahle Boy\" PDF'i). Dosya yalnız bu telefonda, uygulamanın içinde saklanır.")
            .setPositiveButton(if (var_) "Değiştir" else "PDF seç") { _, _ ->
                runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/pdf" }, 420) }
                    .onFailure { toast("Dosya seçici açılamadı") }
            }
            .setNegativeButton("Vazgeç", null)
        if (var_) b.setNeutralButton("Kaldır") { _, _ -> MushafPdf.sil(this); ayar.okumaGorunum = 0; toast("Mushaf PDF'i kaldırıldı"); if (sayfa == Sayfa.SURE) okuAc(okunanSayfa) }
        b.show()
    }

    // ---- Kur'an okuyucu: soldan açılan menü
    private val acikMenu = mutableSetOf<String>()

    private fun kuranMenu() {
        val d = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        val genislik = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        val kok = FrameLayout(this).apply { setBackgroundColor(0x66000000); setOnClickListener { d.dismiss() } }
        val zemin = if (tema.koyu) tema.orta else Color.parseColor("#F4F1EA")
        val kap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; isClickable = true
            background = GradientDrawable().apply { setColor(zemin); cornerRadii = floatArrayOf(0f, 0f, dpf(28), dpf(28), dpf(28), dpf(28), 0f, 0f) }
            clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        }
        kok.addView(kap, FrameLayout.LayoutParams(genislik, -1, Gravity.START))
        val icerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(48), dp(16), dp(24)) }
        kap.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(icerik) }, LinearLayout.LayoutParams(-1, -1))

        fun kapatVe(f: () -> Unit) { d.dismiss(); f() }
        fun ciz() {
            icerik.removeAllViews()
            icerik.addView(yazi("Menü", 30f, YAZI, true).apply { typeface = yaziBaslik }, lp(alt = 16))
            /** Kart satırı: ikon kutusu + başlık/alt yazı + ok; açılır içerik isteğe bağlı */
            fun satir(ikon: String, baslik: String, alt: String?, anahtar: String? = null, acilir: ((LinearLayout) -> Unit)? = null, tikla: (() -> Unit)? = null) {
                val kart = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12))
                    background = yuvarlak(if (tema.koyu) KART else Color.parseColor("#FBF8F2"), dpf(22), dp(1), CIZGI)
                }
                val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(48) }
                ust.addView(yazi(ikon, 20f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak((YAZI and 0x00FFFFFF) or 0x0F000000, dpf(14)) },
                    LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) })
                val ys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                ys.addView(yazi(baslik, 16.5f, YAZI, true))
                if (!alt.isNullOrBlank()) ys.addView(yazi(alt, 13f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 1))
                ust.addView(ys, LinearLayout.LayoutParams(0, -2, 1f))
                val acik = anahtar != null && anahtar in acikMenu
                ust.addView(yazi(if (acilir != null) (if (acik) "⌃" else "⌄") else "›", 20f, YAZI2, true))
                kart.addView(ust)
                if (acilir != null && acik) { val alan = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; acilir(alan); kart.addView(alan, lp(ust = 10)) }
                kart.setOnClickListener {
                    if (acilir != null && anahtar != null) { if (!acikMenu.remove(anahtar)) acikMenu.add(anahtar); ciz() } else tikla?.invoke()
                }
                icerik.addView(kart, lp(alt = 10))
            }
            val gorunumler = listOf("Metin", "Mushaf")
            satir("▤", "Okuma görünümü", gorunumler[ayar.okumaGorunum.coerceIn(0, 1)] + if (ayar.okumaGorunum == 1 && !MushafPdf.varMi(this)) " (PDF yok)" else "", "gorunumTur", { a ->
                a.addView(secimSeridi(gorunumler, ayar.okumaGorunum.coerceIn(0, 1)) {
                    if (it == 1 && !MushafPdf.varMi(this)) kapatVe { mushafPdfSor() }
                    else { ayar.okumaGorunum = it; kapatVe { okuAc(okunanSayfa) } }
                })
                a.addView(yazi(if (ayar.okumaGorunum == 1) "Mushaf sayfaları, telefonunuzdan eklediğiniz PDF'ten gösterilir. Dinlerken ayet vurgusu ve meal bu görünümde yoktur."
                    else "Ayetler metin olarak gösterilir; meal, tefsir ve ayet işlemleri kullanılabilir.", 12.5f, YAZI2), lp(ust = 8))
                if (MushafPdf.varMi(this)) a.addView(yazi("Mushaf PDF'ini değiştir / kaldır ›", 13.5f, VURGU, true).apply { setPadding(0, dp(8), 0, 0); setOnClickListener { kapatVe { mushafPdfSor() } } })
            })
            val modAdlari = listOf("Arapça", "Arapça + Meal", "Meal", "Öğren")
            satir("◉", "Görüntüleme modu", modAdlari.getOrNull(ayar.okumaModu), "mod", { a ->
                a.addView(secimSeridi(listOf("Arapça", "Ar+Meal", "Meal", "Öğren"), ayar.okumaModu) { ayar.okumaModu = it; kapatVe { okuAc(okunanSayfa) } })
                a.addView(yazi("Öğren: ayet ayet Arapça, okunuş ve anlam kartları.", 12f, YAZI2), lp(ust = 6))
            })
            satir("☷", "Konu Fihristi", "Konulara göre ayetler", tikla = { kapatVe { altSayfa(Sayfa.FIHRIST) } })
            satir("☰", "Sûreler ve cüzler", "Sûreye, cüze, sayfaya git", tikla = { kapatVe { sayfayaGit() } })
            val mealAd = Mushaf.MEALLER.firstOrNull { it.second == ayar.mealKaynak }?.first ?: ""
            satir("文", "Meal seçimi", mealAd, "meal", { a ->
                for ((ad, kimlik) in Mushaf.MEALLER) {
                    val sec = ayar.mealKaynak == kimlik
                    a.addView(yazi((if (sec) "◉  " else "○  ") + ad, 15f, if (sec) VURGU else YAZI, sec).apply {
                        setPadding(dp(6), dp(10), dp(6), dp(10))
                        setOnClickListener { ayar.mealKaynak = kimlik; if (ayar.okumaModu == 0) ayar.okumaModu = 1; kapatVe { okuAc(okunanSayfa) } }
                    })
                }
            })
            satir("◐", "Görünüm", "${KURAN_TEMALAR[ayar.kuranTema.coerceIn(0, 3)][0]} tema · Arapça ${ayar.arapcaPunto} pt", "gorunum", { a ->
                a.addView(secimSeridi(KURAN_TEMALAR.map { it[0] }, ayar.kuranTema) { ayar.kuranTema = it; kapatVe { goster(Sayfa.SURE) } }, lp(alt = 8))
                a.addView(adimlayici("Arapça yazı boyutu", ayar.arapcaPunto, "", 18, 44) { ayar.arapcaPunto = it; goster(Sayfa.SURE) })
                a.addView(adimlayici("Meal yazı boyutu", ayar.mealPunto, "", 12, 26) { ayar.mealPunto = it; goster(Sayfa.SURE) })
            })
            satir("Aa", "Yazı tipi", YAZI_TIPLERI.getOrNull(ayar.kuranYazi)?.first, tikla = { kapatVe { yaziTipiSec() } })
            satir("☝", "Otomatik kaydırma", if (otoKaydirAcik) "Açık · ${ayar.otoHiz / 100f}x" else "Kapalı", tikla = { kapatVe { otoKaydirmaPenceresi() } })
            val imSayi = Mushaf.yerImleri(this).size
            satir("🔖", "Yer imleri", if (imSayi > 0) "$imSayi yer imi" else "Henüz yer imi yok", tikla = { kapatVe { sayfayaGit() } })
            satir("ⓘ", "Sûre hakkında", Kuran.sureler[Mushaf.sureOf(okunanSayfa) - 1].ad, tikla = { kapatVe { sureBilgiKarti(Mushaf.sureOf(okunanSayfa)) } })
            satir("⛶", "Yatay tam ekran", null, tikla = { kapatVe { yatayAc() } })
            satir("⚙", "Okuma ve ses ayarları", "Hafız, okuma hızı, sesleri indir/sil", tikla = { kapatVe { kuranAyarlari() } })
        }
        ciz()
        sistemBoslugu(kap, ust = false)
        d.setContentView(kok)
        d.window?.setLayout(-1, -1)
        d.show()
        kap.translationX = -genislik.toFloat()
        kap.animate().translationX(0f).setDuration(240).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }

    // ---- Konu fihristi
    private val acikKonular = mutableSetOf<Int>()

    private fun fihristSayfasi(): View {
        val k = kolon()
        // Başlık şeridi
        val bas = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(22), dp(16), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#1E3A2F"), Color.parseColor("#3B2E1E"))).apply { cornerRadius = dpf(24) }
        }
        bas.addView(okDaire(Color.WHITE, yuvarlak(0x33FFFFFF, dpf(22), dp(1), 0x66FFFFFF), "Geri") { onBackPressed() },
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(14) })
        val bk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bk.addView(yazi("Konu Fihristi", 24f, Color.WHITE, true).apply { typeface = yaziBaslik })
        bk.addView(yazi("${Fihrist.KONULAR.size} konu · ${Fihrist.KONULAR.sumOf { it.basliklar.size }} başlık", 12.5f, 0xCCFFFFFF.toInt()))
        bas.addView(bk, LinearLayout.LayoutParams(0, -2, 1f))
        bas.addView(yazi("📚", 34f, Color.WHITE))
        k.addView(bas, lp(alt = 14))
        Fihrist.KONULAR.forEachIndexed { i, konu ->
            val acik = i in acikKonular
            val kart = kart(14)
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(52) }
            val ikonV = if (konu.ikon == "الله") object : View(this@MainActivity) {
                val boya = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = VURGU; typeface = trHat; textAlign = android.graphics.Paint.Align.CENTER
                }
                val sinir = android.graphics.Rect()
                override fun onDraw(c: android.graphics.Canvas) {
                    val m = "اللّٰه"
                    boya.textSize = 100f; boya.getTextBounds(m, 0, m.length, sinir)
                    val hedef = width * 0.62f
                    val olcek = minOf(hedef / sinir.width().coerceAtLeast(1), hedef / sinir.height().coerceAtLeast(1))
                    boya.textSize = 100f * olcek; boya.getTextBounds(m, 0, m.length, sinir)
                    c.drawText(m, width / 2f, height / 2f - sinir.exactCenterY(), boya)
                }
            }.apply {
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1A000000, dpf(28), dp(1), (VURGU and 0x00FFFFFF) or 0x55000000)
            } else yazi(konu.ikon, 30f, YAZI).apply { gravity = Gravity.CENTER }
            ust.addView(ikonV, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(10) })
            val ys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            ys.addView(yazi(konu.ad, 17.5f, YAZI, true))
            ys.addView(yazi("${konu.basliklar.size} başlık", 13f, YAZI2), lp(ust = 2))
            ust.addView(ys, LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(if (acik) "⌃" else "⌄", 22f, YAZI, true))
            ust.setOnClickListener { if (!acikKonular.remove(i)) acikKonular.add(i); goster(Sayfa.FIHRIST) }
            kart.addView(ust)
            if (acik) for (bsl in konu.basliklar) {
                kart.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(6) })
                val r = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(10), dp(4), dp(6)); minimumHeight = dp(48)
                    setOnClickListener { okuAc(Mushaf.ayetSayfasi(this@MainActivity, bsl.sure, bsl.ayet), bsl.sure, bsl.ayet) }
                }
                val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                ic.addView(yazi(bsl.baslik, 15f, YAZI, true))
                ic.addView(yazi("${Kuran.sureler[bsl.sure - 1].ad} Sûresi, ${bsl.ayet}. ayet", 12.5f, VURGU), lp(ust = 2))
                r.addView(ic, LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(yazi("›", 20f, YAZI2))
                kart.addView(r)
            }
            k.addView(kart, lp(alt = 10))
        }
        k.addView(yazi("Seçilmiş başlıklar: her başlık konunun geçtiği başlıca ayete götürür.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        return kaydirma(k)
    }

    /** Kur'an yazı tipleri: (ad, açıklama) — sıra ayar.kuranYazi değeridir */
    private val YAZI_TIPLERI = listOf(
        "Medine hattı" to "Osmanî imla · tecvid renkleri kullanılabilir",
        "Türkiye hattı" to "Diyanet metni · tecvid renkleri kullanılabilir",
        "Türkiye hattı (kalın)" to "Diyanet metni · kalın",
        "Nesih" to "Diyanet metni · Noto Naskh"
    )

    /** Alttan açılan pencere (yazı tipi, otomatik kaydırma) */
    private fun altPencere(baslik: String, icerikKur: (LinearLayout, android.app.Dialog) -> Unit) {
        val d = android.app.Dialog(this)
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), dp(24))
            background = GradientDrawable().apply {
                setColor(if (tema.koyu) tema.orta else Color.parseColor("#FDFBF6"))
                cornerRadii = floatArrayOf(dpf(28), dpf(28), dpf(28), dpf(28), 0f, 0f, 0f, 0f)
            }
        }
        k.addView(View(this).apply { background = yuvarlak(CIZGI, dpf(3)) }, LinearLayout.LayoutParams(dp(44), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) })
        k.addView(yazi(baslik, 21f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(alt = 16))
        icerikKur(k, d)
        d.setContentView(ScrollView(this).apply { addView(k) })
        d.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setLayout(-1, -2); setGravity(Gravity.BOTTOM)
            setWindowAnimations(android.R.style.Animation_InputMethod)
        }
        d.show()
    }

    /** Yazı tipi seçimi: her yazı tipinin önizlemesiyle */
    private fun yaziTipiSec() {
        altPencere("Yazı tipi") { k, d ->
            val kutu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = yuvarlak((YAZI and 0x00FFFFFF) or 0x0D000000, dpf(22)); setPadding(dp(16), dp(6), dp(16), dp(6)) }
            val ornek = "اَلْحَمْدُ لِلّٰهِ رَبِّ الْعَالَم۪ينَ"
            YAZI_TIPLERI.forEachIndexed { i, (ad, aciklama) ->
                val tf = when (i) { 1 -> bilgisayarYazi; 2 -> bilgisayarKalin; 3 -> nesihYazi; else -> medineYazi }
                val sec = ayar.kuranYazi == i
                val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)) }
                val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                sol.addView(yazi(ad + if (i == 1) " (varsayılan)" else "", 16f, YAZI, true))
                sol.addView(yazi(aciklama, 11.5f, YAZI2))
                sol.addView(TextView(this).apply {
                    text = if (i == 0) "اَلْحَمْدُ لِلّٰهِ رَبِّ الْعَالَمِينَۙ" else ornek
                    typeface = tf; textSize = 26f; setTextColor(YAZI); textDirection = View.TEXT_DIRECTION_RTL; setPadding(0, dp(4), 0, 0)
                })
                r.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(View(this).apply {
                    background = if (sec) GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(VURGU); setStroke(dp(5), if (tema.koyu) tema.orta else Color.WHITE) }
                    else GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), CIZGI) }
                    if (sec) foreground = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), VURGU) }
                }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(10) })
                r.setOnClickListener { ayar.kuranYazi = i; d.dismiss(); if (sayfa == Sayfa.SURE) goster(Sayfa.SURE) }
                if (i > 0) kutu.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)))
                kutu.addView(r)
            }
            k.addView(kutu)
            k.addView(yazi("Diyanet'in Amasya Abay, Süleyman Feyzullahoğlu ve Şeyh Hamdullah hatları Diyanet'e aittir; izin alınırsa eklenebilir.", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        }
    }

    // ---- Otomatik kaydırma
    private var otoKaydirAcik = false
    private var otoDugmeRef: TextView? = null
    private var okumaSv: ScrollView? = null
    private var otoJeton = 0
    private val HIZLAR = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)

    private fun otoKaydirBaslat(sv: ScrollView) {
        val jeton = ++otoJeton
        window.decorView.keepScreenOn = true
        var bekle = 0L; var konum = -1f; var son = 0L; var sondaBekle = 0L
        sv.setOnTouchListener { _, e ->
            // Dokununca durur, bırakınca 2 sn sonra devam eder
            bekle = android.os.SystemClock.uptimeMillis() + if (e.actionMasked == android.view.MotionEvent.ACTION_UP) 2000 else 60_000
            konum = -1f; false
        }
        val adim = object : Runnable {
            override fun run() {
                if (jeton != otoJeton || !otoKaydirAcik || sayfa != Sayfa.SURE || okumaSv !== sv || !sv.isAttachedToWindow) return
                val simdi = android.os.SystemClock.uptimeMillis()
                val dt = if (son == 0L) 0f else ((simdi - son).coerceAtMost(50L)) / 1000f
                son = simdi
                if (onPlanda && simdi >= bekle) {
                    if (konum < 0) konum = sv.scrollY.toFloat()
                    val hiz = 22f * resources.displayMetrics.density * ayar.otoHiz / 100f
                    konum += hiz * dt
                    val enAlt = (sv.getChildAt(0)?.height ?: 0) - sv.height
                    if (enAlt > 0 && konum >= enAlt) {
                        sv.scrollTo(0, enAlt)
                        // Sayfa sonu: kısa bekleyip sonraki sayfaya geç, kaydırma sürer
                        if (sondaBekle == 0L) sondaBekle = simdi + 1500
                        else if (simdi >= sondaBekle && okunanSayfa < Mushaf.SAYFA_SAYISI) { girisYonu = -1; okuAc(okunanSayfa + 1); return }
                    } else { sv.scrollTo(0, konum.toInt()); sondaBekle = 0L }
                } else son = 0L
                sv.postOnAnimation(this)
            }
        }
        sv.postDelayed(adim, 700)
    }

    private fun otoKaydirmaPenceresi() {
        altPencere("Otomatik kaydırma") { k, _ ->
            k.addView(anahtar("Otomatik kaydırma", "Sayfa seçtiğiniz hızla kendiliğinden kayar; dokununca durur. Sayfa bitince sonrakine geçer.", otoKaydirAcik) {
                otoKaydirAcik = it
                if (it) okumaSv?.let { sv -> otoKaydirBaslat(sv) } else otoJeton++
                barGuncelle()
                if (it) window.decorView.keepScreenOn = true
            })
            val hizSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            hizSatir.addView(yazi("⏱  Kaydırma hızı", 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            val deger = yazi(String.format(java.util.Locale.US, "%.2gx", ayar.otoHiz / 100f), 17f, VURGU, true)
            hizSatir.addView(deger)
            k.addView(hizSatir, lp(ust = 14, alt = 6))
            val baslangic = HIZLAR.indexOfFirst { Math.round(it * 100) == ayar.otoHiz }.let { if (it < 0) 2 else it }
            k.addView(SeekBar(this).apply {
                max = HIZLAR.size - 1; progress = baslangic
                progressTintList = android.content.res.ColorStateList.valueOf(VURGU); thumbTintList = android.content.res.ColorStateList.valueOf(VURGU)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, kullanici: Boolean) {
                        ayar.otoHiz = Math.round(HIZLAR[p] * 100)
                        deger.text = "${HIZLAR[p]}x"
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }, lp(alt = 4))
            deger.text = "${HIZLAR[baslangic]}x"
        }
    }

    /** Alt çubuktaki "Diğer" menüsü */
    private fun kuranDiger() {
        val imVar = Mushaf.yerImleri(this).any { it.sayfa == okunanSayfa && it.ayet == 0 }
        val hafizAdi = Mushaf.HAFIZLAR.firstOrNull { it.third == ayar.hafiz }?.first ?: Mushaf.HAFIZLAR.first().first
        val sec = listOf(if (imVar) "🔖  Sayfa yer imini kaldır" else "☆  Bu sayfaya yer imi koy", "⇄  Hafız: $hafizAdi", "⚙  Okuma ayarları", "⛶  Yatay tam ekran", "ⓘ  Sûre hakkında", "↻  Sûreyi ezberle", "☰  Sûreye / sayfaya git")
        secenekPenceresi("Diğer", null, sec) { w ->
            when (w) {
                0 -> {
                    if (imVar) { Mushaf.yerImleri(this).filter { it.sayfa == okunanSayfa && it.ayet == 0 }.forEach { Mushaf.yerImiSil(this, it) }; toast("Sayfa yer imi kaldırıldı") }
                    else { val a = sayfaAyetleri.firstOrNull(); Mushaf.yerImiEkle(this, YerImi(okunanSayfa, a?.sure ?: Mushaf.sureOf(okunanSayfa), 0, System.currentTimeMillis())); toast("Yer imlerine eklendi") }
                    barGuncelle()
                }
                1 -> hafizSec { barGuncelle() }
                2 -> kuranAyarlari()
                3 -> yatayAc()
                4 -> sureBilgiKarti(Mushaf.sureOf(okunanSayfa))
                5 -> { ezberSure = Mushaf.sureOf(okunanSayfa); ezberAyet = 0; ezSureDurumu = -1; ezberOkumadan = true; goster(Sayfa.EZBER_CALIS) }
                6 -> sayfayaGit()
            }
        }
    }

    /** Alt çubuktaki "Yer imleri": kayıtlı yer imlerini listeler, dokununca oraya gider. */
    private fun yerImleriPenceresi() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val yaziRenk = if (tema.koyu) Color.WHITE else Color.parseColor("#1E2622")
        val ikincil = if (tema.koyu) Color.parseColor("#B3FFFFFF") else Color.parseColor("#66706B")
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(if (tema.koyu) tema.orta else Color.WHITE, dpf(22))
            setPadding(dp(18), dp(18), dp(18), dp(12))
        }
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tarih = java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("tr"))
        fun doldur() {
            liste.removeAllViews()
            val l = Mushaf.yerImleri(this)
            if (l.isEmpty()) liste.addView(yazi("Henüz yer imi yok. Yukarıdaki düğmeyle bu sayfayı ya da bir ayete dokunarak o ayeti yer imlerine ekleyebilirsiniz.",
                14f, ikincil).apply { gravity = Gravity.CENTER; setPadding(dp(6), dp(18), dp(6), dp(18)) })
            for ((i, y) in l.withIndex()) {
                val satir = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), dp(10), 0, dp(10))
                    background = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((VURGU and 0x00FFFFFF) or 0x33000000), null,
                        android.graphics.drawable.ColorDrawable(Color.WHITE))
                    setOnClickListener { dlg.dismiss(); okuAc(y.sayfa, y.sure, y.ayet) }
                }
                satir.addView(yazi("🔖", 18f, yaziRenk), lp(-2, -2))
                val orta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
                orta.addView(yazi("${Kuran.sureler[y.sure - 1].ad} Sûresi${if (y.ayet > 0) ", ${y.ayet}. ayet" else ""}", 16f, yaziRenk, true))
                orta.addView(yazi("Cüz ${Mushaf.cuzOf(y.sayfa)} · ${Mushaf.sayfaYazi(y.sayfa)} · ${tarih.format(y.zaman)}", 12.5f, ikincil), lp(ust = 2))
                satir.addView(orta, LinearLayout.LayoutParams(0, -2, 1f))
                // sıralama: yukarı / aşağı
                if (l.size > 1) for ((ok, yon) in listOf("↑" to -1, "↓" to 1)) {
                    val olur = i + yon in l.indices
                    satir.addView(yazi(ok, 18f, if (olur) yaziRenk else (ikincil and 0x00FFFFFF) or 0x40000000, true).apply {
                        gravity = Gravity.CENTER; contentDescription = if (yon < 0) "Yukarı taşı" else "Aşağı taşı"
                        if (olur) setOnClickListener { Mushaf.yerImiTasi(this@MainActivity, y, yon); doldur() }
                    }, LinearLayout.LayoutParams(dp(36), dp(40)))
                }
                satir.addView(yazi("✕", 15f, ikincil, true).apply {
                    gravity = Gravity.CENTER; contentDescription = "Yer imini sil"
                    setOnClickListener { Mushaf.yerImiSil(this@MainActivity, y); barGuncelle(); doldur() }
                }, LinearLayout.LayoutParams(dp(40), dp(40)))
                liste.addView(satir)
            }
        }
        k.addView(yazi("Yer imleri", 18f, yaziRenk, true))
        // bu sayfayı yer imlerine ekle / kaldır
        val sayfaDugme = yazi("", 15f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(11), dp(12), dp(11))
            background = yuvarlak((VURGU and 0x00FFFFFF) or 0x14000000, dpf(16), dp(1), (VURGU and 0x00FFFFFF) or 0x55000000)
        }
        fun sayfaImVar() = Mushaf.yerImleri(this).any { it.sayfa == okunanSayfa && it.ayet == 0 }
        fun dugmeYaz() {
            sayfaDugme.text = if (sayfaImVar()) "🔖  Bu sayfa yer imlerinde · Kaldır" else "＋  Sayfayı yer imlerine ekle"
            sayfaDugme.contentDescription = sayfaDugme.text
        }
        sayfaDugme.setOnClickListener {
            if (sayfaImVar()) { Mushaf.yerImleri(this).filter { it.sayfa == okunanSayfa && it.ayet == 0 }.forEach { Mushaf.yerImiSil(this, it) }; toast("Sayfa yer imi kaldırıldı") }
            else { val a = sayfaAyetleri.firstOrNull(); Mushaf.yerImiEkle(this, YerImi(okunanSayfa, a?.sure ?: Mushaf.sureOf(okunanSayfa), 0, System.currentTimeMillis())); toast("Yer imlerine eklendi") }
            barGuncelle(); dugmeYaz(); doldur()
        }
        dugmeYaz()
        k.addView(sayfaDugme, lp(-1, -2, ust = 12))
        k.addView(View(this).apply { setBackgroundColor((yaziRenk and 0x00FFFFFF) or 0x22000000) }, lp(-1, dp(1), ust = 12, alt = 4))
        doldur()
        k.addView(liste)
        k.addView(yazi("Kapat", 15f, VURGU, true).apply {
            gravity = Gravity.END; setPadding(dp(6), dp(12), dp(6), dp(6)); setOnClickListener { dlg.dismiss() }
        })
        dlg.setContentView(ScrollView(this).apply { addView(k) })
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(), -2)
        dlg.show()
    }

    private fun kuranAyarlari() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(if (tema.koyu) tema.orta else Color.WHITE, dpf(24))
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        fun yenile() { dlg.dismiss(); goster(Sayfa.SURE); kuranAyarlari() }
        k.addView(yazi("Okuma ayarları", 20f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(alt = 14))
        k.addView(etiket("Mushaf teması"), lp(alt = 8))
        k.addView(secimSeridi(KURAN_TEMALAR.map { it[0] }, ayar.kuranTema) { ayar.kuranTema = it; yenile() }, lp(alt = 14))
        k.addView(etiket("Kur'an yazısı"), lp(alt = 8))
        k.addView(menuSatiri("Aa", "Yazı tipi", YAZI_TIPLERI.getOrNull(ayar.kuranYazi)?.first ?: "") { dlg.dismiss(); yaziTipiSec() }, lp(alt = 6))
        k.addView(yazi(if (ayar.kuranYazi == 0) "Osmanî (Medine) imlası, mushaf hattı. Tecvid renkleri kullanılabilir."
            else "Türkiye hattı: Diyanet İşleri Başkanlığı Kur'an-ı Kerim metni. Tecvid renkleri kullanılabilir.",
            12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 6))
        k.addView(TextView(this).apply {
            text = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّح۪يمِ"; typeface = mushafYazi; textSize = 24f; setTextColor(YAZI); gravity = Gravity.CENTER
        }, lp(alt = 12))
        k.addView(etiket("Okunuş (Latin harfleriyle)"), lp(alt = 4))
        k.addView(anahtar("Okunuşu göster", "Meali ve Arapça ve Meali görünümünde ayetlerin okunuşu da yazılır (Öğren sekmesinde hep açık)", ayar.okunusGoster) { ayar.okunusGoster = it; yenile() })
        k.addView(adimlayici("Okunuş yazı boyutu", ayar.okunusPunto, "", 11, 26) { ayar.okunusPunto = it; goster(Sayfa.SURE) }, lp(alt = 10))
        k.addView(etiket("Arapça metin"), lp(alt = 4))
        k.addView(adimlayici("Yazı boyutu", ayar.arapcaPunto, "", 18, 44) { ayar.arapcaPunto = it; goster(Sayfa.SURE) })
        k.addView(adimlayici("Satır yüksekliği", ayar.arapcaSatir, "", 0, 30) { ayar.arapcaSatir = it; goster(Sayfa.SURE) })
        k.addView(anahtar("İki yana yasla (mushaf düzeni)", "Satırlar mushaftaki gibi tam genişlikte, iki yana yaslanır", ayar.mushafYasla) { ayar.mushafYasla = it; goster(Sayfa.SURE) }, lp(ust = 4))
        k.addView(etiket("Sayfa geçişi"), lp(ust = 6, alt = 6))
        k.addView(secimSeridi(listOf("Kayarak", "Yumuşak", "Yaprak"), ayar.sayfaGecis) { ayar.sayfaGecis = it; yenile() }, lp(alt = 8))
        k.addView(anahtar("Ekran açık kalsın", "Okurken ekran kararmaz", ayar.ekranAcik) { ayar.ekranAcik = it; window.decorView.keepScreenOn = it }, lp(alt = 10))
        k.addView(anahtar("Tecvid renkleri", "Tecvid kuralı olan harfler renkli gösterilir", ayar.tecvidRenk) { ayar.tecvidRenk = it; yenile() })
        if (ayar.tecvidRenk) {
            val lej = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(2), dp(4), dp(10)) }
            Mushaf.TECVID.values.distinctBy { it.first }.chunked(2).forEach { cift ->
                val r = LinearLayout(this)
                for ((ad, renk) in cift) r.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(View(context).apply { background = yuvarlak(Color.parseColor(renk), dpf(5)) },
                        LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(6) })
                    addView(yazi(ad, 12f, YAZI2))
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { bottomMargin = dp(5) })
                lej.addView(r)
            }
            k.addView(lej)
        }

        k.addView(etiket("Hafız"), lp(ust = 4, alt = 6))
        k.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = yuvarlak(KART, dpf(14), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(14), dp(12))
            val c = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            c.addView(yazi(hafizAdi(), 16f, YAZI, true))
            c.addView(yazi(Mushaf.HAFIZLAR.firstOrNull { it.third == ayar.hafiz }?.second ?: "", 12f, YAZI2), lp(ust = 2))
            addView(c, LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi("Değiştir ›", 14f, VURGU, true))
            setOnClickListener { hafizSec { yenile() } }
        }, lp(alt = 14))
        k.addView(etiket("Dinleme"), lp(ust = 4, alt = 6))
        val hz = listOf(75, 100, 125, 150)
        k.addView(yazi("Okuma hızı", 13.5f, YAZI2), lp(alt = 4))
        k.addView(secimSeridi(hz.map { if (it == 100) "Normal" else "${it / 100.0}×".replace(".0×", "×") }, hz.indexOf(ayar.okumaHizi).coerceAtLeast(1)) { ayar.okumaHizi = hz[it]; yenile() }, lp(alt = 8))
        k.addView(yazi("Ayet tekrarını oynatıcı ekranındaki 🔁 düğmesinden seçebilirsiniz. Dinlenen ayetler telefona kaydedilir, sonra internetsiz çalar (${SesOnbellek.boyutMB(this)} MB).",
            12f, YAZI2), lp(alt = 8))
        k.addView(LinearLayout(this).apply {
            addView(ikinciButon("⬇ Kur'an'ı indir") { dlg.dismiss(); tumunuIndir() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
            addView(ikinciButon("🗑 Sesleri sil") { SesOnbellek.temizle(this@MainActivity); toast("Kayıtlı sesler silindi"); yenile() }, LinearLayout.LayoutParams(0, -2, 1f))
        }, lp(alt = 14))
        k.addView(etiket("Meal ayarları"), lp(ust = 4, alt = 8))
        k.addView(secimSeridi(listOf("Arapça", "Arapça ve Meali", "Meali", "Öğren"), ayar.okumaModu) { ayar.okumaModu = it; yenile() }, lp(alt = 8))
        k.addView(adimlayici("Meal yazı boyutu", ayar.mealPunto, "", 12, 26) { ayar.mealPunto = it; goster(Sayfa.SURE) })
        k.addView(yazi("Meal kaynağı", 15.5f, YAZI, true), lp(ust = 6, alt = 6))
        for ((ad, kimlik) in Mushaf.MEALLER) {
            val sec = ayar.mealKaynak == kimlik
            k.addView(yazi((if (sec) "◉  " else "○  ") + ad, 15f, if (sec) VURGU else YAZI, sec).apply {
                setPadding(dp(6), dp(9), dp(6), dp(9))
                setOnClickListener { ayar.mealKaynak = kimlik; if (ayar.okumaModu == 0) ayar.okumaModu = 1; yenile() }
            })
        }
        k.addView(anaButon("Tamam") { dlg.dismiss() }, lp(ust = 12))
        dlg.setContentView(ScrollView(this).apply { addView(k) })
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
        dlg.show()
    }

    // ---- Ayet menüsü
    private fun ayetMenusu(i: Int) {
        val a = sayfaAyetleri.getOrNull(i) ?: return
        val su = Kuran.sureler[a.sure - 1]
        val secenekler = listOf("▶  Bu âyeti dinle", "🔖  Yer imlerine ekle", "➦  Paylaş (kart olarak)", "✓  Kaldığım yer olarak işaretle",
            "🔁  Buradan sayfa sonuna kadar oku", "⏩  Buradan sûre sonuna kadar oku", "↻  Bu ayetten ezberle")
        secenekPenceresi("${su.ad} Sûresi, ${a.ayet}. ayet", a.meal.ifEmpty { null }, secenekler) { w ->
            when (w) {
                0 -> sayfaDinle(i, 1)
                1 -> { Mushaf.yerImiEkle(this, YerImi(okunanSayfa, a.sure, a.ayet, System.currentTimeMillis())); toast("Yer imlerine eklendi"); barGuncelle() }
                2 -> hikayeGoster("${su.ad.uppercase(java.util.Locale("tr"))} SÛRESİ", a.meal.ifEmpty { a.arapca }, a.arapca, null, "${su.ad}, ${a.ayet}")
                3 -> { ayar.kaldigiSayfa = okunanSayfa; ayar.kaldigiSure = a.sure; ayar.kaldigiAyet = a.ayet
                    Mushaf.yerImiEkle(this, YerImi(okunanSayfa, a.sure, a.ayet, System.currentTimeMillis())); toast("Kaldığınız ayet işaretlendi (yer imlerine de eklendi)") }
                4 -> { toast("${a.ayet}. âyetten sayfa sonuna kadar okunacak"); sayfaDinle(i, 2) }
                5 -> { toast("${a.ayet}. âyetten ${su.ad} Sûresi'nin sonuna kadar okunacak"); sayfaDinle(i, 3) }
                6 -> { ezberSure = a.sure; ezberAyet = 0; ezberBaslaAyet = a.ayet; ezSureDurumu = -1; ezberOkumadan = true; goster(Sayfa.EZBER_CALIS) }
            }
        }
    }

    // ---- Dinleme (sayfa sayfa, ayet ayet)
    private fun vurgula(i: Int) {
        vurguMetin?.let { tv -> (tv.text as? android.text.Spannable)?.removeSpan(vurguSpan) }
        vurguSpan = null; vurguMetin = null
        val yer = ayetYerleri[i] ?: return
        val sp = yer.first.text as? android.text.Spannable ?: return
        val span = android.text.style.BackgroundColorSpan((kt(4) and 0x00FFFFFF) or 0x33000000)
        sp.setSpan(span, yer.second, yer.third, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        vurguSpan = span; vurguMetin = yer.first
        yer.first.post { gorunureKaydir(yer.first, yer.second) }
    }

    /** mod: 0 sürekli (sonraki sayfalara da geçer), 1 yalnız seçilen âyet, 2 seçilen âyetten sayfa sonuna kadar, 3 sûre sonuna kadar */
    private var dinleModu = 0
    private fun sayfaDinle(i: Int, mod: Int = 0) {
        medyaDurdur(false); dinleModu = mod
        if (sayfaAyetleri.isEmpty()) return
        sesListesi = sayfaAyetleri.map { SesOnbellek.kaynak(this, ayar.hafiz, it.sure, it.ayet) }
        tekrarSayac = 0
        ayetSesCal(i)
    }

    private fun hafizAdi() = Mushaf.HAFIZLAR.firstOrNull { it.third == ayar.hafiz }?.first ?: "Saad el-Gâmidî"

    /** Hafız seçimi penceresi. */
    private fun hafizSec(sonra: () -> Unit = {}) {
        val l = Mushaf.HAFIZLAR
        val sec = l.indexOfFirst { it.third == ayar.hafiz }.coerceAtLeast(0)
        AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Hafız seçin")
            .setSingleChoiceItems(l.map { "${it.first}  —  ${it.second}" }.toTypedArray(), sec) { d, w ->
                ayar.hafiz = l[w].third
                toast("${l[w].first} seçildi")
                d.dismiss()
                val devam = caliyor
                if (devam >= 0 && sayfa == Sayfa.SURE) sayfaDinle(devam)
                sonra()
            }
            .setNegativeButton("Kapat", null).show()
    }

    // ------------------------------------------------------------------ OYNATICI
    private var oynaticiOrtu: View? = null
    private var oDisk: DiskView? = null
    private var oArap: TextView? = null
    private var oMeal: TextView? = null
    private var oBilgi: TextView? = null
    private var oDalga: DalgaView? = null
    private var oSure: TextView? = null
    private var oCal: TextView? = null
    private var oHafiz: TextView? = null
    private var oUyku: TextView? = null
    private var oHiz: TextView? = null
    private var oTekrar: TextView? = null
    private var uykuBitis = 0L
    private val oynaticiTik = object : Runnable {
        override fun run() {
            val mp = medya
            if (mp != null) runCatching {
                if (mp.duration > 0) {
                    oDalga?.oran = mp.currentPosition.toFloat() / mp.duration
                    oSure?.text = "${sure(mp.currentPosition)} / ${sure(mp.duration)}"
                }
            }
            if (uykuBitis > 0) {
                val kalan = uykuBitis - System.currentTimeMillis()
                if (kalan <= 0) {
                    uykuBitis = 0; medyaDurdur(); vurgula(-1); barGuncelle(); toast("Uyku zamanlayıcısı: okuma durduruldu")
                }
                oUyku?.text = if (uykuBitis > 0) "☾ ${sure(kalan.toInt())}" else "☾ Uyku"
            }
            if (oynaticiOrtu != null || uykuBitis > 0) handler.postDelayed(this, 300)
        }
    }

    private fun sure(ms: Int): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

    private fun oynaticiAc() {
        oynaticiKapat()
        val yesil = Color.parseColor("#0F3D2B")
        val altin = Color.parseColor("#F2C94C")
        val ortu = FrameLayout(this).apply {
            isClickable = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#14563C"), yesil, Color.parseColor("#082319")))
        }
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(22), dp(18), dp(22), dp(26)) }
        // üst satır
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun ikon(m: String, ac: String, f: () -> Unit) = yazi(m, 20f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; contentDescription = ac; background = yuvarlak(Color.parseColor("#22FFFFFF"), dpf(22)); setOnClickListener { f() }
        }
        ust.addView(okDaire(Color.WHITE, yuvarlak(Color.parseColor("#22FFFFFF"), dpf(22)), "Kapat") { oynaticiKapat() },
            LinearLayout.LayoutParams(dp(44), dp(44)))
        oHafiz = yazi("", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(14), dp(9), dp(14), dp(9)); maxLines = 1
            background = yuvarlak(Color.parseColor("#22FFFFFF"), dpf(20)); setOnClickListener { hafizSec { oynaticiGuncelle() } }
        }
        ust.addView(FrameLayout(this).apply { addView(oHafiz, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)) }, LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(ikon("♡", "İşaret koy") {
            val a = sayfaAyetleri.getOrNull(maxOf(caliyor, 0)) ?: return@ikon
            Mushaf.yerImiEkle(this, YerImi(okunanSayfa, a.sure, a.ayet, System.currentTimeMillis()))
            toast("${Kuran.sureler[a.sure - 1].ad} ${a.ayet}. ayet işaretlendi")
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        k.addView(ust, LinearLayout.LayoutParams(-1, -2))
        oDisk = DiskView(this, altin).apply { yaziTipi = mushafYazi }
        k.addView(oDisk, LinearLayout.LayoutParams(dp(220), dp(220)).apply { topMargin = dp(18) })
        oBilgi = yazi("", 13f, Color.parseColor("#C8E6D5"), true).apply { gravity = Gravity.CENTER }
        k.addView(oBilgi, lp(ust = 10))
        val metinKutu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        oArap = TextView(this).apply {
            typeface = mushafYazi; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(8), 1f)
        }
        oMeal = yazi("", 14f, Color.parseColor("#D9EFE4")).apply { gravity = Gravity.CENTER; setLineSpacing(dpf(2), 1f) }
        metinKutu.addView(oArap); metinKutu.addView(oMeal, lp(ust = 8))
        k.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(metinKutu) }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(12) })
        oDalga = DalgaView(this, altin, Color.parseColor("#33FFFFFF")) { o ->
            medya?.let { mp -> runCatching { mp.seekTo((mp.duration * o).toInt()) } }
        }
        k.addView(oDalga, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(10) })
        oSure = yazi("0:00 / 0:00", 12f, Color.parseColor("#B3FFFFFF")).apply { gravity = Gravity.CENTER }
        k.addView(oSure, lp(ust = 4))
        // kontroller
        val kont = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun kd(m: String, ac: String, f: () -> Unit) = yazi(m, 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; contentDescription = ac; setOnClickListener { f() } }
        kont.addView(kd("⏮\uFE0E", "Önceki ayet") { if (caliyor > 0) { tekrarSayac = 0; ayetSesCal(caliyor - 1) } else sayfaDinle(0) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        kont.addView(kd("↺", "10 saniye geri") { medya?.let { runCatching { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) } } }, LinearLayout.LayoutParams(dp(52), dp(52)))
        oCal = yazi("▶", 30f, Color.parseColor("#1F2A12"), true).apply {
            gravity = Gravity.CENTER; contentDescription = "Oynat / duraklat"
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(altin) }
            setOnClickListener {
                val mp = medya
                when {
                    mp != null && mp.isPlaying -> { mp.pause(); oynaticiGuncelle() }
                    mp != null -> { mp.start(); oynaticiGuncelle() }
                    else -> sayfaDinle(0)
                }
            }
        }
        kont.addView(oCal, LinearLayout.LayoutParams(dp(78), dp(78)).apply { setMargins(dp(14), 0, dp(14), 0) })
        kont.addView(kd("↻", "10 saniye ileri") { medya?.let { runCatching { it.seekTo(minOf(it.duration, it.currentPosition + 10_000)) } } }, LinearLayout.LayoutParams(dp(52), dp(52)))
        kont.addView(kd("⏭\uFE0E", "Sonraki ayet") { if (caliyor >= 0) { tekrarSayac = 0; ayetSesCal(caliyor + 1) } else sayfaDinle(0) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        k.addView(kont, lp(ust = 10))
        // hız, tekrar, uyku
        val cipler = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun cip(f: () -> Unit) = yazi("", 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(14), dp(9), dp(14), dp(9))
            background = yuvarlak(Color.parseColor("#22FFFFFF"), dpf(18)); setOnClickListener { f() }
        }
        val hizlar = listOf(75, 100, 125, 150)
        oHiz = cip {
            // sıra: 1× (normal) → 1.25× → 1.5× → 0.75× → 1×
            val i = hizlar.indexOf(ayar.okumaHizi)
            ayar.okumaHizi = if (i < 0) 100 else hizlar[(i + 1) % hizlar.size]
            medya?.let { mp -> runCatching { if (mp.isPlaying) mp.playbackParams = mp.playbackParams.setSpeed(ayar.okumaHizi / 100f) } }
            oynaticiGuncelle()
        }
        val tekrarlar = listOf(1, 2, 3, 5, 10)
        oTekrar = cip { ayar.ayetTekrar = tekrarlar[(tekrarlar.indexOf(ayar.ayetTekrar).coerceAtLeast(0) + 1) % tekrarlar.size]; oynaticiGuncelle() }
        oUyku = cip {
            val secenekler = listOf("Kapalı", "5 dakika", "10 dakika", "15 dakika", "30 dakika", "45 dakika", "60 dakika")
            val dk = listOf(0, 5, 10, 15, 30, 45, 60)
            AlertDialog.Builder(this, diyalogTema()).setTitle("Uyku zamanlayıcısı")
                .setItems(secenekler.toTypedArray()) { _, w ->
                    uykuBitis = if (dk[w] == 0) 0 else System.currentTimeMillis() + dk[w] * 60_000L
                    toast(if (dk[w] == 0) "Uyku zamanlayıcısı kapatıldı" else "${dk[w]} dakika sonra okuma duracak")
                    handler.removeCallbacks(oynaticiTik); handler.post(oynaticiTik); oynaticiGuncelle()
                }.setNegativeButton("Vazgeç", null).show()
        }
        cipler.addView(oHiz, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        cipler.addView(oTekrar, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        cipler.addView(oUyku)
        k.addView(cipler, lp(ust = 14))
        k.addView(yazi("🗣\uFE0E  Bu surenin Türkçe sesli mealini dinle", 13.5f, Color.parseColor("#F2C94C"), true).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10))
            background = yuvarlak(Color.TRANSPARENT, dpf(20), dp(1), Color.parseColor("#66F2C94C"))
            setOnClickListener { sesliMealCal() }
        }, lp(ust = 12))
        k.addView(yazi("Sesli meal: Açık Kuran (acikkuran.com)", 10.5f, Color.parseColor("#80FFFFFF")).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        ortu.addView(k, FrameLayout.LayoutParams(-1, -1))
        sistemBoslugu(ortu)
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        ortu.translationY = resources.displayMetrics.heightPixels * 0.3f; ortu.alpha = 0f
        ortu.animate().translationY(0f).alpha(1f).setDuration(250).start()
        oynaticiOrtu = ortu
        oynaticiGuncelle()
        handler.removeCallbacks(oynaticiTik); handler.post(oynaticiTik)
    }

    // ------------------------------------------------------------------ YATAY TAM EKRAN
    private var yatayOrtu: View? = null
    private var yatayI = 0
    private var yatayGoster = 7 // 1 Arapça, 2 okunuş, 4 meal
    private var yArap: TextView? = null
    private var yOkunus: TextView? = null
    private var yMeal: TextView? = null
    private var yBilgi: TextView? = null
    private var yCal: TextView? = null
    private var yListe: LinearLayout? = null
    private var yKaydir: ScrollView? = null
    private var yRenk = IntArray(4)
    private var yKaynak: List<SayfaAyet>? = null
    private var yGosterCizilen = -1
    private val yBloklar = ArrayList<View>()
    private var yVurgu = -1

    private fun yatayAc() {
        if (sayfaAyetleri.isEmpty()) { toast("Sayfa yükleniyor…"); return }
        yatayKapat()
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.decorView.keepScreenOn = true
        yatayI = maxOf(caliyor, 0)
        // dikey okumadaki görünüm (Arapça / Arapça ve Meali / Meali / Öğren) yatayda da aynı açılsın; yatayda yine değiştirilebilir
        val okunusBit = if (ayar.okunusGoster) 2 else 0
        yatayGoster = when (ayar.okumaModu) { 0 -> 1; 1 -> 1 or 4 or okunusBit; 2 -> 4 or okunusBit; else -> 7 }
        val yZemin = kt(1); val yYazi = kt(2); val yYazi2 = kt(3); val ySus = kt(4)
        val cipZemin = (yYazi and 0x00FFFFFF) or 0x16000000
        val ortu = FrameLayout(this).apply {
            isClickable = true
            setBackgroundColor(yZemin)
        }
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(48), dp(18), dp(48), dp(18)) }
        // üst: kapat, gösterim seçenekleri, oynat
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun cip(m: String, f: () -> Unit) = yazi(m, 13f, yYazi, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(14), dp(7), dp(14), dp(7)); setOnClickListener { f() }
        }
        ust.addView(cip("‹  Kapat") { yatayKapat() }.apply { background = yuvarlak(cipZemin, dpf(16)) })
        val secim = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val adlar = listOf("Arapça" to 1, "Okunuş" to 2, "Meal" to 4)
        fun secimBoya() {
            for (i in 0 until secim.childCount) {
                val acik = yatayGoster and adlar[i].second != 0
                (secim.getChildAt(i) as TextView).apply {
                    background = if (acik) yuvarlak(ySus, dpf(16)) else yuvarlak(cipZemin, dpf(16))
                    setTextColor(if (acik) yZemin else yYazi)
                }
            }
        }
        for ((ad, bit) in adlar) secim.addView(cip(ad) {
            val yeni = yatayGoster xor bit
            if (yeni != 0) { yatayGoster = yeni; secimBoya(); yatayGuncelle() }
        }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), 0, dp(4), 0) })
        secimBoya()
        ust.addView(secim, LinearLayout.LayoutParams(0, -2, 1f))
        yCal = cip("▶  Dinle") {
            if (caliyor >= 0) { medyaDurdur(); vurgula(-1); barGuncelle() } else sayfaDinle(yatayI)
        }.apply { background = yuvarlak(cipZemin, dpf(16)) }
        ust.addView(yCal)
        k.addView(ust, LinearLayout.LayoutParams(-1, -2))
        // sayfanın tüm ayetleri: aşağı kaydırılır, sağa-sola kaydırınca sayfa değişir
        yRenk = intArrayOf(yZemin, yYazi, yYazi2, ySus)
        yListe = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(6), dp(8), dp(24)) }
        val kaydir = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(yListe) }
        yKaydir = kaydir
        val kap = KaydirmaKap(this) { yon ->
            if (yon > 0 && okunanSayfa < Mushaf.SAYFA_SAYISI) { medyaDurdur(); okuAc(okunanSayfa + 1) }
            else if (yon < 0 && okunanSayfa > 1) { medyaDurdur(); okuAc(okunanSayfa - 1) }
        }
        kap.addView(kaydir, FrameLayout.LayoutParams(-1, -1))
        k.gravity = Gravity.TOP
        k.addView(kap, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        yBilgi = yazi("", 12f, yYazi2).apply { gravity = Gravity.CENTER }
        k.addView(yBilgi, lp(ust = 4))
        ortu.addView(k, FrameLayout.LayoutParams(-1, -1))
        kok.addView(ortu, FrameLayout.LayoutParams(-1, -1))
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.hide(android.view.WindowInsets.Type.systemBars())
        yatayOrtu = ortu
        yatayGuncelle()
        // okunuş yoksa arka planda yükle
        if (sayfaAyetleri.all { it.okunus.isEmpty() }) {
            val no = okunanSayfa; val uc = applicationContext
            val sade = ayar.kuranYazi != 0; val tj = ayar.tecvidRenk && !sade; val meal = ayar.mealKaynak
            Thread {
                val l = runCatching { Mushaf.yukle(uc, no, meal, tj, sade, true) }.getOrNull()
                runOnUiThread { if (l != null && okunanSayfa == no && l.size == sayfaAyetleri.size) { sayfaAyetleri = l; yatayGuncelle() } }
            }.start()
        }
    }

    private fun yatayGit(i: Int) {
        if (i < 0 || i >= sayfaAyetleri.size) return
        yatayI = i
        tekrarSayac = 0
        if (caliyor >= 0) ayetSesCal(i) else sayfaDinle(i)
    }

    private fun yatayGuncelle() {
        if (yatayOrtu == null) return
        val liste = yListe ?: return
        val (zemin, yaziR, yazi2R, sus) = yRenk.toList()
        if (yKaynak !== sayfaAyetleri || yGosterCizilen != yatayGoster) {
            yKaynak = sayfaAyetleri; yGosterCizilen = yatayGoster; yVurgu = -1
            liste.removeAllViews(); yBloklar.clear()
            sayfaAyetleri.forEachIndexed { i, a ->
                if (a.ayet == 1) liste.addView(yazi("${Kuran.sureler[a.sure - 1].ad} Sûresi", 18f, sus, true).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10))
                    background = yuvarlak((sus and 0x00FFFFFF) or 0x1A000000, dpf(14))
                }, lp(ust = 6, alt = 8))
                val b = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(10), dp(14), dp(12))
                    setOnClickListener { yatayGit(i) }
                }
                if (yatayGoster and 1 != 0) b.addView(TextView(this).apply {
                    text = android.text.SpannableStringBuilder(a.arapca.replace("\u06DE", "")).append("  \uFD3F${arapRakam(a.ayet)}\uFD3E")
                    typeface = mushafYazi; textSize = 27f; setTextColor(yaziR); gravity = Gravity.CENTER
                    textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(12), 1f)
                })
                if (yatayGoster and 2 != 0 && a.okunus.isNotEmpty()) b.addView(TextView(this).apply {
                    text = android.text.Html.fromHtml(a.okunus, android.text.Html.FROM_HTML_MODE_LEGACY)
                    textSize = 16f; setTextColor(sus); gravity = Gravity.CENTER; setTypeface(Typeface.SERIF, Typeface.ITALIC); setLineSpacing(dpf(3), 1f)
                }, lp(ust = 6))
                if (yatayGoster and 4 != 0) b.addView(yazi("${a.ayet}. ${a.meal}", 15.5f, yazi2R).apply { gravity = Gravity.CENTER; setLineSpacing(dpf(3), 1f) }, lp(ust = 6))
                liste.addView(b, lp(alt = 6))
                yBloklar.add(b)
            }
            // en altta sayfa geçişi
            val gez = LinearLayout(this)
            val no = okunanSayfa
            gez.addView(yazi("◀  Sonraki sayfa", 14f, yaziR, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), (yaziR and 0x00FFFFFF) or 0x44000000)
                setPadding(0, dp(12), 0, dp(12)); setOnClickListener { if (no < Mushaf.SAYFA_SAYISI) { medyaDurdur(); okuAc(no + 1) } }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
            gez.addView(yazi("Önceki sayfa  ▶", 14f, yaziR, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), (yaziR and 0x00FFFFFF) or 0x44000000)
                setPadding(0, dp(12), 0, dp(12)); setOnClickListener { if (no > 1) { medyaDurdur(); okuAc(no - 1) } }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            liste.addView(gez, lp(ust = 14))
            liste.addView(yazi("Ayete dokunun: oradan dinle · Sayfa çevirmek için sağa/sola kaydırın", 11.5f, yazi2R).apply { gravity = Gravity.CENTER }, lp(ust = 8))
            yKaydir?.post { if (caliyor < 0) yKaydir?.scrollTo(0, 0) }
        }
        // okunan ayeti vurgula ve görünür tut
        val v = if (caliyor >= 0) caliyor else -1
        if (v != yVurgu) {
            yBloklar.getOrNull(yVurgu)?.background = null
            yVurgu = v
            yBloklar.getOrNull(v)?.let { b ->
                b.background = yuvarlak((sus and 0x00FFFFFF) or 0x26000000, dpf(14))
                yKaydir?.post { yKaydir?.smoothScrollTo(0, maxOf(0, b.top - dp(40))) }
            }
        }
        val a = sayfaAyetleri.firstOrNull()
        if (a != null) yBilgi?.text = "${Kuran.sureler[a.sure - 1].ad} · Cüz ${a.cuz} · ${Mushaf.sayfaYazi(okunanSayfa)}"
        yCal?.text = if (caliyor >= 0) "■  Durdur" else "▶  Dinle"
    }

    /** Arama için: küçük harf, şapkalı harfleri (â î û) sade harfe çevirir; "enfal" ve "enfâl" aynı sonucu verir */
    private fun aramaSade(x: String): String = x.lowercase(java.util.Locale("tr"))
        .replace('â', 'a').replace('î', 'i').replace('û', 'u').replace('ô', 'o')
        .replace('’', '\'').replace('ʼ', '\'').replace("'", "").replace(" ", "")
    private fun arapRakam(n: Int) = n.toString().map { (it - '0' + 0x0660).toChar() }.joinToString("")

    private fun yatayKapat(): Boolean {
        val o = yatayOrtu ?: return false
        kok.removeView(o); yatayOrtu = null
        yArap = null; yOkunus = null; yMeal = null; yBilgi = null; yCal = null
        yListe = null; yKaydir = null; yKaynak = null; yBloklar.clear(); yVurgu = -1
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.show(android.view.WindowInsets.Type.systemBars())
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.decorView.keepScreenOn = ayar.ekranAcik && sayfa == Sayfa.SURE
        return true
    }

    private var sesliMealSure = 0

    /** Surenin Türkçe sesli mealini baştan sona çalar (ayet eşlemesi yok, dalga çubuğuyla sarılabilir) */
    private fun sesliMealCal() {
        val su = sayfaAyetleri.getOrNull(maxOf(caliyor, 0))?.sure ?: Mushaf.sureOf(okunanSayfa)
        medyaDurdur(); vurgula(-1)
        sesliMealSure = su
        val uc = applicationContext
        oMeal?.text = "Sesli meal hazırlanıyor…"
        Thread {
            val r = runCatching { AcikKuran.sesliMealDosya(uc, su) { yuzde -> runOnUiThread { if (sesliMealSure == su && medya == null) oMeal?.text = "Sesli meal indiriliyor… %$yuzde" } } }
            runOnUiThread {
                if (sesliMealSure != su) return@runOnUiThread
                r.onSuccess { f -> sesliMealOynat(su, f.absolutePath) }
                    .onFailure { e ->
                        sesliMealSure = 0; oynaticiGuncelle()
                        toast(if (e is java.io.IOException && e !is java.io.FileNotFoundException) "Sesli meal indirilemedi: internet bağlantısını kontrol edin" else "Sesli meal indirilemedi (${e.message})")
                    }
            }
        }.start()
    }

    private fun sesliMealOynat(su: Int, yol: String) {
        val mp = android.media.MediaPlayer(); medya = mp
        sesliMealSure = su
        try {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(yol)
            mp.setOnPreparedListener {
                if (ayar.okumaHizi != 100) runCatching { it.playbackParams = it.playbackParams.setSpeed(ayar.okumaHizi / 100f) }
                it.start(); oynaticiGuncelle()
            }
            mp.setOnCompletionListener { if (medya === mp) { medyaDurdur(); oynaticiGuncelle() } }
            mp.setOnErrorListener { _, _, _ ->
                runCatching { java.io.File(yol).delete() }
                toast("Sesli meal dosyası açılamadı, tekrar deneyin"); medyaDurdur(); oynaticiGuncelle(); true
            }
            mp.prepareAsync()
        } catch (e: Exception) { runCatching { java.io.File(yol).delete() }; medyaDurdur(); toast("Sesli meal açılamadı") }
        oynaticiGuncelle()
    }

    private fun oynaticiGuncelle() {
        yatayGuncelle()
        if (oynaticiOrtu == null) return
        val i = maxOf(caliyor, 0)
        val a = sayfaAyetleri.getOrNull(i)
        val calisiyor = medya?.let { runCatching { it.isPlaying }.getOrDefault(false) } ?: false
        oHafiz?.text = "${hafizAdi()}  ▾"
        oDisk?.yazi = a?.sureAdAr ?: ""
        oDisk?.caliyor = calisiyor
        oCal?.text = if (calisiyor) "❚❚" else "▶"
        if (sesliMealSure > 0 && medya != null) {
            oArap?.text = ""
            oMeal?.text = "Türkçe sesli meal çalıyor. Dalga çubuğuna dokunarak ileri-geri sarabilirsiniz."
            oBilgi?.text = "${Kuran.sureler[sesliMealSure - 1].ad} Sûresi · Sesli meal"
        } else if (a != null) {
            oArap?.text = a.arapca.replace("\u06DE", "")
            oMeal?.text = a.meal
            oBilgi?.text = "${Kuran.sureler[a.sure - 1].ad} · ${a.ayet}. ayet · ${Mushaf.sayfaYazi(okunanSayfa)}"
        }
        oHiz?.text = if (ayar.okumaHizi == 100) "⚡ 1×" else "⚡ ${ayar.okumaHizi / 100.0}×".replace(".0×", "×")
        oTekrar?.text = "🔁\uFE0E ${ayar.ayetTekrar}×"
        if (uykuBitis == 0L) oUyku?.text = "☾ Uyku"
    }

    private fun oynaticiKapat(): Boolean {
        val o = oynaticiOrtu ?: return false
        kok.removeView(o); oynaticiOrtu = null
        oDisk = null; oArap = null; oMeal = null; oBilgi = null; oDalga = null; oSure = null; oCal = null; oHafiz = null; oUyku = null; oHiz = null; oTekrar = null
        return true
    }

    private val kelimeIstekleri = ArrayList<Triple<Int, Int, KelimeAkis>>()

    /** Öğren sekmesi: her ayetin kelimelerini sırayla indirip kelime kutucuklarını doldurur */
    private fun kelimeleriYukle(no: Int, yaziR: Int, yazi2R: Int, sus: Int) {
        val liste = ArrayList(kelimeIstekleri)
        val uc = applicationContext
        Thread {
            for ((su, ay, akis) in liste) {
                val k = runCatching { KelimeMeal.kelimeler(uc, su, ay) }.getOrNull()
                runOnUiThread {
                    if (sayfa != Sayfa.SURE || okunanSayfa != no || !akis.isAttachedToWindow) return@runOnUiThread
                    if (k == null) { akis.addView(yazi("Kelime meali için internet gerekli", 12f, yazi2R)); return@runOnUiThread }
                    for (w in k) akis.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        setPadding(dp(8), dp(6), dp(8), dp(6))
                        background = yuvarlak((yaziR and 0x00FFFFFF) or 0x0D000000, dpf(10), dp(1), (sus and 0x00FFFFFF) or 0x33000000)
                        addView(TextView(this@MainActivity).apply { text = w.arapca; typeface = mushafYazi; textSize = 21f; setTextColor(yaziR); gravity = Gravity.CENTER })
                        addView(yazi(w.okunus, 11f, sus).apply { gravity = Gravity.CENTER; setTypeface(Typeface.SERIF, Typeface.ITALIC) })
                        addView(yazi(w.anlam, 11.5f, yazi2R).apply { gravity = Gravity.CENTER; maxWidth = dp(140) })
                    })
                }
            }
        }.start()
    }

    private var sayfaSonuDevam = false
    private var sayfaSonuMod = 0
    private fun ayetSesCal(i: Int) {
        medya?.let { runCatching { it.stop() }; it.release() }; medya = null
        if (i >= sesListesi.size) {
            // Döngü açıksa aynı aralığı tekrar oku
            if (donguBas >= 0 && donguBas < sesListesi.size) { tekrarSayac = 0; ayetSesCal(donguBas); return }
            if (dinleModu == 2) { dinleModu = 0; caliyor = -1; vurgula(-1); barGuncelle(); sonrakiBirak(); return }
            // Sayfa bitti: sonraki sayfaya geç ve okumaya devam et (hazırlanan ses yeni sayfada hemen başlar)
            if (okunanSayfa < Mushaf.SAYFA_SAYISI) { sayfaSonuDevam = true; sayfaSonuMod = dinleModu; okuAc(okunanSayfa + 1) } else { caliyor = -1; barGuncelle(); sonrakiBirak() }
            return
        }
        caliyor = i; vurgula(i); barGuncelle()
        // Kaynağı çalma anında seç: arka planda inmiş olabilir
        val ay = sayfaAyetleri.getOrNull(i)
        val kaynak = ay?.let { SesOnbellek.kaynak(this, ayar.hafiz, it.sure, it.ayet) } ?: sesListesi[i]
        fun baslat(m: android.media.MediaPlayer) {
            sesDeneme = 0
            if (ayar.okumaHizi != 100) runCatching { m.playbackParams = m.playbackParams.setSpeed(ayar.okumaHizi / 100f) }
            m.start()
        }
        // Önceden hazırlanmış ses varsa onu kullan: ayetler arasında bekleme olmaz
        val hazir = if (ay != null && sonrakiMp != null && sonrakiAnahtar == sesAnahtar(ay.sure, ay.ayet)) sonrakiMp else null
        val hazirMi = hazir != null && sonrakiHazir
        if (hazir != null) { sonrakiMp = null; sonrakiAnahtar = ""; sonrakiHazir = false }
        val mp = hazir ?: android.media.MediaPlayer()
        medya = mp
        try {
            if (hazir == null) {
                mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                mp.setDataSource(kaynak)
            }
            mp.setOnPreparedListener { if (medya === mp) baslat(it) }
            if (ay != null && kaynak.startsWith("http")) SesOnbellek.arkaplandaIndir(this, ayar.hafiz, ay.sure, ay.ayet)
            // sonraki iki ayeti önceden indir: geçişte kesinti olmasın
            for (j in i + 1..i + 2) sayfaAyetleri.getOrNull(j)?.let { SesOnbellek.arkaplandaIndir(this, ayar.hafiz, it.sure, it.ayet) }
            mp.setOnCompletionListener {
                if (medya !== mp) return@setOnCompletionListener
                tekrarSayac++
                if (tekrarSayac < ayar.ayetTekrar) { runCatching { mp.seekTo(0); mp.start() }.onFailure { ayetSesCal(i) }; return@setOnCompletionListener }
                tekrarSayac = 0
                val sureBitti = ay != null && ay.ayet >= Kuran.sureler[ay.sure - 1].ayetSayisi
                if (dinleModu == 1 || (dinleModu == 3 && sureBitti)) { dinleModu = 0; medyaDurdur(); vurgula(-1); barGuncelle() } else ayetSesCal(i + 1)
            }
            mp.setOnErrorListener { _, _, _ -> if (medya === mp) sesHatasi(i, kaynak); true }
            if (hazir == null) mp.prepareAsync() else if (hazirMi) baslat(mp)
            // çalarken sonraki ayeti hazırla
            sonrakiAyet(i)?.let { (s2, a2) -> sonrakiHazirla(s2, a2) } ?: sonrakiBirak()
        } catch (e: Exception) { sesHatasi(i, kaynak) }
    }

    private var sesDeneme = 0

    /** Ayet sesi açılamazsa: bozuk yerel dosyayı sil, dosyayı indirip tekrar dene; iki denemeden sonra vazgeç */
    private fun sesHatasi(i: Int, kaynak: String) {
        medya?.let { runCatching { it.release() } }; medya = null
        val ay = sayfaAyetleri.getOrNull(i)
        if (!kaynak.startsWith("http")) runCatching { java.io.File(kaynak).delete() }
        if (ay == null || sesDeneme >= 2) {
            sesDeneme = 0
            toast("Ses çalınamadı (internet bağlantısını kontrol edin)"); medyaDurdur(); vurgula(-1); barGuncelle(); return
        }
        sesDeneme++
        val uc = applicationContext; val hafiz = ayar.hafiz; val no = okunanSayfa
        Thread {
            SesOnbellek.indir(uc, hafiz, ay.sure, ay.ayet)
            Thread.sleep(800)
            runOnUiThread { if (caliyor == i && medya == null && okunanSayfa == no) ayetSesCal(i) }
        }.start()
    }

    private var dinleBar: TextView? = null
    private var imBar: TextView? = null
    private fun barGuncelle() {
        oynaticiGuncelle()
        dinleBar?.text = if (caliyor >= 0) "■" else "▶"
        imBar?.text = if (Mushaf.yerImleri(this).any { it.sayfa == okunanSayfa && it.ayet == 0 }) "🔖" else "☆"
        val a = sayfaAyetleri.getOrNull(caliyor)
        barAlt?.text = "${Mushaf.sayfaYazi(okunanSayfa)} / Cüz ${Mushaf.cuzOf(okunanSayfa)}" + if (a != null) " · ${a.ayet}. ayet" else ""
        otoDugmeRef?.let { d -> d.background = yuvarlak(if (otoKaydirAcik) karisRenk(kt(4), Color.BLACK, 0.3f) else (kt(2) and 0x00FFFFFF) or 0x14000000, dpf(22)); d.setTextColor(if (otoKaydirAcik) Color.WHITE else kt(2)) }
    }

    /** Ayetin Arapça metni: tecvid renkli (varsa), ilk ayetteki besmele ayıklanmış. */
    private fun arapcaMetin(a: SayfaAyet): CharSequence {
        val renkli = ayar.tecvidRenk && ayar.kuranYazi == 0 && a.tecvid.isNotEmpty()
        // Türkiye hattında tecvid: Diyanet metni kurallara göre işaretlenir (internet gerekmez)
        val renkliTr = ayar.tecvidRenk && ayar.kuranYazi != 0 && Kuran.diyanetVar(applicationContext, a.sure, a.ayet)
        // Hizb işareti (۞) ayet sonundaki durakla yan yana ikinci bir süs gibi görünüyordu: kaldırıldı
        var ham = (if (renkli) a.tecvid else a.arapca).replace("\u06DE", "").replace("  ", " ").trim()
        if (a.ayet == 1 && a.sure != 1 && a.sure != 9) {
            val p = ham.split(" ")
            val sade = a.arapca.split(" ")
            if (p.size > 4 && sade.size > 4 && sade[0].startsWith("بِسْمِ")) ham = p.drop(4).joinToString(" ")
        }
        // Eski Android sürümleri yeni Unicode işaretlerini (kasr, med, sakte gibi) tanımaz: yazı yönünü bozup harfleri yer değiştirir. Tanınmayanlar atlanır.
        if (!renkli && ham.any { it.isSurrogate() || it.code in 0x8CF..0x8E1 }) {
            val sb = StringBuilder(); var i = 0
            while (i < ham.length) {
                val cp = ham.codePointAt(i); val n = Character.charCount(cp)
                if (!(cp > 0x8CE && Character.getDirectionality(cp) == Character.DIRECTIONALITY_UNDEFINED)) sb.appendCodePoint(cp)
                i += n
            }
            ham = sb.toString()
        }
        if (!renkli && ayar.kuranYazi != 0 && !Kuran.diyanetVar(applicationContext, a.sure, a.ayet)) ham = turkiyeImla(ham)
        if (renkliTr) return Mushaf.tecvidMetni(TurkiyeTecvid.isaretle(ham), ayar.kuranTema == 2) { kod, renk, parca, ilk, son -> tecvidKarti(kod, renk, parca, a.sure, a.ayet, ilk, son, true) }
        return if (renkli) Mushaf.tecvidMetni(ham, ayar.kuranTema == 2) { kod, renk, parca, ilk, son -> tecvidKarti(kod, renk, parca, a.sure, a.ayet, ilk, son, false) } else ham
    }

    /** Türkiye mushafı imlası: dik üstünün (ٰ) önündeki fazladan üstün kalkar; ayet başındaki harekesiz vasl elifine hareke konur
     *  (اَلْحَمْدُ, اَلرَّحْمٰنِ, اِهْدِنَا, اُدْعُوا). */
    private fun turkiyeImla(m: String): String {
        fun hareke(c: Char) = c in '\u064B'..'\u0652' || c == '\u0670'
        // Uzatma (med) işareti: muttasıl, münfasıl ve lâzım med yerlerindeki elife ٓ konur (جَٓاءَ, مَٓا اُنْزِلَ, الضَّٓالِّينَ)
        var t = maddIsaretle(m)
        // عَلَىٰ → عَلٰى, اُخْرَىٰ → اُخْرٰى
        t = t.replace("\u064E\u0649\u0670", "\u0670\u0649")
        t = t.replace("\u064E\u0670", "\u0670").replace("\u0670\u064E", "\u0670")
        // Dik elif + hemze: اُولٰٓئِكَ
        t = Regex("\u0670([\u0621\u0623-\u0626])").replace(t) { "\u0670\u0653" + it.groupValues[1] }
        // Alef-meddeli: اٰمَنُوا, الْاٰخِرِ
        t = t.replace("\u0622", "\u0627\u0670")
        // Çift hemze: ءَاَنذَرْتَهُمْ
        t = Regex("(^|\\s)\u0623\u064E\u0623\u064E").replace(t) { it.groupValues[1] + "\u0621\u064E\u0627\u064E" }
        // Ön ek (و ف ب ك ل) ve "ال" / "لِلْ" sonrasındaki hemzeli elif: hemze işareti yazılmaz (وَاُتُوا, الْاَنْهَارُ, وَاِذَا)
        t = Regex("(^|\\s)([\u0648\u0641\u0628\u0643\u0644][\u064E\u0650])[\u0623\u0625](?=[\u064E\u064F\u0650])").replace(t) { it.groupValues[1] + it.groupValues[2] + "\u0627" }
        t = Regex("(^|\\s)((?:[\u0648\u0641\u0628\u0643\u0644][\u064E\u0650])?(?:\u0627\u0644|\u0644\u0650\u0644)\u0652)[\u0623\u0625](?=[\u064E\u064F\u0650])").replace(t) { it.groupValues[1] + it.groupValues[2] + "\u0627" }
        // Kelime başındaki hemzeli elif + hareke: Türkiye mushafında hemze işareti yazılmaz
        t = Regex("(^|\\s)[\u0623\u0625](?=[\u064B-\u0652])").replace(t) { it.groupValues[1] + "\u0627" }
        // Cezimli hemze: كَدَاْبِ, رَاْيَ, يَاْتِي
        t = Regex("(?<=\u064E)\u0623(?=\u0652)").replace(t, "\u0627")
        // Kelime başındaki harfte idgam şeddesi yazılmaz: لِّلْمُتَّقِينَ → لِلْمُتَّقِينَ, مِّن رَّبِّهِمْ → مِنْ رَبِّهِمْ
        t = t.split(' ').joinToString(" ") { ilkSeddeKaldir(it) }
        // Ayet başında ve durak işaretinden sonra harekesiz vasl elifine hareke konur (اَلْحَمْدُ, اِهْدِنَا, اِتَّخَذَتْ)
        val kelimeler = t.split(' ').toMutableList()
        for (i in kelimeler.indices) {
            val onceDurak = i == 0 || (kelimeler[i - 1].length == 1 && kelimeler[i - 1][0] in '\u06D6'..'\u06DC')
            if (onceDurak) kelimeler[i] = waslHareke(kelimeler[i])
        }
        t = kelimeler.joinToString(" ")
        // İdgam/ihfa yüzünden sade metinde işaretsiz kalan harflere cezm: مِنْ, هُمْ, يُنْفِقُونَ, قُلْ
        return turkiyeSon(t.split(' ').joinToString(" ") { sukunEkle(it) })
    }

    // Diyanet yazımı: Allah lafzında hançer elif, "salât/zekât/hayât" gibi kelimelerde elif yerine vav+hançer elif,
    // uzatmalı hâ zamiri ve uzun yâ için esre-yâ (ٖ), noktalı yâ (ي), şey' kelimesinde tatvil.
    private fun turkiyeSon(t: String): String {
        val ws = t.split(' ').toMutableList()
        for (i in ws.indices) {
            var w = ws[i]
            w = Regex("(\u0627\u0644|\u0644\u0650)\u0644[\u064E\u0651]{2}(?=\u0647)").replace(w) { it.groupValues[1] + "\u0644\u0651\u0670" }
            w = w.replace("\u0645\u064E\u0627\u0648\u064E\u0627\u062A", "\u0645\u0670\u0648\u064E\u0627\u062A")
            if ('\u0635' in w) w = w.replace("\u0644\u064E\u0627\u0629", "\u0644\u0670\u0648\u0629")
            if ('\u0632' in w) w = w.replace("\u0643\u064E\u0627\u0629", "\u0643\u0670\u0648\u0629")
            w = w.replace("\u062D\u064E\u064A\u064E\u0627\u0629", "\u062D\u064E\u064A\u0670\u0648\u0629")
                .replace("\u063A\u064E\u062F\u064E\u0627\u0629", "\u063A\u064E\u062F\u0670\u0648\u0629")
                .replace("\u0646\u064E\u062C\u064E\u0627\u0629", "\u0646\u064E\u062C\u0670\u0648\u0629")
                .replace("\u0634\u0652\u0643\u064E\u0627\u0629", "\u0634\u0652\u0643\u0670\u0648\u0629")
                .replace("\u0645\u064E\u0646\u064E\u0627\u0629", "\u0645\u064E\u0646\u0670\u0648\u0629")
            w = w.replace("\u064A\u0652\u0626\u064B", "\u064A\u0652\u0640\u064B\u0654")
            ws[i] = w
        }
        fun sonrakiVasl(i: Int): Boolean {
            val n = if (i + 1 < ws.size) ws[i + 1] else return true   // ayet sonu
            return n.isNotEmpty() && n[0] == '\u0627'   // vasl elifi: uzatma yapılmaz
        }
        for (i in ws.indices) {
            var w = ws[i]
            // Uzatmalı hâ zamiri: بِنَصْرِهٖ مَنْ
            if (w.length >= 4 && w.endsWith("\u0647\u0650") && w[w.length - 3] == '\u0650' && !sonrakiVasl(i))
                w = w.dropLast(1) + "\u0656"
            // Uzun yâ: الَّذٖینَ فٖی ذٰلِكَ ; sonrası vasl elifi ise kısa: فِی الْاَرْضِ
            w = Regex("\u0650\u064A(?![\u064B-\u065F\u0670])").replace(w) { m ->
                if (m.range.last == w.length - 1 && i + 1 < ws.size && sonrakiVasl(i)) "\u0650\u064A" else "\u0656\u064A"
            }
            ws[i] = w
        }
        return ws.joinToString(" ")
    }

    private fun waslHareke(w: String): String {
        fun hareke(c: Char) = c in '\u064B'..'\u0652' || c == '\u0670'
        if (w.length <= 2 || w[0] != '\u0627' || hareke(w[1])) return w
        val ek = if (w[1] == '\u0644') '\u064E' else {
            // vasl elifinden sonraki sakin harfi atla, üçüncü harfin harekesine bak: ötre ise ötre, değilse esre
            var i = 2
            while (i < w.length && hareke(w[i])) i++
            val ucuncuHareke = if (i + 1 < w.length) w[i + 1] else ' '
            if (ucuncuHareke == '\u064F') '\u064F' else '\u0650'
        }
        return w.substring(0, 1) + ek + w.substring(1)
    }

    private fun ilkSeddeKaldir(w: String): String {
        if (w.length < 2) return w
        var i = 1
        while (i < w.length && (w[i] in '\u064B'..'\u065F' || w[i] == '\u0670')) i++
        return w.substring(0, 1) + w.substring(1, i).replace("\u0651", "") + w.substring(i)
    }

    private fun maddIsaretle(t: String): String {
        val hemze = "\u0621\u0623\u0624\u0626\u0625\u0622"
        val onek = "\u0648\u0641\u0628\u0643\u0644\u062A"
        val ws = t.split(' ').toMutableList()
        for (wi in ws.indices) {
            val w = ws[wi]; val o = StringBuilder()
            for (j in w.indices) {
                val c = w[j]; o.append(c)
                if (c != '\u0627' || j < 1 || w[j - 1] != '\u064E') continue
                val nx = if (j + 1 < w.length) w[j + 1] else ' '
                if (nx == '\u0653' || nx == '\u0670') continue
                if (j == 2 && w[0] in onek && w.length > 3) continue   // وَالَّذِينَ, فَاتَّقُوا: vasl elifi
                var ok = false
                if (j + 1 < w.length) {
                    if (nx in hemze) ok = true
                    else {
                        var k = j + 2
                        while (k < w.length && w[k] in '\u064B'..'\u065F') { if (w[k] == '\u0651' || w[k] == '\u0652') ok = true; k++ }
                    }
                } else if (wi + 1 < ws.size && ws[wi + 1].isNotEmpty() && ws[wi + 1][0] in hemze) ok = true
                if (ok) o.insert(o.length - 1, '\u0653')
            }
            ws[wi] = o.toString()
        }
        for (wi in ws.indices) {
            val w = ws[wi]
            if (w.endsWith("\u064F\u0648\u0627") && wi + 1 < ws.size && ws[wi + 1].isNotEmpty() && ws[wi + 1][0] in hemze)
                ws[wi] = w.dropLast(2) + "\u0653" + w.takeLast(2)
        }
        return ws.joinToString(" ")
    }

    private fun sukunEkle(w: String): String {
        if (w.length < 3) return w
        val harfler = "\u0628\u062A\u062B\u062C\u062D\u062E\u062F\u0630\u0631\u0632\u0633\u0634\u0635\u0636\u0637\u0638\u0639\u063A\u0641\u0642\u0643\u0644\u0645\u0646"
        fun kisa(c: Char) = c == '\u064E' || c == '\u064F' || c == '\u0650'
        fun isaret(c: Char) = c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED'
        val sb = StringBuilder()
        for (i in w.indices) {
            val c = w[i]; sb.append(c)
            if (c !in harfler || i == 0 || !kisa(w[i - 1])) continue
            val son = i == w.length - 1
            val sonraki = if (son) ' ' else w[i + 1]
            if (!son && isaret(sonraki)) continue
            if (son || ((c == '\u0646' || c == '\u0645') && sonraki in '\u0621'..'\u064A')) sb.append('\u0652')
        }
        return sb.toString()
    }

    private var kelimeJeton = 0
    /** Ayetteki kelimeyi (ya da kuralın geçtiği iki kelimeyi) Saad el-Gâmidî'nin ayet kaydının içinden çalar */
    private fun kelimeDinle(sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean) {
        tts?.stop(); medyaDurdur()
        val jeton = ++kelimeJeton
        val uc = applicationContext
        Thread {
            val (indi, ar) = KelimeSes.hazirla(uc, sure, ayet, ilk, son, diyanet)
            runOnUiThread {
                if (jeton != kelimeJeton || isFinishing) return@runOnUiThread
                when {
                    !indi -> toast("Ses açılamadı (internet gerekli)")
                    ar == null -> { toast("Bu kelimenin yeri bulunamadı, âyetin tamamı okunuyor"); hafizSirali(listOf(sure to ayet)) }
                    else -> aralikCal(SesOnbellek.kaynak(this, NamazRehberi.HAFIZ, sure, ayet), ar[0], ar[1])
                }
            }
        }.start()
    }

    /** Ses dosyasının [bas, bit] ms aralığını çalar (bit -1: sonuna kadar) */
    private fun aralikCal(yol: String, bas: Int, bit: Int) {
        val mp = android.media.MediaPlayer(); medya = mp
        val izle = object : Runnable {
            override fun run() {
                if (medya !== mp) return
                val t = runCatching { mp.currentPosition }.getOrDefault(Int.MAX_VALUE)
                if (t >= bit) medyaDurdur() else handler.postDelayed(this, (bit - t).toLong().coerceIn(5L, 25L))
            }
        }
        runCatching {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(yol)
            mp.setOnPreparedListener { it.seekTo(bas.toLong(), android.media.MediaPlayer.SEEK_CLOSEST) }
            mp.setOnSeekCompleteListener { if (medya === mp) { it.start(); if (bit > 0) handler.post(izle) } }
            mp.setOnCompletionListener { if (medya === mp) medyaDurdur() }
            mp.setOnErrorListener { _, _, _ -> if (medya === mp) { toast("Ses çalınamadı"); medyaDurdur() }; true }
            mp.prepareAsync()
        }.onFailure { medyaDurdur(); toast("Ses çalınamadı") }
    }

    /** Sûre hakkında kartı: ad, iniş yeri ve sırası, ayet sayısı, kısa tanıtım, Diyanet bağlantısı */
    private fun sureBilgiKarti(no: Int) {
        val su = Kuran.sureler[no - 1]
        val d = android.app.Dialog(this)
        d.window?.apply { setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)) }
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = yuvarlak(KART, dpf(28)); setPadding(dp(24), dp(14), dp(24), dp(22))
        }
        k.addView(yazi("✕", 20f, YAZI2).apply { gravity = Gravity.END; setPadding(dp(8), dp(4), 0, dp(4)); setOnClickListener { d.dismiss() } })
        val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bas.addView(View(this).apply { setBackgroundColor(VURGU); alpha = 0.5f }, LinearLayout.LayoutParams(0, dp(1), 1f))
        bas.addView(TextView(this).apply {
            text = SureBilgi.ARAPCA[no - 1]; typeface = mushafYazi; textSize = 36f; setTextColor(VURGU); setPadding(dp(14), 0, dp(14), 0)
        })
        bas.addView(View(this).apply { setBackgroundColor(VURGU); alpha = 0.5f }, LinearLayout.LayoutParams(0, dp(1), 1f))
        k.addView(bas)
        k.addView(yazi("${su.ad} Sûresi", 22f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        k.addView(yazi("${if (SureBilgi.medineMi(no)) "Medine" else "Mekke"} dönemi · ${su.ayetSayisi} ayet · ${SureBilgi.INIS[no - 1]}. sırada indi", 13.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        val sp = Mushaf.SURE_SAYFA[no - 1]
        k.addView(yazi("Mushafta $no. sûre · Cüz ${Mushaf.cuzOf(sp)} · ${Mushaf.sayfaYazi(sp)}", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))
        k.addView(yazi(SureBilgi.OZET[no - 1], 16f, YAZI).apply { setLineSpacing(dpf(4), 1f) }, lp(ust = 18))
        val b = LinearLayout(this)
        b.addView(ikinciButon("Diyanet'te oku ↗") {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(SureBilgi.diyanetAdresi(no)))) }.onFailure { toast("Tarayıcı açılamadı") }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(anaButon("Sûreyi oku") { d.dismiss(); okuAc(sp, no, 1) }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(b, lp(ust = 18))
        k.addView(yazi("Ayrıntılı tanıtım ve meal: Diyanet İşleri Başkanlığı Kur'an-ı Kerim sitesi", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        Ceviri.uygula(this, k)
        d.setContentView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(k) })
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
        d.show()
    }

    private var tecvidSon = 0L
    /** Renkli harfe dokununca: hangi tecvid kuralı olduğunu ve açıklamasını gösteren alttan kart */
    private fun tecvidKarti(kod: Char, renk: Int, parca: String, sure: Int = 0, ayet: Int = 0, kelime: Int = 0, kelimeSon: Int = kelime, diyanet: Boolean = false) {
        if (SystemClock.uptimeMillis() - tecvidSon < 400) return
        tecvidSon = SystemClock.uptimeMillis()
        val ad = Mushaf.TECVID[kod]?.first ?: return
        val kural = Mushaf.TECVID_ANAHTAR[kod]?.let { Tecvid.KURALLAR[it] }
        val d = android.app.Dialog(this)
        d.window?.apply { setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)); setGravity(Gravity.BOTTOM) }
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(KART); cornerRadii = floatArrayOf(dpf(26), dpf(26), dpf(26), dpf(26), 0f, 0f, 0f, 0f) }
            setPadding(dp(22), dp(12), dp(22), dp(22))
        }
        k.addView(View(this).apply { background = yuvarlak(CIZGI, dpf(3)) }, LinearLayout.LayoutParams(dp(44), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) })
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(TextView(this).apply {
            text = parca.ifBlank { "ـ" }; typeface = mushafYazi; textSize = 24f; setTextColor(renk); gravity = Gravity.CENTER
            background = yuvarlak((renk and 0x00FFFFFF) or 0x1F000000, dpf(18)); includeFontPadding = true
        }, LinearLayout.LayoutParams(dp(76), dp(76)).apply { marginEnd = dp(14) })
        val s = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        s.addView(yazi("TECVİD KURALI", 11.5f, YAZI2, true).apply { letterSpacing = 0.14f })
        s.addView(yazi(kural?.ad ?: ad, 22f, renk, true), lp(ust = 2))
        s.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(View(this@MainActivity).apply { background = yuvarlak(renk, dpf(6)) }, LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(6) })
            addView(yazi("Bu renkle gösterilir", 12.5f, YAZI2))
        }, lp(ust = 4))
        ust.addView(s, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(ust)
        k.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, 1, ust = 16, alt = 14))
        k.addView(yazi(kural?.aciklama ?: ad, 15.5f, YAZI).apply { setLineSpacing(dpf(3), 1f) })
        if (sure > 0 && ayet > 0) {
            val ses = LinearLayout(this)
            // Kart açılınca ses ve kelime zamanları hazırlanır: düğmeye basınca beklenmez
            val uc = applicationContext
            if (kelime > 0) Thread { KelimeSes.hazirla(uc, sure, ayet, kelime, kelimeSon, diyanet) }.start()
            if (kelime > 0) ses.addView((anaButon("▶ Kelimeyi dinle") { kelimeDinle(sure, ayet, kelime, kelimeSon, diyanet) }).apply { textSize = 14f },
                LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(8) })
            ses.addView((ikinciButon("▶ Ayeti dinle") { kelimeJeton++; hafizSirali(listOf(sure to ayet)) }).apply { textSize = 14f },
                LinearLayout.LayoutParams(0, -1, 1f))
            k.addView(ses, lp(ust = 18))
            k.addView(yazi("Saad el-Ghamdi okuyor" + if (kelimeSon > kelime) " · Kural iki kelime arasında duyulur, ikisi birlikte okunur" else "", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        }
        d.setOnDismissListener { kelimeJeton++; medyaDurdur() }
        val b = LinearLayout(this)
        b.addView(ikinciButon("Tüm kurallar") { d.dismiss(); mahrecSekme = 1; altSayfa(Sayfa.MAHREC) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(anaButon("Tamam") { d.dismiss() }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(b, lp(ust = 18))
        // Renkleri tek dokunuşla kapat: okuma ayarlarındaki "Tecvid renkleri" anahtarıyla aynı ayar
        k.addView(ikinciButon("Tecvid renklerini kapat") {
            d.dismiss(); ayar.tecvidRenk = false; goster(Sayfa.SURE)
            toast("Tecvid renkleri kapatıldı. Okuma ayarlarından yeniden açabilirsiniz.")
        }, lp(-1, -2, ust = 10))
        Ceviri.uygula(this, k)
        d.setContentView(k); d.window?.setLayout(-1, -2); d.show()
    }

    private fun ayetEkle(ssb: android.text.SpannableStringBuilder, tv: TextView, j: Int, a: SayfaAyet, sus: Int) {
        val bas = ssb.length
        ssb.append(arapcaMetin(a)).append("\u00A0")
        val isaretBas = ssb.length
        ssb.append("\u25CB")
        ssb.setSpan(AyetSpan(a.ayet, sus), isaretBas, ssb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(object : android.text.style.ClickableSpan() {
            override fun onClick(w: View) { ayetMenusu(j) }
            override fun updateDrawState(ds: android.text.TextPaint) { ds.isUnderlineText = false }
        }, bas, ssb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ayetYerleri[j] = Triple(tv, bas, ssb.length)
        ssb.append(" ")
    }

    // ---- Mushaf okuyucu
    private fun sureSayfasi(): View {
        val zemin = kt(1); val yaziR = kt(2); val yazi2R = kt(3); val sus = kt(4)
        window.decorView.keepScreenOn = ayar.ekranAcik
        ayar.kaldigiSayfa = okunanSayfa
        // Hatim: sayfada 15 sn kalınınca okunmuş sayılır
        handler.removeCallbacks(hatimSayac)
        hatimSayfa = okunanSayfa
        handler.postDelayed(hatimSayac, 15_000)
        val kok = KaydirmaKap(this) { yon ->
            if (yon > 0 && okunanSayfa < Mushaf.SAYFA_SAYISI) { girisYonu = -1; okuAc(okunanSayfa + 1) }
            else if (yon < 0 && okunanSayfa > 1) { girisYonu = 1; okuAc(okunanSayfa - 1) }
        }.apply { setBackgroundColor(zemin) }
        val icerik = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(68), dp(14), dp(96))
            clipToPadding = false; clipChildren = false
        }
        // Üst çubuk: ☰ · sûre adı / sayfa-cüz · ع+T (görünüm) · otomatik kaydırma · ara · kapat
        val ustCubuk = FrameLayout(this).apply { setBackgroundColor(zemin); elevation = dpf(2) }
        val ustSira = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(10)) }
        val dugmeZemin = (yaziR and 0x00FFFFFF) or 0x14000000
        fun ustDugme(m: String, aciklama: String, boy: Float = 18f, f: () -> Unit) = yazi(m, boy, yaziR, true).apply {
            gravity = Gravity.CENTER; contentDescription = aciklama; maxLines = 1
            background = yuvarlak(dugmeZemin, dpf(22)); setOnClickListener { f() }
        }
        ustSira.addView(ustDugme("☰", "Menü") { kuranMenu() }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val baslikKol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(6), 0); setOnClickListener { sureBilgiKarti(Mushaf.sureOf(okunanSayfa)) } }
        val baslikAd = TextView(this).apply { setTextColor(yaziR); textSize = 16.5f; typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        val baslikAlt = yazi("", 12.5f, yazi2R, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        baslikKol.addView(baslikAd); baslikKol.addView(baslikAlt, lp(ust = 1))
        ustSira.addView(baslikKol, LinearLayout.LayoutParams(0, -2, 1f))
        fun baslikYaz(sureNo: Int, arapca: String = "") {
            val su = Kuran.sureler[sureNo - 1]
            baslikAd.text = android.text.SpannableStringBuilder(su.ad).apply {
                if (arapca.isNotBlank()) {
                    append("  "); val bas = length; append(arapca)
                    if (Build.VERSION.SDK_INT >= 28) mushafYazi?.let { setSpan(android.text.style.TypefaceSpan(it), bas, length, 0) }
                    setSpan(android.text.style.RelativeSizeSpan(1.1f), bas, length, 0)
                }
            }
        }
        val modlar = intArrayOf(0, 1, 2)
        val modAd = mapOf(0 to "Arapça", 1 to "Arapça + Meal", 2 to "Meal", 3 to "Öğren")
        val modIkon = mapOf(0 to "ع", 1 to "ع|M", 2 to "M", 3 to "ع·Ö")
        ustSira.addView(ustDugme(modIkon[ayar.okumaModu] ?: "ع", "Görünüm: ${modAd[ayar.okumaModu]}", if (ayar.okumaModu == 1) 14f else 18f) {
            val i = modlar.indexOf(ayar.okumaModu)
            ayar.okumaModu = modlar[(i + 1) % modlar.size]
            toast(modAd[ayar.okumaModu] ?: ""); okuAc(okunanSayfa)
        }, LinearLayout.LayoutParams(dp(50), dp(42)).apply { marginStart = dp(4) })
        val otoDugme = ustDugme("☝", "Otomatik kaydırma") { otoKaydirmaPenceresi() }
        otoDugmeRef = otoDugme
        ustSira.addView(otoDugme, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(6) })
        ustSira.addView(ustDugme("⌕", "Sûre ara", 20f) { sayfayaGit(true) }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(6) })
        ustSira.addView(ustDugme("✕", "Kapat") { otoKaydirAcik = false; goster(Sayfa.KURAN) }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(6) })
        ustCubuk.addView(ustSira, FrameLayout.LayoutParams(-1, -2))
        barAlt = baslikAlt
        baslikYaz(Mushaf.sureOf(okunanSayfa))
        // Üst çubuk iki satıra taşsa bile içerik altında kalmasın: yüksekliğe göre boşluk bırak
        ustCubuk.addOnLayoutChangeListener { v, _, t, _, b, _, _, _, _ ->
            val ust = (b - t) + dp(10)
            if (icerik.paddingTop != ust) icerik.setPadding(dp(14), ust, dp(14), dp(96))
        }
        val ustYazi = yazi("", 14f, yaziR, true).apply { gravity = Gravity.CENTER }
        icerik.addView(ustYazi, lp(alt = 12))
        val alan = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false }
        icerik.addView(alan)
        alan.addView(yazi("${Mushaf.sayfaYazi(okunanSayfa)} yükleniyor…", 15f, yazi2R).apply { gravity = Gravity.CENTER; setPadding(0, dp(60), 0, dp(60)) })
        val sv = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(icerik) }
        okumaSv = sv
        if (otoKaydirAcik) otoKaydirBaslat(sv)
        kok.addView(sv, FrameLayout.LayoutParams(-1, -1))

        // Alt çubuk: Okuyucu · Yazı tipi · ▶ Oku · Yer imleri · Diğer (hafız seçimi Diğer menüsünde)
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(zemin); setStroke(dp(1), (yaziR and 0x00FFFFFF) or 0x1F000000) }
            setPadding(dp(6), dp(6), dp(6), dp(8))
            elevation = dpf(10)
        }
        fun altDugme(ikon: String, ad: String, f: () -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(2))
            addView(yazi(ikon, 20f, yazi2R, true).apply { gravity = Gravity.CENTER })
            addView(yazi(ad, 12f, yazi2R, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 2))
            contentDescription = ad; setOnClickListener { f() }
        }
        bar.addView(altDugme("🎧\uFE0E", "Okuyucu") { oynaticiAc() }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(altDugme("Aa", "Yazı tipi") { yaziTipiSec() }, LinearLayout.LayoutParams(0, -2, 1f))
        val orta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        dinleBar = yazi("▶", 24f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; contentDescription = "Oku (dinle)"
            background = yuvarlak(karisRenk(sus, Color.BLACK, 0.25f), dpf(28))
            setOnClickListener { if (caliyor >= 0) { medyaDurdur(); vurgula(-1); barGuncelle() } else sayfaDinle(0) }
            setOnLongClickListener { hafizSec { barGuncelle() }; true }
        }
        orta.addView(dinleBar, LinearLayout.LayoutParams(dp(56), dp(56)))
        orta.addView(yazi("Oku", 12f, yaziR, true).apply { gravity = Gravity.CENTER }, lp(ust = 2))
        bar.addView(orta, LinearLayout.LayoutParams(0, -2, 1.1f))
        bar.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(2))
            addView(View(this@MainActivity).apply { background = YerImiSimge(yazi2R) }, LinearLayout.LayoutParams(dp(26), dp(26)))
            addView(yazi("Yer imleri", 12f, yazi2R, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 2))
            contentDescription = "Yer imleri"; setOnClickListener { yerImleriPenceresi() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(altDugme("⋯", "Diğer") { kuranDiger() }, LinearLayout.LayoutParams(0, -2, 1f))
        imBar = null
        kok.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        kok.addView(ustCubuk, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        // aşağı kaydırınca gizle, yukarı kaydırınca göster
        var ustGizli = false
        sv.setOnScrollChangeListener { _, _, y, _, oy ->
            val fark = y - oy
            val gizle = if (y < dp(30)) false else if (fark > dp(3)) true else if (fark < -dp(3)) false else ustGizli
            if (gizle != ustGizli) {
                ustGizli = gizle
                ustCubuk.animate().translationY(if (gizle) -(ustCubuk.height + dp(4)).toFloat() else 0f).setDuration(180).start()
                bar.animate().translationY(if (gizle) (bar.height + dp(12)).toFloat() else 0f).setDuration(180).start()
            }
        }
        val sureAdi = Kuran.sureler[Mushaf.sureOf(okunanSayfa) - 1].ad
        ustYazi.text = "$sureAdi • Cüz ${Mushaf.cuzOf(okunanSayfa)} • ${Mushaf.sayfaYazi(okunanSayfa)}"
        barGuncelle()

        kok.hedef = sv
        // İki parmakla açıp kapatınca Arapça, meal ve okunuş yazıları birlikte büyür/küçülür
        kok.yakinlastir = { oran ->
            val a0 = ayar.arapcaPunto; val m0 = ayar.mealPunto; val o0 = ayar.okunusPunto
            ayar.arapcaPunto = kotlin.math.round(a0 * oran).toInt().coerceIn(18, 44)
            ayar.mealPunto = kotlin.math.round(m0 * oran).toInt().coerceIn(12, 26)
            ayar.okunusPunto = kotlin.math.round(o0 * oran).toInt().coerceIn(11, 26)
            if (ayar.arapcaPunto != a0 || ayar.mealPunto != m0 || ayar.okunusPunto != o0) {
                Toast.makeText(this, "Yazı boyutu: ${ayar.arapcaPunto}", Toast.LENGTH_SHORT).show()
                goster(Sayfa.SURE)
            }
        }
        kok.yumusak = ayar.sayfaGecis == 1
        kok.yaprak = ayar.sayfaGecis == 2
        kok.izin = { yon -> if (yon > 0) okunanSayfa < Mushaf.SAYFA_SAYISI else okunanSayfa > 1 }
        if (girisYonu != 0) {
            val gy = girisYonu
            if (ayar.sayfaGecis == 2) {
                // Yaprak: yeni sayfa, eski sayfanın döndüğü sırt etrafında kitap yaprağı gibi açılır
                sv.cameraDistance = 9000 * resources.displayMetrics.density
                sv.rotationY = if (gy < 0) -90f else 90f   // ilk karede kenardan görünür (görünmez), sonra açılır
                sv.post {
                    sv.pivotX = if (gy < 0) sv.width.toFloat() else 0f; sv.pivotY = sv.height / 2f
                    sv.animate().rotationY(0f).setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator(1.5f)).start()
                }
            } else if (ayar.sayfaGecis == 1) {
                sv.alpha = 0f; sv.translationX = gy * dpf(40)
                sv.animate().alpha(1f).translationX(0f).setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
            } else {
                sv.translationX = gy * resources.displayMetrics.widthPixels.toFloat()
                sv.animate().translationX(0f).setDuration(230).setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
            }
            girisYonu = 0
        }
        val no = okunanSayfa
        val mod = ayar.okumaModu
        val sadeYazi = ayar.kuranYazi != 0
        val tecvidAcik = ayar.tecvidRenk && ayar.kuranYazi == 0
        Thread {
            val okunuslu = mod == 3 || ayar.okunusGoster || yatayOrtu != null
            val sonuc = runCatching { Mushaf.yukle(applicationContext, no, ayar.mealKaynak, tecvidAcik, sadeYazi, okunuslu) }
            runOnUiThread {
                if (sayfa != Sayfa.SURE || okunanSayfa != no) return@runOnUiThread
                alan.removeAllViews(); ayetYerleri.clear(); vurguSpan = null; vurguMetin = null; kelimeIstekleri.clear()
                sonuc.onFailure {
                    alan.addView(yazi("Sayfa indirilemedi. İnternet bağlantınızı kontrol edin.", 15f, HATA).apply { gravity = Gravity.CENTER }, lp(ust = 40, alt = 12))
                    alan.addView(anaButon("Tekrar dene") { okuAc(no) })
                }
                sonuc.onSuccess { ayetler ->
                    sayfaAyetleri = ayetler
                    yatayGuncelle()
                    val ilk = ayetler.firstOrNull()
                    if (ilk != null) {
                        val ad = Kuran.sureler[ilk.sure - 1].ad
                        baslikYaz(ilk.sure, ilk.sureAdAr)
                        ustYazi.text = "$ad • Cüz ${ilk.cuz} • ${Mushaf.sayfaYazi(no)}"
                    }
                    if (ayetler.any { it.ayet == 1 }) ustYazi.visibility = View.GONE
                    // Mushaf görünümü: sayfa, eklenen PDF'ten resim olarak çizilir
                    if (ayar.okumaGorunum == 1 && MushafPdf.varMi(this)) {
                        ustYazi.visibility = View.GONE
                        val resim = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = "Mushaf sayfa $no" }
                        alan.addView(resim, LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(8), 0, -dp(8), 0) })
                        val gen = resources.displayMetrics.widthPixels
                        val uc = applicationContext
                        Thread {
                            val b = MushafPdf.ciz(uc, MushafPdf.pdfSayfasi(no), gen)
                            runOnUiThread {
                                if (sayfa != Sayfa.SURE || okunanSayfa != no) { b?.recycle(); return@runOnUiThread }
                                if (b != null) resim.setImageBitmap(b) else alan.addView(yazi("Mushaf sayfası açılamadı. Menü › Okuma görünümü'nden PDF'i yeniden ekleyin.", 14f, HATA).apply { gravity = Gravity.CENTER }, lp(ust = 20))
                            }
                        }.start()
                        return@onSuccess
                    }
                    // Sureye göre bölümlere ayır
                    val sureBasYerleri = mutableMapOf<Int, View>()
                    var bolumBas = 0
                    while (bolumBas < ayetler.size) {
                        val su = ayetler[bolumBas].sure
                        var son = bolumBas
                        while (son + 1 < ayetler.size && ayetler[son + 1].sure == su) son++
                        if (ayetler[bolumBas].ayet == 1) {
                            val baslikV = SureBasligi(this, ayetler[bolumBas].sureAdAr, mushafYazi, ayetler[bolumBas].sure)
                            sureBasYerleri[su] = baslikV
                            alan.addView(baslikV,
                                // kenar boşluğunu sıfırla: başlık ekranın iki kenarına dayansın
                                LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(14), dp(6), -dp(14), dp(10)) })
                            // Sûrenin ilk sayfası: kısa tanıtım kartı (dokununca tamamı)
                            val bilgiNo = su
                            alan.addView(LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14))
                                background = yuvarlak((yaziR and 0x00FFFFFF) or 0x10000000, dpf(20))
                                addView(TextView(this@MainActivity).apply {
                                    textSize = 15f; setTextColor(yaziR); setLineSpacing(dpf(3), 1f); maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END
                                    val sr = Kuran.sureler[bilgiNo - 1]
                                    text = "${if (SureBilgi.medineMi(bilgiNo)) "Medine" else "Mekke"} döneminde inmiştir. ${sr.ayetSayisi} âyettir. " + SureBilgi.OZET[bilgiNo - 1]
                                })
                                addView(yazi("Devamını oku", 14.5f, sus, true), lp(ust = 6))
                                setOnClickListener { sureBilgiKarti(bilgiNo) }
                            }, lp(alt = 12))
                            if (su != 1 && su != 9) alan.addView(TextView(this).apply {
                                text = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّح۪يمِ"; typeface = mushafYazi; textSize = ayar.arapcaPunto.toFloat()
                                setTextColor(yaziR); gravity = Gravity.CENTER
                            }, lp(alt = 6))
                        }
                        // Harflerin taşan kısımları (uzun kuyruk, üst işaret) metin kutusunun kenarında kesilmesin:
                        // TextView'in içerik kırpmasını atlayıp satırları doğrudan çiziyoruz
                        fun arapcaTv() = object : TextView(this@MainActivity) {
                            override fun onDraw(canvas: android.graphics.Canvas) {
                                val l = layout
                                if (l == null) { super.onDraw(canvas); return }
                                canvas.save()
                                canvas.translate(compoundPaddingLeft.toFloat(), extendedPaddingTop.toFloat())
                                paint.color = currentTextColor; paint.drawableState = drawableState   // tema rengi (gece modunda siyah kalmasın)
                                l.draw(canvas)
                                canvas.restore()
                            }
                        }.apply {
                            typeface = mushafYazi; textSize = ayar.arapcaPunto.toFloat(); setTextColor(yaziR)
                            if (tanitimHedef["metin"]?.isAttachedToWindow != true) tanitimHedef["metin"] = this
                            // Büyük yazıda harflerin kuyrukları satır dışına taşmasın: yazı boyuyla orantılı yan boşluk
                            val tasma = (ayar.arapcaPunto * resources.displayMetrics.scaledDensity * 0.3f).toInt()
                            setPadding(tasma, 0, tasma, 0)
                            textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.START
                            setLineSpacing(dpf(ayar.arapcaSatir), 1f)
                            if (Build.VERSION.SDK_INT >= 23) { breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE; hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE }
                            // Mushaf düzeni: satırlar iki yana yaslanır (kelimeler arası boşluk açılır; harfler uzatılmaz)
                            if (ayar.mushafYasla && Build.VERSION.SDK_INT >= 26) justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
                            movementMethod = android.text.method.LinkMovementMethod.getInstance()
                            highlightColor = Color.TRANSPARENT
                        }
                        fun okunusTv(a: SayfaAyet) = TextView(this).apply {
                            textSize = ayar.okunusPunto.toFloat(); setTextColor(sus); setLineSpacing(dpf(2), 1f)
                            setTypeface(Typeface.SERIF, Typeface.ITALIC)
                            text = android.text.Html.fromHtml(a.okunus, android.text.Html.FROM_HTML_MODE_LEGACY)
                        }
                        fun mealTv(a: SayfaAyet, j: Int) = TextView(this).apply {
                            textSize = ayar.mealPunto.toFloat(); setTextColor(yaziR); setLineSpacing(dpf(3), 1f)
                            text = android.text.SpannableStringBuilder().apply {
                                append("${a.ayet}. ", StyleSpan(Typeface.BOLD), 0)
                                append(a.meal.ifEmpty { "(Meal indirilemedi)" })
                            }
                            setOnClickListener { ayetMenusu(j) }
                        }
                        when (mod) {
                            0 -> {
                                val tv = arapcaTv(); val ssb = android.text.SpannableStringBuilder()
                                for (j in bolumBas..son) ayetEkle(ssb, tv, j, ayetler[j], sus)
                                tv.setText(ssb, TextView.BufferType.SPANNABLE)
                                alan.addView(tv, lp(alt = 6))
                            }
                            1 -> for (j in bolumBas..son) {
                                val a = ayetler[j]
                                val tv = arapcaTv(); val ssb = android.text.SpannableStringBuilder()
                                ayetEkle(ssb, tv, j, a, sus)
                                tv.setText(ssb, TextView.BufferType.SPANNABLE)
                                alan.addView(tv)
                                if (ayar.okunusGoster && a.okunus.isNotEmpty()) alan.addView(okunusTv(a), lp(ust = 4))
                                alan.addView(mealTv(a, j).apply {
                                    setTextColor(yazi2R)
                                    background = yuvarlak((yaziR and 0x00FFFFFF) or 0x0A000000, dpf(12))
                                    setPadding(dp(12), dp(10), dp(12), dp(10))
                                }, lp(ust = 4, alt = 14))
                            }
                            3 -> for (j in bolumBas..son) {
                                // Öğren: ayet ayet Arapça, okunuş ve anlam kartı
                                val a = ayetler[j]
                                val kartO = LinearLayout(this).apply {
                                    orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
                                    background = yuvarlak((yaziR and 0x00FFFFFF) or 0x0A000000, dpf(16))
                                }
                                val tv = arapcaTv(); val ssb = android.text.SpannableStringBuilder()
                                ayetEkle(ssb, tv, j, a, sus)
                                tv.setText(ssb, TextView.BufferType.SPANNABLE)
                                kartO.addView(tv)
                                if (a.okunus.isNotEmpty()) {
                                    kartO.addView(yazi("OKUNUŞU", 10.5f, sus, true).apply { letterSpacing = 0.1f }, lp(ust = 8))
                                    kartO.addView(okunusTv(a), lp(ust = 2))
                                }
                                // kelime kelime meal (arka planda yüklenir)
                                val akis = KelimeAkis(this, dp(6))
                                kartO.addView(yazi("KELİME KELİME", 10.5f, sus, true).apply { letterSpacing = 0.1f }, lp(ust = 10))
                                kartO.addView(akis, lp(ust = 4))
                                kelimeIstekleri.add(Triple(a.sure, a.ayet, akis))
                                kartO.addView(yazi("ANLAMI", 10.5f, sus, true).apply { letterSpacing = 0.1f }, lp(ust = 10))
                                kartO.addView(mealTv(a, j).apply { setTextColor(yazi2R) }, lp(ust = 2))
                                alan.addView(kartO, lp(alt = 12))
                            }
                            else -> {
                                val mk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                                for (j in bolumBas..son) {
                                    if (ayar.okunusGoster && ayetler[j].okunus.isNotEmpty()) mk.addView(okunusTv(ayetler[j]), lp(alt = 3))
                                    mk.addView(mealTv(ayetler[j], j), lp(alt = 10))
                                }
                                alan.addView(mk, lp(ust = 4, alt = 10))
                            }
                        }
                        bolumBas = son + 1
                    }
                    if (kelimeIstekleri.isNotEmpty()) {
                        alan.addView(yazi(KelimeMeal.KAYNAK, 10.5f, yazi2R).apply { gravity = Gravity.CENTER }, lp(ust = 4))
                        kelimeleriYukle(no, yaziR, yazi2R, sus)
                    }
                    // sayfa gezinme
                    val gez = LinearLayout(this)
                    gez.addView(yazi("◀  Sonraki sayfa", 14f, yaziR, true).apply {
                        gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), (yaziR and 0x00FFFFFF) or 0x44000000)
                        setPadding(0, dp(12), 0, dp(12)); setOnClickListener { if (no < Mushaf.SAYFA_SAYISI) { girisYonu = -1; okuAc(no + 1) } }
                    }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
                    gez.addView(yazi("Önceki sayfa  ▶", 14f, yaziR, true).apply {
                        gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), (yaziR and 0x00FFFFFF) or 0x44000000)
                        setPadding(0, dp(12), 0, dp(12)); setOnClickListener { if (no > 1) { girisYonu = 1; okuAc(no - 1) } }
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    alan.addView(gez, lp(ust = 14))
                    alan.addView(yazi("Ayete dokunun: dinle, yer imi, paylaş · Sayfa çevirmek için sağa/sola kaydırın", 11.5f, yazi2R).apply {
                        gravity = Gravity.CENTER
                    }, lp(ust = 10))
                    // hedef ayete kaydır
                    if (hedefSure > 0 && hedefAyet > 1) {
                        val hi = ayetler.indexOfFirst { it.sure == hedefSure && it.ayet == hedefAyet }
                        ayetYerleri[hi]?.let { (tv, bas, _) ->
                            tv.post {
                                val line = tv.layout?.getLineForOffset(bas) ?: 0
                                val y = tv.top + alan.top + (tv.layout?.getLineTop(line) ?: 0)
                                sv.scrollTo(0, (y - dp(60)).coerceAtLeast(0))
                                vurgula(hi)
                            }
                        }
                    }
                    // Aranan sûre sayfada başka sûrenin altındaysa (ör. Nâs, İhlâs ile aynı sayfada) başlığına kaydır
                    if (hedefSure > 0 && hedefAyet <= 1 && ayetler.firstOrNull()?.sure != hedefSure) {
                        val hi = ayetler.indexOfFirst { it.sure == hedefSure && it.ayet == 1 }
                        val bv = sureBasYerleri[hedefSure]
                        if (hi >= 0 && bv != null) {
                            baslikYaz(hedefSure, ayetler[hi].sureAdAr)
                            bv.post {
                                sv.scrollTo(0, (bv.top + alan.top - dp(70)).coerceAtLeast(0))
                                vurgula(hi)
                                bv.alpha = 0.35f; bv.animate().alpha(1f).setDuration(700).start()
                            }
                        }
                    }
                    if (sayfaSonuDevam) { sayfaSonuDevam = false; sayfaDinle(0, sayfaSonuMod) }
                }
            }
        }.start()
        return kok
    }

    // ------------------------------------------------------------------ EZAN

    private fun dosyaAdi(uri: String): String = EzanServisi.hazirAd(uri)
        ?: (if (uri.startsWith("file:")) Uri.parse(uri).lastPathSegment?.split('_', limit = 3)?.getOrNull(2)?.takeIf { it.isNotBlank() } else null)
        ?: dosyaAdiSaglayici(uri)

    private fun dosyaAdiSaglayici(uri: String): String = runCatching {
        contentResolver.query(Uri.parse(uri), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull() ?: "Seçili kayıt"

    private var onizleme: android.media.MediaPlayer? = null
    private fun onizlemeDurdur() { onizleme?.let { runCatching { it.stop() }; it.release() }; onizleme = null }

    /** Ezan sesi seçimi: hazır sesler (dinle + seç), telefondan dosya, tüm vakitlere uygula */
    private fun ezanSesSec(i: Int) {
        val mevcut = EzanServisi.etkinSes(this, ayar, i)
        val d = android.app.Dialog(this)
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(14)); background = yuvarlak(if (tema.koyu) tema.orta else Color.WHITE, dpf(22)) }
        k.addView(yazi("${EzanServisi.ADLAR[i]} ezanı", 19f, YAZI, true))
        k.addView(yazi("Dinlemek için ▶, seçmek için satıra dokunun.", 12.5f, YAZI2), lp(ust = 2, alt = 10))
        fun satir(ad: String, uri: String) {
            val secili = uri == mevcut
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(10), dp(8), dp(10))
                background = if (secili) yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(14), dp(1), VURGU) else yuvarlak(KART, dpf(14), dp(1), CIZGI)
                minimumHeight = dp(52)
            }
            r.addView(yazi(if (secili) "✓" else "♪", 16f, VURGU, true), LinearLayout.LayoutParams(dp(26), -2))
            r.addView(yazi(ad, 15f, YAZI, secili).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(yazi("▶", 18f, VURGU, true).apply {
                gravity = Gravity.CENTER; contentDescription = "$ad dinle"
                setOnClickListener {
                    onizlemeDurdur()
                    onizleme = runCatching {
                        android.media.MediaPlayer().apply {
                            setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
                            setDataSource(this@MainActivity, Uri.parse(uri))
                            setOnPreparedListener { it.start() }
                            setOnCompletionListener { onizlemeDurdur() }
                            setOnErrorListener { _, _, _ -> onizlemeDurdur(); toast("Ses çalınamadı"); true }
                            prepareAsync()
                        }
                    }.getOrNull()
                }
            }, LinearLayout.LayoutParams(dp(48), dp(40)))
            r.setOnClickListener {
                onizlemeDurdur(); ayar.setEzanSes(i, uri); d.dismiss()
                toast("${EzanServisi.ADLAR[i]}: $ad"); goster(Sayfa.EZAN)
            }
            k.addView(r, lp(alt = 8))
        }
        k.addView(etiket("Hazır ezan sesleri"), lp(alt = 6))
        for ((dosya, ad) in EzanServisi.HAZIR) satir(ad, EzanServisi.hazirUri(this, dosya))
        if (EzanServisi.hazirAd(mevcut) == null) {
            k.addView(etiket("Telefondan eklediğiniz"), lp(ust = 4, alt = 6))
            satir(dosyaAdi(mevcut), mevcut)
        }
        k.addView(ikinciButon("📁  Telefondan ses dosyası ekle") {
            onizlemeDurdur(); d.dismiss()
            runCatching {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*" }, 300 + i)
            }.onFailure { toast("Dosya seçici açılamadı") }
        }, lp(ust = 6))
        k.addView(ikinciButon("⇉  Bu vaktin sesini tüm vakitlere uygula") {
            onizlemeDurdur(); for (j in 0 until 5) ayar.setEzanSes(j, mevcut); d.dismiss(); toast("Tüm vakitlere uygulandı"); goster(Sayfa.EZAN)
        }, lp(ust = 8))
        d.setContentView(ScrollView(this).apply { addView(k) })
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), -2)
        d.setOnDismissListener { onizlemeDurdur() }
        d.show()
    }

    @Deprecated("Deprecated in Java")
    /** Vakit bildirimleri için zil tonu seçimi (telefonun bildirim ve zil sesleri) */
    private fun bildirimSesiSec() {
        val secenekler = listOf(
            "♪ Telefondaki seslerden seç" to {
                val mevcut = Alarmlar.bildirimSesi(this)
                val i = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, "Vakit bildirim sesi")
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        when { mevcut == null -> Settings.System.DEFAULT_NOTIFICATION_URI; mevcut.isEmpty() -> null; else -> Uri.parse(mevcut) })
                }
                runCatching { startActivityForResult(i, 430) }.onFailure { toast("Ses seçici açılamadı") }
            },
            "♫ Zil seslerinden seç" to {
                val i = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_RINGTONE or android.media.RingtoneManager.TYPE_ALARM)
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, "Vakit bildirim sesi")
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                }
                runCatching { startActivityForResult(i, 430) }.onFailure { toast("Ses seçici açılamadı") }
            },
            "↺ Varsayılan sese dön" to { Alarmlar.bildirimSesiAyarla(this, null); toast("Bildirim sesi: Varsayılan"); degisti() },
            "🔕 Sessiz (yalnız titreşim)" to { Alarmlar.bildirimSesiAyarla(this, ""); toast("Bildirim sesi: Sessiz"); degisti() },
            "⚙ Gelişmiş (sistem ayarları)" to {
                Alarmlar.kanalOlustur(this)
                runCatching { startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, Alarmlar.kanal(this@MainActivity))
                }) }
                Unit
            }
        )
        secenekPenceresi("Bildirim sesi", "Şu an: ${Alarmlar.bildirimSesiAd(this)}", secenekler.map { it.first }) { i -> secenekler[i].second() }
    }

    // ---------- Hesap (Google ile giriş + senkron) ----------
    private fun hesapKarti(): LinearLayout {
        val hk = kart()
        hk.addView(etiket("Hesap ve senkron"))
        if (!Hesap.girisli(this)) {
            hk.addView(yazi("Google hesabınla giriş yaparsan yer imleri, ezber ilerlemesi, hatimler, okuma yerin, namaz takibi ve ayarların bütün telefonlarında aynı olur, telefon değişince kaybolmaz. Giriş isteğe bağlıdır.", 12.5f, YAZI2).apply { setLineSpacing(0f, 1.15f) }, lp(ust = 4, alt = 12))
            hk.addView(anaButon("G  Google ile giriş yap") { googleGiris() })
        } else {
            val ad = Hesap.ad(this); val ep = Hesap.eposta(this)
            hk.addView(yazi(ad.ifEmpty { ep }, 16f, YAZI, true), lp(ust = 6))
            if (ad.isNotEmpty() && ep.isNotEmpty()) hk.addView(yazi(ep, 12.5f, YAZI2), lp(ust = 2))
            val son = Hesap.sonSenkron(this)
            val hata = Hesap.sonHata(this)
            val durum = when {
                hata.isNotEmpty() -> "Son eşitleme olmadı: $hata"
                son > 0 -> "Son eşitleme: " + java.time.Instant.ofEpochMilli(son).atZone(java.time.ZoneId.systemDefault())
                    .let { z -> (if (z.toLocalDate() == LocalDate.now()) "bugün " else z.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("d.MM.yyyy "))) + z.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }
                else -> "Henüz eşitlenmedi"
            }
            hk.addView(yazi("$durum\nVerilerin uygulama açılıp kapanırken kendiliğinden eşitlenir.", 12.5f, YAZI2).apply { setLineSpacing(0f, 1.15f) }, lp(ust = 8, alt = 12))
            val hb = LinearLayout(this)
            hb.addView(anaButon("⟳  Şimdi eşitle") { simdiEsitle() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            hb.addView(ikinciButon("Çıkış yap") { hesapCikis() }, LinearLayout.LayoutParams(0, -2, 1f))
            hk.addView(hb)
            hk.addView(yazi("Hesabımı sil", 13f, Color.parseColor("#D9534F"), true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4))
                setOnClickListener { hesapSilSor() }
            }, lp(ust = 6))
        }
        return hk
    }

    private var hesapMesgul = false

    private fun googleGiris() {
        if (hesapMesgul) return
        Hesap.googleSec(this) { gJeton, hata ->
            if (gJeton == null) { if (hata != null) girisHatasi(hata); return@googleSec }
            hesapMesgul = true; toast("Giriş yapılıyor…")
            val uc = applicationContext
            Thread {
                val r = runCatching { Hesap.girisYap(uc, gJeton) }
                if (r.getOrDefault(false)) runCatching { WidgetGuncelle.hepsi(uc); Alarmlar.planla(uc) }
                runOnUiThread {
                    hesapMesgul = false
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    r.onSuccess { geldi -> toast(if (geldi) "Giriş yapıldı, verilerin bu telefona geldi ✓" else "Giriş yapıldı, verilerin buluta kaydedildi ✓"); if (geldi) recreate() else if (sayfa == Sayfa.AYAR) goster(Sayfa.AYAR) }
                        .onFailure { e -> girisHatasi(e.message ?: "Giriş yapılamadı"); if (sayfa == Sayfa.AYAR) goster(Sayfa.AYAR) }
                }
            }.start()
        }
    }

    /** Giriş hatası kısa bir bildirimde kaybolmasın: okunup ekran görüntüsü alınabilsin diye pencerede gösterilir */
    private fun girisHatasi(m: String) {
        if (isFinishing || isDestroyed) return
        if (!m.contains('\n')) { toast(m); return }
        AlertDialog.Builder(this, diyalogTema()).setTitle("Giriş yapılamadı").setMessage(m)
            .setPositiveButton("Tamam", null).show()
    }

    private fun simdiEsitle() {
        if (hesapMesgul) return
        hesapMesgul = true; toast("Eşitleniyor…")
        val uc = applicationContext
        Thread {
            val r = runCatching { Hesap.senkron(uc) }
            if (r.getOrDefault(false)) runCatching { WidgetGuncelle.hepsi(uc); Alarmlar.planla(uc) }
            runOnUiThread {
                hesapMesgul = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                r.onSuccess { geldi -> toast("Eşitlendi ✓"); if (geldi) recreate() else goster(Sayfa.AYAR) }
                    .onFailure { e -> toast(e.message ?: "Eşitlenemedi"); goster(Sayfa.AYAR) }
            }
        }.start()
    }

    private fun hesapCikis() {
        AlertDialog.Builder(this, diyalogTema()).setTitle("Çıkış yapılsın mı?")
            .setMessage("Telefondaki verilerin kalır ama artık eşitlenmez. Hatim halkalarında aldığın cüzleri işaretlemek ve yönettiğin halkaları yönetmek için yeniden giriş yapman gerekir.")
            .setPositiveButton("Çıkış yap") { _, _ ->
                val uc = applicationContext
                Thread { runCatching { Hesap.senkron(uc) }; Hesap.cikis(uc); runOnUiThread { if (!isFinishing && !isDestroyed) { toast("Çıkış yapıldı"); goster(Sayfa.AYAR) } } }.start()
            }.setNegativeButton("Vazgeç", null).show()
    }

    private fun hesapSilSor() {
        AlertDialog.Builder(this, diyalogTema()).setTitle("Hesabın silinsin mi?")
            .setMessage("Google hesabınla bağlı Ezan Vaktim hesabın ve buluttaki bütün verilerin (yer imleri, ezber, hatim, ayarlar) kalıcı olarak silinir. Bu telefondaki veriler kalır.\n\nHatim halkalarında aldığın cüzler ve adın, o halkanın ortak listesi olduğu için halkada kalır; istersen önce halkadan çık.\n\nOnaylamak için Google hesabını bir kez daha seçeceksin.")
            .setPositiveButton("Hesabımı sil") { _, _ ->
                Hesap.googleSec(this) { gJeton, hata ->
                    if (gJeton == null) { if (hata != null) girisHatasi(hata); return@googleSec }
                    hesapMesgul = true; toast("Hesap siliniyor…")
                    val uc = applicationContext
                    Thread {
                        val r = runCatching { Hesap.hesabiSil(uc, gJeton) }
                        runOnUiThread {
                            hesapMesgul = false
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            r.onSuccess { toast("Hesabın ve buluttaki verilerin silindi") }.onFailure { e -> toast(e.message ?: "Hesap silinemedi") }
                            goster(Sayfa.AYAR)
                        }
                    }.start()
                }
            }.setNegativeButton("Vazgeç", null).show()
    }

    override fun onActivityResult(kod: Int, sonuc: Int, veri: Intent?) {
        super.onActivityResult(kod, sonuc, veri)
        sonucGeldi = true
        if (kod == 440) { if (sonuc == RESULT_OK) veri?.data?.let { grupResmiKirp(it) }; return }
        if (kod == 430 && sonuc == RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = veri?.getParcelableExtra<Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            val ses = when {
                uri == null -> ""                                                   // Sessiz seçildi
                uri == Settings.System.DEFAULT_NOTIFICATION_URI -> null             // Varsayılan
                else -> uri.toString()
            }
            Alarmlar.bildirimSesiAyarla(this, ses)
            toast("Bildirim sesi: ${Alarmlar.bildirimSesiAd(this)}")
            // Seçilen sesi kısaca çal
            if (!ses.isNullOrEmpty()) runCatching {
                val r = android.media.RingtoneManager.getRingtone(this, Uri.parse(ses))
                r?.play(); android.os.Handler(mainLooper).postDelayed({ runCatching { r?.stop() } }, 3500)
            }
            return
        }
        if (kod == 401 && sonuc == RESULT_OK) {
            val uri = veri?.data ?: return
            runCatching { Yedek.disaAktar(this, uri) }.onSuccess { toast("Yedek kaydedildi ✓") }.onFailure { toast("Yedeklenemedi") }
            return
        }
        if (kod == 402 && sonuc == RESULT_OK) {
            val uri = veri?.data ?: return
            AlertDialog.Builder(this, diyalogTema()).setTitle("Yedek geri yüklensin mi?")
                .setMessage("Bu telefondaki puan, seri, takip ve ayarlar yedektekilerle değiştirilecek.")
                .setPositiveButton("Geri yükle") { _, _ ->
                    runCatching { Yedek.iceAktar(this, uri) }
                        .onSuccess { runCatching { Alarmlar.planla(this) }; runCatching { WidgetGuncelle.hepsi(this) }; toast("Yedek geri yüklendi ✓"); recreate() }
                        .onFailure { toast(it.message?.takeIf { m -> m.contains("yedeği") } ?: "Geri yüklenemedi: dosya okunamadı") }
                }.setNegativeButton("Vazgeç", null).show()
            return
        }
        if (kod == 420 && sonuc == RESULT_OK) {
            val uri = veri?.data ?: return
            toast("Mushaf hazırlanıyor…")
            val uc = applicationContext
            Thread {
                MushafPdf.kapat()
                val tamam = runCatching {
                    val gecici = java.io.File(uc.filesDir, "mushaf_yeni.pdf")
                    uc.contentResolver.openInputStream(uri)!!.use { g -> gecici.outputStream().use { g.copyTo(it) } }
                    gecici.renameTo(MushafPdf.dosya(uc)) || run { gecici.copyTo(MushafPdf.dosya(uc), true); gecici.delete(); true }
                }.getOrDefault(false) && MushafPdf.gecerli(uc)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (tamam) { ayar.okumaGorunum = 1; toast("Mushaf eklendi (${MushafPdf.sayfaSayisi(uc)} sayfa)"); if (sayfa == Sayfa.SURE) okuAc(okunanSayfa) }
                    else { MushafPdf.sil(uc); toast("PDF açılamadı. Başka bir dosya deneyin.") }
                }
            }.start()
            return
        }
        if (kod in 300..304 && sonuc == RESULT_OK) {
            val uri = veri?.data ?: return
            val no = kod - 300
            // Dosya uygulamanın içine kopyalanır: kaynak taşınsa/silinse ya da izin kalksa da ezan okunur
            toast("Ezan sesi hazırlanıyor…")
            val uc = applicationContext
            Thread {
                val adi = runCatching { uc.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull()
                    ?.replace(Regex("[^\\p{L}\\p{N} ._-]"), "")?.take(60) ?: "kayit"
                uc.filesDir.listFiles()?.filter { it.name.startsWith("ezan_${no}_") }?.forEach { it.delete() }
                val hedef = java.io.File(uc.filesDir, "ezan_${no}_$adi")
                val kopya = runCatching {
                    uc.contentResolver.openInputStream(uri)!!.use { gir -> hedef.outputStream().use { gir.copyTo(it) } }
                    android.net.Uri.fromFile(hedef).toString()
                }.getOrNull()
                if (kopya == null) runCatching { uc.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    ayar.setEzanSes(no, kopya ?: uri.toString())
                    toast("${EzanServisi.ADLAR[no]} için ezan sesi seçildi")
                    if (sayfa == Sayfa.EZAN) goster(Sayfa.EZAN)
                }
            }.start()
        }
    }

    /** "Ezan çalacak mı?" kontrolü: ezanı engelleyebilecek her şeyi tek kartta gösterir */
    private fun ezanKontrolKarti(): View {
        val am = getSystemService(android.media.AudioManager::class.java)
        val pm = getSystemService(android.os.PowerManager::class.java)
        val secili = (0 until 5).filter { ayar.ezanVakit(it) }
        val sesSorunlu = secili.filter { !EzanServisi.sesOkunabilir(this, EzanServisi.etkinSes(this, ayar, it)) }
        val maddeler = listOf(
            Triple("Bildirim izni", Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED, "Ezan bildirimi ve Durdur düğmesi için gerekli"),
            Triple("Alarmlar ve hatırlatıcılar izni", Alarmlar.tamZamanliIzinVar(this), "Ezanın dakikası dakikasına okunması için"),
            Triple("Pil kısıtlaması yok", pm.isIgnoringBatteryOptimizations(packageName), "Bazı telefonlar arka plandaki ezanı engelleyebilir"),
            Triple("Alarm ses seviyesi açık", am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) > 0, "Ezan alarm ses seviyesinde okunur"),
            Triple("Zil sesi açık", am.ringerMode == android.media.AudioManager.RINGER_MODE_NORMAL || ayar.ezanSessizde,
                "Telefon titreşim veya sessizdeyken ezan okunmaz. Aşağıdaki \"sessizdeyken de okunsun\" ayarını açabilirsiniz."),
            Triple("Ezan sesleri seçili ve okunabiliyor", secili.isNotEmpty() && sesSorunlu.isEmpty(),
                if (secili.isEmpty()) "Hiçbir vakit için ezan seçili değil" else if (sesSorunlu.isEmpty()) "Seçili ${secili.size} vakit hazır"
                else "Ses dosyası yok/okunamıyor: " + sesSorunlu.joinToString(", ") { EzanServisi.ADLAR[it] })
        )
        val hepsiTamam = maddeler.all { it.second }
        val c = kart(16)
        c.addView(yazi(if (hepsiTamam) "✓ Ezan okunmaya hazır" else "⚠ Ezan okunmayabilir", 16f, if (hepsiTamam) VURGU else UYARI, true))
        for ((ad, tamam, aciklama) in maddeler) {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            r.addView(yazi(if (tamam) "✓" else "✗", 15f, if (tamam) VURGU else UYARI, true), LinearLayout.LayoutParams(dp(24), -2))
            val sut = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sut.addView(yazi(ad, 13.5f, YAZI, !tamam))
            if (!tamam || ad.startsWith("Ezan sesleri")) sut.addView(yazi(aciklama, 11.5f, YAZI2))
            r.addView(sut, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(r, lp(ust = 8))
        }
        if (!hepsiTamam) c.addView(anaButon("İzinleri düzelt") { altSayfa(Sayfa.IZIN) }, lp(ust = 12))
        return c
    }

    /** Seçilen vaktin ezanını bildirimiyle hemen çalar (ezan okunuyor mu, bildirim görünüyor mu denemek için) */
    private fun ezanDene() {
        val adlar = Array(5) { "${EzanServisi.ADLAR[it]} · ${dosyaAdi(EzanServisi.etkinSes(this, ayar, it))}" }
        AlertDialog.Builder(this, diyalogTema())
            .setTitle("Hangi vaktin ezanı çalsın?")
            .setItems(adlar) { _, t ->
                val (caldi, uyari) = runCatching { EzanServisi.dene(this, t) }.getOrElse { false to "Ezan başlatılamadı." }
                val m = if (caldi) (if (uyari != null) "Ezan çalıyor. Not: $uyari" else "Ezan çalıyor. Bildirimdeki \"Durdur\" ile susturabilirsiniz.")
                        else uyari ?: "Ezan çalınamadı."
                Toast.makeText(this, m, Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun ezanSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Namaz vakitleri", "Ezan ve vakit alarmları", geri = true))
        if (ayar.ezanAcik) k.addView(ezanKontrolKarti(), lp(alt = 12))
        val c = kart(16)
        val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bas.addView(yazi("🔊︎", 20f, VURGU).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(14)) },
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })
        bas.addView(anahtar("Ezan", "Vakit girince okunur", ayar.ezanAcik) { ayar.ezanAcik = it; goster(Sayfa.EZAN) }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(bas)
        c.addView(yazi("Seçili vakitlerde ezan okunur ve hatırlatma gelir. Her vakit için telefonunuzdaki bir ezan kaydını seçin.", 13f, YAZI2).apply {
            setLineSpacing(dpf(2), 1f)
        }, lp(ust = 8, alt = 6))
        val ikon = arrayOf("☾︎", "☀︎", "◔︎", "◓︎", "☽︎")
        for (i in 0 until 5) {
            c.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(6); bottomMargin = dp(6) })
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; alpha = if (ayar.ezanAcik) 1f else 0.5f }
            r.addView(yazi(ikon[i], 22f, VURGU), LinearLayout.LayoutParams(dp(40), -2))
            val ad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setOnClickListener { ezanSesSec(i) } }
            ad.addView(yazi(EzanServisi.ADLAR[i], 17f, YAZI, true))
            ad.addView(yazi("${EzanServisi.MAKAMLAR[i]} Makamı", 16f, VURGU).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL) }, lp(ust = 2))
            val ses = EzanServisi.etkinSes(this, ayar, i)
            ad.addView(yazi("♪ ${dosyaAdi(ses)} · değiştir", 11.5f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
            r.addView(ad, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(yazi("›", 24f, VURGU).apply { setPadding(dp(8), 0, dp(8), 0); setOnClickListener { ezanSesSec(i) } })
            r.addView(Switch(this).apply {
                isChecked = ayar.ezanVakit(i)
                thumbTintList = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(VURGU, Color.parseColor("#BDBDBD")))
                setOnCheckedChangeListener { _, b -> ayar.setEzanVakit(i, b) }
            })
            c.addView(r)
        }
        c.addView(anaButon("▶ Ezanı dene") { ezanDene() }, lp(ust = 12))
        c.addView(yazi("Seçtiğiniz vaktin ezanı, vakit girmiş gibi bildirimiyle hemen çalar.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        k.addView(c)
        val sk = kart(16)
        sk.addView(anahtar("Telefon titreşim veya sessizdeyken ezan okunsun mu?",
            "Açıksa ezan, alarm ses seviyesiyle sessiz modda da okunur.", ayar.ezanSessizde) { ayar.ezanSessizde = it })
        k.addView(sk)
        val bk = kart(16)
        bk.addView(yazi("Ezan sesi nasıl seçilir?", 15.5f, YAZI, true))
        bk.addView(yazi("Bir vakte dokunun: uygulamadaki hazır ezan seslerinden birini dinleyip seçin ya da telefonunuzdaki bir mp3 kaydını ekleyin. " +
            "Sabah için Sabâ, öğle için Râst, ikindi için Hicâz, akşam için Segâh, yatsı için Uşşâk makamı gelenekseldir. " +
            "Ezan okunurken bildirimdeki \"Durdur\" ile susturabilirsiniz.", 13f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 6))
        k.addView(bk)
        k.addView(etiket("Vakit bildirimleri ve hatırlatma"), lp(ust = 10, alt = 8))
        bildirimIcerik(k)
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ ESMAÜ'L HÜSNA

    private var esmaKaydir = 0

    private fun esmaYaziPaylas(e: Esma) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, imzali("${e.arapca}\n${e.ad} (${e.no}. Esma)\n${e.anlam}\n\n— Kabul Kapısı\n${Dualar.INSTAGRAM}"))
        }, "Paylaş"))
    }

    private fun esmaKarti(e: Esma): View {
        val c = kart(16)
        c.addView(yazi("GÜNÜN İSMİ · ${e.no} / 99", 12f, YAZI2, true).apply { letterSpacing = 0.14f; gravity = Gravity.CENTER })
        c.addView(TextView(this).apply {
            text = e.arapca; typeface = trHat; textSize = 46f; setTextColor(VURGU)
            gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL; includeFontPadding = true
        }, lp(ust = 6))
        c.addView(yazi(e.ad, 28f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 2))
        c.addView(yazi(e.anlam, 16.5f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(dpf(2), 1f) }, lp(ust = 8))
        c.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, 1, ust = 14))
        val b = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        b.addView(anaButon("↗ Resim") {
            hikayeGoster("ESMÂÜ'L-HÜSNÂ", e.anlam, e.arapca, e.ad, "${e.no}. Esma")
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(ikinciButon("Yazı") { esmaYaziPaylas(e) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(yuvarlakIkon("↻") { esmaKaydir++; goster(Sayfa.VAKIT) }, LinearLayout.LayoutParams(dp(48), dp(48)))
        c.addView(b, lp(ust = 12))
        c.addView(yazi("99 ismin hepsi ›", 14.5f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(2)); setOnClickListener { altSayfa(Sayfa.ESMA) }
        })
        return c
    }

    private fun esmaSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Esmâü'l-Hüsnâ", "Allah'ın 99 güzel ismi", geri = true))
        val bugun = Esmalar.gunun()
        for (e in Esmalar.liste) {
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = if (e.no == bugun.no) yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(14), dp(2), VURGU)
                else yuvarlak(KART, dpf(14), dp(1), CIZGI)
                setPadding(dp(12), dp(10), dp(14), dp(10))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema())
                        .setTitle("${e.no}. ${e.ad}")
                        .setMessage(android.text.SpannableString("${e.arapca}\n\n${e.anlam}").apply {
                            val tf = trHat
                            setSpan(object : android.text.style.MetricAffectingSpan() {
                                override fun updateDrawState(t: android.text.TextPaint) { t.typeface = tf }
                                override fun updateMeasureState(t: android.text.TextPaint) { t.typeface = tf }
                            }, 0, e.arapca.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        })
                        .setPositiveButton("Resim paylaş") { _, _ -> hikayeGoster("ESMÂÜ'L-HÜSNÂ", e.anlam, e.arapca, e.ad, "${e.no}. Esma") }
                        .setNeutralButton("Yazı paylaş") { _, _ -> esmaYaziPaylas(e) }
                        .setNegativeButton("Kapat", null).show()
                }
            }
            r.addView(yazi(e.no.toString(), 12.5f, VURGU, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), VURGU)
            }, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) })
            val m = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            m.addView(yazi(e.ad + if (e.no == bugun.no) "  • bugün" else "", 16f, YAZI, true))
            m.addView(yazi(e.anlam, 12.5f, YAZI2), lp(ust = 2))
            r.addView(m, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            r.addView(TextView(this).apply { text = e.arapca; typeface = trHat; textSize = 22f; setTextColor(YAZI) })
            k.addView(r, lp(alt = 7))
        }
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ KUR'AN EZBER
    /** Ezberde Arapça yazı: Kur'an okuma bölümünde seçilen Türkiye hattı (Medine seçiliyse normal Türkiye hattı) */
    private val ezYazi: Typeface
        get() = when (ayar.kuranYazi) { 2 -> bilgisayarKalin; 3 -> nesihYazi; else -> bilgisayarYazi } ?: trHat


    private var ezberSure = 112
    private var ezberBaslaAyet = 0      // ezber bu ayetten başlasın (okumada ayet menüsünden açılınca)
    private var ezberOkumadan = false   // ezber okuma ekranından (Diğer ya da ayet menüsü) açıldı: geri dönünce okumaya döner
    private var ezberAyet = 0
    private var ezberMod = 2
    private var ezberAyetler: List<EzberAyet> = emptyList()
    private var ezSayfa: Map<Int, Int> = emptyMap()   // ezberdeki sûrenin ayetleri → mushaf sayfası
    private var tanima: android.speech.SpeechRecognizer? = null
    private var dinliyor = false
    private var birikmis = ""
    private var ezberMetinTv: TextView? = null
    private var ezberCanliTv: TextView? = null
    private var ezberSonucKap: LinearLayout? = null
    private var mikDugme: TextView? = null
    private var mikYazi: TextView? = null
    private var gozAt = false
    private var ezberTekrar: Int
        get() = ayar.ezberTekrar
        set(v) { ayar.ezberTekrar = v }
    private var tekrarKalan = 0

    /** Kur'an'a özel okuma kontrolü ve tecvid: ayrı indirilen model (uygulamaya gömülü değil) */
    private fun kuranModelKarti(): View {
        val c = kart(14)
        c.addView(yazi("🎙 Kur'an'a özel kontrol ve tecvid", 16f, YAZI, true))
        val mb = { b: Long -> "%.1f MB".format(java.util.Locale("tr"), b / 1048576.0) }
        val aciklama = yazi("", 12.5f, YAZI2)
        c.addView(aciklama, lp(ust = 4))
        val cubuk = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; visibility = View.GONE
            progressTintList = android.content.res.ColorStateList.valueOf(VURGU)
        }
        c.addView(cubuk, lp(-1, dp(8), ust = 10))
        val dugmeler = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(dugmeler, lp(ust = 10))
        fun yenile() {
            dugmeler.removeAllViews()
            when {
                KuranModel.iniyor -> {
                    aciklama.text = "İndiriliyor… Uygulamayı kapatmayın."
                    cubuk.visibility = View.VISIBLE
                    dugmeler.addView(ikinciButon("Durdur") { KuranModel.iptalEt() })
                }
                KuranModel.hazir(this) -> {
                    cubuk.visibility = View.GONE
                    aciklama.text = "İndirildi (${mb(KuranModel.kaplananAlan(this))}). Ezberde okuduğunuz ayet bu Kur'an'a özel modelle de kontrol edilir; tecvid notları gösterilir. İnternet gerekmez."
                    dugmeler.addView(anahtar("Ezberde kullan", "Kapalıyken Google ses tanıma kullanılır", KuranModel.kullan(this)) { KuranModel.setKullan(this, it) })
                    dugmeler.addView(ikinciButon("Modeli sil") {
                        AlertDialog.Builder(this, diyalogTema()).setMessage("Kur'an'a özel kontrol modeli silinsin mi? İstediğiniz zaman yeniden indirebilirsiniz.")
                            .setPositiveButton("Sil") { _, _ -> modelKapat(); KuranModel.sil(this); goster(Sayfa.EZBER) }
                            .setNegativeButton("Vazgeç", null).show()
                    })
                }
                else -> {
                    cubuk.visibility = View.GONE
                    aciklama.text = "İsteğe bağlı: Kur'an okuyuşuna göre eğitilmiş küçük bir model indirilir. Ezberde kelimeleri daha doğru anlar, med uzunluğu, gunne ve kalkale gibi tecvid hatalarını gösterir. Uygulamaya eklenmez: ${mb(KuranModel.toplamBoyut)} indirilir, telefonda ${mb(KuranModel.ACIK_BOYUT)} yer kaplar. İndirmek için Wi-Fi önerilir."
                    dugmeler.addView(anaButon("İndir (${mb(KuranModel.toplamBoyut)})") {
                        val uc = applicationContext
                        Thread {
                            var son = 0L
                            val hata = KuranModel.indir(uc) { inen, toplam ->
                                val simdi = System.currentTimeMillis()
                                if (simdi - son > 200 || inen == toplam) {
                                    son = simdi
                                    runOnUiThread { cubuk.progress = (inen * 1000 / toplam).toInt(); aciklama.text = "İndiriliyor… ${mb(inen)} / ${mb(toplam)}" }
                                }
                            }
                            runOnUiThread {
                                if (hata != null) toast(hata) else { ezModelBozuk = false; toast("Kur'an'a özel kontrol hazır") }
                                if (sayfa == Sayfa.EZBER) goster(Sayfa.EZBER)
                            }
                        }.start()
                        handler.postDelayed({ yenile() }, 100)
                    })
                }
            }
        }
        yenile()
        return c
    }

    private fun ezberSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Kur'an Ezber", "Oku, hatalarını anında gör", geri = true))
        val bugun = LocalDate.now()
        val hedef = Ezber.hedef(this)
        val bugunSayi = Ezber.gunlukSayi(this, bugun)

        val sv = kaydirma(k)

        // Bugün: halka, seri, hafta, devam düğmesi
        val sk = kart(16)
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        r.addView(AlevHalka(this, bugunSayi.toFloat() / hedef, VURGU, CIZGI), LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(14) })
        val sagK = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sagK.addView(yazi(if (bugunSayi >= hedef) "✓ Bugünkü hedef tamam" else "Bugün $bugunSayi / $hedef ayet", 19f, if (bugunSayi >= hedef) VURGU else YAZI, true))
        sagK.addView(yazi("Seri ${Ezber.seri(this)} gün · En uzun ${Ezber.enUzunSeri(this)} gün", 13f, YAZI2), lp(ust = 3))
        r.addView(sagK, LinearLayout.LayoutParams(0, -2, 1f))
        sk.addView(r)
        val hafta = LinearLayout(this)
        for (g in -6..0) {
            val t = bugun.plusDays(g.toLong())
            val tamam = Ezber.hedefTamam(this, t)
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            col.addView(yazi(Takvim.GUNLER_KISA[t.dayOfWeek.value - 1], 11f, if (g == 0) YAZI else YAZI2, g == 0).apply { gravity = Gravity.CENTER; maxLines = 1 })
            col.addView(yazi(if (tamam) "✓" else "", 12f, VURGU_YAZI, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (tamam) setColor(VURGU) else { setColor(Color.TRANSPARENT); setStroke(dp(2), if (g == 0) VURGU else CIZGI) }
                }
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { topMargin = dp(4) })
            hafta.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        }
        sk.addView(hafta, lp(ust = 12))
        val prog = Ezber.program(this)
        val siradaki = prog.firstOrNull { Ezber.ezberlenenSayi(this, it, Kuran.sureler[it - 1].ayetSayisi) < Kuran.sureler[it - 1].ayetSayisi }
        val due = Ezber.bugunTekrar(this).toList()
        when {
            due.isNotEmpty() -> {
                val (no, ayetler) = due.first()
                sk.addView(anaButon("🔁  Bugünkü tekrarı yap (${due.sumOf { it.second.size }} ayet)") {
                    ezAralikKur(no, ayetler.first()..ayetler.last())
                    ezberSure = no; ezberAyet = 0; ezberMod = 2; ezGizli = true; ezSureDurumu = -1; goster(Sayfa.EZBER_CALIS)
                }, lp(ust = 14))
            }
            siradaki != null -> sk.addView(anaButon("▶  Ezbere devam et: ${Kuran.sureler[siradaki - 1].ad}") {
                ezberSure = siradaki; ezberAyet = 0; goster(Sayfa.EZBER_CALIS)
            }, lp(ust = 14))
            else -> sk.addView(anaButon("＋  Ezberlemek için sure seç") { ezberSureEkle() }, lp(ust = 14))
        }
        k.addView(sk)
        k.addView(mesurAyetSeridi(true))
        k.addView(namazDuaSeridi())

        // Bugün tekrarı gelen diğer sureler
        if (due.size > 1) {
            val tk = kart(14)
            tk.addView(yazi("🔁 Bugün tekrar et", 16f, YAZI, true))
            due.forEach { (no, ayetler) ->
                tk.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(4))
                    addView(yazi("${Kuran.sureler[no - 1].ad} · ${ayetler.size} ayet" + if (Mushaf.kisaSure(this@MainActivity, no)) " · tüm sûre" else " (${ayetler.first()}–${ayetler.last()})", 14.5f, YAZI), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi("Tekrarla ›", 14f, VURGU, true))
                    setOnClickListener {
                        ezAralikKur(no, ayetler.first()..ayetler.last())
                        ezberSure = no; ezberAyet = 0; ezberMod = 2; ezGizli = true; ezSureDurumu = -1; goster(Sayfa.EZBER_CALIS)
                    }
                })
            }
            k.addView(tk)
        }

        // Kur'an'a özel kontrol indirilmemişse kısa bir öneri
        if (!KuranModel.hazir(this) && !ezAyarAcik) k.addView(menuSatiri("🎙", "Daha doğru kontrol ve tecvid", "Kur'an'a özel dinlemeyi indir (ayarlarda)") {
            ezAyarAcik = true; ezAyaraKaydir = true; goster(Sayfa.EZBER)
        })

        // Ezber programım
        val pb = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        pb.addView(yazi("Ezber programım", 18f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        pb.addView(yazi("＋ Sure ekle", 14f, VURGU, true).apply {
            background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), VURGU); setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { ezberSureEkle() }
        })
        k.addView(pb, lp(ust = 6, alt = 10))
        if (prog.isEmpty()) k.addView(yazi("Henüz sure eklemediniz. \"＋ Sure ekle\" ile başlayın.", 13.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 12))
        for (no in prog) {
            val su = Kuran.sureler[no - 1]
            val ez = Ezber.ezberlenenSayi(this, no, su.ayetSayisi)
            val c = kart(12).apply {
                setOnClickListener { ezberSure = no; ezberAyet = 0; goster(Sayfa.EZBER_CALIS) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("${su.ad} programdan çıkarılsın mı?")
                        .setPositiveButton("Çıkar") { _, _ -> Ezber.programdanCikar(this@MainActivity, no); goster(Sayfa.EZBER) }
                        .setNegativeButton("Vazgeç", null).show(); true
                }
            }
            val ur = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ur.addView(yazi(no.toString(), 13f, VURGU, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), VURGU)
            }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) })
            val uk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            uk.addView(yazi("${su.ad} Sûresi", 16f, YAZI, true))
            uk.addView(yazi("$ez / ${su.ayetSayisi} ayet ezberlendi", 12.5f, YAZI2), lp(ust = 2))
            ur.addView(uk, LinearLayout.LayoutParams(0, -2, 1f))
            ur.addView(yazi(if (ez == su.ayetSayisi) "✓" else "›", 20f, if (ez == su.ayetSayisi) VURGU else YAZI2, true))
            c.addView(ur)
            val bar = FrameLayout(this).apply { background = yuvarlak(CIZGI, dpf(3)) }
            val dolu = View(this).apply { background = yuvarlak(VURGU, dpf(3)) }
            bar.addView(dolu, FrameLayout.LayoutParams(0, -1))
            c.addView(bar, lp(-1, dp(6), ust = 10))
            bar.post { dolu.layoutParams.width = bar.width * ez / su.ayetSayisi; dolu.requestLayout() }
            k.addView(c)
        }
        if (prog.isNotEmpty()) k.addView(yazi("Sureyi programdan çıkarmak için basılı tutun.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2, alt = 12))

        // Hatalarım: en çok takılınan kelimeler ve karıştırılan benzer ayetler tek kartta
        val tak = Ezber.enCokTakilinan(this)
        val kar = Ezber.karismalar(this)
        if (tak.isNotEmpty() || kar.isNotEmpty()) {
            val hc = kart(14)
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi("Hatalarım", 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi("Temizle", 12.5f, YAZI2).apply {
                setPadding(dp(8), dp(4), 0, dp(4))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("Hata geçmişi temizlensin mi?")
                        .setPositiveButton("Temizle") { _, _ -> Ezber.hataGecmisiSil(this@MainActivity); Ezber.karismaSil(this@MainActivity); goster(Sayfa.EZBER) }
                        .setNegativeButton("Vazgeç", null).show()
                }
            })
            hc.addView(ust)
            for (t in tak) hc.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(2))
                addView(yazi("${Kuran.sureler[t.sure - 1].ad} ${t.ayet}. ayet · ${t.sayi} kez", 13.5f, YAZI2), LinearLayout.LayoutParams(0, -2, 1f))
                EzberKayit.bul(this@MainActivity, t.sure, t.ayet, t.kelime)?.let { p -> addView(calDugmesi { p }) }
                addView(TextView(this@MainActivity).apply { text = t.kelime; typeface = ezYazi; textSize = 22f; setTextColor(Color.parseColor("#E5484D")) })
                setOnClickListener {
                    ezAralikKur(t.sure, t.ayet..t.ayet)
                    if (Mushaf.kisaSure(this@MainActivity, t.sure)) ezberBaslaAyet = t.ayet
                    ezberSure = t.sure; ezberAyet = 0; ezberMod = 2; ezSureDurumu = -1; goster(Sayfa.EZBER_CALIS)
                }
            })
            if (kar.isNotEmpty()) {
                hc.addView(yazi("Karıştırdığınız benzer ayetler", 13.5f, YAZI, true), lp(ust = 10))
                for (x in kar) hc.addView(yazi("${Kuran.sureler[x.sure - 1].ad} ${x.ayet}  ↔  ${Kuran.sureler[x.sure2 - 1].ad} ${x.ayet2}  ·  ${x.sayi} kez", 13.5f, YAZI2).apply {
                    setPadding(0, dp(6), 0, dp(2)); setOnClickListener { benzerGoster(x.sure, x.ayet, x.sure2, x.ayet2) }
                })
            }
            hc.addView(yazi("Dokunarak o ayeti tekrar çalışırsınız. ▶ ile kendi sesinizden dinlersiniz.", 11.5f, YAZI2), lp(ust = 6))
            k.addView(hc)
        }

        // Açılır bölümler: İlerlemem, Ayarlar, Mahreç rehberi
        fun acilir(ikon: String, ad: String, acik: Boolean, degis: () -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
            if (!tema.koyu) elevation = dpf(2)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(yazi(ikon, 18f, VURGU, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(30), -2).apply { marginEnd = dp(10) })
            addView(yazi(ad, 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi(if (acik) "⌃" else "⌄", 20f, YAZI2, true))
            setOnClickListener { degis(); goster(Sayfa.EZBER) }
            layoutParams = lp(alt = 10)
        }

        k.addView(acilir("📊", "İlerlemem", ezIlerlemeAcik) { ezIlerlemeAcik = !ezIlerlemeAcik })
        if (ezIlerlemeAcik) {
            val ic = kart(14)
            ic.addView(yazi("Son 7 gün", 14.5f, YAZI, true))
            val oranlar = (6 downTo 0).map { Ezber.gunlukSayi(this, bugun.minusDays(it.toLong())).toFloat() / hedef }
            val etiketler = (6 downTo 0).map { val t = bugun.minusDays(it.toLong()); "${t.dayOfMonth}/${t.monthValue}" }
            ic.addView(IlerlemeGrafik(this, oranlar, etiketler, VURGU, YAZI2), lp(-1, dp(130), ust = 6))
            val ot = Ezber.oturumlar(this).take(5)
            if (ot.isNotEmpty()) {
                ic.addView(yazi("Son oturumlar", 14.5f, YAZI, true), lp(ust = 12, alt = 2))
                for (o in ot) ic.addView(LinearLayout(this).apply {
                    setPadding(0, dp(5), 0, dp(3))
                    addView(yazi("${Kuran.sureler[o.sure - 1].ad} · ${o.tarih.substring(8)}.${o.tarih.substring(5, 7)}", 13.5f, YAZI), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi("%d:%02d  ·  %%%d".format(o.sn / 60, o.sn % 60, o.dogruluk), 13.5f, if (o.dogruluk >= 90) VURGU else YAZI2, true))
                })
            }
            k.addView(ic)
        }

        val ayarBaslik = acilir("⚙", "Ezber ayarları", ezAyarAcik) { ezAyarAcik = !ezAyarAcik }
        k.addView(ayarBaslik)
        if (ezAyarAcik) {
            val hk = kart(14)
            hk.addView(yazi("Günlük hedef", 14.5f, YAZI, true), lp(alt = 8))
            val hs = listOf(3, 5, 10, 20)
            hk.addView(secimSeridi(hs.map { "$it ayet" }, hs.indexOf(hedef)) { Ezber.setHedef(this, hs[it]); goster(Sayfa.EZBER) })
            hk.addView(yazi("Kaç kez hatasız okununca ezberlendi sayılsın", 14.5f, YAZI, true), lp(ust = 14, alt = 8))
            val th = listOf(1, 3, 5, 7)
            hk.addView(secimSeridi(th.map { "$it kez" }, th.indexOf(Ezber.tekrarHedefi(this)).coerceAtLeast(1)) { Ezber.setTekrarHedefi(this, th[it]); goster(Sayfa.EZBER) })
            hk.addView(anahtar("Hatada titreşim", "Yanlış, atlanan ya da fazladan okunan kelimede", Ezber.hataTitresim(this)) { Ezber.setHataTitresim(this, it) }, lp(ust = 10))
            hk.addView(anahtar("Hatada sesli uyarı", "Kısa bir uyarı sesi", Ezber.hataSesi(this)) { Ezber.setHataSesi(this, it) }, lp(ust = 4))
            hk.addView(anahtar("Ekran açık kalsın", "Ezber çalışırken ekran kararmaz", ayar.ezberEkranAcik) { ayar.ezberEkranAcik = it; if (sayfa == Sayfa.EZBER_CALIS) window.decorView.keepScreenOn = it }, lp(ust = 4))
            hk.addView(anahtar("Okumamı telefonda sakla", "Hatalı yeri kendi sesinizden dinlemek için. Kayıtlar yalnız bu telefonda kalır.",
                EzberKayit.acik(this)) { EzberKayit.setAcik(this, it) }, lp(ust = 4))
            val kb = EzberKayit.boyut(this)
            if (kb > 0) hk.addView(yazi("Kayıtları sil (%.1f MB)".format(kb / 1048576f), 13.5f, VURGU, true).apply {
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("Ses kayıtları silinsin mi?")
                        .setMessage("Ezberde sakladığınız tüm okuma kayıtları bu telefondan silinir. Hata listeleri ve ilerlemeniz kalır.")
                        .setPositiveButton("Sil") { _, _ -> EzberKayit.durdur(); EzberKayit.hepsiniSil(this@MainActivity); ezKayitDir = null; ezSes.fill(null); ezFazlaSes.fill(null); toast("Kayıtlar silindi"); goster(Sayfa.EZBER) }
                        .setNegativeButton("Vazgeç", null).show()
                }
            })
            k.addView(hk)
            k.addView(kuranModelKarti())
        }
        k.addView(menuSatiri("ع", "Mahreç ve Tecvid Rehberi", "Harflerin çıkış yerleri ve tecvid renkleri") { mahrecSekme = 0; altSayfa(Sayfa.MAHREC) })
        if (ezAyaraKaydir) { ezAyaraKaydir = false; sv.post { sv.smoothScrollTo(0, ayarBaslik.top) } }
        return sv
    }

    // ---- Namaz duaları ezberi (Sübhâneke, Ettehiyyâtü, Salli-Bârik, Kunut). Rabbenâ duaları ayet olduğundan Kur'an ezberiyle açılır.
    private var duaId = "subhaneke"
    private var duaParca = 0
    private var duaGizli = false
    private var duaOkunusAcik = false
    private var duaDurum = IntArray(0)          // 0 bekliyor, 1 doğru, 2 yanlış, 3 atlandı
    private var duaTanima: android.speech.SpeechRecognizer? = null
    private var duaDinliyor = false
    private var duaKismi: Karsilastirma? = null
    private var duaMetinTv: TextView? = null
    private var duaCanliTv: TextView? = null
    private var duaSonucTv: TextView? = null
    private var duaMik: TextView? = null
    private var duaHataDenemesi = 0
    private var duaSonDuyulan: String? = null   // son canlı sonuç (son sonuç boş gelirse kullanılır)

    /** "Namaz duaları" kısayol şeridi (Ezber sayfası ve Sure ekle penceresi) */
    private fun namazDuaSeridi(sonra: (() -> Unit)? = null): View {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kap.addView(yazi("🤲 Namaz dualarını ezberle", 15.5f, YAZI, true), lp(alt = 8))
        val sira = LinearLayout(this)
        DuaEzber.LISTE.forEach { d ->
            val ez = DuaEzber.ezberlenenSayi(this, d); val top = DuaEzber.toplam(d)
            sira.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = yuvarlak(KART, dpf(14), dp(1), CIZGI)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                addView(yazi(d.ad, 14f, YAZI, true).apply { maxLines = 1 })
                addView(yazi(if (ez >= top) "✓ Ezberlendi" else if (ez > 0) "${d.alt} · $ez/$top" else d.alt, 11.5f, VURGU).apply { maxLines = 1 }, lp(ust = 2))
                setOnClickListener {
                    sonra?.invoke()
                    val a = d.ayet
                    if (a != null) mesurAyetAc(a, true)
                    else { duaId = d.id; duaParca = d.parcalar.indices.firstOrNull { !DuaEzber.ezberlendi(this@MainActivity, d.id, it) } ?: 0; duaDurum = IntArray(0); altSayfa(Sayfa.DUA_EZBER) }
                }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        kap.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sira) })
        return kap.apply { layoutParams = lp(alt = 14) }
    }

    private fun duaEzberSayfasi(): View {
        val d = DuaEzber.bul(duaId) ?: DuaEzber.LISTE.first()
        duaParca = duaParca.coerceIn(0, d.parcalar.size - 1)
        val p = d.parcalar[duaParca]
        val kel = Ezber.kelimeler(p.arapca)
        if (duaDurum.size != kel.size) duaDurum = IntArray(kel.size)
        val k = kolon()
        k.addView(baslik(d.ad, "Namaz duası · ${DuaEzber.ezberlenenSayi(this, d)} / ${d.parcalar.size} bölüm ezberlendi", geri = true))
        k.addView(secimSeridi(listOf("Bakarak Oku", "Ezberden Oku"), if (duaGizli) 1 else 0) {
            duaDinleDur(); duaGizli = it == 1; duaDurum = IntArray(0); goster(Sayfa.DUA_EZBER)
        }, lp(alt = 12))

        val c = kart(16)
        // Bölüm gezintisi
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun git(i: Int) { duaDinleDur(); duaParca = i; duaDurum = IntArray(0); goster(Sayfa.DUA_EZBER) }
        nav.addView(yuvarlakIkon("‹") { if (duaParca > 0) git(duaParca - 1) }, LinearLayout.LayoutParams(dp(38), dp(38)))
        nav.addView(yazi("Bölüm ${duaParca + 1} / ${d.parcalar.size}" + if (DuaEzber.ezberlendi(this, d.id, duaParca)) "  ✓" else "", 14f, YAZI, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yuvarlakIkon("›") { if (duaParca < d.parcalar.size - 1) git(duaParca + 1) }, LinearLayout.LayoutParams(dp(38), dp(38)))
        c.addView(nav, lp(alt = 10))

        val tv = TextView(this).apply {
            typeface = ezYazi; textSize = 30f; gravity = Gravity.CENTER; setTextColor(YAZI)
            textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(0f, 1.35f)
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        duaMetinTv = tv
        c.addView(tv)
        duaBoya()

        val okTv = yazi(p.okunus, 15f, YAZI2).apply { gravity = Gravity.CENTER }
        val okGoster = !duaGizli || duaOkunusAcik
        if (okGoster) c.addView(okTv, lp(ust = 10))
        c.addView(yazi(p.anlam, 13f, YAZI2).apply { gravity = Gravity.CENTER; setTypeface(typeface, Typeface.ITALIC) }, lp(ust = 8))
        if (duaGizli) c.addView(yazi(if (duaOkunusAcik) "Okunuşu gizle" else "İpucu: okunuşu göster", 13f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
            setOnClickListener { duaOkunusAcik = !duaOkunusAcik; goster(Sayfa.DUA_EZBER) }
        })
        k.addView(c)

        // Canlı duyulan ve sonuç
        duaCanliTv = yazi("", 16f, YAZI2).apply { gravity = Gravity.CENTER; typeface = trHat; textDirection = View.TEXT_DIRECTION_RTL }
        k.addView(duaCanliTv, lp(alt = 4))
        duaSonucTv = yazi("", 14.5f, VURGU, true).apply { gravity = Gravity.CENTER }
        k.addView(duaSonucTv, lp(alt = 10))

        // Düğmeler: Dinle · Mikrofon · Baştan
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER }
        r.addView(yazi("🔊", 22f, YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(28), dp(1), CIZGI); contentDescription = "Dinle"
            setOnClickListener { duaDinleDur(); seslendirArapca(p.arapca, null) }
        }, LinearLayout.LayoutParams(dp(56), dp(56)))
        val mik = yazi("🎙︎", 28f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(VURGU) }
            contentDescription = "Oku"
            setOnClickListener { if (duaDinliyor) duaDinleDur() else duaDinleBaslat() }
        }
        duaMik = mik
        r.addView(mik, LinearLayout.LayoutParams(dp(76), dp(76)).apply { marginStart = dp(22); marginEnd = dp(22) })
        r.addView(yazi("↺", 22f, YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(28), dp(1), CIZGI); contentDescription = "Baştan"
            setOnClickListener { duaDinleDur(); duaDurum = IntArray(kel.size); duaBoya(); duaSonucTv?.text = ""; duaCanliTv?.text = "" }
        }, LinearLayout.LayoutParams(dp(56), dp(56)))
        k.addView(r, lp(alt = 10))
        k.addView(yazi(if (duaGizli) "Mikrofona basıp bölümü ezberden okuyun. Doğru kelimeler yeşil açılır."
            else "Mikrofona basıp bölümü bakarak okuyun. Doğru kelimeler yeşil, hatalı kelimeler kırmızı olur.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 6))
        k.addView(yazi("${Ezber.tekrarHedefi(this)} kez hatasız okunan bölüm ezberlendi sayılır. Dualar ayet olmadığından kontrolü telefonun Arapça ses tanıması yapar; tecvid kontrolü yoktur.",
            11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        return kaydirma(k)
    }

    /** Kelimeleri duruma göre boyar; ezberden okumada okunmamış kelimeler gizli durur */
    private fun duaBoya() {
        val tv = duaMetinTv ?: return
        val d = DuaEzber.bul(duaId) ?: return
        val kel = Ezber.kelimeler(d.parcalar.getOrNull(duaParca)?.arapca ?: return)
        val sb = android.text.SpannableStringBuilder()
        val yesil = if (tema.koyu) Color.parseColor("#7BD88F") else Color.parseColor("#1E8E3E")
        val kirmizi = Color.parseColor("#E5484D"); val turuncu = Color.parseColor("#E8912D")
        kel.forEachIndexed { i, w ->
            if (i > 0) sb.append(" ")
            val bas = sb.length; sb.append(w); val son = sb.length
            val du = duaDurum.getOrElse(i) { 0 }
            when {
                du == 1 -> sb.setSpan(android.text.style.ForegroundColorSpan(yesil), bas, son, 0)
                du == 2 -> sb.setSpan(android.text.style.ForegroundColorSpan(kirmizi), bas, son, 0)
                du == 3 -> sb.setSpan(android.text.style.ForegroundColorSpan(turuncu), bas, son, 0)
                duaGizli -> {
                    sb.setSpan(android.text.style.ForegroundColorSpan(Color.TRANSPARENT), bas, son, 0)
                    sb.setSpan(android.text.style.BackgroundColorSpan(CIZGI), bas, son, 0)
                }
            }
        }
        tv.text = sb
    }

    private var duaSegBas = 0                                    // bu dinlemenin başladığı bölüm
    private var duaDegerlendi = HashSet<Int>()                   // bu oturumda değerlendirilen bölümler
    private var duaOturumSonuc = ArrayList<Pair<Int, Boolean>>() // (bölüm, hatasız mı)
    private var duaDilimOkunan = HashMap<Int, List<String?>>()   // bölümün son okunuşunda kelime kelime duyulan
    private var duaBasMs = 0L
    private var duaDilim = HashMap<Int, IntArray>()              // bölümün son okunuşundaki kelime durumları

    private fun duaDinleBaslat() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 15); return
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this) && googleTanimaServisi() == null) {
            toast("Telefonunuzda ses tanıma hizmeti yok (Google uygulaması gerekli)"); return
        }
        val d = DuaEzber.bul(duaId) ?: return
        if (d.parcalar.getOrNull(duaParca) == null) return
        medyaDurdur(); tts?.stop(); hazirOynatici?.let { runCatching { it.stop() } }
        duaDegerlendi = HashSet(); duaOturumSonuc = ArrayList(); duaDilim = HashMap(); duaDilimOkunan = HashMap(); duaBasMs = System.currentTimeMillis()
        duaDinliyor = true; duaHataDenemesi = 0
        duaMik?.text = "■"
        duaSegmentAc()
    }

    /** Geçerli bölümden duanın sonuna kadar dinler: bölüm bitip sonraki okununca ekran kendiliğinden sonraki bölüme geçer */
    private fun duaSegmentAc() {
        val d = DuaEzber.bul(duaId) ?: return
        duaSegBas = duaParca
        duaKismi = null; duaSonDuyulan = null
        duaDurum = IntArray(Ezber.kelimeler(d.parcalar[duaParca].arapca).size); duaBoya()
        duaSonucTv?.text = ""; duaSonucTv?.setOnClickListener(null)
        duaCanliTv?.text = "Dinliyorum…"
        duaTanimaAc(d.parcalar.drop(duaSegBas).joinToString(" ") { it.arapca })
    }

    /** Dinlenen metnin bölüm sınırları (duaSegBas'tan itibaren kelime sırası) */
    private fun duaSinirlar(d: DuaEzber.Dua): IntArray {
        val l = d.parcalar.drop(duaSegBas).map { Ezber.kelimeler(it.arapca).size }
        val s = IntArray(l.size + 1); for (i in l.indices) s[i + 1] = s[i] + l[i]; return s
    }

    private fun duaDegerlendir(d: DuaEzber.Dua, parca: Int, dilim: IntArray, okunan: List<String?>) {
        if (!duaDegerlendi.add(parca)) return
        duaDilim[parca] = dilim; duaDilimOkunan[parca] = okunan
        val ok = dilim.isNotEmpty() && dilim.all { it == 1 }
        if (ok) DuaEzber.dogruOkundu(this, d.id, parca) else DuaEzber.hataliOkundu(this, d.id, parca)
        duaOturumSonuc.add(parca to ok)
        if (ok) titret(40)
    }

    /** Karşılaştırmayı işler; okuma sonraki bölüme geçtiyse ekranı o bölüme çevirir */
    private fun duaIsle(k: Karsilastirma, bitti: Boolean) {
        val d = DuaEzber.bul(duaId) ?: return
        val g = k.durumlar
        val son = if (bitti) g.indexOfLast { it == 1 || it == 2 } else k.son - 1
        if (son < 0) return
        val s = duaSinirlar(d)
        var pi = 0; while (pi < s.size - 2 && son >= s[pi + 1]) pi++
        // Önceki bölümler okuma kesinleşince (son sonuçta) değerlendirilir; canlı sonuç sonradan düzelebilir
        if (bitti) for (r in 0 until pi) duaDegerlendir(d, duaSegBas + r, g.copyOfRange(s[r], s[r + 1]), (s[r] until s[r + 1]).map { k.eslesen.getOrNull(it) })
        val yeni = duaSegBas + pi
        if (yeni != duaParca) { duaParca = yeni; goster(Sayfa.DUA_EZBER); duaMik?.text = "■" }
        duaDurum = g.copyOfRange(s[pi], s[pi + 1]).let { if (!bitti) it.also { a -> for (i in a.indices) if (s[pi] + i >= k.son) a[i] = 0 } else it }
        duaBoya()
    }

    private fun duaTanimaAc(beklenen: String) {
        if (!duaDinliyor) return
        duaTanima?.let { runCatching { it.destroy() } }
        val t = runCatching { tanimaOlustur() }.getOrElse { toast("Ses tanıma başlatılamadı"); duaDinleDur(); return }
        duaTanima = t
        t.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(b: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(r: Float) { duaMik?.let { val o = 1.04f + (r.coerceIn(0f, 10f) / 70f); it.scaleX = o; it.scaleY = o } }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(e: Int, b: Bundle?) {}
            override fun onPartialResults(b: Bundle?) {
                if (duaTanima !== t || !duaDinliyor) return
                val m = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                if (m.isBlank()) return
                duaSonDuyulan = m
                val y = Ezber.karsilastir(beklenen, m, false)
                if (duaKismi.let { it == null || y.son >= it.son }) duaKismi = y
                val kr = duaKismi ?: return
                duaIsle(kr, false)
                duaCanliTv?.text = m
            }
            override fun onResults(b: Bundle?) {
                if (duaTanima !== t) return
                // Bazı telefonlarda son sonuç boş gelir; canlı duyulan metin de aday sayılır
                val adaylar = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() } +
                    listOfNotNull(duaSonDuyulan)
                fun puan(k: Karsilastirma) = k.durumlar.count { it == 1 }
                val en = adaylar.map { Ezber.karsilastir(beklenen, it, true) }.maxByOrNull { puan(it) }
                duaBitir(en)
            }
            override fun onError(e: Int) {
                if (duaTanima !== t || !duaDinliyor) return
                val gecici = e == android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == android.speech.SpeechRecognizer.ERROR_CLIENT
                when {
                    gecici && duaHataDenemesi < 2 -> { duaHataDenemesi++; handler.postDelayed({ if (duaDinliyor && duaTanima === t) duaTanimaAc(beklenen) }, 400) }
                    duaSonDuyulan != null -> duaBitir(Ezber.karsilastir(beklenen, duaSonDuyulan!!, true))
                    e == android.speech.SpeechRecognizer.ERROR_NO_MATCH || e == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> duaBitir(null)
                    else -> {
                        duaDinleDur()
                        toast(when (e) {
                            android.speech.SpeechRecognizer.ERROR_NETWORK, android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            android.speech.SpeechRecognizer.ERROR_SERVER -> "İnternet bağlantısı gerekli"
                            android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli"
                            android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                                "Ses tanıma hizmeti Arapçayı desteklemiyor. Google uygulamasını güncelleyin."
                            else -> "Ses tanıma hatası ($e). Mikrofona tekrar basın."
                        })
                    }
                }
            }
        })
        val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500)
            putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500)
            putStringArrayListExtra("android.speech.extra.BIASING_STRINGS", Ezber.ipuclari(Ezber.kelimeler(beklenen)))
        }
        runCatching { t.startListening(i) }.onFailure { toast("Ses tanıma başlatılamadı"); duaDinleDur() }
    }

    /** Dinleme bitti: okunan bölümleri değerlendirir. Bölüm hatasız bittiyse ve sırada bölüm varsa dinlemeye devam eder. */
    private fun duaBitir(k: Karsilastirma?) {
        val d = DuaEzber.bul(duaId) ?: return
        val okundu = k != null && k.durumlar.any { it == 1 || it == 2 }
        if (okundu) {
            duaIsle(k!!, true)
            val s = duaSinirlar(d); val pi = duaParca - duaSegBas
            duaDegerlendir(d, duaParca, k.durumlar.copyOfRange(s[pi], s[pi + 1]), (s[pi] until s[pi + 1]).map { k.eslesen.getOrNull(it) })
            val ok = duaOturumSonuc.isNotEmpty() && duaOturumSonuc.all { it.second }
            // Bölüm hatasız bitti, sırada bölüm var: sonraki bölüme geç ve dinlemeyi sürdür
            if (ok && duaDinliyor && duaParca < d.parcalar.size - 1) {
                duaParca++; goster(Sayfa.DUA_EZBER); duaMik?.text = "■"
                duaHataDenemesi = 0; duaSegmentAc(); return
            }
        }
        duaDinleDur()
        val sonuc = duaOturumSonuc
        if (sonuc.isEmpty()) { duaSonucTv?.setTextColor(VURGU); duaSonucTv?.text = "Ses duyulmadı. Mikrofona basıp tekrar okuyun."; duaBoya(); return }
        val hatali = sonuc.filter { !it.second }.map { it.first }
        if (hatali.isNotEmpty()) {
            // Hatalı bölüm ekranda kalsın
            val ilk = hatali.first()
            if (ilk != duaParca) { duaParca = ilk; goster(Sayfa.DUA_EZBER) }
            duaDilim[ilk]?.let { duaDurum = it.copyOf(); duaBoya() }
            val hata = duaDurum.count { it != 1 }
            duaSonucTv?.setTextColor(HATA)
            duaSonucTv?.text = (if (sonuc.size > 1) "${sonuc.size - hatali.size} bölüm hatasız. " else "") +
                "Bölüm ${ilk + 1}: $hata kelimede hata var.\nKırmızı: yanlış · Turuncu: atlanan. Tekrar deneyin."
            duaSonucAc(d); return
        }
        val tamam = DuaEzber.ezberlenenSayi(this, d) == d.parcalar.size
        val sonP = sonuc.last().first
        val n = DuaEzber.dogruSayisi(this, d.id, sonP); val h = Ezber.tekrarHedefi(this)
        // Son okunan bölüm ekranda değilse (sıradakine geçilip okunmadıysa) sıradaki bölüm hazır bekler
        val sira = if (sonP != duaParca) " Sıradaki bölüm hazır." else ""
        duaSonucTv?.setTextColor(VURGU)
        duaSonucTv?.text = when {
            tamam -> "🎉 Maşallah! ${d.ad} duasının tamamı ezberlendi."
            sonuc.size > 1 -> "✓ ${sonuc.size} bölüm hatasız okundu." + sira
            DuaEzber.ezberlendi(this, d.id, sonP) -> "✓ Bölüm ${sonP + 1} ezberlendi." + sira
            else -> "✓ Bölüm ${sonP + 1} hatasız okundu ($n / $h)." + sira
        }
        duaSonucAc(d)
    }

    private fun duaDinleDur() {
        duaDinliyor = false
        duaTanima?.let { runCatching { it.cancel(); it.destroy() } }
        duaTanima = null
        duaKismi = null
        duaMik?.let { it.text = "🎙︎"; it.animate().scaleX(1f).scaleY(1f).setDuration(200).start() }
        if (duaCanliTv?.text?.toString() == "Dinliyorum…") duaCanliTv?.text = ""
    }

    private var ezAyarAcik = false
    private var ezAyaraKaydir = false
    private var ezIlerlemeAcik = false

    // ---- Çalışma ekranı (Tarteel gibi: sure tek akışta, kelimeler okudukça açılır)
    private var ezKelime: List<String> = emptyList()
    private var ezAyetIdx = IntArray(0)
    private var ezBas = IntArray(0)
    private var ezBit = IntArray(0)
    private var ezDurum = IntArray(0)        // 0 gizli, 1 doğru, 2 yanlış, 3 eksik, 4 atlandı (gösterilir)
    private var ezOkunan = arrayOfNulls<String>(0)
    private var ezFazla = arrayOfNulls<String>(0)              // kelimeden sonra fazladan okunan (metinde olmayan)
    private var ezKarisma = arrayOfNulls<Pair<Int, Int>>(0)    // ayetin karıştırıldığı benzer ayet
    private var ezSayilan = arrayOfNulls<List<OkumaNotu>>(0)   // kelime doğru, ama söyleyişi/tecvidi seçilen seviyede hata sayıldı
    private var ezSonModel = false                             // son sonuç Kur'an modelinden mi (duyulan fonetik)
    private var ezSes = arrayOfNulls<SesParca>(0)              // kelimenin kendi sesindeki yeri (telefonda saklanan)
    private var ezFazlaSes = arrayOfNulls<SesParca>(0)
    private var ezKayitDir: java.io.File? = null; private var ezKayitSira = 0
    private var ezAyetBas = IntArray(0)
    private var ezAyetSon = IntArray(0)
    private var ezKirli = 0
    private var ezBoyaUst = 0
    private var ezIpucu = -1
    private var ezOturumMs = 0L
    private var ezDinlemeBas = 0L
    private var ezSonDokunma = 0L
    private var ezGozAtildi = BooleanArray(0)
    private var ezDegerlendi = BooleanArray(0)
    private var ezImlec = 0
    private var ezSureDurumu = -1
    private var ezGizli = true
    private var ezGorunen = IntArray(0)
    private var ezSpan = arrayOfNulls<Array<Any>>(0)
    private var ezScroll: ScrollView? = null
    private var ezSayacTv: TextView? = null
    private var ezHataTv: TextView? = null
    private var ezBaslangic = 0L
    private var ezSonGosterilen = -1
    private var ezKismi: Karsilastirma? = null
    private var ezYeniOturum = true          // tanıyıcı yeni açıldı: ilk sonuçta baştaki duyulmayan kelimeler hata sayılmaz
    private var ezHataDenemesi = 0           // art arda gelen tanıma hatası (yeniden deneme için)
    private var ezCihazUstu = false          // telefondaki (internetsiz) tanıyıcı kullanılıyor
    private var ezCihazUstuYok = false       // telefonda Arapça çevrimdışı paket yok / desteklenmiyor
    private var ezOturumImlec = 0            // dinleme oturumunun başladığı kelime
    private var ezOnceki = arrayOfNulls<Ezber.TekrarDurum>(0)   // hatalı sayılmadan önceki tekrar durumu
    private var ezHataKayitli = BooleanArray(0)
    private var ezHataliSayildi = BooleanArray(0)
    private var ezDokunX = 0f
    private var ezDokunY = 0f
    private var googleTanima: android.content.ComponentName? = null
    private var googleTanimaArandi = false
    private val ezSayac = object : Runnable {
        override fun run() {
            if (!dinliyor) return
            val sn = (System.currentTimeMillis() - ezBaslangic) / 1000
            ezSayacTv?.text = "●  %02d:%02d".format(sn / 60, sn % 60)
            handler.postDelayed(this, 1000)
        }
    }

    private fun ezberCalis(): View {
        val su = Kuran.sureler[ezberSure - 1]
        val kok = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val ust = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0) }
        val bas = baslik("${su.ad} Sûresi", "Yükleniyor…", geri = true)
        ust.addView(bas)
        kok.addView(ust)
        val alan = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kok.addView(alan, LinearLayout.LayoutParams(-1, 0, 1f))
        val no = ezberSure
        Thread {
            val l = runCatching { Ezber.sure(applicationContext, no) }.getOrNull()
            val sh = runCatching { Mushaf.sureSayfalari(applicationContext, no) }.getOrDefault(emptyMap())
            val kisa = runCatching { Mushaf.kisaSure(applicationContext, no) }.getOrDefault(false)
            runOnUiThread {
                if (sayfa != Sayfa.EZBER_CALIS || ezberSure != no) return@runOnUiThread
                if (l == null) {
                    alan.addView(yazi("Sure indirilemedi. İnternet bağlantınızı kontrol edin.", 15f, HATA).apply { gravity = Gravity.CENTER }, lp(ust = 30, alt = 12))
                    alan.addView(anaButon("Tekrar dene") { goster(Sayfa.EZBER_CALIS) }); return@runOnUiThread
                }
                val basla = ezberBaslaAyet; ezberBaslaAyet = 0
                // Seçilen ayet kayıtlı aralığın dışındaysa tüm sureye geçilir
                // Bir sayfaya sığan sûre hep tümüyle gösterilir (1–4 gibi aralığa bölünmez)
                if (kisa) Ezber.setAralik(this, no, null)
                val r = Ezber.aralik(this, no).let { if (basla > 0 && it != null && basla !in it) { Ezber.setAralik(this, no, null); null } else it }
                val tekrar = ezTekrarNolar
                val secili = if (tekrar != null) l.filter { it.no in tekrar }.ifEmpty { l } else if (r != null) l.filter { it.no in r }.ifEmpty { l } else l
                val degisti = ezberAyetler.size != secili.size || ezberAyetler.firstOrNull()?.no != secili.firstOrNull()?.no
                ezberAyetler = secili
                ezSayfa = sh
                ezberAyet = ezberAyet.coerceIn(0, secili.size - 1)
                if (ezSureDurumu != no || degisti || ezKelime.isEmpty()) ezSifirla()
                val bi = if (basla > 0) secili.indexOfFirst { it.no == basla } else -1
                if (bi > 0) {
                    // Önceki ayetler atlanmış sayılır, imleç seçilen ayetin başına gelir
                    ezberAyet = bi
                    val yeni = ezAyetBas[bi].coerceAtLeast(0)
                    for (w in 0 until yeni) if (ezDurum[w] == 0) ezDurum[w] = 4
                    ezImlec = yeni
                }
                // Ayet aralığı artık başlığın altındaki bu satırdan değiştirilir (sayfadaki ayrı satır kaldırıldı)
                ((bas as? LinearLayout)?.getChildAt(1) as? TextView)?.apply {
                    if (tekrar != null) {
                        text = "Hatalı ${secili.size} âyetin tekrarı  ·  Tamamına dön"
                        setOnClickListener { ezTekrarNolar = null; ezBastanAc() }
                        return@apply
                    }
                    text = "${Ezber.ezberlenenSayi(this@MainActivity, no, l.size)} / ${l.size} ayet ezberlendi" +
                        if (kisa) "" else if (r != null) "  ·  Aralık ${secili.first().no}–${secili.last().no} ✎" else "  ·  ✎ Aralık"
                    if (!kisa) setOnClickListener { aralikSec(l.size) }
                }
                ezberCiz(alan)
            }
        }.start()
        return kok
    }

    /** Ezber programına sure ekleme: adı ya da numarasıyla aranabilir liste (Amme cüzü önce) */
    private fun ezberSureEkle() {
        val sirali = (78..114).toList() + (1..77).toList()
        fun sade(x: String) = x.lowercase(java.util.Locale("tr")).replace('â', 'a').replace('î', 'i').replace('û', 'u')
            .replace("'", "").replace("’", "").replace("-", "").replace(" ", "")
        val ara = girdiKutusu("Sure ara (ad veya numara)", false).apply { if (tema.koyu) setTextColor(Color.WHITE) }
        val liste = android.widget.ListView(this).apply { divider = null; isVerticalScrollBarEnabled = true }
        var gorunen = sirali
        fun doldur() {
            val q = sade(ara.text.toString().trim())
            gorunen = if (q.isEmpty()) sirali else sirali.filter { n -> n.toString() == q || n.toString().startsWith(q) && q.all { it.isDigit() } || sade(Kuran.sureler[n - 1].ad).contains(q) }
            liste.adapter = object : android.widget.ArrayAdapter<Int>(this, android.R.layout.simple_list_item_1, gorunen) {
                override fun getView(i: Int, v: View?, p: android.view.ViewGroup): View = (super.getView(i, v, p) as TextView).apply {
                    val n = gorunen[i]
                    text = "$n. ${Kuran.sureler[n - 1].ad} (${Kuran.sureler[n - 1].ayetSayisi} ayet)"
                    setTextColor(if (tema.koyu) Color.WHITE else Color.BLACK); textSize = 15f
                }
            }
        }
        doldur()
        ara.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) = doldur()
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        var dlg: AlertDialog? = null
        kap.addView(mesurAyetSeridi(true) { dlg?.dismiss() })
        kap.addView(namazDuaSeridi { dlg?.dismiss() })
        kap.addView(ara, LinearLayout.LayoutParams(-1, -2))
        kap.addView(liste, LinearLayout.LayoutParams(-1, dp(290)).apply { topMargin = dp(8) })
        val d = AlertDialog.Builder(this, diyalogTema()).setTitle("Sure ekle").setView(kap).setNegativeButton("Kapat", null).create()
        dlg = d
        liste.setOnItemClickListener { _, _, i, _ -> Ezber.programaEkle(this, gorunen[i]); d.dismiss(); goster(Sayfa.EZBER) }
        d.show()
    }

    /** Ezber aralığını kaydeder; bir sayfaya sığan sûrede aralık tutulmaz, sûre tümüyle açılır */
    private fun ezAralikKur(sure: Int, r: IntRange?) = Ezber.setAralik(this, sure, if (Mushaf.kisaSure(this, sure)) null else r)

    private fun aralikSec(toplam: Int) {
        val ar = Ezber.aralik(this, ezberSure)
        val a = girdiKutusu("İlk ayet", true).apply { setText((ar?.first ?: 1).toString()) }
        val b = girdiKutusu("Son ayet", true).apply { setText((ar?.last ?: toplam).toString()) }
        val kap = LinearLayout(this).apply { setPadding(dp(22), dp(12), dp(22), dp(4)); gravity = Gravity.CENTER_VERTICAL }
        kap.addView(a, LinearLayout.LayoutParams(0, -2, 1f)); kap.addView(yazi("  –  ", 20f, if (tema.koyu) Color.WHITE else Color.BLACK, true))
        kap.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        AlertDialog.Builder(this, diyalogTema()).setTitle("Çalışılacak ayetler (1–$toplam)").setView(kap)
            .setPositiveButton("Uygula") { _, _ ->
                val x = a.text.toString().toIntOrNull()?.coerceIn(1, toplam) ?: 1
                val y = b.text.toString().toIntOrNull()?.coerceIn(1, toplam) ?: toplam
                Ezber.setAralik(this, ezberSure, if (x == 1 && y == toplam) null else minOf(x, y)..maxOf(x, y))
                ezSureDurumu = -1; goster(Sayfa.EZBER_CALIS)
            }
            .setNeutralButton("Tüm sure") { _, _ -> Ezber.setAralik(this, ezberSure, null); ezSureDurumu = -1; goster(Sayfa.EZBER_CALIS) }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun ezSifirla() {
        val k = ArrayList<String>(); val ai = ArrayList<Int>()
        ezberAyetler.forEachIndexed { i, a -> Ezber.kelimeler(a.metin).forEach { k.add(it); ai.add(i) } }
        ezKelime = k; ezAyetIdx = ai.toIntArray()
        ezAyetBas = IntArray(ezberAyetler.size) { -1 }; ezAyetSon = IntArray(ezberAyetler.size) { -1 }
        for (w in k.indices) { val a = ai[w]; if (ezAyetBas[a] < 0) ezAyetBas[a] = w; ezAyetSon[a] = w }
        ezGozAtildi = BooleanArray(ezberAyetler.size); ezKirli = 0
        ezDurum = IntArray(k.size); ezOkunan = arrayOfNulls(k.size); ezFazla = arrayOfNulls(k.size); ezKarisma = arrayOfNulls(ezberAyetler.size)
        ezSes = arrayOfNulls(k.size); ezFazlaSes = arrayOfNulls(k.size); ezKayitDir = null; ezKayitSira = 0
        ezDegerlendi = BooleanArray(ezberAyetler.size)
        ezOnceki = arrayOfNulls(ezberAyetler.size); ezHataKayitli = BooleanArray(ezberAyetler.size); ezHataliSayildi = BooleanArray(ezberAyetler.size)
        ezImlec = 0; ezSonGosterilen = -1; ezSureDurumu = ezberSure; ezOturumMs = 0
        ezTecvidNot = arrayOfNulls(k.size); ezSayilan = arrayOfNulls(k.size); ezKayitliDeger = 0; ezTempo.clear(); ezModelSira++; ezArtik = FloatArray(0)
    }

    private fun ezberCiz(alan: LinearLayout) {
        // Önceki surenin metin görünümü yeni surenin kelimeleriyle boyanmasın (çökme sebebi)
        ezberMetinTv = null
        alan.removeAllViews()
        tanimaDurdur()
        alan.addView(secimSeridi(listOf("Dinle & Tekrar", "Bakarak Oku", "Ezberden Oku"), if (ezberMod == 2) 0 else if (ezGizli) 2 else 1) {
            medyaDurdur()
            if (it == 0) ezberMod = 2 else { ezberMod = 0; ezGizli = it == 2 }
            ezberCiz(alan)
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(4), dp(16), dp(8)) })
        // Kur'an'a özel dinleme kullanılmıyorsa uyar: indirilmişse tek dokunuşla açılır, indirilmemişse ayarlara gider
        if (!KuranModel.kullan(this)) {
            val hazir = KuranModel.hazir(this)
            val u = kart(12)
            u.addView(yazi("🎙 Kur'an'a özel dinleme " + if (hazir) "kapalı" else "indirilmedi", 14.5f, VURGU, true))
            u.addView(yazi("Okumanız Google ses tanımayla kontrol ediliyor, tecvid denetlenmiyor. " +
                if (hazir) "Açmak için dokunun." else "İndirmek için dokunun (ayarlar).", 12.5f, YAZI2), lp(ust = 3))
            u.setOnClickListener {
                if (hazir) { KuranModel.setKullan(this, true); toast("Kur'an'a özel dinleme açıldı"); ezberCiz(alan) }
                else { ezAyarAcik = true; ezAyaraKaydir = true; goster(Sayfa.EZBER) }
            }
            alan.addView(u, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), 0, dp(16), dp(8)) })
        }
        if (!ayar.ezberBilgiGor) {
            val b = kart(14)
            b.addView(yazi("💡 Ezber nasıl yapılır?", 15f, VURGU, true))
            b.addView(yazi("1. Dinle & Tekrar: ayeti önce yeterince dinleyin ve birlikte tekrar edin (3–10 kez).\n2. Bakarak Oku: metne bakarak kendiniz okuyun.\n3. Ezberden Oku: metin gizlenir, ezberden okumayı deneyin.\n\nÖrnek: İhlâs 1. ayeti 10 kez dinleyip tekrar edin, sonra bakarak okuyun, en son ezberden okuyun. Ardından 2. ayete geçin; ezberlediklerinizi baştan birleştirin.", 13f, YAZI2), lp(ust = 6))
            b.addView(yazi("Anladım", 14f, VURGU, true).apply {
                gravity = Gravity.END; setPadding(0, dp(10), 0, 0)
                setOnClickListener { ayar.ezberBilgiGor = true; ezberCiz(alan) }
            })
            alan.addView(b, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), 0, dp(16), dp(8)) })
        }
        if (ezberMod == 2) { dinleCiz(alan); return }

        // --- Sure metni: tüm ayetler tek akışta
        val sb = SpannableStringBuilder()
        ezBas = IntArray(ezKelime.size); ezBit = IntArray(ezKelime.size)
        var w = 0
        ezberAyetler.forEachIndexed { i, a ->
            for (kel in Ezber.kelimeler(a.metin)) { ezBas[w] = sb.length; sb.append(kel); ezBit[w] = sb.length; sb.append(" "); w++ }
            val m = sb.length; sb.append("○"); sb.setSpan(AyetSpan(a.no, VURGU), m, sb.length, 0); sb.append("  ")
        }
        val tv = TextView(this).apply {
            typeface = ezYazi; textSize = 27f; setTextColor(YAZI)
            textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.CENTER_HORIZONTAL; setLineSpacing(dpf(14), 1f)
            setText(sb, TextView.BufferType.SPANNABLE)
            // Dokun: siradaki kelimeyi silik göster (ipucu). Basılı tut: tüm metne göz at.
            setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) { ezDokunX = e.x; ezDokunY = e.y }; false }
            setOnClickListener {
                ezDokunulanKelime(this)?.let { w ->
                    if (ezTecvidNot.getOrNull(w)?.isNotEmpty() == true) { ezNotGoster(w); return@setOnClickListener }
                    if (ezDurum[w] == 2 || ezDurum[w] == 3 || ezDurum[w] == 5) { ezDogruOkudumSor(w); return@setOnClickListener }
                }
                if (!ezGizli) return@setOnClickListener
                if (gozAt) { gozAt = false; ezKirli = 0; ezBoya(emptyMap()); return@setOnClickListener }
                if (ezImlec >= ezKelime.size) return@setOnClickListener
                ezIpucu = ezImlec; ezGozAtildi[ezAyetIdx[ezImlec]] = true
                ezKirli = 0; ezBoya(emptyMap())
                handler.postDelayed({ ezIpucu = -1; ezKirli = 0; ezBoya(emptyMap()) }, 2500)
            }
            setOnLongClickListener {
                if (!ezGizli) return@setOnLongClickListener false
                gozAt = !gozAt
                if (gozAt && ezImlec < ezKelime.size) ezGozAtildi[ezAyetIdx[ezImlec]] = true
                ezKirli = 0; ezBoya(emptyMap()); true
            }
        }
        ezberMetinTv = tv
        ezGorunen = IntArray(ezKelime.size) { -1 }; ezSpan = arrayOfNulls(ezKelime.size); ezKirli = 0
        val c = kart(16)
        c.addView(yazi(Kuran.sureler[ezberSure - 1].ad + " Sûresi", 15f, VURGU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), VURGU); setPadding(dp(8), dp(6), dp(8), dp(6))
        }, lp(alt = 10))
        // Fâtiha ve Tevbe dışında sure başına besmele (okunacak kelimelere sayılmaz, hep görünür)
        if (ezberSure != 1 && ezberSure != 9 && ezberAyetler.firstOrNull()?.no == 1) {
            c.addView(TextView(this).apply {
                typeface = ezYazi; textSize = 25f; setTextColor(VURGU)
                textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.CENTER_HORIZONTAL
                text = Ezber.BESMELE_METIN
            }, lp(alt = 6))
        }
        c.addView(tv)
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), dp(16)) }
        ic.addView(ezSeviyeSatiri(alan), lp(alt = 8))
        ic.addView(c)
        ic.addView(yazi((if (ezGizli) "Kelimeler okudukça açılır · takılınca metne dokunun: siradaki kelime silik görünür · basılı tutun: tümüne göz atın" else "Okuyacağınız kelime renkli zeminle gösterilir, okudukça ilerler") +
            "\nSarı kelimeler duyulamadı, hata sayılmaz · Yanlış işaretlenen kelimeye dokunup \"Doğru okudum\" diyebilirsiniz",
            11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        ezberCanliTv = yazi("", 13f, YAZI2).apply { gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL }
        ic.addView(ezberCanliTv, lp(ust = 6))
        ic.addView(yazi(if (KuranModel.kullan(this) && !ezModelBozuk) "Okumanız telefondaki Kur'an'a özel dinlemeyle kontrol edilir: kelimeler ve tecvid. İnternet gerekmez."
            else "Ses tanıma telefonun Google ses hizmetiyle yapılır. İnternet yoksa telefondaki Arapça paket denenir. Kelime hataları kontrol edilir, tecvid değil.",
            10.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        ezScroll = kaydirma(ic).apply {
            setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_MOVE) ezSonDokunma = SystemClock.uptimeMillis(); false }
        }
        alan.addView(ezScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ezBitirBtn = ezDugme(R.drawable.ez_tamam, "Bitir ve sonucu gör", ana = true) { ezSonucAc() }.apply { visibility = View.GONE }
        alan.addView(ezBitirBtn, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(6), dp(16), dp(8)) })

        // --- Alt çubuk
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(10))
            background = GradientDrawable().apply { setColor(KART); cornerRadii = floatArrayOf(dpf(20), dpf(20), dpf(20), dpf(20), 0f, 0f, 0f, 0f) }
            elevation = dpf(6)
        }
        val solK = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ezSayacTv = yazi("●  00:00", 14f, Color.parseColor("#E5484D"), true).apply { visibility = View.INVISIBLE }
        solK.addView(ezSayacTv, lp(alt = 6))
        val dugmeler = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun kucuk(m: String, tikla: () -> Unit) = yazi(m, 19f, YAZI, true).apply {
            gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false; contentDescription = simgeAciklama(m)
            background = yuvarlak(Color.TRANSPARENT, dpf(24), dp(2), CIZGI)
            setPadding(0, 0, 0, 0); setOnClickListener { tikla() }
        }
        fun ekle(v: View) = dugmeler.addView(v, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
        ezHataTv = kucuk("✗") { hatalarGoster() }
        ekle(ezHataTv!!)
        ekle(kucuk(if (ezGizli) "👁︎" else "◌") { ezGizli = !ezGizli; gozAt = false; ezberCiz(alan) })
        ekle(kucuk("‹") { ezAyetAtla(-1) })
        ekle(kucuk("›") { ezAyetAtla(1) })
        ekle(kucuk("⟲") {
            AlertDialog.Builder(this, diyalogTema()).setMessage("Sure baştan başlasın mı?")
                .setPositiveButton("Baştan") { _, _ -> tanimaDurdur(); ezSifirla(); ezberCiz(alan) }.setNegativeButton("Vazgeç", null).show()
        })
        solK.addView(dugmeler, LinearLayout.LayoutParams(-1, -2))
        bar.addView(solK, LinearLayout.LayoutParams(0, -2, 1f))
        mikDugme = yazi("🎙︎", 34f, Color.WHITE, true).apply {
            contentDescription = "Mikrofon: okumaya başla veya durdur"
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#C6F432"), Color.parseColor("#3DD68C"))).apply {
                shape = GradientDrawable.OVAL; setStroke(dp(5), Color.parseColor("#553DD68C"))
            }
            elevation = dpf(6)
            setOnClickListener { if (dinliyor) tanimaDurdur() else dinlemeBaslat() }
        }
        bar.addView(mikDugme, LinearLayout.LayoutParams(dp(84), dp(84)).apply { marginStart = dp(8) })
        alan.addView(bar)
        ezBoya(emptyMap())
        hataSayisiGuncelle()
        tv.post { ezKaydir(ezImlec) }
    }

    /** Bakarak / Ezberden Oku: kontrol seviyesi (Tecvidsiz: yalnız kelime, Tecvidli kolay: açık okuma hataları da, Tecvidli zor: tecvid hataları da) */
    private fun ezSeviyeSatiri(alan: LinearLayout): View {
        val satir = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val adlar = listOf("Tecvidsiz", "Tecvidli kolay", "Tecvidli zor")
        val aciklama = listOf("Tecvidsiz: yalnız kelime hataları sayılır, tecvid notları mor gösterilir",
            "Tecvidli kolay: yanlış harf, hareke, şedde ve yapılmayan med sayılır; gunne, kalkale ve biraz kısa med mor not olarak gösterilir",
            "Tecvidli zor: gunne, kalkale ve med tam yapılmalı, her tecvid eksiği hata sayılır")
        val sec = ayar.ezberSeviye.coerceIn(0, 2)
        adlar.forEachIndexed { n, ad ->
            val secili = n == sec
            satir.addView(yazi(ad, 13f, if (secili) VURGU_YAZI else VURGU, true).apply {
                gravity = Gravity.CENTER; maxLines = 1; setPadding(dp(11), dp(6), dp(11), dp(6))
                background = if (secili) yuvarlak(VURGU, dpf(14))
                    else yuvarlak((VURGU and 0x00FFFFFF) or 0x1A000000, dpf(14), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
                contentDescription = "Ezber kontrolü: $ad" + if (secili) ", seçili" else ""
                setOnClickListener {
                    if (n == ayar.ezberSeviye) return@setOnClickListener
                    if (n > 0 && !KuranModel.kullan(this@MainActivity)) {
                        val b = AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle(ad)
                        b.setMessage("Tecvidli kontrol okuyuşunuzu ve tecvidi de denetler. Bunun için " +
                            if (KuranModel.hazir(this@MainActivity)) "ayarlardaki \"Ezberde kullan\" anahtarını açın." else "Kur'an'a özel dinlemeyi indirmeniz gerekir (ayarlarda).")
                        b.setPositiveButton("Ayarlara git") { _, _ -> ezAyarAcik = true; ezAyaraKaydir = true; goster(Sayfa.EZBER) }
                            .setNegativeButton("Vazgeç", null).show()
                        return@setOnClickListener
                    }
                    ayar.ezberSeviye = n; ezberCiz(alan); toast(aciklama[n])
                }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(3); marginEnd = dp(3) })
        }
        return satir
    }

    /** Kelimelerin renklerini (yalnızca değişenleri) günceller. gecici: canlı tanımadaki geçici durumlar */
    private fun ezBoya(gecici: Map<Int, Int>) {
        val tv = ezberMetinTv ?: return
        val sp = tv.text as? android.text.Spannable ?: return
        val n = ezKelime.size
        if (ezGorunen.size != n || ezBas.size != n || ezBit.size != n || ezSpan.size != n || ezDurum.size != n) return
        if (n > 0 && ezBit[n - 1] > sp.length) return
        val sonAcik = gecici.keys.maxOrNull() ?: (ezImlec - 1)
        val kirmizi = Color.parseColor("#E5484D")
        // Uzun surelerde her seferinde binlerce kelimeyi taramamak için yalnızca değişebilecek aralık boyanır
        val bas = ezKirli.coerceIn(0, ezKelime.size)
        val son = if (ezKirli == 0) ezKelime.size else minOf(ezKelime.size, maxOf(ezImlec, sonAcik, ezBoyaUst) + 3)
        for (i in bas until son) {
            val d = gecici[i] ?: ezDurum[i]
            // görünüm kodu: 0 gizli, 1 normal, 2 hata, 5 son okunan, 6 açık bekleyen
            val g = when {
                d == 5 -> 9
                d == 1 && ezTecvidNot.getOrNull(i)?.isNotEmpty() == true -> 20
                !ezGizli && (d == 2 || d == 3) -> 12
                !ezGizli && d == 1 && i == sonAcik -> 15
                !ezGizli && (d == 1 || d == 4) -> 11
                !ezGizli && i == sonAcik + 1 -> 17
                d == 2 || d == 3 -> 2
                d == 1 && i == sonAcik -> 5
                d == 1 || d == 4 -> 1
                ezGizli && !gozAt && i == ezIpucu -> 8
                ezGizli && !gozAt -> 0
                else -> 6
            }
            if (ezGorunen[i] == g) continue
            ezGorunen[i] = g
            ezSpan[i]?.forEach { sp.removeSpan(it) }
            val l: Array<Any> = when (g) {
                0 -> arrayOf(android.text.style.ForegroundColorSpan(Color.TRANSPARENT))
                2 -> arrayOf(android.text.style.ForegroundColorSpan(kirmizi), android.text.style.UnderlineSpan())
                5 -> arrayOf(android.text.style.ForegroundColorSpan(VURGU))
                11 -> arrayOf(android.text.style.ForegroundColorSpan(YAZI))
                15 -> arrayOf(android.text.style.ForegroundColorSpan(YAZI))
                12 -> arrayOf(android.text.style.ForegroundColorSpan(kirmizi), android.text.style.UnderlineSpan())
                17 -> arrayOf(android.text.style.ForegroundColorSpan(Color.WHITE), android.text.style.BackgroundColorSpan(VURGU))
                8 -> arrayOf(android.text.style.ForegroundColorSpan((YAZI and 0x00FFFFFF) or 0x55000000))
                9 -> arrayOf(android.text.style.ForegroundColorSpan(Color.parseColor("#E0A21B")))
                20 -> arrayOf(android.text.style.ForegroundColorSpan(Color.parseColor("#9B6BDF")), android.text.style.UnderlineSpan())
                6 -> arrayOf(android.text.style.ForegroundColorSpan(if (ezGizli) YAZI2 else YAZI))
                else -> arrayOf(android.text.style.ForegroundColorSpan(YAZI))
            }
            l.forEach { sp.setSpan(it, ezBas[i], ezBit[i], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            ezSpan[i] = l
        }
        ezKirli = maxOf(0, ezImlec - 2); ezBoyaUst = maxOf(sonAcik, ezImlec)
    }

    private fun ezKaydir(kelime: Int) {
        val tv = ezberMetinTv ?: return; val sc = ezScroll ?: return
        if (SystemClock.uptimeMillis() - ezSonDokunma < 4000) return
        val lay = tv.layout ?: return
        if (kelime !in ezBas.indices) return
        val satir = lay.getLineForOffset(ezBas[kelime])
        var y = lay.getLineTop(satir); var v: View = tv
        while (v !== sc && v.parent is View) { y += v.top; v = v.parent as View; if (v === sc) break }
        val hedef = (y - sc.height * 0.35f).toInt().coerceAtLeast(0)
        if (kotlin.math.abs(hedef - sc.scrollY) > dp(30)) sc.smoothScrollTo(0, hedef)
    }

    private fun ezAyetAtla(yon: Int) {
        if (ezKelime.isEmpty()) return
        val mevcut = if (ezImlec >= ezKelime.size) ezberAyetler.size else ezAyetIdx[ezImlec]
        // ‹ : ayetin ortasındaysak önce o ayetin başına, başındaysak önceki ayete
        val hedefAyet = when {
            yon < 0 && mevcut < ezberAyetler.size && ezImlec > ezAyetBas[mevcut] -> mevcut
            yon < 0 -> (mevcut - 1).coerceAtLeast(0)
            else -> mevcut + 1
        }
        if (hedefAyet >= ezberAyetler.size) { toast("Son ayettesiniz"); return }
        val yeni = ezAyetBas[hedefAyet].coerceAtLeast(0)
        if (yeni > ezImlec) for (i in ezImlec until yeni) if (ezDurum[i] == 0) ezDurum[i] = 4
        if (yeni < ezImlec) for (i in yeni until ezKelime.size) { ezDurum[i] = 0; ezOkunan[i] = null; if (i < ezTecvidNot.size) ezTecvidNot[i] = null }
        for (a in ezAyetIdx[yeni] until ezberAyetler.size) ezDegerlendi[a] = false
        ezImlec = yeni; ezberAyet = hedefAyet; ezKirli = 0
        val restart = dinliyor
        val modelle = restart && ezKayit != null
        if (restart && !modelle) tanima?.cancel()
        if (modelle) { ezModelSira++; ezArtik = FloatArray(0); ezYeniOturum = true }
        ezBoya(emptyMap()); hataSayisiGuncelle(); ezKaydir(ezImlec)
        if (restart && !modelle) tanimaAc()
    }

    private fun ezHatalar(): List<String> = ezKelime.indices.flatMap { w ->
        val a = ezberAyetler[ezAyetIdx[w]]; val l = ArrayList<String>()
        if (ezDurum[w] == 2 || ezDurum[w] == 3) l.add("${ezberSure}:${a.no}   ${ezKelime[w]}  ←  " + (if (ezDurum[w] == 3) "(atlandı)" else ezOkunan[w] ?: "?"))
        ezFazla.getOrNull(w)?.let { l.add("${ezberSure}:${a.no}   (fazladan)  ←  $it") }
        l
    }

    private fun hataSayisiGuncelle() { val n = ezHatalar().size; ezHataTv?.text = if (n > 0) "✗$n" else "✗"; ezHataTv?.setTextColor(if (n > 0) Color.parseColor("#E5484D") else YAZI); ezBitirGuncelle() }

    // ---- Kontrol, sonuç ve hatalar ekranları (bakarak / ezberden okuma ve namaz duaları bitince)

    /** Sonuç ekranlarının okuma türüne (Kur'an, namaz duası) göre değişen yanları */
    private class SonucKaynak(val ad: String, val alt: String, val birim: String, val butun: String, val sn: Int, val ezberden: Boolean, val tekrarMi: Boolean,
                              val hesapla: () -> EzberSonuc, val dogruDinle: (EzberHata) -> Unit, val kendiSes: (EzberHata) -> SesParca?,
                              val dogruOkudum: ((EzberHata) -> Unit)?, val karisan: (Int) -> Pair<String, () -> Unit>?,
                              val tekrarla: (List<Int>) -> Unit, val bastan: () -> Unit, val okumaSesi: (() -> Unit)? = null)

    private var ezOrtu: View? = null                    // çalışma ekranının üstünde açık olan kontrol / sonuç / hatalar ekranı
    private var ezOrtuGeri: (() -> Unit)? = null
    private var ezOrtuNo = 0
    private var ezBitirBtn: View? = null
    private var ezKayitliDeger = 0                      // oturum geçmişine en son yazılan kelime sayısı
    private var ezTekrarNolar: Set<Int>? = null         // "Hataları tekrarla": yalnız bu ayetler çalışılır
    // Koyu temada yazılar okunsun diye hata renklerinin açık tonları
    private val EZ_YANLIS get() = Color.parseColor(if (tema.koyu) "#FF9A9A" else "#E5484D")
    private val EZ_ATLANAN get() = Color.parseColor(if (tema.koyu) "#FFBE73" else "#E8912D")
    private val EZ_NOT get() = Color.parseColor(if (tema.koyu) "#CDB0FF" else "#9B6BDF")
    private val EZ_DOGRU get() = if (tema.koyu) Color.parseColor("#7BD88F") else Color.parseColor("#1E8E3E")
    private fun ezTurRenk(t: EzberHata.Tur) = when (t) { EzberHata.Tur.YANLIS -> EZ_YANLIS; EzberHata.Tur.ATLANAN -> EZ_ATLANAN; EzberHata.Tur.NOT -> EZ_NOT }
    private fun saydam(renk: Int, alfa: Int) = (renk and 0x00FFFFFF) or (alfa shl 24)

    private fun ezOrtuAc(v: View, geri: () -> Unit) {
        ezOrtu?.let { icerik.removeView(it) }
        for (i in 0 until icerik.childCount) icerik.getChildAt(i).visibility = View.GONE
        ezOrtu = v; ezOrtuGeri = geri; ezOrtuNo++
        icerik.addView(v, FrameLayout.LayoutParams(-1, -1))
        altMenu.visibility = View.GONE
        if (Build.VERSION.SDK_INT >= 35) boslukUygula()
        if (Ceviri.acik(this)) Ceviri.uygula(this, v)
    }

    private fun ezOrtuKapat() {
        val v = ezOrtu ?: return
        EzberKayit.durdur()
        ezOrtu = null; ezOrtuGeri = null; ezOrtuNo++
        icerik.removeView(v)
        for (i in 0 until icerik.childCount) icerik.getChildAt(i).visibility = View.VISIBLE
        altMenu.visibility = View.VISIBLE
        if (Build.VERSION.SDK_INT >= 35) boslukUygula()
    }

    private fun ezIkon(res: Int, renk: Int) = ImageView(this).apply { setImageResource(res); setColorFilter(renk) }

    /** Simgeli düğme: ana = dolu, bos = zeminsiz */
    private fun ezDugme(res: Int, metin: String, ana: Boolean = false, bos: Boolean = false, tikla: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER; setPadding(dp(8), dp(if (bos) 8 else 14), dp(8), dp(if (bos) 8 else 14))
        if (!bos) background = if (ana) yuvarlak(VURGU, dpf(16)) else yuvarlak(KART, dpf(16), dp(1), CIZGI)
        val r = if (ana) VURGU_YAZI else VURGU
        addView(ezIkon(res, r), LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) })
        addView(yazi(metin, if (ana) 15.5f else 14.5f, r, true).apply { gravity = Gravity.CENTER })
        contentDescription = metin
        setOnClickListener { tikla() }
    }

    private fun ezCift(a: View, b: View) = LinearLayout(this).apply {
        addView(a, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(5) }); addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(5) })
    }

    /** "Okumanız kontrol ediliyor": okuma zaten okurken denetlendi, burada sonuç adım adım toplanır (yaklaşık 2,5 sn) */
    private fun ezKontrolGoster(k: SonucKaynak, modelli: Boolean, bitince: () -> Unit) {
        val kolon = kolon().apply { gravity = Gravity.CENTER_HORIZONTAL }
        kolon.addView(baslik(k.ad, k.alt, geri = true))
        val halka = EzberHalka(this, VURGU, CIZGI, dpf(9), zemin = if (tema.koyu) saydam(Color.WHITE, 0x14) else Color.WHITE)
        kolon.addView(FrameLayout(this).apply {
            addView(halka, FrameLayout.LayoutParams(-1, -1))
            addView(ezIkon(R.drawable.ez_kitap, VURGU), FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
        }, LinearLayout.LayoutParams(dp(180), dp(180)).apply { topMargin = dp(30); bottomMargin = dp(20) })
        kolon.addView(yazi("Okumanız kontrol ediliyor", 26f, YAZI, true).apply { gravity = Gravity.CENTER })
        kolon.addView(yazi("Sonucunuz hazırlanıyor…", 14.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6, alt = 18))
        val dalga = EzberDalga(this, VURGU, CIZGI)
        kolon.addView(dalga, LinearLayout.LayoutParams(dp(210), dp(42)).apply { bottomMargin = dp(20) })
        val adimlar = if (modelli) listOf("Kelimeler" to "Yanlış, atlanan ve fazladan okunanlar", "Harf ve harekeler" to "Üstün, esre, ötre ve şedde", "Tecvid" to "Medler, gunne ve kalkale")
            else listOf("Kelimeler" to "Yanlış okunanlar", "Atlanan yerler" to "Okunmadan geçilen kelimeler", "Sonuç" to "${buyukHarf(k.birim)} ${k.birim} özet")
        val c = kart(16)
        val isaretler = adimlar.mapIndexed { i, (ad, alt) ->
            if (i > 0) c.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)))
            val kutu = FrameLayout(this)
            c.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(9), 0, dp(9))
                addView(kutu, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(14) })
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(yazi(ad, 15f, YAZI, true)); addView(yazi(alt, 12.5f, YAZI2), lp(ust = 2))
                }, LinearLayout.LayoutParams(0, -2, 1f))
            })
            kutu
        }
        kolon.addView(c)
        ezOrtuAc(kaydirma(kolon)) { ezOrtuKapat() }
        val no = ezOrtuNo
        fun adimCiz(suan: Int) = isaretler.forEachIndexed { i, kutu ->
            kutu.removeAllViews()
            if (i < suan) {
                kutu.background = yuvarlak(VURGU, dpf(15))
                kutu.addView(ezIkon(R.drawable.ez_tik, VURGU_YAZI), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
            } else {
                kutu.background = null
                kutu.addView(EzberHalka(this, VURGU, CIZGI, dpf(3)).apply { oran = if (i == suan) 0.3f else 0f; if (i == suan) animate().rotationBy(720f).setDuration(1600).start() },
                    FrameLayout.LayoutParams(-1, -1))
            }
        }
        adimCiz(0)
        val bas = SystemClock.uptimeMillis(); val toplam = 2500f
        handler.post(object : Runnable {
            var son = 0
            override fun run() {
                if (no != ezOrtuNo) return
                val o = ((SystemClock.uptimeMillis() - bas) / toplam).coerceAtMost(1f)
                halka.oran = o; dalga.oran = o
                val a = (o * adimlar.size).toInt()
                if (a != son) { son = a; adimCiz(a) }
                if (o < 1f) handler.postDelayed(this, 33)
                else handler.postDelayed({ if (no == ezOrtuNo) bitince() }, 250)
            }
        })
    }

    private fun buyukHarf(s: String) = s.replaceFirstChar { it.titlecase(java.util.Locale("tr")) }

    private fun ezSonucGoster(k: SonucKaynak, ilk: Boolean = false) {
        val s = k.hesapla()
        val hata = s.gercekHatalar; val notlar = s.notlar
        val kolon = kolon()
        kolon.addView(baslik(k.ad, k.alt, geri = true))
        // --- Özet: halka, cesaret veren cümle, dört sayı
        val o = kart(0).apply { setPadding(0, 0, 0, 0) }
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14)) }
        val halka = EzberHalka(this, if (hata.isEmpty()) EZ_DOGRU else VURGU, CIZGI, dpf(10), "%${s.dogruluk}", YAZI, yaziCokKalin)
        halka.contentDescription = "Doğruluk yüzde ${s.dogruluk}"
        ust.addView(halka, LinearLayout.LayoutParams(dp(104), dp(104)).apply { marginEnd = dp(16) })
        val (soz, alt) = when {
            hata.isEmpty() && s.tamam -> "Maşallah, hatasız!" to (if (k.tekrarMi) "Takıldığınız yerleri düzelttiniz." else "${buyukHarf(k.butun)} baştan sona hatasız okudunuz.")
            hata.isEmpty() -> "Maşallah, hatasız!" to "Okuduğunuz yerde hata yok."
            s.dogruluk >= 75 -> "Maşallah, az kaldı!" to (if (s.tamam) "${hata.size} yeri düzeltince ${if (k.tekrarMi) "bu yerleri" else k.butun} hatasız okuyacaksınız." else "Okuduğunuz kısımda düzeltilecek ${hata.size} yer var.")
            s.dogruluk >= 50 -> "İyi gidiyorsunuz!" to "Düzeltilecek ${hata.size} yer var, tekrar ettikçe oturur."
            else -> "Okumaya devam!" to "Her okuyuş ezberinizi güçlendirir."
        }
        ust.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(yazi(soz, 26f, YAZI, true)); addView(yazi(alt, 14f, YAZI2), lp(ust = 6))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        o.addView(ust)
        o.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)))
        o.addView(LinearLayout(this).apply {
            fun kutu(res: Int, renk: Int, sayi: String, ad: String) {
                if (childCount > 0) addView(View(this@MainActivity).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(dp(1), -1))
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(2), dp(10), dp(2), dp(11))
                    addView(ezIkon(res, renk), LinearLayout.LayoutParams(dp(22), dp(22)))
                    addView(yazi(sayi, 17f, YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 4))
                    addView(yazi(ad, 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            kutu(R.drawable.ez_kitap, VURGU, "${s.hatasizGrup} / ${s.grupNo.size}", "Hatasız ${k.birim}")
            kutu(R.drawable.ez_tamam, EZ_DOGRU, "${s.dogru}", "Doğru kelime")
            kutu(R.drawable.ez_yanlis, EZ_YANLIS, "${s.hatali}", "Hatalı kelime")
            kutu(R.drawable.ez_saat, tema.vurgu2 ?: YAZI2, "%02d:%02d".format(k.sn / 60, k.sn % 60), "Süre")
        })
        kolon.addView(o)
        // --- Okuma kontrolü: yalnız gerçekten ölçülenler
        val c = kart(16)
        c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ezIkon(R.drawable.ez_mik, VURGU), LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(7) }); addView(yazi("Okuma kontrolü", 15.5f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            k.okumaSesi?.let { f ->
                addView(ezIkon(R.drawable.ez_cal, VURGU), LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(3) })
                addView(yazi("Okumamı dinle", 12.5f, VURGU, true).apply { setPadding(0, dp(4), 0, dp(4)); setOnClickListener { medyaDurdur(); f() } })
            }
        })
        fun cubuk(ad: String, aciklama: String, y: Int, renk: Int) {
            if (y < 0) return
            c.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; addView(yazi(ad, 14f, YAZI, true)); addView(yazi(aciklama, 11f, YAZI2), lp(ust = 1))
                }, LinearLayout.LayoutParams(0, -2, 1.15f))
                addView(LinearLayout(this@MainActivity).apply {
                    background = yuvarlak(if (tema.koyu) saydam(Color.WHITE, 0x22) else CIZGI, dpf(5))
                    if (y > 0) addView(View(this@MainActivity).apply { background = yuvarlak(renk, dpf(5)) }, LinearLayout.LayoutParams(0, -1, y.toFloat()))
                    if (y < 100) addView(View(this@MainActivity), LinearLayout.LayoutParams(0, -1, (100 - y).toFloat()))
                }, LinearLayout.LayoutParams(0, dp(9), 1.6f))
                addView(yazi("%$y", 14f, YAZI, true).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(dp(50), -2))
            }, lp(ust = 11))
        }
        cubuk(if (k.ezberden) "Ezber" else "Kelimeler", "Kelimeler doğru mu", s.ezber, VURGU)
        cubuk("Harf ve hareke", "Söyleyiş doğru mu", s.harf, VURGU)
        cubuk("Tecvid", "Med, gunne, kalkale", s.tecvid, EZ_NOT)
        c.addView(LinearLayout(this).apply {
            addView(ezIkon(R.drawable.ez_bilgi, YAZI2), LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) })
            addView(yazi((if (s.duyulmayan > 0) "${s.duyulmayan} kelime duyulamadı, hata sayılmadı. " else "") + "Yapay zekâ bazen yanılabilir." +
                (if (k.dogruOkudum != null && hata.isNotEmpty()) " Doğru okuduğunuz yeri hatalardan çıkarabilirsiniz." else ""), 11.5f, YAZI2), LinearLayout.LayoutParams(0, -2, 1f))
        }, lp(ust = 12))
        kolon.addView(c)
        // --- Hangi ayette takıldınız
        if (s.hatalar.isNotEmpty() && s.grupNo.size > 1) {
            val h = kart(14)
            h.addView(yazi("Hangi ${if (k.birim == "âyet") "âyette" else "bölümde"} takıldınız?", 15.5f, YAZI, true), lp(alt = 10))
            val az = s.grupNo.size <= 7
            val gorunen = s.grupNo.indices.filter { g -> az || s.hatalar.any { it.grup == g } }
            val sira = LinearLayout(this)
            gorunen.take(60).forEach { g ->
                val l = s.hatalar.filter { it.grup == g }
                val yn = l.count { it.tur == EzberHata.Tur.YANLIS }; val at = l.count { it.tur == EzberHata.Tur.ATLANAN }; val nt = l.count { it.tur == EzberHata.Tur.NOT }
                val r = s.grupKelimeleri(g); val okundu = r.first >= 0 && r.none { s.durum[it] == 0 || s.durum[it] == 4 }
                val (renk, yaz) = when {
                    yn > 0 -> EZ_YANLIS to "${yn + at} hata"
                    at > 0 -> EZ_ATLANAN to "$at atlama"
                    !okundu -> YAZI2 to (if (s.grupNo.size <= 4) "Okunmadı" else "–")
                    nt > 0 -> EZ_NOT to "$nt not"
                    else -> EZ_DOGRU to "Hatasız"
                }
                sira.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    contentDescription = "${s.grupNo[g]}. ${k.birim}: $yaz"
                    addView(yazi("${s.grupNo[g]}", 15f, renk, true).apply { gravity = Gravity.CENTER; background = yuvarlak(saydam(renk, 0x1C), dpf(19), dp(2), renk) },
                        LinearLayout.LayoutParams(dp(38), dp(38)))
                    addView(yazi(yaz, 10.5f, renk, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 4))
                    if (l.isNotEmpty()) setOnClickListener { ezHatalarEkrani(k, 0, g) { ezSonucGoster(k) } }
                }, if (az) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(dp(58), -2))
            }
            if (az) h.addView(sira) else h.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sira) })
            kolon.addView(h)
        }
        // --- Düğmeler
        val nolar = hata.map { it.grup }.distinct()
        if (hata.isNotEmpty() || notlar.isNotEmpty())
            kolon.addView(ezDugme(R.drawable.ez_liste, if (hata.isNotEmpty()) "Hataları gör (${hata.size})" else "Tecvid notlarını gör (${notlar.size})", ana = true) {
                ezHatalarEkrani(k, 0, -1) { ezSonucGoster(k) } }, lp(ust = 2, alt = 10))
        val bastan = ezDugme(R.drawable.ez_mik, if (k.tekrarMi) "Tamamını oku" else "Baştan oku", ana = hata.isEmpty() && notlar.isEmpty()) { ezOrtuKapat(); k.bastan() }
        if (hata.isNotEmpty()) kolon.addView(ezCift(ezDugme(R.drawable.ez_tekrar, "Hataları tekrarla") { ezOrtuKapat(); k.tekrarla(nolar) }, bastan), lp(alt = 6))
        else kolon.addView(bastan, lp(alt = 6))
        kolon.addView(ezCift(ezDugme(R.drawable.ez_ev, "Ana sayfa", bos = true) { ezOrtuKapat(); geriSayfa = Sayfa.VAKIT; seciliGun = LocalDate.now(); goster(Sayfa.VAKIT) },
            ezDugme(R.drawable.ez_paylas, "Paylaş", bos = true) {
                val m = "📖 ${k.ad}\n${k.alt}\n\nDoğruluk: %${s.dogruluk}\nDoğru kelime: ${s.dogru} · Hatalı: ${s.hatali}\nHatasız ${k.birim}: ${s.hatasizGrup} / ${s.grupNo.size}"
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, imzali(m)) }, "Sonucu paylaş"))
            }))
        ezOrtuAc(kaydirma(kolon)) { ezOrtuKapat() }
        if (ilk) {
            android.animation.ValueAnimator.ofFloat(0f, s.dogruluk / 100f).apply { duration = 900; addUpdateListener { halka.oran = it.animatedValue as Float }; start() }
            titret(60)
            if (hata.isEmpty() && s.tamam) kutla()
        } else halka.oran = s.dogruluk / 100f
    }

    /** Hatalar: her hata kendi kartında, ayetin içinde işaretli, sade açıklama ve "Doğrusu / Okuduğunuz" ile. filtre: 0 hepsi, 1 yanlış, 2 atlanan, 3 not */
    private fun ezHatalarEkrani(k: SonucKaynak, filtre: Int, hedefGrup: Int, kaydirY: Int = 0, geri: () -> Unit) {
        val s = k.hesapla()
        val turler = listOf(null, EzberHata.Tur.YANLIS, EzberHata.Tur.ATLANAN, EzberHata.Tur.NOT)
        val hata = s.gercekHatalar; val notlar = s.notlar
        val liste = s.hatalar.filter { turler[filtre] == null || it.tur == turler[filtre] }
        val dis = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dis.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0)
            addView(baslik("Hatalarınız", "${k.ad} · " + listOfNotNull(if (hata.isEmpty()) "hata yok" else "${hata.size} hata", if (notlar.isEmpty()) null else "${notlar.size} tecvid notu").joinToString(", "), geri = true))
        })
        val cipler = LinearLayout(this).apply { setPadding(dp(16), 0, dp(10), dp(10)) }
        listOf("Hepsi", "Yanlış", "Atlanan", "Tecvid notu").forEachIndexed { i, ad ->
            val n = if (i == 0) s.hatalar.size else s.hatalar.count { it.tur == turler[i] }
            if (i > 0 && n == 0) return@forEachIndexed
            val secili = i == filtre
            cipler.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(7), dp(12), dp(7))
                background = if (secili) yuvarlak(VURGU, dpf(15)) else yuvarlak(KART, dpf(15), dp(1), CIZGI)
                turler[i]?.let { t -> addView(View(this@MainActivity).apply { background = yuvarlak(ezTurRenk(t), dpf(4)) }, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) }) }
                addView(yazi("$ad $n", 13f, if (secili) VURGU_YAZI else YAZI, true))
                setOnClickListener { if (i != filtre) ezHatalarEkrani(k, i, -1, 0, geri) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
        }
        dis.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(cipler) })
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), dp(14)) }
        val sv = kaydirma(kap)
        if (liste.isEmpty()) kap.addView(yazi("Burada hata kalmadı.", 15f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30))
        var hedefKart: View? = null
        val karisanGosterildi = HashSet<Int>()
        fun ekle(bas: Int) {
            val son = minOf(liste.size, maxOf(bas + 40, if (hedefGrup >= 0) liste.indexOfLast { it.grup == hedefGrup } + 1 else 0))
            for (i in bas until son) {
                val e = liste[i]
                val v = ezHataKarti(k, s, e, if (e.tur != EzberHata.Tur.NOT && karisanGosterildi.add(e.grup)) k.karisan(e.grup) else null) {
                    // "Doğru okudum": liste aynı yerde yenilenir
                    k.dogruOkudum?.invoke(e); toast("Hatalardan çıkarıldı"); ezHatalarEkrani(k, filtre.let { f -> if (f > 0 && k.hesapla().hatalar.none { it.tur == turler[f] }) 0 else f }, -1, sv.scrollY, geri)
                }
                if (e.grup == hedefGrup && hedefKart == null) hedefKart = v
                kap.addView(v)
            }
            if (son < liste.size) {
                lateinit var d: View
                d = ezDugme(R.drawable.ez_liste, "Daha fazla göster (${liste.size - son})") { kap.removeView(d); ekle(son) }
                kap.addView(d)
            }
        }
        ekle(0)
        dis.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        val nolar = hata.map { it.grup }.distinct()
        if (nolar.isNotEmpty()) dis.addView(LinearLayout(this).apply {
            setPadding(dp(16), dp(12), dp(16), dp(14)); elevation = dpf(8)
            background = GradientDrawable().apply { setColor(if (tema.koyu) tema.menu else Color.WHITE); cornerRadii = floatArrayOf(dpf(20), dpf(20), dpf(20), dpf(20), 0f, 0f, 0f, 0f); if (!tema.koyu) setStroke(dp(1), CIZGI) }
            addView(ezDugme(R.drawable.ez_tekrar, if (k.birim != "âyet") "Bu bölümü tekrarla" else if (nolar.size == 1) "Bu âyeti tekrarla" else "Bu ${nolar.size} âyeti tekrarla", ana = true) {
                ezOrtuKapat(); k.tekrarla(nolar) }, LinearLayout.LayoutParams(-1, -2))
        })
        ezOrtuAc(dis) { EzberKayit.durdur(); medyaDurdur(); geri() }
        sv.post { hedefKart?.let { sv.scrollTo(0, (it.top - dp(4)).coerceAtLeast(0)) } ?: sv.scrollTo(0, kaydirY) }
    }

    private fun ezHataKarti(k: SonucKaynak, s: EzberSonuc, e: EzberHata, karisan: Pair<String, () -> Unit>?, dogruSay: () -> Unit): View {
        val renk = ezTurRenk(e.tur)
        val c = kart(14)
        c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(yazi("${s.grupNo[e.grup]}. ${k.birim}", 12f, if (tema.koyu) Color.parseColor("#1A1A1A") else Color.WHITE, true).apply { background = yuvarlak(renk, dpf(11)); setPadding(dp(10), dp(4), dp(10), dp(4)) },
                LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(9) })
            addView(yazi(e.baslik, 15.5f, renk, true).apply { typeface = yaziKalin }, LinearLayout.LayoutParams(0, -2, 1f))
        })
        // Uzun ayette yalnız hatanın çevresi gösterilir
        val r = s.grupKelimeleri(e.grup)
        val uzun = r.last - r.first + 1 > 16
        val a = if (uzun) maxOf(r.first, e.kelime - 5) else r.first
        val b = if (uzun) minOf(r.last, maxOf(e.kelime, minOf(e.kelimeSon, e.kelime + 6)) + 5) else r.last
        val sb = SpannableStringBuilder()
        if (a > r.first) sb.append("… ")
        for (w in a..b) {
            val x = sb.length; sb.append(s.kelimeler[w])
            if (w in e.kelime..e.kelimeSon) sb.setSpan(EzberIsaret(renk, dpf(7)), x, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.append(" ")
        }
        if (b < r.last) sb.append("…")
        c.addView(TextView(this).apply {
            text = sb; typeface = ezYazi; textSize = 23f; setTextColor(YAZI); gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(6), 1f)
        }, lp(ust = 8, alt = 6))
        c.addView(yazi(e.aciklama, 13.5f, YAZI).apply { typeface = yaziNormal })
        if (e.dogru.isNotEmpty() && e.okunan.isNotEmpty()) {
            fun kutu(ad: String, m: String, kr: Int, yaziRengi: Int) = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(7), dp(6), dp(8))
                background = yuvarlak(saydam(kr, 0x14), dpf(13), dp(1), saydam(kr, 0x55))
                addView(yazi(ad, 11.5f, kr, true).apply { gravity = Gravity.CENTER })
                val arapca = m.any { it in '\u0621'..'\u06FF' }
                addView(TextView(this@MainActivity).apply {
                    text = m; gravity = Gravity.CENTER; setTextColor(yaziRengi); includeFontPadding = arapca
                    if (arapca) { typeface = ezYazi; textSize = 21f; textDirection = View.TEXT_DIRECTION_RTL } else { typeface = yaziKalin; textSize = 14.5f }
                }, lp(ust = if (arapca) 0 else 6))
            }
            c.addView(ezCift(kutu("Doğrusu", e.dogru, EZ_DOGRU, YAZI), kutu("Okuduğunuz", e.okunan, renk, renk)), lp(ust = 9))
        }
        karisan?.let { (m, ac) ->
            c.addView(yazi("$m ›", 13f, VURGU, true).apply { setPadding(dp(10), dp(8), dp(10), dp(8)); background = yuvarlak(saydam(VURGU, 0x14), dpf(10)); setOnClickListener { ac() } }, lp(ust = 9))
        }
        val alt = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        // Dar ekranda ya da büyük yazıda üç düğme yan yana sığmaz: simge üstte, yazı altta
        val dar = resources.configuration.let { it.screenWidthDp / it.fontScale } < 360f
        fun eylem(res: Int, m: String, tikla: () -> Unit) {
            alt.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(4))
                if (dar) orientation = LinearLayout.VERTICAL
                addView(ezIkon(res, VURGU), LinearLayout.LayoutParams(dp(17), dp(17)).apply { if (dar) bottomMargin = dp(3) else marginEnd = dp(4) })
                addView(yazi(m, if (dar) 12f else 12.5f, VURGU, true).apply { gravity = Gravity.CENTER }); contentDescription = m
                setOnClickListener { tikla() }
            }, if (dar) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(-2, -2))
            if (!dar) alt.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        }
        eylem(R.drawable.ez_ses, "Doğrusunu dinle") { EzberKayit.durdur(); k.dogruDinle(e) }
        k.kendiSes(e)?.let { p -> eylem(R.drawable.ez_cal, "Kendi sesiniz") { medyaDurdur(); sesCal(listOf(p)) } }
        if (k.dogruOkudum != null && e.tur != EzberHata.Tur.NOT) eylem(R.drawable.ez_tik, if (e.fazla) "Fazla okumadım" else "Doğru okudum") { dogruSay() }
        if (!dar && alt.childCount > 2) alt.removeViewAt(alt.childCount - 1)
        c.addView(alt, lp(ust = 6))
        return c
    }

    /** Kur'an ezberinin sonuç kaynağı */
    private fun ezKaynak(): SonucKaynak {
        val sure = ezberSure
        return SonucKaynak(Kuran.sureler[sure - 1].ad + " Sûresi",
            (if (ezGizli) "Ezberden okuma" else "Bakarak okuma") + if (ezSonModel) " · " + listOf("Tecvidsiz", "Tecvidli kolay", "Tecvidli zor")[ayar.ezberSeviye.coerceIn(0, 2)] else "",
            "âyet", "sûreyi", (ezOturumMs / 1000).toInt(), ezGizli, ezTekrarNolar != null,
            hesapla = { ezSonucHesapla() },
            dogruDinle = { e -> kelimeDinle(sure, ezberAyetler[e.grup].no, e.kelime - ezAyetBas[e.grup] + 1, e.kelimeSon - ezAyetBas[e.grup] + 1, Kuran.diyanetVar(this, sure, ezberAyetler[e.grup].no)) },
            kendiSes = { e -> if (e.fazla) ezFazlaSes.getOrNull(e.kelime) else kelimeSesi(e.kelime) },
            dogruOkudum = { e ->
                if (e.fazla) { ezFazla[e.kelime] = null; hataSayisiGuncelle() }
                else for (w in e.kelime..e.kelimeSon) { ezTecvidNot.getOrNull(w)?.let { l -> ezTecvidNot[w] = l.filter { n -> ezSayilan.getOrNull(w)?.contains(n) != true }.ifEmpty { null } }; ezSayilan[w] = null; ezDogruSay(w) }
            },
            karisan = { g -> ezKarisma.getOrNull(g)?.let { b -> "${Kuran.sureler[b.first - 1].ad} ${b.second}. âyetle karıştırmış olabilirsiniz" to { benzerGoster(sure, ezberAyetler[g].no, b.first, b.second) } } },
            tekrarla = { l -> ezTekrarNolar = l.map { ezberAyetler[it].no }.toSet(); ezBastanAc() },
            bastan = { ezTekrarNolar = null; ezBastanAc() },
            okumaSesi = ezKayitDir?.let { d -> { sesCal(EzberKayit.hepsi(d)) } })
    }

    private fun ezBastanAc() { tanimaDurdur(); ezSureDurumu = -1; ezberAyet = 0; ezberBaslaAyet = 0; goster(Sayfa.EZBER_CALIS) }

    private fun ezSonucHesapla() = EzberSonuc.hesapla(ezKelime, ezAyetIdx, ezberAyetler.map { it.no }, ezDurum, ezSonModel,
        notlar = { ezTecvidNot.getOrNull(it).orEmpty() }, sayilan = { ezSayilan.getOrNull(it) },
        fazla = { ezFazla.getOrNull(it)?.let { f -> if (ezSonModel) KuranHakem.ar(f) else f } }, okunan = { ezOkunanYazi(it) })

    /** Hatalı kelimede duyulan: Kur'an modelinin duyduğu sesler yakındaki bir kelimeyle birebir uyuyorsa o kelime, yoksa duyulan harfler */
    private fun ezOkunanYazi(w: Int): String? {
        val o = ezOkunan.getOrNull(w) ?: return null
        if (!ezSonModel) return o
        val h = KuranHakem.iskelet(o)
        if (h.length >= 2) for (u in 1..30) for (x in intArrayOf(w - u, w + u)) {
            if (x !in ezKelime.indices || Ezber.normal(ezKelime[x]) == Ezber.normal(ezKelime[w])) continue
            if (ezSesDizisi(x)?.let { KuranHakem.iskelet(it) == h } == true) return EzberSonuc.sade(ezKelime[x])
        }
        return KuranHakem.ar(o)
    }

    /** Kelimenin beklenen okunuşu (model yazısıyla) */
    private fun ezSesDizisi(w: Int): String? = runCatching {
        if (ezModelRefSure != ezberSure) return null
        val a = ezAyetIdx[w]; val ref = ezModelRef?.get(ezberAyetler[a].no) ?: return null
        val es = ezEsle.getOrPut(ref.ayet) { KuranHakem.kelimeEsle((ezAyetBas[a]..ezAyetSon[a]).map { ezKelime[it] }, ref.kelimeler) }
        val r = es[w - ezAyetBas[a]]
        ref.ph.substring(ref.aralik[r[0]][0], ref.aralik[r[1]][1])
    }.getOrNull()

    /** Okuma bitti (sûre sonuna gelindi ya da "Bitir" denildi): kaydı tutar, kontrol ekranını ve ardından sonucu gösterir */
    private fun ezSonucAc() {
        if (dinliyor) tanimaDurdur()
        val s = ezSonucHesapla()
        if (s.degerlendirilen == 0) { toast("Henüz okunan kelime yok"); return }
        if (s.degerlendirilen != ezKayitliDeger) {
            ezKayitliDeger = s.degerlendirilen
            Ezber.oturumKaydet(this, Ezber.Oturum(ezberSure, LocalDate.now().toString(), (ezOturumMs / 1000).toInt(), s.dogruluk, s.degerlendirilen))
        }
        val k = ezKaynak()
        ezKontrolGoster(k, ezSonModel) { ezSonucGoster(k, true) }
    }

    /** Mikrofon durdurulunca, okunmuş kelime varsa "Bitir ve sonucu gör" çıkar */
    private fun ezBitirGuncelle() { ezBitirBtn?.visibility = if (!dinliyor && ezDurum.any { it in 1..3 }) View.VISIBLE else View.GONE }

    /** ✗ düğmesi: okuma sürerken de o ana kadarki hatalar */
    private fun hatalarGoster() {
        if (dinliyor) tanimaDurdur()
        if (ezSonucHesapla().hatalar.isEmpty()) { toast("Henüz hata yok"); return }
        ezHatalarEkrani(ezKaynak(), 0, -1) { ezOrtuKapat() }
    }

    private fun sureBitti() = ezSonucAc()

    /** Namaz duası okuması bitti: okunan bölümlerin sonucu */
    private fun duaSonucAc(d: DuaEzber.Dua) {
        val bolumler = duaDilim.keys.sorted()
        if (bolumler.isEmpty()) return
        val kel = ArrayList<String>(); val grup = ArrayList<Int>(); val dur = ArrayList<Int>(); val ok = ArrayList<String?>()
        d.parcalar.forEachIndexed { p, x ->
            Ezber.kelimeler(x.arapca).forEachIndexed { i, w -> kel.add(w); grup.add(p); dur.add(duaDilim[p]?.getOrNull(i) ?: 0); ok.add(duaDilimOkunan[p]?.getOrNull(i)) }
        }
        val s = EzberSonuc.hesapla(kel, grup.toIntArray(), d.parcalar.indices.map { it + 1 }, dur.toIntArray(), false, { emptyList() }, { null }, { null }, { ok[it] })
        if (s.degerlendirilen == 0) return
        val k = SonucKaynak(d.ad, if (duaGizli) "Ezberden okuma" else "Bakarak okuma", "bölüm", "duayı", ((System.currentTimeMillis() - duaBasMs) / 1000).toInt(), duaGizli, false,
            hesapla = { s },
            dogruDinle = { e -> seslendirArapca(kel.subList(e.kelime, e.kelimeSon + 1).joinToString(" "), null) },
            kendiSes = { null }, dogruOkudum = null, karisan = { null },
            tekrarla = { l -> duaParca = l.first(); duaDurum = IntArray(0); goster(Sayfa.DUA_EZBER) },
            bastan = { duaParca = 0; duaDurum = IntArray(0); goster(Sayfa.DUA_EZBER) })
        ezKontrolGoster(k, false) { ezSonucGoster(k, true) }
    }

    // ---- Ses tanıma (sürekli dinleme)
    private fun dinlemeBaslat() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 5); return
        }
        val modelle = KuranModel.kullan(this) && !ezModelBozuk
        if (!modelle && !android.speech.SpeechRecognizer.isRecognitionAvailable(this) && googleTanimaServisi() == null && !cihazUstuMumkun()) {
            toast("Telefonunuzda ses tanıma hizmeti yok (Google uygulaması gerekli)"); return
        }
        if (ezKelime.isEmpty()) return
        if (ezImlec >= ezKelime.size) { ezSifirla(); (ezScroll?.parent as? LinearLayout)?.let { ezberCiz(it) } }
        medyaDurdur()
        dinliyor = true
        ezHataDenemesi = 0
        ezBaslangic = System.currentTimeMillis(); ezDinlemeBas = ezBaslangic
        ezSayacTv?.visibility = View.VISIBLE; ezBitirGuncelle()
        handler.post(ezSayac)
        mikDugme?.text = "■"
        if (modelle) modelAc() else tanimaAc()
    }

    private fun pencere(okunan: Int = 0) = ezKelime.subList(ezImlec, minOf(ezKelime.size, ezImlec + maxOf(60, okunan + 25))).joinToString(" ")

    /** Sure başındaysa Eûzü/besmeleyi ayıkla */
    private fun ezTemiz(m: String) = if (ezImlec == 0) Ezber.basTemizle(m, ezberSure) else m

    private fun kismiIsle() {
        val k = ezKismi ?: return
        ezKismi = null
        if (ezDurum.size == ezKelime.size && ezImlec + k.son <= ezKelime.size && k.son > 0) { ezSonModel = false; ezIslendi(k) }
    }

    /** Yüklü Google ses tanıma hizmeti (varsayılan hizmet başka bir üreticininki olsa da Arapça için Google tercih edilir) */
    private fun googleTanimaServisi(): android.content.ComponentName? {
        if (googleTanimaArandi) return googleTanima
        googleTanimaArandi = true
        val l = runCatching { packageManager.queryIntentServices(Intent(android.speech.RecognitionService.SERVICE_INTERFACE), 0) }.getOrNull().orEmpty()
        val s = l.firstOrNull { it.serviceInfo?.packageName == "com.google.android.googlequicksearchbox" }
            ?: l.firstOrNull { it.serviceInfo?.packageName == "com.google.android.tts" }
            ?: l.firstOrNull { it.serviceInfo?.packageName?.startsWith("com.google.") == true }
        googleTanima = s?.serviceInfo?.let { android.content.ComponentName(it.packageName, it.name) }
        return googleTanima
    }

    /** Telefondaki (internetsiz) tanıyıcı kullanılabilir mi */
    private fun cihazUstuMumkun() = Build.VERSION.SDK_INT >= 33 && !ezCihazUstuYok &&
        runCatching { android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this) }.getOrDefault(false)

    private fun tanimaOlustur(): android.speech.SpeechRecognizer {
        if (Build.VERSION.SDK_INT >= 33 && ezCihazUstu && cihazUstuMumkun())
            runCatching { return android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(this) }
        ezCihazUstu = false
        return googleTanimaServisi()?.let { runCatching { android.speech.SpeechRecognizer.createSpeechRecognizer(this, it) }.getOrNull() }
            ?: android.speech.SpeechRecognizer.createSpeechRecognizer(this)
    }

    private fun tanimaAc() {
        if (!dinliyor) return
        ezKismi = null
        ezYeniOturum = true
        ezOturumImlec = ezImlec
        tanima?.let { runCatching { it.destroy() } }
        val t = runCatching { tanimaOlustur() }.getOrElse { toast("Ses tanıma başlatılamadı"); tanimaDurdur(); return }
        tanima = t
        // Android 13+: tek oturumda kesintisiz dinleme (duraklamalarda kapanıp açılmaz, kelime kaçmaz)
        val bolumlu = Build.VERSION.SDK_INT >= 33
        t.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(r: Float) { mikDugme?.let { val o = 1.04f + (r.coerceIn(0f, 10f) / 70f); it.scaleX = o; it.scaleY = o } }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(e: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) {
                if (tanima !== t || !dinliyor) return
                val m = p?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                ezHataDenemesi = 0
                ezberCanliTv?.text = m
                val mt = ezTemiz(m)
                val yeni = Ezber.karsilastir(pencere(Ezber.kelimeler(mt).size), mt, false)
                // açılan kelimeler geri kapanmasın: oturumdaki en ileri sonucu tut
                val onceki = ezKismi
                if (onceki == null || yeni.son >= onceki.son) ezKismi = yeni
                val kars = ezKismi ?: return
                val d = if (ezYeniOturum) Ezber.basKayipAyikla(kars.durumlar, kars.son) else kars.durumlar
                val g = HashMap<Int, Int>()
                for (k in 0 until kars.son) g[ezImlec + k] = d[k]
                ezBoya(g)
                if (kars.son > 0) ezKaydir(ezImlec + kars.son - 1)
            }
            /** Kesinleşen sonucu işler: en çok doğru kelimeyi veren aday ya da canlı sonuç */
            fun sonucIsle(p: Bundle?) {
                val adaylar = p?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
                fun puan(k: Karsilastirma) = k.durumlar.take(k.son).count { it == 1 }
                val en = adaylar.map { ezTemiz(it) }.map { Ezber.karsilastir(pencere(Ezber.kelimeler(it).size), it, false) }
                    .maxWithOrNull(compareBy<Karsilastirma>({ puan(it) }, { it.son }))
                val kismi = ezKismi; ezKismi = null
                // en ileri giden sonucu işle; eşitse daha çok doğru kelimesi olanı
                val sec = listOfNotNull(en, kismi).maxWithOrNull(compareBy<Karsilastirma>({ it.son }, { puan(it) }))
                if (sec != null) { ezSonModel = false; ezIslendi(sec) }
                if (adaylar.isNotEmpty()) ezHataDenemesi = 0
                ezberCanliTv?.text = ""
            }
            override fun onResults(p: Bundle?) {
                if (tanima !== t) return
                sonucIsle(p)
                if (dinliyor && ezImlec < ezKelime.size) tanimaAc() else if (ezImlec >= ezKelime.size) sureBitti()
            }
            override fun onSegmentResults(p: Bundle) {
                if (tanima !== t || !dinliyor) return
                sonucIsle(p)
                if (ezImlec >= ezKelime.size) { sureBitti(); return }
                // ipuçları oturum başında verilir; çok ilerlendiyse bu duraklamada oturumu tazele
                if (ezImlec - ezOturumImlec > 80) tanimaAc()
            }
            override fun onEndOfSegmentedSession() {
                if (tanima !== t || !dinliyor) return
                kismiIsle()
                if (ezImlec >= ezKelime.size) sureBitti() else tanimaAc()
            }
            override fun onError(e: Int) {
                if (tanima !== t || !dinliyor) return
                kismiIsle()
                if (ezImlec >= ezKelime.size) { sureBitti(); return }
                fun tekrarDene(ms: Long) = handler.postDelayed({ if (dinliyor && tanima === t) tanimaAc() }, ms)
                when (e) {
                    android.speech.SpeechRecognizer.ERROR_NO_MATCH, android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> tanimaAc()
                    android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY, android.speech.SpeechRecognizer.ERROR_CLIENT -> tekrarDene(400)
                    // Telefonda Arapça paket yoksa Google'ın internetli tanımasına dön
                    android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                        if (ezCihazUstu) { ezCihazUstu = false; ezCihazUstuYok = true; tekrarDene(300) }
                        else { tanimaDurdur(); toast("Ses tanıma hizmeti Arapçayı desteklemiyor. Google uygulamasını güncelleyin.") }
                    }
                    else -> {
                        val ag = e == android.speech.SpeechRecognizer.ERROR_NETWORK || e == android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == android.speech.SpeechRecognizer.ERROR_SERVER || e == android.speech.SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                        val gecici = ag || e == android.speech.SpeechRecognizer.ERROR_TOO_MANY_REQUESTS || e == android.speech.SpeechRecognizer.ERROR_AUDIO
                        when {
                            // İnternet sorununda telefondaki Arapça tanıyıcıya geç
                            ag && !ezCihazUstu && cihazUstuMumkun() -> { ezCihazUstu = true; ezHataDenemesi = 0; tekrarDene(300) }
                            gecici && ezHataDenemesi < 3 -> { ezHataDenemesi++; tekrarDene(500L shl (ezHataDenemesi - 1)) }
                            else -> {
                                tanimaDurdur()
                                toast(when {
                                    ag -> "İnternet bağlantısı gerekli"
                                    e == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli"
                                    e == android.speech.SpeechRecognizer.ERROR_AUDIO -> "Mikrofon kullanılamıyor. Başka bir uygulama kullanıyor olabilir."
                                    else -> "Ses tanıma hatası ($e). Mikrofona tekrar basın."
                                })
                            }
                        }
                    }
                }
            }
        })
        val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000)
            putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000)
            if (ezCihazUstu) putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            if (bolumlu) {
                // Oturum en az 10 dakika sürer; sonuçlar duraklamalarda parça parça gelir
                putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 600_000)
                putExtra(android.speech.RecognizerIntent.EXTRA_SEGMENTED_SESSION, android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS)
            } else putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000)
            // Tanıyıcıya okunacak ayetleri ipucu olarak ver (Android 13+); sure başında Eûzü ve besmele de
            val sira = ezKelime.subList(ezImlec.coerceIn(0, ezKelime.size), minOf(ezKelime.size, ezImlec + if (bolumlu) 100 else 40))
            val bas = if (ezImlec == 0) Ezber.kelimeler("أعوذ بالله من الشيطان الرجيم" + (if (ezberSure != 1 && ezberSure != 9) " " + Ezber.BESMELE_METIN else "")) else emptyList()
            putStringArrayListExtra("android.speech.extra.BIASING_STRINGS",
                if (bolumlu) Ezber.ipuclari(bas + sira, parca = 25, tek = 35, enFazla = 60) else Ezber.ipuclari(bas + sira))
        }
        runCatching { t.startListening(i) }.onFailure { toast("Ses tanıma başlatılamadı"); tanimaDurdur() }
    }

    /** Dokunulan noktadaki kelimenin sırası (yoksa null) */
    private fun ezDokunulanKelime(tv: TextView): Int? {
        val lay = tv.layout ?: return null
        if (ezBas.size != ezKelime.size || ezDurum.size != ezKelime.size) return null
        val satir = lay.getLineForVertical((ezDokunY - tv.totalPaddingTop + tv.scrollY).toInt())
        val ofs = lay.getOffsetForHorizontal(satir, ezDokunX - tv.totalPaddingLeft + tv.scrollX)
        val w = ezBas.indices.lastOrNull { ezBas[it] <= ofs } ?: return null
        return if (ofs <= ezBit[w]) w else null
    }

    /** Ses tanımanın yanlış işaretlediği kelimeyi kullanıcı doğru sayar */
    private fun ezDogruOkudumSor(w: Int) {
        val ok = when (ezDurum[w]) { 3 -> "atlandı"; 5 -> "duyulamadı"; else -> ezOkunan[w] ?: "?" }
        AlertDialog.Builder(this, diyalogTema()).setTitle(ezKelime[w])
            .setMessage("Ses tanıma bu kelimeyi \"$ok\" olarak algıladı. Doğru okuduysanız hata sayılmasın.")
            .setPositiveButton("Doğru okudum") { _, _ -> ezDogruSay(w) }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun ezDogruSay(w: Int) {
        if (w !in ezDurum.indices) return
        ezDurum[w] = 1
        val a = ezAyetIdx[w]
        if (ezDegerlendi[a] && ezAyetBas[a] >= 0) {
            val kel = ezAyetBas[a]..ezAyetSon[a]
            val temiz = kel.none { ezDurum[it] == 2 || ezDurum[it] == 3 || ezDurum[it] == 4 || ezDurum[it] == 5 }
            Ezber.hataDuzelt(this, ezberSure, ezberAyetler[a].no, ezKelime[w], ezHataKayitli[a], temiz && ezHataliSayildi[a], ezOnceki[a])
            if (temiz) ezHataliSayildi[a] = false
        }
        ezKirli = 0; ezGorunen.fill(-1); ezBoya(emptyMap()); hataSayisiGuncelle()
    }

    /** Kesinleşen tanıma sonucunu imlece işler, biten ayetleri değerlendirir. */
    private fun ezIslendi(k: Karsilastirma) {
        if (k.son <= 0) { ezBoya(emptyMap()); return }
        // yeni açılan dinlemenin baştaki duyulmayan kelimeleri hata sayılmaz
        val dur = if (ezYeniOturum) Ezber.basKayipAyikla(k.durumlar, k.son) else k.durumlar
        ezYeniOturum = false
        var hata = false
        for (x in 0 until k.son) {
            val i = ezImlec + x
            ezDurum[i] = dur[x]; ezOkunan[i] = k.eslesen.getOrNull(x)
            if (!ezSonModel && i < ezSayilan.size) { ezSayilan[i] = null; if (i < ezTecvidNot.size) ezTecvidNot[i] = null }
            if (ezDurum[i] == 2 || ezDurum[i] == 3 || ezFazla.getOrNull(i) != null) hata = true
        }
        ezImlec += k.son
        // tamamlanan ayetler
        val bitenSon = if (ezImlec < ezKelime.size) ezAyetIdx[ezImlec] - 1 else ezberAyetler.size - 1
        for (a in 0..bitenSon) {
            if (ezDegerlendi[a] || ezAyetSon[a] < 0 || ezAyetSon[a] >= ezImlec) continue
            ezDegerlendi[a] = true
            val kel = ezAyetBas[a]..ezAyetSon[a]
            if (kel.any { ezDurum[it] == 4 }) continue
            val no = ezberAyetler[a].no
            val hatali = kel.any { ezDurum[it] == 2 || ezDurum[it] == 3 || ezFazla.getOrNull(it) != null }
            if (hatali && ezGizli && !ezGozAtildi[a]) ezKarismaBak(a)
            val duyulmadi = kel.any { ezDurum[it] == 5 }
            if (ezGizli) kel.filter { ezDurum[it] == 2 || ezDurum[it] == 3 }.forEach { Ezber.hataKaydet(this, ezberSure, no, ezKelime[it]) }
            ezHataKayitli[a] = ezGizli
            when {
                !ezGizli || ezGozAtildi[a] -> Ezber.calisildi(this, ezberSure, no)   // bakarak okuma ezber sayılmaz
                hatali -> {
                    ezOnceki[a] = Ezber.tekrarDurumu(this, ezberSure, no); ezHataliSayildi[a] = true
                    Ezber.hataliOkundu(this, ezberSure, no)
                }
                duyulmadi -> Ezber.calisildi(this, ezberSure, no)   // duyulmayan kelime varken ezber sayılmaz, hata da sayılmaz
                else -> Ezber.dogruOkundu(this, ezberSure, no)
            }
        }
        if (ezImlec < ezKelime.size) ezberAyet = ezAyetIdx[ezImlec]
        ezBoya(emptyMap()); hataSayisiGuncelle(); ezKaydir(ezImlec - 1)
        if (hata) ezUyar()
    }

    /** Hatalı kelimede (ayarlara göre) titreşim ve kısa uyarı sesi */
    private fun ezUyar() {
        if (Ezber.hataTitresim(this)) runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
            else getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (Ezber.hataSesi(this)) runCatching {
            val t = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 45)
            t.startTone(android.media.ToneGenerator.TONE_PROP_NACK, 180)
            Handler(Looper.getMainLooper()).postDelayed({ runCatching { t.release() } }, 500)
        }
    }

    /** Hatalı okunan ayetin, duyulana göre benzer (müteşabih) bir ayetle karıştırılıp karıştırılmadığına bakar */
    private fun ezKarismaBak(a: Int) {
        val s = ezberSure; val no = ezberAyetler[a].no
        val adaylar = Ezber.benzerler(this, s, no)
        if (adaylar.isEmpty()) return
        val model = ezSonModel
        val kel = ezAyetBas[a]..ezAyetSon[a]
        val duy = kel.mapNotNull { if (ezDurum[it] == 3) null else ezOkunan[it] }.toMutableList()
        kel.forEach { w -> ezFazla.getOrNull(w)?.let { duy.add(it) } }
        if (duy.isEmpty()) return
        val bek = (if (model) ezModelRef?.get(no)?.ph else Ezber.normal(ezberAyetler[a].metin)) ?: return
        val h = if (model) duy.joinToString("") else Ezber.normal(duy.joinToString(" "))
        val sira = ezModelSira
        Thread {
            val dA = KuranHakem.iskeletMesafe(bek, h)
            var en: Pair<Int, Int>? = null; var enD = Int.MAX_VALUE
            for ((s2, a2) in adaylar) {
                val t = runCatching {
                    if (model) Fonetik.sure(this, s2)?.get(a2)?.ph
                    else Ezber.sure(this, s2).firstOrNull { it.no == a2 }?.metin?.let { Ezber.normal(it) }
                }.getOrNull() ?: continue
                val d = KuranHakem.iskeletMesafe(t, h)
                if (d < enD) { enD = d; en = s2 to a2 }
            }
            val b = en ?: return@Thread
            if (enD + 2 > dA || enD * 3 > KuranHakem.iskelet(h).length) return@Thread
            runOnUiThread {
                if (sira != ezModelSira || a >= ezKarisma.size || ezberSure != s) return@runOnUiThread
                ezKarisma[a] = b
                Ezber.karismaKaydet(this, s, no, b.first, b.second)
                if (dinliyor) ezberCanliTv?.text = "${Kuran.sureler[b.first - 1].ad} ${b.second}. ayetle karıştırmış olabilirsiniz (✗ listesinde)"
                hataSayisiGuncelle()
            }
        }.start()
    }

    /** İki benzer ayeti alt alta gösterir; farklı kelimeler renkli */
    private fun benzerGoster(s1: Int, a1: Int, s2: Int, a2: Int) {
        Thread {
            val m1 = runCatching { Ezber.sure(this, s1).firstOrNull { it.no == a1 } }.getOrNull()
            val m2 = runCatching { Ezber.sure(this, s2).firstOrNull { it.no == a2 } }.getOrNull()
            runOnUiThread {
                if (m1 == null || m2 == null) { toast("Ayetler yüklenemedi. İnternet bağlantısını kontrol edin."); return@runOnUiThread }
                val k1 = Ezber.kelimeler(m1.metin); val k2 = Ezber.kelimeler(m2.metin)
                val o1 = Ezber.ortakKelimeler(k1, k2); val o2 = Ezber.ortakKelimeler(k2, k1)
                val kutu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
                fun ekle(s: Int, a: Int, k: List<String>, o: BooleanArray, renk: Int) {
                    kutu.addView(yazi("${Kuran.sureler[s - 1].ad} $a. ayet", 13.5f, renk, true), lp(ust = 10))
                    kutu.addView(TextView(this).apply {
                        text = SpannableStringBuilder().apply {
                            k.forEachIndexed { i, w ->
                                if (i > 0) append(" ")
                                val b = length; append(w)
                                if (!o[i]) setSpan(android.text.style.ForegroundColorSpan(renk), b, length, 0)
                            }
                        }
                        typeface = ezYazi; textSize = 24f; setTextColor(if (tema.koyu) Color.WHITE else Color.BLACK)
                        gravity = Gravity.END; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(0f, 1.3f)
                    }, lp(ust = 4))
                }
                ekle(s1, a1, k1, o1, Color.parseColor("#2E9E6A"))
                ekle(s2, a2, k2, o2, Color.parseColor("#E5484D"))
                kutu.addView(yazi("Renkli kelimeler iki ayette farklı olan yerlerdir.", 12f, YAZI2), lp(ust = 12))
                AlertDialog.Builder(this, diyalogTema()).setTitle("Benzer ayetler")
                    .setView(ScrollView(this).apply { addView(kutu) })
                    .setPositiveButton("Tamam", null).show()
            }
        }.start()
    }

    private fun kutla() {
        val kok = window.decorView as? FrameLayout ?: return
        var kv: KonfetiView? = null
        kv = KonfetiView(this) { kv?.let { kok.removeView(it) } }.apply { isClickable = false; isFocusable = false }
        kok.addView(kv, FrameLayout.LayoutParams(-1, -1))
        handler.postDelayed({ titret(40) }, 250); handler.postDelayed({ titret(40) }, 550)
    }

    private fun tanimaDurdur() {
        if (dinliyor && ezDinlemeBas > 0) { ezOturumMs += System.currentTimeMillis() - ezDinlemeBas; ezDinlemeBas = 0 }
        if (dinliyor) kismiIsle()
        ezKismi = null
        dinliyor = false
        handler.removeCallbacks(ezSayac)
        tanima?.let { runCatching { it.cancel(); it.destroy() } }
        tanima = null
        ezKayit?.durdur(); ezKayit = null
        ezSayacTv?.visibility = View.INVISIBLE; ezBitirGuncelle()
        ezberCanliTv?.text = ""
        mikDugme?.let { if (ezberMod != 2) it.text = "🎙︎"; it.animate().scaleX(1f).scaleY(1f).setDuration(200).start() }
        if (ezberMod != 2 && ezDurum.size == ezKelime.size && ezKelime.isNotEmpty() && ezberMetinTv != null) ezBoya(emptyMap())
    }

    // ---- Kur'an'a özel model ile dinleme (model indirildiyse ve açıksa)
    private var ezCozucu: KuranCozucu? = null
    private var ezKayit: KuranKayit? = null
    private var ezModelIsV: java.util.concurrent.ExecutorService? = null
    @Volatile private var ezModelSira = 0              // imleç atlayınca yoldaki sesler bırakılır
    private val ezParcaNo = java.util.concurrent.atomic.AtomicInteger()
    private val ezAraMesgul = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var ezSeviyeZaman = 0L
    private var ezModelRef: Map<Int, AyetRef>? = null
    private var ezModelRefSure = -1
    private val ezEsle = HashMap<Int, List<IntArray>>()   // ayet no → uygulama kelimesi → uthmani [ilk, son]
    private var ezTecvidNot = arrayOfNulls<List<OkumaNotu>>(0)
    private val ezTempo = ArrayList<Float>()
    private var ezModelBozuk = false
    @Volatile private var ezArtik = FloatArray(0)      // önceki parçadan eşleşmeden kalan ses (sonraki parçanın başına eklenir)

    private fun modelIs() = ezModelIsV ?: java.util.concurrent.Executors.newSingleThreadExecutor().also { ezModelIsV = it }

    private fun modelKapat() {
        tanimaDurdur()
        val c = ezCozucu; ezCozucu = null
        if (c != null) modelIs().execute { c.kapat() }
        ezModelRef = null; ezModelRefSure = -1; ezEsle.clear(); ezModelBozuk = false
    }

    private fun modelAc() {
        val uc = applicationContext; val sure = ezberSure
        ezberCanliTv?.text = "Kur'an'a özel model hazırlanıyor…"
        modelIs().execute {
            val coz = ezCozucu ?: KuranCozucu.ac(uc)
            val ref = if (coz != null) Fonetik.sure(uc, sure) else null
            runOnUiThread {
                if (ezCozucu == null) ezCozucu = coz else if (coz !== ezCozucu) coz?.let { c -> modelIs().execute { c.kapat() } }
                if (!dinliyor || ezberSure != sure || ezKayit != null || tanima != null) return@runOnUiThread
                if (coz == null || ref == null) {
                    ezModelBozuk = true
                    ezberCanliTv?.text = ""
                    toast("Kur'an'a özel model açılamadı, Google ses tanıma kullanılıyor")
                    tanimaAc(); return@runOnUiThread
                }
                if (ezModelRefSure != sure) { ezModelRef = ref; ezModelRefSure = sure; ezEsle.clear() }
                ezYeniOturum = true; ezArtik = FloatArray(0)
                val kayit = KuranKayit(
                    parcaHazir = { ses ->
                        val sira = ezModelSira; ezParcaNo.incrementAndGet()
                        modelIs().execute {
                            // önceki parçadan kalan ses başa eklenir; sonraki parça bu parça işlenince çözülür
                            val x = if (ezArtik.isNotEmpty() && sira == ezModelSira) ezArtik + ses else ses
                            val d = runCatching { coz.coz(x) }.getOrNull() ?: return@execute
                            val bitti = java.util.concurrent.CountDownLatch(1)
                            runOnUiThread { try { modelIsle(d, sira, x) } finally { bitti.countDown() } }
                            runCatching { bitti.await(3, java.util.concurrent.TimeUnit.SECONDS) }
                        }
                    },
                    seviye = { r ->
                        val t = SystemClock.uptimeMillis()
                        if (t - ezSeviyeZaman > 90) { ezSeviyeZaman = t; runOnUiThread { mikDugme?.let { val o = 1.04f + (r * 4f).coerceIn(0f, 0.15f); it.scaleX = o; it.scaleY = o } } }
                    },
                    ara = { ses ->
                        if (ezAraMesgul.compareAndSet(false, true)) {
                            val sira = ezModelSira; val no = ezParcaNo.get()
                            modelIs().execute {
                                val x = if (ezArtik.isNotEmpty() && sira == ezModelSira) ezArtik + ses else ses
                                val d = runCatching { coz.coz(x) }.getOrNull()
                                runOnUiThread { ezAraMesgul.set(false); if (d != null && sira == ezModelSira && no == ezParcaNo.get()) modelAra(d) }
                            }
                        }
                    })
                if (!kayit.baslat()) { tanimaDurdur(); toast("Mikrofon kullanılamıyor. Başka bir uygulama kullanıyor olabilir."); return@runOnUiThread }
                ezKayit = kayit
                ezberCanliTv?.text = "Kur'an'a özel dinleme açık"
            }
        }
    }

    /** Duyulan sesi imleçten başlayan ayetlerle karşılaştırıp uygulama kelimelerine çevirir. */
    private fun modelSonuc(d0: Duyulan, tempo: ArrayList<Float>?): KuranHakem.UygulamaSonucu? {
        if (ezDurum.size != ezKelime.size || ezImlec >= ezKelime.size || ezModelRefSure != ezberSure) return null
        val ref = ezModelRef ?: return null
        val d = if (ezImlec == 0) KuranHakem.girisAyikla(d0, ezberSure) else d0
        if (d.yazi.isEmpty()) return null
        val a0 = ezAyetIdx[ezImlec]
        val refler = ArrayList<AyetRef>(); val esle = ArrayList<List<IntArray>>()
        for (a in a0 until minOf(ezberAyetler.size, a0 + 12)) {
            val r = ref[ezberAyetler[a].no] ?: break
            if (ezAyetBas[a] < 0) break
            refler.add(r)
            esle.add(ezEsle.getOrPut(r.ayet) { KuranHakem.kelimeEsle((ezAyetBas[a]..ezAyetSon[a]).map { ezKelime[it] }, r.kelimeler) })
        }
        if (refler.isEmpty()) return null
        val x0 = ezImlec - ezAyetBas[a0]
        val ilk = esle[0].getOrNull(x0)?.get(0) ?: return null
        val p = KuranHakem.pencere(refler, ilk) ?: return null
        return KuranHakem.uygulamayaCevir(p, KuranHakem.degerlendir(p, d, tempo), esle, x0)
    }

    private fun modelIsle(d: Duyulan, sira: Int, ses: FloatArray) {
        if (sira != ezModelSira || ezImlec >= ezKelime.size) { ezArtik = FloatArray(0); return }
        val u = modelSonuc(d, ezTempo)
        ezArtik = artikSes(d, ses, u?.takeIf { it.son > 0 }?.bitis ?: -1f)
        if (u == null || u.son == 0) {
            if (dinliyor && d.yazi.length > 6 && ezArtik.isEmpty()) ezberCanliTv?.text = "Anlaşılamadı, kaldığınız yerden tekrar okuyun"
            ezBoya(emptyMap()); return
        }
        for (x in 0 until u.son) if (ezImlec + x < ezTecvidNot.size) ezTecvidNot[ezImlec + x] = u.notlar[x].ifEmpty { null }
        // Seviye: kelime doğru hatırlansa da tecvidli kolayda açık okuma hatası ve belirgin tecvid eksiği
        // (hiç yapılmayan gunne, çok kısa med…), tecvidli zorda her tecvid notu olan kelime hata sayılır
        val seviye = ayar.ezberSeviye
        fun sayilir(n: OkumaNotu) = seviye >= 2 || (seviye == 1 && n.kolay)
        for (x in 0 until u.son) {
            val l = if (u.durum[x] == 1) u.notlar[x].filter { sayilir(it) } else emptyList()
            if (ezImlec + x < ezSayilan.size) ezSayilan[ezImlec + x] = l.ifEmpty { null }
            if (l.isNotEmpty()) u.durum[x] = 2
        }
        val notSayisi = u.notlar.sumOf { it.size }
        val sayilan = u.notlar.sumOf { l -> l.count { sayilir(it) } }
        for ((x, g) in u.fazla) if (ezImlec + x < ezFazla.size) ezFazla[ezImlec + x] = g
        ezSonModel = true
        val bas0 = ezImlec
        ezIslendi(Karsilastirma(u.durum, emptyList(), -1, "", "", u.son, u.duyulan))
        sesSakla(bas0, u, ses)
        if (dinliyor) ezberCanliTv?.text = when {
            notSayisi == 0 -> ""
            sayilan == notSayisi -> "Okuma hatası: $notSayisi (kırmızı kelimelere dokunun)"
            sayilan > 0 -> "Okuma hatası: $sayilan · tecvid notu: ${notSayisi - sayilan} (kırmızı ve mor kelimelere dokunun)"
            else -> "Tecvid notu: $notSayisi (mor kelimelere dokunun)"
        }
        if (ezImlec >= ezKelime.size && dinliyor) sureBitti()
    }

    /**
     * Parçanın eşleşen son kelimeden sonra kalan sesi (kopmuş ayet sonu, yarım kelime) sonraki parçaya taşınır.
     * Hiç eşleşmeyen parça bütünüyle taşınır; en çok son 8 sn tutulur.
     */
    private fun artikSes(d: Duyulan, ses: FloatArray, bitis: Float): FloatArray {
        val t = if (bitis < 0f) 0f else bitis
        val sonra = d.yazi.indices.count { it < d.zaman.size && d.zaman[it] > t + 0.05f }
        if (sonra < 2) return FloatArray(0)
        val a = ((t - 0.05f).coerceAtLeast(0f) * Mel.SR).toInt().coerceIn(0, ses.size)
        val b = maxOf(a, ses.size - Mel.SR * 8)
        return ses.copyOfRange(b, ses.size)
    }

    /** Okunan sesi telefonda saklar ve kelimelerin sesteki yerini not eder (hatayı kendi sesinden dinlemek için) */
    private fun sesSakla(bas0: Int, u: KuranHakem.UygulamaSonucu, ses: FloatArray) {
        if (!EzberKayit.acik(this) || u.zamanlar.size < u.son || bas0 + u.son > ezSes.size) return
        val dir = ezKayitDir ?: EzberKayit.yeniOturum(this, ezberSure).also { ezKayitDir = it }
        val f = EzberKayit.parcaYaz(dir, ezKayitSira++, ses)
        for (x in 0 until u.son) {
            val w = bas0 + x; val z = u.zamanlar[x]
            if (z[0] < 0f || z[1] < z[0]) continue
            val p = SesParca(f, z[0], z[1]); ezSes[w] = p
            EzberKayit.kelimeYaz(dir, ezberAyetler[ezAyetIdx[w]].no, ezKelime[w], ezDurum[w], p)
            if (ezFazla[w] != null && x + 1 < u.son) {
                val z2 = u.zamanlar[x + 1]
                if (z2[0] > z[1]) ezFazlaSes[w] = SesParca(f, z[1], z2[0])
            }
        }
    }

    /** Kelimenin (atlandıysa çevresinin) kendi sesinden kaydı */
    private fun kelimeSesi(w: Int): SesParca? {
        ezSes.getOrNull(w)?.let { if (ezDurum[w] != 3) return it }
        val o = ezSes.getOrNull(w - 1); val s = ezSes.getOrNull(w + 1)
        return when {
            o != null && s != null && o.dosya == s.dosya -> SesParca(o.dosya, o.bas, s.bit)
            o != null -> o
            else -> s
        }
    }

    private fun sesCal(l: List<SesParca>) {
        if (l.isEmpty()) { toast("Bu yerin kaydı yok"); return }
        if (dinliyor) tanimaDurdur()
        EzberKayit.cal(l)
    }

    /** ▶ düğmesi: dokununca verilen kaydı çalar */
    private fun calDugmesi(p: () -> SesParca?): TextView = TextView(this).apply {
        text = "▶"; textSize = 16f; setTextColor(VURGU); setPadding(dp(4), dp(4), dp(10), dp(4))
        setOnClickListener { sesCal(listOfNotNull(p())) }
    }

    /** Okuma sürerken o ana kadarki sesle kelimeleri geçici olarak açar */
    private fun modelAra(d: Duyulan) {
        if (!dinliyor || ezKayit == null) return
        val u = modelSonuc(d, null) ?: return
        if (u.son == 0) return
        val dur = if (ezYeniOturum) Ezber.basKayipAyikla(u.durum, u.son) else u.durum
        val g = HashMap<Int, Int>()
        for (k in 0 until u.son) g[ezImlec + k] = dur[k]
        ezBoya(g); ezKaydir(ezImlec + u.son - 1)
    }

    /** Kelimenin tecvid notlarını (ve varsa hatasını) gösterir */
    private fun ezNotGoster(w: Int) {
        if (w !in ezDurum.indices) return
        val notlar = ezTecvidNot.getOrNull(w).orEmpty()
        val hatali = ezDurum[w] == 2 || ezDurum[w] == 3 || ezDurum[w] == 5
        val m = StringBuilder()
        if (hatali) m.append("Duyulan: ").append(when (ezDurum[w]) { 3 -> "atlandı"; 5 -> "duyulamadı"; else -> ezOkunan[w]?.let { "\u2068$it\u2069" } ?: "?" }).append("\n\n")
        notlar.forEach { m.append(if (it.agir) "✗ " else "• ").append(it.mesaj.replace("\n", "\n     ")).append("\n\n") }
        if (notlar.isNotEmpty()) m.append("\nNotlar Kur'an'a özel modelin tahminidir; bir hocaya danışarak kontrol edin.")
        val b = AlertDialog.Builder(this, diyalogTema()).setTitle(ezKelime[w]).setMessage(m.toString().trim())
        if (hatali) b.setPositiveButton("Doğru okudum") { _, _ -> ezDogruSay(w) }.setNegativeButton("Kapat", null)
        else b.setPositiveButton("Tamam", null)
        b.show()
    }

    // ---- Dinle & Tekrar ekranı: tam mushaf sayfası (kısa sûrede sûrenin tamamı), çalışılan ayet vurgulu
    private fun dinleCiz(alan: LinearLayout) {
        val a = ezberAyetler[ezberAyet]
        dinleAralik = null
        // Üstte (eski "Ayet aralığı" satırının yerinde): tekrar sayısı ve okuma hızı
        val ts = listOf(1, 3, 5, 10)
        val hz = listOf(0.5f, 0.75f, 1f); val hzAd = listOf("Yavaş 0.5×", "0.75×", "Normal")
        fun hizNo() = hz.indexOf(ayar.ezberHiz).let { if (it < 0) 2 else it }
        fun secDiyalog(baslik: String, l: List<String>, secili: Int, sec: (Int) -> Unit) {
            var d: AlertDialog? = null
            d = AlertDialog.Builder(this, diyalogTema()).setTitle(baslik)
                .setSingleChoiceItems(l.toTypedArray(), secili) { _, i -> d?.dismiss(); sec(i) }
                .setNegativeButton("Vazgeç", null).show()
        }
        // Tüm ayarlar tek satırda: okuma kipi (Sürekli / Ayet ayet), tekrar, hız, tecvid
        val hzKisa = listOf("Hız 0.5×", "Hız 0.75×", "Hız 1×")
        fun ayarCip(m: String, dolu: Boolean = false) = yazi(m, 12.5f, if (dolu) VURGU_YAZI else VURGU, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            background = if (dolu) yuvarlak(VURGU, dpf(14))
                else yuvarlak((VURGU and 0x00FFFFFF) or 0x1A000000, dpf(14), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
            setPadding(dp(4), dp(9), dp(4), dp(9))
        }
        val ayarSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun satiraEkle(v: View, agirlik: Float) = ayarSatir.addView(v, LinearLayout.LayoutParams(0, -2, agirlik).apply { marginStart = dp(3); marginEnd = dp(3) })
        satiraEkle(ayarCip(if (ayar.ezberSurekli) "Sürekli" else "Ayet ayet", true).apply {
            contentDescription = "Okuma: " + (if (ayar.ezberSurekli) "sürekli" else "ayet ayet") + ". Değiştirmek için dokunun"
            setOnClickListener { ayar.ezberSurekli = !ayar.ezberSurekli; ezberCiz(alan); toast(if (ayar.ezberSurekli) "Sürekli okuma: ayet bitince sıradakine geçer" else "Ayet ayet: ayet okununca durur") }
        }, 1.1f)
        satiraEkle(ayarCip("$ezberTekrar Tekrar").apply {
            contentDescription = "Tekrar sayısı: $ezberTekrar"
            setOnClickListener { secDiyalog("Tekrar sayısı", ts.map { "$it kez" }, ts.indexOf(ezberTekrar)) { ezberTekrar = ts[it]; ezberCiz(alan) } }
        }, 1.05f)
        satiraEkle(ayarCip(hzKisa[hizNo()]).apply {
            contentDescription = "Okuma hızı: ${hzAd[hizNo()]}"
            setOnClickListener {
                val bu = this
                secDiyalog("Okuma hızı", hzAd, hizNo()) { i ->
                    ayar.ezberHiz = hz[i]
                    medya?.let { mp -> runCatching { if (mp.isPlaying) mp.playbackParams = mp.playbackParams.setSpeed(hz[i]) } }
                    bu.text = hzKisa[i]
                }
            }
        }, 0.95f)
        satiraEkle(ayarCip(if (ayar.tecvidli) "Tecvidli" else "Düz metin").apply {
            contentDescription = (if (ayar.tecvidli) "Tecvidli metin" else "Düz metin") + ". Değiştirmek için dokunun"
            setOnClickListener { ayar.tecvidli = !ayar.tecvidli; ezberCiz(alan) }
        }, 1.15f)
        alan.addView(ayarSatir, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(13), 0, dp(13), dp(8)) })

        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), dp(20)) }

        // Gösterilecek ayetler: kısa sûrede (en çok 2 mushaf sayfası) hepsi, uzun sûrede çalışılan ayetin sayfası
        val sayfalar = ezberAyetler.map { ezSayfa[it.no] ?: 0 }
        val kisa = sayfalar.distinct().size <= 2
        val gosterilen = ezberAyetler.indices.filter { kisa || sayfalar[it] == sayfalar[ezberAyet] }
        val ilkS = gosterilen.minOf { sayfalar[it] }; val sonS = gosterilen.maxOf { sayfalar[it] }

        val c = kart(16)
        c.addView(yazi(Kuran.sureler[ezberSure - 1].ad + " Sûresi", 15f, VURGU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), VURGU); setPadding(dp(8), dp(6), dp(8), dp(6))
        }, lp(alt = 4))
        if (ilkS > 0) c.addView(yazi(if (ilkS == sonS) Mushaf.sayfaYazi(ilkS) else "${Mushaf.sayfaYazi(ilkS)}–${Mushaf.etiket(sonS)}", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 8))
        // Fâtiha ve Tevbe dışında sûre başında besmele
        if (ezberSure != 1 && ezberSure != 9 && ezberAyetler[gosterilen.first()].no == 1) {
            c.addView(TextView(this).apply {
                typeface = ezYazi; textSize = 25f; setTextColor(VURGU)
                textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.CENTER_HORIZONTAL
                text = Ezber.BESMELE_METIN
            }, lp(alt = 6))
        }
        val sayfaTv = TextView(this).apply {
            typeface = ezYazi; textSize = 27f; setTextColor(YAZI)
            textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.CENTER_HORIZONTAL; setLineSpacing(dpf(14), 1f)
            highlightColor = Color.TRANSPARENT
        }
        /** Sayfa metni: ayetler tek akışta; çalışılan ayet zeminli. Ayete dokununca o ayet seçilir, renkli harfe dokununca tecvid kuralı açılır. */
        fun metinKur(tecvid: Map<Int, String>?): SpannableStringBuilder {
            val sb = SpannableStringBuilder()
            for (i in gosterilen) {
                val ay = ezberAyetler[i]
                val bas = sb.length
                val isaretli = tecvid?.get(ay.no)
                if (isaretli != null) sb.append(Tecvid.duzMetneBoya(isaretli, ay.metin) { k ->
                    AlertDialog.Builder(this, diyalogTema()).setTitle(k.ad).setMessage(k.aciklama)
                        .setPositiveButton("Tamam", null).setNeutralButton("Tüm kurallar") { _, _ -> mahrecSekme = 1; altSayfa(Sayfa.MAHREC) }.show()
                }) else sb.append(ay.metin)
                val son = sb.length
                sb.append("  "); val m = sb.length; sb.append("○"); sb.setSpan(AyetSpan(ay.no, VURGU), m, sb.length, 0)
                if (i == ezberAyet) {
                    sb.setSpan(android.text.style.BackgroundColorSpan((VURGU and 0x00FFFFFF) or 0x24000000), bas, son, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    dinleAralik = bas until son
                }
                // Tecvid dokunuşları önce eklendiği için renkli harfte kural açılır; metnin geri kalanında ayet seçilir
                sb.setSpan(object : android.text.style.ClickableSpan() {
                    override fun onClick(v: View) { if (ezberAyet != i) ayeteGec(alan, i) }
                    override fun updateDrawState(ds: android.text.TextPaint) {}
                }, bas, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.append("  ")
            }
            return sb
        }
        val onbellekTecvid = if (ayar.tecvidli && ezTecvidSure == ezberSure) ezTecvidOn else null
        sayfaTv.text = metinKur(onbellekTecvid)
        sayfaTv.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        dinleTv = sayfaTv; dinleSpan = null
        c.addView(sayfaTv)
        if (ayar.tecvidli && onbellekTecvid != null) c.addView(yazi("Renkli harflere dokunun: tecvid kuralını görün", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        else if (ayar.tecvidli) {
            val sureNo = ezberSure; val ayetNo = a.no; val uc = applicationContext
            val tecvidBilgi = yazi(if (Tecvid.hazir(this, sureNo)) "" else "Tecvidli metin yükleniyor…", 12f, YAZI2).apply { gravity = Gravity.CENTER }
            c.addView(tecvidBilgi, lp(ust = 6))
            Thread {
                val m = Tecvid.sure(uc, sureNo)
                runOnUiThread {
                    if (ezberSure != sureNo || ezberAyetler.getOrNull(ezberAyet)?.no != ayetNo || !ayar.tecvidli || dinleTv !== sayfaTv) return@runOnUiThread
                    if (m == null) { tecvidBilgi.text = "Tecvidli metin için internet gerekli"; return@runOnUiThread }
                    ezTecvidSure = sureNo; ezTecvidOn = m
                    dinleVurguTemizle()
                    sayfaTv.text = metinKur(m)
                    sayfaTv.movementMethod = android.text.method.LinkMovementMethod.getInstance()
                    tecvidBilgi.text = "Renkli harflere dokunun: tecvid kuralını görün"
                }
            }.start()
        }
        ic.addView(c)
        // Meal: varsayılan kapalı; açılınca çalışılan ayetin meali sayfanın altında görünür
        if (ayar.ezberMeal && a.meal.isNotEmpty()) ic.addView(kart(14).apply {
            addView(yazi("${ezberSure}:${a.no} meali", 12.5f, VURGU, true))
            addView(yazi(a.meal, 13.5f, YAZI2), lp(ust = 6))
        })
        ic.addView(kart(14).apply {
            addView(anahtar("Meali göster", "Çalışılan ayetin Türkçe meali sayfanın altında görünür", ayar.ezberMeal) { ayar.ezberMeal = it; ezberCiz(alan) })
        })
        ic.addView(yazi((if (ayar.ezberSurekli) "Sürekli okuma: her ayet $ezberTekrar kez okunur, sonra sıradaki ayete geçilir." else "Ayeti $ezberTekrar kez dinleyin, sonra \"Ezberden Oku\" ile kendiniz okuyun.") +
            " Bir ayete dokununca hafız o ayetten okumaya başlar.", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))

        mikDugme = yazi(if (medya != null) "■" else "▶", 34f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#5BE3A0"), VURGU)).apply { shape = GradientDrawable.OVAL }
            elevation = dpf(8)
            setOnClickListener { if (medya != null) { medyaDurdur(); text = "▶" } else { tekrarKalan = ezberTekrar; ezberSesCal(alan) } }
        }
        val sc = kaydirma(ic)
        alan.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
        // Çalışılan ayet ekranda görünsün
        sayfaTv.post { dinleAralik?.let { r -> gorunureKaydir(sayfaTv, r.first) } }

        // Alt çubuk (sabit): önceki/sonraki ayet, hafız seçimi ve başlat düğmesi
        val altBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(tema.alt, (tema.alt and 0x00FFFFFF) or 0xE6000000.toInt(), tema.alt and 0x00FFFFFF))
        }
        val solB = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yuvarlakIkon("‹") { if (ezberAyet > 0) ayeteGec(alan, ezberAyet - 1) }, LinearLayout.LayoutParams(dp(38), dp(38)))
        nav.addView(yazi("${ezberSure}:${a.no}  ·  Ayet ${ezberAyet + 1} / ${ezberAyetler.size}", 14f, YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yuvarlakIkon("›") { if (ezberAyet < ezberAyetler.size - 1) ayeteGec(alan, ezberAyet + 1) }, LinearLayout.LayoutParams(dp(38), dp(38)))
        solB.addView(nav, LinearLayout.LayoutParams(-1, -2))
        // Hafız seçimi: dokununca hafız listesi açılır
        solB.addView(yazi("🎙︎  ${hafizAdi()}  ⌄", 14f, VURGU, true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1A000000, dpf(16), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            contentDescription = "Hafız seç"
            setOnClickListener { medyaDurdur(); hafizSec { ezberCiz(alan) } }
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        altBar.addView(solB, LinearLayout.LayoutParams(0, -2, 1f))
        altBar.addView(mikDugme, LinearLayout.LayoutParams(dp(76), dp(76)).apply { marginStart = dp(12) })
        alan.addView(altBar, LinearLayout.LayoutParams(-1, -2))
    }

    private var ezTecvidSure = 0
    private var ezTecvidOn: Map<Int, String>? = null

    /** Dinle & Tekrar: başka ayete geç ve hafız o ayeti hemen okumaya başlasın */
    private fun ayeteGec(alan: LinearLayout, i: Int) {
        medyaDurdur()
        ezberAyet = i.coerceIn(0, ezberAyetler.size - 1)
        ezberCiz(alan)
        tekrarKalan = ezberTekrar; ezberSesCal(alan)
    }

    private var mahrecSekme = 0

    // ------------------------------------------------------------------ namaz rehberi
    private var namazSecim = -1      // -1 menü, 0..5 namaz, 10 abdest, 11 esaslar, 12 sûreler
    private var namazBolum = 0
    private var namazAdim = 0          // adım adım rehberde şu anki adım (0'dan başlar)
    private val namazPref get() = getSharedPreferences("namaz_rehberi", MODE_PRIVATE)
    /** Namaz rehberi yalnız seçili cinsiyetin anlatımını gösterir. */
    private val namazKadin: Boolean get() = ayar.cinsiyet == 2

    private fun namazSayfasi(): View {
        val k = kolon()
        when (namazSecim) {
            -1 -> namazMenu(k)
            in 0..5 -> namazDetay(k, NamazRehberi.NAMAZLAR[namazSecim])
            10 -> abdestSayfasi(k)
            11 -> esaslarSayfasi(k)
            12 -> surelerSayfasi(k)
        }
        return kaydirma(k)
    }

    // ---- Kadınlara özel takvim (yalnız kadın cinsiyeti seçiliyse görünür) ----
    private var takvimFormu = false
    private var takvimHayiz = 7
    private var takvimTemiz = AdetTakvimi.TEMIZ_VARSAYILAN
    private var takvimBaslangic: LocalDate? = null

    private fun kadinTakvimSayfasi(): View {
        val k = kolon()
        val a = AdetTakvimi.ayar(this)
        val kurulum = !a.kuruldu || takvimFormu
        k.addView(baslik("Kadınlara Özel Takvim", if (kurulum) "İlk kurulum" else "Adet takvimi", geri = true))
        if (kurulum) kadinKurulum(k, a) else kadinDurum(k, a)
        return kaydirma(k)
    }

    private fun kadinKurulum(k: LinearLayout, a: AdetTakvimi.Ayar) {
        k.addView(kart(14).apply {
            addView(yazi("Takvimi size göre ayarlayalım", 17f, YAZI, true))
            addView(yazi("Hesap Hanefî ölçüleriyle yapılır: hayız en az 3, en çok 10 gün; iki hayız arasında en az 15 gün temizlik. Âdetiniz kayıtlarınızdan zamanla öğrenilir.", 13.5f, YAZI2).apply { setLineSpacing(0f, 1.2f) }, lp(ust = 6))
            addView(yazi("Kayıtlarınız yalnız bu cihazda tutulur; hesabınıza, buluta ya da yedeğe gönderilmez.", 12.5f, YAZI2).apply { setLineSpacing(0f, 1.2f) }, lp(ust = 8))
        }, lp(alt = 12))
        k.addView(kadinAdim(1, "Son âdetiniz kaç gün sürdü?", "Gün", takvimHayiz, AdetTakvimi.HAYIZ_MIN, AdetTakvimi.HAYIZ_MAX) { takvimHayiz = it; goster(Sayfa.KADIN_TAKVIM) }, lp(alt = 10))
        k.addView(kadinAdim(2, "İki âdet arasında kaç gün temiz kalıyorsunuz?", "Gün", takvimTemiz, AdetTakvimi.TEMIZ_MIN, 60) { takvimTemiz = it; goster(Sayfa.KADIN_TAKVIM) }, lp(alt = 10))
        val tarih = takvimBaslangic
        k.addView(kart(14).apply {
            addView(yazi("3  Son âdetiniz ne zaman başladı?", 15f, YAZI, true))
            addView(LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(yazi(tarih?.let { "${it.dayOfMonth} ${Takvim.AYLAR[it.monthValue - 1]} ${it.year}" } ?: "İsteğe bağlı", 15f, if (tarih == null) YAZI2 else YAZI), LinearLayout.LayoutParams(0, -2, 1f))
                addView(yazi("Seç", 14f, VURGU_YAZI, true).apply {
                    gravity = Gravity.CENTER; setPadding(dp(14), dp(8), dp(14), dp(8)); background = yuvarlak(VURGU, dpf(14))
                    setOnClickListener {
                        val bugun = LocalDate.now(); val g = tarih ?: bugun
                        android.app.DatePickerDialog(this@MainActivity, { _, y, m, d ->
                            takvimBaslangic = LocalDate.of(y, m + 1, d); goster(Sayfa.KADIN_TAKVIM)
                        }, g.year, g.monthValue - 1, g.dayOfMonth).show()
                    }
                })
            }, lp(ust = 8))
            addView(yazi("Bilmiyorsanız boş bırakın; ilk kaydınızla takvim kendiliğinden oturur.", 12.5f, YAZI2), lp(ust = 8))
        }, lp(alt = 12))
        k.addView(anaButon("Başla") {
            AdetTakvimi.kaydet(this, takvimHayiz, takvimTemiz, takvimBaslangic)
            takvimFormu = false; takvimBaslangic = null
            goster(Sayfa.KADIN_TAKVIM)
        }, lp(ust = 6))
    }

    private fun kadinAdim(no: Int, soru: String, birim: String, deger: Int, min: Int, max: Int, degis: (Int) -> Unit): View = kart(14).apply {
        addView(yazi("$no  $soru", 15f, YAZI, true))
        addView(LinearLayout(this@MainActivity).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(yazi(birim, 15f, YAZI2), LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi("−", 22f, VURGU_YAZI, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(20)); setOnClickListener { if (deger > min) degis(deger - 1) }
            }, LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(yazi("$deger", 22f, YAZI, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(64), -2))
            addView(yazi("+", 22f, VURGU_YAZI, true).apply {
                gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(20)); setOnClickListener { if (deger < max) degis(deger + 1) }
            }, LinearLayout.LayoutParams(dp(40), dp(40)))
        }, lp(ust = 8))
    }

    private fun kadinDurum(k: LinearLayout, a: AdetTakvimi.Ayar) {
        val bugun = LocalDate.now()
        val d = AdetTakvimi.durum(this, bugun)
        if (d == null) {
            k.addView(kart(16).apply {
                addView(yazi("Henüz âdet kaydı yok. Âdetiniz başladığında aşağıdaki düğmeye dokunun; takvim kendiliğinden oturur.", 14f, YAZI2).apply { setLineSpacing(0f, 1.2f) })
            }, lp(alt = 12))
        } else {
            val ust = kart(18)
            ust.addView(yazi(if (d.evre == "Tahmin") "Tahmini sonraki âdet" else "Bugün · ${d.evre}", 13f, YAZI2, true))
            ust.addView(yazi(if (d.evre == "Tahmin") "${d.kalan} gün sonra" else "${d.gun}. gün", 40f, YAZI, true), lp(ust = 4))
            val metin = when (d.evre) {
                "Hayız" -> "Hayız bitmesine ${d.kalan} gün var"
                "Temiz" -> "Sonraki âdete ${d.kalan} gün var"
                else -> "Beklenen tarih: ${d.sonraki.dayOfMonth} ${Takvim.AYLAR[d.sonraki.monthValue - 1]} ${d.sonraki.year}"
            }
            ust.addView(yazi(metin, 14f, YAZI2), lp(ust = 6))
            k.addView(ust, lp(alt = 12))
        }
        val olcu = kart(14)
        olcu.addView(yazi("Ölçüler", 15f, YAZI, true))
        olcu.addView(yazi("Hayız ${a.hayizGun} gün · Temizlik ${a.temizGun} gün · Kayıt: ${a.gecmis.size}", 13.5f, YAZI2), lp(ust = 6))
        olcu.addView(yazi("Ölçüleri değiştir", 14f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(10), dp(12), dp(10)); background = yuvarlak(VURGU, dpf(14))
            setOnClickListener { takvimFormu = true; takvimHayiz = a.hayizGun; takvimTemiz = a.temizGun; takvimBaslangic = null; goster(Sayfa.KADIN_TAKVIM) }
        }, lp(ust = 10))
        k.addView(olcu, lp(alt = 12))
        k.addView(anaButon("Yeni âdet başladı") { AdetTakvimi.yeniAdet(this, bugun); goster(Sayfa.KADIN_TAKVIM) }, lp(alt = 10))

        // Nifas (doğum sonrası)
        val nifas = AdetTakvimi.nifasBas(this)
        val nk = kart(14)
        if (nifas != null) {
            val gun = java.time.temporal.ChronoUnit.DAYS.between(nifas, bugun).toInt() + 1
            nk.addView(yazi("Nifas · $gun. gün", 15f, YAZI, true))
            nk.addView(yazi("En çok ${AdetTakvimi.NIFAS_MAX} gün sürer. Özel gün modu açık; bitince gusül hatırlatması gelir.", 13f, YAZI2), lp(ust = 6))
            nk.addView(anaButon("Nifas bitti · gusül alındı") { AdetTakvimi.nifasBitir(this); toast("Özel gün modu kapatıldı"); goster(Sayfa.KADIN_TAKVIM) }, lp(ust = 10))
        } else {
            nk.addView(yazi("Doğum sonrası", 15f, YAZI, true))
            nk.addView(yazi("Doğum yaptıysanız nifas dönemini başlatın; özel gün modu otomatik açılır.", 13f, YAZI2), lp(ust = 6))
            nk.addView(anaButon("Nifas başladı") { AdetTakvimi.nifasBaslat(this, bugun); toast("Nifas başladı, özel gün modu açıldı"); goster(Sayfa.KADIN_TAKVIM) }, lp(ust = 10))
        }
        k.addView(nk, lp(alt = 12))

        // Ramazan kaza takibi
        val rk = kart(14)
        rk.addView(yazi("Ramazan kaza takibi", 15f, YAZI, true))
        rk.addView(yazi("Güncel kaza borcu: ${Oruc.kazaBorcu(this)} gün. Hayız ve nifas günlerinden Ramazan'a denk gelenleri borca ekler; her gün bir kez sayılır.", 13f, YAZI2), lp(ust = 6))
        rk.addView(anaButon("Ramazan günlerini borca ekle") {
            val n = AdetTakvimi.ramazanKazaEkle(this, bugun)
            toast(if (n > 0) "$n gün kaza borcuna eklendi" else "Eklenecek Ramazan günü yok")
            goster(Sayfa.KADIN_TAKVIM)
        }, lp(ust = 10))
        k.addView(rk, lp(alt = 12))
        k.addView(kart(14).apply {
            addView(anahtar("Özel gün modu", "Hayız/nifas süresince vakit bildirimi, ezan ve hatırlatmalar susar", ayar.ozelGun) { ayar.ozelGun = it; degisti() })
        })
        k.addView(yazi("Kayıtlarınız yalnız bu cihazda tutulur. Tahminler ölçülerinize ve geçmiş kayıtlarınıza dayanır.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
    }

    private fun namazAc(i: Int) { namazSecim = i; namazBolum = 0; goster(Sayfa.NAMAZ) }

    private fun namazMenuSatiri(ikon: String, ad: String, alt: String, tikla: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = yuvarlak(KART, dpf(18), dp(1), CIZGI)
        setPadding(dp(14), dp(12), dp(12), dp(12))
        addView(yazi(ikon, 20f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(14)) },
            LinearLayout.LayoutParams(dp(46), dp(46)))
        val c = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(6), 0) }
        c.addView(yazi(ad, 16.5f, YAZI, true))
        if (alt.isNotEmpty()) c.addView(yazi(alt, 12.5f, YAZI2), lp(ust = 2))
        addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        addView(yazi("›", 22f, YAZI2))
        setOnClickListener { tikla() }
        layoutParams = lp(alt = 8)
    }

    private fun namazMenu(k: LinearLayout) {
        k.addView(baslik("Namaz Rehberi", "Diyanet ilmihaline göre adım adım", geri = true))
        k.addView(etiket("Hazırlık"), lp(ust = 4, alt = 8))
        k.addView(namazMenuSatiri("💧︎", "Abdest, Gusül, Teyemmüm", "Adım adım temizlik") { namazAc(10) })
        k.addView(etiket("Beş vakit"), lp(ust = 14, alt = 8))
        NamazRehberi.NAMAZLAR.forEachIndexed { i, n ->
            k.addView(namazMenuSatiri(n.ikon, n.ad, "${n.toplam} rekât · " + n.bolumler.joinToString(" + ") { "${it.rekat} ${it.ad.lowercase(java.util.Locale("tr")).substringBefore(" (")}" }) { namazAc(i) })
        }
        k.addView(etiket("Bilgi"), lp(ust = 14, alt = 8))
        k.addView(namazMenuSatiri("☰", "Namazın Esasları", "Farzlar, vâcipler, bozan şeyler") { namazAc(11) })
        k.addView(namazMenuSatiri("۞", "Namaz Sûreleri ve Duaları", "Arapça, okunuş ve anlamı") { namazAc(12) })
        k.addView(namazMenuSatiri("◎", "Tesbihat", "Namazdan sonra zikir") { goster(Sayfa.ZIKIR) })
    }

    private fun duaGoster(anahtar: String) {
        val d = NamazRehberi.besmeleli(anahtar) ?: return
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
        c.addView(yazi(d.arapca, 24f, YAZI).apply {
            typeface = trHat; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(6), 1.1f)
        }, lp(alt = 14))
        c.addView(etiket("Okunuşu"), lp(alt = 4))
        c.addView(yazi(d.okunus, 15f, YAZI).apply { setLineSpacing(0f, 1.2f) }, lp(alt = 12))
        c.addView(etiket("Anlamı"), lp(alt = 4))
        c.addView(yazi(d.anlam, 14f, YAZI2).apply { setLineSpacing(0f, 1.2f) })
        // Sesli dinleme yalnız hafız kaydı olanlarda (Kur'an'dan okunanlar); diğerleri için imam kaydı eklenecek
        val ayetler = NamazRehberi.sesSirasi(anahtar)
        val b = AlertDialog.Builder(this, diyalogTema()).setTitle(d.ad).setView(ScrollView(this).apply { addView(c) })
            .setPositiveButton("Tamam", null)
        if (ayetler != null) b.setNeutralButton("🔊 Dinle", null)
        b.create().apply {
            if (ayetler != null) setOnShowListener { getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { hafizSirali(ayetler) } }
            setOnDismissListener { medyaDurdur() }
        }.show()
    }

    /** Hafız sesiyle dinlenebilen sûreler için "▶ … dinle" düğmeleri */
    private fun dinleSirasi(anahtarlar: List<String>, once: () -> Unit = {}): View {
        val ak = KelimeAkis(this, dp(6), true)
        for (key in anahtarlar) {
            val ad = NamazRehberi.DUALAR[key]?.ad ?: continue
            ak.addView(yazi("▶  $ad dinle", 12.5f, VURGU_YAZI, true).apply {
                background = yuvarlak(VURGU, dpf(12)); setPadding(dp(10), dp(6), dp(12), dp(6))
                setOnClickListener { once(); hafizSirali(NamazRehberi.sesSirasi(key)!!); toast("Saad el-Gâmidî · $ad") }
            })
        }
        return ak
    }

    // ------------------------------------------------------------------ Hayır Kapısı · Bir Nefes
    private var gorevlerAcik = false   // her açılışta kapalı başlar
    private var ipucuGosterildi = false
    private fun hayirKapisiKarti(): View {
        HayirKapisi.namazPuani(this)
        val p = HayirKapisi.puan(this); val km = HayirKapisi.kademe(p); val seri = HayirKapisi.seri(this)
        val tamam = HayirKapisi.bugunTamam(this)
        val c = kart().apply { setOnClickListener { birNefes() } }
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(etiket("Hayır Kapısı"), LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(yazi("📿 $seri gün  ·  ${km.ikon} ${km.ad}", 12.5f, VURGU, true))
        c.addView(ust)
        val sira = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sira.addView(yazi(if (tamam) "✓" else "🌿", 26f, if (tamam) VURGU_YAZI else VURGU, true).apply {
            gravity = Gravity.CENTER; background = if (tamam) yuvarlak(VURGU, dpf(20)) else yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(20))
        }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(14) })
        val sut = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sut.addView(yazi("Bir Nefes", 22f, YAZI, true))
        sut.addView(yazi(if (tamam) "Bugünkü nefesini aldın · +${HayirKapisi.bugunKazanc(this)} puan"
            else "Bugünün nefesi seni bekliyor · 2 dk" + if (HayirKapisi.bugunOzel()) " · Cuma: 2 kat puan" else "", 13f, YAZI2), lp(ust = 2))
        sira.addView(sut, LinearLayout.LayoutParams(0, -2, 1f))
        if (!tamam) sira.addView(yazi("Başla ›", 14f, VURGU_YAZI, true).apply {
            background = yuvarlak(VURGU, dpf(18)); setPadding(dp(14), dp(9), dp(14), dp(9))
        })
        c.addView(sira, lp(ust = 10))
        // günlük görevler
        val namaz = HayirKapisi.namazPuani(this)
        val p2 = HayirKapisi.puan(this)
        c.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, 1).apply { topMargin = dp(14); bottomMargin = dp(10) })
        val gb = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val yapilan = HayirKapisi.GOREVLER.count { HayirKapisi.gorevYapildi(this, it.id) } + (if (namaz == 5) 1 else 0) + (if (tamam) 1 else 0)
        val acik = gorevlerAcik
        gb.addView(yazi("Bugünün görevleri", 15f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        gb.addView(yazi("$yapilan/${HayirKapisi.GOREVLER.size + 2} · +${HayirKapisi.bugunToplam(this)}  ${if (acik) "▴" else "▾"}", 13.5f, VURGU, true))
        gb.setPadding(0, dp(4), 0, dp(4))
        gb.setOnClickListener { gorevlerAcik = !acik; goster(Sayfa.VAKIT) }
        c.addView(gb, lp(alt = 6))
        // kapalıyken ilerleme noktaları
        if (!acik) c.addView(LinearLayout(this).apply {
            val bitti = listOf(tamam, namaz == 5) + HayirKapisi.GOREVLER.map { HayirKapisi.gorevYapildi(this@MainActivity, it.id) }
            for (b in bitti) addView(View(this@MainActivity).apply { background = yuvarlak(if (b) VURGU else CIZGI, dpf(3)) },
                LinearLayout.LayoutParams(0, dp(6), 1f).apply { marginEnd = dp(4) })
            setOnClickListener { gb.performClick() }
        }, lp(ust = 2, alt = 4))
        fun gorevSatiri(ikon: String, ad: String, puan: String, bitti: Boolean, git: () -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6))
            addView(yazi(if (bitti) "✓" else ikon, 13f, if (bitti) VURGU_YAZI else VURGU, true).apply {
                gravity = Gravity.CENTER; background = if (bitti) yuvarlak(VURGU, dpf(12)) else yuvarlak((VURGU and 0x00FFFFFF) or 0x1E000000, dpf(12))
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(10) })
            addView(yazi(ad, 13.5f, if (bitti) YAZI2 else YAZI).apply { if (bitti) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi(puan, 12f, YAZI2, true))
            setOnClickListener { git() }
        }
        val x2 = if (HayirKapisi.bugunOzel()) 2 else 1
        if (acik) {
        c.addView(gorevSatiri("🌿", "Bir Nefes al", "+${60 * x2}", tamam) { birNefes() })
        c.addView(gorevSatiri("🕌\uFE0E", "Namazlarını işaretle ($namaz/5)", "+${70 * x2}", namaz == 5) { goster(Sayfa.TAKIP) })
        for (g in HayirKapisi.GOREVLER) c.addView(gorevSatiri(g.ikon, g.ad, "+${g.puan * x2}", HayirKapisi.gorevYapildi(this, g.id)) {
            when (g.id) {
                "kuran", "okuma" -> goster(Sayfa.KURAN); "zikir" -> goster(Sayfa.ZIKIR); "ders" -> altSayfa(Sayfa.OGREN)
                "dua" -> altSayfa(Sayfa.DUALAR); else -> paylas()
            }
        })
        }
        val kz = HayirKapisi.ROZETLER.count { HayirKapisi.kazanildi(this, it) }
        c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(2))
            addView(yazi("🏅  Rozetlerim", 13.5f, VURGU, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi("$kz/${HayirKapisi.ROZETLER.size}  ›", 13f, VURGU, true))
            setOnClickListener { rozetlerSayfasi() }
        })
        if (HayirKapisi.seri(this) > 0 && !tamam && HayirKapisi.telafiVar(this))
            c.addView(yazi("Bu hafta bir gün atlama hakkın var; seri bozulmaz.", 11.5f, YAZI2), lp(ust = 4))
        // kademe ilerleme
        HayirKapisi.sonrakiKademe(p)?.let { s ->
            val oran = (p - km.esik).toFloat() / (s.esik - km.esik)
            c.addView(FrameLayout(this).apply {
                background = yuvarlak(CIZGI, dpf(3))
                addView(View(this@MainActivity).apply { background = yuvarlak(VURGU, dpf(3)) }, FrameLayout.LayoutParams(0, -1).also { lpx ->
                    post { lpx.width = (width * oran).toInt().coerceAtLeast(dp(4)); getChildAt(0).layoutParams = lpx } })
            }, LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(12) })
            c.addView(yazi("$p puan · ${s.ikon} ${s.ad} kademesine ${s.esik - p} puan", 11.5f, YAZI2), lp(ust = 5))
        }
        return c
    }

    // ------------------------------------------------------------------ Hâlime göre · Uyumadan önce · Tarih çevirici
    private fun tamEkran(baslik: String, alt: String, govde: (LinearLayout, android.app.Dialog) -> Unit) {
        val d = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(22), dp(18), dp(28)) }
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val bs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bolumResmi(baslik)?.let { ust.addView(bolumGorsel(it), LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) }) }
        bs.addView(yazi(baslik, 26f, YAZI, true)); bs.addView(yazi(alt, 13f, YAZI2), lp(ust = 2))
        ust.addView(bs, LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(yazi("✕", 18f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(20), dp(1), CIZGI); setOnClickListener { d.dismiss() } },
            LinearLayout.LayoutParams(dp(40), dp(40)))
        k.addView(ust, lp(alt = 14))
        govde(k, d)
        Ceviri.uygula(this, k)
        d.setContentView(FrameLayout(this).apply {
            sistemBoslugu(this)
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta))
            addView(ScrollView(this@MainActivity).apply { addView(k) })
        })
        d.setOnDismissListener { medyaDurdur() }
        d.show()
    }

    /** Bir görünümü ekran genişliğinde resme çevirip paylaşır */
    private fun gorunumuPaylas(v: View, dosyaAdi: String, metin: String) {
        try {
            val w = resources.displayMetrics.widthPixels
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            v.layout(0, 0, w, v.measuredHeight)
            val bmp = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "${dosyaAdi}_${System.currentTimeMillis()}.png")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/EzanVaktim")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return toast("Resim kaydedilemedi")
            contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            HayirKapisi.gorev(this, "paylas")
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, imzali(metin))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Paylaş"))
        } catch (e: Exception) { toast("Paylaşılamadı") }
    }

    private var orucHafta = 0

    /** Ramazan & Oruç köşesi */
    private fun ramazanKosesi() {
        val d = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val kok = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta)) }
        val sv = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(30)) }
        sv.addView(k); kok.addView(sv)
        val tik = android.os.Handler(mainLooper)
        var sayacGuncelle: () -> Unit = {}
        val tikla = object : Runnable { override fun run() { sayacGuncelle(); tik.postDelayed(this, 1000) } }
        // Üst resim kamera çentiğinin arkasına kadar uzanır; çentik yüksekliği (px) kadar süsleme payı eklenir
        fun centikOku(v: View): Int? = if (Build.VERSION.SDK_INT >= 28) v.rootWindowInsets?.let { it.displayCutout?.safeInsetTop ?: 0 } else 0
        var centik = centikOku(window.decorView) ?: 0
        var baslikYerles: () -> Unit = {}
        val tr = java.util.Locale("tr")
        val kisaAy = java.time.format.DateTimeFormatter.ofPattern("d MMM", tr)
        val gunAd = java.time.format.DateTimeFormatter.ofPattern("EEE", tr)

        fun ciz() {
            k.removeAllViews()
            val bugun = LocalDate.now()
            val ramazanda = Oruc.ramazanMi(this)
            val vBugun = Vakit.bugunIcin(this, bugun); val vYarin = Vakit.bugunIcin(this, bugun.plusDays(1))

            // ---- Başlık: Serdar'ın Ramazan resmi ekranın en üstünden başlar, sayaç resmin alt kısmının üstünde.
            // Resmin en üstündeki EK satırları süslemenin devamıdır: yalnız kamera çentiğinin arkasını doldurur.
            val ekran = resources.displayMetrics
            // Yatay ekranda ve tablette resim ekranı kaplamasın
            val gorselEn = minOf(ekran.widthPixels, ekran.heightPixels, dp(640)); val gorselBoy = gorselEn * 831 / 1242; val olcek = gorselEn / 1242f
            val ust = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#050814")) }
            val gorsel = ImageView(this).apply { setImageResource(R.drawable.ramazan_ust); scaleType = ImageView.ScaleType.MATRIX; contentDescription = "Hayırlı Ramazanlar" }
            ust.addView(gorsel, FrameLayout.LayoutParams(gorselEn, -1, Gravity.CENTER_HORIZONTAL))
            ust.addView(View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00050A1E, 0x8C050A1E.toInt(), 0xB8050A1E.toInt(), 0xE0050A1E.toInt()))
            }, FrameLayout.LayoutParams(gorselEn, gorselBoy * 52 / 100, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
            // Yazı boyları resme oranlı: her ekranda aynı yerde durur, camiyi ve fenerleri kapatmaz
            fun ustYazi(oran: Float, renk: Int, tip: Typeface) = yazi("", 13f, renk, true).apply {
                gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false; typeface = tip
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, gorselBoy * oran); setShadowLayer(dpf(4), 0f, dpf(1), 0xCC000000.toInt())
                setPadding(dp(8), dp(6), dp(8), dp(6))   // gölge yazı kutusunun kenarında kesilmesin
            }
            val ui = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, 0, 0, (gorselBoy * 2 / 100 - dp(6)).coerceAtLeast(0)) }
            val etiket = ustYazi(0.047f, Color.parseColor("#FFE8C8"), yaziKalin).apply { letterSpacing = 0.1f }
            val hedefYazi = ustYazi(0.072f, Color.WHITE, yaziKalin)
            val sayac = ustYazi(0.165f, Color.WHITE, yaziCokKalin)
            ui.addView(etiket, lp()); ui.addView(hedefYazi, lp(ust = -11)); ui.addView(sayac, lp(ust = -12))
            ust.addView(ui, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            // Ana sayfa düğmesi: yazı karakteri değil çizim (yazı tipinde olmayan işaret bazı telefonlarda bozuk çıkıyordu)
            val ev = ImageView(this).apply {
                setImageResource(R.drawable.nav_ana); setColorFilter(Color.parseColor("#F2CC6B")); setPadding(dp(10), dp(10), dp(10), dp(10))
                background = yuvarlak(Color.argb(190, 8, 16, 38), dpf(22), dp(2), Color.parseColor("#F2CC6B"))
                contentDescription = "Ana sayfa"
                setOnClickListener { d.dismiss(); if (sayfa != Sayfa.VAKIT) { seciliGun = LocalDate.now(); geriSayfa = Sayfa.VAKIT; goster(Sayfa.VAKIT) } }
            }
            ust.addView(ev, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START))
            k.addView(ust, lp(-1, gorselBoy))
            baslikYerles = {
                ust.layoutParams = (ust.layoutParams as LinearLayout.LayoutParams).apply { height = gorselBoy + centik }
                gorsel.imageMatrix = android.graphics.Matrix().apply { setScale(olcek, olcek); postTranslate(0f, centik - 130 * olcek) }
                ev.layoutParams = (ev.layoutParams as FrameLayout.LayoutParams).apply { topMargin = centik + dp(8); marginStart = dp(10) }
            }
            baslikYerles()
            sayacGuncelle = {
                val simdi = System.currentTimeMillis()
                val (et, ad, hedef) = when {
                    ramazanda && simdi < vBugun[0] -> Triple("SAHURA KALAN", "İmsak", vBugun[0])
                    ramazanda && simdi < vBugun[4] -> Triple("İFTARA KALAN", "İftar", vBugun[4])
                    ramazanda -> Triple("SAHURA KALAN", "İmsak", vYarin[0])
                    simdi < vBugun[4] -> Triple("AKŞAM EZANINA KALAN", "Akşam", vBugun[4])
                    else -> Triple("İMSAKA KALAN", "İmsak", vYarin[0])
                }
                val kal = ((hedef - simdi) / 1000).coerceAtLeast(0)
                etiket.text = et; hedefYazi.text = "$ad · ${Alarmlar.saat(hedef)}"
                val ss = android.text.SpannableString("%02d:%02d:%02d".format(kal / 3600, kal % 3600 / 60, kal % 60))
                ss.setSpan(android.text.style.RelativeSizeSpan(0.5f), 5, ss.length, 0)
                sayac.text = ss
            }
            sayacGuncelle()

            // ---- İmsak / İftar satırı
            val iki = LinearLayout(this).apply { setPadding(dp(16), dp(10), dp(16), dp(4)) }
            fun saatKutu(ad: String, t: Long, vurgu: Boolean) = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                addView(yazi(ad, 15f, if (vurgu) VURGU else YAZI2, vurgu))
                addView(yazi(Alarmlar.saat(t), 28f, if (vurgu) VURGU else YAZI, true), lp(ust = 2))
            }
            iki.addView(saatKutu(if (ramazanda) "İmsak (sahur)" else "İmsak", vBugun[0], false), LinearLayout.LayoutParams(0, -2, 1f))
            iki.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(dp(1), dp(56)))
            iki.addView(saatKutu(if (ramazanda) "İftar" else "Akşam", vBugun[4], true), LinearLayout.LayoutParams(0, -2, 1f))
            k.addView(iki)

            val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(6), dp(16), 0) }
            k.addView(ic)

            // ---- Ramazan'a kalan / Ramazan'ın günü
            val gunler = Oruc.ramazanGunleri(this)
            val rbas = gunler.firstOrNull() ?: bugun
            val rk = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(22), dp(1), (VURGU and 0x00FFFFFF) or 0x44000000)
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }
            val rs = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            rs.addView(yazi("☾", 28f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(28)) }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(14) })
            val rss = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val bar = FrameLayout(this).apply { background = yuvarlak(KART, dpf(4)) }
            val dolu = View(this).apply { background = yuvarlak(VURGU, dpf(4)) }
            bar.addView(dolu, FrameLayout.LayoutParams(0, -1))
            val oran: Float
            if (ramazanda) {
                val g = Oruc.ramazanGunu(this)
                rss.addView(yazi("Ramazan'ın", 15f, VURGU, true)); rss.addView(yazi("$g. günü", 30f, YAZI, true))
                oran = g / gunler.size.coerceAtLeast(1).toFloat()
                val kadir = Oruc.kadirGecesi(this, gunler)
                val bayram = gunler.last().plusDays(1)
                val alt = listOfNotNull(
                    kadir?.let { if (!it.isBefore(bugun)) "Kadir Gecesi'ne ${java.time.temporal.ChronoUnit.DAYS.between(bugun, it)} gün (${it.format(kisaAy)})" else null },
                    "Bayram'a ${java.time.temporal.ChronoUnit.DAYS.between(bugun, bayram)} gün (${bayram.format(kisaAy)})")
                rk.addView(rs); rk.addView(bar, lp(-1, dp(8), ust = 14))
                rk.addView(yazi(alt.joinToString("\n"), 14f, YAZI2).apply { setLineSpacing(dpf(3), 1f) }, lp(ust = 10))
            } else {
                val kalan = java.time.temporal.ChronoUnit.DAYS.between(bugun, rbas)
                rss.addView(yazi("Ramazan'a kalan", 15f, VURGU, true)); rss.addView(yazi("$kalan gün", 30f, YAZI, true))
                oran = (1f - kalan / 354f).coerceIn(0.02f, 1f)
                rk.addView(rs); rk.addView(bar, lp(-1, dp(8), ust = 14))
                rk.addView(yazi("Ramazan ${rbas.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", tr))} tarihinde başlıyor. Kadir Gecesi ve bayram tarihleri aşağıdaki imsakiyede.", 14f, YAZI2), lp(ust = 10))
            }
            rs.addView(rss, LinearLayout.LayoutParams(0, -2, 1f))
            bar.post { dolu.layoutParams.width = (bar.width * oran).toInt(); dolu.requestLayout() }
            ic.addView(rk, lp(ust = 10, alt = 12))

            // ---- Oruç takibi
            val ok = kart()
            val obas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            obas.addView(yazi("Oruç", 21f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            obas.addView(yuvarlakIkon("‹") { orucHafta--; ciz() }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(6) })
            obas.addView(yuvarlakIkon("›") { if (orucHafta < 0) { orucHafta++; ciz() } }.apply { alpha = if (orucHafta < 0) 1f else 0.35f }, LinearLayout.LayoutParams(dp(40), dp(40)))
            ok.addView(obas)
            val hs = LinearLayout(this).apply { setPadding(0, dp(12), 0, dp(4)) }
            for (i in 6 downTo 0) {
                val g = bugun.plusDays(orucHafta * 7L - i)
                val tur = Oruc.tur(this, g); val buMu = g == bugun; val gelecek = g.isAfter(bugun)
                val renk = when (tur) { Oruc.RAMAZAN -> VURGU; Oruc.NAFILE -> Color.parseColor("#C08A2E"); Oruc.KAZA -> Color.parseColor("#7A5AA6"); else -> YAZI2 }
                hs.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    addView(yazi(if (buMu) "Bugün" else g.format(gunAd), 12.5f, if (buMu) VURGU else YAZI2, buMu).apply { gravity = Gravity.CENTER; maxLines = 1 })
                    addView(yazi(if (tur != 0) "✓" else if (buMu) "+" else "", 18f, if (tur != 0) Color.WHITE else VURGU, true).apply {
                        gravity = Gravity.CENTER
                        background = when {
                            tur != 0 -> yuvarlak(renk, dpf(19))
                            buMu -> yuvarlak(Color.TRANSPARENT, dpf(19), dp(2), VURGU)
                            else -> GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(1), CIZGI, dpf(4), dpf(3)) }
                        }
                    }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { topMargin = dp(6) })
                    addView(yazi("${g.dayOfMonth}", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
                    if (Oruc.teravih(this@MainActivity, g)) addView(yazi("☾", 10f, VURGU).apply { gravity = Gravity.CENTER })
                    alpha = if (gelecek) 0.35f else 1f
                    if (!gelecek) setOnClickListener {
                        val rmz = Oruc.ramazanMi(this@MainActivity, g)
                        val secenek = arrayOf("Tutmadım", "Ramazan orucu", "Nafile oruç", "Kaza orucu") + (if (rmz) arrayOf(if (Oruc.teravih(this@MainActivity, g)) "Teravih kılmadım" else "Teravih kıldım") else emptyArray())
                        AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle(g.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM EEEE", tr)))
                            .setItems(secenek) { _, w ->
                                if (w <= 3) Oruc.ayarla(this@MainActivity, g, w) else Oruc.teravihAyarla(this@MainActivity, g, !Oruc.teravih(this@MainActivity, g))
                                ciz()
                            }.show()
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            ok.addView(hs)
            ok.addView(yazi("Bir güne dokun: oruç türünü işaretle. Tutulan her oruç ve teravih Hayır Kapısı'nda puan kazandırır.", 12f, YAZI2), lp(ust = 4))
            ok.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, 1, ust = 14, alt = 12))
            ok.addView(yazi("${bugun.year} yılı", 14f, YAZI2, true))
            val say = Oruc.yilSayilari(this)
            val sr = LinearLayout(this).apply { setPadding(0, dp(8), 0, 0) }
            listOf("Ramazan", "Nafile", "Kaza", "Teravih").forEachIndexed { i, ad ->
                sr.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    addView(yazi("${say[i]}", 30f, YAZI, true)); addView(yazi(ad, 13.5f, YAZI2))
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            ok.addView(sr)
            ok.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, 1, ust = 14, alt = 12))
            val kz = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            kz.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(yazi("Kaza borcu", 18f, YAZI, true))
                addView(yazi("Kaza orucu işaretledikçe düşer", 12f, YAZI2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            val kb = Oruc.kazaBorcu(this)
            kz.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(Color.TRANSPARENT, dpf(16), dp(1), CIZGI)
                addView(yazi("−", 20f, YAZI2, true).apply { gravity = Gravity.CENTER; setOnClickListener { Oruc.kazaBorcuAyarla(this@MainActivity, kb - 1); ciz() } }, LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(yazi("$kb gün", 17f, YAZI, true).apply { gravity = Gravity.CENTER; setOnClickListener {
                    val e = EditText(this@MainActivity).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("$kb") }
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("Kaza borcu (gün)").setView(e)
                        .setPositiveButton("Kaydet") { _, _ -> Oruc.kazaBorcuAyarla(this@MainActivity, e.text.toString().toIntOrNull() ?: kb); ciz() }
                        .setNegativeButton("Vazgeç", null).show()
                } }, LinearLayout.LayoutParams(dp(74), -2))
                addView(yazi("+", 20f, VURGU, true).apply { gravity = Gravity.CENTER; setOnClickListener { Oruc.kazaBorcuAyarla(this@MainActivity, kb + 1); ciz() } }, LinearLayout.LayoutParams(dp(44), dp(44)))
            })
            ok.addView(kz)
            ic.addView(ok, lp(alt = 12))

            // ---- Ramazan imsakiyesi
            val im = kart()
            val ib = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ib.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(yazi("Ramazan imsakiyesi", 20f, YAZI, true))
                addView(yazi("${ayar.konumAdi} · ${rbas.year}", 12.5f, YAZI2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            fun tablo(paylasim: Boolean): LinearLayout {
                val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                fun satir(a: String, b: String, c: String, d2: String, kalin: Boolean, vurgu: Boolean, ozel: String?) = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(if (paylasim) 5 else 8), dp(8), dp(if (paylasim) 5 else 8))
                    if (vurgu) background = yuvarlak((VURGU and 0x00FFFFFF) or 0x26000000, dpf(10))
                    val renk = if (vurgu) VURGU else YAZI
                    addView(yazi(a, 13f, YAZI2, kalin), LinearLayout.LayoutParams(dp(30), -2))
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(yazi(b, 14f, renk, kalin))
                        if (ozel != null) addView(yazi(ozel, 11f, Color.parseColor("#B4561E"), true))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(yazi(c, 15f, renk, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(74), -2))
                    addView(yazi(d2, 15f, renk, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(74), -2))
                }
                t.addView(satir("", "Gün / tarih", "Sahur", "İftar", true, false, null))
                t.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, 1))
                val kadir = Oruc.kadirGecesi(this, gunler)
                gunler.forEachIndexed { i, g ->
                    val v = Vakit.bugunIcin(this, g)
                    t.addView(satir("${i + 1}", "${g.format(kisaAy)} ${g.format(gunAd)}", Alarmlar.saat(v[0]), Alarmlar.saat(v[4]), false, g == bugun && !paylasim,
                        if (g == kadir) "Kadir Gecesi" else null))
                }
                gunler.lastOrNull()?.plusDays(1)?.let { b ->
                    t.addView(yazi("Ramazan Bayramı: ${b.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM EEEE", tr))}", 13f, VURGU, true).apply { gravity = Gravity.CENTER }, lp(ust = 10))
                }
                return t
            }
            ib.addView(yuvarlakIkon("↗") {
                val v = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(22), dp(18), dp(18))
                    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta))
                    addView(yazi("🌙 Ramazan İmsakiyesi ${rbas.year}", 20f, YAZI, true).apply { gravity = Gravity.CENTER })
                    addView(yazi(ayar.konumAdi, 14f, VURGU, true).apply { gravity = Gravity.CENTER }, lp(ust = 2, alt = 12))
                    addView(tablo(true))
                    addView(yazi("Ezan Vaktim · Google Play'de\nInstagram · @kabulkapisi", 12f, YAZI2, true).apply { gravity = Gravity.CENTER }, lp(ust = 14))
                }
                Ceviri.uygula(this, v)
                gorunumuPaylas(v, "imsakiye", "Ramazan İmsakiyesi ${rbas.year} · ${ayar.konumAdi}\n— Ezan Vaktim")
            }, LinearLayout.LayoutParams(dp(42), dp(42)))
            im.addView(ib)
            im.addView(tablo(false), lp(ust = 10))
            ic.addView(im, lp(alt = 12))

            // ---- Hatırlatmalar
            val hk = kart()
            hk.addView(yazi("Ramazan hatırlatmaları", 19f, YAZI, true))
            hk.addView(anahtar("Hatırlatmaları aç", "Yalnızca Ramazan günlerinde çalışır", Oruc.hatirlatmaAcik(this)) {
                Oruc.setHatirlatma(this, it)
                if (it && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 78)
                ciz()
            }, lp(ust = 6))
            if (Oruc.hatirlatmaAcik(this)) {
                val sd = listOf(0, 30, 45, 60, 90)
                hk.addView(yazi("Sahur: imsaktan önce", 13.5f, YAZI2, true), lp(ust = 10, alt = 6))
                hk.addView(secimSeridi(sd.map { if (it == 0) "Kapalı" else "$it dk" }, sd.indexOf(Oruc.sahurDk(this)).coerceAtLeast(0)) { Oruc.setSahurDk(this, sd[it]) })
                val idk = listOf(0, 5, 10, 15, 30)
                hk.addView(yazi("İftar: akşam ezanından önce", 13.5f, YAZI2, true), lp(ust = 12, alt = 6))
                hk.addView(secimSeridi(idk.map { if (it == 0) "Kapalı" else "$it dk" }, idk.indexOf(Oruc.iftarDk(this)).coerceAtLeast(0)) { Oruc.setIftarDk(this, idk[it]) })
                hk.addView(anahtar("Teravih hatırlatması", "Yatsıdan 10 dk sonra, kılmadıysan", Oruc.teravihHatirlat(this)) { Oruc.setTeravih(this, it) }, lp(ust = 10))
            }
            ic.addView(hk, lp(alt = 12))

            // ---- Ramazan hatmi
            ic.addView(kart().apply {
                addView(yazi("📖  Ramazan hatmi", 19f, YAZI, true))
                addView(yazi("Günde 1 cüz okuyarak Ramazan'da Kur'an'ı hatmet. Okuma planın günlük hedefi takip eder, okumadığın gün hatırlatır.", 13.5f, YAZI2), lp(ust = 4))
                addView(anaButon(if (OkumaPlani.tur(this@MainActivity) == 4) "Plan açık · Okumaya devam et" else "Ramazan hatmini başlat") {
                    if (OkumaPlani.tur(this@MainActivity) != 4) { OkumaPlani.kaydet(this@MainActivity, 4, 20, LocalDate.now().plusDays(29)); toast("Ramazan hatmi planı başladı") }
                    d.dismiss(); okuAc(Hatim.ilkOkunmamis(this@MainActivity))
                }, lp(ust = 12))
            }, lp(alt = 12))

            // ---- Dualar
            ic.addView(yazi("Ramazan duaları", 20f, YAZI, true), lp(ust = 6, alt = 8))
            for (du in Oruc.DUALAR) ic.addView(kart().apply {
                addView(yazi(du.baslik, 16f, VURGU, true))
                if (du.arapca.isNotBlank()) addView(TextView(this@MainActivity).apply {
                    text = du.arapca; typeface = trHat; textSize = 24f; setTextColor(YAZI); gravity = Gravity.CENTER
                    textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(6), 1f)
                }, lp(ust = 10))
                addView(yazi(du.okunus, 15f, YAZI).apply { setTypeface(typeface, android.graphics.Typeface.ITALIC) }, lp(ust = 8))
                addView(yazi(du.anlam, 14.5f, YAZI2), lp(ust = 6))
                addView(yazi(du.kaynak, 12f, YAZI2), lp(ust = 6))
            }, lp(alt = 10))

            // ---- Orucu bozan / bozmayan
            ic.addView(yazi("Orucu bozan ve bozmayan durumlar", 20f, YAZI, true), lp(ust = 6, alt = 8))
            val bb = LinearLayout(this)
            fun sutun(baslik: String, l: List<String>, renk: Int) = kart().apply {
                addView(yazi(baslik, 15f, renk, true))
                for (m in l) addView(yazi("• $m", 13.5f, YAZI).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 6))
            }
            bb.addView(sutun("✗  Bozar", Oruc.BOZANLAR, Color.parseColor("#B3402E")), LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(8) })
            bb.addView(sutun("✓  Bozmaz", Oruc.BOZMAYANLAR, VURGU), LinearLayout.LayoutParams(0, -1, 1f))
            ic.addView(bb)
            ic.addView(yazi("Genel bilgilendirmedir. Özel durumlar için Diyanet Din İşleri Yüksek Kurulu'na (Alo 190) danışın.", 12f, YAZI2), lp(ust = 6, alt = 12))

            // ---- Fitre ve fidye
            ic.addView(kart().apply {
                addView(yazi("⚖  Fitre ve fidye", 19f, YAZI, true))
                addView(yazi("Fitre, bayramdan önce bakmakla yükümlü olunan her kişi için verilir. Fidye, oruç tutamayacak kadar yaşlı ya da kalıcı hasta olanların her gün için verdiği bedeldir. Tutarları her yıl Diyanet açıklar.", 13.5f, YAZI2), lp(ust = 4))
                addView(ikinciButon("Zekât ve fitre hesapla") { d.dismiss(); altSayfa(Sayfa.ZEKAT) }, lp(ust = 12))
            }, lp(alt = 12))

            // ---- Günün hadisi
            val oh = Hadisler.LISTE.filter { it.metin.contains("oruç", true) || it.metin.contains("Ramazan", true) || it.metin.contains("iftar", true) || it.metin.contains("sahur", true) }
            if (oh.isNotEmpty()) {
                val h = oh[(bugun.toEpochDay() % oh.size).toInt()]
                ic.addView(kart().apply {
                    addView(yazi("GÜNÜN HADİSİ", 12f, VURGU, true).apply { letterSpacing = 0.12f })
                    addView(yazi("“${h.metin}”", 16f, YAZI).apply { setLineSpacing(dpf(3), 1f) }, lp(ust = 8))
                    addView(yazi(h.kaynak, 12.5f, YAZI2), lp(ust = 6))
                }, lp(alt = 12))
            }
            Ceviri.uygula(this, k)
        }
        ciz()
        sistemBoslugu(kok, ust = false)
        // Pencere çentiğin altından başlamasın (yoksa üstte arkadaki sayfanın rengi şerit gibi kalıyor)
        if (Build.VERSION.SDK_INT >= 28) d.window?.let { p -> p.attributes = p.attributes.apply {
            layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES } }
        // Android 14 ve altında sistem içeriği yine çentiğin altına itip üstte siyah şerit bırakıyor
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT in 28..34) d.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        sv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val yer = IntArray(2); sv.getLocationOnScreen(yer)
            val yeni = ((centikOku(sv) ?: return@addOnLayoutChangeListener) - yer[1]).coerceAtLeast(0)
            if (yeni != centik) { centik = yeni; sv.post { baslikYerles() } }
        }
        d.setContentView(kok)
        d.setOnDismissListener { tik.removeCallbacksAndMessages(null) }
        d.show()
        tik.post(tikla)
    }

    private fun halimeGore(secili: Int = -1) {
        tamEkran("Hâlime Göre", "Nasıl hissediyorsun? Sana uygun ayet ve dualar") { k, d ->
            val ak = KelimeAkis(this, dp(8), true)
            Huzur.HALLER.forEachIndexed { i, h ->
                ak.addView(yazi("${h.ikon}  ${h.ad}", 14f, if (i == secili) VURGU_YAZI else YAZI, i == secili).apply {
                    background = if (i == secili) yuvarlak(VURGU, dpf(18)) else yuvarlak(KART, dpf(18), dp(1), CIZGI)
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                    setOnClickListener { d.dismiss(); halimeGore(i) }
                })
            }
            k.addView(ak, lp(alt = 14))
            if (secili < 0) { k.addView(yazi("Bir hâl seç; Kur'an'dan ve Peygamberimizin dualarından sana uygun olanlar gelsin.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 20)); return@tamEkran }
            for (o in Huzur.HALLER[secili].oge) {
                val c = kart(16)
                c.addView(yazi(o.baslik, 17f, YAZI, true))
                c.addView(yazi("“${o.metin}”", 15.5f, YAZI).apply { setLineSpacing(0f, 1.18f) }, lp(ust = 8))
                if (o.okunus.isNotBlank()) c.addView(yazi(o.okunus, 14f, VURGU).apply { setTypeface(typeface, Typeface.ITALIC) }, lp(ust = 8))
                val alt = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                alt.addView(yazi(o.kaynak, 12f, YAZI2, true), LinearLayout.LayoutParams(0, -2, 1f))
                if (o.ayetler.isNotEmpty()) alt.addView(yazi("▶ Dinle", 12.5f, VURGU_YAZI, true).apply {
                    background = yuvarlak(VURGU, dpf(12)); setPadding(dp(10), dp(6), dp(12), dp(6)); setOnClickListener { hafizSirali(o.ayetler.map { o.sure to it }) }
                })
                alt.addView(yazi("↗", 16f, VURGU, true).apply { setPadding(dp(12), dp(4), dp(4), dp(4)); setOnClickListener {
                    HayirKapisi.gorev(this@MainActivity, "paylas")
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, imzali("${o.metin}\n(${o.kaynak})\n\n— Ezan Vaktim · Instagram @kabulkapisi")) }, "Paylaş")) } })
                c.addView(alt, lp(ust = 10))
                k.addView(c, lp(alt = 10))
            }
        }
    }

    // Uyumadan önce oynatıcı durumu: hangi liste çalıyor, kaldığı yerler
    private var uykuAktif = -1
    private var uykuIdx = 0
    private var uykuMp: android.media.MediaPlayer? = null
    private val uykuKalan = mutableMapOf<Int, Pair<Int, Int>>()

    private fun uyumadanOnce() {
        tamEkran("Uyumadan Önce", "Peygamberimizin yatarken okuduğu sûre ve ayetler") { k, d ->
            val TUMU = 100
            val dugmeler = mutableMapOf<Int, (Boolean) -> Unit>()
            fun caliyorMu(key: Int) = uykuAktif == key && uykuMp != null && medya === uykuMp
            fun yenile() { dugmeler.forEach { (key, f) -> f(caliyorMu(key)) } }
            fun cal(key: Int, liste: List<Pair<Int, Int>>, idx: Int, pos: Int) {
                tts?.stop(); medyaDurdur()
                if (idx >= liste.size) { uykuAktif = -1; uykuMp = null; uykuKalan.remove(key); handler.post { yenile() }; return }
                uykuAktif = key; uykuIdx = idx
                val (s, a) = liste[idx]
                val mp = android.media.MediaPlayer(); medya = mp; uykuMp = mp
                runCatching {
                    mp.setDataSource(SesOnbellek.kaynak(this, NamazRehberi.HAFIZ, s, a))
                    mp.setOnPreparedListener { if (pos > 0) it.seekTo(pos); it.start() }
                    mp.setOnCompletionListener { if (medya === mp) { runCatching { mp.release() }; medya = null; cal(key, liste, idx + 1, 0) } }
                    mp.setOnErrorListener { _, _, _ -> toast("Ses çalınamadı (internet gerekli)"); medyaDurdur(); uykuAktif = -1; yenile(); true }
                    mp.prepareAsync()
                }.onFailure { medyaDurdur(); uykuAktif = -1; toast("Ses çalınamadı") }
                yenile()
            }
            fun durdurKaydet() {
                if (uykuAktif != -1 && uykuMp != null && medya === uykuMp) {
                    val p = runCatching { uykuMp!!.currentPosition }.getOrDefault(0)
                    uykuKalan[uykuAktif] = uykuIdx to p
                }
                medyaDurdur(); uykuAktif = -1; uykuMp = null
            }
            fun degistir(key: Int, liste: List<Pair<Int, Int>>) {
                if (caliyorMu(key)) { durdurKaydet(); yenile(); return }
                durdurKaydet()
                val (idx, pos) = uykuKalan[key] ?: (0 to 0)
                cal(key, liste, idx, pos)
            }
            val tumListe = Huzur.UYKU.dropLast(1).flatMap { u -> u.ayetler.map { u.sure to it } }
            val tumBtn = anaButon("▶  Tümünü dinle") { degistir(TUMU, tumListe) }
            dugmeler[TUMU] = { c -> tumBtn.text = if (c) "❚❚  Durdur" else if (uykuKalan.containsKey(TUMU)) "▶  Devam et" else "▶  Tümünü dinle" }
            k.addView(tumBtn, lp(alt = 14))
            Huzur.UYKU.forEachIndexed { no, u ->
                val c = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; background = yuvarlak(KART, dpf(18), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(12), dp(12))
                }
                c.addView(yazi("☾", 20f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(14)) },
                    LinearLayout.LayoutParams(dp(44), dp(44)))
                val s = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
                s.addView(yazi(u.ad, 15.5f, YAZI, true))
                s.addView(yazi((if (u.aciklama.isNotBlank()) u.aciklama + " · " else "") + "${u.ayetler.size} ayet · Okumak için dokun", 12.5f, YAZI2), lp(ust = 2))
                c.addView(s, LinearLayout.LayoutParams(0, -2, 1f))
                val liste = u.ayetler.map { u.sure to it }
                val btn = yazi("▶", 16f, VURGU_YAZI, true).apply {
                    gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(20))
                    setOnClickListener { degistir(no, liste) }
                }
                dugmeler[no] = { cal -> btn.text = if (cal) "❚❚" else "▶" }
                c.addView(btn, LinearLayout.LayoutParams(dp(40), dp(40)))
                c.setOnClickListener {
                    val sayfa = when { u.sure == 2 && u.ayetler.first() == 255 -> 42; u.sure == 2 && u.ayetler.first() == 285 -> 49; else -> Mushaf.SURE_SAYFA[u.sure - 1] }
                    d.dismiss(); okuAc(sayfa, u.sure, u.ayetler.first())
                }
                k.addView(c, lp(alt = 8))
            }
            yenile()
            k.addView(yazi("Ekranı kapatabilirsin; okuma devam eder.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        }
    }

    private fun tarihCevirici() {
        tamEkran("Tarih Çevirici", "Miladi ↔ Hicri (Diyanet takvimi)") { k, _ ->
            val fark = ayar.hicriFark
            // Miladi → Hicri
            val m = kart(16)
            m.addView(etiket("Miladi tarihten hicriye"))
            val mSonuc = yazi("", 20f, YAZI, true).apply { gravity = Gravity.CENTER }
            var secTarih = LocalDate.now()
            fun mYaz() { val h = Takvim.hicri(secTarih, fark); mSonuc.text = "${Takvim.uzunTarih(secTarih)}\n= ${h.gun} ${h.ayAdi} ${h.yil}" }
            mYaz()
            m.addView(mSonuc, lp(ust = 12))
            m.addView(anaButon("📅  Tarih seç") {
                android.app.DatePickerDialog(this, { _, y, a, g -> secTarih = LocalDate.of(y, a + 1, g); mYaz() }, secTarih.year, secTarih.monthValue - 1, secTarih.dayOfMonth).show()
            }, lp(ust = 12))
            k.addView(m, lp(alt = 12))
            // Hicri → Miladi
            val hk = kart(16)
            hk.addView(etiket("Hicri tarihten miladiye"))
            val bugunH = Takvim.hicri(LocalDate.now(), fark)
            var hGun = bugunH.gun; var hAy = bugunH.ay; var hYil = bugunH.yil
            val hSonuc = yazi("", 20f, YAZI, true).apply { gravity = Gravity.CENTER }
            fun hYaz() {
                var d = LocalDate.of(2020, 1, 1); var bulundu: LocalDate? = null
                val bas = LocalDate.now().minusYears(60); d = bas
                // yaklaşık yerden başla: 1 hicri yıl ≈ 354.37 gün
                val tahmin = LocalDate.now().plusDays(((hYil - bugunH.yil) * 354.37 + (hAy - bugunH.ay) * 29.53 + (hGun - bugunH.gun)).toLong())
                for (o in -6..6) { val x = tahmin.plusDays(o.toLong()); val h = Takvim.hicri(x, fark); if (h.gun == hGun && h.ay == hAy && h.yil == hYil) { bulundu = x; break } }
                hSonuc.text = bulundu?.let { "$hGun ${Takvim.HICRI_AYLAR[hAy]} $hYil\n= ${Takvim.uzunTarih(it)}" } ?: "Bu ayda $hGun. gün yok"
            }
            hYaz()
            hk.addView(hSonuc, lp(ust = 12))
            val sec = LinearLayout(this)
            fun secici(etk: String, f: () -> Unit) = ikinciButon(etk) { f() }
            sec.addView(secici("Gün") {
                AlertDialog.Builder(this, diyalogTema()).setTitle("Gün").setItems((1..30).map { "$it" }.toTypedArray()) { _, w -> hGun = w + 1; hYaz() }.show()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
            sec.addView(secici("Ay") {
                AlertDialog.Builder(this, diyalogTema()).setTitle("Hicri ay").setItems(Takvim.HICRI_AYLAR) { _, w -> hAy = w; hYaz() }.show()
            }, LinearLayout.LayoutParams(0, -2, 1.3f).apply { marginEnd = dp(6) })
            sec.addView(secici("Yıl") {
                val yillar = (bugunH.yil - 50..bugunH.yil + 20).toList()
                AlertDialog.Builder(this, diyalogTema()).setTitle("Hicri yıl").setItems(yillar.map { "$it" }.toTypedArray()) { _, w -> hYil = yillar[w]; hYaz() }.show()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            hk.addView(sec, lp(ust = 12))
            k.addView(hk)
            k.addView(yazi("2026–2028 arası Diyanet takvimine göre, diğer yıllarda Ümmü'l-Kurâ hesabıyla çevrilir; bir gün fark olabilir.", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        }
    }

    /** Yeni rozet ya da kademe varsa kutlama penceresi gösterir. */
    private var kutlamaAcik = false
    private fun kutlamaKontrol() {
        if (kutlamaAcik) return
        val k = HayirKapisi.kademeKontrol(this)
        val yeni = HayirKapisi.rozetKontrol(this)
        val liste = (if (k != null) listOf(Triple(k.ikon, "${k.ad} kademesi", "Hayır Kapısı'nda yeni bir kademeye ulaştın.")) else emptyList()) +
            yeni.map { Triple(it.ikon, it.ad, it.aciklama) }
        fun goster(i: Int) {
            if (i >= liste.size) { kutlamaAcik = false; return }
            val (ikon, ad, alt) = liste[i]; kutlamaAcik = true
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(18), dp(20), dp(6)) }
            c.addView(madalya(ikon, true, 96))
            c.addView(yazi("Tebrikler!", 13f, VURGU, true).apply { letterSpacing = 0.14f; gravity = Gravity.CENTER }, lp(ust = 14))
            c.addView(yazi(ad, 26f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 6))
            c.addView(yazi(alt, 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
            AlertDialog.Builder(this, diyalogTema()).setView(c)
                .setPositiveButton("Devam") { _, _ -> }
                .setNeutralButton("↗ Paylaş") { _, _ -> rozetPaylas(ikon, ad, alt) }
                .setOnDismissListener { goster(i + 1) }.show()
        }
        goster(0)
    }

    /** Yuvarlak madalya görünümü */
    private fun madalya(ikon: String, kazanildi: Boolean, boyutDp: Int): View = yazi(ikon, boyutDp * 0.36f, if (kazanildi) YAZI else YAZI2, true).apply {
        gravity = Gravity.CENTER
        background = if (kazanildi) GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf((VURGU and 0x00FFFFFF) or 0x66000000, (VURGU and 0x00FFFFFF) or 0x22000000)).apply {
            shape = GradientDrawable.OVAL; setStroke(dp(3), VURGU) } else GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(KART); setStroke(dp(2), CIZGI) }
        if (!kazanildi) alpha = 0.5f
        layoutParams = LinearLayout.LayoutParams(dp(boyutDp), dp(boyutDp))
    }

    private fun rozetlerSayfasi() {
        val d = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(22), dp(18), dp(24)) }
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi("Rozetlerim", 26f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(yazi("✕", 18f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(20), dp(1), CIZGI); setOnClickListener { d.dismiss() } },
            LinearLayout.LayoutParams(dp(40), dp(40)))
        k.addView(ust)
        val p = HayirKapisi.puan(this); val km = HayirKapisi.kademe(p)
        k.addView(yazi("${km.ikon} ${km.ad} · $p puan · 📿 ${HayirKapisi.seri(this)} gün seri (en uzun ${HayirKapisi.enUzunSeri(this)})", 13f, YAZI2), lp(ust = 6, alt = 14))
        // kademeler şeridi
        val ks = LinearLayout(this)
        for (x in HayirKapisi.KADEMELER) ks.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(madalya(x.ikon, p >= x.esik, 44))
            addView(yazi(x.ad, 10.5f, if (p >= x.esik) VURGU else YAZI2, true).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            addView(yazi("${x.esik}", 9.5f, YAZI2).apply { gravity = Gravity.CENTER })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(kart(12).apply { addView(etiket("Kademeler")); addView(ks, lp(ust = 10)) }, lp(alt = 14))
        // rozet ızgarası
        var satir: LinearLayout? = null
        HayirKapisi.ROZETLER.forEachIndexed { i, r ->
            if (i % 3 == 0) { satir = LinearLayout(this); k.addView(satir, lp(alt = 10)) }
            val var_ = HayirKapisi.kazanildi(this, r)
            val il = r.ilerleme(this).coerceAtMost(r.hedef)
            satir!!.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                background = yuvarlak(KART, dpf(18), dp(1), if (var_) VURGU else CIZGI); setPadding(dp(6), dp(14), dp(6), dp(12))
                addView(madalya(r.ikon, var_, 58))
                addView(yazi(r.ad, 13f, if (var_) YAZI else YAZI2, true).apply { gravity = Gravity.CENTER; maxLines = 2 }, lp(ust = 8))
                addView(yazi(if (var_) "✓ ${HayirKapisi.kazanmaTarihi(this@MainActivity, r)?.let { Takvim.uzunTarih(it).substringBeforeLast(" ") } ?: ""}"
                    else "$il / ${r.hedef}", 11f, if (var_) VURGU else YAZI2, var_).apply { gravity = Gravity.CENTER }, lp(ust = 3))
                setOnClickListener {
                    val b = AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("${r.ikon}  ${r.ad}").setMessage(r.aciklama + if (!var_) "\n\nİlerleme: $il / ${r.hedef}" else "")
                        .setPositiveButton("Tamam", null)
                    if (var_) b.setNeutralButton("↗ Paylaş") { _, _ -> rozetPaylas(r.ikon, r.ad, r.aciklama) }
                    b.show()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i % 3 != 2) marginEnd = dp(8) })
        }
        k.addView(yazi("Puanlar ve rozetler sadece sana özeldir; düzen kurmana yardımcı olmak içindir, sevabın ölçüsü değildir.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        Ceviri.uygula(this, k)
        d.setContentView(FrameLayout(this).apply {
            sistemBoslugu(this)
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta))
            addView(ScrollView(this@MainActivity).apply { addView(k) })
        })
        d.show()
    }

    /** Rozet / kademe paylaşım görseli */
    private fun rozetPaylas(ikon: String, ad: String, alt: String) {
        HayirKapisi.gorev(this, "paylas")
        val w = 1080; val h = 1350
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val zemin = android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), tema.ust, tema.orta, android.graphics.Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), zemin)
        val cer = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 5f; color = VURGU }
        c.drawRoundRect(40f, 40f, w - 40f, h - 40f, 60f, 60f, cer)
        val m = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = (VURGU and 0x00FFFFFF) or 0x44000000 }
        c.drawCircle(w / 2f, 470f, 210f, m); cer.strokeWidth = 9f; c.drawCircle(w / 2f, 470f, 210f, cer)
        val t = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textAlign = android.graphics.Paint.Align.CENTER; color = Color.WHITE }
        t.textSize = 190f; c.drawText(ikon, w / 2f, 470f - (t.descent() + t.ascent()) / 2, t)
        t.typeface = yaziKalin; t.textSize = 40f; t.color = VURGU; t.letterSpacing = 0.15f
        c.drawText("HAYIR KAPISI", w / 2f, 790f, t)
        t.typeface = yaziBaslik; t.textSize = 104f; t.color = YAZI; t.letterSpacing = 0f
        c.drawText(ad, w / 2f, 910f, t)
        val al = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 42f; color = YAZI2; typeface = yaziNormal }
        val sl = android.text.StaticLayout.Builder.obtain(alt, 0, alt.length, al, w - 240).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build()
        c.save(); c.translate(120f, 960f); sl.draw(c); c.restore()
        t.typeface = yaziNormal; t.textSize = 34f; t.color = VURGU
        c.drawText("Ezan Vaktim · Google Play'de", w / 2f, h - 140f, t)
        c.drawText("Instagram · @kabulkapisi", w / 2f, h - 90f, t)
        try {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "rozet_${System.currentTimeMillis()}.png")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/EzanVaktim")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return toast("Resim kaydedilemedi")
            contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, imzali("Hayır Kapısı'nda \"$ad\" rozetini kazandım.\n\n— Ezan Vaktim · Instagram @kabulkapisi"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Paylaş"))
        } catch (e: Exception) { toast("Paylaşılamadı") }
    }

    /** Günlük 7 kartlık "Bir Nefes" yolculuğu (tam ekran). */
    private fun birNefes() {
        val kartlar = HayirKapisi.gununKartlari()
        val tekrar = HayirKapisi.bugunTamam(this)
        val d = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val kok = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta)) }
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(26), dp(22), dp(18)) }
        kok.addView(ic, FrameLayout.LayoutParams(-1, -1))
        var i = 0; var soruCevap = -1
        lateinit var ciz: () -> Unit
        fun bolumBasi(t: String) = yazi(t.uppercase(java.util.Locale("tr")), 12f, VURGU, true).apply { letterSpacing = 0.16f; gravity = Gravity.CENTER }
        fun arapca(t: String) = yazi(t, 28f, YAZI).apply { typeface = trHat; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(8), 1.05f) }
        fun anaMetin(t: String) = yazi(t, 21f, YAZI, true).apply { typeface = yaziBaslik; textSize = 23f; gravity = Gravity.CENTER; setLineSpacing(dpf(3), 1.1f) }
        fun kaynak(t: String) = yazi(t.uppercase(java.util.Locale("tr")), 11.5f, YAZI2, true).apply { letterSpacing = 0.08f; gravity = Gravity.CENTER }
        fun onem(baslik: String, t: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = yuvarlak(KART, dpf(18), dp(1), CIZGI); setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(yazi(baslik.uppercase(java.util.Locale("tr")), 11f, VURGU, true).apply { letterSpacing = 0.12f })
            addView(yazi(t, 14f, YAZI2).apply { setLineSpacing(0f, 1.18f) }, lp(ust = 6))
        }
        fun resimPaylas(metin: String, doldur: (LinearLayout) -> Unit) {
            try {
                val w = resources.displayMetrics.widthPixels
                val kap = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta))
                    setPadding(dp(24), dp(40), dp(24), dp(30)); minimumHeight = w * 5 / 4
                }
                doldur(kap)
                kap.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(dp(60), dp(1)).apply { topMargin = dp(28); gravity = Gravity.CENTER_HORIZONTAL })
                kap.addView(yazi("Ezan Vaktim · Google Play'de\nInstagram · @kabulkapisi", 12f, YAZI2, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.04f }, lp(ust = 12))
                Ceviri.uygula(this, kap)
                kap.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                kap.layout(0, 0, w, kap.measuredHeight)
                val bmp = android.graphics.Bitmap.createBitmap(w, kap.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888)
                kap.draw(android.graphics.Canvas(bmp))
                val cv = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "birnefes_${System.currentTimeMillis()}.png")
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/EzanVaktim")
                }
                val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return toast("Resim kaydedilemedi")
                contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                HayirKapisi.gorev(this, "paylas")
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, imzali("$metin\n\n— Ezan Vaktim · Instagram @kabulkapisi"))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, "Paylaş"))
            } catch (e: Exception) { toast("Paylaşılamadı") }
        }
        fun eylemler(paylasMetin: String, dinle: (() -> Unit)?, doldur: (LinearLayout) -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            if (dinle != null) addView(yazi("▶  Dinle", 13.5f, VURGU, true).apply { setPadding(dp(14), dp(8), dp(14), dp(8)); setOnClickListener { dinle() } })
            addView(yazi("↗  Paylaş", 13.5f, VURGU, true).apply {
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { resimPaylas(paylasMetin, doldur) }
            })
        }
        fun bitis() {
            medyaDurdur(); ic.removeAllViews()
            val kazanc = if (tekrar) 0 else HayirKapisi.tamamla(this, soruCevap == (kartlar.last() as HayirKapisi.Kart.Soru).dogru)
            val p = HayirKapisi.puan(this); val km = HayirKapisi.kademe(p)
            ic.gravity = Gravity.CENTER_HORIZONTAL
            ic.addView(View(this), LinearLayout.LayoutParams(-1, 0, 0.6f))
            ic.addView(yazi("✓", 34f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak(0, dpf(40), dp(2), VURGU) }, LinearLayout.LayoutParams(dp(80), dp(80)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            ic.addView(bolumBasi("Hayır Kapısı"), lp(ust = 18))
            ic.addView(anaMetin("Bir nefes aldın.\nHayır kapın bugün de açık.").apply { textSize = 26f }, lp(ust = 10))
            ic.addView(yazi("Yedi kartın hepsi okundu. Yarın yeni bir nefes seni bekliyor.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10, alt = 22))
            fun satir(a: String, b: String) = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14))
                addView(yazi(a, 14.5f, YAZI2), LinearLayout.LayoutParams(0, -2, 1f)); addView(yazi(b, 20f, YAZI, true))
            }
            val tablo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = yuvarlak(KART, dpf(18), dp(1), CIZGI) }
            tablo.addView(satir("Kazanılan puan", if (tekrar) "Bugün alındı" else "+$kazanc"))
            tablo.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, 1))
            tablo.addView(satir("Gün serisi", "📿 ${HayirKapisi.seri(this)} gün"))
            tablo.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, 1))
            tablo.addView(satir("Kademe", "${km.ikon} ${km.ad} · $p"))
            ic.addView(tablo)
            ic.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
            ic.addView(anaButon("Ana sayfaya dön") { d.dismiss() })
            Ceviri.uygula(this, ic)
            handler.postDelayed({ kutlamaKontrol() }, 600)
        }
        ciz = {
            medyaDurdur(); ic.removeAllViews(); ic.gravity = Gravity.NO_GRAVITY
            // üst: geri, ilerleme
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi("✕", 18f, YAZI, true).apply { gravity = Gravity.CENTER; setOnClickListener { d.dismiss() } }, LinearLayout.LayoutParams(dp(36), dp(36)))
            val cubuk = LinearLayout(this)
            for (j in kartlar.indices) cubuk.addView(View(this).apply { background = yuvarlak(if (j <= i) VURGU else CIZGI, dpf(2)) },
                LinearLayout.LayoutParams(0, dp(4), 1f).apply { marginStart = dp(3) })
            ust.addView(cubuk, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
            ic.addView(ust, lp(alt = 10))
            val icerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(24), 0, dp(10)) }
            when (val k = kartlar[i]) {
                is HayirKapisi.Kart.AyetK -> {
                    icerik.addView(bolumBasi("Kur'an Ayeti"))
                    icerik.addView(arapca(k.a.arapca), lp(ust = 18))
                    icerik.addView(anaMetin(k.a.meal), lp(ust = 18))
                    icerik.addView(kaynak("${k.a.sure} Sûresi ${k.a.s}:${k.a.ayetler.joinToString("-")}"), lp(ust = 12))
                    icerik.addView(eylemler("${k.a.meal}\n(${k.a.sure}, ${k.a.ayetler.joinToString("-")})", { hafizSirali(k.a.ayetler.map { k.a.s to it }) }) { v ->
                        v.addView(bolumBasi("Kur'an Ayeti")); v.addView(arapca(k.a.arapca), lp(ust = 18)); v.addView(anaMetin(k.a.meal), lp(ust = 18))
                        v.addView(kaynak("${k.a.sure} Sûresi ${k.a.s}:${k.a.ayetler.joinToString("-")}"), lp(ust = 12)) }, lp(ust = 6, alt = 14))
                    icerik.addView(onem("Bu ayetin önemi", k.a.not))
                }
                is HayirKapisi.Kart.HadisK -> {
                    icerik.addView(bolumBasi("Hadis-i Şerif"))
                    icerik.addView(anaMetin(k.h.metin), lp(ust = 22))
                    icerik.addView(kaynak(k.h.kaynak), lp(ust = 12))
                    icerik.addView(eylemler("${k.h.metin}\n(${k.h.kaynak})", null) { v ->
                        v.addView(bolumBasi("Hadis-i Şerif")); v.addView(anaMetin(k.h.metin), lp(ust = 22)); v.addView(kaynak(k.h.kaynak), lp(ust = 12)) }, lp(ust = 6, alt = 14))
                    icerik.addView(onem("Konu", k.h.konu))
                }
                is HayirKapisi.Kart.EsmaK -> {
                    icerik.addView(bolumBasi("Esmâ-ül Hüsnâ"))
                    icerik.addView(arapca(k.e.arapca).apply { textSize = 40f }, lp(ust = 18))
                    icerik.addView(anaMetin(k.e.ad).apply { textSize = 30f }, lp(ust = 10))
                    icerik.addView(yazi(k.e.anlam, 16f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 10))
                    icerik.addView(eylemler("${k.e.ad}: ${k.e.anlam}", null) { v ->
                        v.addView(bolumBasi("Esmâ-ül Hüsnâ")); v.addView(arapca(k.e.arapca).apply { textSize = 40f }, lp(ust = 18))
                        v.addView(anaMetin(k.e.ad).apply { textSize = 30f }, lp(ust = 10))
                        v.addView(yazi(k.e.anlam, 16f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 10)) }, lp(ust = 6, alt = 14))
                    icerik.addView(onem("Bugün", "Gün içinde \"Yâ ${k.e.ad.removePrefix("El-").removePrefix("Er-").removePrefix("Es-").removePrefix("Eş-").removePrefix("Ez-").removePrefix("Et-").removePrefix("Ed-").removePrefix("En-")}\" diyerek bu isimle dua edebilirsin."))
                }
                is HayirKapisi.Kart.DuaK -> {
                    icerik.addView(bolumBasi("Günün Duası"))
                    icerik.addView(anaMetin(k.d.baslik).apply { textSize = 24f }, lp(ust = 14))
                    if (k.d.arapca.isNotBlank()) icerik.addView(arapca(k.d.arapca).apply { textSize = 24f }, lp(ust = 14))
                    icerik.addView(yazi(k.d.okunus, 15f, YAZI).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 12))
                    icerik.addView(yazi(k.d.anlam, 14.5f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 10))
                    icerik.addView(kaynak(k.d.kaynak), lp(ust = 12))
                    icerik.addView(eylemler("${k.d.baslik}\n${k.d.okunus}\n${k.d.anlam}", null) { v ->
                        v.addView(bolumBasi("Günün Duası")); v.addView(anaMetin(k.d.baslik).apply { textSize = 24f }, lp(ust = 14))
                        if (k.d.arapca.isNotBlank()) v.addView(arapca(k.d.arapca).apply { textSize = 24f }, lp(ust = 14))
                        v.addView(yazi(k.d.okunus, 15f, YAZI).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 12))
                        v.addView(yazi(k.d.anlam, 14.5f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) }, lp(ust = 10))
                        v.addView(kaynak(k.d.kaynak), lp(ust = 12)) }, lp(ust = 6))
                }
                is HayirKapisi.Kart.Soru -> {
                    icerik.addView(bolumBasi("Günün Sorusu"))
                    icerik.addView(anaMetin("\"${k.e.ad}\" isminin anlamı nedir?"), lp(ust = 22, alt = 18))
                    k.secenekler.forEachIndexed { j, s ->
                        val renk = when {
                            soruCevap == -1 -> KART
                            j == k.dogru -> Color.parseColor("#2E7D4F")
                            j == soruCevap -> Color.parseColor("#8B3A3A")
                            else -> KART
                        }
                        icerik.addView(yazi(s, 14.5f, YAZI).apply {
                            background = yuvarlak(renk, dpf(16), dp(1), CIZGI); setPadding(dp(16), dp(14), dp(16), dp(14))
                            setOnClickListener { if (soruCevap == -1) { soruCevap = j; ciz() } }
                        }, lp(alt = 8))
                    }
                    if (soruCevap != -1) icerik.addView(yazi(if (soruCevap == k.dogru) "Doğru! +10 puan" else "Doğru cevap yeşille işaretli.", 14f, VURGU, true).apply { gravity = Gravity.CENTER }, lp(ust = 6))
                }
            }
            ic.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(icerik) }, LinearLayout.LayoutParams(-1, 0, 1f))
            val alt = LinearLayout(this).apply { gravity = Gravity.CENTER }
            if (i > 0) alt.addView(okDaire(YAZI, yuvarlak(KART, dpf(26), dp(1), CIZGI), "Geri") { i--; ciz() },
                LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(12) })
            val soruBekliyor = kartlar[i] is HayirKapisi.Kart.Soru && soruCevap == -1
            alt.addView(anaButon(if (i == kartlar.size - 1) "Tamamla" else "Devam") { if (!soruBekliyor) { if (i < kartlar.size - 1) { i++; ciz() } else bitis() } }.apply { alpha = if (soruBekliyor) 0.4f else 1f },
                LinearLayout.LayoutParams(0, -2, 1f))
            ic.addView(alt, lp(ust = 8))
            Ceviri.uygula(this, ic)
            ic.alpha = 0f; ic.animate().alpha(1f).setDuration(250).start()
        }
        sistemBoslugu(kok)
        d.setContentView(kok)
        d.setOnDismissListener { medyaDurdur(); if (sayfa == Sayfa.VAKIT) goster(Sayfa.VAKIT) }
        d.show(); ciz()
    }

    /** Namazı adım adım tam ekranda oynatır; açıklamaları Türkçe ses okur, bitince sonraki adıma geçer. */
    private fun namazOynat(n: NamazRehberi.Namaz, b: NamazRehberi.Bolum, kadin: Boolean) {
        trHazirla()
        val adimlar = NamazRehberi.adimlar(n, b, kadin).flatMap { (r, l) -> l.map { r to it } }
        val d = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val kok = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tema.ust, tema.orta))
        }
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(22), dp(30), dp(22), dp(16)) }
        kok.addView(ic, FrameLayout.LayoutParams(-1, -1))
        var i = 0; var duraklat = false; var bitti = false
        val sure = Runnable { }
        var zamanlayici: Runnable = sure
        fun durdur() { trTts?.stop(); handler.removeCallbacks(zamanlayici) }
        lateinit var goster: () -> Unit
        fun sonraki() { if (bitti) return; if (i < adimlar.size - 1) { i++; goster() } else { durdur() } }
        trBitti = { id -> if (id == "oynat" && !duraklat && d.isShowing) { handler.removeCallbacks(zamanlayici); zamanlayici = Runnable { sonraki() }; handler.postDelayed(zamanlayici, 900) } }
        goster = {
            durdur(); medyaDurdur()
            val (rekat, a) = adimlar[i]
            ic.removeAllViews()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(yazi("${n.ad} · ${b.ad}".uppercase(java.util.Locale("tr")), 12.5f, VURGU, true).apply { letterSpacing = 0.12f })
                addView(yazi("$rekat  ·  ${i + 1} / ${adimlar.size}", 13f, YAZI2), lp(ust = 2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi("✕", 20f, YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(KART, dpf(20), dp(1), CIZGI); setOnClickListener { d.dismiss() } },
                LinearLayout.LayoutParams(dp(42), dp(42)))
            ic.addView(ust, lp(alt = 10))
            // ilerleme çubuğu
            ic.addView(FrameLayout(this).apply {
                background = yuvarlak(CIZGI, dpf(3))
                addView(View(this@MainActivity).apply { background = yuvarlak(VURGU, dpf(3)) },
                    FrameLayout.LayoutParams(((resources.displayMetrics.widthPixels - dp(44)) * (i + 1f) / adimlar.size).toInt(), -1))
            }, LinearLayout.LayoutParams(-1, dp(5)).apply { bottomMargin = dp(16) })
            ic.addView(yazi(a.baslik, 28f, YAZI, true).apply { gravity = Gravity.CENTER; typeface = yaziBaslik }, lp(alt = 14))
            val boy = (resources.displayMetrics.widthPixels * 0.78f).toInt().coerceAtMost(dp(360))
            val res = durusResmi(a.durus, kadin)
            ic.addView(if (res != null) durusResimKutusu(res, tekSefer = true) else DurusCizim(this, a.durus, kadin, VURGU, (VURGU and 0x00FFFFFF) or 0x40000000).apply {
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x12000000, dpf(22))
            }, LinearLayout.LayoutParams(boy, boy).apply { bottomMargin = dp(16) })
            ic.addView(yazi(a.aciklama, 16f, YAZI).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.18f) }, lp(alt = 10))
            if (a.dualar.isNotEmpty()) {
                val ak = KelimeAkis(this, dp(6), true)
                for (key in a.dualar) NamazRehberi.DUALAR[key]?.let { du ->
                    ak.addView(yazi(du.ad, 14f, VURGU, true).apply {
                        background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1E000000, dpf(14), dp(1), (VURGU and 0x00FFFFFF) or 0x66000000)
                        setPadding(dp(12), dp(7), dp(12), dp(7)); setOnClickListener { duraklat = true; durdur(); duaGoster(key) }
                    })
                }
                ic.addView(ak, lp(alt = 6))
                val sesli = a.dualar.filter { NamazRehberi.AYETLER.containsKey(it) }
                if (sesli.isNotEmpty()) ic.addView(dinleSirasi(sesli) { duraklat = true; durdur() }, lp(alt = 6))
            }
            ic.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
            // kontroller
            val kont = LinearLayout(this).apply { gravity = Gravity.CENTER }
            fun tus(m: String, ana: Boolean = false, f: () -> Unit) = yazi(m, if (ana) 22f else 18f, if (ana) VURGU_YAZI else YAZI, true).apply {
                gravity = Gravity.CENTER; background = if (ana) yuvarlak(VURGU, dpf(32)) else yuvarlak(KART, dpf(26), dp(1), CIZGI); setOnClickListener { f() }
            }
            kont.addView(tus("⏮") { if (i > 0) { i--; duraklat = false; goster() } }, LinearLayout.LayoutParams(dp(54), dp(54)))
            kont.addView(tus(if (duraklat) "▶" else "❚❚", true) { duraklat = !duraklat; if (duraklat) durdur(); goster() },
                LinearLayout.LayoutParams(dp(68), dp(68)).apply { marginStart = dp(22); marginEnd = dp(22) })
            kont.addView(tus("⏭") { if (i < adimlar.size - 1) { i++; duraklat = false; goster() } }, LinearLayout.LayoutParams(dp(54), dp(54)))
            ic.addView(kont, lp(ust = 8))
            Ceviri.uygula(this, ic)
            ic.alpha = 0f; ic.animate().alpha(1f).setDuration(350).start()
            if (!duraklat) {
                val metin = (a.baslik + ". " + a.aciklama + (if (a.dualar.isNotEmpty()) " Okunacaklar: " + a.dualar.mapNotNull { NamazRehberi.DUALAR[it]?.ad }.joinToString(", ") + "." else ""))
                    .replace("\"", "").replace("–", ",")
                if (trDurum == 2) { tts?.stop(); arapSonra = null; trTts?.speak(metin, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "oynat") }
                else { zamanlayici = Runnable { sonraki() }; handler.postDelayed(zamanlayici, 4000L + metin.length * 55L) }
            }
        }
        sistemBoslugu(kok)
        d.setContentView(kok)
        d.setOnDismissListener { bitti = true; durdur(); trBitti = null; medyaDurdur() }
        d.show()
        handler.postDelayed({ if (d.isShowing) goster() }, if (trDurum == 2) 50 else 700)
    }

    /** Duruş resimleri (yoksa null → çizim kullanılır). Selâm iki resimlidir: sağ, sol. */
    private fun durusResmi(d: NamazRehberi.Durus, kadin: Boolean): List<Int>? {
        if (kadin) {
            // Kadın resimleri (namaz_k_*) eklenmişse kullanılır; yoksa çizim gösterilir
            fun r(ad: String) = resources.getIdentifier(ad, "drawable", packageName)
            val adlar = when (d) {
                NamazRehberi.Durus.NIYET -> listOf("namaz_k_niyet"); NamazRehberi.Durus.TEKBIR -> listOf("namaz_k_tekbir")
                NamazRehberi.Durus.KIYAM -> listOf("namaz_k_kiyam"); NamazRehberi.Durus.RUKU -> listOf("namaz_k_ruku")
                NamazRehberi.Durus.KAVME -> listOf("namaz_k_kavme"); NamazRehberi.Durus.SECDE -> listOf("namaz_k_secde")
                NamazRehberi.Durus.CELSE, NamazRehberi.Durus.KADE -> listOf("namaz_k_kade")
                NamazRehberi.Durus.SELAM -> listOf("namaz_k_selam_sag", "namaz_k_selam_sol")
            }
            val ids = adlar.map { r(it) }
            return if (ids.all { it != 0 }) ids else null
        }
        return when (d) {
            NamazRehberi.Durus.NIYET -> listOf(R.drawable.namaz_e_niyet)
            NamazRehberi.Durus.TEKBIR -> listOf(R.drawable.namaz_e_tekbir)
            NamazRehberi.Durus.KIYAM -> listOf(R.drawable.namaz_e_kiyam)
            NamazRehberi.Durus.RUKU -> listOf(R.drawable.namaz_e_ruku)
            NamazRehberi.Durus.KAVME -> listOf(R.drawable.namaz_e_kavme)
            NamazRehberi.Durus.SECDE -> listOf(R.drawable.namaz_e_secde)
            NamazRehberi.Durus.CELSE, NamazRehberi.Durus.KADE -> listOf(R.drawable.namaz_e_kade)
            NamazRehberi.Durus.SELAM -> listOf(R.drawable.namaz_e_selam_sag, R.drawable.namaz_e_selam_sol)
        }
    }

    private fun durusResimKutusu(resimler: List<Int>, tekSefer: Boolean = false): View = ImageView(this).apply {
        setImageResource(resimler[0]); scaleType = ImageView.ScaleType.CENTER_CROP
        background = yuvarlak(Color.parseColor("#F3EEDF"), dpf(16)); clipToOutline = true
        if (resimler.size > 1) {   // selâm: sağa – sola sırayla
            var i = 0
            val r = object : Runnable { override fun run() { if (!isAttachedToWindow) return; i = (i + 1) % resimler.size; setImageResource(resimler[i]); if (!(tekSefer && i == resimler.size - 1)) postDelayed(this, 1400) } }
            postDelayed(r, 1400)
        }
        setOnClickListener {
            val buyuk = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(4)) }
            for (res in resimler) buyuk.addView(ImageView(this@MainActivity).apply {
                setImageResource(res); adjustViewBounds = true
                background = yuvarlak(Color.parseColor("#F3EEDF"), dpf(18)); clipToOutline = true
            }, lp(alt = 8))
            AlertDialog.Builder(this@MainActivity, diyalogTema()).setView(ScrollView(this@MainActivity).apply { addView(buyuk) })
                .setPositiveButton("Kapat", null).show()
        }
    }

    /** Ayetleri sırayla Saad el-Gâmidî sesiyle çalar */
    private fun hafizSirali(ayetler: List<Pair<Int, Int>>, i: Int = 0) {
        if (i == 0) { tts?.stop(); medyaDurdur() }
        if (i >= ayetler.size) { medyaDurdur(); return }
        val (s, a) = ayetler[i]
        val mp = android.media.MediaPlayer(); medya = mp
        runCatching {
            mp.setDataSource(SesOnbellek.kaynak(this, NamazRehberi.HAFIZ, s, a))
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { if (medya === mp) { runCatching { mp.release() }; medya = null; hafizSirali(ayetler, i + 1) } }
            mp.setOnErrorListener { _, _, _ -> toast("Ses çalınamadı (internet gerekli)"); medyaDurdur(); true }
            mp.prepareAsync()
        }.onFailure { medyaDurdur(); toast("Ses çalınamadı") }
    }

    private fun namazDetay(k: LinearLayout, n: NamazRehberi.Namaz) {
        k.addView(baslik(n.ad + " Namazı", "${n.toplam} rekât", geri = true))
        if (namazBolum >= n.bolumler.size) namazBolum = 0
        k.addView(secimSeridi(n.bolumler.map { "${it.ad.substringBefore(" (")} · ${it.rekat}" }, namazBolum) { namazBolum = it; namazAdim = 0; goster(Sayfa.NAMAZ) }, lp(alt = 12))
        val b = n.bolumler[namazBolum]
        val kadin = namazKadin
        val adimlar = NamazRehberi.adimlar(n, b, kadin).flatMap { (rekat, liste) -> liste.map { rekat to it } }
        if (adimlar.isEmpty()) return
        if (namazAdim !in adimlar.indices) namazAdim = 0
        val (rekat, a) = adimlar[namazAdim]
        val son = namazAdim == adimlar.size - 1

        // Üst bilgi: rekât, adım sayacı, ilerleme çubuğu
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi(rekat, 13f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(6), dp(12), dp(6)); background = yuvarlak(VURGU, dpf(14))
        })
        ust.addView(yazi("Adım ${namazAdim + 1} / ${adimlar.size}", 15f, VURGU, true), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
        k.addView(ust, lp(alt = 6))
        val cubuk = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = yuvarlak(KART, dpf(4)) }
        cubuk.addView(View(this).apply { background = yuvarlak(VURGU, dpf(4)) }, LinearLayout.LayoutParams(0, dp(6), (namazAdim + 1).toFloat()))
        cubuk.addView(View(this), LinearLayout.LayoutParams(0, dp(6), (adimlar.size - namazAdim - 1).toFloat().coerceAtLeast(0.001f)))
        k.addView(cubuk, lp(alt = 12))

        // Görsel
        val resimler = durusResmi(a.durus, kadin)
        val gorsel: View = if (resimler != null) durusResimKutusu(resimler)
            else DurusCizim(this, a.durus, kadin, VURGU, (VURGU and 0x00FFFFFF) or 0x40000000).apply {
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x12000000, dpf(14))
            }
        k.addView(kart(10).apply { gravity = Gravity.CENTER; addView(gorsel, LinearLayout.LayoutParams(dp(230), dp(230))) }, lp(alt = 10))

        // Başlık, hükümler, açıklama, dualar
        val detay = kart(16)
        detay.addView(yazi(a.baslik, 21f, YAZI, true))
        for ((etiket, metin) in NamazRehberi.hukumlar(a)) {
            val renk = when (etiket) { "Farz" -> "#2D6A4F"; "Vacip" -> "#3A5A7A"; "Sünnet" -> "#B08040"; else -> "#5C6B63" }
            detay.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(yazi(etiket, 12.5f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER; setPadding(dp(10), dp(5), dp(10), dp(5)); background = yuvarlak(Color.parseColor(renk), dpf(12))
                }, LinearLayout.LayoutParams(dp(82), -2))
                addView(yazi(metin, 15f, YAZI), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
            }, lp(ust = 10))
        }
        detay.addView(yazi(a.aciklama, 14.5f, YAZI2).apply { setLineSpacing(0f, 1.2f) }, lp(ust = 12))
        if (a.dualar.isNotEmpty()) {
            val sira = LinearLayout(this)
            for (key in a.dualar) {
                val ad = NamazRehberi.DUALAR[key]?.ad ?: continue
                sira.addView(yazi("♪ $ad", 12.5f, VURGU, true).apply {
                    background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1E000000, dpf(12), dp(1), (VURGU and 0x00FFFFFF) or 0x55000000)
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener { duaGoster(key) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
            }
            detay.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sira) }, lp(ust = 12))
            val sesli = a.dualar.filter { NamazRehberi.AYETLER.containsKey(it) }
            if (sesli.isNotEmpty()) detay.addView(dinleSirasi(sesli), lp(ust = 8))
        }
        k.addView(detay, lp(ust = 6))

        // Alt gezinme: oynat, önceki, sonraki
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yazi("▶", 18f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(26))
            setOnClickListener { namazOynat(n, b, kadin) }
        }, LinearLayout.LayoutParams(dp(52), dp(52)))
        nav.addView(yazi("Önceki", 15f, YAZI, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(14), dp(12), dp(14)); background = yuvarlak(KART, dpf(16), dp(1), CIZGI)
            setOnClickListener { if (namazAdim > 0) namazAdim--; goster(Sayfa.NAMAZ) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
        nav.addView(yazi(if (son) "Baştan başla" else "Sonraki", 15f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(14), dp(12), dp(14)); background = yuvarlak(VURGU, dpf(16))
            setOnClickListener { namazAdim = if (son) 0 else namazAdim + 1; goster(Sayfa.NAMAZ) }
        }, LinearLayout.LayoutParams(0, -2, 1.4f).apply { marginStart = dp(8) })
        k.addView(nav, lp(ust = 14))
        k.addView(yazi("Duaların üzerine dokunarak Arapçasını, okunuşunu ve anlamını görebilirsiniz. Fâtiha ve sûreleri Saad el-Gâmidî'den dinleyebilirsiniz.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
    }

    private fun abdestSayfasi(k: LinearLayout) {
        k.addView(baslik("Abdest", "Gusül ve teyemmüm", geri = true))
        NamazRehberi.ABDEST.forEachIndexed { i, (ad, acik) ->
            val c = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(KART, dpf(18), dp(1), CIZGI); setPadding(dp(12), dp(12), dp(14), dp(12))
            }
            c.addView(yazi("${i + 1}", 16f, VURGU_YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(14)) },
                LinearLayout.LayoutParams(dp(36), dp(36)))
            val s = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
            s.addView(yazi(ad, 15.5f, YAZI, true)); s.addView(yazi(acik, 13.5f, YAZI2), lp(ust = 3))
            c.addView(s, LinearLayout.LayoutParams(0, -2, 1f))
            k.addView(c, lp(alt = 8))
        }
        for ((b, m) in listOf("Abdestin farzları" to NamazRehberi.ABDEST_FARZ, "Gusül" to NamazRehberi.GUSUL, "Teyemmüm" to NamazRehberi.TEYEMMUM)) {
            k.addView(etiket(b), lp(ust = 10, alt = 6))
            k.addView(kart(14).apply { addView(yazi(m, 14f, YAZI).apply { setLineSpacing(0f, 1.15f) }) })
        }
    }

    private fun esaslarSayfasi(k: LinearLayout) {
        k.addView(baslik("Namazın Esasları", "Farzlar, vâcipler ve bozan şeyler", geri = true))
        for ((b, l) in NamazRehberi.ESASLAR) {
            k.addView(etiket(b), lp(ust = 8, alt = 6))
            k.addView(kart(14).apply {
                l.forEachIndexed { i, m ->
                    addView(LinearLayout(this@MainActivity).apply {
                        addView(yazi("${i + 1}.", 14f, VURGU, true), LinearLayout.LayoutParams(dp(26), -2))
                        addView(yazi(m, 14f, YAZI), LinearLayout.LayoutParams(0, -2, 1f))
                    }, lp(alt = if (i < l.size - 1) 8 else 0))
                }
            })
        }
    }

    private fun surelerSayfasi(k: LinearLayout) {
        k.addView(baslik("Namaz Sûreleri", "Namazda okunan sûre ve dualar", geri = true))
        val ara = EditText(this).apply {
            hint = "🔍︎  Sûre veya dua ara…"; setSingleLine(); textSize = 15.5f
            setTextColor(YAZI); setHintTextColor(YAZI2)
            background = yuvarlak((Color.WHITE and 0x00FFFFFF) or (if (tema.koyu) 0x14000000 else 0x0A000000), dpf(16), dp(1), CIZGI)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        k.addView(ara, lp(alt = 6))
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(liste)
        fun sade(x: String) = x.lowercase(java.util.Locale("tr")).replace('ı', 'i').replace('ö', 'o').replace('ü', 'u').replace('ş', 's')
            .replace('ç', 'c').replace('ğ', 'g').replace('â', 'a').replace('î', 'i').replace('û', 'u')
            .filter { it.isLetterOrDigit() || it == ' ' }
        fun doldur(q: String) {
            liste.removeAllViews()
            var no = 0
            for (g in NamazRehberi.SURE_GRUPLARI) {
                val uyan = g.anahtarlar.mapNotNull { key ->
                    no++
                    val d = NamazRehberi.DUALAR[key] ?: return@mapNotNull null
                    if (q.isEmpty() || sade(d.ad).contains(q) || sade(d.okunus).contains(q) || sade(d.anlam).contains(q)) Triple(no, key, d) else null
                }
                if (uyan.isEmpty()) continue
                val bas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                bas.addView(etiket(g.ad), LinearLayout.LayoutParams(0, -2, 1f))
                bas.addView(yazi("${uyan.size}", 12f, YAZI2, true))
                liste.addView(bas, lp(ust = 12, alt = 8))
                for ((n, key, d) in uyan) liste.addView(namazMenuSatiri("$n", d.ad, NamazRehberi.sureAlt(key)) { duaGoster(key) })
            }
            if (liste.childCount == 0) liste.addView(yazi("Sonuç yok", 14f, YAZI2).apply { gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) })
        }
        ara.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) = doldur(sade(e?.toString()?.trim() ?: "").trim())
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}
        })
        doldur("")
        k.addView(yazi("Sûre metni ve meali: Diyanet İşleri Başkanlığı. Sesli okuma: Saad el-Gâmidî.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
    }

    private fun mahrecSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Mahreç ve Tecvid", "Harflerin çıkış yerleri ve tecvid renkleri", geri = true))
        mahrecIcerik(k)
        return kaydirma(k)
    }

    /** Mahreçler, tecvid renkleri ve karışan harfler (Mahreç sayfası ve Kur'an Öğreniyorum'un Mahreç sekmesi) */
    private fun mahrecIcerik(k: LinearLayout) {
        k.addView(secimSeridi(listOf("Mahreçler", "Tecvid renkleri", "Karışan harfler"), mahrecSekme) { mahrecSekme = it; goster(sayfa) }, lp(alt = 12))
        val arapYazi = trHat
        when (mahrecSekme) {
            0 -> for ((bolge, acik) in Mahrec.BOLGELER) {
                k.addView(etiket(bolge), lp(ust = 8, alt = 2))
                k.addView(yazi(acik, 12.5f, YAZI2), lp(alt = 8))
                for (h in Mahrec.HARFLER.filter { it.bolge == bolge }) {
                    val c = kart(14)
                    val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                    r.addView(harfRozet(h.harf, if (h.harf.length > 2) 22f else 32f, VURGU, arapYazi).apply {
                        background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1E000000, dpf(14))
                    }, LinearLayout.LayoutParams(dp(62), dp(62)).apply { marginEnd = dp(12) })
                    val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    ic.addView(yazi(h.ad, 16.5f, YAZI, true))
                    ic.addView(yazi(h.mahrec, 13.5f, YAZI2).apply { setLineSpacing(0f, 1.1f) }, lp(ust = 2))
                    r.addView(ic, LinearLayout.LayoutParams(0, -2, 1f))
                    c.addView(r)
                    val sf = Mahrec.sifatlar(h)
                    if (sf.isNotEmpty()) c.addView(yazi("Sıfatları: " + sf.joinToString(" · "), 12.5f, VURGU), lp(ust = 8))
                    if (h.dikkat.isNotEmpty()) c.addView(yazi("⚠ " + h.dikkat, 12.5f, YAZI2), lp(ust = 4))
                    Ogren.harf(h.harf)?.takeIf { h.harf != "ا" }?.let { e -> c.setOnClickListener { harfAc(e) } }
                    k.addView(c)
                }
            }
            1 -> {
                k.addView(yazi("Ezber ekranındaki \"Dinle & Tekrar\" bölümünde ayetler bu renklerle gösterilir. Renkli harfe dokunarak kuralı görebilirsiniz.", 13f, YAZI2), lp(alt = 10))
                for (kr in Tecvid.KURALLAR.values.distinctBy { it.ad }) {
                    val c = kart(14)
                    val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                    r.addView(View(this).apply { background = yuvarlak(kr.renk, dpf(9)) }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) })
                    r.addView(yazi(kr.ad, 16f, kr.renk, true))
                    c.addView(r)
                    c.addView(yazi(kr.aciklama, 13.5f, YAZI2).apply { setLineSpacing(0f, 1.1f) }, lp(ust = 6))
                    k.addView(c)
                }
            }
            else -> {
                k.addView(yazi("Okurken en sık karıştırılan harfler. Hafızın okuyuşunu yavaşlatıp dinleyerek farkı yakalayın.", 13f, YAZI2), lp(alt = 10))
                for ((harfler, fark) in Mahrec.KARISANLAR) {
                    val c = kart(14)
                    c.addView(yazi(harfler, 30f, VURGU, true).apply { typeface = arapYazi; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL })
                    c.addView(yazi(fark, 14f, YAZI2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.1f) }, lp(ust = 6))
                    k.addView(c)
                }
            }
        }
        k.addView(yazi("Tecvid renkleri: Quran.com. Mahreç bilgileri özet niteliğindedir; doğru telaffuz için bir hocadan dinleyerek öğrenmek en iyisidir.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
    }

    // ------------------------------------------------------------------ KUR'AN ÖĞRENİYORUM (Elif-Bâ)

    private var tts: android.speech.tts.TextToSpeech? = null
    private var ttsDurum = 0 // 0 yok, 1 hazırlanıyor, 2 hazır, 3 Arapça yok
    private var ttsBekleyen: String? = null
    private var dersNo = 1

    private var trTts: android.speech.tts.TextToSpeech? = null
    private var trDurum = 0 // 0 yok, 1 hazırlanıyor, 2 hazır, 3 Türkçe yok
    @Volatile private var arapSonra: String? = null
    private fun turkceAcik() = getSharedPreferences("ogren", MODE_PRIVATE).getBoolean("turkce", true)

    private fun trHazirla() {
        if (trDurum != 0) return
        trDurum = 1
        trTts = android.speech.tts.TextToSpeech(applicationContext) { st ->
            val t = trTts
            if (st != android.speech.tts.TextToSpeech.SUCCESS || t == null) { trDurum = 3; trBekleyen = null; return@TextToSpeech }
            val r = t.setLanguage(java.util.Locale("tr", "TR"))
            if (r == android.speech.tts.TextToSpeech.LANG_MISSING_DATA || r == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) { trDurum = 3; trBekleyen = null; return@TextToSpeech }
            t.setSpeechRate(0.9f)
            val sp = getSharedPreferences("ogren", MODE_PRIVATE)
            val trAd = sp.getString("trSes", null) ?: sesListesi(t, "tr").getOrNull(5)?.name?.also { sp.edit().putString("trSes", it).apply() }
            trAd?.let { ad -> runCatching { t.voices?.firstOrNull { it.name == ad }?.let { t.voice = it } } }
            t.setPitch(sp.getFloat("perde", 1f))
            t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    val a = arapSonra; arapSonra = null; if (a != null) tts?.speak(a, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ogren")
                    val b = trBitti; if (b != null) runOnUiThread { b(id) }
                }
                @Deprecated("Deprecated in Java") override fun onError(id: String?) { onDone(id) }
            })
            trDurum = 2
            trBekleyen?.let { b -> trBekleyen = null; t.speak(b, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "hece") }
        }
    }

    @Volatile private var trBekleyen: String? = null
    /** Türkçe okuma bitince çağrılır (namaz oynatıcısı için) */
    @Volatile private var trBitti: ((String?) -> Unit)? = null

    /** Harf, hece, kelime ve ayetleri yalnız Arapça ses okur (Türkçe "be üstün be" anlatımı yok).
     *  Harekesiz tek harf üstünlü okunur (ش → شَ). Tenvin, sesin daha net çıkması için nun ile yazılır. */
    private fun seslendir(metin: String, tr: String? = null) {
        val arap = Ogren.harf(metin.trim())?.let { ustunlu(it) } ?: Ogren.arapcaHece(metin) ?: metin
        seslendirArapca(arap, tr)
    }

    /** Google sesiyle önceden üretilmiş kayıtlar (assets/harf_ses/<md5>.mp3, tools/harf_ses/uret.py) */
    private val hazirSesler: Set<String> by lazy { runCatching { assets.list("harf_ses")?.toSet() }.getOrNull().orEmpty() }
    private var hazirOynatici: android.media.MediaPlayer? = null

    /** Metnin hazır kaydı varsa onu çalar ve true döner; yoksa telefonun Arapça sesine bırakır */
    private fun hazirSesCal(metin: String): Boolean {
        if (metin.isBlank() || hazirSesler.isEmpty()) return false
        val ad = java.security.MessageDigest.getInstance("MD5").digest(metin.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) } + ".mp3"
        if (ad !in hazirSesler) return false
        return runCatching {
            tts?.stop(); trTts?.stop(); arapSonra = null
            hazirOynatici?.release(); hazirOynatici = null
            val mp = android.media.MediaPlayer()
            assets.openFd("harf_ses/$ad").use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.setOnCompletionListener { m -> m.release(); if (hazirOynatici === m) hazirOynatici = null }
            mp.prepare(); mp.start(); hazirOynatici = mp
            true
        }.getOrDefault(false)
    }

    private fun seslendirArapca(metin: String, tr: String?) {
        if (tr == null && hazirSesCal(metin)) return
        hazirOynatici?.let { runCatching { it.stop() }; it.release(); hazirOynatici = null }
        if (tr != null && turkceAcik()) trHazirla()
        if (tr != null && turkceAcik() && trDurum == 2 && ttsDurum == 2) {
            tts?.stop(); arapSonra = metin
            trTts?.speak(tr, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "tr"); return
        }
        when (ttsDurum) {
            2 -> { trTts?.stop(); arapSonra = null; tts?.speak(metin, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ogren"); return }
            3 -> { arapcaSesYok(); return }
            1 -> { ttsBekleyen = metin; return }
        }
        ttsDurum = 1; ttsBekleyen = metin
        tts = android.speech.tts.TextToSpeech(applicationContext) { st ->
            val t = tts
            if (st != android.speech.tts.TextToSpeech.SUCCESS || t == null) { ttsDurum = 3; runOnUiThread { arapcaSesYok() }; return@TextToSpeech }
            val r = t.setLanguage(java.util.Locale("ar"))
            if (r == android.speech.tts.TextToSpeech.LANG_MISSING_DATA || r == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                ttsDurum = 3; runOnUiThread { arapcaSesYok() }; return@TextToSpeech
            }
            t.setSpeechRate(0.7f)
            val sp = getSharedPreferences("ogren", MODE_PRIVATE)
            // Varsayılan Arapça ses: 7. ses (bir kez, eski varsayılanın yerine)
            if (sp.getInt("sesSurum", 0) < 2) sp.edit().remove("ses").putInt("sesSurum", 2).apply()
            val arAd = sp.getString("ses", null) ?: sesListesi(t, "ar").getOrNull(6)?.name?.also { sp.edit().putString("ses", it).apply() }
            arAd?.let { ad -> runCatching { t.voices?.firstOrNull { it.name == ad }?.let { t.voice = it } } }
            t.setPitch(sp.getFloat("perde", 1f))
            ttsDurum = 2
            ttsBekleyen?.let { b -> if (b.isNotEmpty()) t.speak(b, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ogren") }
            ttsBekleyen = null
            ttsSonra?.let { f -> ttsSonra = null; runOnUiThread { f() } }
        }
    }

    private var ttsSonra: (() -> Unit)? = null

    /** Dildeki yüklü sesler: önce telefondakiler, sonra internetliler, ada göre */
    private fun sesListesi(m: android.speech.tts.TextToSpeech?, dil: String): List<android.speech.tts.Voice> = runCatching {
        m?.voices?.filter { it.locale.language == dil && !it.features.contains(android.speech.tts.TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            ?.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
    }.getOrNull().orEmpty()

    /** Kadın sesleri: önce kullanıcının telefonundaki listede belirttiği numaralar (bir kez ada çevrilip saklanır),
     *  olmazsa Google ses kodlarına göre (Arapça arc/arz, Türkçe cfs/efu/mfm ve genel "-language" sesleri) */
    private fun kadinSesleri(ar: List<android.speech.tts.Voice>, tr: List<android.speech.tts.Voice>,
                             basaAl: (List<android.speech.tts.Voice>, Int) -> List<Int>): Set<String> {
        val sp = getSharedPreferences("ogren", MODE_PRIVATE)
        sp.getStringSet("kadinSes", null)?.let { if (it.isNotEmpty()) return it }
        if (ar.size == 9 && tr.size >= 10) {
            val arS = basaAl(ar, 6); val trS = basaAl(tr, 5)
            val k = HashSet<String>()
            for (no in listOf(2, 3, 6, 7, 9)) arS.getOrNull(no - 1)?.let { k.add(ar[it].name) }
            for (no in listOf(2, 4, 5, 6, 8, 9, 10)) trS.getOrNull(no - 1)?.let { k.add(tr[it].name) }
            sp.edit().putStringSet("kadinSes", k).apply()
            return k
        }
        val kodlar = listOf("-arc-", "-arz-", "-cfs-", "-efu-", "-mfm-")
        return (ar + tr).filter { v -> kodlar.any { v.name.contains(it) } || v.name.endsWith("-language") }.map { it.name }.toSet()
    }

    /** Arapça ve Türkçe sesten seçim (erkek/kadın) ve ses kalınlığı */
    private var sesSecDeneme = 0
    private fun sesSec() {
        if (ttsDurum != 2) { ttsSonra = { sesSec() }; seslendir("", null); return }
        if (trDurum == 0 || trDurum == 1) {
            trHazirla()
            if (sesSecDeneme++ < 10) { handler.postDelayed({ sesSec() }, 400); return }
        }
        sesSecDeneme = 0
        val t = tts ?: return
        val arTum = sesListesi(t, "ar")
        val trTum = if (trDurum == 2) sesListesi(trTts, "tr") else emptyList()
        // Varsayılan sesler (Arapça 7, Türkçe 6) listenin en başında, 1 numara
        fun basaAl(l: List<android.speech.tts.Voice>, i: Int) = if (l.size > i) listOf(i) + l.indices.filter { it != i } else l.indices.toList()
        // Kadın sesleri listeden çıkar (kullanıcının dinleyip belirlediği numaralar)
        val gizli = kadinSesleri(arTum, trTum, ::basaAl)
        val arVarsayilan = arTum.getOrNull(6); val trVarsayilan = trTum.getOrNull(5)
        val arSesler = arTum.filter { it.name !in gizli }; val trSesler = trTum.filter { it.name !in gizli }
        val arSira = basaAl(arSesler, arSesler.indexOf(arVarsayilan).let { if (it < 0) 0 else it })
        val trSira = basaAl(trSesler, trSesler.indexOf(trVarsayilan).let { if (it < 0) 0 else it })
        val sp = getSharedPreferences("ogren", MODE_PRIVATE)
        val arOrnek = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّح۪يمِ"
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
        fun doldur() {
            ic.removeAllViews()
            ic.addView(yazi("Sese dokunun: dinlersiniz ve seçilir (✓). Erkek sesi bulana kadar deneyin; sesler telefona göre değişir.", 13f, YAZI2), lp(alt = 10))
            ic.addView(etiket("Arapça ses"), lp(ust = 12, alt = 6))
            val arSecili = sp.getString("ses", null) ?: t.voice?.name
            arSira.forEachIndexed { no, i -> val v = arSesler[i]
                ic.addView(menuSatiri(if (v.name == arSecili) "✓" else "🔊", "Arapça ses ${no + 1}" + (if (v == arVarsayilan) " · varsayılan" else "") + if (v.isNetworkConnectionRequired) " (internetli)" else "", v.name) {
                    runCatching { t.voice = v }; t.setPitch(sp.getFloat("perde", 1f))
                    sp.edit().putString("ses", v.name).apply()
                    t.speak(arOrnek, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ornek")
                    doldur()
                })
            }
            if (trSesler.isNotEmpty()) {
                ic.addView(etiket("Türkçe ses (anlatım)"), lp(ust = 12, alt = 6))
                val trSecili = sp.getString("trSes", null) ?: trTts?.voice?.name
                trSira.forEachIndexed { no, i -> val v = trSesler[i]
                    ic.addView(menuSatiri(if (v.name == trSecili) "✓" else "🔊", "Türkçe ses ${no + 1}" + (if (v == trVarsayilan) " · varsayılan" else "") + if (v.isNetworkConnectionRequired) " (internetli)" else "", v.name) {
                        val m = trTts ?: return@menuSatiri
                        runCatching { m.voice = v }; m.setPitch(sp.getFloat("perde", 1f))
                        sp.edit().putString("trSes", v.name).apply()
                        m.speak("Be üstün be, be esre bi, be ötre bü", android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ornek")
                        doldur()
                    })
                }
            } else if (turkceAcik()) ic.addView(yazi("Türkçe ses bulunamadı. Telefon ayarlarında Metin okuma çıkışı'ndan Türkçe ses paketini yükleyin.", 12.5f, YAZI2), lp(ust = 10))
            ic.addView(yazi("Ses kalınlığı", 15f, YAZI, true), lp(ust = 12, alt = 8))
            val perdeler = listOf(0.75f, 0.9f, 1f)
            ic.addView(secimSeridi(listOf("Kalın", "Biraz kalın", "Normal"), perdeler.indexOf(sp.getFloat("perde", 1f)).let { if (it < 0) 2 else it }) {
                sp.edit().putFloat("perde", perdeler[it]).apply(); t.setPitch(perdeler[it]); trTts?.setPitch(perdeler[it])
                t.speak(arOrnek, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ornek")
            })
            ic.addView(yazi("İpucu: Erkek ses yoksa \"Kalın\" seçeneği sesi erkek sesine yaklaştırır.", 12f, YAZI2), lp(ust = 8))
        }
        doldur()
        AlertDialog.Builder(this, diyalogTema()).setTitle("Seslendirme sesi").setView(ScrollView(this).apply { addView(ic) })
            .setPositiveButton("Tamam") { _, _ -> if (sayfa == Sayfa.OGREN) goster(Sayfa.OGREN) }.show()
    }

    private fun arapcaSesYok() {
        AlertDialog.Builder(this, diyalogTema()).setTitle("Arapça ses yüklü değil")
            .setMessage("Harflerin seslendirilmesi için telefonun metin okuma (Google Konuşma Hizmetleri) Arapça ses paketi gerekli. Yükleme ekranını açalım mı?")
            .setPositiveButton("Yükle") { _, _ ->
                runCatching { startActivity(Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }.onFailure { toast("Ayarlar > Metin okuma çıkışı'ndan Arapça'yı yükleyin") }
                ttsDurum = 0; tts?.shutdown(); tts = null
            }.setNegativeButton("Vazgeç") { _, _ -> ttsDurum = 0; tts?.shutdown(); tts = null }.show()
    }

    private fun ezListe(satirlar: List<View>) = kart(16).apply {
        setPadding(dp(16), dp(4), dp(16), dp(4))
        satirlar.forEachIndexed { i, v ->
            if (i > 0) addView(View(this@MainActivity).apply { setBackgroundColor(CIZGI) }, lp(-1, dp(1)))
            addView(v, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun hedefCubugu(oran: Float, yukseklik: Int = 7) = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000; progress = (oran * 1000).toInt().coerceIn(0, 1000)
        progressTintList = android.content.res.ColorStateList.valueOf(VURGU); progressBackgroundTintList = android.content.res.ColorStateList.valueOf(CIZGI)
        layoutParams = lp(-1, dp(yukseklik), ust = 7)
    }

    private var ogrenSekme = 0
    private fun ogrenSekmeAc(i: Int) { ogrenSekme = i; tts?.stop(); trTts?.stop(); ilkKaydirma(icerik)?.scrollTo(0, 0); goster(Sayfa.OGREN) }

    private fun ogrenSayfasi(): View {
        trHazirla(); siraliDur()
        val k = kolon()
        k.addView(baslik("Kur'an Öğreniyorum", "Harften ayete adım adım", geri = true))
        k.addView(sekmeCipleri(listOf("Harfler", "Dersler", "Mahreç", "Videolar", "Sınav"), ogrenSekme) { ogrenSekmeAc(it) }, lp(alt = 14))
        when (ogrenSekme) {
            0 -> ogrenHarfler(k)
            1 -> ogrenDersler(k)
            2 -> mahrecIcerik(k)
            3 -> ogrenVideolar(k)
            else -> ogrenSinav(k)
        }
        return kaydirma(k)
    }

    /** Ekrana sığmayınca yana kayan sekmeler; seçili olan görünür yere gelir */
    private fun sekmeCipleri(adlar: List<String>, secili: Int, sec: (Int) -> Unit): View {
        val sira = LinearLayout(this)
        adlar.forEachIndexed { i, ad ->
            sira.addView(yazi(ad, 14.5f, if (i == secili) VURGU_YAZI else YAZI, true).apply {
                gravity = Gravity.CENTER; maxLines = 1; isSelected = i == secili
                background = if (i == secili) yuvarlak(VURGU, dpf(20)) else yuvarlak(KART, dpf(20), dp(1), CIZGI)
                setPadding(dp(16), dp(11), dp(16), dp(11)); setOnClickListener { if (i != secili) sec(i) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; addView(sira)
            post { sira.getChildAt(secili)?.let { scrollTo(it.left - (width - it.width) / 2, 0) } }
        }
    }

    /** İlerleme kartı: öğrenilen harf, biten ders ve kaldığın yerden devam */
    private fun ogrenOzet(devamYazi: String, devam: () -> Unit) = kart(18).apply {
        val c = this@MainActivity
        fun cubuk(ad: String, n: Int, top: Int, ust: Int) {
            addView(LinearLayout(c).apply {
                addView(yazi(ad, 15f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
                addView(yazi("$n / $top", 14f, if (n >= top) VURGU else YAZI2, true))
            }, lp(ust = ust))
            addView(hedefCubugu(n.toFloat() / top))
        }
        cubuk("Öğrendiğin harfler", Ogren.ogrenilenHarfler(c).size, Ogren.HARFLER.size, 0)
        cubuk("Biten dersler", Ogren.tamamSayi(c), Ogren.DERSLER.size, 14)
        addView(anaButon(devamYazi) { devam() }, lp(ust = 18))
    }

    private fun ogrenHarfler(k: LinearLayout) {
        val bilinen = Ogren.ogrenilenHarfler(this)
        val sirada = Ogren.HARFLER.firstOrNull { it.harf !in bilinen }
        k.addView(ogrenOzet(if (sirada == null) "Harfler tamam, sınava geç" else if (bilinen.isEmpty()) "İlk harften başla: ${sirada.ad}" else "Sıradaki harf: ${sirada.ad}") {
            if (sirada == null) ogrenSekmeAc(4) else harfAc(sirada)
        })
        k.addView(yazi("Harfler sağdan sola dizilidir. Birine dokun, sesini duy ve nasıl çıktığını gör.", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4, alt = 12))
        for (dort in Ogren.HARFLER.chunked(4)) {
            val sira = LinearLayout(this)
            for (h in dort.asReversed()) {   // ilk harf sağda
                val tamam = h.harf in bilinen
                sira.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    background = yuvarlak(if (tamam) (VURGU and 0x00FFFFFF) or 0x1F000000 else KART, dpf(18), dp(1), if (tamam) VURGU else CIZGI)
                    setPadding(dp(4), dp(8), dp(4), dp(10))
                    contentDescription = h.ad + if (tamam) ", öğrenildi" else ""
                    addView(harfRozet(h.harf, 36f, YAZI, trHat), LinearLayout.LayoutParams(-1, dp(58)))
                    addView(yazi(h.ad + if (tamam) " ✓" else "", 14f, if (tamam) VURGU else YAZI, true).apply { gravity = Gravity.CENTER; maxLines = 1 })
                    setOnClickListener { harfAc(h) }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
            }
            k.addView(sira, lp(alt = 8))
        }
    }

    private fun ogrenDersler(k: LinearLayout) {
        // Kaldığın yerden devam: ilk tamamlanmamış ders (hepsi bittiyse son açılan)
        val n = Ogren.tamamSayi(this); val top = Ogren.DERSLER.size
        val devam = Ogren.DERSLER.firstOrNull { !Ogren.tamam(this, it.no) } ?: Ogren.DERSLER.firstOrNull { it.no == Ogren.sonDers(this) } ?: Ogren.DERSLER[0]
        fun ac(no: Int) { dersNo = no; dersSoruSifirla(); altSayfa(Sayfa.DERS) }
        k.addView(ogrenOzet(when { n == 0 -> "Başla"; n >= top -> "Tekrar et"; else -> "Devam et" } + ": ${devam.no}. ${devam.baslik}") { ac(devam.no) })
        for (d in Ogren.DERSLER) {
            if (d.no == 1) k.addView(etiket("Temel dersler"), lp(ust = 8, alt = 8))
            if (d.no == 17) k.addView(etiket("İleri dersler"), lp(ust = 14, alt = 8))
            val bitti = Ogren.tamam(this, d.no); val puan = Ogren.enIyi(this, d.no)
            k.addView(kart(14).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(yazi(if (bitti) "✓" else "${d.no}", 16f, if (bitti) VURGU_YAZI else VURGU, true).apply {
                    gravity = Gravity.CENTER; background = yuvarlak(if (bitti) VURGU else (VURGU and 0x00FFFFFF) or 0x22000000, dpf(20))
                }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(yazi(d.baslik, 16f, YAZI, true))
                    val adet = when (d.tur) { 0, 1 -> "${d.ogeler.size} harf"; 3 -> "${Kuran.sureler[d.sure - 1].ayetSayisi} ayet"; else -> "${d.ogeler.size} örnek" }
                    addView(yazi(adet + if (puan >= 0) " · en iyi $puan/5" else "", 13f, YAZI2), lp(ust = 2))
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                // Dersin konusunu gösteren kısa örnek
                val ornek = when (d.tur) { 0 -> d.ogeler.take(3).joinToString(" "); 1 -> "بـ ـبـ ـب"; 3 -> ""; else -> d.ogeler.first() }
                if (ornek.isNotEmpty()) addView(harfRozet(ornek, 24f, VURGU, trHat).apply { background = yuvarlak((VURGU and 0x00FFFFFF) or 0x12000000, dpf(12)) }, LinearLayout.LayoutParams(dp(84), dp(52)))
                setOnClickListener { ac(d.no) }
            })
        }
        k.addView(etiket("Diğer"), lp(ust = 14, alt = 8))
        k.addView(menuSatiri("📚", "Kelime Hazinesi", "${Ogren.bilinenler(this).size} / ${Ogren.TUM_KELIMELER.size} Kur'an kelimesi öğrenildi") { kelimeTest = null; altSayfa(Sayfa.KELIME) })
        k.addView(menuSatiri("🔊", "Seslendirme sesi", "Arapça ve Türkçe ses, erkek/kadın, kalınlık") { sesSec() })
        k.addView(yazi("Seslendirme telefonun Arapça metin okuma sesiyle yapılır; doğru telaffuz için hafız okuyuşunu ve video dersleri de dinleyin.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
    }

    private fun videoAra(d: Ders) = webAc("https://www.youtube.com/results?search_query=" + Uri.encode(d.video))

    private fun ogrenVideolar(k: LinearLayout) {
        k.addView(yazi("Bir konu seç, YouTube'da o konunun anlatımları açılsın. İnternet gerekir.", 13.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 12))
        k.addView(ezListe(Ogren.DERSLER.filter { it.video.isNotEmpty() }.map { d ->
            LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(56); setPadding(0, dp(8), 0, dp(8))
                addView(yazi("${d.no}", 14f, YAZI2, true), LinearLayout.LayoutParams(dp(30), -2))
                addView(yazi(d.baslik, 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                addView(yazi("▶", 14f, 0xFFC4302B.toInt()).apply { gravity = Gravity.CENTER; background = yuvarlak(0x1FC4302B, dpf(18)) }, LinearLayout.LayoutParams(dp(36), dp(36)))
                contentDescription = "${d.baslik} videoları"; setOnClickListener { videoAra(d) }
            }
        }))
        k.addView(ikinciButon("Diyanet'in sesli Elif-Bâ sayfası") { webAc("https://kuran.diyanet.gov.tr/elifba/") }, lp(ust = 4))
    }

    // ---- Sınav: derslerin sorularından 10 karışık soru
    private class OgrenSinav(val konu: Int, val liste: List<OgrenSoru>) { var no = 0; var dogru = 0; val yanlis = ArrayList<OgrenSoru>() }
    private var sinav: OgrenSinav? = null
    private val SINAVLAR = listOf("Karışık" to "Bütün konulardan", "Harfler" to "Harfin adını ve sesini tanıma", "Yazılış" to "Başta, ortada ve sonda şekiller",
        "Harekeler" to "Üstün, esre, ötre, cezm, şedde, tenvin", "Okuma" to "Uzatmalar ve Kur'an'dan kelimeler")

    private fun sinavBaslat(konu: Int) {
        fun sec(dersler: IntRange, n: Int) = dersler.flatMap { no -> soruUret(Ogren.DERSLER.first { it.no == no }) }
            .shuffled().distinctBy { Triple(it.soru, it.dogru, it.dinle == null) }.take(n)
        val l = when (konu) {
            1 -> sec(1..4, 10)
            2 -> (1..4).flatMap { sec(5..5, 5) }.distinctBy { it.soru }.take(10)
            3 -> sec(6..12, 10)
            4 -> sec(13..20, 10)
            else -> (sec(1..4, 3) + sec(5..5, 2) + sec(6..12, 3) + sec(13..20, 2)).shuffled()
        }
        sinav = OgrenSinav(konu, l); ogrenSekmeAc(4)
    }

    private fun ogrenSinav(k: LinearLayout) {
        val t = sinav
        if (t == null) {
            k.addView(yazi("10 soruda ne kadar öğrendiğini gör. Dinleme soruları için sesi aç.", 13.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 12))
            k.addView(ezListe(SINAVLAR.mapIndexed { i, (ad, acik) ->
                LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(13), 0, dp(13))
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(yazi(ad, 16.5f, YAZI, true)); addView(yazi(acik, 13f, YAZI2), lp(ust = 2))
                    }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                    val en = Ogren.sinavEnIyi(this@MainActivity, i)
                    addView(yazi(if (en >= 0) "En iyi $en / 10" else "Başla", 14f, VURGU, true))
                    setOnClickListener { sinavBaslat(i) }
                }
            }))
            return
        }
        val toplam = t.liste.size
        if (t.no >= toplam) {
            k.addView(kart(20).apply {
                addView(yazi("${t.dogru} / $toplam", 40f, VURGU, true).apply { gravity = Gravity.CENTER })
                addView(yazi(if (t.yanlis.isEmpty()) "Hepsini doğru bildin" else "Tekrar bakman gerekenler", 15f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4, alt = 6))
                for (q in t.yanlis) addView(LinearLayout(this@MainActivity).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(yazi(q.ipucu.ifEmpty { q.dogru }, 15f, YAZI), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(TextView(this@MainActivity).apply { text = if (q.secArapca && q.soru.isEmpty()) q.dogru else q.soru; typeface = trHat; textSize = 26f; setTextColor(YAZI) })
                }, lp(ust = 8))
                addView(anaButon("Yeniden dene") { sinavBaslat(t.konu) }, lp(ust = 18))
                addView(ikinciButon("Başka sınav seç") { sinav = null; ogrenSekmeAc(4) }, lp(ust = 8))
            })
            return
        }
        k.addView(LinearLayout(this).apply {
            addView(yazi("${SINAVLAR[t.konu].first} · Soru ${t.no + 1} / $toplam", 14f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(yazi("Doğru: ${t.dogru}", 14f, VURGU, true))
        })
        k.addView(hedefCubugu(t.no.toFloat() / toplam, 6), lp(-1, dp(6), ust = 8, alt = 14))
        val q = t.liste[t.no]
        val c = kart(18)
        c.addView(yazi(q.tarif, 14.5f, YAZI2).apply { gravity = Gravity.CENTER })
        soruCiz(c, q) { dogru ->
            if (dogru) t.dogru++ else t.yanlis.add(q)
            handler.postDelayed({
                if (sinav === t) {
                    t.no++
                    if (t.no >= toplam) Ogren.sinavKaydet(this, t.konu, t.dogru)
                    if (sayfa == Sayfa.OGREN && ogrenSekme == 4) goster(Sayfa.OGREN)
                }
            }, if (dogru) 1100 else 2000)
        }
        k.addView(c)
        k.addView(ikinciButon("Sınavı bırak") { sinav = null; ogrenSekmeAc(4) }, lp(ust = 4))
    }

    private val HARF_ALTIN = Color.parseColor("#F2CC6B")

    /** Harf/hece kutusu; dokununca kısa süre altın renkte yanar. koyu = yeşil-altın harf penceresi için */
    /** Arapça harfi kutunun tam ortasına çizer. Yazı tipinin satır yüksekliğine ve telefonun yazı boyutu
     *  ayarına bakmadan harfin kendi sınırlarını ölçer; harf kutuya sığmazsa küçültür. */
    private fun harfRozet(metin: String, boyutDp: Float, renk: Int, tf: Typeface, golge: Int? = null): View = object : View(this) {
        private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = renk; typeface = tf
            if (golge != null) setShadowLayer(14 * resources.displayMetrics.density, 0f, 0f, golge)
        }
        private val sinir = android.graphics.Rect()
        init { contentDescription = metin }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            boya.textSize = boyutDp * resources.displayMetrics.density
            boya.getTextBounds(metin, 0, metin.length, sinir)
            val sigdir = minOf(1f, w * 0.78f / maxOf(1, sinir.width()), h * 0.78f / maxOf(1, sinir.height()))
            if (sigdir < 1f) { boya.textSize = boya.textSize * sigdir; boya.getTextBounds(metin, 0, metin.length, sinir) }
            c.drawText(metin, (w - sinir.width()) / 2f - sinir.left, (h - sinir.height()) / 2f - sinir.top, boya)
        }
    }

    private fun harfKutu(metin: String, alt: String?, boyut: Float, koyu: Boolean = false, tikla: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        val zemin = if (koyu) yuvarlak(Color.parseColor("#1AFFFFFF"), dpf(16), dp(1), Color.parseColor("#55F2CC6B")) else yuvarlak(KART, dpf(16), dp(1), CIZGI)
        background = zemin
        setPadding(dp(14), dp(8), dp(14), dp(8)); minimumWidth = dp(70)
        val harfTv = yazi(metin, boyut, if (koyu) Color.WHITE else YAZI, false).apply { typeface = trHat; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL }
        addView(harfTv)
        if (alt != null) addView(yazi(alt, 12f, if (koyu) Color.parseColor("#CCFFFFFF") else YAZI2, true).apply { gravity = Gravity.CENTER })
        setOnClickListener {
            val isik = if (koyu) HARF_ALTIN else VURGU
            background = yuvarlak((isik and 0x00FFFFFF) or 0x4D000000, dpf(16), dp(2), isik)
            val eskiRenk = harfTv.currentTextColor
            harfTv.setTextColor(if (koyu) HARF_ALTIN else VURGU)
            harfTv.setShadowLayer(dpf(10), 0f, 0f, isik)
            animate().scaleX(1.1f).scaleY(1.1f).setDuration(120).withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(200).start() }.start()
            postDelayed({ background = zemin; harfTv.setTextColor(eskiRenk); harfTv.setShadowLayer(0f, 0f, 0f, 0) }, 900)
            tikla()
        }
    }

    /** Ders anlatımları ve açıklamalar Türkçe sesle okunur */
    private fun anlatimOku(metin: String) {
        trHazirla()
        val temiz = metin.replace(Regex("[\\u0600-\\u06FF\\u0750-\\u077F]+[\\u0600-\\u06FF\\s]*"), " ").replace(Regex("\\(\\s*\\)"), "").replace(Regex("\\s+"), " ")
        when (trDurum) {
            2 -> { tts?.stop(); arapSonra = null; trTts?.speak(temiz, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "anlatim") }
            1 -> trBekleyen = temiz
            else -> toast("Türkçe ses yüklü değil")
        }
    }

    /** Harekesiz harfin üstünlü yazılışı (ش → شَ, ا → أَ); Öğren bölümünde harekesiz harfler böyle okunur */
    private fun ustunlu(h: ElifHarf) = (if (h.harf == "ا") "أ" else h.harf) + "\u064E"
    private fun harfUstunOku(h: ElifHarf) = seslendirArapca(ustunlu(h), null)

    /** Harfin adını Türkçe ses söyler ("Elif", "Be", "Te") */
    private fun harfAdiTurkce(h: ElifHarf) {
        hazirOynatici?.let { runCatching { it.stop() }; it.release(); hazirOynatici = null }
        anlatimOku(h.ad)
    }

    private var harfSecili = "ا"
    private var harfDonus = Sayfa.OGREN
    private var harfKaydirma = 0

    /** Harfin sayfasını açar; geri tuşu açıldığı yere döner */
    private fun harfAc(h: ElifHarf) {
        if (sayfa != Sayfa.HARF) { harfDonus = sayfa; harfKaydirma = ilkKaydirma(icerik)?.scrollY ?: 0; siraliDur() } else ilkKaydirma(icerik)?.scrollTo(0, 0)
        harfSecili = h.harf; goster(Sayfa.HARF); harfAdiTurkce(h)
    }

    private fun harfSayfasi(): View {
        trHazirla()
        val i = Ogren.HARFLER.indexOfFirst { it.harf == harfSecili }.coerceAtLeast(0); val h = Ogren.HARFLER[i]
        val m = Ogren.mahrecBilgi(h.harf); val sf = m?.let { Mahrec.sifatlar(it) }.orEmpty()
        val kalin = sf.any { "(kalın)" in it }; val tamam = h.harf in Ogren.ogrenilenHarfler(this)
        val k = kolon()
        k.addView(baslik("${h.ad} harfi", "${i + 1} / ${Ogren.HARFLER.size}", geri = true))

        // Harf, adı ve dinleme
        k.addView(kart(18).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(harfRozet(h.harf, 84f, VURGU, trHat).apply {
                background = yuvarlak((VURGU and 0x00FFFFFF) or 0x14000000, dpf(28)); setOnClickListener { harfAdiTurkce(h) }
            }, LinearLayout.LayoutParams(dp(150), dp(150)))
            addView(yazi(h.ad, 28f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 12))
            addView(yazi(listOfNotNull(m?.bolge, if (kalin) "kalın harf" else "ince harf", if (h.birlesir) null else "sonrakiyle birleşmez").joinToString(" · "), 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            addView(LinearLayout(this@MainActivity).apply {
                addView(ikinciButon("Adını dinle") { harfAdiTurkce(h) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
                addView(ikinciButon("Sesini dinle") { harfUstunOku(h) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
            }, lp(ust = 16))
            fun degistir() { Ogren.harfOgren(this@MainActivity, h.harf, !tamam); goster(Sayfa.HARF) }
            addView(if (tamam) ikinciButon("✓ Bu harfi öğrendin") { degistir() } else anaButon("Öğrendim") { degistir() }, lp(ust = 10))
        })

        // Yan yana eşit kutular; Arapça okuma yönünde sağdan sola
        fun bolum(ad: String, icerikKur: LinearLayout.() -> Unit) = k.addView(kart(16).apply { addView(yazi(ad, 17f, YAZI, true)); icerikKur() })
        fun sira(kutular: List<LinearLayout>) = LinearLayout(this).apply {
            for (b in kutular.asReversed()) { b.setPadding(dp(2), dp(8), dp(2), dp(10)); addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(3); marginEnd = dp(3) }) }
        }
        val tb = if (h.harf == "ا") "أ" else h.harf
        bolum("Harekeyle okunuşu") {
            val cezmli = if (h.harf == "ا") "أَبْ" else "أَ" + h.harf + "\u0652"
            addView(sira(listOf(tb + "\u064E" to "Üstün", tb + "\u0650" to "Esre", tb + "\u064F" to "Ötre", cezmli to "Cezm").map { (x, ad) ->
                harfKutu(x, ad + (Ogren.okunus(x)?.let { "\n$it" } ?: ""), 30f) { seslendir(x) }
            }), lp(ust = 10))
            addView(yazi("Dinlemek için kutuya dokun.", 12f, YAZI2), lp(ust = 8))
        }
        bolum("Kelimede yazılışı") {
            addView(sira(Ogren.yazilislar(h).map { (yer, sekil) -> harfKutu(sekil, yer, 30f) { harfUstunOku(h) } }), lp(ust = 10))
            if (!h.birlesir) addView(yazi("Bu harf yalnız kendinden önceki harfe bağlanır, sonrakiyle birleşmez.", 13f, YAZI2), lp(ust = 8))
        }
        if (m != null) bolum("Sesi nereden çıkar?") {
            addView(MahrecCizim(this@MainActivity, h.harf, VURGU, CIZGI, YAZI), LinearLayout.LayoutParams(dp(230), -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) })
            addView(yazi(m.mahrec, 15.5f, YAZI).apply { setLineSpacing(0f, 1.18f) }, lp(ust = 10))
            if (m.dikkat.isNotEmpty()) addView(yazi("Dikkat: ${m.dikkat}", 14f, YAZI2).apply { setLineSpacing(0f, 1.15f) }, lp(ust = 8))
            if (sf.isNotEmpty()) addView(yazi("Sıfatları: " + sf.joinToString(" · "), 13f, YAZI2), lp(ust = 8))
            addView(ikinciButon("Açıklamayı dinle") { anlatimOku("${h.ad} harfi. ${m.mahrec} ${if (m.dikkat.isNotEmpty()) "Dikkat: " + m.dikkat else ""}") }, lp(ust = 12))
        }
        val ornekler = Ogren.ornekKelimeler(h)
        if (ornekler.isNotEmpty()) bolum("Kur'an'dan kelimeler") {
            for (w in ornekler) addView(LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(4))
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(yazi(w.okunus, 15f, YAZI, true)); addView(yazi(w.anlam, 13f, YAZI2), lp(ust = 1))
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                addView(TextView(this@MainActivity).apply { text = w.ar; typeface = trHat; textSize = 28f; setTextColor(YAZI) })
                setOnClickListener { seslendir(w.ar) }
            })
        }
        val onceki = Ogren.HARFLER.getOrNull(i - 1); val sonraki = Ogren.HARFLER.getOrNull(i + 1)
        k.addView(LinearLayout(this).apply {
            if (onceki != null) addView(ikinciButon("‹ ${onceki.ad}") { harfAc(onceki) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
            if (sonraki != null) addView(anaButon("${sonraki.ad} ›") { harfAc(sonraki) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
        }, lp(ust = 4))
        return kaydirma(k)
    }

    // Alıştırma: 5 soru, tekrar etmeyen hedefler; "dinle-seç" ve "gör-seç" soruları karışık
    private class OgrenSoru(val soru: String, val soruArapca: Boolean, val secenekler: List<String>, val secArapca: Boolean,
                            val dogru: String, val ipucu: String, val dinle: (() -> Unit)?, val dogruSesi: (() -> Unit)?, tur: Int) {
        val tarif = when {
            dinle != null -> "Dinleyin ve duyduğunuzu seçin"
            tur == 0 -> "Bu harfin adı nedir?"
            tur == 1 -> "Bu şekil hangi harfin yazılışı?"
            else -> "Bu nasıl okunur?"
        }
    }

    private var soruNo = 0
    private var soruDogru = 0
    private var soruListe: List<OgrenSoru> = emptyList()
    private fun dersSoruSifirla() { soruNo = 0; soruDogru = 0; soruListe = emptyList() }

    private fun secenekUret(dogru: String, havuz: List<String>): List<String> =
        (havuz.filter { it != dogru }.distinct().shuffled().take(3) + dogru).shuffled()

    private fun soruUret(d: Ders): List<OgrenSoru> {
        val liste = ArrayList<OgrenSoru>()
        when (d.tur) {
            0 -> {
                val harfler = d.ogeler.mapNotNull { Ogren.harf(it) }
                val hedefler = (harfler.shuffled() + harfler.shuffled()).take(5)
                hedefler.forEachIndexed { i, h ->
                    if (i % 2 == 0) liste.add(OgrenSoru("", false, secenekUret(h.harf, harfler.map { it.harf }), true, h.harf, h.ad,
                        { harfUstunOku(h) }, { harfUstunOku(h) }, d.tur))
                    else liste.add(OgrenSoru(h.harf, true, secenekUret(h.ad, harfler.map { it.ad }), false, h.ad, h.ad,
                        null, { harfUstunOku(h) }, d.tur))
                }
            }
            1 -> {
                val hedefler = Ogren.HARFLER.shuffled().take(5)
                for (h in hedefler) {
                    val sekiller = Ogren.yazilislar(h).filter { it.first != "Tek" }
                    val (yer, sekil) = sekiller.random()
                    liste.add(OgrenSoru(sekil, true, secenekUret(h.harf, Ogren.HARFLER.map { it.harf }), true, h.harf, "${h.ad} · ${yer.lowercase(java.util.Locale("tr"))}",
                        null, { harfUstunOku(h) }, d.tur))
                }
            }
            else -> {
                // Tek kelimelik öğe 4'ten azsa (ör. Lafzatullah dersi) seçenekler eksik kalmasın diye tüm öğeler kullanılır
                val havuz = Ogren.alistirmaHavuzu(d)
                val okunurlar = havuz.filter { Ogren.okunus(it) != null }
                val hedefler = Ogren.hedefSec(havuz, 5)
                hedefler.forEachIndexed { i, o ->
                    val ok = Ogren.okunus(o)
                    if (i % 2 == 1 && ok != null && okunurlar.size >= 4)
                        liste.add(OgrenSoru(o, true, secenekUret(ok, okunurlar.mapNotNull { Ogren.okunus(it) }), false, ok, ok,
                            null, { seslendir(o) }, d.tur))
                    else liste.add(OgrenSoru("", false, secenekUret(o, havuz), true, o, Ogren.not(d, o) ?: ok ?: "",
                        { seslendir(o) }, { seslendir(o) }, d.tur))
                }
            }
        }
        return liste
    }

    /** Türkçe seçenek kutusu */
    private fun metinKutu(metin: String): TextView = yazi(metin, 16f, YAZI, true).apply {
        gravity = Gravity.CENTER; setPadding(dp(16), dp(12), dp(16), dp(12)); minWidth = dp(70)
        background = yuvarlak(KART, dpf(16), dp(1), CIZGI)
    }

    private fun alistirmaCiz(kap: LinearLayout, d: Ders) {
        kap.removeAllViews()
        kap.addView(yazi("Alıştırma", 17f, YAZI, true))
        if (soruListe.isEmpty()) soruListe = soruUret(d)
        val toplam = soruListe.size
        if (soruNo >= toplam) {
            val gecti = soruDogru >= toplam - 1
            Ogren.enIyiKaydet(this, d.no, soruDogru)
            kap.addView(yazi(if (gecti) "Tebrikler! $toplam sorudan $soruDogru doğru. Ders tamamlandı ✓" else "$toplam sorudan $soruDogru doğru. Dersi tamamlamak için en az ${toplam - 1} doğru gerekli.", 15f, if (gecti) VURGU else YAZI2, true), lp(ust = 8))
            kap.addView(ikinciButon("Tekrar dene") { dersSoruSifirla(); alistirmaCiz(kap, d) }, lp(ust = 10))
            if (gecti && !Ogren.tamam(this, d.no)) { Ogren.tamamla(this, d.no); handler.postDelayed({ if (sayfa == Sayfa.DERS && dersNo == d.no) goster(Sayfa.DERS) }, 300) }
            return
        }
        val q = soruListe[soruNo]
        kap.addView(yazi("Soru ${soruNo + 1} / $toplam · ${q.tarif}", 13f, YAZI2), lp(ust = 4))
        val liste = soruListe
        soruCiz(kap, q) { dogru ->
            if (dogru) soruDogru++
            handler.postDelayed({
                // Bu arada ders değiştiyse ya da alıştırma sıfırlandıysa yeni dersin sayacına dokunma
                if (dersNo == d.no && soruListe === liste) { soruNo++; if (sayfa == Sayfa.DERS) alistirmaCiz(kap, d) }
            }, if (dogru) 1100 else 2000)
        }
    }

    /** Sorunun kendisi ve seçenekleri; ilk cevapta doğru ve yanlış renklenir, sonuç cevap'a gider */
    private fun soruCiz(kap: LinearLayout, q: OgrenSoru, cevap: (Boolean) -> Unit) {
        q.dinle?.let { f -> kap.addView(anaButon("🔊 Dinle") { f() }, lp(ust = 10)) }
        if (q.soru.isNotEmpty()) kap.addView(yazi(q.soru, 44f, YAZI).apply {
            gravity = Gravity.CENTER; typeface = trHat; textDirection = View.TEXT_DIRECTION_RTL
        }, lp(ust = 10))
        val ak = KelimeAkis(this, dp(8))
        var cevaplandi = false
        val kutular = HashMap<String, View>()
        for (s in q.secenekler) {
            val kutu: View = if (q.secArapca) harfKutu(s, null, 30f) {} else metinKutu(s)
            kutular[s] = kutu
            kutu.setOnClickListener {
                if (cevaplandi) return@setOnClickListener
                cevaplandi = true
                val dogru = s == q.dogru
                kutu.background = yuvarlak(if (dogru) (VURGU and 0x00FFFFFF) or 0x55000000 else 0x55C0392B, dpf(16), dp(2), if (dogru) VURGU else 0xFFC0392B.toInt())
                if (!dogru) kutular[q.dogru]?.background = yuvarlak((VURGU and 0x00FFFFFF) or 0x55000000, dpf(16), dp(2), VURGU)
                if (!dogru && q.ipucu.isNotEmpty()) toast("Doğrusu: ${q.ipucu}")
                q.dogruSesi?.invoke()
                cevap(dogru)
            }
            ak.addView(kutu)
        }
        kap.addView(ak, lp(ust = 12))
    }

    private val IHLAS = listOf("قُلْ هُوَ اللّٰهُ اَحَدٌۚ", "اَللّٰهُ الصَّمَدُۚ", "لَمْ يَلِدْ وَلَمْ يُولَدْۙ", "وَلَمْ يَكُنْ لَهُ كُفُوًا اَحَدٌ")

    /** Dersin ayetleri: Diyanet metninden (yoksa İhlâs için yedek) */
    private fun dersAyetleri(d: Ders): List<String> {
        val l = ArrayList<String>()
        if (d.sure > 0) { var i = 1; while (i < 300) { val m = Kuran.diyanetMetin(this, d.sure, i) ?: break; l.add(m); i++ } }
        return if (l.isEmpty() && d.sure == 112) IHLAS else l
    }

    private fun ayetCal(sure: Int, ayet: Int, bitti: (() -> Unit)? = null) {
        medyaDurdur()
        val mp = android.media.MediaPlayer(); medya = mp
        runCatching {
            val kaynak = SesOnbellek.kaynak(this, ayar.hafiz, sure, ayet)
            mp.setDataSource(kaynak)
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { if (medya === mp) { medyaDurdur(); bitti?.invoke() } }
            mp.setOnErrorListener { _, _, _ -> toast("Ses çalınamadı (internet gerekli)"); medyaDurdur(); true }
            mp.prepareAsync()
        }.onFailure { medyaDurdur(); toast("Ses çalınamadı") }
    }

    // ---- Sırayla dinleme (kelimeler ve ayetler)
    private var siraliJeton = 0
    private fun siraliDur() { siraliJeton++ }

    private fun siraliOyna(kutular: List<View>, metinler: List<String>, i: Int, jeton: Int) {
        if (jeton != siraliJeton || i >= kutular.size || (sayfa != Sayfa.DERS && sayfa != Sayfa.KELIME)) return
        kutular[i].performClick()
        handler.postDelayed({ siraliOyna(kutular, metinler, i + 1, jeton) }, 1200L + metinler[i].length * 110L)
    }

    private fun sureSirali(d: Ders, kartlar: List<View>, i: Int, jeton: Int) {
        if (jeton != siraliJeton || sayfa != Sayfa.DERS || dersNo != d.no) { kartlar.forEach { it.alpha = 1f }; return }
        if (i >= kartlar.size) { kartlar.forEach { it.alpha = 1f }; return }
        kartlar.forEachIndexed { j, v -> v.alpha = if (j == i) 1f else 0.5f }
        kartlar[i].post { gorunureKaydir(kartlar[i]) }
        ayetCal(d.sure, i + 1) { sureSirali(d, kartlar, i + 1, jeton) }
    }

    private var anlatilanDers = -1

    private fun dersSayfasi(): View {
        trHazirla(); siraliDur()
        val d = Ogren.DERSLER.firstOrNull { it.no == dersNo } ?: Ogren.DERSLER[0]
        Ogren.sonDersKaydet(this, d.no)
        if (anlatilanDers != d.no) { anlatilanDers = d.no; handler.postDelayed({ if (sayfa == Sayfa.DERS && dersNo == d.no) anlatimOku(Ogren.SESLI[d.no] ?: d.aciklama) }, 400) }
        val k = kolon()
        k.addView(baslik("${d.no}. ${d.baslik}", if (Ogren.tamam(this, d.no)) "Tamamlandı ✓" else d.ozet, geri = true))
        val ac = kart(16)
        ac.addView(yazi(d.aciklama, 14.5f, YAZI).apply { setLineSpacing(0f, 1.15f) })
        ac.addView(yazi("🔊 Anlatımı dinle", 14f, VURGU, true).apply { setPadding(0, dp(10), 0, 0); setOnClickListener { anlatimOku(Ogren.SESLI[d.no] ?: d.aciklama) } })
        ac.addView(ikinciButon("▶ Video dersini izle") { videoAra(d) }, lp(ust = 12))
        ac.addView(ikinciButon("🔊 Diyanet Elif-Bâ'da sesli dinle") { webAc("https://kuran.diyanet.gov.tr/elifba/") }, lp(ust = 8))
        k.addView(ac)
        when (d.tur) {
            0 -> {
                k.addView(yazi("Harfe dokunun: sesini dinleyin, nasıl çıktığını görün", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4, alt = 8))
                val ak = KelimeAkis(this, dp(8))
                for (hs in d.ogeler) Ogren.harf(hs)?.let { h -> ak.addView(harfKutu(h.harf, h.ad, 40f) { harfAc(h) }) }
                k.addView(ak)
            }
            1 -> for (h in Ogren.HARFLER) {
                val c = kart(12).apply { setOnClickListener { harfAc(h) } }
                c.addView(yazi(h.ad + if (!h.birlesir) "  ·  birleşmez" else "", 14f, YAZI, true))
                val ak = KelimeAkis(this, dp(6))
                for ((yer, sekil) in Ogren.yazilislar(h)) ak.addView(harfKutu(sekil, yer, 26f) { harfAdiTurkce(h) })
                c.addView(ak, lp(ust = 6))
                k.addView(c)
            }
            2 -> {
                k.addView(yazi("Önce kendiniz okuyun, sonra dokunup dinleyin", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4, alt = 8))
                val ak = KelimeAkis(this, dp(8))
                val kutular = ArrayList<View>()
                for (o in d.ogeler) {
                    val kt = harfKutu(o, Ogren.not(d, o), if (o.length > 6) 26f else 34f) { seslendir(o) }
                    kutular.add(kt); ak.addView(kt)
                }
                k.addView(ikinciButon("▶ Hepsini sırayla dinle") { siraliDur(); siraliOyna(kutular, d.ogeler, 0, siraliJeton) }, lp(alt = 10))
                k.addView(ak)
            }
            else -> {
                val ayetler = dersAyetleri(d)
                val meal = Mushaf.gomuluMeal(this, "tr.diyanet")
                val kartlar = ArrayList<View>()
                if (ayetler.size > 1) k.addView(anaButon("▶ ${hafizAdi()} sûreyi baştan okusun") {
                    siraliDur(); sureSirali(d, kartlar, 0, siraliJeton) }, lp(alt = 10))
                ayetler.forEachIndexed { i, a ->
                    val c = kart(14)
                    c.addView(yazi(a, 28f, YAZI).apply { typeface = trHat; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(dpf(8), 1f) })
                    meal[d.sure * 1000 + i + 1]?.let { c.addView(yazi("${i + 1}. $it", 13f, YAZI2).apply { setLineSpacing(0f, 1.1f) }, lp(ust = 6)) }
                    c.addView(yazi("▶ ${hafizAdi()} okusun", 14f, VURGU, true).apply { setPadding(0, dp(8), 0, 0); setOnClickListener { siraliDur(); kartlar.forEach { v -> v.alpha = 1f }; ayetCal(d.sure, i + 1) } })
                    kartlar.add(c); k.addView(c)
                }
            }
        }
        if ((d.tur == 0 || d.tur == 1 || d.tur == 2) && d.alistirma) {
            val kap = kart(16)
            k.addView(kap, lp(ust = 6))
            alistirmaCiz(kap, d)
        } else if (!Ogren.tamam(this, d.no)) {
            k.addView(anaButon("Dersi tamamladım ✓") { Ogren.tamamla(this, d.no); toast("Ders tamamlandı"); goster(Sayfa.DERS) }, lp(ust = 10))
        }
        val nav = LinearLayout(this)
        if (d.no > 1) nav.addView(ikinciButon("‹ Önceki ders") { siraliDur(); medyaDurdur(); dersNo = d.no - 1; dersSoruSifirla(); goster(Sayfa.DERS) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        if (d.no < Ogren.DERSLER.size) nav.addView(anaButon("Sonraki ders ›") { siraliDur(); medyaDurdur(); dersNo = d.no + 1; dersSoruSifirla(); goster(Sayfa.DERS) }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(nav, lp(ust = 14))
        return kaydirma(k)
    }

    // ---- Kelime Hazinesi
    private class KelimeTest(val liste: List<KuranKelime>, val havuz: List<KuranKelime>) { var no = 0; var dogru = 0 }
    private var kelimeTest: KelimeTest? = null
    private var kelimeKategori = 0

    /** havuz: tüm kelimeler ya da seçili kategori; önce henüz öğrenilmeyenler sorulur */
    private fun kelimeTestBaslat(havuz: List<KuranKelime> = Ogren.TUM_KELIMELER) {
        val bilinen = Ogren.bilinenler(this)
        val tum = havuz
        kelimeTest = KelimeTest((tum.filter { it.ar !in bilinen }.shuffled() + tum.filter { it.ar in bilinen }.shuffled()).take(10), havuz)
        goster(Sayfa.KELIME)
    }

    private fun kelimeSayfasi(): View {
        trHazirla(); siraliDur()
        val k = kolon()
        k.addView(baslik("Kelime Hazinesi", "Kur'an'da sık geçen kelimeler", geri = true))
        val t = kelimeTest
        if (t != null) { kelimeTestCiz(k, t); return kaydirma(k) }
        val bilinen = Ogren.bilinenler(this)
        val ust = kart(16)
        ust.addView(yazi("${bilinen.size} / ${Ogren.TUM_KELIMELER.size} kelime öğrenildi", 16f, YAZI, true))
        ust.addView(yazi("Testte doğru bildiğiniz kelimeler ✓ ile işaretlenir. Test önce henüz öğrenmediklerinizi sorar. İşareti kaldırmak için kelimeye uzun basın.", 12.5f, YAZI2), lp(ust = 6))
        ust.addView(anaButon("🧠 Kelime testi (10 soru)") { kelimeTestBaslat() }, lp(ust = 12))
        k.addView(ust)
        val kisa = listOf("İsim", "Fiil", "Kısa", "Zamir", "Sıfat", "İman", "Kâinat", "İnsan")
        val kats = Ogren.KELIMELER
        if (kelimeKategori !in kats.indices) kelimeKategori = 0
        k.addView(secimSeridi(kats.indices.map { kisa.getOrElse(it) { kats[it].first } }, kelimeKategori) { kelimeKategori = it; goster(Sayfa.KELIME) }, lp(ust = 10, alt = 8))
        val (katAd, liste) = kats[kelimeKategori]
        val katBilinen = liste.count { it.ar in bilinen }
        k.addView(etiket("$katAd · ${liste.size} kelime · $katBilinen öğrenildi"), lp(alt = 6))
        val satirlar = ArrayList<View>()
        k.addView(ikinciButon("▶ Hepsini sırayla dinle") { siraliDur(); siraliOyna(satirlar, liste.map { it.ar }, 0, siraliJeton) }, lp(alt = 8))
        if (liste.size >= 4) k.addView(ikinciButon("🧠 Bu kategoriden test") { kelimeTestBaslat(liste) }, lp(alt = 8))
        for (w in liste) {
            val c = kart(12)
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sol.addView(yazi((if (w.ar in bilinen) "✓ " else "") + w.okunus, 15f, if (w.ar in bilinen) VURGU else YAZI, true))
            sol.addView(yazi(w.anlam, 13.5f, YAZI2), lp(ust = 2))
            r.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(yazi(w.ar, 28f, YAZI).apply { typeface = trHat; textDirection = View.TEXT_DIRECTION_RTL })
            c.addView(r)
            c.setOnClickListener {
                c.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120).withEndAction { c.animate().scaleX(1f).scaleY(1f).setDuration(180).start() }.start()
                seslendirArapca(w.ar, null)
            }
            // Uzun basınca öğrenildi işareti açılır/kapanır
            c.setOnLongClickListener {
                if (w.ar in bilinen) { Ogren.bilinmedi(this, w.ar); toast("${w.okunus}: öğrenilecekler listesine alındı") }
                else { Ogren.bilindi(this, w.ar); toast("${w.okunus}: öğrenildi ✓") }
                goster(Sayfa.KELIME); true
            }
            satirlar.add(c); k.addView(c, lp(alt = 6))
        }
        return kaydirma(k)
    }

    private fun kelimeTestCiz(k: LinearLayout, t: KelimeTest) {
        val c = kart(16)
        if (t.no >= t.liste.size) {
            c.addView(yazi("Test bitti: ${t.liste.size} sorudan ${t.dogru} doğru", 17f, if (t.dogru >= t.liste.size - 2) VURGU else YAZI, true))
            c.addView(yazi("Öğrenilen kelime: ${Ogren.bilinenler(this).size} / ${Ogren.TUM_KELIMELER.size}", 13f, YAZI2), lp(ust = 6))
            c.addView(anaButon("Yeni test") { kelimeTestBaslat(t.havuz) }, lp(ust = 12))
            c.addView(ikinciButon("Kelime listesine dön") { kelimeTest = null; goster(Sayfa.KELIME) }, lp(ust = 8))
            k.addView(c); return
        }
        val w = t.liste[t.no]
        // Her üçüncü soru ters: Türkçe anlam gösterilir, Arapça kelime seçilir
        val ters = t.no % 3 == 2
        c.addView(yazi("Soru ${t.no + 1} / ${t.liste.size} · " + if (ters) "Bu anlamdaki kelime hangisi?" else "Anlamı hangisi?", 13f, YAZI2))
        if (ters) c.addView(yazi(w.anlam, 22f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 12, alt = 4))
        else {
            c.addView(yazi(w.ar, 46f, YAZI).apply {
                gravity = Gravity.CENTER; typeface = trHat; textDirection = View.TEXT_DIRECTION_RTL
                setOnClickListener { seslendirArapca(w.ar, null) }
            }, lp(ust = 8))
            c.addView(yazi("🔊 dokunup dinleyin", 12f, VURGU).apply { gravity = Gravity.CENTER; setOnClickListener { seslendirArapca(w.ar, null) } })
        }
        // Çeldiriciler anlamca doğru cevaba benzemez ("büyük" ile "büyük, yüce" aynı soruda çıkmaz)
        val secenekler = (Ogren.celdiriciler(w) + w).shuffled()
        var cevaplandi = false
        val kutular = HashMap<String, View>()
        val ak = KelimeAkis(this, dp(8))
        for (s in secenekler) {
            val kt: View = if (ters) harfKutu(s.ar, null, 30f) {} else metinKutu(s.anlam)
            kutular[s.ar] = kt
            kt.setOnClickListener {
                if (cevaplandi) return@setOnClickListener
                cevaplandi = true
                val dogru = s.ar == w.ar
                if (dogru) { t.dogru++; Ogren.bilindi(this, w.ar) }
                kt.background = yuvarlak(if (dogru) (VURGU and 0x00FFFFFF) or 0x55000000 else 0x55C0392B, dpf(16), dp(2), if (dogru) VURGU else 0xFFC0392B.toInt())
                if (!dogru) kutular[w.ar]?.background = yuvarlak((VURGU and 0x00FFFFFF) or 0x55000000, dpf(16), dp(2), VURGU)
                if (!dogru) toast("Doğrusu: ${w.okunus} · ${w.anlam}")
                seslendirArapca(w.ar, null)
                handler.postDelayed({ if (sayfa == Sayfa.KELIME && kelimeTest === t) { t.no++; goster(Sayfa.KELIME) } }, if (dogru) 1100 else 2200)
            }
            if (ters) ak.addView(kt) else c.addView(kt, lp(ust = 8))
        }
        if (ters) c.addView(ak, lp(ust = 10))
        k.addView(c)
        c.addView(ikinciButon("Testi bitir") { kelimeTest = null; goster(Sayfa.KELIME) }, lp(ust = 12))
    }

    // ---- Dinle & Tekrar: kelime kelime takip
    private var dinleTv: TextView? = null
    private var dinleSpan: Any? = null
    private var dinleSonMetin: CharSequence? = null
    private var dinleSonKelime = -1
    private var dinleAralik: IntRange? = null   // tam sayfada çalan ayetin metindeki yeri: kelime takibi yalnız bu aralıkta

    private fun dinleVurguTemizle() {
        dinleSpan?.let { sp -> (dinleTv?.text as? android.text.Spannable)?.removeSpan(sp) }
        dinleSpan = null; dinleSonKelime = -1; dinleSonMetin = null
    }

    private fun arapHarfMi(c: Char) = c in '\u0621'..'\u064A' || c in '\u0671'..'\u06D3'

    /** Kelimenin söylenme süresi için ağırlık: harf sayısı, şedde ve med işaretleri ağırlığı artırır */
    private fun kelimeAgirlik(k: CharSequence): Float {
        var w = 0.4f
        for (ch in k) when {
            arapHarfMi(ch) -> w += 1f
            ch == '\u0651' -> w += 0.8f
            ch == '\u0653' || ch == '\u0670' || ch == '\u06E4' -> w += 1.4f
        }
        return w
    }

    /** Çalan ayetin kelimelerini ses ilerledikçe işaretler ve gerekirse ekranı kaydırır (süreler kelime uzunluğundan tahmin edilir) */
    private fun dinleIzle(mp: android.media.MediaPlayer) {
        val adim = object : Runnable {
            override fun run() {
                if (medya !== mp) { dinleVurguTemizle(); return }
                val tv = dinleTv
                if (tv != null && tv.isAttachedToWindow) runCatching {
                    val metin = tv.text
                    val kel = ArrayList<IntRange>(); var i = 0; val n = metin.length
                    while (i < n) {
                        while (i < n && (metin[i] == ' ' || metin[i] == '\u00a0')) i++
                        if (i >= n) break
                        val b = i
                        while (i < n && metin[i] != ' ' && metin[i] != '\u00a0') i++
                        val ar = dinleAralik
                        if ((ar == null || (b >= ar.first && i <= ar.last + 1)) && metin.subSequence(b, i).any { arapHarfMi(it) }) kel.add(b until i)
                    }
                    val sure = mp.duration
                    if (kel.isNotEmpty() && sure > 0) {
                        val ag = kel.mapIndexed { j, r -> kelimeAgirlik(metin.subSequence(r.first, r.last + 1)) * (if (j == kel.size - 1) 1.6f else 1f) }
                        val toplam = ag.sum()
                        val t = mp.currentPosition.toFloat() / sure
                        val u = ((t - 0.04f) / 0.92f).coerceIn(0f, 1f) * toplam
                        var kum = 0f; var idx = kel.size - 1
                        for (j in ag.indices) { kum += ag[j]; if (u < kum) { idx = j; break } }
                        if (idx != dinleSonKelime || metin !== dinleSonMetin) {
                            dinleSpan?.let { sp -> (metin as? android.text.Spannable)?.removeSpan(sp) }
                            val sp = metin as? android.text.Spannable
                            if (sp != null) {
                                val span = android.text.style.BackgroundColorSpan((VURGU and 0x00FFFFFF) or 0x55000000)
                                sp.setSpan(span, kel[idx].first, kel[idx].last + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                dinleSpan = span
                            }
                            dinleSonKelime = idx; dinleSonMetin = metin
                            gorunureKaydir(tv, kel[idx].first)
                        }
                    }
                }
                handler.postDelayed(this, 60)
            }
        }
        dinleVurguTemizle()
        handler.post(adim)
    }

    /** Çalan yer ekran dışına çıktıysa onu içeren kaydırma alanını o yere kaydırır (metin verilirse ilgili satıra) */
    private fun gorunureKaydir(v: View, ofset: Int = -1) {
        var y = 0; var cur: View = v; var sv: ScrollView? = null
        while (true) {
            y += cur.top
            val par = cur.parent as? View ?: return
            if (par is ScrollView) { sv = par; break }
            cur = par
        }
        val kaydir = sv ?: return
        var ust = y; var alt = y + v.height
        val lay = (v as? TextView)?.layout
        if (ofset >= 0 && lay != null) {
            val satir = lay.getLineForOffset(ofset.coerceAtMost(lay.text.length))
            ust = y + lay.getLineTop(satir); alt = y + lay.getLineBottom(satir)
        }
        if (ust < kaydir.scrollY + dp(48) || alt > kaydir.scrollY + kaydir.height - dp(110))
            kaydir.smoothScrollTo(0, (ust - kaydir.height / 3).coerceAtLeast(0))
    }

    // ---- Dinle & Tekrar
    private fun ezberSesCal(alan: LinearLayout) {
        val a = ezberAyetler.getOrNull(ezberAyet) ?: return
        medya?.let { runCatching { it.stop() }; it.release() }
        val mp = android.media.MediaPlayer(); medya = mp
        mikDugme?.text = "■"
        try {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            val kaynak = SesOnbellek.kaynak(this, ayar.hafiz, ezberSure, a.no)
            mp.setDataSource(kaynak)
            if (kaynak.startsWith("http")) SesOnbellek.arkaplandaIndir(this, ayar.hafiz, ezberSure, a.no)
            mp.setOnPreparedListener { p -> runCatching { if (ayar.ezberHiz != 1f) p.playbackParams = p.playbackParams.setSpeed(ayar.ezberHiz) }; p.start(); dinleIzle(mp) }
            mp.setOnCompletionListener {
                if (medya !== mp) return@setOnCompletionListener
                dinleVurguTemizle()
                tekrarKalan--
                when {
                    tekrarKalan > 0 -> ezberSesCal(alan)
                    // Sürekli okuma: ayet bitince sıradaki ayete geçilir
                    ayar.ezberSurekli && sayfa == Sayfa.EZBER_CALIS && ezberMod == 2 && ezberAyet < ezberAyetler.size - 1 -> ayeteGec(alan, ezberAyet + 1)
                    ayar.ezberSurekli -> { medyaDurdur(); mikDugme?.text = "▶"; toast("Okuma bitti") }
                    else -> { medyaDurdur(); mikDugme?.text = "▶"; toast("Şimdi ezberden okumayı deneyin") }
                }
            }
            mp.setOnErrorListener { _, _, _ -> toast("Ses çalınamadı (internet gerekli)"); medyaDurdur(); mikDugme?.text = "▶"; true }
            mp.prepareAsync()
        } catch (e: Exception) { medyaDurdur(); mikDugme?.text = "▶" }
    }

    // ------------------------------------------------------------------ TEBRİK KARTLARI

    private var tebrikSecili = "Cuma"
    private var tebrikMesaj = 0
    private var tebrikStil = 0

    private val TEBRIK_MESAJLARI = linkedMapOf(
        "Cuma" to listOf(
            "Allah'ım; bu mübarek gün hürmetine kalplerimize huzur, hanelerimize bereket ver.",
            "Cumanız mübarek olsun. Rabbim dualarımızı kabul, günahlarımızı mağfiret eylesin.",
            "Haftanın bayramı Cuma'nız hayırlı olsun. Sevdiklerinizle birlikte huzurlu bir gün dilerim.",
            "Bu güzel Cuma gününde gönlünüz ferah, yolunuz açık, duanız kabul olsun.",
            "Rabbim bu Cuma'yı hayatımıza nur, evlerimize huzur, sofralarımıza bereket kılsın.",
            "Dualarınızın semaya yükseldiği, kalbinizin sükûnet bulduğu bir Cuma diliyorum.",
            "Cuma'nın feyzi üzerinize olsun. Allah sizi ve sevdiklerinizi muhafaza eylesin.",
            "Gönüllerin arındığı, ellerin semaya açıldığı bu günde dualarımız birleşsin. Hayırlı Cumalar.",
            "Rabbim bizi Cuma'nın bereketinden, rahmetinden ve mağfiretinden mahrum eylemesin.",
            "Bugün salavatı çoğaltma günü. Efendimize selam, size hayırlı Cumalar.",
            "Allah'ım; kalplerimizi imanla, dillerimizi zikirle, günlerimizi hayırla doldur.",
            "Bu mübarek günde şifa bekleyenlere şifa, hayır bekleyenlere hayır nasip olsun.",
            "Cuma; secdeye varan alınların, umutla açılan ellerin günü. Duanız kabul olsun.",
            "Rabbim sizi her Cuma biraz daha huzura, biraz daha kendisine yaklaştırsın.",
            "Hanenize bereket, gönlünüze sürur, yolunuza aydınlık dilerim. Cumanız mübarek olsun.",
            "Allah'ım; bizi Cuma'nın icabet saatine denk getir, dualarımızı geri çevirme.",
            "Bu Cuma, kırgın gönüllerin onarıldığı, dargınlıkların bittiği bir gün olsun.",
            "Kur'an'ın nuruyla, namazın huzuruyla, duanın bereketiyle hayırlı Cumalar.",
            "Sevdiklerimizle birlikte bir ömür Cuma sabahlarına uyanmayı Rabbim nasip etsin.",
            "Gönlünüz Kehf sûresiyle aydınlansın, haftanız huzurla dolsun. Hayırlı Cumalar."
        ),
        "Üç Aylar" to listOf(
            "Rahmet ve bereket mevsimi Üç Aylar'a eriştik. Rabbim bu ayları hakkıyla ihya etmeyi nasip etsin.",
            "Recep, Şaban ve Ramazan'ın bereketi üzerinize olsun. Hayırlı Üç Aylar.",
            "Allah'ım; Recep ve Şaban'ı bize mübarek kıl, bizi Ramazan'a ulaştır.",
            "Gönüllerin tazelendiği, tövbelerin kabul olduğu Üç Aylarınız mübarek olsun.",
            "Bu mübarek aylar, eksiklerimizi tamamlayıp Rabbimize yaklaştığımız bir yolculuk olsun.",
            "Üç Aylar'ın her gününde dualarınız kabul, ibadetleriniz makbul olsun.",
            "Rahmet kapılarının açıldığı bu aylarda gönlünüz huzurla, sofranız bereketle dolsun.",
            "Rabbim bu Üç Aylar'ı hayatımızda güzel bir dönüm noktası eylesin."
        ),
        "Regaib Kandili" to listOf(
            "Regaib Kandiliniz mübarek olsun. Rabbim bu gecenin hürmetine dualarımızı kabul eylesin.",
            "Rağbetlerin Allah'a yöneldiği bu gecede gönüllerimiz nurla dolsun. Hayırlı kandiller.",
            "Bu mübarek gecede açılan eller boş dönmesin. Regaib Kandiliniz mübarek olsun.",
            "Rabbim bu gecenin bereketiyle kalplerimize huzur, hanelerimize sürur versin.",
            "Rahmetin yağmur gibi yağdığı Regaib gecesinde duanız kabul olsun.",
            "Allah'ın lütfuna rağbet ettiğimiz bu gece, ömrümüze bereket olsun. Hayırlı kandiller.",
            "Üç Aylar'ın ilk kandili Regaib Gecesi; gönlünüze, evinize ve sevdiklerinize hayır getirsin.",
            "Bu gece tövbelerimiz kabul, dualarımız makbul olsun. Kandiliniz mübarek olsun."
        ),
        "Miraç Kandili" to listOf(
            "Miraç Kandiliniz mübarek olsun. Namazımız bizim miracımız olsun.",
            "Yükselişin ve yakınlaşmanın gecesinde dualarınız kabul olsun. Hayırlı kandiller.",
            "Efendimizin miraca yükseldiği bu gece, bizim de gönüllerimiz Rabbimize yükselsin.",
            "Namazın hediye edildiği Miraç gecesinde secdelerimiz bereketlensin.",
            "Rabbim bu gecenin hürmetine bizi namazında huşu bulanlardan eylesin.",
            "Göklerin kapılarının açıldığı Miraç gecesi hayatımıza nur olsun.",
            "Miraç Kandilinde dualarınız semaya, gönlünüz huzura erişsin.",
            "Bu mübarek gecede edilen her dua kabul, her niyet hayır olsun. Kandiliniz mübarek olsun."
        ),
        "Berat Kandili" to listOf(
            "Berat Kandiliniz mübarek olsun. Rabbim bu gece hepimizi bağışlananlardan eylesin.",
            "Kurtuluş ve af gecesinde gönlümüz arınsın, duamız kabul olsun. Hayırlı kandiller.",
            "Bu gece günahlardan beraat, rahmetten nasip dileriz. Berat Kandiliniz mübarek olsun.",
            "Allah'ım; bu gecenin hürmetine kalplerimizi temizle, kusurlarımızı affet.",
            "Berat gecesinde yeni bir sayfa açalım. Rabbim yazgımızı hayırla yazsın.",
            "Af ve mağfiret gecesinde sevdiklerinizle birlikte huzur bulmanızı dilerim.",
            "Rabbim bu Berat gecesini ömrümüzün en bereketli gecelerinden eylesin.",
            "Ellerin semaya, gönüllerin Rabbe yöneldiği bu gecede duanız kabul olsun."
        ),
        "Ramazan" to listOf(
            "On bir ayın sultanı Ramazan'a hoş geldin. Oruçlarımız ve dualarımız kabul olsun.",
            "Rahmet, mağfiret ve bereket ayı Ramazan'ınız mübarek olsun.",
            "Sahurların bereketi, iftarların huzuru evinizden eksik olmasın. Hayırlı Ramazanlar.",
            "Kur'an ayında gönüllerimiz Kur'an'la şenlensin. Ramazan'ınız mübarek olsun.",
            "Rabbim bu Ramazan'ı affına, rahmetine ve cennetine vesile kılsın.",
            "Oruçla arınan, sabırla güzelleşen bir Ramazan diliyorum.",
            "İftar sofralarınız bereketli, dualarınız makbul, ibadetleriniz kabul olsun.",
            "Paylaşmanın, merhametin ve kardeşliğin ayı Ramazan hepimize hayır getirsin.",
            "Ramazan'ın her günü bir rahmet kapısı olsun. Hayırlı Ramazanlar.",
            "Rabbim bizi Ramazan'ı hakkıyla yaşayıp bayrama kavuşanlardan eylesin."
        ),
        "Kadir Gecesi" to listOf(
            "Bin aydan hayırlı Kadir Geceniz mübarek olsun. Rabbim dualarımızı kabul eylesin.",
            "Kur'ân'ın indiği bu mübarek gecede gönüllerimiz nurlansın. Hayırlı kandiller.",
            "Allah'ım; Sen affedicisin, affetmeyi seversin, bizi affet. Kadir Geceniz mübarek olsun.",
            "Meleklerin yeryüzüne indiği bu gecede selam ve esenlik üzerinize olsun.",
            "Kadir gecesinin hürmetine ömrümüz bereketlensin, kaderimiz hayırla yazılsın.",
            "Bu gece edilen dualar kabul, dökülen gözyaşları rahmete vesile olsun.",
            "Kur'an'ın nuruyla aydınlanan bu gecede gönlünüz huzur bulsun.",
            "Rabbim bizi Kadir gecesini ihya edip affına erişenlerden eylesin."
        ),
        "Ramazan Bayramı" to listOf(
            "Ramazan Bayramınız mübarek olsun. Tutulan oruçlar ve edilen dualar kabul olsun.",
            "Sevdiklerinizle birlikte huzur ve sağlık dolu bir bayram dilerim. İyi bayramlar.",
            "Bir ayın emeğinin sevince dönüştüğü bu bayram, gönlünüze huzur getirsin.",
            "Kırgınlıkların bittiği, gönüllerin birleştiği nice bayramlara. Bayramınız mübarek olsun.",
            "Büyüklerin elinden öpülen, küçüklerin sevindirildiği güzel bir bayram dilerim.",
            "Rabbim nice bayramları sevdiklerimizle birlikte, sağlık ve huzur içinde göstersin.",
            "Bayram sabahının bereketi evinizden, neşesi yüzünüzden eksik olmasın.",
            "Oruçlarımızın, dualarımızın ve paylaştıklarımızın kabul olduğu bir bayram olsun.",
            "Gönüller bir, sofralar bereketli, bayramınız mübarek olsun."
        ),
        "Kurban Bayramı" to listOf(
            "Kurban Bayramınız mübarek olsun. Kurbanlarınız ve dualarınız kabul olsun.",
            "Paylaşmanın ve yakınlaşmanın bayramında gönlünüz bereketle dolsun. İyi bayramlar.",
            "Teslimiyetin ve sadakatin bayramı hepimize Allah'a yakınlık getirsin.",
            "Kurbanlarınız makbul, sofralarınız bereketli, gönlünüz huzurlu olsun.",
            "Hz. İbrahim'in teslimiyetiyle, paylaşmanın sevinciyle bayramınız mübarek olsun.",
            "Rabbim nice bayramlara sağlık, huzur ve sevdiklerinizle birlikte ulaştırsın.",
            "Arefe'nin duası, bayramın sevinci, kurbanın bereketi üzerinize olsun.",
            "Kapınızı çalanın eli boş dönmediği, gönüllerin ısındığı bir bayram dilerim.",
            "Kurbanla yakınlaşan gönüllerimiz bir olsun. İyi bayramlar."
        ),
        "Hicri Yılbaşı" to listOf(
            "Yeni hicri yılınız mübarek olsun. Rabbim yeni yılı hayırlara vesile kılsın.",
            "Hicretin ruhuyla iyiye ve güzele yöneldiğimiz bir yıl olsun.",
            "Yeni hicri yıl gönlünüze huzur, evinize bereket, ömrünüze hayır getirsin.",
            "Rabbim yeni yılı ibadetlerimizin arttığı, kusurlarımızın azaldığı bir yıl eylesin.",
            "Muharrem'in bereketiyle başlayan yeni yılınız hayırlı olsun.",
            "Allah'ım; geçen yılın hatalarını affet, yeni yılı rızana uygun yaşamayı nasip et."
        ),
        "Aşure Günü" to listOf(
            "Aşure Gününüz mübarek olsun. Paylaştıkça bereketlenen sofralar dilerim.",
            "Kardeşliğin ve paylaşmanın sembolü aşure, gönüllerimizi birleştirsin.",
            "Bu mübarek günde komşuluk tazelensin, dualar kabul olsun.",
            "Rabbim bu günün hürmetine bizi sabredenlerden ve şükredenlerden eylesin.",
            "Aşurenin tatlılığı hayatınıza, bereketi evinize yansısın."
        ),
        "Mevlid Kandili" to listOf(
            "Peygamber Efendimizin dünyayı şereflendirdiği Mevlid Kandiliniz mübarek olsun.",
            "Âlemlere rahmet olarak gönderilen Efendimizin doğum gecesi hayırlara vesile olsun.",
            "Efendimizi anlamanın ve O'nun ahlâkıyla güzelleşmenin gecesi; kandiliniz mübarek olsun.",
            "Bu gece salavatlarımız çoğalsın, gönüllerimiz Peygamber sevgisiyle dolsun.",
            "Rabbim bizi Efendimizin şefaatine nail olanlardan eylesin. Hayırlı kandiller.",
            "Mevlid gecesinde gönlünüze nur, evinize huzur, ömrünüze bereket dilerim.",
            "Sevgili Peygamberimizin izinden yürüyenlerden olmak duasıyla, kandiliniz mübarek olsun.",
            "Rahmet Peygamberinin dünyaya teşrif ettiği bu gece hepimize hayır getirsin."
        ),
        "Arefe" to listOf(
            "Arefe Gününüz mübarek olsun. Rabbim dualarımızı kabul eylesin.",
            "Duaların en kıymetlisinin edildiği Arefe gününde gönlünüz huzur bulsun.",
            "Bayrama hazırlanan gönüllerimiz Arefe'nin bereketiyle arınsın.",
            "Arefe'de açılan eller boş dönmesin; bayramınız şimdiden mübarek olsun.",
            "Rabbim bu Arefe gününü affına ve rahmetine vesile kılsın."
        )
    )

    /** Her gün için kartın başında görünen Arapça ifade */
    private fun tebrikArapca(ad: String) = when (ad) {
        "Cuma" -> "جُمُعَةٌ مُبَارَكَةٌ"
        "Ramazan" -> "رَمَضَانُ كَرِيمٌ"
        "Ramazan Bayramı", "Kurban Bayramı" -> "عِيدٌ مُبَارَكٌ"
        "Hicri Yılbaşı" -> "كُلُّ عَامٍ وَأَنْتُمْ بِخَيْرٍ"
        "Kadir Gecesi" -> "لَيْلَةُ الْقَدْرِ خَيْرٌ مِنْ أَلْفِ شَهْرٍ"
        "Mevlid Kandili" -> "اَللّٰهُمَّ صَلِّ عَلَى مُحَمَّدٍ"
        "Üç Aylar" -> "اَللّٰهُمَّ بَارِكْ لَنَا فِي رَجَبَ وَشَعْبَانَ"
        "Aşure Günü", "Arefe" -> "تَقَبَّلَ اللّٰهُ مِنَّا وَمِنْكُمْ"
        else -> "لَيْلَةٌ مُبَارَكَةٌ"
    }

    private fun tebrikTarih(ad: String): String {
        if (ad == "Cuma") return "Her hafta"
        val anahtar = when (ad) { "Ramazan" -> "Ramazan Başlangıcı"; "Üç Aylar" -> "Üç Ayların"; "Ramazan Bayramı" -> "Ramazan Bayramı 1"; "Kurban Bayramı" -> "Kurban Bayramı 1"; "Arefe" -> "Kurban Bayramı Arifesi"; else -> ad }
        val dg = Takvim.diniGunler(LocalDate.now(), ayar.hicriFark).firstOrNull { it.ad.startsWith(anahtar) } ?: return ""
        return "${dg.tarih.dayOfMonth} ${Takvim.AYLAR[dg.tarih.monthValue - 1]}"
    }

    private fun tebrikSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Tebrik Kartları", "${TebrikKarti.STILLER.size} tasarım · ${TEBRIK_MESAJLARI.values.sumOf { it.size }} mesaj · sevdiklerinize gönderin", geri = true))
        // Bu haftanın Cuma mesajı değişsin
        val hafta = LocalDate.now().get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        TEBRIK_MESAJLARI.keys.chunked(2).forEach { cift ->
            val r = LinearLayout(this)
            for (ad in cift) {
                val sec = ad == tebrikSecili
                r.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = if (sec) yuvarlak(VURGU, dpf(18)) else yuvarlak(KART, dpf(18), dp(1), CIZGI)
                    setPadding(dp(14), dp(12), dp(10), dp(12))
                    addView(yazi(ad, 16.5f, if (sec) VURGU_YAZI else YAZI, true))
                    addView(yazi(tebrikTarih(ad), 13f, if (sec) VURGU_YAZI else VURGU, true), lp(ust = 3))
                    setOnClickListener { tebrikSecili = ad; tebrikMesaj = if (ad == "Cuma") hafta else 0; goster(Sayfa.TEBRIK) }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, if (ad == cift.first()) dp(8) else 0, dp(8)) })
            }
            if (cift.size == 1) r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            k.addView(r)
        }
        val mesajlar = TEBRIK_MESAJLARI[tebrikSecili] ?: listOf("")
        val baslikMetni = when (tebrikSecili) {
            "Cuma" -> "Hayırlı Cumalar"; "Ramazan" -> "Hayırlı Ramazanlar"; "Üç Aylar" -> "Hayırlı Üç Aylar"
            "Ramazan Bayramı", "Kurban Bayramı" -> "Bayramınız Mübarek Olsun"; "Hicri Yılbaşı" -> "Hayırlı Yıllar"
            "Aşure Günü" -> "Hayırlı Aşureler"; "Arefe" -> "Hayırlı Arefeler"; "Kadir Gecesi" -> "Kadir Geceniz Mübarek Olsun"
            else -> "Hayırlı Kandiller"
        }
        val mesaj = mesajlar[Math.floorMod(tebrikMesaj, mesajlar.size)]
        val kartV = TebrikKarti(this, tebrikStil, baslikMetni, mesaj, tebrikArapca(tebrikSecili)).apply {
            karartma = paylasKarartma; bulaniklik = paylasBulanik
        }
        val kap = FrameLayout(this)
        kap.addView(kartV, FrameLayout.LayoutParams(-1, -1))
        k.addView(kap, LinearLayout.LayoutParams(-1, (resources.displayMetrics.widthPixels - dp(32)) * 5 / 4).apply { topMargin = dp(10) })
        // Tasarım önizlemeleri
        k.addView(yazi("Tasarım", 15f, YAZI, true), lp(ust = 14, alt = 8))
        val serit = LinearLayout(this)
        TebrikKarti.STILLER.forEachIndexed { i, ad ->
            val kutu = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(3), dp(3), dp(3), dp(6))
                background = if (i == tebrikStil) yuvarlak(Color.TRANSPARENT, dpf(16), dp(3), VURGU) else null
                setOnClickListener { tebrikStil = i; goster(Sayfa.TEBRIK) }
                contentDescription = "$ad tasarımı"
            }
            kutu.addView(TebrikKarti(this, i, baslikMetni, "", tebrikArapca(tebrikSecili)), LinearLayout.LayoutParams(dp(84), dp(105)))
            kutu.addView(yazi(ad, 12f, if (i == tebrikStil) VURGU else YAZI2, i == tebrikStil).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            serit.addView(kutu, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        k.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(serit) })
        k.addView(kartAyarlari(YAZI) { kartV.karartma = paylasKarartma; kartV.bulaniklik = paylasBulanik }, lp(ust = 6))
        k.addView(yazi("Mesaj ${Math.floorMod(tebrikMesaj, mesajlar.size) + 1} / ${mesajlar.size}", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
        val b = LinearLayout(this)
        b.addView(ikinciButon("‹ Önceki") { tebrikMesaj--; goster(Sayfa.TEBRIK) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        b.addView(ikinciButon("Sonraki ›") { tebrikMesaj++; goster(Sayfa.TEBRIK) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        b.addView(yazi("➦ Paylaş", 15f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.parseColor("#F26B2F"), dpf(16)); setPadding(0, dp(13), 0, dp(13))
            setOnClickListener { hikayePaylas(kap, "$baslikMetni\n$mesaj") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(b, lp(ust = 12))
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ DUALAR

    // ------------------------------------------------------------------ ZEKÂT / FİTRE
    // ---------- Hadisler ----------
    private var hadisKonu: String? = null

    private var mekanBolge = "Mekke"

    /** Üstte gösterilecek kısa konum: "Merkez, Sivas" → Sivas, "İmranlı, Sivas" → İmranlı */
    private fun kisaKonum(): String {
        val p = ayar.konumAdi.replace(" (Konumum)", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (p.isEmpty()) return ayar.konumAdi
        return if (p[0].equals("Merkez", true) && p.size > 1) p[1] else p[0]
    }

    /** Bu görünümdeki yazılar uygulama diline çevrilmez (bkz. Ceviri.uygula) */
    private fun cevrilmesin(v: View) {
        if (v is TextView) v.setTag(R.id.ceviri_son, v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) cevrilmesin(v.getChildAt(i))
    }

    /** Uygulama dili: Google çeviri motoru (telefonda) ile */
    private fun dilSec() {
        val adlar = Ceviri.DILLER.map { "${Ceviri.BAYRAK[it.first] ?: ""}   ${it.second}" }.toTypedArray()
        val secili = Ceviri.DILLER.indexOfFirst { it.first == Ceviri.dil(this) }.coerceAtLeast(0)
        AlertDialog.Builder(this, diyalogTema()).setTitle("${Ceviri.bayrak(this)}  Dil / Language")
            .setSingleChoiceItems(adlar, secili) { d, w ->
                d.dismiss()
                val kod = Ceviri.DILLER[w].first
                if (kod == Ceviri.dil(this)) return@setSingleChoiceItems
                val bekle = if (kod != "tr") AlertDialog.Builder(this, diyalogTema()).setTitle(Ceviri.DILLER[w].second)
                    .setMessage("Dil paketi indiriliyor (yaklaşık 30 MB, bir kez)…\nDownloading language pack…").setCancelable(false).show() else null
                Ceviri.dilSec(this, kod) { tamam ->
                    runOnUiThread {
                        bekle?.dismiss()
                        if (!tamam) { toast("Dil paketi indirilemedi. İnternet bağlantınızı kontrol edin."); return@runOnUiThread }
                        if (karsilamaOrtu != null) { karsilamaCiz(); Ceviri.uygula(this, altMenu) } else recreate()
                    }
                }
            }.setNegativeButton("Vazgeç", null).show()
    }

    /** Fıkıh: "Fıkıhtan Bir Mesele" WhatsApp kanalı */
    private fun fikihAc() = webAc("https://whatsapp.com/channel/0029Va5z8tEDjiOefGbUwm11")

    private fun duyuruAlt(): String {
        val n = Duyurular.okunmamis(this)
        return if (n > 0) "$n yeni duyuru" else if (Duyurular.acik(this)) "Paylaşımlar ve haberler" else "Duyuru bildirimleri kapalı"
    }

    private fun duyuruGit(sayfaAdi: String?, link: String?) {
        if (!link.isNullOrBlank()) { webAc(link); return }
        when (sayfaAdi?.lowercase(java.util.Locale("tr"))?.trim()) {
            null, "" -> {}
            "kuran", "kur'an" -> goster(Sayfa.KURAN)
            "ezber" -> altSayfa(Sayfa.EZBER)
            "zikir" -> goster(Sayfa.ZIKIR)
            "takip" -> goster(Sayfa.TAKIP)
            "kible", "kıble" -> goster(Sayfa.KIBLE)
            "hutbe" -> altSayfa(Sayfa.HUTBE)
            "mekanlar", "mekânlar" -> altSayfa(Sayfa.MEKANLAR)
            "hadis", "hadisler" -> { hadisKonu = null; altSayfa(Sayfa.HADISLER) }
            "kutuphane", "kütüphane" -> altSayfa(Sayfa.KUTUPHANE)
            "dua", "dualar" -> altSayfa(Sayfa.DUALAR)
            "takvim" -> { takvimAy = YearMonth.now(); takvimSecili = LocalDate.now(); altSayfa(Sayfa.TAKVIM) }
            "hatim" -> { acikListe = null; altSayfa(Sayfa.HATIM_LISTE) }
            "tebrik" -> altSayfa(Sayfa.TEBRIK)
            "esma" -> altSayfa(Sayfa.ESMA)
            "dini" -> altSayfa(Sayfa.DINI)
            "imsakiye" -> { imsakiyeAy = YearMonth.now(); altSayfa(Sayfa.IMSAKIYE) }
            else -> altSayfa(Sayfa.DUYURULAR)
        }
    }

    /** Duyuru bildirimine dokunulunca: sayfa/link verisi */
    private fun duyuruIsle(i: Intent?) {
        val e = i?.extras ?: return
        val sayfaAdi = e.getString("sayfa"); val link = e.getString("link")
        val fcm = e.containsKey("google.message_id") || e.getBoolean("duyuru", false)
        if (!fcm && sayfaAdi == null && link == null) return
        Duyurular.topla(this)
        i.removeExtra("sayfa"); i.removeExtra("link"); i.removeExtra("duyuru"); i.removeExtra("google.message_id")
        if (sayfaAdi == null && link == null) altSayfa(Sayfa.DUYURULAR) else duyuruGit(sayfaAdi, link)
    }

    /** Sessize alma ayarları kartı (Ayarlar sayfası ve bildirim paneli ortak kullanır) */
    private fun sessizKarti(yenile: () -> Unit): View {
        val sk = kart()
        sk.addView(etiket("Sessize alma"))
        sk.addView(anahtar("Cuma vaktinde otomatik sessiz",
            "Cuma günü öğle vaktinden itibaren ${ayar.cumaSessizDk} dk telefon sessize alınır, sonra eski haline döner", ayar.cumaSessiz) {
            ayar.cumaSessiz = it; degisti(); yenile()
        }, lp(ust = 6))
        if (ayar.cumaSessiz) {
            val cs = listOf(30, 45, 60, 75, 90)
            sk.addView(secimSeridi(cs.map { "$it dk" }, cs.indexOf(ayar.cumaSessizDk).coerceAtLeast(0)) {
                ayar.cumaSessizDk = cs[it]; degisti(); yenile()
            }, lp(alt = 6))
        }
        sk.addView(anahtar("Vakitlerde telefonu sessize al",
            "Seçili vakitler girdiğinde ${ayar.vakitSessizDk} dk sessiz", ayar.vakitSessiz) {
            ayar.vakitSessiz = it; degisti(); yenile()
        })
        if (ayar.vakitSessiz) {
            val vs = listOf(10, 15, 20, 30, 40)
            sk.addView(secimSeridi(vs.map { "$it dk" }, vs.indexOf(ayar.vakitSessizDk).coerceAtLeast(0)) {
                ayar.vakitSessizDk = vs[it]; degisti(); yenile()
            }, lp(alt = 6))
            sk.addView(yazi("Hangi vakitlerde?", 13f, YAZI2), lp(ust = 4, alt = 8))
            val sira = LinearLayout(this)
            for ((i, ad) in listOf(0 to "Sabah", 2 to "Öğle", 3 to "İkindi", 4 to "Akşam", 5 to "Yatsı")) {
                val acik = ayar.vakitSessizAcik(i)
                sira.addView(yazi((if (acik) "✓ " else "") + ad, 13.5f, if (acik) VURGU_YAZI else YAZI, acik).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10))
                    background = if (acik) yuvarlak(VURGU, dpf(14)) else yuvarlak(KART, dpf(14), dp(1), CIZGI)
                    setOnClickListener { ayar.vakitSessizAyarla(i, !acik); degisti(); yenile() }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = if (i != 5) dp(5) else 0 })
            }
            sk.addView(sira, lp(alt = 8))
        }
        sk.addView(yazi("Sessiz modu", 15.5f, YAZI, true), lp(ust = 6, alt = 8))
        sk.addView(secimSeridi(listOf("Titreşim", "Tam sessiz"), ayar.sessizTur) {
            ayar.sessizTur = it
            if (it == 1 && !Sessiz.dndIzniVar(this)) {
                toast("Tam sessiz için \"Rahatsız Etmeyin\" erişimini Ezan Vaktim'e verin")
                runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            }
            degisti(); yenile()
        })
        if (ayar.sessizTur == 1 && !Sessiz.dndIzniVar(this))
            sk.addView(yazi("Rahatsız Etmeyin erişimi verilene kadar titreşim kullanılır.", 12.5f, UYARI), lp(ust = 6))
        return sk

    }

    /** Kerahat ve bildirim içeriği ayarları kartı */
    private fun kerahatKarti(yenile: () -> Unit): View {
        val ok = kart()
        ok.addView(etiket("Kerahat ve bildirim içeriği"))
        ok.addView(yazi("Kerahat uyarısı", 15.5f, YAZI, true), lp(ust = 10, alt = 4))
        ok.addView(yazi("Kerahat vakti her zaman 45 dakikadır. Kerahat başlamadan kaç dakika önce uyarılmak istediğinizi seçin.", 12.5f, YAZI2), lp(alt = 8))
        val us = listOf(5, 10, 15, 20, 30)
        ok.addView(secimSeridi(us.map { "$it dk önce" }, us.indexOf(ayar.kerahatUyariDk).coerceAtLeast(0)) {
            ayar.kerahatUyariDk = us[it]; yenile()
        })
        ok.addView(anahtar("Kerahat bildirimi", "Kerahat vakti başlamadan seçilen süre kadar önce uyarır", ayar.kerahatBildirim) { ayar.kerahatBildirim = it; degisti() }, lp(ust = 6))
        ok.addView(anahtar("Ezan duası", "Vakit bildiriminde ezan duasını göster", ayar.ezanDuasi) { ayar.ezanDuasi = it }, lp(ust = 6))
        val sozAdlar = arrayOf("Kapalı", "Günde 1 kez (öğle)", "Günde 2 kez (öğle ve akşam)", "Her bildirimde")
        ok.addView(menuSatiri("☙", "Bildirimlerde hadis ve dua", sozAdlar[ayar.sozSiklik.coerceIn(0, 3)]) {
            AlertDialog.Builder(this, diyalogTema()).setTitle("Hadis ve dua sıklığı")
                .setSingleChoiceItems(sozAdlar, ayar.sozSiklik.coerceIn(0, 3)) { d, w -> ayar.sozSiklik = w; d.dismiss(); yenile() }
                .setNegativeButton("Vazgeç", null).show()
        })
        return ok
    }

    // ---- Bildirim paneli (üst menüdeki alarm simgesi): bildirimler + bildirim ayarları
    private var panelSekme = 0
    private var panel: android.app.Dialog? = null

    private fun bildirimPaneli() {
        panel?.dismiss()
        val d = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        panel = d
        val genislik = (resources.displayMetrics.widthPixels * 0.9f).toInt()
        val kok = FrameLayout(this).apply {
            setBackgroundColor(0x66000000)
            setOnClickListener { d.dismiss() }
        }
        val zemin = if (tema.koyu) tema.orta else Color.parseColor("#FBF8F3")
        val kap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(zemin); cornerRadii = floatArrayOf(dpf(28), dpf(28), 0f, 0f, 0f, 0f, dpf(28), dpf(28))
            }
            isClickable = true
            clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        }
        kok.addView(kap, FrameLayout.LayoutParams(genislik, -1, Gravity.END))

        // Başlık şeridi
        val bas = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(44), dp(14), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(karisRenk(VURGU, Color.BLACK, 0.35f), karisRenk(VURGU, Color.BLACK, 0.6f)))
        }
        bas.addView(yazi("🔔", 30f, Color.WHITE), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(12) })
        val bk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bk.addView(yazi("Bildirimler", 20f, Color.WHITE, true))
        bk.addView(yazi("Güncellemeler, duyurular ve ayarlar", 11.5f, 0xCCFFFFFF.toInt()))
        bas.addView(bk, LinearLayout.LayoutParams(0, -2, 1f))
        bas.addView(yazi("✕", 20f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; contentDescription = "Kapat"; setOnClickListener { d.dismiss() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        kap.addView(bas)

        val icerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(24)) }
        val kaydir = ScrollView(this).apply { addView(icerik) }
        kap.addView(kaydir, LinearLayout.LayoutParams(-1, 0, 1f))

        fun ciz() {
            icerik.removeAllViews()
            val okunmamis = Duyurular.okunmamis(this)
            val yeni = Guncelleme.yeniVar(this)
            // Sekmeler
            val sek = LinearLayout(this)
            listOf("Bildirimler" + (if (okunmamis > 0) "  $okunmamis" else ""), "⚙ Ayarlar").forEachIndexed { i, ad ->
                val sec = i == panelSekme
                sek.addView(yazi(ad, 14.5f, if (sec) VURGU_YAZI else YAZI, true).apply {
                    gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(12)); maxLines = 1
                    background = if (sec) yuvarlak(VURGU, dpf(18)) else yuvarlak(KART, dpf(18), dp(1), CIZGI)
                    setOnClickListener { panelSekme = i; panelCiz?.invoke(); kaydir.scrollTo(0, 0) }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i == 0) marginEnd = dp(10) })
            }
            icerik.addView(sek, lp(alt = 14))

            if (panelSekme == 0) {
                // Yeni sürüm kartı
                if (yeni) {
                    val g = LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
                        background = yuvarlak(KART, dpf(20), dp(2), Color.parseColor("#C98A7A"))
                    }
                    g.addView(yazi("⬇", 22f, Color.WHITE, true).apply {
                        gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(22))
                    }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
                    val gk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    gk.addView(yazi("Güncelleme mevcut", 12.5f, Color.parseColor("#B0503A"), true))
                    gk.addView(yazi("Uygulamanız eski sürümde", 16f, YAZI, true), lp(ust = 2))
                    gk.addView(yazi("Ezan Vakti ${Guncelleme.yeniAd(this)} hazır. Yeni özellikler ve düzeltmeler için güncelleyin.", 12.5f, YAZI2), lp(ust = 2))
                    g.addView(gk, LinearLayout.LayoutParams(0, -2, 1f))
                    g.addView(anaButon("Güncelle") { Guncelleme.ac(this) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
                    icerik.addView(g, lp(alt = 12))
                }
                val l = Duyurular.liste(this)
                if (l.isNotEmpty() && okunmamis > 0) icerik.addView(yazi("✓✓ Tümünü okundu işaretle", 13.5f, VURGU, true).apply {
                    gravity = Gravity.END; setPadding(0, dp(4), 0, dp(10))
                    setOnClickListener { Duyurular.okundu(this@MainActivity); panelCiz?.invoke(); if (sayfa == Sayfa.VAKIT) goster(Sayfa.VAKIT) }
                })
                if (l.isEmpty() && !yeni) icerik.addView(yazi("Henüz bildirim yok. Duyurular ve güncellemeler burada görünür.", 14f, YAZI2).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(40), 0, dp(40))
                })
                l.forEachIndexed { i, dy ->
                    val c = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = yuvarlak(KART, dpf(20), dp(1), CIZGI)
                        if (dy.sayfa != null || dy.link != null) setOnClickListener { d.dismiss(); duyuruGit(dy.sayfa, dy.link) }
                    }
                    val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                    ust.addView(yazi(if (dy.id.startsWith("guncelleme_")) "Güncelleme" else "Duyuru", 12f, Color.parseColor("#B0503A"), true), LinearLayout.LayoutParams(0, -2, 1f))
                    ust.addView(yazi(gecenZaman(dy.zaman), 12f, YAZI2))
                    if (i < okunmamis) ust.addView(View(this).apply { background = yuvarlak(Color.parseColor("#D64545"), dpf(4)) },
                        LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginStart = dp(6) })
                    c.addView(ust)
                    if (dy.baslik.isNotBlank()) c.addView(yazi(dy.baslik, 15.5f, YAZI, true), lp(ust = 4))
                    if (dy.metin.isNotBlank()) c.addView(yazi(dy.metin, 13.5f, YAZI2).apply { maxLines = 4; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
                    if (dy.sayfa != null || dy.link != null) c.addView(yazi("Aç ›", 13.5f, VURGU, true), lp(ust = 6))
                    icerik.addView(c, lp(alt = 10))
                }
                icerik.addView(ikinciButon("Tüm duyurular") { d.dismiss(); altSayfa(Sayfa.DUYURULAR) }, lp(ust = 6))
            } else {
                icerik.addView(menuSatiri("⏰", "Ezan ve vakit alarmları", "Ezan sesi, vakit girince ezan okunsun") { d.dismiss(); altSayfa(Sayfa.EZAN) })
                icerik.addView(menuSatiri("◷", "Vakit bildirimleri", "Vakit girince bildirim, 5 dk – 2 saat önce hatırlatma") { d.dismiss(); altSayfa(Sayfa.BILDIRIM) })
                icerik.addView(sessizKarti { panelCiz?.invoke() }, lp(ust = 6))
                icerik.addView(kerahatKarti { panelCiz?.invoke() }, lp(ust = 6))
                val dk = kart()
                dk.addView(anahtar("Duyuru bildirimleri", "Kapatırsanız duyurular bildirim olarak gelmez. Ezan ve vakit bildirimleri etkilenmez.", Duyurular.acik(this)) {
                    Duyurular.ayarla(this, it)
                })
                icerik.addView(dk, lp(ust = 6))
            }
        }
        panelCiz = { ciz() }
        ciz()
        // Duyuruları ve sürümü arka planda tazele
        val uc = applicationContext
        Thread {
            Duyurular.topla(uc)
            val degisti = Duyurular.uzaktan(uc)
            runCatching { Guncelleme.kontrol(uc) }
            runOnUiThread { if (panel === d && d.isShowing && (degisti || Guncelleme.yeniVar(uc))) panelCiz?.invoke() }
        }.start()

        sistemBoslugu(kap, ust = false)
        d.setContentView(kok)
        d.window?.setLayout(-1, -1)
        d.setOnDismissListener {
            if (panel === d) { panel = null; panelCiz = null }
            // Rozet ve sayfa güncel kalsın
            if (sayfa == Sayfa.VAKIT || sayfa == Sayfa.AYAR) goster(sayfa)
        }
        d.show()
        kap.translationX = genislik.toFloat()
        kap.animate().translationX(0f).setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }
    private var panelCiz: (() -> Unit)? = null

    private fun gecenZaman(t: Long): String {
        val dk = (System.currentTimeMillis() - t) / 60_000
        return when {
            dk < 1 -> "şimdi"
            dk < 60 -> "$dk dk önce"
            dk < 24 * 60 -> "${dk / 60} saat önce"
            dk < 7 * 24 * 60 -> "${dk / (24 * 60)} gün önce"
            else -> java.text.SimpleDateFormat("d MMM", java.util.Locale("tr")).format(java.util.Date(t))
        }
    }

    private fun karisRenk(a: Int, b: Int, oran: Float): Int {
        val o = oran.coerceIn(0f, 1f)
        return Color.rgb((Color.red(a) * (1 - o) + Color.red(b) * o).toInt(), (Color.green(a) * (1 - o) + Color.green(b) * o).toInt(), (Color.blue(a) * (1 - o) + Color.blue(b) * o).toInt())
    }

    private fun duyurularSayfasi(): View {
        val k = kolon()
        Duyurular.topla(this); Duyurular.okundu(this)
        val uc = applicationContext
        Thread { if (Duyurular.uzaktan(uc)) runOnUiThread { Duyurular.okundu(uc); if (sayfa == Sayfa.DUYURULAR && !isFinishing) goster(Sayfa.DUYURULAR) } }.start()
        k.addView(baslik("Duyurular", "Paylaşımlar, haberler ve hatırlatmalar", geri = true))
        k.addView(anahtar("Duyuru bildirimleri", "Kapatırsanız duyurular bildirim olarak gelmez. Ezan ve vakit bildirimleri etkilenmez.", Duyurular.acik(this)) {
            Duyurular.ayarla(this, it)
        }, lp(alt = 12))
        val l = Duyurular.liste(this)
        if (l.isEmpty()) k.addView(yazi("Henüz duyuru yok. Yeni paylaşımlar geldiğinde burada görünür.", 14f, YAZI2).apply { gravity = Gravity.CENTER; setPadding(0, dp(30), 0, dp(30)) })
        val fmt = java.text.SimpleDateFormat("d MMMM yyyy, HH:mm", java.util.Locale("tr"))
        for (d in l) {
            val c = kart()
            if (d.baslik.isNotBlank()) c.addView(yazi(d.baslik, 16.5f, YAZI, true))
            if (d.metin.isNotBlank()) c.addView(yazi(d.metin, 14.5f, YAZI2).apply { setLineSpacing(0f, 1.15f); setTextIsSelectable(true) }, lp(ust = 4))
            c.addView(yazi(fmt.format(java.util.Date(d.zaman)), 11.5f, YAZI2), lp(ust = 8))
            if (d.sayfa != null || d.link != null) c.addView(yazi("Aç ›", 14f, VURGU, true).apply { setPadding(0, dp(8), 0, 0); setOnClickListener { duyuruGit(d.sayfa, d.link) } })
            k.addView(c)
        }
        k.addView(reklamAlani("duyurular"))
        return k
    }


    // ---- En yakın camiler
    private var camiYaricap = 1000
    private var camiListe: List<Cami>? = null
    private var camiKonum: Pair<Double, Double>? = null
    private var camiGps = false
    private var camiHata: String? = null
    private var camiNot: String? = null
    private var camiAraniyor = false
    private var camiSecili = -1
    private var camiAraMetni = ""
    private var camiWeb: android.webkit.WebView? = null

    private fun camiAc() {
        camiKonum = null; camiListe = null; camiHata = null; camiNot = null; camiAraniyor = false; camiSecili = -1; camiAraMetni = ""
        altSayfa(Sayfa.CAMILER)
    }

    private fun camiKonumBelirle() {
        val ince = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val kaba = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        fun secili() { if (camiKonum == null) { camiKonum = Pair(ayar.enlem, ayar.boylam); camiGps = false; camiYukle() } }
        fun bitti(l: Location) { if (camiKonum == null) { camiKonum = Pair(l.latitude, l.longitude); camiGps = true; camiYukle() } }
        if (!ince && !kaba) { secili(); return }
        val lm = getSystemService(LocationManager::class.java)
        try {
            val saglayicilar = (if (Build.VERSION.SDK_INT >= 31) listOf(LocationManager.FUSED_PROVIDER) else emptyList())
                .plus(listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER))
            val son = saglayicilar.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (son != null && System.currentTimeMillis() - son.time < 5 * 60_000L) { bitti(son); return }
            val sag = saglayicilar.firstOrNull { it != LocationManager.PASSIVE_PROVIDER && runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) && (ince || it != LocationManager.GPS_PROVIDER) }
            if (sag == null) { if (son != null) bitti(son) else secili(); return }
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(sag, object : LocationListener {
                override fun onLocationChanged(l: Location) { runOnUiThread { bitti(l) } }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }, Looper.getMainLooper())
            handler.postDelayed({ if (camiKonum == null) { if (son != null) bitti(son) else secili() } }, 12_000)
        } catch (e: SecurityException) { secili() }
    }

    private fun camiYukle() {
        val (en, bo) = camiKonum ?: return
        val r = camiYaricap
        camiHata = null
        Thread {
            val dosya = java.io.File(filesDir, "camiler_son.json")
            val sonuc = runCatching { Camiler.ara(en, bo, r, dosya) }
            val eski = if (sonuc.isFailure) Camiler.eskiListe(dosya, en, bo, r) else null
            runOnUiThread {
                if (r != camiYaricap) return@runOnUiThread
                camiNot = null
                sonuc.onSuccess { camiListe = it; camiSecili = -1 }
                    .onFailure { e ->
                        val internetYok = (e as? CamiHatasi)?.internetYok == true
                        if (eski != null && eski.isNotEmpty()) {
                            camiListe = eski; camiSecili = -1
                            camiNot = if (internetYok) "İnternet yok. En son kaydedilen liste gösteriliyor."
                                else "Cami harita sunucuları şu an çok yoğun. En son kaydedilen liste gösteriliyor."
                        } else camiHata = if (internetYok) "İnternet bağlantısı yok. Bağlantınızı kontrol edip tekrar deneyin."
                            else "Cami harita sunucuları (OpenStreetMap) şu an çok yoğun, cevap vermiyor. Birazdan tekrar deneyin."
                    }
                if (sayfa == Sayfa.CAMILER) goster(Sayfa.CAMILER)
            }
        }.start()
    }

    private fun camiYolTarifi(c: Cami) {
        val g = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${c.enlem},${c.boylam}&mode=w"))
        if (runCatching { startActivity(g) }.isFailure)
            webAc("https://www.google.com/maps/dir/?api=1&destination=${c.enlem},${c.boylam}&travelmode=walking")
    }

    private fun camiHaritadaAc(c: Cami) {
        val g = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${c.enlem},${c.boylam}?q=${c.enlem},${c.boylam}(" + Uri.encode(c.ad) + ")"))
        if (runCatching { startActivity(g) }.isFailure) webAc("https://www.google.com/maps/search/?api=1&query=${c.enlem},${c.boylam}")
    }

    private fun camilerSayfasi(): View {
        val k = kolon()
        k.addView(baslik("En Yakın Camiler", if (camiGps) "Canlı konumunuz" else "Seçili konum: ${ayar.konumAdi}", geri = true))
        if (camiKonum == null && !camiAraniyor) { camiAraniyor = true; camiKonumBelirle() }
        val izinVar = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!izinVar) k.addView(kart().apply {
            addView(yazi("Daha doğru sonuç için canlı konumunuzu kullanın. Konum yalnızca cami aramak için kullanılır, kaydedilmez.", 13f, YAZI2))
            addView(anaButon("📍 Canlı konumumu kullan") {
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 21)
            }, lp(ust = 10))
        })
        val liste = camiListe
        val konum = camiKonum
        if (camiHata != null) {
            k.addView(kart().apply {
                addView(yazi(camiHata!!, 14f, YAZI))
                addView(anaButon("Tekrar dene") { camiHata = null; camiListe = null; if (camiKonum == null) camiAraniyor = false else camiYukle(); goster(Sayfa.CAMILER) }, lp(ust = 10))
            })
        } else if (liste == null || konum == null) {
            k.addView(yazi("Camiler aranıyor…", 15f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30, alt = 30))
        }
        camiNot?.let { n -> if (camiHata == null && liste != null) k.addView(kart().apply {
            addView(yazi(n, 13f, YAZI2))
            addView(anaButon("Tekrar dene") { camiNot = null; camiListe = null; camiYukle(); goster(Sayfa.CAMILER) }, lp(ust = 8))
        }, lp(alt = 8)) }
        // Harita
        if (liste != null && konum != null && camiHata == null) {
            val wv = android.webkit.WebView(this).apply {
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                setBackgroundColor(Color.parseColor("#222222"))
                background = yuvarlak(Color.parseColor("#222222"), dpf(18))
                clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                setOnTouchListener { v, _ -> v.parent.requestDisallowInterceptTouchEvent(true); false }
                loadDataWithBaseURL("https://serdar5884.github.io/", Camiler.harita(konum.first, konum.second, liste, tema.koyu), "text/html", "utf-8", null)
            }
            camiWeb = wv
            k.addView(wv, LinearLayout.LayoutParams(-1, dp(260)).apply { bottomMargin = dp(12) })
            // Mesafe seçimi
            val cipler = LinearLayout(this)
            k.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(cipler) }, lp(alt = 10))
            for (m in listOf(500, 1000, 2000, 3000, 5000)) {
                val sec = m == camiYaricap
                cipler.addView(yazi(if (m < 1000) "$m m" else "${m / 1000} km", 14f, if (sec) VURGU_YAZI else YAZI, true).apply {
                    gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(8))
                    background = yuvarlak(if (sec) VURGU else KART, dpf(16), dp(1), if (sec) VURGU else CIZGI)
                    setOnClickListener { if (m != camiYaricap) { camiYaricap = m; camiListe = null; camiSecili = -1; camiYukle(); goster(Sayfa.CAMILER) } }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
            k.addView(yazi("${liste.size} cami bulundu", 15f, YAZI, true), lp(alt = 8))
            val ara = EditText(this).apply {
                hint = "Cami veya cadde ara…"; setHintTextColor(YAZI2); setTextColor(YAZI); textSize = 14f
                setSingleLine(); setText(camiAraMetni)
                background = yuvarlak(KART, dpf(14), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            k.addView(ara, lp(alt = 10))
            val alan = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            k.addView(alan)
            camiListeCiz(alan, liste)
            ara.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) { camiAraMetni = a?.toString() ?: ""; camiListeCiz(alan, liste) }
                override fun afterTextChanged(a: android.text.Editable?) {}
            })
            if (liste.isEmpty()) k.addView(yazi("Bu mesafede cami bulunamadı. Daha geniş bir mesafe deneyin.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
            k.addView(yazi("Harita ve cami verileri © OpenStreetMap katkıcıları. Eksik veya hatalı camiler olabilir.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 14))
        }
        return kaydirma(k)
    }

    private fun camiListeCiz(alan: LinearLayout, liste: List<Cami>) {
        alan.removeAllViews()
        val tr = java.util.Locale("tr")
        val q = camiAraMetni.trim().lowercase(tr)
        var sayi = 0
        for ((i, c) in liste.withIndex()) {
            if (q.isNotEmpty() && !(c.ad.lowercase(tr).contains(q) || c.adres.lowercase(tr).contains(q))) continue
            if (++sayi > 40) break
            val sec = i == camiSecili
            val kt = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = yuvarlak(KART, dpf(16), dp(if (sec) 2 else 1), if (sec) VURGU else CIZGI)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener { camiSecili = i; camiListeCiz(alan, liste); camiWeb?.evaluateJavascript("odak($i)", null) }
            }
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sol.addView(yazi(c.ad, 16f, YAZI, true))
            sol.addView(yazi("~${c.yuruDk} dk yürüme" + if (c.adres.isNotEmpty()) " · ${c.adres}" else "", 12.5f, YAZI2).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(ust = 2))
            ust.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(c.mesafeYazi, 13f, VURGU, true).apply {
                setPadding(dp(10), dp(5), dp(10), dp(5)); background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(10))
            })
            kt.addView(ust)
            if (sec) {
                val bt = LinearLayout(this)
                bt.addView(ikinciButon("🗺\uFE0E Harita") { camiHaritadaAc(c) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
                bt.addView(anaButon("➤ Yol Tarifi") { camiYolTarifi(c) }, LinearLayout.LayoutParams(0, -2, 1.4f))
                kt.addView(bt, lp(ust = 10))
            }
            alan.addView(kt, lp(alt = 8))
        }
        if (sayi == 0 && q.isNotEmpty()) alan.addView(yazi("Eşleşen cami yok", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
    }

    // ---- Ana ekrana widget ekle
    private class WidgetOge(val ad: String, val acik: String, val boyut: String, val sinif: Class<*>, val resim: Int)

    private fun widgetListesi(): List<WidgetOge> = listOf(
        WidgetOge("Geniş widget", "Tüm vakitler, sıradaki vakte kalan süre ve tarih", "4×2", WidgetBuyuk::class.java, R.drawable.widget_onizleme_buyuk),
        WidgetOge("Halka sayaç", "Sıradaki vakte kalan süreyi halka üzerinde gösterir", "4×2", WidgetHalka::class.java, R.drawable.widget_onizleme_halka),
        WidgetOge("Zaman çizgisi", "Günün vakitlerini bir zaman çizgisinde gösterir", "4×2", WidgetCizgi::class.java, R.drawable.widget_onizleme_cizgi),
        WidgetOge("Vakit şeridi", "Vakitler yan yana, tek satırlık şerit", "4×1", WidgetSerit::class.java, R.drawable.widget_onizleme_serit),
        WidgetOge("Küçük widget", "Sıradaki vakit ve kalan süre, kompakt görünüm", "4×1", WidgetKucuk::class.java, R.drawable.widget_onizleme_kucuk)) +
        YeniWidgetlar.LISTE.map { WidgetOge(it.tasarim.ad, it.aciklama, it.boyut, it.sinif, it.onizleme) }

    private fun widgetAdedi(w: WidgetOge) = runCatching {
        android.appwidget.AppWidgetManager.getInstance(this).getAppWidgetIds(android.content.ComponentName(this, w.sinif)).size
    }.getOrDefault(0)

    /** Telefonun "ana ekrana ekle" penceresini açar; telefon desteklemiyorsa elle ekleme yolunu anlatır */
    private fun widgetiEkle(w: WidgetOge) {
        val awm = android.appwidget.AppWidgetManager.getInstance(this)
        fun elle() {
            AlertDialog.Builder(this, if (tema.koyu) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle("Widget'ı elle ekleyin")
                .setMessage("Ana ekranda boş bir yere uzun basın → Widget'lar → Ezan Vaktim'i seçin ve istediğiniz widget'ı ekrana sürükleyin.")
                .setPositiveButton("Tamam", null).show()
        }
        if (Build.VERSION.SDK_INT >= 26 && awm.isRequestPinAppWidgetSupported) {
            if (!awm.requestPinAppWidget(android.content.ComponentName(this, w.sinif), null, null)) elle()
        } else elle()
    }

    /** Ayarlar'da temaların altındaki "Ana Ekran Sayacı" bölümü: en yeni birkaç widget, düğmeyle hepsi açılır.
     *  Önizlemeye dokununca widget ana ekrana eklenir. */
    private fun anaEkranSayaciKarti(): View {
        val hepsi = widgetListesi().associateBy { it.sinif }
        // Görünüş sırası: en yeniler başta; dar olanlar ikişer yan yana
        val sira = listOf(
            listOf(WidgetHilalCami::class.java), listOf(WidgetMinareler::class.java), listOf(WidgetInce::class.java),
            listOf(WidgetYarim::class.java), listOf(WidgetKemerliHilal::class.java, WidgetKartpostal::class.java), listOf(WidgetAksamGece::class.java, WidgetKadran::class.java),
            listOf(WidgetGokyuzu::class.java), listOf(WidgetKandiller::class.java), listOf(WidgetCini::class.java),
            listOf(WidgetTakvim::class.java, WidgetKemer::class.java), listOf(WidgetSaydam::class.java, WidgetMini::class.java)
        ).map { satir -> satir.mapNotNull { hepsi[it] } }.let { s ->
            val konan = s.flatten().map { it.sinif }.toSet()
            s + hepsi.values.filter { it.sinif !in konan }.map { listOf(it) }
        }
        val c = kart()
        c.addView(etiket("Ana Ekran Sayacı"))
        c.addView(yazi("${hepsi.size} widget • beğendiğine dokun, ana ekranına ekle", 12.5f, YAZI2), lp(ust = 4, alt = 10))
        fun onizleme(w: WidgetOge) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(3), dp(4), dp(3), dp(6))
            contentDescription = "${w.ad}, ana ekrana ekle"
            setOnClickListener { widgetiEkle(w) }
            addView(ImageView(context).apply { setImageResource(w.resim); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(-1, -2))
            addView(yazi(w.ad + " · " + w.boyut + if (widgetAdedi(w) > 0) " · ekli" else "", 11.5f, YAZI, widgetAdedi(w) > 0).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 4))
        }
        fun satirlar(l: List<List<WidgetOge>>) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            for (s in l) addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                for (w in s) addView(onizleme(w), LinearLayout.LayoutParams(0, -2, 1f))
            }, LinearLayout.LayoutParams(-1, -2))
        }
        val ILK = 3
        val ilk = satirlar(sira.take(ILK)); c.addView(ilk, LinearLayout.LayoutParams(-1, -2))
        // Kalanlar ancak istenince hazırlanır: Ayarlar sayfası hızlı açılsın
        var kalan: View? = null; var acik = false
        val dugme = yazi("", 13.5f, VURGU, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(4)) }
        fun duzenle() {
            ilk.getChildAt(ILK - 1).alpha = if (acik) 1f else 0.38f
            kalan?.visibility = if (acik) View.VISIBLE else View.GONE
            dugme.text = if (acik) "Daralt ⌃" else "Tüm widget'ları göster ⌄"
        }
        dugme.setOnClickListener {
            acik = !acik
            if (acik && kalan == null) kalan = satirlar(sira.drop(ILK)).also { c.addView(it, c.indexOfChild(dugme), LinearLayout.LayoutParams(-1, -2)) }
            duzenle()
            // Uzun liste kapanınca sayfa bölümün başına döner (yoksa Ayarlar'ın dibinde kalınırdı)
            if (!acik) c.post {
                var u: android.view.ViewParent? = c.parent
                while (u != null && u !is ScrollView) u = u.parent
                (u as? ScrollView)?.let { sv -> val r = android.graphics.Rect(); c.getDrawingRect(r); sv.offsetDescendantRectToMyCoords(c, r); sv.scrollTo(0, (r.top - dp(8)).coerceAtLeast(0)) }
            }
        }
        c.addView(dugme, LinearLayout.LayoutParams(-1, -2)); duzenle()
        return c
    }

    private fun widgetEkleSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Ana Ekran Sayacı", "Vakitleri ana ekranınızda görün", geri = true))
        // En yeniler başta: cami fotoğraflılar, çizimliler, temaya uyanlar
        val yeni = YeniWidgetlar.LISTE.associate { it.sinif to it.fotolu }
        val liste = widgetListesi().sortedBy { when (yeni[it.sinif]) { true -> 0; false -> 1; else -> 2 } }
        val ilkCizim = YeniWidgetlar.LISTE.first().sinif; val ilkFoto = YeniWidgetlar.LISTE.first { it.fotolu }.sinif
        for (w in liste) {
            when (w.sinif) {
                WidgetBuyuk::class.java -> "Temanıza uyanlar"
                ilkCizim -> "Çizimli tasarımlar"
                ilkFoto -> "Cami fotoğraflılar"
                else -> null
            }?.let { k.addView(yazi(it, 18f, YAZI, true), lp(ust = 10, alt = 8)) }
            val adet = widgetAdedi(w)
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(w.ad, 17f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(w.boyut, 12f, VURGU, true).apply {
                setPadding(dp(8), dp(3), dp(8), dp(3)); background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(8))
            })
            c.addView(ust)
            c.addView(yazi(w.acik + if (adet > 0) " · ana ekranda $adet adet" else "", 13f, YAZI2), lp(ust = 4))
            c.addView(ImageView(this).apply {
                setImageResource(w.resim); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; maxHeight = dp(170)
            }, lp(ust = 10))
            c.addView(anaButon("＋ Ana Ekrana Ekle") { widgetiEkle(w) }, lp(ust = 10))
            k.addView(c)
        }
        k.addView(yazi("Elle eklemek için: ana ekranda boş bir yere basılı tutun → Widget'lar → Ezan Vaktim. Boyutu, widget'ı basılı tutup kenar tutamaçlarını çekerek değiştirebilirsiniz; tek satıra küçülünce ince görünüme geçer. \"Temanıza uyanlar\" bölümündeki widget'ların renkleri seçtiğiniz temaya uyar, diğerlerinin renkleri sabittir. Widget'a dokunursanız uygulama açılır.", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        return kaydirma(k)
    }

    private fun webAc(url: String) {
        if (Guncelleme.githubSurumLinki(url) && Guncelleme.playdenMi(this)) { Guncelleme.ac(this); return }
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure { toast("Açılamadı") }
    }

    private fun haritadaAc(m: Mekan) {
        val g = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${m.enlem},${m.boylam}?q=" + Uri.encode(m.ara)))
        if (runCatching { startActivity(g) }.isFailure) webAc("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(m.ara))
    }

    private fun gez360(m: Mekan) {
        val sv = Intent(Intent.ACTION_VIEW, Uri.parse("google.streetview:cbll=${m.enlem},${m.boylam}&cbp=0,0,0,0,0")).setPackage("com.google.android.apps.maps")
        if (runCatching { startActivity(sv) }.isSuccess) return
        webAc("https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${m.enlem},${m.boylam}")
    }

    private fun mekanlarSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Kutsal Mekânlar", "360° gezin, haritada görün, canlı izleyin", geri = true))
        val cipler = LinearLayout(this)
        k.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(cipler) }, lp(alt = 12))
        for (b in Mekanlar.BOLGELER) {
            val sec = b == mekanBolge
            cipler.addView(yazi(b, 14f, if (sec) VURGU_YAZI else YAZI, true).apply {
                gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(8))
                background = yuvarlak(if (sec) VURGU else KART, dpf(16), dp(1), if (sec) VURGU else CIZGI)
                setOnClickListener { mekanBolge = b; goster(sayfa) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        for (m in Mekanlar.LISTE.filter { it.yer == mekanBolge }) {
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(m.ad, 18f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(m.arapca, 17f, VURGU).apply { typeface = trHat })
            c.addView(ust)
            c.addView(yazi(m.bilgi, 14f, YAZI2).apply { setLineSpacing(0f, 1.15f) }, lp(ust = 8))
            val bt = LinearLayout(this)
            bt.addView(anaButon("◎ 360° Gez") { webAc("https://www.youtube.com/results?search_query=" + Uri.encode(m.ara + " 360 VR")) },
                LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            bt.addView(ikinciButon(if (m.canli != null) "● Canlı izle" else "⌖ Haritada") {
                if (m.canli != null) webAc(m.canli) else haritadaAc(m)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(bt, lp(ust = 12))
            val linkler = KelimeAkis(this, dp(14), true)
            fun link(m2: String, f: () -> Unit) = linkler.addView(yazi(m2, 13f, VURGU, true).apply { setPadding(0, dp(4), 0, dp(4)); setOnClickListener { f() } })
            if (m.canli != null) link("⌖ Haritada ›") { haritadaAc(m) }
            link("Google fotoğrafları ›") { webAc("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(m.ara)) }
            if (m.tur != null) link("${m.turAd} ›") { webAc(m.tur) }
            c.addView(linkler, lp(ust = 10))
            k.addView(c)
        }
        k.addView(yazi("360° Gez, YouTube'daki 360° videoları açar; telefonu çevirerek ya da sürükleyerek etrafa bakabilirsiniz. Fotoğraflar ve 360° kareler Google Haritalar'dan açılır. İnternet gerekir.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        k.addView(reklamAlani("mekanlar"))
        return k
    }

    private fun hadislerSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Hadisler", "${Hadisler.LISTE.size} hadis · ${Hadisler.KONULAR.size} konu", geri = true))
        // arama
        val ara = girdiKutusu("🔍  Hadislerde ara (örn. komşu, sabır, oruç)", false).apply {
            setText(hadisArama); setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        k.addView(ara, lp(alt = 10))
        // konu çipleri (yatay kaydırılır)
        val cipler = LinearLayout(this)
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(cipler) }
        k.addView(hs, lp(alt = 12))
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(liste)
        k.addView(yazi("Kaynak: ${Hadisler.KITAP}. Hadis numaraları ve kaynakları kitaptaki gibidir.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))

        fun sade(t: String) = t.lowercase(java.util.Locale("tr")).replace('â', 'a').replace('î', 'i').replace('û', 'u').replace('’', '\'')
        fun doldur() {
            liste.removeAllViews()
            val q = sade(hadisArama.trim())
            val sonuc = Hadisler.LISTE.filter { h ->
                (hadisKonu == null || q.isNotEmpty() || h.konu == hadisKonu) &&
                    (q.isEmpty() || q.split(' ').filter { it.isNotBlank() }.all { w -> sade(h.metin + " " + h.konu + " " + h.kaynak).contains(w) })
            }
            if (q.isNotEmpty()) liste.addView(yazi(if (sonuc.isEmpty()) "\"${hadisArama.trim()}\" için hadis bulunamadı." else "${sonuc.size} hadis bulundu", 13f, YAZI2), lp(alt = 8))
            var sonKonu: String? = null
            for (h in sonuc) {
                if ((hadisKonu == null || q.isNotEmpty()) && h.konu != sonKonu) { liste.addView(etiket(h.konu), lp(ust = 8, alt = 8)); sonKonu = h.konu }
                val c = kart(16)
                c.addView(TextView(this).apply {
                    text = "“${h.metin}”"; textSize = 17f; setTextColor(YAZI)
                    setTypeface(Typeface.SERIF, Typeface.NORMAL); setLineSpacing(dpf(4), 1f); setTextIsSelectable(true)
                })
                val alt = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                alt.addView(yazi("— ${h.kaynak}", 12f, VURGU), LinearLayout.LayoutParams(0, -2, 1f))
                alt.addView(yazi("➦ Paylaş", 13f, VURGU, true).apply {
                    setPadding(dp(10), dp(6), dp(4), dp(6))
                    setOnClickListener { hikayeGoster("HADİS-İ ŞERİF", h.metin, null, null, h.kaynak) }
                })
                c.addView(alt, lp(ust = 10))
                liste.addView(c)
            }
        }
        fun cipleriCiz() {
            cipler.removeAllViews()
            fun cip(ad: String, konu: String?) {
                val sec = hadisKonu == konu && hadisArama.isBlank()
                cipler.addView(yazi(ad, 13.5f, if (sec) VURGU_YAZI else YAZI, true).apply {
                    background = yuvarlak(if (sec) VURGU else KART, dpf(16), dp(1), if (sec) VURGU else CIZGI)
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    setOnClickListener {
                        hadisKonu = konu
                        if (hadisArama.isNotEmpty()) { hadisArama = ""; ara.setText("") }
                        cipleriCiz(); doldur()
                    }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
            cip("Tümü", null)
            Hadisler.KONULAR.forEach { cip(it, it) }
        }
        cipleriCiz(); doldur()
        hadisKonu?.let { secili -> hs.post { (0 until cipler.childCount).map { cipler.getChildAt(it) }.firstOrNull { (it as? TextView)?.text == secili }?.let { hs.scrollTo(maxOf(0, it.left - dp(16)), 0) } } }
        ara.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) {
                val yeni = e?.toString() ?: ""
                if (yeni == hadisArama) return
                hadisArama = yeni; cipleriCiz(); doldur()
            }
        })
        return kaydirma(k)
    }
    private var hadisArama = ""

    // ---------- Kütüphane ----------
    private var acikEser: String? = null
    private var eserArama = ""
    private var eserBolum: String? = null
    private var eserSinir = 40
    private var eserAraIs = Runnable {}

    private fun kutuphaneSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Kütüphane", "İndir, internetsiz oku ve ara", geri = true))
        for (e in Kutuphane.ESERLER) {
            val durum = when {
                e.gomulu -> "✓ Hazır, indirme gerekmez"
                Kutuphane.inen == e.id -> "İndiriliyor…"
                Kutuphane.eski(this, e) -> "Güncelleme var"
                Kutuphane.indi(this, e) -> "✓ İndirildi"
                else -> "İndir · ${boyutYazi(e.boyut)}"
            }
            val c = kart(14)
            val sat = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            sat.addView(eserGorseli(e), LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(14) })
            val sag = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sag.addView(yazi(e.ad, 17f, YAZI, true))
            sag.addView(yazi(e.yazar, 13f, YAZI2), lp(ust = 2))
            sag.addView(yazi(e.kisa, 12.5f, YAZI2), lp(ust = 4))
            sag.addView(yazi(durum, 12.5f, VURGU, true), lp(ust = 6))
            sat.addView(sag, LinearLayout.LayoutParams(0, -2, 1f))
            sat.addView(yazi("›", 24f, YAZI2))
            c.addView(sat)
            c.setOnClickListener { eserAc(e.id) }
            k.addView(c)
        }
        k.addView(yazi("Kütüphanedeki eserler yalnız telif sorunu olmayan ya da yayıncısının izin verdiği metinlerdir. Her eserin kaynağı kendi sayfasında yazar.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        return kaydirma(k)
    }

    private fun eserAc(id: String) {
        if (acikEser != id) { eserArama = ""; eserBolum = Kutuphane.bul(id)?.let { Kutuphane.sonBolum(this, it) }; eserSinir = 40 }
        acikEser = id
        altSayfa(Sayfa.ESER)
    }

    private fun boyutYazi(b: Long) = if (b < 1024 * 1024) "%d KB".format(java.util.Locale("tr"), (b + 1023) / 1024) else "%.1f MB".format(java.util.Locale("tr"), b / 1048576.0)

    private fun eserGorseli(e: Kutuphane.Eser): View = FrameLayout(this).apply {
        background = yuvarlak((VURGU and 0x00FFFFFF) or 0x22000000, dpf(16))
        val res = when (e.birim) { "hadis" -> R.drawable.bolum_hadis; "ayet" -> R.drawable.bolum_kuran; else -> R.drawable.bolum_okuma }
        addView(bolumGorsel(res), FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
    }

    /** Açılamayan eserin kimliği (sonsuz yeniden deneme olmasın) */
    private var eserHata: String? = null

    private fun eserSayfasi(): View {
        val e = Kutuphane.bul(acikEser) ?: return kutuphaneSayfasi()
        val k = kolon()
        k.addView(baslik(e.ad, e.yazar, geri = true))
        val indi = Kutuphane.indi(this, e)
        k.addView(eserDurumKarti(e))
        if (!indi) { k.addView(eserBilgiKarti(e)); return kaydirma(k) }
        if (!Kutuphane.bellekte(e)) {
            if (eserHata == e.id) {
                // Açılamadı: sonsuz "Açılıyor…" döngüsüne girme, haber ver ve yeniden denet
                k.addView(yazi("Bu eser açılamadı.", 14.5f, HATA, true).apply { gravity = Gravity.CENTER }, lp(ust = 16))
                k.addView(yazi("Tekrar dene", 14.5f, VURGU, true).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10))
                    setOnClickListener { eserHata = null; goster(Sayfa.ESER) }
                }, lp(alt = 8))
                k.addView(eserBilgiKarti(e), lp(ust = 14))
                return kaydirma(k)
            }
            k.addView(yazi("Açılıyor…", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 16, alt = 16))
            val uc = applicationContext
            Thread {
                val tamam = runCatching { Kutuphane.maddeler(uc, e).forEach { it.ara } }.isSuccess && Kutuphane.bellekte(e)
                runOnUiThread {
                    if (!tamam) eserHata = e.id
                    if (sayfa == Sayfa.ESER && acikEser == e.id) goster(Sayfa.ESER)
                }
            }.start()
            k.addView(eserBilgiKarti(e), lp(ust = 14))
            return kaydirma(k)
        }
        eserOkuyucu(e, k)
        k.addView(eserBilgiKarti(e), lp(ust = 14))
        return kaydirma(k)
    }

    /** Hazır → İndir → Tamam adımları ve İndir düğmesi; indikten sonra küçük bir durum satırı */
    private fun eserDurumKarti(e: Kutuphane.Eser): View {
        val c = kart(16)
        val iniyor = Kutuphane.inen == e.id
        val indi = Kutuphane.indi(this, e)
        if (indi && !iniyor) {
            val sat = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            sat.addView(yazi("✓", 16f, VURGU_YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(15)) }, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(12) })
            val orta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            orta.addView(yazi(if (Kutuphane.eski(this, e)) "Yeni sürümü var" else if (e.gomulu) "Hazır, internetsiz okunur" else "İndirildi, internetsiz okunur", 14.5f, YAZI, true))
            orta.addView(yazi(if (e.gomulu) "Uygulamayla birlikte gelir, indirme gerekmez" else "Telefonda ${boyutYazi(Kutuphane.kaplanan(this, e))} yer kaplıyor", 12f, YAZI2), lp(ust = 2))
            sat.addView(orta, LinearLayout.LayoutParams(0, -2, 1f))
            if (Kutuphane.eski(this, e)) sat.addView(yazi("Güncelle", 13.5f, VURGU, true).apply { setPadding(dp(10), dp(8), dp(4), dp(8)); setOnClickListener { eserIndir(e) } })
            if (!e.gomulu) sat.addView(yazi("Sil", 13.5f, HATA, true).apply {
                setPadding(dp(12), dp(8), dp(4), dp(8))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("${e.ad} telefondan silinsin mi? İstediğiniz zaman yeniden indirebilirsiniz.")
                        .setPositiveButton("Sil") { _, _ -> Kutuphane.sil(this@MainActivity, e); goster(Sayfa.ESER) }
                        .setNegativeButton("Vazgeç", null).show()
                }
            })
            c.addView(sat)
            return c
        }
        // Üst: simge + başlık ve açıklama
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi("⬇", 30f, VURGU, true).apply { gravity = Gravity.CENTER; background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1F000000, dpf(18)) },
            LinearLayout.LayoutParams(dp(68), dp(68)).apply { marginEnd = dp(14) })
        val ustSag = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ustSag.addView(yazi(if (iniyor) "İndiriliyor" else "İndirmeye Hazır", 20f, YAZI, true))
        val aciklama = yazi(if (iniyor) "Lütfen bekleyin…" else "${e.ad} verilerini indirin. Bu işlem yalnızca bir kez yapılır (${boyutYazi(e.boyut)}).", 13.5f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }
        ustSag.addView(aciklama, lp(ust = 4))
        ust.addView(ustSag, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(ust)
        // Adımlar
        val adim = if (iniyor) 1 else 0
        val adimlar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        listOf("⬚" to "Hazır", "⬇" to "İndir", "✓" to "Tamam").forEachIndexed { i, (ikon, ad) ->
            if (i > 0) adimlar.addView(View(this).apply { setBackgroundColor(if (i <= adim) VURGU else CIZGI) }, LinearLayout.LayoutParams(0, dp(2), 1f).apply { bottomMargin = dp(22) })
            val s = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            val aktif = i == adim
            s.addView(yazi(ikon, 15f, if (i <= adim) VURGU else YAZI2, true).apply {
                gravity = Gravity.CENTER
                background = yuvarlak(KART, dpf(19), dp(if (aktif) 2 else 1), if (i <= adim) VURGU else CIZGI)
            }, LinearLayout.LayoutParams(dp(38), dp(38)))
            s.addView(yazi(ad, 12.5f, if (aktif) YAZI else YAZI2, aktif).apply {
                gravity = Gravity.CENTER
                if (aktif) { background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1F000000, dpf(10)); setPadding(dp(10), dp(3), dp(10), dp(3)) }
            }, lp(-2, -2, ust = 6))
            adimlar.addView(s, LinearLayout.LayoutParams(-2, -2))
        }
        c.addView(adimlar, lp(ust = 18))
        val cubuk = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; visibility = if (iniyor) View.VISIBLE else View.GONE
            progressTintList = android.content.res.ColorStateList.valueOf(VURGU)
        }
        c.addView(cubuk, lp(-1, dp(8), ust = 14))
        eserCubuk = cubuk; eserAciklama = aciklama
        c.addView(if (iniyor) ikinciButon("Durdur") { Kutuphane.iptalEt() } else anaButon("⬇  İndir") { eserIndir(e) }, lp(ust = 14))
        return c
    }
    private var eserCubuk: android.widget.ProgressBar? = null
    private var eserAciklama: TextView? = null

    private fun eserIndir(e: Kutuphane.Eser) {
        if (Kutuphane.inen != null) { toast("Başka bir indirme sürüyor"); return }
        val uc = applicationContext
        Thread {
            var son = 0L
            val hata = Kutuphane.indir(uc, e) { inen, toplam ->
                val simdi = System.currentTimeMillis()
                if (simdi - son > 150 || inen == toplam) {
                    son = simdi
                    runOnUiThread {
                        eserCubuk?.progress = (inen * 1000 / maxOf(1L, toplam)).toInt()
                        eserAciklama?.text = "${boyutYazi(inen)} / ${boyutYazi(toplam)}"
                    }
                }
            }
            runOnUiThread {
                if (hata != null) toast(hata) else toast("${e.ad} indirildi")
                if (sayfa == Sayfa.ESER || sayfa == Sayfa.KUTUPHANE) goster(sayfa)
            }
        }.start()
        handler.postDelayed({ if (sayfa == Sayfa.ESER && Kutuphane.inen == e.id) goster(Sayfa.ESER) }, 80)
    }

    private fun eserBilgiKarti(e: Kutuphane.Eser): View {
        val c = kart(18)
        c.addView(yazi("Bu içerikte ne var?", 20f, YAZI, true))
        c.addView(yazi(e.tanitim, 15f, YAZI).apply { setLineSpacing(dpf(4), 1f) }, lp(ust = 10))
        for (m in e.maddeler) {
            val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            s.addView(yazi("✓", 12f, VURGU_YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(11)) }, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(12) })
            s.addView(yazi(m, 15f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(s, lp(ust = 12))
        }
        c.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, dp(1), ust = 16, alt = 12))
        c.addView(yazi("Kaynak: ${e.kaynak}", 12f, YAZI2).apply { setLineSpacing(dpf(2), 1f) })
        if (e.lisans.isNotEmpty()) c.addView(yazi(e.lisans, 12f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 6))
        c.addView(yazi("Sürüm ${e.surum}", 12f, YAZI2), lp(ust = 6))
        if (e.baglantilar.isNotEmpty()) {
            c.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, dp(1), ust = 14, alt = 10))
            c.addView(yazi("Kitabın tamamı", 16f, YAZI, true))
            c.addView(yazi("Diyanet Dijital Kütüphane'de okuyabilir veya indirebilirsiniz.", 12.5f, YAZI2), lp(ust = 4))
            for ((ad, adres) in e.baglantilar) {
                c.addView(yazi("📖\uFE0E  $ad  ›", 15f, VURGU, true).apply {
                    setPadding(0, dp(8), 0, dp(8))
                    setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adres))) }.onFailure { toast("Tarayıcı açılamadı") } }
                }, lp(ust = 4))
            }
        }
        return c
    }

    /** İndirilmiş eseri aynı sayfada okutur: arama, bölümler ve sayfa sayfa liste */
    private fun eserOkuyucu(e: Kutuphane.Eser, k: LinearLayout) {
        val hepsi = Kutuphane.maddeler(this, e)
        val bolumler = Kutuphane.bolumler(hepsi)
        if (eserBolum != null && eserBolum !in bolumler) eserBolum = null
        k.addView(etiket("Oku ve ara"), lp(ust = 6, alt = 8))
        val ara = girdiKutusu("🔍  ${e.ad} içinde ara", false).apply {
            setText(eserArama); setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        k.addView(ara, lp(alt = 10))
        val cipler = LinearLayout(this)
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(cipler) }
        if (bolumler.size > 1) k.addView(hs, lp(alt = 12))
        val liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(liste)

        fun doldur() {
            liste.removeAllViews()
            val q = eserArama.trim()
            val sonuc = if (q.isNotEmpty()) Kutuphane.ara(hepsi, q) else if (eserBolum == null) hepsi else hepsi.filter { it.bolum == eserBolum }
            if (q.isNotEmpty()) liste.addView(yazi(if (sonuc.isEmpty()) "\"$q\" için sonuç bulunamadı." else "${sonuc.size} sonuç", 13f, YAZI2), lp(alt = 8))
            var sonBolum: String? = null
            for (m in sonuc.take(eserSinir)) {
                if ((eserBolum == null || q.isNotEmpty()) && m.bolum.isNotEmpty() && m.bolum != sonBolum) { liste.addView(etiket(m.bolum), lp(ust = 8, alt = 8)); sonBolum = m.bolum }
                val c = kart(16)
                if (m.baslik.isNotEmpty()) c.addView(yazi(m.baslik, 12.5f, VURGU, true), lp(alt = 8))
                if (m.arapca.isNotEmpty()) c.addView(TextView(this).apply {
                    text = m.arapca; textSize = if (e.birim == "ayet") 25f else 20f; setTextColor(YAZI); typeface = trHat
                    gravity = Gravity.END; textDirection = View.TEXT_DIRECTION_RTL
                    setLineSpacing(dpf(8), 1f); setTextIsSelectable(true)
                }, lp(alt = 10))
                c.addView(TextView(this).apply {
                    text = if (e.id == "riyazussalihin") "“${m.metin}”" else m.metin
                    textSize = 17f; setTextColor(YAZI)
                    setTypeface(Typeface.SERIF, Typeface.NORMAL); setLineSpacing(dpf(4), 1f); setTextIsSelectable(true)
                })
                if (m.aciklama.isNotEmpty()) {
                    val ac = yazi(m.aciklama, 14.5f, YAZI2).apply { setLineSpacing(dpf(3), 1f); visibility = View.GONE; setTextIsSelectable(true) }
                    c.addView(yazi("Açıklama ›", 13f, VURGU, true).apply {
                        setPadding(0, dp(10), 0, dp(4))
                        setOnClickListener { val a = ac.visibility == View.VISIBLE; ac.visibility = if (a) View.GONE else View.VISIBLE; text = if (a) "Açıklama ›" else "Açıklamayı gizle" }
                    })
                    c.addView(ac, lp(ust = 4))
                }
                val alt = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                alt.addView(yazi(if (m.kaynak.isNotEmpty()) "— ${m.kaynak}" else "", 12f, VURGU), LinearLayout.LayoutParams(0, -2, 1f))
                alt.addView(yazi("➦ Paylaş", 13f, VURGU, true).apply {
                    setPadding(dp(10), dp(6), dp(4), dp(6))
                    setOnClickListener { hikayeGoster(when (e.birim) { "hadis" -> "HADİS-İ ŞERİF"; "ayet" -> "AYET-İ KERİME"; else -> e.ad.uppercase(java.util.Locale("tr")) }, m.metin, m.arapca.ifEmpty { null }, null, listOf(m.kaynak, e.ad).filter { it.isNotEmpty() }.distinct().joinToString(" · ")) }
                })
                c.addView(alt, lp(ust = 10))
                liste.addView(c)
            }
            if (sonuc.size > eserSinir) liste.addView(ikinciButon("Daha fazla göster (${sonuc.size - eserSinir} kaldı)") { eserSinir += 40; doldur() }, lp(ust = 4))
        }
        fun cipleriCiz() {
            cipler.removeAllViews()
            fun cip(ad: String, b: String?) {
                val sec = eserBolum == b && eserArama.isBlank()
                cipler.addView(yazi(ad, 13.5f, if (sec) VURGU_YAZI else YAZI, true).apply {
                    background = yuvarlak(if (sec) VURGU else KART, dpf(16), dp(1), if (sec) VURGU else CIZGI)
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    setOnClickListener {
                        eserBolum = b; eserSinir = 40; Kutuphane.setSonBolum(this@MainActivity, e, b)
                        if (eserArama.isNotEmpty()) { eserArama = ""; ara.setText("") }
                        cipleriCiz(); doldur()
                    }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
            cip("Tümü", null)
            bolumler.forEach { cip(it, it) }
        }
        cipleriCiz(); doldur()
        eserBolum?.let { secili -> hs.post { (0 until cipler.childCount).map { cipler.getChildAt(it) }.firstOrNull { (it as? TextView)?.text == secili }?.let { hs.scrollTo(maxOf(0, it.left - dp(16)), 0) } } }
        ara.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun afterTextChanged(x: android.text.Editable?) {
                val yeni = x?.toString() ?: ""
                if (yeni == eserArama) return
                eserArama = yeni; eserSinir = 40
                handler.removeCallbacks(eserAraIs)
                eserAraIs = Runnable { cipleriCiz(); doldur() }
                handler.postDelayed(eserAraIs, 250)
            }
        })
    }

    // ---------- Takvim ----------
    private var takvimHicri = false
    private var takvimSecili: LocalDate = LocalDate.now()
    private var takvimHicriBas: LocalDate? = null

    private fun hicriAyBasi(t: LocalDate): LocalDate {
        var g = t
        while (Takvim.hicri(g, ayar.hicriFark).gun != 1) g = g.minusDays(1)
        return g
    }

    // ---------- Takvim: liste görünümü (Hicrî kart, sıradaki gün, Üç Aylar, aylara göre günler) ----------
    private var takvimSekme = 0

    private fun takvimBaslik(): View {
        val ust = FrameLayout(this)
        ust.addView(yazi("Takvim", 22f, YAZI, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        ust.addView(okDaire(YAZI, yuvarlak(KART, dpf(20), dp(1), CIZGI), "Geri") { onBackPressed() },
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.START or Gravity.CENTER_VERTICAL))
        val sec = LinearLayout(this).apply {
            background = yuvarlak(if (tema.koyu) Color.parseColor("#1FFFFFFF") else Color.parseColor("#12000000"), dpf(14))
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        listOf("☰" to "Liste görünümü", "▦" to "Aylık takvim görünümü").forEachIndexed { i, (simge, ac) ->
            val secili = (i == 0) == ayar.takvimListe
            sec.addView(yazi(simge, 17f, if (secili) VURGU else YAZI2, true).apply {
                gravity = Gravity.CENTER; contentDescription = ac
                background = if (secili) yuvarlak(if (tema.koyu) Color.parseColor("#33FFFFFF") else Color.WHITE, dpf(11)) else null
                setOnClickListener { if (!secili) { ayar.takvimListe = i == 0; goster(Sayfa.TAKVIM) } }
            }, LinearLayout.LayoutParams(dp(42), dp(36)))
        }
        ust.addView(sec, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL))
        ust.layoutParams = lp(ust = 4, alt = 16)
        return ust
    }

    /** Liste görünümünden bir güne dokunulunca aylık takvimde o günü aç */
    private fun takvimGunAc(t: LocalDate) {
        ayar.takvimListe = false
        takvimSecili = t
        if (takvimHicri) takvimHicriBas = hicriAyBasi(t) else takvimAy = YearMonth.from(t)
        goster(Sayfa.TAKVIM)
    }

    private fun takvimAltin() = tema.vurgu2 ?: Color.parseColor("#D8B55B")

    private fun diniHicri(dg: DiniGun) = Takvim.hicri(if (dg.gece) dg.tarih.plusDays(1) else dg.tarih, ayar.hicriFark)

    private fun takvimListeSayfasi(): View {
        val k = kolon()
        k.addView(takvimBaslik())
        val bugun = LocalDate.now()
        val fark = ayar.hicriFark
        val h = Takvim.hicri(bugun, fark)
        val yaklasan = Takvim.diniGunler(bugun, fark)
        val siradaki = yaklasan.firstOrNull()
        val altin = takvimAltin()
        val tr = java.util.Locale("tr")
        fun gunYazi(dg: DiniGun) = Takvim.GUNLER[dg.tarih.dayOfWeek.value - 1] + if (dg.gece) " akşamı" else ""

        // ---- Hicrî tarih kartı
        val zemin = tema.basKutu ?: if (tema.koyu) intArrayOf(karisRenk(tema.ust, Color.BLACK, 0.2f), karisRenk(tema.orta, Color.BLACK, 0.3f), karisRenk(tema.alt, Color.BLACK, 0.45f))
            else intArrayOf(karisRenk(VURGU, Color.BLACK, 0.42f), karisRenk(VURGU, Color.BLACK, 0.58f), karisRenk(VURGU, Color.BLACK, 0.72f))
        val kahraman = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, zemin).apply {
                cornerRadius = dpf(26); if (tema.koyu) setStroke(dp(1), CIZGI)
            }
            elevation = dpf(6); clipToOutline = true
            setOnClickListener { siradaki?.let { takvimGunAc(it.tarih) } }
        }
        kahraman.addView(TakvimSusView(this), FrameLayout.LayoutParams(-1, -1))
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(16)) }
        val ustSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val evre = AyEvresi.oran(bugun)
        val ayKaranlik = Color.parseColor("#1E2747"); val ayAydinlik = Color.parseColor("#F1E2AE")
        ustSatir.addView(AyView(this, evre, ayKaranlik, ayAydinlik).apply { contentDescription = AyEvresi.ad(evre) },
            LinearLayout.LayoutParams(dp(88), dp(88)).apply { marginEnd = dp(14) })
        val sag = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sag.addView(yazi("${h.gun} ${h.ayAdi} ${h.yil}", 26f, Color.WHITE, true).apply {
            typeface = yaziCokKalin; maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(15, 27, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }, LinearLayout.LayoutParams(-1, dp(36)))
        sag.addView(yazi(Takvim.uzunTarih(bugun), 13.5f, Color.parseColor("#DDFFFFFF")), lp(ust = 4))
        sag.addView(yazi(AyEvresi.ad(evre), 12.5f, altin, true).apply {
            background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), altin); setPadding(dp(12), dp(5), dp(12), dp(5))
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        ustSatir.addView(sag, LinearLayout.LayoutParams(0, -2, 1f))
        ic.addView(ustSatir)

        // ayın evreleri
        val ayBas = bugun.minusDays((h.gun - 1).toLong())
        var ayGun = 29
        if (Takvim.hicri(ayBas.plusDays(29), fark).gun != 1) ayGun = 30
        val hedef = siradaki?.let { s -> diniHicri(s).takeIf { it.ay == h.ay && it.yil == h.yil }?.let { it.gun - 1 } }
        ic.addView(EvreSeridiView(this, (0 until ayGun).map { AyEvresi.oran(ayBas.plusDays(it.toLong())) }, h.gun - 1, hedef,
            ayKaranlik, ayAydinlik, altin), LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(12) })

        if (siradaki != null) {
            val alt = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
            val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sol.addView(yazi("SIRADAKİ", 11f, altin, true).apply { letterSpacing = 0.18f })
            sol.addView(yazi(siradaki.ad, 21f, Color.WHITE, true).apply { maxLines = 2 }, lp(ust = 4))
            val sh = diniHicri(siradaki)
            sol.addView(yazi("${siradaki.tarih.dayOfMonth} ${Takvim.AYLAR[siradaki.tarih.monthValue - 1]} ${gunYazi(siradaki)} · ${sh.gun} ${sh.ayAdi}",
                12.5f, Color.parseColor("#B8FFFFFF")), lp(ust = 4))
            alt.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
            val n = ChronoUnit.DAYS.between(bugun, siradaki.tarih)
            val sayi = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
            if (n > 0) {
                sayi.addView(yazi("$n", 44f, Color.WHITE, true).apply { typeface = yaziCokKalin; textSize = 46f })
                sayi.addView(yazi(" gün", 15f, Color.parseColor("#CCFFFFFF")), LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(8) })
            } else sayi.addView(yazi(if (siradaki.gece) "Bu gece" else "Bugün", 20f, altin, true), LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(4) })
            alt.addView(sayi, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
            ic.addView(alt, lp(ust = 4))
        }
        kahraman.addView(ic, FrameLayout.LayoutParams(-1, -2))
        k.addView(kahraman, lp(alt = 14))

        // ---- sekmeler
        val yil = bugun.year
        k.addView(secimSeridi(listOf("Yaklaşanlar", "$yil", "${yil + 1}", "${yil + 2}"), takvimSekme) { takvimSekme = it; goster(Sayfa.TAKVIM) }, lp(alt = 14))

        if (takvimSekme == 0) ucAylarKarti(bugun, altin)?.let { k.addView(it, lp(alt = 8)) }

        val hamListe = if (takvimSekme == 0) yaklasan
            else (yil + takvimSekme).let { y -> Takvim.diniGunler(LocalDate.of(y, 1, 1), fark).filter { it.tarih.year == y } }
        // bayram günleri tek satırda: "Ramazan Bayramı" 9–11 Mart
        val bitisler = HashMap<DiniGun, LocalDate>()
        val liste = mutableListOf<DiniGun>()
        for (dg in hamListe) {
            val bayram = Regex("^(.* Bayramı) \\d+\\. Gün$").find(dg.ad)?.groupValues?.get(1)
            val onceki = liste.lastOrNull()
            if (bayram != null && onceki != null && onceki.ad == bayram && bitisler[onceki]?.plusDays(1) == dg.tarih) { bitisler[onceki] = dg.tarih; continue }
            if (bayram != null) { val yeni = dg.copy(ad = bayram); liste += yeni; bitisler[yeni] = dg.tarih } else liste += dg
        }
        fun ayYazi(t: LocalDate) = Takvim.AYLAR[t.monthValue - 1]
        val vurgulu = liste.firstOrNull { !(bitisler[it] ?: it.tarih).isBefore(bugun) }
        val rozetZemin = (altin and 0x00FFFFFF) or 0x33000000
        val rozetYazi = if (tema.koyu) altin else karisRenk(altin, Color.BLACK, 0.48f)
        val dugumZemin = if (Color.alpha(KART) > 200) KART else karisRenk(tema.orta, Color.WHITE, Color.alpha(KART) / 255f)
        var sonAy = ""
        liste.forEachIndexed { i, dg ->
            val hg = diniHicri(dg)
            val ayAnahtar = "${hg.ayAdi} ${hg.yil}"
            if (ayAnahtar != sonAy) {
                sonAy = ayAnahtar
                k.addView(yazi(ayAnahtar.uppercase(tr), 12f, YAZI2, true).apply { letterSpacing = 0.18f },
                    LinearLayout.LayoutParams(-1, -2).apply { marginStart = dp(42); topMargin = dp(12); bottomMargin = dp(8) })
            }
            val gecti = (bitisler[dg] ?: dg.tarih).isBefore(bugun)
            val oneCikan = dg === vurgulu
            val satir = LinearLayout(this).apply { if (gecti) alpha = 0.55f }
            satir.addView(ZamanDugumView(this, oneCikan, i > 0, i < liste.size - 1, if (gecti) YAZI2 else altin, dugumZemin),
                LinearLayout.LayoutParams(dp(34), -1).apply { marginEnd = dp(8) })
            val kartV = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(KART, dpf(20), dp(if (oneCikan) 2 else 1), if (oneCikan) (altin and 0x00FFFFFF) or 0xB3000000.toInt() else CIZGI)
                setPadding(dp(10), dp(10), dp(6), dp(10))
                if (!tema.koyu) elevation = dpf(2)
                setOnClickListener { takvimGunAc(dg.tarih) }
            }
            val ramazanBas = dg.ad.startsWith("Ramazan Başlangıcı")
            val bayramMi = dg.ad.endsWith("Bayramı")
            val (kutuZemin, kutuYazi) = when {
                ramazanBas -> VURGU to VURGU_YAZI
                bayramMi -> rozetZemin to rozetYazi
                else -> ((VURGU and 0x00FFFFFF) or 0x1F000000) to VURGU
            }
            val kutu = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = yuvarlak(kutuZemin, dpf(14))
            }
            kutu.addView(yazi("${dg.tarih.dayOfMonth}", 21f, kutuYazi, true).apply { gravity = Gravity.CENTER; typeface = yaziCokKalin })
            kutu.addView(yazi(Takvim.AYLAR_KISA[dg.tarih.monthValue - 1].uppercase(tr), 10.5f, kutuYazi, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.12f }, lp(ust = 2))
            kartV.addView(kutu, LinearLayout.LayoutParams(dp(52), dp(58)).apply { marginEnd = dp(10) })
            val orta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            orta.addView(yazi(dg.ad, 15.5f, YAZI, true).apply { maxLines = 2 })
            val bitis = bitisler[dg]
            val altYazi = if (bitis != null && bitis != dg.tarih) {
                val hb = Takvim.hicri(bitis, fark)
                (if (bitis.month == dg.tarih.month) "${dg.tarih.dayOfMonth}–${bitis.dayOfMonth} ${ayYazi(bitis)}"
                    else "${dg.tarih.dayOfMonth} ${ayYazi(dg.tarih)} – ${bitis.dayOfMonth} ${ayYazi(bitis)}") + " · ${hg.gun}–${hb.gun} ${hb.ayAdi}"
            } else (if (dg.gece) Takvim.GUNLER_KISA[dg.tarih.dayOfWeek.value - 1] + " akşamı" else gunYazi(dg)) + " · ${hg.gun} ${hg.ayAdi}"
            orta.addView(yazi(altYazi, 12f, YAZI2).apply {
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            }, lp(ust = 3))
            kartV.addView(orta, LinearLayout.LayoutParams(0, -2, 1f))
            val n = ChronoUnit.DAYS.between(bugun, dg.tarih)
            val bitisT = bitisler[dg] ?: dg.tarih
            val kalan = when {
                n < 0 && !bitisT.isBefore(bugun) -> "Bugün"
                n < 0 -> "Geçti"
                n == 0L -> if (dg.gece) "Bu gece" else "Bugün"
                n < 30 -> "$n gün"
                else -> java.time.Period.between(bugun, dg.tarih).let { p -> "${p.toTotalMonths()} ay" + if (p.days > 0) " ${p.days} gün" else "" }
            }
            kartV.addView(yazi(kalan, 12.5f, if (gecti) YAZI2 else rozetYazi, true).apply {
                gravity = Gravity.CENTER; maxLines = 1
                background = yuvarlak(if (gecti) Color.parseColor(if (tema.koyu) "#1FFFFFFF" else "#12000000") else rozetZemin, dpf(14))
                setPadding(dp(9), dp(6), dp(9), dp(6))
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
            kartV.addView(ZilView(this, ayar.duyuru, if (ayar.duyuru) altin else YAZI2).apply {
                contentDescription = if (ayar.duyuru) "Dini gün bildirimleri açık" else "Dini gün bildirimleri kapalı"
                setOnClickListener {
                    ayar.duyuru = !ayar.duyuru; degisti()
                    toast(if (ayar.duyuru) "Dini gün bildirimleri açıldı (o gün saat 10:00)" else "Dini gün bildirimleri kapatıldı")
                    goster(Sayfa.TAKVIM)
                }
            }, LinearLayout.LayoutParams(dp(32), dp(36)))
            satir.addView(kartV, LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = dp(4); bottomMargin = dp(4) })
            k.addView(satir, lp())
        }
        if (liste.isEmpty()) k.addView(yazi("Bu yılda gösterilecek dini gün yok.", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 16))
        k.addView(menuSatiri("▦", "İmsakiye", "Bu ayın tüm vakitleri") { imsakiyeAy = YearMonth.now(); altSayfa(Sayfa.IMSAKIYE) }, lp(ust = 14))
        k.addView(reklamAlani("takvim"))
        return kaydirma(k)
    }

    /** Üç Aylar zaman çizelgesi kartı: içinde bulunulan ya da sıradaki Recep–Ramazan dönemi */
    private fun ucAylarKarti(bugun: LocalDate, altin: Int): View? {
        val fark = ayar.hicriFark
        fun hc(t: LocalDate) = Takvim.hicri(t, fark)
        val h = hc(bugun)
        var r = bugun
        var g = 0
        if (h.ay in 6..8) { while (!(hc(r).ay == 6 && hc(r).gun == 1) && g++ < 100) r = r.minusDays(1) }
        else { while (!(hc(r).ay == 6 && hc(r).gun == 1) && g++ < 370) r = r.plusDays(1) }
        if (g >= 370) return null
        fun ilkGun(bas: LocalDate, ay: Int): LocalDate { var t = bas; var s = 0; while (hc(t).ay != ay && s++ < 40) t = t.plusDays(1); return t }
        val saban = ilkGun(r.plusDays(27), 7)
        val ramazan = ilkGun(saban.plusDays(27), 8)
        val bayram = ilkGun(ramazan.plusDays(27), 9)
        val toplam = ChronoUnit.DAYS.between(r, bayram).toFloat().coerceAtLeast(1f)
        val gunler = Takvim.diniGunler(r.minusDays(1), fark).filter { it.tarih.isBefore(bayram) }
        val isaretler = listOf("Regaib", "Miraç", "Berat", "Kadir").mapNotNull { ad ->
            gunler.firstOrNull { it.ad.startsWith(ad) }?.let { dg ->
                UcAylarView.Isaret(ad, "${dg.tarih.dayOfMonth} ${Takvim.AYLAR_KISA[dg.tarih.monthValue - 1]}",
                    (ChronoUnit.DAYS.between(r, dg.tarih) + if (dg.gece) 0.75f else 0.5f) / toplam,
                    dg.tarih.isBefore(bugun), ad == "Kadir")
            }
        }
        val basladi = !bugun.isBefore(r)
        val c = kart(16)
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi("Üç Aylar", 20f, VURGU, true), LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(yazi(if (basladi) "Bayrama ${ChronoUnit.DAYS.between(bugun, bayram)} gün" else "Üç aylara ${ChronoUnit.DAYS.between(bugun, r)} gün", 13.5f, YAZI2))
        c.addView(ust)
        val zemin = if (Color.alpha(KART) > 200) KART else karisRenk(tema.orta, Color.WHITE, Color.alpha(KART) / 255f)
        c.addView(UcAylarView(this, listOf(ChronoUnit.DAYS.between(r, saban) / toplam, ChronoUnit.DAYS.between(r, ramazan) / toplam), isaretler,
            if (basladi) (ChronoUnit.DAYS.between(r, bugun) + 0.5f) / toplam else null,
            UcAylarView.Renkler(YAZI, YAZI2, (VURGU and 0x00FFFFFF) or 0x2E000000, (VURGU and 0x00FFFFFF) or 0x73000000,
                (altin and 0x00FFFFFF) or 0x47000000, altin, if (tema.koyu) Color.WHITE else karisRenk(VURGU, Color.BLACK, 0.3f), zemin),
            yaziNormal, yaziKalin), lp(ust = 6))
        return c
    }

    private fun takvimSayfasi(): View {
        if (ayar.takvimListe) return takvimListeSayfasi()
        val k = kolon()
        k.addView(takvimBaslik())
        val bugun = LocalDate.now()
        // görünen aralık
        val bas: LocalDate; val son: LocalDate; val ustBaslik: String; val altBaslik: String
        if (takvimHicri) {
            bas = takvimHicriBas ?: hicriAyBasi(takvimSecili).also { takvimHicriBas = it }
            var e = bas.plusDays(28); while (Takvim.hicri(e.plusDays(1), ayar.hicriFark).gun != 1) e = e.plusDays(1)
            son = e
            val h = Takvim.hicri(bas, ayar.hicriFark)
            ustBaslik = "${h.ayAdi} ${h.yil}"
            altBaslik = if (bas.month == son.month) "${Takvim.AYLAR[bas.monthValue - 1]} ${bas.year}" else "${Takvim.AYLAR[bas.monthValue - 1]} – ${Takvim.AYLAR[son.monthValue - 1]} ${son.year}"
        } else {
            bas = takvimAy.atDay(1); son = takvimAy.atEndOfMonth()
            val h1 = Takvim.hicri(bas, ayar.hicriFark); val h2 = Takvim.hicri(son, ayar.hicriFark)
            ustBaslik = "${Takvim.AYLAR[takvimAy.monthValue - 1]} ${takvimAy.year}"
            altBaslik = if (h1.ayAdi == h2.ayAdi) "${h1.ayAdi} ${h1.yil}" else "${h1.ayAdi} – ${h2.ayAdi} ${h2.yil}"
        }
        fun ayDegistir(ileri: Boolean) {
            if (takvimHicri) {
                takvimHicriBas = if (ileri) son.plusDays(1) else hicriAyBasi(bas.minusDays(1))
            } else takvimAy = if (ileri) takvimAy.plusMonths(1) else takvimAy.minusMonths(1)
            goster(Sayfa.TAKVIM)
        }
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yuvarlakIkon("‹") { ayDegistir(false) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val bs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        bs.addView(yazi(ustBaslik, 22f, YAZI, true))
        bs.addView(yazi(altBaslik, 13f, VURGU, true), lp(ust = 2))
        nav.addView(bs, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yazi("Bugün", 13f, VURGU, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { takvimAy = YearMonth.now(); takvimSecili = bugun; takvimHicriBas = null; goster(Sayfa.TAKVIM) }
        })
        nav.addView(yuvarlakIkon("›") { ayDegistir(true) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        k.addView(nav, lp(alt = 12))
        k.addView(secimSeridi(listOf("Miladi", "Hicri"), if (takvimHicri) 1 else 0) {
            takvimHicri = it == 1
            if (takvimHicri) takvimHicriBas = hicriAyBasi(takvimSecili) else takvimAy = YearMonth.from(takvimSecili)
            goster(Sayfa.TAKVIM)
        }, lp(alt = 12))

        val dini = Takvim.diniGunler(bas.minusDays(2), ayar.hicriFark)
        val diniTarih = dini.associateBy { it.tarih }
        val c = kart(10)
        val baslikSatir = LinearLayout(this)
        for (g in Takvim.GUNLER_KISA) baslikSatir.addView(yazi(g, 12f, YAZI2, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(baslikSatir, lp(alt = 6))
        var gun = bas.minusDays((bas.dayOfWeek.value - 1).toLong())
        while (gun <= son) {
            val satir = LinearLayout(this)
            for (j in 0 until 7) {
                val t = gun
                val icinde = !t.isBefore(bas) && !t.isAfter(son)
                val dg = diniTarih[t]
                val secili = t == takvimSecili
                val h = Takvim.hicri(t, ayar.hicriFark)
                val buyuk = if (takvimHicri) h.gun else t.dayOfMonth
                val kucuk = if (takvimHicri) t.dayOfMonth else h.gun
                val hucre = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(6))
                    background = when {
                        secili -> yuvarlak(VURGU, dpf(12))
                        t == bugun -> yuvarlak(Color.TRANSPARENT, dpf(12), dp(2), VURGU)
                        else -> null
                    }
                    alpha = if (icinde) 1f else 0.35f
                    setOnClickListener { takvimSecili = t; if (!icinde) { if (takvimHicri) takvimHicriBas = hicriAyBasi(t) else takvimAy = YearMonth.from(t) }; goster(Sayfa.TAKVIM) }
                }
                val renk = if (secili) VURGU_YAZI else if (t.dayOfWeek == DayOfWeek.FRIDAY) VURGU else YAZI
                hucre.addView(yazi(buyuk.toString(), 17f, renk, true).apply { gravity = Gravity.CENTER })
                hucre.addView(yazi(kucuk.toString(), 10f, if (secili) VURGU_YAZI else YAZI2).apply { gravity = Gravity.CENTER })
                hucre.addView(yazi(if (dg != null) (if (dg.gece) "☾" else "●") else " ", 9f, if (secili) VURGU_YAZI else VURGU, true).apply { gravity = Gravity.CENTER })
                satir.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) })
                gun = gun.plusDays(1)
            }
            c.addView(satir)
        }
        c.addView(yazi(if (takvimHicri) "Büyük rakam hicri, küçük rakam miladi gündür. ☾ gece, ● gün olarak kutlanan dini günler."
            else "Büyük rakam miladi, küçük rakam hicri gündür. ☾ gece, ● gün olarak kutlanan dini günler.", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        k.addView(c)

        // seçili gün
        val sc = kart(14)
        val sh = Takvim.hicri(takvimSecili, ayar.hicriFark)
        sc.addView(etiket(if (takvimSecili == bugun) "Bugün" else Takvim.GUNLER_KISA[takvimSecili.dayOfWeek.value - 1]))
        sc.addView(yazi(Takvim.uzunTarih(takvimSecili), 18f, YAZI, true), lp(ust = 6))
        sc.addView(yazi("Hicri: $sh", 14f, YAZI2), lp(ust = 4))
        sc.addView(yazi("Rumi: ${Takvim.rumi(takvimSecili)}", 14f, YAZI2), lp(ust = 2))
        diniTarih[takvimSecili]?.let { sc.addView(yazi((if (it.gece) "☾  " else "✿  ") + it.ad + if (it.gece) " (akşamı)" else "", 15f, VURGU, true), lp(ust = 8)) }
        sc.addView(yazi("Bu günün namaz vakitleri ›", 14f, VURGU, true).apply {
            setPadding(0, dp(10), 0, 0); setOnClickListener { seciliGun = takvimSecili; goster(Sayfa.VAKIT) }
        })
        k.addView(sc)
        k.addView(menuSatiri("▦", "İmsakiye", "Bu ayın tüm vakitleri") { imsakiyeAy = YearMonth.from(takvimSecili); altSayfa(Sayfa.IMSAKIYE) })

        // ayın dini günleri
        val buAy = dini.filter { !it.tarih.isBefore(bas) && !it.tarih.isAfter(son) }
        k.addView(etiket("★  Dini günler"), lp(ust = 10, alt = 8))
        val listelenen = buAy.ifEmpty { dini.filter { !it.tarih.isBefore(bugun) }.take(3) }
        if (buAy.isEmpty()) k.addView(yazi("Bu ay dini gün yok. Yaklaşanlar:", 13f, YAZI2), lp(alt = 6))
        for (dg in listelenen) {
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener {
                    takvimSecili = dg.tarih
                    if (takvimHicri) takvimHicriBas = hicriAyBasi(dg.tarih) else takvimAy = YearMonth.from(dg.tarih)
                    goster(Sayfa.TAKVIM)
                }
            }
            val tk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            tk.addView(yazi(dg.tarih.dayOfMonth.toString(), 20f, VURGU, true).apply { gravity = Gravity.CENTER })
            tk.addView(yazi(Takvim.AYLAR_KISA[dg.tarih.monthValue - 1], 11f, YAZI2).apply { gravity = Gravity.CENTER })
            r.addView(tk, LinearLayout.LayoutParams(dp(48), -2).apply { marginEnd = dp(12) })
            val ad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            ad.addView(yazi(dg.ad, 16f, YAZI, true))
            val kalan = ChronoUnit.DAYS.between(bugun, dg.tarih)
            ad.addView(yazi((if (dg.gece) "Akşamı · " else "") + when { kalan == 0L -> "Bugün"; kalan > 0 -> "$kalan gün sonra"; else -> "${-kalan} gün önce" }, 12f, YAZI2), lp(ust = 2))
            r.addView(ad, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(yazi("›", 20f, YAZI2))
            k.addView(r, lp(alt = 8))
        }
        k.addView(menuSatiri("☪", "Tüm dini gün ve geceler", "Önümüzdeki bir yıl") { altSayfa(Sayfa.DINI) }, lp(ust = 6))
        k.addView(reklamAlani("takvim"))
        return kaydirma(k)
    }

    // ---------- Cuma hutbesi ----------
    private var hutbeListe: List<HutbeKaydi> = emptyList()
    private var hutbeSecili: HutbeKaydi? = null
    private var hutbeYukleniyor = false
    private var hutbeMedya: android.media.MediaPlayer? = null
    private var hutbeDinleTv: TextView? = null
    private val hutbeIndiriliyor = HashSet<LocalDate>()

    private fun hutbeSesDurdur() {
        hutbeMedya?.let { runCatching { it.stop() }; it.release() }; hutbeMedya = null
        hutbeDinleTv?.text = "▶  Hutbeyi dinle"
    }

    private fun hutbeListeYukle() {
        if (hutbeYukleniyor) return
        hutbeYukleniyor = true
        val uc = applicationContext
        Thread {
            val r = runCatching { Hutbeler.liste(uc) }
            runOnUiThread {
                hutbeYukleniyor = false
                r.onSuccess { hutbeListe = it }.onFailure { if (hutbeListe.isEmpty()) toast("Hutbe listesi alınamadı: internet bağlantısını kontrol edin") }
                if (sayfa == Sayfa.HUTBE) goster(Sayfa.HUTBE)
            }
        }.start()
    }

    private fun hutbeIndir(h: HutbeKaydi, sesDe: Boolean, sonra: (() -> Unit)? = null) {
        if (!hutbeIndiriliyor.add(h.tarih)) return
        val uc = applicationContext
        if (sayfa == Sayfa.HUTBE) goster(Sayfa.HUTBE)
        Thread {
            val r = runCatching { Hutbeler.pdfIndir(uc, h); if (sesDe && h.ses.isNotEmpty()) runCatching { Hutbeler.sesIndir(uc, h) } }
            runOnUiThread {
                hutbeIndiriliyor.remove(h.tarih)
                r.onFailure { toast("Hutbe indirilemedi (${it.message ?: "bağlantı hatası"})") }
                if (sayfa == Sayfa.HUTBE) goster(Sayfa.HUTBE)
                if (r.isSuccess) sonra?.invoke()
            }
        }.start()
    }

    private fun hutbeSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Cuma Hutbesi", "Diyanet İşleri Başkanlığı", geri = true))
        if (hutbeListe.isEmpty()) hutbeListe = Hutbeler.kayitli(this)
        if (!hutbeYukleniyor && (hutbeListe.isEmpty() || hutbeGuncellendi != LocalDate.now())) { hutbeGuncellendi = LocalDate.now(); k.post { hutbeListeYukle() } }
        if (hutbeListe.isEmpty()) {
            k.addView(yazi(if (hutbeYukleniyor) "Hutbeler yükleniyor…" else "Hutbe listesi için internet bağlantısı gerekli.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30))
            return kaydirma(k)
        }
        val ilk = hutbeListe.first()
        val bk = kart(18).apply { setOnClickListener { hutbeAc(ilk) } }
        bk.addView(etiket("Bu haftanın hutbesi"))
        bk.addView(yazi(ilk.baslik, 24f, YAZI, true).apply { typeface = yaziBaslik }, lp(ust = 8))
        bk.addView(yazi(Takvim.uzunTarih(ilk.tarih), 13.5f, YAZI2), lp(ust = 4))
        val bb = LinearLayout(this)
        bb.addView(anaButon("Oku") { hutbeAc(ilk) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        bb.addView(ikinciButon("▶  Dinle") { hutbeSecili = ilk; goster(Sayfa.HUTBE_OKU); hutbeDinle(ilk) }, LinearLayout.LayoutParams(0, -2, 1f))
        bk.addView(bb, lp(ust = 14))
        k.addView(bk)

        val indirilen = hutbeListe.filter { Hutbeler.indirildi(this, it) }
        k.addView(etiket("Önceki hutbeler"), lp(ust = 8, alt = 8))
        for (h in hutbeListe.drop(1).take(60)) {
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(14), dp(12), dp(12), dp(12))
                setOnClickListener { hutbeAc(h) }
            }
            val tk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            tk.addView(yazi(h.tarih.dayOfMonth.toString(), 19f, VURGU, true).apply { gravity = Gravity.CENTER })
            tk.addView(yazi("${Takvim.AYLAR_KISA[h.tarih.monthValue - 1]} ${h.tarih.year % 100}", 10.5f, YAZI2).apply { gravity = Gravity.CENTER })
            r.addView(tk, LinearLayout.LayoutParams(dp(50), -2).apply { marginEnd = dp(12) })
            r.addView(yazi(h.baslik, 15.5f, YAZI, true).apply { maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
            val durum = when {
                h.tarih in hutbeIndiriliyor -> "…"
                h in indirilen -> "✓"
                else -> "⬇"
            }
            r.addView(yazi(durum, 18f, if (durum == "✓") VURGU else YAZI2, true).apply {
                gravity = Gravity.CENTER; setPadding(dp(10), dp(6), dp(4), dp(6))
                if (durum == "⬇") setOnClickListener { hutbeIndir(h, true) { toast("İndirildi; internetsiz okunabilir") } }
            })
            k.addView(r, lp(alt = 8))
        }
        if (indirilen.isNotEmpty()) k.addView(yazi("İndirilenleri sil (${indirilen.size})", 13f, YAZI2).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8))
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("İndirilen hutbe dosyaları silinsin mi?")
                    .setPositiveButton("Sil") { _, _ -> Hutbeler.klasor(this@MainActivity).listFiles()?.filter { it.name != "liste.json" }?.forEach { it.delete() }; goster(Sayfa.HUTBE) }
                    .setNegativeButton("Vazgeç", null).show()
            }
        }, lp(ust = 4))
        k.addView(yazi(Hutbeler.KAYNAK, 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        return kaydirma(k)
    }
    private var hutbeGuncellendi: LocalDate? = null

    private fun hutbeAc(h: HutbeKaydi) {
        hutbeSecili = h
        goster(Sayfa.HUTBE_OKU)
    }

    private fun hutbeDinle(h: HutbeKaydi) {
        if (hutbeMedya != null) { hutbeSesDurdur(); return }
        val yerel = Hutbeler.sesDosya(this, h)
        val kaynak = if (yerel.exists() && yerel.length() > 10_000) yerel.absolutePath else h.ses
        if (kaynak.isEmpty()) { toast("Bu hutbenin sesli kaydı yok"); return }
        val mp = android.media.MediaPlayer(); hutbeMedya = mp
        hutbeDinleTv?.text = "…  Yükleniyor"
        try {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(kaynak)
            mp.setOnPreparedListener { it.start(); hutbeDinleTv?.text = "❚❚  Durdur" }
            mp.setOnCompletionListener { hutbeSesDurdur() }
            mp.setOnErrorListener { _, _, _ -> toast("Hutbe sesi çalınamadı (internet gerekli)"); hutbeSesDurdur(); true }
            mp.prepareAsync()
            if (kaynak.startsWith("http")) { val uc = applicationContext; Thread { runCatching { Hutbeler.sesIndir(uc, h) } }.start() }
        } catch (e: Exception) { hutbeSesDurdur(); toast("Hutbe sesi açılamadı") }
    }

    private fun hutbeOku(): View {
        val h = hutbeSecili ?: return hutbeSayfasi()
        val dis = FrameLayout(this)
        val k = kolon()
        k.addView(baslik(h.baslik, Takvim.uzunTarih(h.tarih), geri = true))
        val sayfalar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(sayfalar)
        val durum = yazi("Hutbe hazırlanıyor…", 14f, YAZI2).apply { gravity = Gravity.CENTER }
        sayfalar.addView(durum, lp(ust = 30))
        k.addView(yazi(Hutbeler.KAYNAK, 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10, alt = 70))
        dis.addView(kaydirma(k), FrameLayout.LayoutParams(-1, -1))
        hutbeDinleTv = yazi(if (hutbeMedya != null) "❚❚  Durdur" else "▶  Hutbeyi dinle", 16f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(26)); elevation = dpf(6)
            setPadding(dp(26), dp(14), dp(26), dp(14))
            setOnClickListener { hutbeDinle(h) }
            visibility = if (h.ses.isEmpty() && !Hutbeler.sesDosya(this@MainActivity, h).exists()) View.GONE else View.VISIBLE
        }
        dis.addView(hutbeDinleTv, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(14) })

        fun ciz(f: java.io.File) {
            sayfalar.removeAllViews()
            val gen = resources.displayMetrics.widthPixels - dp(32)
            runCatching {
                val pfd = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                android.graphics.pdf.PdfRenderer(pfd).use { r ->
                    for (i in 0 until r.pageCount) {
                        r.openPage(i).use { pg ->
                            val olcek = gen.toFloat() / pg.width
                            val bmp = android.graphics.Bitmap.createBitmap(gen, (pg.height * olcek).toInt(), android.graphics.Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            pg.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            sayfalar.addView(android.widget.ImageView(this).apply {
                                setImageBitmap(bmp); adjustViewBounds = true
                                background = yuvarlak(Color.WHITE, dpf(8)); clipToOutline = true
                            }, lp(alt = 10))
                        }
                    }
                }
            }.onFailure {
                runCatching { f.delete() }
                sayfalar.addView(yazi("Hutbe dosyası açılamadı. Geri dönüp tekrar deneyin.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30))
            }
        }
        val f = Hutbeler.pdfDosya(this, h)
        if (Hutbeler.indirildi(this, h)) k.post { ciz(f) }
        else {
            val uc = applicationContext
            Thread {
                val r = runCatching { Hutbeler.pdfIndir(uc, h) }
                runOnUiThread {
                    if (sayfa != Sayfa.HUTBE_OKU || hutbeSecili != h) return@runOnUiThread
                    r.onSuccess { ciz(it) }.onFailure { e ->
                        durum.text = "Hutbe indirilemedi (${e.message ?: "bağlantı hatası"}).\nİnternet bağlantınızı kontrol edin."
                        sayfalar.addView(ikinciButon("Tarayıcıda aç") { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.turkiye.gov.tr/diyanet-isleri-cuma-ve-bayram-hutbeleri"))) } }, lp(ust = 12))
                    }
                }
            }.start()
        }
        return dis
    }

    // ---------- Ortak hatim ----------
    private var ortakKod: String? = null
    private var ortakVeri: Halka? = null
    private var ortakYukleniyor = false
    /** Halkalarım listesi bu açılışta sunucuda yoklandı mı (silinen halkalar listeden çıkarılır) */
    private var halkalarYoklandi = false

    private fun ortakIs(mesaj: String? = null, yenile: Boolean = true, is_: () -> Unit) {
        val uc = applicationContext
        Thread {
            val h = runCatching { is_() }.exceptionOrNull()
            runOnUiThread {
                if (h != null) toast(if (h is java.io.IOException) "İnternet bağlantısı gerekli" else (h.message ?: "Hata"))
                else if (mesaj != null) toast(mesaj)
                if (yenile && sayfa == Sayfa.ORTAK) ortakYukle()
            }
        }.start()
    }

    private fun ortakYukle() {
        val kod = ortakKod ?: return
        if (ortakYukleniyor) return
        ortakYukleniyor = true
        Thread {
            val r = runCatching { OrtakHatim.getir(kod)?.let { h -> if (OrtakHatim.esitle(applicationContext, h)) OrtakHatim.getir(kod) else h } }
            runOnUiThread {
                ortakYukleniyor = false
                if (sayfa != Sayfa.ORTAK || ortakKod != kod) return@runOnUiThread
                r.onSuccess {
                    if (it == null) { toast("Bu halka silinmiş, listenizden kaldırıldı"); OrtakHatim.cik(this, kod); ortakKod = null; acikListe = null }
                    else { ortakVeri = it; OrtakHatim.ekle(this, kod, it.ad); OrtakHatim.yeniHatirlatma(this, it); HatimHatirlatici.planla(applicationContext) }
                    goster(Sayfa.ORTAK)
                }.onFailure { toast("İnternet bağlantısı gerekli") }
            }
        }.start()
    }

    private fun isimSor(sonra: () -> Unit) {
        if (OrtakHatim.isim(this).isNotBlank()) { sonra(); return }
        val g = girdiKutusu("Adınız (halkada görünür)", false)
        AlertDialog.Builder(this, diyalogTema()).setTitle("Adınız").setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(g) })
            .setPositiveButton("Tamam") { _, _ -> val v = g.text.toString().trim(); if (v.isNotEmpty()) { OrtakHatim.setIsim(this, v); sonra() } }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun ortakPaylas(h: Halka, cuz: Int = 0) {
        val bag = "https://serdar5884.github.io/ezan-vakti/hatim.html?kod=${h.kod}" + if (cuz > 0) "&cuz=$cuz" else ""
        val m = "\"${h.ad}\" hatim halkasına katıl! 30 cüzü paylaşıp birlikte hatim ediyoruz." +
            (if (cuz > 0) "\n\nSenin için $cuz. cüzü ayırdım." else if (h.tur == OrtakHatim.ATAMA) "\n\nBağlantıyı açıp adını seç, sana ayrılan cüzleri kabul et." else "") +
            "\n\nCüzünü almak için dokun (uygulama gerekmez):\n$bag\n\n(Halka kodu: ${h.kod})"
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, imzali(m)) }, "Halkayı paylaş"))
    }

    /** Bir cüzden kaç sayfa okunduğunu sorar */
    private fun cuzSayfaSor(kod: String, n: Int, simdiki: Int) {
        val top = OrtakHatim.cuzSayfa(n)
        val g = girdiKutusu("0 – $top", true).apply { if (simdiki > 0) setText("$simdiki") }
        AlertDialog.Builder(this, diyalogTema()).setTitle("$n. cüzden kaç sayfa okudunuz?")
            .setMessage("Bu cüz $top sayfa (Mushaf sayfa ${Mushaf.CUZ_SAYFA[n - 1]}–${Mushaf.CUZ_SAYFA[n - 1] + top - 1}).")
            .setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(g) })
            .setPositiveButton("Kaydet") { _, _ ->
                val v = g.text.toString().toIntOrNull()?.coerceIn(0, top) ?: return@setPositiveButton
                ortakIs(if (v >= top) "Allah kabul etsin" else "$v/$top sayfa kaydedildi") {
                    if (v >= top) OrtakHatim.yaz(applicationContext, kod, n, 1) else OrtakHatim.yaz(applicationContext, kod, n, 0, v)
                }
            }.setNegativeButton("Vazgeç", null).show()
    }

    /** Başka yerden (basılı Mushaf, başka uygulama) okunanları işaretleme */
    private fun baskaYerdenOkudum(h: Halka) {
        val ben = OrtakHatim.benler(this)
        AlertDialog.Builder(this, diyalogTema()).setTitle("Başka yerden okudum")
            .setItems(arrayOf("Cüz seçerek işaretle", "Sayfa aralığı gir (örn. 45–80)", "Üstlendiğim cüzlerin hepsini okudum")) { _, i ->
                when (i) {
                    0 -> {
                        val uygun = (1..30).filter { val c = h.cuzler[it]; c != null && c.cihaz in ben && c.durum == 0 }
                        if (uygun.isEmpty()) { toast("Okunmamış cüzün yok"); return@setItems }
                        val secili = BooleanArray(uygun.size)
                        AlertDialog.Builder(this, diyalogTema()).setTitle("Okuduğun cüzler")
                            .setMultiChoiceItems(uygun.map { n -> "$n. Cüz" }.toTypedArray(), secili) { _, j, b -> secili[j] = b }
                            .setPositiveButton("Okudum") { _, _ ->
                                val ns = uygun.filterIndexed { j, _ -> secili[j] }
                                if (ns.isNotEmpty()) ortakIs("${ns.size} cüz işaretlendi. Allah kabul etsin") { ns.forEach { OrtakHatim.yaz(applicationContext, h.kod, it, 1) } }
                            }.setNegativeButton("Vazgeç", null).show()
                    }
                    1 -> {
                        val a = girdiKutusu("İlk sayfa", true); val b = girdiKutusu("Son sayfa", true)
                        val kap = LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0) }
                        kap.addView(a, LinearLayout.LayoutParams(0, -2, 1f)); kap.addView(yazi("–", 22f, YAZI).apply { setPadding(dp(8), 0, dp(8), 0) }); kap.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
                        AlertDialog.Builder(this, diyalogTema()).setTitle("Okuduğun sayfalar").setMessage("Mushaf sayfa numaralarını girin (1–${Mushaf.SAYFA_SAYISI}).").setView(kap)
                            .setPositiveButton("Kaydet") { _, _ ->
                                val x = a.text.toString().toIntOrNull(); val y = b.text.toString().toIntOrNull() ?: x
                                if (x == null || y == null || x < 1 || y > Mushaf.SAYFA_SAYISI || x > y) { toast("Sayfa aralığı geçersiz"); return@setPositiveButton }
                                val uc = applicationContext
                                Thread {
                                    val r = runCatching { OrtakHatim.aralikOkudum(uc, h.kod, x, y, h) }
                                    runOnUiThread {
                                        r.onSuccess { at -> toast(if (at.isEmpty()) "Sayfa $x–$y işaretlendi. Allah kabul etsin" else "İşaretlendi. Senin üstlenmediğin cüzler atlandı: ${at.joinToString()}") }
                                            .onFailure { toast("İnternet bağlantısı gerekli") }
                                        if (sayfa == Sayfa.ORTAK) ortakYukle()
                                    }
                                }.start()
                            }.setNegativeButton("Vazgeç", null).show()
                    }
                    2 -> AlertDialog.Builder(this, diyalogTema())
                        .setMessage("Üstlendiğin tüm cüzler okundu olarak işaretlensin mi?")
                        .setPositiveButton("İşaretle") { _, _ ->
                            val ns = (1..30).filter { val c = h.cuzler[it]; c != null && c.cihaz in ben && c.durum == 0 }
                            ortakIs("${ns.size} cüz işaretlendi. Allah kabul etsin") { ns.forEach { OrtakHatim.yaz(applicationContext, h.kod, it, 1) } }
                        }.setNegativeButton("Vazgeç", null).show()
                }
            }.show()
    }

    private var ortakDonus: Sayfa? = null

    private fun turAdi(t: String) = when (t) { OrtakHatim.DAVET -> "Bağlantıyla katılım"; OrtakHatim.ATAMA -> "Yönetici belirler"; else -> "Herkese açık" }

    // ---------- Grup resmi ----------
    /** Fotoğraf seçilince çağrılır (seçim ekranına giderken kurulur) */
    private var grupResmiSecildi: ((android.graphics.Bitmap) -> Unit)? = null

    /** Telefonun fotoğraf seçicisini açar; izin istemez, uygulama yalnız seçilen fotoğrafı görür */
    private fun grupResmiSec(sonuc: (android.graphics.Bitmap) -> Unit) {
        grupResmiSecildi = sonuc
        val eski = Intent(Intent.ACTION_GET_CONTENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "image/*" }
        val yeni = if (Build.VERSION.SDK_INT >= 33) Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).apply { type = "image/*" } else eski
        if (runCatching { startActivityForResult(yeni, 440) }.isFailure)
            runCatching { startActivityForResult(eski, 440) }.onFailure { toast("Fotoğraf seçici açılamadı") }
    }

    /** Seçilen fotoğrafı daireye yerleştirme penceresi */
    private fun grupResmiKirp(uri: Uri) {
        val sonuc = grupResmiSecildi ?: return
        Thread {
            val r = runCatching { GrupResmi.ac(applicationContext, uri) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val b = r.getOrNull()
                if (b == null) { toast("Bu resim açılamadı, başka bir resim deneyin"); return@runOnUiThread }
                val kirp = ResimKirp(this, b)
                val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(12), dp(20), 0) }
                kap.addView(kirp, LinearLayout.LayoutParams(-1, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
                kap.addView(yazi("Kaydırıp iki parmakla yakınlaştırarak yerleştirin.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
                AlertDialog.Builder(this, diyalogTema()).setTitle("Grup resmi").setView(kap)
                    .setPositiveButton("Kullan") { _, _ -> sonuc(kirp.sonuc()) }
                    .setNegativeButton("Vazgeç", null).show()
            }
        }.start()
    }

    /** Daire biçiminde grup resmi; resim inene kadar yer tutmaz */
    private fun grupResmi(kod: String, t: Long) = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE
        contentDescription = "Grup resmi"
        GrupResmi.daire(this); GrupResmi.goster(this, kod, t)
    }

    /** Grup resmini büyük gösterir */
    private fun grupResmiBuyut(h: Halka) {
        val iv = grupResmi(h.kod, h.resim)
        AlertDialog.Builder(this, diyalogTema()).setTitle(h.ad)
            .setView(FrameLayout(this).apply { setPadding(dp(20), dp(12), dp(20), dp(4)); addView(iv, FrameLayout.LayoutParams(dp(260), dp(260), Gravity.CENTER)) })
            .setPositiveButton("Kapat", null).show()
    }

    /** Kurma / ayar penceresinin başındaki resim satırı. degisti: yeni resim ya da null (kaldırıldı) */
    private fun resimSatiri(h: Halka?, degisti: (android.graphics.Bitmap?) -> Unit): View {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val cerceve = FrameLayout(this).apply { background = yuvarlak((VURGU and 0x00FFFFFF) or 0x1F000000, dpf(36), dp(1), VURGU); contentDescription = "Grup resmi seç" }
        val bosIkon = yazi("📷", 24f).apply { gravity = Gravity.CENTER }
        cerceve.addView(bosIkon, FrameLayout.LayoutParams(-1, -1))
        val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE; GrupResmi.daire(this) }
        cerceve.addView(iv, FrameLayout.LayoutParams(-1, -1))
        r.addView(cerceve, LinearLayout.LayoutParams(dp(72), dp(72)))
        val sag = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        val sec = yazi("", 15.5f, VURGU, true).apply { setPadding(0, dp(6), 0, dp(6)) }
        val kaldir = yazi("Resmi kaldır", 13.5f, 0xFFC0392B.toInt()).apply { setPadding(0, dp(6), 0, dp(6)) }
        val not = yazi("İsteğe bağlı. Grubu açan herkes görür.", 12f, YAZI2)
        sag.addView(sec); sag.addView(not); sag.addView(kaldir)
        r.addView(sag, LinearLayout.LayoutParams(0, -2, 1f))
        fun durum(resimli: Boolean) {
            sec.text = if (resimli) "Resmi değiştir" else "Grup resmi ekle"
            kaldir.visibility = if (resimli) View.VISIBLE else View.GONE
            if (!resimli) { iv.tag = null; iv.visibility = View.GONE; iv.setImageDrawable(null) }
        }
        durum((h?.resim ?: 0) > 0)
        if (h != null && h.resim > 0) GrupResmi.goster(iv, h.kod, h.resim)
        val ac = View.OnClickListener { grupResmiSec { b -> durum(true); iv.tag = null; iv.setImageBitmap(b); iv.visibility = View.VISIBLE; degisti(b) } }
        cerceve.setOnClickListener(ac); sec.setOnClickListener(ac)
        kaldir.setOnClickListener { durum(false); degisti(null) }
        return r
    }

    /** Halka oluşturma / ayar penceresi */
    private fun halkaAyarPenceresi(h: Halka?) {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val adK = girdiKutusu("Örn. Annem için hatim", false).apply { h?.let { setText(it.ad) } }
        // Grup resmi (isteğe bağlı): yeni seçilen resim ya da kaldırma, "Oluştur" / "Kaydet" deyince uygulanır
        var yeniResim: android.graphics.Bitmap? = null
        var resimKalksin = false
        kap.addView(resimSatiri(h) { b -> yeniResim = b; resimKalksin = b == null && (h?.resim ?: 0) > 0 }, lp(alt = 12))
        kap.addView(adK)
        var tur = h?.tur ?: OrtakHatim.ACIK
        var kisi = h?.kisiBasi ?: 1
        var serbest = h?.serbest ?: true
        val aciklama = yazi("", 12.5f, YAZI2)
        val kisiKutu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sureK = girdiKutusu("Süresiz", true).apply { h?.sure?.takeIf { it > 0 }?.let { setText("$it") } }
        val serbestK = CheckBox(this).apply { text = "Atanmamış cüzleri herkes alabilsin"; setTextColor(YAZI); isChecked = serbest; setOnCheckedChangeListener { _, b -> serbest = b } }
        fun guncelle() {
            aciklama.text = when (tur) {
                OrtakHatim.DAVET -> "Sadece bağlantıyı alanlar katılır. Herkes boş cüzlerden istediklerini kendisi seçer, bir kişi en çok ${OrtakHatim.EN_FAZLA} cüz alır. Yeni hatimde herkes aldığı cüzlerin sonrakilerini otomatik alır."
                OrtakHatim.ATAMA -> "İsimleri ve cüzleri siz belirlersiniz. Bağlantıyı açan kişi adını seçip kabul eder. Yeni hatimde herkesin cüzü grup kadar kayar."
                else -> "Ana sayfadaki \"Hatme Katıl & Başlat\" listesinde görünür; herkes boş cüzlerden seçip okuyabilir."
            }
            serbestK.visibility = if (tur == OrtakHatim.ATAMA) View.VISIBLE else View.GONE
            kisiKutu.visibility = if (tur == OrtakHatim.ATAMA) View.VISIBLE else View.GONE
        }
        kap.addView(etiket("Hatim türü"), lp(ust = 14, alt = 6))
        val turlar = listOf(OrtakHatim.ACIK, OrtakHatim.DAVET, OrtakHatim.ATAMA)
        kap.addView(secimSeridi(listOf("Açık", "Davetli", "Atamalı"), turlar.indexOf(tur)) { tur = turlar[it]; guncelle() })
        kap.addView(aciklama, lp(ust = 6))
        kap.addView(serbestK, lp(ust = 4))
        kisiKutu.addView(etiket("Kişi başı cüz"), lp(ust = 12, alt = 6))
        kisiKutu.addView(secimSeridi(listOf("1", "2", "3", "4", "5"), kisi - 1) { kisi = it + 1 })
        kisiKutu.addView(yazi("Yeni hatimde herkesin cüzü bu kadar kayar.", 11.5f, YAZI2), lp(ust = 4))
        kap.addView(kisiKutu)
        kap.addView(etiket("Bitirme süresi (gün)"), lp(ust = 12, alt = 6))
        val sureSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sureSatir.addView(sureK, LinearLayout.LayoutParams(dp(120), -2))
        sureSatir.addView(yazi("gün", 15f, YAZI).apply { setPadding(dp(10), 0, 0, 0) })
        kap.addView(sureSatir)
        kap.addView(yazi("Boş bırakırsanız süre olmaz. Süre her yeni hatimde baştan başlar; son ${HatimHatirlatici.UYARI_GUN} günde okunmamış cüzü olanlara uygulamada hatırlatma gider.", 11.5f, YAZI2), lp(ust = 4))
        guncelle()
        AlertDialog.Builder(this, diyalogTema()).setTitle(if (h == null) "Yeni hatim halkası" else "Halka ayarları")
            .setView(ScrollView(this).apply { addView(kap) })
            .setPositiveButton(if (h == null) "Oluştur" else "Kaydet") { _, _ ->
                val ad = adK.text.toString().trim().ifEmpty { h?.ad ?: "Hatim halkası" }
                val sure = sureK.text.toString().toIntOrNull()?.coerceIn(0, OrtakHatim.SURE_EN_FAZLA) ?: 0
                val uc = applicationContext
                Thread {
                    val r = runCatching { if (h == null) OrtakHatim.olustur(ad, tur, kisi, serbest, sure) else { OrtakHatim.ayarla(h, tur, kisi, serbest, ad, sure); h.kod } }
                    // Resim kaydedilemezse grup yine de kurulmuş / ayarlar kaydedilmiş olur
                    val resimHata = r.getOrNull()?.let { k -> runCatching {
                        val yr = yeniResim
                        if (yr != null) OrtakHatim.resimKoy(uc, k, GrupResmi.sikistir(yr)) else if (resimKalksin) OrtakHatim.resimKaldir(k)
                    }.isFailure } ?: false
                    runOnUiThread {
                        r.onSuccess { k -> OrtakHatim.ekle(uc, k, ad); HatimHatirlatici.planla(uc); ortakKod = k; ortakVeri = null; acikListe = null; halkalarimDetay = null; goster(Sayfa.ORTAK)
                            if (resimHata) toast(if (resimKalksin) "Grup resmi şu an kaldırılamadı, diğer ayarlar kaydedildi" else "Grup resmi şu an kaydedilemedi. Ayarlardan yeniden ekleyebilirsiniz")
                            else if (OrtakHatim.sureKaydedilemedi) toast("Bitirme süresi şu an kaydedilemedi, halkanın diğer ayarları kaydedildi")
                            else if (h == null && tur == OrtakHatim.ATAMA) toast("Şimdi \"Kişi ekle\" ile okuyacakları ve cüzlerini belirleyin") }
                            .onFailure { toast(if (it is java.io.IOException) "İnternet bağlantısı gerekli" else (it.message ?: "Hata")) }
                    }
                }.start()
            }.setNegativeButton("Vazgeç", null).show()
    }

    /** Yönetici: kişi ekle / cüzlerini değiştir */
    private fun uyePenceresi(h: Halka, u: HalkaUye?) {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val adK = girdiKutusu("Adı (örn. Ahmet)", false).apply { u?.let { setText(it.isim) } }
        kap.addView(adK)
        kap.addView(yazi("Okuyacağı cüzler:", 13f, YAZI2), lp(ust = 10, alt = 4))
        val secili = BooleanArray(30) { u?.cuzler?.contains(it + 1) == true }
        val izgara = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (sat in 0 until 6) {
            val r = LinearLayout(this)
            for (st in 0 until 5) {
                val n = sat * 5 + st + 1
                val dolu = h.cuzler[n]?.let { it.uye != u?.id || u == null } ?: false
                val tv = yazi("$n", 14f, YAZI, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
                fun boya() { tv.background = yuvarlak(if (secili[n - 1]) VURGU else if (dolu) CIZGI else Color.TRANSPARENT, dpf(10), dp(1), CIZGI); tv.setTextColor(if (secili[n - 1]) VURGU_YAZI else if (dolu) YAZI2 else YAZI) }
                boya()
                tv.setOnClickListener {
                    if (dolu && !secili[n - 1]) { toast("$n. cüz: ${h.cuzler[n]?.isim}"); return@setOnClickListener }
                    secili[n - 1] = !secili[n - 1]; boya()
                }
                r.addView(tv, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
            }
            izgara.addView(r)
        }
        kap.addView(izgara)
        kap.addView(yazi("Gri cüzler başkasında.", 11.5f, YAZI2), lp(ust = 4))
        AlertDialog.Builder(this, diyalogTema()).setTitle(if (u == null) "Kişi ekle" else u.isim)
            .setView(ScrollView(this).apply { addView(kap) })
            .setPositiveButton("Kaydet") { _, _ ->
                val ad = adK.text.toString().trim()
                val cz = (1..30).filter { secili[it - 1] }
                if (ad.isEmpty() || cz.isEmpty()) { toast("Ad ve en az bir cüz seçin"); return@setPositiveButton }
                ortakIs("Kaydedildi") { OrtakHatim.uyeKaydet(h, u?.id, ad, cz) }
            }.setNegativeButton("Vazgeç", null).show()
    }

    private fun uyeSecPenceresi(h: Halka, serbestAl: (() -> Unit)?) {
        val bos = h.uyeler.filter { it.uid.isEmpty() }
        val adlar = bos.map { "${it.isim}  ·  ${it.cuzler.joinToString(", ")}. cüz" } + (if (serbestAl != null) listOf("Listede adım yok, boş cüz seçeceğim") else emptyList())
        if (adlar.isEmpty()) { toast("Kabul bekleyen isim yok"); return }
        AlertDialog.Builder(this, diyalogTema()).setTitle("Adınızı seçin").setItems(adlar.toTypedArray()) { _, i ->
            if (i >= bos.size) { serbestAl?.invoke(); return@setItems }
            val u = bos[i]
            AlertDialog.Builder(this, diyalogTema()).setMessage("${u.isim} olarak ${u.cuzler.joinToString(", ")}. cüzleri kabul ediyor musunuz?")
                .setPositiveButton("Cüzlerimi Kabul Et") { _, _ -> ortakIs("Cüzleriniz size ayrıldı. Allah kabul etsin") { OrtakHatim.uyeSahiplen(applicationContext, h, u) } }
                .setNegativeButton("Vazgeç", null).show()
        }.show()
    }

    private fun kaymaNotu(h: Halka) = when (h.tur) {
        OrtakHatim.DAVET -> " Herkes aldığı cüzlerin sonrakilerini alacak."
        OrtakHatim.ATAMA -> " Herkesin cüzü ${h.kisiBasi} cüz kayacak."
        else -> ""
    }

    /** Davetli halka: kişi boş cüzlerden istediklerini seçer (toplam en çok 5) */
    private fun davetKatil(h: Halka, onSecili: List<Int> = emptyList()) {
        val ben = OrtakHatim.benler(this)
        val benim = (1..30).filter { h.cuzler[it]?.cihaz in ben }
        val hak = OrtakHatim.EN_FAZLA - benim.size
        if (hak <= 0) { toast("Bir kişi en fazla ${OrtakHatim.EN_FAZLA} cüz alabilir"); return }
        if ((1..30).none { h.cuzler[it] == null }) { toast("Boş cüz kalmadı"); return }
        isimSor {
            val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
            val bilgi = yazi("", 13f, YAZI2)
            kap.addView(bilgi, lp(alt = 6))
            val secili = BooleanArray(30) { (it + 1) in onSecili && h.cuzler[it + 1] == null }
            while (secili.count { it } > hak) secili[secili.lastIndexOf(true)] = false
            fun yaz() { bilgi.text = "Okumak istediğin boş cüzlere dokun. " + (if (benim.isNotEmpty()) "Sende ${benim.size} cüz var, " else "") + "${secili.count { it }}/$hak seçildi." }
            for (sat in 0 until 6) {
                val r = LinearLayout(this)
                for (st in 0 until 5) {
                    val n = sat * 5 + st + 1
                    val cz = h.cuzler[n]
                    val sende = n in benim
                    val tv = yazi("$n", 14f, YAZI, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
                    fun boya() {
                        tv.background = yuvarlak(if (secili[n - 1] || sende) VURGU else if (cz != null) CIZGI else Color.TRANSPARENT, dpf(10), dp(1), CIZGI)
                        tv.setTextColor(if (secili[n - 1] || sende) VURGU_YAZI else if (cz != null) YAZI2 else YAZI)
                    }
                    boya()
                    tv.setOnClickListener {
                        when {
                            sende -> toast("$n. cüz zaten sende")
                            cz != null -> toast("$n. cüz: ${cz.isim}")
                            !secili[n - 1] && secili.count { it } >= hak -> toast("En fazla ${OrtakHatim.EN_FAZLA} cüz alabilirsin")
                            else -> { secili[n - 1] = !secili[n - 1]; boya(); yaz() }
                        }
                    }
                    r.addView(tv, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                }
                kap.addView(r)
            }
            yaz()
            kap.addView(yazi("Gri cüzler başkasında.", 11.5f, YAZI2), lp(ust = 4))
            OrtakHatim.kalanGun(h)?.takeIf { it >= 0 }?.let {
                kap.addView(yazi("Bu hatmin son günü " + OrtakHatim.bitisGunu(h).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale("tr"))) + ".", 12.5f, YAZI), lp(ust = 6))
            }
            AlertDialog.Builder(this, diyalogTema()).setTitle(if (benim.isEmpty()) "Cüzlerini seç" else "Cüz ekle")
                .setView(ScrollView(this).apply { addView(kap) })
                .setPositiveButton("Cüzleri al") { _, _ ->
                    val sec = (1..30).filter { secili[it - 1] }
                    if (sec.isEmpty()) { toast("En az bir cüz seç"); return@setPositiveButton }
                    val uc = applicationContext
                    ortakIs(null) {
                        val (alinan, alinamayan) = OrtakHatim.davetCuzSec(uc, h.kod, sec)
                        HatimHatirlatici.planla(uc)
                        runOnUiThread {
                            toast(when {
                                alinan.isEmpty() -> "Seçtiğin cüzleri az önce başkası aldı"
                                alinamayan.isNotEmpty() -> "${alinan.joinToString(", ")}. cüz senin. ${alinamayan.joinToString(", ")}. cüzü başkası aldı"
                                else -> "${alinan.joinToString(", ")}. cüz senin. Allah kabul etsin"
                            })
                        }
                    }
                }.setNegativeButton("Vazgeç", null).show()
        }
    }

    // ---------- Herkese açık hatimler ----------
    private var acikListe: List<AcikHalka>? = null
    private var acikYukleniyor = false

    private fun acikYukle(sessiz: Boolean = false) {
        if (acikYukleniyor) return
        acikYukleniyor = true
        val uc = applicationContext
        Thread {
            val r = runCatching { OrtakHatim.acikListe(uc) }
            runOnUiThread {
                acikYukleniyor = false
                r.onSuccess { acikListe = it }.onFailure { if (!sessiz) toast("Liste alınamadı: internet bağlantısını kontrol edin") }
                if (sayfa == Sayfa.HATIM_LISTE || (sayfa == Sayfa.VAKIT && r.isSuccess)) goster(sayfa)
            }
        }.start()
    }

    private fun kodlaKatil() {
        isimSor {
            val g = girdiKutusu("Halka kodu", false).apply { filters = arrayOf(android.text.InputFilter.AllCaps(), android.text.InputFilter.LengthFilter(8)) }
            AlertDialog.Builder(this, diyalogTema()).setTitle("Halka kodu").setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(g) })
                .setPositiveButton("Katıl") { _, _ ->
                    val kd = OrtakHatim.normalKod(g.text.toString())
                    if (kd.length != 6) toast("Kod 6 karakter olmalı") else { ortakKod = kd; ortakVeri = null; ortakDonus = sayfa; if (sayfa == Sayfa.ORTAK) goster(Sayfa.ORTAK) else altSayfa(Sayfa.ORTAK) }
                }.setNegativeButton("Vazgeç", null).show()
        }
    }

    // ---------- Ortak hatim istatistikleri ----------
    private var hatimIstat: HatimIstatistik? = null
    private var hatimIstatYukleniyor = false

    private fun hatimIstatYukle() {
        if (hatimIstatYukleniyor) return
        hatimIstatYukleniyor = true
        val uc = applicationContext
        Thread {
            val r = runCatching { OrtakHatim.istatistik(uc) }
            runOnUiThread {
                hatimIstatYukleniyor = false
                r.onSuccess { hatimIstat = it }.onFailure { toast("İnternet bağlantısı gerekli") }
                if (sayfa == Sayfa.HATIM_ISTAT) goster(Sayfa.HATIM_ISTAT)
            }
        }.start()
    }

    /** Durum renkleri: boşta (soluk), alınan (altın), okunuyor (mavi), okunan (yeşil) */
    private fun istatRenk(tur: Int): Int = when (tur) {
        0 -> (YAZI2 and 0x00FFFFFF) or 0x66000000
        1 -> Color.parseColor(if (tema.koyu) "#F2C14E" else "#C9971C")
        2 -> Color.parseColor(if (tema.koyu) "#7FB2E0" else "#3B78B5")
        else -> Color.parseColor(if (tema.koyu) "#86CFA0" else "#2E8B57")
    }

    private fun bolumBaslik(metin: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(View(context).apply { background = yuvarlak(VURGU, dpf(4)) }, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(10) })
        addView(yazi(metin, 20f, VURGU, true))
        layoutParams = lp(ust = 14, alt = 10)
    }

    /** Parçalı çubuk + altında renkli noktalı açıklamalar (iki sütun) */
    private fun parcaliKart(baslikMetin: String, parcalar: List<Triple<String, Int, Int>>): View {
        val c = kart(16)
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ust.addView(yazi(baslikMetin, 17f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        ust.addView(yazi("Toplam ${parcalar.sumOf { it.second }}", 13.5f, YAZI2))
        c.addView(ust)
        val bar = LinearLayout(this).apply {
            background = yuvarlak(istatRenk(0), dpf(5)); clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        }
        val toplam = parcalar.sumOf { it.second }
        if (toplam > 0) for ((_, v, r) in parcalar) if (v > 0) bar.addView(View(this).apply { setBackgroundColor(r) }, LinearLayout.LayoutParams(0, -1, v.toFloat()))
        c.addView(bar, lp(-1, dp(10), ust = 12))
        var satir: LinearLayout? = null
        parcalar.forEachIndexed { i, (ad, v, r) ->
            if (i % 2 == 0) { satir = LinearLayout(this); c.addView(satir, lp(ust = if (i == 0) 14 else 10)) }
            val h = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            h.addView(View(this).apply { background = yuvarlak(r, dpf(5)) }, LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(8) })
            h.addView(yazi(ad, 13.5f, YAZI2).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(yazi("$v", 15f, YAZI, true).apply { setPadding(dp(6), 0, dp(if (i % 2 == 0) 14 else 0), 0) })
            satir!!.addView(h, LinearLayout.LayoutParams(0, -2, 1f))
        }
        if (parcalar.size % 2 == 1) satir?.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
        return c
    }

    /** Sıralama kartı: 1-3 dolu rozet, diğerleri çerçeveli */
    private fun siralamaKart(ikon: String, baslikMetin: String, ogeler: List<Triple<String, Int, Boolean>>, birim: String, bos: String): View {
        val c = kart(16)
        c.addView(yazi("$ikon  $baslikMetin", 16.5f, YAZI, true))
        if (ogeler.isEmpty()) { c.addView(yazi(bos, 13.5f, YAZI2), lp(ust = 10)); return c }
        ogeler.forEachIndexed { i, (ad, v, ben) ->
            if (i > 0) c.addView(View(this).apply { setBackgroundColor(CIZGI) }, lp(-1, dp(1), ust = 10))
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val rozetRenk = when (i) { 0 -> VURGU; 1 -> (VURGU and 0x00FFFFFF) or 0xB3000000.toInt(); 2 -> (VURGU and 0x00FFFFFF) or 0x73000000; else -> Color.TRANSPARENT }
            r.addView(yazi("${i + 1}", 14f, if (i < 3) VURGU_YAZI else YAZI2, true).apply {
                gravity = Gravity.CENTER
                background = if (i < 3) yuvarlak(rozetRenk, dpf(16)) else yuvarlak(Color.TRANSPARENT, dpf(16), dp(1), CIZGI)
            }, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(14) })
            r.addView(yazi(ad + if (ben) "  (sen)" else "", 15.5f, if (ben) VURGU else YAZI, ben).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(yazi("$v", 19f, VURGU, true).apply { setPadding(dp(8), 0, dp(4), 0) })
            r.addView(yazi(birim, 13f, YAZI2))
            c.addView(r, lp(ust = if (i == 0) 12 else 10))
        }
        return c
    }

    private fun hatimIstatistikSayfasi(): View {
        val k = kolon()
        k.addView(baslik("İstatistikler", "Ortak hatim", geri = true))
        if (OrtakHatim.halkalar(this).isEmpty()) {
            val c = kart(16)
            c.addView(yazi("Henüz bir halkaya katılmadınız", 16f, YAZI, true))
            c.addView(yazi("Bir hatimden cüz aldığınızda ya da kendi halkanızı kurduğunuzda istatistikleriniz burada görünür.", 13.5f, YAZI2), lp(ust = 6))
            k.addView(c)
            return kaydirma(k)
        }
        val s = hatimIstat
        if (s == null) {
            k.addView(yazi("Yükleniyor…", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30))
            k.post { hatimIstatYukle() }
            return kaydirma(k)
        }

        // Benim
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(KART, dpf(22), dp(1), (VURGU and 0x00FFFFFF) or 0x99000000.toInt())
            setPadding(dp(18), dp(16), dp(18), dp(18))
            if (!tema.koyu) elevation = dpf(2)
        }
        b.addView(etiket("Benim"))
        val bu = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
        bu.addView(yazi("${s.toplamOkudugum}", 46f, VURGU, true))
        bu.addView(yazi("bugüne kadar okuduğum cüz", 15f, YAZI2).apply { setPadding(dp(12), 0, 0, dp(8)) })
        b.addView(bu, lp(ust = 6))
        b.addView(yazi("Şu anki hatimlerimde", 14f, YAZI, true), lp(ust = 10))
        val kutular = LinearLayout(this)
        listOf(Triple("Aldım", s.aldim, 1), Triple("Okuyorum", s.okuyorum, 2), Triple("Okudum", s.okudum, 3)).forEachIndexed { i, (ad, v, t) ->
            val r = istatRenk(t)
            val kt = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = yuvarlak((r and 0x00FFFFFF) or 0x22000000, dpf(16), dp(1), (r and 0x00FFFFFF) or 0x88000000.toInt())
                setPadding(dp(4), dp(12), dp(4), dp(12))
            }
            kt.addView(yazi("$v", 24f, r, true).apply { gravity = Gravity.CENTER })
            kt.addView(yazi(ad, 13.5f, YAZI).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            kutular.addView(kt, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(8) })
        }
        b.addView(kutular, lp(ust = 10))
        k.addView(b, lp(alt = 4))

        // Gruplarım
        k.addView(bolumBaslik("Gruplarım"))
        val g = kart(16)
        val gs = LinearLayout(this)
        listOf("${s.tamamlananHatim}" to "tamamlanan\nhatim", "${s.okunanCuz}" to "okunan\ncüz", "${s.kurdugum}" to "kurduğum\ngrup").forEachIndexed { i, (v, ad) ->
            if (i > 0) gs.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(dp(1), dp(44)).apply { gravity = Gravity.CENTER_VERTICAL })
            val sk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            sk.addView(yazi(v, 30f, VURGU, true).apply { gravity = Gravity.CENTER })
            sk.addView(yazi(ad, 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            gs.addView(sk, LinearLayout.LayoutParams(0, -2, 1f))
        }
        g.addView(gs)
        k.addView(g)
        k.addView(parcaliKart("Gruplar", listOf(
            Triple("Cüz alınabilen", s.grupAcik, istatRenk(1)),
            Triple("Cüzleri dağılmış", s.grupDolu, istatRenk(2)),
            Triple("Hatmi bitmiş", s.grupBitti, istatRenk(3)))))
        k.addView(parcaliKart("Cüzler (şu an)", listOf(
            Triple("Boşta", s.bos, istatRenk(0)), Triple("Alınan", s.alinan, istatRenk(1)),
            Triple("Okunuyor", s.okunuyor, istatRenk(2)), Triple("Okunan", s.okunan, istatRenk(3)))))

        // Sıralamalar
        k.addView(bolumBaslik("Sıralamalar"))
        k.addView(siralamaKart("👥", "En çok hatim çıkaran gruplar", s.enCokHatim.map { Triple(it.first, it.second, false) }, "hatim",
            "Gruplarınızda henüz tamamlanan hatim yok."))
        k.addView(siralamaKart("📖", "En çok cüz okuyanlar", s.enCokOkuyan, "cüz", "Şu anki hatimlerde henüz okunan cüz yok."))
        k.addView(yazi("Gruplarım ve sıralamalar, Gruplarım listenizdeki ${s.grupSayisi} grubu kapsar. Cüz okuyanlar şu anki hatimlere göre sayılır.", 12f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        k.addView(yazi("⟳  Yenile", 14f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(10), dp(12), dp(10), dp(4))
            setOnClickListener { hatimIstat = null; goster(Sayfa.HATIM_ISTAT) }
        })
        return kaydirma(k)
    }

    /** Ortak hatim ana ekranı sekmesi: 0 Gruba katıl, 1 Gruplarım (null: gruplarım varsa Gruplarım) */
    private var hatimSekme: Int? = null
    private var hatimSirala = 0
    private var hatimArama = ""
    /** Gruplarım sekmesindeki kartların ayrıntısı (ilerleme), sayfa açılınca yüklenir */
    private var halkalarimDetay: Map<String, Halka>? = null
    private var halkalarimYukleniyor = false
    private var halkalarimZaman = 0L

    private fun halkalarimYukle() {
        if (halkalarimYukleniyor) return
        halkalarimYukleniyor = true
        val uc = applicationContext
        Thread {
            val r = runCatching { OrtakHatim.halkalarimiGetir(uc) }
            runOnUiThread {
                halkalarimYukleniyor = false
                halkalarimDetay = r.getOrNull()?.associateBy { it.kod } ?: halkalarimDetay ?: emptyMap(); halkalarimZaman = System.currentTimeMillis()
                if (sayfa == Sayfa.HATIM_LISTE && hatimSekme == 1) goster(Sayfa.HATIM_LISTE)
            }
        }.start()
    }

    /** Durum rozeti (çerçeveli, küçük) */
    private fun rozet(metin: String, renk: Int) = yazi(metin, 12.5f, renk, true).apply {
        background = yuvarlak((renk and 0x00FFFFFF) or 0x1F000000, dpf(14), dp(1), (renk and 0x00FFFFFF) or 0x99000000.toInt())
        setPadding(dp(11), dp(5), dp(11), dp(5))
    }

    /** Grup kartı: ad + rozet, alt satır, ilerleme çubuğu, "X cüz kaldı · Y/30 okundu" */
    private fun grupKarti(ad: String, rozetYazi: String, rozetRenk: Int, alt: String, biten: Int?, tikla: () -> Unit, sag: View? = null, resim: View? = null): LinearLayout {
        val c = kart(16).apply { setOnClickListener { tikla() } }
        val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        if (resim != null) ust.addView(resim, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })
        ust.addView(yazi(ad, 17.5f, YAZI, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        if (rozetYazi.isNotEmpty()) ust.addView(rozet(rozetYazi, rozetRenk), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
        if (sag != null) ust.addView(sag)
        c.addView(ust)
        c.addView(yazi(alt, 13f, YAZI2), lp(ust = 6))
        if (biten != null) {
            val bar = FrameLayout(this).apply { background = yuvarlak(CIZGI, dpf(3)) }
            val dolu = View(this).apply { background = yuvarlak(istatRenk(1), dpf(3)) }
            bar.addView(dolu, FrameLayout.LayoutParams(0, -1))
            c.addView(bar, lp(-1, dp(6), ust = 12))
            bar.post { dolu.layoutParams.width = bar.width * biten / 30; dolu.requestLayout() }
            c.addView(yazi((if (biten >= 30) "Hatim tamamlandı" else "${30 - biten} cüz kaldı") + "  ·  $biten/30 okundu", 13.5f, YAZI), lp(ust = 8))
        }
        return c
    }

    private fun hatimListesi(): View {
        val kap = FrameLayout(this)
        val k = kolon().apply { setPadding(dp(16), dp(14), dp(16), dp(96)) }
        k.addView(baslik("Ortak Hatim", "", geri = true))
        val benim = OrtakHatim.halkalar(this)
        if (benim.isNotEmpty() && !halkalarYoklandi) {
            halkalarYoklandi = true
            val uc = applicationContext
            Thread {
                val degisti = runCatching { OrtakHatim.listeyiYokla(uc) }.getOrDefault(false)
                if (degisti) runOnUiThread { halkalarimDetay = null; if (sayfa == Sayfa.HATIM_LISTE || (sayfa == Sayfa.ORTAK && ortakKod == null)) goster(sayfa) }
            }.start()
        }
        val sekme = hatimSekme ?: (if (benim.isNotEmpty()) 1 else 0).also { hatimSekme = it }

        // Sekmeler
        val sek = LinearLayout(this).apply {
            background = yuvarlak(KART, dpf(18), dp(1), (VURGU and 0x00FFFFFF) or 0x99000000.toInt()); setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        listOf("Gruba katıl", "Gruplarım" + if (benim.isNotEmpty()) " (${benim.size})" else "").forEachIndexed { i, ad ->
            val secili = i == sekme
            sek.addView(yazi(ad, 15.5f, if (secili) VURGU_YAZI else YAZI2, true).apply {
                gravity = Gravity.CENTER; setPadding(dp(6), dp(11), dp(6), dp(11))
                background = if (secili) yuvarlak(VURGU, dpf(14)) else null
                setOnClickListener { if (!secili) { hatimSekme = i; goster(Sayfa.HATIM_LISTE) } }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        k.addView(sek, lp(alt = 14))

        if (sekme == 1) {
            // Gruplarım
            val ar = LinearLayout(this)
            ar.addView(ikinciButon("📊  İstatistikler") { hatimIstat = null; goster(Sayfa.HATIM_ISTAT) }, LinearLayout.LayoutParams(0, -2, 1f))
            ar.addView(ikinciButon("🔑  Kodum var") { kodlaKatil() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
            k.addView(ar, lp(alt = 14))
            if (benim.isEmpty()) {
                val c = kart(16)
                c.addView(yazi("Henüz bir gruba katılmadınız", 16f, YAZI, true))
                c.addView(yazi("\"Gruba katıl\" sekmesinden açık bir hatimden cüz alın ya da sağ alttaki düğmeyle kendi grubunuzu kurun.", 13.5f, YAZI2), lp(ust = 6))
                k.addView(c)
            } else {
                val d = halkalarimDetay
                if (d == null || System.currentTimeMillis() - halkalarimZaman > 15000) k.post { halkalarimYukle() }
                val ben = OrtakHatim.cihaz(this); val benler = OrtakHatim.benler(this)
                for ((kd, ad) in benim) {
                    val h = d?.get(kd)
                    val (rz, rr) = when {
                        h == null -> "" to YAZI2
                        (1..30).all { h.cuzler[it]?.durum == 1 } -> "Hatim bitti" to istatRenk(3)
                        h.kilit -> "Kilitli" to YAZI2
                        (1..30).any { h.cuzler[it] == null } -> "Cüz alınabilir" to istatRenk(1)
                        else -> "Cüzler dağıldı" to istatRenk(2)
                    }
                    val alt = if (h == null) (if (d == null) "Kod: $kd  ·  yükleniyor…" else "Kod: $kd") else {
                        val benimCuz = (1..30).count { val c = h.cuzler[it]; c != null && c.cihaz in benler && c.durum == 0 }
                        listOfNotNull(turAdi(h.tur), if (h.yonetici == ben && ben.isNotEmpty()) "Yönetici" else null,
                            OrtakHatim.kalanGun(h)?.let { if (it < 0) "süre doldu" else "$it gün" },
                            if (benimCuz > 0) "sende $benimCuz cüz" else null).joinToString("  ·  ")
                    }
                    k.addView(grupKarti(h?.ad ?: ad, rz, rr, alt, h?.let { x -> (1..30).count { x.cuzler[it]?.durum == 1 } },
                        { ortakKod = kd; ortakVeri = null; ortakDonus = Sayfa.HATIM_LISTE; goster(Sayfa.ORTAK) },
                        resim = h?.resim?.takeIf { it > 0 }?.let { grupResmi(kd, it) }).apply {
                        // Basılı tutunca halka yalnız bu telefondaki listeden kaldırılır (sunucudaki halkaya dokunulmaz)
                        setOnLongClickListener {
                            AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("“$ad” listeden kaldırılsın mı?")
                                .setMessage("Halka yalnız Gruplarım listenizden kalkar. Kodla yeniden katılabilirsiniz.")
                                .setPositiveButton("Kaldır") { _, _ -> OrtakHatim.cik(this@MainActivity, kd); goster(sayfa) }
                                .setNegativeButton("Vazgeç", null).show()
                            true
                        }
                    })
                }
                k.addView(yazi("Basılı tutarak bir grubu listenizden kaldırabilirsiniz.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))
            }
        } else {
            // Gruba katıl: arama + sıralama + açık hatimler
            val ara = EditText(this).apply {
                hint = "Grup adı veya koduyla ara"; setSingleLine(); setText(hatimArama)
                setTextColor(YAZI); setHintTextColor(YAZI2); textSize = 15.5f; typeface = yaziNormal
                background = yuvarlak(KART, dpf(16), dp(1), CIZGI); setPadding(dp(16), dp(13), dp(16), dp(13))
                setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0)
                compoundDrawablePadding = dp(10)
                compoundDrawablesRelative[0]?.setTint(YAZI2)
            }
            k.addView(ara, lp(alt = 12))
            val cipler = LinearLayout(this)
            listOf("En az cüzü kalan", "Son hareketli").forEachIndexed { i, ad ->
                val secili = i == hatimSirala
                cipler.addView(yazi(ad, 14f, if (secili) VURGU_YAZI else YAZI2, true).apply {
                    setPadding(dp(16), dp(9), dp(16), dp(9))
                    background = if (secili) yuvarlak(VURGU, dpf(18)) else yuvarlak(Color.TRANSPARENT, dpf(18), dp(1), CIZGI)
                    setOnClickListener { if (!secili) { hatimSirala = i; goster(Sayfa.HATIM_LISTE) } }
                }, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = dp(8) })
            }
            k.addView(cipler, lp(alt = 12))
            val listeKap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            k.addView(listeKap)
            val l = acikListe
            if (l == null) {
                k.post { acikYukle() }
                listeKap.addView(yazi("Hatimler yükleniyor…", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 24))
            } else {
                fun doldur() {
                    listeKap.removeAllViews()
                    val q = hatimArama.trim().lowercase(java.util.Locale("tr"))
                    val kodQ = OrtakHatim.normalKod(hatimArama)
                    val sirali = if (hatimSirala == 0) l.sortedWith(compareBy<AcikHalka> { 30 - it.biten }.thenBy { it.bos }) else l.sortedByDescending { it.t }
                    val f = if (q.isEmpty()) sirali else sirali.filter { it.ad.lowercase(java.util.Locale("tr")).contains(q) || it.kod == kodQ }
                    if (kodQ.length == 6 && f.none { it.kod == kodQ }) listeKap.addView(menuSatiri("🔑", "$kodQ koduyla katıl", "Size gönderilen halkayı açar") {
                        isimSor { ortakKod = kodQ; ortakVeri = null; ortakDonus = Sayfa.HATIM_LISTE; goster(Sayfa.ORTAK) }
                    })
                    if (f.isEmpty() && kodQ.length != 6) listeKap.addView(yazi(if (q.isEmpty()) "Şu an boş cüzü olan açık hatim yok. İlk grubu siz kurun." else "Bu aramaya uyan açık hatim yok. Size gönderilen 6 haneli kodu da yazabilirsiniz.", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 10))
                    for (a in f) {
                        val bayrak = yazi(if (a.benBildirdim) "⚑" else "⚐", 16f, YAZI2).apply {
                            setPadding(dp(10), dp(4), 0, dp(4))
                            setOnClickListener {
                                if (a.benBildirdim) { toast("Bu hatmi zaten bildirdiniz"); return@setOnClickListener }
                                AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("Bildir")
                                    .setMessage("\"${a.ad}\" adı ya da resmi uygunsuz mu? İki bildirim alan hatim listeden kaldırılır.")
                                    .setPositiveButton("Bildir") { _, _ -> ortakIs("Bildiriminiz alındı", yenile = false) { OrtakHatim.bildir(applicationContext, a.kod); acikListe = null; runOnUiThread { if (sayfa == Sayfa.HATIM_LISTE) goster(Sayfa.HATIM_LISTE) } } }
                                    .setNegativeButton("Vazgeç", null).show()
                            }
                        }
                        listeKap.addView(grupKarti(a.ad, "Cüz alınabilir", istatRenk(1), "Herkese açık  ·  ${a.bos} boş cüz", a.biten,
                            { ortakKod = a.kod; ortakVeri = null; ortakDonus = Sayfa.HATIM_LISTE; goster(Sayfa.ORTAK) }, bayrak,
                            a.resim.takeIf { it > 0 }?.let { grupResmi(a.kod, it) }))
                    }
                    if (f.isNotEmpty()) listeKap.addView(yazi("⚐ ile uygunsuz hatimleri bildirebilirsiniz.", 11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))
                }
                doldur()
                ara.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(e: android.text.Editable?) { hatimArama = e?.toString() ?: ""; doldur() }
                })
            }
        }
        if (OrtakHatim.isim(this).isNotBlank()) k.addView(yazi("Görünen adınız: ${OrtakHatim.isim(this)}  ·  Değiştir", 12.5f, VURGU).apply {
            gravity = Gravity.CENTER
            setOnClickListener { OrtakHatim.setIsim(this@MainActivity, ""); isimSor { goster(Sayfa.HATIM_LISTE) } }
        }, lp(ust = 12))
        kap.addView(kaydirma(k), FrameLayout.LayoutParams(-1, -1))
        // Sağ altta "Grup kur"
        kap.addView(yazi("＋  Grup kur", 16f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(22)); elevation = dpf(6)
            setPadding(dp(22), dp(15), dp(22), dp(15))
            setOnClickListener { isimSor { halkaAyarPenceresi(null) } }
        }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(18), dp(18)) })
        return kap
    }

    private fun ortakSayfasi(): View {
        val k = kolon()
        val kod = ortakKod
        if (kod == null) return hatimListesi()
        if (false) {
            k.addView(baslik("Ortak Hatim", "Cüzleri paylaşın, hatmi birlikte bitirin", geri = true))
            val bilgi = kart(16)
            bilgi.addView(yazi("Nasıl çalışır?", 16f, YAZI, true))
            bilgi.addView(yazi("1. Bir halka kurun ya da açık hatimlere katılın.\n2. Cüzünüzü alın ya da size ayrılanı kabul edin.\n3. Okuyunca \"Okudum\" deyin. 30 cüz bitince hatim tamamlanır.", 13.5f, YAZI2), lp(ust = 6))
            k.addView(bilgi)
            k.addView(menuSatiri("＋", "Yeni halka oluştur", "Açık, davetli ya da yöneticinin belirlediği") { isimSor { halkaAyarPenceresi(null) } })
            k.addView(menuSatiri("🕋", "Hatme Katıl & Başlat", "Açık hatimler ya da size gönderilen kod") { acikListe = null; altSayfa(Sayfa.HATIM_LISTE) })
            val liste = OrtakHatim.halkalar(this)
            if (liste.isNotEmpty()) {
                k.addView(etiket("Halkalarım"), lp(ust = 10, alt = 8))
                for ((kd, ad) in liste) k.addView(menuSatiri("📖", ad, "Kod: $kd") { ortakKod = kd; ortakVeri = null; ortakDonus = null; goster(Sayfa.ORTAK) })
            }
            if (OrtakHatim.isim(this).isNotBlank()) k.addView(yazi("Görünen adınız: ${OrtakHatim.isim(this)}  ·  Değiştir", 12.5f, VURGU).apply {
                gravity = Gravity.CENTER
                setOnClickListener { OrtakHatim.setIsim(this@MainActivity, ""); isimSor { goster(Sayfa.ORTAK) } }
            }, lp(ust = 10))
            return kaydirma(k)
        }

        val h = ortakVeri
        k.addView(baslik(h?.ad ?: "Ortak Hatim", if (h != null) "Kod: $kod  ·  ${turAdi(h.tur)}" else "Kod: $kod", geri = true))
        if (h == null) {
            k.addView(yazi("Yükleniyor…", 14f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 30))
            k.post { ortakYukle() }
            return kaydirma(k)
        }
        val ben = OrtakHatim.benler(this)
        val yonetici = h.yonetici.isNotEmpty() && h.yonetici == OrtakHatim.cihaz(this)
        val yetkili = OrtakHatim.yetkili(this, h)
        val uyem = h.uyeler.firstOrNull { it.uid in ben || it.id in ben }
        val biten = (1..30).count { h.cuzler[it]?.durum == 1 }
        val alinan = (1..30).count { h.cuzler[it] != null }

        val ozet = kart(14)
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sol.addView(yazi("$biten / 30 cüz okundu", 17f, YAZI, true))
        sol.addView(yazi("$alinan cüz alındı" + if (h.hatim > 0) "  ·  ${h.hatim} hatim tamamlandı" else "", 12.5f, YAZI2), lp(ust = 2))
        OrtakHatim.kalanGun(h)?.let { kalan ->
            val tarih = OrtakHatim.bitisGunu(h).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale("tr")))
            val (benimCuz, benimSayfa) = OrtakHatim.kalanSayfa(this, h)
            sol.addView(yazi(when {
                kalan < 0 -> "⏱ Süre doldu ($tarih)"
                kalan == 0L -> "⏱ Bugün son gün ($tarih)"
                else -> "⏱ Son gün $tarih  ·  $kalan gün kaldı"
            } + if (benimCuz.isNotEmpty() && kalan >= 0) "  ·  Senin $benimSayfa sayfan var" else "", 12.5f,
                if (kalan in 0..HatimHatirlatici.UYARI_GUN.toLong() || kalan < 0) Color.parseColor("#C0392B") else YAZI2, kalan <= HatimHatirlatici.UYARI_GUN), lp(ust = 2))
        }
        if (h.resim > 0) r.addView(grupResmi(kod, h.resim).apply { setOnClickListener { grupResmiBuyut(h) } },
            LinearLayout.LayoutParams(dp(68), dp(68)).apply { marginEnd = dp(14) })
        r.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(yazi("⟳", 22f, VURGU, true).apply { setPadding(dp(10), 0, dp(10), 0); setOnClickListener { ortakYukle() } })
        ozet.addView(r)
        val bar = FrameLayout(this).apply { background = yuvarlak(CIZGI, dpf(4)) }
        val dolu = View(this).apply { background = yuvarlak(VURGU, dpf(4)) }
        bar.addView(dolu, FrameLayout.LayoutParams(0, -1))
        ozet.addView(bar, lp(-1, dp(8), ust = 10))
        bar.post { dolu.layoutParams.width = bar.width * biten / 30; dolu.requestLayout() }
        val dg = LinearLayout(this)
        dg.addView(yazi("Arkadaşlarını davet et", 14f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(14)); setPadding(dp(8), dp(10), dp(8), dp(10))
            setOnClickListener { ortakPaylas(h) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val benimOkunmamis = (1..30).any { val c = h.cuzler[it]; c != null && c.cihaz in ben && c.durum == 0 }
        if (benimOkunmamis) dg.addView(yazi("Başka yerden okudum", 14f, VURGU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(Color.TRANSPARENT, dpf(14), dp(1), VURGU); setPadding(dp(8), dp(10), dp(8), dp(10))
            setOnClickListener { isimSor { baskaYerdenOkudum(h) } }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
        ozet.addView(dg, lp(ust = 12))
        k.addView(ozet)
        h.hatirlatma?.takeIf { System.currentTimeMillis() - it.t < 3L * 24 * 3600 * 1000 }?.let { y ->
            val hk = kart(14)
            val zaman = java.time.Instant.ofEpochMilli(y.t).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM HH:mm", java.util.Locale("tr")))
            hk.addView(yazi("📣  ${y.gonderenAd}  ·  $zaman", 12.5f, VURGU, true))
            hk.addView(yazi(y.metin, 14.5f, YAZI), lp(ust = 4))
            k.addView(hk)
        }

        if (h.kilit && !yetkili) k.addView(yazi("🔒 Grup kilitli: yeni katılım kapalı, boş cüzleri yönetici dağıtıyor.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 10))
        if (yetkili) for (t in h.talepler) if (t.uid !in ben) k.addView(talepKarti(h, t))
        // katılım düğmeleri
        val benimSayisi = (1..30).count { h.cuzler[it]?.cihaz in ben }
        if (h.tur == OrtakHatim.DAVET && uyem == null && benimSayisi == 0) k.addView(anaButon("Halkaya katıl, cüzlerimi seç") { davetKatil(h) }, lp(alt = 10))
        else if (h.tur == OrtakHatim.DAVET && benimSayisi < OrtakHatim.EN_FAZLA && (1..30).any { h.cuzler[it] == null })
            k.addView(ikinciButon("＋ Cüz ekle (en çok ${OrtakHatim.EN_FAZLA})") { davetKatil(h) }, lp(alt = 10))
        if (h.tur == OrtakHatim.ATAMA && uyem == null && benimSayisi == 0 && h.uyeler.any { it.uid.isEmpty() })
            k.addView(anaButon("Listeden adımı seç") { uyeSecPenceresi(h, null) }, lp(alt = 10))

        val benim = (1..30).filter { h.cuzler[it]?.cihaz in ben }
        if (benim.isNotEmpty()) {
            val c = kart(14)
            c.addView(etiket(if (benim.size > 1) "Senin cüzlerin" else "Senin cüzün"))
            for (n in benim) {
                val cz = h.cuzler[n]!!
                val sr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                sr.addView(yazi("$n. Cüz" + when { cz.durum == 1 -> "  ✓"; cz.sayfa > 0 -> "  ·  ${cz.sayfa}/${OrtakHatim.cuzSayfa(n)} sayfa"; else -> "" }, 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
                sr.addView(yazi("Oku ›", 14f, VURGU, true).apply { setPadding(dp(10), dp(6), dp(10), dp(6)); setOnClickListener { okuAc(Mushaf.CUZ_SAYFA[n - 1]) } })
                if (cz.durum == 0) sr.addView(yazi("Okudum", 13.5f, VURGU_YAZI, true).apply {
                    background = yuvarlak(VURGU, dpf(12)); setPadding(dp(12), dp(6), dp(12), dp(6))
                    setOnClickListener { ortakIs("Allah kabul etsin") { OrtakHatim.yaz(applicationContext, kod, n, 1, uye = cz.uye) } }
                })
                c.addView(sr, lp(ust = 8))
            }
            k.addView(c)
        }

        if (benim.isEmpty()) taniKarti(h, ben)?.let { k.addView(it) }

        if (biten == 30) {
            val c = kart(16)
            c.addView(yazi("🎉 Hatim tamamlandı!", 18f, YAZI, true).apply { gravity = Gravity.CENTER })
            val baslatabilir = yetkili || h.tur == OrtakHatim.ACIK
            c.addView(yazi(if (baslatabilir) "Allah kabul etsin. Yeni hatme başlayabilirsiniz." + kaymaNotu(h)
                else "Allah kabul etsin. Yeni hatmi yönetici başlatacak.", 13f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            c.addView(ikinciButon("🤲  Hatim duasını oku") { hatimDuasi() }, lp(ust = 10))
            if (baslatabilir) c.addView(anaButon("Yeni hatim başlat") { ortakIs("Yeni hatim başladı") { OrtakHatim.yeniHatim(h) } }, lp(ust = 10))
            k.addView(c)
            k.post { kutla() }
        }

        k.addView(etiket("Cüzler"), lp(ust = 6, alt = 8))
        val acik = Color.parseColor("#2E9E5B")
        for (sat in 0 until 6) {
            val sr = LinearLayout(this)
            for (st in 0 until 5) {
                val n = sat * 5 + st + 1
                val cz = h.cuzler[n]
                val benimMi = cz != null && cz.cihaz in ben
                val bekliyor = cz != null && cz.cihaz.isEmpty()
                val zemin = when {
                    cz == null -> KART
                    cz.durum == 1 -> (acik and 0x00FFFFFF) or 0x33000000
                    benimMi -> (VURGU and 0x00FFFFFF) or 0x40000000
                    bekliyor -> Color.TRANSPARENT
                    else -> (VURGU and 0x00FFFFFF) or 0x14000000
                }
                val hucre = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    background = yuvarlak(zemin, dpf(12), dp(if (benimMi) 2 else 1), if (benimMi) VURGU else CIZGI)
                    setPadding(dp(2), dp(8), dp(2), dp(8))
                    addView(yazi("$n", 17f, YAZI, true).apply { gravity = Gravity.CENTER })
                    addView(yazi(when {
                        cz == null -> "boş"
                        cz.durum == 1 -> "✓ " + cz.isim
                        bekliyor -> cz.isim + " ⏳"
                        cz.sayfa > 0 -> "${cz.isim} ${cz.sayfa}/${OrtakHatim.cuzSayfa(n)}"
                        else -> cz.isim
                    }, 10f, if (cz == null || bekliyor) YAZI2 else YAZI).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    setOnClickListener { cuzDokun(h, n, ben, yetkili, uyem) }
                }
                sr.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
            }
            k.addView(sr, lp(alt = 6))
        }
        k.addView(yazi("⏳ yönetici tarafından ayrılmış, henüz kabul edilmemiş cüz", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 2))

        // Grup yönetimi (yönetici ve yardımcılar)
        if (yetkili) grupYonetimi(k, h, yonetici)

        // Yönetici paneli
        if (yetkili) {
            k.addView(etiket(if (yonetici) "Yönetici" else "Yardımcı"), lp(ust = 14, alt = 8))
            val yk = kart(14)
            yk.addView(yazi("Hatim türü: ${turAdi(h.tur)}" + when (h.tur) {
                OrtakHatim.ATAMA -> "  ·  Kişi başı ${h.kisiBasi} cüz" + if (h.serbest) "  ·  Boş cüzler serbest" else "  ·  Sadece atama"
                OrtakHatim.DAVET -> "  ·  Kişi en çok ${OrtakHatim.EN_FAZLA} cüz seçer"
                else -> ""
            } + (if (h.sure > 0) "  ·  Süre ${h.sure} gün" else "  ·  Süresiz"), 13f, YAZI2))
            val yb = LinearLayout(this)
            if (yonetici) yb.addView(ikinciButon("⚙ Ayarlar") { halkaAyarPenceresi(h) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            if (h.tur == OrtakHatim.ATAMA) yb.addView(anaButon("＋ Kişi ekle") { uyePenceresi(h, null) }, LinearLayout.LayoutParams(0, -2, 1f))
            if (yb.childCount > 0) yk.addView(yb, lp(ust = 10))
            if (h.uyeler.isNotEmpty()) {
                yk.addView(yazi("Kişiler", 14f, YAZI, true), lp(ust = 14, alt = 4))
                for (u in h.uyeler) {
                    val ur = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
                    val ui = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    ui.addView(yazi(u.isim + if (u.uid in ben) " (siz)" else "", 15f, YAZI, true))
                    val okunan = u.cuzler.count { h.cuzler[it]?.durum == 1 }
                    ui.addView(yazi("${u.cuzler.joinToString(", ")}. cüz  ·  " + (if (u.uid.isEmpty()) "kabul bekliyor" else "$okunan/${u.cuzler.size} okundu"), 12f, YAZI2))
                    ur.addView(ui, LinearLayout.LayoutParams(0, -2, 1f))
                    ur.addView(yazi("›", 20f, YAZI2))
                    ur.setOnClickListener {
                        val sec = arrayListOf("Cüzlerini değiştir", "Halkadan çıkar")
                        if (yonetici && u.uid.isNotEmpty() && u.uid !in ben) sec.add("Yöneticiliği devret")
                        AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle(u.isim).setItems(sec.toTypedArray()) { _, i ->
                            when (sec[i]) {
                                "Cüzlerini değiştir" -> uyePenceresi(h, u)
                                "Halkadan çıkar" -> AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("${u.isim} halkadan çıkarılsın mı? Cüzleri boşalır.")
                                    .setPositiveButton("Çıkar") { _, _ -> ortakIs("Çıkarıldı") { OrtakHatim.uyeCikar(h, u) } }.setNegativeButton("Vazgeç", null).show()
                                else -> AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("Yöneticilik ${u.isim} kişisine geçsin mi? Bu işlemi siz geri alamazsınız.")
                                    .setPositiveButton("Devret") { _, _ -> ortakIs("Yöneticilik devredildi") { OrtakHatim.yoneticiDevret(kod, u.uid) } }.setNegativeButton("Vazgeç", null).show()
                            }
                        }.show()
                    }
                    yk.addView(ur)
                }
            }
            if (biten < 30) yk.addView(yazi("Hatmi şimdi yenile", 13f, YAZI2).apply {
                setPadding(0, dp(12), 0, 0)
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("${30 - biten} cüz henüz okunmadı. Yine de yeni hatim başlatılsın mı?" + kaymaNotu(h))
                        .setPositiveButton("Başlat") { _, _ -> ortakIs("Yeni hatim başladı") { OrtakHatim.yeniHatim(h) } }.setNegativeButton("Vazgeç", null).show()
                }
            })
            if (yonetici) yk.addView(yazi("🗑  Halkayı sil", 13f, 0xFFC0392B.toInt()).apply {
                setPadding(0, dp(14), 0, 0)
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, diyalogTema()).setTitle("“${h.ad}” silinsin mi?")
                        .setMessage("Halka herkes için silinir: cüzler, kişiler ve okuma durumu kaybolur, davet bağlantısı da çalışmaz. Bu işlem geri alınamaz.")
                        .setPositiveButton("Sil") { _, _ ->
                            val uc = applicationContext
                            Thread {
                                val r = runCatching { OrtakHatim.halkaSil(uc, h) }
                                runOnUiThread {
                                    r.onSuccess {
                                        toast("Halka silindi")
                                        if (ortakKod == kod) { ortakKod = null; ortakVeri = null; val d = ortakDonus; ortakDonus = null; acikListe = null; goster(d ?: Sayfa.HATIM_LISTE) }
                                    }.onFailure { toast(if (it is java.io.IOException) "İnternet bağlantısı gerekli" else (it.message ?: "Silinemedi")) }
                                }
                            }.start()
                        }.setNegativeButton("Vazgeç", null).show()
                }
            })
            k.addView(yk)
        } else if (h.tur == OrtakHatim.ACIK) k.addView(yazi("⚐ Bu hatmi bildir", 12.5f, YAZI2).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("Bu hatmin adı ya da resmi uygunsuz mu? İki bildirim alan hatim açık listeden kaldırılır.")
                    .setPositiveButton("Bildir") { _, _ -> ortakIs("Bildiriminiz alındı", yenile = false) { OrtakHatim.bildir(applicationContext, kod) } }.setNegativeButton("Vazgeç", null).show()
            }
        })

        k.addView(yazi("Cüzünüzü alır almaz okumaya başlayabilirsiniz. 30 cüzün tamamı okununca hatim tamamlanır ve hatim duası herkese açılır ($biten/30).", 12.5f, YAZI2), lp(ust = 14))
        k.addView(yazi("Halkadan ayrıl", 12.5f, YAZI2).apply {
            gravity = Gravity.CENTER
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity, diyalogTema()).setMessage("Bu halka listenizden kaldırılsın mı? Üstlendiğiniz cüzler halkada kalır.")
                    .setPositiveButton("Kaldır") { _, _ -> OrtakHatim.cik(this@MainActivity, kod); ortakKod = null; ortakVeri = null; acikListe = null; goster(Sayfa.HATIM_LISTE) }
                    .setNegativeButton("Vazgeç", null).show()
            }
        }, lp(ust = 14))
        return kaydirma(k)
    }

    /** Cüz tablosunda bir cüze dokunma */
    private fun cuzDokun(h: Halka, n: Int, ben: Set<String>, yonetici: Boolean, uyem: HalkaUye?) {
        val kod = h.kod
        val cz = h.cuzler[n]
        val benimMi = cz != null && cz.cihaz in ben
        when {
            cz == null -> {
                val serbestAlinir = h.tur == OrtakHatim.ACIK || (h.tur == OrtakHatim.ATAMA && h.serbest) || (h.tur == OrtakHatim.DAVET && uyem != null)
                if (yonetici && h.tur == OrtakHatim.ATAMA) {
                    val sec = arrayListOf("Bir kişiye ata")
                    if (serbestAlinir) sec.add("Ben okuyacağım")
                    sec.add("Birine gönder")
                    AlertDialog.Builder(this, diyalogTema()).setTitle("$n. Cüz").setItems(sec.toTypedArray()) { _, i ->
                        when (sec[i]) {
                            "Bir kişiye ata" -> {
                                val adlar = h.uyeler.map { it.isim } + "Yeni kişi…"
                                AlertDialog.Builder(this, diyalogTema()).setTitle("Kime?").setItems(adlar.toTypedArray()) { _, j ->
                                    if (j >= h.uyeler.size) uyePenceresi(h, null)
                                    else { val u = h.uyeler[j]; ortakIs("$n. cüz ${u.isim} kişisine ayrıldı") { OrtakHatim.uyeKaydet(h, u.id, u.isim, (u.cuzler + n).sorted()) } }
                                }.show()
                            }
                            "Ben okuyacağım" -> cuzUstlen(h, n)
                            else -> ortakPaylas(h, n)
                        }
                    }.show()
                    return
                }
                if (!serbestAlinir) {
                    when (h.tur) {
                        OrtakHatim.DAVET -> davetKatil(h, listOf(n))
                        else -> toast("Bu halkada cüzleri yönetici dağıtıyor")
                    }
                    return
                }
                isimSor { cuzUstlen(h, n) }
            }
            benimMi -> {
                val sec = if (cz!!.durum == 1) arrayOf("Oku", "Okunmadı olarak işaretle", "Cüzü bırak", "Okuduğum sayfa sayısı") else arrayOf("Oku", "Okudum (burada ya da başka yerden)", "Cüzü bırak", "Okuduğum sayfa sayısı")
                AlertDialog.Builder(this, diyalogTema()).setTitle("$n. Cüz").setItems(sec) { _, i ->
                    when (i) {
                        0 -> okuAc(Mushaf.CUZ_SAYFA[n - 1])
                        1 -> ortakIs(null) { OrtakHatim.yaz(applicationContext, kod, n, 1 - cz.durum, uye = cz.uye) }
                        2 -> ortakIs("Cüz bırakıldı") { OrtakHatim.birak(kod, n, if (h.tur == OrtakHatim.DAVET) cz.uye else "", cz.cihaz) }
                        3 -> cuzSayfaSor(kod, n, if (cz.durum == 1) OrtakHatim.cuzSayfa(n) else cz.sayfa)
                    }
                }.show()
            }
            cz!!.cihaz.isEmpty() && !yonetici -> {
                val u = h.uyeler.firstOrNull { it.id == cz.uye }
                if (u != null && uyem == null) AlertDialog.Builder(this, diyalogTema()).setMessage("$n. cüz ${u.isim} için ayrıldı. ${u.isim} siz misiniz?")
                    .setPositiveButton("Evet, kabul et") { _, _ -> ortakIs("Cüzleriniz size ayrıldı. Allah kabul etsin") { OrtakHatim.uyeSahiplen(applicationContext, h, u) } }
                    .setNegativeButton("Hayır", null).show()
                else toast("$n. cüz ${cz.isim} için ayrıldı")
            }
            yonetici -> {
                val u = h.uyeler.firstOrNull { it.id == cz.uye }
                val sec = arrayListOf<String>()
                if (u != null) sec.add("${u.isim}: cüzlerini değiştir")
                sec.add("Cüzü boşalt")
                AlertDialog.Builder(this, diyalogTema()).setTitle("$n. Cüz · ${cz.isim}" + if (cz.durum == 1) " (okudu)" else "").setItems(sec.toTypedArray()) { _, i ->
                    if (u != null && i == 0) uyePenceresi(h, u)
                    else ortakIs("Cüz boşaltıldı") {
                        if (u != null) OrtakHatim.uyeKaydet(h, u.id, u.isim, u.cuzler - n) else OrtakHatim.birak(kod, n)
                    }
                }.show()
            }
            cz.durum == 0 && (1..30).none { h.cuzler[it]?.cihaz in ben } -> AlertDialog.Builder(this, diyalogTema()).setMessage("$n. cüz: ${cz.isim} (okuyor)")
                .setPositiveButton("Kapat", null).setNeutralButton("Bu cüz benim") { _, _ -> taniPenceresi(h, n) }.show()
            else -> toast("$n. cüz: ${cz.isim}" + if (cz.durum == 1) " (okudu)" else " (okuyor)")
        }
    }

    // ---------- Kişiyi tanıma ----------
    /** Halkada cüzü görünmeyen kişiye: adına alınmış bir cüz varsa kendini tanıtma yolu. Davet bağlantısı herkeste
     *  aynı olduğu için yalnız ada bakıp cüz verilmez; tarayıcı eşleşmesi ya da yönetici onayı gerekir. */
    private fun taniKarti(h: Halka, ben: Set<String>): View? {
        val tr = java.util.Locale("tr")
        val talep = h.talepler.firstOrNull { it.uid in ben && h.cuzler[it.no] != null }
        val ad = OrtakHatim.isim(this).trim().lowercase(tr)
        val n = talep?.no ?: (if (ad.isEmpty()) null else (1..30).firstOrNull { val c = h.cuzler[it]; c != null && c.cihaz.isNotEmpty() && c.durum == 0 && c.isim.trim().lowercase(tr) == ad }) ?: return null
        val c = kart(14)
        if (talep != null) {
            c.addView(yazi("Yöneticinin onayı bekleniyor", 15.5f, YAZI, true))
            c.addView(yazi("$n. cüzün size ait olduğunu yönetici onaylayınca burada Oku ve Okudum çıkar.", 13f, YAZI2), lp(ust = 4))
            c.addView(ikinciButon("Vazgeç") { ortakIs("Vazgeçildi") { OrtakHatim.talepSil(applicationContext, h, talep) } }, lp(ust = 10))
        } else {
            c.addView(yazi("$n. cüz sizin mi?", 15.5f, YAZI, true))
            c.addView(yazi("“${h.cuzler[n]!!.isim}” adına alınmış, ama bu uygulamadan değil. Sizinse kendinizi tanıtın, yeniden cüz almanız gerekmez.", 13f, YAZI2), lp(ust = 4))
            c.addView(ikinciButon("Evet, benim") { taniPenceresi(h, n) }, lp(ust = 10))
        }
        return c
    }

    private fun taniPenceresi(h: Halka, n: Int) {
        AlertDialog.Builder(this, diyalogTema()).setTitle("$n. cüzü nasıl almıştınız?")
            .setItems(arrayOf("Bu telefonda, davet bağlantısını açarak", "Başka telefondan / hatırlamıyorum")) { _, i ->
                if (i == 0) AlertDialog.Builder(this, diyalogTema()).setTitle("Tarayıcıdan tanıtma")
                    .setMessage("Hatim sayfası tarayıcıda açılacak. Orada cüzünüz görünürse “Uygulama da beni tanısın” düğmesine dokunun.")
                    .setPositiveButton("Sayfayı aç") { _, _ -> runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${OrtakHatim.SITE}?kod=${h.kod}&tani=1"))) }.onFailure { toast("Tarayıcı açılamadı") } }
                    .setNegativeButton("Vazgeç", null).show()
                else isimSor { AlertDialog.Builder(this, diyalogTema()).setTitle("Yöneticinin onayı")
                    .setMessage("Halkanın yöneticisine “${OrtakHatim.isim(this)}, $n. cüzün kendisine ait olduğunu söylüyor” diye iletilecek. Onaylarsa cüz bu uygulamaya bağlanır.")
                    .setPositiveButton("Gönder") { _, _ -> ortakIs("Yöneticiye iletildi") { OrtakHatim.talepGonder(applicationContext, h, n) } }
                    .setNegativeButton("Vazgeç", null).show() }
            }.show()
    }

    /** Yönetici / yardımcı: "bu cüz benim" isteği */
    private fun talepKarti(h: Halka, t: HalkaTalep): View {
        val cz = h.cuzler[t.no]
        val c = kart(14)
        c.addView(yazi("${t.isim}: “${t.no}. cüz benim”", 15.5f, YAZI, true))
        c.addView(yazi(if (cz == null) "Bu cüz artık boş; kişi yeniden alabilir."
            else "Cüz “${cz.isim}” adına başka bir telefondan ya da tarayıcıdan alınmış. İsteğin gerçekten o kişiden geldiğini biliyorsanız onaylayın; cüzü bu kişiye geçer.", 13f, YAZI2), lp(ust = 4))
        val b = LinearLayout(this)
        if (cz != null) b.addView(anaButon("Onayla") { ortakIs("Onaylandı") { OrtakHatim.talepOnayla(h.kod, t) } }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(ikinciButon(if (cz != null) "Reddet" else "Kaldır") { ortakIs("Kaldırıldı") { OrtakHatim.talepSil(applicationContext, h, t) } }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(b, lp(ust = 10))
        return c
    }

    /** Ekrandaki gibi satır: simge, başlık, açıklama, sağda › */
    private fun grupSatiri(ikon: String, baslik: String, aciklama: String, tikla: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10))
        addView(yazi(ikon, 20f, VURGU).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(36), -2).apply { marginEnd = dp(10) })
        val m = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        m.addView(yazi(baslik, 15.5f, YAZI, true))
        if (aciklama.isNotEmpty()) m.addView(yazi(aciklama, 12.5f, YAZI2), lp(ust = 2))
        addView(m, LinearLayout.LayoutParams(0, -2, 1f))
        addView(yazi("›", 22f, YAZI2))
        setOnClickListener { tikla() }
    }

    private fun grupAnahtari(ikon: String, baslik: String, aciklama: String, acik: Boolean, degis: (Boolean) -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(yazi(ikon, 20f, VURGU).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(36), -2).apply { marginEnd = dp(10) })
        addView(anahtar(baslik, aciklama, acik, degis), LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun ayrac() = View(this).apply { setBackgroundColor(CIZGI); layoutParams = lp(-1, dp(1), ust = 2, alt = 2) }

    /** Kilit, hatırlatma, süre, gizleme, yardımcılar */
    private fun grupYonetimi(k: LinearLayout, h: Halka, yonetici: Boolean) {
        if (yonetici) {
            val kk = kart(14)
            kk.addView(grupAnahtari("🔒", "Grubu kilitle",
                if (h.kilit) "Kilitli: yeni kimse katılamaz, boş cüzleri yönetici ve yardımcılar dağıtır."
                else "Açık: bağlantıyı alan herkes katılabilir.", h.kilit) { b ->
                ortakIs(if (b) "Grup kilitlendi" else "Grubun kilidi açıldı") { OrtakHatim.kilitle(h, b) }
            })
            k.addView(kk, lp(ust = 14))
        }
        val g = kart(14)
        g.addView(etiket("Grup yönetimi"), lp(alt = 4))
        g.addView(grupSatiri("📣", "Üyelere hatırlatma gönder", "Gruptaki herkesin telefonuna bildirim gider") { hatirlatmaPenceresi(h) })
        g.addView(ayrac())
        val sureYazi = if (h.bitis > 0) "Şu an ${h.sure} gün · bitiş " + OrtakHatim.bitisGunu(h).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale("tr")))
            else "Şu an süresiz"
        g.addView(grupSatiri("📅", "Hatim süresini değiştir", sureYazi) { surePenceresi(h) })
        if (yonetici && h.tur == OrtakHatim.ACIK) {
            g.addView(ayrac())
            g.addView(grupAnahtari("👁", "Grubu gizle",
                if (h.gizli) "Gizli: \"Hatme Katıl\" listesinde görünmez, yalnız bağlantıyla katılınır."
                else "Görünür: grup \"Hatme Katıl\" listesinde herkese görünür.", h.gizli) { b ->
                ortakIs(if (b) "Grup listeden gizlendi" else "Grup listede görünüyor") { OrtakHatim.gizle(h, b) }
            })
        }
        if (yonetici) {
            g.addView(ayrac())
            val adlar = h.yardimcilar.values.joinToString(", ")
            g.addView(grupSatiri("👥", "Grup yardımcıları (${h.yardimcilar.size}/${OrtakHatim.YARDIMCI_EN_FAZLA})",
                if (adlar.isEmpty()) "Henüz yardımcı yok. Üyeler arasından seçin." else adlar) { yardimciPenceresi(h) })
        }
        k.addView(g, lp(ust = 10))
    }

    private val hazirHatirlatmalar = listOf(
        "Cüzlerimizi okumayı unutmayalım. Allah kabul etsin.",
        "Hatmin bitmesine az kaldı. Allah kolaylık versin.",
        "Boş cüzler var; alabilecek kardeşlerimiz uygulamadan cüz alabilir.",
        "Bu akşam herkes cüzünden biraz okursa hatmi vaktinde bitiririz."
    )

    private fun hatirlatmaPenceresi(h: Halka) {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), 0) }
        kap.addView(yazi("Mesaj gruptaki herkesin telefonuna bildirim olarak gider (genelde bir saat içinde).", 13f, YAZI2))
        val g = girdiKutusu("Hatırlatma mesajınız", false).apply {
            minLines = 3; maxLines = 6; gravity = Gravity.TOP or Gravity.START
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(android.text.InputFilter.LengthFilter(OrtakHatim.HATIRLATMA_EN_FAZLA))
        }
        kap.addView(g, lp(ust = 10))
        val sayac = yazi("0/${OrtakHatim.HATIRLATMA_EN_FAZLA}", 12f, YAZI2).apply { gravity = Gravity.END }
        kap.addView(sayac, lp(ust = 4))
        g.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { sayac.text = "${e?.length ?: 0}/${OrtakHatim.HATIRLATMA_EN_FAZLA}" }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        kap.addView(etiket("Hazır mesajlar"), lp(ust = 10, alt = 6))
        for (m in hazirHatirlatmalar) kap.addView(yazi(m, 13.5f, YAZI).apply {
            background = yuvarlak(Color.TRANSPARENT, dpf(18), dp(1), VURGU); setPadding(dp(14), dp(9), dp(14), dp(9))
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setOnClickListener { g.setText(m); g.setSelection(m.length) }
        }, lp(alt = 8))
        val d = AlertDialog.Builder(this, diyalogTema()).setTitle("Hatırlatma gönder")
            .setView(ScrollView(this).apply { addView(kap) })
            .setPositiveButton("Gönder", null).setNegativeButton("Vazgeç", null).show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val m = g.text.toString().trim()
            if (m.isEmpty()) { toast("Bir mesaj yazın ya da hazır mesaj seçin"); return@setOnClickListener }
            d.dismiss()
            isimSor { ortakIs("Hatırlatma gönderildi") { OrtakHatim.hatirlatmaGonder(applicationContext, h, m) } }
        }
    }

    private fun surePenceresi(h: Halka) {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), 0) }
        val bicim = java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale("tr"))
        val z = java.time.ZoneId.systemDefault()
        val bas = java.time.Instant.ofEpochMilli(h.baslangic.takeIf { it > 0 } ?: System.currentTimeMillis()).atZone(z).toLocalDate()
        kap.addView(yazi("Bu hatim ${bas.format(bicim)} tarihinde başladı.", 13f, YAZI2))
        val sureK = girdiKutusu("Süresiz", true).apply { if (h.sure > 0) setText("${h.sure}") }
        val bitisYazi = yazi("", 13f, YAZI2)
        fun yenile() {
            val gun = sureK.text.toString().toIntOrNull() ?: 0
            bitisYazi.text = if (gun > 0) "Bitiş: " + bas.plusDays(gun.toLong()).format(bicim) else "Süre olmaz"
        }
        sureK.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { yenile() }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        val sat = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sat.addView(sureK, LinearLayout.LayoutParams(dp(110), -2))
        sat.addView(yazi("gün", 15f, YAZI).apply { setPadding(dp(10), 0, 0, 0) })
        kap.addView(sat, lp(ust = 10))
        kap.addView(bitisYazi, lp(ust = 4))
        kap.addView(ikinciButon("📅  Bitiş tarihini takvimden seç") {
            val ilk = if (h.bitis > 0) OrtakHatim.bitisGunu(h) else java.time.LocalDate.now(z).plusDays(30)
            android.app.DatePickerDialog(this, { _, y, a, gn ->
                val gun = OrtakHatim.sureGunu(h, java.time.LocalDate.of(y, a + 1, gn))
                if (gun < 1) toast("Bitiş tarihi başlangıçtan sonra olmalı")
                else sureK.setText("${gun.coerceAtMost(OrtakHatim.SURE_EN_FAZLA)}")
            }, ilk.year, ilk.monthValue - 1, ilk.dayOfMonth).apply { datePicker.minDate = System.currentTimeMillis() }.show()
        }, lp(ust = 10))
        yenile()
        AlertDialog.Builder(this, diyalogTema()).setTitle("Hatim süresini değiştir")
            .setView(ScrollView(this).apply { addView(kap) })
            .setPositiveButton("Kaydet") { _, _ ->
                val gun = sureK.text.toString().toIntOrNull()?.coerceIn(0, OrtakHatim.SURE_EN_FAZLA) ?: 0
                ortakIs(if (gun > 0) "Süre $gun gün oldu" else "Süre kaldırıldı") { OrtakHatim.sureDegistir(h, gun); runCatching { HatimHatirlatici.planla(applicationContext) } }
            }.setNegativeButton("Vazgeç", null).show()
    }

    private fun yardimciPenceresi(h: Halka) {
        val mevcut = h.yardimcilar.entries.toList()
        val adaylar = OrtakHatim.katilimcilar(h).filter { !h.yardimcilar.containsKey(it.first) }
        if (mevcut.isEmpty() && adaylar.isEmpty()) {
            AlertDialog.Builder(this, diyalogTema()).setTitle("Grup yardımcıları")
                .setMessage("Henüz seçilebilecek üye yok. Bir kişi cüz alınca ya da adını kabul edince burada görünür.")
                .setPositiveButton("Tamam", null).show(); return
        }
        val satirlar = mevcut.map { "✓ ${it.value}  ·  yardımcılıktan çıkar" } + adaylar.map { "＋ ${it.second}" }
        AlertDialog.Builder(this, diyalogTema()).setTitle("Grup yardımcıları (${mevcut.size}/${OrtakHatim.YARDIMCI_EN_FAZLA})")
            .setItems(satirlar.toTypedArray()) { _, i ->
                if (i < mevcut.size) {
                    val y = mevcut[i]
                    ortakIs("${y.value} yardımcılıktan çıkarıldı") { OrtakHatim.yardimciCikar(h, y.key) }
                } else {
                    if (mevcut.size >= OrtakHatim.YARDIMCI_EN_FAZLA) { toast("En çok ${OrtakHatim.YARDIMCI_EN_FAZLA} yardımcı seçilebilir"); return@setItems }
                    val a = adaylar[i - mevcut.size]
                    AlertDialog.Builder(this, diyalogTema()).setMessage("${a.second} yardımcı olsun mu? Yardımcılar hatırlatma gönderir, süreyi değiştirir, cüz ve kişileri düzenler. Halkayı silemez, ayarları ve yardımcıları değiştiremez.")
                        .setPositiveButton("Yardımcı yap") { _, _ -> ortakIs("${a.second} artık yardımcı") { OrtakHatim.yardimciEkle(h, a.first, a.second) } }
                        .setNegativeButton("Vazgeç", null).show()
                }
            }.setNegativeButton("Kapat", null).show()
    }

    private fun hatimDuasi() {
        val kap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), dp(8)) }
        kap.addView(yazi("اللَّهُمَّ ارْحَمْنِي بِالْقُرْآنِ وَاجْعَلْهُ لِي إِمَامًا وَنُورًا وَهُدًى وَرَحْمَةً، اللَّهُمَّ ذَكِّرْنِي مِنْهُ مَا نَسِيتُ وَعَلِّمْنِي مِنْهُ مَا جَهِلْتُ وَارْزُقْنِي تِلَاوَتَهُ آنَاءَ اللَّيْلِ وَأَطْرَافَ النَّهَارِ وَاجْعَلْهُ لِي حُجَّةً يَا رَبَّ الْعَالَمِينَ", 22f, YAZI).apply {
            gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(0f, 1.5f)
        })
        kap.addView(etiket("Okunuşu"), lp(ust = 14, alt = 4))
        kap.addView(yazi("Allâhumme'rhamnî bi'l-Kur'ân, vec'alhu lî imâmen ve nûren ve hüden ve rahmeh. Allâhumme zekkirnî minhu mâ nesîtu ve allimnî minhu mâ cehiltu, verzuknî tilâvetehû ânâe'l-leyli ve etrâfe'n-nehâr, vec'alhu lî hucceten yâ Rabbe'l-âlemîn.", 14.5f, YAZI))
        kap.addView(etiket("Anlamı"), lp(ust = 14, alt = 4))
        kap.addView(yazi("Allah'ım! Kur'an ile bana merhamet et. Onu benim için önder, nur, hidayet ve rahmet kıl. Allah'ım! Ondan unuttuğumu bana hatırlat, bilmediğimi öğret. Gece ve gündüz saatlerinde onu okumayı bana nasip et. Ey âlemlerin Rabbi, onu benim lehime delil kıl.", 14.5f, YAZI))
        AlertDialog.Builder(this, diyalogTema()).setTitle("Hatim duası")
            .setView(ScrollView(this).apply { addView(kap) })
            .setPositiveButton("Âmin", null).show()
    }

    private fun cuzUstlen(h: Halka, n: Int) {
        val ben = OrtakHatim.benler(this)
        val benimSayi = (1..30).count { h.cuzler[it]?.cihaz in ben }
        if (benimSayi >= OrtakHatim.EN_FAZLA) {
            AlertDialog.Builder(this, diyalogTema()).setTitle("$n. Cüz")
                .setMessage("Bir kişi en fazla ${OrtakHatim.EN_FAZLA} cüz alabilir. Bu cüzü bir arkadaşına gönderebilirsin.")
                .setPositiveButton("Birine gönder") { _, _ -> ortakPaylas(h, n) }.setNegativeButton("Kapat", null).show()
            return
        }
        AlertDialog.Builder(this, diyalogTema()).setTitle("$n. Cüz")
            .setMessage("Bu cüzü sen okuyacaksın. Üstlendikten sonra okuduğunu ya da başka yerden okuduğunu işaretleyebilirsin.\n\nBir kişi en fazla ${OrtakHatim.EN_FAZLA} cüz alabilir (şu an: $benimSayi).")
            .setPositiveButton("Üstlen") { _, _ ->
                val uye = h.uyeler.firstOrNull { it.uid in ben || it.id in ben }?.id ?: ""
                ortakIs(null) {
                    val r = OrtakHatim.cuzAl(applicationContext, h.kod, n, uye)
                    runOnUiThread { toast(when (r) { 1 -> "$n. cüz senin"; 2 -> "En fazla ${OrtakHatim.EN_FAZLA} cüz alabilirsin"; 3 -> "Bu grup kilitli, boş cüzleri yönetici dağıtıyor"; else -> "Bu cüzü az önce başkası aldı" }) }
                }
            }.setNeutralButton("Birine gönder") { _, _ -> ortakPaylas(h, n) }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun zekatSayfasi(): View {
        val k = kolon()
        k.addView(baslik("Zekât ve Fitre", "Hesaplayıcı", geri = true))
        val zp = getSharedPreferences("zekat", MODE_PRIVATE)
        fun alan(c: LinearLayout, anahtar: String, ad: String, ipucu: String): EditText {
            c.addView(yazi(ad, 14f, YAZI, true), lp(ust = 8, alt = 4))
            return girdiKutusu(ipucu, true).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                gravity = Gravity.START; textSize = 18f
                setText(zp.getString(anahtar, "")); c.addView(this)
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun afterTextChanged(e: android.text.Editable?) { zp.edit().putString(anahtar, e.toString()).apply() }
                    override fun beforeTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
                    override fun onTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
                })
            }
        }
        fun sayi(e: EditText) = e.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
        fun tl(x: Double) = String.format(java.util.Locale("tr"), "%,.2f ₺", x)

        val c = kart(14)
        c.addView(yazi("Zekât", 17f, YAZI, true))
        c.addView(yazi("Üzerinden bir kameri yıl geçmiş, temel ihtiyaç ve borç dışındaki mallarınızı girin. Nisap 80,18 gram altındır; zekât oranı %2,5'tir.",
            12.5f, YAZI2), lp(ust = 4))
        val gram = alan(c, "gram", "Gram altın fiyatı (₺)", "Güncel gram altın fiyatı")
        val nakit = alan(c, "nakit", "Nakit ve banka (₺)", "0")
        val altin = alan(c, "altin", "Sahip olduğunuz altın (gram)", "0")
        val doviz = alan(c, "doviz", "Döviz, hisse vb. (₺ karşılığı)", "0")
        val ticari = alan(c, "ticari", "Ticari mal ve alacaklar (₺)", "0")
        val borc = alan(c, "borc", "Borçlar (₺)", "0")
        val sonuc = yazi("", 15.5f, YAZI, true).apply { setLineSpacing(dpf(3), 1f) }
        c.addView(sonuc, lp(ust = 12))
        c.addView(anaButon("Hesapla") {
            val g = sayi(gram)
            if (g <= 0) { sonuc.text = "Önce gram altın fiyatını girin."; return@anaButon }
            val varlik = sayi(nakit) + sayi(altin) * g + sayi(doviz) + sayi(ticari) - sayi(borc)
            val nisap = 80.18 * g
            sonuc.text = if (varlik >= nisap) "Net varlık: ${tl(varlik)}\nNisap: ${tl(nisap)}\nVermeniz gereken zekât: ${tl(varlik * 0.025)}"
            else "Net varlık: ${tl(varlik)}\nNisap: ${tl(nisap)}\nNisap miktarına ulaşmadığı için zekât düşmez."
        }, lp(ust = 10))
        k.addView(c)

        val f = kart(14)
        f.addView(yazi("Fitre (Fıtır sadakası)", 17f, YAZI, true))
        f.addView(yazi("Ramazan bayramından önce, bakmakla yükümlü olduğunuz her kişi için verilir. Tutarı her yıl Diyanet açıklar.", 12.5f, YAZI2), lp(ust = 4))
        val fitre = alan(f, "fitre", "Kişi başı fitre (₺)", "Diyanet'in açıkladığı tutar")
        val kisi = alan(f, "kisi", "Kişi sayısı", "1")
        val fs = yazi("", 15.5f, YAZI, true)
        f.addView(fs, lp(ust = 12))
        f.addView(anaButon("Hesapla") {
            val n = sayi(kisi).let { if (it <= 0) 1.0 else it }
            fs.text = "Toplam fitre: ${tl(sayi(fitre) * n)}"
        }, lp(ust = 10))
        k.addView(f)
        k.addView(yazi("Bu hesaplama bilgilendirme amaçlıdır. Özel durumlar için müftülüğe veya Diyanet'in 190 Alo Fetva hattına danışabilirsiniz.",
            11.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 8))
        return kaydirma(k)
    }

    /** Xiaomi, Huawei, Samsung vb. telefonlarda arka plan kısıtlamaları için rehber */
    private fun ureticiRehberi(): View {
        val m = Build.MANUFACTURER.lowercase(java.util.Locale.ROOT)
        val c = kart(14)
        c.addView(yazi("📱︎  Telefonunuza özel ayar (${Build.MANUFACTURER})", 16f, YAZI, true))
        val adimlar = when {
            "xiaomi" in m || "redmi" in m || "poco" in m ->
                "1) Ayarlar › Uygulamalar › Ezan Vaktim › Otomatik başlatma: AÇIK\n2) Pil tasarrufu: Kısıtlama yok\n3) Son uygulamalar ekranında Ezan Vaktim'i aşağı çekip kilitleyin"
            "huawei" in m || "honor" in m ->
                "1) Ayarlar › Pil › Uygulama başlatma › Ezan Vaktim: Elle yönet (üç seçeneği de açın)\n2) Pil optimizasyonu: İzin verme"
            "samsung" in m ->
                "1) Ayarlar › Pil › Arka plan kullanım sınırları › Hiç uyumayan uygulamalar'a Ezan Vaktim'i ekleyin\n2) Uygulama ayarlarında Pil: Kısıtlanmamış"
            "oppo" in m || "realme" in m || "oneplus" in m ->
                "1) Ayarlar › Pil › Ezan Vaktim › Arka planda çalışmaya izin ver\n2) Otomatik başlatma: AÇIK"
            "vivo" in m -> "1) i Yönetici › Uygulama yöneticisi › Otomatik başlatma: AÇIK\n2) Pil › Arka planda yüksek güç tüketimi: İzin ver"
            else -> "Uygulama ayarlarında Pil: Kısıtlanmamış seçin. Bazı telefonlarda ayrıca \"Otomatik başlatma\" izni gerekir."
        }
        c.addView(yazi("Bildirim ve ezanın gecikmemesi için:\n$adimlar", 13.5f, YAZI2).apply { setLineSpacing(dpf(3), 1f) }, lp(ust = 6, alt = 10))
        c.addView(anaButon("Ayarları aç") {
            val denemeler = listOf(
                Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                Intent().setClassName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))
            )
            for (i in denemeler) if (runCatching { startActivity(i) }.isSuccess) break
        })
        return c
    }

    private var duaSekme = 0
    private fun dualar(): View {
        val k = kolon()
        k.addView(baslik("Dualar", "Arapça, okunuş ve anlam"))
        val ig = kart()
        val igu = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        // Kabul Kapısı logosu (yuvarlak)
        igu.addView(ImageView(this).apply {
            setImageResource(R.drawable.kabul_kapisi_logo); scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#3A0E0E")) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND; clipToOutline = true
            contentDescription = "Kabul Kapısı logosu"; setOnClickListener { instagramAc() }
        }, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(12) })
        val igk = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        igk.addView(yazi("Kabul Kapısı", 16.5f, YAZI, true))
        igk.addView(yazi("Her gün yeni dualar için Instagram'da takip edin", 12.5f, YAZI2), lp(ust = 3))
        igu.addView(igk, LinearLayout.LayoutParams(0, -2, 1f))
        ig.addView(igu)
        ig.addView(anaButon("◎  Instagram'da Takip Et") { instagramAc() }, lp(ust = 12))
        k.addView(ig)
        k.addView(secimSeridi(listOf("Dualar", "Sabah/Akşam", "Günlük"), duaSekme) { duaSekme = it; goster(Sayfa.DUALAR) }, lp(alt = 10))
        if (duaSekme == 1) {
            k.addView(yazi("Sabah namazından sonra ve akşam namazından sonra okunur. Sayılar Zikir bölümünde de çekilebilir.", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(alt = 8))
            for (d in Dualar.SABAH_AKSAM) k.addView(duaKarti(d, d.kaynak))
            return kaydirma(k)
        }
        if (duaSekme == 2) {
            for (d in Dualar.GUNLUK) k.addView(duaKarti(d, d.baslik))
            return kaydirma(k)
        }
        k.addView(duaKarti(Dualar.gunun(), "Günün Duası"))
        k.addView(duaKarti(Dualar.haftanin(), "Haftanın Duası"))
        if (LocalDate.now().dayOfWeek == DayOfWeek.FRIDAY) k.addView(cumaKarti())
        k.addView(duaKarti(Dualar.EZAN_DUASI, "Ezandan Sonra Okunan Dua"))
        k.addView(etiket("Kur'ân-ı Kerîm'den Dualar"), lp(ust = 10, alt = 10))
        for (d in Dualar.liste) k.addView(duaKarti(d, d.kaynak))
        if (LocalDate.now().dayOfWeek != DayOfWeek.FRIDAY) k.addView(cumaKarti())
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ BİLDİRİM AYARLARI

    private val ONCE_SECENEK = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120)
    private fun onceYazi(n: Int) = when {
        n == 0 -> "Kapalı"
        n < 60 -> "$n dk önce"
        n % 60 == 0 -> "${n / 60} saat önce"
        else -> "${n / 60} sa ${n % 60} dk önce"
    }

    private fun bildirimAyarlari(): View {
        val k = kolon()
        k.addView(baslik("Vakit Bildirimleri", "Her vakit için ayrı hatırlatma", geri = true))
        bildirimIcerik(k)
        return kaydirma(k)
    }

    /** Her vakit için bildirim ve önceden hatırlatma ayarları (Ezan sayfasının altında da gösterilir) */
    private fun bildirimIcerik(k: LinearLayout) {
        val v = Vakit.bugunIcin(this)
        // Sesli uyarı: önceden hatırlatma gelince kalan süreyi söyler
        val su = kart()
        val sureYok = yazi("Şu an hiçbir vakitte önceden hatırlatma açık değil. Aşağıdan bir vaktin \"Önceden hatırlat\" süresini seçin.", 12.5f, VURGU, true)
        fun sureYokBak() { sureYok.visibility = if (ayar.sesliUyari && (0 until 6).none { ayar.onceDk(it) > 0 }) View.VISIBLE else View.GONE }
        su.addView(anahtar("Sesli uyarı", "Önceden hatırlatma gelince kalan süre sesli söylenir: \"Ezana 10 dakika kaldı\"", ayar.sesliUyari) {
            ayar.sesliUyari = it; sureYokBak()
            if (it && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        su.addView(sureYok, lp(ust = 2, alt = 6)); sureYokBak()
        su.addView(ikinciButon("▶ Sesli uyarıyı dinle") { SesliUyari.dene(this)?.let { m -> Toast.makeText(this, m, Toast.LENGTH_LONG).show() } }, lp(ust = 6))
        su.addView(yazi("Telefon sessizde, titreşimde veya Rahatsız Etmeyin modundayken ve görüşme sırasında konuşmaz, yalnız bildirim gelir. Ses yüksekliği telefonun bildirim sesine göredir.", 11.5f, YAZI2)
            .apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 8))
        k.addView(su)
        for (i in 0 until 6) {
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(IKONLAR[i], 18f, VURGU), LinearLayout.LayoutParams(dp(30), -2))
            ust.addView(yazi(VakitHesap.ADLAR[i], 18f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(Alarmlar.saat(v[i]), 15f, VURGU, true))
            c.addView(ust)
            c.addView(anahtar("Vakit girince bildir", "", ayar.bildirim(i)) { ayar.setBildirim(i, it); degisti() }, lp(ust = 4))
            val ob = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(4)) }
            ob.addView(yazi("Önceden hatırlat", 15.5f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            val deger = yazi(onceYazi(ayar.onceDk(i)) + "  ⌄", 14f, VURGU_YAZI, true).apply {
                background = yuvarlak(VURGU, dpf(12)); setPadding(dp(12), dp(7), dp(12), dp(7))
            }
            deger.setOnClickListener {
                val n = ONCE_SECENEK[(ONCE_SECENEK.indexOf(ayar.onceDk(i)) + 1) % ONCE_SECENEK.size]
                ayar.setOnceDk(i, n); deger.text = onceYazi(n) + "  ⌄"; sureYokBak(); degisti()
            }
            ob.addView(deger)
            c.addView(ob)
            k.addView(c)
        }

        val ck = kart()
        if (ayar.cinsiyet == 2) ck.addView(anahtar("Özel gün modu", "Hayız/nifas süresince vakit bildirimi, ezan ve hatırlatmalar susar", ayar.ozelGun) { ayar.ozelGun = it; degisti() })
        ck.addView(anahtar("Cuma hatırlatması", "Cuma namazından 45 dakika önce", ayar.cumaHatirlat) { ayar.cumaHatirlat = it; degisti() })
        ck.addView(anahtar("Dini gün duyuruları", "Kandil, bayram ve önemli günlerde sabah 10:00'da", ayar.duyuru) { ayar.duyuru = it; degisti() })
        k.addView(ck)

        val b = LinearLayout(this)
        b.addView(ikinciButon("♪ Bildirim sesi") { bildirimSesiSec() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        b.addView(anaButon("Deneme bildirimi") {
            Alarmlar.bildir(this, 99, "Deneme bildirimi", "Bildirimler çalışıyor. ${ayar.konumAdi}")
        }, LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(b, lp(ust = 4))
    }

    // ------------------------------------------------------------------ İZİNLER

    private fun izinler(): View {
        val k = kolon()
        k.addView(baslik("İzinler", "Ne işe yaradığını görün, dilediğinizde açıp kapatın", geri = true))
        val pm = getSystemService(PowerManager::class.java)
        fun izinKarti(ikon: String, ad: String, aciklama: String, acik: Boolean, tikla: () -> Unit) {
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(ikon, 18f, VURGU_YAZI, true).apply { gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(12)) },
                LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) })
            ust.addView(yazi(ad, 16f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi(if (acik) "Açık" else "Kapalı", 12f, if (acik) VURGU_YAZI else YAZI, true).apply {
                background = if (acik) yuvarlak(VURGU, dpf(10)) else yuvarlak(Color.TRANSPARENT, dpf(10), dp(1), CIZGI)
                setPadding(dp(10), dp(4), dp(10), dp(4))
            })
            c.addView(ust)
            c.addView(yazi(aciklama, 13f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 8))
            if (!acik) c.addView(anaButon("İzin ver") { tikla() }, lp(ust = 10))
            k.addView(c)
        }
        izinKarti("🔔︎", "Bildirim izni",
            "Vakit girdiğinde haber verir, bildirim çubuğunda sayacı ve günün vakit tablosunu gösterir.",
            Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        izinKarti("◷", "Tam zamanında hatırlatma",
            "Android pil tasarrufu için alarmları birkaç dakika geciktirebilir. Bu izin, hatırlatmaların dakikası dakikasına gelmesini sağlar.",
            Alarmlar.tamZamanliIzinVar(this)) {
            if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
        }
        izinKarti("⚡", "Pil kısıtlaması muafiyeti",
            "Bazı telefonlar (Xiaomi, Oppo, Vivo, Huawei) arka plandaki uygulamaları durdurur. Muafiyet, bildirimlerin ve widget'ın aksamamasını sağlar.",
            pm.isIgnoringBatteryOptimizations(packageName)) {
            runCatching {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }.onFailure { runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        }
        izinKarti("⌖", "Konum izni",
            "Bulunduğunuz yerin vakitlerini en doğru şekilde hesaplamak içindir. Vermezseniz şehri listeden seçebilirsiniz.",
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 3)
        }
        izinKarti("☾", "Rahatsız Etmeyin erişimi",
            "Cuma namazında ve vakitlerde telefonu tam sessize alabilmek içindir. Vermezseniz telefon titreşime alınır.",
            Sessiz.dndIzniVar(this)) {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        }
        val dk = kart()
        dk.addView(anahtar("Duyuru bildirimleri", "Kandil, bayram ve önemli günlerden haberdar olun", ayar.duyuru) { ayar.duyuru = it; degisti() })
        k.addView(dk)
        k.addView(ureticiRehberi())
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ DİNİ GÜNLER

    private var takvimAy: YearMonth = YearMonth.now()

    /** Ay görünümü: miladi gün + hicri gün, dini günler işaretli */
    private fun hicriTakvim(dini: List<DiniGun>): View {
        val c = kart(10)
        val ilk = takvimAy.atDay(1)
        val h1 = Takvim.hicri(ilk, ayar.hicriFark); val h2 = Takvim.hicri(takvimAy.atEndOfMonth(), ayar.hicriFark)
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yuvarlakIkon("‹") { takvimAy = takvimAy.minusMonths(1); goster(Sayfa.DINI) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val bs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        bs.addView(yazi("${Takvim.AYLAR[takvimAy.monthValue - 1]} ${takvimAy.year}", 17f, YAZI, true))
        bs.addView(yazi(if (h1.ayAdi == h2.ayAdi) "${h1.ayAdi} ${h1.yil}" else "${h1.ayAdi} – ${h2.ayAdi} ${h2.yil}", 12.5f, VURGU, true))
        nav.addView(bs, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yuvarlakIkon("›") { takvimAy = takvimAy.plusMonths(1); goster(Sayfa.DINI) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        c.addView(nav, lp(alt = 8))
        val baslikSatir = LinearLayout(this)
        for (g in Takvim.GUNLER_KISA) baslikSatir.addView(yazi(g, 11.5f, YAZI2, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(baslikSatir, lp(alt = 4))
        val diniTarih = dini.associateBy { it.tarih }
        val bugun = LocalDate.now()
        var gun = ilk.minusDays((ilk.dayOfWeek.value - 1).toLong())
        while (gun <= takvimAy.atEndOfMonth()) {
            val satir = LinearLayout(this)
            for (j in 0 until 7) {
                val t = gun
                val buAy = t.monthValue == takvimAy.monthValue
                val dg = diniTarih[t]
                val hucre = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4))
                    background = when {
                        t == bugun -> yuvarlak(VURGU, dpf(10))
                        dg != null -> yuvarlak((VURGU and 0x00FFFFFF) or 0x33000000, dpf(10))
                        else -> null
                    }
                    alpha = if (buAy) 1f else 0.35f
                    if (dg != null) setOnClickListener { toast("${dg.ad}${if (dg.gece) " (gece)" else ""}") }
                }
                val renk = if (t == bugun) VURGU_YAZI else YAZI
                hucre.addView(yazi(t.dayOfMonth.toString(), 15f, renk, true).apply { gravity = Gravity.CENTER })
                hucre.addView(yazi(Takvim.hicri(t, ayar.hicriFark).gun.toString(), 10f, if (t == bugun) VURGU_YAZI else YAZI2).apply { gravity = Gravity.CENTER })
                satir.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) })
                gun = gun.plusDays(1)
            }
            c.addView(satir)
        }
        c.addView(yazi("Küçük rakamlar hicri günü gösterir. Renkli günler dini gün/gecedir, dokunun.", 11f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6))
        return c
    }

    private fun diniGunler(): View {
        val k = kolon()
        k.addView(baslik("Dini Gün ve Geceler", "Hicri takvim ve önümüzdeki bir yıl", geri = true))
        val bugun = LocalDate.now()
        val liste = Takvim.diniGunler(bugun, ayar.hicriFark)
        k.addView(hicriTakvim(liste))
        for (dg in liste) {
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(if (dg.gece) "☾︎" else "✿", 18f, VURGU), LinearLayout.LayoutParams(dp(28), -2))
            ust.addView(yazi(dg.ad, 17f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
            val kalan = ChronoUnit.DAYS.between(bugun, dg.tarih)
            ust.addView(yazi(if (kalan == 0L) "Bugün" else "$kalan gün", 12.5f, VURGU_YAZI, true).apply {
                background = yuvarlak(VURGU, dpf(10)); setPadding(dp(10), dp(4), dp(10), dp(4))
            })
            c.addView(ust)
            c.addView(yazi(Takvim.uzunTarih(dg.tarih) + if (dg.gece) " (akşamı)" else "", 14f, YAZI), lp(ust = 6))
            val h = Takvim.hicri(if (dg.gece) dg.tarih.plusDays(1) else dg.tarih, ayar.hicriFark)
            c.addView(yazi(h.toString() + if (dg.aciklama.isNotEmpty()) " • ${dg.aciklama}" else "", 12.5f, YAZI2), lp(ust = 3))
            k.addView(c)
        }
        k.addView(yazi("Hicri tarihler Ümmü'l-Kurâ takvimine göre hesaplanır; Diyanet takvimiyle 1 gün fark olursa Ayarlar'dan düzeltebilirsiniz.",
            12f, YAZI2), lp(ust = 6))
        k.addView(reklamAlani("dini_gunler"))
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ KIBLE

    private fun kible(): View {
        val k = kolon()
        k.addView(baslik("Kıble Pusulası", ayar.konumAdi, geri = geriSayfa != Sayfa.VAKIT && geriSayfa != Sayfa.KIBLE))
        val aci = VakitHesap.kibleAcisi(ayar.enlem, ayar.boylam)
        val uz = VakitHesap.kabeUzaklik(ayar.enlem, ayar.boylam)
        pusula = PusulaView(this).apply { kible = aci.toFloat() }
        k.addView(pusula, LinearLayout.LayoutParams(dp(300), dp(300)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        kibleDurum = yazi("Pusula hazırlanıyor…", 16f, YAZI, true).apply { gravity = Gravity.CENTER }
        k.addView(kibleDurum, lp(ust = 16, alt = 14))
        // Kıble saati: pusulasız kıble bulma
        val ks = VakitHesap.kibleSaatleri(LocalDate.now(), ayar.enlem, ayar.boylam)
        val kc = kart(14)
        kc.addView(yazi("☀︎  Kıble saati", 16f, YAZI, true))
        kc.addView(yazi(if (ks.isEmpty()) "Bugün güneş, bulunduğunuz yerden tam kıble yönüne gelmiyor. Pusulayı kullanın."
            else ks.joinToString("\n") { (t, onde) ->
                if (onde) "${Alarmlar.saat(t)} — Güneş tam kıble yönünde: yüzünüzü güneşe dönün."
                else "${Alarmlar.saat(t)} — Güneş tam arkanızda: güneşi arkanıza alın."
            }, 14f, YAZI2).apply { setLineSpacing(dpf(3), 1f) }, lp(ust = 6))
        kc.addView(yazi("Pusula yanıltabilir (metal, mıknatıs, kılıf). Bu saatte güneşe göre kıble kesin olarak bulunur.", 11.5f, YAZI2), lp(ust = 6))
        k.addView(kc, lp(alt = 10))
        val bilgi = LinearLayout(this)
        fun bilgiKart(e: String, d: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = yuvarlak(KART, dpf(18), dp(1), CIZGI); setPadding(dp(8), dp(12), dp(8), dp(12))
            addView(yazi(e, 12f, YAZI2).apply { gravity = Gravity.CENTER })
            addView(yazi(d, 20f, YAZI, true).apply { gravity = Gravity.CENTER }, lp(ust = 4))
        }
        bilgi.addView(bilgiKart("Kıble açısı", "${aci.toInt()}°"), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
        bilgi.addView(bilgiKart("Kâbe'ye uzaklık", "${String.format("%,d", uz.toInt()).replace(',', '.')} km"), LinearLayout.LayoutParams(0, -2, 1f))
        k.addView(bilgi, lp(alt = 12))

        val ayarKart = kart()
        ayarKart.addView(yazi(if (ayar.magKalibre) "✓ Pusula bu telefon için kalibre edildi" else "Pusula henüz kalibre edilmedi",
            14.5f, if (ayar.magKalibre) VURGU else UYARI, true))
        ayarKart.addView(anaButon("⟳  Pusulayı kalibre et") { kalibrasyonBaslat() }, lp(ust = 10, alt = 6))
        ayarKart.addView(adimlayici("İnce ayar", ayar.pusulaDuzeltme, "°", -45, 45) { ayar.pusulaDuzeltme = it })
        ayarKart.addView(yazi("Telefonu yere paralel tutun (ya da dik tutup arka kamerayla bakın). Kâbe simgesi ekranın üstüne gelince kıbleye dönmüş olursunuz. Kılıfta mıknatıs varsa çıkarın. Kalibrasyondan sonra bilinen bir yönle fark kalırsa ince ayarı kullanın.",
            12.5f, YAZI2).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 4))
        k.addView(ayarKart)

        val sm = getSystemService(SensorManager::class.java)
        val ivme = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val manyetik = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val hamManyetik = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)
        if (ivme == null || manyetik == null) {
            kibleDurum?.text = "Cihazınızda pusula sensörü yok"
        } else {
            yercekimi = null; manyetikAlan = null; magDogruluk = 3
            sensorYoneticisi = sm
            sm.registerListener(this, ivme, SensorManager.SENSOR_DELAY_GAME)
            val kaynak = if (ayar.magKalibre && ayar.magKaynak == 1 && hamManyetik != null) hamManyetik else manyetik
            sm.registerListener(this, kaynak, SensorManager.SENSOR_DELAY_GAME)
        }
        return kaydirma(k)
    }

    private fun sensorKapat() {
        kalibrasyon = false
        sensorYoneticisi?.unregisterListener(this)
        sensorYoneticisi = null
    }

    private var yercekimi: FloatArray? = null
    private var manyetikAlan: FloatArray? = null
    private var magDogruluk = 3
    private var sonCizim = 0L
    private var kalibrasyon = false
    private var kalKaynak = 0
    private var kalBaslangic = 0L
    private val kalMin = FloatArray(3)
    private val kalMax = FloatArray(3)

    // Manyetik alan modeli konum başına bir kez hesaplanır (her sensör olayında değil)
    private var alanAnahtar = ""
    private var alanModeli: GeomagneticField? = null
    private fun alan(): GeomagneticField {
        val k = "${ayar.enlem},${ayar.boylam}"
        if (k != alanAnahtar || alanModeli == null) {
            alanModeli = GeomagneticField(ayar.enlem.toFloat(), ayar.boylam.toFloat(), 0f, System.currentTimeMillis()); alanAnahtar = k
        }
        return alanModeli!!
    }
    private var dikMod = false

    private fun beklenenAlan(): Float = alan().fieldStrength / 1000f

    private fun kalibrasyonBaslat() {
        val sm = sensorYoneticisi ?: return toast("Pusula sensörü yok")
        val ham = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)
        val normal = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        sm.unregisterListener(this)
        sm.registerListener(this, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME)
        kalKaynak = if (ham != null) 1 else 0
        sm.registerListener(this, ham ?: normal, SensorManager.SENSOR_DELAY_GAME)
        for (i in 0 until 3) { kalMin[i] = Float.MAX_VALUE; kalMax[i] = -Float.MAX_VALUE }
        kalBaslangic = SystemClock.uptimeMillis()
        kalibrasyon = true
        kibleDurum?.apply { setTextColor(UYARI); text = "Kalibrasyon başladı…" }
    }

    private fun kalibrasyonAdim(v: FloatArray) {
        for (i in 0 until 3) { kalMin[i] = minOf(kalMin[i], v[i]); kalMax[i] = maxOf(kalMax[i], v[i]) }
        val alan = beklenenAlan()
        // Her eksende toplam aralık yaklaşık 2×alan olmalı (telefon tüm yönlere çevrilince)
        val oranlar = FloatArray(3) { ((kalMax[it] - kalMin[it]) / (1.6f * alan)).coerceIn(0f, 1f) }
        val ilerleme = (oranlar.minOrNull() ?: 0f)
        val sure = (SystemClock.uptimeMillis() - kalBaslangic) / 1000
        val simdi = SystemClock.uptimeMillis()
        if (simdi - sonCizim > 100) {
            sonCizim = simdi
            kibleDurum?.text = "Telefonu yavaşça HER YÖNE çevirin:\nöne-arkaya devirin, sağa-sola yatırın, ekran yukarı-aşağı bakacak şekilde döndürün.\n" +
                "İlerleme: %${(ilerleme * 100).toInt()}   (${sure} sn)"
        }
        if (ilerleme >= 1f || sure >= 45) {
            kalibrasyon = false
            if (ilerleme < 0.6f) {
                toast("Kalibrasyon tamamlanamadı. Telefonu daha çok yönde çevirerek tekrar deneyin.")
            } else {
                val ofset = FloatArray(3) { (kalMax[it] + kalMin[it]) / 2f }
                val yaricap = FloatArray(3) { (kalMax[it] - kalMin[it]) / 2f }
                val ort = yaricap.average().toFloat()
                val olcek = FloatArray(3) { if (yaricap[it] > 1f) ort / yaricap[it] else 1f }
                ayar.magKaydet(ofset, olcek, kalKaynak)
                toast("Pusula kalibre edildi ✓")
            }
            sensorKapat(); goster(Sayfa.KIBLE)
        }
    }

    private fun suz(onceki: FloatArray?, yeni: FloatArray, a: Float): FloatArray {
        if (onceki == null) return yeni.copyOf(3)
        for (i in 0 until 3) onceki[i] = onceki[i] + a * (yeni[i] - onceki[i])
        return onceki
    }

    override fun onSensorChanged(e: SensorEvent) {
        val p = pusula ?: return
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> yercekimi = suz(yercekimi, e.values, 0.12f)
            Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> {
                val ham = floatArrayOf(e.values[0], e.values[1], e.values[2])
                if (kalibrasyon) { kalibrasyonAdim(ham); return }
                val duz = if (ayar.magKalibre) FloatArray(3) { (ham[it] - ayar.magOfset(it)) * ayar.magOlcek(it) } else ham
                manyetikAlan = suz(manyetikAlan, duz, 0.12f)
                if (e.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) magDogruluk = e.accuracy
            }
        }
        if (kalibrasyon) return
        val g = yercekimi ?: return
        val m = manyetikAlan ?: return
        val r = FloatArray(9)
        if (!SensorManager.getRotationMatrix(r, null, g, m)) return

        // R: cihaz ekseni -> dünya (Doğu, Kuzey, Yukarı).
        // Telefon yatıksa üst kenarın (Y ekseni), dikse arka kameranın (-Z) baktığı yönü kullan.
        val yYatay = Math.hypot(r[1].toDouble(), r[4].toDouble())
        // Histerezis: yatay/dik geçişinde yön sıçramasın
        if (dikMod && yYatay > 0.6) dikMod = false else if (!dikMod && yYatay < 0.4) dikMod = true
        val manyetikYon = if (!dikMod) Math.toDegrees(Math.atan2(r[1].toDouble(), r[4].toDouble()))
        else Math.toDegrees(Math.atan2(-r[2].toDouble(), -r[5].toDouble()))
        val sapma = alan().declination
        val az = ((manyetikYon.toFloat() + sapma + ayar.pusulaDuzeltme) % 360f + 360f) % 360f

        var fark = az - yumusakAci
        if (fark > 180) fark -= 360f
        if (fark < -180) fark += 360f
        yumusakAci = ((yumusakAci + fark * 0.2f) % 360f + 360f) % 360f

        val simdi = SystemClock.uptimeMillis()
        if (simdi - sonCizim < 40) return
        sonCizim = simdi
        p.kuzey = yumusakAci
        var d = p.kible - yumusakAci
        while (d > 180) d -= 360f
        while (d < -180) d += 360f

        val siddet = Math.sqrt((m[0] * m[0] + m[1] * m[1] + m[2] * m[2]).toDouble())
        val beklenen = beklenenAlan()
        val parazit = siddet < beklenen * 0.6 || siddet > beklenen * 1.4
        kibleDurum?.apply {
            val yonBilgi = "\nTelefonun yönü: ${yumusakAci.toInt()}°  •  Kıble: ${p.kible.toInt()}°"
            when {
                parazit -> { text = (if (ayar.magKalibre) "⚠ Manyetik parazit var. Metal eşyalardan, kılıftaki mıknatıstan uzaklaşın." else "⚠ Pusula ayarsız. Aşağıdaki \"Pusulayı kalibre et\" düğmesine basın.") + yonBilgi; setTextColor(HATA) }
                !ayar.magKalibre && magDogruluk < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> { text = "⚠ Pusula ayarsız. Aşağıdaki \"Pusulayı kalibre et\" düğmesine basın.$yonBilgi"; setTextColor(UYARI) }
                abs(d) < 4 -> { text = "✓ Kıbleye dönüksünüz$yonBilgi"; setTextColor(VURGU) }
                else -> { text = (if (d > 0) "Sağa dönün (${abs(d).toInt()}°)" else "Sola dönün (${abs(d).toInt()}°)") + yonBilgi; setTextColor(YAZI) }
            }
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {
        if (s?.type == Sensor.TYPE_MAGNETIC_FIELD) magDogruluk = a
    }

    // ------------------------------------------------------------------ AYARLAR

    private fun adimlayici(baslik: String, deger: Int, birim: String, min: Int, max: Int, kaydet: (Int) -> Unit): View {
        val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
        s.addView(yazi(baslik, 15.5f, YAZI, true), LinearLayout.LayoutParams(0, -2, 1f))
        var v = deger
        val dt = yazi("", 15.5f, YAZI, true).apply { gravity = Gravity.CENTER }
        fun yaz() { dt.text = (if (v > 0) "+$v" else "$v") + birim }
        yaz()
        fun b(m: String, f: () -> Unit) = yazi(m, 20f, VURGU_YAZI, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(VURGU, dpf(12)); setOnClickListener { f() }
        }
        s.addView(b("−") { if (v > min) { v--; yaz(); kaydet(v) } }, LinearLayout.LayoutParams(dp(44), dp(44)))
        s.addView(dt, LinearLayout.LayoutParams(dp(66), -2))
        s.addView(b("+") { if (v < max) { v++; yaz(); kaydet(v) } }, LinearLayout.LayoutParams(dp(44), dp(44)))
        return s
    }

    private fun temaOnizleme(t: Tema, secili: Boolean): View {
        val kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(6))
            background = if (secili) yuvarlak(Color.TRANSPARENT, dpf(16), dp(2), VURGU) else null
            setOnClickListener {
                ayar.tema = t.ad; ayar.temaSecildi = true
                temaUygula(); degisti(); goster(Sayfa.AYAR)
                toast("${t.ad} teması uygulandı")
            }
        }
        val onizleme = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.ust, t.orta, t.alt)).apply {
                cornerRadius = dpf(12)
                setStroke(dp(1), if (t.koyu) Color.parseColor("#33FFFFFF") else Color.parseColor("#22000000"))
            }
            clipToOutline = true
        }
        t.resim?.let { rid ->
            onizleme.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(android.graphics.BitmapFactory.decodeResource(resources, rid, android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }))
                if (t.erkekOzel) imageAlpha = 140
            }, FrameLayout.LayoutParams(-1, -1))
        }
        // Fotoğraflı üst bölümlü tema: önizlemenin üst yarısında fotoğraf, altı krem
        // Koyu üst bölümlü tema: önizlemenin üst kısmı koyu yeşil, altı krem
        t.basKutu?.let { renkler ->
            onizleme.addView(View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, renkler).apply { cornerRadius = dpf(8) }
            }, FrameLayout.LayoutParams(-1, dp(28), Gravity.TOP).apply { setMargins(dp(4), dp(4), dp(4), 0) })
        }
        onizleme.addView(View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(t.vurgu) }
        }, FrameLayout.LayoutParams(dp(10), dp(10), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(6), dp(6), 0) })
        onizleme.addView(View(this).apply { background = yuvarlak(t.vurgu, dpf(3)) },
            FrameLayout.LayoutParams(-1, dp(6), Gravity.BOTTOM).apply { setMargins(dp(8), 0, dp(8), dp(14)) })
        onizleme.addView(View(this).apply { background = yuvarlak(t.kart, dpf(3)) },
            FrameLayout.LayoutParams(-1, dp(6), Gravity.BOTTOM).apply { setMargins(dp(8), 0, dp(20), dp(24)) })
        kutu.addView(onizleme, LinearLayout.LayoutParams(-1, dp(62)))
        kutu.addView(yazi(t.ad, 11.5f, YAZI, secili).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(ust = 6))
        return kutu
    }

    /** "Sürüm 1.0.163 (263)" */
    private fun surumBilgisi(): String = runCatching {
        val p = packageManager.getPackageInfo(packageName, 0)
        val kod = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()
        "Sürüm ${p.versionName} ($kod)"
    }.getOrDefault("")

    private fun ayarlar(): View {
        val k = kolon()
        k.addView(baslik("Ayarlar"))

        // Dil: en üstte ve çevrilmeden durur ki şu anki dili okuyamayan da bulabilsin
        k.addView(menuSatiri("🌐", "Dil / Language", "${Ceviri.bayrak(this)}  ${Ceviri.dilAdi(this)}") { dilSec() }.also { cevrilmesin(it) })

        // Konum
        val kk = kart()
        kk.addView(etiket("Konum"))
        kk.addView(yazi(ayar.konumAdi, 19f, YAZI, true), lp(ust = 8))
        kk.addView(yazi(String.format("%.4f, %.4f", ayar.enlem, ayar.boylam), 12f, YAZI2), lp(ust = 2, alt = 12))
        val kb = LinearLayout(this)
        kb.addView(ikinciButon("Listeden seç") { konumSec() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        kb.addView(anaButon("⌖ GPS ile bul") { gpsBul() }, LinearLayout.LayoutParams(0, -2, 1f))
        kk.addView(kb)
        k.addView(kk)
        k.addView(menuSatiri("✎", "Ana sayfayı düzenle", "Bölümleri göster, gizle ve sırala") { altSayfa(Sayfa.ANA_DUZEN) })

        // Tema
        val tk = kart()
        tk.addView(etiket("Cinsiyet"))
        tk.addView(secimSeridi(listOf("Erkek", "Kadın"), ayar.cinsiyet - 1) { cinsiyetSec(it + 1); degisti(); goster(Sayfa.AYAR) }, lp(ust = 6, alt = 4))
        tk.addView(yazi("Tema sırası ve namaz rehberi resimleri buna göre değişir.", 12f, YAZI2), lp(alt = 12))
        tk.addView(etiket("Tema"))
        tk.addView(yazi("${Temalar.liste.size} tema • widget ve bildirim de temaya uyar", 12.5f, YAZI2), lp(ust = 4, alt = 10))
        val izgara = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val satirlar = Temalar.sirali(ayar.cinsiyet).chunked(3)
        satirlar.forEach { grup ->
            val s = LinearLayout(this)
            for (t in grup) s.addView(temaOnizleme(t, t.ad == tema.ad), LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            repeat(3 - grup.size) { s.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            izgara.addView(s)
        }
        // İlk iki satır görünür, ikinci satırın alt kısmı solar; "Tümünü göster" ile açılır
        var acik = false
        val sarici = FrameLayout(this)
        sarici.addView(izgara)
        val sol = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, KART))
            isClickable = false
        }
        val solukBoy = dp(70)
        sarici.addView(sol, FrameLayout.LayoutParams(-1, solukBoy, Gravity.BOTTOM))
        val dugme = yazi("Tüm temaları göster ⌄", 13.5f, VURGU, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(4))
        }
        fun duzenle() {
            sol.visibility = View.GONE
            if (satirlar.size > 2) izgara.getChildAt(1).alpha = if (acik) 1f else 0.38f
            dugme.text = if (acik) "Daralt ⌃" else "Tüm temaları göster ⌄"
        }
        // Görünür yükseklik: iki satır (ölçülünce ayarlanır)
        izgara.post {
            if (satirlar.size > 2 && izgara.childCount >= 2) {
                val iki = izgara.getChildAt(1).bottom
                if (!acik) sarici.layoutParams = sarici.layoutParams.apply { height = iki }
            }
        }
        if (satirlar.size > 2) {
            dugme.setOnClickListener {
                acik = !acik; duzenle()
                val hedef = if (acik) -2 else izgara.getChildAt(1).bottom
                sarici.layoutParams = sarici.layoutParams.apply { height = hedef }
                sarici.requestLayout()
            }
            sarici.clipChildren = true; sarici.clipToPadding = true
        } else { sol.visibility = View.GONE }
        tk.addView(sarici, LinearLayout.LayoutParams(-1, -2))
        if (satirlar.size > 2) tk.addView(dugme, LinearLayout.LayoutParams(-1, -2))
        duzenle()
        k.addView(tk)

        // Ana ekran widget'ları
        k.addView(anaEkranSayaciKarti())

        // Yazı boyutu
        val yb = kart()
        yb.addView(etiket("Yazı boyutu"))
        val olcekler = listOf(0.9f, 1f, 1.12f, 1.25f)
        val secili = olcekler.indexOfFirst { kotlin.math.abs(it - ayar.yaziOlcek) < 0.01f }.let { if (it < 0) 1 else it }
        val ysat = LinearLayout(this).apply { gravity = Gravity.BOTTOM; setPadding(0, dp(10), 0, 0) }
        listOf(15f, 19f, 24f, 29f).forEachIndexed { i, boy ->
            val s = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM; setPadding(dp(4), 0, dp(4), 0) }
            s.addView(TextView(this).apply {
                text = "A"; typeface = yaziKalin; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, boy)
                setTextColor(if (i == secili) YAZI else YAZI2); gravity = Gravity.CENTER; includeFontPadding = false
            })
            s.addView(View(this).apply { background = yuvarlak(if (i == secili) VURGU else Color.TRANSPARENT, dpf(2)) }, LinearLayout.LayoutParams(dp(22), dp(3)).apply { topMargin = dp(6) })
            s.setOnClickListener { if (i != secili) { ayar.yaziOlcek = olcekler[i]; recreate() } }
            ysat.addView(s, LinearLayout.LayoutParams(0, -2, 1f))
        }
        yb.addView(ysat)
        yb.addView(yazi("Rahman ve Rahim olan Allah'ın adıyla.", 16f, YAZI2), lp(ust = 12))
        yb.addView(yazi("Küçük · Normal · Büyük · Çok büyük", 11.5f, YAZI2), lp(ust = 4))
        k.addView(yb)

        // Hesap ve senkron
        k.addView(hesapKarti())

        // Yedekle / Geri yükle
        val yd = kart()
        yd.addView(etiket("Yedekle ve geri yükle"))
        yd.addView(yazi("Puan, seri, rozetler, hatim, okuma planı, namaz takibi ve ayarların tek dosyada. Drive'a ya da telefona kaydet; yeni telefonda geri yükle.", 12.5f, YAZI2).apply { setLineSpacing(0f, 1.15f) }, lp(ust = 4, alt = 12))
        val ydb = LinearLayout(this)
        ydb.addView(anaButon("⇪  Yedekle") {
            runCatching {
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "EzanVaktim-yedek-${LocalDate.now()}.json")
                }, 401)
            }.onFailure { toast("Dosya seçici açılamadı") }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        ydb.addView(ikinciButon("⇩  Geri yükle") {
            runCatching {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 402)
            }.onFailure { toast("Dosya seçici açılamadı") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        yd.addView(ydb)
        k.addView(yd)

        // Bildirim çubuğu
        val bc = kart()
        bc.addView(etiket("Bildirim çubuğunda sayaç"))
        bc.addView(yazi("Uygulamayı açmadan kalan süre ve günün vakitleri", 12.5f, YAZI2), lp(ust = 4, alt = 10))
        bc.addView(secimSeridi(listOf("Sayaç+Tablo", "Sayaç", "Tablo", "Kapalı"), ayar.durumModu) {
            ayar.durumModu = it; degisti(); goster(Sayfa.AYAR)
        })
        bc.addView(anahtar("Vakte kalan dakika sayacı", "Durum çubuğundaki simge yerine kalan dakikayı gösterir", ayar.sonSaatDakika) {
            ayar.sonSaatDakika = it; degisti()
        }, lp(ust = 6))
        if (ayar.sonSaatDakika) {
            bc.addView(yazi("Sayaç kaç dakika kala başlasın?", 12.5f, YAZI2), lp(ust = 6, alt = 4))
            val ss = listOf(15, 30, 45, 60, 90)
            bc.addView(secimSeridi(ss.map { "$it dk" }, ss.indexOf(ayar.sonSaatSure).coerceAtLeast(0)) {
                ayar.sonSaatSure = ss[it]; degisti(); goster(Sayfa.AYAR)
            })
        }
        bc.addView(anahtar("Kilit ekranında göster", "Vakitler kilit ekranında da görünür. Açıkken durum çubuğunda simge de görünür.", ayar.kilitEkrani) {
            ayar.kilitEkrani = it; degisti()
        }, lp(ust = 6))
        k.addView(bc)

        k.addView(sessizKarti { goster(Sayfa.AYAR) })
        k.addView(kerahatKarti { goster(Sayfa.AYAR) })

        // Menüler
        k.addView(menuSatiri("⏰", "Ezan ve vakit alarmları", "Vakit girince ezan okunsun") { altSayfa(Sayfa.EZAN) })
        k.addView(menuSatiri("✉", "Tebrik kartları", "Cuma, kandil ve bayram kartları") { altSayfa(Sayfa.TEBRIK) })
        k.addView(menuSatiri("❁", "Dualar", "Günün ve haftanın duası") { altSayfa(Sayfa.DUALAR) })
        k.addView(menuSatiri("♪", "Hafız seçimi", hafizAdi()) { hafizSec { goster(Sayfa.AYAR) } })
        k.addView(menuSatiri("▦", "İmsakiye", "Aylık vakit tablosu") { imsakiyeAy = YearMonth.now(); altSayfa(Sayfa.IMSAKIYE) })
        k.addView(menuSatiri("⚖", "Zekât ve fitre hesapla", "Nisap, zekât miktarı ve fitre") { altSayfa(Sayfa.ZEKAT) })
        k.addView(menuSatiri("◷", "Vakit bildirimleri", "Ezan bildirimi, 5 dk – 2 saat önce hatırlatma") { altSayfa(Sayfa.BILDIRIM) })
        k.addView(menuSatiri("✓", "İzinler", "Bildirim, tam zamanlı alarm, pil, konum") { altSayfa(Sayfa.IZIN) })
        k.addView(menuSatiri("💡", "Tanıtımı yeniden göster", "Önemli bölümleri gösteren kısa tur") { tanitimSifirla(); seciliGun = LocalDate.now(); goster(Sayfa.VAKIT) })
        k.addView(menuSatiri("🌧\uFE0E", "Hâlime göre", "Üzgün, endişeli, şükreden… hâline uygun ayet ve dualar") { halimeGore() })
        k.addView(menuSatiri("☾", "Uyumadan önce", "Âyetü'l-Kürsî, Mülk ve son üç sûre · Gâmidî") { uyumadanOnce() })
        k.addView(menuSatiri("⇄", "Tarih çevirici", "Miladi ↔ Hicri") { tarihCevirici() })
        k.addView(menuSatiri("📣\uFE0E", "Duyurular", duyuruAlt()) { altSayfa(Sayfa.DUYURULAR) })
        k.addView(menuSatiri("🛡\uFE0E", "Gizlilik", "Hangi veriler kullanılıyor") { gizlilikGoster() })
        k.addView(menuSatiri("☪", "Dini gün ve geceler", "Kandiller, bayramlar, önemli günler") { altSayfa(Sayfa.DINI) })
        k.addView(menuSatiri("➤", "Kıble pusulası", "Kalibrasyon ve ince ayar") { altSayfa(Sayfa.KIBLE) })

        // Gelişmiş ayarlar: hicri gün ve vakit dakika düzeltmeleri (varsayılan kapalı)
        val gk = kart()
        val gUst = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(48) }
        val gYazi = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gYazi.addView(yazi("Gelişmiş ayarlar", 16.5f, YAZI, true))
        gYazi.addView(yazi("Hicri gün ve vakit dakika düzeltmesi", 12.5f, YAZI2), lp(ust = 3))
        gUst.addView(gYazi, LinearLayout.LayoutParams(0, -2, 1f))
        val gOk = yazi(if (gelismisAcik) "⌃" else "⌄", 22f, YAZI2, true)
        gUst.addView(gOk)
        gk.addView(gUst)
        val gIcerik = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = if (gelismisAcik) View.VISIBLE else View.GONE }
        gIcerik.addView(etiket("Hicri tarih"), lp(ust = 12))
        gIcerik.addView(adimlayici("Gün düzeltmesi", ayar.hicriFark, " gün", -2, 2) { ayar.hicriFark = it })
        gIcerik.addView(View(this).apply { setBackgroundColor(CIZGI) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(14) })
        gIcerik.addView(etiket("Vakit düzeltmesi (dakika)"))
        gIcerik.addView(yazi("Camiinizin takvimiyle fark görürseniz buradan dakika ekleyip çıkarabilirsiniz.", 12.5f, YAZI2), lp(ust = 4, alt = 4))
        for (i in 0 until 6) {
            gIcerik.addView(adimlayici(VakitHesap.ADLAR[i], ayar.duzeltme(i), " dk", -30, 30) {
                ayar.setDuzeltme(i, it); degisti()
            })
        }
        gk.addView(gIcerik)
        gUst.setOnClickListener {
            gelismisAcik = !gelismisAcik
            gIcerik.visibility = if (gelismisAcik) View.VISIBLE else View.GONE
            gOk.text = if (gelismisAcik) "⌃" else "⌄"
        }
        k.addView(gk, lp(ust = 4, alt = 12))

        val hak = kart()
        hak.addView(etiket("Hakkında"))
        hak.addView(yazi("Kabul Kapısı • @kabulkapisi", 13.5f, VURGU, true).apply { setOnClickListener { instagramAc() } }, lp(ust = 8))
        hak.addView(yazi("Namaz vakitleri Diyanet İşleri Başkanlığı'nın resmî vakit tablolarından alınır; tablo dışındaki günlerde " +
                "Diyanet'in hesap yöntemiyle cihazınızda hesaplanır. İnternet bağlantısı gerekmez.", 13.5f, YAZI).apply { setLineSpacing(dpf(2), 1f) }, lp(ust = 8))
        k.addView(hak)
        k.addView(yazi("Ezan Vaktim · ${surumBilgisi()}", 12.5f, YAZI2).apply { gravity = Gravity.CENTER }, lp(ust = 6, alt = 4))
        val sv = kaydirma(k)
        val hedefY = ayarKaydirma
        sv.post { sv.scrollTo(0, hedefY) }
        sv.setOnScrollChangeListener { _, _, y, _, _ -> ayarKaydirma = y }
        return sv
    }
}
