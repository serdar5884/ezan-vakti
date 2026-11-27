package com.serdar.ezanvakti

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class MainActivity : Activity(), SensorEventListener {

    enum class Sayfa { ANA, IMSAKIYE, ZIKIR, DAHA, BILDIRIM, DINI, KIBLE, AYAR }

    private lateinit var ayar: Ayarlar
    private lateinit var icerik: FrameLayout
    private lateinit var altMenu: LinearLayout
    private var sayfa = Sayfa.ANA
    private var seciliGun: LocalDate = LocalDate.now()
    private var imsakiyeAy: YearMonth = YearMonth.now()

    // Ana sayfa canlı alanları
    private var sayacEtiket: TextView? = null
    private var sayacYazi: TextView? = null
    private var halka: HalkaView? = null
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

    // Renkler
    private val KOYU = Color.parseColor("#06261F")
    private val ANA = Color.parseColor("#0B4A3C")
    private val YESIL = Color.parseColor("#13906F")
    private val ALTIN = Color.parseColor("#C9A44C")
    private val ALTIN_KOYU = Color.parseColor("#8D7A3E")
    private val ALTIN_ACIK = Color.parseColor("#CDB77E")
    private val KART = Color.parseColor("#C7E3D9")
    private val KART_YAZI = Color.parseColor("#0E2E27")
    private val BEYAZ = Color.WHITE

    // ------------------------------------------------------------------ yaşam döngüsü

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ayar = Ayarlar(this)
        Alarmlar.kanalOlustur(this)

        val kok = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        icerik = FrameLayout(this)
        kok.addView(icerik, LinearLayout.LayoutParams(-1, 0, 1f))
        altMenu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = yuvarlak(KOYU, 0f).apply {
                cornerRadii = floatArrayOf(dpf(26), dpf(26), dpf(26), dpf(26), 0f, 0f, 0f, 0f)
            }
            setPadding(dp(6), dp(8), dp(6), dp(8))
        }
        kok.addView(altMenu, LinearLayout.LayoutParams(-1, -2))
        setContentView(kok)

        if (ayar.ilkAcilis) {
            ayar.ilkAcilis = false
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            handler.postDelayed({ konumSec(ilk = true) }, 400)
        }
        goster(Sayfa.ANA)
    }

    override fun onResume() {
        super.onResume()
        if (seciliGun != LocalDate.now() && cizilenGun == null) seciliGun = LocalDate.now()
        goster(sayfa)
        handler.removeCallbacks(tik); handler.post(tik)
        WidgetGuncelle.hepsi(this)
        Alarmlar.planla(this)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tik)
        sensorKapat()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (sayfa) {
            Sayfa.ANA -> super.onBackPressed()
            Sayfa.BILDIRIM, Sayfa.DINI, Sayfa.KIBLE, Sayfa.AYAR -> goster(Sayfa.DAHA)
            else -> goster(Sayfa.ANA)
        }
    }

    // ------------------------------------------------------------------ yardımcılar

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Int) = v * resources.displayMetrics.density

    private fun yuvarlak(renk: Int, r: Float, cizgi: Int = 0, cizgiRenk: Int = 0) = GradientDrawable().apply {
        setColor(renk); cornerRadius = r
        if (cizgi > 0) setStroke(cizgi, cizgiRenk)
    }

    private fun yazi(metin: String, sp: Float, renk: Int = BEYAZ, kalin: Boolean = false) = TextView(this).apply {
        text = metin; textSize = sp; setTextColor(renk)
        typeface = if (kalin) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        includeFontPadding = false
    }

    private fun lp(w: Int = -1, h: Int = -2, ust: Int = 0, alt: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = dp(ust); bottomMargin = dp(alt) }

    private fun kolon() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(24))
    }

    private fun kaydirma(v: View) = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        addView(v)
    }

    private fun baslik(metin: String, geri: Boolean = false): View {
        val satir = FrameLayout(this)
        val t = yazi(metin, 26f, BEYAZ, true).apply { gravity = Gravity.CENTER }
        satir.addView(t, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        if (geri) {
            val g = yazi("‹", 40f, BEYAZ).apply {
                setPadding(dp(4), 0, dp(16), dp(6))
                setOnClickListener { onBackPressed() }
            }
            satir.addView(g, FrameLayout.LayoutParams(-2, -2, Gravity.START or Gravity.CENTER_VERTICAL))
        }
        satir.layoutParams = lp(alt = 18)
        return satir
    }

    private fun buton(metin: String, ikon: String = "", tikla: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = yuvarlak(YESIL, dpf(18), dp(2), Color.parseColor("#3FC79D"))
        setPadding(dp(20), dp(18), dp(20), dp(18))
        if (ikon.isNotEmpty()) addView(yazi(ikon, 24f, BEYAZ), LinearLayout.LayoutParams(dp(44), -2))
        addView(yazi(metin, 19f, BEYAZ, true))
        setOnClickListener { tikla() }
        layoutParams = lp(alt = 14)
    }

    private fun kart(renk: Int = Color.parseColor("#1A0B4A3C")) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = yuvarlak(renk, dpf(18), dp(1), Color.parseColor("#3FC79D"))
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = lp(alt = 12)
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun degisti() {
        WidgetGuncelle.hepsi(this)
        Alarmlar.planla(this)
    }

    // ------------------------------------------------------------------ gezinme

    private fun goster(s: Sayfa) {
        if (sayfa == Sayfa.KIBLE && s != Sayfa.KIBLE) sensorKapat()
        sayfa = s
        sayacEtiket = null; sayacYazi = null; halka = null; pusula = null; kibleDurum = null
        icerik.removeAllViews()
        val v = when (s) {
            Sayfa.ANA -> anaSayfa()
            Sayfa.IMSAKIYE -> imsakiye()
            Sayfa.ZIKIR -> zikirmatik()
            Sayfa.DAHA -> dahaFazla()
            Sayfa.BILDIRIM -> bildirimAyarlari()
            Sayfa.DINI -> diniGunler()
            Sayfa.KIBLE -> kible()
            Sayfa.AYAR -> ayarlar()
        }
        icerik.addView(v, FrameLayout.LayoutParams(-1, -1))
        menuCiz()
    }

    private fun menuCiz() {
        altMenu.removeAllViews()
        val ogeler = listOf(
            Triple("☪", "Ana Sayfa", Sayfa.ANA),
            Triple("▦", "İmsakiye", Sayfa.IMSAKIYE),
            Triple("◎", "Zikirmatik", Sayfa.ZIKIR),
            Triple("•••", "Daha Fazla", Sayfa.DAHA)
        )
        val aktif = when (sayfa) {
            Sayfa.BILDIRIM, Sayfa.DINI, Sayfa.KIBLE, Sayfa.AYAR -> Sayfa.DAHA
            else -> sayfa
        }
        for ((ikon, ad, hedef) in ogeler) {
            val secili = hedef == aktif
            val oge = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { if (hedef == Sayfa.ANA) seciliGun = LocalDate.now(); goster(hedef) }
            }
            val ik = yazi(ikon, 22f, if (secili) KOYU else BEYAZ, true).apply {
                gravity = Gravity.CENTER
                background = if (secili) yuvarlak(BEYAZ, dpf(22)) else null
                setPadding(0, dp(7), 0, dp(7))
            }
            oge.addView(ik, LinearLayout.LayoutParams(dp(78), -2))
            oge.addView(yazi(ad, 12.5f, BEYAZ, secili).apply { gravity = Gravity.CENTER }, lp(ust = 4))
            altMenu.addView(oge, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    // ------------------------------------------------------------------ ANA SAYFA

    private val IKONLAR = arrayOf("☾︎", "◒︎", "☀︎", "◔︎", "◓︎", "☽︎")

    private fun anaSayfa(): View {
        val k = kolon()
        val bugun = LocalDate.now()
        val vakitler = Vakit.bugunIcin(this, seciliGun)
        val durum = Vakit.durum(this)
        cizilenVakit = durum.simdikiIndex
        cizilenGun = bugun

        // Başlık
        k.addView(yazi("Ezan Vakti", 34f, BEYAZ, true).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); gravity = Gravity.CENTER
        }, lp(alt = 2))
        k.addView(yazi("NAMAZ VAKİTLERİ", 11f, ALTIN, true).apply {
            gravity = Gravity.CENTER; letterSpacing = 0.35f
        }, lp(alt = 18))

        // Konum satırı
        val konumSatir = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val konum = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { konumSec() }
            addView(yazi("⌖", 26f, BEYAZ), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
            addView(yazi(ayar.konumAdi, 22f, BEYAZ).apply { letterSpacing = 0.05f })
            addView(yazi("  ⌄", 20f, BEYAZ, true))
        }
        konumSatir.addView(konum, LinearLayout.LayoutParams(0, -2, 1f))
        val takvimBtn = yazi("▦", 24f, BEYAZ, true).apply {
            gravity = Gravity.CENTER
            background = yuvarlak(Color.parseColor("#A8914F"), dpf(26))
            setOnClickListener { imsakiyeAy = YearMonth.from(seciliGun); goster(Sayfa.IMSAKIYE) }
        }
        konumSatir.addView(takvimBtn, LinearLayout.LayoutParams(dp(52), dp(52)))
        k.addView(konumSatir, lp(alt = 16))

        // 7 günlük şerit
        val serit = LinearLayout(this).apply {
            background = yuvarlak(ALTIN_ACIK, dpf(16))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (i in -3..3) {
            val g = bugun.plusDays(i.toLong())
            val secili = g == seciliGun
            val hucre = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
                if (secili) background = yuvarlak(ALTIN_KOYU, dpf(13))
                setOnClickListener { seciliGun = g; goster(Sayfa.ANA) }
            }
            val renk = if (secili) BEYAZ else KOYU
            hucre.addView(yazi(g.dayOfMonth.toString(), 22f, renk, true).apply { gravity = Gravity.CENTER })
            hucre.addView(yazi(Takvim.AYLAR_KISA[g.monthValue - 1], 12.5f, renk).apply { gravity = Gravity.CENTER }, lp(ust = 2))
            if (g == bugun) hucre.addView(yazi("bugün", 9.5f, renk, true).apply { gravity = Gravity.CENTER }, lp(ust = 1))
            serit.addView(hucre, LinearLayout.LayoutParams(0, -2, 1f))
        }
        k.addView(serit, lp(alt = 16))

        // Tarih
        k.addView(yazi(Takvim.uzunTarih(seciliGun), 22f, BEYAZ, true).apply { gravity = Gravity.CENTER }, lp(alt = 14))

        // Sayaç kartı
        val sayacKart = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = yuvarlak(Color.parseColor("#EEF8F3"), dpf(20))
            setPadding(dp(18), dp(14), dp(14), dp(14))
        }
        val sol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sayacEtiket = yazi("", 17f, KART_YAZI, true)
        sayacYazi = yazi("", 50f, KART_YAZI, true).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        sol.addView(sayacEtiket)
        sol.addView(sayacYazi, lp(ust = 6))
        sayacKart.addView(sol, LinearLayout.LayoutParams(0, -2, 1f))
        sayacKart.addView(View(this).apply { setBackgroundColor(KART_YAZI) },
            LinearLayout.LayoutParams(dp(2), dp(70)).apply { marginEnd = dp(12) })
        halka = HalkaView(this).apply { setOnClickListener { goster(Sayfa.KIBLE) } }
        sayacKart.addView(halka, LinearLayout.LayoutParams(dp(92), dp(92)))
        k.addView(sayacKart, lp(alt = 12))

        // Vakit listesi
        val bugunMu = seciliGun == bugun
        for (i in 0 until 6) {
            val aktif = bugunMu && (durum.simdikiIndex == i || (durum.simdikiIndex == -1 && i == 5 && false))
            val siradaki = bugunMu && durum.sonrakiIndex == i && durum.simdikiIndex != 5
            val satir = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = if (aktif) yuvarlak(Color.parseColor("#0A2B25"), dpf(16), dp(2), Color.parseColor("#2E7D66"))
                else yuvarlak(KART, dpf(16))
                setPadding(dp(16), dp(12), dp(18), dp(12))
            }
            val renk = if (aktif) BEYAZ else KART_YAZI
            satir.addView(yazi(IKONLAR[i], 22f, if (aktif) BEYAZ else Color.parseColor("#3BAE8A")),
                LinearLayout.LayoutParams(dp(40), -2))
            val adKol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            adKol.addView(yazi(VakitHesap.ADLAR[i], 26f, renk, aktif))
            if (siradaki) adKol.addView(yazi("sıradaki vakit", 11f, Color.parseColor("#2C7A63"), true), lp(ust = 2))
            if (aktif) adKol.addView(yazi("şu anki vakit", 11f, ALTIN, true), lp(ust = 2))
            satir.addView(adKol, LinearLayout.LayoutParams(0, -2, 1f))
            satir.addView(yazi(Alarmlar.saat(vakitler[i]), 28f, renk, aktif).apply { fontFeatureSettings = "tnum" })
            k.addView(satir, lp(alt = 9))
        }

        // Hicri / Rumi
        val tk = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = yuvarlak(Color.TRANSPARENT, dpf(18), dp(2), Color.parseColor("#3FC79D"))
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        fun etiketli(e: String, d: String) = TextView(this).apply {
            textSize = 18f; setTextColor(BEYAZ); gravity = Gravity.CENTER
            text = android.text.SpannableStringBuilder().apply {
                append(e, android.text.style.StyleSpan(Typeface.BOLD), 0)
                append(d)
            }
        }
        tk.addView(etiketli("Hicri: ", Takvim.hicri(seciliGun, ayar.hicriFark).toString()))
        tk.addView(etiketli("Rumi: ", Takvim.rumi(seciliGun)), lp(ust = 6))
        k.addView(tk, lp(ust = 6, alt = 12))

        // Yaklaşan dini gün
        Takvim.diniGunler(bugun, ayar.hicriFark).firstOrNull()?.let { dg ->
            val kalan = ChronoUnit.DAYS.between(bugun, dg.tarih)
            val kk = kart(Color.parseColor("#26C9A44C")).apply { setOnClickListener { goster(Sayfa.DINI) } }
            kk.addView(yazi("YAKLAŞAN DİNİ GÜN", 11f, ALTIN, true).apply { letterSpacing = 0.2f })
            kk.addView(yazi(dg.ad, 19f, BEYAZ, true), lp(ust = 6))
            val ne = if (kalan == 0L) "Bugün" else "$kalan gün sonra"
            kk.addView(yazi("${Takvim.uzunTarih(dg.tarih)}${if (dg.gece) " akşamı" else ""} • $ne", 14f,
                Color.parseColor("#DDEFE8")), lp(ust = 4))
            k.addView(kk)
        }

        sayacGuncelle()
        return kaydirma(k)
    }

    private fun sayacGuncelle() {
        val d = Vakit.durum(this)
        if (sayfa == Sayfa.ANA && (d.simdikiIndex != cizilenVakit || cizilenGun != LocalDate.now())) {
            if (cizilenGun != LocalDate.now()) seciliGun = LocalDate.now()
            goster(Sayfa.ANA); return
        }
        val e = sayacEtiket ?: return
        val simdi = System.currentTimeMillis()
        e.text = "${VakitHesap.ADLAR[d.sonrakiIndex]} vaktine kalan"
        sayacYazi?.text = WidgetGuncelle.kalanYazi(d.sonrakiZaman - simdi)
        halka?.oran = (simdi - d.oncekiZaman).toFloat() / (d.sonrakiZaman - d.oncekiZaman).toFloat()
    }

    // ------------------------------------------------------------------ KONUM

    private fun konumSec(ilk: Boolean = false) {
        val adlar = mutableListOf("⌖  Konumumu bul (GPS)")
        adlar.addAll(Iller.liste.map { it.ad })
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(if (ilk) "Hoş geldiniz! Şehrinizi seçin" else "Konum seçin")
            .setItems(adlar.toTypedArray()) { _, i ->
                if (i == 0) gpsBul()
                else {
                    val il = Iller.liste[i - 1]
                    ayar.konumAdi = il.ad; ayar.enlem = il.enlem; ayar.boylam = il.boylam
                    degisti(); goster(sayfa)
                }
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun gpsBul() {
        val izin = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!izin) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 2)
            return
        }
        val lm = getSystemService(LocationManager::class.java)
        try {
            val son = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            if (son != null && System.currentTimeMillis() - son.time < 60 * 60_000L) {
                konumUygula(son); return
            }
            val saglayici = when {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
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
        toast("Konum ayarlandı: ${il.ad}")
        degisti(); goster(sayfa)
    }

    override fun onRequestPermissionsResult(code: Int, izinler: Array<out String>, sonuc: IntArray) {
        super.onRequestPermissionsResult(code, izinler, sonuc)
        if (code == 2) {
            if (sonuc.any { it == PackageManager.PERMISSION_GRANTED }) gpsBul()
            else { toast("Konum izni verilmedi, listeden seçebilirsiniz"); konumSec() }
        }
    }

    // ------------------------------------------------------------------ İMSAKİYE

    private fun imsakiye(): View {
        val k = kolon()
        k.addView(baslik("İmsakiye"))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nav.addView(yazi("‹", 34f, BEYAZ, true).apply {
            gravity = Gravity.CENTER; setOnClickListener { imsakiyeAy = imsakiyeAy.minusMonths(1); goster(Sayfa.IMSAKIYE) }
        }, LinearLayout.LayoutParams(dp(56), -2))
        nav.addView(yazi("${Takvim.AYLAR[imsakiyeAy.monthValue - 1]} ${imsakiyeAy.year}", 21f, BEYAZ, true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(yazi("›", 34f, BEYAZ, true).apply {
            gravity = Gravity.CENTER; setOnClickListener { imsakiyeAy = imsakiyeAy.plusMonths(1); goster(Sayfa.IMSAKIYE) }
        }, LinearLayout.LayoutParams(dp(56), -2))
        k.addView(nav)
        k.addView(yazi(ayar.konumAdi, 14f, ALTIN, true).apply { gravity = Gravity.CENTER }, lp(ust = 2, alt = 14))

        val tablo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = yuvarlak(Color.parseColor("#E8F3EE"), dpf(16))
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        fun satir(hucreler: List<String>, arka: Int?, renk: Int, kalin: Boolean): LinearLayout {
            val s = LinearLayout(this).apply {
                setPadding(dp(4), dp(9), dp(4), dp(9))
                if (arka != null) background = yuvarlak(arka, dpf(10))
            }
            hucreler.forEachIndexed { i, h ->
                s.addView(yazi(h, if (i == 0) 12.5f else 13.5f, renk, kalin).apply {
                    gravity = Gravity.CENTER; fontFeatureSettings = "tnum"; maxLines = 1
                }, LinearLayout.LayoutParams(0, -2, if (i == 0) 1.25f else 1f))
            }
            return s
        }
        tablo.addView(satir(listOf("Gün") + VakitHesap.ADLAR.toList(), ANA, BEYAZ, true))
        val bugun = LocalDate.now()
        var bugunSatir: View? = null
        for (g in 1..imsakiyeAy.lengthOfMonth()) {
            val t = imsakiyeAy.atDay(g)
            val v = Vakit.bugunIcin(this, t)
            val buMu = t == bugun
            val cuma = t.dayOfWeek.value == 5
            val s = satir(
                listOf("$g ${Takvim.GUNLER_KISA[t.dayOfWeek.value - 1]}") + v.map { Alarmlar.saat(it) },
                when { buMu -> ALTIN; g % 2 == 0 -> Color.parseColor("#D3E8E0"); else -> null },
                if (buMu) KOYU else if (cuma) Color.parseColor("#0B6B52") else KART_YAZI,
                buMu || cuma
            )
            if (buMu) bugunSatir = s
            tablo.addView(s)
        }
        k.addView(tablo)
        k.addView(yazi("Vakitler Diyanet İşleri Başkanlığı hesap yöntemiyle cihazınızda hesaplanır.", 12f,
            Color.parseColor("#CDE7DD")).apply { gravity = Gravity.CENTER }, lp(ust = 12))
        val sv = kaydirma(k)
        bugunSatir?.let { bs -> sv.post { sv.smoothScrollTo(0, (tablo.top + bs.top - dp(120)).coerceAtLeast(0)) } }
        return sv
    }

    // ------------------------------------------------------------------ ZİKİRMATİK

    private val ZIKIRLER = listOf("Sübhânallah", "Elhamdülillah", "Allâhu Ekber", "Lâ ilâhe illallah",
        "Estağfirullah", "Salavat", "Serbest")
    private val HEDEFLER = listOf(33, 99, 100, 500, 1000, 0)

    private fun titret(ms: Long) {
        if (!ayar.titresim) return
        val v = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java).defaultVibrator
        else getSystemService(Vibrator::class.java)
        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun zikirmatik(): View {
        val k = kolon()
        k.addView(baslik("Zikirmatik"))

        val seritKaydir = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val serit = LinearLayout(this)
        for (z in ZIKIRLER) {
            val secili = z == ayar.zikirAdi
            serit.addView(yazi(z, 15f, if (secili) KOYU else BEYAZ, true).apply {
                background = if (secili) yuvarlak(ALTIN, dpf(20)) else yuvarlak(Color.TRANSPARENT, dpf(20), dp(1), Color.parseColor("#7FD9BC"))
                setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener {
                    if (ayar.zikirAdi != z) { ayar.zikirAdi = z; ayar.zikirSayi = 0 }
                    goster(Sayfa.ZIKIR)
                }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        seritKaydir.addView(serit)
        k.addView(seritKaydir, lp(alt = 26))

        val hedef = ayar.zikirHedef
        val sayi = yazi(ayar.zikirSayi.toString(), 72f, KOYU, true).apply {
            gravity = Gravity.CENTER; fontFeatureSettings = "tnum"
        }
        val tur = yazi("", 16f, BEYAZ)
        fun turYaz() {
            val s = ayar.zikirSayi
            tur.text = if (hedef > 0) "Hedef: $hedef   •   Tur: ${s / hedef}   •   Kalan: ${hedef - s % hedef}"
            else "Hedefsiz sayım"
        }
        turYaz()
        val daire = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.parseColor("#F6EFD8"), Color.parseColor("#D9C58E"))
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpf(150)
                setStroke(dp(8), ALTIN_KOYU)
            }
            isClickable = true
            setOnClickListener {
                ayar.zikirSayi = ayar.zikirSayi + 1
                ayar.zikirToplam = ayar.zikirToplam + 1
                sayi.text = ayar.zikirSayi.toString()
                turYaz()
                if (hedef > 0 && ayar.zikirSayi % hedef == 0) { titret(450); toast("Tur tamamlandı! (${ayar.zikirSayi / hedef}. tur)") }
                else titret(25)
            }
        }
        val ic = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        ic.addView(yazi(ayar.zikirAdi, 17f, ANA, true).apply { gravity = Gravity.CENTER })
        ic.addView(sayi, lp(ust = 4))
        ic.addView(yazi("dokunun", 13f, ALTIN_KOYU).apply { gravity = Gravity.CENTER })
        daire.addView(ic, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        k.addView(daire, LinearLayout.LayoutParams(dp(270), dp(270)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        k.addView(tur.apply { gravity = Gravity.CENTER }, lp(ust = 20))
        k.addView(yazi("Toplam zikir: ${ayar.zikirToplam}", 14f, Color.parseColor("#CDE7DD")).apply { gravity = Gravity.CENTER }, lp(ust = 6, alt = 22))

        val alt = LinearLayout(this)
        fun kucukBtn(m: String, f: () -> Unit) = yazi(m, 15f, BEYAZ, true).apply {
            gravity = Gravity.CENTER
            background = yuvarlak(YESIL, dpf(16), dp(1), Color.parseColor("#3FC79D"))
            setPadding(dp(6), dp(14), dp(6), dp(14))
            setOnClickListener { f() }
        }
        alt.addView(kucukBtn("Sıfırla") {
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setMessage("Sayaç sıfırlansın mı?")
                .setPositiveButton("Sıfırla") { _, _ -> ayar.zikirSayi = 0; goster(Sayfa.ZIKIR) }
                .setNegativeButton("Vazgeç", null).show()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        alt.addView(kucukBtn("Hedef: ${if (hedef == 0) "∞" else hedef}") {
            val i = HEDEFLER.indexOf(hedef)
            ayar.zikirHedef = HEDEFLER[(i + 1) % HEDEFLER.size]; goster(Sayfa.ZIKIR)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        alt.addView(kucukBtn("Titreşim: ${if (ayar.titresim) "Açık" else "Kapalı"}") {
            ayar.titresim = !ayar.titresim; goster(Sayfa.ZIKIR)
        }, LinearLayout.LayoutParams(0, -2, 1.2f))
        k.addView(alt)
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ DAHA FAZLA

    private fun dahaFazla(): View {
        val k = kolon()
        k.addView(baslik("Daha Fazla"))
        k.addView(yazi("Ezan Vakti", 40f, BEYAZ, true).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); gravity = Gravity.CENTER
        }, lp(ust = 6, alt = 30))
        k.addView(buton("Vakit Bildirim Ayarları", "◷") { goster(Sayfa.BILDIRIM) })
        k.addView(buton("Dini Gün ve Geceler", "☪") { goster(Sayfa.DINI) })
        k.addView(buton("Kıble Pusulası", "➤") { goster(Sayfa.KIBLE) })
        k.addView(buton("Konum ve Ayarlar", "⚙") { goster(Sayfa.AYAR) })
        k.addView(buton("Widget Nasıl Eklenir?", "▣") {
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Ana ekrana widget ekleme")
                .setMessage("1. Ana ekranda boş bir yere parmağınızı basılı tutun.\n" +
                        "2. \"Widget\" / \"Araçlar\" seçeneğine dokunun.\n" +
                        "3. Listeden \"Ezan Vakti\"yi bulun.\n" +
                        "4. \"Geniş\" (4×2, tüm vakitler) veya \"Küçük\" (2×2, sayaç) widget'ı ekrana sürükleyin.\n\n" +
                        "Widget'ı basılı tutup kenarlarından boyutunu değiştirebilirsiniz.")
                .setPositiveButton("Tamam", null).show()
        })
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ BİLDİRİM AYARLARI

    private val ONCE_SECENEK = listOf(0, 5, 10, 15, 20, 30, 45, 60)

    private fun bildirimAyarlari(): View {
        val k = kolon()
        k.addView(baslik("Vakit Bildirimleri", geri = true))

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            k.addView(buton("Bildirim izni verin (kapalı)", "!") {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            })
        }
        if (!Alarmlar.tamZamanliIzinVar(this)) {
            k.addView(buton("Tam zamanında uyarı iznini açın", "!") {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            })
        }

        val v = Vakit.bugunIcin(this)
        for (i in 0 until 6) {
            val c = kart()
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(VakitHesap.ADLAR[i], 21f, BEYAZ, true), LinearLayout.LayoutParams(0, -2, 1f))
            ust.addView(yazi("bugün ${Alarmlar.saat(v[i])}", 14f, ALTIN, true))
            c.addView(ust)
            val sw = Switch(this).apply {
                text = "Vakit girince bildir"; textSize = 16f; setTextColor(BEYAZ)
                isChecked = ayar.bildirim(i)
                setOnCheckedChangeListener { _, b -> ayar.setBildirim(i, b); degisti() }
            }
            c.addView(sw, lp(ust = 8))
            val once = ayar.onceDk(i)
            val ob = yazi("Önceden hatırlat:  ${if (once == 0) "Kapalı" else "$once dk önce"}  ›", 16f, BEYAZ).apply {
                setPadding(0, dp(10), 0, dp(4))
                setOnClickListener {
                    val n = ONCE_SECENEK[(ONCE_SECENEK.indexOf(ayar.onceDk(i)) + 1) % ONCE_SECENEK.size]
                    ayar.setOnceDk(i, n)
                    text = "Önceden hatırlat:  ${if (n == 0) "Kapalı" else "$n dk önce"}  ›"
                    degisti()
                }
            }
            c.addView(ob)
            k.addView(c)
        }

        val ck = kart()
        ck.addView(Switch(this).apply {
            text = "Cuma namazından 45 dk önce hatırlat"; textSize = 16f; setTextColor(BEYAZ)
            isChecked = ayar.cumaHatirlat
            setOnCheckedChangeListener { _, b -> ayar.cumaHatirlat = b; degisti() }
        })
        k.addView(ck)

        k.addView(buton("Bildirim sesini değiştir", "♪") {
            Alarmlar.kanalOlustur(this)
            startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, Alarmlar.KANAL)
            })
        })
        k.addView(buton("Pil kısıtlamasını kaldır", "⚡") {
            toast("Listede \"Ezan Vakti\"yi bulup \"Kısıtlama yok\" seçin")
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        })
        k.addView(buton("Deneme bildirimi gönder", "✓") {
            Alarmlar.bildir(this, 99, "Deneme bildirimi", "Bildirimler çalışıyor. ${ayar.konumAdi}")
        })
        k.addView(yazi("Not: Bazı telefonlarda (Xiaomi, Oppo, Huawei vb.) bildirimlerin zamanında gelmesi için pil kısıtlamasını kaldırmanız gerekir.",
            13f, Color.parseColor("#CDE7DD")), lp(ust = 4))
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ DİNİ GÜNLER

    private fun diniGunler(): View {
        val k = kolon()
        k.addView(baslik("Dini Gün ve Geceler", geri = true))
        val bugun = LocalDate.now()
        val liste = Takvim.diniGunler(bugun, ayar.hicriFark)
        if (liste.isEmpty()) k.addView(yazi("Liste hesaplanamadı.", 16f))
        for (dg in liste) {
            val c = kart(if (dg.gece) Color.parseColor("#26C9A44C") else Color.parseColor("#1A0B4A3C"))
            val ust = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            ust.addView(yazi(dg.ad, 19f, BEYAZ, true), LinearLayout.LayoutParams(0, -2, 1f))
            val kalan = ChronoUnit.DAYS.between(bugun, dg.tarih)
            ust.addView(yazi(if (kalan == 0L) "Bugün" else "$kalan gün", 14f, ALTIN, true))
            c.addView(ust)
            c.addView(yazi(Takvim.uzunTarih(dg.tarih) + if (dg.gece) " (akşamı)" else "", 15f,
                Color.parseColor("#DDEFE8")), lp(ust = 6))
            val h = Takvim.hicri(if (dg.gece) dg.tarih.plusDays(1) else dg.tarih, ayar.hicriFark)
            c.addView(yazi(h.toString() + if (dg.aciklama.isNotEmpty()) " • ${dg.aciklama}" else "", 13f,
                Color.parseColor("#A9D6C6")), lp(ust = 3))
            k.addView(c)
        }
        k.addView(yazi("Hicri tarihler Ümmü'l-Kurâ takvimine göre hesaplanır; Diyanet takvimiyle 1 gün fark olursa Ayarlar'dan düzeltebilirsiniz.",
            12f, Color.parseColor("#CDE7DD")), lp(ust = 6))
        return kaydirma(k)
    }

    // ------------------------------------------------------------------ KIBLE

    private fun kible(): View {
        val k = kolon()
        k.addView(baslik("Kıble Pusulası", geri = true))
        val aci = VakitHesap.kibleAcisi(ayar.enlem, ayar.boylam)
        val uz = VakitHesap.kabeUzaklik(ayar.enlem, ayar.boylam)
        k.addView(yazi(ayar.konumAdi, 16f, ALTIN, true).apply { gravity = Gravity.CENTER }, lp(alt = 14))
        pusula = PusulaView(this).apply { kible = aci.toFloat() }
        k.addView(pusula, LinearLayout.LayoutParams(dp(310), dp(310)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        kibleDurum = yazi("Pusula hazırlanıyor…", 17f, BEYAZ, true).apply { gravity = Gravity.CENTER }
        k.addView(kibleDurum, lp(ust = 18))
        val bilgi = kart()
        bilgi.addView(yazi("Kıble açısı: ${aci.toInt()}° (kuzeyden saat yönünde)", 16f, BEYAZ))
        bilgi.addView(yazi("Kâbe'ye uzaklık: ${String.format("%,d", uz.toInt()).replace(',', '.')} km", 16f, BEYAZ), lp(ust = 6))
        k.addView(bilgi, lp(ust = 16))
        k.addView(yazi("Telefonu yere paralel tutun (ya da dik tutup arka kamerayla bakın). Kâbe simgesi ekranın üstüne geldiğinde kıbleye dönmüş olursunuz. Kılıfınızda mıknatıs varsa çıkarın. " +
                "Pusula sapıyorsa telefonu havada 8 çizerek kalibre edin; metal eşyalardan uzak durun.",
            13f, Color.parseColor("#CDE7DD")))

        // Kalibrasyon ve ince ayar
        val ayarKart = kart()
        ayarKart.addView(yazi(if (ayar.magKalibre) "✓ Pusula bu telefon için kalibre edildi" else "Pusula henüz kalibre edilmedi",
            15f, if (ayar.magKalibre) ALTIN else Color.parseColor("#FFE08A"), true))
        ayarKart.addView(yazi("⟳  Pusulayı kalibre et", 17f, KOYU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(ALTIN, dpf(14)); setPadding(0, dp(13), 0, dp(13))
            setOnClickListener { kalibrasyonBaslat() }
        }, lp(ust = 10, alt = 6))
        ayarKart.addView(adimlayici("İnce ayar", ayar.pusulaDuzeltme, "°", -45, 45) { ayar.pusulaDuzeltme = it })
        ayarKart.addView(yazi("İnce ayar: Kalibrasyondan sonra hâlâ bilinen bir yönle (caminin mihrabı vb.) fark varsa derece ekleyip çıkarın.",
            12f, Color.parseColor("#CDE7DD")))
        k.addView(ayarKart, lp(ust = 12))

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

    private fun beklenenAlan(): Float =
        GeomagneticField(ayar.enlem.toFloat(), ayar.boylam.toFloat(), 0f, System.currentTimeMillis()).fieldStrength / 1000f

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
        kibleDurum?.apply { setTextColor(Color.parseColor("#FFE08A")); text = "Kalibrasyon başladı…" }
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
        val manyetikYon = if (yYatay > 0.5) Math.toDegrees(Math.atan2(r[1].toDouble(), r[4].toDouble()))
        else Math.toDegrees(Math.atan2(-r[2].toDouble(), -r[5].toDouble()))
        val sapma = GeomagneticField(ayar.enlem.toFloat(), ayar.boylam.toFloat(), 0f, System.currentTimeMillis()).declination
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
                parazit -> { text = (if (ayar.magKalibre) "⚠ Manyetik parazit var. Metal eşyalardan, kılıftaki mıknatıstan uzaklaşın." else "⚠ Pusula ayarsız. Aşağıdaki \"Pusulayı kalibre et\" düğmesine basın.") + yonBilgi; setTextColor(Color.parseColor("#FFB4A2")) }
                !ayar.magKalibre && magDogruluk < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> { text = "⚠ Pusula ayarsız. Aşağıdaki \"Pusulayı kalibre et\" düğmesine basın.$yonBilgi"; setTextColor(Color.parseColor("#FFE08A")) }
                abs(d) < 4 -> { text = "✓ Kıbleye dönüksünüz$yonBilgi"; setTextColor(ALTIN) }
                else -> { text = (if (d > 0) "Sağa dönün (${abs(d).toInt()}°)" else "Sola dönün (${abs(d).toInt()}°)") + yonBilgi; setTextColor(BEYAZ) }
            }
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {
        if (s?.type == Sensor.TYPE_MAGNETIC_FIELD) magDogruluk = a
    }

    // ------------------------------------------------------------------ AYARLAR

    private fun adimlayici(baslik: String, deger: Int, birim: String, min: Int, max: Int, kaydet: (Int) -> Unit): View {
        val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
        s.addView(yazi(baslik, 17f, BEYAZ), LinearLayout.LayoutParams(0, -2, 1f))
        var v = deger
        val dt = yazi("", 17f, BEYAZ, true).apply { gravity = Gravity.CENTER }
        fun yaz() { dt.text = (if (v > 0) "+$v" else "$v") + birim }
        yaz()
        fun b(m: String, f: () -> Unit) = yazi(m, 22f, BEYAZ, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(YESIL, dpf(12)); setOnClickListener { f() }
        }
        s.addView(b("−") { if (v > min) { v--; yaz(); kaydet(v) } }, LinearLayout.LayoutParams(dp(42), dp(42)))
        s.addView(dt, LinearLayout.LayoutParams(dp(70), -2))
        s.addView(b("+") { if (v < max) { v++; yaz(); kaydet(v) } }, LinearLayout.LayoutParams(dp(42), dp(42)))
        return s
    }

    private fun ayarlar(): View {
        val k = kolon()
        k.addView(baslik("Konum ve Ayarlar", geri = true))

        val kk = kart()
        kk.addView(yazi("KONUM", 11f, ALTIN, true).apply { letterSpacing = 0.2f })
        kk.addView(yazi(ayar.konumAdi, 21f, BEYAZ, true), lp(ust = 6))
        kk.addView(yazi(String.format("%.4f, %.4f", ayar.enlem, ayar.boylam), 13f, Color.parseColor("#A9D6C6")), lp(ust = 2, alt = 10))
        val kb = LinearLayout(this)
        kb.addView(yazi("Listeden seç", 15f, BEYAZ, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(YESIL, dpf(14)); setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { konumSec() }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        kb.addView(yazi("⌖ GPS ile bul", 15f, KOYU, true).apply {
            gravity = Gravity.CENTER; background = yuvarlak(ALTIN, dpf(14)); setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { gpsBul() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        kk.addView(kb)
        k.addView(kk)

        val hk = kart()
        hk.addView(yazi("HİCRİ TARİH", 11f, ALTIN, true).apply { letterSpacing = 0.2f })
        hk.addView(adimlayici("Gün düzeltmesi", ayar.hicriFark, " gün", -2, 2) { ayar.hicriFark = it })
        k.addView(hk)

        val dk = kart()
        dk.addView(yazi("VAKİT DÜZELTMESİ (DAKİKA)", 11f, ALTIN, true).apply { letterSpacing = 0.2f })
        dk.addView(yazi("Camiinizin takvimiyle fark görürseniz buradan dakika ekleyip çıkarabilirsiniz.", 13f,
            Color.parseColor("#CDE7DD")), lp(ust = 4, alt = 4))
        for (i in 0 until 6) {
            dk.addView(adimlayici(VakitHesap.ADLAR[i], ayar.duzeltme(i), " dk", -30, 30) {
                ayar.setDuzeltme(i, it); degisti()
            })
        }
        k.addView(dk)

        val hak = kart()
        hak.addView(yazi("HAKKINDA", 11f, ALTIN, true).apply { letterSpacing = 0.2f })
        hak.addView(yazi("Namaz vakitleri Diyanet İşleri Başkanlığı'nın hesap yöntemiyle (İmsak 18°, Yatsı 17°, " +
                "temkinler dahil) cihazınızda hesaplanır. İnternet bağlantısı gerekmez.", 14f, BEYAZ), lp(ust = 6))
        k.addView(hak)
        return kaydirma(k)
    }
}
