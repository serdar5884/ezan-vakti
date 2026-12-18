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
        // Zamm-ı sûreler: Arapça ve meal uygulamadaki Diyanet Kur'an verisinden (assets/diyanet_kuran.txt, meal_diyanet.txt)
        "duha" to Dua("Duhâ Sûresi",
            "وَالضُّحٰىۙ ۝ وَالَّيْلِ اِذَا سَجٰىۙ ۝ مَا وَدَّعَكَ رَبُّكَ وَمَا قَلٰىؕ ۝ وَلَلْاٰخِرَةُ خَيْرٌ لَكَ مِنَ الْاُو𐻿لٰىؕ ۝ وَلَسَوْفَ يُعْطٖيكَ رَبُّكَ فَتَرْضٰىؕ ۝ اَلَمْ يَجِدْكَ يَتٖيمًا فَاٰوٰىࣕ ۝ وَوَجَدَكَ ضَٓالًّا فَهَدٰىࣕ ۝ وَوَجَدَكَ عَٓائِلًا فَاَغْنٰىؕ ۝ فَاَمَّا الْيَتٖيمَ فَلَا تَقْهَرْؕ ۝ وَاَمَّا السَّٓائِلَ فَلَا تَنْهَرْؕ ۝ وَاَمَّا بِنِعْمَةِ رَبِّكَ فَحَدِّثْ",
            "Ved-duhâ. Vel-leyli izâ secâ. Mâ veddeake rabbüke ve mâ kalâ. Ve lel-âhiratü hayrun leke minel-ûlâ. Ve le-sevfe yu'tîke rabbüke fe-terdâ. E lem yecidke yetîmen fe-âvâ. Ve vecedeke dâllen fe-hedâ. Ve vecedeke âilen fe-ağnâ. Fe-emmel-yetîme fe-lâ takhar. Ve emmes-sâile fe-lâ tenher. Ve emmâ bi-ni'meti rabbike fe-haddis.",
            "Kuşluk vaktine and olsun. Sükun erdiği zaman geceye and olsun ki. Rabbin seni ne bıraktı ve ne de sana darıldı. Doğrusu ahiret senin için dünyadan daha hayırlıdır. Rabbin şüphesiz sana verecek ve sen de hoşnut olacaksın. Seni öksüz bulup da barındırmadı mı. Seni şaşırmış bulup, doğru yola eriştirmedi mi. Seni fakir bulup zenginleştirmedi mi. Öyleyse sakın öksüze kötü muamele etme. Ve sakın bir şey isteyeni azarlama. Yalnızca Rabbinin nimetini anlat."),
        "insirah" to Dua("İnşirâh Sûresi",
            "اَلَمْ نَشْرَحْ لَكَ صَدْرَكَۙ ۝ وَوَضَعْنَا عَنْكَ وِزْرَكَۙ ۝ اَلَّذٖيٓ اَنْقَضَ ظَهْرَكَۙ ۝ وَرَفَعْنَا لَكَ ذِكْرَكَؕ ۝ فَاِنَّ مَعَ الْعُسْرِ يُسْرًاۙ ۝ اِنَّ مَعَ الْعُسْرِ يُسْرًاؕ ۝ فَاِذَا فَرَغْتَ فَانْصَبْۙ ۝ وَاِلٰى رَبِّكَ فَارْغَبْ",
            "E lem neşrah leke sadrek. Ve vada'nâ anke vizrek. Ellezî enkada zahrek. Ve refa'nâ leke zikrek. Fe-inne meal-usri yüsrâ. İnne meal-usri yüsrâ. Fe-izâ ferağte fensab. Ve ilâ rabbike ferğab.",
            "Senin gönlünü açmadık mı. Belini büken yükünü üzerinden almadık mı. Senin şanını yükseltmedik mi. Elbette güçlükle beraber şüphesiz bir kolaylık vardır. Gerçekten, güçlükle beraber bir kolaylık vardır. Öyleyse, bir işi bitirince diğerine giriş. Ve ümit edeceğini yalnız Rabbinden iste."),
        "tin" to Dua("Tîn Sûresi",
            "وَالتّٖينِ وَالزَّيْتُونِۙ ۝ وَطُورِ سٖينٖينَۙ ۝ وَهٰذَا الْبَلَدِ الْاَمٖينِۙ ۝ لَقَدْ خَلَقْنَا الْاِنْسَانَ فٖيٓ اَحْسَنِ تَقْوٖيمٍؗ ۝ ثُمَّ رَدَدْنَاهُ اَسْفَلَ سَافِلٖينَۙ ۝ اِلَّا الَّذٖينَ اٰمَنُوا وَعَمِلُوا الصَّالِحَاتِ فَلَهُمْ اَجْرٌ غَيْرُ مَمْنُونٍؕ ۝ فَمَا يُكَذِّبُكَ بَعْدُ بِالدّٖينِؕ ۝ اَلَيْسَ اللّٰهُ بِاَحْكَمِ الْحَاكِمٖينَ",
            "Vet-tîni vez-zeytûn. Ve tûri sînîn. Ve hâzel-beledil-emîn. Lekad halaknel-insâne fî ahseni takvîm. Sümme radednâhü esfele sâfilîn. İllellezîne âmenû ve amilüs-sâlihâti fe-lehüm ecrun ğayru memnûn. Fe-mâ yükezzibüke ba'dü bid-dîn. E leysallâhü bi-ahkemil-hâkimîn.",
            "İncir ve zeytine and olsun. And olsun Sina dağına. And olsun bu güvenli Mekke şehrine ki. Biz insanı en güzel şekilde yarattık. Sonra onu aşağıların en aşağısı kıldık. Yalnız, inanıp yararlı iş işleyenler bunun dışındadır. Onlara kesintisiz ecir vardır. Öyleyken, sana dini yalan saydırtan nedir. Allah, hükmedenlerin en iyi hükmedeni değil midir."),
        "kadr" to Dua("Kadr Sûresi",
            "اِنَّٓا اَنْزَلْنَاهُ فٖي لَيْلَةِ الْقَدْرِۚ ۝ وَمَٓا اَدْرٰىكَ مَا لَيْلَةُ الْقَدْرِؕ ۝ لَيْلَةُ الْقَدْرِ خَيْرٌ مِنْ اَلْفِ شَهْرٍؕ ۝ تَنَزَّلُ الْمَلٰٓئِكَةُ وَالرُّوحُ فٖيهَا بِاِذْنِ رَبِّهِمْۚ مِنْ كُلِّ اَمْرٍۙۛ ۝ سَلَامٌࣞۛ هِيَ حَتّٰى مَطْلَعِ الْفَجْرِ",
            "İnnâ enzelnâhü fî leyletil-kadr. Ve mâ edrâke mâ leyletül-kadr. Leyletül-kadri hayrun min elfi şehr. Tenezzelül-melâiketü ver-rûhu fîhâ bi-izni rabbihim min külli emr. Selâmün hiye hattâ matla'il-fecr.",
            "Doğrusu, Biz, Kuran'ı kadir gecesinde indirmişizdir. Kadir gecesinin ne olduğunu sen bilir misin. Kadir gecesi bin aydan hayırlıdır. Melekler ve Cebrail o gecede Rablerinin izniyle her türlü iş için inerler. O gece, tan yerinin ağarmasına kadar bir esenliktir."),
        "zilzal" to Dua("Zilzâl Sûresi",
            "اِذَا زُلْزِلَتِ الْاَرْضُ زِلْزَالَهَاۙ ۝ وَاَخْرَجَتِ الْاَرْضُ اَثْقَالَهَاۙ ۝ وَقَالَ الْاِنْسَانُ مَا لَهَاۚ ۝ يَوْمَئِذٍ تُحَدِّثُ اَخْبَارَهَاۙ ۝ بِاَنَّ رَبَّكَ اَوْحٰى لَهَاؕ ۝ يَوْمَئِذٍ يَصْدُرُ النَّاسُ اَشْتَاتًا لِيُرَوْا اَعْمَالَهُمْؕ ۝ فَمَنْ يَعْمَلْ مِثْقَالَ ذَرَّةٍ خَيْرًا يَرَهُؕ ۝ وَمَنْ يَعْمَلْ مِثْقَالَ ذَرَّةٍ شَرًّا يَرَهُ",
            "İzâ zülziletil-ardu zilzâlehâ. Ve ahracetil-ardu eskâlehâ. Ve kâlel-insânü mâ lehâ. Yevmeizin tühaddisü ahbârehâ. Bi-enne rabbeke evhâ lehâ. Yevmeizin yasdürün-nâsü eştâten li-yürav a'mâlehüm. Fe-men ya'mel miskâle zerratin hayran yerah. Ve men ya'mel miskâle zerratin şerran yerah.",
            "Yer dehşetle sarsıldıkça sarsıldığı, yeryüzü ağırlıklarını dışarıya çıkardığı ve insanın: \"Buna ne oluyor?\" dediği zaman. İşte o gün, yer, Rabbinin ona vahyetmesiyle kendi haberlerini anlatır. O gün insanlar işlerinin kendilerine gösterilmesi için bölük bölük dönerler. Kim zerre kadar iyilik yapmışsa onu görür. Kim de zerre kadar kötülük yapmışsa onu görür."),
        "adiyat" to Dua("Âdiyât Sûresi",
            "وَالْعَادِيَاتِ ضَبْحًاۙ ۝ فَالْمُورِيَاتِ قَدْحًاۙ ۝ فَالْمُغٖيرَاتِ صُبْحًاۙ ۝ فَاَثَرْنَ بِهٖ نَقْعًاۙ ۝ فَوَسَطْنَ بِهٖ جَمْعًاۙ ۝ اِنَّ الْاِنْسَانَ لِرَبِّهٖ لَكَنُودٌۚ ۝ وَاِنَّهُ عَلٰى ذٰلِكَ لَشَهٖيدٌۚ ۝ وَاِنَّهُ لِحُبِّ الْخَيْرِ لَشَدٖيدٌؕ ۝ اَفَلَا يَعْلَمُ اِذَا بُعْثِرَ مَا فِي الْقُبُورِۙ ۝ وَحُصِّلَ مَا فِي الصُّدُورِۙ ۝ اِنَّ رَبَّهُمْ بِهِمْ يَوْمَئِذٍ لَخَبٖيرٌ",
            "Vel-âdiyâti dabhâ. Fel-mûriyâti kadhâ. Fel-muğîrâti subhâ. Fe-eserne bihî nak'â. Fe-vasatne bihî cem'â. İnnel-insâne li-rabbihî le-kenûd. Ve innehû alâ zâlike le-şehîd. Ve innehû li-hubbil-hayri le-şedîd. E fe-lâ ya'lemü izâ bu'sira mâ fil-kubûr. Ve hussıle mâ fis-sudûr. İnne rabbehüm bihim yevmeizin le-habîr.",
            "And olsun Allah yolunda koştukça koşanlara. And olsun kıvılcımlar saçanlara. Sabah sabah akına çıkanlara. Ve tozu dumana katanlara. Düşman topluluğunun içine dalanlara ki. İnsan gerçekten Rabbine karşı pek nankördür. Doğrusu kendisi de bunların hepsine şahittir. Gerçekten mala da pek düşkündür. İnsan, kabirlerde bulunanların çıkarılacağı ve kalblerde olanların ortaya konulacağı bir zamanın geleceğini bilmez mi. Doğrusu Rableri o gün onların her şeyinden haberdardır."),
        "karia" to Dua("Kâria Sûresi",
            "اَلْقَارِعَةُۙ ۝ مَا الْقَارِعَةُۚ ۝ وَمَٓا اَدْرٰىكَ مَا الْقَارِعَةُؕ ۝ يَوْمَ يَكُونُ النَّاسُ كَالْفَرَاشِ الْمَبْثُوثِۙ ۝ وَتَكُونُ الْجِبَالُ كَالْعِهْنِ الْمَنْفُوشِؕ ۝ فَاَمَّا مَنْ ثَقُلَتْ مَوَازٖينُهُۙ ۝ فَهُوَ فٖي عٖيشَةٍ رَاضِيَةٍؕ ۝ وَاَمَّا مَنْ خَفَّتْ مَوَازٖينُهُۙ ۝ فَاُمُّهُ هَاوِيَةٌؕ ۝ وَمَٓا اَدْرٰىكَ مَا هِيَهْؕ ۝ نَارٌ حَامِيَةٌ",
            "El-kâria. Mel-kâria. Ve mâ edrâke mel-kâria. Yevme yekûnün-nâsü kel-ferâşil-mebsûs. Ve tekûnül-cibâlü kel-ıhnil-menfûş. Fe-emmâ men sekulet mevâzînüh. Fe-hüve fî îşetin râdıyeh. Ve emmâ men haffet mevâzînüh. Fe-ümmühû hâviyeh. Ve mâ edrâke mâ hiyeh. Nârun hâmiyeh.",
            "Gürültü koparacak olan. Nedir o gürültü koparacak olan. O gürültü koparacak olanın ne olduğunu sen bilir misin. O gün insanlar, ateş etrafında çırpınıp dökülen pervaneye dönecekler. Dağlar, atılmış renkli yüne benzeyecekler. Ama tartıları ağır gelen kimse hoş bir hayat içinde olacaktır. Tartıları hafif gelenler ise. Onların yeri bir çukurdur. O çukurun ne olduğunu sen bilir misin. O, kızgın bir ateştir."),
        "tekasur" to Dua("Tekâsür Sûresi",
            "اَلْهٰىكُمُ التَّكَاثُرُۙ ۝ حَتّٰى زُرْتُمُ الْمَقَابِرَؕ ۝ كَلَّا سَوْفَ تَعْلَمُونَۙ ۝ ثُمَّ كَلَّا سَوْفَ تَعْلَمُونَؕ ۝ كَلَّا لَوْ تَعْلَمُونَ عِلْمَ الْيَقٖينِؕ ۝ لَتَرَوُنَّ الْجَحٖيمَۙ ۝ ثُمَّ لَتَرَوُنَّهَا عَيْنَ الْيَقٖينِۙ ۝ ثُمَّ لَتُسْـَٔلُنَّ يَوْمَئِذٍ عَنِ النَّعٖيمِ",
            "Elhâkümüt-tekâsür. Hattâ zürtümül-makâbir. Kellâ sevfe ta'lemûn. Sümme kellâ sevfe ta'lemûn. Kellâ lev ta'lemûne ılmel-yakîn. Le-teravünnel-cahîm. Sümme le-teravünnehâ aynel-yakîn. Sümme le-tüs'elünne yevmeizin anin-naîm.",
            "Çoğunluk olmak iddianız sizi o kadar meşgul etti ki, mezarları ziyaretle oradakileri de sayacak kadar oldunuz. Hayır; öyle olmayın; yakında bileceksiniz. Hayır; gözünüzü açın; yakında bileceksiniz. Dikkat edin, şayet yaptığınızın sonucunu kesin olarak bir bilseniz. And olsun ki, cehennemi göreceksiniz. And olsun ki, onu gözünüzle kesin olarak göreceksiniz. Sonra o gün, size verilmiş olan her nimetten sorguya çekileceksiniz."),
        "humeze" to Dua("Hümeze Sûresi",
            "وَيْلٌ لِكُلِّ هُمَزَةٍ لُمَزَةٍۙ ۝ اَلَّذٖي جَمَعَ مَالًا وَعَدَّدَهُۙ ۝ يَحْسَبُ اَنَّ مَالَهُٓ اَخْلَدَهُۚ ۝ كَلَّا لَيُنْبَذَنَّ فِي الْحُطَمَةِؗ ۝ وَمَٓا اَدْرٰىكَ مَا الْحُطَمَةُؕ ۝ نَارُ اللّٰهِ الْمُوقَدَةُۙ ۝ اَلَّتٖي تَطَّلِعُ عَلَى الْاَفْــِٔدَةِؕ ۝ اِنَّهَا عَلَيْهِمْ مُؤْصَدَةٌۙ ۝ فٖي عَمَدٍ مُمَدَّدَةٍ",
            "Veylün li-külli hümezetin lümezeh. Ellezî cemea mâlen ve addedeh. Yahsebü enne mâlehû ahledeh. Kellâ le-yünbezenne fil-hutameh. Ve mâ edrâke mel-hutameh. Nârullâhil-mûkadeh. Elletî tettali'u alel-ef'ideh. İnnehâ aleyhim mü'sadeh. Fî amedin mümeddedeh.",
            "Mal toplayarak onu tekrar tekrar sayan, diliyle çekiştirip alay eden kimsenin vay haline. Malının kendisini ölümsüz kılacağını sanır. Hayır; o, and olsun ki, Hutame'ye atılacaktır. Hutame'nin ne olduğunu sen bilir misin. O, yüreklere çökecek olan, Allah'ın tutuşturulmuş ateşidir. Onlar, uzun sütunlar arasında, her yönden o ateşle kapatılmışlardır."),
        "fil" to Dua("Fîl Sûresi",
            "اَلَمْ تَرَ كَيْفَ فَعَلَ رَبُّكَ بِاَصْحَابِ الْفٖيلِؕ ۝ اَلَمْ يَجْعَلْ كَيْدَهُمْ فٖي تَضْلٖيلٍۙ ۝ وَاَرْسَلَ عَلَيْهِمْ طَيْرًا اَبَابٖيلَۙ ۝ تَرْمٖيهِمْ بِحِجَارَةٍ مِنْ سِجّٖيلٍࣕۙ ۝ فَجَعَلَهُمْ كَعَصْفٍ مَاْكُولٍ",
            "E lem tera keyfe feale rabbüke bi-ashâbil-fîl. E lem yec'al keydehüm fî tadlîl. Ve ersele aleyhim tayran ebâbîl. Termîhim bi-hıcâratin min siccîl. Fe-cealehüm ke-asfin me'kûl.",
            "Fil sahiplerine Rabbinin ne ettiğini görmedin mi. Onların düzenlerini boşa çıkarmadı mı. Onların üzerine, sert taşlar atan sürülerle kuşlar gönderdi. Sonunda onları, yenilmiş ekin gibi yaptı."),
        "kureys" to Dua("Kureyş Sûresi",
            "لِاٖيلَافِ قُرَيْشٍۙ ۝ اٖيلَافِهِمْ رِحْلَةَ الشِّتَٓاءِ وَالصَّيْفِۚ ۝ فَلْيَعْبُدُوا رَبَّ هٰذَا الْبَيْتِۙ ۝ اَلَّذٖيٓ اَطْعَمَهُمْ مِنْ جُوعٍ وَاٰمَنَهُمْ مِنْ خَوْفٍ",
            "Li-îlâfi kureyş. Îlâfihim rıhleteş-şitâi ves-sayf. Fel-ya'büdû rabbe hâzel-beyt. Ellezî at'amehüm min cûin ve âmenehüm min havf.",
            "Kureyş kabilesinin yaz ve kış yolculuklarında uzlaşması ve anlaşması sağlanmıştır. Öyleyse kendilerini açken doyuran ve korku içindeyken güven veren bu Ev'in (Kabe'nin) Rabbine kulluk etsinler."),
        "maun" to Dua("Mâûn Sûresi",
            "اَرَاَيْتَ الَّذٖي يُكَذِّبُ بِالدّٖينِؕ ۝ فَذٰلِكَ الَّذٖي يَدُعُّ الْيَتٖيمَۙ ۝ وَلَا يَحُضُّ عَلٰى طَعَامِ الْمِسْكٖينِؕ ۝ فَوَيْلٌ لِلْمُصَلّٖينَۙ ۝ اَلَّذٖينَ هُمْ عَنْ صَلَاتِهِمْ سَاهُونَۙ ۝ اَلَّذٖينَ هُمْ يُرَٓاؤُ𐻿نَۙ ۝ وَيَمْنَعُونَ الْمَاعُونَ",
            "E raeytellezî yükezzibü bid-dîn. Fe-zâlikellezî yedu'ul-yetîm. Ve lâ yehuddu alâ taâmil-miskîn. Fe-veylün lil-musallîn. Ellezîne hüm an salâtihim sâhûn. Ellezîne hüm yürâûn. Ve yemneûnel-mâûn.",
            "Dini yalan sayanı gördün mü. Öksüzü kakıştıran, yoksulu doyurmaya yanaşmayan kimse işte odur. Vay o namaz kılanların haline ki. Onlar kıldıkları namazdan gafildirler. Onlar gösteriş yaparlar. Onlar basit şeyleri dahi vermezler."),
        "kafirun" to Dua("Kâfirûn Sûresi",
            "قُلْ يَٓا اَيُّهَا الْكَافِرُونَۙ ۝ لَٓا اَعْبُدُ مَا تَعْبُدُونَۙ ۝ وَلَٓا اَنْتُمْ عَابِدُونَ مَٓا اَعْبُدُۚ ۝ وَلَٓا اَنَا𐻾 عَابِدٌ مَا عَبَدْتُمْۙ ۝ وَلَٓا اَنْتُمْ عَابِدُونَ مَٓا اَعْبُدُؕ ۝ لَكُمْ دٖينُكُمْ وَلِيَ دٖينِ",
            "Kul yâ eyyühel-kâfirûn. Lâ a'büdü mâ ta'büdûn. Ve lâ entüm âbidûne mâ a'büd. Ve lâ ene âbidün mâ abedtüm. Ve lâ entüm âbidûne mâ a'büd. Leküm dînüküm ve liye dîn.",
            "De ki: \"Ey inkarcılar. Ben sizin taptıklarınıza tapmam. Benim taptığıma da sizler tapmazsınız. Ben de sizin taptığınıza tapacak değilim. Benim taptığıma da sizler tapmıyorsunuz. Sizin dininiz size, benim dinim banadır."),
        "nasr" to Dua("Nasr Sûresi",
            "اِذَا جَٓاءَ نَصْرُ اللّٰهِ وَالْفَتْحُۙ ۝ وَرَاَيْتَ النَّاسَ يَدْخُلُونَ فٖي دٖينِ اللّٰهِ اَفْوَاجًاۙ ۝ فَسَبِّحْ بِحَمْدِ رَبِّكَ وَاسْتَغْفِرْهُؕ اِنَّهُ كَانَ تَوَّابًا",
            "İzâ câe nasrullâhi vel-feth. Ve raeyten-nâse yedhulûne fî dînillâhi efvâcâ. Fe-sebbih bi-hamdi rabbike vestağfirh, innehû kâne tevvâbâ.",
            "Allah'ın yardımı ve zafer günü gelip, insanların Allah'ın dinine akın akın girdiklerini görünce, Rabbini överek tesbih et; O'ndan bağışlama dile, çünkü O, tevbeleri daima kabul edendir."),
        "tebbet" to Dua("Tebbet (Mesed) Sûresi",
            "تَبَّتْ يَدَٓا اَبٖي لَهَبٍ وَتَبَّؕ ۝ مَٓا اَغْنٰى عَنْهُ مَالُهُ وَمَا كَسَبَؕ ۝ سَيَصْلٰى نَارًا ذَاتَ لَهَبٍۚ ۝ وَامْرَاَتُهُؕ حَمَّالَةَ الْحَطَبِۚ ۝ فٖي جٖيدِهَا حَبْلٌ مِنْ مَسَدٍ",
            "Tebbet yedâ ebî lehebin ve tebb. Mâ ağnâ anhü mâlühû ve mâ keseb. Se-yaslâ nâran zâte leheb. Vemraetühû hammâletel-hatab. Fî cîdihâ hablün min mesed.",
            "Ebu Leheb'in elleri kurusun; kurudu da. Malı ve kazandığı kendisine fayda vermedi. Alevli ateşe yaslanacaktır. Karısı da, boynunda bir ip olduğu halde ona odun taşıyacaktır."),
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
        "nas" to (1..6).map { 114 to it },
        "duha" to (1..11).map { 93 to it },
        "insirah" to (1..8).map { 94 to it },
        "tin" to (1..8).map { 95 to it },
        "kadr" to (1..5).map { 97 to it },
        "zilzal" to (1..8).map { 99 to it },
        "adiyat" to (1..11).map { 100 to it },
        "karia" to (1..11).map { 101 to it },
        "tekasur" to (1..8).map { 102 to it },
        "humeze" to (1..9).map { 104 to it },
        "fil" to (1..5).map { 105 to it },
        "kureys" to (1..4).map { 106 to it },
        "maun" to (1..7).map { 107 to it },
        "kafirun" to (1..6).map { 109 to it },
        "nasr" to (1..3).map { 110 to it },
        "tebbet" to (1..5).map { 111 to it }
    )

    /** Sûreler besmeleyle başlar: Kur'an'dan okunanlarda (Fâtiha dahil) metnin ve sesin başına besmele eklenir.
     *  Diyanet metninden alınan zamm-ı sûrelerde besmele de Diyanet yazımıyla (assets/diyanet_kuran.txt 1|1). */
    private val DIYANET_YAZIMI = setOf("duha", "insirah", "tin", "kadr", "zilzal", "adiyat", "karia", "tekasur", "humeze",
        "fil", "kureys", "maun", "kafirun", "nasr", "tebbet")
    private const val BESMELE_DIYANET = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحٖيمِ"
    fun besmeleli(anahtar: String): Dua? {
        val d = DUALAR[anahtar] ?: return null
        if (anahtar == "besmele" || !AYETLER.containsKey(anahtar)) return d
        val b = DUALAR.getValue("besmele")
        val ar = if (anahtar in DIYANET_YAZIMI) BESMELE_DIYANET else b.arapca
        return d.copy(arapca = ar + "\n" + d.arapca, okunus = b.okunus + "\n" + d.okunus, anlam = b.anlam + "\n" + d.anlam)
    }
    /** Hafız sesi: sûre besmeleyle başlamıyorsa (Fâtiha'nın 1. âyeti zaten besmele) önce besmele çalınır */
    fun sesSirasi(anahtar: String): List<Pair<Int, Int>>? {
        val l = AYETLER[anahtar] ?: return null
        return if (anahtar == "besmele" || l.firstOrNull() == (1 to 1)) l else listOf(1 to 1) + l
    }

    /** "Namaz Sûreleri ve Duaları" listesinin grupları ve sırası */
    data class SureGrubu(val ad: String, val anahtarlar: List<String>)
    val SURE_GRUPLARI = listOf(
        SureGrubu("Namaza başlarken", listOf("subhaneke", "euzu")),
        SureGrubu("Her rekâtta", listOf("fatiha")),
        SureGrubu("Zamm-ı sûre", listOf("duha", "insirah", "tin", "kadr", "zilzal", "adiyat", "karia", "tekasur", "asr", "humeze",
            "fil", "kureys", "maun", "kevser", "kafirun", "nasr", "tebbet", "ihlas", "felak", "nas")),
        SureGrubu("Namaz duaları", listOf("ruku", "kavme", "secde", "tahiyyat", "salli", "barik", "rabbena", "kunut", "selam"))
    )
    val SURE_SIRASI = SURE_GRUPLARI.flatMap { it.anahtarlar }

    /** Listede adın altında görünen kısa açıklama */
    fun sureAlt(anahtar: String): String {
        val d = DUALAR[anahtar] ?: return ""
        val ayet = AYETLER[anahtar]?.size
        return when {
            anahtar == "subhaneke" -> "İlk rekâtın başında"
            anahtar == "euzu" -> "Fâtiha'dan önce"
            anahtar == "fatiha" -> "Her rekâtın kıyamında · $ayet âyet"
            ayet != null -> "Fâtiha'dan sonra · $ayet âyet"
            else -> d.okunus.take(42) + if (d.okunus.length > 42) "…" else ""
        }
    }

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
