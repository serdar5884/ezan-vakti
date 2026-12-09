package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint

/**
 * Ana sayfanın üstündeki Ara / Bildirim / Menü simgelerini temanın renklerine boyar.
 * Kaynak simgeler yeşil (ana), altın (ikinci) ve açık krem diskten oluşur:
 *  - yeşil kısımlar → temanın vurgu rengi
 *  - altın kısımlar → açık temalarda altın, koyu temalarda vurgunun açık tonu
 *  - krem disk → açık temalarda vurguya hafif çalan beyaz, koyu temalarda menü renginin biraz açığı
 * Gölgeler ve çizgiler korunur (parlaklık oranı aynen taşınır). Sonuç tema başına önbelleğe alınır.
 */
object UstIkon {
    private val onbellek = HashMap<String, Bitmap>()

    private fun karistir(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt())

    fun al(c: Context, res: Int, tema: Tema): Bitmap {
        val anahtar = "$res|${tema.ad}|${tema.vurgu}|${tema.koyu}"
        onbellek[anahtar]?.let { return it }
        val kaynak = BitmapFactory.decodeResource(c.resources, res, BitmapFactory.Options().apply { inScaled = false })
        val b = kaynak.copy(Bitmap.Config.ARGB_8888, true)
        val ana = tema.vurgu
        val ikinci = if (tema.koyu) karistir(ana, Color.WHITE, 0.55f) else Color.parseColor("#D9A93A")
        val disk = if (tema.koyu) karistir(tema.menu, Color.WHITE, 0.10f) else karistir(Color.WHITE, ana, 0.10f)
        val aH = FloatArray(3).also { Color.colorToHSV(ana, it) }
        val iH = FloatArray(3).also { Color.colorToHSV(ikinci, it) }
        val w = b.width; val h = b.height
        val p = IntArray(w * h); b.getPixels(p, 0, w, 0, 0, w, h)
        val hsv = FloatArray(3); val yeni = FloatArray(3)
        for (i in p.indices) {
            val px = p[i]; val al = px ushr 24
            if (al == 0) continue
            Color.colorToHSV(px, hsv)
            val (hu, s, v) = Triple(hsv[0], hsv[1], hsv[2])
            val renk = when {
                hu >= 25f && hu < 70f && s > 0.35f -> {
                    yeni[0] = iH[0]; yeni[1] = minOf(1f, iH[1] * s / 0.7f); yeni[2] = minOf(1f, iH[2] * v / 0.87f)
                    Color.HSVToColor(yeni)
                }
                hu >= 70f && hu < 190f && s > 0.25f -> {
                    yeni[0] = aH[0]; yeni[1] = minOf(1f, aH[1] * minOf(1f, s / 0.6f)); yeni[2] = minOf(1f, aH[2] * v / 0.49f)
                    Color.HSVToColor(yeni)
                }
                !tema.koyu && v > 0.97f && s < 0.08f -> Color.WHITE   // parlama
                else -> {
                    val f = minOf(1f, v / 0.94f)
                    Color.rgb((Color.red(disk) * f).toInt(), (Color.green(disk) * f).toInt(), (Color.blue(disk) * f).toInt())
                }
            }
            p[i] = (al shl 24) or (renk and 0x00FFFFFF)
        }
        b.setPixels(p, 0, w, 0, 0, w, h)
        if (onbellek.size > 30) onbellek.clear()
        onbellek[anahtar] = b
        return b
    }
}

/** Üst bölüm fotoğrafı: alanı dolduracak şekilde kırpılır, üstüne okunurluk perdesi çekilir.
 *  Kendi boyutu yoktur (getIntrinsic* = -1): fotoğraf, kutunun yüksekliğini büyütmez. */
class BasResim(private val bmp: Bitmap) : android.graphics.drawable.Drawable() {
    private val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val m = android.graphics.Matrix()
    override fun draw(c: android.graphics.Canvas) {
        val b = bounds; if (b.isEmpty) return
        val s = maxOf(b.width().toFloat() / bmp.width, b.height().toFloat() / bmp.height)
        m.setScale(s, s); m.postTranslate(b.left + (b.width() - bmp.width * s) / 2f, b.top + (b.height() - bmp.height * s) * 0.35f)
        c.drawBitmap(bmp, m, p)
        val perde = Paint().apply {
            shader = android.graphics.LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(),
                intArrayOf(0x9E0F0A05.toInt(), 0x590F0A05, 0x660F0A05, 0xC70F0A05.toInt()), floatArrayOf(0f, 0.35f, 0.65f, 1f),
                android.graphics.Shader.TileMode.CLAMP)
        }
        c.drawRect(b, perde)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.OPAQUE

    companion object {
        private val onbellek = HashMap<Int, Bitmap>()
        fun al(c: Context, res: Int): BasResim = BasResim(onbellek.getOrPut(res) {
            BitmapFactory.decodeResource(c.resources, res, BitmapFactory.Options().apply { inScaled = false })
        })
    }
}
