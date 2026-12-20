package com.serdar.ezanvakti

import org.json.JSONObject
import java.net.URLEncoder

/** Yakındaki camiler (OpenStreetMap / Overpass verisi). Konum telefonda kalır, sunucuya yalnız arama çevresi gider. */
data class Cami(val ad: String, val enlem: Double, val boylam: Double, val adres: String, val mesafe: Int) {
    val yuruDk get() = maxOf(1, Math.round(mesafe / 80.0).toInt())
    val mesafeYazi get() = if (mesafe < 1000) "$mesafe m" else String.format(java.util.Locale("tr"), "%.1f km", mesafe / 1000.0)
}

/** Camiler alınamadı. internetYok: hiçbir sunucunun adı çözülemedi (telefon çevrimdışı). */
class CamiHatasi(val internetYok: Boolean, neden: String) : Exception(neden)

object Camiler {
    // overpass.kumi.systems ve overpass.private.coffee artık her sorguya "runtime error" sayfası döndürüyor (Aralık 2026),
    // bu yüzden çıkarıldı. Ana sunucu sık sık "kapasite dolu" (502/504/429) diyor; mail.ru aynası çoğu zaman cevap veriyor.
    private val SUNUCULAR = listOf("https://overpass-api.de/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter")
    private const val UA = "EzanVakti-Android/1.0 (+https://github.com/serdar5884/ezan-vakti)"

    /** Sunucuları aynı anda dener, ilk geçerli cevabı kullanır; hepsi yoğunsa kısa bekleyip bir tur daha dener. */
    fun ara(enlem: Double, boylam: Double, yaricap: Int, onbellek: java.io.File? = null): List<Cami> {
        val o = "(node[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$yaricap,$enlem,$boylam);" +
            "way[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$yaricap,$enlem,$boylam););out center tags 120;"
        val sorgu = "[out:json][timeout:25];$o"
        val hatalar = ArrayList<Exception>()
        for (tur in 0 until 2) {
            if (tur > 0) Thread.sleep(2500)
            val sonuc = yarisir(sorgu, hatalar)
            if (sonuc != null) {
                val liste = ayristir(sonuc, enlem, boylam)
                onbellek?.let { f -> runCatching { f.writeText(JSONObject().put("en", enlem).put("bo", boylam).put("r", yaricap).put("veri", sonuc).toString()) } }
                return liste
            }
            if (hatalar.isNotEmpty() && hatalar.all { it is java.net.UnknownHostException }) break
        }
        val internetYok = hatalar.isNotEmpty() && hatalar.all { it is java.net.UnknownHostException }
        throw CamiHatasi(internetYok, hatalar.joinToString("; ") { it.message ?: it.javaClass.simpleName })
    }

    /** Son başarılı arama, şimdiki konuma 2 km'den yakınsa ve aynı çevre içinse, ondan liste. */
    fun eskiListe(onbellek: java.io.File, enlem: Double, boylam: Double, yaricap: Int): List<Cami>? = runCatching {
        val j = JSONObject(onbellek.readText())
        val m = FloatArray(1)
        android.location.Location.distanceBetween(enlem, boylam, j.getDouble("en"), j.getDouble("bo"), m)
        if (m[0] > 2000 || j.getInt("r") < yaricap) null
        else ayristir(j.getString("veri"), enlem, boylam).filter { it.mesafe <= yaricap + 300 }
    }.getOrNull()

    private fun yarisir(sorgu: String, hatalar: MutableList<Exception>): String? {
        val havuz = java.util.concurrent.Executors.newFixedThreadPool(SUNUCULAR.size)
        val tamam = java.util.concurrent.ExecutorCompletionService<String>(havuz)
        SUNUCULAR.forEach { s -> tamam.submit { iste(s, sorgu) } }
        try {
            repeat(SUNUCULAR.size) {
                val f = tamam.poll(40, java.util.concurrent.TimeUnit.SECONDS) ?: run { hatalar.add(java.net.SocketTimeoutException("zaman aşımı")); return null }
                try { return f.get() } catch (e: java.util.concurrent.ExecutionException) { hatalar.add((e.cause as? Exception) ?: e) }
            }
            return null
        } finally { havuz.shutdownNow() }
    }

