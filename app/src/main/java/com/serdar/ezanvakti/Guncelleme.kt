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
    fun indirmeAdresi(c: Context) = sp(c).getString("url", "")?.ifEmpty { null } ?: SAYFA

    /** Yüklü sürümden daha yeni bir sürüm yayımlanmış mı */
    fun yeniVar(c: Context): Boolean { val m = mevcutNo(c); return m > 0 && yeniNo(c) > m }

    /** Arka planda çağrılır (ağ isteği yapar). En fazla 6 saatte bir kontrol eder. */
    fun kontrol(c: Context, zorla: Boolean = false) {
        val sp = sp(c)
        val simdi = System.currentTimeMillis()
        if (!zorla && simdi - sp.getLong("son", 0L) < ARALIK) { bildirGerekirse(c); return }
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
