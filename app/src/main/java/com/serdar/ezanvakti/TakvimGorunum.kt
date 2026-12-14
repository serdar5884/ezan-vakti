package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Ay evresi: 2000-01-06 18:14 UTC yeni ayından ortalama sinodik ay ile yaklaşık hesap. */
object AyEvresi {
    private const val SINODIK = 29.530588853
    private const val REFERANS = 10962.0 + 18.233 / 24.0 // epoch günü

    /** 0 = yeni ay, 0.5 = dolunay, 1'e doğru küçülen */
    fun oran(t: LocalDate): Double {
        val g = t.toEpochDay() + 0.75 - REFERANS // akşam saatine göre
        val y = ((g % SINODIK) + SINODIK) % SINODIK
        return y / SINODIK
    }

    fun ad(p: Double) = when {
        p < 0.034 || p >= 0.966 -> "Yeni Ay"
        p < 0.22 -> "Hilal"
        p < 0.28 -> "İlk Dördün"
        p < 0.47 -> "Şişkin Ay"
        p < 0.53 -> "Dolunay"
        p < 0.72 -> "Şişkin Ay"
        p < 0.78 -> "Son Dördün"
        else -> "Hilal"
    }

    /** Merkezi (cx, cy), yarıçapı r olan ayı p evresinde çizer: önce karanlık disk, sonra aydınlık kısım. */
    fun ciz(c: Canvas, cx: Float, cy: Float, r: Float, p: Double, karanlik: Int, aydinlik: Int, boya: Paint) {
        boya.style = Paint.Style.FILL; boya.shader = null
        boya.color = karanlik
        c.drawCircle(cx, cy, r, boya)
        val k = cos(2 * PI * p).toFloat() // 1 yeni ay, -1 dolunay
        if (k > 0.985f) return
        boya.color = aydinlik
        if (k < -0.985f) { c.drawCircle(cx, cy, r, boya); return }
        c.save()
        if (p > 0.5) c.scale(-1f, 1f, cx, cy) // küçülen ay: sol taraf aydınlık
        val yol = Path()
        yol.moveTo(cx, cy - r)
        yol.arcTo(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 180f, false)
        val rx = r * abs(k)
        yol.arcTo(RectF(cx - rx, cy - r, cx + rx, cy + r), 90f, if (k > 0) -180f else 180f, false)
        yol.close()
        c.drawPath(yol, boya)
        c.restore()
    }
}

/** Büyük ay çizimi (hafif hale ile) */
class AyView(ctx: Context, private val p: Double, private val karanlik: Int, private val aydinlik: Int) : View(ctx) {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val r = min(width, height) / 2f * 0.9f
        val cx = width / 2f; val cy = height / 2f
        boya.style = Paint.Style.FILL
        boya.color = (aydinlik and 0x00FFFFFF) or 0x14000000
        c.drawCircle(cx, cy, r * 1.1f, boya)
        AyEvresi.ciz(c, cx, cy, r, p, karanlik, aydinlik, boya)
        boya.style = Paint.Style.STROKE; boya.strokeWidth = r * 0.03f
        boya.color = (aydinlik and 0x00FFFFFF) or 0x40000000
        c.drawCircle(cx, cy, r, boya)
    }
}

/** Kahraman kartın arkasındaki süs: ince geometrik çizgiler ve yıldızlar */
class TakvimSusView(ctx: Context) : View(ctx) {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    private val yildizlar = listOf(0.08f to 0.12f, 0.34f to 0.07f, 0.71f to 0.06f, 0.93f to 0.2f, 0.27f to 0.52f, 0.56f to 0.18f, 0.88f to 0.62f, 0.62f to 0.47f)
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        boya.style = Paint.Style.STROKE; boya.strokeWidth = h * 0.004f + 1f
        boya.color = 0x16FFFFFF
        val cx = w * 0.72f; val cy = h * 0.22f; val s = h * 0.36f
        for (k in listOf(1f, 0.62f)) {
            val yol = Path()
            yol.moveTo(cx, cy - s * k); yol.lineTo(cx + s * k, cy); yol.lineTo(cx, cy + s * k); yol.lineTo(cx - s * k, cy); yol.close()
            c.drawPath(yol, boya)
            c.drawRect(cx - s * k * 0.72f, cy - s * k * 0.72f, cx + s * k * 0.72f, cy + s * k * 0.72f, boya)
        }
        boya.style = Paint.Style.FILL; boya.color = 0x66FFFFFF
        for ((x, y) in yildizlar) c.drawCircle(w * x, h * y, h * 0.006f + 1f, boya)
    }
}

/**
 * Hicrî ayın günleri boyunca evre noktaları. Bugün halkalı büyük ay, altında bugünden
 * sıradaki güne kadar noktalı çizgi ve yıldız.
 */
