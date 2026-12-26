package com.serdar.ezanvakti

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.HorizontalScrollView
import java.lang.ref.SoftReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.min

/**
 * Ana sayfanın kaydırmalı üst bölümündeki cami fotoğraflı görünümler ("Işıklı minareler", "Hilal ve cami").
 * Resim ve vakitler aynı adlı widget'larla aynı çizimdir (WidgetCizim); burada ekran genişliğinde ve tam
 * çözünürlükte bir kez çizilip saklanır, üstüne yalnız kalan süre yazılır.
 */
object FotoVakit {
    /** İkisi de aynı boyda: birinden ötekine geçerken alttaki bölümler oynamaz */
    private const val BOY = 236f
    val MINARELER = WidgetCizim.Tasarim("Işıklı minareler", 379f, BOY, 9f, WidgetCizim.MINARELER.ciz)
    val HILAL = WidgetCizim.Tasarim("Hilal ve cami", 379f, BOY, 9f, WidgetCizim.HILAL.ciz)

    /** Görünümlerin kayıttaki adları, kaydırma sırasıyla (Ayarlar.anaGorunum) */
    val SIRA = listOf("sayac", "zamanlar", "minareler", "hilal")

    internal val isci by lazy { Executors.newSingleThreadExecutor() }
    internal val resimler = ConcurrentHashMap<String, SoftReference<WidgetCizim.Sonuc>>()

    /** Sekmedeki küçük yuvarlak resim (px) */
    private val kucukler = HashMap<String, Bitmap>()
    fun kucuk(ctx: Context, minare: Boolean, px: Int): Bitmap = kucukler.getOrPut("$minare$px") {
        val kaynak = BitmapFactory.decodeResource(ctx.resources, if (minare) R.drawable.widget_foto_gece else R.drawable.widget_foto_on,
            BitmapFactory.Options().apply { inScaled = false; inSampleSize = 4 })
        val o = kaynak.width / 1024f
        // Gece: soldaki minare ve kubbe; gündüz: kubbe ve kapı
        val r = if (minare) RectF(60f, 60f, 560f, 560f) else RectF(262f, 230f, 782f, 750f)
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        p.shader = BitmapShader(kaynak, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setRectToRect(RectF(r.left * o, r.top * o, r.right * o, r.bottom * o), RectF(0f, 0f, px.toFloat(), px.toFloat()), Matrix.ScaleToFit.FILL) })
        }
        Canvas(b).drawCircle(px / 2f, px / 2f, px / 2f, p)
        b
    }
}

