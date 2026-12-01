package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Elif-Bâ harfi: harf, Türkçe adı, Arapça adı (seslendirme için), birleşir mi */
data class ElifHarf(val harf: String, val ad: String, val arapcaAd: String, val birlesir: Boolean = true)

/** Ders: başlık, açıklama, okunacak öğeler, video araması; tur: 0 harf, 1 yazılış, 2 öğe, 3 ayet */
data class Ders(val no: Int, val baslik: String, val ozet: String, val aciklama: String, val ogeler: List<String> = emptyList(),
                val tur: Int = 2, val video: String = "")

object Ogren {
    val HARFLER = listOf(
        ElifHarf("ا", "Elif", "ألف", false), ElifHarf("ب", "Be", "باء"), ElifHarf("ت", "Te", "تاء"), ElifHarf("ث", "Se", "ثاء"),
        ElifHarf("ج", "Cim", "جيم"), ElifHarf("ح", "Ha", "حاء"), ElifHarf("خ", "Hı", "خاء"), ElifHarf("د", "Dal", "دال", false),
        ElifHarf("ذ", "Zel", "ذال", false), ElifHarf("ر", "Ra", "راء", false), ElifHarf("ز", "Ze", "زاي", false), ElifHarf("س", "Sin", "سين"),
        ElifHarf("ش", "Şın", "شين"), ElifHarf("ص", "Sad", "صاد"), ElifHarf("ض", "Dad", "ضاد"), ElifHarf("ط", "Tı", "طاء"),
        ElifHarf("ظ", "Zı", "ظاء"), ElifHarf("ع", "Ayn", "عين"), ElifHarf("غ", "Ğayn", "غين"), ElifHarf("ف", "Fe", "فاء"),
        ElifHarf("ق", "Kaf", "قاف"), ElifHarf("ك", "Kef", "كاف"), ElifHarf("ل", "Lam", "لام"), ElifHarf("م", "Mim", "ميم"),
        ElifHarf("ن", "Nun", "نون"), ElifHarf("و", "Vav", "واو", false), ElifHarf("ه", "He", "هاء"), ElifHarf("ي", "Ye", "ياء")
    )

    fun harf(h: String) = HARFLER.firstOrNull { it.harf == h }

    /** Mahreç bilgisi (Elif için hemzenin mahreci) */
    fun mahrecBilgi(h: String): Harf? = Mahrec.HARFLER.firstOrNull { it.harf == (if (h == "ا") "ء" else h) }

    private const val TATVIL = "ـ"
    /** Başta, ortada, sonda yazılışlar */
    fun yazilislar(h: ElifHarf): List<Pair<String, String>> = if (h.birlesir)
        listOf("Tek" to h.harf, "Başta" to h.harf + TATVIL, "Ortada" to TATVIL + h.harf + TATVIL, "Sonda" to TATVIL + h.harf)
    else listOf("Tek" to h.harf, "Sonda" to TATVIL + h.harf)

    private fun hece(isaret: String) = HARFLER.map { (if (it.harf == "ا") "أ" else it.harf) + isaret }

    private const val FETHA = "َ"; private const val KESRE = "ِ"; private const val ZAMME = "ُ"
    private const val SUKUN = "ْ"; private const val SEDDE = "ّ"

