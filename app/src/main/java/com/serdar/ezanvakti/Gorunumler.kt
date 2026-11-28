package com.serdar.ezanvakti

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.abs
import kotlin.math.abs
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
        // Sabit üst işaret: telefonun baktığı yön; kıbleye dönünce yeşil olur
        var fark = ((kible - kuzey) % 360f + 360f) % 360f
        if (fark > 180f) fark -= 360f
        isaret.color = if (kotlin.math.abs(fark) < 5f) Color.parseColor("#1FA65A") else Color.parseColor("#C0392B")
        val ust = cy - r - 4 * d
        c.drawPath(Path().apply {
            moveTo(cx, ust + 20 * d); lineTo(cx - 11 * d, ust - 2 * d); lineTo(cx + 11 * d, ust - 2 * d); close()
        }, isaret)
    }
    private val isaret = Paint(Paint.ANTI_ALIAS_FLAG)
}

/** Mushaf tarzı süslü sure başlığı: lacivert çini zemin, altın çerçeve, ortada krem kartuş. */
class SureBasligi(ctx: Context, private val ad: String, private val yaziTipi: Typeface?) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val altin = Color.parseColor("#C9A14A")
    private val koyuAltin = Color.parseColor("#8A6A22")
    private val mavi = Color.parseColor("#1E3F94")
    private val krem = Color.parseColor("#FFF7C2")
    private val mor = Color.parseColor("#5A3567")

    override fun onMeasure(w: Int, h: Int) {
        val gen = MeasureSpec.getSize(w)
        setMeasuredDimension(gen, (gen / 5.2f).toInt())
    }

    private fun cicek(c: Canvas, x: Float, y: Float, r: Float, renk: Int) {
        p.style = Paint.Style.FILL
        for (k in 0 until 5) {
            val a = Math.toRadians(k * 72.0 - 90)
            p.color = renk
            c.drawCircle(x + r * 0.62f * cos(a).toFloat(), y + r * 0.62f * sin(a).toFloat(), r * 0.48f, p)
        }
        p.color = Color.parseColor("#C0283C"); c.drawCircle(x, y, r * 0.36f, p)
        p.color = Color.parseColor("#FFE9A8"); c.drawCircle(x, y, r * 0.15f, p)
    }

    /** Yanlardaki altın damla madalyon (yon: +1 sağa, -1 sola bakar) */
    private fun madalyon(c: Canvas, cx: Float, cy: Float, s: Float, yon: Float) {
        val yol = Path().apply {
            moveTo(cx - yon * s * 1.15f, cy)
            cubicTo(cx - yon * s * 0.7f, cy - s * 0.95f, cx + yon * s * 0.55f, cy - s * 0.9f, cx + yon * s * 0.8f, cy - s * 0.25f)
            quadTo(cx + yon * s * 1.25f, cy, cx + yon * s * 0.8f, cy + s * 0.25f)
            cubicTo(cx + yon * s * 0.55f, cy + s * 0.9f, cx - yon * s * 0.7f, cy + s * 0.95f, cx - yon * s * 1.15f, cy)
            close()
        }
        p.style = Paint.Style.FILL; p.color = altin; c.drawPath(yol, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = Color.WHITE; c.drawPath(yol, p)
        // ortada mor yonca
        p.style = Paint.Style.FILL; p.color = mor
        val r = s * 0.24f
        c.drawCircle(cx, cy - r * 0.9f, r, p); c.drawCircle(cx - r * 0.85f, cy + r * 0.5f, r, p); c.drawCircle(cx + r * 0.85f, cy + r * 0.5f, r, p)
        p.color = altin; c.drawCircle(cx, cy, r * 0.45f, p)
        p.color = mor; c.drawCircle(cx, cy, r * 0.22f, p)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // dış altın çerçeve + mavi zemin
        p.style = Paint.Style.FILL
        p.color = altin; c.drawRect(0f, 0f, w, h, p)
        val f = 3.2f * d
        p.color = koyuAltin; c.drawRect(f - 1 * d, f - 1 * d, w - f + 1 * d, h - f + 1 * d, p)
        p.color = mavi; c.drawRect(f, f, w - f, h - f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = Color.parseColor("#E8D28A")
        c.drawRect(f + 2.5f * d, f + 2.5f * d, w - f - 2.5f * d, h - f - 2.5f * d, p)

        val cy = h / 2
        val s = h * 0.36f
        // beyaz kıvrık dallar
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = Color.WHITE; p.strokeCap = Paint.Cap.ROUND
        for (yon in floatArrayOf(-1f, 1f)) {
            val mx = if (yon < 0) w * 0.115f else w * 0.885f
            for (dik in floatArrayOf(-1f, 1f)) {
                c.drawPath(Path().apply {
                    moveTo(mx, cy + dik * s * 0.8f)
                    cubicTo(mx - yon * s * 0.6f, cy + dik * h * 0.42f, mx - yon * s * 1.6f, cy + dik * h * 0.05f, mx - yon * s * 1.9f, cy + dik * h * 0.3f)
                }, p)
                c.drawPath(Path().apply {
                    moveTo(mx, cy + dik * s * 0.8f)
                    cubicTo(mx + yon * s * 0.6f, cy + dik * h * 0.42f, mx + yon * s * 1.5f, cy + dik * h * 0.1f, mx + yon * s * 1.8f, cy + dik * h * 0.33f)
                }, p)
            }
            madalyon(c, mx, cy, s, -yon)
            // çiçekler
            cicek(c, mx - yon * s * 1.9f, cy - h * 0.3f, h * 0.075f, Color.parseColor("#F08C9C"))
            cicek(c, mx - yon * s * 1.9f, cy + h * 0.3f, h * 0.075f, Color.parseColor("#F08C9C"))
            cicek(c, mx + yon * s * 1.8f, cy - h * 0.33f, h * 0.065f, Color.parseColor("#8FD6F2"))
            cicek(c, mx + yon * s * 1.8f, cy + h * 0.33f, h * 0.065f, Color.parseColor("#8FD6F2"))
            cicek(c, mx - yon * s * 2.6f, cy, h * 0.06f, Color.parseColor("#8FD6F2"))
        }

        // orta krem kartuş (kademeli uçlu)
        val kw = w * 0.54f; val kh = h * 0.8f
        val l = (w - kw) / 2; val t = (h - kh) / 2; val r = l + kw; val b = t + kh
        val u = kh * 0.5f
        val kart = Path().apply {
            moveTo(l, cy)
            cubicTo(l + u * 0.15f, cy - kh * 0.32f, l + u * 0.55f, t + kh * 0.12f, l + u * 0.75f, t + kh * 0.06f)
            quadTo(l + u * 0.95f, t, l + u * 1.3f, t)
            lineTo(r - u * 1.3f, t)
            quadTo(r - u * 0.95f, t, r - u * 0.75f, t + kh * 0.06f)
            cubicTo(r - u * 0.55f, t + kh * 0.12f, r - u * 0.15f, cy - kh * 0.32f, r, cy)
            cubicTo(r - u * 0.15f, cy + kh * 0.32f, r - u * 0.55f, b - kh * 0.12f, r - u * 0.75f, b - kh * 0.06f)
            quadTo(r - u * 0.95f, b, r - u * 1.3f, b)
            lineTo(l + u * 1.3f, b)
            quadTo(l + u * 0.95f, b, l + u * 0.75f, b - kh * 0.06f)
            cubicTo(l + u * 0.55f, b - kh * 0.12f, l + u * 0.15f, cy + kh * 0.32f, l, cy)
            close()
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 4.5f * d; p.color = Color.WHITE; c.drawPath(kart, p)
        p.style = Paint.Style.FILL; p.color = krem; c.drawPath(kart, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = koyuAltin; c.drawPath(kart, p)

        // sure adı
        p.style = Paint.Style.FILL; p.color = Color.parseColor("#1A1A1A")
        p.textAlign = Paint.Align.CENTER; p.typeface = yaziTipi; p.textSize = kh * 0.5f
        val maks = kw - u * 1.6f
        val gen = p.measureText(ad)
        if (gen > maks) p.textSize *= maks / gen
        val y = cy - (p.descent() + p.ascent()) / 2
        c.drawText(ad, w / 2, y, p)
    }
}

/** Ayet sonu süsü: çift halka içinde Arapça-Hint rakamıyla ayet numarası. */
class AyetSpan(private val no: Int, private val renk: Int) : android.text.style.ReplacementSpan() {
    private fun rakam(n: Int) = n.toString().map { ('٠' + (it - '0')) }.joinToString("")

    override fun getSize(p: Paint, t: CharSequence?, s: Int, e: Int, fm: Paint.FontMetricsInt?): Int =
        (p.textSize * 1.05f).toInt()

    override fun draw(c: Canvas, t: CharSequence?, s: Int, e: Int, x: Float, top: Int, y: Int, bottom: Int, p: Paint) {
        val r = p.textSize * 0.44f
        val cx = x + p.textSize * 0.525f
        val cy = y - p.textSize * 0.30f
        val eski = Paint(p)
        val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = renk; strokeWidth = p.textSize * 0.045f }
        c.drawCircle(cx, cy, r, q)
        q.strokeWidth = p.textSize * 0.025f
        c.drawCircle(cx, cy, r * 0.8f, q)
        // küçük süs noktaları
        q.style = Paint.Style.FILL
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            c.drawCircle(cx + r * 1.08f * cos(a).toFloat(), cy + r * 1.08f * sin(a).toFloat(), p.textSize * 0.03f, q)
        }
        val tp = Paint(eski).apply {
            color = renk; textAlign = Paint.Align.CENTER
            textSize = p.textSize * (if (no >= 100) 0.34f else 0.42f)
        }
        c.drawText(rakam(no), cx, cy - (tp.descent() + tp.ascent()) / 2, tp)
    }
}

/** Dokunmaları çocuklardan önce dinleyip yatay kaydırmayı yakalayan kap (sayfa çevirme). */
class KaydirmaKap(ctx: Context, private val kaydir: (Int) -> Unit) : android.widget.FrameLayout(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private var x0 = 0f; private var y0 = 0f; private var t0 = 0L
    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean {
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; t0 = e.eventTime }
            android.view.MotionEvent.ACTION_UP -> {
                val dx = e.x - x0; val dy = e.y - y0
                val hiz = kotlin.math.abs(dx) / ((e.eventTime - t0).coerceAtLeast(1))
                if (kotlin.math.abs(dx) > 80 * d && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.6f && (kotlin.math.abs(dx) > 140 * d || hiz > 0.5f)) {
                    kaydir(if (dx > 0) 1 else -1)
                    val iptal = android.view.MotionEvent.obtain(e).apply { action = android.view.MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(iptal); iptal.recycle()
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(e)
    }
}

/** Tebrik kartı: 0 krem-çiçekli, 1 yeşil-altın, 2 gece mavisi. Yazılar ortalanır ve kaydırılır. */
class TebrikKarti(ctx: Context, private val stil: Int, private val baslik: String, private val mesaj: String) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val serifKalin = Typeface.create(Typeface.SERIF, Typeface.BOLD)

    private fun cicek(c: Canvas, x: Float, y: Float, r: Float, renk: Int) {
        p.style = Paint.Style.FILL
        for (k in 0 until 5) {
            val a = Math.toRadians(k * 72.0 - 90)
            p.color = renk
            c.drawOval(RectF(x + r * 0.55f * cos(a).toFloat() - r * 0.5f, y + r * 0.55f * sin(a).toFloat() - r * 0.5f,
                x + r * 0.55f * cos(a).toFloat() + r * 0.5f, y + r * 0.55f * sin(a).toFloat() + r * 0.5f), p)
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f * d; p.color = Color.parseColor("#33A08A5C")
        c.drawCircle(x, y, r * 1.05f, p)
        p.style = Paint.Style.FILL; p.color = Color.parseColor("#E0B84C"); c.drawCircle(x, y, r * 0.22f, p)
    }

    private fun yaprak(c: Canvas, x: Float, y: Float, uz: Float, aci: Float, renk: Int) {
        c.save(); c.rotate(aci, x, y)
        p.style = Paint.Style.FILL; p.color = renk
        c.drawOval(RectF(x, y - uz * 0.18f, x + uz, y + uz * 0.18f), p)
        c.restore()
    }

    private fun metin(c: Canvas, s: String, x: Float, y: Float, w: Int, boyut: Float, renk: Int, tf: Typeface): Float {
        val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = boyut; color = renk; typeface = tf }
        val l = android.text.StaticLayout.Builder.obtain(s, 0, s.length, tp, w)
            .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.15f).build()
        c.save(); c.translate(x, y); l.draw(c); c.restore()
        return l.height.toFloat()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val yol = Path().apply { addRoundRect(RectF(0f, 0f, w, h), 22 * d, 22 * d, Path.Direction.CW) }
        c.save(); c.clipPath(yol)
        val baslikRenk: Int; val mesajRenk: Int; val altRenk: Int
        when (stil) {
            0 -> {
                p.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#FBF6EA"), Color.parseColor("#EFE6D0"), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                // suluboya lekeleri
                for ((x, y, r) in listOf(Triple(0.8f, 0.15f, 0.35f), Triple(0.9f, 0.85f, 0.3f), Triple(0.2f, 0.9f, 0.25f))) {
                    p.shader = RadialGradient(w * x, h * y, w * r, Color.parseColor("#33C9B98E"), 0, Shader.TileMode.CLAMP)
                    c.drawCircle(w * x, h * y, w * r, p)
                }
                p.shader = null
                // köşe çiçek dalı
                p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = Color.parseColor("#7A5A3A")
                c.drawPath(Path().apply { moveTo(0f, h * 0.05f); quadTo(w * 0.25f, h * 0.12f, w * 0.42f, h * 0.02f) }, p)
                c.drawPath(Path().apply { moveTo(0f, h * 0.05f); quadTo(w * 0.12f, h * 0.25f, w * 0.06f, h * 0.45f) }, p)
                val yesil = Color.parseColor("#8FA88A")
                for ((x, y, a) in listOf(Triple(0.15f, 0.08f, 20f), Triple(0.3f, 0.06f, -30f), Triple(0.08f, 0.22f, 70f), Triple(0.1f, 0.35f, 110f), Triple(0.38f, 0.04f, 15f)))
                    yaprak(c, w * x, h * y, w * 0.11f, a, yesil)
                for ((x, y, r) in listOf(Triple(0.12f, 0.12f, 0.07f), Triple(0.26f, 0.1f, 0.055f), Triple(0.07f, 0.29f, 0.06f), Triple(0.36f, 0.08f, 0.04f), Triple(0.04f, 0.42f, 0.04f)))
                    cicek(c, w * x, h * y, w * r, Color.parseColor("#FFFDF7"))
                baslikRenk = Color.parseColor("#2E5B45"); mesajRenk = Color.parseColor("#2A2620"); altRenk = Color.parseColor("#A08A5C")
            }
            1 -> {
                p.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#0E4A3B"), Color.parseColor("#062019"), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                p.style = Paint.Style.STROKE; p.color = Color.parseColor("#C9A44C")
                p.strokeWidth = 2 * d; c.drawRoundRect(RectF(14 * d, 14 * d, w - 14 * d, h - 14 * d), 14 * d, 14 * d, p)
                p.strokeWidth = 1 * d; c.drawRoundRect(RectF(20 * d, 20 * d, w - 20 * d, h - 20 * d), 10 * d, 10 * d, p)
                // hilal ve yıldız
                p.style = Paint.Style.FILL
                val hx = w / 2; val hy = h * 0.16f; val hr = w * 0.07f
                c.drawPath(Path().apply {
                    addCircle(hx, hy, hr, Path.Direction.CW)
                    op(Path().apply { addCircle(hx + hr * 0.4f, hy - hr * 0.2f, hr * 0.85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                }, p)
                c.drawCircle(hx + hr * 0.9f, hy - hr * 0.5f, hr * 0.15f, p)
                baslikRenk = Color.parseColor("#E9C46A"); mesajRenk = Color.parseColor("#F3EEDF"); altRenk = Color.parseColor("#C9A44C")
            }
            else -> {
                p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#0A1230"), Color.parseColor("#1B2A5A"), Color.parseColor("#3B3566")), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                val rnd = java.util.Random(11)
                for (i in 0 until 60) { p.color = Color.argb(60 + rnd.nextInt(140), 255, 255, 255); c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.6f, (0.6f + rnd.nextFloat() * 1.4f) * d, p) }
                p.color = Color.argb(70, 0, 0, 0)
                val kx = w / 2; val kr = w * 0.18f; val t = h
                c.drawPath(Path().apply {
                    moveTo(0f, t); lineTo(0f, t - h * 0.08f); lineTo(kx - kr, t - h * 0.08f)
                    cubicTo(kx - kr, t - h * 0.08f - kr * 1.2f, kx + kr, t - h * 0.08f - kr * 1.2f, kx + kr, t - h * 0.08f)
                    lineTo(w, t - h * 0.08f); lineTo(w, t); close()
                }, p)
                c.drawRect(kx - kr * 1.6f, t - h * 0.3f, kx - kr * 1.5f, t, p)
                c.drawRect(kx + kr * 1.5f, t - h * 0.3f, kx + kr * 1.6f, t, p)
                baslikRenk = Color.parseColor("#F2C94C"); mesajRenk = Color.parseColor("#F4F1E6"); altRenk = Color.parseColor("#AFC0E8")
            }
        }
        // yazılar
        val genislik = (w * if (stil == 0) 0.62f else 0.78f).toInt()
        val x = if (stil == 0) w * 0.33f else (w - genislik) / 2
        val bh = metin(c, baslik, x, 0f, genislik, w * 0.085f, Color.TRANSPARENT, serifKalin)
        val mh = metin(c, mesaj, x, 0f, genislik, w * 0.058f, Color.TRANSPARENT, serif)
        var y = (h - bh - mh - 16 * d) / 2 + if (stil == 0) h * 0.06f else 0f
        y += metin(c, baslik, x, y, genislik, w * 0.085f, baslikRenk, serifKalin) + 16 * d
        metin(c, mesaj, x, y, genislik, w * 0.058f, mesajRenk, serif)
        metin(c, "Kabul Kapısı · @kabulkapisi", 0f, h - (if (stil == 2) h * 0.05f else 40 * d), w.toInt(), w * 0.032f,
            if (stil == 2) Color.WHITE else altRenk, Typeface.create("sans-serif-medium", Typeface.NORMAL))
        c.restore()
    }
}

/** Seri halkası: günlük hedefin dolum oranı, ortada alev. */
class AlevHalka(ctx: Context, private val oran: Float, private val renk: Int, private val bos: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9 * d; strokeCap = Paint.Cap.ROUND }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy) - 7 * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        p.color = bos; c.drawArc(rect, 0f, 360f, false, p)
        p.color = Color.parseColor("#F5B400"); c.drawArc(rect, -90f, 360f * oran.coerceIn(0f, 1f), false, p)
        t.textSize = r * 0.9f
        t.alpha = if (oran >= 1f) 255 else 110
        c.drawText("🔥", cx, cy - (t.descent() + t.ascent()) / 2, t)
    }
}

