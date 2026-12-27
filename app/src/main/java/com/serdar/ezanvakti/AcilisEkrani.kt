package com.serdar.ezanvakti

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Uygulama açılınca kısa süre görünen "Hayırla Geldiniz" ekranı (Gece mavisi):
 * lacivert gök, logonun hilali, altın ışık huzmeleri, kısa dua ve cami silüeti.
 * Ölçüler 1080 birim genişliğe göre; kısa ekranlarda cami küçülür, yazıların altında kalır.
 */
@SuppressLint("ViewConstructor")
class AcilisEkrani(ctx: Context, baslikYazi: Typeface, adYazi: Typeface, arapcaYazi: Typeface, metinYazi: Typeface) : ViewGroup(ctx) {
    companion object {
        val UST = Color.parseColor("#061A3A")
        val ALT = Color.parseColor("#03142C")
        private val ALTIN = Color.parseColor("#F2CC6B")
        private val KREM = Color.parseColor("#FFF8E6")
        const val DUA = "اِلٰهِى أَنْتَ مَقْصُود\u0656ى وَرِضَاكَ مَطْلُوب\u0656ى"
        const val DUA_HITAP = "Allâh'ım!"
        const val DUA_MEAL = "Maksadım Sen'sin, gâyem Sen'in rızânı kazanmaktır."
    }

