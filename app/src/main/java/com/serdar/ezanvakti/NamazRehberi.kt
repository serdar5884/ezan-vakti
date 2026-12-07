package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Namaz Rehberi: Diyanet (Hanefî) anlatımına göre 5 vakit, abdest, esaslar, sûre ve dualar. */
object NamazRehberi {

    enum class Durus { NIYET, TEKBIR, KIYAM, RUKU, KAVME, SECDE, CELSE, KADE, SELAM }

    data class Dua(val ad: String, val arapca: String, val okunus: String, val anlam: String)

    /** Kılınış türleri */
    enum class Tur { SUNNET2, FARZ2, FARZ3, FARZ4, SUNNET4_MUEKKED, SUNNET4_GAYRI, VITIR }

    data class Bolum(val ad: String, val tur: Tur, val niyetAdi: String) {
        val rekat get() = when (tur) { Tur.SUNNET2, Tur.FARZ2 -> 2; Tur.FARZ3, Tur.VITIR -> 3; else -> 4 }
    }

    data class Namaz(val ad: String, val ikon: String, val niyetVakti: String, val bolumler: List<Bolum>, val not: String) {
        val toplam get() = bolumler.sumOf { it.rekat }
    }

    data class Adim(val durus: Durus, val baslik: String, val aciklama: String, val dualar: List<String> = emptyList())

