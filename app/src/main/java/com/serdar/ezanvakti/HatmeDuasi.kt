package com.serdar.ezanvakti

/**
 * Serhendî hatme duası: Nakşibendî hatmesinin (hatm-i hâcegân) sonunda okunan, sevabı Hz. Peygamber'e,
 * ehl-i beyt ve ashaba, Nakşibendî silsilesindeki büyüklere bağışlayan dua (silsile İmam-ı Rabbânî ve
 * Mevlânâ Hâlid üzerinden Seyyid Muhammed Sâkî'ye kadar, kullanıcının seçtiği tam sürüm).
 * Dua İmam-ı Rabbânî'nin kendi yazdığı bir metin değildir; adını silsileden alır.
 * Arapça metin, yaygın okunan metnin Latin harfli okunuşundan yazılmıştır; okunuş ve meal uygulamaya aittir.
 * Aynı metin hem Kütüphane'de (Kutuphane "hatme_serhendi") hem dua ezberinde (DuaEzber "hatme") kullanılır.
 */
object HatmeDuasi {
    /** Kütüphane'de bir kart; ezberde her parça ayrı bölümdür */
    data class Kisim(val bolum: String, val baslik: String, val parcalar: List<DuaEzber.Parca>)

    private fun p(a: String, o: String, m: String) = DuaEzber.Parca(a, o, m)

    private const val GIRIS = "Giriş"
    private const val BAGIS = "Sevabın bağışlanması"
    private const val SILSILE = "Silsile"
    private const val KAPANIS = "Kapanış duası"

