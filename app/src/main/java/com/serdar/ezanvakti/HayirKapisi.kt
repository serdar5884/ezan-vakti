package com.serdar.ezanvakti

import android.content.Context
import java.time.LocalDate

/** Hayır Kapısı: günlük "Bir Nefes" kartları, puan ve gün serisi. */
object HayirKapisi {

    data class Ayet(val sure: String, val s: Int, val ayetler: List<Int>, val arapca: String, val meal: String, val not: String)

    /** Kısa, tam ayetlerden seçki (Gâmidî sesiyle dinlenebilir). */
    val AYETLER = listOf(
        Ayet("Bakara", 2, listOf(152), "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ",
            "Beni anın ki ben de sizi anayım. Bana şükredin, nankörlük etmeyin.",
            "Zikir karşılıksız kalmaz: Kulun Rabbini anması, Rabbinin onu anmasına vesile olur."),
        Ayet("Bakara", 2, listOf(153), "يَا أَيُّهَا الَّذِينَ آمَنُوا اسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ إِنَّ اللَّهَ مَعَ الصَّابِرِينَ",
            "Ey iman edenler! Sabır ve namazla yardım dileyin. Şüphesiz Allah sabredenlerle beraberdir.",
            "Zor zamanlarda iki dayanak gösterilir: sabır ve namaz."),
        Ayet("Bakara", 2, listOf(156), "الَّذِينَ إِذَا أَصَابَتْهُم مُّصِيبَةٌ قَالُوا إِنَّا لِلَّهِ وَإِنَّا إِلَيْهِ رَاجِعُونَ",
            "Onlar, başlarına bir musibet geldiğinde: \"Biz Allah'a aidiz ve O'na döneceğiz\" derler.",
            "Kayıp ve sıkıntı anlarında müminin sözü teslimiyet ve tevekküldür."),
        Ayet("Bakara", 2, listOf(201), "وَمِنْهُم مَّن يَقُولُ رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            "Onlardan bazıları da: \"Rabbimiz! Bize dünyada iyilik ver, ahirette de iyilik ver ve bizi ateş azabından koru\" der.",
            "Dünyayı ve ahireti birlikte isteyen, dengeli bir duanın örneği."),
        Ayet("Âl-i İmrân", 3, listOf(8), "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً إِنَّكَ أَنتَ الْوَهَّابُ",
            "Rabbimiz! Bizi doğru yola ilettikten sonra kalplerimizi kaydırma. Bize katından rahmet bağışla. Şüphesiz sen çok bağışlayansın.",
            "Hidayet bir kere kazanılıp bitmez; onda sebat için dua edilir."),
        Ayet("Âl-i İmrân", 3, listOf(31), "قُلْ إِن كُنتُمْ تُحِبُّونَ اللَّهَ فَاتَّبِعُونِي يُحْبِبْكُمُ اللَّهُ وَيَغْفِرْ لَكُمْ ذُنُوبَكُمْ وَاللَّهُ غَفُورٌ رَّحِيمٌ",
            "De ki: \"Allah'ı seviyorsanız bana uyun ki Allah da sizi sevsin ve günahlarınızı bağışlasın. Allah çok bağışlayan, çok merhamet edendir.\"",
            "Allah sevgisinin göstergesi, Peygamberimizin yolunu izlemektir."),
        Ayet("Âl-i İmrân", 3, listOf(139), "وَلَا تَهِنُوا وَلَا تَحْزَنُوا وَأَنتُمُ الْأَعْلَوْنَ إِن كُنتُم مُّؤْمِنِينَ",
            "Gevşemeyin, üzülmeyin. Eğer gerçekten iman ediyorsanız en üstün olan sizsiniz.",
            "İman, insana yılgınlığa karşı güç ve ümit verir."),
        Ayet("Nisâ", 4, listOf(28), "يُرِيدُ اللَّهُ أَن يُخَفِّفَ عَنكُمْ وَخُلِقَ الْإِنسَانُ ضَعِيفًا",
            "Allah yükünüzü hafifletmek ister. Çünkü insan zayıf yaratılmıştır.",
            "Din kolaylıktır; Allah kullarına güçlerinin üstünde yük yüklemez."),
        Ayet("İbrâhîm", 14, listOf(7), "وَإِذْ تَأَذَّنَ رَبُّكُمْ لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ وَلَئِن كَفَرْتُمْ إِنَّ عَذَابِي لَشَدِيدٌ",
            "Hani Rabbiniz şöyle bildirmişti: \"Şükrederseniz elbette size nimetimi artırırım; nankörlük ederseniz azabım çok çetindir.\"",
            "Şükür nimeti korur ve çoğaltır."),
        Ayet("Ra'd", 13, listOf(28), "الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ اللَّهِ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            "Onlar iman edenler ve kalpleri Allah'ı anmakla huzura erenlerdir. Bilin ki kalpler ancak Allah'ı anmakla huzur bulur.",
            "Gerçek huzurun kaynağı Allah'ı anmaktır."),
        Ayet("Nahl", 16, listOf(128), "إِنَّ اللَّهَ مَعَ الَّذِينَ اتَّقَوا وَّالَّذِينَ هُم مُّحْسِنُونَ",
            "Şüphesiz Allah, kendisine karşı gelmekten sakınanlarla ve iyilik yapanlarla beraberdir.",
            "Takva ve ihsan, Allah'ın yardımını ve beraberliğini kazandırır."),
        Ayet("Tâhâ", 20, listOf(25, 26), "قَالَ رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي",
            "Musa: \"Rabbim! Gönlüme ferahlık ver, işimi bana kolaylaştır\" dedi.",
            "Her zor işe başlarken okunabilecek güzel bir dua."),
        Ayet("Furkân", 25, listOf(74), "وَالَّذِينَ يَقُولُونَ رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ وَاجْعَلْنَا لِلْمُتَّقِينَ إِمَامًا",
            "Onlar: \"Rabbimiz! Bize eşlerimizden ve nesillerimizden göz aydınlığı olacak kimseler bağışla ve bizi takva sahiplerine önder kıl\" derler.",
            "Aile için edilecek en güzel dualardan biri."),
        Ayet("Şuarâ", 26, listOf(80), "وَإِذَا مَرِضْتُ فَهُوَ يَشْفِينِ",
            "Hastalandığımda bana şifa veren O'dur.",
            "Şifa sebeplerle gelir ama asıl şifa veren Allah'tır."),
        Ayet("Ankebût", 29, listOf(69), "وَالَّذِينَ جَاهَدُوا فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا وَإِنَّ اللَّهَ لَمَعَ الْمُحْسِنِينَ",
            "Bizim uğrumuzda çaba gösterenleri elbette yollarımıza ileteceğiz. Şüphesiz Allah iyilik yapanlarla beraberdir.",
            "Samimi çaba, doğru yolun kapılarını açar."),
        Ayet("Ahzâb", 33, listOf(41, 42), "يَا أَيُّهَا الَّذِينَ آمَنُوا اذْكُرُوا اللَّهَ ذِكْرًا كَثِيرًا ۝ وَسَبِّحُوهُ بُكْرَةً وَأَصِيلًا",
            "Ey iman edenler! Allah'ı çokça anın. Sabah akşam O'nu tesbih edin.",
            "Zikir yalnız belli vakitlere değil, günün tamamına yayılmalıdır."),
        Ayet("Ahzâb", 33, listOf(56), "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ يَا أَيُّهَا الَّذِينَ آمَنُوا صَلُّوا عَلَيْهِ وَسَلِّمُوا تَسْلِيمًا",
            "Şüphesiz Allah ve melekleri Peygamber'e salat ederler. Ey iman edenler! Siz de ona salat edin ve tam bir teslimiyetle selam verin.",
            "Salavat getirmek, Allah'ın ve meleklerin yaptığına katılmaktır."),
        Ayet("Fussilet", 41, listOf(34), "وَلَا تَسْتَوِي الْحَسَنَةُ وَلَا السَّيِّئَةُ ادْفَعْ بِالَّتِي هِيَ أَحْسَنُ فَإِذَا الَّذِي بَيْنَكَ وَبَيْنَهُ عَدَاوَةٌ كَأَنَّهُ وَلِيٌّ حَمِيمٌ",
            "İyilikle kötülük bir olmaz. Sen kötülüğü en güzel şekilde sav. O zaman seninle arasında düşmanlık bulunan kimse sıcak bir dost oluverir.",
            "Kötülüğe iyilikle karşılık vermek, düşmanlığı dostluğa çevirir."),
        Ayet("Hucurât", 49, listOf(10), "إِنَّمَا الْمُؤْمِنُونَ إِخْوَةٌ فَأَصْلِحُوا بَيْنَ أَخَوَيْكُمْ وَاتَّقُوا اللَّهَ لَعَلَّكُمْ تُرْحَمُونَ",
            "Müminler ancak kardeştir. Öyleyse kardeşlerinizin arasını düzeltin ve Allah'tan sakının ki size merhamet edilsin.",
            "Küsleri barıştırmak, ayetin doğrudan emrettiği bir iyiliktir."),
        Ayet("Zâriyât", 51, listOf(56), "وَمَا خَلَقْتُ الْجِنَّ وَالْإِنسَ إِلَّا لِيَعْبُدُونِ",
            "Ben cinleri ve insanları ancak bana kulluk etsinler diye yarattım.",
            "Hayatın anlamını özetleyen ayet: kulluk."),
        Ayet("Rahmân", 55, listOf(13), "فَبِأَيِّ آلَاءِ رَبِّكُمَا تُكَذِّبَانِ",
            "O hâlde Rabbinizin hangi nimetlerini yalanlayabilirsiniz?",
            "Sûrede 31 kez tekrarlanır; her tekrarında nimetleri hatırlatır."),
        Ayet("Duhâ", 93, listOf(3), "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ",
            "Rabbin seni bırakmadı ve sana darılmadı.",
            "Sıkıntılı günlerde kalbe teselli veren bir müjde."),
        Ayet("Duhâ", 93, listOf(5), "وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰ",
            "Rabbin sana mutlaka verecek ve sen razı olacaksın.",
            "Sabredenlere Allah'ın ikramı umudu."),
        Ayet("İnşirâh", 94, listOf(5, 6), "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا",
            "Şüphesiz zorlukla beraber bir kolaylık vardır. Evet, zorlukla beraber bir kolaylık vardır.",
            "İki kez tekrarlanır: Her zorluğun yanında mutlaka bir kolaylık vardır."),
        Ayet("Asr", 103, listOf(1, 2, 3), "وَالْعَصْرِ ۝ إِنَّ الْإِنسَانَ لَفِي خُسْرٍ ۝ إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ",
            "Asra andolsun ki insan gerçekten ziyandadır. Ancak iman edip salih amel işleyenler, birbirlerine hakkı ve sabrı tavsiye edenler başka.",
            "İmam Şâfiî: \"İnsanlar yalnız bu sûreyi düşünselerdi onlara yeterdi.\""),
        Ayet("İhlâs", 112, listOf(1, 2, 3, 4), "قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ",
            "De ki: O Allah birdir. Allah sameddir. Doğurmamış ve doğmamıştır. Hiçbir şey O'na denk değildir.",
            "Peygamberimiz bu sûrenin Kur'an'ın üçte birine denk olduğunu bildirmiştir.")
    )

