package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Mushaf görünümü: kullanıcının kendi telefonundan eklediği mushaf PDF'i (uygulamayla dağıtılmaz).
 * Sayfa eşlemesi Diyanet "Kur'an-ı Kerim (Rahle Boy)" PDF'ine göre: kapak + Fâtiha'dan başlar,
 * son cüzde Diyanet dizilimi Medine sayfalarından bir sayfa kayar.
 */
object MushafPdf {
    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null

    fun dosya(c: Context) = File(c.filesDir, "mushaf.pdf")
    fun varMi(c: Context) = dosya(c).length() > 100_000

    /** Uygulamanın (Medine) sayfa numarasından PDF sayfasına (1 tabanlı) */
    fun pdfSayfasi(medine: Int): Int = if (medine <= 588) medine + 1 else medine + 2

    @Synchronized
    private fun ac(c: Context): PdfRenderer? {
        renderer?.let { return it }
        return runCatching {
            val p = ParcelFileDescriptor.open(dosya(c), ParcelFileDescriptor.MODE_READ_ONLY)
            pfd = p; PdfRenderer(p).also { renderer = it }
        }.getOrNull()
    }

    @Synchronized
    fun sayfaSayisi(c: Context): Int = ac(c)?.pageCount ?: 0

    /** PDF dosyası geçerli mi (açılabiliyor ve sayfası var mı) */
    fun gecerli(c: Context): Boolean { kapat(); return sayfaSayisi(c) > 0 }

    /** Sayfayı verilen genişlikte çizer (arka planda çağrılmalı) */
    @Synchronized
    fun ciz(c: Context, pdfSayfa: Int, genislik: Int): Bitmap? = runCatching {
        val r = ac(c) ?: return null
        val i = (pdfSayfa - 1).coerceIn(0, r.pageCount - 1)
        r.openPage(i).use { s ->
            val yukseklik = (genislik.toLong() * s.height / s.width).toInt()
            val b = Bitmap.createBitmap(genislik, yukseklik, Bitmap.Config.ARGB_8888)
            b.eraseColor(Color.WHITE)
            s.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            b
        }
    }.getOrNull()

    @Synchronized
    fun kapat() {
        runCatching { renderer?.close() }; runCatching { pfd?.close() }
        renderer = null; pfd = null
    }

    fun sil(c: Context) { kapat(); dosya(c).delete() }
}
