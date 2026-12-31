package com.serdar.ezanvakti

import android.content.Context
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** İndirilen modeli çalıştırır: ses → Kur'an fonetik yazısı (CTC, 20 ms'de bir kare). */
class KuranCozucu private constructor(private val env: ai.onnxruntime.OrtEnvironment, private val oturum: ai.onnxruntime.OrtSession,
                                      private val semboller: List<String>) {
    companion object {
        /** config.json'daki sembol sırası; 0 = CTC boşluğu */
        val SEMBOLLER = listOf("ء", "ب", "ت", "ث", "ج", "ح", "خ", "د", "ذ", "ر", "ز", "س", "ش", "ص", "ض", "ط", "ظ", "ع", "غ", "ف",
            "ق", "ك", "ل", "م", "ن", "ه", "و", "ي", "ا", "ۦ", "ۥ", "َ", "ُ", "ِ", "۪", "ـ", "ٲ", "ڇ", "ں", "۾", "ۜ", "ؙ")
        private const val ON = 0.4f   // eğitim kayıtları baştan ve sondan sessizlikle başlar
        private const val HIZLI_HIZ = 9f      // saniyede bu kadar sesten sonrası hızlı okumadır
        private const val AGIR_HIZ = 7.5f     // bunun altına inince olağan çözmeye dönülür
        private const val HIZLI_ADIM = 100    // hızlı okumada mel adımı (olağanı 160): ses 1,6 kat yavaşlar

        fun ac(ctx: Context): KuranCozucu? = runCatching {
            if (!KuranModel.hazir(ctx)) return null
            val env = ai.onnxruntime.OrtEnvironment.getEnvironment()
            val ayar = ai.onnxruntime.OrtSession.SessionOptions().apply {
                // Yalnız temel iyileştirmeler: küçük derlemede olmayan özel işlemlere dönüştürme yapılmasın
                setOptimizationLevel(ai.onnxruntime.OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                setIntraOpNumThreads(max(1, min(4, Runtime.getRuntime().availableProcessors() - 1)))
            }
            KuranCozucu(env, env.createSession(KuranModel.dosya(ctx, KuranModel.MODEL).absolutePath, ayar), SEMBOLLER)
        }.getOrNull()
    }

    fun kapat() { runCatching { oturum.close() } }

    @Volatile private var hizli = false   // son okuma hızlıydı: ses baştan yavaşlatılarak çözülür

    /**
     * Sesi çözer. Model ağır okuyuşla eğitildiğinden hızlı okumada (hadr) sesleri yutar ve doğru okunan kelimeler
     * yanlış ya da atlanmış görünür: saniyedeki ses sayısı yüksekse ses, perdesi değişmeden yavaşlatılarak yeniden çözülür.
     */
    fun coz(ses: FloatArray): Duyulan {
        val d = coz(ses, if (hizli) HIZLI_ADIM else Mel.HOP)
        val h = hiz(d)
        if (hizli) { if (h in 0.1f..AGIR_HIZ) hizli = false; return d }
        if (h < HIZLI_HIZ) return d
        hizli = true
        return coz(ses, HIZLI_ADIM)
    }

    /** Saniyede duyulan ses sayısı; çok kısa parçada ölçülmez (0) */
    private fun hiz(d: Duyulan): Float {
        if (d.yazi.length < 12) return 0f
        val sure = d.zaman[d.yazi.length] - d.zaman[0]
        return if (sure > 0.5f) d.yazi.length / sure else 0f
    }

    private fun coz(ses: FloatArray, istenen: Int): Duyulan {
        // model en çok 3000 kare (olağan adımla 30 sn) alır: uzun parça sığacak kadar yavaşlatılır
        val melAdim = min(Mel.HOP, max(istenen, ses.size / 2900 + 1))
        val lead = (Mel.SR * ON).toInt() * melAdim / Mel.HOP; val on = lead / Mel.SR.toFloat()
        val x = FloatArray(ses.size + 2 * lead); System.arraycopy(ses, 0, x, lead, ses.size)
        val (mel, tTum) = Mel.hesapla(x, melAdim)
        val t = min(3000, tTum / 2 * 2)
        val girdi = FloatArray(Mel.N_MEL * t)
        for (m in 0 until Mel.N_MEL) System.arraycopy(mel, m * tTum, girdi, m * t, t)
        val melT = ai.onnxruntime.OnnxTensor.createTensor(env, java.nio.FloatBuffer.wrap(girdi), longArrayOf(1, Mel.N_MEL.toLong(), t.toLong()))
        val rT = ai.onnxruntime.OnnxTensor.createTensor(env, java.nio.LongBuffer.wrap(longArrayOf(0L)), longArrayOf(1))
        try {
            oturum.run(mapOf("mel" to melT, "riwaya" to rT)).use { r ->
                @Suppress("UNCHECKED_CAST")
                val lp = (r[0].value as Array<Array<FloatArray>>)[0]
                val adim = x.size.toFloat() / Mel.SR / lp.size
                val sb = StringBuilder(); val ol = ArrayList<Float>(); val zm = ArrayList<Float>(); val kr = ArrayList<Int>()
                var onceki = 0; var son = -1
                for (f in lp.indices) {
                    val satir = lp[f]; var en = 0
                    for (i in 1 until satir.size) if (satir[i] > satir[en]) en = i
                    if (en != 0) son = f
                    if (en != onceki && en != 0) {
                        sb.append(semboller[en - 1]); ol.add(exp(satir[en])); kr.add(f); zm.add((f + 0.5f) * adim - on)
                    }
                    onceki = en
                }
                zm.add(if (son >= 0) (son + 1) * adim - on else 0f)
                return Duyulan(sb.toString(), ol.toFloatArray(), zm.toFloatArray(), SesKaniti(lp, kr.toIntArray()))
            }
        } finally { melT.close(); rT.close() }
    }
}

/** Bir ayetin beklenen Hafs okunuşu (quran-transcript ile önceden hesaplanmış). */
class AyetRef(val sure: Int, val ayet: Int, val kelimeler: List<String>, val ph: String, val aralik: List<IntArray>, val birimler: List<Birim>)

class Birim(val s: Int, val e: Int, val tur: Int, val kelime: Int, val hedef: Int, val kural: Int, val harf: Char)

/**
 * Okuma notu: agir = açık hata (lahn-i celî), değilse tecvid inceliği (lahn-i hafî).
 * kolay = ezberin "Tecvidli kolay" seviyesinde de hata sayılır (yanlış harf, hareke, şedde, yapılmayan med, çok kısa med…);
 * false ise yalnız "Tecvidli zor"da sayılır (gunne, kalkale, biraz kısa med, fazladan ses gibi).
 */
class OkumaNotu(val kelime: Int, val kural: String, val agir: Boolean, val mesaj: String, val kolay: Boolean = true,
                val fark: Float = Float.MAX_VALUE)   // duyulan okunuş sese beklenenden ne kadar daha çok uyuyor (log); küçükse model kararsızdır

object Fonetik {
    const val DOSYA = "kuran_fonetik.tsv.gz"
    private val onbellek = HashMap<Int, Map<Int, AyetRef>>()

    /** Bir surenin tüm ayetleri (dosya akış hâlinde okunur, yalnız o sure tutulur) */
    @Synchronized fun sure(ctx: Context, sure: Int): Map<Int, AyetRef>? {
        onbellek[sure]?.let { return it }
        val f = KuranModel.dosya(ctx, DOSYA)
        if (!f.exists()) return null
        val m = HashMap<Int, AyetRef>()
        val bas = "$sure\t"
        GZIPInputStream(f.inputStream()).bufferedReader(Charsets.UTF_8).useLines { satirlar ->
            for (l in satirlar) {
                if (!l.startsWith(bas)) { if (m.isNotEmpty()) break else continue }
                val p = l.split('\t')
                if (p.size < 5) continue
                val ar = p[4].split(',').map { x -> val ab = x.split('-'); intArrayOf(ab[0].toInt(), ab[1].toInt()) }
                val bl = if (p.size > 5 && p[5].isNotEmpty()) p[5].split(';').mapNotNull { u ->
                    val q = u.split('.'); if (q.size < 7) null
                    else Birim(q[0].toInt(), q[1].toInt(), q[2].toInt(), q[3].toInt(), q[4].toInt(), q[5].toInt(), q[6].firstOrNull() ?: ' ')
                } else emptyList()
                m[p[1].toInt()] = AyetRef(sure, p[1].toInt(), p[2].split(' '), p[3], ar, bl)
            }
        }
        if (onbellek.size > 6) onbellek.clear()
        onbellek[sure] = m
        return m
    }
}

/**
 * Duyulanı beklenen okunuşla harf harf hizalar, kelime kelime değerlendirir ve tecvid notları çıkarır.
 * Hisnlabs/tajweed-v2 deposundaki imam.py kural motorunun (Apache-2.0) Kotlin uyarlaması.
 */
object KuranHakem {
    private const val UZUN = "اۥۦ"
    private const val HAREKE = "َُِ"
    private const val ONSET = 3
    private const val DURAK = 0.7f    // bu kadar sessizlik vakıf sayılır (sn)
    private const val KANIT = 8f     // harf notu için duyulanın beklenenden en az bu kadar daha olası olması gerekir (log)
    var ATLAMA = 3; var UZATMA = 1   // hizalama maliyetleri (değiştirme 4 üzerinden)
    val TURLER = listOf("madd", "qalqalah", "ikhfa", "iqlab", "ghunnah", "idgham_ghunnah", "shadda", "idgham")
    // kural kodu (1'den) → (kabul edilen hareke sayıları, Türkçe adı)
    private val MEDLER = listOf(
        setOf(2) to "Tabii med", setOf(2, 4, 5) to "Med-i munfasıl", setOf(4, 5, 6) to "Med-i muttasıl",
        setOf(4, 5, 6) to "Med-i muttasıl (vakıfta)", setOf(6) to "Med-i lâzım", setOf(2, 4, 6) to "Med-i ârız",
        setOf(2, 4, 6) to "Med-i lîn", setOf(2) to "Med-i bedel", setOf(4, 6) to "Hemzeli lîn")
    private const val TABII = 1; private const val LIN = 7; private const val LIN_H = 9
    private val HAREKE_ADI = mapOf('َ' to "üstün", 'ُ' to "ötre", 'ِ' to "esre")
    private const val ALTI = 8.3f; private const val BES = 7.0f

    /** Bir okuma penceresi: art arda ayetlerin beklenen okunuşu, başı belli bir kelimeden */
    class Pencere(val ph: String, val aralik: List<IntArray>, val birimler: List<Birim>,
                  val kaynak: List<IntArray>,   // pencere kelimesi → (ayet sırası, ayetteki uthmani kelime)
                  val ayetSonu: BooleanArray)   // pencere kelimesi ayetin son kelimesi mi

    fun pencere(refler: List<AyetRef>, ilkKelime: Int, enFazlaSes: Int = 700): Pencere? {
        val sb = StringBuilder(); val ar = ArrayList<IntArray>(); val br = ArrayList<Birim>()
        val kay = ArrayList<IntArray>(); val son = ArrayList<Boolean>()
        for ((ai, r) in refler.withIndex()) {
            val w0 = if (ai == 0) ilkKelime.coerceIn(0, r.kelimeler.size) else 0
            if (w0 >= r.kelimeler.size) continue
            val kes = r.aralik[w0][0]
            val o = sb.length - kes
            val k0 = ar.size - w0
            sb.append(r.ph, kes, r.ph.length)
            for (w in w0 until r.kelimeler.size) {
                ar.add(intArrayOf(r.aralik[w][0] + o, r.aralik[w][1] + o)); kay.add(intArrayOf(ai, w)); son.add(w == r.kelimeler.size - 1)
            }
            for (b in r.birimler) if (b.s >= kes && b.kelime >= w0) br.add(Birim(b.s + o, b.e + o, b.tur, b.kelime + k0, b.hedef, b.kural, b.harf))
            if (sb.length >= enFazlaSes) break
        }
        if (ar.isEmpty()) return null
        return Pencere(sb.toString(), ar, br, kay, son.toBooleanArray())
    }

    class Sonuc(val okunanKelime: Int,             // pencereden kaç kelime okundu
                val durum: IntArray,               // her okunan kelime: 1 doğru, 2 hatalı, 3 okunmadı
                val notlar: List<List<OkumaNotu>>, // her okunan kelimenin notları
                val duyulanParca: List<String>,    // her kelimede duyulan fonetik parça
                val bitis: FloatArray = FloatArray(0),   // her okunan kelimenin seste bittiği an (sn)
                val fazla: Map<Int, String> = emptyMap(), // w kelimesinden sonra fazladan okunan (metinde olmayan) kelime
                val baslangic: FloatArray = FloatArray(0),  // her okunan kelimenin seste başladığı an (sn)
                val durakHata: BooleanArray = BooleanArray(0))  // durulan kelimede bambaşka bir kelime duyuldu (durum yine 1 kalır)

    /**
     * Duyulanın pencerenin başından nereye kadar okunduğunu bulur ve değerlendirir.
     * Duyulanın başındaki, pencereye uymayan sesler (bir önceki kelimeyi tekrar okuma, yarım kalmış parça)
     * yarı fiyatına atlanabilir.
     */
    fun degerlendir(p: Pencere, d0: Duyulan, tempo: ArrayList<Float>? = null): Sonuc {
        val n = p.ph.length; val m0 = d0.yazi.length
        if (m0 == 0) return Sonuc(0, IntArray(0), emptyList(), emptyList())
        val h0 = d0.yazi
        // Yarı serbest hizalama: duyulanın (baştan atlanan kısmı dışında) tamamı, beklenenin bir başlangıç parçasıyla.
        // Maliyetler 4 kat: değiştirme / düşme / ekleme 4, uzun ünlü (med) farkı UZATMA, duyulanın başından atlama 3.
        val ATLA = ATLAMA; val UZAT = UZATMA
        var onceki = IntArray(m0 + 1) { it * ATLA }; var oncekiB = IntArray(m0 + 1) { it }
        val sonSutun = IntArray(n + 1); val sonBas = IntArray(n + 1)
        sonSutun[0] = m0 * ATLA; sonBas[0] = m0   // hiçbir şey okunmadı: tümü atlandı
        for (i in 1..n) {
            val su = IntArray(m0 + 1); val sb = IntArray(m0 + 1)
            su[0] = 4 * i; sb[0] = 0
            val c = p.ph[i - 1]
            val dus = if (c in UZUN) UZAT else 4   // med uzunluğu tecvid notunda ölçülür; hizalamada ucuz
            for (j in 1..m0) {
                val hj = h0[j - 1]
                var en = onceki[j - 1] + if (c == hj) 0 else 4; var bas = oncekiB[j - 1]
                if (onceki[j] + dus < en) { en = onceki[j] + dus; bas = oncekiB[j] }
                val ek = if (hj in UZUN) UZAT else 4
                if (su[j - 1] + ek < en) { en = su[j - 1] + ek; bas = sb[j - 1] }
                su[j] = en; sb[j] = bas
            }
            sonSutun[i] = su[m0]; sonBas[i] = sb[m0]; onceki = su; oncekiB = sb
        }
        // en az bir ses okunmuş sayılır; hiç uymayan parça aşağıdaki kelime sayımında elenir
        var bitis = 1
        for (i in 1..n) if (sonSutun[i] <= sonSutun[bitis]) bitis = i
        val j0 = if (bitis == 0) m0 else sonBas[bitis]
        val d = if (j0 <= 0) d0 else d0.sondan(j0)
        val h = d.yazi; val m = h.length
        if (m == 0) return Sonuc(0, IntArray(0), emptyList(), emptyList())
        // bitiş bir kelimenin ortasındaysa: yarısından çoğu okunduysa kelime okunmuş sayılır
        var k = 0
        while (k < p.aralik.size && p.aralik[k][1] <= bitis) k++
        if (k < p.aralik.size) {
            val (a, b) = p.aralik[k][0] to p.aralik[k][1]
            if (b > a && bitis - a > (b - a) * 0.6) k++
        }
        if (k == 0) return Sonuc(0, IntArray(0), emptyList(), emptyList())
        val kesP = p.aralik[k - 1][1]
        val ref = p.ph.substring(0, kesP)
        val ara = p.aralik.subList(0, k)
        val bir = p.birimler.filter { it.e <= kesP && it.kelime < k }
        val notlar = dinle(ref, ara, bir, h, d.olasilik, d.zaman, tempo, kanit = d.kanit)
        val sinir = sinirlar(ref, h)
        val parca = (0 until k).map { w -> h.substring(sinir[p.aralik[w][0]].coerceIn(0, m), sinir[p.aralik[w][1]].coerceIn(0, m)) }
        val durum = IntArray(k) { w ->
            val l = notlar[w]
            when {
                l.any { it.kural == "word" } -> 3
                // ezberde kelime doğru hatırlanmışsa söyleyiş farkı hata değil nottur (mor gösterilir)
                l.any { it.agir } && !iskeletYakin(p.ph.substring(p.aralik[w][0], p.aralik[w][1]), parca[w]) && !tekrarli(p, w, parca[w]) -> 2
                else -> 1
            }
        }
        // ayet ortasında durulan kelimenin (parçanın sonu ya da arkasından uzun sessizlik gelen) vakıf okunuşu
        // farklıdır: harf ve tecvid notu verilmez
        val durak = BooleanArray(k) { w ->
            if (p.ayetSonu[w]) false
            else if (w == k - 1) true
            else {
                val j = sinir[p.aralik[w][1]]
                j in 1 until m && j < d.zaman.size && d.zaman[j] - d.zaman[j - 1] >= DURAK
            }
        }
        // kelime doğruysa modelin kararsız kaldığı harf, hareke ve şedde farkı yazılmaz (doğru okuyana haksız uyarı olmasın)
        val ayiklanmis = notlar.mapIndexed { w, l -> if (durak[w]) l.filter { it.kural == "word" } else if (durum[w] == 1) l.filter { it.fark >= KANIT } else l }
        val durakHata = BooleanArray(k) { w -> durak[w] && durum[w] == 2 && baskaKelime(p.ph.substring(p.aralik[w][0], p.aralik[w][1]), parca[w]) }
        for (w in 0 until k) if (durak[w] && durum[w] == 2) durum[w] = 1
        val bit = FloatArray(k) { w -> val j = sinir[p.aralik[w][1]].coerceIn(0, d.zaman.size - 1); d.zaman[j] }
        val bas = FloatArray(k) { w -> val j = sinir[p.aralik[w][0]].coerceIn(0, d.zaman.size - 1); d.zaman[j] }
        return Sonuc(k, durum, ayiklanmis, parca, bit, fazlaKelimeler(p, ref, h, k, parca), bas, durakHata)
    }

    var FAZLA_EN_AZ = 3   // fazladan kelime sayılması için gereken ünsüz sayısı

    /**
     * İki kelime arasına giren, metinde olmayan sesler: en az FAZLA_EN_AZ ünsüz varsa fazladan okunmuş kelimedir.
     * Komşu kelimenin tekrarı ya da yarım başlangıcı (kekeleme, düzeltme) sayılmaz.
     */
    fun fazlaKelimeler(p: Pencere, ref: String, h: String, k: Int, parca: List<String>): Map<Int, String> {
        val f = HashMap<Int, String>()
        fun komsu(w: Int) = if (w in 0 until p.aralik.size) iskelet(p.ph.substring(p.aralik[w][0], p.aralik[w][1])) else ""
        fun tekrarMi(ek: String, w: Int): Boolean {   // komşu kelimenin tekrarı ya da yarım başlangıcı fazlalık sayılmaz
            for (x in listOf(w - 1, w, w + 1)) {
                val kk = komsu(x); if (kk.isEmpty()) continue
                if (mesafe(kk, ek) <= 1 || kk.startsWith(ek) || kk.endsWith(ek)) return true
            }
            return false
        }
        // 1) iki kelime arasına giren sesler
        for (o in bloklar(ref, h)) {
            if (o.tur != 'i') continue
            val w = (0 until k - 1).firstOrNull { abs(p.aralik[it][1] - o.i1) <= 1 } ?: continue
            val got = h.substring(o.j1, o.j2); val ig = iskelet(got)
            if (ig.length < FAZLA_EN_AZ || tekrarMi(ig, w)) continue
            f[w] = got
        }
        // 2) kelimenin duyulan parçası beklenenden çok uzun: beklenen başta, arkasında başka kelime var
        for (w in 0 until k - 1) {
            if (f.containsKey(w)) continue
            val e = komsu(w); val pi = iskelet(parca[w])
            if (e.isEmpty() || pi.length < e.length + FAZLA_EN_AZ) continue
            val izin = if (e.length >= IZIN_ALTI) 2 else if (e.length >= IZIN_UC) 1 else 0
            var en = -1; var enM = Int.MAX_VALUE
            for (L in maxOf(1, e.length - izin)..minOf(pi.length - FAZLA_EN_AZ, e.length + izin)) {
                val m = mesafe(e, pi.substring(0, L)); if (m < enM) { enM = m; en = L }
            }
            if (en < 0 || enM > izin) continue
            val ek = pi.substring(en)
            if (ek.length < FAZLA_EN_AZ || tekrarMi(ek, w)) continue
            // ham sesten yaklaşık kuyruk: iskeletin kalan oranı kadar
            val raw = parca[w]; val bas = (raw.length * en / pi.length.toFloat()).toInt().coerceIn(0, raw.length)
            f[w] = raw.substring(bas)
        }
        return f
    }

    // Okuyucuların sık karıştırdığı yakın sesler aynı sınıfta (ezberde kelimeyi doğru hatırlamak esas)
    private val SINIF: Map<Char, Char> = HashMap<Char, Char>().apply {
        for (g in listOf("دتطض", "ذزظ", "سصث", "كقغ", "هحخ", "ءع")) for (c in g) put(c, g[0])
    }
    var IZIN_UC = 2; var IZIN_ALTI = 5   // iskelet uzunluğuna göre izin verilen fark: 1 ve 2

    /** Harf iskeleti: yalnız ünsüzler, yakın sesler birleşik, şedde tek harf */
    fun iskelet(s: String): String {
        val o = StringBuilder()
        for (c in s) {
            if (c !in 'ء'..'ي' || c in UZUN || c == 'ا') continue
            val x = SINIF[c] ?: c
            if (o.isEmpty() || o.last() != x) o.append(x)
        }
        return o.toString()
    }

    /** Duyulan kelime, beklenen kelimenin harf iskeletine (yakın sesler dahil) yeterince uyuyor mu */
    fun iskeletYakin(bek: String, duy: String): Boolean {
        val a = iskelet(bek); val b = iskelet(duy)
        if (a.isEmpty()) return true
        val izin = if (a.length >= IZIN_ALTI) 2 else if (a.length >= IZIN_UC) 1 else 0
        return mesafe(a, b) <= izin
    }

    /** Kelime doğru okunmuş, arkasından kendisi ya da sonraki kelime iki kez okunmuş (tekrar hata değildir) */
    private fun tekrarli(p: Pencere, w: Int, duy: String): Boolean {
        val a = iskelet(p.ph.substring(p.aralik[w][0], p.aralik[w][1])); val b = iskelet(duy)
        if (a.length < 2 || b.length < a.length + 2 || mesafe(a, b.substring(0, a.length)) > (if (a.length >= IZIN_ALTI) 1 else 0)) return false
        val ek = b.substring(a.length)
        return (w..w + 1).any { it < p.aralik.size && iskelet(p.ph.substring(p.aralik[it][0], p.aralik[it][1])).let { k -> k.length >= 2 && mesafe(k, ek) <= if (k.length >= IZIN_ALTI) 1 else 0 } }
    }

    /** Duyulan, beklenen kelimenin vakıf ya da yarım okunuşu olamayacak kadar başka mı (ünsüzlerin çoğu tutmuyor) */
    fun baskaKelime(bek: String, duy: String): Boolean {
        val a = iskelet(bek); val b = iskelet(duy)
        if (a.length < 2 || b.length < 2 || a.startsWith(b)) return false
        return mesafe(a, b) >= max(2, (max(a.length, b.length) * 3 + 4) / 5)
    }

    /** İki fonetik ya da sade Arapça metnin harf iskeletleri arasındaki fark */
    fun iskeletMesafe(a: String, b: String) = mesafe(iskelet(a), iskelet(b))

    /** İki fonetik yazı arasındaki harf farkı sayısı */
    fun sesMesafe(a: String, b: String) = mesafe(a, b)

    private fun mesafe(a: String, b: String): Int {
        var o = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val s = IntArray(b.length + 1); s[0] = i
            for (j in 1..b.length) s[j] = min(min(o[j] + 1, s[j - 1] + 1), o[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            o = s
        }
        return o[b.length]
    }

    // ---- Levenshtein işlem blokları (equal / replace / delete / insert), python-Levenshtein opcodes gibi
    class Blok(val tur: Char, val i1: Int, val i2: Int, val j1: Int, val j2: Int)   // tur: = r d i

    fun bloklar(a: String, b: String): List<Blok> {
        val n = a.length; val m = b.length
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) for (j in 1..m)
            dp[i][j] = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        val ops = ArrayList<Char>()
        var i = n; var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && a[i - 1] == b[j - 1] && dp[i][j] == dp[i - 1][j - 1]) { ops.add('='); i--; j-- }
            else if (i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + 1) { ops.add('r'); i--; j-- }
            else if (i > 0 && dp[i][j] == dp[i - 1][j] + 1) { ops.add('d'); i-- }
            else { ops.add('i'); j-- }
        }
        ops.reverse()
        val l = ArrayList<Blok>()
        i = 0; j = 0; var x = 0
        while (x < ops.size) {
            val t = ops[x]; val i1 = i; val j1 = j
            while (x < ops.size && ops[x] == t) { if (t != 'i') i++; if (t != 'd') j++; x++ }
            l.add(Blok(t, i1, i, j1, j))
        }
        return l
    }

    /** s[i] = beklenen yazıdaki i konumunun duyulandaki karşılığı */
    fun sinirlar(ref: String, h: String): IntArray {
        val b = IntArray(ref.length + 1)
        for (o in bloklar(ref, h)) for (k in o.i1..o.i2)
            b[k] = o.j1 + if (o.i2 > o.i1) ((k - o.i1).toDouble() * (o.j2 - o.j1) / (o.i2 - o.i1)).roundToInt() else 0
        b[ref.length] = h.length
        return b
    }

    private fun dizi(h: String, a: Int, b: Int, c: Char): Triple<Int, Int, Int> {
        var k = -1
        for (x in a until b) if (x in h.indices && h[x] == c) { k = x; break }
        if (k < 0) return Triple(0, a, a)
        var s = k; var e = k
        while (s > 0 && h[s - 1] == c) s--
        while (e < h.length && h[e] == c) e++
        return Triple(e - s, s, e)
    }

    private fun sure(h: String, z: FloatArray, s: Int, e: Int): Float {
        val a = if (s > 0 && h[s - 1] in HAREKE) z[s - 1] else z[s]
        return max(0f, z[min(e, z.size - 1)] - a)
    }

    /** Model harflerini ekranda okunur hâle getirir ve Türkçe cümle içinde yönü karışmasın diye yalıtır */
    fun ar(s: String): String {
        val o = StringBuilder()
        for (c in s) {
            val d = when (c) { 'ۥ' -> 'و'; 'ۦ' -> 'ي'; 'ٲ' -> 'ا'; '۪' -> 'ِ'; else -> c }
            if (d in "ںڇ۾ؙۜـ") continue
            if (o.isNotEmpty() && o.last() == d) continue
            o.append(d)
        }
        var t = o.toString()
        if (t.isEmpty()) return "—"
        if (t[0] in HAREKE || t[0] == 'ْ' || t[0] == 'ّ') t = "\u25CC" + t
        return "\u2068" + t + "\u2069"
    }

    private fun sade(s: String): String {
        val o = StringBuilder()
        for (c in s) if (o.isEmpty() || o.last() != c) o.append(c)
        return o.toString().filter { it !in UZUN && it !in "ںڇ۾" }
    }

    private fun hareke(n: Int) = if (n == 0) "medsiz" else "$n hareke"

    /**
     * ref: beklenen yazı, ara: kelime aralıkları, bir: tecvid birimleri, h: duyulan.
     * Emin olunmayan seslerdeki (olasılık < 0,3; açık hatada < 0,7) notlar verilmez.
     */
    fun dinle(ref: String, ara: List<IntArray>, bir: List<Birim>, h: String, ol: FloatArray, z: FloatArray,
              tempo: ArrayList<Float>?, enAz: Float = 0.3f, enAzCeli: Float = 0.7f, kanit: SesKaniti? = null): List<List<OkumaNotu>> {
        val b = sinirlar(ref, h)
        val notlar = List(ara.size) { ArrayList<OkumaNotu>() }
        val kapsandi = BooleanArray(ref.length)
        fun emin(hs: Int, he: Int, esik: Float = enAz): Boolean {
            if (ol.isEmpty()) return true
            val a = max(0, hs - 1); val e = min(ol.size, he + 1)
            if (a >= e) return true
            for (i in a until e) if (ol[i] < esik) return false
            return true
        }
        /** Duyulanın [a, b) sesleri, onların yerine bek okunmuş olmasından ne kadar daha olası (çevredeki 3'er sesle birlikte ölçülür) */
        fun fark(a: Int, b: Int, bek: String): Float {
            val k = kanit ?: return Float.MAX_VALUE
            val s = max(0, a - 3); val e = min(h.length, b + 3)
            if (s >= e || e > k.kare.size) return Float.MAX_VALUE
            val ilk = if (s > 0) k.kare[s - 1] + 1 else 0
            val son = if (e < k.kare.size) k.kare[e] else min(k.lp.size, k.kare[e - 1] + 6)
            fun dizi(x: String) = IntArray(x.length) { KuranCozucu.SEMBOLLER.indexOf(x[it].toString()) + 1 }
            return k.puan(dizi(h.substring(s, e)), ilk, son) - k.puan(dizi(h.substring(s, a) + bek + h.substring(b, e)), ilk, son)
        }
        fun ekle(w: Int, kural: String, agir: Boolean, hs: Int, he: Int, mesaj: String, kolay: Boolean = true, fark: Float = Float.MAX_VALUE) {
            if (!emin(hs, he)) return
            notlar[w].add(OkumaNotu(w, kural, agir, mesaj, kolay, fark))
        }
        fun kelimeAt(i: Int): Int { for ((k, r) in ara.withIndex()) if (i >= r[0] && i < r[1]) return k; return ara.size - 1 }
        fun fazlaNun(u: Birim, hs: Int, he: Int) =
            h.substring(max(0, hs - 2).coerceAtMost(h.length), he.coerceIn(0, h.length)).count { it == 'ن' } >
                ref.substring(max(0, u.s - 2), u.e).count { it == 'ن' }

        // tempo: bu parçadaki tabii medlerin ortanca süresinin yarısı = bir hareke
        val birHareke: Float? = run {
            if (z.size != h.length + 1) return@run null
            val dogal = ArrayList<Float>()
            for (u in bir) if (u.tur == 0 && u.kural == TABII && u.kelime != ara.size - 1) {
                val (n, s, e) = dizi(h, max(0, b[u.s] - 1), min(h.length, b[u.e] + 1), u.harf)
                if (n in 1..3) dogal.add(sure(h, z, s, e))
            }
            val iyi = dogal.filter { it > 0.08f && it < 2f }
            tempo?.let { it.addAll(iyi); while (it.size > 40) it.removeAt(0) }
            val kaynak = if (iyi.size >= 2) iyi else if (tempo != null && tempo.size >= 3) tempo else emptyList()
            if (kaynak.isEmpty()) null else kaynak.sorted()[kaynak.size / 2] / 2
        }

        val medGorulen = HashMap<Int, ArrayList<Pair<Int, Int>>>()
        for (u in bir) {
            for (x in u.s until u.e) if (x in kapsandi.indices) kapsandi[x] = true
            val hs = b[u.s]; val he = b[u.e]
            when (TURLER.getOrNull(u.tur)) {
                "madd" -> {
                    if (u.kural !in 1..MEDLER.size) continue
                    var (n, rs, re) = dizi(h, max(0, hs - 1), min(h.length, he + 1), u.harf)
                    if ((u.kural == LIN || u.kural == LIN_H) && n > 0) n++
                    val sembol = n
                    if (birHareke != null && n in 4..5 && z.size == h.length + 1) {
                        val tc = sure(h, z, rs, re) / birHareke
                        n = if (tc >= ALTI) 6 else if (tc >= BES) 5 else 4
                    }
                    val (izin, ad) = MEDLER[u.kural - 1]
                    val yakin = izin.minByOrNull { abs(it - n) } ?: 2
                    medGorulen.getOrPut(u.kural) { ArrayList() }.add(u.kelime to sembol)
                    if (n == 0 && u.kural != LIN && u.kural != LIN_H) ekle(u.kelime, "madd", true, hs, he, "$ad yapılmadı: ses uzatılmalı",
                        fark = if (he >= hs) fark(hs, he, u.harf.toString().repeat(2)) else Float.MAX_VALUE)
                    else if (abs(n - yakin) > 1 && emin(hs, he)) {
                        val ist = if (u.hedef in izin) u.hedef else yakin
                        // kolayda 3 harekeye kadar sapma hoş görülür (ör. 6 yerine 2 hata, 4 ya da 5 yerine 2 kabul)
                        notlar[u.kelime].add(OkumaNotu(u.kelime, "madd", false,
                            "$ad ${if (n > yakin) "uzun" else "kısa"}: ${hareke(ist)} yerine ${hareke(n)}", abs(n - yakin) > 3))
                    }
                }
                "qalqalah" -> if ('ڇ' !in h.substring(max(0, hs - 1).coerceAtMost(h.length), min(h.length, he + 1))) {
                    val harf = if (u.s > 0) ref[u.s - 1] else ' '
                    // kolayda kalkale hata sayılmaz, mor not olarak gösterilir
                    ekle(u.kelime, "qalqalah", false, hs, he, "$harf harfinde kalkale belli değil", false)
                }
                "ikhfa" -> {
                    val (n, _, _) = dizi(h, hs, max(he, hs + 1), 'ں')
                    if (n == 0 && 'ن' in h.substring(hs.coerceAtMost(h.length), min(h.length, he + 1))) ekle(u.kelime, "ikhfa", false, hs, he, "İhfa: nun açık okundu, gunneyle gizlenmeli")
                    else if (n in 1 until u.hedef - 1) ekle(u.kelime, "ikhfa", false, hs, he, "İhfa: gunne kısa", false)
                }
                "iqlab" -> if ('۾' !in h.substring(max(0, hs - 1).coerceAtMost(h.length), min(h.length, he + 1)))
                    ekle(u.kelime, "iqlab", false, hs, he, "İklab: nun, be harfinden önce gunneli mime döner", emin(hs, he, 0.85f))
                "ghunnah", "idgham_ghunnah" -> {
                    val (n, _, _) = dizi(h, max(0, hs - 1), min(h.length, he + 1), u.harf)
                    if (u.tur == 5 && u.harf != 'ن' && fazlaNun(u, hs, he)) ekle(u.kelime, "idgham", false, hs, he, "İdğam: nun okundu, ${u.harf} harfine katılmalı")
                    // kısa ya da eksik gunne kolayda hata sayılmaz (mor not), zorda sayılır
                    else if (n < u.hedef) ekle(u.kelime, TURLER[u.tur], false, hs, he, if (u.tur == 4) "Gunne kısa: genizden 2 hareke tutulmalı" else "Gunneli idğam: gunne eksik", false)
                }
                "shadda", "idgham" -> {
                    val (n, rs, re) = dizi(h, max(0, hs - 1), min(h.length, he + 1), u.harf)
                    if (u.tur == 7 && fazlaNun(u, hs, he)) ekle(u.kelime, "idgham", false, hs, he, "İdğam: nun okundu, ${u.harf} harfine katılmalı")
                    else if (n == 1) ekle(u.kelime, "shadda", true, hs, he, "${u.harf} üzerindeki şedde okunmadı", fark = fark(rs, re, u.harf.toString().repeat(2)))
                }
            }
        }

        // kuralların açıklamadığı farklar: başka harf, başka hareke, düşen ya da fazla ses
        for (o in bloklar(ref, h)) {
            if (o.tur == '=') continue
            val bek = ref.substring(o.i1, o.i2); val got = h.substring(o.j1, o.j2)
            if (o.i2 > o.i1 && (o.i1 until o.i2).all { kapsandi[it] } &&
                (got.isEmpty() || got.all { it in bek || it in UZUN || it in "ڇں۾نم" })) continue
            if (o.tur == 'i' && bir.any { it.tur == 0 && it.s <= o.i1 && o.i1 <= it.e && got.all { c -> c == it.harf } }) continue
            val w = kelimeAt(o.i1)
            if (o.i1 < ONSET) continue
            val ec = sade(bek); val gc = sade(got)
            if (ec == gc) continue
            if (!emin(o.j1, o.j2, enAzCeli)) continue
            when {
                o.tur == 'r' && ec.length == 1 && gc.length == 1 && ec[0] in HAREKE && gc[0] in HAREKE ->
                    notlar[w].add(OkumaNotu(w, "vowel", true, "Hareke yanlış\nOlması gereken: ${HAREKE_ADI[ec[0]]}\nSenin okuduğun: ${HAREKE_ADI[gc[0]]}", fark = fark(o.j1, o.j2, bek)))
                o.tur == 'r' -> notlar[w].add(OkumaNotu(w, "letter", true, "Yanlış okundu\nOlması gereken: ${ar(bek)}\nSenin okuduğun: ${ar(got)}", fark = fark(o.j1, o.j2, bek)))
                o.tur == 'd' -> { if (bek.length == 1 && (bek[0] in UZUN || bek[0] in HAREKE)) continue
                    notlar[w].add(OkumaNotu(w, "dropped", true, "Okunmayan ses: ${ar(bek)}", fark = fark(o.j1, o.j2, bek))) }
                o.tur == 'i' -> {
                    if (o.i1 == 0 || o.i1 == ref.length) continue
                    if (got.all { it in UZUN }) { if (got.length >= 2) notlar[w].add(OkumaNotu(w, "madd_added", false, "Med olmayan yerde ses uzatıldı", false)); continue }
                    if (got.length == 1 && got[0] in HAREKE) continue
                    // fazladan ses çoğu zaman nefes ya da tanıma gürültüsüdür: kolayda hata sayılmaz
                    notlar[w].add(OkumaNotu(w, "added", true, "Fazladan okunan ses: ${ar(got)}", false))
                }
            }
        }

        // sesleri (neredeyse) hiç duyulmayan kelime okunmamıştır
        for ((k, r) in ara.withIndex()) {
            val (a, e) = r[0] to r[1]
            if (e > a && b[e] - b[a] <= max(0, (e - a) / 4)) { notlar[k].clear(); notlar[k].add(OkumaNotu(k, "word", true, "Bu kelime duyulmadı")) }
        }

        // aynı tür med her yerde aynı uzunlukta okunmalı
        for ((kural, gor) in medGorulen) {
            if (kural !in listOf(2, 3, 6, 8) || gor.size < 2) continue
            val uz = gor.map { it.second }.filter { it > 0 }
            if (uz.isEmpty() || uz.max() - uz.min() < 2) continue
            val ort = uz.average().roundToInt()
            val w = gor.maxBy { abs(it.second - ort) }.first
            notlar[w].add(OkumaNotu(w, "madd_uneven", false, "${MEDLER[kural - 1].second}: her yerde aynı uzunlukta olmalı (${uz.joinToString(" / ")})", false))
        }
        return notlar
    }

    /**
     * Uygulamanın kelimeleri (quran-simple) ile uthmani kelimeleri harf iskeletinden eşler.
     * Dönen: her uygulama kelimesi için [ilk, son] uthmani kelime sırası.
     */
    fun kelimeEsle(uygulama: List<String>, uthmani: List<String>): List<IntArray> {
        val a = StringBuilder(); val aw = ArrayList<Int>()
        uygulama.forEachIndexed { i, w -> Ezber.normal(w).forEach { a.append(it); aw.add(i) } }
        val u = StringBuilder(); val uw = ArrayList<Int>()
        uthmani.forEachIndexed { i, w -> Ezber.normal(w).forEach { u.append(it); uw.add(i) } }
        val es = IntArray(a.length) { -1 }
        for (o in bloklar(a.toString(), u.toString())) if (o.tur == '=' || o.tur == 'r')
            for (x in 0 until (o.i2 - o.i1)) if (o.j1 + x < o.j2) es[o.i1 + x] = uw[o.j1 + x]
        val sonuc = ArrayList<IntArray>()
        var onceki = 0
        for (i in uygulama.indices) {
            val l = es.indices.filter { aw[it] == i && es[it] >= 0 }.map { es[it] }
            val r = if (l.isEmpty()) intArrayOf(onceki, onceki) else intArrayOf(l.min(), l.max())
            onceki = r[1]; sonuc.add(r)
        }
        return sonuc
    }

    /** Pencere sonucunun uygulama kelimelerine (quran-simple) çevrilmiş hâli */
    class UygulamaSonucu(val son: Int, val durum: IntArray, val notlar: List<List<OkumaNotu>>, val duyulan: Array<String?>,
                         val bitis: Float = -1f,   // açılan son kelimenin seste bittiği an (sn), yoksa -1
                         val fazla: Map<Int, String> = emptyMap(),   // uygulama kelimesinden (0'dan) sonra fazladan okunan
                         val zamanlar: List<FloatArray> = emptyList(),   // her uygulama kelimesinin seste [başı, sonu] (sn)
                         val durakHata: List<Boolean> = emptyList())     // durulan kelimede bambaşka bir kelime duyuldu

    /**
     * @param esle pencerenin ilk ayetinden başlayarak her ayet için uygulama kelimesi → uthmani [ilk, son]
     * @param ilkKelime ilk ayette imlecin bulunduğu uygulama kelimesi
     */
    fun uygulamayaCevir(p: Pencere, s: Sonuc, esle: List<List<IntArray>>, ilkKelime: Int): UygulamaSonucu {
        val yer = HashMap<Int, Int>()
        for ((wp, k) in p.kaynak.withIndex()) yer[k[0] * 10000 + k[1]] = wp
        val durum = ArrayList<Int>(); val notlar = ArrayList<List<OkumaNotu>>(); val duy = ArrayList<String?>()
        val verildi = HashSet<Int>(); val fazla = HashMap<Int, String>(); val zm = ArrayList<FloatArray>(); val dh = ArrayList<Boolean>()
        var enSon = -1
        dis@ for ((ai, l) in esle.withIndex()) {
            for (x in (if (ai == 0) ilkKelime else 0) until l.size) {
                val r = l[x]
                val wps = ArrayList<Int>()
                for (u in r[0]..r[1]) wps.add(yer[ai * 10000 + u] ?: break@dis)
                if (wps.isEmpty() || wps.max() >= s.okunanKelime) break@dis
                enSon = max(enSon, wps.max())
                zm.add(floatArrayOf(s.baslangic.getOrElse(wps.min()) { -1f }, s.bitis.getOrElse(wps.max()) { -1f }))
                s.fazla[wps.max()]?.let { fazla[durum.size] = it }
                dh.add(wps.any { s.durakHata.getOrElse(it) { false } })
                val d = wps.map { s.durum[it] }.distinct()
                durum.add(if (d.size == 1) d[0] else 2)
                val n = ArrayList<OkumaNotu>()
                for (wp in wps) if (verildi.add(wp)) n.addAll(s.notlar[wp])
                notlar.add(n)
                duy.add(wps.distinct().joinToString("") { s.duyulanParca[it] }.ifEmpty { null })
            }
        }
        return UygulamaSonucu(durum.size, durum.toIntArray(), notlar, duy.toTypedArray(), if (enSon >= 0) s.bitis.getOrElse(enSon) { -1f } else -1f,
            fazla.filterKeys { it < durum.size - 1 }, zm, dh)
    }

    private const val ISTIAZE = "ءَعُۥۥذُبِللَااهِمِنَششَيطَاانِررَجِۦۦم"
    private const val BESMELE = "بِسمِللَااهِررَحمَاانِررَحِۦۦم"

    /** h, g'nin bir baş parçasına en çok ne kadar benziyor (en az işlem sayısı) */
    private fun basMesafe(g: String, h: String): Int {
        var en = h.length
        var o = IntArray(h.length + 1) { it }
        for (c in g) {
            val s = IntArray(h.length + 1); s[0] = o[0] + 1
            for (j in 1..h.length) s[j] = min(min(o[j] + 1, s[j - 1] + 1), o[j - 1] + if (c == h[j - 1]) 0 else 1)
            o = s
            if (o[h.length] < en) en = o[h.length]
        }
        return en
    }

    /**
     * Girişi ayıklanmış duyulan, henüz bitmemiş Eûzü ya da besmele mi ("eûzü billâhi mine…")? Okuyan daha sûreye gelmemiştir.
     * beklenen: okunacak yerin fonetik yazısı; duyulan ona daha çok benziyorsa giriş sayılmaz.
     */
    fun girisSuruyor(h: String, sure: Int, beklenen: String): Boolean {
        if (h.isEmpty()) return true
        val m = min(basMesafe(ISTIAZE, h), if (sure != 1 && sure != 9) basMesafe(BESMELE, h) else h.length)
        return m <= h.length * 0.35 && m < basMesafe(beklenen.take(h.length + 20), h)
    }

    /** Sure başında okunan Eûzü ve (Fâtiha ile Tevbe dışında) besmeleyi duyulandan çıkarır. */
    fun girisAyikla(d: Duyulan, sure: Int): Duyulan {
        var x = d
        for (g in listOfNotNull(ISTIAZE, if (sure != 1 && sure != 9) BESMELE else null)) {
            val h = x.yazi; val m = h.length
            if (m == 0) break
            // g'nin duyulanın başıyla en iyi eşleştiği yer (uzatma farkları birkaç işlem tutar)
            var onceki = IntArray(m + 1) { it }
            for (i in 1..g.length) {
                val su = IntArray(m + 1); su[0] = i
                for (j in 1..m) su[j] = min(min(onceki[j] + 1, su[j - 1] + 1), onceki[j - 1] + if (g[i - 1] == h[j - 1]) 0 else 1)
                onceki = su
            }
            var en = 0
            for (j in 0..m) if (onceki[j] < onceki[en]) en = j
            if (en == 0 || onceki[en] > g.length * 0.3) continue
            x = x.sondan(en)
        }
        return x
    }
}
