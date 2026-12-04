package com.serdar.ezanvakti

import android.content.Context
import java.time.LocalDate

/** Ramazan & Oruç köşesi: oruç takibi, kaza borcu, teravih, Ramazan tarihleri ve hatırlatma ayarları. */
object Oruc {
    const val YOK = 0; const val RAMAZAN = 1; const val NAFILE = 2; const val KAZA = 3
    val TUR_AD = arrayOf("", "Ramazan", "Nafile", "Kaza")

    private fun sp(c: Context) = c.getSharedPreferences("oruc", Context.MODE_PRIVATE)
    private fun ayar(c: Context) = Ayarlar(c)

    // ---------------------------------------------------------------- Ramazan tarihleri
    private fun hicri(c: Context, t: LocalDate) = Takvim.hicri(t, ayar(c).hicriFark)
    fun ramazanMi(c: Context, t: LocalDate = LocalDate.now()) = hicri(c, t).ay == 8

    /** Bugün Ramazan'daysa içinde bulunulan, değilse bir sonraki Ramazan'ın ilk günü */
    fun ramazanBasi(c: Context, bugun: LocalDate = LocalDate.now()): LocalDate {
        if (ramazanMi(c, bugun)) {
            var t = bugun
            while (ramazanMi(c, t.minusDays(1))) t = t.minusDays(1)
            return t
        }
        var t = bugun.plusDays(1)
        repeat(400) { if (ramazanMi(c, t)) return t; t = t.plusDays(1) }
        return bugun
    }
    /** Ramazan günleri (başından sonuna) */
    fun ramazanGunleri(c: Context, bas: LocalDate = ramazanBasi(c)): List<LocalDate> {
        val l = mutableListOf<LocalDate>(); var t = bas
        while (ramazanMi(c, t) && l.size < 31) { l += t; t = t.plusDays(1) }
        return l
    }
    fun ramazanGunu(c: Context, t: LocalDate = LocalDate.now()) = if (ramazanMi(c, t)) hicri(c, t).gun else 0
    /** Kadir Gecesi: Ramazan'ın 27'sinden önceki gece (tarihi o geceye ait gün) */
    fun kadirGecesi(c: Context, gunler: List<LocalDate>): LocalDate? = gunler.firstOrNull { hicri(c, it.plusDays(1)).gun == 27 && ramazanMi(c, it.plusDays(1)) }

    // ---------------------------------------------------------------- oruç kaydı
    private fun gk(t: LocalDate) = "g_${t.toEpochDay()}"
    fun tur(c: Context, t: LocalDate) = sp(c).getInt(gk(t), YOK)
    fun ayarla(c: Context, t: LocalDate, tur: Int) {
        val eski = tur(c, t)
        if (eski == tur) return
        val e = sp(c).edit()
        if (tur == YOK) e.remove(gk(t)) else e.putInt(gk(t), tur)
        // Kaza orucu tutuldukça borç düşer, kaldırılırsa geri eklenir
        var borc = kazaBorcu(c)
        if (eski == KAZA) borc += 1
        if (tur == KAZA) borc = (borc - 1).coerceAtLeast(0)
        e.putInt("kazaBorcu", borc).apply()
        if (tur != YOK && t == LocalDate.now()) HayirKapisi.ekPuan(c, "oruc_${t.toEpochDay()}", 30)
    }
    fun teravih(c: Context, t: LocalDate) = sp(c).getBoolean("t_${t.toEpochDay()}", false)
    fun teravihAyarla(c: Context, t: LocalDate, v: Boolean) {
        sp(c).edit().putBoolean("t_${t.toEpochDay()}", v).apply()
        if (v && t == LocalDate.now()) HayirKapisi.ekPuan(c, "teravih_${t.toEpochDay()}", 20)
    }
    fun kazaBorcu(c: Context) = sp(c).getInt("kazaBorcu", 0)
    fun kazaBorcuAyarla(c: Context, n: Int) = sp(c).edit().putInt("kazaBorcu", n.coerceIn(0, 9999)).apply()