    private fun iste(sunucu: String, sorgu: String): String {
        val c = java.net.URL(sunucu).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 35000
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        try {
            c.outputStream.use { it.write(("data=" + URLEncoder.encode(sorgu, "UTF-8")).toByteArray()) }
            val kod = c.responseCode
            if (kod != 200) throw RuntimeException("$sunucu HTTP $kod")
            val metin = c.inputStream.bufferedReader().use { it.readText() }
            // Bozuk sunucular 200 ile HTML hata sayfası, yoğun olanlar JSON içinde "remark" ile hata döndürebilir
            val j = runCatching { JSONObject(metin) }.getOrNull() ?: throw RuntimeException("$sunucu geçersiz cevap")
            val not = j.optString("remark")
            if (!j.has("elements") || (not.contains("error", true) && j.getJSONArray("elements").length() == 0))
                throw RuntimeException("$sunucu: ${not.ifEmpty { "veri yok" }}")
            return metin
        } finally { c.disconnect() }
    }

    private fun ayristir(metin: String, enlem: Double, boylam: Double): List<Cami> {
        val dizi = JSONObject(metin).getJSONArray("elements")
        val sonuc = ArrayList<Cami>()
        for (i in 0 until dizi.length()) {
            val e = dizi.getJSONObject(i)
            val t = e.optJSONObject("tags") ?: JSONObject()
            val en: Double; val bo: Double
            if (e.has("lat")) { en = e.getDouble("lat"); bo = e.getDouble("lon") }
            else { val c = e.optJSONObject("center") ?: continue; en = c.getDouble("lat"); bo = c.getDouble("lon") }
            var ad = t.optString("name:tr").ifEmpty { t.optString("name") }
            if (ad.isEmpty()) ad = if (t.optString("building") == "mosque" || t.optString("name").isEmpty()) "Cami" else continue
            val adres = listOf(t.optString("addr:street"), t.optString("addr:neighbourhood").ifEmpty { t.optString("addr:suburb") })
                .filter { it.isNotEmpty() }.joinToString(", ")
            val m = FloatArray(1)
            android.location.Location.distanceBetween(enlem, boylam, en, bo, m)
            sonuc.add(Cami(ad, en, bo, adres, m[0].toInt()))
        }
        // Aynı yerin tekrarlarını (bina + alan) ele
        return sonuc.sortedBy { it.mesafe }.distinctBy { it.ad + (it.enlem * 2000).toInt() + (it.boylam * 2000).toInt() }
    }

    /** Leaflet haritası (OpenStreetMap karoları). */
    fun harita(benEn: Double, benBo: Double, liste: List<Cami>, koyu: Boolean): String {
        val p = liste.take(60).joinToString(",", "[", "]") { "[${it.enlem},${it.boylam},${JSONObject.quote(it.ad)}]" }
        return """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"><script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>html,body,#m{margin:0;height:100%;background:#222}${if (koyu) ".leaflet-tile{filter:invert(1) hue-rotate(180deg) brightness(.9) contrast(.9)}" else ""}</style></head>
<body><div id="m"></div><script>
var P=$p,me=[$benEn,$benBo],cizgi=null;
var map=L.map('m').setView(me,15);
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);
L.circleMarker(me,{radius:8,color:'#fff',weight:3,fillColor:'#2979ff',fillOpacity:1}).addTo(map);
var g=[me];
P.forEach(function(c,i){L.circleMarker([c[0],c[1]],{radius:9,color:'#fff',weight:2,fillColor:'#1fbf8f',fillOpacity:1}).addTo(map).bindPopup(c[2]);g.push([c[0],c[1]]);});
if(g.length>1)map.fitBounds(g,{padding:[24,24],maxZoom:17});
function odak(i){var c=P[i];if(!c)return;if(cizgi)map.removeLayer(cizgi);cizgi=L.polyline([me,[c[0],c[1]]],{color:'#1fbf8f',weight:4,dashArray:'6 8'}).addTo(map);map.fitBounds([me,[c[0],c[1]]],{padding:[40,40],maxZoom:18});}
</script></body></html>"""
    }
}
