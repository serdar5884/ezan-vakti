package com.serdar.ezanvakti

import android.content.Context

class Ayarlar(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("ezan", Context.MODE_PRIVATE)

    /** Önceden seçilen konumlar: "ad|enlem|boylam|il" satırları */
    var sonKonumlar: List<String>
        get() = (sp.getString("sonKonumlar", "") ?: "").split("\n").filter { it.count { c -> c == '|' } == 3 }
        set(v) = sp.edit().putString("sonKonumlar", v.joinToString("\n")).apply()

    fun konumGecmiseEkle() {
        val ad = konumAdi.replace(" (Konumum)", "")
        val l = sonKonumlar.filter { it.substringBefore('|') != ad }
        sonKonumlar = (listOf("$ad|$enlem|$boylam|$il") + l).take(15)
    }

    var konumAdi: String
        get() = sp.getString("konumAdi", "İstanbul")!!
        set(v) = sp.edit().putString("konumAdi", v).apply()
    var enlem: Double
        get() = sp.getFloat("enlem", 41.0082f).toDouble()
        set(v) = sp.edit().putFloat("enlem", v.toFloat()).apply()
    var boylam: Double
        get() = sp.getFloat("boylam", 28.9784f).toDouble()
        set(v) = sp.edit().putFloat("boylam", v.toFloat()).apply()
    var ilkAcilis: Boolean
        get() = sp.getBoolean("ilkAcilis", true)
        set(v) = sp.edit().putBoolean("ilkAcilis", v).apply()
    /** "Hayırla Geldiniz" ekranının en son gösterildiği sürüm (versionCode); güncellemeden sonra bir kez gösterilir */
    var karsilamaSurum: Long
        get() = sp.getLong("karsilamaSurum", 0L)
        set(v) = sp.edit().putLong("karsilamaSurum", v).apply()

    /** Uygulamanın ekranda en son görüldüğü an (saat, ms): açılış karşılaması uzun aradan sonra gösterilir. Senkrona girmez. */
    var sonGorulme: Long
        get() = sp.getLong("sonGorulme", 0L)
        set(v) = sp.edit().putLong("sonGorulme", v).apply()

    /** Ana sayfanın üstünde en son kalınan görünüm (FotoVakit.SIRA); uygulama onunla açılır. Senkrona girmez. */
    var anaGorunum: String
        get() = sp.getString("anaGorunum", "") ?: ""
        set(v) = sp.edit().putString("anaGorunum", v).apply()

    /** Hicri tarih düzeltmesi (gün, -2..+2) */
    var hicriFark: Int
        get() = sp.getInt("hicriFark", 1)
        set(v) = sp.edit().putInt("hicriFark", v).apply()

    /** Serhend/Diyanet karşılaştırmasına göre varsayılan düzeltme (dk): İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı */
    private val VARSAYILAN_DUZELTME = intArrayOf(0, 0, 0, 0, 0, 0)
    fun duzeltme(i: Int) = sp.getInt("duz$i", VARSAYILAN_DUZELTME[i])
    fun setDuzeltme(i: Int, v: Int) = sp.edit().putInt("duz$i", v).apply()
    fun duzeltmeler() = IntArray(6) { duzeltme(it) }

    /** Vakit girince bildirim (varsayılan: öğle, ikindi, akşam, yatsı açık) */
    fun bildirim(i: Int) = sp.getBoolean("bil$i", i >= 2)
    fun setBildirim(i: Int, v: Boolean) = sp.edit().putBoolean("bil$i", v).apply()

    /** Vakitten önce hatırlatma (dk, 0 = kapalı) */
    fun onceDk(i: Int) = sp.getInt("once$i", 0)
    fun setOnceDk(i: Int, v: Int) = sp.edit().putInt("once$i", v).apply()

    /** Önceden hatırlatma gelince kalan süre sesli söylensin ("Ezana on dakika kaldı"). Varsayılan kapalı. */
    var sesliUyari: Boolean
        get() = sp.getBoolean("sesliUyari", false)
        set(v) = sp.edit().putBoolean("sesliUyari", v).apply()

    /** Kadınlar için özel gün (hayız/nifas) modu: vakit bildirimi, ezan ve hatırlatmalar susar */
    var ozelGun: Boolean
        get() = sp.getBoolean("ozelGun", false)
        set(v) = sp.edit().putBoolean("ozelGun", v).apply()

    var cumaHatirlat: Boolean
        get() = sp.getBoolean("cuma", true)
        set(v) = sp.edit().putBoolean("cuma", v).apply()

    var titresim: Boolean
        get() = sp.getBoolean("titresim", true)
        set(v) = sp.edit().putBoolean("titresim", v).apply()

    // Zikirmatik
    var zikirSayi: Int
        get() = sp.getInt("zikirSayi", 0)
        set(v) = sp.edit().putInt("zikirSayi", v).apply()
    var zikirHedef: Int
        get() = sp.getInt("zikirHedef", 33)
        set(v) = sp.edit().putInt("zikirHedef", v).apply()
    var zikirAdi: String
        get() = sp.getString("zikirAdi", "Sübhânallah")!!
        set(v) = sp.edit().putString("zikirAdi", v).apply()
    var zikirToplam: Int
        get() = sp.getInt("zikirToplam", 0)
        set(v) = sp.edit().putInt("zikirToplam", v).apply()

    // Pusula kalibrasyonu (sert/yumuşak demir düzeltmesi)
    var magKalibre: Boolean
        get() = sp.getBoolean("magKal", false)
        set(v) = sp.edit().putBoolean("magKal", v).apply()
    var magKaynak: Int
        get() = sp.getInt("magKaynak", 0)
        set(v) = sp.edit().putInt("magKaynak", v).apply()
    fun magOfset(i: Int) = sp.getFloat("magOf$i", 0f)
    fun magOlcek(i: Int) = sp.getFloat("magOl$i", 1f)
    fun magKaydet(ofset: FloatArray, olcek: FloatArray, kaynak: Int) {
        val e = sp.edit()
        for (i in 0 until 3) { e.putFloat("magOf$i", ofset[i]); e.putFloat("magOl$i", olcek[i]) }
        e.putInt("magKaynak", kaynak).putBoolean("magKal", true).apply()
    }
    var pusulaDuzeltme: Int
        get() = sp.getInt("pusDuz", 0)
        set(v) = sp.edit().putInt("pusDuz", v).apply()

    /** 1 erkek (varsayılan), 2 kadın (0 = eski kayıt): varsayılan tema, tema sırası ve namaz rehberi resimleri buna göre */
    var cinsiyet: Int
        get() = sp.getInt("cinsiyet", 1)
        set(v) = sp.edit().putInt("cinsiyet", v).apply()

    var tema: String
        get() {
            var t = sp.getString("tema", null) ?: Temalar.varsayilan(cinsiyet)
            // Temayı kendisi seçmemiş kullanıcı eski varsayılanda kaldıysa yeni varsayılana geçer
            if (!temaSecildi && Temalar.eskiVarsayilanMi(t)) t = Temalar.varsayilan(cinsiyet)
            // Temayı kendisi seçmemiş erkek kullanıcılarda Ramazan ve bayram boyunca Ramazan Hilali
            if (temaSecildi || t != Temalar.varsayilan(cinsiyet)) return t
            // Temayı kendisi seçmemiş kullanıcılarda mübarek aylara özel tema:
            // Recep ve Şaban'da Üç Aylar; Ramazan ve bayramda erkekte Ramazan Hilali, kadında Üç Aylar
            return when (mubarekDonem()) {
                1 -> Temalar.UC_AYLAR
                2 -> if (cinsiyet == 1) "Ramazan Hilali" else Temalar.UC_AYLAR
                else -> t
            }
        }
        set(v) = sp.edit().putString("tema", v).apply()
    /** Kullanıcı temayı kendisi seçti mi (otomatik Ramazan teması yalnız seçmeyenlere uygulanır) */
    var temaSecildi: Boolean
        get() = sp.getBoolean("temaSecildi", false)
        set(v) = sp.edit().putBoolean("temaSecildi", v).apply()
    /** 0: normal, 1: Recep/Şaban, 2: Ramazan ve bayram */
    private fun mubarekDonem(): Int {
        val bugun = java.time.LocalDate.now()
        if (bugun == ramazanGun) return ramazanSonuc
        val h = runCatching { Takvim.hicri(bugun, hicriFark) }.getOrNull()
        val sonuc = when {
            h == null -> 0
            h.ay == 6 || h.ay == 7 -> 1
            h.ay == 8 || (h.ay == 9 && h.gun <= 3) -> 2
            else -> 0
        }
        ramazanGun = bugun; ramazanSonuc = sonuc
        return sonuc
    }

    /** Bildirim çubuğu: 0 Sayaç+Tablo, 1 Sayaç, 2 Tablo, 3 Kapalı */
    /** Vakitler kilit ekranında da görünsün */
    var kilitEkrani: Boolean
        get() = sp.getBoolean("kilitEkrani", false)
        set(v) = sp.edit().putBoolean("kilitEkrani", v).apply()

    var durumModu: Int
        get() = sp.getInt("durumModu", 0)
        set(v) = sp.edit().putInt("durumModu", v).apply()
    var sonSaatDakika: Boolean
        get() = sp.getBoolean("sonSaat", true)
        set(v) = sp.edit().putBoolean("sonSaat", v).apply()
    var duyuru: Boolean
        get() = sp.getBoolean("duyuru", true)
        set(v) = sp.edit().putBoolean("duyuru", v).apply()
    var takvimListe: Boolean
        get() = sp.getBoolean("takvim_liste", true)
        set(v) = sp.edit().putBoolean("takvim_liste", v).apply()

    // Sessize alma
    var cumaSessiz: Boolean
        get() = sp.getBoolean("cumaSessiz", cinsiyet != 2)
        set(v) = sp.edit().putBoolean("cumaSessiz", v).apply()
    var cumaSessizDk: Int
        get() = sp.getInt("cumaSessizDk", 45)
        set(v) = sp.edit().putInt("cumaSessizDk", v).apply()
    var vakitSessiz: Boolean
        get() = sp.getBoolean("vakitSessiz", false)
        set(v) = sp.edit().putBoolean("vakitSessiz", v).apply()
    /** Vakit bazında sessize alma (0 sabah, 2 öğle, 3 ikindi, 4 akşam, 5 yatsı) */
    fun vakitSessizAcik(i: Int) = sp.getBoolean("vakitSessiz_$i", false)
    fun vakitSessizAyarla(i: Int, acik: Boolean) = sp.edit().putBoolean("vakitSessiz_$i", acik).apply()
    var vakitSessizDk: Int
        get() = sp.getInt("vakitSessizDk", 20)
        set(v) = sp.edit().putInt("vakitSessizDk", v).apply()
    /** 0: titreşim, 1: tam sessiz (Rahatsız Etmeyin erişimi gerekir) */
    var sessizTur: Int
        get() = sp.getInt("sessizTur", 0)
        set(v) = sp.edit().putInt("sessizTur", v).apply()
    var oncekiZil: Int
        get() = sp.getInt("oncekiZil", -1)
        set(v) = sp.edit().putInt("oncekiZil", v).apply()
    var sessizBitis: Long
        get() = sp.getLong("sessizBitis", 0L)
        set(v) = sp.edit().putLong("sessizBitis", v).apply()
    var sessizUygulanan: Long
        get() = sp.getLong("sessizUyg", 0L)
        set(v) = sp.edit().putLong("sessizUyg", v).apply()

    // Diğer
    /** Kerahat vakti süresi sabit: 45 dakika. */
    val kerahatDk: Int get() = 45
    /** Kerahat başlamadan kaç dakika önce uyarılacağı. */
    var kerahatUyariDk: Int
        get() = sp.getInt("kerahatUyariDk", 10)
        set(v) = sp.edit().putInt("kerahatUyariDk", v).apply()
    var ezanDuasi: Boolean
        get() = sp.getBoolean("ezanDuasi", false)
        set(v) = sp.edit().putBoolean("ezanDuasi", v).apply()
    /** Bildirimlerde hadis/dua sıklığı: 0 kapalı, 1 günde 1 (öğle), 2 günde 2 (öğle+akşam), 3 her bildirimde */
    var sozSiklik: Int
        get() = sp.getInt("sozSiklik", if (sp.getBoolean("bildirimdeDua", true)) 2 else 0)
        set(v) = sp.edit().putInt("sozSiklik", v).apply()

    fun sozVar(i: Int) = when (sozSiklik) { 1 -> i == 2; 2 -> i == 2 || i == 4; 3 -> true; else -> false }

    var bildirimdeDua: Boolean
        get() = sp.getBoolean("bildirimdeDua", true)
        set(v) = sp.edit().putBoolean("bildirimdeDua", v).apply()

    // Zikir: her zikrin kendi sayısı ve hedefi
    /** Zikirmatik sayaç görünümü: 0 Halka, 1 Tesbih, 2 Yay, 3 Boncuk dizisi */
    var ezberBilgiGor: Boolean
        get() = sp.getBoolean("ezberBilgiGor", false)
        set(v) = sp.edit().putBoolean("ezberBilgiGor", v).apply()
    var sonSaatSure: Int
        get() = sp.getInt("sonSaatSure", 60)
        set(v) = sp.edit().putInt("sonSaatSure", v).apply()
    var zikirStil: Int
        get() = sp.getInt("zikirStil", 1)
        set(v) = sp.edit().putInt("zikirStil", v).apply()

    fun zikirSayisi(ad: String) = sp.getInt("zs_$ad", 0)
    fun setZikirSayisi(ad: String, v: Int) = sp.edit().putInt("zs_$ad", v).apply()
    fun zikirHedefi(ad: String) = sp.getInt("zh_$ad", if (ad == "İhlâs") 11 else 33)
    fun setZikirHedefi(ad: String, v: Int) = sp.edit().putInt("zh_$ad", v).apply()
    var ozelZikirler: List<String>
        get() = sp.getString("ozelZikir", "")!!.split("\n").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("ozelZikir", v.joinToString("\n")).apply()
    var seciliZikir: String
        get() = sp.getString("seciliZikir", "İhlâs")!!
        set(v) = sp.edit().putString("seciliZikir", v).apply()

    // Kur'an
    var kuranPunto: Int
        get() = sp.getInt("kuranPunto", 24)
        set(v) = sp.edit().putInt("kuranPunto", v).apply()
    var tecvidli: Boolean
        get() = sp.getBoolean("tecvidli", true)
        set(v) = sp.edit().putBoolean("tecvidli", v).apply()

    var ezberHiz: Float
        get() = sp.getFloat("ezberHiz", 1f)
        set(v) = sp.edit().putFloat("ezberHiz", v).apply()

    /** Ezber ekranındaki Arapça yazının boyutu (sp) */
    var ezberYaziBoy: Int
        get() = sp.getInt("ezberYaziBoy", 27).coerceIn(EZBER_YAZI_EN_AZ, EZBER_YAZI_EN_COK)
        set(v) = sp.edit().putInt("ezberYaziBoy", v.coerceIn(EZBER_YAZI_EN_AZ, EZBER_YAZI_EN_COK)).apply()

    /** Ezber Dinle & Tekrar: true sürekli okuma (ayet bitince sıradakine geçer), false ayet ayet */
    var ezberSurekli: Boolean
        get() = sp.getBoolean("ezberSurekli", true)
        set(v) = sp.edit().putBoolean("ezberSurekli", v).apply()
    /** Ezber (Dinle & Tekrar) sayfasında meal: varsayılan kapalı, alt çubuktaki ayarlardan açılır */
    var ezberMeal: Boolean
        get() = sp.getBoolean("ezberMeal", false)
        set(v) = sp.edit().putBoolean("ezberMeal", v).apply()
    /** Ezber kontrol seviyesi (Kur'an'a özel dinlemeyle): 0 tecvidsiz (yalnız kelime), 1 tecvidli kolay (okuma hataları ve belirgin tecvid eksikleri), 2 tecvidli zor (her tecvid eksiği) */
    var ezberSeviye: Int
        get() = sp.getInt("ezberSeviye", 0)
        set(v) = sp.edit().putInt("ezberSeviye", v).apply()
    var kaldigiSure: Int
        get() = sp.getInt("kaldigiSure", 0)
        set(v) = sp.edit().putInt("kaldigiSure", v).apply()
    var kaldigiAyet: Int
        get() = sp.getInt("kaldigiAyet", 1)
        set(v) = sp.edit().putInt("kaldigiAyet", v).apply()

    /** Uygulama yazı boyutu çarpanı (sistem boyutunun üstüne) */
    var yaziOlcek: Float
        get() = sp.getFloat("yaziOlcek", 1.12f)   // varsayılan: Büyük
        set(v) = sp.edit().putFloat("yaziOlcek", v).apply()

    var kaldigiSayfa: Int
        get() = sp.getInt("kaldigiSayfa", 0)
        set(v) = sp.edit().putInt("kaldigiSayfa", v).apply()
    /** 0 Beyaz, 1 Krem, 2 Gece, 3 Yeşil */
    /** Kur'an okuma görünümü: 0 metin, 1 mushaf (kullanıcının eklediği PDF) */
    var okumaGorunum: Int
        get() = sp.getInt("okumaGorunum", 0)
        set(v) = sp.edit().putInt("okumaGorunum", v).apply()
    var kuranTema: Int
        get() = sp.getInt("kuranTema", 1)
        set(v) = sp.edit().putInt("kuranTema", v).apply()
    var arapcaPunto: Int
        get() = sp.getInt("arapcaPunto", 27)
        set(v) = sp.edit().putInt("arapcaPunto", v).apply()
    /** 0 Sadece Arapça, 1 Arapça + Meal, 2 Sadece Meal */
    var okumaModu: Int
        get() = sp.getInt("okumaModu", 0)
        set(v) = sp.edit().putInt("okumaModu", v).apply()
    /** Ayetlerin Latin harfli okunuşu (transkripsiyon) gösterilsin mi */
    var okunusGoster: Boolean
        get() = sp.getBoolean("okunusGoster", false)
        set(v) = sp.edit().putBoolean("okunusGoster", v).apply()

    /** Kur'an sayfa geçişi: 0 kayan, 1 yumuşak (solarak) */
    var sayfaGecis: Int
        get() = sp.getInt("sayfaGecis", 2)   // 0 kayarak, 1 yumuşak, 2 yaprak çevirme
        set(v) = sp.edit().putInt("sayfaGecis", v).apply()
    /** Arapça satır aralığı (dp, ek boşluk) */
    var arapcaSatir: Int
        get() = sp.getInt("arapcaSatir", 12)
        set(v) = sp.edit().putInt("arapcaSatir", v).apply()

    var okunusPunto: Int
        get() = sp.getInt("okunusPunto", 15)
        set(v) = sp.edit().putInt("okunusPunto", v).apply()

    var mealPunto: Int
        get() = sp.getInt("mealPunto", 16)
        set(v) = sp.edit().putInt("mealPunto", v).apply()
    var mealKaynak: String
        get() = sp.getString("mealKaynak", "tr.diyanet")!!
        set(v) = sp.edit().putString("mealKaynak", v).apply()
    var ekranAcik: Boolean
        get() = sp.getBoolean("ekranAcik", true)
        set(v) = sp.edit().putBoolean("ekranAcik", v).apply()
    /** Ezber çalışırken ekran kararmasın (varsayılan açık) */
    var ezberEkranAcik: Boolean
        get() = sp.getBoolean("ezberEkranAcik", true)
        set(v) = sp.edit().putBoolean("ezberEkranAcik", v).apply()

    var tecvidRenk: Boolean
        get() = sp.getBoolean("tecvidRenk", true)
        set(v) = sp.edit().putBoolean("tecvidRenk", v).apply()

    var hafiz: String
        get() = sp.getString("hafiz", "Ghamadi_40kbps")!!
        set(v) = sp.edit().putString("hafiz", v).apply()

    /** Zikirmatikte ses tuşlarıyla sayma */
    var sesTusuZikir: Boolean
        get() = sp.getBoolean("sesTusuZikir", false)
        set(v) = sp.edit().putBoolean("sesTusuZikir", v).apply()

    /** Kerahat vakti bildirimi */
    var kerahatBildirim: Boolean
        get() = sp.getBoolean("kerahatBildirim", false)
        set(v) = sp.edit().putBoolean("kerahatBildirim", v).apply()

    /** Mushaf dinlerken her ayetin tekrar sayısı */
    var ezberTekrar: Int
        get() = sp.getInt("ezberTekrar", 3)
        set(v) = sp.edit().putInt("ezberTekrar", v).apply()

    var ayetTekrar: Int
        get() = sp.getInt("ayetTekrar", 1)
        set(v) = sp.edit().putInt("ayetTekrar", v).apply()

    /** Okuma (çalma) hızı ×100 */
    var okumaHizi: Int
        // varsayılan 1× (normal hız); eski sürümlerde kalan hız bir kez sıfırlanır (yeni anahtar)
        get() = sp.getInt("okumaHizi2", 100)
        set(v) = sp.edit().putInt("okumaHizi2", v).apply()

    // Ezan
    var ezanAcik: Boolean
        get() = sp.getBoolean("ezanAcik", false)
        set(v) = sp.edit().putBoolean("ezanAcik", v).apply()
    fun ezanVakit(i: Int) = sp.getBoolean("ezanV$i", true)
    fun setEzanVakit(i: Int, v: Boolean) = sp.edit().putBoolean("ezanV$i", v).apply()
    fun ezanSes(i: Int) = sp.getString("ezanS$i", "")!!
    fun setEzanSes(i: Int, v: String) = sp.edit().putString("ezanS$i", v).apply()
    var ezanSessizde: Boolean
        get() = sp.getBoolean("ezanSessizde", false)
        set(v) = sp.edit().putBoolean("ezanSessizde", v).apply()
    var hatirlatmaKartiKapali: Boolean
        get() = sp.getBoolean("hatKartKapali", false)
        set(v) = sp.edit().putBoolean("hatKartKapali", v).apply()
    var il: String
        get() = sp.getString("il", "")!!
        set(v) = sp.edit().putString("il", v).apply()

    /** 0 Medine mushafı (Amiri Quran), 1 Bilgisayar yazısı, 2 Bilgisayar yazısı (kalın) */
    /** Kur'an metni iki yana yaslı (mushaf düzeni) */
    var mushafYasla: Boolean
        get() = sp.getBoolean("mushafYasla", true)
        set(v) = sp.edit().putBoolean("mushafYasla", v).apply()
    /** Otomatik kaydırma hızı (yüzde: 100 = 1.0x) */
    var otoHiz: Int
        get() = sp.getInt("otoHiz", 100)
        set(v) = sp.edit().putInt("otoHiz", v).apply()
    var kuranYazi: Int
        get() = sp.getInt("kuranYazi", 1)
        set(v) = sp.edit().putInt("kuranYazi", v).apply()

    companion object {
        const val EZBER_YAZI_EN_AZ = 19
        const val EZBER_YAZI_EN_COK = 45
        @Volatile private var ramazanGun: java.time.LocalDate? = null
        @Volatile private var ramazanSonuc = 0
    }
}
