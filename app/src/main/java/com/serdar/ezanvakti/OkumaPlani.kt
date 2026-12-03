package com.serdar.ezanvakti

import android.content.Context
import java.time.LocalDate

/**
 * Günlük Kur'an okuma planı. Okunan sayfalar Hatim takibinden gelir
 * (bir sayfada 15 sn kalınca okunmuş sayılır).
 * Türler: 0 yok · 1 her gün biraz · 2 kendi miktarım · 3 tarihe kadar hatim · 4 Ramazan hatmi (günde 1 cüz)
 */
object OkumaPlani {
    private fun sp(c: Context) = c.getSharedPreferences("okuma_plani", Context.MODE_PRIVATE)
    private fun gun() = LocalDate.now().toEpochDay()

    val TURLER = listOf("", "Her gün biraz oku", "Kendi günlük miktarım", "Kur'an'ı bir tarihe kadar bitir", "Ramazan hatmi")

    fun tur(c: Context) = sp(c).getInt("tur", 0)
    fun aktif(c: Context) = tur(c) != 0
    fun miktar(c: Context) = sp(c).getInt("miktar", 3)
    fun bitis(c: Context): LocalDate = LocalDate.ofEpochDay(sp(c).getLong("bitis", LocalDate.now().plusDays(60).toEpochDay()))
    fun bildirim(c: Context) = sp(c).getBoolean("bildirim", true)
    fun setBildirim(c: Context, v: Boolean) { sp(c).edit().putBoolean("bildirim", v).apply(); runCatching { Alarmlar.planla(c) } }

    fun kaydet(c: Context, tur: Int, miktar: Int, bitis: LocalDate) {
        val g = gun()
        sp(c).edit().putInt("tur", tur).putInt("miktar", miktar).putLong("bitis", bitis.toEpochDay())
            .remove("h_$g").remove("bs_$g").remove("t_$g").apply()
        runCatching { Alarmlar.planla(c) }
    }
    fun kaldir(c: Context) { sp(c).edit().putInt("tur", 0).apply(); runCatching { Alarmlar.planla(c) } }

    private fun kalanSayfa(c: Context) = Mushaf.SAYFA_SAYISI - Hatim.okunanSayi(c)

    /** Bitiş tarihine göre günlük sayfa (bugün okunanlar dahil hesaplanır) */
    fun tarihHedefi(c: Context, bitis: LocalDate): Int {
        val gunSayisi = (bitis.toEpochDay() - gun() + 1).coerceAtLeast(1)
        val kalan = kalanSayfa(c) + Hatim.bugun(c)
        return ((kalan + gunSayisi - 1) / gunSayisi).toInt().coerceAtLeast(1)
    }

    /** Bugünün hedefi (sayfa). Tarih planında gün içinde sabit kalır. */
    fun hedef(c: Context): Int = when (tur(c)) {
        1 -> 1
        2 -> miktar(c)
        3 -> { val k = "h_${gun()}"; sp(c).getInt(k, 0).takeIf { it > 0 } ?: tarihHedefi(c, bitis(c)).also { sp(c).edit().putInt(k, it).apply() } }
        4 -> 20
        else -> 0
    }
    fun bugun(c: Context) = Hatim.bugun(c)
    fun kalan(c: Context) = (hedef(c) - bugun(c)).coerceAtLeast(0)
    fun bugunTamam(c: Context) = aktif(c) && bugun(c) >= hedef(c)

    /** Bugün başlanacak sayfa (gün içinde sabit) */
    fun basSayfa(c: Context): Int {
        val k = "bs_${gun()}"
        return sp(c).getInt(k, 0).takeIf { it > 0 } ?: (Hatim.ilkOkunmamis(c) - Hatim.bugun(c)).coerceIn(1, Mushaf.SAYFA_SAYISI)
            .also { sp(c).edit().putInt(k, it).apply() }
    }
    fun bitisSayfa(c: Context) = (basSayfa(c) + hedef(c) - 1).coerceAtMost(Mushaf.SAYFA_SAYISI)

    /** Sayfa okunduktan sonra çağrılır: hedef bugün ilk kez tamamlandıysa true (puan verilir) */
    fun kontrol(c: Context): Boolean {
        if (!bugunTamam(c)) return false
        val k = "t_${gun()}"
        if (sp(c).getBoolean(k, false)) return false
        sp(c).edit().putBoolean(k, true).apply()
        HayirKapisi.gorev(c, "okuma")
        val s = seri(c)
        if (s > sp(c).getInt("enUzun", 0)) sp(c).edit().putInt("enUzun", s).apply()
        return true
    }
    private fun tamamMi(c: Context, g: Long) = sp(c).getBoolean("t_$g", false)
    fun seri(c: Context): Int {
        var g = gun(); if (!tamamMi(c, g)) g--
        var n = 0
        while (tamamMi(c, g)) { n++; g-- }
        return n
    }
    fun enUzunSeri(c: Context) = maxOf(sp(c).getInt("enUzun", 0), seri(c))

    fun ozet(c: Context): String = when (tur(c)) {
        1 -> "Her gün en az 1 sayfa"
        2 -> "Günde ${miktar(c)} sayfa"
        3 -> "Günde ${hedef(c)} sayfa · ${Takvim.uzunTarih(bitis(c))} tarihine kadar hatim"
        4 -> "Günde 1 cüz (20 sayfa) · 30 günde hatim"
        else -> ""
    }
}
