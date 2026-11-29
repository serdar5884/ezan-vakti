package com.serdar.ezanvakti

import java.time.LocalDate

data class Hadis(val metin: String, val kaynak: String, val konu: String)

/** Günün hadisi: kaynağı belirtilmiş, bilinen hadislerden seçki. */
object Hadisler {
    val LISTE = listOf(
        Hadis("Ameller ancak niyetlere göredir. Herkese niyet ettiği şey vardır.", "Buhârî, Bed'ü'l-vahy 1; Müslim, İmâre 155", "Niyet"),
        Hadis("Kolaylaştırınız, zorlaştırmayınız; müjdeleyiniz, nefret ettirmeyiniz.", "Buhârî, İlim 11; Müslim, Cihâd 8", "Kolaylık"),
        Hadis("Sizin en hayırlınız Kur'an'ı öğrenen ve öğretendir.", "Buhârî, Fezâilü'l-Kur'ân 21", "Kur'an"),
        Hadis("Müslüman, Müslümanların dilinden ve elinden emin olduğu kimsedir.", "Buhârî, Îmân 4; Müslim, Îmân 64", "Ahlâk"),
        Hadis("Sizden biriniz kendisi için istediğini kardeşi için de istemedikçe gerçek anlamda iman etmiş olmaz.", "Buhârî, Îmân 7; Müslim, Îmân 71", "Kardeşlik"),
        Hadis("Allah'a ve ahiret gününe iman eden ya hayır söylesin ya da sussun.", "Buhârî, Edeb 31; Müslim, Îmân 74", "Söz"),
        Hadis("Güzel söz sadakadır.", "Buhârî, Cihâd 128; Müslim, Zekât 56", "Söz"),
        Hadis("Kardeşinin yüzüne gülümsemen senin için bir sadakadır.", "Tirmizî, Birr 36", "Güler yüz"),
        Hadis("Temizlik imanın yarısıdır.", "Müslim, Tahâret 1", "Temizlik"),
        Hadis("Allah sizin dış görünüşünüze ve mallarınıza bakmaz; kalplerinize ve amellerinize bakar.", "Müslim, Birr 34", "Kalp"),
        Hadis("Kuvvetli kimse güreşte rakibini yenen değil, öfkelendiği zaman kendine hâkim olandır.", "Buhârî, Edeb 76; Müslim, Birr 107", "Öfke"),
        Hadis("Merhamet etmeyene merhamet olunmaz.", "Buhârî, Edeb 18; Müslim, Fezâil 65", "Merhamet"),
        Hadis("Allah katında amellerin en sevimlisi, az da olsa devamlı olanıdır.", "Buhârî, Rikâk 18; Müslim, Müsâfirîn 218", "İbadet"),
        Hadis("Rabbin rızası anne babanın rızasındadır; Rabbin öfkesi de anne babanın öfkesindedir.", "Tirmizî, Birr 3", "Anne baba"),
        Hadis("İnsanlara teşekkür etmeyen, Allah'a da şükretmez.", "Ebû Dâvûd, Edeb 11; Tirmizî, Birr 35", "Şükür"),
        Hadis("Müminlerin iman bakımından en olgunu, ahlâkı en güzel olanıdır.", "Ebû Dâvûd, Sünnet 15; Tirmizî, Radâ' 11", "Ahlâk"),
        Hadis("Kim bir hayra vesile olursa, onu yapanın sevabı kadar sevap alır.", "Müslim, İmâre 133", "Hayır"),
        Hadis("Sadaka malı eksiltmez. Affetmesi sebebiyle Allah kulun ancak izzetini artırır.", "Müslim, Birr 69", "Sadaka"),
        Hadis("Kişi sevdiği ile beraberdir.", "Buhârî, Edeb 96; Müslim, Birr 165", "Sevgi"),
        Hadis("Dua ibadettir.", "Ebû Dâvûd, Vitir 23; Tirmizî, Tefsîr 2", "Dua"),
        Hadis("İki nimet vardır ki insanların çoğu onlarda aldanmıştır: sağlık ve boş vakit.", "Buhârî, Rikâk 1", "Zaman"),
        Hadis("Mümin bir delikten iki defa ısırılmaz.", "Buhârî, Edeb 83; Müslim, Zühd 63", "Basiret"),
        Hadis("Sizin en hayırlınız, ailesine karşı en hayırlı olanınızdır.", "Tirmizî, Menâkıb 63", "Aile"),
        Hadis("Allah yumuşak davranandır, her işte yumuşaklığı sever.", "Buhârî, Edeb 35; Müslim, Selâm 10", "Yumuşaklık"),
        Hadis("Hayâ imandandır.", "Buhârî, Îmân 16; Müslim, Îmân 57", "Hayâ"),
        Hadis("Din nasihattir (samimiyettir).", "Müslim, Îmân 95", "Samimiyet"),
        Hadis("Birbirlerini sevmede, birbirlerine acımada ve şefkat göstermede müminler bir vücut gibidir. Vücudun bir organı rahatsız olunca diğerleri de buna ortak olur.", "Buhârî, Edeb 27; Müslim, Birr 66", "Kardeşlik"),
        Hadis("Komşusu kötülüğünden emin olmayan kimse cennete giremez.", "Müslim, Îmân 73", "Komşuluk"),
        Hadis("Kim Allah'ın kitabından bir harf okursa ona bir iyilik vardır; iyilik ise on katıyla karşılık görür.", "Tirmizî, Fezâilü'l-Kur'ân 16", "Kur'an"),
        Hadis("İnsan öldüğünde ameli kesilir; ancak üç şey müstesna: sadaka-i câriye, faydalanılan ilim ve kendisine dua eden hayırlı evlat.", "Müslim, Vasiyyet 14", "Kalıcı iyilik"),
        Hadis("Kulun Rabbine en yakın olduğu an secde hâlidir. Öyleyse secdede duayı çoğaltın.", "Müslim, Salât 215", "Namaz"),
        Hadis("Beş vakit namaz, bir Cuma'dan diğer Cuma'ya, büyük günahlardan kaçınıldıkça aralarındaki günahlara kefarettir.", "Müslim, Tahâret 16", "Namaz"),
        Hadis("Allah'ın rahmeti gazabını geçmiştir.", "Buhârî, Tevhîd 15; Müslim, Tevbe 14", "Rahmet"),
        Hadis("Şüphesiz Allah güzeldir, güzelliği sever.", "Müslim, Îmân 147", "Güzellik"),
        Hadis("Birbirinize haset etmeyin, birbirinize sırt çevirmeyin; ey Allah'ın kulları kardeş olun.", "Buhârî, Edeb 57; Müslim, Birr 23", "Kardeşlik"),
        Hadis("Kim Allah için tevazu gösterirse Allah onu yüceltir.", "Müslim, Birr 69", "Tevazu"),
        Hadis("Kişinin, kendisini ilgilendirmeyen şeyi terk etmesi, Müslümanlığının güzelliğindendir.", "Tirmizî, Zühd 11", "Ahlâk"),
        Hadis("Hediyeleşiniz, birbirinizi seversiniz.", "Buhârî, el-Edebü'l-müfred 594", "Sevgi")
    )

    fun gunun(t: LocalDate = LocalDate.now()) = LISTE[Math.floorMod(t.toEpochDay(), LISTE.size.toLong()).toInt()]
}