/** Basit sütun grafiği (0..1 oranlar). */
class IlerlemeGrafik(ctx: Context, private val oranlar: List<Float>, private val etiketler: List<String>,
                     private val renk: Int, private val yaziRenk: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val sol = 34 * d; val alt = 22 * d; val ust = 8 * d
        val w = width - sol; val h = height - alt - ust
        p.textSize = 10.5f * d; p.color = yaziRenk; p.textAlign = Paint.Align.RIGHT
        for (k in 0..4) {
            val y = ust + h - h * k / 4f
            c.drawText("%${k * 25}", sol - 6 * d, y + 4 * d, p)
            p.strokeWidth = 1 * d; p.alpha = 50; c.drawLine(sol, y, width.toFloat(), y, p); p.alpha = 255
        }
        val n = oranlar.size
        val bw = w / n
        p.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val x = sol + bw * i + bw * 0.15f
            val bh = h * oranlar[i].coerceIn(0f, 1f)
            p.shader = LinearGradient(0f, ust + h - bh, 0f, ust + h, (renk and 0x00FFFFFF) or 0x66000000, (renk and 0x00FFFFFF) or 0x10000000, Shader.TileMode.CLAMP)
            c.drawRect(x, ust + h - bh, x + bw * 0.7f, ust + h, p)
            p.shader = null; p.color = renk; p.strokeWidth = 2.5f * d
            if (bh > 0) c.drawLine(x, ust + h - bh, x + bw * 0.7f, ust + h - bh, p)
            p.color = yaziRenk; c.drawText(etiketler[i], x + bw * 0.35f, height - 6 * d, p)
        }
    }
}