    // ---------------------------------------------------------------- dualar
    val DUALAR: LinkedHashMap<String, Dua> = linkedMapOf(
        "tekbir" to Dua("Tekbir", "اَللّٰهُ أَكْبَرُ", "Allâhü ekber", "Allah en büyüktür."),
        "subhaneke" to Dua("Sübhâneke",
            "سُبْحَانَكَ اللّٰهُمَّ وَبِحَمْدِكَ وَتَبَارَكَ اسْمُكَ وَتَعَالٰى جَدُّكَ وَجَلَّ ثَنَاؤُكَ وَلَا إِلٰهَ غَيْرُكَ",
            "Sübhânekellâhümme ve bi hamdik, ve tebârekesmük, ve teâlâ ceddük, ve celle senâük, ve lâ ilâhe ğayrük.",
            "Allah'ım! Seni her türlü eksiklikten uzak tutar, sana hamd ederim. Adın mübarektir, şanın yücedir, övgün uludur. Senden başka ilah yoktur."),
        "euzu" to Dua("Eûzü – Besmele",
            "أَعُوذُ بِاللّٰهِ مِنَ الشَّيْطَانِ الرَّجِيمِ ۞ بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ",
            "Eûzü billâhi mineş-şeytânir-racîm. Bismillâhir-rahmânir-rahîm.",
            "Kovulmuş şeytandan Allah'a sığınırım. Rahmân ve Rahîm olan Allah'ın adıyla."),
        "besmele" to Dua("Besmele", "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ", "Bismillâhir-rahmânir-rahîm.", "Rahmân ve Rahîm olan Allah'ın adıyla."),
        "fatiha" to Dua("Fâtiha",
            "الْحَمْدُ لِلّٰهِ رَبِّ الْعَالَمِينَ ۝ الرَّحْمٰنِ الرَّحِيمِ ۝ مَالِكِ يَوْمِ الدِّينِ ۝ إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ ۝ اِهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ ۝ صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ",
            "Elhamdü lillâhi rabbil-âlemîn. Er-rahmânir-rahîm. Mâliki yevmid-dîn. İyyâke na'büdü ve iyyâke neste'în. İhdinas-sırâtal-müstakîm. Sırâtallezîne en'amte aleyhim, ğayril-mağdûbi aleyhim ve led-dâllîn. (Âmîn)",
            "Hamd, âlemlerin Rabbi, Rahmân ve Rahîm, din gününün sahibi Allah'a mahsustur. Yalnız sana kulluk eder, yalnız senden yardım dileriz. Bizi doğru yola ilet; nimet verdiklerinin yoluna, gazaba uğrayanların ve sapıtanların yoluna değil."),
        "ihlas" to Dua("İhlâs Sûresi",
            "قُلْ هُوَ اللّٰهُ أَحَدٌ ۝ اللّٰهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ",
            "Kul hüvallâhü ehad. Allâhüs-samed. Lem yelid ve lem yûled. Ve lem yekün lehû küfüven ehad.",
            "De ki: O Allah birdir. Allah sameddir (hiçbir şeye muhtaç değildir, her şey O'na muhtaçtır). Doğurmamış ve doğmamıştır. Hiçbir şey O'na denk değildir."),
        "kevser" to Dua("Kevser Sûresi",
            "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ ۝ فَصَلِّ لِرَبِّكَ وَانْحَرْ ۝ إِنَّ شَانِئَكَ هُوَ الْأَبْتَرُ",
            "İnnâ a'taynâkel-kevser. Fesalli li-rabbike venhar. İnne şânieke hüvel-ebter.",
            "Şüphesiz biz sana Kevser'i verdik. O hâlde Rabbin için namaz kıl ve kurban kes. Asıl soyu kesik olan, sana kin besleyendir."),
        "asr" to Dua("Asr Sûresi",
            "وَالْعَصْرِ ۝ إِنَّ الْإِنْسَانَ لَفِي خُسْرٍ ۝ إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ",
            "Vel-asr. İnnel-insâne lefî husr. İllellezîne âmenû ve amilüs-sâlihâti ve tevâsav bil-hakkı ve tevâsav bis-sabr.",
            "Asra andolsun ki insan gerçekten ziyandadır. Ancak iman edip salih ameller işleyenler, birbirlerine hakkı ve sabrı tavsiye edenler başka."),
        "felak" to Dua("Felak Sûresi",
            "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ ۝ مِنْ شَرِّ مَا خَلَقَ ۝ وَمِنْ شَرِّ غَاسِقٍ إِذَا وَقَبَ ۝ وَمِنْ شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ ۝ وَمِنْ شَرِّ حَاسِدٍ إِذَا حَسَدَ",
            "Kul eûzü bi-rabbil-felak. Min şerri mâ halak. Ve min şerri ğâsikın izâ vekab. Ve min şerrin-neffâsâti fil-ukad. Ve min şerri hâsidin izâ hased.",
            "De ki: Yarattığı şeylerin şerrinden, karanlığı çöktüğünde gecenin şerrinden, düğümlere üfleyenlerin şerrinden ve haset ettiğinde hasetçinin şerrinden sabahın Rabbine sığınırım."),
        "nas" to Dua("Nâs Sûresi",
            "قُلْ أَعُوذُ بِرَبِّ النَّاسِ ۝ مَلِكِ النَّاسِ ۝ إِلٰهِ النَّاسِ ۝ مِنْ شَرِّ الْوَسْوَاسِ الْخَنَّاسِ ۝ الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ ۝ مِنَ الْجِنَّةِ وَالنَّاسِ",
            "Kul eûzü bi-rabbin-nâs. Melikin-nâs. İlâhin-nâs. Min şerril-vesvâsil-hannâs. Ellezî yüvesvisü fî sudûrin-nâs. Minel-cinneti ven-nâs.",
            "De ki: İnsanların kalplerine vesvese veren, sinsi vesvesecinin şerrinden; cinlerden ve insanlardan olan bütün kötülerden insanların Rabbine, Melikine ve İlahına sığınırım."),
        "ruku" to Dua("Rükû tesbihi", "سُبْحَانَ رَبِّيَ الْعَظِيمِ", "Sübhâne rabbiyel-azîm (3 kez)", "Yüce Rabbimi her türlü eksiklikten uzak tutarım."),
        "kavme" to Dua("Rükûdan doğrulurken", "سَمِعَ اللّٰهُ لِمَنْ حَمِدَهُ ۞ رَبَّنَا لَكَ الْحَمْدُ",
            "Semiallâhü limen hamideh. (Doğrulunca) Rabbenâ lekel-hamd.", "Allah kendisine hamd edeni işitir. Rabbimiz, hamd yalnız sanadır."),
        "secde" to Dua("Secde tesbihi", "سُبْحَانَ رَبِّيَ الْأَعْلٰى", "Sübhâne rabbiyel-a'lâ (3 kez)", "En yüce olan Rabbimi her türlü eksiklikten uzak tutarım."),
        "tahiyyat" to Dua("Ettehiyyâtü",
            "التَّحِيَّاتُ لِلّٰهِ وَالصَّلَوَاتُ وَالطَّيِّبَاتُ ۞ السَّلَامُ عَلَيْكَ أَيُّهَا النَّبِيُّ وَرَحْمَةُ اللّٰهِ وَبَرَكَاتُهُ ۞ السَّلَامُ عَلَيْنَا وَعَلٰى عِبَادِ اللّٰهِ الصَّالِحِينَ ۞ أَشْهَدُ أَنْ لَا إِلٰهَ إِلَّا اللّٰهُ وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ",
            "Ettehiyyâtü lillâhi vessalevâtü vettayyibât. Esselâmü aleyke eyyühen-nebiyyü ve rahmetullâhi ve berakâtüh. Esselâmü aleynâ ve alâ ibâdillâhis-sâlihîn. Eşhedü en lâ ilâhe illallâh ve eşhedü enne Muhammeden abdühû ve rasûlüh.",
            "Bütün dualar, ibadetler ve güzel sözler Allah'a aittir. Ey Peygamber! Allah'ın selamı, rahmeti ve bereketi sana olsun. Selam bize ve Allah'ın salih kullarına olsun. Şahitlik ederim ki Allah'tan başka ilah yoktur; yine şahitlik ederim ki Muhammed O'nun kulu ve elçisidir."),
        "salli" to Dua("Allâhümme Salli",
            "اللّٰهُمَّ صَلِّ عَلٰى مُحَمَّدٍ وَعَلٰى آلِ مُحَمَّدٍ كَمَا صَلَّيْتَ عَلٰى إِبْرَاهِيمَ وَعَلٰى آلِ إِبْرَاهِيمَ إِنَّكَ حَمِيدٌ مَجِيدٌ",
            "Allâhümme salli alâ Muhammedin ve alâ âli Muhammed. Kemâ salleyte alâ İbrâhîme ve alâ âli İbrâhîm. İnneke hamîdün mecîd.",
            "Allah'ım! İbrahim'e ve ailesine rahmet ettiğin gibi Muhammed'e ve ailesine de rahmet et. Şüphesiz sen övülmeye layıksın, şanı yücesin."),
        "barik" to Dua("Allâhümme Bârik",
            "اللّٰهُمَّ بَارِكْ عَلٰى مُحَمَّدٍ وَعَلٰى آلِ مُحَمَّدٍ كَمَا بَارَكْتَ عَلٰى إِبْرَاهِيمَ وَعَلٰى آلِ إِبْرَاهِيمَ إِنَّكَ حَمِيدٌ مَجِيدٌ",
            "Allâhümme bârik alâ Muhammedin ve alâ âli Muhammed. Kemâ bârekte alâ İbrâhîme ve alâ âli İbrâhîm. İnneke hamîdün mecîd.",
            "Allah'ım! İbrahim'e ve ailesine bereket verdiğin gibi Muhammed'e ve ailesine de bereket ver. Şüphesiz sen övülmeye layıksın, şanı yücesin."),
        "rabbena" to Dua("Rabbenâ Duaları",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ ۞ رَبَّنَا اغْفِرْ لِي وَلِوَالِدَيَّ وَلِلْمُؤْمِنِينَ يَوْمَ يَقُومُ الْحِسَابُ",
            "Rabbenâ âtinâ fid-dünyâ haseneten ve fil-âhireti haseneten ve kınâ azâben-nâr. Rabbenağfirlî ve li-vâlideyye ve lil-mü'minîne yevme yekûmül-hısâb.",
            "Rabbimiz! Bize dünyada da iyilik ver, ahirette de iyilik ver ve bizi cehennem azabından koru. Rabbimiz! Hesap gününde beni, anne babamı ve bütün müminleri bağışla."),
        "selam" to Dua("Selâm", "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللّٰهِ", "Esselâmü aleyküm ve rahmetullâh (önce sağa, sonra sola)", "Allah'ın selamı ve rahmeti üzerinize olsun."),
        "kunut" to Dua("Kunut Duaları",
            "اللّٰهُمَّ إِنَّا نَسْتَعِينُكَ وَنَسْتَغْفِرُكَ وَنَسْتَهْدِيكَ وَنُؤْمِنُ بِكَ وَنَتُوبُ إِلَيْكَ وَنَتَوَكَّلُ عَلَيْكَ وَنُثْنِي عَلَيْكَ الْخَيْرَ كُلَّهُ نَشْكُرُكَ وَلَا نَكْفُرُكَ وَنَخْلَعُ وَنَتْرُكُ مَنْ يَفْجُرُكَ ۞ اللّٰهُمَّ إِيَّاكَ نَعْبُدُ وَلَكَ نُصَلِّي وَنَسْجُدُ وَإِلَيْكَ نَسْعٰى وَنَحْفِدُ نَرْجُو رَحْمَتَكَ وَنَخْشٰى عَذَابَكَ إِنَّ عَذَابَكَ بِالْكُفَّارِ مُلْحِقٌ",
            "Allâhümme innâ nesteînüke ve nestağfirüke ve nestehdîk. Ve nü'minü bike ve netûbü ileyk. Ve netevekkelü aleyk. Ve nüsnî aleykel-hayra küllehû neşkürük. Ve lâ nekfürüke ve nahleu ve netrükü men yefcürük.\n\nAllâhümme iyyâke na'büdü ve leke nusallî ve nescüdü ve ileyke nes'â ve nahfidü. Nercû rahmeteke ve nahşâ azâbek. İnne azâbeke bil-küffâri mülhık.",
            "Allah'ım! Senden yardım ister, günahlarımızın bağışlanmasını ve hidayet dileriz. Sana inanır, sana tövbe eder, sana dayanırız. Bütün hayırlarla seni överiz; sana şükreder, nankörlük etmeyiz. Sana karşı geleni bırakırız.\n\nAllah'ım! Yalnız sana kulluk eder, senin için namaz kılar ve secde ederiz. Sana koşar, sana yaklaşırız. Rahmetini umar, azabından korkarız. Şüphesiz azabın kâfirlere ulaşacaktır.")
    )

