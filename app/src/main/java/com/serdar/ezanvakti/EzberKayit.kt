package com.serdar.ezanvakti

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.io.File
import java.util.concurrent.Executors

/** Ezberde okunan sesin bir parçası: dosya içinde [bas, bit] saniye */
class SesParca(val dosya: File, val bas: Float, val bit: Float)

/**
 * Ezber okumalarının sesi yalnız bu telefonda saklanır (hatalı yeri kendi sesinden dinlemek için).
 * Her oturum bir klasör: parça dosyaları (16 kHz, 16 bit PCM) ve kelime dizini (index.tsv).
 * Hiçbir yere gönderilmez, yedeğe ve cihaz aktarımına da girmez. Eskiler kendiliğinden silinir.
 */
object EzberKayit {
    private const val SR = 16000
    private const val EN_COK_OTURUM = 30
    private const val EN_COK_BAYT = 80L * 1024 * 1024
    private const val EN_COK_GUN = 30
    private val yazici = Executors.newSingleThreadExecutor()
    @Volatile private var calan: AudioTrack? = null
    @Volatile private var calmaNo = 0

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ezber", Context.MODE_PRIVATE)
    fun acik(ctx: Context) = sp(ctx).getBoolean("sesSakla", true)
    fun setAcik(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("sesSakla", v).apply()

    private fun kok(ctx: Context) = File(ctx.filesDir, "ezber_ses")
    private fun oturumlar(ctx: Context) = (kok(ctx).listFiles()?.filter { it.isDirectory } ?: emptyList()).sortedByDescending { it.name }

    /** Yeni oturum klasörü (adı: zaman_sure); eski kayıtlar temizlenir */
    fun yeniOturum(ctx: Context, sure: Int): File {
        val d = File(kok(ctx), "${System.currentTimeMillis()}_$sure")
        yazici.execute { runCatching { temizle(ctx) }; d.mkdirs() }
        return d
    }

    /** Parça sesini dosyaya yazar (arka planda); dosyayı hemen döner */
    fun parcaYaz(dir: File, sira: Int, ses: FloatArray): File {
        val f = File(dir, "p$sira.pcm")
        yazici.execute {
            runCatching {
                dir.mkdirs()
                val b = ByteArray(ses.size * 2)
                for (i in ses.indices) {
                    val v = (ses[i].coerceIn(-1f, 1f) * 32767f).toInt()
                    b[2 * i] = (v and 0xFF).toByte(); b[2 * i + 1] = (v shr 8 and 0xFF).toByte()
                }
                f.writeBytes(b)
            }
        }
        return f
    }

    /** Kelimenin sesteki yerini dizine yazar */
    fun kelimeYaz(dir: File, ayet: Int, kelime: String, durum: Int, p: SesParca) {
        val satir = "$ayet\t$kelime\t$durum\t${p.dosya.name}\t${p.bas}\t${p.bit}\n"
        yazici.execute { runCatching { dir.mkdirs(); File(dir, "index.tsv").appendText(satir) } }
    }

    /** Bir kelimenin en son hatalı okunuşu (yoksa en son okunuşu) */
    fun bul(ctx: Context, sure: Int, ayet: Int, kelime: String): SesParca? {
        val n = Ezber.normal(kelime)
        var yedek: SesParca? = null
        for (d in oturumlar(ctx)) {
            if (!d.name.endsWith("_$sure")) continue
            val f = File(d, "index.tsv"); if (!f.exists()) continue
            val l = runCatching { f.readLines() }.getOrNull() ?: continue
            for (s in l.asReversed()) {
                val p = s.split('\t'); if (p.size < 6 || p[0].toIntOrNull() != ayet || Ezber.normal(p[1]) != n) continue
                val sp = SesParca(File(d, p[3]), p[4].toFloatOrNull() ?: continue, p[5].toFloatOrNull() ?: continue)
                if (!sp.dosya.exists()) continue
                if (p[2] != "1") return sp
                if (yedek == null) yedek = sp
            }
        }
        return yedek
    }

    /** Oturumun tüm parçaları sırayla */
    fun hepsi(dir: File): List<SesParca> =
        (dir.listFiles()?.filter { it.name.endsWith(".pcm") } ?: emptyList())
            .sortedBy { it.name.removePrefix("p").removeSuffix(".pcm").toIntOrNull() ?: 0 }
            .map { SesParca(it, 0f, Float.MAX_VALUE) }

    /** Parçaları sırayla çalar (öncekini durdurur); payla kelimenin başı ve sonu kesilmez */
    fun cal(parcalar: List<SesParca>, pay: Float = 0.25f, bitti: () -> Unit = {}) {
        durdur()
        val no = ++calmaNo
        Thread {
            try {
                for (p in parcalar) {
                    if (no != calmaNo) return@Thread
                    val b = runCatching { p.dosya.readBytes() }.getOrNull() ?: continue
                    val n = b.size / 2
                    val a = ((p.bas - pay).coerceAtLeast(0f) * SR).toInt().coerceIn(0, n)
                    val e = (if (p.bit == Float.MAX_VALUE) n else ((p.bit + pay) * SR).toInt()).coerceIn(a, n)
                    if (e - a < SR / 20) continue
                    val t = AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes((e - a) * 2).build()
                    calan = t
                    t.write(b, a * 2, (e - a) * 2)
                    t.play()
                    val ms = (e - a) * 1000L / SR
                    var g = 0L
                    while (g < ms + 100 && no == calmaNo) { Thread.sleep(50); g += 50 }
                    runCatching { t.stop() }; t.release()
                    if (calan === t) calan = null
                }
            } catch (_: Exception) {
            } finally { if (no == calmaNo) bitti() }
        }.start()
    }

    fun durdur() { calmaNo++; calan?.let { runCatching { it.pause(); it.flush() } } }

    fun boyut(ctx: Context): Long = kok(ctx).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun hepsiniSil(ctx: Context) { runCatching { kok(ctx).deleteRecursively() } }

    /** En yeni oturumlar kalır: en çok 30 oturum, 30 gün ve 80 MB */
    private fun temizle(ctx: Context) {
        val simdi = System.currentTimeMillis()
        var toplam = 0L
        oturumlar(ctx).forEachIndexed { i, d ->
            val zaman = d.name.substringBefore('_').toLongOrNull() ?: 0L
            val b = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            toplam += b
            if (i >= EN_COK_OTURUM || simdi - zaman > EN_COK_GUN * 86_400_000L || toplam > EN_COK_BAYT) d.deleteRecursively()
        }
    }
}