    sealed class Kart {
        data class AyetK(val a: Ayet) : Kart()
        data class HadisK(val h: Hadis) : Kart()
        data class EsmaK(val e: Esma) : Kart()
        data class DuaK(val d: Dua) : Kart()
        data class Soru(val e: Esma, val secenekler: List<String>, val dogru: Int) : Kart()
    }

    /** Günün 7 kartı: ayet, hadis, esmâ, dua, ayet, hadis, soru (tarihe göre sabit). */
    fun gununKartlari(gun: LocalDate = LocalDate.now()): List<Kart> {
        val r = java.util.Random(gun.toEpochDay() * 31 + 7)
        fun <T> sec(l: List<T>) = l[r.nextInt(l.size)]
        val a1 = sec(AYETLER); var a2 = sec(AYETLER); while (a2 == a1) a2 = sec(AYETLER)
        val h1 = sec(Hadisler.LISTE.filter { it.metin.length < 260 }); var h2 = sec(Hadisler.LISTE.filter { it.metin.length < 260 })
        while (h2 == h1) h2 = sec(Hadisler.LISTE)
        val esma = sec(Esmalar.liste.drop(1))
        val dualar = Dualar.liste + Dualar.GUNLUK
        val dua = sec(dualar)
        var soruE = sec(Esmalar.liste.drop(1)); while (soruE == esma) soruE = sec(Esmalar.liste.drop(1))
        val yanlis = Esmalar.liste.drop(1).filter { it != soruE }.shuffled(r).take(2).map { it.anlam }
        val sec3 = (yanlis + soruE.anlam).shuffled(r)
        return listOf(Kart.AyetK(a1), Kart.HadisK(h1), Kart.EsmaK(esma), Kart.DuaK(dua), Kart.AyetK(a2), Kart.HadisK(h2),
            Kart.Soru(soruE, sec3, sec3.indexOf(soruE.anlam)))
    }