    /** Kur'an'dan olanlar hafız sesiyle çalınır: anahtar → (sûre, ayet) listesi */
    const val HAFIZ = "Ghamadi_40kbps"   // Saad el-Gâmidî
    val AYETLER: Map<String, List<Pair<Int, Int>>> = mapOf(
        "besmele" to listOf(1 to 1),
        "fatiha" to (1..7).map { 1 to it },
        "ihlas" to (1..4).map { 112 to it },
        "kevser" to (1..3).map { 108 to it },
        "asr" to (1..3).map { 103 to it },
        "felak" to (1..5).map { 113 to it },
        "nas" to (1..6).map { 114 to it }
    )

    /** "Namaz Sûreleri ve Duaları" listesinin sırası */
    val SURE_SIRASI = listOf("subhaneke", "euzu", "fatiha", "ihlas", "kevser", "asr", "felak", "nas",
        "ruku", "kavme", "secde", "tahiyyat", "salli", "barik", "rabbena", "kunut", "selam")

    // ---------------------------------------------------------------- namazlar
    val NAMAZLAR = listOf(
        Namaz("Sabah", "☀", "sabah", listOf(
            Bolum("Sünnet", Tur.SUNNET2, "sünnetini"), Bolum("Farz", Tur.FARZ2, "farzını")),
            "Vakti: İmsaktan güneşin doğuşuna kadar. Sabahın sünneti, sünnetlerin en kuvvetlisidir."),
        Namaz("Öğle", "☼", "öğle", listOf(
            Bolum("İlk sünnet", Tur.SUNNET4_MUEKKED, "ilk sünnetini"), Bolum("Farz", Tur.FARZ4, "farzını"),
            Bolum("Son sünnet", Tur.SUNNET2, "son sünnetini")),
            "Vakti: Öğle vaktinden ikindi vaktine kadar. Cuma günü öğle namazı yerine cuma namazı kılınır."),
        Namaz("İkindi", "◐", "ikindi", listOf(
            Bolum("Sünnet", Tur.SUNNET4_GAYRI, "sünnetini"), Bolum("Farz", Tur.FARZ4, "farzını")),
            "Vakti: İkindi vaktinden akşama kadar. Güneş sararınca (kerahat vakti) namazı geciktirmek mekruhtur."),
        Namaz("Akşam", "◑", "akşam", listOf(
            Bolum("Farz", Tur.FARZ3, "farzını"), Bolum("Sünnet", Tur.SUNNET2, "sünnetini")),
            "Vakti: Güneş batınca başlar, yatsı vaktine kadar sürer. Akşam namazında önce farz kılınır."),
        Namaz("Yatsı", "☾", "yatsı", listOf(
            Bolum("İlk sünnet", Tur.SUNNET4_GAYRI, "ilk sünnetini"), Bolum("Farz", Tur.FARZ4, "farzını"),
            Bolum("Son sünnet", Tur.SUNNET2, "son sünnetini"), Bolum("Vitir", Tur.VITIR, "vitir vâcibini")),
            "Vakti: Yatsı vaktinden imsaka kadar. Vitir namazı vâciptir; yatsıdan sonra, gecenin sonuna kadar kılınabilir."),
        Namaz("Cuma", "🕌︎", "cuma", listOf(
            Bolum("İlk sünnet", Tur.SUNNET4_MUEKKED, "cuma namazının ilk sünnetini"), Bolum("Farz (cemaatle)", Tur.FARZ2, "cuma namazının farzını"),
            Bolum("Son sünnet", Tur.SUNNET4_MUEKKED, "cuma namazının son sünnetini")),
            "Cuma namazının farzı camide imamla, cemaatle kılınır; imam hutbeden sonra Fâtiha ve sûreyi açıktan okur. Ayrıca zuhr-i âhir (4) ve vaktin sünneti (2) kılınabilir.")
    )

