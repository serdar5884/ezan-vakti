package com.serdar.ezanvakti

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Geri sayım halkası: geçen süre kadar dolan halka, ucunda güneş/ay. */
class HalkaView(ctx: Context, private val t: Tema) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var gece = false
    private val d = ctx.resources.displayMetrics.density
    private val arka = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 7 * d
        color = if (t.koyu) Color.parseColor("#26FFFFFF") else Color.parseColor("#1F000000")
    }
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 7 * d; strokeCap = Paint.Cap.ROUND
    }
    private val gunes = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hale = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 16 * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rect, 0f, 360f, false, arka)
        on.shader = SweepGradient(cx, cy, intArrayOf(t.vurgu and 0x55FFFFFF, t.vurgu, t.vurgu), floatArrayOf(0f, 0.6f, 1f))
            .also { val m = Matrix(); m.setRotate(-90f, cx, cy); it.setLocalMatrix(m) }
        c.drawArc(rect, -90f, 360f * oran, false, on)
        val aci = Math.toRadians((-90.0 + 360.0 * oran))
        val gx = cx + r * cos(aci).toFloat(); val gy = cy + r * sin(aci).toFloat()
        val renk = if (gece) Color.parseColor("#F4F1DE") else Color.parseColor("#FFD86B")
        hale.shader = RadialGradient(gx, gy, 18 * d, intArrayOf(renk and 0x88FFFFFF.toInt(), 0), null, Shader.TileMode.CLAMP)
        c.drawCircle(gx, gy, 18 * d, hale)
        gunes.color = renk
        c.drawCircle(gx, gy, 10 * d, gunes)
    }
}

/** Zikirmatik halkası: dışta ilerlemeyi gösteren çentikler, içte tesbih taneleri. */
class ZikirHalka(ctx: Context, private val t: Tema) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val d = ctx.resources.displayMetrics.density
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeWidth = 3.2f * d }
    private val tane = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ic = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halka = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * d }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 4 * d
        val n = 72
        val dolu = (oran * n).toInt()
        val bos = if (t.koyu) Color.parseColor("#26FFFFFF") else Color.parseColor("#1F000000")
        for (i in 0 until n) {
            val a = Math.toRadians(-90.0 + i * 360.0 / n)
            val uz = if (i % 6 == 0) 14 * d else 10 * d
            cizgi.color = if (i < dolu) t.vurgu else bos
            c.drawLine(cx + (r - uz) * cos(a).toFloat(), cy + (r - uz) * sin(a).toFloat(),
                cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat(), cizgi)
        }
        // iç daire
        val ir = r - 26 * d
        ic.shader = RadialGradient(cx, cy, ir, intArrayOf(
            if (t.koyu) Color.parseColor("#26FFFFFF") else Color.WHITE,
            if (t.koyu) Color.parseColor("#0AFFFFFF") else Color.parseColor("#F4F1E8")), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, ir, ic)
        // tesbih taneleri
        val tr = ir - 8 * d
        val tn = 33
        for (i in 0 until tn) {
            val a = Math.toRadians(-90.0 + i * 360.0 / tn)
            tane.color = if (i < (oran * tn).toInt()) t.vurgu else (t.vurgu and 0x00FFFFFF) or 0x55000000
            c.drawCircle(cx + tr * cos(a).toFloat(), cy + tr * sin(a).toFloat(), 3.4f * d, tane)
        }
        halka.color = (t.vurgu and 0x00FFFFFF) or 0x99000000.toInt()
        c.drawCircle(cx, cy, tr - 9 * d, halka)
    }
}