class EvreSeridiView(
    ctx: Context, private val evreler: List<Double>, private val bugun: Int, private val hedef: Int?,
    private val karanlik: Int, private val aydinlik: Int, private val altin: Int
) : View(ctx) {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = ctx.resources.displayMetrics.density
    override fun onDraw(c: Canvas) {
        val n = evreler.size
        if (n == 0) return
        val r = min(width / (n * 2.3f), 4.6f * d)
        val bas = r * 3f; val son = width - r * 3f
        fun x(i: Int) = if (n == 1) width / 2f else bas + (son - bas) * i / (n - 1)
        val y1 = height * 0.36f
        val y2 = height * 0.82f
        for (i in 0 until n) {
            if (i == bugun) continue
            val sol = if (i < bugun) 0x99 else 0xFF
            AyEvresi.ciz(c, x(i), y1, r, evreler[i], Color.argb(sol, Color.red(karanlik), Color.green(karanlik), Color.blue(karanlik)),
                (aydinlik and 0x00FFFFFF) or (sol shl 24), boya)
        }
        if (bugun in 0 until n) {
            val br = r * 1.75f
            AyEvresi.ciz(c, x(bugun), y1, br, evreler[bugun], karanlik, aydinlik, boya)
            boya.style = Paint.Style.STROKE; boya.strokeWidth = 1.6f * d; boya.color = altin
            c.drawCircle(x(bugun), y1, br + 2.6f * d, boya)
            // bugünden hedefe noktalı çizgi
            val hx = x(hedef?.coerceIn(0, n - 1) ?: (n - 1))
            boya.strokeWidth = 1.4f * d; boya.color = (altin and 0x00FFFFFF) or 0xCC000000.toInt()
            boya.pathEffect = DashPathEffect(floatArrayOf(1.6f * d, 3.2f * d), 0f)
            c.drawLine(x(bugun), y2, if (hedef == null) son + r * 2 else hx, y2, boya)
            boya.pathEffect = null
            boya.style = Paint.Style.FILL; boya.color = altin
            c.drawCircle(x(bugun), y2, 3.4f * d, boya)
            if (hedef != null) yildiz(c, hx, y2, 6.5f * d, altin)
        }
    }

    private fun yildiz(c: Canvas, cx: Float, cy: Float, r: Float, renk: Int) = Yildiz.ciz(c, cx, cy, r, renk, boya)
}

object Yildiz {
    fun ciz(c: Canvas, cx: Float, cy: Float, r: Float, renk: Int, boya: Paint) {
        val yol = Path()
        for (i in 0 until 10) {
            val a = -PI / 2 + i * PI / 5
            val rr = if (i % 2 == 0) r else r * 0.45f
            val x = cx + (rr * cos(a)).toFloat(); val y = cy + (rr * sin(a)).toFloat()
            if (i == 0) yol.moveTo(x, y) else yol.lineTo(x, y)
        }
        yol.close()
        boya.style = Paint.Style.FILL; boya.color = renk
        c.drawPath(yol, boya)
    }
}

