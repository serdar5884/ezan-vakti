package com.serdar.ezanvakti

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Tüm uygulama ayar ve ilerlemesini tek bir JSON dosyasına yedekler / geri yükler (giriş gerektirmez). */
object Yedek {
    private const val SURUM = 1
    private fun haric(ad: String) = ad.startsWith("com.google") || ad.contains("firebase", true) || ad.startsWith("WebView") || ad.startsWith("androidx")

    private fun dosyaAdlari(c: Context): List<String> =
        File(c.applicationInfo.dataDir, "shared_prefs").listFiles()?.map { it.name.removeSuffix(".xml") }?.filterNot { haric(it) || it == "adet_takvimi" } ?: emptyList()

    fun disaAktar(c: Context, uri: Uri) {
        val kok = JSONObject().put("uygulama", "Ezan Vaktim").put("surum", SURUM).put("tarih", System.currentTimeMillis())
        val dosyalar = JSONObject()
        for (ad in dosyaAdlari(c)) {
            val o = JSONObject()
            for ((k, v) in c.getSharedPreferences(ad, Context.MODE_PRIVATE).all) {
                val t = when (v) {
                    is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"
                    is Set<*> -> "S"; else -> continue
                }
                o.put(k, JSONObject().put("t", t).put("v", if (v is Set<*>) JSONArray(v.map { it.toString() }) else v))
            }
            dosyalar.put(ad, o)
        }
        kok.put("veri", dosyalar)
        c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(kok.toString().toByteArray()) }
    }

    /** Geri yükler; geçerli bir yedek değilse hata fırlatır. */
    fun iceAktar(c: Context, uri: Uri) {
        val metin = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val kok = JSONObject(metin)
        require(kok.optString("uygulama") == "Ezan Vaktim") { "Bu dosya bir Ezan Vaktim yedeği değil" }
        val dosyalar = kok.getJSONObject("veri")
        for (ad in dosyalar.keys()) {
            if (haric(ad)) continue
            val o = dosyalar.getJSONObject(ad)
            val e = c.getSharedPreferences(ad, Context.MODE_PRIVATE).edit().clear()
            for (k in o.keys()) {
                val x = o.getJSONObject(k)
                when (x.getString("t")) {
                    "b" -> e.putBoolean(k, x.getBoolean("v"))
                    "i" -> e.putInt(k, x.getInt("v"))
                    "l" -> e.putLong(k, x.getLong("v"))
                    "f" -> e.putFloat(k, x.getDouble("v").toFloat())
                    "s" -> e.putString(k, x.getString("v"))
                    "S" -> { val a = x.getJSONArray("v"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
                }
            }
            e.commit()
        }
    }
}
