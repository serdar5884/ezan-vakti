package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hava durumu sayfasının zemini ve hareketli efekti.
 *
 * Üstte havaya ve gündüz/geceye göre gökyüzü rengi, altta seçili temanın zemin renkleri:
 * böylece sayfa hem havayı gösterir hem de uygulamanın temasıyla bütünleşir.
 * Efektler: güneş, hilal ve yıldızlar (açık gece), yumuşak bulutlar, yağmur, sağanak,
 * şimşek, kar, dolu, sis ve rüzgâr. Rüzgâr hızlıysa yağmur eğilir, rüzgâr çizgileri belirir.
 * Sayfa kapanınca ya da ekran görünmez olunca kendiliğinden durur; "animasyonları kaldır"
 * ayarı açıksa tek kare çizilir.
 */
class HavaEfekt(
    ctx: Context,
    kod: String,
    private val gece: Boolean,
    ruzgarKmh: Int?,
    private val tema: Tema,
    private val hareketli: Boolean = true
) : View(ctx) {

    companion object {
        /** Gökyüzü renkleri (üst, alt). Üstteki yazılar beyaz olduğundan hepsi beyaz yazıyı taşıyacak koyulukta. */
        fun gok(kod: String, gece: Boolean): IntArray {
            val k = kod.uppercase()
            fun c(a: String, b: String) = intArrayOf(Color.parseColor(a), Color.parseColor(b))
            return if (!gece) when (k) {
                "A", "GKR" -> c("#3F8FD8", "#8CC4EC")                               // açık: gök mavisi
                "AB" -> c("#4A8DCB", "#97C1E4")                                      // az bulutlu
                "PB" -> c("#5F87AE", "#A3BCD4")                                      // parçalı bulutlu
                "CB" -> c("#6E7E8F", "#A9B4BF")                                      // çok bulutlu: gri
                "HY", "Y", "HSY", "SY", "MSY" -> c("#4A6075", "#8496A6")             // yağmurlu
                "KY", "KSY" -> c("#33465A", "#66798A")                               // kuvvetli yağmur
                "GSY", "KGY" -> c("#3B3460", "#6A6190")                              // gök gürültülü: mor-lacivert
                "HK", "HKY", "K", "YKY", "KKY", "KR" -> c("#7F9BB6", "#BFD0DF")      // kar: buz mavisi
                "DY" -> c("#6F8496", "#AAB8C4")                                      // dolu
                "S" -> c("#8995A0", "#C0C8CF")                                       // sis
                "R" -> c("#4F8189", "#9DC0C2")                                       // rüzgâr: turkuaz
                else -> c("#6E7E8F", "#A9B4BF")
            } else when (k) {
                "A", "GKR" -> c("#0A1533", "#2A3D70")                                // açık gece: lacivert
                "AB", "PB" -> c("#111B38", "#34456F")
                "CB" -> c("#1D2532", "#434E5F")
                "HY", "Y", "HSY", "SY", "MSY", "KY", "KSY" -> c("#152130", "#35455A")
                "GSY", "KGY" -> c("#17122C", "#3A2D60")
                "HK", "HKY", "K", "YKY", "KKY", "KR", "DY" -> c("#22324A", "#4F6580")
                "S" -> c("#2A3138", "#58626B")
                "R" -> c("#10303A", "#2F565E")
                else -> c("#1D2532", "#434E5F")
            }
        }
    }

    private val d = ctx.resources.displayMetrics.density
    private val k = kod.uppercase()

    private val kar = k in setOf("HK", "HKY", "K", "YKY", "KKY", "KR")
    private val yagmur = k in setOf("HY", "Y", "HSY", "SY", "MSY", "KY", "KSY", "GSY", "KGY", "KKY", "KR")
    private val kuvvetli = k in setOf("KY", "KSY", "KGY", "SY", "MSY")
    private val simsek = k in setOf("GSY", "KGY")
    private val dolu = k == "DY"
    private val acik = k in setOf("A", "GKR", "AB", "PB")
    private val gunes = acik && !gece
    private val hilal = acik && gece
    private val sis = k == "S"
    /** 0..1: rüzgârın gücü. MGM "R" kodu ya da 30 km/s üstü rüzgâr, rüzgâr çizgilerini açar. */
    private val ruzgarGuc = maxOf(if (k == "R") 0.6f else 0f, ((ruzgarKmh ?: 0) - 15) / 45f).coerceIn(0f, 1f)
    private val ruzgar = ruzgarGuc >= 0.3f
    private val bulutSayi = when (k) {
        "AB" -> 2; "PB" -> 3; "CB" -> 5; "A", "GKR", "S" -> 0; "R" -> 2
        else -> if (yagmur || kar || simsek || dolu) 4 else 3
    }
    /** Yağışlı havada bulutlar griye çalar, gece daha da koyulaşır */
    private val bulutTon: Int? = when {
        gece -> Color.parseColor("#8E9AAD")
        simsek || kuvvetli -> Color.parseColor("#AEB6C0")
        yagmur || dolu -> Color.parseColor("#CDD3DA")
        else -> null
    }

    private class Tane(var x: Float, var y: Float, var hiz: Float, var boy: Float, var faz: Float, var alfa: Int, var tur: Int = 0)

    private var taneler = ArrayList<Tane>()
    private var damlalar = ArrayList<Tane>()
    private var bulutlar = ArrayList<Tane>()
    private var sisler = ArrayList<Tane>()
    private var cizgiler = ArrayList<Tane>()
    private var yildizlar = ArrayList<Tane>()
    private val bulutResim = ArrayList<Bitmap>()
    private var sisResim: Bitmap? = null

    private val zemin = Paint()
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val gunesBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF6D8") }
    private val resimBoya = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        bulutTon?.let { colorFilter = PorterDuffColorFilter(it, PorterDuff.Mode.MULTIPLY) }
    }
    private val sisBoya = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }
    private val parilti = Paint(Paint.ANTI_ALIAS_FLAG)
    private val isin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    private val ayBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF3D2") }
    private val simsekBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val yol = Path()
    private var ayYolu: Path? = null
    private val dikdortgen = RectF()

    private var son = 0L
    private var zaman = 0f
    private var flas = 0f
    private var sonrakiSimsek = 2.5f
    private var ikinciFlas = -1f
    private var yildirim: FloatArray? = null
    /** Gökyüzü bölgesinin bittiği yükseklik; açık temalarda efektler burada solar */
    private var gokSon = 0f

    init { isClickable = false; isFocusable = false }

    /** Yumuşak kenarlı bulut: üst üste binen, kenarları solan pufların toplamı */
    private fun bulutCiz(r: Random, gen: Int): Bitmap {
        val yuk = (gen * 0.56f).toInt().coerceAtLeast(8)
        val b = Bitmap.createBitmap(gen, yuk, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val n = 6 + r.nextInt(3)
        for (i in 0 until n) {
            val t = (i + 0.5f) / n
            val cx = gen * (0.16f + 0.68f * t) + (r.nextFloat() - 0.5f) * gen * 0.06f
            val tepe = sin(t * PI.toFloat())                          // ortada daha yüksek ve büyük
            val rr = gen * (0.13f + 0.13f * tepe + r.nextFloat() * 0.04f)
            val cy = yuk * 0.68f - tepe * yuk * 0.2f
            p.shader = RadialGradient(cx, cy, rr, intArrayOf(Color.argb(210, 255, 255, 255), Color.argb(150, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, rr, p)
        }
        // Tabanı düzleyen yassı gövde
        p.shader = RadialGradient(gen / 2f, yuk * 0.72f, gen * 0.42f, intArrayOf(Color.argb(170, 255, 255, 255), Color.argb(0, 255, 255, 255)),
            floatArrayOf(0.35f, 1f), Shader.TileMode.CLAMP)
        c.save(); c.scale(1f, 0.38f, gen / 2f, yuk * 0.72f)
        c.drawCircle(gen / 2f, yuk * 0.72f, gen * 0.42f, p)
        c.restore()
        return b
    }

    private fun sisCiz(): Bitmap {
        val g = 256; val h = 64
        val b = Bitmap.createBitmap(g, h, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(g / 2f, g / 2f, g / 2f, intArrayOf(Color.argb(200, 255, 255, 255), Color.argb(0, 255, 255, 255)), null, Shader.TileMode.CLAMP)
        }
        val c = Canvas(b)
        c.scale(1f, h.toFloat() / g)
        c.drawCircle(g / 2f, g / 2f, g / 2f, p)
        return b
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (w <= 0 || h <= 0) return
        val r = Random(42)
        val W = w.toFloat(); val H = h.toFloat()
        gokSon = minOf(H * 0.62f, 520 * d)

        // Zemin: gökyüzü → temanın kendi zemin renkleri
        val g = gok(k, gece)
        val bitis = (gokSon / H).coerceIn(0.3f, 0.8f)
        zemin.shader = LinearGradient(0f, 0f, 0f, H, intArrayOf(g[0], g[1], tema.orta, tema.alt),
            floatArrayOf(0f, bitis * 0.62f, bitis + 0.08f, 1f), Shader.TileMode.CLAMP)

        taneler = ArrayList(); damlalar = ArrayList(); bulutlar = ArrayList(); sisler = ArrayList(); cizgiler = ArrayList(); yildizlar = ArrayList()
        bulutResim.forEach { it.recycle() }; bulutResim.clear()
        sisResim?.recycle(); sisResim = null

        if (kar) repeat(if (yagmur) 45 else if (k == "YKY") 140 else 90) {
            val boy = (1.4f + r.nextFloat() * 2.6f) * d
            taneler.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (18 + boy / d * 14 + r.nextFloat() * 20) * d, boy, r.nextFloat() * 6.28f, 140 + r.nextInt(115)))
        }
        if (dolu) repeat(70) {
            taneler.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (420 + r.nextFloat() * 260) * d, (1.6f + r.nextFloat() * 1.4f) * d, 0f, 170 + r.nextInt(80)))
        }
        if (yagmur) repeat(if (kuvvetli) 150 else if (kar) 50 else 90) {
            damlalar.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (850 + r.nextFloat() * 450) * d, (14 + r.nextFloat() * 16) * d, 0f, 80 + r.nextInt(90)))
        }
        if (bulutSayi > 0) {
            // Üç ayrı biçim yeter; bulutlar bunları farklı boy ve saydamlıkta kullanır (bellek dostu)
            val gen = (150 * d).toInt().coerceIn(120, 360)
            repeat(3) { bulutResim.add(bulutCiz(r, gen)) }
            repeat(bulutSayi) { i ->
                val boy = (170 + r.nextFloat() * 130) * d
                val alfa = when { k == "AB" || k == "PB" || k == "R" -> 215; k == "CB" -> 185; else -> 200 } - r.nextInt(40)
                bulutlar.add(Tane(r.nextFloat() * (W + boy) - boy, (r.nextFloat() * 0.3f * gokSon) - 20 * d,
                    (5 + r.nextFloat() * 10 + ruzgarGuc * 30) * d, boy, 0f, alfa, i % 3))
            }
        }
        if (sis) {
            sisResim = sisCiz()
            repeat(8) { i ->
                sisler.add(Tane(r.nextFloat() * W, gokSon * (0.08f + i * 0.13f), (8 + r.nextFloat() * 12) * d * (if (i % 2 == 0) 1 else -1),
                    (260 + r.nextFloat() * 220) * d, 0f, 90 + r.nextInt(70)))
            }
        }
        if (ruzgar) repeat((10 + 24 * ruzgarGuc).toInt()) {
            cizgiler.add(Tane(r.nextFloat() * W, r.nextFloat() * gokSon, (380 + r.nextFloat() * 300) * d, (40 + r.nextFloat() * 70) * d, r.nextFloat() * 6.28f, 50 + r.nextInt(60)))
        }
        if (hilal) repeat(60) {
            yildizlar.add(Tane(r.nextFloat() * W, r.nextFloat() * gokSon * 0.85f, 0.6f + r.nextFloat() * 1.6f, (0.7f + r.nextFloat() * 1.2f) * d, r.nextFloat() * 6.28f, 120 + r.nextInt(135)))
        }

        val cx = W * 0.82f; val cy = 118 * d
        if (gunes) {
            parilti.shader = RadialGradient(cx, cy, 260 * d, intArrayOf(0x88FFE9A8.toInt(), 0x30FFE9A8, 0), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        }
        if (hilal) {
            val R = 30 * d
            parilti.shader = RadialGradient(cx, cy, R * 4.5f, intArrayOf(0x55FFF1C8, 0x18FFF1C8, 0), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            ayYolu = Path().apply {
                addCircle(cx, cy, R, Path.Direction.CW)
                op(Path().apply { addCircle(cx + R * 0.45f, cy - R * 0.2f, R * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            }
        }
    }

    /** Açık temalarda efektler gökyüzünde kalır, temanın açık zeminine doğru solar */
    private fun sol(y: Float): Float =
        if (tema.koyu) 1f else ((gokSon + 40 * d - y) / (160 * d)).coerceIn(0f, 1f)

    override fun onDraw(c: Canvas) {
        val simdi = System.nanoTime()
        val dt = if (son == 0L || !hareketli) 0f else ((simdi - son) / 1e9f).coerceAtMost(0.05f)
        son = simdi; zaman += dt
        val W = width.toFloat(); val H = height.toFloat()
        c.drawRect(0f, 0f, W, H, zemin)
        val cx = W * 0.82f; val cy = 118 * d

        // Açık gece: göz kırpan yıldızlar ve hilal
        for (s in yildizlar) {
            boya.alpha = (s.alfa * (0.55f + 0.45f * sin(zaman * s.hiz * 2.2f + s.faz))).toInt().coerceIn(0, 255)
            c.drawCircle(s.x, s.y, s.boy, boya)
        }
        if (hilal) {
            c.drawCircle(cx, cy, 30 * d * 4.5f, parilti)
            ayYolu?.let { c.drawPath(it, ayBoya) }
        }

        // Güneş: parıltı, yuvarlak çekirdek ve yavaşça dönen ışınlar
        if (gunes) {
            c.drawCircle(cx, cy, 260 * d, parilti)
            c.drawCircle(cx, cy, 34 * d, gunesBoya)
            val n = 12; val don = zaman * 0.08f
            isin.strokeWidth = 3 * d
            for (i in 0 until n) {
                val a = don + i * (2 * PI.toFloat() / n)
                val nab = 0.5f + 0.5f * sin(zaman * 1.3f + i)
                isin.alpha = (40 + 40 * nab).toInt()
                val r1 = 48 * d; val r2 = (110 + 40 * nab) * d
                c.drawLine(cx + cos(a) * r1, cy + sin(a) * r1, cx + cos(a) * r2, cy + sin(a) * r2, isin)
            }
        }

        // Bulutlar: yumuşak kenarlı, yatay sürüklenir
        for (b in bulutlar) {
            b.x += b.hiz * dt
            if (b.x > W) b.x = -b.boy - Random.nextFloat() * 60 * d
            val resim = bulutResim.getOrNull(b.tur) ?: continue
            resimBoya.alpha = (b.alfa * sol(b.y)).toInt()
            dikdortgen.set(b.x, b.y, b.x + b.boy, b.y + b.boy * 0.56f)
            c.drawBitmap(resim, null, dikdortgen, resimBoya)
        }

        // Sis bantları: iki yöne ağır ağır kayar
        sisResim?.let { sr ->
            for (s in sisler) {
                s.x += s.hiz * dt
                if (s.hiz > 0 && s.x - s.boy / 2 > W) s.x = -s.boy / 2
                if (s.hiz < 0 && s.x + s.boy / 2 < 0) s.x = W + s.boy / 2
                sisBoya.alpha = (s.alfa * sol(s.y)).toInt()
                dikdortgen.set(s.x - s.boy / 2, s.y - 26 * d, s.x + s.boy / 2, s.y + 26 * d)
                c.drawBitmap(sr, null, dikdortgen, sisBoya)
            }
        }

        // Rüzgâr: dalgalanan ince çizgiler
        if (ruzgar) {
            cizgi.strokeWidth = 1.6f * d
            for (s in cizgiler) {
                s.x += s.hiz * dt
                if (s.x - s.boy > W) { s.x = -s.boy; s.y = Random.nextFloat() * gokSon }
                cizgi.alpha = (s.alfa * sol(s.y)).toInt()
                val dalga = sin(zaman * 3 + s.faz) * 6 * d
                yol.reset(); yol.moveTo(s.x - s.boy, s.y + dalga)
                yol.quadTo(s.x - s.boy * 0.5f, s.y - dalga, s.x, s.y + dalga * 0.3f)
                c.drawPath(yol, cizgi)
            }
        }

        // Yağmur: rüzgâra göre eğilen çizgiler
        if (damlalar.isNotEmpty()) {
            cizgi.strokeWidth = (if (kuvvetli) 1.7f else 1.4f) * d
            val egim = 0.14f + 0.36f * ruzgarGuc
            for (t in damlalar) {
                t.y += t.hiz * dt; t.x += t.hiz * egim * dt
                if (t.y - t.boy > H) { t.y = -t.boy - Random.nextFloat() * 60 * d; t.x = Random.nextFloat() * (W + 100 * d) - 100 * d }
                if (t.x > W + 20 * d) t.x -= W + 40 * d
                val a = (t.alfa * sol(t.y)).toInt(); if (a <= 0) continue
                cizgi.alpha = a
                c.drawLine(t.x, t.y, t.x - t.boy * egim, t.y - t.boy, cizgi)
            }
        }

        // Kar ve dolu: salınarak düşen taneler (büyük taneler daha hızlı, önde gibi)
        for (t in taneler) {
            t.y += t.hiz * dt
            if (kar) t.x += (sin(zaman * 1.2f + t.faz) * 18 + ruzgarGuc * 60) * d * dt
            if (t.y - t.boy > H) { t.y = -t.boy * 2; t.x = Random.nextFloat() * W }
            if (t.x < -10 * d) t.x += W + 20 * d else if (t.x > W + 10 * d) t.x -= W + 20 * d
            val a = (t.alfa * sol(t.y)).toInt(); if (a <= 0) continue
            boya.alpha = a
            c.drawCircle(t.x, t.y, t.boy, boya)
        }

        // Şimşek: arada bir çift flaş ve kısa süre görünen yıldırım
        if (simsek && hareketli) {
            sonrakiSimsek -= dt
            if (sonrakiSimsek <= 0f) {
                flas = 1f; ikinciFlas = 0.18f; sonrakiSimsek = 4f + Random.nextFloat() * 6f
                val n = 9; var x = W * (0.15f + Random.nextFloat() * 0.7f); var y = 0f
                val noktalar = FloatArray(n * 2)
                for (i in 0 until n) { noktalar[i * 2] = x; noktalar[i * 2 + 1] = y; x += (Random.nextFloat() - 0.5f) * 46 * d; y += gokSon * 0.6f / (n - 1) }
                yildirim = noktalar
            }
            if (ikinciFlas > 0f) { ikinciFlas -= dt; if (ikinciFlas <= 0f) flas = 0.8f }
            if (flas > 0f) {
                yildirim?.let { n ->
                    yol.reset(); yol.moveTo(n[0], n[1])
                    for (i in 1 until n.size / 2) yol.lineTo(n[i * 2], n[i * 2 + 1])
                    simsekBoya.strokeWidth = 7 * d; simsekBoya.alpha = (flas * 70).toInt(); c.drawPath(yol, simsekBoya)
                    simsekBoya.strokeWidth = 2.2f * d; simsekBoya.alpha = (flas * 255).toInt(); c.drawPath(yol, simsekBoya)
                }
                boya.alpha = (flas * 90).toInt()
                c.drawRect(0f, 0f, W, H, boya)
                flas = (flas - dt * 4.5f).coerceAtLeast(0f)
            }
        }

        if (hareketli && isAttachedToWindow && windowVisibility == VISIBLE) postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); son = 0L; postInvalidateOnAnimation() }

    override fun onWindowVisibilityChanged(v: Int) {
        super.onWindowVisibilityChanged(v)
        // Ekran yeniden görününce animasyon kaldığı yerden sürer (arada geçen süre atlanır)
        if (v == VISIBLE) { son = 0L; postInvalidateOnAnimation() }
    }
}