    // ---------------------------------------------------------------- adımlar
    fun niyetMetni(n: Namaz, b: Bolum) =
        if (n.niyetVakti == "cuma") "Niyet ettim Allah rızası için ${b.niyetAdi} kılmaya."
        else "Niyet ettim Allah rızası için bugünkü ${n.niyetVakti} namazının ${b.niyetAdi} kılmaya."

    /** Her rekâtın adımları: (rekât başlığı, adımlar) */
    /** Adımın hükümleri (etiket, metin): adım türü ve metnine göre türetilir. Fıkhî sınıflandırma yaklaşık. */
    fun hukumlar(a: Adim): List<Pair<String, String>> {
        val l = ArrayList<Pair<String, String>>()
        val m = a.baslik + " " + a.aciklama
        when (a.durus) {
            Durus.NIYET -> l.add("Farz" to "Niyet etmek")
            Durus.TEKBIR -> l.add("Farz" to "Tekbîr-i tahrîme")
            Durus.KIYAM -> {
                l.add("Farz" to "Kıyam")
                if (m.contains("Fâtiha") || m.contains("Kıraat") || m.contains("kıraat") || m.contains("sûre")) l.add("Farz" to "Kıraat")
                if (m.contains("Fâtiha")) l.add("Vacip" to "Fâtiha okumak")
                if (m.contains("sûre") || m.contains("Sûre")) l.add("Sünnet" to "Fâtiha'dan sonra sûre")
                l.add("Edep" to "Gözleri secde yerine dikmek")
            }
            Durus.RUKU -> l.add("Farz" to "Rükû")
            Durus.KAVME -> l.add("Farz" to "Rükûdan doğrulmak")
            Durus.SECDE -> l.add("Farz" to "Secde")
            Durus.CELSE -> l.add("Farz" to "Oturuş")
            Durus.KADE -> l.add("Farz" to "Son oturuş (kade)")
            Durus.SELAM -> l.add("Vacip" to "Selâm vermek")
        }
        if (m.contains("Besmele") || m.contains("Âmin") || m.contains("âmin")) l.add("Sünnet" to "Besmele ve gizlice «Âmin»")
        return l
    }