/** Üç Aylar zaman çizelgesi: Recep, Şaban, Ramazan şeritleri ve kandiller. */
class UcAylarView(
    ctx: Context,
    private val ayBitisleri: List<Float>,      // Recep ve Şaban'ın bittiği oran (0..1)
    private val isaretler: List<Isaret>,
    private val bugun: Float?,                 // null: üç aylar henüz başlamadı
    private val renkler: Renkler,
    private val yaziTipi: Typeface?, private val kalinTip: Typeface?
) : View(ctx) {
    data class Isaret(val ad: String, val tarih: String, val oran: Float, val gecti: Boolean, val yildiz: Boolean)
    data class Renkler(val yazi: Int, val yazi2: Int, val serit: Int, val seritDolu: Int, val ramazan: Int, val altin: Int, val koyu: Int, val zemin: Int)

    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = ctx.resources.displayMetrics.density

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (92 * d).toInt())
    }

    override fun onDraw(c: Canvas) {
        val pad = 18f * d
        val bas = pad; val son = width - pad
        fun x(o: Float) = bas + (son - bas) * o.coerceIn(0f, 1f)
        val ay = listOf(0f) + ayBitisleri + listOf(1f)
        val adlar = listOf("Recep", "Şaban", "Ramazan")
        val ty = 30f * d
        val bosluk = 3f * d
        boya.textAlign = Paint.Align.CENTER
        for (i in 0 until 3) {
            val x1 = x(ay[i]) + (if (i > 0) bosluk else 0f); val x2 = x(ay[i + 1]) - (if (i < 2) bosluk else 0f)
            boya.style = Paint.Style.FILL; boya.strokeCap = Paint.Cap.ROUND
            boya.color = if (i == 2) renkler.ramazan else renkler.serit
            c.drawRoundRect(x1, ty - 4.5f * d, x2, ty + 4.5f * d, 4.5f * d, 4.5f * d, boya)
            // geçen kısım
            if (bugun != null && bugun > ay[i]) {
                val bx = min(x(bugun), x2)
                boya.color = if (i == 2) (renkler.altin and 0x00FFFFFF) or 0x99000000.toInt() else renkler.seritDolu
                c.drawRoundRect(x1, ty - 4.5f * d, bx, ty + 4.5f * d, 4.5f * d, 4.5f * d, boya)
            }
            boya.color = renkler.yazi2; boya.textSize = 11.5f * d; boya.typeface = yaziTipi
            c.drawText(adlar[i], (x1 + x2) / 2, ty - 12f * d, boya)
        }
        // işaretler
        for (m in isaretler) {
            val mx = x(m.oran)
            boya.style = Paint.Style.FILL
            boya.color = renkler.zemin
            c.drawCircle(mx, ty, 7.5f * d, boya)
            if (m.gecti) {
                boya.color = renkler.altin; c.drawCircle(mx, ty, 7.5f * d, boya)
            } else {
                boya.style = Paint.Style.STROKE; boya.strokeWidth = 2.4f * d; boya.color = renkler.altin
                c.drawCircle(mx, ty, 6.3f * d, boya)
            }
            if (m.yildiz) Yildiz.ciz(c, mx + 10f * d, ty, 7.5f * d, renkler.altin, boya)
            boya.style = Paint.Style.FILL
            val lx = mx.coerceIn(bas + 4f * d, son - 4f * d)
            boya.color = renkler.yazi; boya.textSize = 12.5f * d; boya.typeface = kalinTip
            c.drawText(m.ad, lx, ty + 26f * d, boya)
            boya.color = renkler.yazi2; boya.textSize = 11.5f * d; boya.typeface = yaziTipi
            c.drawText(m.tarih, lx, ty + 42f * d, boya)
        }
        // bugün
        if (bugun != null && bugun in 0f..1f) {
            val bx = x(bugun)
            boya.style = Paint.Style.FILL; boya.color = renkler.zemin
            c.drawCircle(bx, ty, 8.5f * d, boya)
            boya.style = Paint.Style.STROKE; boya.strokeWidth = 3f * d; boya.color = renkler.koyu
            c.drawCircle(bx, ty, 7f * d, boya)
        }
    }
}

/** Gün listesinin solundaki dikey çizgi ve düğüm */
class ZamanDugumView(ctx: Context, private val dolu: Boolean, private val ust: Boolean, private val alt: Boolean, private val renk: Int, private val zemin: Int) : View(ctx) {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = ctx.resources.displayMetrics.density
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        boya.style = Paint.Style.FILL; boya.color = renk
        val w = 1.5f * d
        c.drawRect(cx - w, if (ust) 0f else cy, cx + w, if (alt) height.toFloat() else cy, boya)
        if (dolu) {
            boya.color = (renk and 0x00FFFFFF) or 0x40000000
            c.drawCircle(cx, cy, 13f * d, boya)
            boya.color = renk; c.drawCircle(cx, cy, 8f * d, boya)
        } else {
            boya.color = zemin; c.drawCircle(cx, cy, 7.5f * d, boya)
            boya.style = Paint.Style.STROKE; boya.strokeWidth = 2.4f * d; boya.color = renk
            c.drawCircle(cx, cy, 6.3f * d, boya)
        }
    }
}

/** Zil simgesi (dini gün bildirimi açık/kapalı) */
class ZilView(ctx: Context, private val acik: Boolean, private val renk: Int) : View(ctx) {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val s = min(width, height) * 0.62f
        val cx = width / 2f; val cy = height / 2f
        val ust = cy - s * 0.45f; val alt = cy + s * 0.32f
        val yol = Path()
        yol.moveTo(cx - s * 0.42f, alt)
        yol.cubicTo(cx - s * 0.3f, alt - s * 0.12f, cx - s * 0.36f, ust + s * 0.4f, cx - s * 0.3f, ust + s * 0.25f)
        yol.cubicTo(cx - s * 0.24f, ust, cx + s * 0.24f, ust, cx + s * 0.3f, ust + s * 0.25f)
        yol.cubicTo(cx + s * 0.36f, ust + s * 0.4f, cx + s * 0.3f, alt - s * 0.12f, cx + s * 0.42f, alt)
        yol.close()
        boya.color = renk; boya.strokeWidth = s * 0.09f; boya.strokeJoin = Paint.Join.ROUND
        boya.style = if (acik) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
        c.drawPath(yol, boya)
        boya.style = Paint.Style.FILL
        c.drawCircle(cx, alt + s * 0.13f, s * 0.08f, boya)
        c.drawCircle(cx, ust - s * 0.02f, s * 0.05f, boya)
        if (!acik) {
            boya.style = Paint.Style.STROKE
            c.drawLine(cx - s * 0.5f, ust - s * 0.05f, cx + s * 0.5f, alt + s * 0.2f, boya)
        }
    }
}
