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
                val tur: Int = 2, val video: String = "", val sure: Int = 0, val notlar: Map<String, String> = emptyMap(),
                val alistirma: Boolean = true)

/** Kur'an kelimesi: Arapça, okunuş, Türkçe anlam */
data class KuranKelime(val ar: String, val okunus: String, val anlam: String)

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

    private fun hece(isaret: String) = HARFLER.map { it.harf + isaret }

    private const val FETHA = "َ"; private const val KESRE = "ِ"; private const val ZAMME = "ُ"
    private const val SUKUN = "ْ"; private const val SEDDE = "ّ"

    val DERSLER = listOf(
        Ders(1, "Harfler (1)", "ا ب ت ث ج ح خ",
            "Kur'an harfleri sağdan sola okunur ve yazılır. Bu derste ilk 7 harfi tanıyın. Harfe dokunun: adını dinleyin, çıkış yerini (mahrecini) resimli görün.",
            HARFLER.take(7).map { it.harf }, tur = 0, video = "Diyanet Elif-Bâ 1. ders harfler"),
        Ders(2, "Harfler (2)", "د ذ ر ز س ش ص",
            "Dal, Zel, Ra, Ze kendinden sonraki harfle birleşmez. Sin ve Sad dil ucuyla, ıslıklı okunur; Şın dilin ortasından, ses ağızda yayılarak okunur.",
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
        Ders(10, "Cezm (Sükûn)", "اَبْ — sessiz harf",
            "Harfin üstündeki küçük daireye cezm denir. Cezimli harf harekesizdir, kendinden önceki harfe bağlanarak okunur: اَبْ (eb), مِنْ (min).",
            listOf("اَبْ", "اِبْ", "اُبْ", "مِنْ", "قُلْ", "لَمْ", "عَنْ", "هَلْ", "قَدْ", "مَنْ", "لَكُمْ", "بَلْ"),
            video = "Diyanet Elif-Bâ cezm konusu"),
        Ders(11, "Şedde", "رَبَّ — harf iki kez",
            "Harfin üstündeki küçük \"w\" şekline şedde denir. Şeddeli harf iki kez okunur: ilki öncekine bağlanır, ikincisi harekesiyle okunur: رَبَّ (rabbe).",
            listOf("رَبَّ", "اِنَّ", "ثُمَّ", "اُمَّ", "حَقَّ", "كُلُّ", "مِمَّا", "اَللّٰهُ", "اَلرَّحْمٰنِ", "قَدَّرَ"),
            video = "Diyanet Elif-Bâ şedde konusu"),
        Ders(12, "Tenvin", "بً بٍ بٌ — \"n\" sesi",
            "Çift üstün, çift esre ve çift ötreye tenvin denir. Kelimenin sonuna \"n\" sesi ekler: بً (ben), بٍ (bin), بٌ (bün).",
            listOf("بً", "بٍ", "بٌ", "كِتَابًا", "رَسُولٌ", "اَحَدٌ", "عَلٖيمٌ", "يَوْمَئِذٍ", "غَفُورًا", "نُورٌ"),
            video = "Diyanet Elif-Bâ tenvin konusu"),
        Ders(13, "Med Harfleri", "بَا بٖي بُو — uzatma",
            "Üstünden sonra elif, esreden sonra ye, ötreden sonra vav gelirse ses bir elif miktarı uzatılır: بَا (bâ), بٖي (bî), بُو (bû).",
            listOf("بَا", "بٖي", "بُو", "قَالَ", "قٖيلَ", "يَقُولُ", "نُوحٌ", "دٖينِ", "كَانُوا", "فٖيهَا"),
            video = "Diyanet Elif-Bâ med harfleri"),
        Ders(14, "Uzatma İşareti (Med)", "جَٓاءَ — uzun med",
            "Harfin üstündeki dalgalı çizgiye med işareti denir. Normal uzatmadan daha uzun okunur (2-4 elif).",
            listOf("جَٓاءَ", "السَّمَٓاءِ", "يَٓا اَيُّهَا", "شَٓاءَ", "اُولٰٓئِكَ", "وَلَا الضَّٓالّٖينَ"),
            video = "Diyanet Elif-Bâ uzatma işareti med"),
        Ders(15, "Kelime Okuma", "Kur'an'dan kelimeler",
            "Öğrendiğiniz harf ve harekelerle Kur'an'dan sık geçen kelimeleri okuyun. Önce kendiniz okuyun, sonra dinleyip kontrol edin.",
            listOf("اَللّٰهُ", "رَبِّ", "اَلْحَمْدُ", "رَحٖيمٌ", "كِتَابٌ", "قُلْ", "هُوَ", "اَحَدٌ", "اَلصَّمَدُ", "يَوْمِ", "اَلدّٖينِ", "نَعْبُدُ", "نَسْتَعٖينُ", "اَلْمُسْتَقٖيمَ"),
            video = "Diyanet Elif-Bâ kelime okuma"),
        Ders(16, "Ayet Okuma: İhlâs", "قُلْ هُوَ اللّٰهُ اَحَدٌ",
            "Artık ayet okuyabilirsiniz. İhlâs sûresini ayet ayet okuyun, sonra hafızdan dinleyip karşılaştırın.",
            emptyList(), tur = 3, video = "Diyanet Elif-Bâ İhlas suresi okuma", sure = 112),
        Ders(17, "Lîn Harfleri", "بَيْ بَوْ — \"ey / ev\" sesi",
            "Üstünlü harften sonra cezimli ye gelirse \"ey\", cezimli vav gelirse \"ev\" diye yumuşak okunur: بَيْتٌ (beyt), خَوْفٌ (havf).",
            listOf("بَيْ", "بَوْ", "تَيْ", "قَوْ", "لَيْ", "سَوْ", "بَيْتٌ", "خَوْفٌ", "يَوْمٌ", "قُرَيْشٌ", "عَلَيْهِمْ", "اِلَيْكَ"),
            video = "Elif-Bâ lin harfleri", notlar = mapOf("بَيْتٌ" to "ev", "خَوْفٌ" to "korku", "يَوْمٌ" to "gün", "قُرَيْشٌ" to "Kureyş", "عَلَيْهِمْ" to "onlara", "اِلَيْكَ" to "sana")),
        Ders(18, "Dik Üstün · Dik Esre · Ters Ötre", "ذٰلِكَ بِهٖ لَهٗ",
            "Dik üstün (ٰ) \"â\", dik esre (ٖ) \"î\", ters ötre (ٗ) \"û\" diye bir elif miktarı uzatılır: ذٰلِكَ (zâlike), بِهٖ (bihî), لَهٗ (lehû).",
            listOf("ذٰلِكَ", "هٰذَا", "لٰكِنْ", "اِلٰهٌ", "اَلرَّحْمٰنُ", "بِهٖ", "رَبِّهٖ", "فٖيهِ", "لَهٗ", "اِنَّهٗ", "عِنْدَهٗ", "رَسُولُهٗ"),
            video = "Elif-Bâ dik üstün dik esre ters ötre",
            notlar = mapOf("ذٰلِكَ" to "zâlike · şu", "هٰذَا" to "hâzâ · bu", "لٰكِنْ" to "lâkin · fakat", "اِلٰهٌ" to "ilâh", "اَلرَّحْمٰنُ" to "er-Rahmân",
                "بِهٖ" to "bihî · onunla", "رَبِّهٖ" to "rabbihî · Rabbinin", "فٖيهِ" to "fîhi · onda", "لَهٗ" to "lehû · onun", "اِنَّهٗ" to "innehû · şüphesiz o",
                "عِنْدَهٗ" to "indehû · onun yanında", "رَسُولُهٗ" to "resûlühû · onun elçisi")),
        Ders(19, "Kamerî Harfler", "اَلْقَمَرُ — lam okunur",
            "Kelime başındaki \"el\" takısından sonra kamerî harf gelirse lam cezimli okunur: اَلْقَمَرُ (el-kameru). Kamerî harfler: ا ب ج ح خ ع غ ف ق ك م و ه ي.",
            listOf("اَلْقَمَرُ", "اَلْحَمْدُ", "اَلْكِتَابُ", "اَلْعَالَمٖينَ", "اَلْمُسْتَقٖيمَ", "اَلْاَرْضُ", "اَلْفَلَقِ", "اَلْغَفُورُ", "اَلْيَوْمَ", "اَلْبَيْتِ"),
            video = "Elif-Bâ kameri harfler",
            notlar = mapOf("اَلْقَمَرُ" to "el-kamer · ay", "اَلْحَمْدُ" to "el-hamd · övgü", "اَلْكِتَابُ" to "el-kitâb · kitap", "اَلْعَالَمٖينَ" to "el-âlemîn · âlemler",
                "اَلْمُسْتَقٖيمَ" to "el-müstakîm · dosdoğru", "اَلْاَرْضُ" to "el-arz · yeryüzü", "اَلْفَلَقِ" to "el-felak · sabah", "اَلْغَفُورُ" to "el-ğafûr · bağışlayan",
                "اَلْيَوْمَ" to "el-yevm · bugün", "اَلْبَيْتِ" to "el-beyt · ev, Beytullah")),
        Ders(20, "Şemsî Harfler", "اَلشَّمْسُ — lam okunmaz",
            "Kelime başındaki \"el\" takısından sonra şemsî harf gelirse lam okunmaz, sonraki harf şeddeli okunur: اَلشَّمْسُ (eş-şemsu). Şemsî harfler: ت ث د ذ ر ز س ش ص ض ط ظ ل ن.",
            listOf("اَلشَّمْسُ", "اَلرَّحْمٰنُ", "اَلنَّاسُ", "اَلصَّلٰوةَ", "اَلدّٖينِ", "اَلتَّوَّابُ", "اَلسَّمَٓاءُ", "اَلظَّالِمٖينَ", "اَلَّذٖينَ", "اَلزَّكٰوةَ"),
            video = "Elif-Bâ şemsi harfler",
            notlar = mapOf("اَلشَّمْسُ" to "eş-şems · güneş", "اَلرَّحْمٰنُ" to "er-Rahmân", "اَلنَّاسُ" to "en-nâs · insanlar", "اَلصَّلٰوةَ" to "es-salâh · namaz",
                "اَلدّٖينِ" to "ed-dîn · din, hesap", "اَلتَّوَّابُ" to "et-tevvâb · tövbeleri kabul eden", "اَلسَّمَٓاءُ" to "es-semâ · gök",
                "اَلظَّالِمٖينَ" to "ez-zâlimîn · zalimler", "اَلَّذٖينَ" to "ellezîne · onlar ki", "اَلزَّكٰوةَ" to "ez-zekâh · zekât")),
        Ders(21, "Lafzatullah", "اَللّٰهُ — kalın / ince",
            "Allah lafzından önce üstün veya ötre varsa lam kalın okunur (Allâh, Resûlullâh). Önce esre varsa ince okunur (Bismillâhi, Lillâhi).",
            listOf("اَللّٰهُ", "قَالَ اللّٰهُ", "رَسُولُ اللّٰهِ", "عَبْدُ اللّٰهِ", "بِسْمِ اللّٰهِ", "لِلّٰهِ", "بِاللّٰهِ", "سُبْحَانَ اللّٰهِ"),
            video = "Elif-Bâ lafzatullah kalın ince okunuşu",
            notlar = mapOf("اَللّٰهُ" to "kalın", "قَالَ اللّٰهُ" to "kalın · Allah dedi", "رَسُولُ اللّٰهِ" to "kalın · Allah'ın elçisi", "عَبْدُ اللّٰهِ" to "kalın · Allah'ın kulu",
                "بِسْمِ اللّٰهِ" to "ince · Allah'ın adıyla", "لِلّٰهِ" to "ince · Allah için", "بِاللّٰهِ" to "ince · Allah'a, Allah ile", "سُبْحَانَ اللّٰهِ" to "kalın · Allah'ı tesbih ederim")),
        Ders(22, "Vakıf (Durak)", "Ayet sonunda durma",
            "Durulan kelimenin son harekesi okunmaz, cezimli gibi okunur. İki üstün durakta \"â\" olur: عَلٖيمًا (alîmâ). Yuvarlak te (ة) durakta \"h\" okunur: رَحْمَةٌ (rahmeh).",
            listOf("اَحَدٌ", "اَلصَّمَدُ", "اَلْعَالَمٖينَ", "اَلدّٖينِ", "نَسْتَعٖينُ", "عَلٖيمًا", "كِتَابًا", "رَحْمَةٌ", "اَلصَّلٰوةَ", "اَلنَّاسِ"),
            video = "Kur'an okumada vakıf durak kuralları", alistirma = false,
            notlar = mapOf("اَحَدٌ" to "durakta: ehad", "اَلصَّمَدُ" to "durakta: es-samed", "اَلْعَالَمٖينَ" to "durakta: el-âlemîn", "اَلدّٖينِ" to "durakta: ed-dîn",
                "نَسْتَعٖينُ" to "durakta: neste'în", "عَلٖيمًا" to "durakta: alîmâ", "كِتَابًا" to "durakta: kitâbâ", "رَحْمَةٌ" to "durakta: rahmeh",
                "اَلصَّلٰوةَ" to "durakta: es-salâh", "اَلنَّاسِ" to "durakta: en-nâs")),
        Ders(23, "Kelime Okuma (2)", "Anlamıyla kelimeler",
            "Kur'an'da çok geçen kelimeleri anlamlarıyla birlikte okuyun. Kelimeye dokunup dinleyin; altında anlamını görün. Daha fazlası için Kelime Hazinesi'ne bakın.",
            listOf("رَبٌّ", "رَحْمَةٌ", "كِتَابٌ", "رَسُولٌ", "يَوْمٌ", "نُورٌ", "قَلْبٌ", "صَبْرٌ", "عِلْمٌ", "خَيْرٌ", "جَنَّةٌ", "حَقٌّ", "قَالَ", "خَلَقَ", "عَلِمَ", "اٰمَنَ"),
            video = "Kur'an kelimeleri okuma"),
        Ders(24, "Kelime Okuma (3)", "Kısa ve sık kelimeler",
            "Ayetlerde en çok karşılaşacağınız kısa kelimeler. Bunları tanımak okumanızı hızlandırır ve anlamaya ilk adımdır.",
            listOf("مِنْ", "فٖي", "عَلٰى", "اِلٰى", "عَنْ", "مَعَ", "لَا", "لَمْ", "اِنَّ", "قَدْ", "ثُمَّ", "كُلُّ", "هُوَ", "هُمْ", "نَحْنُ", "اَنْتَ"),
            video = "Kur'an'da sık geçen kelimeler"),
        Ders(25, "Ayet Okuma: Fâtiha", "اَلْحَمْدُ لِلّٰهِ رَبِّ الْعَالَمٖينَ",
            "Namazın her rekâtında okunan Fâtiha sûresini ayet ayet okuyun. Önce kendiniz okuyun, sonra hafızdan dinleyip karşılaştırın.",
            tur = 3, video = "Fatiha suresi okunuşu öğren", sure = 1),
        Ders(26, "Ayet Okuma: Kevser", "اِنَّٓا اَعْطَيْنَاكَ الْكَوْثَرَ",
            "Kur'an'ın en kısa sûresi Kevser'i okuyun. Med işaretine ve şeddelere dikkat edin.",
            tur = 3, video = "Kevser suresi okunuşu öğren", sure = 108),
        Ders(27, "Ayet Okuma: Felak", "قُلْ اَعُوذُ بِرَبِّ الْفَلَقِ",
            "Felak sûresini okuyun. Kamerî harf (الْفَلَقِ) ve vakıf kurallarını uygulayın.",
            tur = 3, video = "Felak suresi okunuşu öğren", sure = 113),
        Ders(28, "Ayet Okuma: Nâs", "قُلْ اَعُوذُ بِرَبِّ النَّاسِ",
            "Kur'an'ın son sûresi Nâs'ı okuyun. Şemsî harf (النَّاسِ) ve gunneli yerlere dikkat edin.",
            tur = 3, video = "Nas suresi okunuşu öğren", sure = 114),
        Ders(29, "Kelime Okuma (4)", "Kâinat, insan ve ahiret",
            "Kur'an'da sık geçen yeni kelimeleri okuyun: gök ve yer, aile ve insanlar, iman ve ahiret. Kelimeye dokunup dinleyin; altında okunuşunu ve anlamını görün.",
            listOf("شَمْسٌ", "قَمَرٌ", "نَجْمٌ", "لَيْلٌ", "بَحْرٌ", "جَبَلٌ", "اَبٌ", "اُمٌّ", "وَلَدٌ", "رَجُلٌ", "ذَنْبٌ", "مَوْتٌ", "رِزْقٌ", "غَيْبٌ"),
            video = "Kur'an'da sık geçen kelimeler anlamları"),
        Ders(30, "Ayet Okuma: Asr", "وَالْعَصْرِ",
            "Üç ayetlik Asr sûresini okuyun. Şemsî harflere (الصَّالِحَاتِ) ve şeddelere dikkat edin.",
            tur = 3, video = "Asr suresi okunuşu öğren", sure = 103),
        Ders(31, "Ayet Okuma: Nasr", "اِذَا جَٓاءَ نَصْرُ اللّٰهِ وَالْفَتْحُ",
            "Nasr sûresini okuyun. Uzatma işaretine (جَٓاءَ) ve Lafzatullah'ın kalın (نَصْرُ اللّٰهِ) ve ince (دٖينِ اللّٰهِ) okunuşuna dikkat edin.",
            tur = 3, video = "Nasr suresi okunuşu öğren", sure = 110),
        Ders(32, "Ayet Okuma: Kâfirûn", "قُلْ يَٓا اَيُّهَا الْكَافِرُونَ",
            "Altı ayetlik Kâfirûn sûresini okuyun. Birbirine benzeyen ayetleri karıştırmamak için her ayeti dinleyip tekrar edin.",
            tur = 3, video = "Kafirun suresi okunuşu öğren", sure = 109)
    )

    /** Kur'an'da sık geçen kelimeler (kategori → kelimeler) */
    val KELIMELER: List<Pair<String, List<KuranKelime>>> = listOf(
        "İsimler" to listOf(
            KuranKelime("اَللّٰهُ", "Allâh", "Allah"), KuranKelime("رَبٌّ", "rabb", "Rab, terbiye eden"), KuranKelime("اِلٰهٌ", "ilâh", "ilah, ibadet edilen"),
            KuranKelime("رَحْمَةٌ", "rahmet", "rahmet, merhamet"), KuranKelime("كِتَابٌ", "kitâb", "kitap"), KuranKelime("قُرْاٰنٌ", "kur'ân", "Kur'an, okunan"),
            KuranKelime("اٰيَةٌ", "âyet", "ayet, işaret, delil"), KuranKelime("رَسُولٌ", "resûl", "elçi"), KuranKelime("نَبِيٌّ", "nebiyy", "peygamber"),
            KuranKelime("مَلَكٌ", "melek", "melek"), KuranKelime("نَاسٌ", "nâs", "insanlar"), KuranKelime("اِنْسَانٌ", "insân", "insan"),
            KuranKelime("قَوْمٌ", "kavm", "kavim, topluluk"), KuranKelime("عَبْدٌ", "abd", "kul"), KuranKelime("يَوْمٌ", "yevm", "gün"),
            KuranKelime("اَرْضٌ", "arz", "yeryüzü"), KuranKelime("سَمَٓاءٌ", "semâ", "gök"), KuranKelime("مَٓاءٌ", "mâ'", "su"),
            KuranKelime("جَنَّةٌ", "cennet", "cennet, bahçe"), KuranKelime("نَارٌ", "nâr", "ateş, cehennem"), KuranKelime("دٖينٌ", "dîn", "din; hesap, ceza"),
            KuranKelime("حَقٌّ", "hakk", "hak, gerçek"), KuranKelime("عِلْمٌ", "ilm", "ilim, bilgi"), KuranKelime("نُورٌ", "nûr", "nur, ışık"),
            KuranKelime("قَلْبٌ", "kalb", "kalp"), KuranKelime("نَفْسٌ", "nefs", "nefis, can, kişi"), KuranKelime("صَلٰوةٌ", "salâh", "namaz, dua"),
            KuranKelime("زَكٰوةٌ", "zekâh", "zekât, arınma"), KuranKelime("خَيْرٌ", "hayr", "hayır, iyilik"), KuranKelime("شَيْءٌ", "şey'", "şey"),
            KuranKelime("عَذَابٌ", "azâb", "azap"), KuranKelime("اَجْرٌ", "ecr", "mükâfat, karşılık"), KuranKelime("هُدًى", "hüden", "hidayet, doğru yol"),
            KuranKelime("صِرَاطٌ", "sırât", "yol"), KuranKelime("اٰخِرَةٌ", "âhiret", "ahiret"), KuranKelime("دُنْيَا", "dünyâ", "dünya"),
            KuranKelime("ذِكْرٌ", "zikr", "zikir, anma, öğüt"), KuranKelime("صَبْرٌ", "sabr", "sabır"), KuranKelime("شُكْرٌ", "şükr", "şükür"),
            KuranKelime("بَيْتٌ", "beyt", "ev"), KuranKelime("خَوْفٌ", "havf", "korku"), KuranKelime("سَلَامٌ", "selâm", "esenlik, barış")),
        "Fiiller" to listOf(
            KuranKelime("قَالَ", "kâle", "dedi"), KuranKelime("قُلْ", "kul", "de, söyle"), KuranKelime("اٰمَنَ", "âmene", "iman etti"),
            KuranKelime("كَفَرَ", "kefera", "inkâr etti"), KuranKelime("عَلِمَ", "alime", "bildi"), KuranKelime("خَلَقَ", "halaka", "yarattı"),
            KuranKelime("جَعَلَ", "ce'ale", "kıldı, yaptı"), KuranKelime("كَانَ", "kâne", "idi, oldu"), KuranKelime("جَٓاءَ", "câe", "geldi"),
            KuranKelime("اَنْزَلَ", "enzele", "indirdi"), KuranKelime("عَمِلَ", "amile", "yaptı, amel etti"), KuranKelime("يَعْلَمُ", "ya'lemü", "bilir"),
            KuranKelime("يَقُولُونَ", "yekûlûne", "derler"), KuranKelime("نَعْبُدُ", "na'büdü", "ibadet ederiz"), KuranKelime("نَسْتَعٖينُ", "neste'înü", "yardım dileriz"),
            KuranKelime("اِهْدِنَا", "ihdinâ", "bizi doğru yola ilet"), KuranKelime("اَطٖيعُوا", "etî'û", "itaat edin"), KuranKelime("اتَّقُوا", "ittekû", "sakının"),
            KuranKelime("غَفَرَ", "ğafera", "bağışladı"), KuranKelime("هَدٰى", "hedâ", "doğru yola iletti"), KuranKelime("رَزَقَ", "rezeka", "rızık verdi"),
            KuranKelime("اَعُوذُ", "e'ûzü", "sığınırım"), KuranKelime("يُؤْمِنُونَ", "yü'minûne", "iman ederler"), KuranKelime("صَلِّ", "salli", "namaz kıl"),
            KuranKelime("ذَكَرَ", "zekera", "andı, hatırladı"), KuranKelime("شَكَرَ", "şekera", "şükretti"), KuranKelime("سَمِعَ", "semi'a", "işitti"),
            KuranKelime("دَخَلَ", "dahale", "girdi"), KuranKelime("خَرَجَ", "harace", "çıktı"), KuranKelime("اَرْسَلَ", "ersele", "gönderdi"),
            KuranKelime("كَتَبَ", "ketebe", "yazdı"), KuranKelime("صَبَرَ", "sabera", "sabretti"), KuranKelime("تَابَ", "tâbe", "tövbe etti"),
            KuranKelime("يَشَٓاءُ", "yeşâü", "diler"), KuranKelime("يُحِبُّ", "yühibbü", "sever"), KuranKelime("اِقْرَاْ", "ikra'", "oku"),
            KuranKelime("اُعْبُدُوا", "u'büdû", "ibadet edin, kulluk edin"), KuranKelime("تُوبُوا", "tûbû", "tövbe edin")),
        "Kısa kelimeler" to listOf(
            KuranKelime("فٖي", "fî", "içinde, -de"), KuranKelime("مِنْ", "min", "-den"), KuranKelime("اِلٰى", "ilâ", "-e doğru"),
            KuranKelime("عَلٰى", "alâ", "üzerine, -e"), KuranKelime("عَنْ", "an", "-den, hakkında"), KuranKelime("مَعَ", "me'a", "ile, beraber"),
            KuranKelime("لَا", "lâ", "hayır, yok, değil"), KuranKelime("مَا", "mâ", "ne; değil"), KuranKelime("لَمْ", "lem", "-medi, -madı"),
            KuranKelime("اِنَّ", "inne", "şüphesiz"), KuranKelime("اِنْ", "in", "eğer"), KuranKelime("قَدْ", "kad", "gerçekten, muhakkak"),
            KuranKelime("ثُمَّ", "sümme", "sonra"), KuranKelime("كُلُّ", "küll", "her, hepsi"), KuranKelime("يَا", "yâ", "ey"),
            KuranKelime("بَلْ", "bel", "hayır, bilakis"), KuranKelime("مَنْ", "men", "kim, kimse"), KuranKelime("اَلَّذٖي", "ellezî", "o ki"),
            KuranKelime("هٰذَا", "hâzâ", "bu"), KuranKelime("ذٰلِكَ", "zâlike", "şu, o"),
            KuranKelime("وَ", "ve", "ve"), KuranKelime("اَوْ", "ev", "veya"), KuranKelime("لَوْ", "lev", "eğer, keşke"),
            KuranKelime("اِذَا", "izâ", "-dığı zaman"), KuranKelime("حَتّٰى", "hattâ", "-e kadar"), KuranKelime("اِلَّا", "illâ", "ancak, -den başka"),
            KuranKelime("عِنْدَ", "inde", "yanında, katında"), KuranKelime("بَيْنَ", "beyne", "arasında"), KuranKelime("قَبْلَ", "kable", "önce"),
            KuranKelime("بَعْدَ", "ba'de", "sonra (zaman)"), KuranKelime("كَيْفَ", "keyfe", "nasıl"), KuranKelime("اَيْنَ", "eyne", "nerede"),
            KuranKelime("هَلْ", "hel", "mi? (soru)")),
        "Zamirler" to listOf(
            KuranKelime("هُوَ", "hüve", "o (erkek)"), KuranKelime("هِيَ", "hiye", "o (dişil)"), KuranKelime("هُمْ", "hüm", "onlar"),
            KuranKelime("اَنْتَ", "ente", "sen"), KuranKelime("اَنْتُمْ", "entüm", "siz"), KuranKelime("اَنَا", "ene", "ben"), KuranKelime("نَحْنُ", "nahnü", "biz")),
        "Sıfatlar ve isimler" to listOf(
            KuranKelime("اَلرَّحْمٰنُ", "er-Rahmân", "çok merhametli"), KuranKelime("اَلرَّحٖيمُ", "er-Rahîm", "çok esirgeyen"),
            KuranKelime("عَظٖيمٌ", "azîm", "büyük, yüce"), KuranKelime("عَلٖيمٌ", "alîm", "her şeyi bilen"), KuranKelime("حَكٖيمٌ", "hakîm", "hikmet sahibi"),
            KuranKelime("غَفُورٌ", "ğafûr", "çok bağışlayan"), KuranKelime("قَدٖيرٌ", "kadîr", "gücü yeten"), KuranKelime("كَبٖيرٌ", "kebîr", "büyük"),
            KuranKelime("اَحَدٌ", "ehad", "bir, tek"), KuranKelime("سَمٖيعٌ", "semî'", "işiten"), KuranKelime("بَصٖيرٌ", "basîr", "gören"),
            KuranKelime("مُؤْمِنٌ", "mü'min", "inanan"), KuranKelime("صَالِحٌ", "sâlih", "iyi, salih"), KuranKelime("كَرٖيمٌ", "kerîm", "cömert, değerli"),
            KuranKelime("وَاحِدٌ", "vâhid", "bir"), KuranKelime("عَزٖيزٌ", "azîz", "mutlak güç sahibi"), KuranKelime("حَلٖيمٌ", "halîm", "yumuşak davranan"),
            KuranKelime("خَبٖيرٌ", "habîr", "her şeyden haberdar"), KuranKelime("حَمٖيدٌ", "hamîd", "övülmeye layık"), KuranKelime("وَدُودٌ", "vedûd", "çok seven"),
            KuranKelime("قَوِيٌّ", "kaviyy", "güçlü"), KuranKelime("شَدٖيدٌ", "şedîd", "şiddetli"), KuranKelime("اَلٖيمٌ", "elîm", "acı veren"),
            KuranKelime("مُبٖينٌ", "mübîn", "apaçık"), KuranKelime("قَرٖيبٌ", "karîb", "yakın"), KuranKelime("كَثٖيرٌ", "kesîr", "çok"),
            KuranKelime("قَلٖيلٌ", "kalîl", "az"), KuranKelime("مُسْتَقٖيمٌ", "müstakîm", "dosdoğru")),
        "İman ve ahiret" to listOf(
            KuranKelime("اِيمَانٌ", "îmân", "iman, inanç"), KuranKelime("اِسْلَامٌ", "islâm", "İslam, teslim olma"), KuranKelime("مُسْلِمٌ", "müslim", "Müslüman, teslim olan"),
            KuranKelime("كَافِرٌ", "kâfir", "inkâr eden"), KuranKelime("تَقْوٰى", "takvâ", "Allah'a karşı gelmekten sakınma"), KuranKelime("عِبَادَةٌ", "ibâdet", "ibadet, kulluk"),
            KuranKelime("ذَنْبٌ", "zenb", "günah"), KuranKelime("تَوْبَةٌ", "tevbe", "tövbe"), KuranKelime("مَغْفِرَةٌ", "mağfiret", "bağışlanma"),
            KuranKelime("رِزْقٌ", "rızk", "rızık"), KuranKelime("غَيْبٌ", "ğayb", "görülmeyen, bilinmeyen"), KuranKelime("مَوْتٌ", "mevt", "ölüm"),
            KuranKelime("حَيَاةٌ", "hayât", "hayat"), KuranKelime("قِيَامَةٌ", "kıyâmet", "kıyamet"), KuranKelime("حِسَابٌ", "hisâb", "hesap"),
            KuranKelime("مٖيزَانٌ", "mîzân", "terazi, ölçü"), KuranKelime("جَهَنَّمُ", "cehennem", "cehennem"), KuranKelime("شَيْطَانٌ", "şeytân", "şeytan")),
        "Kâinat" to listOf(
            KuranKelime("شَمْسٌ", "şems", "güneş"), KuranKelime("قَمَرٌ", "kamer", "ay"), KuranKelime("نَجْمٌ", "necm", "yıldız"),
            KuranKelime("لَيْلٌ", "leyl", "gece"), KuranKelime("نَهَارٌ", "nehâr", "gündüz"), KuranKelime("بَحْرٌ", "bahr", "deniz"),
            KuranKelime("جَبَلٌ", "cebel", "dağ"), KuranKelime("شَجَرَةٌ", "şecere", "ağaç"), KuranKelime("مَطَرٌ", "matar", "yağmur"),
            KuranKelime("نَبَاتٌ", "nebât", "bitki"), KuranKelime("ثَمَرَةٌ", "semere", "meyve, ürün"), KuranKelime("رٖيحٌ", "rîh", "rüzgâr")),
        "İnsanlar" to listOf(
            KuranKelime("اَبٌ", "eb", "baba"), KuranKelime("اُمٌّ", "ümm", "anne"), KuranKelime("اِبْنٌ", "ibn", "oğul"),
            KuranKelime("بِنْتٌ", "bint", "kız evlat"), KuranKelime("اَخٌ", "ah", "kardeş"), KuranKelime("زَوْجٌ", "zevc", "eş"),
            KuranKelime("وَلَدٌ", "veled", "çocuk"), KuranKelime("رَجُلٌ", "racül", "adam, erkek"), KuranKelime("يَتٖيمٌ", "yetîm", "yetim"),
            KuranKelime("مِسْكٖينٌ", "miskîn", "yoksul"), KuranKelime("عَدُوٌّ", "adüvv", "düşman"), KuranKelime("وَلِيٌّ", "veliyy", "dost, yardımcı"),
            KuranKelime("مَلِكٌ", "melik", "hükümdar"))
    )

    val TUM_KELIMELER: List<KuranKelime> by lazy { KELIMELER.flatMap { it.second } }

    /** Kelimenin anlamı/notu: önce dersin notu, sonra kelime hazinesi */
    fun not(d: Ders, o: String): String? = d.notlar[o] ?: TUM_KELIMELER.firstOrNull { it.ar == o }?.let { "${it.okunus} · ${it.anlam}" }

    fun bilinenler(c: Context): Set<String> = sp(c).getStringSet("bilinen", null) ?: emptySet()
    fun bilindi(c: Context, ar: String) { val s = HashSet(bilinenler(c)); s.add(ar); sp(c).edit().putStringSet("bilinen", s).apply() }
    /** Kelimeyi "öğrenildi" listesinden çıkarır (kelime satırına uzun basınca) */
    fun bilinmedi(c: Context, ar: String) { val s = HashSet(bilinenler(c)); s.remove(ar); sp(c).edit().putStringSet("bilinen", s).apply() }

    /** Anlamın kelimeleri: "büyük, yüce" → {büyük, yüce}. Parantez içi ve ekler ("-den") dahil değil. */
    private fun anlamKokleri(anlam: String): Set<String> =
        anlam.lowercase(java.util.Locale("tr")).replace(Regex("\\(.*?\\)"), " ").split(Regex("[,;·\\s]+"))
            .map { it.trim('-', '\'', '?') }.filter { it.length >= 3 }.toSet()

    /** Kelime testi için 3 çeldirici: anlamı doğru cevapla aynı ya da ortak kelimeli olanlar seçilmez
     *  ("büyük" ile "büyük, yüce" veya "bir" ile "bir, tek" aynı soruda çıkmaz). */
    fun celdiriciler(w: KuranKelime, havuz: List<KuranKelime> = TUM_KELIMELER): List<KuranKelime> {
        val kok = anlamKokleri(w.anlam)
        val secilen = ArrayList<KuranKelime>()
        for (x in havuz.shuffled()) {
            if (secilen.size == 3) break
            if (x.ar == w.ar || x.anlam == w.anlam || anlamKokleri(x.anlam).any { it in kok }) continue
            if (secilen.any { it.anlam == x.anlam || anlamKokleri(it.anlam).any { k -> k in anlamKokleri(x.anlam) } }) continue
            secilen.add(x)
        }
        return secilen
    }

    /** Alıştırma havuzu: tek kelimelik öğeler; 4'ten azsa (seçenek eksik kalmasın) tüm öğeler */
    fun alistirmaHavuzu(d: Ders): List<String> {
        val tek = d.ogeler.filter { !it.contains(' ') }.distinct()
        return if (tek.size >= 4) tek else d.ogeler.distinct()
    }

    /** Havuzdan n hedef; aynı öğe art arda gelmez */
    fun <T> hedefSec(havuz: List<T>, n: Int): List<T> {
        if (havuz.isEmpty()) return emptyList()
        val l = ArrayList<T>()
        while (l.size < n) {
            val tur = havuz.shuffled().toMutableList()
            if (l.isNotEmpty() && tur.size > 1 && tur[0] == l.last()) { val x = tur.removeAt(0); tur.add(x) }
            l.addAll(tur)
        }
        return l.take(n)
    }
    fun enIyi(c: Context, no: Int) = sp(c).getInt("e$no", -1)
    fun enIyiKaydet(c: Context, no: Int, puan: Int) { if (puan > enIyi(c, no)) sp(c).edit().putInt("e$no", puan).apply() }

    fun ogrenilenHarfler(c: Context): Set<String> = sp(c).getStringSet("harfler", null) ?: emptySet()
    fun harfOgren(c: Context, harf: String, evet: Boolean) {
        val s = HashSet(ogrenilenHarfler(c)); if (evet) s.add(harf) else s.remove(harf)
        sp(c).edit().putStringSet("harfler", s).apply()
    }

    /** Harfin geçtiği kısa Kur'an kelimeleri; önce harfle başlayanlar */
    fun ornekKelimeler(h: ElifHarf, n: Int = 3): List<KuranKelime> =
        TUM_KELIMELER.filter { h.harf in it.ar }.distinctBy { it.ar }.sortedWith(compareBy({ !it.ar.startsWith(h.harf) }, { it.ar.length })).take(n)

    /** Sınavların en iyi sonucu (10 üzerinden); hiç çözülmediyse -1 */
    fun sinavEnIyi(c: Context, konu: Int) = sp(c).getInt("sinav$konu", -1)
    fun sinavKaydet(c: Context, konu: Int, puan: Int) { if (puan > sinavEnIyi(c, konu)) sp(c).edit().putInt("sinav$konu", puan).apply() }

    fun sonDers(c: Context) = sp(c).getInt("son", 1)
    fun sonDersKaydet(c: Context, no: Int) = sp(c).edit().putInt("son", no).apply()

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
        2 to "İkinci dersimizin konusu harfler. Bu derste dal, zel, ra, ze, sin, şın ve sad harflerini öğreneceğiz. Dal, zel, ra ve ze kendinden sonraki harfle birleşmez. Sin ve sad dil ucu ile, ıslıklı okunur. Şın ise dilin ortasından, ses ağızda yayılarak okunur.",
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
        16 to "On altıncı dersimizin konusu ayet okuma. Artık ayet okuyabilirsiniz. İhlas suresini ayet ayet okuyun, sonra hafızdan dinleyip karşılaştırın.",
        17 to "On yedinci dersimizin konusu lin harfleri. Üstünlü harften sonra cezimli ye gelirse ey, cezimli vav gelirse ev diye yumuşak okunur. Örneğin beyt, yani ev ve havf, yani korku.",
        18 to "On sekizinci dersimizin konusu dik üstün, dik esre ve ters ötre. Dik üstün a, dik esre i, ters ötre u diye bir elif miktarı uzatılarak okunur. Örneğin zalike, bihi, lehu.",
        19 to "On dokuzuncu dersimizin konusu kameri harfler. Kelime başındaki el takısından sonra kameri harf gelirse lam harfi cezimli olarak okunur. Örneğin el kamer, el hamd, el kitab.",
        20 to "Yirminci dersimizin konusu şemsi harfler. Kelime başındaki el takısından sonra şemsi harf gelirse lam harfi okunmaz, sonraki harf şeddeli okunur. Örneğin eş şems, en nas, er Rahman.",
        21 to "Yirmi birinci dersimizin konusu lafzatullah. Allah lafzından önce üstün veya ötre varsa lam kalın okunur, örneğin Resulullah. Önce esre varsa ince okunur, örneğin Bismillahi ve Lillahi.",
        22 to "Yirmi ikinci dersimizin konusu vakıf, yani durak. Durulan kelimenin son harekesi okunmaz, cezimli gibi okunur. İki üstün durakta uzun a olur. Yuvarlak te ise durakta h diye okunur.",
        23 to "Yirmi üçüncü dersimizin konusu kelime okuma. Kur'an'da çok geçen kelimeleri anlamlarıyla birlikte okuyun. Kelimeye dokunup dinleyin, altında anlamını görün.",
        24 to "Yirmi dördüncü dersimizin konusu kısa ve sık kelimeler. Ayetlerde en çok karşılaşacağınız kısa kelimeleri tanımak okumanızı hızlandırır ve anlamaya ilk adımdır.",
        25 to "Yirmi beşinci dersimizin konusu Fatiha suresi. Namazın her rekatında okunan Fatiha suresini ayet ayet okuyun, sonra hafızdan dinleyip karşılaştırın.",
        26 to "Yirmi altıncı dersimizin konusu Kevser suresi. Kur'an'ın en kısa suresi Kevser'i okuyun. Med işaretine ve şeddelere dikkat edin.",
        27 to "Yirmi yedinci dersimizin konusu Felak suresi. Felak suresini okuyun. Kameri harf ve vakıf kurallarını uygulayın.",
        28 to "Yirmi sekizinci dersimizin konusu Nas suresi. Kur'an'ın son suresi Nas'ı okuyun. Şemsi harf ve gunneli yerlere dikkat edin.",
        29 to "Yirmi dokuzuncu dersimizin konusu yeni kelimeler. Gök ve yer, aile ve insanlar, iman ve ahiret ile ilgili kelimeleri okuyun. Kelimeye dokunup dinleyin, altında okunuşunu ve anlamını görün.",
        30 to "Otuzuncu dersimizin konusu Asr suresi. Üç ayetlik Asr suresini okuyun. Şemsi harflere ve şeddelere dikkat edin.",
        31 to "Otuz birinci dersimizin konusu Nasr suresi. Nasr suresini okuyun. Uzatma işaretine ve Allah lafzının kalın ve ince okunuşuna dikkat edin.",
        32 to "Otuz ikinci dersimizin konusu Kafirun suresi. Altı ayetlik Kafirun suresini okuyun. Birbirine benzeyen ayetleri karıştırmamak için her ayeti dinleyip tekrar edin."
    )

    /** Arapça sesin heceyi "harf + hareke adı" diye değil hece olarak okuması için:
     *  tek hece kısa harekeyi uzun sesliyle yazar (بَ → بَا, بِ → بِي, بُ → بُو), tenvini nun ile (بً → بَنْ). */
    fun arapcaHece(metin: String): String? {
        if (okunus(metin) == null) return null
        return metin.split(' ').filter { it.isNotBlank() }.joinToString(" ") { p ->
            if (p.length != 2) p else {
                val h = p[0]; val k = p[1]
                when (k) {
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
                val hemze = h == "أ" || h == "إ" || h == "ء" || h == "ؤ" || h == "ئ"
                if (hemze) h = if (h == "إ") "إ" else "ا"
                val sessiz = if (h == "إ") "" else SESSIZ[h] ?: return null
                i++
                var hareke: Char? = if (h == "إ") '\u0650' else null
                while (i < p.length && p[i] in '\u064B'..'\u0652') {
                    if (p[i] == '\u0651') return null
                    hareke = p[i]; i++
                }
                val hk = hareke ?: return null
                val asil = if (h == "إ") "ا" else h
                // Kelime ortasında ayn ve hemze kesme işaretiyle gösterilir: نَعْبُدُ → na'büdü, مَعَ → me'a
                if ((asil == "ع" || hemze) && sb.isNotEmpty()) {
                    if (asil == "ع" && hk == '\u0652' && sb.endsWith("e")) sb.setCharAt(sb.length - 1, 'a')
                    sb.append('\'')
                }
                // Cezimli ha'dan önceki üstün "a" okunur: بَحْرٌ → bahrun (behrun değil), اَحْمَدُ → ahmedü
                if (asil == "ح" && hk == '\u0652' && sb.endsWith("e")) sb.setCharAt(sb.length - 1, 'a')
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