/** Tema arka planı: gradyan, yıldızlar, hilal ve cami silüeti. */
class ArkaPlanView(ctx: Context, private val t: Tema) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val rnd = java.util.Random(7)
    private val yildizlar = List(40) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * 0.5f, 0.5f + rnd.nextFloat() * 1.0f, 0.2f + rnd.nextFloat() * 0.8f) }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // Not: gradyan, kalemin saydamlığıyla çarpılır; önceki çizimden kalan düşük alfa
        // arka planı saydam yapıyordu. Her çizimde tam opak başla.
        p.color = Color.BLACK
        p.alpha = 255
        p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(t.ust, t.orta, t.alt), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        if (t.koyu) {
            for (y in yildizlar) {
                p.color = Color.argb((y[3] * 45).toInt(), 255, 255, 255)
                c.drawCircle(y[0] * w, y[1] * h, y[2] * d, p)
            }
            // hilal
            val hx = w - 34 * d; val hy = h * 0.42f; val hr = 16 * d
            p.color = Color.argb(38, 246, 231, 176)
            val hilal = Path().apply {
                addCircle(hx, hy, hr, Path.Direction.CW)
                op(Path().apply { addCircle(hx + hr * 0.45f, hy - hr * 0.25f, hr * 0.85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            }
            c.drawPath(hilal, p)
        }
        // cami silüeti
        p.color = if (t.koyu) Color.argb(28, 0, 0, 0) else Color.argb(9, 0, 0, 0)
        val taban = h
        val sil = Path()
        val kubbeX = w * 0.5f; val kubbeR = w * 0.16f
        sil.moveTo(0f, taban)
        sil.lineTo(0f, taban - 40 * d)
        sil.lineTo(kubbeX - kubbeR * 2.2f, taban - 40 * d)
        sil.lineTo(kubbeX - kubbeR * 2.2f, taban - 60 * d)
        sil.quadTo(kubbeX - kubbeR * 1.6f, taban - 95 * d, kubbeX - kubbeR, taban - 60 * d)
        sil.lineTo(kubbeX - kubbeR, taban - 70 * d)
        sil.cubicTo(kubbeX - kubbeR, taban - 70 * d - kubbeR * 1.1f, kubbeX + kubbeR, taban - 70 * d - kubbeR * 1.1f, kubbeX + kubbeR, taban - 70 * d)
        sil.lineTo(kubbeX + kubbeR, taban - 60 * d)
        sil.quadTo(kubbeX + kubbeR * 1.6f, taban - 95 * d, kubbeX + kubbeR * 2.2f, taban - 60 * d)
        sil.lineTo(kubbeX + kubbeR * 2.2f, taban - 40 * d)
        sil.lineTo(w, taban - 40 * d)
        sil.lineTo(w, taban)
        sil.close()
        c.drawPath(sil, p)
        for (mx in floatArrayOf(kubbeX - kubbeR * 2.7f, kubbeX + kubbeR * 2.7f)) {
            c.drawRect(mx - 5 * d, taban - 170 * d, mx + 5 * d, taban - 40 * d, p)
            val uc = Path().apply { moveTo(mx - 6 * d, taban - 170 * d); lineTo(mx, taban - 200 * d); lineTo(mx + 6 * d, taban - 170 * d); close() }
            c.drawPath(uc, p)
            c.drawRect(mx - 8 * d, taban - 140 * d, mx + 8 * d, taban - 134 * d, p)
        }
    }
}

/** Kıble pusulası. */
class PusulaView(ctx: Context) : View(ctx) {
    var kuzey = 0f          // telefonun baktığı yön (derece)
        set(v) { field = v; invalidate() }
    var kible = 0f          // kıblenin kuzeye göre açısı
        set(v) { field = v; invalidate() }

    private val d = ctx.resources.displayMetrics.density
    private val kadran = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4F1E6") }
    private val cerceve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 6 * d; color = Color.parseColor("#C9A44C")
    }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B4A3C"); strokeWidth = 2 * d }
    private val harf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B4A3C"); textAlign = Paint.Align.CENTER; textSize = 20 * d; typeface = Typeface.DEFAULT_BOLD
    }
    private val kirmizi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C0392B") }
    private val igne = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B08D35") }
    private val kabe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B1B1B") }
    private val kabeSerit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C9A44C") }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 8 * d
        c.drawCircle(cx, cy, r, kadran)
        c.drawCircle(cx, cy, r, cerceve)
        c.save()
        c.rotate(-kuzey, cx, cy)
        for (i in 0 until 72) {
            val a = Math.toRadians(i * 5.0)
            val uz = if (i % 6 == 0) 16 * d else 8 * d
            c.drawLine(
                cx + (r - 6 * d) * sin(a).toFloat(), cy - (r - 6 * d) * cos(a).toFloat(),
                cx + (r - 6 * d - uz) * sin(a).toFloat(), cy - (r - 6 * d - uz) * cos(a).toFloat(), cizgi
            )
        }
        val yonler = arrayOf("K", "D", "G", "B")
        for (i in 0 until 4) {
            c.save(); c.rotate(i * 90f, cx, cy)
            c.drawText(yonler[i], cx, cy - r + 48 * d, if (i == 0) kirmizi.apply { textSize = 20 * d; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD } else harf)
            c.restore()
        }
        // kıble iğnesi
        c.rotate(kible, cx, cy)
        val p = Path()
        p.moveTo(cx, cy - r + 62 * d)
        p.lineTo(cx + 12 * d, cy)
        p.lineTo(cx, cy + 22 * d)
        p.lineTo(cx - 12 * d, cy)
        p.close()
        c.drawPath(p, igne)
        // Kâbe simgesi
        val ky = cy - r + 70 * d
        c.drawRect(cx - 14 * d, ky - 14 * d, cx + 14 * d, ky + 14 * d, kabe)
        c.drawRect(cx - 14 * d, ky - 7 * d, cx + 14 * d, ky - 3 * d, kabeSerit)
        c.restore()
        c.drawCircle(cx, cy, 7 * d, cizgi)
    }
}
