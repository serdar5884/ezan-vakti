package com.serdar.ezanvakti

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Whisper'ın 80 bantlı log-mel özelliği (16 kHz, 25 ms pencere, 10 ms adım), 30 sn dolgusuz. */
object Mel {
    const val SR = 16000
    private const val N_FFT = 400
    const val HOP = 160
    const val N_MEL = 80
    private const val N_BIN = N_FFT / 2 + 1

    private val pencere by lazy { FloatArray(N_FFT) { (0.5 - 0.5 * cos(2 * PI * it / N_FFT)).toFloat() } }
    private val cosT by lazy { FloatArray(N_BIN * N_FFT) { val k = it / N_FFT; val n = it % N_FFT; cos(2 * PI * k * n / N_FFT).toFloat() } }
    private val sinT by lazy { FloatArray(N_BIN * N_FFT) { val k = it / N_FFT; val n = it % N_FFT; sin(2 * PI * k * n / N_FFT).toFloat() } }

    /** librosa'nın slaney mel süzgeçleri (fmin 0, fmax 8000), [80][201] */
    val suzgec: Array<FloatArray> by lazy {
        fun hzMel(f: Double): Double {
            val fsp = 200.0 / 3; val minLogHz = 1000.0; val minLogMel = minLogHz / fsp; val adim = ln(6.4) / 27
            return if (f >= minLogHz) minLogMel + ln(f / minLogHz) / adim else f / fsp
        }
        fun melHz(m: Double): Double {
            val fsp = 200.0 / 3; val minLogHz = 1000.0; val minLogMel = minLogHz / fsp; val adim = ln(6.4) / 27
            return if (m >= minLogMel) minLogHz * kotlin.math.exp(adim * (m - minLogMel)) else fsp * m
        }
        val mMax = hzMel(SR / 2.0)
        val melF = DoubleArray(N_MEL + 2) { melHz(mMax * it / (N_MEL + 1)) }
        val fft = DoubleArray(N_BIN) { SR / 2.0 * it / (N_BIN - 1) }
        Array(N_MEL) { i ->
            val enorm = 2.0 / (melF[i + 2] - melF[i])
            FloatArray(N_BIN) { k ->
                val alt = (fft[k] - melF[i]) / (melF[i + 1] - melF[i])
                val ust = (melF[i + 2] - fft[k]) / (melF[i + 2] - melF[i + 1])
                (max(0.0, min(alt, ust)) * enorm).toFloat()
            }
        }
    }

    /** ses: 16 kHz tek kanal [-1, 1]. Dönen: [80 * T] satır düzeninde (mel-bant, zaman), T = len / adim. Adım küçültülürse ses, perdesi değişmeden yavaşlatılmış gibi olur. */
    fun hesapla(ses: FloatArray, adim: Int = HOP): Pair<FloatArray, Int> {
        val pad = N_FFT / 2
        val n = ses.size
        val x = FloatArray(n + 2 * pad) { i ->
            val j = i - pad
            when {
                n == 0 -> 0f
                j < 0 -> ses[min(n - 1, -j)]                 // yansıtarak dolgu
                j >= n -> ses[max(0, 2 * (n - 1) - j)]
                else -> ses[j]
            }
        }
        val t = n / adim
        val cikti = FloatArray(N_MEL * t)
        val guc = FloatArray(N_BIN)
        val kare = FloatArray(N_FFT)
        val sz = suzgec; val ct = cosT; val st = sinT; val w = pencere
        var enBuyuk = -100f
        for (f in 0 until t) {
            val bas = f * adim
            for (i in 0 until N_FFT) kare[i] = x[bas + i] * w[i]
            for (k in 0 until N_BIN) {
                var re = 0f; var im = 0f; val o = k * N_FFT
                for (i in 0 until N_FFT) { val v = kare[i]; re += v * ct[o + i]; im -= v * st[o + i] }
                guc[k] = re * re + im * im
            }
            for (m in 0 until N_MEL) {
                val s = sz[m]; var toplam = 0f
                for (k in 0 until N_BIN) toplam += s[k] * guc[k]
                val l = log10(max(toplam, 1e-10f))
                cikti[m * t + f] = l
                if (l > enBuyuk) enBuyuk = l
            }
        }
        val alt = enBuyuk - 8f
        for (i in cikti.indices) cikti[i] = (max(cikti[i], alt) + 4f) / 4f
        return cikti to t
    }
}

