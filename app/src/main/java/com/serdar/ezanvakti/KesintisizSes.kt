package com.serdar.ezanvakti

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Tekrarsız dinleme için ayet sesleri. Hafız kayıtlarında her ayet ayrı MP3'tür ve başında, sonunda sessizlik vardır;
 * arka arkaya çalınınca ayet aralarında duraklama duyulur. Burada ses çözülür, uçlardaki sessizlik kırpılır ve
 * WAV olarak önbelleğe yazılır (MP3'ün aksine WAV'da oynatıcının eklediği boşluk da olmaz).
 */
object KesintisizSes {
    private const val EN_UZUN_SN = 240          // daha uzun ayet çözülmez (bellek), MP3'ü çalınır
    private const val SAKLANAN = 8              // önbellekte tutulan en çok ayet

    private fun klasor(ctx: Context) = File(ctx.cacheDir, "kesintisiz").apply { mkdirs() }

    /** Kırpılmış sesi hazırlar (gerekirse indirir). Arka planda çağrılır; hazırlanamazsa null. */
    fun hazirla(ctx: Context, hafiz: String, sure: Int, ayet: Int): File? = runCatching {
        val hedef = File(klasor(ctx), "%s_%03d%03d.wav".format(hafiz, sure, ayet))
        if (hedef.length() > 44) { hedef.setLastModified(System.currentTimeMillis()); return hedef }
        if (!SesOnbellek.indir(ctx, hafiz, sure, ayet)) return null
        val (ses, hiz) = coz(SesOnbellek.kaynak(ctx, hafiz, sure, ayet)) ?: return null
        val r = kirp(ses, hiz) ?: return null
        val gecici = File(klasor(ctx), "${hedef.name}.${System.nanoTime()}.tmp")
        wavYaz(gecici, ses, r, hiz)
        if (!gecici.renameTo(hedef)) { gecici.delete(); return null }
        klasor(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.drop(SAKLANAN)?.forEach { it.delete() }
        hedef
    }.getOrNull()

    /** MP3 → tek kanallı 16 bit ses ve örnekleme hızı */
    private fun coz(yol: String): Pair<ShortArray, Int>? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(yol)
            val iz = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(iz)
            val f = ex.getTrackFormat(iz)
            if (f.containsKey(MediaFormat.KEY_DURATION) && f.getLong(MediaFormat.KEY_DURATION) > EN_UZUN_SN * 1_000_000L) return null
            var hiz = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var kanal = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!).also { codec = it }
            c.configure(f, null, null, 0)
            c.start()
            var ses = ShortArray(hiz * 15); var n = 0
            val bilgi = MediaCodec.BufferInfo()
            var girdiBitti = false
            var bos = 0
            while (true) {
                if (!girdiBitti) {
                    val g = c.dequeueInputBuffer(10_000)
                    if (g >= 0) {
                        val boy = ex.readSampleData(c.getInputBuffer(g)!!, 0)
                        if (boy < 0) { c.queueInputBuffer(g, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); girdiBitti = true }
                        else { c.queueInputBuffer(g, 0, boy, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = c.dequeueOutputBuffer(bilgi, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    hiz = c.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    kanal = c.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (o >= 0) {
                    bos = 0
                    val b = c.getOutputBuffer(o)!!
                    b.position(bilgi.offset); b.limit(bilgi.offset + bilgi.size)
                    val s = b.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val kare = s.remaining() / kanal
                    if (n + kare > ses.size) ses = ses.copyOf(maxOf(ses.size * 2, n + kare))
                    for (i in 0 until kare) { var t = 0; for (k in 0 until kanal) t += s.get(); ses[n++] = (t / kanal).toShort() }
                    c.releaseOutputBuffer(o, false)
                    if (bilgi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    if (n > EN_UZUN_SN * hiz) return null
                } else if (++bos > 500) return null      // çözücü takıldı
            }
            return ses.copyOf(n) to hiz
        } finally {
            codec?.let { runCatching { it.stop() }; it.release() }
            ex.release()
        }
    }

    /**
     * Sesin duyulan bölümü. Eşik ayetin en gür yerine göredir (yaklaşık −36 dB): kısık kayıtta da çalışır,
     * uzayan son hece kesilmesin diye sonda 60 ms pay kalır. Ses yoksa null.
     */
    fun kirp(ses: ShortArray, hiz: Int): IntRange? {
        val pen = hiz / 100                              // 10 ms
        if (pen == 0 || ses.size < pen * 10) return null
        val guc = DoubleArray(ses.size / pen) { p ->
            var t = 0.0
            for (i in p * pen until (p + 1) * pen) t += ses[i].toDouble() * ses[i]
            Math.sqrt(t / pen)
        }
        val esik = (guc.maxOrNull() ?: 0.0) * 0.016
        if (esik < 1.0) return null
        val ilk = guc.indexOfFirst { it > esik }; val son = guc.indexOfLast { it > esik }
        return (ilk * pen - hiz / 50).coerceAtLeast(0)..((son + 1) * pen + hiz * 6 / 100).coerceAtMost(ses.size - 1)
    }

    private fun wavYaz(f: File, ses: ShortArray, r: IntRange, hiz: Int) {
        val n = r.last - r.first + 1
        val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16)
        b.putShort(1).putShort(1).putInt(hiz).putInt(hiz * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(n * 2)
        // Uçlarda çok kısa açılma ve sönme: ek yerinde çıtırtı olmasın
        val ac = minOf(hiz / 100, n / 4); val kapa = minOf(hiz * 3 / 100, n / 4)
        for (i in 0 until n) {
            val k = minOf(1f, if (ac > 0) i / ac.toFloat() else 1f, if (kapa > 0) (n - 1 - i) / kapa.toFloat() else 1f)
            b.putShort((ses[r.first + i] * k).toInt().toShort())
        }
        RandomAccessFile(f, "rw").use { it.setLength(0); it.write(b.array()) }
    }
}