    val DERSLER = listOf(
        Ders(1, "Harfler (1)", "ا ب ت ث ج ح خ",
            "Kur'an harfleri sağdan sola okunur ve yazılır. Bu derste ilk 7 harfi tanıyın. Harfe dokunun: adını dinleyin, çıkış yerini (mahrecini) resimli görün.",
            HARFLER.take(7).map { it.harf }, tur = 0, video = "Diyanet Elif-Bâ 1. ders harfler"),
        Ders(2, "Harfler (2)", "د ذ ر ز س ش ص",
            "Dal, Zel, Ra, Ze kendinden sonraki harfle birleşmez. Sin, Şın, Sad dişler ve dil ucuyla okunur.",
            HARFLER.drop(7).take(7).map { it.harf }, tur = 0, video = "Diyanet Elif-Bâ 2. ders harfler"),
        Ders(3, "Harfler (3)", "ض ط ظ ع غ ف ق",
            "Dad, Tı, Zı, Ğayn ve Kaf kalın harflerdir; ağız dolgun okunur. Ayn boğazın ortasından çıkar.",
            HARFLER.drop(14).take(7).map { it.harf }, tur = 0, video = "Diyanet Elif-Bâ 3. ders harfler"),
        Ders(4, "Harfler (4)", "ك ل م ن و ه ي",
            "Son 7 harf. Vav kendinden sonraki harfle birleşmez. Mim ve Nun'da genizden gelen gunne sesi vardır.",
            HARFLER.drop(21).map { it.harf }, tur = 0, video = "Diyanet Elif-Bâ 4. ders harfler"),
        Ders(5, "Harflerin Yazılışı", "Başta · ortada · sonda",
            "Harfler kelimenin başında, ortasında ve sonunda farklı şekillerde yazılır. Birleşmeyen harfler (ا د ذ ر ز و) sadece öncekine bağlanır.",
            HARFLER.map { it.harf }, tur = 1, video = "Diyanet Elif-Bâ harflerin başta ortada sonda yazılışı"),
        Ders(6, "Üstün (Fetha)", "بَ — \"e / a\" sesi",
            "Harfin üstündeki küçük eğik çizgiye üstün denir. Harfe \"e\" sesi verir; kalın harflerde \"a\" okunur: بَ (be), قَ (ka).",
            hece(FETHA), video = "Diyanet Elif-Bâ üstün konusu"),
        Ders(7, "Esre (Kesre)", "بِ — \"i / ı\" sesi",
            "Harfin altındaki küçük eğik çizgiye esre denir. Harfe \"i\" sesi verir; kalın harflerde \"ı\" okunur: بِ (bi), قِ (kı).",
            hece(KESRE), video = "Diyanet Elif-Bâ esre konusu"),
        Ders(8, "Ötre (Damme)", "بُ — \"ü / u\" sesi",
            "Harfin üstündeki küçük vav şekline ötre denir. Harfe \"ü\" sesi verir; kalın harflerde \"u\" okunur: بُ (bü), قُ (ku).",
            hece(ZAMME), video = "Diyanet Elif-Bâ ötre konusu"),
        Ders(9, "Üç Hareke Bir Arada", "بَ بِ بُ",
            "Aynı harfi üstün, esre ve ötre ile sırayla okuyun. Harekelerin sesleri arasındaki farka dikkat edin.",
            listOf("بَ بِ بُ", "تَ تِ تُ", "حَ حِ حُ", "خَ خِ خُ", "سَ سِ سُ", "صَ صِ صُ", "دَ دِ دُ", "ضَ ضِ ضُ", "عَ عِ عُ", "قَ قِ قُ", "كَ كِ كُ", "هَ هِ هُ"),
            video = "Diyanet Elif-Bâ harekeler"),
        Ders(10, "Cezm (Sükûn)", "أَبْ — sessiz harf",
            "Harfin üstündeki küçük daireye cezm denir. Cezimli harf harekesizdir, kendinden önceki harfe bağlanarak okunur: أَبْ (eb), مِنْ (min).",
            listOf("أَبْ", "أِبْ", "أُبْ", "مِنْ", "قُلْ", "لَمْ", "عَنْ", "هَلْ", "قَدْ", "مَنْ", "لَكُمْ", "يَوْمْ"),
            video = "Diyanet Elif-Bâ cezm konusu"),
        Ders(11, "Şedde", "رَبَّ — harf iki kez",
            "Harfin üstündeki küçük \"w\" şekline şedde denir. Şeddeli harf iki kez okunur: ilki öncekine bağlanır, ikincisi harekesiyle okunur: رَبَّ (rabbe).",
            listOf("رَبَّ", "إِنَّ", "ثُمَّ", "أُمَّ", "حَقَّ", "كُلُّ", "مِمَّا", "اَللّٰهُ", "اَلرَّحْمٰنِ", "قَدَّرَ"),
            video = "Diyanet Elif-Bâ şedde konusu"),
        Ders(12, "Tenvin", "بً بٍ بٌ — \"n\" sesi",
            "Çift üstün, çift esre ve çift ötreye tenvin denir. Kelimenin sonuna \"n\" sesi ekler: بً (ben), بٍ (bin), بٌ (bün).",
            listOf("بً", "بٍ", "بٌ", "كِتَابًا", "رَسُولٌ", "أَحَدٌ", "عَلِيمٌ", "يَوْمَئِذٍ", "غَفُورًا", "نُورٌ"),
            video = "Diyanet Elif-Bâ tenvin konusu"),
        Ders(13, "Med Harfleri", "بَا بِي بُو — uzatma",
            "Üstünden sonra elif, esreden sonra ye, ötreden sonra vav gelirse ses bir elif miktarı uzatılır: بَا (bâ), بِي (bî), بُو (bû).",
            listOf("بَا", "بِي", "بُو", "قَالَ", "قِيلَ", "يَقُولُ", "نُوحٌ", "دِينِ", "كَانُوا", "فِيهَا"),
            video = "Diyanet Elif-Bâ med harfleri"),
        Ders(14, "Uzatma İşareti (Med)", "جَٓاءَ — uzun med",
            "Harfin üstündeki dalgalı çizgiye med işareti denir. Normal uzatmadan daha uzun okunur (2-4 elif).",
            listOf("جَٓاءَ", "السَّمَٓاءِ", "يَٓا أَيُّهَا", "شَٓاءَ", "أُولٰٓئِكَ", "وَلَا الضَّٓالّ۪ينَ"),
            video = "Diyanet Elif-Bâ uzatma işareti med"),
        Ders(15, "Kelime Okuma", "Kur'an'dan kelimeler",
            "Öğrendiğiniz harf ve harekelerle Kur'an'dan sık geçen kelimeleri okuyun. Önce kendiniz okuyun, sonra dinleyip kontrol edin.",
            listOf("اَللّٰهُ", "رَبِّ", "اَلْحَمْدُ", "رَحِيمٌ", "كِتَابٌ", "قُلْ", "هُوَ", "أَحَدٌ", "اَلصَّمَدُ", "يَوْمِ", "اَلدّ۪ينِ", "نَعْبُدُ", "نَسْتَع۪ينُ", "اَلْمُسْتَق۪يمَ"),
            video = "Diyanet Elif-Bâ kelime okuma"),
        Ders(16, "Ayet Okuma: İhlâs", "قُلْ هُوَ اللّٰهُ أَحَدٌ",
            "Artık ayet okuyabilirsiniz. İhlâs sûresini ayet ayet okuyun, sonra hafızdan dinleyip karşılaştırın.",
            emptyList(), tur = 3, video = "Diyanet Elif-Bâ İhlas suresi okuma")
    )

