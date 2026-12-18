package com.serdar.ezanvakti

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class TecvidKurali(val ad: String, val renk: Int, val aciklama: String)

/** Tecvidli (renkli) Kur'an metni: Quran.com API (text_uthmani_tajweed) */
object Tecvid {
    val KURALLAR: LinkedHashMap<String, TecvidKurali> = linkedMapOf(
        "madda_normal" to TecvidKurali("Med-i Tabîî", 0xFFD98C1A.toInt(),
            "Tabii med: Med harfi (ا و ي) sükûnlu ve kendinden önceki harf uygun harekeliyse 1 elif miktarı (2 hareke) uzatılır."),
        "madda_permissible" to TecvidKurali("Med-i Munfasıl (Câiz)", 0xFFE0A020.toInt(),
            "Med harfi kelimenin sonunda olur, sonraki kelime hemze ile başlar. Kıraate göre 1 ile 4 elif arası uzatılabilir; kısa da okunabildiği için câiz med de denir."),
        "madda_arid" to TecvidKurali("Med-i Ârız", 0xFFE0A020.toInt(),
            "Med harfinden sonraki harf, durakta (ayet sonunda veya durak işaretinde) durulunca sükûnlanır. 1, 2 ya da 3 elif miktarı uzatılabilir; geçerek okunursa tabii med gibi okunur."),
        "madda_obligatory" to TecvidKurali("Med-i Muttasıl", 0xFFC0392B.toInt(),
            "Vâcib med: Med harfinden sonra aynı kelimede hemze gelir. 2,5 ya da 4 elif miktarı uzatılır; kısa okunmaz."),
        "madda_necessary" to TecvidKurali("Med-i Lâzım", 0xFF8E1B1B.toInt(),
            "Lâzım med: Med harfinden sonra aslî sükûn ya da şedde gelir. 3 elif (6 hareke) uzatılır."),
        "ghunnah" to TecvidKurali("Gunne", 0xFF2E9E4F.toInt(),
            "Şeddeli nun (نّ) ve şeddeli mim (مّ) genizden, yaklaşık 1 elif miktarı tutularak okunur."),
        "ikhafa" to TecvidKurali("İhfâ", 0xFF8E44AD.toInt(),
            "Nun sâkin veya tenvinden sonra ihfâ harflerinden biri gelirse nun sesi gizlenir, genizden (gunne ile) okunur."),
        "ikhafa_shafawi" to TecvidKurali("İhfâ-i Şefevî", 0xFFB05CC8.toInt(),
            "Mim sâkinden sonra ب gelirse mim dudaklar hafifçe kapanarak gizlenir ve gunne ile okunur."),
        "iqlab" to TecvidKurali("İklâb", 0xFF2C7BB6.toInt(),
            "Nun sâkin veya tenvinden sonra ب gelirse nun, mim sesine çevrilir ve gunne ile okunur."),
        "idgham_ghunnah" to TecvidKurali("İdğâm-ı Meal Gunne", 0xFF27AE60.toInt(),
            "Nun sâkin veya tenvinden sonra ي ن م و harfleri gelirse nun bu harfe katılır ve gunne ile okunur."),
        "idgham_wo_ghunnah" to TecvidKurali("İdğâm-ı Bilâ Gunne", 0xFF7F8C8D.toInt(),
            "Nun sâkin veya tenvinden sonra ل ya da ر gelirse nun bu harfe katılır, gunne yapılmaz."),
        "idgham_shafawi" to TecvidKurali("İdğâm-ı Misleyn (Mim)", 0xFF16A085.toInt(),
            "Mim sâkinden sonra mim gelirse ikisi birleşir, şeddeli mim gibi gunne ile okunur."),
        "idgham_mutajanisayn" to TecvidKurali("İdğâm-ı Mütecâniseyn", 0xFF5D6D7E.toInt(),
            "Mahreçleri aynı, sıfatları farklı iki harften ilki sâkin olunca ikinciye katılarak okunur (örn. ت–ط, د–ت)."),
        "idgham_mutaqaribayn" to TecvidKurali("İdğâm-ı Mütekâribeyn", 0xFF6C7A89.toInt(),
            "Mahreçleri birbirine yakın iki harften ilki sâkin olunca ikinciye katılarak okunur (örn. ل–ر, ق–ك)."),
        "qalaqah" to TecvidKurali("Kalkale", 0xFF1F6FD1.toInt(),
            "ق ط ب ج د harfleri sâkin olunca, sesin sekmesi (yankılanması) ile okunur."),
        "laam_shamsiyah" to TecvidKurali("Lâm-ı Şemsiyye", 0xFF999999.toInt(),
            "Harf-i tariften (ال) sonra şemsî harf gelirse lâm okunmaz, sonraki harf şeddeli okunur."),
        "ham_wasl" to TecvidKurali("Hemze-i Vasl", 0xFFAAAAAA.toInt(),
            "Kelime başındaki vasl hemzesi; önceki kelimeye bağlanarak okunurken okunmaz, sadece okumaya bununla başlanırsa okunur."),
        "slnt" to TecvidKurali("Okunmayan Harf", 0xFFAAAAAA.toInt(),
            "Yazıda olup okunuşta telaffuz edilmeyen harf.")
    )

