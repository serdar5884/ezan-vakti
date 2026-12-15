package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Color

data class Tema(
    val ad: String,
    val ust: Int, val orta: Int, val alt: Int,   // arka plan gradyanı
    val koyu: Boolean,                           // koyu tema mı (yıldızlar, beyaz yazı)
    val vurgu: Int,                              // altın / ana vurgu rengi
    val vurguYazi: Int,                          // vurgu üstündeki yazı
    val yazi: Int,                               // ana yazı
    val yazi2: Int,                              // ikincil yazı
    val kart: Int,                               // kart zemini
    val kartCizgi: Int,                          // kart kenarı
    val menu: Int,                               // alt menü / widget zemini
    val hareketli: Boolean = false,              // arka planda bulut ve nur hareketi
    val resim: Int? = null,                      // arka plan fotoğrafı (drawable)
    val kadinOzel: Boolean = false,              // yalnız kadın cinsiyetinde görünür
    val erkekOzel: Boolean = false,              // yalnız erkek cinsiyetinde görünür
    val basKutu: IntArray? = null,               // ana sayfada üst bölüm koyu gradyan kutuda (krem gövde, yumuşak görünüm)
    val vurgu2: Int? = null                      // ikinci vurgu (mat altın): halka yayı, sıradaki vakit, yuvarlak menü çerçevesi
)

object Temalar {
    private fun c(s: String) = Color.parseColor(s)

    private fun koyuTema(ad: String, u: String, o: String, a: String, v: String, y2: String, menu: String) =
        Tema(ad, c(u), c(o), c(a), true, c(v), c("#1A1A1A"), Color.WHITE, c(y2),
            c("#1CFFFFFF"), c("#2EFFFFFF"), c(menu))

    /** Kadınlara özel fotoğraf temaları. Yazı rengi görselin tonuna göre seçildi. */
    private fun fotoTema(ad: String, res: Int, koyu: Boolean, vurgu: String, yazi: String, yazi2: String, zemin: String = "#3A2430") = Tema(
        ad = ad,
        ust = c(if (koyu) "#2A1B22" else "#F3E6EA"), orta = c(if (koyu) "#4A2D38" else "#F8EEF1"), alt = c(if (koyu) "#33202A" else "#FCF7F8"),
        koyu = koyu, vurgu = c(vurgu), vurguYazi = if (koyu) c("#1A1A1A") else Color.WHITE,
        yazi = if (koyu) Color.WHITE else c(yazi), yazi2 = if (koyu) c("#E0FFFFFF") else c(yazi2),
        // koyu fotoğraf temalarında kart zemini neredeyse opak: yazı fotoğraf üstünde okunur kalır
        kart = if (koyu) c("#EB" + zemin.removePrefix("#")) else c("#F2FFFCFC"), kartCizgi = if (koyu) c("#40FFFFFF") else c("#E8CDD5"),
        menu = if (koyu) c("#2A1A22") else c("#FFFCFC"), resim = res, kadinOzel = true
    )

    /** Erkeklere özel fotoğraf temaları. */
    private fun erkekFoto(ad: String, res: Int, koyu: Boolean, vurgu: String, yazi: String, yazi2: String, zemin: String = "#13204A") = Tema(
        ad = ad,
        ust = c(if (koyu) "#0A1230" else "#E9F4EE"), orta = c(if (koyu) "#18265A" else "#F2F8F5"), alt = c(if (koyu) "#0B1129" else "#FAFCFB"),
        koyu = koyu, vurgu = c(vurgu), vurguYazi = if (koyu) c("#1A1A1A") else Color.WHITE,
        yazi = if (koyu) Color.WHITE else c(yazi), yazi2 = if (koyu) c("#E0FFFFFF") else c(yazi2),
        kart = if (koyu) c("#EB" + zemin.removePrefix("#")) else c("#F2FFFFFF"), kartCizgi = if (koyu) c("#40FFFFFF") else c("#CFE3D8"),
        menu = if (koyu) c("#0B1129") else c("#FFFFFF"), resim = res, erkekOzel = true
    )

