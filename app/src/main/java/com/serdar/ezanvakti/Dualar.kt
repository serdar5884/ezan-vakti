package com.serdar.ezanvakti

import java.time.LocalDate
import java.time.temporal.IsoFields

data class Dua(val baslik: String, val arapca: String, val okunus: String, val anlam: String, val kaynak: String)

object Dualar {
    const val INSTAGRAM = "https://www.instagram.com/kabulkapisi"

    val EZAN_DUASI = Dua("Ezan Duası",
        "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ وَالصَّلَاةِ الْقَائِمَةِ آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ",
        "Allâhümme Rabbe hâzihi'd-da'veti't-tâmmeti ve's-salâti'l-kâimeti, âti Muhammedeni'l-vesîlete ve'l-fadîlete, veb'ashü makâmen mahmûdeni'llezî vaadteh.",
        "Ey bu eksiksiz davetin ve kılınacak namazın Rabbi olan Allah'ım! Hz. Muhammed'e vesîleyi ve fazileti ver; onu vaat ettiğin Makâm-ı Mahmûd'a ulaştır.",
        "Buhârî, Ezân, 8")

    val liste = listOf(
        Dua("Dünya ve Âhiret İyiliği",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            "Rabbenâ âtinâ fi'd-dünyâ haseneten ve fi'l-âhirati haseneten ve kınâ azâbe'n-nâr.",
            "Rabbimiz! Bize dünyada da iyilik ver, âhirette de iyilik ver ve bizi ateş azabından koru.",
            "Bakara, 201"),
        Dua("İlim Duası",
            "رَبِّ زِدْنِي عِلْمًا",
            "Rabbi zidnî ilmâ.",
            "Rabbim! İlmimi artır.",
            "Tâhâ, 114"),
        Dua("Gönül Ferahlığı",
            "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي",
            "Rabbişrah lî sadrî ve yessir lî emrî.",
            "Rabbim! Göğsümü genişlet, işimi bana kolaylaştır.",
            "Tâhâ, 25-26"),
        Dua("Hidayette Sebat",
            "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِنْ لَدُنْكَ رَحْمَةً إِنَّكَ أَنْتَ الْوَهَّابُ",
            "Rabbenâ lâ tuziğ kulûbenâ ba'de iz hedeytenâ ve heb lenâ min ledünke rahmeh, inneke ente'l-vehhâb.",
            "Rabbimiz! Bizi doğru yola ilettikten sonra kalplerimizi kaydırma, bize katından rahmet bağışla. Şüphesiz sen çok bağışlayansın.",
            "Âl-i İmrân, 8"),
        Dua("Tövbe Duası",
            "رَبَّنَا ظَلَمْنَا أَنْفُسَنَا وَإِنْ لَمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ الْخَاسِرِينَ",
            "Rabbenâ zalemnâ enfüsenâ ve in lem tağfir lenâ ve terhamnâ lenekûnenne mine'l-hâsirîn.",
            "Rabbimiz! Kendimize zulmettik. Bizi bağışlamaz ve bize merhamet etmezsen mutlaka kaybedenlerden oluruz.",
            "A'râf, 23"),
        Dua("Yûnus Duası",
            "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ",
            "Lâ ilâhe illâ ente sübhâneke innî küntü mine'z-zâlimîn.",
            "Senden başka ilah yoktur. Seni tenzih ederim. Ben gerçekten zalimlerden oldum.",
            "Enbiyâ, 87"),
        Dua("Tevekkül",
            "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ",
            "Hasbünallâhü ve ni'me'l-vekîl.",
            "Allah bize yeter; O ne güzel vekildir.",
            "Âl-i İmrân, 173"),
        Dua("Aile ve Evlat",
            "رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ وَاجْعَلْنَا لِلْمُتَّقِينَ إِمَامًا",
            "Rabbenâ heb lenâ min ezvâcinâ ve zürriyyâtinâ kurrete a'yunin vec'alnâ li'l-müttakîne imâmâ.",
            "Rabbimiz! Eşlerimizi ve çocuklarımızı bize göz aydınlığı kıl ve bizi takva sahiplerine önder eyle.",
            "Furkân, 74"),
        Dua("Namaz Duası",
            "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِنْ ذُرِّيَّتِي رَبَّنَا وَتَقَبَّلْ دُعَاءِ",
            "Rabbic'alnî mukîme's-salâti ve min zürriyyetî, Rabbenâ ve tekabbel duâ.",
            "Rabbim! Beni ve neslimden gelecekleri namazı devamlı kılanlardan eyle. Rabbimiz, duamı kabul et.",
            "İbrâhîm, 40"),
        Dua("Anne Baba İçin",
            "رَبَّنَا اغْفِرْ لِي وَلِوَالِدَيَّ وَلِلْمُؤْمِنِينَ يَوْمَ يَقُومُ الْحِسَابُ",
            "Rabbenağfir lî ve li-vâlideyye ve li'l-mü'minîne yevme yekûmü'l-hisâb.",
            "Rabbimiz! Hesap gününde beni, anne babamı ve bütün müminleri bağışla.",
            "İbrâhîm, 41"),
        Dua("Anne Babaya Rahmet",
            "رَبِّ ارْحَمْهُمَا كَمَا رَبَّيَانِي صَغِيرًا",
            "Rabbirhamhümâ kemâ rabbeyânî sağîrâ.",
            "Rabbim! Onlar beni küçükken nasıl yetiştirdilerse sen de onlara öyle merhamet et.",
            "İsrâ, 24"),
        Dua("Kabul Duası",
            "رَبَّنَا تَقَبَّلْ مِنَّا إِنَّكَ أَنْتَ السَّمِيعُ الْعَلِيمُ",
            "Rabbenâ tekabbel minnâ inneke ente's-semîu'l-alîm.",
            "Rabbimiz! Bizden kabul buyur. Şüphesiz sen hakkıyla işiten ve bilensin.",
            "Bakara, 127"),
        Dua("Sabır Duası",
            "رَبَّنَا أَفْرِغْ عَلَيْنَا صَبْرًا وَثَبِّتْ أَقْدَامَنَا",
            "Rabbenâ efriğ aleynâ sabran ve sebbit akdâmenâ.",
            "Rabbimiz! Üzerimize sabır yağdır ve ayaklarımızı sabit kıl.",
            "Bakara, 250"),
        Dua("Şeytandan Korunma",
            "رَبِّ أَعُوذُ بِكَ مِنْ هَمَزَاتِ الشَّيَاطِينِ",
            "Rabbi eûzü bike min hemezâti'ş-şeyâtîn.",
            "Rabbim! Şeytanların vesveselerinden sana sığınırım.",
            "Mü'minûn, 97")
    )