    private fun dosya(c: Context, sure: Int) = File(File(c.filesDir, "tecvid").apply { mkdirs() }, "$sure.json")

    /** Surenin tecvidli metni: ayetNo -> işaretli metin. Önce önbellek, yoksa internet. */
    fun sure(c: Context, sure: Int): Map<Int, String>? {
        val f = dosya(c, sure)
        val ham = if (f.exists() && f.length() > 10) f.readText() else runCatching {
            val b = (URL("https://api.quran.com/api/v4/quran/verses/uthmani_tajweed?chapter_number=$sure").openConnection() as HttpURLConnection).run {
                connectTimeout = 10000; readTimeout = 15000; setRequestProperty("Accept", "application/json")
                inputStream.bufferedReader().use { it.readText() }
            }
            f.writeText(b); b
        }.getOrNull() ?: return null
        return runCatching {
            val a = JSONObject(ham).getJSONArray("verses")
            (0 until a.length()).associate { i ->
                val o = a.getJSONObject(i)
                o.getString("verse_key").substringAfter(':').toInt() to o.getString("text_uthmani_tajweed")
            }
        }.getOrNull()
    }

    fun hazir(c: Context, sure: Int) = dosya(c, sure).let { it.exists() && it.length() > 10 }

    private val ETIKET = Regex("<tajweed class=\"?([a-z_]+)\"?>(.*?)</tajweed>|<span class=\"?end\"?>.*?</span>|<[^>]+>")

    /** İşaretli metni renkli metne çevir; renkli parçaya dokununca kural adı ve açıklaması döner */
    fun boya(isaretli: String, dokun: (TecvidKurali) -> Unit): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        var i = 0
        for (m in ETIKET.findAll(isaretli)) {
            sb.append(isaretli.substring(i, m.range.first))
            val sinif = m.groups[1]?.value
            val ic = m.groups[2]?.value
            if (sinif != null && ic != null) {
                val bas = sb.length
                sb.append(ic)
                kuralSec(sinif, isaretli.substring(m.range.last + 1))?.let { k ->
                    sb.setSpan(ForegroundColorSpan(k.renk), bas, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) = dokun(k)
                        override fun updateDrawState(ds: TextPaint) { ds.isUnderlineText = false; ds.color = k.renk }
                    }, bas, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            i = m.range.last + 1
        }
        sb.append(isaretli.substring(i))
        while (sb.isNotEmpty() && sb.last().isWhitespace()) sb.delete(sb.length - 1, sb.length)
        return sb
    }

    /**
     * Quran.com verisi munfasıl (câiz) ve ârız meddi tek sınıfla (madda_permissible) işaretler.
     * Munfasıl kelime sonunda olur (sonraki kelime hemzeyle başlar); ârızda med harfinden sonra
     * aynı kelimede durakta sükûnlanan bir harf daha vardır. Böylece ikisi ayrılır.
     */
    private fun kuralSec(sinif: String, sonrasi: String): TecvidKurali? {
        if (sinif != "madda_permissible") return KURALLAR[sinif]
        val duz = ETIKET.replace(sonrasi) { it.groups[2]?.value ?: "" }
        return KURALLAR[if (kelimeDevamEder(duz)) "madda_arid" else "madda_permissible"]
    }