    private val erkekFotolar = listOf(
        erkekFoto("Medine Şafağı", R.drawable.erkek_tema_1, false, "#1B7345", "#1F2E26", "#4F6B5B"),
        erkekFoto("Ramazan Hilali", R.drawable.erkek_tema_2, true, "#F5D27A", "", "", "#14223A"),
        erkekFoto("Derin Mavi", R.drawable.erkek_tema_3, true, "#F2C94C", "", "", "#0A2E4A"),
        erkekFoto("Lacivert Doku", R.drawable.erkek_tema_4, true, "#F7DC7E", "", "", "#0C1A36")
    )

    private val kadinFotolar = listOf(
        fotoTema("Bugenvil", R.drawable.kadin_tema_1, false, "#C2456B", "#33191F", "#B05068"),
        fotoTema("Papatya", R.drawable.kadin_tema_2, false, "#B5536E", "#2F1A21", "#9C4A5B"),
        fotoTema("Pembe Kalpler", R.drawable.kadin_tema_3, false, "#C2456B", "#3A1E26", "#A8475F"),
        fotoTema("Kırmızı Kalpler", R.drawable.kadin_tema_4, false, "#9B1B30", "#2E1417", "#7E2434"),
        fotoTema("Beyaz Güller", R.drawable.kadin_tema_5, false, "#B08A3E", "#3A2C1E", "#6E5A40"),
        fotoTema("Altın Gün Batımı", R.drawable.kadin_tema_6, false, "#C9873C", "#3A2A14", "#7A5A33"),
        fotoTema("Altın Lale", R.drawable.kadin_tema_8, true, "#F2D49B", "", "", "#3B2A17"),
        fotoTema("Deniz Kabuğu", R.drawable.kadin_tema_9, false, "#C2456B", "#2B2226", "#6E5C63"),
        fotoTema("Gümüş Çiçek", R.drawable.kadin_tema_11, true, "#F4B6C8", "", "", "#3A2C32"),
        fotoTema("İpek Dalga", R.drawable.kadin_tema_12, true, "#F7D6E0", "", "", "#2C3A42"),
        fotoTema("Pembe Çiçekler", R.drawable.kadin_tema_13, true, "#FFD1DC", "", "", "#4A1F30")
    )

    /** Üç aylara özel tema (Recep, Şaban, Ramazan): hilal, üç kandil ve cami silueti */
    val UC_AYLAR = "Üç Aylar"
    private val ucAylar = Tema(UC_AYLAR, c("#FBF8F1"), c("#FBF8F1"), c("#FBF8F1"), false,
        c("#1B5E43"), Color.WHITE, c("#1F2924"), c("#637068"),
        c("#FFFFFF"), c("#E8DFC8"), c("#FFFFFF"), resim = R.drawable.uc_aylar_tema, vurgu2 = c("#C59B27"))

