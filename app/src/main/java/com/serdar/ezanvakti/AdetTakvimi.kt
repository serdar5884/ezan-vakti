package com.serdar.ezanvakti

import android.content.Context
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Kadınlara özel takvim: hayız (adet) ve temizlik takibi, Hanefî olculeriyle.
 * Hayız en az 3, en çok 10 gün; iki hayız arasında en az 15 gün temizlik.
 * Veriler yalnız bu cihazda tutulur (SharedPreferences), hiçbir sunucuya gönderilmez.
 */
object AdetTakvimi {
    const val HAYIZ_MIN = 3
    const val HAYIZ_MAX = 10
    const val TEMIZ_MIN = 15
    const val TEMIZ_VARSAYILAN = 20

    private fun sp(c: Context) = c.getSharedPreferences("adet_takvimi", Context.MODE_PRIVATE)

    class Ayar(val hayizGun: Int, val temizGun: Int, val gecmis: List<LocalDate>, val kuruldu: Boolean) {
        val sonBaslangic: LocalDate? get() = gecmis.lastOrNull()
    }

    /** Durum: evre "Hayız" / "Temiz", bugünkü gün, kalan gün ve tahmini sonraki başlangıç. */
    class Durum(val evre: String, val gun: Int, val kalan: Int, val sonraki: LocalDate)

    fun ayar(c: Context): Ayar {
        val p = sp(c)
        val gecmis = (p.getString("gecmis", "") ?: "").split(',').filter { it.isNotBlank() }
            .map { LocalDate.ofEpochDay(it.toLong()) }.sorted()
        return Ayar(p.getInt("hayiz", 7), p.getInt("temiz", TEMIZ_VARSAYILAN), gecmis, p.getBoolean("kuruldu", false))
    }

    /** Ölçüleri kaydeder; başlangıç verilirse geçmişe ekler. */
    fun kaydet(c: Context, hayiz: Int, temiz: Int, baslangic: LocalDate?) {
        val mevcut = ayar(c)
        val gecmis = (mevcut.gecmis + listOfNotNull(baslangic)).toSortedSet()
        sp(c).edit()
            .putInt("hayiz", hayiz.coerceIn(HAYIZ_MIN, HAYIZ_MAX))
            .putInt("temiz", temiz.coerceAtLeast(TEMIZ_MIN))
            .putBoolean("kuruldu", true)
            .putString("gecmis", gecmis.joinToString(",") { it.toEpochDay().toString() })
            .apply()
    }

    /** Yeni adet başladı: bugünü başlangıç olarak kaydeder. */
    fun yeniAdet(c: Context, bugun: LocalDate = LocalDate.now()) {
        val a = ayar(c)
        kaydet(c, a.hayizGun, a.temizGun, bugun)
    }

    /** İki başlangıç arasındaki ortalama döngü; geçmiş yoksa olculerden hesaplanır. */
    fun dongu(a: Ayar): Int {
        val olcu = a.hayizGun + a.temizGun
        val farklar = a.gecmis.zipWithNext { x, y -> ChronoUnit.DAYS.between(x, y).toInt() }
            .filter { it in 21..60 }
        return if (farklar.isEmpty()) olcu else farklar.average().toInt().coerceAtLeast(HAYIZ_MIN + TEMIZ_MIN)
    }

    fun durum(c: Context, bugun: LocalDate = LocalDate.now()): Durum? {
        val a = ayar(c)
        val s = a.sonBaslangic ?: return null
        val gecen = ChronoUnit.DAYS.between(s, bugun).toInt().coerceAtLeast(0)
        val d = dongu(a)
        return when {
            gecen < a.hayizGun -> Durum("Hayız", gecen + 1, a.hayizGun - gecen, s.plusDays(d.toLong()))
            gecen < d -> Durum("Temiz", gecen - a.hayizGun + 1, d - gecen, s.plusDays(d.toLong()))
            else -> {
                val tur = gecen / d + 1
                val sonraki = s.plusDays((d * tur).toLong())
                Durum("Tahmin", 0, ChronoUnit.DAYS.between(bugun, sonraki).toInt(), sonraki)
            }
        }
    }
}
