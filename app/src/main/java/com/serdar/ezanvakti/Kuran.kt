package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Sure(val no: Int, val ad: String, val ayetSayisi: Int)
data class Ayet(val no: Int, val arapca: String, val meal: String, val ses: String)

/** Kur'an-ı Kerîm: sure listesi, açık kaynaklı servisten (alquran.cloud) indirme ve önbellek. */
object Kuran {
    private var diyanetMetin: Map<Int, String>? = null

    /** Türkiye hattı: Diyanet İşleri Başkanlığı Kur'an-ı Kerim metni (assets/diyanet_kuran.txt, satır: sure|ayet|metin). */
    private fun diyanet(ctx: Context): Map<Int, String> = diyanetMetin ?: synchronized(this) {
        diyanetMetin ?: runCatching {
            val m = HashMap<Int, String>(8000)
            ctx.assets.open("diyanet_kuran.txt").bufferedReader(Charsets.UTF_8).useLines { ls ->
                for (l in ls) {
                    val a = l.indexOf('|'); val b = l.indexOf('|', a + 1)
                    if (a > 0 && b > a) m[l.substring(0, a).toInt() * 1000 + l.substring(a + 1, b).toInt()] = l.substring(b + 1)
                }
            }
            m as Map<Int, String>
        }.getOrDefault(emptyMap()).also { diyanetMetin = it }
    }

    /** Türkiye hattı için Diyanet metni var mı (varsa imla kuralı uygulanmaz) */
    fun diyanetVar(ctx: Context, sure: Int, ayet: Int) = diyanet(ctx).containsKey(sure * 1000 + ayet)
    fun diyanetMetin(ctx: Context, sure: Int, ayet: Int): String? = diyanet(ctx)[sure * 1000 + ayet]

    private val ADLAR = listOf(
        "Fâtiha", "Bakara", "Âl-i İmrân", "Nisâ", "Mâide", "En'âm", "A'râf", "Enfâl", "Tevbe", "Yûnus",
        "Hûd", "Yûsuf", "Ra'd", "İbrâhîm", "Hicr", "Nahl", "İsrâ", "Kehf", "Meryem", "Tâhâ",
        "Enbiyâ", "Hac", "Mü'minûn", "Nûr", "Furkân", "Şuarâ", "Neml", "Kasas", "Ankebût", "Rûm",
        "Lokmân", "Secde", "Ahzâb", "Sebe'", "Fâtır", "Yâsîn", "Sâffât", "Sâd", "Zümer", "Mü'min",
        "Fussilet", "Şûrâ", "Zuhruf", "Duhân", "Câsiye", "Ahkâf", "Muhammed", "Fetih", "Hucurât", "Kâf",
        "Zâriyât", "Tûr", "Necm", "Kamer", "Rahmân", "Vâkıa", "Hadîd", "Mücâdele", "Haşr", "Mümtehine",
        "Saf", "Cuma", "Münâfikûn", "Teğâbün", "Talâk", "Tahrîm", "Mülk", "Kalem", "Hâkka", "Meâric",
        "Nûh", "Cin", "Müzzemmil", "Müddessir", "Kıyâme", "İnsân", "Mürselât", "Nebe'", "Nâziât", "Abese",
        "Tekvîr", "İnfitâr", "Mutaffifîn", "İnşikâk", "Bürûc", "Târık", "A'lâ", "Ğâşiye", "Fecr", "Beled",
        "Şems", "Leyl", "Duhâ", "İnşirâh", "Tîn", "Alak", "Kadr", "Beyyine", "Zilzâl", "Âdiyât",
        "Kâria", "Tekâsür", "Asr", "Hümeze", "Fîl", "Kureyş", "Mâûn", "Kevser", "Kâfirûn", "Nasr",
        "Tebbet", "İhlâs", "Felak", "Nâs"
    )
    private val SAYILAR = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6
    )
    val sureler: List<Sure> = ADLAR.mapIndexed { i, ad -> Sure(i + 1, ad, SAYILAR[i]) }

    private fun dosya(ctx: Context, no: Int) = File(File(ctx.filesDir, "kuran").apply { mkdirs() }, "$no.json")

    fun indirildiMi(ctx: Context, no: Int) = dosya(ctx, no).exists()

    private fun getir(adres: String): String {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "EzanVakti-Android")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** Sureyi yükler (önbellekte yoksa indirir). Arka plan iş parçacığında çağrılmalı. */
    fun yukle(ctx: Context, no: Int): List<Ayet> {
        val f = dosya(ctx, no)
        val json = try {
            Ag.onbellekli(f, "https://api.alquran.cloud/v1/surah/$no/editions/quran-uthmani,tr.diyanet,ar.alafasy")
        } catch (e: Exception) {
            Ag.onbellekli(f, "https://api.alquran.cloud/v1/surah/$no/editions/quran-uthmani,tr.yazir,ar.alafasy")
        }
        val veri = JSONObject(json).getJSONArray("data")
        val ar = veri.getJSONObject(0).getJSONArray("ayahs")
        val tr = if (veri.length() > 1) veri.getJSONObject(1).getJSONArray("ayahs") else null
        val ses = if (veri.length() > 2) veri.getJSONObject(2).getJSONArray("ayahs") else null
        return (0 until ar.length()).map { i ->
            val a = ar.getJSONObject(i)
            val metin = a.getString("text")
            Ayet(
                a.getInt("numberInSurah"), metin,
                tr?.optJSONObject(i)?.optString("text") ?: "",
                ses?.optJSONObject(i)?.optString("audio") ?: ""
            )
        }
    }
}

