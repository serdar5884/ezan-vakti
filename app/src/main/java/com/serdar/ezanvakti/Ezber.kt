package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class EzberAyet(val no: Int, val metin: String, val meal: String)

/** Kelime karşılaştırma sonucu: 0 bekliyor, 1 doğru, 2 yanlış, 3 atlandı */
data class Karsilastirma(val durumlar: IntArray, val okunanKelimeler: List<String>, val ilkHata: Int, val beklenenParca: String, val okunanParca: String,
                         val son: Int = 0, val eslesen: Array<String?> = emptyArray())

/** Kur'an ezber: metin, ses tanıma karşılaştırması, ilerleme ve seri. */
object Ezber {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("ezber", Context.MODE_PRIVATE)

    // ---- Metin (sade imla: ses tanımayla karşılaştırmaya en uygun)
    private fun getir(adres: String): String {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "EzanVakti-Android")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    fun sure(ctx: Context, no: Int): List<EzberAyet> {
        val f = File(File(ctx.filesDir, "ezber").apply { mkdirs() }, "$no.json")
        val json = try { Ag.onbellekli(f, "https://api.alquran.cloud/v1/surah/$no/editions/quran-simple,tr.diyanet") }
            catch (e: Exception) { Ag.onbellekli(f, "https://api.alquran.cloud/v1/surah/$no/editions/quran-simple,tr.yazir") }
        val d = JSONObject(json).getJSONArray("data")
        val ar = d.getJSONObject(0).getJSONArray("ayahs")
        val tr = d.optJSONObject(1)?.optJSONArray("ayahs")
        return (0 until ar.length()).map { i ->
            val a = ar.getJSONObject(i)
            var t = a.getString("text")
            // Fâtiha ve Tevbe dışında ilk ayetin başındaki besmeleyi ayır
            if (no != 1 && no != 9 && a.getInt("numberInSurah") == 1) {
                val k = t.split(" ")
                if (k.size > 4 && normal(k[0]) == "بسم") t = k.drop(4).joinToString(" ")
            }
            EzberAyet(a.getInt("numberInSurah"), t, tr?.optJSONObject(i)?.optString("text") ?: "")
        }
    }