    val liste: List<Tema> = erkekFotolar + listOf(ucAylar) + kadinFotolar + listOf(
        // Sade açık temalar: düz zemin, fotoğraf ve gradyan yok, beyaz kartlar
        Tema("Sade Beyaz", c("#F6F6F3"), c("#F6F6F3"), c("#F6F6F3"), false,
            c("#1F6F5C"), Color.WHITE, c("#1C1F1E"), c("#6B726F"),
            c("#FFFFFF"), c("#E4E4DE"), c("#FFFFFF")),
        Tema("Sade Krem", c("#FAF5EC"), c("#FAF5EC"), c("#FAF5EC"), false,
            c("#9A6B1F"), Color.WHITE, c("#2A241C"), c("#7D705E"),
            c("#FFFFFF"), c("#ECE1CC"), c("#FFFDF8")),
        Tema("Kabul Kapısı", c("#E7E4D8"), c("#F3EEDF"), c("#F8F3E6"), false,
            c("#2E7D4F"), Color.WHITE, c("#1E2622"), c("#2E7D4F"),
            c("#FFFDF8"), c("#E3DBC6"), c("#FFFDF8")),
        // Yumuşak görünüm: fotoğraflı üst bölüm, krem gövde, altın vurgu
        Tema("Fenerli Akşam", c("#F4F1EA"), c("#F5F1E9"), c("#F8F4EC"), false,
            c("#A86C1C"), Color.WHITE, c("#2A2420"), c("#8A7A66"),
            c("#FFFFFF"), c("#EDE4D3"), c("#FFFFFF"), basKutu = intArrayOf(c("#2A5A46"), c("#1B4234"), c("#123126"))),
        // Açık kahve: sütlü kahve zemin, karamel vurgu, ferah krem kartlar
        Tema("Sütlü Kahve", c("#E9D9C5"), c("#F3E9DC"), c("#FBF7F1"), false,
            c("#8B5E3C"), Color.WHITE, c("#2E2219"), c("#8A6E58"),
            c("#FFFDFA"), c("#EADCCB"), c("#FFFDFA")),
        Tema("Zeytin Bahçesi", c("#D5E6D8"), c("#EAF2E8"), c("#FAF6EA"), false,
            c("#2F7A55"), Color.WHITE, c("#1B2A22"), c("#8A7440"),
            c("#FFFEF9"), c("#DCE6D4"), c("#FFFEF9")),
        Tema("Nur Semâsı", c("#D6E6EF"), c("#EAF2F3"), c("#F8F5EA"), false,
            c("#2D6F8F"), Color.WHITE, c("#18262E"), c("#2D6F8F"),
            c("#F2FFFFFF"), c("#D3E1E7"), c("#FBFDFD"), hareketli = true),
        Tema("Gül Bahçesi", c("#F1E1DC"), c("#F8EEE9"), c("#FCF7F3"), false,
            c("#9C4A5B"), Color.WHITE, c("#2B1E21"), c("#9C4A5B"),
            c("#FFFCFA"), c("#EAD5CF"), c("#FFFCFA")),
        Tema("Lavanta Bahçesi", c("#E6DFF1"), c("#F1ECF8"), c("#FAF7FD"), false,
            c("#6D4FA3"), Color.WHITE, c("#231B2E"), c("#6D4FA3"),
            c("#FFFDFF"), c("#DDD2EC"), c("#FFFDFF")),
        Tema("Şakayık", c("#F8DCE3"), c("#FDEBEF"), c("#FFF7F8"), false,
            c("#C2456B"), Color.WHITE, c("#33191F"), c("#B05068"),
            c("#FFFCFC"), c("#F0CBD5"), c("#FFFCFC")),
        koyuTema("Mavi Hilal", "#0A1230", "#18265A", "#3B3566", "#F2C94C", "#AFC0E8", "#0B1129"),
        koyuTema("Altın Hilal", "#140E05", "#33240E", "#5E421A", "#F5B942", "#E3CFA4", "#120C04"),
        koyuTema("Zümrüt Gece", "#04201A", "#0B3D31", "#13644F", "#E9C46A", "#A9D6C6", "#031A15"),
        koyuTema("Mor Şafak", "#170D2E", "#35205E", "#74407F", "#F4C27A", "#CDB8EA", "#130A26"),
        koyuTema("Çöl Günbatımı", "#24110A", "#5E2A13", "#B35E28", "#FFD27A", "#FBE3D0", "#1E0E08"),
        koyuTema("Gece Siyahı", "#050505", "#101010", "#1D1D1D", "#E6C25C", "#B5B5B5", "#000000"),
        koyuTema("Okyanus", "#021C29", "#064663", "#0E7C99", "#7FE0E8", "#D2ECF3", "#01161F"),
        koyuTema("Gül Kurusu", "#2A0F17", "#572331", "#94495D", "#F6C1CC", "#E7B9C3", "#220B12"),
        koyuTema("Ramazan Feneri", "#1C0606", "#4A1010", "#8A281C", "#FFC145", "#F1C2A8", "#160404"),
        koyuTema("Medine Yeşili", "#05190F", "#0D4429", "#1B7345", "#F2D16B", "#B4DCC3", "#04140C"),
        koyuTema("Ravza Yeşili", "#11402B", "#1D6B47", "#2F9563", "#F7DC7E", "#D4F0DF", "#0E3523"),
        Tema("Gündüz", c("#BFDDF7"), c("#D9EBFB"), c("#EEF6FE"), false,
            c("#1E6FD9"), Color.WHITE, c("#0E2238"), c("#4A6382"),
            c("#E6FFFFFF"), c("#C9DDF0"), c("#FFFFFF")),
        Tema("Sabah Aydınlık", c("#F7D1A9"), c("#FCE5C9"), c("#FFF6E8"), false,
            c("#A2560F"), Color.WHITE, c("#3A2414"), c("#7A5A40"),
            c("#E6FFFFFF"), c("#EED6BA"), c("#FFFBF4"))
    )

