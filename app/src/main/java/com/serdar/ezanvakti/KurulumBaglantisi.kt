package com.serdar.ezanvakti

import android.content.Context
import android.net.Uri
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener

/**
 * Hatim davet sayfasındaki "indir" bağlantısıyla Play'den kurulan uygulama, hangi halkadan gelindiğini
 * Play'in kurulum bilgisinden (install referrer) öğrenir: kod=XXXXXX[&kimlik=J]. Böylece uygulamayı kurmadan önce
 * tarayıcıda cüz alan kişinin grubu ve cüzü ilk açılışta uygulamaya gelir. Bir kez okunur, başka bilgi kullanılmaz.
 */
object KurulumBaglantisi {
    /** İlk kurulum adımları bitene kadar bekleyen davet (dil değişince ekran yeniden kurulsa da kaybolmasın) */
    var bekleyen: Pair<android.content.Intent, Boolean>? = null

    private fun sp(c: Context) = c.getSharedPreferences("kurulum", Context.MODE_PRIVATE)

    fun islendi(c: Context) = sp(c).edit().putBoolean("islendi", true).apply()

    /** [bulundu]: ana iş parçacığında, halka bağlantısı varsa çağrılır; açılınca [islendi] denir */
    fun oku(ctx: Context, bulundu: (Uri) -> Unit) {
        val c = ctx.applicationContext
        if (sp(c).getBoolean("islendi", false)) return
        runCatching {
            val ist = InstallReferrerClient.newBuilder(c).build()
            ist.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(kod: Int) {
                    val bilgi = if (kod == InstallReferrerClient.InstallReferrerResponse.OK) runCatching { ist.installReferrer.installReferrer }.getOrNull() else null
                    runCatching { ist.endConnection() }
                    // Play hizmeti o an yanıt vermediyse sonraki açılışta yeniden bakılır
                    if (kod == InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE || kod == InstallReferrerClient.InstallReferrerResponse.SERVICE_DISCONNECTED) return
                    val u = coz(bilgi.orEmpty())
                    if (u == null) islendi(c) else bulundu(u)
                }
                override fun onInstallReferrerServiceDisconnected() {}
            })
        }
    }

    /** "kod=XXXXXX&kimlik=J" → davet bağlantısı. tani=1: grubu açar, kendiliğinden yeni cüz aldırmaz */
    fun coz(bilgi: String): Uri? {
        val u = runCatching { Uri.parse("x://x?$bilgi") }.getOrNull() ?: return null
        val kod = OrtakHatim.normalKod(u.getQueryParameter("kod") ?: "")
        if (kod.length != 6) return null
        val b = Uri.Builder().scheme("ezanvakti").authority("hatim").appendQueryParameter("kod", kod).appendQueryParameter("tani", "1")
        u.getQueryParameter("kimlik")?.takeIf { it.isNotBlank() }?.let { b.appendQueryParameter("kimlik", it) }
        return b.build()
    }
}
