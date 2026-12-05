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
    val hareketli: Boolean = false               // arka planda bulut ve nur hareketi
)

object Temalar {
    private fun c(s: String) = Color.parseColor(s)

    private fun koyuTema(ad: String, u: String, o: String, a: String, v: String, y2: String, menu: String) =
        Tema(ad, c(u), c(o), c(a), true, c(v), c("#1A1A1A"), Color.WHITE, c(y2),
            c("#1CFFFFFF"), c("#2EFFFFFF"), c(menu))

    val liste: List<Tema> = listOf(
        Tema("Kabul Kapısı", c("#E7E4D8"), c("#F3EEDF"), c("#F8F3E6"), false,
            c("#2E7D4F"), Color.WHITE, c("#1E2622"), c("#2E7D4F"),
            c("#FFFDF8"), c("#E3DBC6"), c("#FFFDF8")),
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

    private val ERKEK_ONCE = listOf("Kabul Kapısı", "Zümrüt Gece", "Mavi Hilal", "Medine Yeşili", "Altın Hilal", "Gece Siyahı")
    private val KADIN_ONCE = listOf("Gül Bahçesi", "Lavanta Bahçesi", "Şakayık", "Gül Kurusu", "Mor Şafak", "Nur Semâsı")

    /** Cinsiyete göre varsayılan tema: erkek Kabul Kapısı, kadın Gül Bahçesi */
    fun varsayilan(cinsiyet: Int) = if (cinsiyet == 2) "Gül Bahçesi" else "Kabul Kapısı"

    /** Tema listesi: cinsiyete uygun temalar başta, kalanlar olduğu gibi */
    fun sirali(cinsiyet: Int): List<Tema> {
        val once = when (cinsiyet) { 1 -> ERKEK_ONCE; 2 -> KADIN_ONCE; else -> return liste }
        return once.mapNotNull { ad -> liste.firstOrNull { it.ad == ad } } + liste.filter { it.ad !in once }
    }

    fun secili(ctx: Context): Tema {
        val ad = Ayarlar(ctx).tema
        return liste.firstOrNull { it.ad == ad } ?: liste.first { it.ad == "Kabul Kapısı" }
    }
}
