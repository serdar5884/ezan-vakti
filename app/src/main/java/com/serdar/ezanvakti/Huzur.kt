package com.serdar.ezanvakti

/** "Hâlime göre" ayet ve dualar, "Uyumadan önce" dinleme listesi. */
object Huzur {

    /** okunus boşsa yalnız meal/anlam gösterilir; ayet varsa Gâmidî ile dinlenebilir */
    data class Oge(val baslik: String, val metin: String, val okunus: String = "", val kaynak: String,
                   val sure: Int = 0, val ayetler: List<Int> = emptyList())

    data class Hal(val ikon: String, val ad: String, val oge: List<Oge>)

    val HALLER = listOf(
        Hal("🌧", "Üzgünüm", listOf(
            Oge("Rabbin seni bırakmadı", "Rabbin seni bırakmadı ve sana darılmadı. Rabbin sana mutlaka verecek ve sen razı olacaksın.", kaynak = "Duhâ Sûresi 3, 5", sure = 93, ayetler = listOf(3, 5)),
            Oge("Gevşemeyin, üzülmeyin", "Gevşemeyin, üzülmeyin. Eğer gerçekten iman ediyorsanız en üstün olan sizsiniz.", kaynak = "Âl-i İmrân 139", sure = 3, ayetler = listOf(139)),
            Oge("Hüzün ve kederden sığınma", "Allah'ım! Kaygıdan ve hüzünden, acizlikten ve tembellikten sana sığınırım.",
                "Allâhümme innî eûzü bike mine'l-hemmi ve'l-hazen, ve'l-aczi ve'l-kesel.", "Buhârî, Daavât 36"))),
        Hal("😟", "Endişeliyim", listOf(
            Oge("Kalpler huzuru bulur", "Bilin ki kalpler ancak Allah'ı anmakla huzur bulur.", kaynak = "Ra'd Sûresi 28", sure = 13, ayetler = listOf(28)),
            Oge("Allah bize yeter", "Allah bize yeter, O ne güzel vekildir.", "Hasbünallâhü ve ni'me'l-vekîl.", "Âl-i İmrân 173"),
            Oge("Tevekkül", "Kim Allah'a tevekkül ederse O, ona yeter.", kaynak = "Talâk Sûresi 3"))),
        Hal("⛰", "Sıkıntıdayım", listOf(
            Oge("Zorlukla beraber kolaylık", "Şüphesiz zorlukla beraber bir kolaylık vardır. Evet, zorlukla beraber bir kolaylık vardır.", kaynak = "İnşirâh Sûresi 5-6", sure = 94, ayetler = listOf(5, 6)),
            Oge("Hz. Yûnus'un duası", "Senden başka ilah yoktur. Seni her türlü eksiklikten tenzih ederim. Ben gerçekten zalimlerden oldum.",
                "Lâ ilâhe illâ ente sübhâneke innî küntü mine'z-zâlimîn.", "Enbiyâ Sûresi 87"),
            Oge("Sabır ve namaz", "Ey iman edenler! Sabır ve namazla yardım dileyin. Şüphesiz Allah sabredenlerle beraberdir.", kaynak = "Bakara 153", sure = 2, ayetler = listOf(153)))),
        Hal("🔥", "Öfkeliyim", listOf(
            Oge("Kötülüğü iyilikle sav", "İyilikle kötülük bir olmaz. Sen kötülüğü en güzel şekilde sav. O zaman aranızda düşmanlık bulunan kişi sıcak bir dost oluverir.", kaynak = "Fussilet 34", sure = 41, ayetler = listOf(34)),
            Oge("Öfke anında", "Peygamberimiz öfkelenen birine \"Kovulmuş şeytandan Allah'a sığınırım\" demesini tavsiye etmiştir.",
                "Eûzü billâhi mine'ş-şeytâni'r-racîm.", "Buhârî, Edeb 76"),
            Oge("Güçlü kimdir?", "Güçlü kişi, güreşte rakibini yenen değil; öfke anında kendine hâkim olandır.", kaynak = "Buhârî, Edeb 76"))),
        Hal("🤲", "Şükrediyorum", listOf(
            Oge("Şükür nimeti artırır", "Şükrederseniz elbette size nimetimi artırırım.", kaynak = "İbrâhîm 7", sure = 14, ayetler = listOf(7)),
            Oge("Hangi nimeti?", "O hâlde Rabbinizin hangi nimetlerini yalanlayabilirsiniz?", kaynak = "Rahmân 13", sure = 55, ayetler = listOf(13)),
            Oge("Şükür duası", "Allah'ım! Seni anmak, sana şükretmek ve sana güzelce kulluk etmek için bana yardım et.",
                "Allâhümme einnî alâ zikrike ve şükrike ve husni ibâdetik.", "Ebû Dâvûd, Vitir 26"))),
        Hal("🌙", "Yalnızım", listOf(
            Oge("Ben çok yakınım", "Kullarım sana beni sorarlarsa, şüphesiz ben çok yakınım. Bana dua ettiğinde dua edenin duasına cevap veririm.", kaynak = "Bakara 186"),
            Oge("Şah damarından yakın", "Biz insana şah damarından daha yakınız.", kaynak = "Kâf Sûresi 16"),
            Oge("Beni anın", "Beni anın ki ben de sizi anayım.", kaynak = "Bakara 152", sure = 2, ayetler = listOf(152)))),
        Hal("🩹", "Hastayım", listOf(
            Oge("Şifa veren O'dur", "Hastalandığımda bana şifa veren O'dur.", kaynak = "Şuarâ 80", sure = 26, ayetler = listOf(80)),
            Oge("Şifa duası", "Ey insanların Rabbi olan Allah'ım! Sıkıntıyı gider, şifa ver. Şifa veren ancak sensin. Hiç hastalık bırakmayan bir şifa ver.",
                "Allâhümme Rabbe'n-nâs, ezhibi'l-be's, işfi ente'ş-şâfî, lâ şifâe illâ şifâük, şifâen lâ yüğâdiru sekamâ.", "Buhârî, Merdâ 20"))),
        Hal("🧭", "Kararsızım", listOf(
            Oge("Karar verince tevekkül et", "Bir işe azmettiğin zaman artık Allah'a tevekkül et. Şüphesiz Allah tevekkül edenleri sever.", kaynak = "Âl-i İmrân 159"),
            Oge("İşimi kolaylaştır", "Rabbim! Gönlüme ferahlık ver, işimi bana kolaylaştır.", "Rabbi'şrah lî sadrî ve yessir lî emrî.", "Tâhâ 25-26", sure = 20, ayetler = listOf(25, 26)),
            Oge("İstihâre", "Hayırlı olanı seçmek için iki rekât namaz kılıp istihâre duası okumak sünnettir.", kaynak = "Buhârî, Teheccüd 25"))),
        Hal("🕊", "Affedilmek istiyorum", listOf(
            Oge("Ümidinizi kesmeyin", "Ey kendilerinin aleyhine aşırı giden kullarım! Allah'ın rahmetinden ümidinizi kesmeyin. Allah bütün günahları bağışlar.", kaynak = "Zümer 53"),
            Oge("Kadir gecesi duası", "Allah'ım! Sen affedicisin, affetmeyi seversin; beni affet.",
                "Allâhümme inneke afüvvün tuhibbü'l-afve fa'fu annî.", "Tirmizî, Daavât 84"),
            Oge("Seyyidü'l-istiğfâr", "Allah'ım! Sen benim Rabbimsin. Senden başka ilah yoktur. Beni sen yarattın, ben senin kulunum… Günahlarımı bağışla; çünkü günahları ancak sen bağışlarsın.",
                "Allâhümme ente Rabbî, lâ ilâhe illâ ente, halaktenî ve ene abdük… fağfirlî fe innehû lâ yağfiru'z-zünûbe illâ ente.", "Buhârî, Daavât 2")))
    )

    /** Uyumadan önce okunması tavsiye edilen sûre ve ayetler (Gâmidî) */
    data class Uyku(val ad: String, val aciklama: String, val sure: Int, val ayetler: List<Int>)
    val UYKU = listOf(
        Uyku("Âyetü'l-Kürsî", "Yatarken okuyana sabaha kadar Allah tarafından bir koruyucu bulunur (Buhârî).", 2, listOf(255)),
        Uyku("Bakara Sûresi'nin son iki ayeti", "Geceleyin okuyana yeter (Buhârî, Müslim).", 2, listOf(285, 286)),
        Uyku("İhlâs Sûresi", "Peygamberimiz her gece yatarken İhlâs, Felak ve Nâs'ı okurdu.", 112, (1..4).toList()),
        Uyku("Felak Sûresi", "", 113, (1..5).toList()),
        Uyku("Nâs Sûresi", "", 114, (1..6).toList()),
        Uyku("Mülk Sûresi", "Peygamberimiz Mülk Sûresi'ni okumadan uyumazdı (Tirmizî).", 67, (1..30).toList()),
        Uyku("Secde Sûresi", "Peygamberimiz Secde ve Mülk sûrelerini okumadan uyumazdı (Tirmizî).", 32, (1..30).toList())
    )
}