    /** Harfin Türkçe okunuştaki sessizi ve kalın mı */
    private val SESSIZ = mapOf(
        "ا" to "", "أ" to "", "ب" to "b", "ت" to "t", "ث" to "s", "ج" to "c", "ح" to "h", "خ" to "h", "د" to "d", "ذ" to "z",
        "ر" to "r", "ز" to "z", "س" to "s", "ش" to "ş", "ص" to "s", "ض" to "d", "ط" to "t", "ظ" to "z", "ع" to "", "غ" to "ğ",
        "ف" to "f", "ق" to "k", "ك" to "k", "ل" to "l", "م" to "m", "ن" to "n", "و" to "v", "ه" to "h", "ي" to "y"
    )
    private const val KALIN = "خصضطظغقحع"
    private val HAREKE = mapOf('\u064E' to "üstün", '\u0650' to "esre", '\u064F' to "ötre",
        '\u064B' to "iki üstün", '\u064D' to "iki esre", '\u064C' to "iki ötre", '\u0652' to "cezim")

    private fun sesli(h: String, hareke: Char): String {
        val kalin = h in KALIN || (h == "ر" && hareke != '\u0650' && hareke != '\u064D')
        return when (hareke) {
            '\u064E', '\u064B' -> if (kalin) "a" else "e"
            '\u0650', '\u064D' -> if (kalin) "ı" else "i"
            else -> if (kalin) "u" else "ü"
        }.let { if (h == "ح" || h == "ع") mapOf("a" to "a", "ı" to "i", "u" to "u")[it] ?: it else it }
    }

