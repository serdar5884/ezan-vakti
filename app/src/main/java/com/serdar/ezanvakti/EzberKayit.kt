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

    /**
     * Parçaları sırayla çalar (öncekini durdurur); payla kelimenin başı ve sonu kesilmez.
     * Mikrofon ses tanıma ayarında (otomatik yükseltme olmadan) dinlediğinden kayıt çok kısıktır:
     * çalarken konuşma düzeyine yükseltilir. Hiçbir şey çalınamazsa hata(açıklama) çağrılır.
     */
    fun cal(parcalar: List<SesParca>, pay: Float = 0.3f, hata: (String) -> Unit = {}, bitti: () -> Unit = {}) {
        durdur()
        val no = ++calmaNo
        Thread {
            var calindi = false; var neden = "Bu yerin kaydı bulunamadı"
            try {
                for (p in parcalar) {
                    if (no != calmaNo) return@Thread
                    val b = runCatching { p.dosya.readBytes() }.getOrNull()
                    val n = (b?.size ?: 0) / 2
                    if (b == null || n < SR / 20) continue
                    val a = ((p.bas - pay).coerceAtLeast(0f) * SR).toInt().coerceIn(0, n)
                    val e = (if (p.bit == Float.MAX_VALUE) n else ((p.bit + pay) * SR).toInt()).coerceIn(a, n)
                    if (e - a < SR / 20) continue
                    val k = kazanc(b, n)
                    if (k == 0f) { neden = "Kayıtta ses yok"; continue }
                    if (oynat(yukselt(b, a, e, k), no)) calindi = true else if (no == calmaNo) neden = "Kayıt çalınamadı"
                }
            } catch (_: Exception) { neden = "Kayıt çalınamadı"
            } finally { if (no == calmaNo) { if (!calindi) hata(neden); bitti() } }
        }.start()
    }

    /** Parçadaki konuşmanın düzeyini (20 ms'lik karelerin en yüksek onda biri) yaklaşık -17 dB'ye getiren çarpan; ses yoksa 0 */
    fun kazanc(b: ByteArray, n: Int): Float {
        val kare = SR / 50
        val d = FloatArray(n / kare) { i ->
            var t = 0.0
            for (j in i * kare until (i + 1) * kare) { val v = ornek(b, j); t += (v * v).toDouble() }
            Math.sqrt(t / kare).toFloat()
        }
        if (d.isEmpty()) return 0f
        d.sort()
        val konusma = d[(d.size * 9 / 10).coerceAtMost(d.size - 1)]
        return if (konusma < 0.00008f) 0f else (0.14f / konusma).coerceIn(1f, 80f)
    }

    private fun ornek(b: ByteArray, i: Int) = ((b[2 * i].toInt() and 0xFF) or (b[2 * i + 1].toInt() shl 8)) / 32768f

    /** Yükseltilmiş ses: tepe noktaları yumuşak sınırlanır; başa ve sona sessizlik eklenir (hoparlör geç açılınca ilk ve son hece yutulmasın) */
    private fun yukselt(b: ByteArray, a: Int, e: Int, k: Float): ShortArray {
        val bas = SR / 5; val son = SR / 4; val gecis = SR / 100
        val o = ShortArray(bas + (e - a) + son)
        for (i in a until e) {
            var v = ornek(b, i) * k
            val m = Math.abs(v)
            if (m > 0.7f) v = Math.signum(v) * (0.7f + 0.28f * Math.tanh(((m - 0.7f) / 0.28f).toDouble()).toFloat())
            val kenar = minOf(i - a, e - 1 - i)
            if (kenar < gecis) v *= kenar / gecis.toFloat()
            o[bas + i - a] = (v * 32767f).toInt().toShort()
        }
        return o
    }

    /** Sesi sonuna kadar çalar; başka kayıt başlatılırsa ya da durdurulursa keser. Gerçekten çaldıysa true */
    private fun oynat(o: ShortArray, no: Int): Boolean {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(o.size * 2).build()
        try {
            if (t.write(o, 0, o.size) != o.size || t.state != AudioTrack.STATE_INITIALIZED) return false
            calan = t
            t.play()
            // Süreye değil çalınan yere bakılır: ses yolu geç açılan telefonlarda kayıt erken kesilmez
            val sinir = System.currentTimeMillis() + o.size * 1000L / SR + 3000
            var yer = 0
            while (no == calmaNo && System.currentTimeMillis() < sinir) {
                yer = maxOf(yer, t.playbackHeadPosition)
                if (yer >= o.size || t.playState != AudioTrack.PLAYSTATE_PLAYING) break
                Thread.sleep(40)
            }
            return yer > 0
        } finally {
            if (calan === t) calan = null
            runCatching { t.stop() }; t.release()
        }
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