    /** Verilen metnin başında, ilk boşluktan önce temel (harekesiz sayılan) bir Arap harfi var mı? */
    fun kelimeDevamEder(sonrasi: String): Boolean {
        for ((i, c) in sonrasi.withIndex()) {
            if (c.isWhitespace()) return false
            // Okunmayan elif (ا۟, örn. قَالُوٓا۟) kelimeyi sürdürmez
            if (temelMi(c) && !(normal(c) == 'ا' && sonrasi.getOrNull(i + 1) == '\u06DF')) return true
        }
        return false
    }

    private fun temelMi(c: Char) = (c in 'ء'..'غ') || (c in 'ف'..'ي') || c == 'ٱ' || c == 'ک' || c == 'ی' || c == 'ہ'
    private fun normal(c: Char) = when (c) {
        'ٱ', 'أ', 'إ', 'آ' -> 'ا'
        'ى', 'ی', 'ئ' -> 'ي'
        'ؤ' -> 'و'
        'ک' -> 'ك'
        'ہ' -> 'ه'
        else -> c
    }

    /**
     * Tecvid renklerini düz (Türkiye hattı) metnin üzerine taşır: işaretli Osmanlı (Medine) metnin
     * harfleri düz metnin harfleriyle eşleştirilir, renkli harfin karşılığı aynı renge boyanır.
     */
    fun duzMetneBoya(isaretli: String, duz: String, dokun: (TecvidKurali) -> Unit): SpannableStringBuilder {
        // 1) İşaretli metni çöz: her karakterin kuralı
        val u = StringBuilder(); val kural = ArrayList<TecvidKurali?>()
        var i = 0
        for (m in ETIKET.findAll(isaretli)) {
            isaretli.substring(i, m.range.first).forEach { u.append(it); kural.add(null) }
            val sinif = m.groups[1]?.value; val ic = m.groups[2]?.value
            if (sinif != null && ic != null) { val k = kuralSec(sinif, isaretli.substring(m.range.last + 1)); ic.forEach { u.append(it); kural.add(k) } }
            i = m.range.last + 1
        }
        isaretli.substring(i).forEach { u.append(it); kural.add(null) }
        // 2) Temel harfler ve her temel harfin kuralı (harekedeki kural önceki harfe yazılır)
        val uT = ArrayList<Int>(); val uK = ArrayList<TecvidKurali?>()
        for (x in u.indices) {
            if (temelMi(u[x])) { uT.add(x); uK.add(kural[x]) }
            else if (kural[x] != null && uK.isNotEmpty() && uK[uK.size - 1] == null) uK[uK.size - 1] = kural[x]
        }
        val dT = duz.indices.filter { temelMi(duz[it]) }
        val a = uT.map { normal(u[it]) }; val b = dT.map { normal(duz[it]) }
        // 3) En uzun ortak dizi ile eşleştir
        val n = a.size; val mm = b.size
        val dp = Array(n + 1) { IntArray(mm + 1) }
        for (x in n - 1 downTo 0) for (y in mm - 1 downTo 0)
            dp[x][y] = if (a[x] == b[y]) dp[x + 1][y + 1] + 1 else maxOf(dp[x + 1][y], dp[x][y + 1])
        val renkli = arrayOfNulls<TecvidKurali>(mm)
        var x = 0; var y = 0
        while (x < n && y < mm) {
            when {
                a[x] == b[y] -> { renkli[y] = uK[x]; x++; y++ }
                dp[x + 1][y] >= dp[x][y + 1] -> x++
                else -> y++
            }
        }
        // 4) Düz metni boya: temel harf ve ardındaki harekeler birlikte
        val sb = SpannableStringBuilder(duz.trimEnd())
        for (j in 0 until mm) {
            val k = renkli[j] ?: continue
            val bas = dT[j]
            var son = bas + 1
            while (son < sb.length && !temelMi(sb[son]) && !sb[son].isWhitespace()) son++
            sb.setSpan(ForegroundColorSpan(k.renk), bas, son, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) = dokun(k)
                override fun updateDrawState(ds: TextPaint) { ds.isUnderlineText = false; ds.color = k.renk }
            }, bas, son, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }
}
