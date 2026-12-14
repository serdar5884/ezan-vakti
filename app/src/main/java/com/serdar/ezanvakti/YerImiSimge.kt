package com.serdar.ezanvakti

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Kur'an okuma alt çubuğundaki "Yer imleri" simgesi: çizgi hâlinde yer imi şeridi (alt ucu çentikli). */
class YerImiSimge(renk: Int) : Drawable() {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = renk; style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val yol = Path()

    override fun draw(c: Canvas) {
        val b = bounds
        val boy = minOf(b.width(), b.height()).toFloat()
        if (boy <= 0f) return
        val cx = b.exactCenterX(); val cy = b.exactCenterY()
        val g = boy * 0.52f; val y = boy * 0.72f
        val sol = cx - g / 2; val sag = cx + g / 2; val ust = cy - y / 2; val alt = cy + y / 2
        val r = g * 0.18f
        boya.strokeWidth = boy * 0.085f
        yol.reset()
        yol.moveTo(sol, alt)
        yol.lineTo(sol, ust + r)
        yol.quadTo(sol, ust, sol + r, ust)
        yol.lineTo(sag - r, ust)
        yol.quadTo(sag, ust, sag, ust + r)
        yol.lineTo(sag, alt)
        yol.lineTo(cx, alt - y * 0.28f)
        yol.close()
        c.drawPath(yol, boya)
    }

    override fun setAlpha(alpha: Int) { boya.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(cf: ColorFilter?) { boya.colorFilter = cf; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