    /** Tek harf + hareke hecelerinin Türkçe anlatımı: "Be üstün be". Diğerleri için null. */
    fun turkce(metin: String): String? {
        harf(metin)?.let { return it.ad }
        val parcalar = metin.split(' ').filter { it.isNotBlank() }
        val cumle = parcalar.map { p ->
            val h = p.take(1); val hr = p.drop(1)
            val ad = harf(if (h == "أ") "ا" else h)?.ad ?: return null
            if (hr.length != 1) return null
            val isim = HAREKE[hr[0]] ?: return null
            if (hr[0] == '\u0652') return null
            val ses = (SESSIZ[h] ?: "") + sesli(if (h == "أ") "ا" else h, hr[0]) + if (hr[0] in "\u064B\u064D\u064C") "n" else ""
            "$ad $isim $ses"
        }
        return cumle.joinToString(", ")
    }

    /** Sesli anlatım metinleri (tırnak, parantez, Arapça harf içermez) */
    val SESLI = mapOf(
        1 to "Birinci dersimizin konusu harfler. Kur'an harfleri sağdan sola okunur ve yazılır. Bu derste ilk yedi harfi tanıyacağız: elif, be, te, se, cim, ha ve hı. Harfe dokunarak adını dinleyin ve çıkış yerini görün.",
        2 to "İkinci dersimizin konusu harfler. Bu derste dal, zel, ra, ze, sin, şın ve sad harflerini öğreneceğiz. Dal, zel, ra ve ze kendinden sonraki harfle birleşmez. Sin, şın ve sad dişler ve dil ucu ile okunur.",
        3 to "Üçüncü dersimizin konusu harfler. Bu derste dad, tı, zı, ayn, ğayn, fe ve kaf harflerini öğreneceğiz. Dad, tı, zı, ğayn ve kaf kalın harflerdir, ağız dolgun okunur. Ayn boğazın ortasından çıkar.",
        4 to "Dördüncü dersimizin konusu harfler. Son yedi harf: kef, lam, mim, nun, vav, he ve ye. Vav kendinden sonraki harfle birleşmez. Mim ve nun harflerinde genizden gelen gunne sesi vardır.",
        5 to "Beşinci dersimizin konusu harflerin yazılışı. Harfler kelimenin başında, ortasında ve sonunda farklı şekillerde yazılır. Elif, dal, zel, ra, ze ve vav sadece kendinden önceki harfe bağlanır.",
        6 to "Altıncı dersimizin konusu üstün. Harfin üstündeki küçük eğik çizgiye üstün denir. Bu işaret harfe e sesi verir. Kalın harflerde a sesiyle okunur. Örneğin be üstün be, kaf üstün ka.",
        7 to "Yedinci dersimizin konusu esre. Harfin altındaki küçük eğik çizgiye esre denir. Bu işaret harfe i sesi verir. Kalın harflerde ı sesiyle okunur. Örneğin be esre bi, kaf esre kı.",
        8 to "Sekizinci dersimizin konusu ötre. Harfin üstündeki küçük vav şekline ötre denir. Bu işaret harfe ü sesi verir. Kalın harflerde u sesiyle okunur. Örneğin be ötre bü, kaf ötre ku.",
        9 to "Dokuzuncu dersimizin konusu üç hareke bir arada. Aynı harfi üstün, esre ve ötre harekeleri ile sırayla okuyun. Örneğin be, bi, bü. Harekelerin sesleri arasındaki farka dikkat edin.",
        10 to "Onuncu dersimizin konusu cezm. Harfin üstündeki küçük daireye cezm denir. Cezimli harf harekesizdir ve kendinden önceki harfe bağlanarak okunur. Örneğin eb, min.",
        11 to "On birinci dersimizin konusu şedde. Harfin üstündeki küçük işarete şedde denir. Şeddeli harf iki kez okunur. İlki kendinden önceki harfe bağlanır, ikincisi harekesiyle okunur. Örneğin rabbe.",
        12 to "On ikinci dersimizin konusu tenvin. Çift üstün, çift esre ve çift ötreye tenvin denir. Bu işaret kelimenin sonuna n sesi ekler. Örneğin ben, bin, bün.",
        13 to "On üçüncü dersimizin konusu med harfleri. Üstünden sonra elif, esreden sonra ye, ötreden sonra vav gelirse ses bir elif miktarı uzatılır. Örneğin baa, bii, buu.",
        14 to "On dördüncü dersimizin konusu uzatma işareti. Harfin üstündeki dalgalı çizgiye med işareti denir. Bu işaretli yerler normal uzatmadan daha uzun okunur, iki ile dört elif miktarı.",
        15 to "On beşinci dersimizin konusu kelime okuma. Öğrendiğiniz harf ve harekelerle Kur'an'dan sık geçen kelimeleri okuyun. Önce kendiniz okuyun, sonra dokunup dinleyerek kontrol edin.",
        16 to "On altıncı dersimizin konusu ayet okuma. Artık ayet okuyabilirsiniz. İhlas suresini ayet ayet okuyun, sonra hafızdan dinleyip karşılaştırın."
    )