    // ---------------------------------------------------------------- puan & seri
    private fun sp(c: Context) = c.getSharedPreferences("hayir_kapisi", Context.MODE_PRIVATE)
    fun puan(c: Context) = sp(c).getInt("puan", 0)
    fun bugunTamam(c: Context) = sp(c).getLong("sonGun", -1) == LocalDate.now().toEpochDay()
    /** Güncel seri: dün ya da bugün tamamlandıysa sürer. Haftada bir gün atlanabilir (telafi hakkı). */
    fun seri(c: Context): Int {
        val son = sp(c).getLong("sonGun", -1); val bugun = LocalDate.now().toEpochDay()
        return when {
            son == bugun || son == bugun - 1 -> sp(c).getInt("seri", 0)
            son == bugun - 2 && telafiVar(c) -> sp(c).getInt("seri", 0)
            else -> 0
        }
    }
    private fun hafta() = LocalDate.now().toEpochDay() / 7
    fun telafiVar(c: Context) = sp(c).getLong("telafiHafta", -1) != hafta()
    fun enUzunSeri(c: Context) = sp(c).getInt("enUzun", 0)

    /** Bir Nefes tamamlandı: puan ve seri güncellenir; kazanılan puanı döndürür. */
    fun tamamla(c: Context, soruDogru: Boolean): Int {
        if (bugunTamam(c)) return 0
        val bugun = LocalDate.now().toEpochDay()
        if (sp(c).getLong("sonGun", -1) == bugun - 2 && telafiVar(c)) sp(c).edit().putLong("telafiHafta", hafta()).apply()
        val yeniSeri = seri(c) + 1
        var kazanc = 50 + (if (soruDogru) 10 else 0)
        if (bugunOzel()) kazanc *= 2
        artir(c, "say_nefes"); if (soruDogru) artir(c, "say_dogru")
        if (LocalDate.now().dayOfWeek == java.time.DayOfWeek.FRIDAY) artir(c, "say_cuma")
        sp(c).edit().putLong("sonGun", bugun).putInt("seri", yeniSeri)
            .putInt("enUzun", maxOf(enUzunSeri(c), yeniSeri)).putInt("puan", puan(c) + kazanc)
            .putInt("bugunKazanc", kazanc).apply()
        return kazanc
    }
    fun bugunKazanc(c: Context) = if (bugunTamam(c)) sp(c).getInt("bugunKazanc", 0) else 0