    private val logo = ImageView(ctx).apply { setImageResource(R.drawable.acilis_logo); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    val baslik = yazi("Hayırla Geldiniz", baslikYazi, KREM).apply { setShadowLayer(14f, 0f, 4f, 0xB3000A1E.toInt()) }
    val ad = yazi("EZAN VAKTİM", adYazi, ALTIN).apply { letterSpacing = 0.28f }
    private val dua = yazi(DUA, arapcaYazi, ALTIN).apply { maxLines = 1 }
    val hitap = yazi(DUA_HITAP, adYazi, KREM)
    val meal = yazi(DUA_MEAL, metinYazi, KREM).apply { maxLines = 3; setLineSpacing(0f, 1.2f) }

    private var u = 1f          // birim: 1080'lik tasarımın bir noktası kaç piksel
    private var merkezY = 0f    // hilalin ortası
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gok: Shader? = null
    private var hale: Shader? = null
    private var huzme: Shader? = null
    /** Aynı huzmenin iç içe dört genişliği: üst üste çizilince kenarları yumuşak görünür */
    private val huzmeler = List(4) { Path() }
    private val cami = Path()
    private val yildizlar = java.util.Random(4).let { r -> List(130) { floatArrayOf(r.nextFloat(), r.nextFloat(), 1f + r.nextFloat().let { it * it * it } * 3f, 0.25f + r.nextFloat() * 0.75f) } }

    init {
        setWillNotDraw(false)
        isClickable = true
        addView(logo); addView(baslik); addView(ad); addView(dua); addView(hitap); addView(meal)
    }

    private fun yazi(m: String, t: Typeface, renk: Int) = TextView(context).apply {
        text = m; typeface = t; setTextColor(renk); gravity = Gravity.CENTER; includeFontPadding = false; maxLines = 2
    }

    /** Hilal belirir, yazılar alttan gelir. */
    fun canlandir() {
        logo.alpha = 0f; logo.scaleX = 0.9f; logo.scaleY = 0.9f
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(350).start()
        for ((v, bekle) in listOf(baslik to 60L, ad to 130L, dua to 200L, hitap to 260L, meal to 260L)) {
            v.alpha = 0f; v.translationY = 26 * u
            v.animate().alpha(1f).translationY(0f).setStartDelay(bekle).setDuration(300).start()
        }
    }

    override fun onMeasure(gs: Int, ys: Int) {
        val w = MeasureSpec.getSize(gs); val h = MeasureSpec.getSize(ys)
        setMeasuredDimension(w, h)
        u = min(w / 1080f, h / 1900f)
        baslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, 124 * u); ad.setTextSize(TypedValue.COMPLEX_UNIT_PX, 38 * u)
        val l = (660 * u).toInt()
        logo.measure(MeasureSpec.makeMeasureSpec(l, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(l, MeasureSpec.EXACTLY))
        val yw = MeasureSpec.makeMeasureSpec((w - 80 * u).toInt(), MeasureSpec.EXACTLY)
        val yh = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        baslik.measure(yw, yh); ad.measure(yw, yh)
        // Dua tek satırda kalsın: sığmazsa küçülür
        dua.setTextSize(TypedValue.COMPLEX_UNIT_PX, 74 * u)
        val en = dua.paint.measureText(DUA); val sinir = w - 90 * u
        if (en > sinir) dua.setTextSize(TypedValue.COMPLEX_UNIT_PX, 74 * u * sinir / en)
        dua.measure(yw, yh)
        hitap.setTextSize(TypedValue.COMPLEX_UNIT_PX, 42 * u); hitap.measure(yw, yh)
        meal.setTextSize(TypedValue.COMPLEX_UNIT_PX, 42 * u)
        meal.measure(MeasureSpec.makeMeasureSpec(min(w - 80 * u, 720 * u).toInt(), MeasureSpec.EXACTLY), yh)
    }

    override fun onLayout(degisti: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l; val h = b - t
        merkezY = h * 0.25f
        fun koy(v: View, ust: Float) { val x = (w - v.measuredWidth) / 2; v.layout(x, ust.toInt(), x + v.measuredWidth, ust.toInt() + v.measuredHeight) }
        koy(logo, merkezY - logo.measuredHeight / 2f)
        koy(baslik, merkezY + 370 * u)
        koy(ad, baslik.bottom + 92 * u)
        koy(dua, ad.bottom + 30 * u)
        koy(hitap, dua.bottom + 8 * u)
        koy(meal, hitap.bottom + 10 * u)
        hazirla(w.toFloat(), h.toFloat())
    }

    private fun hazirla(w: Float, h: Float) {
        val cx = w / 2
        gok = LinearGradient(0f, 0f, 0f, h, intArrayOf(UST, Color.parseColor("#0A3560"), Color.parseColor("#0B4C78"), Color.parseColor("#062A50")),
            floatArrayOf(0f, 0.38f, 0.62f, 1f), Shader.TileMode.CLAMP)
        hale = RadialGradient(cx, merkezY, 820 * u, intArrayOf(0x8C1E7FA6.toInt(), 0x3D1E7FA6, 0x001E7FA6), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        huzme = RadialGradient(cx, merkezY, 900 * u, intArrayOf(0x00FFE296, 0x07FFE296, 0x00FFE296), floatArrayOf(0.1f, 0.4f, 1f), Shader.TileMode.CLAMP)
        for ((k, yol) in huzmeler.withIndex()) {
            yol.reset()
            for (i in 0 until 18) {
                val a = Math.toRadians(i * 20.0); val y = Math.toRadians(1.3 + 1.5 * k)
                yol.moveTo(cx, merkezY)
                yol.lineTo(cx + 900 * u * cos(a - y).toFloat(), merkezY + 900 * u * sin(a - y).toFloat())
                yol.lineTo(cx + 900 * u * cos(a + y).toFloat(), merkezY + 900 * u * sin(a + y).toFloat())
                yol.close()
            }
        }
        // Cami: yüksek minareler yazıların altından başlasın (kısa ekranda küçülür)
        val o = min(u, (h - meal.bottom - 20 * u) / 820f).coerceAtLeast(0.2f * u)
        cami.reset()
        fun kut(x0: Float, x1: Float, yuk: Float) = cami.addRect(cx + x0 * o, h - yuk * o, cx + x1 * o, h, Path.Direction.CW)
        fun kubbe(x: Float, r: Float, taban: Float, basik: Float) {
            val X = cx + x * o; val y0 = h - taban * o; val R = r * o; val yk = R * basik
            cami.moveTo(X - R, y0)
            cami.cubicTo(X - R, y0 - yk * 0.75f, X - R * 0.5f, y0 - yk, X, y0 - yk)
            cami.cubicTo(X + R * 0.5f, y0 - yk, X + R, y0 - yk * 0.75f, X + R, y0); cami.close()
            cami.addRect(X - 2.5f * o, y0 - yk - 34 * o, X + 2.5f * o, y0 - yk + 2 * o, Path.Direction.CW)
            cami.addCircle(X, y0 - yk - 17 * o, 7 * o, Path.Direction.CW)
        }
        cami.addRect(0f, h - 150 * o, w, h, Path.Direction.CW)
        kut(-330f, 330f, 235f); kut(-215f, 215f, 330f); kubbe(0f, 190f, 328f, 0.9f)
        for (s in intArrayOf(-1, 1)) { kubbe(s * 255f, 88f, 234f, 0.9f); kubbe(s * 430f, 70f, 149f, 0.85f); kubbe(s * 180f, 42f, 300f, 1f) }
        for ((x, yuk) in listOf(-355f to 700f, 355f to 700f, -490f to 560f, 490f to 560f)) {
            kut(x - 15, x + 15, yuk)
            cami.moveTo(cx + (x - 16) * o, h - yuk * o); cami.lineTo(cx + x * o, h - (yuk + 120) * o); cami.lineTo(cx + (x + 16) * o, h - yuk * o); cami.close()
            for (b in floatArrayOf(0.62f, 0.84f)) cami.addRect(cx + (x - 23) * o, h - yuk * b * o, cx + (x + 23) * o, h - (yuk * b - 13) * o, Path.Direction.CW)
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2
        p.color = Color.BLACK
        p.shader = gok; c.drawRect(0f, 0f, w, h, p)
        p.shader = hale; c.drawRect(0f, 0f, w, h, p)
        p.shader = huzme; for (yol in huzmeler) c.drawPath(yol, p)
        p.shader = null
        for (y in yildizlar) { p.color = Color.argb((200 * y[3] * (1 - 0.6f * y[1])).toInt(), 255, 244, 214); c.drawCircle(y[0] * w, y[1] * h * 0.75f, y[2] * u, p) }
        p.color = ALT; c.drawPath(cami, p)
        // Başlık ile ad arasındaki altın ayraç
        val ay = baslik.bottom + 44 * u
        p.color = ALTIN
        c.save(); c.rotate(45f, cx, ay); c.drawRect(cx - 7 * u, ay - 7 * u, cx + 7 * u, ay + 7 * u, p); c.restore()
        for (s in intArrayOf(-1, 1)) {
            val x0 = cx + s * 30 * u; val x1 = cx + s * 190 * u
            p.shader = LinearGradient(x0, 0f, x1, 0f, ALTIN, ALTIN and 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawRect(min(x0, x1), ay - 1.4f * u, maxOf(x0, x1), ay + 1.4f * u, p)
        }
        p.shader = null
    }
}