    // ---- Normalleştirme: harekeler, işaretler ve harf varyantları temizlenir
    fun normal(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            val c = ch.code
            if (c in 0x064B..0x065F || c == 0x0670 || c in 0x06D6..0x06ED || c == 0x0640 || c in 0x0610..0x061A || c in 0x08D3..0x08FF) continue
            sb.append(when (ch) {
                'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                'ة' -> 'ه'
                'ء' -> continue
                else -> ch
            })
        }
        return sb.toString().trim()
    }

    private val ISTIAZE = listOf("اعوذ", "بالله", "من", "الشيطان", "الرجيم")
    private val BESMELE = listOf("بسم", "الله", "الرحمن", "الرحيم")

    /** Sure başında okunan Eûzü ve (Fâtiha dışında) besmeleyi tanınan metinden çıkarır. */
    fun basTemizle(metin: String, sure: Int): String {
        var k = kelimeler(metin)
        fun bas(l: List<String>): Boolean {
            if (k.size < l.size) return false
            return l.indices.count { benzer(normal(k[it]), l[it]) } >= l.size - 1
        }
        if (bas(ISTIAZE)) k = k.drop(ISTIAZE.size)
        if (sure != 1 && sure != 9 && bas(BESMELE)) k = k.drop(BESMELE.size)
        return k.joinToString(" ")
    }

    fun kelimeler(s: String) = s.split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun mesafe(a: String, b: String): Int {
        val d = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var onceki = d[0]; d[0] = i
            for (j in 1..b.length) {
                val t = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, onceki + if (a[i - 1] == b[j - 1]) 0 else 1)
                onceki = t
            }
        }
        return d[b.length]
    }

    /** Kelimeler aynı sayılır mı (ses tanımanın küçük hatalarına tolerans). */
    fun benzer(a: String, b: String): Boolean {
        if (a == b) return true
        val x = a.removePrefix("ال"); val y = b.removePrefix("ال")
        if (x == y && x.length > 1) return true
        val m = maxOf(a.length, b.length)
        return m >= 3 && mesafe(a, b).toFloat() / m <= 0.34f
    }

    /**
     * Beklenen kelimelerle okunanları hizalar.
     * bitti = false iken (canlı dinleme) okunanın sonrasındaki kelimeler "bekliyor" kalır.
     */
    fun karsilastir(beklenenMetin: String, okunanMetin: String, bitti: Boolean): Karsilastirma {
        val b = kelimeler(beklenenMetin); val bn = b.map { normal(it) }
        val o = kelimeler(okunanMetin); val on = o.map { normal(it) }
        val n = bn.size; val m = on.size
        // Kelime düzeyinde düzenleme mesafesi (hizalama)
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) for (j in 1..m) {
            dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + if (benzer(bn[i - 1], on[j - 1])) 0 else 1)
        }
        // Canlı modda okunanın en iyi bittiği beklenen kelimeyi bul
        var son = n
        if (!bitti) { var en = Int.MAX_VALUE; for (k in 0..n) if (dp[k][m] <= en) { en = dp[k][m]; son = k } }
        val durum = IntArray(n)
        val eslesen = arrayOfNulls<String>(n)
        var i = son; var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + if (benzer(bn[i - 1], on[j - 1])) 0 else 1) {
                durum[i - 1] = if (benzer(bn[i - 1], on[j - 1])) 1 else 2; eslesen[i - 1] = o[j - 1]; i--; j--
            } else if (i > 0 && dp[i][j] == dp[i - 1][j] + 1) { durum[i - 1] = 3; i-- }
            else { j-- }
        }
        if (bitti) for (k in son until n) durum[k] = 3
        val ilk = durum.indexOfFirst { it == 2 || it == 3 }
        val beklenenParca = if (ilk >= 0) b.subList(maxOf(0, ilk - 2), minOf(n, ilk + 1)).joinToString(" ") else ""
        val okunanParca = if (ilk >= 0) (maxOf(0, ilk - 2)..ilk).mapNotNull { k -> eslesen[k] ?: if (k == ilk) "—" else null }.joinToString(" ") else ""
        return Karsilastirma(durum, o, ilk, beklenenParca, okunanParca, son, eslesen)
    }

    // ---- Program ve ilerleme
    fun program(ctx: Context): List<Int> = sp(ctx).getString("program", "112,113,114,1")!!.split(",").mapNotNull { it.trim().toIntOrNull() }
    fun programaEkle(ctx: Context, sure: Int) { val l = program(ctx); if (sure !in l) sp(ctx).edit().putString("program", (l + sure).joinToString(",")).apply() }
    fun programdanCikar(ctx: Context, sure: Int) = sp(ctx).edit().putString("program", program(ctx).filter { it != sure }.joinToString(",")).apply()

    fun dogruSayisi(ctx: Context, sure: Int, ayet: Int) = sp(ctx).getInt("d_${sure}_$ayet", 0)
    fun ezberlendi(ctx: Context, sure: Int, ayet: Int) = dogruSayisi(ctx, sure, ayet) >= 3
    fun ezberlenenSayi(ctx: Context, sure: Int, toplam: Int) = (1..toplam).count { ezberlendi(ctx, sure, it) }
    fun hataSayisi(ctx: Context, sure: Int, ayet: Int) = sp(ctx).getInt("h_${sure}_$ayet", 0)

    fun dogruOkundu(ctx: Context, sure: Int, ayet: Int) {
        sp(ctx).edit().putInt("d_${sure}_$ayet", dogruSayisi(ctx, sure, ayet) + 1).apply(); calisildi(ctx, sure, ayet)
    }
    fun hataliOkundu(ctx: Context, sure: Int, ayet: Int) {
        sp(ctx).edit().putInt("h_${sure}_$ayet", hataSayisi(ctx, sure, ayet) + 1).apply(); calisildi(ctx, sure, ayet)
    }
    fun elleEzberlendi(ctx: Context, sure: Int, ayet: Int, evet: Boolean) {
        sp(ctx).edit().putInt("d_${sure}_$ayet", if (evet) 3 else 0).apply(); if (evet) calisildi(ctx, sure, ayet)
    }

    /** Bugün çalışılan farklı ayetler */
    fun calisildi(ctx: Context, sure: Int, ayet: Int) {
        val k = "g_${LocalDate.now()}"
        val set = sp(ctx).getString(k, "")!!.split(",").filter { it.isNotBlank() }.toMutableSet()
        set.add("$sure:$ayet")
        sp(ctx).edit().putString(k, set.joinToString(",")).apply()
        // Hedef o gün tamamlandıysa kalıcı işaret (hedef sonradan değişse de seri bozulmasın)
        if (set.size >= hedef(ctx)) sp(ctx).edit().putBoolean("t_${LocalDate.now()}", true).apply()
    }
    fun gunlukSayi(ctx: Context, t: LocalDate) = sp(ctx).getString("g_$t", "")!!.split(",").count { it.isNotBlank() }

    var hedefVarsayilan = 5
    fun hedef(ctx: Context) = sp(ctx).getInt("hedef", hedefVarsayilan)
    fun setHedef(ctx: Context, v: Int) = sp(ctx).edit().putInt("hedef", v).apply()

    fun hedefTamam(ctx: Context, t: LocalDate) = sp(ctx).getBoolean("t_$t", false) || (t == LocalDate.now() && gunlukSayi(ctx, t) >= hedef(ctx))

    fun seri(ctx: Context): Int {
        var t = LocalDate.now(); if (!hedefTamam(ctx, t)) t = t.minusDays(1)
        var n = 0; while (hedefTamam(ctx, t) && n < 3650) { n++; t = t.minusDays(1) }
        return n
    }
    fun enUzunSeri(ctx: Context): Int {
        val kayitli = sp(ctx).getInt("enUzun", 0)
        val s = seri(ctx)
        if (s > kayitli) sp(ctx).edit().putInt("enUzun", s).apply()
        return maxOf(s, kayitli)
    }
}