    // ---------------------------------------------------------------- günlük görevler
    data class Gorev(val id: String, val ikon: String, val ad: String, val puan: Int)
    val GOREVLER = listOf(
        Gorev("kuran", "📖", "Kur'an'dan bir sûre oku", 20),
        Gorev("okuma", "📗", "Günlük okuma planını tamamla", 25),
        Gorev("zikir", "📿", "33 zikir çek", 20),
        Gorev("ders", "ا", "Ezber ya da Elif-Bâ çalış", 15),
        Gorev("dua", "🤲", "Günün duasını oku", 5),
        Gorev("paylas", "↗", "Bir güzelliği paylaş", 5)
    )
    private fun gKey(id: String) = "g_${LocalDate.now().toEpochDay()}_$id"
    fun gorevYapildi(c: Context, id: String) = sp(c).getBoolean(gKey(id), false)
    /** Görev tamamlandı: puan bir kez eklenir. */
    fun gorev(c: Context, id: String): Boolean {
        if (gorevYapildi(c, id)) return false
        val g = GOREVLER.firstOrNull { it.id == id } ?: return false
        val p = if (bugunOzel()) g.puan * 2 else g.puan
        sp(c).edit().putBoolean(gKey(id), true).putInt("puan", puan(c) + p).apply()
        artir(c, "say_$id")
        return true
    }
    /** Görev listesinde olmayan bir iş için bir kerelik puan (anahtar başına bir kez) */
    fun ekPuan(c: Context, anahtar: String, miktar: Int) {
        val k = "ek_$anahtar"
        if (sp(c).getBoolean(k, false)) return
        val p = if (bugunOzel()) miktar * 2 else miktar
        sp(c).edit().putBoolean(k, true).putInt("puan", puan(c) + p).apply()
    }
    fun zikirSay(c: Context) {
        val k = "z_${LocalDate.now().toEpochDay()}"; val n = sp(c).getInt(k, 0) + 1
        sp(c).edit().putInt(k, n).apply()
        if (n >= 33) gorev(c, "zikir")
    }
    /** Kılınan namazlara göre puan: her vakit 10, beşi tamamsa +20 (işaret kaldırılırsa geri alınır). */
    fun namazPuani(c: Context): Int {
        val g = Takip.gun(c, LocalDate.now()); val n = g.count { it == 1 }
        var p = n * 10 + if (n == 5) 20 else 0
        if (bugunOzel()) p *= 2
        val k = "np_${LocalDate.now().toEpochDay()}"; val eski = sp(c).getInt(k, 0)
        if (p != eski) sp(c).edit().putInt(k, p).putInt("puan", (puan(c) + p - eski).coerceAtLeast(0)).apply()
        return n
    }
    fun bugunToplam(c: Context): Int {
        val gun = LocalDate.now().toEpochDay(); val ozel = if (bugunOzel()) 2 else 1
        return bugunKazanc(c) + sp(c).getInt("np_$gun", 0) + GOREVLER.filter { gorevYapildi(c, it.id) }.sumOf { it.puan * ozel }
    }