    fun adimlar(n: Namaz, b: Bolum, kadin: Boolean): List<Pair<String, List<Adim>>> {
        val sonuc = mutableListOf<Pair<String, List<Adim>>>()
        val tekbirAcik = if (kadin) "Eller omuz hizasına kaldırılır, parmak uçları omuz başına gelir; avuç içleri kıbleye bakar."
        else "Eller kulak hizasına kaldırılır, baş parmaklar kulak yumuşağına değer; avuç içleri kıbleye bakar."
        val kiyamAcik = if (kadin) "Eller göğüs üzerine konur; sağ el sol elin üzerindedir. Gözler secde yerine bakar."
        else "Sağ el sol elin üzerine konup göbek altında bağlanır. Gözler secde yerine bakar."
        val rukuAcik = if (kadin) "\"Allâhü ekber\" diyerek eğilinir. Eller parmaklar bitişik şekilde dizlere konur, dizler hafif bükülür; erkekler kadar eğilinmez."
        else "\"Allâhü ekber\" diyerek eğilinir. Eller parmaklar açık şekilde dizleri kavrar; sırt ve baş düz bir hizada olur."
        val secdeAcik = if (kadin) "\"Allâhü ekber\" diyerek secdeye varılır: önce dizler, sonra eller, alın ve burun yere konur. Kollar yanlara, karın uyluklara yakın tutulur."
        else "\"Allâhü ekber\" diyerek secdeye varılır: önce dizler, sonra eller, alın ve burun yere konur. Kollar yerden ve yanlardan, karın uyluklardan ayrık tutulur."
        val oturusAcik = if (kadin) "Ayaklar sağ tarafa çıkarılıp yere oturulur. Eller dizlere yakın, uylukların üzerine konur."
        else "Sol ayak yatırılıp üzerine oturulur, sağ ayak parmakları kıbleye dönük dikilir. Eller uylukların üzerine konur."

        fun secdeler(l: MutableList<Adim>) {
            l += Adim(Durus.SECDE, "Secde", secdeAcik, listOf("secde"))
            l += Adim(Durus.CELSE, "Celse (iki secde arası)", "\"Allâhü ekber\" diyerek doğrulup oturulur ve bir tesbih süresi kadar beklenir.")
            l += Adim(Durus.SECDE, "İkinci secde", "\"Allâhü ekber\" diyerek tekrar secdeye varılır.", listOf("secde"))
        }
        fun rukuKavme(l: MutableList<Adim>) {
            l += Adim(Durus.RUKU, "Rükû", rukuAcik, listOf("ruku"))
            l += Adim(Durus.KAVME, "Kavme (doğrulma)", "\"Semiallâhü limen hamideh\" diyerek doğrulunur, ayakta \"Rabbenâ lekel-hamd\" denir.", listOf("kavme"))
        }

        val r = b.rekat
        for (i in 1..r) {
            val l = mutableListOf<Adim>()
            if (i == 1) {
                l += Adim(Durus.NIYET, "Niyet", "Kıbleye dönülür, ayaklar arasında dört parmak kadar açıklık bırakılır. Kalben niyet edilir; dil ile söylemek de güzeldir:\n\"${niyetMetni(n, b)}\"")
                l += Adim(Durus.TEKBIR, "İftitah tekbiri", "$tekbirAcik \"Allâhü ekber\" denilerek namaza başlanır.", listOf("tekbir"))
                val oku = mutableListOf("subhaneke", "euzu", "fatiha", "ihlas")
                l += Adim(Durus.KIYAM, "Kıyam", "$kiyamAcik Sırasıyla Sübhâneke, Eûzü-Besmele, Fâtiha ve bir sûre (zamm-ı sûre) okunur.", oku)
            } else {
                val gayriUcuncu = b.tur == Tur.SUNNET4_GAYRI && i == 3
                val sadeceFatiha = i >= 3 && (b.tur == Tur.FARZ4 || b.tur == Tur.FARZ3)
                val oku = when {
                    gayriUcuncu -> listOf("subhaneke", "euzu", "fatiha", "ihlas")
                    sadeceFatiha -> listOf("besmele", "fatiha")
                    else -> listOf("besmele", "fatiha", "kevser")
                }
                val acik = when {
                    gayriUcuncu -> "\"Allâhü ekber\" diyerek ayağa kalkılır, eller bağlanır. Bu sünnette 3. rekâta birinci rekât gibi Sübhâneke ile başlanır; Eûzü-Besmele, Fâtiha ve bir sûre okunur."
                    sadeceFatiha -> "\"Allâhü ekber\" diyerek ayağa kalkılır, eller bağlanır. Farzın ${i}. rekâtında Besmele ile sadece Fâtiha okunur, sûre okunmaz."
                    else -> "\"Allâhü ekber\" diyerek ayağa kalkılır, eller bağlanır. Besmele, Fâtiha ve bir sûre okunur."
                }
                l += Adim(Durus.KIYAM, "Kıyam", acik, oku)
                if (b.tur == Tur.VITIR && i == 3) {
                    l += Adim(Durus.TEKBIR, "Kunut tekbiri", "Sûreden sonra eller tekbirdeki gibi kaldırılıp \"Allâhü ekber\" denir, eller tekrar bağlanır.", listOf("tekbir"))
                    l += Adim(Durus.KIYAM, "Kunut duaları", "Ayakta Kunut duaları okunur. Bilmeyen \"Rabbenâ âtinâ…\" duasını veya üç kez \"Allâhümmağfirlî\" okuyabilir.", listOf("kunut"))
                }
            }
            rukuKavme(l)
            secdeler(l)
            val son = i == r
            val ilkOturus = i == 2 && r > 2
            when {
                son -> {
                    l += Adim(Durus.KADE, "Son oturuş (ka'de-i âhire)", "$oturusAcik Ettehiyyâtü, Allâhümme Salli, Allâhümme Bârik ve Rabbenâ duaları okunur.",
                        listOf("tahiyyat", "salli", "barik", "rabbena"))
                    l += Adim(Durus.SELAM, "Selâm", "Önce sağ omuza, sonra sol omuza bakarak \"Esselâmü aleyküm ve rahmetullâh\" denir. Namaz tamamlanmış olur.", listOf("selam"))
                }
                ilkOturus && b.tur == Tur.SUNNET4_GAYRI ->
                    l += Adim(Durus.KADE, "İlk oturuş", "$oturusAcik Ettehiyyâtü, Allâhümme Salli ve Allâhümme Bârik okunur, sonra üçüncü rekâta kalkılır.",
                        listOf("tahiyyat", "salli", "barik"))
                ilkOturus ->
                    l += Adim(Durus.KADE, "İlk oturuş", "$oturusAcik Yalnız Ettehiyyâtü okunur, sonra \"Allâhü ekber\" diyerek üçüncü rekâta kalkılır.", listOf("tahiyyat"))
                else -> l += Adim(Durus.KIYAM, "Kalkış", "İkinci secdeden sonra \"Allâhü ekber\" diyerek ayağa kalkılır.")
            }
            sonuc += "${i}. Rekât" to l
        }
        return sonuc
    }

