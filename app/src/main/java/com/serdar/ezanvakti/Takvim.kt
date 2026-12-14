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

    /** Diyanet İşleri Başkanlığı hicri ay başlangıçları (yıl, ay 0-11, ayın 1. gününün miladi tarihi).
     *  Kaynak: Diyanet 2026, 2027 ve 2028 Dini Günler Listeleri (vakithesaplama.diyanet.gov.tr icerik 153/154) ve
     *  bu listelerle birebir tutan Diyanet takvimli hicri ay tabloları. Tablo dışındaki tarihlerde Ümmü'l-Kurâ hesabı kullanılır. */
    private val DIYANET = listOf(
        Triple(1447, 0, LocalDate.of(2025, 6, 26)),
        Triple(1447, 1, LocalDate.of(2025, 7, 26)),
        Triple(1447, 2, LocalDate.of(2025, 8, 24)),
        Triple(1447, 3, LocalDate.of(2025, 9, 23)),
        Triple(1447, 4, LocalDate.of(2025, 10, 23)),
        Triple(1447, 5, LocalDate.of(2025, 11, 21)),
        Triple(1447, 6, LocalDate.of(2025, 12, 21)),
        Triple(1447, 7, LocalDate.of(2026, 1, 20)),
        Triple(1447, 8, LocalDate.of(2026, 2, 19)),
        Triple(1447, 9, LocalDate.of(2026, 3, 20)),
        Triple(1447, 10, LocalDate.of(2026, 4, 18)),
        Triple(1447, 11, LocalDate.of(2026, 5, 18)),
        Triple(1448, 0, LocalDate.of(2026, 6, 16)),
        Triple(1448, 1, LocalDate.of(2026, 7, 15)),
        Triple(1448, 2, LocalDate.of(2026, 8, 14)),
        Triple(1448, 3, LocalDate.of(2026, 9, 12)),
        Triple(1448, 4, LocalDate.of(2026, 10, 12)),
        Triple(1448, 5, LocalDate.of(2026, 11, 10)),
        Triple(1448, 6, LocalDate.of(2026, 12, 10)),
        Triple(1448, 7, LocalDate.of(2027, 1, 9)),
        Triple(1448, 8, LocalDate.of(2027, 2, 8)),
        Triple(1448, 9, LocalDate.of(2027, 3, 9)),
        Triple(1448, 10, LocalDate.of(2027, 4, 8)),
        Triple(1448, 11, LocalDate.of(2027, 5, 7)),
        Triple(1449, 0, LocalDate.of(2027, 6, 6)),
        Triple(1449, 1, LocalDate.of(2027, 7, 5)),
        Triple(1449, 2, LocalDate.of(2027, 8, 3)),
        Triple(1449, 3, LocalDate.of(2027, 9, 2)),
        Triple(1449, 4, LocalDate.of(2027, 10, 1)),
        Triple(1449, 5, LocalDate.of(2027, 10, 31)),
        Triple(1449, 6, LocalDate.of(2027, 11, 29)),
        Triple(1449, 7, LocalDate.of(2027, 12, 29)),
        Triple(1449, 8, LocalDate.of(2028, 1, 28)),
        Triple(1449, 9, LocalDate.of(2028, 2, 26)),
        Triple(1449, 10, LocalDate.of(2028, 3, 27)),
        Triple(1449, 11, LocalDate.of(2028, 4, 26)),
        Triple(1450, 0, LocalDate.of(2028, 5, 25)),
        Triple(1450, 1, LocalDate.of(2028, 6, 24)),
        Triple(1450, 2, LocalDate.of(2028, 7, 23)),
        Triple(1450, 3, LocalDate.of(2028, 8, 21)),
        Triple(1450, 4, LocalDate.of(2028, 9, 20)),
        Triple(1450, 5, LocalDate.of(2028, 10, 19)),
        Triple(1450, 6, LocalDate.of(2028, 11, 18)),
        Triple(1450, 7, LocalDate.of(2028, 12, 17))
    )

    private fun diyanetHicri(d: LocalDate): HicriTarih? {
        val i = DIYANET.indexOfLast { !d.isBefore(it.third) }
        if (i < 0) return null
        val (yil, ay, bas) = DIYANET[i]
        val gun = (d.toEpochDay() - bas.toEpochDay()).toInt() + 1
        if (i == DIYANET.lastIndex && gun > 29) return null
        return HicriTarih(gun, ay, yil)
    }

    fun hicri(t: LocalDate, fark: Int): HicriTarih {
        // Diyanet tablosu doğrudan Diyanet tarihlerini içerir: fark uygulanmaz
        diyanetHicri(t)?.let { return it }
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
    private val onbellek = object : LinkedHashMap<String, List<DiniGun>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<DiniGun>>?) = size > 6
    }

    /** Sonuç gün ve farka göre önbelleğe alınır (alarm her kurulduğunda yeniden hesaplanmasın). */
    fun diniGunler(baslangic: LocalDate, fark: Int): List<DiniGun> {
        val k = "$baslangic/$fark"
        synchronized(this) { onbellek[k]?.let { return it } }
        val l = diniGunlerHesapla(baslangic, fark)
        synchronized(this) { onbellek[k] = l }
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
            if (h.ay == 6 && h.gun == 1) ekle("Üç Ayların Başlangıcı", false, "Recep ayının ilk günü")
            if (yarin.ay == 6 && yarin.gun <= 7 && t.plusDays(1).dayOfWeek.value == 5 && !oncekiRecepPerseVar) {
                ekle("Regaib Kandili", true, "Recep ayının ilk cuma gecesi"); oncekiRecepPerseVar = true
            }
            if (yarin.ay == 7) oncekiRecepPerseVar = false
            if (yarin.ay == 6 && yarin.gun == 27) ekle("Miraç Kandili", true, "Recep ayının 27. gecesi")
            if (yarin.ay == 7 && yarin.gun == 15) ekle("Berat Kandili", true, "Şaban ayının 15. gecesi")
            if (h.ay == 8 && h.gun == 1) ekle("Ramazan Başlangıcı", false, "İlk oruç; ilk sahur bir önceki gece")
            if (yarin.ay == 8 && yarin.gun == 27) ekle("Kadir Gecesi", true, "Ramazan ayının 27. gecesi")
            if (h.ay == 8 && yarin.ay == 9) ekle("Ramazan Bayramı Arifesi", false, "Arefe günü")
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
