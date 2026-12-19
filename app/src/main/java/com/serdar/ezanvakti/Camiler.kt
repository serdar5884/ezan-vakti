package com.serdar.ezanvakti

import org.json.JSONObject
import java.net.URLEncoder

/** Yakındaki camiler (OpenStreetMap / Overpass verisi). Konum telefonda kalır, sunucuya yalnız arama çevresi gider. */
data class Cami(val ad: String, val enlem: Double, val boylam: Double, val adres: String, val mesafe: Int) {
    val yuruDk get() = maxOf(1, Math.round(mesafe / 80.0).toInt())
    val mesafeYazi get() = if (mesafe < 1000) "$mesafe m" else String.format(java.util.Locale("tr"), "%.1f km", mesafe / 1000.0)
}

object Camiler {
    private val SUNUCULAR = listOf("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter")

    fun ara(enlem: Double, boylam: Double, yaricap: Int): List<Cami> {
        val o = "(node[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$yaricap,$enlem,$boylam);" +
            "way[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$yaricap,$enlem,$boylam););out center tags 120;"
        val sorgu = "[out:json][timeout:25];$o"
        var hata: Exception? = null
        for (s in SUNUCULAR) {
            try {
                val metin = Ag.getir(s + "?data=" + URLEncoder.encode(sorgu, "UTF-8"))
                return ayristir(metin, enlem, boylam)
            } catch (e: Exception) { hata = e }
        }
        throw hata ?: RuntimeException("Bağlantı yok")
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