    /** Cuma ve kandil/bayram günleri çift puan */
    fun bugunOzel(): Boolean = LocalDate.now().dayOfWeek == java.time.DayOfWeek.FRIDAY

    // ---------------------------------------------------------------- kademeler
    data class Kademe(val ikon: String, val ad: String, val esik: Int)
    val KADEMELER = listOf(Kademe("✦", "Kıvılcım", 0), Kademe("🪔", "Kandil", 300), Kademe("🏮", "Fener", 1000),
        Kademe("☾", "Hilal", 2500), Kademe("◐", "Bedir", 5000), Kademe("☀", "Nur", 10000))
    fun kademe(p: Int) = KADEMELER.last { p >= it.esik }
    fun sonrakiKademe(p: Int) = KADEMELER.firstOrNull { it.esik > p }

    // ---------------------------------------------------------------- rozetler
    private fun artir(c: Context, k: String) = sp(c).edit().putInt(k, sp(c).getInt(k, 0) + 1).apply()
    fun sayac(c: Context, k: String) = sp(c).getInt(k, 0)

    data class Rozet(val id: String, val ikon: String, val ad: String, val aciklama: String, val hedef: Int, val ilerleme: (Context) -> Int)

    private fun sabahSayisi(c: Context): Int { var n = 0; var d = LocalDate.now(); repeat(400) { if (Takip.gun(c, d)[0] == 1) n++; d = d.minusDays(1) }; return n }
    private fun besVakitSerisi(c: Context): Int {
        var d = LocalDate.now(); if (Takip.gun(c, d).count { it == 1 } < 5) d = d.minusDays(1)
        var n = 0; while (n < 60 && Takip.gun(c, d).all { it == 1 }) { n++; d = d.minusDays(1) }; return n
    }

