package com.serdar.ezanvakti

import android.content.Context

/**
 * Namaz dualarını ezberleme: Sübhâneke, Ettehiyyâtü, Salli-Bârik, Kunut duaları; ayrıca Serhendî hatme duası (HatmeDuasi.kt).
 * Metinler Namaz Rehberi'ndekilerle aynıdır (Diyanet anlatımı), ezber için bölümlere ayrılmıştır.
 * Rabbenâ duaları Kur'an ayeti olduğundan Kur'an ezberiyle açılır (hafız sesi, tecvid, Kur'an'a özel kontrol).
 */
object DuaEzber {
    data class Parca(val arapca: String, val okunus: String, val anlam: String)

    /** ayet != null ise dua bir Kur'an ayetidir: Kur'an ezberiyle açılır */
    data class Dua(val id: String, val ad: String, val alt: String, val parcalar: List<Parca> = emptyList(),
                   val ayet: MesurAyetler.Ayet? = null)

    val LISTE: List<Dua> = listOf(
        Dua("subhaneke", "Sübhâneke", "Namazın başında", listOf(
            Parca("سُبْحَانَكَ اللّٰهُمَّ وَبِحَمْدِكَ وَتَبَارَكَ اسْمُكَ",
                "Sübhânekellâhümme ve bi hamdik, ve tebârekesmük,",
                "Allah'ım! Seni her türlü eksiklikten uzak tutar, sana hamd ederim. Adın mübarektir,"),
            Parca("وَتَعَالٰى جَدُّكَ وَجَلَّ ثَنَاؤُكَ وَلَا إِلٰهَ غَيْرُكَ",
                "ve teâlâ ceddük, ve celle senâük, ve lâ ilâhe ğayrük.",
                "şanın yücedir, övgün uludur. Senden başka ilah yoktur."))),
        Dua("tahiyyat", "Ettehiyyâtü", "Oturuşlarda", listOf(
            Parca("التَّحِيَّاتُ لِلّٰهِ وَالصَّلَوَاتُ وَالطَّيِّبَاتُ",
                "Ettehiyyâtü lillâhi vessalevâtü vettayyibât.",
                "Bütün dualar, ibadetler ve güzel sözler Allah'a aittir."),
            Parca("السَّلَامُ عَلَيْكَ أَيُّهَا النَّبِيُّ وَرَحْمَةُ اللّٰهِ وَبَرَكَاتُهُ",
                "Esselâmü aleyke eyyühen-nebiyyü ve rahmetullâhi ve berakâtüh.",
                "Ey Peygamber! Allah'ın selamı, rahmeti ve bereketi sana olsun."),
            Parca("السَّلَامُ عَلَيْنَا وَعَلٰى عِبَادِ اللّٰهِ الصَّالِحِينَ",
                "Esselâmü aleynâ ve alâ ibâdillâhis-sâlihîn.",
                "Selam bize ve Allah'ın salih kullarına olsun."),
            Parca("أَشْهَدُ أَنْ لَا إِلٰهَ إِلَّا اللّٰهُ وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ",
                "Eşhedü en lâ ilâhe illallâh ve eşhedü enne Muhammeden abdühû ve rasûlüh.",
                "Şahitlik ederim ki Allah'tan başka ilah yoktur; yine şahitlik ederim ki Muhammed O'nun kulu ve elçisidir."))),
        Dua("salli", "Allâhümme Salli", "Son oturuşta", listOf(
            Parca("اللّٰهُمَّ صَلِّ عَلٰى مُحَمَّدٍ وَعَلٰى آلِ مُحَمَّدٍ",
                "Allâhümme salli alâ Muhammedin ve alâ âli Muhammed.",
                "Allah'ım! Muhammed'e ve ailesine rahmet et,"),
            Parca("كَمَا صَلَّيْتَ عَلٰى إِبْرَاهِيمَ وَعَلٰى آلِ إِبْرَاهِيمَ إِنَّكَ حَمِيدٌ مَجِيدٌ",
                "Kemâ salleyte alâ İbrâhîme ve alâ âli İbrâhîm. İnneke hamîdün mecîd.",
                "İbrahim'e ve ailesine rahmet ettiğin gibi. Şüphesiz sen övülmeye layıksın, şanı yücesin."))),
        Dua("barik", "Allâhümme Bârik", "Son oturuşta", listOf(
            Parca("اللّٰهُمَّ بَارِكْ عَلٰى مُحَمَّدٍ وَعَلٰى آلِ مُحَمَّدٍ",
                "Allâhümme bârik alâ Muhammedin ve alâ âli Muhammed.",
                "Allah'ım! Muhammed'e ve ailesine bereket ver,"),
            Parca("كَمَا بَارَكْتَ عَلٰى إِبْرَاهِيمَ وَعَلٰى آلِ إِبْرَاهِيمَ إِنَّكَ حَمِيدٌ مَجِيدٌ",
                "Kemâ bârekte alâ İbrâhîme ve alâ âli İbrâhîm. İnneke hamîdün mecîd.",
                "İbrahim'e ve ailesine bereket verdiğin gibi. Şüphesiz sen övülmeye layıksın, şanı yücesin."))),
        Dua("rabbena1", "Rabbenâ Âtinâ", "Bakara 201", ayet = MesurAyetler.Ayet("Rabbenâ Âtinâ", 2, 201, 201, emptyList())),
        Dua("rabbena2", "Rabbenağfirlî", "İbrâhîm 41", ayet = MesurAyetler.Ayet("Rabbenağfirlî", 14, 41, 41, emptyList())),
        Dua("kunut1", "Kunut 1: Allâhümme innâ", "Vitirde", listOf(
            Parca("اللّٰهُمَّ إِنَّا نَسْتَعِينُكَ وَنَسْتَغْفِرُكَ وَنَسْتَهْدِيكَ",
                "Allâhümme innâ nesteînüke ve nestağfirüke ve nestehdîk.",
                "Allah'ım! Senden yardım ister, günahlarımızın bağışlanmasını ve hidayet dileriz."),
            Parca("وَنُؤْمِنُ بِكَ وَنَتُوبُ إِلَيْكَ وَنَتَوَكَّلُ عَلَيْكَ",
                "Ve nü'minü bike ve netûbü ileyk. Ve netevekkelü aleyk.",
                "Sana inanır, sana tövbe eder, sana dayanırız."),
            Parca("وَنُثْنِي عَلَيْكَ الْخَيْرَ كُلَّهُ نَشْكُرُكَ وَلَا نَكْفُرُكَ",
                "Ve nüsnî aleykel-hayra küllehû neşkürük. Ve lâ nekfürük.",
                "Bütün hayırlarla seni överiz; sana şükreder, nankörlük etmeyiz."),
            Parca("وَنَخْلَعُ وَنَتْرُكُ مَنْ يَفْجُرُكَ",
                "Ve nahleu ve netrükü men yefcürük.",
                "Sana karşı geleni bırakırız."))),
        Dua("kunut2", "Kunut 2: Allâhümme iyyâke", "Vitirde", listOf(
            Parca("اللّٰهُمَّ إِيَّاكَ نَعْبُدُ وَلَكَ نُصَلِّي وَنَسْجُدُ",
                "Allâhümme iyyâke na'büdü ve leke nusallî ve nescüdü.",
                "Allah'ım! Yalnız sana kulluk eder, senin için namaz kılar ve secde ederiz."),
            Parca("وَإِلَيْكَ نَسْعٰى وَنَحْفِدُ نَرْجُو رَحْمَتَكَ وَنَخْشٰى عَذَابَكَ",
                "Ve ileyke nes'â ve nahfidü. Nercû rahmeteke ve nahşâ azâbek.",
                "Sana koşar, sana yaklaşırız. Rahmetini umar, azabından korkarız."),
            Parca("إِنَّ عَذَابَكَ بِالْكُفَّارِ مُلْحِقٌ",
                "İnne azâbeke bil-küffâri mülhık.",
                "Şüphesiz azabın kâfirlere ulaşacaktır."))),
        Dua("hatme", "Serhendî Hatme Duası", "Hatmeden sonra", HatmeDuasi.PARCALAR)
    )

