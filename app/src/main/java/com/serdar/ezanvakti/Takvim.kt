package com.serdar.ezanvakti

import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.GregorianCalendar

data class HicriTarih(val gun: Int, val ay: Int, val yil: Int) {
    val ayAdi get() = Takvim.HICRI_AYLAR[ay]
    override fun toString() = "$gun $ayAdi $yil"
}

data class DiniGun(val tarih: LocalDate, val ad: String, val gece: Boolean, val aciklama: String)

object Takvim {
    val AYLAR = arrayOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz",
        "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    val AYLAR_KISA = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    val GUNLER = arrayOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    val GUNLER_KISA = arrayOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    val HICRI_AYLAR = arrayOf("Muharrem", "Safer", "Rebiülevvel", "Rebiülâhir", "Cemâziyelevvel",
        "Cemâziyelâhir", "Recep", "Şaban", "Ramazan", "Şevval", "Zilkade", "Zilhicce")
    val RUMI_AYLAR = arrayOf("Kânûn-ı Sânî", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz",
        "Ağustos", "Eylül", "Teşrîn-i Evvel", "Teşrîn-i Sânî", "Kânûn-ı Evvel")

    fun uzunTarih(t: LocalDate) =
        "${t.dayOfMonth} ${AYLAR[t.monthValue - 1]} ${t.year} ${GUNLER[t.dayOfWeek.value - 1]}"

    fun hicri(t: LocalDate, fark: Int): HicriTarih {
        val d = t.plusDays(fark.toLong())
        val cal = IslamicCalendar(ULocale("tr_TR"))
        cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        val ms = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        cal.timeInMillis = ms
        return HicriTarih(
            cal.get(android.icu.util.Calendar.DAY_OF_MONTH),
            cal.get(android.icu.util.Calendar.MONTH),
            cal.get(android.icu.util.Calendar.YEAR)
        )
    }

    /** Rumi (Mali) takvim: Jülyen takvimi, yıl Mart'ta başlar, miladi - 584. */
    fun rumi(t: LocalDate): String {
        val g = GregorianCalendar()
        g.gregorianChange = java.util.Date(Long.MAX_VALUE) // tamamen Jülyen
        val ms = t.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        g.timeInMillis = ms
        val gun = g.get(Calendar.DAY_OF_MONTH)
        val ay = g.get(Calendar.MONTH)
        val yil = g.get(Calendar.YEAR)
        val rYil = if (ay >= 2) yil - 584 else yil - 585
        return "$gun ${RUMI_AYLAR[ay]} $rYil"
    }

    /** Önümüzdeki ~13 ayın dini gün ve geceleri. */
    private var onbellekAnahtar = ""
    private var onbellek: List<DiniGun> = emptyList()

    /** Sonuç gün ve farka göre önbelleğe alınır (alarm her kurulduğunda yeniden hesaplanmasın). */
    fun diniGunler(baslangic: LocalDate, fark: Int): List<DiniGun> {
        val k = "$baslangic/$fark"
        synchronized(this) { if (k == onbellekAnahtar) return onbellek }
        val l = diniGunlerHesapla(baslangic, fark)
        synchronized(this) { onbellekAnahtar = k; onbellek = l }
        return l
    }

    private fun diniGunlerHesapla(baslangic: LocalDate, fark: Int): List<DiniGun> {
        val sonuc = mutableListOf<DiniGun>()
        var t = baslangic.minusDays(1)
        val bitis = baslangic.plusDays(400)
        var oncekiRecepPerseVar = false
        while (t.isBefore(bitis)) {
            val h = hicri(t, fark)
            val yarin = hicri(t.plusDays(1), fark)
            fun ekle(ad: String, gece: Boolean, ac: String) {
                if (!t.isBefore(baslangic)) sonuc.add(DiniGun(t, ad, gece, ac))
            }
            // Gece kandilleri: hicri günün öncesindeki akşam (miladi önceki gün)
            if (yarin.ay == 6 && yarin.gun == 1) ekle("Üç Ayların Başlangıcı", false, "Recep ayı başlıyor")
            if (yarin.ay == 6 && yarin.gun <= 7 && t.plusDays(1).dayOfWeek.value == 5 && !oncekiRecepPerseVar) {
                ekle("Regaib Kandili", true, "Recep ayının ilk cuma gecesi"); oncekiRecepPerseVar = true
            }
            if (yarin.ay == 7) oncekiRecepPerseVar = false
            if (yarin.ay == 6 && yarin.gun == 27) ekle("Miraç Kandili", true, "Recep ayının 27. gecesi")
            if (yarin.ay == 7 && yarin.gun == 15) ekle("Berat Kandili", true, "Şaban ayının 15. gecesi")
            if (yarin.ay == 8 && yarin.gun == 1) ekle("Ramazan Başlangıcı", false, "İlk sahur bu gece")
            if (yarin.ay == 8 && yarin.gun == 27) ekle("Kadir Gecesi", true, "Ramazan ayının 27. gecesi")
            if (h.ay == 8 && yarin.ay == 9) ekle("Ramazan Bayramı Arifesi", false, "")
            if (h.ay == 9 && h.gun in 1..3) ekle("Ramazan Bayramı ${h.gun}. Gün", false, "")
            if (h.ay == 11 && h.gun == 9) ekle("Kurban Bayramı Arifesi", false, "Arefe günü")
            if (h.ay == 11 && h.gun in 10..13) ekle("Kurban Bayramı ${h.gun - 9}. Gün", false, "")
            if (h.ay == 0 && h.gun == 1) ekle("Hicri Yılbaşı", false, "${h.yil} yılı başlıyor")
            if (h.ay == 0 && h.gun == 10) ekle("Aşure Günü", false, "Muharrem'in 10. günü")
            if (yarin.ay == 2 && yarin.gun == 12) ekle("Mevlid Kandili", true, "Peygamber Efendimizin doğumu")
            t = t.plusDays(1)
        }
        return sonuc
    }
}