    // ---------------------------------------------------------------- abdest & esaslar
    val ABDEST = listOf(
        "Niyet" to "\"Niyet ettim Allah rızası için abdest almaya\" denir; Eûzü-Besmele çekilir.",
        "Eller" to "Eller bileklere kadar üç kez yıkanır, parmak araları ovulur. Yüzük varsa oynatılır.",
        "Ağız" to "Sağ el ile ağza üç kez su verilip çalkalanır (mazmaza).",
        "Burun" to "Sağ el ile buruna üç kez su çekilir, sol el ile sümkürülür (istinşak).",
        "Yüz" to "Alnın saç bitiminden çene altına, kulak yumuşaklarına kadar yüz üç kez yıkanır.",
        "Kollar" to "Önce sağ, sonra sol kol dirseklerle birlikte üç kez yıkanır.",
        "Baş meshi" to "Eller ıslatılıp başın en az dörtte biri meshedilir.",
        "Kulaklar ve boyun" to "Serçe parmaklarla kulak içleri, baş parmaklarla kulak arkaları; ardından ellerin dışıyla boyun meshedilir.",
        "Ayaklar" to "Önce sağ, sonra sol ayak topuklarla birlikte, parmak araları da ovularak üç kez yıkanır."
    )
    val ABDEST_FARZ = "Abdestin farzları dörttür: yüzü yıkamak, kolları dirseklerle yıkamak, başın dörtte birini meshetmek, ayakları topuklarla yıkamak."
    val GUSUL = "Gusül (boy abdesti) farzları üçtür: ağzı, burnu ve bütün bedeni kuru yer kalmayacak şekilde yıkamak."
    val TEYEMMUM = "Su bulunamadığında veya kullanılamadığında teyemmüm edilir: niyet edilir, eller temiz toprağa vurulup yüz meshedilir; tekrar vurulup kollar dirseklerle meshedilir."