/** Modelin duyduğu: Kur'an fonetik yazısı, her sembolün olasılığı ve zamanı (sn; sonda son sesin bitişi). */
class Duyulan(val yazi: String, val olasilik: FloatArray, val zaman: FloatArray, val kanit: SesKaniti? = null) {
    /** Baştaki n ses atılmış hâli */
    fun sondan(n: Int) = Duyulan(yazi.substring(n), olasilik.copyOfRange(min(n, olasilik.size), olasilik.size),
        zaman.copyOfRange(min(n, zaman.size), zaman.size), kanit?.let { SesKaniti(it.lp, it.kare.copyOfRange(min(n, it.kare.size), it.kare.size)) })
}

/**
 * Modelin her karedeki bütün ses olasılıkları (log; 0 = CTC boşluğu) ve duyulan her sesin karesi.
 * Bir yer için iki okunuştan hangisinin sese ne kadar daha çok uyduğu buradan ölçülür.
 */
class SesKaniti(val lp: Array<FloatArray>, val kare: IntArray) {
    /** lp'nin [a, b) karelerinde bu ses dizisinin okunmuş olmasının log olasılığı (CTC ileri yönlü toplam) */
    fun puan(dizi: IntArray, a: Int, b: Int): Float {
        val s = IntArray(dizi.size * 2 + 1) { if (it % 2 == 0) 0 else dizi[it / 2] }
        var o = FloatArray(s.size) { Float.NEGATIVE_INFINITY }
        o[0] = lp[a][0]; if (s.size > 1) o[1] = lp[a][s[1]]
        for (t in a + 1 until b) {
            val y = FloatArray(s.size)
            for (i in s.indices) {
                var v = o[i]
                if (i > 0) v = topla(v, o[i - 1])
                if (i > 1 && s[i] != 0 && s[i] != s[i - 2]) v = topla(v, o[i - 2])
                y[i] = v + lp[t][s[i]]
            }
            o = y
        }
        return if (s.size > 1) topla(o[s.size - 1], o[s.size - 2]) else o[0]
    }

    private fun topla(a: Float, b: Float): Float {
        if (a == Float.NEGATIVE_INFINITY) return b
        if (b == Float.NEGATIVE_INFINITY) return a
        return max(a, b) + kotlin.math.ln(1f + kotlin.math.exp(-kotlin.math.abs(a - b)))
    }
}

/** Mikrofonu kendisi dinler; sessizlikte (ya da 20 sn'de) konuşma parçasını verir. */
class KuranKayit(private val parcaHazir: (FloatArray) -> Unit, private val seviye: (Float) -> Unit = {},
                 private val ara: (FloatArray) -> Unit = {}) {   // konuşma sürerken ~2 sn'de bir o ana kadarki ses
    @Volatile private var calisiyor = false
    /** Şu an konuşma duyuluyor mu */
    @Volatile var konusuyor = false; private set
    private var is_: Thread? = null

    @SuppressLint("MissingPermission")
    fun baslat(): Boolean {
        if (calisiyor) return true
        val enAz = AudioRecord.getMinBufferSize(Mel.SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (enAz <= 0) return false
        val k = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, Mel.SR, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, max(enAz, Mel.SR))
        }.getOrNull() ?: return false
        if (k.state != AudioRecord.STATE_INITIALIZED) { k.release(); return false }
        runCatching { k.startRecording() }.onFailure { k.release(); return false }
        calisiyor = true
        is_ = Thread({ dongu(k) }, "kuran-kayit").apply { start() }
        return true
    }

    fun durdur() { calisiyor = false; is_ = null }

    /** Kaydı bırakır: yarım kalan konuşma işlenmez */
    @Volatile private var birakildi = false
    fun birak() { birakildi = true; durdur() }

    private fun dongu(k: AudioRecord) {
        val b = KonusmaBolucu({ if (!birakildi) parcaHazir(it) }, { if (!birakildi) ara(it) })
        val kare = ShortArray(KonusmaBolucu.KARE)
        try {
            while (calisiyor) {
                var okunan = 0
                while (okunan < kare.size && calisiyor) { val r = k.read(kare, okunan, kare.size - okunan); if (r <= 0) break; okunan += r }
                if (okunan < kare.size) break
                val f = FloatArray(kare.size) { kare[it] / 32768f }
                val r = b.kare(f); konusuyor = b.konusma
                seviye(r)
            }
            if (!birakildi) b.bitir()
        } finally {
            runCatching { k.stop() }; k.release()
        }
    }
}