    /** Namaz duası değilse başlıkta görünen tür */
    fun tur(d: Dua) = if (d.id == "hatme") "Hatme duası" else "Namaz duası"

    fun bul(id: String) = LISTE.firstOrNull { it.id == id }

    private fun sp(ctx: Context) = ctx.getSharedPreferences("dua_ezber", Context.MODE_PRIVATE)

    fun dogruSayisi(ctx: Context, id: String, parca: Int) = sp(ctx).getInt("d_${id}_$parca", 0)
    fun ezberlendi(ctx: Context, id: String, parca: Int) = dogruSayisi(ctx, id, parca) >= Ezber.tekrarHedefi(ctx)
    fun ezberlenenSayi(ctx: Context, d: Dua): Int =
        if (d.ayet != null) (d.ayet.bas..d.ayet.son).count { Ezber.ezberlendi(ctx, d.ayet.sure, it) }
        else d.parcalar.indices.count { ezberlendi(ctx, d.id, it) }
    fun toplam(d: Dua) = if (d.ayet != null) d.ayet.son - d.ayet.bas + 1 else d.parcalar.size

    fun dogruOkundu(ctx: Context, id: String, parca: Int) =
        sp(ctx).edit().putInt("d_${id}_$parca", dogruSayisi(ctx, id, parca) + 1).apply()
    /** Hatalı okuma sayacı sıfırlar: ezber için art arda hatasız okumak gerekir */
    fun hataliOkundu(ctx: Context, id: String, parca: Int) {
        if (!ezberlendi(ctx, id, parca)) sp(ctx).edit().putInt("d_${id}_$parca", 0).apply()
    }
    fun sifirla(ctx: Context, id: String) {
        val e = sp(ctx).edit(); bul(id)?.parcalar?.indices?.forEach { e.remove("d_${id}_$it") }; e.apply()
    }
}