    val ROZETLER = listOf(
        Rozet("ilk", "🌱", "İlk Adım", "İlk Bir Nefes'ini tamamla", 1) { sayac(it, "say_nefes") },
        Rozet("hafta", "🌿", "Haftanın Dostu", "7 gün üst üste Bir Nefes", 7) { maxOf(seri(it), enUzunSeri(it)) },
        Rozet("erbain", "🌳", "Erbaîn", "40 gün üst üste Bir Nefes", 40) { maxOf(seri(it), enUzunSeri(it)) },
        Rozet("sabah", "🌅", "Sabah Yıldızı", "30 sabah namazını işaretle", 30) { sabahSayisi(it) },
        Rozet("besvakit", "🕌\uFE0E", "Beş Vakit", "7 gün üst üste 5 vakit", 7) { besVakitSerisi(it) },
        Rozet("zakir", "📿", "Zâkir", "30 gün zikir görevini yap", 30) { sayac(it, "say_zikir") },
        Rozet("kuran", "📖", "Kur'an Dostu", "30 gün Kur'an'dan oku", 30) { sayac(it, "say_kuran") },
        Rozet("ramazan", "🌙", "Ramazan Orucu", "Bir Ramazan'ın tamamını oruçlu geçir", 29) { Oruc.ramazanOrucSayisi(it) },
        Rozet("teravih", "🕌", "Teravih Ehli", "20 gece teravih kıl", 20) { Oruc.toplamTeravih(it) },
        Rozet("okumaseri", "📗", "Düzenli Okuyucu", "Okuma planını 7 gün üst üste tamamla", 7) { OkumaPlani.enUzunSeri(it) },
        Rozet("hatimehli", "📜", "Hatim Ehli", "Kur'an'ı baştan sona bir kez hatmet", 1) { Hatim.tamamlanan(it) },
        Rozet("talebe", "✒\uFE0E", "Talebe", "20 gün ezber ya da ders çalış", 20) { sayac(it, "say_ders") },
        Rozet("bilgin", "💡", "Meraklı Talebe", "Günün sorusunu 30 kez doğru bil", 30) { sayac(it, "say_dogru") },
        Rozet("elci", "↗", "Hayır Elçisi", "10 gün bir güzelliği paylaş", 10) { sayac(it, "say_paylas") },
        Rozet("cuma", "🕋", "Cuma Bereketi", "4 cuma günü Bir Nefes al", 4) { sayac(it, "say_cuma") },
        Rozet("nur", "☀", "Nur", "Nur kademesine ulaş", 10000) { puan(it) }
    )
    fun kazanildi(c: Context, r: Rozet) = sp(c).getLong("rozet_${r.id}", -1) >= 0
    fun kazanmaTarihi(c: Context, r: Rozet): LocalDate? = sp(c).getLong("rozet_${r.id}", -1).takeIf { it >= 0 }?.let { LocalDate.ofEpochDay(it) }
    /** Yeni kazanılan rozetleri kaydedip döndürür. */
    fun rozetKontrol(c: Context): List<Rozet> {
        val yeni = ROZETLER.filter { !kazanildi(c, it) && it.ilerleme(c) >= it.hedef }
        if (yeni.isNotEmpty()) sp(c).edit().apply { yeni.forEach { putLong("rozet_${it.id}", LocalDate.now().toEpochDay()) } }.apply()
        return yeni
    }
    /** Kademe yükseldiyse yeni kademeyi döndürür (bir kez). */
    fun kademeKontrol(c: Context): Kademe? {
        val k = kademe(puan(c)); val eski = sp(c).getString("sonKademe", null)
        if (eski == k.ad) return null
        sp(c).edit().putString("sonKademe", k.ad).apply()
        return if (eski == null) null else k
    }
}