/**
 * 20 ms'lik karelerden konuşma parçalarını ayırır (enerjiye göre); mikrofondan bağımsız, sınanabilir.
 * Gürültü tabanı yalnız konuşma dışındaki karelerden ölçülür (sessiz telefonlarda da konuşma yakalanır).
 * Konuşmaya girmek için tabanın 3 katı, konuşmada kalmak için 2 katı yeter; ayrıca parçanın en yüksek
 * sesinin %4'ünün altı sessizdir. Böylece ayet sonundaki kısık uzatma ve gunne kesilmez.
 */
class KonusmaBolucu(private val parcaHazir: (FloatArray) -> Unit, private val ara: (FloatArray) -> Unit = {}) {
    companion object {
        const val KARE = 320            // 20 ms
        private const val SESSIZLIK = 35 // 700 ms sessizlik parçayı bitirir
        private const val KUYRUK = 20    // parçanın sonunda bırakılan sessizlik (400 ms)
    }
    private val tampon = ArrayList<FloatArray>()   // parçanın 20 ms'lik kareleri
    private val enerji = ArrayList<Float>()
    private val onceki = ArrayDeque<FloatArray>()  // konuşmadan önceki 300 ms
    private var taban = -1f; private var tepe = 0f
    var konusma = false; private set
    private var sessiz = 0; private var sesli = 0; private var sonAra = 0

    /** Bir kare işler; ses seviyesini (RMS) döner. */
    fun kare(f: FloatArray): Float {
        var e = 0f; for (v in f) e += v * v
        val rms = sqrt(e / KARE)
        if (taban < 0f) taban = rms
        val gir = max(taban * 3f, 0.0015f)
        val kal = max(taban * 2f, 0.001f)
        if (!konusma) {
            taban = if (rms < taban) taban * 0.8f + rms * 0.2f else taban * 0.995f + rms * 0.005f
            onceki.addLast(f); if (onceki.size > 15) onceki.removeFirst()
            if (rms > gir) {
                sesli++
                if (sesli >= 3) { konusma = true; tepe = rms; tampon.addAll(onceki); onceki.forEach { _ -> enerji.add(0f) }; onceki.clear(); sessiz = 0 }
            } else sesli = 0
            return rms
        }
        tampon.add(f); enerji.add(rms)
        tepe = max(tepe * 0.999f, rms)
        sessiz = if (rms > kal && rms > tepe * 0.04f) 0 else sessiz + 1
        val sure = tampon.size * KARE / Mel.SR.toFloat()
        if (sessiz >= SESSIZLIK && sure > 0.6f) {               // parça bitti
            yolla(tampon, tampon.size - sessiz + KUYRUK)
            tampon.clear(); enerji.clear(); konusma = false; sesli = 0; sonAra = 0
        } else if (sure >= 19f) {                                // uzun okumada son 3 sn'deki en sessiz yerden kes
            val bas = max(0, enerji.size - 150)
            var kes = enerji.size - 1
            for (i in bas until enerji.size) if (enerji[i] < enerji[kes]) kes = i
            // 19 sn boyunca hiç sessizlik yoksa taban gürültünün altında kalmıştır: en sessiz 200 ms'ye çek
            var enAz = Float.MAX_VALUE
            for (i in 10 until enerji.size) { var t = 0f; for (j in i - 10 until i) t += enerji[j]; enAz = min(enAz, t / 10) }
            if (enAz != Float.MAX_VALUE && enAz > kal) taban = max(taban, enAz * 0.7f)
            yolla(tampon, kes + 1)
            val kalan = ArrayList(tampon.subList(kes + 1, tampon.size)); val kalanE = ArrayList(enerji.subList(kes + 1, enerji.size))
            tampon.clear(); tampon.addAll(kalan); enerji.clear(); enerji.addAll(kalanE); sonAra = 0
        } else if (tampon.size - sonAra >= 100 && sessiz < 5) {
            sonAra = tampon.size
            runCatching { ara(birlestir(tampon, tampon.size)) }
        }
        return rms
    }

    /** Kayıt bitince yarım kalan konuşmayı verir. */
    fun bitir() { if (konusma && tampon.size > 30) yolla(tampon, tampon.size) }

    private fun birlestir(kareler: List<FloatArray>, n: Int): FloatArray {
        val out = FloatArray(n * KARE)
        for (i in 0 until n) System.arraycopy(kareler[i], 0, out, i * KARE, KARE)
        return out
    }

    private fun yolla(kareler: List<FloatArray>, adet: Int) {
        val n = min(adet, kareler.size)
        if (n <= 0) return
        runCatching { parcaHazir(birlestir(kareler, n)) }
    }
}