    private val ERKEK_ONCE = listOf("Sütlü Kahve", "Zeytin Bahçesi", "Sade Krem", "Sade Beyaz", "Fenerli Akşam", "Medine Şafağı", "Ramazan Hilali", "Üç Aylar", "Derin Mavi", "Lacivert Doku", "Kabul Kapısı", "Zümrüt Gece", "Mavi Hilal", "Medine Yeşili", "Altın Hilal", "Gece Siyahı")
    private val KADIN_ONCE = listOf("Bugenvil", "Papatya", "Sade Krem", "Sade Beyaz", "Fenerli Akşam", "Sütlü Kahve", "Üç Aylar", "Pembe Kalpler", "Beyaz Güller", "Altın Lale", "Gül Bahçesi", "Lavanta Bahçesi", "Şakayık", "Zeytin Bahçesi", "Gül Kurusu", "Mor Şafak", "Nur Semâsı")

    /** Cinsiyete göre varsayılan tema: erkek Sütlü Kahve, kadın Papatya (cinsiyet seçilmemişse Kabul Kapısı) */
    fun varsayilan(cinsiyet: Int) = when (cinsiyet) { 1 -> "Sütlü Kahve"; 2 -> "Papatya"; else -> "Kabul Kapısı" }
    /** Koyu üst bölümün renkleri: koyu zemin üstünde beyaz yazı, altın vurgu, yarı saydam kutular */
    fun basTema(t: Tema) = t.copy(koyu = true, vurgu = c("#E8B04A"), vurguYazi = c("#2A1A06"),
        yazi = Color.WHITE, yazi2 = c("#F3E3C0"), kart = c("#66140E08"), kartCizgi = c("#38FFFFFF"), menu = c("#14281E"))

    /** Eski sürümlerin varsayılanları: bunlarda kalan kullanıcı cinsiyet değiştirince yeni varsayılana geçer */
    fun eskiVarsayilanMi(ad: String) = ad == "Kabul Kapısı" || ad == "Gül Bahçesi" || ad == "Medine Şafağı" || ad == "Zeytin Bahçesi"

    /** Tema listesi: cinsiyete uygun temalar başta, kalanlar olduğu gibi */
    fun sirali(cinsiyet: Int): List<Tema> {
        val once = when (cinsiyet) { 1 -> ERKEK_ONCE; 2 -> KADIN_ONCE; else -> return liste }
        return (once.mapNotNull { ad -> liste.firstOrNull { it.ad == ad } } + liste.filter { it.ad !in once })
            .filter { (!it.kadinOzel || cinsiyet == 2) && (!it.erkekOzel || cinsiyet == 1) }
    }

    fun secili(ctx: Context): Tema {
        val ayar = Ayarlar(ctx)
        val t = liste.firstOrNull { it.ad == ayar.tema }
        // Kadın temaları yalnız kadın, erkek temaları yalnız erkek cinsiyetinde kullanılır
        val uygun = t != null && (!t.kadinOzel || ayar.cinsiyet == 2) && (!t.erkekOzel || ayar.cinsiyet == 1)
        return if (t == null || !uygun) (liste.firstOrNull { it.ad == varsayilan(ayar.cinsiyet) } ?: liste.first { it.ad == "Kabul Kapısı" }) else t
    }
}
