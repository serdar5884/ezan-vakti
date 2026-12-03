package com.serdar.ezanvakti

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class HalkaCuz(val isim: String, val durum: Int, val cihaz: String, val sayfa: Int = 0, val uye: String = "")
data class HalkaUye(val id: String, val isim: String, val cuzler: List<Int>, val uid: String)
data class Halka(
    val kod: String, val ad: String, val hatim: Int, val cuzler: Map<Int, HalkaCuz>,
    val tur: String = "acik", val yonetici: String = "", val kisiBasi: Int = 3, val serbest: Boolean = true,
    val uyeler: List<HalkaUye> = emptyList()
)
data class AcikHalka(val kod: String, val ad: String, val bos: Int, val biten: Int, val t: Long, val bildirim: Int, val benBildirdim: Boolean)

/** Ortak hatim halkası: Firebase Realtime Database (REST) + anonim giriş. */
object OrtakHatim {
    private const val DB = "https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app"
    private const val API = "AIzaSyCSY3GDXeBz6gWuQu3hd1Nc77hh5ShCF8w"
    private const val HARFLER = "ABCDEFGHJKLMNPRSTUVYZ23456789"
    const val EN_FAZLA = 5
    const val KISI_BASI_EN_FAZLA = 3
    const val ACIK = "acik"; const val DAVET = "davet"; const val ATAMA = "atama"
    const val SITE = "https://serdar5884.github.io/ezan-vakti/hatim.html"

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ortak_hatim", Context.MODE_PRIVATE)

    // ---------- Anonim giriş ----------
    /** Bu telefonun kimliği (anonim giriş uid). Giriş henüz yapılmadıysa boş. */
    fun cihaz(ctx: Context): String = sp(ctx).getString("uid", "") ?: ""