    /** Arapça sesin heceyi "harf + hareke adı" diye değil hece olarak okuması için:
     *  tek hece kısa harekeyi uzun sesliyle yazar (بَ → بَا, بِ → بِي, بُ → بُو), tenvini nun ile (بً → بَنْ). */
    fun arapcaHece(metin: String): String? {
        if (okunus(metin) == null) return null
        return metin.split(' ').filter { it.isNotBlank() }.joinToString(" ") { p ->
            if (p.length != 2) p else {
                val h = p[0]; val k = p[1]
                when (k) {
                    '\u064E' -> "$h\u064Eا"; '\u0650' -> "$h\u0650ي"; '\u064F' -> "$h\u064Fو"
                    '\u064B' -> "$h\u064Eنْ"; '\u064D' -> "$h\u0650نْ"; '\u064C' -> "$h\u064Fنْ"
                    else -> p
                }
            }
        }
    }

    /** Harekeli hece/kelimenin elif-bâ usulü okunuşu: بَ → "be", بِ → "bi", قُ → "ku", أَبْ → "eb", بً → "ben".
     *  Şedde, med harfi vb. içerenlerde null (Arapça seslendirmeye bırakılır). */
    fun okunus(metin: String): String? {
        val parcalar = metin.split(' ').filter { it.isNotBlank() }
        if (parcalar.isEmpty()) return null
        return parcalar.map { p ->
            val sb = StringBuilder(); var i = 0
            while (i < p.length) {
                var h = p[i].toString()
                if (h == "ـ") { i++; continue }
                if (h == "أ" || h == "إ" || h == "ء") h = if (h == "إ") "إ" else "ا"
                val sessiz = if (h == "إ") "" else SESSIZ[h] ?: return null
                i++
                var hareke: Char? = if (h == "إ") '\u0650' else null
                while (i < p.length && p[i] in '\u064B'..'\u0652') {
                    if (p[i] == '\u0651') return null
                    hareke = p[i]; i++
                }
                val hk = hareke ?: return null
                val asil = if (h == "إ") "ا" else h
                if (hk == '\u0652') sb.append(sessiz)
                else sb.append(sessiz).append(sesli(asil, hk)).append(if (hk in "\u064B\u064D\u064C") "n" else "")
            }
            if (sb.isEmpty()) return null
            sb.toString()
        }.joinToString(", ")
    }

