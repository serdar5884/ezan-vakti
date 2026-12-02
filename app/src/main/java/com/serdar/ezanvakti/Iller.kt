package com.serdar.ezanvakti

data class Il(val ad: String, val enlem: Double, val boylam: Double)

object Iller {
    val liste: List<Il> = listOf(
        Il("Adana", 37.0000, 35.3213), Il("Adıyaman", 37.7648, 38.2786),
        Il("Afyonkarahisar", 38.7507, 30.5567), Il("Ağrı", 39.7191, 43.0503),
        Il("Aksaray", 38.3687, 34.0370), Il("Amasya", 40.6499, 35.8353),
        Il("Ankara", 39.9334, 32.8597), Il("Antalya", 36.8969, 30.7133),
        Il("Ardahan", 41.1105, 42.7022), Il("Artvin", 41.1828, 41.8183),
        Il("Aydın", 37.8560, 27.8416), Il("Balıkesir", 39.6484, 27.8826),
        Il("Bartın", 41.6344, 32.3375), Il("Batman", 37.8812, 41.1351),
        Il("Bayburt", 40.2552, 40.2249), Il("Bilecik", 40.1451, 29.9799),
        Il("Bingöl", 38.8847, 40.4939), Il("Bitlis", 38.4006, 42.1095),
        Il("Bolu", 40.7350, 31.6061), Il("Burdur", 37.7203, 30.2908),
        Il("Bursa", 40.1885, 29.0610), Il("Çanakkale", 40.1553, 26.4142),
        Il("Çankırı", 40.6013, 33.6134), Il("Çorum", 40.5506, 34.9556),
        Il("Denizli", 37.7765, 29.0864), Il("Diyarbakır", 37.9144, 40.2306),
        Il("Düzce", 40.8438, 31.1565), Il("Edirne", 41.6818, 26.5623),
        Il("Elazığ", 38.6810, 39.2264), Il("Erzincan", 39.7500, 39.5000),
        Il("Erzurum", 39.9000, 41.2700), Il("Eskişehir", 39.7767, 30.5206),
        Il("Gaziantep", 37.0662, 37.3833), Il("Giresun", 40.9128, 38.3895),
        Il("Gümüşhane", 40.4386, 39.5086), Il("Hakkari", 37.5833, 43.7333),
        Il("Hatay", 36.2021, 36.1600), Il("Iğdır", 39.9237, 44.0450),
        Il("Isparta", 37.7648, 30.5566), Il("İstanbul", 41.0082, 28.9784),
        Il("İzmir", 38.4237, 27.1428), Il("Kahramanmaraş", 37.5858, 36.9371),
        Il("Karabük", 41.2061, 32.6204), Il("Karaman", 37.1759, 33.2287),
        Il("Kars", 40.6013, 43.0975), Il("Kastamonu", 41.3887, 33.7827),
        Il("Kayseri", 38.7312, 35.4787), Il("Kilis", 36.7184, 37.1212),
        Il("Kırıkkale", 39.8468, 33.5153), Il("Kırklareli", 41.7333, 27.2167),
        Il("Kırşehir", 39.1425, 34.1709), Il("Kocaeli", 40.7654, 29.9408),
        Il("Konya", 37.8667, 32.4833), Il("Kütahya", 39.4167, 29.9833),
        Il("Malatya", 38.3552, 38.3095), Il("Manisa", 38.6191, 27.4289),
        Il("Mardin", 37.3212, 40.7245), Il("Mersin", 36.8000, 34.6333),
        Il("Muğla", 37.2153, 28.3636), Il("Muş", 38.9462, 41.7539),
        Il("Nevşehir", 38.6939, 34.6857), Il("Niğde", 37.9667, 34.6833),
        Il("Ordu", 40.9839, 37.8764), Il("Osmaniye", 37.0742, 36.2478),
        Il("Rize", 41.0201, 40.5234), Il("Sakarya", 40.6940, 30.4358),
        Il("Samsun", 41.2928, 36.3313), Il("Siirt", 37.9333, 41.9500),
        Il("Sinop", 42.0231, 35.1531), Il("Sivas", 39.7477, 37.0179),
        Il("Şanlıurfa", 37.1591, 38.7969), Il("Şırnak", 37.4187, 42.4918),
        Il("Tekirdağ", 40.9833, 27.5167), Il("Tokat", 40.3167, 36.5500),
        Il("Trabzon", 41.0015, 39.7178), Il("Tunceli", 39.1079, 39.5401),
        Il("Uşak", 38.6823, 29.4082), Il("Van", 38.4891, 43.4089),
        Il("Yalova", 40.6500, 29.2667), Il("Yozgat", 39.8181, 34.8147),
        Il("Zonguldak", 41.4564, 31.7987)
    )

    private var ilceVerisi: org.json.JSONObject? = null
    fun ilceler(ctx: android.content.Context, il: String): List<String> {
        if (ilceVerisi == null) ilceVerisi = runCatching {
            org.json.JSONObject(ctx.assets.open("ilceler.json").bufferedReader().use { it.readText() })
        }.getOrNull()
        val a = ilceVerisi?.optJSONArray(il) ?: return emptyList()
        return (0 until a.length()).map { a.getString(it) }
    }

    /** İlçe koordinatı: telefonun adres servisiyle bulunur, önbelleğe alınır; bulunamazsa null. Arka planda çağrılmalı. */
    @Suppress("DEPRECATION")
    fun ilceKonum(ctx: android.content.Context, il: String, ilce: String): Pair<Double, Double>? {
        // "Merkez" ilçesi = il merkezi (adres servisi "Merkez"i başka yerlerle karıştırıyor)
        if (ilce == "Merkez") liste.firstOrNull { it.ad == il }?.let { return it.enlem to it.boylam }
        val sp = ctx.getSharedPreferences("ilce_konum", android.content.Context.MODE_PRIVATE)
        val anahtar = "$il/$ilce"
        sp.getString(anahtar, null)?.split(",")?.let { if (it.size == 2) return it[0].toDouble() to it[1].toDouble() }
        if (!android.location.Geocoder.isPresent()) return null
        val g = android.location.Geocoder(ctx, java.util.Locale("tr", "TR"))
        val merkez = liste.firstOrNull { it.ad == il }
        val sorgular = listOf("$ilce, $il, Türkiye", "$ilce ilçesi, $il", "$ilce $il")
        for (q in sorgular) {
            val sonuc = runCatching { g.getFromLocationName(q, 3) }.getOrNull() ?: continue
            // İlin merkezine 150 km'den yakın olan ilk sonucu al
            val uygun = sonuc.firstOrNull { a ->
                merkez == null || Math.abs(a.latitude - merkez.enlem) + Math.abs(a.longitude - merkez.boylam) < 2.0
            } ?: continue
            sp.edit().putString(anahtar, "${uygun.latitude},${uygun.longitude}").apply()
            return uygun.latitude to uygun.longitude
        }
        return null
    }

    /** GPS konumuna en yakın il. */
    fun enYakin(enlem: Double, boylam: Double): Il = liste.minBy {
        val a = it.enlem - enlem
        val b = (it.boylam - boylam) * Math.cos(Math.toRadians(enlem))
        a * a + b * b
    }
}
