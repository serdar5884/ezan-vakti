package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class HutbeKaydi(val tarih: LocalDate, val baslik: String, val pdf: String, val ses: String)

/** Diyanet cuma ve bayram hutbeleri (e-Devlet "Diyanet İşleri Cuma ve Bayram Hutbeleri" listesi). */
object Hutbeler {
    private const val LISTE = "https://www.turkiye.gov.tr/diyanet-isleri-cuma-ve-bayram-hutbeleri"
    private const val UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    const val KAYNAK = "Kaynak: T.C. Diyanet İşleri Başkanlığı (turkiye.gov.tr)"
    private var cerezVar = false

    private fun cerez() {
        if (cerezVar) return
        if (java.net.CookieHandler.getDefault() == null) java.net.CookieHandler.setDefault(java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL))
        cerezVar = true
    }

    fun klasor(ctx: Context) = File(ctx.filesDir, "hutbe").apply { mkdirs() }
    fun pdfDosya(ctx: Context, h: HutbeKaydi) = File(klasor(ctx), "${h.tarih}.pdf")
    fun sesDosya(ctx: Context, h: HutbeKaydi) = File(klasor(ctx), "${h.tarih}.mp3")
    fun indirildi(ctx: Context, h: HutbeKaydi) = pdfDosya(ctx, h).let { it.exists() && it.length() > 1000 }

    private fun ac(adres: String): HttpURLConnection {
        cerez()
        var a = adres; var n = 0
        while (true) {
            val c = URL(a).openConnection() as HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 40000; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Referer", LISTE)
            val k = c.responseCode
            if (k in 300..399 && n++ < 6) {
                val yer = c.getHeaderField("Location") ?: return c
                c.disconnect(); a = URL(URL(a), yer).toString().replaceFirst("http://", "https://"); continue
            }
            return c
        }
    }

    private fun temizle(s: String) = android.text.Html.fromHtml(s.replace(Regex("<[^>]+>"), " "), android.text.Html.FROM_HTML_MODE_LEGACY)
        .toString().replace(Regex("\\s+"), " ").trim()

    private fun cozumle(html: String): List<HutbeKaydi> {
        val l = ArrayList<HutbeKaydi>()
        val tarihR = Regex("(\\d{2})\\.(\\d{2})\\.(\\d{4})")
        for (sat in html.split(Regex("<tr[\\s>]", RegexOption.IGNORE_CASE)).drop(1)) {
            val tr = sat.substringBefore("</tr>")
            val tdler = Regex("<td[^>]*>(.*?)</td>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).findAll(tr).map { it.groupValues[1] }.toList()
            if (tdler.size < 2) continue
            val t = tarihR.find(temizle(tdler[0])) ?: continue
            val tarih = runCatching { LocalDate.of(t.groupValues[3].toInt(), t.groupValues[2].toInt(), t.groupValues[1].toInt()) }.getOrNull() ?: continue
            val baslik = temizle(tdler[1])
            val hrefler = Regex("href=\"([^\"]+)\"").findAll(tr).map { it.groupValues[1].replace("&amp;", "&") }.toList()
            val pdf = hrefler.firstOrNull { it.contains("tur=pdf") }?.let { URL(URL(LISTE), it).toString() } ?: continue
            val ses = hrefler.firstOrNull { it.lowercase().endsWith(".mp3") }?.replaceFirst("http://", "https://") ?: ""
            l.add(HutbeKaydi(tarih, baslik, pdf, ses))
        }
        return l
    }

    private fun onbellekDosya(ctx: Context) = File(klasor(ctx), "liste.json")

    fun kayitli(ctx: Context): List<HutbeKaydi> = runCatching {
        val a = JSONArray(onbellekDosya(ctx).readText())
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            HutbeKaydi(LocalDate.parse(it.getString("t")), it.getString("b"), it.getString("p"), it.optString("s"))
        }
    }.getOrDefault(emptyList())

    /** Güncel listeyi indirir (çerezleri de alır); olmazsa kayıtlı listeyi döndürür */
    fun liste(ctx: Context): List<HutbeKaydi> {
        val c = ac(LISTE)
        val html = try {
            if (c.responseCode != 200) throw RuntimeException("sunucu yanıtı ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
        val l = cozumle(html).sortedByDescending { it.tarih }
        if (l.isEmpty()) throw RuntimeException("Hutbe listesi okunamadı")
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("t", it.tarih.toString()).put("b", it.baslik).put("p", it.pdf).put("s", it.ses)) }
        runCatching { onbellekDosya(ctx).writeText(a.toString()) }
        return l
    }

    private fun indir(adres: String, hedef: File, pdfMi: Boolean) {
        val c = ac(adres)
        try {
            if (c.responseCode != 200) throw RuntimeException("sunucu yanıtı ${c.responseCode}")
            val tmp = File(hedef.parentFile, hedef.name + ".tmp")
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            val bas = tmp.inputStream().use { val b = ByteArray(5); it.read(b); String(b) }
            if (pdfMi && !bas.startsWith("%PDF")) { tmp.delete(); throw RuntimeException("PDF alınamadı") }
            if (tmp.length() < 1000) { tmp.delete(); throw RuntimeException("dosya boş") }
            tmp.renameTo(hedef)
        } finally { c.disconnect() }
    }

    /** PDF'i indirir. e-Devlet bağlantısı oturuma bağlı olduğundan önce liste yenilenir. */
    fun pdfIndir(ctx: Context, h: HutbeKaydi): File {
        val f = pdfDosya(ctx, h)
        if (f.exists() && f.length() > 1000) return f
        val guncel = runCatching { liste(ctx).firstOrNull { it.tarih == h.tarih } }.getOrNull() ?: h
        indir(guncel.pdf, f, true)
        return f
    }

    fun sesIndir(ctx: Context, h: HutbeKaydi): File {
        val f = sesDosya(ctx, h)
        if (f.exists() && f.length() > 10_000) return f
        if (h.ses.isEmpty()) throw RuntimeException("Bu hutbenin sesi yok")
        indir(h.ses, f, false)
        return f
    }
}
