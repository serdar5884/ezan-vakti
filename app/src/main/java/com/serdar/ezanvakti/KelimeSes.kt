package com.serdar.ezanvakti

import android.content.Context
import java.io.File

/**
 * Ayet kaydının içinden tek kelimeyi çalmak için kelime zamanları (Saad el-Gâmidî, everyayah.com Ghamadi_40kbps).
 * Zamanlar: QuranLab "quran-audio" (huggingface.co/datasets/quranlab/quran-audio), CC BY 4.0.
 */
object KelimeSes {
    const val KAYNAK = "Kelime zamanları: QuranLab quran-audio (huggingface.co/datasets/quranlab/quran-audio), CC BY 4.0"
    private const val ADRES = "https://datasets-server.huggingface.co/rows?dataset=quranlab%2Fquran-audio&config=saad-al-ghamdi&split=train&length=1&offset="

    /** Diyanet yazımı ile Uthmani yazımın kelime ayrımı farklı olan ayetler ("يَا اَيُّهَا" iki, "يَـٰٓأَيُّهَا" tek kelime) */
    private var esle: Map<Int, List<String>>? = null
    private fun esleme(ctx: Context): Map<Int, List<String>> = esle ?: synchronized(this) {
        esle ?: ctx.assets.open("kelime_esle.txt").bufferedReader().useLines { ls ->
            ls.filter { it.isNotBlank() }.associate { l -> val p = l.split('|'); (p[0].toInt() * 1000 + p[1].toInt()) to p[2].split(',') }
        }.also { esle = it }
    }

    /**
     * Diyanet metnindeki kelime sırası (1'den) → Uthmani kelime sırası [ilk, son].
     * İşaretler: "b5" = 5. ve 6. kelime tek kelimeye, "a5" = 5. kelime iki kelimeye karşılık gelir.
     */
    fun uthmani(isaretler: List<String>, kelime: Int): IntArray {
        var kayma = 0
        for (o in isaretler) {
            val i = o.substring(1).toInt()
            if (o[0] == 'b') {
                if (kelime < i) break
                if (kelime <= i + 1) return intArrayOf(i + kayma, i + kayma)
                kayma--
            } else {
                if (kelime < i) break
                if (kelime == i) return intArrayOf(i + kayma, i + kayma + 1)
                kayma++
            }
        }
        return intArrayOf(kelime + kayma, kelime + kayma)
    }

    /** Ayetin kelime zamanları: her kelime için [başı, sonu] ms. İnternetten bir kez alınır, sonra telefonda saklanır. */
    private fun zamanlar(ctx: Context, sure: Int, ayet: Int): List<IntArray> {
        val f = File(File(ctx.filesDir, "kelime_zaman").apply { mkdirs() }, "%03d%03d.txt".format(sure, ayet))
        fun coz(t: String) = t.split(';').map { p -> p.split(',').let { intArrayOf(it[0].toInt(), it[1].toInt()) } }
        if (f.exists()) runCatching { return coz(f.readText()) }.onFailure { f.delete() }
        val sira = Kuran.sureler.take(sure - 1).sumOf { it.ayetSayisi } + ayet - 1
        val r = org.json.JSONObject(Ag.getir(ADRES + sira)).getJSONArray("rows").getJSONObject(0).getJSONObject("row")
        check(r.getInt("surah") == sure && r.getInt("ayah") == ayet) { "Ayet uyuşmuyor" }
        val s = r.getJSONArray("segments")
        check(s.length() > 0) { "Zaman yok" }
        val l = (0 until s.length()).map { s.getJSONObject(it) }.sortedBy { it.getInt("word_position") }
        check(l.withIndex().all { (i, o) -> o.getInt("word_position") == i + 1 }) { "Eksik kelime" }
        val metin = l.joinToString(";") { "${it.getInt("start_ms")},${it.getInt("end_ms")}" }
        runCatching { val tmp = File(f.parentFile, f.name + ".tmp"); tmp.writeText(metin); tmp.renameTo(f) }
        return coz(metin)
    }

    // ---- Seçili hafızın sesinden kelime (ezberde "Hafız düzeltsin")
    /** Kelime zamanı bulunan hafızlar: everyayah klasörü → Quran.com okuyuş numarası. Gâmidî'nin zamanları QuranLab'dandır. */
    private val QURAN_COM = mapOf("Abdul_Basit_Mujawwad_128kbps" to 1, "Abdul_Basit_Murattal_64kbps" to 2, "Abdurrahmaan_As-Sudais_64kbps" to 3,
        "Abu_Bakr_Ash-Shaatree_64kbps" to 4, "Hani_Rifai_64kbps" to 5, "Husary_64kbps" to 6, "Alafasy_64kbps" to 7,
        "Minshawy_Murattal_128kbps" to 9, "Saood_ash-Shuraym_64kbps" to 10, "Husary_Muallim_128kbps" to 12)
    fun zamaniVar(hafiz: String) = hafiz == NamazRehberi.HAFIZ || hafiz in QURAN_COM

    /** Çalınacak ses parçası (ms); bit -1 ise kaydın sonuna kadar */
    class Kirpik(val yol: String, val bas: Int, val bit: Int)