    val ESASLAR = listOf(
        "Namazın şartları (dışındaki farzlar)" to listOf(
            "Hadesten tahâret: abdestli olmak, gerekiyorsa gusletmek",
            "Necâsetten tahâret: beden, elbise ve namaz yerinin temiz olması",
            "Setr-i avret: örtünmesi gereken yerleri örtmek",
            "İstikbâl-i kıble: kıbleye yönelmek",
            "Vakit: namazı vaktinde kılmak",
            "Niyet: hangi namazı kıldığını kalben bilmek"),
        "Namazın rükünleri (içindeki farzlar)" to listOf(
            "İftitah tekbiri", "Kıyam: ayakta durmak", "Kırâat: Kur'an'dan bir miktar okumak",
            "Rükû", "Secde", "Ka'de-i âhire: son oturuşta Ettehiyyâtü okuyacak kadar oturmak"),
        "Başlıca vâcipler" to listOf(
            "Her rekâtta Fâtiha okumak",
            "Farzların ilk iki, diğer namazların her rekâtında sûre okumak",
            "Rükû ve secdelerde ta'dîl-i erkân (her rüknü tam ve sükûnetle yapmak)",
            "Üç ve dört rekâtlı namazlarda ilk oturuş",
            "Oturuşlarda Ettehiyyâtü okumak",
            "Namazı selâm ile bitirmek",
            "Vitirde Kunut okumak"),
        "Namazı bozan başlıca şeyler" to listOf(
            "Konuşmak, yemek, içmek", "Sesli gülmek (kahkaha abdesti de bozar)",
            "Göğsü kıble yönünden çevirmek", "Abdestin bozulması",
            "Namazda olmadığı izlenimi veren fazla hareket (amel-i kesîr)",
            "Farzlardan birini terk etmek"),
        "Sehiv secdesi" to listOf(
            "Bir vâcip unutulursa namazın sonunda yapılır",
            "Son oturuşta Ettehiyyâtü okunur, sağa selâm verilir, iki secde yapılır",
            "Sonra tekrar oturulup Ettehiyyâtü, Salli, Bârik, Rabbenâ okunur ve selâm verilir")
    )
}

