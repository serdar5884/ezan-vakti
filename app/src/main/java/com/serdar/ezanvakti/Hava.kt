package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Meteoroloji Genel Müdürlüğü (MGM) verisiyle seçili ilin hava durumu. */
object Hava {
    class Saat(val saat: String, val kod: String, val sicak: Int, val gun: Int = 0)
    class Gun(val kod: String, val dusuk: Int?, val yuksek: Int?)
    class Veri(
        val yer: String, val sicak: Int, val hissedilen: Int?, val nem: Int?, val ruzgar: Int?, val kod: String,
        val enDusuk: Int?, val enYuksek: Int?, val saatlik: List<Saat>, val gunler: List<Gun>, val zaman: Long,
        val saatTumu: List<Saat> = emptyList()
    )

    private const val TEMEL = "https://servis.mgm.gov.tr/web/"
    private const val OMUR = 30 * 60_000L
    @Volatile private var son: Veri? = null
    @Volatile private var sonAnahtar = ""
    @Volatile private var calisiyor = false

    private fun al(yol: String): String {
        val c = URL(TEMEL + yol).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 12000
        c.setRequestProperty("Origin", "https://www.mgm.gov.tr")
        c.setRequestProperty("Referer", "https://www.mgm.gov.tr/")
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) EzanVakti")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun tamsayi(o: JSONObject, vararg adlar: String): Int? {
        for (a in adlar) if (o.has(a) && !o.isNull(a)) {
            val d = o.optDouble(a, Double.NaN)
            if (!d.isNaN() && d > -90 && d < 90 + 1000) return Math.round(d).toInt()
        }
        return null
    }

    /** Önbelleği boşaltır: bir sonraki yükleme sunucudan yeniden çeker. */
    fun temizle() { son = null; sonAnahtar = "" }

    /** Önbellekteki (30 dk) veri; yoksa null. */
    fun onbellek(ctx: Context): Veri? {
        val a = Ayarlar(ctx).konumAdi
        val v = son
        if (v != null && sonAnahtar == a && System.currentTimeMillis() - v.zaman < OMUR) return v
        return null
    }

    fun yukle(ctx: Context, bitti: (Veri?) -> Unit) {
        val a = Ayarlar(ctx).konumAdi
        onbellek(ctx)?.let { bitti(it); return }
        if (calisiyor) { bitti(if (sonAnahtar == a) son else null); return }
        calisiyor = true
        Thread {
            val v = runCatching { cek(a) }.getOrNull()
            if (v != null) { son = v; sonAnahtar = a }
            calisiyor = false
            bitti(v ?: (if (sonAnahtar == a) son else null))
        }.start()
    }

    private fun cek(konumAdi: String): Veri {
        val parcalar = konumAdi.replace(" (Konumum)", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
        var secilen: JSONObject? = null
        for (il in parcalar.reversed()) {
            val liste = JSONArray(al("merkezler?il=" + java.net.URLEncoder.encode(il, "UTF-8")))
            if (liste.length() == 0) continue
            val ilce = parcalar.firstOrNull()
            var bulunan: JSONObject? = null
            for (i in 0 until liste.length()) {
                val o = liste.getJSONObject(i)
                if (ilce != null && o.optString("ilce").equals(ilce, true)) { bulunan = o; break }
            }
            if (bulunan == null) for (i in 0 until liste.length()) {
                val o = liste.getJSONObject(i)
                if (o.optString("ilce").equals(o.optString("il"), true) || o.optString("ilce").equals("Merkez", true)) { bulunan = o; break }
            }
            secilen = bulunan ?: liste.getJSONObject(0); break
        }
        val m = secilen ?: throw RuntimeException("Merkez bulunamadı")
        val merkezId = m.optInt("merkezId")
        val gun = m.optInt("gunlukTahminIstNo", m.optInt("gunlukTahminIstNo", 0))
        val saat = m.optInt("saatlikTahminIstNo", 0)
        val yer = m.optString("ilce").ifEmpty { m.optString("il") }

        val sd = JSONArray(al("sondurumlar?merkezid=$merkezId")).getJSONObject(0)
        val sicak = tamsayi(sd, "sicaklik") ?: throw RuntimeException("Sıcaklık yok")
        val kod = sd.optString("hadiseKodu")

        var dusuk: Int? = null; var yuksek: Int? = null
        val gunler = ArrayList<Gun>()
        if (gun != 0) runCatching {
            val g = JSONArray(al("tahminler/gunluk?istno=$gun")).getJSONObject(0)
            dusuk = tamsayi(g, "enDusukGun1"); yuksek = tamsayi(g, "enYuksekGun1")
            for (i in 1..5) {
                val kodG = g.optString("hadiseGun$i")
                if (kodG.isEmpty() && !g.has("enDusukGun$i")) break
                gunler.add(Gun(kodG, tamsayi(g, "enDusukGun$i"), tamsayi(g, "enYuksekGun$i")))
            }
        }
        val liste = ArrayList<Saat>()
        val tumu = ArrayList<Saat>()
        var kodSon = kod
        if (saat != 0) runCatching {
            val t = JSONArray(al("tahminler/saatlik?istno=$saat")).getJSONObject(0).getJSONArray("tahmin")
            val simdi = java.time.LocalDateTime.now()
            for (i in 0 until t.length()) {
                val o = t.getJSONObject(i)
                val z = runCatching {
                    java.time.OffsetDateTime.parse(o.getString("tarih")).atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime()
                }.getOrNull() ?: continue
                if (z.isBefore(simdi.minusHours(1))) continue
                val s = tamsayi(o, "sicaklik") ?: continue
                val gunFark = java.time.temporal.ChronoUnit.DAYS.between(simdi.toLocalDate(), z.toLocalDate()).toInt()
                tumu.add(Saat("%02d:00".format(z.hour), o.optString("hadise"), s, gunFark))
                if (liste.size < 5) liste.add(Saat("%02d:00".format(z.hour), o.optString("hadise"), s))
            }
        }
        return Veri(yer, sicak, tamsayi(sd, "hissedilenSicaklik"), tamsayi(sd, "nem"), tamsayi(sd, "ruzgarHiz"), kodSon,
            dusuk, yuksek, liste, gunler, System.currentTimeMillis(), tumu)
    }

    fun ad(kod: String) = when (kod.uppercase()) {
        "A" -> "Açık"; "AB" -> "Az bulutlu"; "PB" -> "Parçalı bulutlu"; "CB" -> "Çok bulutlu"
        "HY" -> "Hafif yağmurlu"; "Y" -> "Yağmurlu"; "KY" -> "Kuvvetli yağmurlu"
        "HSY" -> "Hafif sağanak"; "SY" -> "Sağanak"; "MSY" -> "Mevzi sağanak"; "KSY" -> "Kuvvetli sağanak"
        "GSY" -> "Gök gürültülü sağanak"; "KGY" -> "Kuvvetli gök gürültülü"
        "HK", "HKY" -> "Hafif karlı"; "K" -> "Karlı"; "YKY" -> "Yoğun karlı"; "KKY" -> "Karla karışık yağmur"
        "S" -> "Sisli"; "R" -> "Rüzgârlı"; "DY" -> "Dolu"; "KR" -> "Karla karışık"; "GKR" -> "Güneşli"
        else -> "Hava durumu"
    }

    fun simge(kod: String) = when (kod.uppercase()) {
        "A" -> "☀️"; "AB" -> "🌤️"; "PB" -> "⛅"; "CB" -> "☁️"
        "HY", "Y", "KY", "HSY", "SY", "MSY", "KSY" -> "🌧️"
        "GSY", "KGY" -> "⛈️"
        "HK", "HKY", "K", "YKY", "KKY", "KR" -> "❄️"
        "S" -> "🌫️"; "R" -> "💨"; "DY" -> "🌨️"
        else -> "🌡️"
    }
}
