package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class HalkaCuz(val isim: String, val durum: Int, val cihaz: String, val sayfa: Int = 0)
data class Halka(val kod: String, val ad: String, val hatim: Int, val cuzler: Map<Int, HalkaCuz>)

/** Ortak hatim halkası: Firebase Realtime Database (REST). */
object OrtakHatim {
    private const val DB = "https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app"
    private const val HARFLER = "ABCDEFGHJKLMNPRSTUVYZ23456789"

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ortak_hatim", Context.MODE_PRIVATE)

    fun cihaz(ctx: Context): String {
        val p = sp(ctx); p.getString("cihaz", null)?.let { return it }
        val y = java.util.UUID.randomUUID().toString(); p.edit().putString("cihaz", y).apply(); return y
    }
    fun isim(ctx: Context) = sp(ctx).getString("isim", "") ?: ""
    fun setIsim(ctx: Context, v: String) = sp(ctx).edit().putString("isim", v.take(40)).apply()
    /** Katılınan halkalar: kod -> ad */
    fun halkalar(ctx: Context): List<Pair<String, String>> =
        (sp(ctx).getString("liste", "") ?: "").split("\n").filter { it.contains('|') }.map { it.substringBefore('|') to it.substringAfter('|') }
    fun ekle(ctx: Context, kod: String, ad: String) {
        val l = halkalar(ctx).filter { it.first != kod } + (kod to ad)
        sp(ctx).edit().putString("liste", l.joinToString("\n") { "${it.first}|${it.second.replace("\n", " ")}" }).apply()
    }
    fun cik(ctx: Context, kod: String) {
        val l = halkalar(ctx).filter { it.first != kod }
        sp(ctx).edit().putString("liste", l.joinToString("\n") { "${it.first}|${it.second}" }).apply()
    }

    private fun istek(yontem: String, yol: String, govde: String? = null): String {
        val c = URL("$DB/$yol.json").openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 15000; c.requestMethod = yontem
        try {
            if (govde != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(govde.toByteArray()) }
            }
            val kod = c.responseCode
            if (kod == 401 || kod == 403) throw RuntimeException("İzin yok (veritabanı kuralları)")
            if (kod !in 200..299) throw RuntimeException("Sunucu hatası $kod")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    fun normalKod(k: String) = k.uppercase(java.util.Locale.ROOT).filter { it in HARFLER }

    fun getir(kod: String): Halka? {
        val m = istek("GET", "halkalar/$kod")
        if (m.trim() == "null") return null
        val o = JSONObject(m)
        val cz = HashMap<Int, HalkaCuz>()
        o.optJSONObject("cuzler")?.let { j ->
            for (k in j.keys()) { val c = j.optJSONObject(k) ?: continue; k.toIntOrNull()?.let { cz[it] = HalkaCuz(c.optString("isim"), c.optInt("durum"), c.optString("cihaz"), c.optInt("s")) } }
        }
        // Firebase 1..30 anahtarlarını dizi olarak da döndürebilir
        o.optJSONArray("cuzler")?.let { a ->
            for (i in 0 until a.length()) { val c = a.optJSONObject(i) ?: continue; cz[i] = HalkaCuz(c.optString("isim"), c.optInt("durum"), c.optString("cihaz"), c.optInt("s")) }
        }
        return Halka(kod, o.optString("ad", "Hatim halkası"), o.optInt("hatim"), cz)
    }

    fun olustur(ad: String): String {
        repeat(5) {
            val kod = (1..6).map { HARFLER.random() }.joinToString("")
            if (istek("GET", "halkalar/$kod").trim() == "null") {
                istek("PUT", "halkalar/$kod/ad", JSONObject.quote(ad.take(60)))
                istek("PUT", "halkalar/$kod/olusturma", System.currentTimeMillis().toString())
                istek("PUT", "halkalar/$kod/hatim", "0")
                return kod
            }
        }
        throw RuntimeException("Kod üretilemedi")
    }

    const val EN_FAZLA = 3

    /** Boşsa cüzü alır. 1: alındı, 0: başkası almış, 2: kişi sınırı (en fazla 3 cüz) doldu */
    fun cuzAl(ctx: Context, kod: String, no: Int): Int {
        val h = getir(kod) ?: return 0
        val ben = cihaz(ctx)
        val mevcut = h.cuzler[no]
        if (mevcut != null) return if (mevcut.cihaz == ben) 1 else 0
        if (h.cuzler.values.count { it.cihaz == ben } >= EN_FAZLA) return 2
        yaz(ctx, kod, no, 0); return 1
    }
    /** Cüzün sayfa sayısı (son cüz 23 sayfa) */
    fun cuzSayfa(no: Int) = (if (no < 30) Mushaf.CUZ_SAYFA[no] else Mushaf.SAYFA_SAYISI + 1) - Mushaf.CUZ_SAYFA[no - 1]

    fun yaz(ctx: Context, kod: String, no: Int, durum: Int, sayfa: Int = 0) {
        val o = JSONObject().put("isim", isim(ctx).ifBlank { "İsimsiz" }).put("durum", durum).put("cihaz", cihaz(ctx)).put("t", System.currentTimeMillis())
        if (durum == 0 && sayfa > 0) o.put("s", sayfa)
        istek("PUT", "halkalar/$kod/cuzler/$no", o.toString())
    }
    /** Başka yerden okunan sayfa aralığı: tamamen kapsanan cüzler okundu, kısmiler sayfa sayısıyla işaretlenir.
     *  Başkasının cüzüne dokunulmaz; o cüzlerin numaralarını döndürür. */
    fun aralikOkudum(ctx: Context, kod: String, bas: Int, son: Int, mevcut: Halka): List<Int> {
        val atlanan = ArrayList<Int>(); val ben = cihaz(ctx)
        for (n in 1..30) {
            val cb = Mushaf.CUZ_SAYFA[n - 1]; val cs = cb + cuzSayfa(n) - 1
            val ortak = minOf(son, cs) - maxOf(bas, cb) + 1
            if (ortak <= 0) continue
            val cz = mevcut.cuzler[n]
            if (cz == null || cz.cihaz != ben) { if (cz?.durum != 1) atlanan.add(n); continue }
            if (cz.durum == 1) continue
            val top = minOf(cuzSayfa(n), cz.sayfa + ortak)
            if (top >= cuzSayfa(n)) yaz(ctx, kod, n, 1) else yaz(ctx, kod, n, 0, top)
        }
        return atlanan
    }

    fun birak(kod: String, no: Int) { istek("DELETE", "halkalar/$kod/cuzler/$no") }

    /** 30 cüz bitince: hatim sayısını artır, cüzleri boşalt */
    fun yeniHatim(kod: String, simdiki: Int) {
        istek("PUT", "halkalar/$kod/hatim", (simdiki + 1).toString())
        for (n in 1..30) runCatching { birak(kod, n) }
    }
}