/** Namaz duruşlarını sade, temaya uygun bir figürle çizer (kıble sağ tarafta). */
class DurusCizim(ctx: Context, var durus: NamazRehberi.Durus, var kadin: Boolean, private val renk: Int, private val zemin: Int) : View(ctx) {
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = renk }
    private val dolgu = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = renk }
    private val hali = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = zemin }
    private val ok = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = renk; alpha = 150 }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) / 100f
        val ox = (width - 100 * s) / 2f; val oy = (height - 100 * s) / 2f
        fun X(v: Float) = ox + v * s
        fun Y(v: Float) = oy + v * s
        cizgi.strokeWidth = 6.5f * s; ok.strokeWidth = 2.4f * s
        c.drawRoundRect(RectF(X(10f), Y(90f), X(92f), Y(95f)), 2.5f * s, 2.5f * s, hali)
        fun yol(vararg p: Float) {
            val y = Path(); y.moveTo(X(p[0]), Y(p[1]))
            var i = 2; while (i < p.size) { y.lineTo(X(p[i]), Y(p[i + 1])); i += 2 }
            c.drawPath(y, cizgi)
        }
        fun bas(x: Float, y: Float, r: Float = 7f) {
            c.drawCircle(X(x), Y(y), r * s, dolgu)
            if (kadin) { // başörtüsü: başı saran ve omza inen örtü
                c.drawCircle(X(x), Y(y), (r + 2.2f) * s, dolgu)
                val p = Path()
                p.moveTo(X(x - r - 2.2f), Y(y)); p.lineTo(X(x + r + 2.2f), Y(y)); p.lineTo(X(x + 1f), Y(y + r + 9f)); p.close()
                c.drawPath(p, dolgu)
            }
        }
        when (durus) {
            NamazRehberi.Durus.NIYET, NamazRehberi.Durus.KAVME -> {
                bas(50f, 15f); yol(50f, 24f, 50f, 56f); yol(50f, 56f, 50f, 89f, 58f, 89f)
                yol(50f, 29f, 52f, 44f, 52f, 57f)
            }
            NamazRehberi.Durus.TEKBIR -> {
                bas(50f, 15f); yol(50f, 24f, 50f, 56f); yol(50f, 56f, 50f, 89f, 58f, 89f)
                if (kadin) yol(50f, 29f, 59f, 37f, 59f, 27f) else yol(50f, 29f, 60f, 31f, 58f, 16f)
            }
            NamazRehberi.Durus.KIYAM -> {
                bas(50f, 15f); yol(50f, 24f, 50f, 56f); yol(50f, 56f, 50f, 89f, 58f, 89f)
                if (kadin) yol(50f, 29f, 56f, 44f, 58f, 37f) else yol(50f, 29f, 55f, 45f, 58f, 53f)
            }
            NamazRehberi.Durus.RUKU -> {
                yol(40f, 54f, 40f, 89f, 48f, 89f)
                if (kadin) { yol(40f, 54f, 68f, 44f); bas(77f, 40f); yol(66f, 46f, 54f, 58f, 43f, 68f) }
                else { yol(40f, 54f, 70f, 54f); bas(79f, 53f); yol(68f, 55f, 56f, 63f, 43f, 70f) }
            }
            NamazRehberi.Durus.SECDE -> {
                yol(28f, 83f, 28f, 89f, 48f, 89f) // ayak ucu ve baldır
                yol(48f, 89f, 40f, 70f)            // uyluk
                if (kadin) { yol(40f, 70f, 64f, 80f); bas(73f, 83f, 6.5f); yol(62f, 81f, 62f, 89f, 70f, 89f) }
                else { yol(40f, 70f, 66f, 78f); bas(76f, 83f, 6.5f); yol(64f, 79f, 66f, 86f, 72f, 89f) }
            }
            NamazRehberi.Durus.CELSE, NamazRehberi.Durus.KADE, NamazRehberi.Durus.SELAM -> {
                if (kadin) { yol(66f, 89f, 38f, 82f); yol(66f, 89f, 30f, 89f) }
                else { yol(66f, 89f, 38f, 80f); yol(66f, 89f, 34f, 89f, 30f, 84f) }
                yol(38f, 80f, 40f, 50f)
                bas(41f, 38f)
                yol(40f, 54f, 49f, 70f, 61f, 80f)
                if (durus == NamazRehberi.Durus.SELAM) {
                    val a = RectF(X(22f), Y(22f), X(60f), Y(54f))
                    c.drawArc(a, 200f, 60f, false, ok)   // sola
                    c.drawArc(a, 280f, 60f, false, ok)   // sağa
                }
            }
        }
    }
}
