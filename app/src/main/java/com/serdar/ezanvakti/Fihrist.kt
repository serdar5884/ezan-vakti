package com.serdar.ezanvakti

/** Konu fihristi başlığı: başlık, sûre no, ayet no */
data class FihristBaslik(val baslik: String, val sure: Int, val ayet: Int)
data class FihristKonu(val ad: String, val ikon: String, val basliklar: List<FihristBaslik>)

/**
 * Kur'an konu fihristi (seçilmiş başlıklar). Her başlık, konunun geçtiği başlıca ayete götürür.
 * Kapsamlı bir fihrist değildir; yeni başlıklar buraya eklenerek genişletilebilir.
 */
object Fihrist {
    private fun b(baslik: String, sure: Int, ayet: Int) = FihristBaslik(baslik, sure, ayet)

    val KONULAR: List<FihristKonu> = listOf(
        FihristKonu("Ahlak", "🌹", listOf(
            b("Anne babaya iyilik", 17, 23), b("Doğruluk ve doğrularla beraber olmak", 9, 119), b("Sabır ve namazla yardım istemek", 2, 153),
            b("Kibirlenmemek, tevazu", 31, 18), b("Gıybet, tecessüs ve su-i zan", 49, 12), b("Alay etmemek, kötü lakap takmamak", 49, 11),
            b("Emanete riayet ve adalet", 4, 58), b("Ahde vefa", 17, 34), b("Affetmek ve bağışlamak", 24, 22),
            b("Öfkeyi yenmek", 3, 134), b("Güzel söz söylemek", 17, 53), b("İsraf etmemek", 7, 31),
            b("Kötülüğü iyilikle savmak", 41, 34), b("Yetim malı", 4, 10), b("Haberi doğrulamak", 49, 6)
        )),
        FihristKonu("İbadet", "🕌", listOf(
            b("Namazın vakitleri", 4, 103), b("Namaz vakitleri (gündüzün iki ucu)", 11, 114), b("Abdest ve teyemmüm", 5, 6),
            b("Namazda huşu", 23, 1), b("Kıble", 2, 144), b("Cuma namazı", 62, 9), b("Gece namazı (teheccüd)", 17, 79),
            b("Oruç", 2, 183), b("Ramazan ayı", 2, 185), b("Zekâtın verileceği yerler", 9, 60),
            b("Hac", 3, 97), b("Haccın ve umrenin tamamlanması", 2, 196), b("Dua ve duanın kabulü", 2, 186),
            b("Bana dua edin, kabul edeyim", 40, 60), b("Zikir ve kalplerin huzuru", 13, 28)
        )),
        FihristKonu("Allah", "الله", listOf(
            b("Tevhid: Allah birdir", 112, 1), b("Âyetü'l-Kürsî", 2, 255), b("Allah'ın rahmetinden ümit kesmemek", 39, 53),
            b("Allah kula şah damarından yakındır", 50, 16), b("Gaybın anahtarları Allah katındadır", 6, 59),
            b("Esmâ-i hüsnâ (en güzel isimler)", 7, 180), b("Haşr sûresindeki isimler", 59, 22), b("Nur ayeti", 24, 35),
            b("Allah'ın kulları sevmesi", 3, 31), b("Allah'ın her şeyi kuşatması", 57, 3)
        )),
        FihristKonu("Kur'an", "📖", listOf(
            b("Kadir gecesi indirilişi", 97, 1), b("Kur'an'ın korunması", 15, 9), b("Kur'an üzerinde düşünmek", 4, 82),
            b("Kur'an'ı tertil ile okumak", 73, 4), b("Kur'an şifa ve rahmettir", 17, 82), b("Kur'an okunurken dinlemek", 7, 204),
            b("Kur'an öğüt için kolaylaştırılmıştır", 54, 17), b("Kur'an'ın benzerini getirme meydan okuması", 2, 23),
            b("Okumaya ilk emir: \"Oku\"", 96, 1)
        )),
        FihristKonu("Peygamber", "🕋", listOf(
            b("Âlemlere rahmet olarak gönderilmesi", 21, 107), b("En güzel örnek", 33, 21), b("Son peygamber", 33, 40),
            b("Salavat", 33, 56), b("Yüce ahlakı", 68, 4), b("İsrâ yolculuğu", 17, 1),
            b("Peygambere itaat", 4, 80), b("Mü'minlere düşkünlüğü", 9, 128)
        )),
        FihristKonu("Peygamberler ve Kavimleri", "⛵", listOf(
            b("Hz. Nûh ve tufan", 11, 25), b("Hz. Hûd ve Âd kavmi", 7, 65), b("Hz. Sâlih ve Semûd kavmi", 7, 73),
            b("Hz. Lût ve kavmi", 7, 80), b("Hz. Şuayb ve Medyen", 7, 85), b("Hz. İbrâhim ve putlar", 21, 51),
            b("Hz. Yûsuf kıssası", 12, 4), b("Hz. Mûsâ'ya ilk vahiy", 20, 9), b("Hz. Mûsâ ve Firavun", 7, 103),
            b("Hz. Meryem ve Hz. Îsâ'nın doğumu", 19, 16), b("Hz. Yûnus'un duası", 21, 87), b("Hz. Eyyûb'un sabrı", 21, 83),
            b("Hz. Süleyman ve Sebe melikesi", 27, 20), b("Ashâb-ı Kehf", 18, 9), b("Lokman'ın oğluna öğütleri", 31, 12)
        )),
        FihristKonu("Aile Düzeni", "🏠", listOf(
            b("Eşler arasında sevgi ve merhamet", 30, 21), b("Tek nefisten yaratılış", 4, 1), b("Mehir", 4, 4),
            b("Evlenilmesi haram olanlar", 4, 23), b("Boşanma", 2, 229), b("İddet ve boşanma hükümleri", 65, 1),
            b("Miras", 4, 11), b("Çocuk emzirme", 2, 233), b("Çocukları öldürmemek", 17, 31),
            b("Örtünme", 24, 31), b("Aile için dua", 25, 74)
        )),
        FihristKonu("Toplum Düzeni", "⚖️", listOf(
            b("Adaleti ayakta tutmak", 4, 135), b("Adalet, ihsan ve akrabaya yardım", 16, 90), b("Faiz yasağı", 2, 275),
            b("Borcu yazmak", 2, 282), b("Ölçü ve tartıda hile", 83, 1), b("İçki ve kumar", 5, 90),
            b("Haksız yere mal yemek, rüşvet", 2, 188), b("İstişare", 42, 38), b("İyiliği emretmek", 3, 104),
            b("Mü'minler kardeştir", 49, 10), b("Bir insanı öldürmek", 5, 32), b("Dinde zorlama yoktur", 2, 256)
        )),
        FihristKonu("Mü'min, Kâfir, Münâfık", "🧎", listOf(
            b("Mü'minlerin özellikleri", 23, 1), b("Rahmân'ın kulları", 25, 63), b("Takva sahiplerinin özellikleri", 2, 2),
            b("Münafıklar", 2, 8), b("Münafıkların yalanı", 63, 1), b("İnkârcılar", 2, 6), b("Şirk affedilmez", 4, 48)
        )),
        FihristKonu("Kevnî (Kâinat)", "🌍", listOf(
            b("Göklerin ve yerin altı günde yaratılışı", 7, 54), b("Gök ve yer bitişikti", 21, 30), b("Göğün genişletilmesi", 51, 47),
            b("Gece ve gündüzde ibretler", 3, 190), b("İnsanın yaratılış evreleri", 23, 12), b("Dağlar birer kazık", 78, 7),
            b("Bal arısı", 16, 68), b("Yağmur ve bitkiler", 6, 99), b("Güneş ve ayın yörüngesi", 36, 38), b("Rüzgârlar ve bulutlar", 30, 48)
        )),
        FihristKonu("Ölüm ve Sonrası", "🌲", listOf(
            b("Her nefis ölümü tadacaktır", 3, 185), b("Berzah", 23, 100), b("Sûra üfürülmesi", 39, 68),
            b("Zerre kadar iyilik ve kötülük", 99, 7), b("Mizan (terazi)", 21, 47), b("Amel defteri", 17, 13),
            b("Şefaat", 20, 109), b("Cennet ve nimetleri", 56, 10), b("Cennetin ırmakları", 47, 15), b("Cehennem", 4, 56)
        )),
        FihristKonu("Kur'an'daki Dualar", "🤲", listOf(
            b("Rabbenâ âtinâ fi'd-dünyâ haseneten", 2, 201), b("Bakara sûresinin son ayetleri", 2, 285), b("Rabbenâ lâ tüzığ kulûbenâ", 3, 8),
            b("Rabbi'şrah lî sadrî", 20, 25), b("Rabbi zidnî ilmâ", 20, 114), b("Anne baba için dua", 17, 24),
            b("Rabbenağfirlî ve li-vâlideyye", 14, 41), b("Hz. Yûnus'un duası", 21, 87), b("Fâtiha", 1, 1)
        )),
        FihristKonu("Yer İsimleri", "🧭", listOf(
            b("Mekke (Bekke) ve Kâbe", 3, 96), b("Mescid-i Aksâ", 17, 1), b("Medine", 9, 101), b("Bedir", 3, 123),
            b("Huneyn", 9, 25), b("Arafat", 2, 198), b("Safâ ve Merve", 2, 158), b("Sebe", 34, 15),
            b("Mısır", 12, 21), b("Tûr-i Sînâ", 95, 2)
        ))
    )
}
