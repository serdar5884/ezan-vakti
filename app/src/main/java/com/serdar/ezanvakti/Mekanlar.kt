package com.serdar.ezanvakti

/** Kutsal mekânlar: kısa bilgi + 360° gezinti (Google Sokak Görünümü ya da resmî tur) */
data class Mekan(
    val ad: String,
    val yer: String,
    val arapca: String,
    val bilgi: String,
    val enlem: Double,
    val boylam: Double,
    val tur: String? = null,      // resmî 360° tur adresi (varsa)
    val turAd: String? = null,
    val canli: String? = null,    // canlı yayın araması
    val ara: String = ad          // YouTube 360° video araması / harita için İngilizce ad
)

object Mekanlar {
    private const val CANLI_MEKKE = "https://www.youtube.com/results?search_query=Makkah+live+Masjid+al+Haram&sp=EgJAAQ%253D%253D"
    private const val CANLI_KUDUS = "https://www.youtube.com/results?search_query=Al+Aqsa+live&sp=EgJAAQ%253D%253D"
    private const val CANLI_MEDINE = "https://www.youtube.com/results?search_query=Madinah+live+Masjid+an+Nabawi&sp=EgJAAQ%253D%253D"

    val BOLGELER = listOf("Mekke", "Medine", "Kudüs", "İstanbul")

