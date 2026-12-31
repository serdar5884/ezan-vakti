package com.serdar.ezanvakti

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Gerçekçi mushaf yaprağı: sayfa düz kaymaz, bir silindire sarılır gibi kıvrılarak döner.
 *
 * Mushafın sırtı sağdadır. Sonraki sayfaya geçerken yaprağın sol kenarı kalkar ve sağa devrilir, altından sonraki
 * sayfa açılır. Önceki sayfaya dönerken aynı yaprak sağdan geri gelip açık sayfanın üstüne serilir.
 *
 * Yazılar yeniden dizilmez: sayfanın ekrandaki görüntüsü bir ağa (drawBitmapMesh) giydirilip bükülür; bu yüzden harfler
 * ve ölçüler aynı kalır. Bütün çizim ekran kartında yapılır, her karede yalnız birkaç yüz nokta hesaplanır.
 */
@SuppressLint("ViewConstructor")
class SayfaKivrim(private val etkinlik: Activity, private val zemin: Int) : View(etkinlik) {
    companion object {
        private const val SUTUN = 48
        private const val SATIR = 10
        /** Dokunmadan (düğme, otomatik kaydırma) çevirme süresi */
        const val SURE_MS = 620L
        private const val EN_AZ_MS = 300L
        private const val DIK = (PI / 2).toFloat()
        private const val TAM = PI.toFloat()

        /** Düşük bellekli telefonda sayfa görüntüsü yarı bellekle tutulur */
        fun bicim(c: Context): Bitmap.Config {
            val am = c.getSystemService(android.app.ActivityManager::class.java)
            return if (am.isLowRamDevice || am.memoryClass < 192) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
    }

    /** Komşu sayfanın hazır görüntüsü: +1 sonraki, -1 önceki (yoksa boş kâğıt görünür) */
    var komsu: (Int) -> Bitmap? = { null }
    /** Şu an kıvrılan sayfa var mı (bitene kadar yeni dokunuş alınmaz) */
    var aktif = false; private set
    /** Çevirme bitince açılacak sayfanın görüntüsü: canlı sayfa hazırlanana kadar üstte durur */
    var sonGoruntu: Bitmap? = null; private set

    private val el = Handler(Looper.getMainLooper())
    private var yon = 1
    private var yaprak: Bitmap? = null      // kıvrılan yaprağın ön yüzü
    private var alt: Bitmap? = null         // altından çıkan sayfa (yalnız sonraki sayfaya geçerken)
    private var hazir = false               // yaprağın görüntüsü alındı mı
    private var p = 0f                      // 0: yaprak düz duruyor, 1: tamamen çevrilmiş
    private var egim = 0f                   // tutulan köşeye göre kıvrım çizgisinin eğimi (radyan)
    private var enCok = 1f                  // çevrilecek sayfa yoksa yaprak yalnız biraz kalkar
    private var jeton = 0
    private var bekleyen: (() -> Unit)? = null
    private var anim: ValueAnimator? = null

    private val on = FloatArray((SUTUN + 1) * (SATIR + 1) * 2)
    private val arka = FloatArray(on.size)
    private val onRenk = IntArray((SUTUN + 1) * (SATIR + 1))
    private val arkaRenk = IntArray(onRenk.size)
    private val boya = Paint(Paint.FILTER_BITMAP_FLAG)
    private val kagit = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { setPixel(0, 0, zemin or 0xFF000000.toInt()) }
    private val golge = Paint().apply { shader = LinearGradient(0f, 0f, 1f, 0f, intArrayOf(0x5C000000, 0x22000000, 0), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP) }
    private val isik = Paint().apply {
        val koyu = Color.luminance(zemin) < 0.3f
        shader = LinearGradient(0f, 0f, 1f, 0f, intArrayOf(0x00FFFFFF, if (koyu) 0x14FFFFFF else 0x30FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    }

    init { visibility = INVISIBLE; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Çevirmeyi başlatır. [y]: parmağın yeri, [izinli]: o yönde sayfa var mı */
    fun basla(yon: Int, y: Float, izinli: Boolean) {
        if (aktif || width == 0 || height == 0) return
        aktif = true; this.yon = yon; hazir = false; bekleyen = null; sonGoruntu = null
        val no = ++jeton
        enCok = if (izinli) 1f else 0.09f
        egim = -((y / height).coerceIn(0f, 1f) - 0.5f) * 2f * 0.15f
        p = if (yon > 0) 0f else 1f
        val k = if (izinli) komsu(yon) else null
        if (yon < 0) { yaprak = k; alt = null; basladi(); return }
        alt = k
        // Açık sayfanın ekrandaki görüntüsü (kaydırılmış yeriyle, harfi harfine)
        val yer = IntArray(2); getLocationInWindow(yer)
        val b = runCatching { Bitmap.createBitmap(width, height, bicim(etkinlik)) }.getOrNull()
        if (b == null) { yaprak = null; basladi(); return }
        runCatching {
            PixelCopy.request(etkinlik.window, Rect(yer[0], yer[1], yer[0] + width, yer[1] + height), b, { sonuc ->
                if (no == jeton && aktif) { yaprak = if (sonuc == PixelCopy.SUCCESS) b else null; basladi() }
            }, el)
        }.onFailure { yaprak = null; basladi() }
    }

    private fun basladi() {
        hazir = true; visibility = VISIBLE; invalidate()
        bekleyen?.let { bekleyen = null; it() }
    }

    /** Parmak [dx] kadar kaydı */
    fun surukle(dx: Float) {
        if (!aktif || anim != null) return
        val o = (dx * yon / width * 0.85f).coerceIn(0f, 1f)
        val q = if (enCok < 1f) enCok * (1f - 1f / (1f + 4f * o)) else o
        p = if (yon > 0) q else 1f - q
        invalidate()
    }

    /** Parmak kalktı: [gec] ise sayfa döner, değilse yerine yatar. [hiz]: parmağın yatay hızı (px/sn) */
    fun birak(gec: Boolean, hiz: Float, bitti: () -> Unit) {
        if (!aktif) return
        if (!hazir) { bekleyen = { birak(gec, hiz, bitti) }; return }
        val bas = p
        val son = if (gec == (yon > 0)) 1f else 0f
        val yol = son - bas
        val sure = (SURE_MS * abs(yol)).toLong().coerceIn(EN_AZ_MS, SURE_MS)
        // Yaprak parmağın hızıyla başlar, yumuşayarak durur (Hermite eğrisi); böylece bırakınca sıçrama olmaz
        var v = hiz / width * 0.85f * sure / 1000f
        v = if (yol >= 0) v.coerceIn(0f, 2.6f * yol) else v.coerceIn(2.6f * yol, 0f)
        val no = jeton
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = sure; interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedFraction; val t2 = t * t; val t3 = t2 * t
                p = bas + v * (t3 - 2 * t2 + t) + yol * (3 * t2 - 2 * t3)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) {
                    if (no != jeton) return
                    anim = null; p = son
                    if (gec) { sonGoruntu = if (yon > 0) alt ?: komsu(1) else yaprak ?: komsu(-1); bitti() }   // görüntü yeni sayfa kurulana kadar yerinde kalır
                    kapat()
                }
            })
            start()
        }
    }