    val KISIMLAR: List<Kisim> = listOf(
        Kisim(GIRIS, "Hamd ve salavat", listOf(
            p("بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ",
                "Bismillâhirrahmânirrahîm.",
                "Rahmân ve Rahîm olan Allah'ın adıyla."),
            p("اَلْحَمْدُ لِلّٰهِ رَبِّ الْعَالَمِينَ اَلْحَمْدُ لِلّٰهِ حَقَّ حَمْدِهِ وَثَنَائِهِ",
                "Elhamdü lillâhi rabbil âlemîn. Elhamdü lillâhi hakka hamdihî ve senâih.",
                "Hamd, âlemlerin Rabbi Allah'a mahsustur. Ona layık olduğu bütün hamd ve övgüler Allah'adır."),
            p("وَالصَّلَاةُ وَالسَّلَامُ عَلٰى خَيْرِ خَلْقِهِ مُحَمَّدٍ وَعَلٰى آلِهِ وَصَحْبِهِ أَجْمَعِينَ",
                "Vessalâtü vesselâmü alâ hayri halkıhî Muhammedin ve alâ âlihî ve sahbihî ecmaîn.",
                "Salat ve selam, yaratılmışların en hayırlısı Muhammed'e, onun bütün ailesine ve ashabına olsun."))),
        Kisim(BAGIS, "Peygamber Efendimiz'e", listOf(
            p("اَللّٰهُمَّ بَلِّغْ وَأَوْصِلْ مِثْلَ ثَوَابِ هٰذِهِ الْخَتْمَةِ الشَّرِيفَةِ الْمُبَارَكَةِ",
                "Allâhümme belliğ ve evsıl misle sevâbi hâzihil hatmetiş şerîfetil mübâreke,",
                "Allah'ım! Bu şerefli ve mübarek hatmenin sevabının bir mislini ulaştır,"),
            p("بَعْدَ الْقَبُولِ مِنَّا بِالْفَضْلِ وَالْكَرَمِ هَدِيَّةً مِنَّا وَاصِلَةً",
                "ba'del kabûli minnâ bil fadli vel kerem, hediyyeten minnâ vâsıleten",
                "lütfun ve keremin ile onu bizden kabul ettikten sonra, bizden bir hediye olarak"),
            p("إِلٰى رَوْضَةِ مَنْبَعِ الصِّدْقِ وَالصَّفَا أَشْرَفِ الْوَرٰى",
                "ilâ ravdati menbaıs sıdkı vessafâ, eşrafil verâ,",
                "doğruluğun ve gönül saflığının kaynağı, insanların en şereflisi olan"),
            p("حَضْرَةِ سَيِّدِنَا مُحَمَّدٍ الْمُصْطَفٰى صَلَّى اللّٰهُ تَعَالٰى عَلَيْهِ وَسَلَّمَ",
                "hazreti seyyidinâ Muhammedinil Mustafâ sallallâhü teâlâ aleyhi ve sellem,",
                "Efendimiz Hz. Muhammed Mustafa'nın (s.a.v.) kabr-i şerifine ulaştır."))),
        Kisim(BAGIS, "Ehl-i beyt ve ashab", listOf(
            p("وَإِلٰى رُوحِ كُلٍّ مِنْ آلِهِ وَأَوْلَادِهِ وَأَزْوَاجِهِ وَأَصْحَابِهِ",
                "ve ilâ rûhi küllin min âlihî ve evlâdihî ve ezvâcihî ve ashâbih,",
                "Onun ailesinin, çocuklarının, eşlerinin, ashabının,"),
            p("وَأَتْبَاعِهِ وَذُرِّيَّاتِهِ وَمُهَاجِرِيهِ وَأَنْصَارِهِ رِضْوَانُ اللّٰهِ تَعَالٰى عَلَيْهِمْ أَجْمَعِينَ",
                "ve etbâihî ve zürriyyâtihî ve muhâcirîhî ve ensârih, rıdvânullâhi teâlâ aleyhim ecmaîn,",
                "ona uyanların, soyunun, muhacirlerin ve ensarın her birinin ruhuna da ulaştır. Allah hepsinden razı olsun."))),
        Kisim(BAGIS, "Tarikat büyükleri", listOf(
            p("وَكُلٍّ مِنْ سَادَاتِ سِلْسِلَةِ الطَّرِيقَةِ الْعَلِيَّةِ النَّقْشِبَنْدِيَّةِ",
                "ve küllin min sâdâti silsiletit tarîkatil aliyyetin Nakşibendiyye,",
                "Yüce Nakşibendî yolunun silsilesindeki büyüklerin her birine,"),
            p("وَالْقَادِرِيَّةِ وَالسُّهْرَوَرْدِيَّةِ وَالْجِشْتِيَّةِ وَالْكُبْرَوِيَّةِ",
                "vel Kâdiriyyeti ves Sühreverdiyyeti vel Çeştiyyeti vel Kübreviyye,",
                "Kâdirî, Sühreverdî, Çeştî ve Kübrevî yollarının büyüklerine de ulaştır."))),
        Kisim(SILSILE, "Şâh-ı Nakşibend", listOf(
            p("شَيْخِنَا وَمَلَاذِنَا وَقُدْوَتِنَا وَإِمَامِنَا وَإِمَامِ الطَّرِيقَةِ",
                "şeyhinâ ve melâzinâ ve kudvetinâ ve imâminâ ve imâmit tarîkati",
                "Şeyhimiz, sığınağımız, örneğimiz ve imamımız, yolun imamı,"),
            p("ذِي الْفَيْضِ الْجَارِي وَالنُّورِ السَّارِي الشَّيْخِ بَهَاءِ الْحَقِّ وَالْحَقِيقَةِ وَالدِّينِ",
                "zil feydıl cârî ven nûris sârî, eş şeyh Bahâil hakkı vel hakîkati veddîn,",
                "feyzi akan ve nuru yayılan, hakkın, hakikatin ve dinin parlaklığı olan şeyh,"),
            p("حَضْرَةِ الشَّيْخِ مُحَمَّدٍ الْأُوَيْسِيِّ الْبُخَارِيِّ الْمَعْرُوفِ بِشَاهِ نَقْشِبَنْدَ",
                "hazreti eş şeyh Muhammedinil Üveysiyyil Buhâriyyil ma'rûfi bi Şâh-ı Nakşibend,",
                "Şâh-ı Nakşibend diye bilinen Şeyh Muhammed Üveysî Buhârî hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Emîr Külâl", listOf(
            p("مَنْبَعِ الْمَعَارِفِ وَالْكَمَالِ سَيِّدِ السَّادَاتِ السَّيِّدِ أَمِيرِ كُلَالٍ",
                "menbaıl meârifi vel kemâl, seyyidis sâdât, es Seyyid Emîr Külâl,",
                "Marifetin ve olgunluğun kaynağı, seyyidlerin efendisi Seyyid Emîr Külâl'e,"))),
        Kisim(SILSILE, "Muhammed Bâbâ Semmâsî", listOf(
            p("اَلْمُقْبِلِ عَلَيْكَ وَلِمَا سِوَاكَ نَاسٍ الشَّيْخِ مُحَمَّدٍ بَابَا السَّمَّاسِيِّ",
                "el mukbili aleyke ve limâ sivâke nâsî, eş Şeyh Muhammed Bâbâ es Semmâsî,",
                "Sana yönelen ve senden başka her şeyi unutan Şeyh Muhammed Bâbâ Semmâsî'ye,"))),
        Kisim(SILSILE, "Azîzân Ali Râmîtenî", listOf(
            p("اَلْوَالِهِ فِي مَحَبَّةِ مَوْلَاهُ الْغَنِيِّ الْمَعْرُوفِ بِحَضْرَةِ عَزِيزَانِ خَوَاجَهْ عَلِيٍّ الرَّامِيتَنِيِّ",
                "el vâlihi fî mahabbeti mevlâhul ğaniyy, el ma'rûfi bi hazreti Azîzân Hâce Aliyyir Râmîtenî,",
                "Zengin olan Mevlâsının sevgisiyle kendinden geçen, Hazret-i Azîzân diye bilinen Hâce Ali Râmîtenî'ye,"))),
        Kisim(SILSILE, "Mahmûd İncîr Fağnevî", listOf(
            p("اَلْمُرِيدِ عَنِ الْمُرَادِ الدُّنْيَوِيِّ وَالْأُخْرَوِيِّ حَضْرَةِ الشَّيْخِ مَحْمُودٍ الْإِنْجِيرِ فَغْنَوِيِّ",
                "el mürîdi anil murâdid dünyeviyyi vel uhreviyy, hazreti eş Şeyh Mahmûdinil İncîr Fağnevî,",
                "Dünya ve ahiret isteklerini bırakıp yalnız Allah'ı isteyen Şeyh Mahmûd İncîr Fağnevî hazretlerine,"))),
        Kisim(SILSILE, "Ârif Rîvgerî", listOf(
            p("اَلْمُتَسَلِّخِ عَنِ الْحِجَابِ الْبَشَرِيِّ حَضْرَةِ الشَّيْخِ عَارِفٍ الرِّيوَكَرِيِّ",
                "el mütesellihi anil hicâbil beşeriyy, hazreti eş Şeyh Ârifir Rîvegerî,",
                "İnsanlık perdesinden sıyrılmış olan Şeyh Ârif Rîvgerî hazretlerine,"))),
        Kisim(SILSILE, "Abdülhâlık Gucdüvânî", listOf(
            p("قُطْبِ الْأَوْلِيَاءِ وَبُرْهَانِ الْأَصْفِيَاءِ قَامِعِ الْبِدْعَةِ مُحْيِي السُّنَّةِ",
                "kutbil evliyâi ve burhânil asfiyâ, kâmiıl bid'ati muhyis sünneti,",
                "Velilerin kutbu, seçkinlerin delili, bid'atı kaldıran, sünneti dirilten,"),
            p("شَيْخِ الْمَشَايِخِ مَوْلَانَا حَضْرَةِ الشَّيْخِ عَبْدِ الْخَالِقِ الْغُجْدُوَانِيِّ",
                "şeyhil meşâyih, mevlânâ hazreti eş Şeyh Abdilhâlıkıl Gucdüvânî,",
                "şeyhlerin şeyhi efendimiz Şeyh Abdülhâlık Gucdüvânî hazretlerine,"))),
        Kisim(SILSILE, "İmam-ı Rabbânî Ahmed Serhendî", listOf(
            p("اَلْقُطْبِ الْحَقَّانِيِّ الْغَوْثِ الصَّمَدَانِيِّ الشَّيْخِ أَحْمَدَ الْفَارُوقِيِّ السَّرْهِنْدِيِّ",
                "el kutbil hakkânî, el ğavsis samedânî, eş Şeyh Ahmed el Fârûkıyyis Serhendî,",
                "Hakka bağlı kutup, Samed olan Allah'ın yardım eri Şeyh Ahmed Fârûkî Serhendî,"),
            p("اَلْمَعْرُوفِ بِالْإِمَامِ الرَّبَّانِيِّ مُجَدِّدِ الْأَلْفِ الثَّانِي",
                "el ma'rûfi bil İmâmir Rabbânî, müceddidil elfis sânî,",
                "İmam-ı Rabbânî diye bilinen, ikinci bin yılın yenileyicisi hazretlerine,"))),
        Kisim(SILSILE, "Mevlânâ Hâlid", listOf(
            p("قُطْبِ دَائِرَةِ الْإِرْشَادِ غَوْثِ الثَّقَلَيْنِ عَلَى السَّدَادِ",
                "kutbi dâiretil irşâd, ğavsis sekaleyni alas sedâd,",
                "İrşad dairesinin kutbu, insanların ve cinlerin doğru yoldaki yardım eri,"),
            p("اَلسَّائِرِ فِي اللّٰهِ الرَّاكِعِ السَّاجِدِ ذِي الْجَنَاحَيْنِ",
                "es sâiri fillâh, er râkiıs sâcid, zil cenâheyn,",
                "Allah yolunda yürüyen, rükû ve secde eden, zahir ve batın ilimlerine sahip olan,"),
            p("ضِيَاءِ الدِّينِ مَوْلَانَا حَضْرَةِ الشَّيْخِ خَالِدٍ",
                "Diyâiddîn, mevlânâ hazreti eş Şeyh Hâlid,",
                "dinin ışığı Mevlânâ Şeyh Hâlid hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Abdullah", listOf(
            p("مَنْبَعِ الْحِلْمِ وَنُورِ الظَّلَامِ الْهَادِي بَيْنَ الْعَشَائِرِ وَالْأَقْوَامِ",
                "menbaıl hılmi ve nûriz zalâm, el hâdî beynel aşâiri vel akvâm,",
                "Yumuşak huyun kaynağı, karanlığın nuru, aşiretler ve kavimler arasında yol gösteren,"),
            p("سِرَاجِ الدِّينِ الَّذِي ظَهَرَ مِنْ خَلَفِ سَيِّدِ الْأَنَامِ مَوْلَانَا حَضْرَةِ السَّيِّدِ عَبْدِ اللّٰهِ",
                "Sirâcüddînillezî zahera min halefi seyyidil enâm, mevlânâ hazreti es Seyyid Abdullâh,",
                "insanların efendisinin soyundan gelen, dinin kandili Seyyid Abdullah hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Tâhâ", listOf(
            p("شَيْخِنَا الْغَيُورِ الَّذِي بِهِ انْتَبَهَ الْوَقُورُ قُطْبِ الْإِرْشَادِ وَالْمَدَارِ",
                "şeyhinel ğayûrillezî bihin tebehel vekûr, kutbil irşâdi vel medâr,",
                "Gayretli şeyhimiz, ağırbaşlıların onunla uyandığı, irşadın ve işlerin döndüğü kutup,"),
            p("حَضْرَةِ شِهَابِ الدِّينِ مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ طٰهٰ",
                "hazreti Şihâbiddîn, mevlânâ hazreti eş Şeyh es Seyyid Tâhâ,",
                "dinin yıldızı Şeyh Seyyid Tâhâ hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Sıbğatullah Arvâsî", listOf(
            p("سُلْطَانِ الْكُبَرَاءِ الْمُتَقَدِّمِينَ قُدْوَةِ الْكُبَرَاءِ الْمُتَأَخِّرِينَ",
                "sultânil küberâil mütekaddimîn, kudvetil küberâil müteahhirîn,",
                "Önceki büyüklerin sultanı, sonraki büyüklerin örneği,"),
            p("غَوْثِ الْعَامَّةِ وَالْخَائِفِينَ قُطْبِ الْأَئِمَّةِ وَالسَّالِكِينَ",
                "ğavsil âmmeti vel hâifîn, kutbil eimmeti ves sâlikîn,",
                "halkın ve korkanların yardım eri, imamların ve yolcuların kutbu,"),
            p("مُغِيثِ الْمُسْتَغِيثِينَ مُونِسِ الْغُرَبَاءِ وَالْعَاشِقِينَ",
                "muğîsil müsteğîsîn, mûnisil ğurabâi vel âşıkîn,",
                "yardım isteyenlere yetişen, gariplerin ve âşıkların dostu,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ الْأُوَيْسِيِّ مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ صِبْغَةِ اللّٰهِ الْأَرْوَاسِيِّ",
                "şeyhinel kâmilil mükemmilil Üveysî, mevlânâ hazreti eş Şeyh es Seyyid Sıbğatullâhil Arvâsî,",
                "olgun ve olgunlaştıran şeyhimiz Üveysî Şeyh Seyyid Sıbğatullah Arvâsî hazretlerine,"))),
        Kisim(SILSILE, "Abdurrahman Tâğî", listOf(
            p("سُلْطَانِ الْعَارِفِينَ قُطْبِ الْأَقْطَابِ الْوَاصِلِينَ الْمُتَشَرِّفِ بِالْفَنَاءِ الْمُطْلَقِ",
                "sultânil ârifîn, kutbil aktâbil vâsılîn, el müteşerrifi bil fenâil mutlak,",
                "Ariflerin sultanı, Allah'a ulaşmış kutupların kutbu, tam fena ile şereflenen,"),
            p("مُرَبِّي السَّالِكِينَ إِلٰى رَبِّهِمْ عَلَى الْوَجْهِ الْأَحَقِّ",
                "mürebbis sâlikîne ilâ rabbihim alel vechil ehakk,",
                "Rablerine giden yolcuları en doğru şekilde yetiştiren,"),
            p("نَاصِرِ الشَّرِيعَةِ الْغَرَّاءِ قَامِعِ الْبِدْعَةِ الضَّرَّاءِ",
                "nâsıriş şerîatil ğarrâ, kâmiıl bid'atid darrâ,",
                "parlak şeriatin yardımcısı, zararlı bid'atı kaldıran,"),
            p("مُجَدِّدِ آثَارِ السَّلَفِ وَالتَّابِعِينَ وَمُمَهِّدِ بُنْيَانِ طَرِيقَةِ الْخَلَفِ وَاللَّاحِقِينَ",
                "müceddidi âsâris selefi vet tâbiîn, ve mümehhidi bünyâni tarîkatil halefi vel lâhikîn,",
                "selefin ve tâbiînin izlerini yenileyen, sonra gelenlerin yolunun temelini hazırlayan,"),
            p("اَلْمُتَصَرِّفِ عَلَى الْإِطْلَاقِ الَّذِي لَمْ يُرَ لَهُ نَظِيرٌ بَعْدَ التَّفَحُّصِ فِي الْآفَاقِ",
                "el mutasarrifi alel ıtlâk, ellezî lem yüra lehû nazîrun ba'det tefehhusı fil âfâk,",
                "tasarrufu geniş olan, dünyanın her yanı araştırıldığı hâlde benzeri görülmeyen,"),
            p("قَاطِعِ النِّسْبَةِ عَنِ الْمُبْتَدِعِ الطَّاغِي مَوْلَانَا شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ حَضْرَةِ الشَّيْخِ عَبْدِ الرَّحْمٰنِ الطَّاغِيِّ",
                "kâtıın nisbeti anil mübtedi'it tâğî, mevlânâ şeyhinel kâmilil mükemmil, hazreti eş Şeyh Abdirrahmânit Tâğî,",
                "azgın bid'atçıyla bağı koparan, olgun ve olgunlaştıran şeyhimiz Şeyh Abdurrahman Tâğî hazretlerine,"))),
        Kisim(SILSILE, "Şeyh Fethullah", listOf(
            p("شَيْخِ الشَّرِيعَةِ وَشَهْبَازِ الطَّرِيقَةِ وَبُرْهَانِ الْحَقِيقَةِ",
                "şeyhiş şerîati ve şehbâzit tarîkati ve burhânil hakîka,",
                "Şeriatin şeyhi, tarikatin şahini, hakikatin delili,"),
            p("اَلْفَانِي فِي اللّٰهِ وَالْبَاقِي بِاللّٰهِ الْمُعْتَصِمِ بِحَبْلِ اللّٰهِ",
                "el fânî fillâhi vel bâkî billâh, el mu'tasımi bi hablillâh,",
                "Allah'ta fani, Allah ile baki olan, Allah'ın ipine sımsıkı sarılan,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ مَوْلَانَا حَضْرَةِ الشَّيْخِ فَتْحِ اللّٰهِ",
                "şeyhinel kâmilil mükemmil, mevlânâ hazreti eş Şeyh Fethullâh,",
                "olgun ve olgunlaştıran şeyhimiz Şeyh Fethullah hazretlerine,"))),
        Kisim(SILSILE, "Muhammed Ziyâüddin", listOf(
            p("جَامِعِ كَمَالَاتِ الْأَوْلِيَاءِ الْأَوَّلِينَ وَمَجْمَعِ آدَابِ وَفُيُوضَاتِ الْآخِرِينَ",
                "câmii kemâlâtil evliyâil evvelîn, ve mecmaı âdâbi ve füyûzâtil âhirîn,",
                "Önceki velilerin olgunluklarını kendinde toplayan, sonrakilerin edep ve feyizlerinin buluştuğu,"),
            p("عُمْدَةِ الْإِسْلَامِ وَالْمُسْلِمِينَ عَمُودِ الْمَشَايِخِ بِأَجْمَعِهِمْ وَالسَّالِكِينَ",
                "umdetil İslâmi vel müslimîn, amûdil meşâyihı bi ecmaihim ves sâlikîn,",
                "İslam'ın ve Müslümanların dayanağı, bütün şeyhlerin ve yolcuların direği,"),
            p("نُورِ السَّمٰوَاتِ وَالْأَرَضِينَ سِرَاجِ الْمِلَّةِ وَالدِّينِ كَهْفِ الضُّعَفَاءِ وَالْمَسَاكِينِ",
                "nûris semâvâti vel eradîn, sirâcil milleti veddîn, kehfid duafâi vel mesâkîn,",
                "göklerin ve yerin nuru, milletin ve dinin kandili, zayıfların ve yoksulların sığınağı,"),
            p("قُطْبِ الْأَئِمَّةِ وَالسَّالِكِينَ سُلْطَانِ الْعَاشِقِينَ",
                "kutbil eimmeti ves sâlikîn, sultânil âşıkîn,",
                "imamların ve yolcuların kutbu, âşıkların sultanı,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ مَوْلَانَا حَضْرَةِ الشَّيْخِ مُحَمَّدٍ ضِيَاءِ الدِّينِ",
                "şeyhinel kâmilil mükemmil, mevlânâ hazreti eş Şeyh Muhammed Diyâiddîn,",
                "olgun ve olgunlaştıran şeyhimiz Şeyh Muhammed Ziyâüddin hazretlerine,"))),
        Kisim(SILSILE, "Ahmed Haznevî", listOf(
            p("وَارِثِ مَقَامَاتِ الْأَوْلِيَاءِ وَالْمُرْسَلِينَ إِمَامِ الْمُؤْمِنِينَ عُمْدَةِ الْعَابِدِينَ وَالسَّالِكِينَ",
                "vârisi makâmâtil evliyâi vel mürselîn, imâmil mü'minîn, umdetil âbidîne ves sâlikîn,",
                "Velilerin ve peygamberlerin makamlarının vârisi, müminlerin imamı, ibadet edenlerin ve yolcuların dayanağı,"),
            p("مُظْهِرِ الشَّرِيعَةِ الْغَرَّاءِ مُحْيِي الطَّرِيقَةِ النَّقْشِبَنْدِيَّةِ الْبَيْضَاءِ",
                "muzhiriş şerîatil ğarrâ, muhyit tarîkatin Nakşibendiyyetil beydâ,",
                "parlak şeriati açığa çıkaran, tertemiz Nakşibendî yolunu dirilten,"),
            p("اَلْمُتَسَلِّخِ عَنِ الْحِجَابِ الْإِنْسِيِّ الْخَازِنِ لِلسِّرِّ الْمَعْنَوِيِّ",
                "el mütesellihi anil hicâbil insiyy, el hâzini lis sırril ma'neviyy,",
                "insanlık perdesinden sıyrılan, manevi sırrın hazinedarı,"),
            p("مَوْلَانَا شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ حَضْرَةِ الشَّيْخِ أَحْمَدَ الْخَزْنَوِيِّ",
                "mevlânâ şeyhinel kâmilil mükemmil, hazreti eş Şeyh Ahmed el Haznevî,",
                "olgun ve olgunlaştıran şeyhimiz Şeyh Ahmed Haznevî hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Abdülhakîm Hüseynî", listOf(
            p("سُلْطَانِ الْجَاذِبِينَ نُورِ هِدَايَةِ الْوَاصِلِينَ الْقُطْبِ الْفَرْدِ لِلْعَالَمِينَ",
                "sultânil câzibîn, nûri hidâyetil vâsılîn, el kutbil ferdi lil âlemîn,",
                "Gönülleri çekenlerin sultanı, Allah'a ulaşanların hidayet nuru, âlemlerin tek kutbu,"),
            p("نَاشِرِ الْمَسْلَكِ الْأَحْمَدِيِّ فَرْعِ الشَّجَرَةِ الْمُحَمَّدِيَّةِ بِيرِ الطَّرِيقَةِ النَّقْشِبَنْدِيَّةِ",
                "nâşiril meslekil Ahmediyy, fer'iş şeceretil Muhammediyye, pîrit tarîkatin Nakşibendiyye,",
                "Ahmedî yolu yayan, Muhammedî ağacın dalı, Nakşibendî yolunun pîri,"),
            p("صَاحِبِ السَّجِيَّةِ الْمَحْمُودِيَّةِ السَّاقِي مِنْ حِيَاضِ الْبَهَائِيَّةِ نَاصِبِ الْأَعْلَامِ الدِّينِيَّةِ",
                "sâhibis seciyyetil mahmûdiyye, es sâkî min hıyâdıl Bahâiyye, nâsıbil a'lâmid dîniyye,",
                "övülmüş huyların sahibi, Bahâeddin Nakşibend'in havuzlarından su dağıtan, dinin sancaklarını diken,"),
            p("مُحْيِي آثَارِ كِبَارِ السَّلَفِ وَالتَّابِعِينَ مَطْلَعِ الْهِمَمِ بِالْيَقِينِ مَنْهَجِ السَّعَادَةِ لِلْمُصَدِّقِينَ",
                "muhyî âsâri kibâris selefi vet tâbiîn, matlaıl himemi bil yakîn, menhecis saâdeti lil musaddıkîn,",
                "selefin ve tâbiînin büyüklerinin izlerini dirilten, kesin imanla gayretlerin doğduğu yer, inananlar için mutluluk yolu,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ الْأُوَيْسِيِّ الْبِلْوَانِسِيِّ مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ عَبْدِ الْحَكِيمِ الْحُسَيْنِيِّ",
                "şeyhinel kâmilil mükemmilil Üveysiyyil Bilvânisî, mevlânâ hazreti eş Şeyh es Seyyid Abdilhakîm el Hüseynî,",
                "olgun ve olgunlaştıran şeyhimiz, Üveysî ve Bilvânisî Şeyh Seyyid Abdülhakîm Hüseynî hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Muhammed Râşid Hüseynî", listOf(
            p("سُلْطَانِ الْمُسْلِمِينَ وَالْمُسْتَجِيرِينَ وَتَاجِ الْمَنْصُورِينَ وَمُحِبِّ الْمَحْبُوبِينَ",
                "sultânil müslimîne vel müstecîrîn, ve tâcil mansûrîn, ve muhibbil mahbûbîn,",
                "Müslümanların ve sığınanların sultanı, yardım görenlerin tacı, sevilenlerin seveni,"),
            p("وَمُشَارِ الْمُسْتَشِيرِينَ وَإِرْشَادِ الْمُرْشِدِينَ وَسِرِّ الصَّادِقِينَ بِهِدَايَةِ رَبِّ الْعَالَمِينَ",
                "ve müşâril müsteşîrîn, ve irşâdil mürşidîn, ve sırris sâdıkîne bi hidâyeti rabbil âlemîn,",
                "danışanların danıştığı, mürşidlerin rehberi, âlemlerin Rabbinin hidayetiyle sadıkların sırrı,"),
            p("اَلْفَاتِحِ كُنُوزَ الْعِلْمِ وَالدِّينِ الْمُسْتَقِرِّ بِالشَّرِيعَةِ الْغَرَّاءِ مُحْيِي الطَّرِيقَةِ النَّقْشِبَنْدِيَّةِ الْبَيْضَاءِ",
                "el fâtihi künûzel ilmi veddîn, el müstakırri biş şerîatil ğarrâ, muhyit tarîkatin Nakşibendiyyetil beydâ,",
                "ilmin ve dinin hazinelerini açan, parlak şeriatte sebat eden, tertemiz Nakşibendî yolunu dirilten,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ الْبِلْوَانِسِيِّ مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ مُحَمَّدٍ رَاشِدٍ الْحُسَيْنِيِّ",
                "şeyhinel kâmilil mükemmilil Bilvânisî, mevlânâ hazreti eş Şeyh es Seyyid Muhammed Râşid el Hüseynî,",
                "olgun ve olgunlaştıran şeyhimiz, Bilvânisî Şeyh Seyyid Muhammed Râşid Hüseynî hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Abdülbâki Hüseynî", listOf(
            p("مَجْمَعِ آمَالِ الْمُسْلِمِينَ قُطْبِ الْفَائِزِينَ ثِقَةِ الْمُتَّقِينَ وَسِيلَةِ الْمُتَوَكِّلِينَ",
                "mecmaı âmâlil müslimîn, kutbil fâizîn, sikatil müttakîn, vesîletil mütevekkilîn,",
                "Müslümanların umutlarının toplandığı, kurtuluşa erenlerin kutbu, takva sahiplerinin güvendiği, Allah'a dayananların vesilesi,"),
            p("صَاحِبِ السَّخَاوَةِ وَالْكَرَامَةِ لِلْعَالَمِينَ كَثِيرِ الْمَحَبَّةِ لِلْمُتَوَاضِعِينَ",
                "sâhibis sehâveti vel kerâmeti lil âlemîn, kesîril mahabbeti lil mütevâdıîn,",
                "âlemlere cömertlik ve ikram sahibi, alçak gönüllüleri çok seven,"),
            p("صَاحِبِ الشَّرِيعَةِ وَالطَّرِيقَةِ النَّقْشِبَنْدِيَّةِ شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ الْأُوَيْسِيِّ الْبِلْوَانِسِيِّ",
                "sâhibiş şerîati vet tarîkatin Nakşibendiyye, şeyhinel kâmilil mükemmilil Üveysiyyil Bilvânisî,",
                "şeriat ve Nakşibendî yolunun sahibi, olgun ve olgunlaştıran şeyhimiz, Üveysî ve Bilvânisî"),
            p("مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ عَبْدِ الْبَاقِي الْحُسَيْنِيِّ",
                "mevlânâ hazreti eş Şeyh es Seyyid Abdilbâkî el Hüseynî,",
                "Şeyh Seyyid Abdülbâki Hüseynî hazretlerine,"))),
        Kisim(SILSILE, "Seyyid Muhammed Sâkî Hüseynî", listOf(
            p("سُلْطَانِ الْعَاشِقِينَ قُطْبِ الْأَقْطَابِ الْوَاصِلِينَ الْمُتَمَسِّكِ بِشَرِيعَةِ سَيِّدِ الْمُرْسَلِينَ",
                "sultânil âşıkîn, kutbil aktâbil vâsılîn, el mütemessiki bi şerîati seyyidil mürselîn,",
                "Âşıkların sultanı, Allah'a ulaşmış kutupların kutbu, peygamberlerin efendisinin şeriatine sımsıkı bağlı,"),
            p("كَثِيرِ الْمَحَبَّةِ لِلصَّادِقِينَ مَلْجَإِ الْعُلَمَاءِ وَالْعَارِفِينَ جَاذِبِ قُلُوبِ الْمُسْلِمِينَ",
                "kesîril mahabbeti lis sâdıkîn, melceil ulemâi vel ârifîn, câzibi kulûbil müslimîn,",
                "sadıkları çok seven, âlimlerin ve ariflerin sığınağı, Müslümanların gönüllerini çeken,"),
            p("مُحْيِي السُّنَّةِ النَّبَوِيَّةِ مُجَدِّدِ الْآدَابِ وَالطَّرِيقَةِ النَّقْشِبَنْدِيَّةِ الْعَالِيَةِ",
                "muhyis sünnetin nebeviyye, müceddidil âdâbi vet tarîkatin Nakşibendiyyetil âliye,",
                "Peygamber sünnetini dirilten, yüce Nakşibendî yolunu ve edebini yenileyen,"),
            p("اَلْمَنْصُورِ مِنْ شَمْسِ الْمَدِينَةِ الْمُنَوَّرَةِ مَوْلَايَ وَشَيْخِي وَسَيِّدِي وَسَنَدِي",
                "el mansûri min şemsil Medînetil münevvere, mevlâye ve şeyhî ve seyyidî ve senedî,",
                "Medine-i Münevvere'nin güneşinden yardım gören, efendim, şeyhim, seyyidim ve dayanağım,"),
            p("وَمَنْ بِهِ تَمَسُّكِي وَعَلَيْهِ اعْتِمَادِي وَبِهِ افْتِخَارِي وَمِنْهُ اسْتِمْدَادِي وَقُرَّةِ عَيْنِي",
                "ve men bihî temessükî ve aleyhi i'timâdî ve bihî iftihârî ve minhü istimdâdî ve kurrati aynî,",
                "tutunduğum, güvendiğim, iftihar ettiğim, yardım dilediğim ve gözümün nuru olan,"),
            p("شَيْخِنَا الْكَامِلِ الْمُكَمِّلِ الْبِلْوَانِسِيِّ مَوْلَانَا حَضْرَةِ الشَّيْخِ السَّيِّدِ مُحَمَّدٍ سَاقِي الْحُسَيْنِيِّ",
                "şeyhinel kâmilil mükemmilil Bilvânisî, mevlânâ hazreti eş Şeyh es Seyyid Muhammed Sâkî el Hüseynî,",
                "olgun ve olgunlaştıran şeyhimiz, Bilvânisî Şeyh Seyyid Muhammed Sâkî Hüseynî hazretlerine,"))),
        Kisim(SILSILE, "Bütün sâdât ve bağlılar", listOf(
            p("وَكُلٍّ مِنَ السَّادَاتِ وَالْخُلَفَاءِ وَالْمُرِيدِينَ وَالْمُحِبِّينَ وَالْمَحْبُوبِينَ",
                "ve küllin mines sâdâti vel hulefâi vel mürîdîne vel muhibbîne vel mahbûbîn,",
                "ve bu yüce yola ve diğer bütün yollara bağlı olan büyüklerin, halifelerin, müridlerin, sevenlerin, sevilenlerin,"),
            p("وَالْمَنْسُوبِينَ وَالْمُنْتَسِبِينَ إِلٰى هٰذِهِ الطَّرِيقَةِ الْعَلِيَّةِ وَسَائِرِ الطُّرُقِ",
                "vel mensûbîne vel müntesibîne ilâ hâzihit tarîkatil aliyyeti ve sâirit turuk.",
                "ona nispet edilenlerin ve ona intisap edenlerin her birinin ruhuna ulaştır."))),
        Kisim(KAPANIS, "Sevabın yazılması", listOf(
            p("اَللّٰهُمَّ اجْعَلْ مِثْلَ ثَوَابِهَا مَكْتُوبًا فِي صَحِيفَةِ أَعْمَالِ كُلٍّ",
                "Allâhümmec'al misle sevâbihâ mektûben fî sahîfeti a'mâli küll,",
                "Allah'ım! Bu hatmenin sevabının bir mislini her birinin amel defterine yaz,"),
            p("وَارْفَعْ بِهَا دَرَجَاتِ كُلٍّ وَأَعْلِ بِهَا فِي أَعْلٰى عِلِّيِّينَ مَنْزِلَةَ كُلٍّ",
                "verfa' bihâ derecâti küll, ve a'li bihâ fî a'lâ illiyyîne menzilete küll,",
                "onunla her birinin derecesini yükselt, her birinin makamını İlliyyîn'in en yücesine çıkar,"),
            p("وَزِدْنَا بِهَا مَحَبَّةً عِنْدَ جَنَابِ كُلٍّ وَأَفِضْ عَلَيْنَا مِنْ بَرَكَاتِ كُلٍّ",
                "ve zidnâ bihâ mahabbeten inde cenâbi küll, ve efid aleynâ min berekâti küll,",
                "onunla her birinin katında bize olan sevgiyi artır, her birinin bereketinden bize bol bol ver,"),
            p("وَأَتْمِمْ لَنَا سُلُوكَ هٰذِهِ الطَّرِيقَةِ الْعَلِيَّةِ وَوَفِّقْنَا لِمَرْضَاةِ شَيْخِنَا",
                "ve etmim lenâ sülûke hâzihit tarîkatil aliyye, ve veffiknâ li merdâti şeyhinâ",
                "bu yüce yoldaki yürüyüşümüzü tamamla, bizi şeyhimizin rızasına,"),
            p("وَامْتِثَالِ أَوَامِرِهِ وَاجْتِنَابِ مَنَاهِيهِ",
                "vemtisâli evâmirihî vectinâbi menâhîh.",
                "emirlerine uymaya ve yasakladıklarından kaçınmaya muvaffak kıl."))),
        Kisim(KAPANIS, "Bekâ, mağfiret ve istikamet", listOf(
            p("اَللّٰهُمَّ ارْزُقْنَا الْبَقَاءَ بِكَ بَعْدَ الْفَنَاءِ فِيكَ عَلٰى قَدَمِ سَادَاتِنَا السَّالِكِينَ فِيهَا",
                "Allâhümmerzuknel bekâe bike ba'del fenâi fîke alâ kademi sâdâtines sâlikîne fîhâ.",
                "Allah'ım! Bu yolda yürüyen büyüklerimizin izinden, sende fani olduktan sonra seninle baki olmayı bize nasip et."),
            p("اَللّٰهُمَّ اغْفِرْ لَنَا خَطَايَانَا وَاجْلِبْنَا إِلٰى مَحَبَّتِكَ بِمَحَبَّةِ حَبِيبِكَ وَبِمَحَبَّةِ أَوْلِيَائِكَ",
                "Allâhümmağfir lenâ hatâyânâ vec'libnâ ilâ mahabbetike bi mahabbeti habîbike ve bi mahabbeti evliyâik,",
                "Allah'ım! Hatalarımızı bağışla. Sevgilinin sevgisiyle ve dostlarının sevgisiyle bizi kendi sevgine çek."),
            p("وَارْزُقْنَا التَّوْفِيقَ وَالْاِسْتِقَامَةَ عَلٰى دِينِكَ وَطَاعَتِكَ بِرَحْمَتِكَ يَا أَرْحَمَ الرَّاحِمِينَ",
                "verzuknet tevfîka vel istikâmete alâ dînike ve tâatike bi rahmetike yâ erhamer râhimîn.",
                "Dininde ve sana itaatte başarıyı ve dosdoğru durmayı bize nasip et. Rahmetinle, ey merhametlilerin en merhametlisi!"),
            p("آمِينَ وَالْحَمْدُ لِلّٰهِ رَبِّ الْعَالَمِينَ",
                "Âmîn, velhamdü lillâhi rabbil âlemîn.",
                "Âmin. Hamd, âlemlerin Rabbi Allah'a mahsustur."))),
    )

    /** Ezber için bölümler: her kısım bir bölüm (aynı sayfada uzun metin) */
    val PARCALAR: List<DuaEzber.Parca> by lazy {
        KISIMLAR.map { k -> DuaEzber.Parca(k.parcalar.joinToString(" ") { it.arapca }, k.parcalar.joinToString(" ") { it.okunus }, k.parcalar.joinToString(" ") { it.anlam }) }
    }

    /** Bölümün Türkçe okunuş kaydı (assets/hatme_ses/<sıra>.mp3, tools/hatme_ses/uret.py) */
    fun sesDosyasi(bolum: Int) = "hatme_ses/${bolum + 1}.mp3"

    /** Kütüphane maddeleri: her kısım bir kart (okunuş açıklama alanında) */
    fun maddeler(): List<Kutuphane.Madde> = KISIMLAR.map { k ->
        Kutuphane.Madde(
            bolum = k.bolum, baslik = k.baslik,
            metin = k.parcalar.joinToString(" ") { it.anlam },
            aciklama = k.parcalar.joinToString(" ") { it.okunus },
            kaynak = "",
            arapca = k.parcalar.joinToString(" ") { it.arapca },
        )
    }
}
