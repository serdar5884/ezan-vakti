package com.serdar.ezanvakti

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** İnternetten veri çekme ve güvenli (yarım kalmayan, doğrulanmış) önbellek. */
object Ag {
    @Volatile private var sonHata = 0L

    /** Son hatayı unutur: bir sonraki istek beklemeden denenir */
    fun sifirla() { sonHata = 0L }

    fun getir(adres: String): String {
        // İnternet yokken her istekte 15 sn beklenmesin: son hatadan sonra kısa süre hemen vazgeç
        if (System.currentTimeMillis() - sonHata < 20_000) throw RuntimeException("Bağlantı yok")
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "EzanVakti-Android")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } catch (e: java.io.IOException) {
            sonHata = System.currentTimeMillis(); throw e
        } finally { c.disconnect() }
    }

    private fun gecerli(m: String) = runCatching { JSONObject(m).has("data") }.getOrDefault(false)

    /** Dosya varsa ve geçerliyse onu, yoksa indirip doğrulayarak kaydeder. */
    fun onbellekli(f: File, adres: String): String {
        if (f.exists()) {
            val t = runCatching { f.readText() }.getOrNull()
            if (t != null && gecerli(t)) return t
            f.delete()
        }
        // Anlık bağlantı/sunucu aksaklıklarında sayfa hata vermesin: 3 deneme
        var m = ""; var hata: Exception? = null
        for (d in 1..3) {
            try {
                m = getir(adres)
                if (gecerli(m)) { hata = null; break }
                hata = RuntimeException("Geçersiz veri")
            } catch (e: Exception) { hata = e }
            if (d < 3) { sonHata = 0L; Thread.sleep(600L * d) }
        }
        if (hata != null) throw hata
        synchronized(this) {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(m)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
        return m
    }
}
