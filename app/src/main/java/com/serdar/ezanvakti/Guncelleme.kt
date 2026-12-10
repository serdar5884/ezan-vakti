package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONObject

/**
 * Yeni sürüm kontrolü: GitHub'daki son sürümü (releases/latest) okur.
 * Yeni sürüm varsa bir kez bildirim gönderir; bildirim panelinde "Güncelle" kartı gösterilir.
 */
object Guncelleme {
    private const val API = "https://api.github.com/repos/serdar5884/ezan-vakti/releases/latest"
    const val SAYFA = "https://github.com/serdar5884/ezan-vakti/releases/latest"
    private const val ARALIK = 6 * 3600_000L

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("guncelleme", Context.MODE_PRIVATE)

    /** Yüklü sürümün yapı numarası ("1.0.260" → 260) */
    fun mevcutNo(c: Context): Int = runCatching {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName?.substringAfterLast('.')?.toIntOrNull()
    }.getOrNull() ?: 0

    fun yeniNo(c: Context) = sp(c).getInt("yeniNo", 0)
    fun yeniAd(c: Context) = sp(c).getString("yeniAd", "") ?: ""
    fun indirmeAdresi(c: Context): String =
        if (playdenMi(c)) "market://details?id=${c.packageName}"
        else sp(c).getString("url", "")?.ifEmpty { null } ?: SAYFA

    /** Uygulama Google Play'den mi yüklendi */
    fun playdenMi(c: Context): Boolean = runCatching {
        val pm = c.packageManager
        val yukleyen = if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(c.packageName).installingPackageName
            else @Suppress("DEPRECATION") pm.getInstallerPackageName(c.packageName)
        yukleyen == "com.android.vending" || yukleyen == "com.google.android.feedback"
    }.getOrDefault(false)

    /** Güncelleme sayfasını açar: Play'den yüklenenlerde Play Store, diğerlerinde GitHub */
    fun ac(c: Context) {
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(indirmeAdresi(c)))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { c.startActivity(i) }.isFailure && playdenMi(c))
            runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://play.google.com/store/apps/details?id=${c.packageName}"))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** GitHub sürüm sayfasına giden bir bağlantı mı (Play kullanıcıları için Play Store'a çevrilir) */
    fun githubSurumLinki(url: String) = url.contains("github.com/serdar5884/ezan-vakti/releases", ignoreCase = true)

    /** Yüklü sürümden daha yeni bir sürüm yayımlanmış mı */
    fun yeniVar(c: Context): Boolean { val m = mevcutNo(c); return m > 0 && yeniNo(c) > m }

    /** Arka planda çağrılır (ağ isteği yapar). En fazla 6 saatte bir kontrol eder. */
    fun kontrol(c: Context, zorla: Boolean = false) {
        val sp = sp(c)
        val simdi = System.currentTimeMillis()
        if (!zorla && simdi - sp.getLong("son", 0L) < ARALIK) { bildirGerekirse(c); return }
        if (playdenMi(c)) {
            // Play'den yüklenenler: GitHub'a değil Play'deki sürüme bakılır (Play'e henüz çıkmamış sürüm bildirilmez)
            runCatching {
                val y = com.google.android.gms.tasks.Tasks.await(
                    com.google.android.play.core.appupdate.AppUpdateManagerFactory.create(c.applicationContext).appUpdateInfo,
                    30, java.util.concurrent.TimeUnit.SECONDS)
                val e = sp.edit().putLong("son", simdi)
                if (y.updateAvailability() == com.google.android.play.core.install.model.UpdateAvailability.UPDATE_AVAILABLE) {
                    val no = y.availableVersionCode() - 100
                    e.putInt("yeniNo", no).putString("yeniAd", "1.0.$no")
                } else e.putInt("yeniNo", 0)
                e.apply()
            }
            bildirGerekirse(c); return
        }
        runCatching {
            val o = JSONObject(Ag.getir(API))
            val etiket = o.optString("tag_name")                        // "v1.0.260"
            val no = etiket.substringAfterLast('.').toIntOrNull() ?: return@runCatching
            val varliklar = o.optJSONArray("assets")
            var url = ""
            if (varliklar != null) for (i in 0 until varliklar.length()) {
                val a = varliklar.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) { url = a.optString("browser_download_url"); break }
            }
            sp.edit().putLong("son", simdi).putInt("yeniNo", no).putString("yeniAd", etiket.removePrefix("v"))
                .putString("url", url).apply()
        }
        bildirGerekirse(c)
    }

    /** Yeni sürüm için henüz bildirim gönderilmediyse bir kez gönderir */
    private fun bildirGerekirse(c: Context) {
        if (!yeniVar(c)) return
        val sp = sp(c)
        val no = yeniNo(c)
        if (sp.getInt("bildirilen", 0) >= no) {
            if (Duyurular.liste(c).none { it.id == "guncelleme_$no" })
                Duyurular.ekle(c, "Yeni sürüm çıktı: ${yeniAd(c)}", "Ezan Vakti ${yeniAd(c)} hazır. Yeni özellikler ve düzeltmeler için güncelleyin.", null, indirmeAdresi(c), "guncelleme_$no")
            return
        }
        sp.edit().putInt("bildirilen", no).apply()
        val metin = "Ezan Vakti ${yeniAd(c)} hazır. Yeni özellikler ve düzeltmeler için güncelleyin."
        Alarmlar.bildir(c, 61, "Uygulamanız eski sürümde", metin, acilis = "guncelle")
        // Bildirim panelindeki listeye de eklenir (güncellemeden sonra da geçmişte görünür)
        Duyurular.ekle(c, "Yeni sürüm çıktı: ${yeniAd(c)}", metin, null, indirmeAdresi(c), "guncelleme_$no")
        Duyurular.dinleyici?.let { f -> android.os.Handler(android.os.Looper.getMainLooper()).post { f() } }
    }
}