    private fun post(adres: String, govde: String, tur: String): JSONObject {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 15000; c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", tur)
        try {
            c.outputStream.use { it.write(govde.toByteArray()) }
            if (c.responseCode !in 200..299) throw RuntimeException("Giriş yapılamadı (${c.responseCode})")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }

    @Synchronized
    private fun jeton(ctx: Context): String {
        val p = sp(ctx)
        val j = p.getString("jeton", "") ?: ""
        if (j.isNotEmpty() && System.currentTimeMillis() < p.getLong("jeton_son", 0)) return j
        val yenile = p.getString("yenile", "") ?: ""
        val o = if (yenile.isNotEmpty()) runCatching {
            val r = post("https://securetoken.googleapis.com/v1/token?key=$API",
                "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(yenile, "UTF-8"), "application/x-www-form-urlencoded")
            Triple(r.getString("id_token"), r.getString("refresh_token"), r.getString("user_id")) to r.optString("expires_in", "3600")
        }.getOrNull() else null
        val (uc, sure) = o ?: run {
            val r = post("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API", "{\"returnSecureToken\":true}", "application/json")
            Triple(r.getString("idToken"), r.getString("refreshToken"), r.getString("localId")) to r.optString("expiresIn", "3600")
        }
        p.edit().putString("jeton", uc.first).putString("yenile", uc.second).putString("uid", uc.third)
            .putLong("jeton_son", System.currentTimeMillis() + ((sure.toLongOrNull() ?: 3600) - 120) * 1000).apply()
        return uc.first
    }

    /** Ağ işlerinden önce çağrılır: giriş yoksa yapar (arka planda) */
    fun girisYap(ctx: Context) { jeton(ctx) }

    // ---------- Yerel liste ----------
    fun isim(ctx: Context) = sp(ctx).getString("isim", "") ?: ""
    fun setIsim(ctx: Context, v: String) = sp(ctx).edit().putString("isim", v.take(40)).apply()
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

    // ---------- Veritabanı ----------
    private lateinit var uygulama: Context
    fun baslat(ctx: Context) { uygulama = ctx.applicationContext }

    private fun istek(yontem: String, yol: String, govde: String? = null): String {
        val j = jeton(uygulama)
        val c = URL("$DB/$yol.json?auth=$j").openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 15000
        if (yontem == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = yontem
        try {
            if (govde != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(govde.toByteArray()) }
            }
            val kod = c.responseCode
            if (kod == 401 || kod == 403) throw RuntimeException("Bu işlem için yetkiniz yok")
            if (kod !in 200..299) throw RuntimeException("Sunucu hatası $kod")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    fun normalKod(k: String) = k.uppercase(java.util.Locale.ROOT).filter { it in HARFLER }

    private fun cuzOku(c: JSONObject) = HalkaCuz(c.optString("isim"), c.optInt("durum"), c.optString("cihaz"), c.optInt("s"), c.optString("uye"))
    private fun liste(s: String) = s.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..30 }.distinct().sorted()

    fun getir(kod: String): Halka? {
        val m = istek("GET", "halkalar/$kod")
        if (m.trim() == "null") return null
        val o = JSONObject(m)
        val cz = HashMap<Int, HalkaCuz>()
        o.optJSONObject("cuzler")?.let { j -> for (k in j.keys()) { val c = j.optJSONObject(k) ?: continue; k.toIntOrNull()?.let { cz[it] = cuzOku(c) } } }
        o.optJSONArray("cuzler")?.let { a -> for (i in 0 until a.length()) { val c = a.optJSONObject(i) ?: continue; cz[i] = cuzOku(c) } }
        val uyeler = ArrayList<HalkaUye>()
        o.optJSONObject("uyeler")?.let { j ->
            for (k in j.keys()) { val u = j.optJSONObject(k) ?: continue; uyeler.add(HalkaUye(k, u.optString("isim"), liste(u.optString("cuzler")), u.optString("uid"))) }
        }
        uyeler.sortBy { it.cuzler.firstOrNull() ?: 99 }
        return Halka(kod, o.optString("ad", "Hatim halkası"), o.optInt("hatim"), cz,
            o.optString("tur", ACIK).ifEmpty { ACIK }, o.optString("yonetici"), o.optInt("kisiBasi", KISI_BASI_EN_FAZLA).coerceIn(1, KISI_BASI_EN_FAZLA),
            o.optBoolean("serbest", true), uyeler)
    }

    fun olustur(ad: String, tur: String, kisiBasi: Int, serbest: Boolean): String {
        repeat(5) {
            val kod = (1..6).map { HARFLER.random() }.joinToString("")
            if (istek("GET", "halkalar/$kod").trim() == "null") {
                istek("PUT", "halkalar/$kod/yonetici", JSONObject.quote(cihaz(uygulama)))
                istek("PUT", "halkalar/$kod/ad", JSONObject.quote(ad.take(60)))
                istek("PUT", "halkalar/$kod/olusturma", System.currentTimeMillis().toString())
                istek("PUT", "halkalar/$kod/hatim", "0")
                istek("PUT", "halkalar/$kod/tur", JSONObject.quote(tur))
                istek("PUT", "halkalar/$kod/kisiBasi", kisiBasi.coerceIn(1, KISI_BASI_EN_FAZLA).toString())
                istek("PUT", "halkalar/$kod/serbest", serbest.toString())
                if (tur == ACIK) acikGuncelle(getir(kod) ?: return kod, adDa = true)
                return kod
            }
        }
        throw RuntimeException("Kod üretilemedi")
    }

    /** Yönetici ayarları */
    fun ayarla(h: Halka, tur: String, kisiBasi: Int, serbest: Boolean) {
        istek("PUT", "halkalar/${h.kod}/tur", JSONObject.quote(tur))
        istek("PUT", "halkalar/${h.kod}/kisiBasi", kisiBasi.coerceIn(1, KISI_BASI_EN_FAZLA).toString())
        istek("PUT", "halkalar/${h.kod}/serbest", serbest.toString())
        if (tur == ACIK) getir(h.kod)?.let { acikGuncelle(it, adDa = true) } else runCatching { istek("DELETE", "acik/${h.kod}") }
    }
    fun yoneticiDevret(kod: String, uid: String) { istek("PUT", "halkalar/$kod/yonetici", JSONObject.quote(uid)) }

    fun cuzSayfa(no: Int) = (if (no < 30) Mushaf.CUZ_SAYFA[no] else Mushaf.SAYFA_SAYISI + 1) - Mushaf.CUZ_SAYFA[no - 1]

    private fun cuzJson(isim: String, durum: Int, cihaz: String, uye: String, sayfa: Int = 0) =
        JSONObject().put("isim", isim.ifBlank { "İsimsiz" }.take(40)).put("durum", durum).put("cihaz", cihaz).put("t", System.currentTimeMillis())
            .apply { if (uye.isNotEmpty()) put("uye", uye); if (durum == 0 && sayfa > 0) put("s", sayfa) }

    /** Boşsa cüzü alır. 1: alındı, 0: başkası almış, 2: kişi sınırı doldu */
    fun cuzAl(ctx: Context, kod: String, no: Int, uye: String = ""): Int {
        val h = getir(kod) ?: return 0
        val ben = cihaz(ctx)
        val mevcut = h.cuzler[no]
        if (mevcut != null) return if (mevcut.cihaz == ben) 1 else 0
        if (uye.isEmpty() && h.cuzler.values.count { it.cihaz == ben } >= EN_FAZLA) return 2
        istek("PUT", "halkalar/$kod/cuzler/$no", cuzJson(isim(ctx), 0, ben, uye).toString())
        h.cuzler.let { acikGuncelleSessiz(kod) }
        return 1
    }

    /** Kendi cüzünü güncelle (okundu / sayfa); üye bağlantısı korunur */
    fun yaz(ctx: Context, kod: String, no: Int, durum: Int, sayfa: Int = 0, uye: String = "") {
        val u = uye.ifEmpty { runCatching { JSONObject(istek("GET", "halkalar/$kod/cuzler/$no")).optString("uye") }.getOrDefault("") }
        istek("PUT", "halkalar/$kod/cuzler/$no", cuzJson(isim(ctx), durum, cihaz(ctx), u, sayfa).toString())
        acikGuncelleSessiz(kod)
    }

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
            if (top >= cuzSayfa(n)) yaz(ctx, kod, n, 1, uye = cz.uye) else yaz(ctx, kod, n, 0, top, cz.uye)
        }
        return atlanan
    }

    fun birak(kod: String, no: Int) { istek("DELETE", "halkalar/$kod/cuzler/$no"); acikGuncelleSessiz(kod) }

    // ---------- Üyeler (davetli / yönetici belirler) ----------
    /** Yönetici: kişi ekler ya da kişinin cüzlerini değiştirir */
    fun uyeKaydet(h: Halka, uyeId: String?, isim: String, cuzler: List<Int>) {
        val id = uyeId ?: ("u" + (1..9).map { HARFLER.random() }.joinToString(""))
        val eski = h.uyeler.firstOrNull { it.id == id }
        val uid = eski?.uid ?: ""
        // bırakılan cüzler
        eski?.cuzler?.filter { it !in cuzler }?.forEach { n -> if (h.cuzler[n]?.uye == id) istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
        istek("PATCH", "halkalar/${h.kod}/uyeler/$id", JSONObject().put("isim", isim.take(40)).put("cuzler", cuzler.joinToString(",")).put("t", System.currentTimeMillis()).toString())
        for (n in cuzler) {
            val m = h.cuzler[n]
            if (m != null && m.uye == id) continue
            istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(isim, 0, uid, id).toString())
        }
        acikGuncelleSessiz(h.kod)
    }

    fun uyeCikar(h: Halka, u: HalkaUye) {
        u.cuzler.forEach { n -> if (h.cuzler[n]?.uye == u.id) istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
        istek("DELETE", "halkalar/${h.kod}/uyeler/${u.id}")
    }

    /** Yönetici belirler: kişi listeden adını seçer, cüzleri telefonuna bağlanır */
    fun uyeSahiplen(ctx: Context, h: Halka, u: HalkaUye) {
        val ben = cihaz(ctx)
        if (u.uid.isNotEmpty() && u.uid != ben) throw RuntimeException("Bu isim başka bir telefonda kabul edilmiş")
        istek("PUT", "halkalar/${h.kod}/uyeler/${u.id}/uid", JSONObject.quote(ben))
        if (isim(ctx).isBlank()) setIsim(ctx, u.isim)
        for (n in u.cuzler) {
            val c = h.cuzler[n]
            if (c != null && c.uye == u.id) istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(u.isim, c.durum, ben, u.id, c.sayfa).toString())
        }
    }

    /** Davetli halka: bağlantıyı kabul eden üye olur, sıradaki boş cüzleri alır */
    fun davetKabul(ctx: Context, h: Halka): List<Int> {
        val ben = cihaz(ctx)
        h.uyeler.firstOrNull { it.id == ben }?.let { return it.cuzler }
        val bos = (1..30).filter { h.cuzler[it] == null }.take(h.kisiBasi)
        istek("PUT", "halkalar/${h.kod}/uyeler/$ben", JSONObject().put("isim", isim(ctx).ifBlank { "İsimsiz" }.take(40))
            .put("cuzler", bos.joinToString(",")).put("uid", ben).put("t", System.currentTimeMillis()).toString())
        val alinan = ArrayList<Int>()
        for (n in bos) if (runCatching { istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(isim(ctx), 0, ben, ben).toString()) }.isSuccess) alinan.add(n)
        if (alinan != bos) istek("PATCH", "halkalar/${h.kod}/uyeler/$ben", JSONObject().put("cuzler", alinan.joinToString(",")).toString())
        return alinan
    }

