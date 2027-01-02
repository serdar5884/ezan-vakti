package com.serdar.ezanvakti

import android.app.Activity
import android.content.Context
import java.time.LocalDate

/**
 * Google Play uygulama içi puan/yorum penceresi (In-App Review API).
 * İki tetik: başarı anları (cüz/hatim bitince, sûre ya da dua ezberlenince) ve 5 farklı gün kullanım.
 * Bir kez denendikten sonra en az 30 gün sorulmaz. Pencerenin gerçekten görünüp görünmeyeceğine Google karar verir;
 * yalnızca Play'den kurulan uygulamada çıkar. Google kuralı gereği öncesinde "beğendiniz mi" gibi bir soru sorulmaz.
 */
object PuanIste {
    private const val ARA_GUN = 30L
    private const val GEREKEN_GUN = 5
    private fun sp(ctx: Context) = ctx.getSharedPreferences("puan_iste", Context.MODE_PRIVATE)

    /** Uygulamanın açıldığı farklı günleri sayar (günde bir kez artar). */
    fun gunSay(ctx: Context) {
        val bugun = LocalDate.now().toEpochDay()
        if (sp(ctx).getLong("son_gun", -1) == bugun) return
        sp(ctx).edit().putLong("son_gun", bugun).putInt("gun", sp(ctx).getInt("gun", 0) + 1).apply()
    }

    private fun aralikUygun(ctx: Context): Boolean {
        val son = sp(ctx).getLong("son_istek", -1)
        return son < 0 || LocalDate.now().toEpochDay() - son >= ARA_GUN
    }

    /** Ana sayfada: 5 farklı gün kullanıldıysa ve 30 gün geçtiyse ister. */
    fun kullanimKontrol(a: Activity) {
        if (sp(a).getInt("gun", 0) >= GEREKEN_GUN) iste(a)
    }

    /** Başarı anında (cüz, hatim, sûre, dua) çağrılır. */
    fun basari(a: Activity) = iste(a)

    private fun iste(a: Activity) {
        if (!aralikUygun(a) || a.isFinishing) return
        sp(a).edit().putLong("son_istek", LocalDate.now().toEpochDay()).apply()
        runCatching {
            val m = com.google.android.play.core.review.ReviewManagerFactory.create(a.applicationContext)
            m.requestReviewFlow().addOnCompleteListener { t ->
                if (t.isSuccessful && !a.isFinishing) runCatching { m.launchReviewFlow(a, t.result) }
            }
        }
    }
}