    /** Dokunmadan çevirme (Sonraki / Önceki düğmesi, otomatik kaydırma) */
    fun cevir(yon: Int, bitti: () -> Unit) {
        if (aktif) return
        if (width == 0 || height == 0) { bitti(); return }
        basla(yon, height * 0.8f, true)
        birak(true, 0f, bitti)
    }

    /** Yeni bir komşu sayfa görüntüsü hazırlandı */
    fun komsuGeldi() { if (aktif) invalidate() }

    /** Çevirmeyi hemen bırakır, açık sayfa olduğu gibi kalır */
    fun iptal() { if (aktif) kapat() }

    private fun kapat() {
        jeton++; val a = anim; anim = null; a?.cancel()
        aktif = false; hazir = false; bekleyen = null; yaprak = null; alt = null
        visibility = INVISIBLE
    }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); if (aktif) kapat() }

    // ------------------------------------------------------------------ çizim

    /** Ön yüzün ışığı: kıvrıma yaklaştıkça hafif koyulaşır */
    private fun onIsik(t: Float): Float { val s = sin(t.coerceIn(0f, DIK)); return 1f - 0.26f * s * s }
    /** Arka yüzün ışığı: kıvrımın dibinde gölgeli, üste çıktıkça aydınlık */
    private fun arkaIsik(t: Float): Float {
        val o = ((t - DIK) / DIK).coerceIn(0f, 1f)
        return 0.66f + 0.32f * sin(o * DIK) - 0.03f * o
    }
    private fun gri(f: Float): Int { val g = (255 * f).toInt().coerceIn(0, 255); return Color.rgb(g, g, g) }

    override fun onDraw(c: Canvas) {
        if (!hazir) return
        // Komşu sayfa çevirme başladıktan sonra hazırlandıysa boş kâğıdın yerine hemen konur
        if (enCok == 1f) { if (yon > 0 && alt == null) alt = komsu(1) else if (yon < 0 && yaprak == null) yaprak = komsu(-1) }
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2; val cy = h / 2
        if (yon > 0) { val a = alt; if (a != null) c.drawBitmap(a, null, RectF(0f, 0f, w, h), boya) else c.drawColor(zemin or 0xFF000000.toInt()) }
        if (p >= 0.9995f) return
        if (p <= 0.0005f) { yaprak?.let { c.drawBitmap(it, null, RectF(0f, 0f, w, h), boya) } ?: c.drawColor(zemin or 0xFF000000.toInt()); return }

        val r = w * (0.07f + 0.10f * sin(p * TAM))           // kıvrımın yarıçapı: ortada en geniş
        val f = p * (w + r)                                  // kıvrım çizgisinin yeri
        val a = egim * (1f - p) * min(1f, p * 5f)            // başta ve sonda çizgi diktir
        val nx = cos(a); val ny = sin(a)
        val kamera = 4.5f * w

        var i = 0
        for (satir in 0..SATIR) {
            val y = h * satir / SATIR
            for (sutun in 0..SUTUN) {
                val x = w * sutun / SUTUN
                val s = -((x - f) * nx + (y - cy) * ny)      // kıvrım çizgisine uzaklık (+: kalkan taraf)
                val ux = x + s * nx; val uy = y + s * ny     // çizgideki izdüşüm
                val t = s / r
                // Ön yüz: düz kısım + dik duruma kadar kalkan kısım; fazlası kıvrımın sırtında toplanır
                var g: Float; var z: Float
                if (t <= 0f) { yaz(on, i, x, y, 0f, cx, cy, kamera) }
                else {
                    val q = min(t, DIK); g = -r * sin(q); z = r * (1 - cos(q))
                    yaz(on, i, ux + g * nx, uy + g * ny, z, cx, cy, kamera)
                }
                onRenk[i] = gri(onIsik(t))
                // Arka yüz: dik durumdan sonrası, sağa devrilen kısım
                val q = t.coerceAtLeast(DIK)
                if (q < TAM) { g = -r * sin(q); z = r * (1 - cos(q)) } else { g = (q - TAM) * r; z = 2 * r }
                yaz(arka, i, ux + g * nx, uy + g * ny, z, cx, cy, kamera)
                arkaRenk[i] = gri(arkaIsik(q))
                i++
            }
        }

        val guc = min(1f, min(p, 1f - p) * 7f)
        val acik = f / r                                     // serbest kenar silindirin neresinde
        val sirt = min(acik, DIK)
        // Alttaki sayfaya düşen gölge
        serit(c, f - r * sin(sirt), r * (1 - cos(sirt)), -r * 1.5f, a, cx, cy, kamera, golge, guc)
        // Ön yüz
        boya.alpha = 255
        c.drawBitmapMesh(yaprak ?: kagit, SUTUN, SATIR, on, 0, onRenk, 0, boya)
        serit(c, f - r * 0.62f, r * 0.2f, r * 0.75f, a, cx, cy, kamera, isik, guc)
        if (acik > DIK) {
            // Devrilen kısmın, altında kalan düz yaprağa gölgesi
            val kenar = if (acik < TAM) f - r * sin(acik) else f + (acik - TAM) * r
            serit(c, kenar - r * 0.3f, if (acik < TAM) r * (1 - cos(acik)) else 2 * r, r * 1.3f, a, cx, cy, kamera, golge, guc)
            // Arka yüz: kâğıt rengi, ön yazı çok hafif seçilir
            c.drawBitmapMesh(kagit, SUTUN, SATIR, arka, 0, arkaRenk, 0, boya)
            yaprak?.let { boya.alpha = 16; c.drawBitmapMesh(it, SUTUN, SATIR, arka, 0, null, 0, boya); boya.alpha = 255 }
        }
    }

    /** Noktayı hafif perspektifle yazar: kalkan yer göze yaklaşır */
    private fun yaz(d: FloatArray, i: Int, x: Float, y: Float, z: Float, cx: Float, cy: Float, kamera: Float) {
        val k = 1f + z / kamera
        d[i * 2] = cx + (x - cx) * k; d[i * 2 + 1] = cy + (y - cy) * k
    }

    /** Kıvrım çizgisine paralel yumuşak şerit: [en] eksi ise sola doğru */
    private fun serit(c: Canvas, x: Float, z: Float, en: Float, aci: Float, cx: Float, cy: Float, kamera: Float, b: Paint, guc: Float) {
        c.save()
        c.translate(cx + (x - cx) * (1f + z / kamera), cy)
        c.rotate(Math.toDegrees(aci.toDouble()).toFloat())
        c.scale(en, 1f)
        b.alpha = (255 * guc).toInt()
        c.drawRect(0f, -height * 1.2f, 1f, height * 1.2f, b)
        c.restore()
    }
}
