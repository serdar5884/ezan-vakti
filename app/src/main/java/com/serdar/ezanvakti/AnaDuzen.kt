package com.serdar.ezanvakti

import android.content.Context

/** Ana sayfa bölümlerinin sırası ve görünürlüğü ("Ana sayfayı düzenle" ekranı) */
object AnaDuzen {
    class Bolum(val anahtar: String, val ad: String, val not: String = "")

    /** Varsayılan sıra; yeni bölüm eklenince buraya yazılır, kullanıcıda açık gelir */
    val BOLUMLER = listOf(
        Bolum("ramazan", "İftar ve sahur sayacı", "Ramazan'da görünür"),
        Bolum("kerahat", "Kerahat vakti uyarısı", "Kerahat vaktinde görünür"),
        Bolum("vakitler", "Bugünün vakitleri"),
        Bolum("kisayol", "Hızlı erişim", "Vakitlerin altındaki kayan kısayollar"),
        Bolum("namaz", "Namaz takibi"),
        Bolum("hayir", "Hayır Kapısı"),
        Bolum("kuran", "Kur'an'a devam"),
        Bolum("gunluk", "Günün ayeti, hadisi ve duası"),
        Bolum("kadin", "Kadınlara özel"),
        Bolum("tebrik", "Tebrik kartları"),
        Bolum("uyku", "Uyumadan önce"),
        Bolum("kesfet", "Keşfet"),
        Bolum("dinigun", "Yaklaşan özel gün", "Son 7 günde görünür"),
        Bolum("diger", "Diğer bölümler ve ayarlar", "Hepsi Menü'de ve Ayarlar'da da var"),
    )
    private val varsayilan = BOLUMLER.map { it.anahtar }

    /** Sade ana sayfa için baştan kapalı gelen bölümler; kullanıcı açarsa "acik" listesinde saklanır */
    val VARSAYILAN_GIZLI = setOf("diger")

    fun bolum(anahtar: String) = BOLUMLER.firstOrNull { it.anahtar == anahtar }

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("anaDuzen", Context.MODE_PRIVATE)

    /** Kayıtlı sıra; listede olmayan (sonradan eklenen) bölümler varsayılan yerlerine girer */
    fun sira(c: Context): List<String> = sirala(sp(c).getString("sira", "") ?: "")

    fun sirala(kayit: String): List<String> {
        val sonuc = kayit.split(',').filter { it in varsayilan }.distinct().toMutableList()
        if (sonuc.isEmpty()) return varsayilan
        varsayilan.forEachIndexed { i, a ->
            if (a !in sonuc) {
                val once = varsayilan.take(i).lastOrNull { it in sonuc }
                sonuc.add(if (once == null) 0 else sonuc.indexOf(once) + 1, a)
            }
        }
        return sonuc
    }

    private fun liste(c: Context, ad: String) = (sp(c).getString(ad, "") ?: "").split(',').filter { it in varsayilan }.toSet()

    /** Kullanıcının kapattıkları + baştan kapalı olup açılmamış olanlar; yeni bölümler açık gelir */
    fun gizli(c: Context): Set<String> = liste(c, "gizli") + (VARSAYILAN_GIZLI - liste(c, "acik"))

    fun kaydet(c: Context, sira: List<String>, gizli: Set<String>) {
        sp(c).edit().putString("sira", sira.joinToString(","))
            .putString("gizli", (gizli - VARSAYILAN_GIZLI).joinToString(","))
            .putString("acik", (VARSAYILAN_GIZLI - gizli).joinToString(",")).apply()
    }

    fun sifirla(c: Context) { sp(c).edit().clear().apply() }
}
