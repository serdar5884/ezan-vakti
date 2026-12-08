package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hava durumu sayfasının arkasında hareketli efekt:
 * kar yağışı, yağmur, şimşek, dolu, güneş ışınları, sürüklenen bulutlar, sis ve rüzgâr.
 * MGM hadise koduna göre seçilir; sayfa kapanınca kendiliğinden durur.
 */
class HavaEfekt(ctx: Context, kod: String) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val k = kod.uppercase()

    private val kar = k in setOf("HK", "HKY", "K", "YKY", "KKY", "KR")
    private val yagmur = k in setOf("HY", "Y", "HSY", "SY", "MSY", "KY", "KSY", "GSY", "KGY", "KKY", "KR")
    private val kuvvetli = k in setOf("KY", "KSY", "KGY", "SY", "MSY")
    private val simsek = k in setOf("GSY", "KGY")
    private val dolu = k == "DY"
    private val gunes = k in setOf("A", "GKR", "AB", "PB")
    private val bulutSayi = when (k) { "AB" -> 2; "PB" -> 4; "CB" -> 6; "A", "GKR" -> 0; "S" -> 0; else -> if (yagmur || kar || simsek) 5 else 3 }
    private val sis = k == "S"
    private val ruzgar = k == "R"

    private class Tane(var x: Float, var y: Float, var hiz: Float, var boy: Float, var faz: Float, var alfa: Int)

    private var taneler = ArrayList<Tane>()
    private var damlalar = ArrayList<Tane>()
    private var bulutlar = ArrayList<Tane>()
    private var cizgiler = ArrayList<Tane>()

    private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    private val parilti = Paint(Paint.ANTI_ALIAS_FLAG)
    private val isin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }

    private var son = 0L
    private var zaman = 0f
    private var flas = 0f
    private var sonrakiSimsek = 2.5f
    private var ikinciFlas = -1f

    init { isClickable = false; isFocusable = false }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val r = Random(42)
        val W = w.toFloat(); val H = h.toFloat()
        taneler = ArrayList(); damlalar = ArrayList(); bulutlar = ArrayList(); cizgiler = ArrayList()
        if (kar) repeat(if (yagmur) 45 else if (k == "YKY") 140 else 90) {
            taneler.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (25 + r.nextFloat() * 55) * d, (1.4f + r.nextFloat() * 2.6f) * d, r.nextFloat() * 6.28f, 120 + r.nextInt(130)))
        }
        if (dolu) repeat(70) {
            taneler.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (420 + r.nextFloat() * 260) * d, (1.6f + r.nextFloat() * 1.4f) * d, 0f, 170 + r.nextInt(80)))
        }
        if (yagmur) repeat(if (kuvvetli) 160 else if (kar) 50 else 95) {
            damlalar.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (850 + r.nextFloat() * 450) * d, (14 + r.nextFloat() * 16) * d, 0f, 70 + r.nextInt(90)))
        }
        repeat(bulutSayi) { i ->
            bulutlar.add(Tane(r.nextFloat() * W, (20 + r.nextFloat() * 0.55f * H / d) * d, (6 + r.nextFloat() * 14) * d, (60 + r.nextFloat() * 70) * d, r.nextFloat(), 18 + r.nextInt(22) + if (simsek) 10 else 0))
        }
        if (sis) repeat(7) { i ->
            cizgiler.add(Tane(r.nextFloat() * W, H * (0.1f + i * 0.13f), (10 + r.nextFloat() * 12) * d, (180 + r.nextFloat() * 160) * d, 0f, 26 + r.nextInt(20)))
        }
        if (ruzgar) repeat(28) {
            cizgiler.add(Tane(r.nextFloat() * W, r.nextFloat() * H, (380 + r.nextFloat() * 300) * d, (40 + r.nextFloat() * 70) * d, r.nextFloat() * 6.28f, 40 + r.nextInt(50)))
        }
        if (gunes) {
            val cx = W * 0.85f; val cy = H * 0.06f
            parilti.shader = RadialGradient(cx, cy, 260 * d, intArrayOf(0x66FFE9A8, 0x22FFE9A8, 0), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        }
    }

    override fun onDraw(c: Canvas) {
        val simdi = System.nanoTime()
        val dt = if (son == 0L) 0f else ((simdi - son) / 1e9f).coerceAtMost(0.05f)
        son = simdi; zaman += dt
        val W = width.toFloat(); val H = height.toFloat()

        // Güneş: köşede parıltı ve yavaşça dönen ışınlar
        if (gunes) {
            val cx = W * 0.85f; val cy = H * 0.06f
            c.drawCircle(cx, cy, 260 * d, parilti)
            val n = 12; val don = zaman * 0.08f
            isin.strokeWidth = 3 * d
            for (i in 0 until n) {
                val a = don + i * (2 * PI.toFloat() / n)
                val nab = 0.5f + 0.5f * sin(zaman * 1.3f + i)
                isin.alpha = (25 + 30 * nab).toInt()
                val r1 = 70 * d; val r2 = (150 + 40 * nab) * d
                c.drawLine(cx + cos(a) * r1, cy + sin(a) * r1, cx + cos(a) * r2, cy + sin(a) * r2, isin)
            }
        }

        // Bulutlar: üst üste daireler, yatay sürüklenir
        for (b in bulutlar) {
            b.x += b.hiz * dt
            if (b.x - b.boy * 1.6f > W) b.x = -b.boy * 1.6f
            boya.alpha = b.alfa
            val r = b.boy * 0.5f
            c.drawCircle(b.x, b.y, r, boya)
            c.drawCircle(b.x - r * 0.9f, b.y + r * 0.25f, r * 0.7f, boya)
            c.drawCircle(b.x + r * 0.95f, b.y + r * 0.2f, r * 0.75f, boya)
            c.drawCircle(b.x + r * 0.3f, b.y - r * 0.45f, r * 0.65f, boya)
        }

        // Sis bantları
        if (sis) for (s in cizgiler) {
            s.x += s.hiz * dt
            if (s.x - s.boy > W) s.x = -s.boy
            boya.alpha = s.alfa
            c.drawRoundRect(s.x - s.boy, s.y, s.x + s.boy, s.y + 34 * d, 17 * d, 17 * d, boya)
        }

        // Rüzgâr çizgileri
        if (ruzgar) {
            cizgi.strokeWidth = 1.6f * d
            for (s in cizgiler) {
                s.x += s.hiz * dt
                if (s.x - s.boy > W) { s.x = -s.boy; s.y = Random.nextFloat() * H }
                cizgi.alpha = s.alfa
                val dalga = sin(zaman * 3 + s.faz) * 6 * d
                c.drawLine(s.x - s.boy, s.y + dalga, s.x, s.y - dalga * 0.3f, cizgi)
            }
        }

        // Yağmur: hafif eğik çizgiler
        if (damlalar.isNotEmpty()) {
            cizgi.strokeWidth = 1.5f * d
            val egim = 0.18f
            for (t in damlalar) {
                t.y += t.hiz * dt; t.x += t.hiz * egim * dt
                if (t.y - t.boy > H) { t.y = -t.boy - Random.nextFloat() * 60 * d; t.x = Random.nextFloat() * (W + 100 * d) - 100 * d }
                if (t.x > W + 20 * d) t.x -= W + 40 * d
                cizgi.alpha = t.alfa
                c.drawLine(t.x, t.y, t.x - t.boy * egim, t.y - t.boy, cizgi)
            }
        }

        // Kar ve dolu: salınarak düşen taneler
        for (t in taneler) {
            t.y += t.hiz * dt
            if (kar) t.x += sin(zaman * 1.2f + t.faz) * 18 * d * dt
            if (t.y - t.boy > H) { t.y = -t.boy * 2; t.x = Random.nextFloat() * W }
            if (t.x < -10 * d) t.x += W + 20 * d else if (t.x > W + 10 * d) t.x -= W + 20 * d
            boya.alpha = t.alfa
            c.drawCircle(t.x, t.y, t.boy, boya)
        }

        // Şimşek: arada bir çift flaş
        if (simsek) {
            sonrakiSimsek -= dt
            if (sonrakiSimsek <= 0f) { flas = 1f; ikinciFlas = 0.18f; sonrakiSimsek = 4f + Random.nextFloat() * 6f }
            if (ikinciFlas > 0f) { ikinciFlas -= dt; if (ikinciFlas <= 0f) flas = 0.8f }
            if (flas > 0f) {
                boya.alpha = (flas * 110).toInt()
                c.drawRect(0f, 0f, W, H, boya)
                flas = (flas - dt * 4.5f).coerceAtLeast(0f)
            }
        }

        if (isAttachedToWindow && visibility == VISIBLE) postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); son = 0L; postInvalidateOnAnimation() }
}
