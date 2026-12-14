package com.serdar.ezanvakti

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * Yuvarlak geri / ileri butonlarındaki ok (‹ ›). Yazı karakteri yerine çizilir: yazı tipinin boşlukları
 * yüzünden ok dairenin dışına taşmaz, hep tam ortada ve daireye göre ölçeklenmiş durur.
 */
class OkSimge(renk: Int, private val sol: Boolean = true, golge: Boolean = false) : Drawable() {
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = renk; style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        if (golge) setShadowLayer(3f, 0f, 1f, 0x55000000)
    }
    private val yol = Path()

    override fun draw(c: Canvas) {
        val b = bounds
        val boy = minOf(b.width(), b.height()).toFloat()
        if (boy <= 0f) return
        val cx = b.exactCenterX(); val cy = b.exactCenterY()
        val yukseklik = boy * 0.34f          // okun boyu dairenin üçte biri kadar
        val genislik = yukseklik * 0.55f
        boya.strokeWidth = boy * 0.065f
        // Ok ucunun görsel ağırlığı için çok hafif kaydırma: göz okun tam ortada olduğunu görür
        val kay = genislik * 0.08f * (if (sol) -1 else 1)
        val uc = if (sol) cx - genislik / 2 + kay else cx + genislik / 2 + kay
        val kuyruk = if (sol) cx + genislik / 2 + kay else cx - genislik / 2 + kay
        yol.reset()
        yol.moveTo(kuyruk, cy - yukseklik / 2)
        yol.lineTo(uc, cy)
        yol.lineTo(kuyruk, cy + yukseklik / 2)
        c.drawPath(yol, boya)
    }

    override fun setAlpha(alpha: Int) { boya.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(cf: ColorFilter?) { boya.colorFilter = cf; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