    val LISTE = listOf(
        Mekan("Kâbe", "Mekke", "الكعبة المشرفة",
            "Müslümanların kıblesi, yeryüzünde Allah'a ibadet için yapılan ilk mabet. Hz. İbrahim ve oğlu Hz. İsmail tarafından inşa edildi. Tavaf, Kâbe'nin etrafında yedi kez dönülerek yapılır.",
            21.42250, 39.82620, canli = CANLI_MEKKE, ara = "Kaaba Makkah"),
        Mekan("Mescid-i Haram", "Mekke", "المسجد الحرام",
            "Kâbe'yi çevreleyen, dünyanın en büyük camii. Hacer-i Esved, Makam-ı İbrahim, Zemzem ve Safa ile Merve arasındaki Mes'a bu caminin içindedir. Burada kılınan namaz, başka yerlerde kılınan yüz bin namazdan faziletlidir.",
            21.42290, 39.82600, canli = CANLI_MEKKE, ara = "Masjid al Haram Makkah"),
        Mekan("Hira Dağı (Cebel-i Nur)", "Mekke", "غار حراء",
            "Peygamber Efendimiz'in (s.a.v.) inzivaya çekildiği mağaranın bulunduğu dağ. İlk vahiy olan \"Oku!\" emri Alak sûresinin ilk ayetleriyle burada geldi.",
            21.45760, 39.85930, ara = "Cave of Hira Jabal al Nour"),
        Mekan("Arafat ve Cebel-i Rahme", "Mekke", "جبل الرحمة",
            "Haccın en önemli rüknü olan vakfenin yapıldığı ova. Zilhicce'nin 9. günü hacılar burada dua eder. Cebel-i Rahme, Veda Hutbesi'nin okunduğu yere yakın küçük tepedir.",
            21.35490, 39.98410, ara = "Mount Arafat Jabal al Rahmah"),
        Mekan("Mina", "Mekke", "منى",
            "Hac günlerinde hacıların çadırlarda kaldığı, şeytan taşlamanın yapıldığı vadi. Cemerât burada bulunur.",
            21.42070, 39.87250, ara = "Mina Makkah Jamarat"),
        Mekan("Mescid-i Nebevî", "Medine", "المسجد النبوي",
            "Peygamber Efendimiz'in (s.a.v.) hicretten sonra ashabıyla birlikte yaptığı mescid. Kabr-i şerifi, Yeşil Kubbe'nin altında bu mescidin içindedir. Burada kılınan namaz, Mescid-i Haram dışındaki yerlerde kılınan bin namazdan hayırlıdır.",
            24.46720, 39.61120, "https://vr.qurancomplex.gov.sa/msq/", "Resmî 3D tur", CANLI_MEDINE, ara = "Masjid an Nabawi Madinah"),
        Mekan("Ravza-i Mutahhara", "Medine", "الروضة الشريفة",
            "Mescid-i Nebevî'de Peygamber Efendimiz'in (s.a.v.) evi ile minberi arasındaki alan. Hadiste \"cennet bahçelerinden bir bahçe\" olarak anılır.",
            24.46730, 39.61140, "https://vr.qurancomplex.gov.sa/msq/", "Resmî 3D tur", ara = "Riyadh ul Jannah Masjid Nabawi"),
        Mekan("Kuba Mescidi", "Medine", "مسجد قباء",
            "İslam'da inşa edilen ilk mescid. Peygamber Efendimiz (s.a.v.) hicret yolunda Medine'ye varmadan önce burada konakladı. Abdest alıp Kuba'da iki rekât namaz kılmanın sevabı umre sevabı gibidir.",
            24.43930, 39.61730, ara = "Quba Mosque Madinah"),
        Mekan("Kıbleteyn Mescidi", "Medine", "مسجد القبلتين",
            "\"İki kıbleli mescid\". Kıblenin Kudüs'ten Kâbe'ye çevrilmesi emri, burada namaz kılınırken geldi.",
            24.48400, 39.57880, ara = "Masjid al Qiblatayn Madinah"),
        Mekan("Uhud Dağı ve Şehitliği", "Medine", "جبل أحد",
            "Uhud Savaşı'nın yapıldığı dağ. Peygamber Efendimiz'in (s.a.v.) amcası Hz. Hamza ve Uhud şehitleri dağın eteğinde yatmaktadır.",
            24.50400, 39.61250, ara = "Mount Uhud Madinah"),
        Mekan("Mescid-i Aksâ", "Kudüs", "المسجد الأقصى",
            "Müslümanların ilk kıblesi ve İslam'ın üçüncü harem bölgesi. İsrâ ve Mi'rac yolculuğu burada gerçekleşti. Kur'an'da İsrâ sûresinin ilk ayetinde anılır.",
            31.77610, 35.23580, "https://interactive.aljazeera.com/aje/2016/al-aqsa-mosque-jerusalem-360-degrees-tour-4k-video/index.html", "Al Jazeera 360° tur", CANLI_KUDUS, ara = "Al Aqsa Mosque Jerusalem"),
        Mekan("Kubbetü's-Sahra", "Kudüs", "قبة الصخرة",
            "Mescid-i Aksâ alanında, Mi'rac'ın başladığı kayanın üzerine Emevîler döneminde yapılan altın kubbeli yapı. İslam mimarisinin ayakta kalan en eski eserlerindendir.",
            31.77800, 35.23540, "https://interactive.aljazeera.com/aje/2016/al-aqsa-mosque-jerusalem-360-degrees-tour-4k-video/index.html", "Al Jazeera 360° tur", CANLI_KUDUS, ara = "Dome of the Rock Jerusalem"),
        Mekan("Ayasofya-i Kebir Camii", "İstanbul", "آيا صوفيا",
            "1453'te İstanbul'un fethiyle Fatih Sultan Mehmed tarafından camiye çevrildi. 2020'de yeniden ibadete açıldı.",
            41.00860, 28.98020, ara = "Hagia Sophia Mosque Istanbul"),
        Mekan("Eyüp Sultan Camii", "İstanbul", "أبو أيوب الأنصاري",
            "Peygamber Efendimiz'i (s.a.v.) Medine'de evinde misafir eden sahabi Ebû Eyyûb el-Ensârî'nin türbesi ve camii. İstanbul kuşatmasında burada şehit düştü.",
            41.04800, 28.93390, ara = "Eyup Sultan Mosque Istanbul"),
        Mekan("Sultanahmet Camii", "İstanbul", "جامع السلطان أحمد",
            "Sultan I. Ahmed tarafından 1609–1617 yılları arasında yaptırıldı. Altı minaresi ve iç süslemelerindeki mavi çinileri ile tanınır.",
            41.00540, 28.97680, ara = "Blue Mosque Sultanahmet Istanbul")
    )
}