@SuppressLint("ViewConstructor")
class FotoVakitView(ctx: Context, private val tasarim: WidgetCizim.Tasarim) : View(ctx) {
    private val yog = resources.displayMetrics.density
    private var veri: WidgetCizim.Veri? = null
    private var sonuc: WidgetCizim.Sonuc? = null
    private var istenen = ""
    private var belirme = 1f
    private var anim: ValueAnimator? = null
    private var buyuk = ""
    private var kucuk = ""
    private var uyari = false
    /** Ekran dışındayken değişen yazı, görünür olunca çizilir */
    private var bayat = false
    private var hazirVeri: WidgetCizim.Veri? = null
    private var deneme = 0
    private val yazi = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; fontFeatureSettings = "tnum" }
    private val zemin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (tasarim === FotoVakit.MINARELER) Color.rgb(13, 20, 66) else Color.rgb(146, 143, 178) }
    private val resimBoya = Paint(Paint.FILTER_BITMAP_FLAG)

    // Tablette ve yatay ekranda kart aşırı büyümez, ortada durur
    private val kartEn get() = min(width, (560 * yog).toInt())
    private fun kartBoy(en: Int) = ((en / yog - 2 * WidgetCizim.PAY) / tasarim.en * tasarim.boy + 2 * WidgetCizim.PAY) * yog

    override fun onMeasure(w: Int, h: Int) {
        val en = MeasureSpec.getSize(w)
        setMeasuredDimension(en, kartBoy(min(en, (560 * yog).toInt())).toInt().coerceAtLeast(1))
    }

    fun kur(v: WidgetCizim.Veri) { veri = v; hazirla() }

    /** Kalan süre: 1 saat ve üstü saat:dakika (halkadaki gibi yukarı yuvarlanır), altı dakika ve küçük saniye */
    fun guncelle(kalanMs: Long) {
        val v = veri ?: return
        val sn = (kalanMs.coerceAtLeast(0) + 999) / 1000
        val b: String; val k: String
        if (sn >= 3600) { val dk = (sn + 59) / 60; b = "${dk / 60}:" + "%02d".format(dk % 60); k = "" }
        else { b = "${sn / 60}"; k = ":" + "%02d".format(sn % 60) }
        val u = kalanMs in 1..15 * 60_000L
        if (sonuc == null) hazirla()
        if (b == buyuk && k == kucuk && u == uyari) return
        val okunus = b != buyuk
        buyuk = b; kucuk = k; uyari = u
        if (okunus) contentDescription = "${v.adlar[v.sonraki]} ${v.saat[v.sonraki]}, ${WidgetGuncelle.kalanKisa(kalanMs)}"
        if (uzaklik() < width) invalidate() else bayat = true
    }

    /** Kaydırıcıda görünen yere uzaklık (px): 0 tam karşıda, genişlikten azsa bir kısmı görünüyor */
    private fun uzaklik(): Int {
        var x = left; var p = parent
        while (p is View && p !is HorizontalScrollView) { x += p.left; p = p.parent }
        return abs(x - ((p as? HorizontalScrollView)?.scrollX ?: x))
    }

    /** Resim ancak bu görünüm ekrandaysa ya da bir kaydırma ötedeyse çizilir; hiç bakmayan için iş yapılmaz */
    fun hazirla() {
        val v = veri ?: return
        if (width <= 0 || !isAttachedToWindow) return
        val uzak = uzaklik()
        if (bayat && uzak < width) { bayat = false; invalidate() }
        if (uzak > width || v === hazirVeri) return
        hazirVeri = v
        val en = kartEn; val boy = kartBoy(en).toInt()
        val anahtar = listOf(tasarim.ad, en, boy, yog, v.sonraki, v.vurgulu, v.saat.joinToString(), v.adlar.joinToString(), v.yonelme, v.hicri, v.il).joinToString("|")
        if (anahtar == istenen) return
        istenen = anahtar
        FotoVakit.resimler[anahtar]?.get()?.let { sonuc = it; belirme = 1f; invalidate(); return }
        val uc = context.applicationContext
        FotoVakit.isci.execute {
            val s = runCatching { WidgetCizim.ciz(tasarim, en, boy, yog, v, YeniWidgetlar.ResKaynak(uc), azami = 2_400_000f) }
                .onFailure { android.util.Log.e("FotoVakit", tasarim.ad, it) }.getOrNull()
            if (s != null) {
                // Aynı görünümün eski resimleri (geçmiş vakit, eski şehir) bellekte birikmesin
                FotoVakit.resimler.keys.filter { it.startsWith(tasarim.ad + "|") }.forEach { FotoVakit.resimler.remove(it) }
                FotoVakit.resimler[anahtar] = SoftReference(s)
            }
            Handler(Looper.getMainLooper()).post {
                if (istenen != anahtar) return@post
                if (s == null) { if (++deneme < 3) { istenen = ""; hazirVeri = null }; return@post }
                val ilk = sonuc == null
                sonuc = s
                if (ilk) {
                    anim?.cancel(); belirme = 0f
                    anim = ValueAnimator.ofFloat(0f, 1f).apply { duration = 180; addUpdateListener { belirme = it.animatedValue as Float; invalidate() }; start() }
                } else invalidate()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); hazirVeri = null; hazirla() }
    override fun onDetachedFromWindow() { anim?.cancel(); belirme = 1f; super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val en = kartEn.toFloat(); val sol = (width - en) / 2; val boy = height.toFloat()
        val s = sonuc
        if (s == null || belirme < 1f) {
            val p = WidgetCizim.PAY * yog; val r = 26f * (en / yog - 2 * WidgetCizim.PAY) / tasarim.en * yog
            c.drawRoundRect(sol + p, p, sol + en - p, boy - p, r, r, zemin)
        }
        if (s == null) return
        resimBoya.alpha = (belirme * 255).toInt()
        c.drawBitmap(s.resim, null, RectF(sol, 0f, sol + en, boy), resimBoya)
        if (buyuk.isEmpty()) return
        val y = s.sayac
        yazi.setShadowLayer(3f * yog, 0f, 1f * yog, 0x73000000)
        yazi.color = if (uyari) Color.parseColor("#FFD866") else y.s.renk
        yazi.textSize = if (buyuk.length > 4) y.boy * .82f else y.boy
        c.drawText(buyuk, sol + y.x, y.y, yazi)
        if (kucuk.isNotEmpty()) {
            val g = yazi.measureText(buyuk)
            yazi.textSize = y.boy * .5f
            c.drawText(kucuk, sol + y.x + g + y.boy * .02f, y.y, yazi)
        }
    }
}
