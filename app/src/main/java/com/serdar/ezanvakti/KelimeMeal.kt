package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Kelime kelime meal: Quran.com (api.quran.com v4, Türkçe). Sureler 50 ayetlik parçalarla iner ve telefonda saklanır;
 * bir parça indikten sonra o ayetler internetsiz açılır.
 */
object KelimeMeal {
    const val KAYNAK = "Kelime meali: Quran.com · Okunuşlar yaklaşıktır"
    private const val PARCA = 50

    private fun dosya(c: Context, sure: Int, parca: Int) = File(File(c.filesDir, "kelime_meal").apply { mkdirs() }, "${sure}_$parca.json")
    private val bellek = HashMap<Int, Map<Int, List<Kelime>>>()

    /** Ayetin kelimeleri; parça telefonda yoksa indirir. Arka planda çağrılmalı. */
    fun kelimeler(c: Context, sure: Int, ayet: Int): List<Kelime> {
        val parca = (ayet - 1) / PARCA + 1
        val ham = synchronized(bellek) {
            bellek[sure * 10 + parca] ?: (oku(dosya(c, sure, parca)) ?: indir(c, sure, parca)).also { if (bellek.size > 8) bellek.clear(); bellek[sure * 10 + parca] = it }
        }
        val l = ham[ayet] ?: throw RuntimeException("Ayet yok: $sure:$ayet")
        val duz = Kuran.diyanetMetin(c, sure, ayet)?.let { bol(it, l.map { w -> w.arapca }) } ?: return l
        return l.mapIndexed { i, w -> w.copy(arapca = duz[i]) }
    }

    private fun indir(c: Context, sure: Int, parca: Int): Map<Int, List<Kelime>> {
        val adres = "https://api.quran.com/api/v4/verses/by_chapter/$sure?language=tr&words=true&word_fields=text_uthmani&per_page=$PARCA&page=$parca"
        var hata: Exception? = null
        for (d in 1..3) {
            try {
                val m = ayikla(Ag.getir(adres))
                if (m.isEmpty()) throw RuntimeException("Boş yanıt")
                val f = dosya(c, sure, parca); val gecici = File(f.path + ".tmp")
                gecici.writeText(yaz(m)); gecici.renameTo(f)
                return m
            } catch (e: Exception) { hata = e }
            if (d < 3) { Ag.sifirla(); Thread.sleep(600L * d) }
        }
        throw hata!!
    }

    private fun yaz(m: Map<Int, List<Kelime>>) = JSONObject().apply {
        for ((a, l) in m) put("$a", JSONArray().apply { for (w in l) put(JSONArray().put(w.arapca).put(w.okunus).put(w.anlam)) })
    }.toString()

    private fun oku(f: File): Map<Int, List<Kelime>>? = if (!f.exists()) null else runCatching {
        val o = JSONObject(f.readText())
        o.keys().asSequence().associate { k ->
            val a = o.getJSONArray(k)
            k.toInt() to (0 until a.length()).map { i -> a.getJSONArray(i).let { Kelime(it.getString(0), it.getString(1), it.getString(2)) } }
        }.takeIf { it.isNotEmpty() }
    }.getOrNull()

    /**
     * Servisin yanıtı: ayet no -> kelimeler. Türkçe meal iki kelimeyi tek karşılıkla verdiğinde ("مِنْ عِلْمِهِ" = "O'nun ilminden")
     * servis ikinci kelimeye İngilizce anlam koyar; böyle kelime öncekiyle birleştirilir.
     */
    fun ayikla(yanit: String): Map<Int, List<Kelime>> {
        val v = JSONObject(yanit).getJSONArray("verses")
        return (0 until v.length()).associate { i ->
            val o = v.getJSONObject(i); val w = o.getJSONArray("words"); val l = ArrayList<Kelime>()
            for (j in 0 until w.length()) {
                val k = w.getJSONObject(j)
                if (k.optString("char_type_name") != "word") continue
                val ar = k.getString("text_uthmani").trim(); val ok = okunus(k.optJSONObject("transliteration")?.optString("text").orEmpty(), ar)
                val an = k.getJSONObject("translation")
                if (an.optString("language_name") == "turkish") l.add(Kelime(ar, ok, an.getString("text").trim()))
                else if (l.isNotEmpty()) l.add(l.removeAt(l.size - 1).let { Kelime("${it.arapca} $ar", "${it.okunus} $ok", it.anlam) })
                else l.add(Kelime(ar, ok, ""))
            }
            o.getInt("verse_number") to l
        }
    }

