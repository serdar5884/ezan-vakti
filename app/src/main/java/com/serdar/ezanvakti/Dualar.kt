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