    /** Sabah ve akşam ezkârı (sahih hadis kaynaklı) */
    val SABAH_AKSAM = listOf(
        Dua("Âyetü'l-Kürsî", "", "Allâhu lâ ilâhe illâ hüve'l-hayyü'l-kayyûm… (Bakara sûresi 255. ayetin tamamı)",
            "Sabah okuyan akşama, akşam okuyan sabaha kadar Allah'ın koruması altında olur.", "1 kez · Nesâî, es-Sünenü'l-kübrâ"),
        Dua("İhlâs, Felak ve Nâs", "", "Kul hüvallâhü ehad… · Kul eûzü bi rabbi'l-felak… · Kul eûzü bi rabbi'n-nâs…",
            "Sabah ve akşam üçer kez okuyana her şeye karşı yeter.", "3'er kez · Ebû Dâvûd, Edeb 101; Tirmizî, Daavât 117"),
        Dua("Zarardan Korunma", "", "Bismillâhillezî lâ yedurru ma'asmihî şey'ün fi'l-ardı ve lâ fi's-semâi ve hüve's-semîu'l-alîm.",
            "İsmiyle beraber yerde ve gökte hiçbir şeyin zarar veremeyeceği Allah'ın adıyla. O, her şeyi işiten ve bilendir.",
            "3 kez · Ebû Dâvûd, Edeb 101; Tirmizî, Daavât 13"),
        Dua("Rızâ Duası", "", "Radîtü billâhi rabben ve bi'l-İslâmi dînen ve bi Muhammedin nebiyyâ.",
            "Rab olarak Allah'tan, din olarak İslâm'dan, peygamber olarak Hz. Muhammed'den razı oldum.",
            "3 kez · Ebû Dâvûd, Edeb 101; Tirmizî, Daavât 12"),
        Dua("Tevekkül", "", "Hasbiyallâhu lâ ilâhe illâ hû, aleyhi tevekkeltü ve hüve rabbü'l-arşi'l-azîm.",
            "Allah bana yeter. O'ndan başka ilah yoktur. Ben yalnız O'na tevekkül ettim. O, yüce Arş'ın Rabbidir.",
            "7 kez · Ebû Dâvûd, Edeb 101 (Tevbe, 129)"),
        Dua("Tesbih", "", "Sübhânallâhi ve bi hamdihî.", "Allah'ı hamd ile tesbih ederim.", "100 kez · Müslim, Zikir 28"),
        Dua("Tevhid", "", "Lâ ilâhe illallâhu vahdehû lâ şerîke leh, lehü'l-mülkü ve lehü'l-hamdü ve hüve alâ külli şey'in kadîr.",
            "Allah'tan başka ilah yoktur; O tektir, ortağı yoktur. Mülk O'nundur, hamd O'nadır. O her şeye kadirdir.",
            "Günde 100 kez · Buhârî, Daavât 64; Müslim, Zikir 28"),
        Dua("Seyyidü'l-İstiğfâr", "",
            "Allâhümme ente rabbî lâ ilâhe illâ ente, halaktenî ve ene abdük, ve ene alâ ahdike ve va'dike mesteta'tü, eûzü bike min şerri mâ sana'tü, ebûü leke bi ni'metike aleyye ve ebûü bi zenbî, fağfirlî fe innehû lâ yağfiru'z-zünûbe illâ ente.",
            "Allah'ım! Sen benim Rabbimsin, Senden başka ilah yoktur. Beni Sen yarattın, ben Senin kulunum. Gücüm yettiğince Sana verdiğim söze ve ahdime bağlıyım. Yaptıklarımın şerrinden Sana sığınırım. Bana verdiğin nimetleri ve günahımı itiraf ederim. Beni bağışla; çünkü günahları ancak Sen bağışlarsın.",
            "1 kez · Buhârî, Daavât 2")
    )