    private fun sp(c: Context) = c.getSharedPreferences("ogren", Context.MODE_PRIVATE)
    fun tamam(c: Context, no: Int) = sp(c).getBoolean("d$no", false)
    fun tamamla(c: Context, no: Int) = sp(c).edit().putBoolean("d$no", true).apply()
    fun tamamSayi(c: Context) = DERSLER.count { tamam(c, it.no) }
}

/** Şematik ağız-boğaz kesiti: harfin çıkış yerini (mahrecini) işaretler. Yüz sola bakar. */
class MahrecCizim(ctx: Context, private val harf: String, private val vurgu: Int, private val cizgi: Int, private val yazi: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val NOKTALAR = mapOf(
        "bogaz_alt" to (182f to 232f), "bogaz_orta" to (184f to 206f), "bogaz_ust" to (180f to 180f),
        "kaf" to (164f to 147f), "kef" to (148f to 139f), "dil_orta" to (116f to 132f), "dil_kenar" to (96f to 139f),
        "lam" to (80f to 137f), "nun" to (71f to 135f), "ra" to (76f to 133f), "dis_dibi" to (62f to 140f),
        "islik" to (58f to 153f), "peltek" to (51f to 146f), "fe" to (44f to 152f), "dudak" to (36f to 149f),
        "cevf" to (118f to 160f), "geniz" to (112f to 104f)
    )
    private val BOLGE_ADI = mapOf(
        "bogaz_alt" to "Boğazın altı", "bogaz_orta" to "Boğazın ortası", "bogaz_ust" to "Boğazın üstü",
        "kaf" to "Dil kökü – yumuşak damak", "kef" to "Dil kökü – damak", "dil_orta" to "Dil ortası – damak",
        "dil_kenar" to "Dil kenarı – azı dişleri", "lam" to "Dil kenarları – ön damak", "nun" to "Dil ucu – ön damak",
        "ra" to "Dil ucu – ön damak", "dis_dibi" to "Dil ucu – üst diş dipleri", "islik" to "Dil ucu – alt diş içi",
        "peltek" to "Dil ucu – üst diş uçları", "fe" to "Alt dudak – üst dişler", "dudak" to "İki dudak",
        "cevf" to "Ağız boşluğu", "geniz" to "Geniz"
    )

    private fun nokta(): String = when (harf) {
        "ء", "ا", "ه" -> "bogaz_alt"; "ع", "ح" -> "bogaz_orta"; "غ", "خ" -> "bogaz_ust"; "ق" -> "kaf"; "ك" -> "kef"
        "ج", "ش", "ي" -> "dil_orta"; "ض" -> "dil_kenar"; "ل" -> "lam"; "ن" -> "nun"; "ر" -> "ra"
        "ط", "د", "ت" -> "dis_dibi"; "ص", "ز", "س" -> "islik"; "ظ", "ذ", "ث" -> "peltek"; "ف" -> "fe"
        "ب", "م", "و" -> "dudak"; "med" -> "cevf"; else -> "geniz"
    }

    override fun onMeasure(w: Int, h: Int) {
        val gen = MeasureSpec.getSize(w)
        setMeasuredDimension(gen, (gen * 245f / 230f).toInt() + (26 * resources.displayMetrics.density).toInt())
    }

    override fun onDraw(c: Canvas) {
        val s = width / 230f
        c.save(); c.scale(s, s); c.translate(0f, -8f)
        p.style = Paint.Style.FILL
        // Baş ve boyun
        val bas = Path().apply {
            moveTo(118f, 12f); cubicTo(70f, 14f, 52f, 50f, 50f, 82f); lineTo(30f, 110f); lineTo(46f, 118f)
            lineTo(40f, 132f); quadTo(30f, 142f, 33f, 149f); quadTo(30f, 158f, 38f, 162f); lineTo(40f, 172f)
            quadTo(46f, 200f, 78f, 204f); lineTo(100f, 206f); quadTo(118f, 222f, 120f, 252f); lineTo(214f, 252f)
            quadTo(206f, 180f, 214f, 130f); cubicTo(222f, 60f, 186f, 12f, 118f, 12f); close()
        }
        p.color = (yazi and 0x00FFFFFF) or (0x10 shl 24); c.drawPath(bas, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = (yazi and 0x00FFFFFF) or (0x66 shl 24); c.drawPath(bas, p)
        // Geniz boşluğu
        p.style = Paint.Style.FILL; p.color = (cizgi and 0x00FFFFFF) or (0x55 shl 24)
        c.drawRoundRect(RectF(58f, 96f, 172f, 114f), 9f, 9f, p)
        // Damak (sert + yumuşak) ve küçük dil
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = (yazi and 0x00FFFFFF) or (0x99 shl 24)
        c.drawPath(Path().apply { moveTo(54f, 134f); quadTo(90f, 118f, 132f, 121f); quadTo(158f, 124f, 170f, 136f); quadTo(174f, 146f, 168f, 150f) }, p)
        // Boğaz arka duvarı
        c.drawPath(Path().apply { moveTo(176f, 116f); quadTo(194f, 160f, 190f, 250f) }, p)
        // Gırtlak
        c.drawPath(Path().apply { moveTo(168f, 196f); lineTo(176f, 244f) }, p)
        // Dişler
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        c.drawRoundRect(RectF(47f, 134f, 56f, 146f), 2f, 2f, p); c.drawRoundRect(RectF(48f, 153f, 57f, 164f), 2f, 2f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f; p.color = (yazi and 0x00FFFFFF) or (0x88 shl 24)
        c.drawRoundRect(RectF(47f, 134f, 56f, 146f), 2f, 2f, p); c.drawRoundRect(RectF(48f, 153f, 57f, 164f), 2f, 2f, p)
        // Dil
        val dil = Path().apply {
            moveTo(60f, 150f); quadTo(70f, 138f, 100f, 138f); quadTo(140f, 134f, 160f, 152f)
            quadTo(172f, 172f, 166f, 198f); quadTo(150f, 206f, 140f, 190f); quadTo(110f, 172f, 66f, 166f); quadTo(56f, 160f, 60f, 150f); close()
        }
        p.style = Paint.Style.FILL; p.color = 0xFFE59A9A.toInt(); c.drawPath(dil, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0xFFB86B6B.toInt(); c.drawPath(dil, p)
        // Dudaklar
        p.style = Paint.Style.FILL; p.color = 0xFFD07A7A.toInt()
        c.drawOval(RectF(30f, 139f, 44f, 149f), p); c.drawOval(RectF(31f, 151f, 45f, 162f), p)
        // Çıkış noktası
        val k = nokta(); val (x, y) = NOKTALAR[k] ?: (112f to 104f)
        p.style = Paint.Style.FILL; p.color = (vurgu and 0x00FFFFFF) or (0x44 shl 24); c.drawCircle(x, y, 13f, p)
        p.color = vurgu; c.drawCircle(x, y, 6f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.WHITE; c.drawCircle(x, y, 6f, p)
        c.restore()
        // Etiket
        p.style = Paint.Style.FILL; p.color = yazi; p.textSize = 13f * resources.displayMetrics.scaledDensity; p.isFakeBoldText = true
        p.textAlign = Paint.Align.CENTER
        c.drawText(BOLGE_ADI[k] ?: "", width / 2f, height - 6f * resources.displayMetrics.density, p)
    }
}