    /** Bu yılın sayıları: Ramazan, Nafile, Kaza, Teravih */
    fun yilSayilari(c: Context, yil: Int = LocalDate.now().year): IntArray {
        val s = IntArray(4)
        for ((k, v) in sp(c).all) {
            val gun = k.substringAfter('_').toLongOrNull() ?: continue
            if (LocalDate.ofEpochDay(gun).year != yil) continue
            if (k.startsWith("g_") && v is Int && v in 1..3) s[v - 1]++
            if (k.startsWith("t_") && v == true) s[3]++
        }
        return s
    }
    /** En çok tutulan Ramazan orucu (rozet için): içinde bulunulan ya da son Ramazan */
    fun ramazanOrucSayisi(c: Context): Int {
        val bas = if (ramazanMi(c)) ramazanBasi(c) else ramazanBasi(c, LocalDate.now().minusDays(400))
        return ramazanGunleri(c, bas).count { tur(c, it) == RAMAZAN }
    }
    fun toplamTeravih(c: Context) = sp(c).all.count { it.key.startsWith("t_") && it.value == true }

    // ---------------------------------------------------------------- hatırlatmalar
    fun sahurDk(c: Context) = sp(c).getInt("sahurDk", 45)          // 0: kapalı
    fun iftarDk(c: Context) = sp(c).getInt("iftarDk", 15)          // 0: kapalı
    fun teravihHatirlat(c: Context) = sp(c).getBoolean("teravihH", false)
    fun hatirlatmaAcik(c: Context) = sp(c).getBoolean("hatirlat", false)
    fun setSahurDk(c: Context, v: Int) { sp(c).edit().putInt("sahurDk", v).apply(); runCatching { Alarmlar.planla(c) } }
    fun setIftarDk(c: Context, v: Int) { sp(c).edit().putInt("iftarDk", v).apply(); runCatching { Alarmlar.planla(c) } }
    fun setTeravih(c: Context, v: Boolean) { sp(c).edit().putBoolean("teravihH", v).apply(); runCatching { Alarmlar.planla(c) } }
    fun setHatirlatma(c: Context, v: Boolean) { sp(c).edit().putBoolean("hatirlat", v).apply(); runCatching { Alarmlar.planla(c) } }

    // ---------------------------------------------------------------- rehber
    data class Dua(val baslik: String, val arapca: String, val okunus: String, val anlam: String, val kaynak: String)
    val DUALAR = listOf(
        Dua("İftar duası", "اَللّٰهُمَّ لَكَ صُمْتُ وَبِكَ اٰمَنْتُ وَعَلَيْكَ تَوَكَّلْتُ وَعَلٰى رِزْقِكَ اَفْطَرْتُ",
            "Allâhümme leke sumtü ve bike âmentü ve aleyke tevekkeltü ve alâ rızkıke eftartü.",
            "Allah'ım! Senin rızan için oruç tuttum, sana inandım, sana güvendim ve senin rızkınla orucumu açtım.", "Ebû Dâvûd, Savm, 22"),
        Dua("İftarda okunan dua", "ذَهَبَ الظَّمَاُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الْاَجْرُ اِنْ شَاءَ اللّٰهُ",
            "Zehebe'z-zameü vebtelleti'l-urûku ve sebete'l-ecru inşâallah.",
            "Susuzluk gitti, damarlar ıslandı ve inşallah ecir de sabit oldu.", "Ebû Dâvûd, Savm, 22"),
        Dua("Sahur niyeti", "", "Niyet ettim Allah rızası için bugünkü Ramazan orucunu tutmaya.",
            "Niyet kalben yapılır; sahura kalkmak da niyet yerine geçer. Dil ile söylemek güzeldir.", "Niyet, imsaktan önce ya da ertesi gün öğleye kadar yapılabilir"),
        Dua("Kadir Gecesi duası", "اَللّٰهُمَّ اِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنّ۪ي",
            "Allâhümme inneke afüvvün tühibbü'l-afve fa'fü annî.",
            "Allah'ım! Sen affedicisin, affetmeyi seversin; beni affet.", "Tirmizî, Daavât, 84")
    )
    val BOZANLAR = listOf(
        "Bilerek yemek, içmek",
        "Cinsel ilişki",
        "Sigara içmek",
        "Ağızdan ilaç almak",
        "Bilerek ağız dolusu kusmak",
        "Besleyici iğne ya da serum"
    )
    val BOZMAYANLAR = listOf(
        "Unutarak yemek, içmek",
        "Kan aldırmak, tahlil",
        "Göz damlası",
        "Diş fırçalamak (su yutmadan)",
        "Banyo ve yüzme (su yutmadan)",
        "Besleyici olmayan iğne, aşı",
        "İstemeden kusmak",
        "Parfüm, koku sürünmek"
    )
}