    /** Günlük hayat duaları */
    val GUNLUK = listOf(
        Dua("Evden Çıkarken", "", "Bismillâhi tevekkeltü alallâh, lâ havle ve lâ kuvvete illâ billâh.",
            "Allah'ın adıyla çıkıyorum, Allah'a dayandım. Güç ve kuvvet ancak Allah'tandır.", "Ebû Dâvûd, Edeb 103; Tirmizî, Daavât 34"),
        Dua("Yemeğe Başlarken", "", "Bismillâh. (Başta unutulursa:) Bismillâhi evvelehû ve âhireh.",
            "Allah'ın adıyla. (Başında ve sonunda Allah'ın adıyla.)", "Ebû Dâvûd, Et'ime 15; Tirmizî, Et'ime 47"),
        Dua("Yemekten Sonra", "", "Elhamdülillâhillezî et'amenî hâzâ ve rezekanîhi min ğayri havlin minnî ve lâ kuvveh.",
            "Benim hiçbir gücüm ve kuvvetim olmadan bu yemeği bana yediren ve rızık olarak veren Allah'a hamdolsun.",
            "Ebû Dâvûd, Libâs 1; Tirmizî, Daavât 56"),
        Dua("Yolculuk Duası", "", "Sübhânellezî sahhara lenâ hâzâ ve mâ künnâ lehû mukrinîn. Ve innâ ilâ rabbinâ le munkalibûn.",
            "Bunu bizim hizmetimize veren Allah'ın şanı yücedir; yoksa biz buna güç yetiremezdik. Şüphesiz biz Rabbimize döneceğiz.",
            "Zuhruf, 13-14 · Müslim, Hac 425"),
        Dua("Hasta Ziyaretinde", "", "Lâ be'se, tahûrun inşâallah. · Es'elullâhe'l-azîm, rabbe'l-arşi'l-azîm, en yeşfiyek (7 kez).",
            "Geçmiş olsun, inşallah günahlarına kefaret olur. · Büyük Arş'ın Rabbi olan yüce Allah'tan sana şifa vermesini dilerim.",
            "Buhârî, Merdâ 10 · Ebû Dâvûd, Cenâiz 7; Tirmizî, Tıb 32"),
        Dua("Sıkıntı Anında", "", "Lâ ilâhe illâ ente sübhâneke innî küntü mine'z-zâlimîn.",
            "Senden başka ilah yoktur. Seni tenzih ederim. Gerçekten ben zalimlerden oldum.", "Enbiyâ, 87 (Hz. Yûnus'un duası)"),
        Dua("Mescide Girerken", "", "Allâhümme'ftah lî ebvâbe rahmetik.", "Allah'ım! Bana rahmet kapılarını aç.", "Müslim, Müsâfirîn 68"),
        Dua("Uyumadan Önce", "", "Bismike Allâhümme emûtü ve ahyâ.", "Allah'ım! Senin isminle ölür (uyur) ve dirilirim (uyanırım).", "Buhârî, Daavât 7"),
        Dua("Uyanınca", "", "Elhamdülillâhillezî ahyânâ ba'de mâ emâtenâ ve ileyhi'n-nüşûr.",
            "Bizi öldürdükten (uyuttuktan) sonra dirilten Allah'a hamdolsun. Dönüş O'nadır.", "Buhârî, Daavât 7")
    )

    fun gunun(t: LocalDate = LocalDate.now()) = liste[t.dayOfYear % liste.size]
    fun haftanin(t: LocalDate = LocalDate.now()) = liste[(t.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) * 5 + 3) % liste.size]

    /** Cuma gününün sünnetleri (Kabul Kapısı paylaşımından). */
    val CUMA_SUNNETLERI = listOf(
        "Gusül abdesti almak" to "Buhârî, Cum'a, 877",
        "Temiz elbise giyip güzel koku sürmek" to "Buhârî, Cum'a, 883",
        "Camiye erken gitmek" to "Buhârî, Cum'a, 929",
        "Hutbeyi sessizce dinlemek" to "Buhârî, Cum'a, 934",
        "Peygamberimize çokça salavat getirmek" to "Ebû Dâvûd, Salât, 1047",
        "Duanın kabul olduğu saati gözetmek" to "Buhârî, Cum'a, 935"
    )
}