data class SayfaAyet(
    val sure: Int, val sureAdAr: String, val ayet: Int, val arapca: String, val meal: String, val cuz: Int,
    val tecvid: String = "", val okunus: String = ""
)

data class YerImi(val sayfa: Int, val sure: Int, val ayet: Int, val zaman: Long)

/** Mushaf sayfa sayfa okuma, meal kaynakları ve yer imleri. Sayfalar Diyanet mushafıyla aynıdır: Fâtiha + 604 sayfa (içeride 1..605). */
object Mushaf {
    const val SAYFA_SAYISI = 605
    /** Ekranda görünen sayfa numarası: Fâtiha sayılmaz, Bakara 1. sayfadan başlar (içeride 2. sayfa) */
    fun etiket(p: Int) = if (p <= 1) "Fâtiha" else (p - 1).toString()
    fun sayfaYazi(p: Int) = if (p <= 1) "Fâtiha" else "Sayfa ${p - 1}"
    val SURE_SAYFA = intArrayOf(
        1, 2, 50, 77, 106, 128, 151, 177, 187, 208, 221, 235, 249, 255, 262, 267, 282, 293, 305, 312,
        322, 332, 342, 350, 359, 367, 377, 385, 396, 404, 411, 415, 418, 428, 434, 440, 446, 453, 458, 467,
        477, 483, 489, 496, 499, 502, 507, 511, 515, 518, 520, 523, 526, 528, 531, 534, 537, 542, 545, 549,
        551, 553, 554, 556, 558, 560, 562, 564, 566, 568, 570, 572, 574, 575, 577, 578, 580, 582, 583, 585,
        586, 587, 588, 589, 590, 591, 592, 592, 593, 594, 595, 596, 596, 597, 597, 598, 599, 599, 600, 600,
        601, 601, 602, 602, 602, 603, 603, 603, 604, 604, 604, 605, 605, 605
    )
    val CUZ_SAYFA = intArrayOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
        402, 422, 442, 462, 482, 502, 522, 542, 562, 582
    )
    /**
     * İnternet servisinin (alquran.cloud) Medine dizilimi 582. sayfaya kadar Diyanet ile aynıdır; son cüz orada 23, Diyanet'te 24 sayfadır.
     * Medine'nin 582..604. sayfalarının ilk ayetleri (sûre * 1000 + ayet).
     */
    private const val AYRILMA = 582
    private val MEDINE_BAS = intArrayOf(
        78001, 78031, 79016, 80001, 81001, 82001, 83007, 83035, 85001, 86001, 87016, 89001,
        89024, 91001, 92015, 95001, 97001, 98008, 100010, 103001, 106001, 109001, 112001
    )
    private fun medineSayfasi(anahtar: Int): Int = AYRILMA + MEDINE_BAS.indexOfLast { it <= anahtar }.coerceAtLeast(0)

    /** Servisten bir Diyanet sayfasının ayetleri; son cüzde ilgili Medine sayfalarından derlenir */
    private fun sayfaVerisi(ctx: Context, sayfa: Int, on: String, baski: String): org.json.JSONArray {
        fun medine(p: Int) = JSONObject(onbellekli(ctx, "${on}_$p.json", "https://api.alquran.cloud/v1/page/$p/$baski"))
            .getJSONObject("data").getJSONArray("ayahs")
        if (sayfa <= AYRILMA) return medine(sayfa)
        val l = harita(ctx)[sayfa.coerceAtMost(SAYFA_SAYISI)].map { it[0] * 1000 + it[1] }
        val sonuc = org.json.JSONArray()
        for (p in medineSayfasi(l.first())..medineSayfasi(l.last())) {
            val a = medine(p)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                if (o.getJSONObject("surah").getInt("number") * 1000 + o.getInt("numberInSurah") in l) sonuc.put(o)
            }
        }
        if (sonuc.length() != l.size) throw RuntimeException("Sayfa $sayfa eksik geldi")
        return sonuc
    }

    // ---- Eski (Medine, 604 sayfa) kayıtların yeni sayfalara taşınması
    /** Eski sayfa numarası → o sayfanın ilk ayetinin yeni sayfası */
    private fun yeniSayfa(ctx: Context, eski: Int): Int =
        if (eski <= AYRILMA || eski > 604) eski else MEDINE_BAS[eski - AYRILMA].let { ayetSayfasi(ctx, it / 1000, it % 1000) }

    /** Eski hatim dizisi (604 hane) → yeni dizi. Yeni sayfa, ayetlerinin bulunduğu eski sayfaların hepsi okunduysa okunmuş sayılır. */
    fun hatimDizisi(ctx: Context, d: String): String {
        if (d.length != 604) return d
        val s = StringBuilder(d.substring(0, AYRILMA)); val h = harita(ctx)
        for (p in AYRILMA + 1..SAYFA_SAYISI) {
            val l = h[p]
            val tamam = l.isNotEmpty() && (medineSayfasi(l.first()[0] * 1000 + l.first()[1])..medineSayfasi(l.last()[0] * 1000 + l.last()[1])).all { d[it - 1] == '1' }
            s.append(if (tamam) '1' else '0')
        }
        return s.toString()
    }

    /** Son cüzdeki yer imi, kaldığın yer ve halka cüzü kayıtlarını bir kez yeni sayfa düzenine çevirir */
    fun sayfaDuzeniTasi(ctx: Context) {
        if (sp(ctx).getInt("sayfa_duzeni", 0) >= 2) return
        val l = yerImleri(ctx)
        if (l.any { it.sayfa > AYRILMA }) kaydet(ctx, l.map { y ->
            if (y.sayfa <= AYRILMA) y else y.copy(sayfa = if (y.ayet > 0) ayetSayfasi(ctx, y.sure, y.ayet) else yeniSayfa(ctx, y.sayfa))
        })
        val ayar = Ayarlar(ctx)
        if (ayar.kaldigiSayfa > AYRILMA) ayar.kaldigiSayfa = yeniSayfa(ctx, ayar.kaldigiSayfa)
        val hp = ctx.getSharedPreferences("ortak_hatim", Context.MODE_PRIVATE); val e = hp.edit()
        for ((k, v) in hp.all) if (k.startsWith("yer_") && k.endsWith("_30") && v is String) {
            val p = v.substringBefore('|').toIntOrNull() ?: continue
            e.putString(k, "${yeniSayfa(ctx, p)}|${v.substringAfter('|')}")
        }
        e.apply()
        sp(ctx).edit().putInt("sayfa_duzeni", 2).apply()
    }

    /** Meal kaynakları: (görünen ad, servis kimliği) */
    val MEALLER = listOf(
        "Diyanet İşleri" to "tr.diyanet",
        "Elmalılı Hamdi Yazır" to "tr.yazir",
        "Ali Bulaç" to "tr.bulac",
        "Okunuş (Latin harfleriyle)" to "tr.transliteration"
    )

    fun cuzOf(sayfa: Int): Int { var c = 1; for (i in CUZ_SAYFA.indices) if (CUZ_SAYFA[i] <= sayfa) c = i + 1; return c }
    fun sureOf(sayfa: Int): Int { var s = 1; for (i in SURE_SAYFA.indices) if (SURE_SAYFA[i] <= sayfa) s = i + 1; return s }

    private fun klasor(ctx: Context) = File(ctx.filesDir, "mushaf").apply { mkdirs() }

    private fun getir(adres: String): String {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "EzanVakti-Android")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun onbellekli(ctx: Context, ad: String, adres: String) = Ag.onbellekli(File(klasor(ctx), ad), adres)

    fun indirildiMi(ctx: Context, sayfa: Int) = File(klasor(ctx), "ar_$sayfa.json").exists()

    /** Sayfayı yükler (arka planda çağrılmalı). Meal indirilemezse metin yine gösterilir. */
    /** sade = true: bilgisayar yazısı için sade imlalı metin (tam elifli, vasl işaretsiz) */
    // ---- Cihaza gömülü veri (internetsiz okuma): sayfa haritası ve mealler
    /** Ayetin mushaf sayfası (gömülü sayfa haritasından); bulunamazsa sûrenin ilk sayfası */
    fun ayetSayfasi(ctx: Context, sure: Int, ayet: Int): Int {
        val h = harita(ctx)
        for (sayfa in 1..SAYFA_SAYISI) if (h[sayfa].any { it[0] == sure && it[1] == ayet }) return sayfa
        return SURE_SAYFA.getOrElse(sure - 1) { 1 }
    }

    /** Sûrenin ayetlerinin mushaf sayfaları (ayet no → sayfa), gömülü sayfa haritasından */
    fun sureSayfalari(ctx: Context, sure: Int): Map<Int, Int> {
        val h = harita(ctx); val m = HashMap<Int, Int>()
        for (sayfa in 1..SAYFA_SAYISI) for (x in h[sayfa]) if (x[0] == sure && x[1] !in m) m[x[1]] = sayfa
        return m
    }

    /** Sûre en çok bir mushaf sayfası uzunluğunda mı (her sayfadaki ayet payına göre yaklaşık). Böyle sûreler ezberde bölünmeden tümüyle gösterilir. */
    private val kisaOn = HashMap<Int, Boolean>()
    fun kisaSure(ctx: Context, sure: Int): Boolean = synchronized(kisaOn) {
        kisaOn.getOrPut(sure) {
            val h = harita(ctx); var pay = 0.0
            for (s in 1..SAYFA_SAYISI) { val l = h[s]; if (l.isEmpty()) continue; val n = l.count { it[0] == sure }; if (n > 0) pay += n.toDouble() / l.size }
            pay in 0.01..1.05
        }
    }

    private var haritaOn: Array<MutableList<IntArray>>? = null
    private fun harita(ctx: Context): Array<MutableList<IntArray>> = haritaOn ?: synchronized(this) {
        haritaOn ?: run {
            val h = Array(SAYFA_SAYISI + 1) { mutableListOf<IntArray>() }
            runCatching {
                ctx.assets.open("sayfa_harita.txt").bufferedReader(Charsets.UTF_8).useLines { ls ->
                    for (l in ls) {
                        val p = l.split('|')
                        if (p.size == 4) h[p[2].toInt().coerceIn(1, SAYFA_SAYISI)].add(intArrayOf(p[0].toInt(), p[1].toInt(), p[3].toInt()))
                    }
                }
            }
            haritaOn = h; h
        }
    }

    private val mealOn = HashMap<String, Map<Int, String>>()
    fun gomuluMeal(ctx: Context, kimlik: String): Map<Int, String> {
        val dosya = when (kimlik) { "tr.diyanet" -> "meal_diyanet.txt"; "tr.yazir" -> "meal_yazir.txt"; "tr.bulac" -> "meal_bulac.txt"; else -> return emptyMap() }
        return synchronized(mealOn) {
            mealOn.getOrPut(kimlik) {
                val m = HashMap<Int, String>(8000)
                runCatching {
                    ctx.assets.open(dosya).bufferedReader(Charsets.UTF_8).useLines { ls ->
                        for (l in ls) {
                            val a = l.indexOf('|'); val b = l.indexOf('|', a + 1)
                            if (a > 0 && b > a) m[l.substring(0, a).toInt() * 1000 + l.substring(a + 1, b).toInt()] = l.substring(b + 1)
                        }
                    }
                }
                m
            }
        }
    }

    /** İnternetsiz sayfa: Diyanet Arapça metni + gömülü meal. Tecvid ve okunuş internet gerektirir. */
    private fun gomuluSayfa(ctx: Context, sayfa: Int, meal: String): List<SayfaAyet>? {
        val liste = harita(ctx)[sayfa.coerceIn(1, SAYFA_SAYISI)]
        if (liste.isEmpty()) return null
        val mealler = gomuluMeal(ctx, meal)
        val ad = SureBilgi.ARAPCA
        return liste.map { (sn, an, cuz) ->
            SayfaAyet(sn, "سورة " + ad.getOrElse(sn - 1) { "" }, an, Kuran.diyanetMetin(ctx, sn, an) ?: "", mealler[sn * 1000 + an] ?: "", cuz)
        }.takeIf { l -> l.all { it.arapca.isNotEmpty() } }
    }

    fun yukle(ctx: Context, sayfa: Int, meal: String, tecvidli: Boolean = false, sade: Boolean = false, okunuslu: Boolean = false): List<SayfaAyet> {
        if (sade) gomuluSayfa(ctx, sayfa, meal)?.let { g ->
            if (!okunuslu && meal != "tr.transliteration") return g
            // okunuş (Latin harfleri) yalnızca internetten gelir; yoksa boş kalır
            val ok = runCatching {
                sayfaVerisi(ctx, sayfa, "okunus", "tr.transliteration")
            }.getOrNull()
            return g.mapIndexed { i, a ->
                val t = ok?.optJSONObject(i)?.optString("text") ?: ""
                a.copy(okunus = t, meal = if (meal == "tr.transliteration") t else a.meal)
            }
        }
        val arSonuc = runCatching {
            if (sade) sayfaVerisi(ctx, sayfa, "sade", "quran-simple") else sayfaVerisi(ctx, sayfa, "ar", "quran-uthmani")
        }
        val ar = arSonuc.getOrNull() ?: return gomuluSayfa(ctx, sayfa, meal) ?: throw arSonuc.exceptionOrNull()!!
        val tr = runCatching {
            sayfaVerisi(ctx, sayfa, meal, meal)
        }.getOrNull()
        val tj = if (!tecvidli || sade) null else runCatching {
            sayfaVerisi(ctx, sayfa, "tj", "quran-tajweed")
        }.getOrNull()
        val ok = if (!okunuslu) null else runCatching {
            sayfaVerisi(ctx, sayfa, "okunus", "tr.transliteration")
        }.getOrNull()
        return (0 until ar.length()).map { i ->
            val a = ar.getJSONObject(i)
            val su = a.getJSONObject("surah")
            val sn = su.getInt("number"); val an = a.getInt("numberInSurah")
            SayfaAyet(sn, su.optString("name"), an,
                (if (sade) Kuran.diyanetMetin(ctx, sn, an) else null) ?: a.getString("text"), tr?.optJSONObject(i)?.optString("text") ?: "", a.optInt("juz", cuzOf(sayfa)),
                tj?.optJSONObject(i)?.optString("text") ?: "", ok?.optJSONObject(i)?.optString("text") ?: "")
        }
    }

    fun sesler(ctx: Context, sayfa: Int): List<String> {
        val a = sayfaVerisi(ctx, sayfa, "ses", "ar.alafasy")
        return (0 until a.length()).map { a.getJSONObject(it).optString("audio") }
    }

    /** Hafızlar: (ad, ülke/üslup, everyayah klasörü). İlk sıradaki varsayılandır. */
    val HAFIZLAR = listOf(
        Triple("Saad el-Gâmidî", "Suudi Arabistan", "Ghamadi_40kbps"),
        Triple("Mişârî Râşid el-Afâsî", "Kuveyt", "Alafasy_64kbps"),
        Triple("Abdurrahman es-Südeys", "Mekke İmamı", "Abdurrahmaan_As-Sudais_64kbps"),
        Triple("Suûd eş-Şureym", "Mekke İmamı", "Saood_ash-Shuraym_64kbps"),
        Triple("Mâhir el-Muaykılî", "Mekke İmamı", "Maher_AlMuaiqly_64kbps"),
        Triple("Yâsir ed-Devserî", "Suudi Arabistan", "Yasser_Ad-Dussary_128kbps"),
        Triple("Ebû Bekir eş-Şâtırî", "Suudi Arabistan", "Abu_Bakr_Ash-Shaatree_64kbps"),
        Triple("Ahmed el-Acemî", "Suudi Arabistan", "ahmed_ibn_ali_al_ajamy_128kbps"),
        Triple("Nâsır el-Katâmî", "Suudi Arabistan", "Nasser_Alqatami_128kbps"),
        Triple("Hânî er-Rifâî", "Suudi Arabistan", "Hani_Rifai_64kbps"),
        Triple("Muhammed Eyyûb", "Medine", "Muhammad_Ayyoub_64kbps"),
        Triple("Abdullah Basfar", "Suudi Arabistan", "Abdullah_Basfar_64kbps"),
        Triple("Fâris Abbâd", "Suudi Arabistan", "Fares_Abbad_64kbps"),
        Triple("Abdülbâsıt Abdüssamed", "Mısır · Murattal", "Abdul_Basit_Murattal_64kbps"),
        Triple("Abdülbâsıt Abdüssamed", "Mısır · Mücevved", "Abdul_Basit_Mujawwad_128kbps"),
        Triple("Mahmûd Halîl el-Husarî", "Mısır", "Husary_64kbps"),
        Triple("Husarî (Muallim)", "Mısır · Öğretici, yavaş", "Husary_Muallim_128kbps"),
        Triple("Muhammed Sıddîk el-Minşâvî", "Mısır", "Minshawy_Murattal_128kbps"),
        Triple("Azîz Alili", "Kuzey Makedonya · Balkan", "aziz_alili_128kbps")
    )

    fun sesAdresi(klasor: String, sure: Int, ayet: Int) =
        "https://everyayah.com/data/$klasor/%03d%03d.mp3".format(sure, ayet)

    /** Tecvid kuralları: kod → (ad, renk) */
    val TECVID = linkedMapOf(
        'h' to ("Hemze-i vasl" to "#AAAAAA"), 's' to ("Okunmayan harf" to "#AAAAAA"), 'l' to ("Lâm-ı şemsiyye" to "#AAAAAA"),
        'n' to ("Med-i tabîî" to "#537FFF"), 'p' to ("Med-i munfasıl (câiz)" to "#4050FF"), 'r' to ("Med-i ârız" to "#4050FF"), 'o' to ("Med-i vâcib (muttasıl)" to "#2144C1"),
        'm' to ("Med-i lâzım" to "#000EBC"), 'q' to ("Kalkale" to "#DD0008"), 'c' to ("İhfâ-i şefevî" to "#D500B7"),
        'f' to ("İhfâ" to "#9400A8"), 'w' to ("İdgâm-ı şefevî" to "#58B800"), 'i' to ("İklâb" to "#26BFFD"),
        'a' to ("İdgâm-ı meal-ğunne" to "#169777"), 'u' to ("İdgâm-ı bilâ-ğunne" to "#169200"),
        'd' to ("İdgâm-ı mütecâniseyn" to "#A1A1A1"), 'b' to ("İdgâm-ı mütekâribeyn" to "#A1A1A1"), 'g' to ("Ğunne" to "#FF7E1E")
    )
    private const val IKI_KELIME = "fcwiaudbp"
    private val TECVID_RE = Regex("\\[([a-z])(?::\\d+)?\\[([^\\]]*)\\]")

    /** "[q[ق]" biçimli tecvid işaretlerini renkli metne çevirir; koyu temada gri tonlar açılır. */
    /** Mushaf tecvid kodu → Tecvid.KURALLAR anahtarı (açıklama kartı için) */
    val TECVID_ANAHTAR = mapOf('h' to "ham_wasl", 's' to "slnt", 'l' to "laam_shamsiyah", 'n' to "madda_normal", 'p' to "madda_permissible", 'r' to "madda_arid",
        'o' to "madda_obligatory", 'm' to "madda_necessary", 'q' to "qalaqah", 'c' to "ikhafa_shafawi", 'f' to "ikhafa", 'w' to "idgham_shafawi",
        'i' to "iqlab", 'a' to "idgham_ghunnah", 'u' to "idgham_wo_ghunnah", 'd' to "idgham_mutajanisayn", 'b' to "idgham_mutaqaribayn", 'g' to "ghunnah")

    fun tecvidMetni(ham: String, koyu: Boolean, dokun: ((Char, Int, String, Int, Int) -> Unit)? = null): CharSequence {
        val ssb = android.text.SpannableStringBuilder()
        var son = 0
        for (m in TECVID_RE.findAll(ham)) {
            ssb.append(ham.substring(son, m.range.first))
            val bas = ssb.length
            ssb.append(m.groupValues[2])
            // Medine verisi munfasıl ve ârız meddi aynı kodla ('p') verir: kelime içinde kalırsa ârızdır
            val kod0 = m.groupValues[1][0].let { k ->
                if (k == 'p' && Tecvid.kelimeDevamEder(TECVID_RE.replace(ham.substring(m.range.last + 1)) { it.groupValues[2] })) 'r' else k
            }
            var renk = android.graphics.Color.parseColor(TECVID[kod0]?.second ?: "#000000")
            if (koyu && (renk == android.graphics.Color.parseColor("#000EBC"))) renk = android.graphics.Color.parseColor("#6C7BFF")
            ssb.setSpan(android.text.style.ForegroundColorSpan(renk), bas, ssb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (dokun != null) {
                val kod = kod0; val r = renk; val parca = m.groupValues[2]
                // Ayetteki kelime sırası (1'den): harf içeren parçalar sayılır, durak işaretleri sayılmaz
                val once = TECVID_RE.replace(ham.substring(0, m.range.first)) { it.groupValues[2] }
                val kelime = once.split(' ').count { t -> t.any { it in '\u0621'..'\u064A' || it == '\u0671' } } +
                    (if (once.isEmpty() || once.endsWith(' ')) 1 else 0)
                // İki kelime arasında duyulan kurallarda (ihfâ, idgâm, iklâb, munfasıl) komşu kelime de birlikte okunur
                val arada = kod in IKI_KELIME
                val sonrasi = TECVID_RE.replace(ham.substring(m.range.last + 1)) { it.groupValues[2] }
                val ilk = if (arada && kod != 'p' && kelime > 1 && once.endsWith(' ') && ' ' !in parca) kelime - 1 else kelime
                val son2 = when {
                    ' ' in parca.trimEnd() -> kelime + 1
                    arada && ilk == kelime && sonrasi.isNotBlank() && !Tecvid.kelimeDevamEder(sonrasi) -> kelime + 1
                    else -> kelime
                }
                ssb.setSpan(object : android.text.style.ClickableSpan() {
                    override fun onClick(w: android.view.View) = dokun(kod, r, parca, ilk, son2)
                    override fun updateDrawState(ds: android.text.TextPaint) { ds.isUnderlineText = false; ds.color = r }
                }, bas, ssb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            son = m.range.last + 1
        }
        ssb.append(ham.substring(son))
        return ssb
    }

    /** Günün ayeti (tarihe göre seçilir, önbelleğe alınır): (sure, ayet, arapça, meal). Arka planda çağrılmalı. */
    fun gununAyeti(ctx: Context): SayfaAyet? = runCatching {
        val gun = java.time.LocalDate.now().toEpochDay()
        val n = ((gun * 7919L) % 6236L).toInt() + 1
        val j = JSONObject(onbellekli(ctx, "gunluk_$n.json", "https://api.alquran.cloud/v1/ayah/$n/editions/quran-uthmani,tr.diyanet"))
            .getJSONArray("data")
        val a = j.getJSONObject(0)
        SayfaAyet(a.getJSONObject("surah").getInt("number"), a.getJSONObject("surah").optString("name"),
            a.getInt("numberInSurah"), a.getString("text"), j.getJSONObject(1).getString("text"), a.optInt("juz", 1))
    }.getOrNull()

    // Yer imleri
    private fun sp(ctx: Context) = ctx.getSharedPreferences("kuran", Context.MODE_PRIVATE)
    fun yerImleri(ctx: Context): List<YerImi> = sp(ctx).getString("yerimleri", "")!!.split("\n").filter { it.isNotBlank() }.mapNotNull {
        val p = it.split("|"); runCatching { YerImi(p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].toLong()) }.getOrNull()
    }
    private fun kaydet(ctx: Context, l: List<YerImi>) =
        sp(ctx).edit().putString("yerimleri", l.joinToString("\n") { "${it.sayfa}|${it.sure}|${it.ayet}|${it.zaman}" }).apply()
    fun yerImiEkle(ctx: Context, y: YerImi) = kaydet(ctx, listOf(y) + yerImleri(ctx).filterNot { it.sayfa == y.sayfa && it.ayet == y.ayet && it.sure == y.sure })
    fun yerImiSil(ctx: Context, y: YerImi) = kaydet(ctx, yerImleri(ctx).filterNot { it == y })
    /** Yer imini listede bir sıra yukarı (yon = -1) ya da aşağı (yon = 1) taşır. */
    fun yerImiTasi(ctx: Context, y: YerImi, yon: Int) {
        val l = yerImleri(ctx).toMutableList()
        val i = l.indexOf(y); val j = i + yon
        if (i < 0 || j < 0 || j >= l.size) return
        l[i] = l[j]; l[j] = y
        kaydet(ctx, l)
    }
    fun sayfaImli(ctx: Context, sayfa: Int) = yerImleri(ctx).any { it.sayfa == sayfa }

    // Beğenilen ayetler ("sure:ayet") ve ayet notları (cihazda saklanır)
    fun begenilenler(ctx: Context): Set<String> = sp(ctx).getStringSet("begenilen", emptySet())!!.toSet()
    fun begenildi(ctx: Context, sure: Int, ayet: Int) = "$sure:$ayet" in begenilenler(ctx)
    fun begeniAyarla(ctx: Context, sure: Int, ayet: Int, acik: Boolean) {
        val s = begenilenler(ctx).toMutableSet(); if (acik) s.add("$sure:$ayet") else s.remove("$sure:$ayet")
        sp(ctx).edit().putStringSet("begenilen", s).apply()
    }
    fun ayetNotu(ctx: Context, sure: Int, ayet: Int): String = sp(ctx).getString("not_${sure}_$ayet", "") ?: ""
    fun ayetNotuYaz(ctx: Context, sure: Int, ayet: Int, not: String) =
        sp(ctx).edit().apply { if (not.isBlank()) remove("not_${sure}_$ayet") else putString("not_${sure}_$ayet", not.trim()) }.apply()
}

/** Namaz takibi: her gün için 5 vakit (Sabah, Öğle, İkindi, Akşam, Yatsı). 0 boş, 1 kılındı, 2 kılınmadı (kaza). */
object Takip {
    val VAKITLER = arrayOf("Sabah", "Öğle", "İkindi", "Akşam", "Yatsı")
    /** Kaza takibi: 5 vakit + vitir (vacip) + oruç */
    val KAZA_ADLARI = arrayOf("Sabah", "Öğle", "İkindi", "Akşam", "Yatsı", "Vitir", "Oruç")
    /** Takipteki vakit → VakitHesap index'i */
    val VAKIT_INDEX = intArrayOf(0, 2, 3, 4, 5)

    private fun sp(ctx: Context) = ctx.getSharedPreferences("takip", Context.MODE_PRIVATE)

    fun gun(ctx: Context, t: java.time.LocalDate): IntArray {
        val s = sp(ctx).getString("g_$t", "00000")!!
        return IntArray(5) { s.getOrNull(it)?.digitToIntOrNull() ?: 0 }
    }

    fun ayarla(ctx: Context, t: java.time.LocalDate, i: Int, durum: Int) {
        val g = gun(ctx, t)
        val eski = g[i]
        if (eski == durum) return
        g[i] = durum
        val e = sp(ctx).edit().putString("g_$t", g.joinToString(""))
        // Kılınmadı olarak işaretlenince kaza borcuna ekle, geri alınınca düş
        if (eski == 2) e.putInt("kaza_$i", (kaza(ctx, i) - 1).coerceAtLeast(0))
        if (durum == 2) e.putInt("kaza_$i", kaza(ctx, i) + 1)
        e.apply()
    }

    fun kaza(ctx: Context, i: Int) = sp(ctx).getInt("kaza_$i", 0)
    fun setKaza(ctx: Context, i: Int, v: Int) = sp(ctx).edit().putInt("kaza_$i", v.coerceAtLeast(0)).apply()
    fun kazaKilinan(ctx: Context) = sp(ctx).getInt("kazaKilinan", 0)
    fun kazaKildim(ctx: Context, i: Int) {
        if (kaza(ctx, i) <= 0) return
        sp(ctx).edit().putInt("kaza_$i", kaza(ctx, i) - 1).putInt("kazaKilinan", kazaKilinan(ctx) + 1).apply()
    }

    /** Bugün dahil (bugün tamamlanmamışsa dünden geriye) art arda 5/5 kılınan gün sayısı. */
    fun seri(ctx: Context): Int {
        var t = java.time.LocalDate.now()
        if (gun(ctx, t).count { it == 1 } < 5) t = t.minusDays(1)
        var n = 0
        while (gun(ctx, t).all { it == 1 } && n < 3650) { n++; t = t.minusDays(1) }
        return n
    }
}

/** Hafız seslerini telefonda saklar (bir kez dinlenen ayet internetsiz de çalar). */
object SesOnbellek {
    private fun dosya(ctx: Context, hafiz: String, sure: Int, ayet: Int) =
        File(File(ctx.filesDir, "ses/$hafiz").apply { mkdirs() }, "%03d%03d.mp3".format(sure, ayet))

    /** Yerelde varsa dosya yolu, yoksa internet adresi */
    fun kaynak(ctx: Context, hafiz: String, sure: Int, ayet: Int): String {
        val f = dosya(ctx, hafiz, sure, ayet)
        return if (f.exists() && f.length() > 1000) f.absolutePath else Mushaf.sesAdresi(hafiz, sure, ayet)
    }

    /** Arka planda indirip saklar */
    fun indir(ctx: Context, hafiz: String, sure: Int, ayet: Int): Boolean {
        return indir(Mushaf.sesAdresi(hafiz, sure, ayet), dosya(ctx, hafiz, sure, ayet))
    }

    /** Hafızın başka kaynaktaki kaydı (kelime zamanları o dosyaya göredir): indirir, dosyayı döner; olmazsa null */
    fun indirAdres(ctx: Context, klasor: String, adres: String, sure: Int, ayet: Int): File? =
        dosya(ctx, klasor, sure, ayet).takeIf { indir(adres, it) }

    private fun indir(adres: String, f: File): Boolean {
        if (f.exists() && f.length() > 1000) return true
        return runCatching {
            val c = java.net.URL(adres).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 30000
            try {
                if (c.responseCode != 200) return false
                val tmp = File(f.parentFile, f.name + ".tmp")
                c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                tmp.renameTo(f)
            } finally { c.disconnect() }
        }.getOrDefault(false)
    }

    fun arkaplandaIndir(ctx: Context, hafiz: String, sure: Int, ayet: Int) {
        val uc = ctx.applicationContext
        Thread { indir(uc, hafiz, sure, ayet) }.start()
    }

    fun boyutMB(ctx: Context): Long = File(ctx.filesDir, "ses").walkTopDown().filter { it.isFile }.sumOf { it.length() } / (1024 * 1024)
    fun temizle(ctx: Context) { File(ctx.filesDir, "ses").deleteRecursively() }
}

/** Hatim takibi: okunan sayfalar, günlük okuma hedefi, tamamlanan hatimler. */
object Hatim {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("hatim", Context.MODE_PRIVATE)
    private fun dizi(ctx: Context) = Mushaf.hatimDizisi(ctx, sp(ctx).getString("sayfalar", "")!!).padEnd(Mushaf.SAYFA_SAYISI, '0')

    fun okunanSayi(ctx: Context) = dizi(ctx).count { it == '1' }
    fun okunduMu(ctx: Context, sayfa: Int) = dizi(ctx).getOrNull(sayfa - 1) == '1'
    fun tamamlanan(ctx: Context) = sp(ctx).getInt("tamam", 0)
    fun hedef(ctx: Context) = sp(ctx).getInt("hedef", 5)
    fun setHedef(ctx: Context, v: Int) = sp(ctx).edit().putInt("hedef", v).apply()
    fun bugun(ctx: Context) = sp(ctx).getInt("g_${java.time.LocalDate.now()}", 0)
    fun ilkOkunmamis(ctx: Context) = dizi(ctx).indexOf('0').let { if (it < 0) 1 else it + 1 }

    /** Sayfa okundu: true dönerse hatim tamamlandı */
    fun okundu(ctx: Context, sayfa: Int): Boolean {
        val d = StringBuilder(dizi(ctx))
        if (d[sayfa - 1] == '1') return false
        d.setCharAt(sayfa - 1, '1')
        val gk = "g_${java.time.LocalDate.now()}"
        sp(ctx).edit().putString("sayfalar", d.toString()).putInt(gk, sp(ctx).getInt(gk, 0) + 1).apply()
        return d.all { it == '1' }
    }

    fun yeniHatim(ctx: Context, tamamlandi: Boolean) {
        val e = sp(ctx).edit().putString("sayfalar", "")
        if (tamamlandi) e.putInt("tamam", tamamlanan(ctx) + 1)
        e.apply()
    }
}

data class Kelime(val arapca: String, val okunus: String, val anlam: String)

/** Türkçe sesli meal: Açık Kuran (acikkuran.com, CC BY-NC-SA 4.0). */
object AcikKuran {
    /** Surenin Türkçe sesli meali (tüm sure tek dosya) */
    fun sesliMeal(sure: Int) = "https://audio.acikkuran.com/tr/$sure.mp3"

    /** Sesli meali telefona indirir (bir kez); dosyayı döndürür */
    fun sesliMealDosya(ctx: Context, sure: Int, ilerleme: (Int) -> Unit): File {
        val d = File(File(ctx.filesDir, "meal_ses").apply { mkdirs() }, "$sure.mp3")
        if (d.exists() && d.length() > 10_000) return d
        var adres = sesliMeal(sure)
        var c: java.net.HttpURLConnection
        var yonlendirme = 0
        while (true) {
            c = java.net.URL(adres).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 30000; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "EzanVakti-Android")
            val k = c.responseCode
            if (k in 300..399 && yonlendirme++ < 5) {
                val yeni = c.getHeaderField("Location") ?: break
                c.disconnect(); adres = java.net.URL(java.net.URL(adres), yeni).toString(); continue
            }
            if (k != 200) { c.disconnect(); throw RuntimeException("sunucu yanıtı $k") }
            break
        }
        try {
            val top = c.contentLengthLong
            val tmp = File(d.parentFile, "$sure.tmp")
            c.inputStream.use { i -> tmp.outputStream().use { o ->
                val buf = ByteArray(32 * 1024); var n: Int; var say = 0L; var son = -1
                while (i.read(buf).also { n = it } > 0) {
                    o.write(buf, 0, n); say += n
                    if (top > 0) { val y = (say * 100 / top).toInt(); if (y != son) { son = y; ilerleme(y) } }
                }
            } }
            if (tmp.length() < 10_000) { tmp.delete(); throw RuntimeException("dosya bulunamadı") }
            tmp.renameTo(d)
        } finally { c.disconnect() }
        return d
    }
}