    /** 30 cüz bitince yeni hatim. Üyelerin cüzleri grup kadar (kişi başı cüz sayısı) kayar; serbest alınanlar boşalır. */
    fun yeniHatim(h: Halka) {
        val kaydir = h.kisiBasi
        istek("PUT", "halkalar/${h.kod}/hatim", (h.hatim + 1).toString())
        for (n in 1..30) if (h.cuzler[n] != null) runCatching { istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
        if (h.tur != ACIK) for (u in h.uyeler) {
            val yeni = u.cuzler.map { ((it - 1 + kaydir) % 30) + 1 }.sorted()
            runCatching { istek("PATCH", "halkalar/${h.kod}/uyeler/${u.id}", JSONObject().put("cuzler", yeni.joinToString(",")).toString()) }
            for (n in yeni) runCatching { istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(u.isim, 0, u.uid, u.id).toString()) }
        }
        acikGuncelleSessiz(h.kod)
    }

    // ---------- Herkese açık hatimler listesi ----------
    private fun acikGuncelle(h: Halka, adDa: Boolean = false) {
        if (h.tur != ACIK) return
        if (adDa) istek("PUT", "acik/${h.kod}/ad", JSONObject.quote(h.ad.take(60)))
        istek("PATCH", "acik/${h.kod}", JSONObject().put("bos", (1..30).count { h.cuzler[it] == null })
            .put("biten", (1..30).count { h.cuzler[it]?.durum == 1 }).put("t", System.currentTimeMillis()).toString())
    }
    private fun acikGuncelleSessiz(kod: String) { runCatching { getir(kod)?.let { acikGuncelle(it) } } }

    fun acikListe(ctx: Context): List<AcikHalka> {
        val m = istek("GET", "acik")
        if (m.trim() == "null") return emptyList()
        val o = JSONObject(m); val ben = cihaz(ctx)
        val sinir = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        val l = ArrayList<AcikHalka>()
        for (k in o.keys()) {
            val a = o.optJSONObject(k) ?: continue
            val b = a.optJSONObject("bildir")
            val bildirim = b?.length() ?: 0
            val h = AcikHalka(k, a.optString("ad"), a.optInt("bos"), a.optInt("biten"), a.optLong("t"), bildirim, b?.has(ben) == true)
            if (h.ad.isBlank() || h.bildirim >= 2 || h.bos <= 0 || h.t < sinir) continue
            l.add(h)
        }
        return l.sortedWith(compareByDescending<AcikHalka> { it.bos }.thenByDescending { it.t })
    }

    fun bildir(ctx: Context, kod: String) { istek("PUT", "acik/$kod/bildir/${cihaz(ctx)}", "true") }
}
