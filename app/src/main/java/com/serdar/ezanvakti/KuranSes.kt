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
    private const val HOP = 160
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

    /** ses: 16 kHz tek kanal [-1, 1]. Dönen: [80 * T] satır düzeninde (mel-bant, zaman), T = len / 160 */
    fun hesapla(ses: FloatArray): Pair<FloatArray, Int> {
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
        val t = n / HOP
        val cikti = FloatArray(N_MEL * t)
        val guc = FloatArray(N_BIN)
        val kare = FloatArray(N_FFT)
        val sz = suzgec; val ct = cosT; val st = sinT; val w = pencere
        var enBuyuk = -100f
        for (f in 0 until t) {
            val bas = f * HOP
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
class Duyulan(val yazi: String, val olasilik: FloatArray, val zaman: FloatArray)

/** Mikrofonu kendisi dinler; sessizlikte (ya da 20 sn'de) konuşma parçasını verir. */
class KuranKayit(private val parcaHazir: (FloatArray) -> Unit, private val seviye: (Float) -> Unit = {},
                 private val ara: (FloatArray) -> Unit = {}) {   // konuşma sürerken ~2 sn'de bir o ana kadarki ses
    @Volatile private var calisiyor = false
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

    private fun dongu(k: AudioRecord) {
        val KARE = 320                       // 20 ms
        val kare = ShortArray(KARE)
        val tampon = ArrayList<FloatArray>()   // parçanın 20 ms'lik kareleri
        val enerji = ArrayList<Float>()
        val onceki = ArrayDeque<FloatArray>()  // konuşmadan önceki 300 ms
        var gurultu = 0.003f
        var konusma = false; var sessiz = 0; var sesli = 0; var sonAra = 0
        try {
            while (calisiyor) {
                var okunan = 0
                while (okunan < KARE && calisiyor) { val r = k.read(kare, okunan, KARE - okunan); if (r <= 0) break; okunan += r }
                if (okunan < KARE) break
                val f = FloatArray(KARE) { kare[it] / 32768f }
                var e = 0f; for (v in f) e += v * v
                val rms = sqrt(e / KARE)
                seviye(rms)
                val esik = max(gurultu * 3.2f, 0.006f)
                val ses = rms > esik
                if (!konusma) {
                    if (!ses) gurultu = gurultu * 0.97f + rms * 0.03f
                    onceki.addLast(f); if (onceki.size > 15) onceki.removeFirst()
                    if (ses) { sesli++; if (sesli >= 3) { konusma = true; tampon.addAll(onceki); onceki.forEach { enerji.add(0f) }; onceki.clear(); sessiz = 0 } }
                    else sesli = 0
                    continue
                }
                tampon.add(f); enerji.add(rms)
                sessiz = if (ses) 0 else sessiz + 1
                val sure = tampon.size * KARE / Mel.SR.toFloat()
                if (sessiz >= 35 && sure > 0.6f) {                      // 700 ms sessizlik: parça bitti
                    yolla(tampon, tampon.size - sessiz + 10)
                    tampon.clear(); enerji.clear(); konusma = false; sesli = 0; sonAra = 0
                } else if (sure >= 19f) {                                // uzun okumada son 3 sn'deki en sessiz yerden kes
                    val bas = max(0, enerji.size - 150)
                    var kes = enerji.size - 1
                    for (i in bas until enerji.size) if (enerji[i] < enerji[kes]) kes = i
                    yolla(tampon, kes + 1)
                    val kalan = ArrayList(tampon.subList(kes + 1, tampon.size)); val kalanE = ArrayList(enerji.subList(kes + 1, enerji.size))
                    tampon.clear(); tampon.addAll(kalan); enerji.clear(); enerji.addAll(kalanE); sonAra = 0
                } else if (tampon.size - sonAra >= 100 && sessiz < 5) {
                    sonAra = tampon.size
                    val n = tampon.size; val out = FloatArray(n * 320)
                    for (i in 0 until n) System.arraycopy(tampon[i], 0, out, i * 320, 320)
                    runCatching { ara(out) }
                }
            }
            if (konusma && tampon.size > 30) yolla(tampon, tampon.size)
        } finally {
            runCatching { k.stop() }; k.release()
        }
    }

    private fun yolla(kareler: List<FloatArray>, adet: Int) {
        val n = min(adet, kareler.size)
        if (n <= 0) return
        val out = FloatArray(n * 320)
        for (i in 0 until n) System.arraycopy(kareler[i], 0, out, i * 320, 320)
        runCatching { parcaHazir(out) }
    }
}
