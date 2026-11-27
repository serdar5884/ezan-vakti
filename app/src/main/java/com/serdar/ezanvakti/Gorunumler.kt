package com.serdar.ezanvakti

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Vaktin ne kadarının geçtiğini gösteren halka; ortasında kıble oku. */
class HalkaView(ctx: Context) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val d = ctx.resources.displayMetrics.density
    private val arka = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 9 * d; color = Color.parseColor("#D9CFA8")
    }
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 9 * d; color = Color.parseColor("#B08D35")
        strokeCap = Paint.Cap.ROUND
    }
    private val ic = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val ok = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B4A3C"); style = Paint.Style.STROKE
        strokeWidth = 3.5f * d; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    private val yazi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B4A3C"); textAlign = Paint.Align.CENTER; textSize = 10 * d
        typeface = Typeface.DEFAULT_BOLD
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 6 * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rect, 0f, 360f, false, arka)
        c.drawArc(rect, -90f, 360f * oran, false, on)
        c.drawCircle(cx, cy, r - 9 * d, ic)
        // kıble oku
        val p = Path()
        val s = r * 0.32f
        p.moveTo(cx, cy - s - 4 * d)
        p.lineTo(cx + s * 0.7f, cy + s * 0.5f - 4 * d)
        p.lineTo(cx, cy + s * 0.1f - 4 * d)
        p.lineTo(cx - s * 0.7f, cy + s * 0.5f - 4 * d)
        p.close()
        c.drawPath(p, ok)
        c.drawText("KIBLE", cx, cy + s + 8 * d, yazi)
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
