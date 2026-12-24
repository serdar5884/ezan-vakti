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

    /** Ayet sesini ve kelimenin aralığını hazırlar: (ses indi mi, aralık). Kart ile düğme aynı dosyayı aynı anda indirmesin diye kilitli. */
    @Synchronized fun hazirla(ctx: Context, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean): Pair<Boolean, IntArray?> {
        val ar = aralik(ctx, sure, ayet, ilk, son, diyanet)
        return SesOnbellek.indir(ctx, NamazRehberi.HAFIZ, sure, ayet) to ar
    }

    /** Çalınacak aralık (ms); bitiş -1 ise kaydın sonuna kadar. Bulunamazsa null. Arka planda çağrılmalı. */
    private fun aralik(ctx: Context, sure: Int, ayet: Int, ilk: Int, son: Int, diyanet: Boolean): IntArray? = runCatching {
        val z = zamanlar(ctx, sure, ayet)
        val o = if (diyanet) esleme(ctx)[sure * 1000 + ayet] ?: emptyList() else emptyList()
        val a = uthmani(o, ilk)[0] - 1
        val b = uthmani(o, son)[1].coerceAtMost(z.size) - 1
        if (a !in z.indices || b < a) return null
        // Kenarlarda küçük pay: harfin başı ve sonu kırpılmasın, komşu kelimeye taşmasın
        val bas = (z[a][0] - 60).coerceAtLeast(if (a > 0) minOf(z[a - 1][1], z[a][0]) else 0)
        val bit = if (b == z.size - 1) -1 else minOf(z[b][1] + 90, maxOf(z[b + 1][0], z[b][1]))
        intArrayOf(bas, bit)
    }.getOrNull()
}