/** Kutlama konfetisi: yukarıdan patlayıp süzülen renkli kağıtlar. */
class KonfetiView(ctx: Context, private val bitince: () -> Unit) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val renkler = intArrayOf(0xFFE5484D.toInt(), 0xFFF5B400.toInt(), 0xFF3DD68C.toInt(), 0xFF2F80ED.toInt(),
        0xFFB45CE6.toInt(), 0xFFFF8A3D.toInt(), 0xFF22C3E6.toInt(), 0xFFFF5FA2.toInt())
    private class Parca(var x: Float, var y: Float, var vx: Float, var vy: Float, var aci: Float, val donus: Float,
                        val w: Float, val h: Float, val renk: Int, val yuvarlak: Boolean, val faz: Float)
    private val parcalar = ArrayList<Parca>()
    private var bas = 0L
    private val sure = 4200L
    private val r = java.util.Random()

    private fun patlat(cx: Float, cy: Float, n: Int) {
        repeat(n) {
            val a = Math.toRadians(-90.0 + (r.nextFloat() - 0.5) * 140).toFloat()
            val hiz = (9 + r.nextFloat() * 14) * d
            parcalar.add(Parca(cx, cy, cos(a) * hiz, sin(a) * hiz, r.nextFloat() * 360, (r.nextFloat() - 0.5f) * 24,
                (5 + r.nextFloat() * 6) * d, (9 + r.nextFloat() * 8) * d, renkler[r.nextInt(renkler.size)], r.nextInt(5) == 0, r.nextFloat() * 6))
        }
    }

    override fun onDraw(c: Canvas) {
        if (bas == 0L) {
            bas = System.currentTimeMillis()
            patlat(width * 0.2f, height * 0.75f, 90); patlat(width * 0.8f, height * 0.75f, 90); patlat(width * 0.5f, height * 0.55f, 70)
        }
        val t = System.currentTimeMillis() - bas
        val solma = if (t > sure - 900) ((sure - t) / 900f).coerceIn(0f, 1f) else 1f
        for (q in parcalar) {
            q.vy += 0.42f * d; q.vx *= 0.985f; q.vy = min(q.vy, 5.5f * d)
            q.x += q.vx + sin((t / 260f) + q.faz) * 0.8f * d; q.y += q.vy; q.aci += q.donus
            p.color = q.renk; p.alpha = (255 * solma).toInt()
            c.save(); c.translate(q.x, q.y); c.rotate(q.aci)
            val olcek = abs(cos(Math.toRadians((q.aci * 2).toDouble()))).toFloat().coerceAtLeast(0.2f)
            if (q.yuvarlak) c.drawCircle(0f, 0f, q.w * 0.6f, p)
            else c.drawRect(-q.w / 2, -q.h / 2 * olcek, q.w / 2, q.h / 2 * olcek, p)
            c.restore()
        }
        if (t < sure) postInvalidateOnAnimation() else post { bitince() }
    }
}
