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
            var t = a.getString("text").replace("\u06DE", "").replace("\u06E9", "").replace(Regex("\\s+"), " ").trim()
            // Fâtiha ve Tevbe dışında ilk ayetin başındaki besmeleyi ayır
            if (no != 1 && no != 9 && a.getInt("numberInSurah") == 1) {
                val k = t.split(" ")
                if (k.size > 4 && normal(k[0]) == "بسم") t = k.drop(4).joinToString(" ")
            }
            val an = a.getInt("numberInSurah")
            // Kur'an okuma bölümüyle aynı Türkiye hattı (Diyanet) metni; yoksa internetten gelen metin
            Kuran.diyanetMetin(ctx, no, an)?.let { dt ->
                dt.replace("\u06DE", "").replace("\u06E9", "").replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }?.let { t = it }
            }
            EzberAyet(an, t, tr?.optJSONObject(i)?.optString("text") ?: "")
        }
    }

    // ---- Normalleştirme: harekeler, işaretler, noktalama ve harf varyantları temizlenir
    fun normal(s: String): String {
        val sb = StringBuilder()
        for (ch in s.replace("\uFDF2", "الله")) {
            val c = ch.code
            if (c in 0x064B..0x065F || c == 0x0670 || c in 0x06D6..0x06ED || c == 0x0640 || c in 0x0610..0x061A || c in 0x08D3..0x08FF) continue
            val h = when (ch) {
                'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
                'ى', 'ئ', 'ی', 'ې' -> 'ي'
                'ؤ' -> 'و'
                'ة' -> 'ه'
                'ک' -> 'ك'
                'ء' -> continue
                else -> ch
            }
            // yalnız Arapça harfler kalır (noktalama, rakam, Latin harfleri atılır)
            if (h in '\u0621'..'\u064A') sb.append(h)
        }
        return sb.toString()
    }

    private val ISTIAZE = listOf("اعوذ", "بالله", "من", "الشيطان", "الرجيم")
    private val BESMELE = listOf("بسم", "الله", "الرحمن", "الرحيم")
    const val BESMELE_METIN = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

    /** Sure başında okunan Eûzü ve (Fâtiha dışında) besmeleyi tanınan metinden çıkarır. */
    fun basTemizle(metin: String, sure: Int): String {
        var k = kelimeler(metin)
        fun bas(l: List<String>): Int {
            // birleşik yazılmış olabilir ("بسم الله" → "بسمالله"): harf dizisi olarak karşılaştır
            val hedef = l.joinToString("")
            var birikim = ""
            for (n in 1..minOf(k.size, l.size + 2)) {
                birikim += normal(k[n - 1])
                if (benzer(birikim, hedef)) return n
            }
            return 0
        }
        bas(ISTIAZE).let { if (it > 0) k = k.drop(it) }
        if (sure != 1 && sure != 9) bas(BESMELE).let { if (it > 0) k = k.drop(it) }
        return k.joinToString(" ")
    }

    fun kelimeler(s: String) = s.split(Regex("\\s+")).filter { it.isNotBlank() && normal(it).isNotEmpty() }

    /** Ses tanımanın sık karıştırdığı harf grupları: aralarındaki değişim yarım hata sayılır. */
    private val GRUP: Map<Char, Int> = buildMap {
        listOf("سصث", "تط", "دضظذ", "زذظ", "كق", "هح", "اعء", "يى", "غخ").forEachIndexed { g, h -> h.forEach { putIfAbsent(it, g) } }
    }
    /** Ayrıca sayılan yakın çiftler: kalın ط harfinin "d" gibi (طِ → "dı") okunması hata sayılmaz. */
    private val CIFT = setOf("طد", "دط")
    private fun yakin(a: Char, b: Char) = (GRUP[a] != null && GRUP[a] == GRUP[b]) || "$a$b" in CIFT
    private fun uzunSesli(c: Char) = c == 'ا' || c == 'و' || c == 'ي'

    /** Ağırlıklı harf mesafesi: benzer sesler 0.4, uzun ünlü ekleme/silme 0.5, diğerleri 1. */
    private fun mesafe(a: String, b: String): Float {
        fun ek(c: Char) = if (uzunSesli(c)) 0.5f else 1f
        val d = FloatArray(b.length + 1)
        for (j in 1..b.length) d[j] = d[j - 1] + ek(b[j - 1])
        for (i in 1..a.length) {
            var onceki = d[0]; d[0] += ek(a[i - 1])
            for (j in 1..b.length) {
                val t = d[j]
                val deg = when { a[i - 1] == b[j - 1] -> 0f; yakin(a[i - 1], b[j - 1]) -> 0.4f; else -> 1f }
                d[j] = minOf(d[j] + (if (uzunSesli(a[i - 1])) 0.5f else 1f), d[j - 1] + (if (uzunSesli(b[j - 1])) 0.5f else 1f), onceki + deg)
                onceki = t
            }
        }
        return d[b.length]
    }

    /** Kelimeler aynı sayılır mı (ses tanımanın küçük hatalarına tolerans, gerçek kelime hatasına değil). */
    fun benzer(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.isEmpty() || b.isEmpty()) return false
        val x = a.removePrefix("ال"); val y = b.removePrefix("ال")
        if (x == y && x.length > 1) return true
        // "ال" sayılmadan uzunluk: kısa kelimede yalnız benzer ses / uzun ünlü farkı affedilir,
        // uzun kelimede (7+ harf) bir gerçek harf hatası da tanıma hatası sayılır
        val m = maxOf(x.length, y.length)
        val izin = when { m <= 2 -> 0.4f; m <= 6 -> 0.9f; else -> 1.4f }
        return mesafe(a, b) <= izin
    }

    /**
     * Beklenen kelimelerle okunanları hizalar. Ses tanımanın birleştirdiği ("ياايها")
     * ya da böldüğü kelimeler de eşleşir.
     * bitti = false iken (canlı dinleme) okunanın sonrasındaki kelimeler "bekliyor" kalır.
     */
    fun karsilastir(beklenenMetin: String, okunanMetin: String, bitti: Boolean): Karsilastirma {
        val b = kelimeler(beklenenMetin); val bn = b.map { normal(it) }
        val o = kelimeler(okunanMetin); val on = o.map { normal(it) }
        val n = bn.size; val m = on.size
        val INF = 1_000_000
        // hareket: 0 eşle/değiştir, 1 beklenen atlandı, 2 fazladan okunan, 3 iki okunan = bir beklenen, 4 bir okunan = iki beklenen
        val dp = Array(n + 1) { IntArray(m + 1) { INF } }
        val yol = Array(n + 1) { IntArray(m + 1) }
        dp[0][0] = 0
        for (i in 0..n) for (j in 0..m) {
            if (i == 0 && j == 0) continue
            var en = INF; var h = 0
            if (i > 0 && j > 0) { val v = dp[i - 1][j - 1] + if (benzer(bn[i - 1], on[j - 1])) 0 else 2; if (v < en) { en = v; h = 0 } }
            if (i > 0) { val v = dp[i - 1][j] + 2; if (v < en) { en = v; h = 1 } }
            if (j > 0) { val v = dp[i][j - 1] + 2; if (v < en) { en = v; h = 2 } }
            if (i > 0 && j > 1 && benzer(bn[i - 1], on[j - 2] + on[j - 1])) { val v = dp[i - 1][j - 2] + 1; if (v < en) { en = v; h = 3 } }
            if (i > 1 && j > 0 && benzer(bn[i - 2] + bn[i - 1], on[j - 1])) { val v = dp[i - 2][j - 1] + 1; if (v < en) { en = v; h = 4 } }
            dp[i][j] = en; yol[i][j] = h
        }
        // Canlı modda okunanın en iyi bittiği beklenen kelimeyi bul
        var son = n
        if (!bitti) { var en = Int.MAX_VALUE; for (k in 0..n) if (dp[k][m] <= en) { en = dp[k][m]; son = k } }
        val durum = IntArray(n)
        val eslesen = arrayOfNulls<String>(n)
        var i = son; var j = m
        while (i > 0 || j > 0) {
            when (if (i == 0) 2 else if (j == 0) 1 else yol[i][j]) {
                0 -> { durum[i - 1] = if (benzer(bn[i - 1], on[j - 1])) 1 else 2; eslesen[i - 1] = o[j - 1]; i--; j-- }
                1 -> { durum[i - 1] = 3; i-- }
                2 -> j--
                3 -> { durum[i - 1] = 1; eslesen[i - 1] = o[j - 2] + " " + o[j - 1]; i--; j -= 2 }
                4 -> { durum[i - 1] = 1; durum[i - 2] = 1; eslesen[i - 1] = o[j - 1]; eslesen[i - 2] = o[j - 1]; i -= 2; j-- }
            }
        }
        if (bitti) for (k in son until n) durum[k] = 3
        val ilk = durum.indexOfFirst { it == 2 || it == 3 }
        val beklenenParca = if (ilk >= 0) b.subList(maxOf(0, ilk - 2), minOf(n, ilk + 1)).joinToString(" ") else ""
        val okunanParca = if (ilk >= 0) (maxOf(0, ilk - 2)..ilk).mapNotNull { k -> eslesen[k] ?: if (k == ilk) "—" else null }.joinToString(" ") else ""
        return Karsilastirma(durum, o, ilk, beklenenParca, okunanParca, son, eslesen)
    }

    /** Tanıyıcıya ipucu: sıradaki kelimeler ve ayet parçaları (harekesiz). */
    fun ipuclari(kelimeler: List<String>, parca: Int = 10, tek: Int = 40, enFazla: Int = 50): ArrayList<String> {
        val l = LinkedHashSet<String>()
        val nk = kelimeler.map { normal(it) }.filter { it.isNotEmpty() }
        nk.chunked(4).take(parca).forEach { l.add(it.joinToString(" ")) }
        nk.take(tek).forEach { l.add(it) }
        return ArrayList(l.take(enFazla))
    }

    /**
     * Tanıyıcı yeniden açılırken okunan ilk 1-2 kelime çoğu zaman hiç duyulmaz.
     * Yeni dinlemenin ilk sonucunda baştaki "atlandı" kelimeleri, ardından doğru bir kelime geliyorsa,
     * hata yerine "duyulmadı" (5) sayılır.
     */
    fun basKayipAyikla(d: IntArray, son: Int): IntArray {
        var n = 0
        while (n < son && n < d.size && d[n] == 3) n++
        if (n !in 1..2 || n >= son || d[n] != 1) return d
        val y = d.copyOf()
        for (i in 0 until n) y[i] = 5
        return y
    }

    // ---- Program ve ilerleme
    fun program(ctx: Context): List<Int> = sp(ctx).getString("program", "112,113,114,1")!!.split(",").mapNotNull { it.trim().toIntOrNull() }
    fun programaEkle(ctx: Context, sure: Int) { val l = program(ctx); if (sure !in l) sp(ctx).edit().putString("program", (l + sure).joinToString(",")).apply() }
    fun programdanCikar(ctx: Context, sure: Int) = sp(ctx).edit().putString("program", program(ctx).filter { it != sure }.joinToString(",")).apply()

    fun dogruSayisi(ctx: Context, sure: Int, ayet: Int) = sp(ctx).getInt("d_${sure}_$ayet", 0)
    /** Bir ayetin ezberlendi sayılması için gereken hatasız okuma sayısı */
    fun tekrarHedefi(ctx: Context) = sp(ctx).getInt("tekrarHedefi", 3)
    fun setTekrarHedefi(ctx: Context, v: Int) = sp(ctx).edit().putInt("tekrarHedefi", v).apply()
    fun ezberlendi(ctx: Context, sure: Int, ayet: Int) = dogruSayisi(ctx, sure, ayet) >= tekrarHedefi(ctx)

    // ---- Çalışma aralığı (ör. 2:1-20)
    fun aralik(ctx: Context, sure: Int): IntRange? = sp(ctx).getString("r_$sure", null)?.split("-")?.let {
        val a = it.getOrNull(0)?.toIntOrNull(); val b = it.getOrNull(1)?.toIntOrNull()
        if (a != null && b != null && a <= b) a..b else null
    }
    fun setAralik(ctx: Context, sure: Int, r: IntRange?) =
        sp(ctx).edit().apply { if (r == null) remove("r_$sure") else putString("r_$sure", "${r.first}-${r.last}") }.apply()

    // ---- Aralıklı tekrar (ezberlenen ayetler 1-3-7-14-30-60 gün arayla tekrar edilir)
    private val ARALIKLAR = intArrayOf(1, 3, 7, 14, 30, 60, 120)
    private fun bugunGun() = LocalDate.now().toEpochDay()
    fun tekrarZamani(ctx: Context, sure: Int, ayet: Int) = sp(ctx).getLong("n_${sure}_$ayet", -1)
    /** Bugün tekrar edilmesi gereken ayetler: sure → ayet listesi */
    fun bugunTekrar(ctx: Context): Map<Int, List<Int>> {
        val b = bugunGun()
        return sp(ctx).all.entries.filter { it.key.startsWith("n_") && (it.value as? Long ?: Long.MAX_VALUE) <= b }
            .mapNotNull { e -> e.key.removePrefix("n_").split("_").let { p -> p.getOrNull(0)?.toIntOrNull()?.let { s -> s to (p.getOrNull(1)?.toIntOrNull() ?: 0) } } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sorted() }
    }
    private fun tekrarIlerle(ctx: Context, sure: Int, ayet: Int, dogru: Boolean) {
        val lk = "l_${sure}_$ayet"
        if (dogru) {
            if (!ezberlendi(ctx, sure, ayet)) return
            val oncekiZaman = tekrarZamani(ctx, sure, ayet)
            if (oncekiZaman > bugunGun()) return               // vakti gelmeden okunan tekrar seviyeyi artırmaz
            val l = (sp(ctx).getInt(lk, -1) + 1).coerceAtMost(ARALIKLAR.size - 1)
            sp(ctx).edit().putInt(lk, l).putLong("n_${sure}_$ayet", bugunGun() + ARALIKLAR[l]).apply()
        } else if (tekrarZamani(ctx, sure, ayet) >= 0) {
            sp(ctx).edit().putInt(lk, -1).putLong("n_${sure}_$ayet", bugunGun() + 1).apply()
        }
    }

    // ---- Hata geçmişi (en çok takılınan kelimeler)
    fun hataKaydet(ctx: Context, sure: Int, ayet: Int, kelime: String) {
        val j = JSONObject(sp(ctx).getString("hg", "{}")!!)
        val k = "$sure:$ayet:$kelime"
        j.put(k, j.optInt(k, 0) + 1)
        sp(ctx).edit().putString("hg", j.toString()).apply()
    }
    data class Takilma(val sure: Int, val ayet: Int, val kelime: String, val sayi: Int)
    fun enCokTakilinan(ctx: Context, n: Int = 8): List<Takilma> {
        val j = JSONObject(sp(ctx).getString("hg", "{}")!!)
        return j.keys().asSequence().mapNotNull { k ->
            val p = k.split(":", limit = 3); val s = p.getOrNull(0)?.toIntOrNull(); val a = p.getOrNull(1)?.toIntOrNull()
            if (s == null || a == null) null else Takilma(s, a, p.getOrElse(2) { "" }, j.optInt(k))
        }.sortedByDescending { it.sayi }.take(n).toList()
    }
    fun hataGecmisiSil(ctx: Context) = sp(ctx).edit().remove("hg").apply()

    // ---- Hata uyarıları
    fun hataTitresim(ctx: Context) = sp(ctx).getBoolean("uyariTitresim", true)
    fun setHataTitresim(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("uyariTitresim", v).apply()
    fun hataSesi(ctx: Context) = sp(ctx).getBoolean("uyariSes", false)
    fun setHataSesi(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("uyariSes", v).apply()

    // ---- Benzer ayetler (müteşabihat): ortak ifadesi çok olan ayetler, assets/benzer.tsv
    @Volatile private var benzerHarita: Map<String, List<Pair<Int, Int>>>? = null
    fun benzerler(ctx: Context, sure: Int, ayet: Int): List<Pair<Int, Int>> {
        val m = benzerHarita ?: runCatching {
            val h = HashMap<String, List<Pair<Int, Int>>>()
            ctx.assets.open("benzer.tsv").bufferedReader(Charsets.UTF_8).forEachLine { l ->
                val p = l.split('\t'); if (p.size < 2) return@forEachLine
                h[p[0]] = p[1].split(',').mapNotNull { x -> val q = x.split(':'); val a = q.getOrNull(0)?.toIntOrNull(); val b = q.getOrNull(1)?.toIntOrNull(); if (a != null && b != null) a to b else null }
            }
            h
        }.getOrElse { emptyMap() }.also { benzerHarita = it }
        return m["$sure:$ayet"] ?: emptyList()
    }

    /** Okurken bir ayeti benzer bir ayetle karıştırma kaydı */
    data class Karisma(val sure: Int, val ayet: Int, val sure2: Int, val ayet2: Int, val sayi: Int)
    fun karismaKaydet(ctx: Context, sure: Int, ayet: Int, sure2: Int, ayet2: Int) {
        val j = JSONObject(sp(ctx).getString("kr", "{}")!!)
        val k = "$sure:$ayet>$sure2:$ayet2"
        j.put(k, j.optInt(k, 0) + 1)
        sp(ctx).edit().putString("kr", j.toString()).apply()
    }
    fun karismalar(ctx: Context, n: Int = 8): List<Karisma> {
        val j = JSONObject(sp(ctx).getString("kr", "{}")!!)
        return j.keys().asSequence().mapNotNull { k ->
            val p = k.split(">"); val a = p.getOrNull(0)?.split(":"); val b = p.getOrNull(1)?.split(":")
            val s1 = a?.getOrNull(0)?.toIntOrNull(); val a1 = a?.getOrNull(1)?.toIntOrNull()
            val s2 = b?.getOrNull(0)?.toIntOrNull(); val a2 = b?.getOrNull(1)?.toIntOrNull()
            if (s1 == null || a1 == null || s2 == null || a2 == null) null else Karisma(s1, a1, s2, a2, j.optInt(k))
        }.sortedByDescending { it.sayi }.take(n).toList()
    }
    fun karismaSil(ctx: Context) = sp(ctx).edit().remove("kr").apply()

    /** İki metnin kelime farkları: her kelime için ortak mı (true) */
    fun ortakKelimeler(a: List<String>, b: List<String>): BooleanArray {
        val x = a.map { normal(it) }; val y = b.map { normal(it) }
        val d = Array(x.size + 1) { IntArray(y.size + 1) }
        for (i in x.indices.reversed()) for (j in y.indices.reversed())
            d[i][j] = if (x[i] == y[j]) d[i + 1][j + 1] + 1 else maxOf(d[i + 1][j], d[i][j + 1])
        val o = BooleanArray(x.size); var i = 0; var j = 0
        while (i < x.size && j < y.size) {
            if (x[i] == y[j]) { o[i] = true; i++; j++ } else if (d[i + 1][j] >= d[i][j + 1]) i++ else j++
        }
        return o
    }

    /** Aralıklı tekrar durumunun anlık kopyası (hatalı sayılan okumayı geri almak için) */
    data class TekrarDurum(val seviye: Int?, val zaman: Long?)
    fun tekrarDurumu(ctx: Context, sure: Int, ayet: Int): TekrarDurum {
        val p = sp(ctx)
        return TekrarDurum(if (p.contains("l_${sure}_$ayet")) p.getInt("l_${sure}_$ayet", -1) else null,
            if (p.contains("n_${sure}_$ayet")) p.getLong("n_${sure}_$ayet", -1) else null)
    }

    /**
     * Kullanıcı "doğru okudum" dedi. Kelimenin hata geçmişi kaydı geri alınır (kayitli ise).
     * Ayetin başka hatası kalmadıysa (ayetTemiz) hatalı okuma sayımı ve tekrar takvimi eski hâline döner,
     * okuma doğru sayılır.
     */
    fun hataDuzelt(ctx: Context, sure: Int, ayet: Int, kelime: String, kayitli: Boolean, ayetTemiz: Boolean, onceki: TekrarDurum?) {
        if (kayitli) {
            val j = JSONObject(sp(ctx).getString("hg", "{}")!!)
            val k = "$sure:$ayet:$kelime"
            val v = j.optInt(k, 0) - 1
            if (v <= 0) j.remove(k) else j.put(k, v)
            sp(ctx).edit().putString("hg", j.toString()).apply()
        }
        if (ayetTemiz && onceki != null) {
            val e = sp(ctx).edit().putInt("h_${sure}_$ayet", (hataSayisi(ctx, sure, ayet) - 1).coerceAtLeast(0))
            if (onceki.seviye == null) e.remove("l_${sure}_$ayet") else e.putInt("l_${sure}_$ayet", onceki.seviye)
            if (onceki.zaman == null) e.remove("n_${sure}_$ayet") else e.putLong("n_${sure}_$ayet", onceki.zaman)
            e.commit()
            dogruOkundu(ctx, sure, ayet)
        }
    }

    // ---- Oturum geçmişi
    data class Oturum(val sure: Int, val tarih: String, val sn: Int, val dogruluk: Int, val kelime: Int)
    fun oturumKaydet(ctx: Context, o: Oturum) {
        val a = org.json.JSONArray(sp(ctx).getString("ot", "[]")!!)
        val yeni = org.json.JSONArray().put(JSONObject().put("s", o.sure).put("t", o.tarih).put("sn", o.sn).put("d", o.dogruluk).put("k", o.kelime))
        for (i in 0 until minOf(a.length(), 19)) yeni.put(a.get(i))
        sp(ctx).edit().putString("ot", yeni.toString()).apply()
    }
    fun oturumlar(ctx: Context): List<Oturum> {
        val a = org.json.JSONArray(sp(ctx).getString("ot", "[]")!!)
        return (0 until a.length()).map { val o = a.getJSONObject(it); Oturum(o.optInt("s"), o.optString("t"), o.optInt("sn"), o.optInt("d"), o.optInt("k")) }
    }
    fun ezberlenenSayi(ctx: Context, sure: Int, toplam: Int) = (1..toplam).count { ezberlendi(ctx, sure, it) }
    fun hataSayisi(ctx: Context, sure: Int, ayet: Int) = sp(ctx).getInt("h_${sure}_$ayet", 0)

    fun dogruOkundu(ctx: Context, sure: Int, ayet: Int) {
        sp(ctx).edit().putInt("d_${sure}_$ayet", dogruSayisi(ctx, sure, ayet) + 1).commit(); calisildi(ctx, sure, ayet)
        tekrarIlerle(ctx, sure, ayet, true)
    }
    fun hataliOkundu(ctx: Context, sure: Int, ayet: Int) {
        sp(ctx).edit().putInt("h_${sure}_$ayet", hataSayisi(ctx, sure, ayet) + 1).apply(); calisildi(ctx, sure, ayet)
        tekrarIlerle(ctx, sure, ayet, false)
    }
    fun elleEzberlendi(ctx: Context, sure: Int, ayet: Int, evet: Boolean) {
        sp(ctx).edit().putInt("d_${sure}_$ayet", if (evet) tekrarHedefi(ctx) else 0).commit()
        if (evet) { calisildi(ctx, sure, ayet); tekrarIlerle(ctx, sure, ayet, true) }
        else sp(ctx).edit().remove("n_${sure}_$ayet").remove("l_${sure}_$ayet").apply()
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