    /**
     * Uygulamanın Türkiye hattı metnini servisin kelimelerine böler. İki metnin imlası farklıdır ("يَٓا اَيُّهَا" / "يَـٰٓأَيُّهَا"),
     * bu yüzden harfler eşleştirilir. Bir kelimeye karşılık bulunamazsa null döner ve servisin yazısı kullanılır.
     */
    fun bol(metin: String, kelimeler: List<String>): List<String>? {
        val parcalar = ArrayList<String>()
        for (t in metin.trim().split(Regex("\\s+"))) if (Ezber.normal(t).isEmpty() && parcalar.isNotEmpty()) parcalar[parcalar.size - 1] += t else parcalar.add(t)
        fun harfler(l: List<String>) = l.flatMapIndexed { i, t -> Ezber.normal(t).filter { it != 'ا' }.map { it to i } }
        val a = harfler(kelimeler); val b = harfler(parcalar)
        val dp = Array(a.size + 1) { IntArray(b.size + 1) }
        for (x in a.size - 1 downTo 0) for (y in b.size - 1 downTo 0)
            dp[x][y] = if (a[x].first == b[y].first) dp[x + 1][y + 1] + 1 else maxOf(dp[x + 1][y], dp[x][y + 1])
        val oy = Array(parcalar.size) { HashMap<Int, Int>() }
        var x = 0; var y = 0
        while (x < a.size && y < b.size) when {
            a[x].first == b[y].first -> { oy[b[y].second].merge(a[x].second, 1, Int::plus); x++; y++ }
            dp[x + 1][y] >= dp[x][y + 1] -> x++
            else -> y++
        }
        val sonuc = Array(kelimeler.size) { "" }; var son = 0
        parcalar.forEachIndexed { i, t ->
            val k = oy[i].maxByOrNull { it.value }?.key ?: return null
            if (k < son) return null
            son = k; sonuc[k] = if (sonuc[k].isEmpty()) t else "${sonuc[k]} $t"
        }
        return if (sonuc.any { it.isEmpty() }) null else sonuc.toList()
    }

    private const val KALIN = "ṣḍṭẓqğḫr"
    private const val GUNES = "tsdzrşnlṣḍṭẓṯḏ"

    /** Servisin bilimsel Latin yazısını Türkçede alışılan okunuşa çevirir: "ʿalayhim" → "aleyhim", "l-raḥmāni" → "er-rahmâni" */
    fun okunus(latin: String, arapca: String): String {
        var s = latin.trim().lowercase(java.util.Locale.ROOT)
        if (s.isEmpty()) return ""
        for ((a, b) in listOf("kh" to "ḫ", "gh" to "ğ", "sh" to "ş", "th" to "ṯ", "dh" to "ḏ", "j" to "c", "w" to "v")) s = s.replace(a, b)
        s = s.replace("ʾ", "'").replace(Regex("(?<=[^aeiuāīū'\\-])'"), "")     // ünsüzden sonraki kesme yalnız sükûn işaretidir
        val lafza = "لله" in Ezber.normal(arapca)
        if (lafza) s = s.replace(Regex("a?l-?lah(?=[uia]|$)")) { (if (it.value.startsWith("a")) "A" else "") + "llÂh" }
        if (s.startsWith("l-")) s = "a$s"
        s = s.replace(Regex("l-([$GUNES])")) { it.groupValues[1] + "-" + it.groupValues[1] }
        val sb = StringBuilder()
        fun kalinMi(c: Char?) = c != null && c in KALIN
        fun aKalir(c: Char?) = kalinMi(c) || c == 'ʿ' || c == 'ḥ'
        val unlu = "aiuāīūAÂ"
        for (i in s.indices) {
            val c = s[i]; val once = s.getOrNull(i - 1); val sonra = s.getOrNull(i + 1); val ikinci = s.getOrNull(i + 2)
            val kapali = sonra != null && sonra !in unlu && (ikinci == null || ikinci !in unlu)
            sb.append(when (c) {
                'a' -> if (aKalir(once) || (kapali && (sonra!! in "ṣḍṭẓqğḫʿḥ"))) 'a' else 'e'
                'i' -> if (once != 'r' && kalinMi(once)) 'ı' else 'i'
                'u' -> if (kalinMi(once) || once == 'ʿ' || once == 'ḥ') 'u' else 'ü'
                'ā', 'Â' -> 'â'; 'ī' -> 'î'; 'ū' -> 'û'; 'A' -> 'a'
                'ṣ', 'ṯ' -> 's'; 'ḍ' -> 'd'; 'ṭ' -> 't'; 'ẓ', 'ḏ' -> 'z'; 'ḥ', 'ḫ' -> 'h'; 'q' -> 'k'
                'ʿ' -> if (i == 0 || once == '-') "" else "'"
                else -> c
            })
        }
        return sb.toString()
    }
}