    /**
     * Kelimeyi (ya da ilk..son kelimelerini) seçili hafızın kaydından hazırlar; o hafızda kelime zamanı yoksa Gâmidî'den.
     * İnternetten bir kez alınır, sonra telefondan çalar. Bulunamazsa null. Arka planda çağrılmalı.
     */
    @Synchronized fun kirp(ctx: Context, hafiz: String, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean): Kirpik? {
        QURAN_COM[hafiz]?.let { no ->
            runCatching {
                val (adres, z) = quranCom(ctx, no, sure, ayet)
                val a = yerler(ctx, sure, ayet, ilk, son, diyanet, z) ?: return@runCatching null
                // Quran.com'un everyayah aynasından verdiği kayıt uygulamadakiyle aynı dosyadır
                val yol = if ("/everyayah/$hafiz/" in adres) SesOnbellek.kaynak(ctx, hafiz, sure, ayet).takeIf { SesOnbellek.indir(ctx, hafiz, sure, ayet) }
                    ?.let { SesOnbellek.kaynak(ctx, hafiz, sure, ayet) }
                else SesOnbellek.indirAdres(ctx, "qurancom_$no", adres, sure, ayet)?.absolutePath
                yol?.let { Kirpik(it, a[0], a[1]) }
            }.getOrNull()?.let { return it }
        }
        val (indi, a) = hazirla(ctx, sure, ayet, ilk, son, diyanet)
        return if (indi && a != null) Kirpik(SesOnbellek.kaynak(ctx, NamazRehberi.HAFIZ, sure, ayet), a[0], a[1]) else null
    }

    private val onIs by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }
    /** Sıradaki ayetlerin seslerini önceden indirir: hata anında beklenmesin */
    fun onceden(ctx: Context, hafiz: String, sure: Int, ayetler: List<Int>, diyanet: (Int) -> Boolean) {
        val uc = ctx.applicationContext
        onIs.execute { for (a in ayetler) runCatching { kirp(uc, hafiz, sure, a, 1, 1, diyanet(a)) } }
    }

    /** Quran.com kelime zamanları: ses adresi ve her Uthmani kelimenin [başı, sonu] ms (zamanı verilmeyen kelime null) */
    private fun quranCom(ctx: Context, no: Int, sure: Int, ayet: Int): Pair<String, List<IntArray?>> {
        val f = File(File(ctx.filesDir, "kelime_zaman").apply { mkdirs() }, "q%d_%03d%03d.json".format(no, sure, ayet))
        if (f.exists()) runCatching { return quranComCoz(f.readText(), sure, ayet) }.onFailure { f.delete() }
        val m = Ag.getir("https://api.quran.com/api/v4/recitations/$no/by_ayah/$sure:$ayet?fields=segments")
        val s = quranComCoz(m, sure, ayet)
        runCatching { val tmp = File(f.parentFile, f.name + ".tmp"); tmp.writeText(m); tmp.renameTo(f) }
        return s
    }

    /** Parça: [ilk kelime (0'dan), son kelime + 1, başı, sonu]; bir parça birkaç kelimeyi kapsayabilir */
    fun quranComCoz(m: String, sure: Int, ayet: Int): Pair<String, List<IntArray?>> {
        val o = org.json.JSONObject(m).getJSONArray("audio_files").getJSONObject(0)
        check(o.getString("verse_key") == "$sure:$ayet") { "Ayet uyuşmuyor" }
        val s = o.getJSONArray("segments")
        val z = ArrayList<IntArray?>()
        for (i in 0 until s.length()) {
            val p = s.getJSONArray(i); if (p.length() < 4) continue
            val a = p.getInt(0); val b = p.getInt(1); val bas = p.getInt(2); val bit = p.getInt(3)
            if (a < 0 || b <= a || bit <= bas) continue
            while (z.size < b) z.add(null)
            for (w in a until b) z[w] = z[w]?.let { intArrayOf(minOf(it[0], bas), maxOf(it[1], bit)) } ?: intArrayOf(bas, bit)
        }
        check(z.isNotEmpty()) { "Zaman yok" }
        val u = o.getString("url")
        return (if (u.startsWith("//")) "https:$u" else if (u.startsWith("http")) u else "https://verses.quran.com/$u") to z
    }

    /** Ayet sesini ve kelimenin aralığını hazırlar: (ses indi mi, aralık). Kart ile düğme aynı dosyayı aynı anda indirmesin diye kilitli. */
    @Synchronized fun hazirla(ctx: Context, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean): Pair<Boolean, IntArray?> {
        val ar = aralik(ctx, sure, ayet, ilk, son, diyanet)
        return SesOnbellek.indir(ctx, NamazRehberi.HAFIZ, sure, ayet) to ar
    }

    /** Çalınacak aralık (ms); bitiş -1 ise kaydın sonuna kadar. Bulunamazsa null. Arka planda çağrılmalı. */
    private fun aralik(ctx: Context, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean): IntArray? =
        runCatching { yerler(ctx, sure, ayet, ilk, son, diyanet, zamanlar(ctx, sure, ayet)) }.getOrNull()

    private fun yerler(ctx: Context, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean, z: List<IntArray?>): IntArray? {
        val o = if (diyanet) esleme(ctx)[sure * 1000 + ayet] ?: emptyList() else emptyList()
        val a = uthmani(o, ilk)[0] - 1
        val b = uthmani(o, son)[1].coerceAtMost(z.size) - 1
        if (a !in z.indices || b < a) return null
        val x = z[a] ?: return null; val y = z[b] ?: return null
        // Kenarlarda küçük pay: harfin başı ve sonu kırpılmasın, komşu kelimeye taşmasın
        val bas = (x[0] - 60).coerceAtLeast(if (a > 0) minOf(z[a - 1]?.get(1) ?: 0, x[0]) else 0)
        val bit = if (b == z.size - 1) -1 else minOf(y[1] + 90, maxOf(z[b + 1]?.get(0) ?: y[1], y[1]))
        return intArrayOf(bas, bit)
    }
}
