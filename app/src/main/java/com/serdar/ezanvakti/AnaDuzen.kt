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
        Bolum("dinigun", "Yaklaşan özel gün"),
        Bolum("diger", "Diğer bölümler ve ayarlar"),
    )
    private val varsayilan = BOLUMLER.map { it.anahtar }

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

    /** Yalnız kullanıcının kapattıkları saklanır; böylece yeni bölümler açık gelir */
    fun gizli(c: Context): Set<String> = (sp(c).getString("gizli", "") ?: "").split(',').filter { it in varsayilan }.toSet()

    fun kaydet(c: Context, sira: List<String>, gizli: Set<String>) {
        sp(c).edit().putString("sira", sira.joinToString(",")).putString("gizli", gizli.joinToString(",")).apply()
    }

    fun sifirla(c: Context) { sp(c).edit().clear().apply() }
}
