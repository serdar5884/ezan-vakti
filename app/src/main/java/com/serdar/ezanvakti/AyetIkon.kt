package com.serdar.ezanvakti

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Ayet sayfasındaki çizgi ikonlar (24×24 ızgarada çizilir, sınırlara ölçeklenir). [dolu]: yer imi / beğen işaretliyken içi dolu. */
class AyetIkon(private val ad: String, renk: Int, private val dolu: Boolean = false) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = renk; style = Paint.Style.STROKE; strokeWidth = 1.9f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = renk; style = Paint.Style.FILL }

    override fun draw(c: Canvas) {
        val b = bounds; if (b.width() <= 0) return
        c.save(); c.translate(b.left.toFloat(), b.top.toFloat()); c.scale(b.width() / 24f, b.height() / 24f)
        val y = Path()
        when (ad) {
            "indir" -> { y.moveTo(12f, 4f); y.lineTo(12f, 15f); y.moveTo(7f, 10.5f); y.lineTo(12f, 15.5f); y.lineTo(17f, 10.5f)
                y.moveTo(4f, 15f); y.lineTo(4f, 19.5f); y.lineTo(20f, 19.5f); y.lineTo(20f, 15f) }
            "paylas" -> { y.addCircle(18f, 5.5f, 2.8f, Path.Direction.CW); y.addCircle(6f, 12f, 2.8f, Path.Direction.CW); y.addCircle(18f, 18.5f, 2.8f, Path.Direction.CW)
                y.moveTo(8.5f, 10.6f); y.lineTo(15.5f, 6.9f); y.moveTo(8.5f, 13.4f); y.lineTo(15.5f, 17.1f) }
            "tik" -> { y.addCircle(12f, 12f, 9f, Path.Direction.CW); y.moveTo(8f, 12.3f); y.lineTo(10.8f, 15f); y.lineTo(16f, 9.5f) }
            "secim" -> { y.moveTo(3.5f, 6.5f); y.lineTo(5f, 8f); y.lineTo(8f, 5f); y.moveTo(11f, 6.5f); y.lineTo(20.5f, 6.5f)
                y.moveTo(3.5f, 12.5f); y.lineTo(5f, 14f); y.lineTo(8f, 11f); y.moveTo(11f, 12.5f); y.lineTo(20.5f, 12.5f)
                y.moveTo(4f, 18.5f); y.lineTo(7f, 18.5f); y.moveTo(11f, 18.5f); y.lineTo(20.5f, 18.5f) }
            "okunus" -> { y.moveTo(5f, 7f); y.lineTo(5f, 5f); y.lineTo(19f, 5f); y.lineTo(19f, 7f); y.moveTo(12f, 5f); y.lineTo(12f, 19f); y.moveTo(9f, 19f); y.lineTo(15f, 19f) }
            "meal" -> { y.moveTo(12f, 7f); y.cubicTo(10f, 5.5f, 6.5f, 5f, 3f, 5.5f); y.lineTo(3f, 18f); y.cubicTo(6.5f, 17.5f, 10f, 18f, 12f, 19.5f)
                y.cubicTo(14f, 18f, 17.5f, 17.5f, 21f, 18f); y.lineTo(21f, 5.5f); y.cubicTo(17.5f, 5f, 14f, 5.5f, 12f, 7f); y.close(); y.moveTo(12f, 7f); y.lineTo(12f, 19.5f) }
            "ezber" -> { y.addRoundRect(RectF(5.5f, 3f, 18.5f, 21f), 2f, 2f, Path.Direction.CW); y.moveTo(9.5f, 3f); y.lineTo(9.5f, 9.5f); y.lineTo(11.75f, 8f); y.lineTo(14f, 9.5f); y.lineTo(14f, 3f)
                y.moveTo(5.5f, 17f); y.lineTo(18.5f, 17f) }
            "dinle" -> { y.moveTo(8f, 5f); y.lineTo(19f, 12f); y.lineTo(8f, 19f); y.close() }
            "yerimi" -> { y.moveTo(7f, 4f); y.lineTo(17f, 4f); y.lineTo(17f, 20f); y.lineTo(12f, 16.5f); y.lineTo(7f, 20f); y.close() }
            "begen" -> { y.moveTo(12f, 20f); y.cubicTo(12f, 20f, 3.5f, 15f, 3.5f, 9.3f); y.cubicTo(3.5f, 6.8f, 5.5f, 4.8f, 8f, 4.8f)
                y.cubicTo(9.7f, 4.8f, 11.2f, 5.8f, 12f, 7.1f); y.cubicTo(12.8f, 5.8f, 14.3f, 4.8f, 16f, 4.8f); y.cubicTo(18.5f, 4.8f, 20.5f, 6.8f, 20.5f, 9.3f)
                y.cubicTo(20.5f, 15f, 12f, 20f, 12f, 20f); y.close() }
            "kaldigim" -> { y.moveTo(6f, 21f); y.lineTo(6f, 4f); y.lineTo(18f, 4f); y.lineTo(15.5f, 8f); y.lineTo(18f, 12f); y.lineTo(6f, 12f) }
            "not" -> { y.moveTo(4f, 20f); y.lineTo(8f, 20f); y.lineTo(18.5f, 9.5f); y.lineTo(14.5f, 5.5f); y.lineTo(4f, 16f); y.close(); y.moveTo(12.5f, 7.5f); y.lineTo(16.5f, 11.5f); y.moveTo(13f, 20f); y.lineTo(20f, 20f) }
        }
        if (dolu && (ad == "yerimi" || ad == "begen")) c.drawPath(y, dp)
        c.drawPath(y, p)
        c.restore()
    }

    override fun setAlpha(alpha: Int) { p.alpha = alpha; dp.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf; dp.colorFilter = cf }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
