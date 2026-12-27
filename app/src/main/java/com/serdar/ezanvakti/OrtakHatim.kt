package com.serdar.ezanvakti

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class HalkaCuz(val isim: String, val durum: Int, val cihaz: String, val sayfa: Int = 0, val uye: String = "")
data class HalkaUye(val id: String, val isim: String, val cuzler: List<Int>, val uid: String)
data class Halka(
    val kod: String, val ad: String, val hatim: Int, val cuzler: Map<Int, HalkaCuz>,
    val tur: String = "acik", val yonetici: String = "", val kisiBasi: Int = 3, val serbest: Boolean = true,
    val uyeler: List<HalkaUye> = emptyList(),
    /** Bitirme süresi (gün, 0 = süresiz), bu hatmin başlangıcı ve bitiş zamanı (ms, 0 = yok) */
    val sure: Int = 0, val baslangic: Long = 0, val bitis: Long = 0,
    /** Kilitli: yeni kişi cüz alamaz. Gizli: açık halka "Hatme Katıl" listesinde görünmez. */
    val kilit: Boolean = false, val gizli: Boolean = false,
    /** Grup yardımcıları: uid → isim (en çok YARDIMCI_EN_FAZLA) */
    val yardimcilar: Map<String, String> = emptyMap(),
    val hatirlatma: HalkaHatirlatma? = null,
    /** Grup resminin sürümü (yüklenme zamanı, 0 = resim yok). Resmin kendisi resimler/KOD altında durur. */
    val resim: Long = 0,
    /** "Bu cüz benim" diyen, yöneticinin onayını bekleyen kişiler */
    val talepler: List<HalkaTalep> = emptyList()
)
data class HalkaTalep(val uid: String, val isim: String, val no: Int, val t: Long)
data class HalkaHatirlatma(val metin: String, val t: Long, val gonderen: String, val gonderenAd: String)
/** Ortak hatim istatistikleri: kişisel sayaç + Halkalarım listesindeki gruplar */
data class HatimIstatistik(
    val toplamOkudugum: Int, val aldim: Int, val okuyorum: Int, val okudum: Int,
    val grupSayisi: Int, val tamamlananHatim: Int, val okunanCuz: Int, val kurdugum: Int,
    val grupAcik: Int, val grupDolu: Int, val grupBitti: Int,
    val bos: Int, val alinan: Int, val okunuyor: Int, val okunan: Int,
    val enCokHatim: List<Pair<String, Int>>, val enCokOkuyan: List<Triple<String, Int, Boolean>>
)
data class AcikHalka(val kod: String, val ad: String, val bos: Int, val biten: Int, val t: Long, val bildirim: Int, val benBildirdim: Boolean, val resim: Long = 0)

/** Ortak hatim halkası: Firebase Realtime Database (REST) + anonim giriş. */
object OrtakHatim {
    const val DB = "https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app"
    const val API = "AIzaSyCSY3GDXeBz6gWuQu3hd1Nc77hh5ShCF8w"
    private const val HARFLER = "ABCDEFGHJKLMNPRSTUVYZ23456789"
    const val EN_FAZLA = 5
    const val KISI_BASI_EN_FAZLA = 5
    const val YARDIMCI_EN_FAZLA = 2
    const val HATIRLATMA_EN_FAZLA = 300
    /** İki hatırlatma arasında en az bu kadar beklenir (kurallar da bunu ister) */
    const val HATIRLATMA_ARA = 10L * 60 * 1000
    const val ACIK = "acik"; const val DAVET = "davet"; const val ATAMA = "atama"
    const val SITE = "https://serdar5884.github.io/ezan-vakti/hatim.html"

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ortak_hatim", Context.MODE_PRIVATE)

    // ---------- Anonim giriş ----------
    /** Bu telefonun kimliği (anonim giriş uid). Giriş henüz yapılmadıysa boş. */
    fun cihaz(ctx: Context): String = sp(ctx).getString("uid", "") ?: ""

    /** Sunucunun "bu hesap artık yok" yanıtları. Yalnız bunlarda yeni kimlik açılır; bağlantı kopması ya da
     *  sunucunun geçici hatası kimliği değiştirmez, yoksa kişi aldığı cüzleri bir daha işaretleyemez. */
    private val KIMLIK_YOK = listOf("USER_NOT_FOUND", "USER_DISABLED", "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN")
    private class KimlikYok : RuntimeException("Giriş yapılamadı")

    private fun post(adres: String, govde: String, tur: String): JSONObject {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 15000; c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", tur)
        try {
            c.outputStream.use { it.write(govde.toByteArray()) }
            if (c.responseCode !in 200..299) {
                val m = runCatching { JSONObject(c.errorStream.bufferedReader().use { it.readText() }).getJSONObject("error").optString("message") }.getOrDefault("")
                if (KIMLIK_YOK.any { m.startsWith(it) }) throw KimlikYok()
                throw RuntimeException("Giriş yapılamadı (${c.responseCode})")
            }
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }

    /** Oturumu (Google girişi sonrası) yazar; aynı kimlik hem hatim hem senkron için kullanılır. */
    @Synchronized
    fun oturumYaz(ctx: Context, jeton: String, yenile: String, uid: String, sure: String) {
        sp(ctx).edit().putString("jeton", jeton).putString("yenile", yenile).putString("uid", uid)
            .putLong("jeton_son", System.currentTimeMillis() + ((sure.toLongOrNull() ?: 3600) - 120) * 1000).apply()
    }

    fun yenilemeJetonu(ctx: Context): String = sp(ctx).getString("yenile", "") ?: ""

    /** Oturumu siler (çıkış / hesap silme). Sonraki hatim işinde yeni anonim giriş yapılır. */
    @Synchronized
    fun oturumSil(ctx: Context) { sp(ctx).edit().remove("jeton").remove("yenile").remove("uid").remove("jeton_son").apply() }

    /** Geçerli kimlik jetonu (gerekirse yeniler / anonim giriş yapar) */
    fun gecerliJeton(ctx: Context): String = jeton(ctx)

    @Synchronized
    private fun jeton(ctx: Context): String {
        val p = sp(ctx)
        val j = p.getString("jeton", "") ?: ""
        if (j.isNotEmpty() && System.currentTimeMillis() < p.getLong("jeton_son", 0)) return j
        val yenile = p.getString("yenile", "") ?: ""
        val o = if (yenile.isNotEmpty()) try { yenile(yenile) } catch (e: KimlikYok) { null } else null
        val (uc, sure) = o ?: run {
            val r = post("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API", "{\"returnSecureToken\":true}", "application/json")
            Triple(r.getString("idToken"), r.getString("refreshToken"), r.getString("localId")) to r.optString("expiresIn", "3600")
        }
        p.edit().putString("jeton", uc.first).putString("yenile", uc.second).putString("uid", uc.third)
            .putLong("jeton_son", System.currentTimeMillis() + ((sure.toLongOrNull() ?: 3600) - 120) * 1000).apply()
        return uc.first
    }

    /** Yenileme jetonuyla taze oturum: (jeton, yenileme, uid) ve süresi */
    private fun yenile(yenile: String): Pair<Triple<String, String, String>, String> {
        val r = post("https://securetoken.googleapis.com/v1/token?key=$API",
            "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(yenile, "UTF-8"), "application/x-www-form-urlencoded")
        return Triple(r.getString("id_token"), r.getString("refresh_token"), r.getString("user_id")) to r.optString("expires_in", "3600")
    }

    // ---------- Kişinin öbür kimlikleri ----------
    // Aynı kişi tarayıcıda, uygulamada ve Google girişinden önce ayrı anonim kimliklerle cüz almış olabilir.
    // Bunlar burada tutulur ("uid|yenileme jetonu"), Google hesabıyla kişinin öbür telefonlarına da geçer.
    // Cüzler, tarayıcı bağlandıysa onun kimliğiyle alınır: böylece web sayfası da uygulama da aynı cüzü "senin" gösterir.
    private fun esler(ctx: Context): Map<String, String> =
        (sp(ctx).getStringSet("es", emptySet()) ?: emptySet()).filter { it.contains('|') }.associate { it.substringBefore('|') to it.substringAfter('|') }
    private val esJetonlar = HashMap<String, Pair<String, Long>>()

    @Synchronized
    fun esEkle(ctx: Context, uid: String, yenile: String) {
        if (uid.isEmpty() || yenile.isEmpty()) return
        val m = esler(ctx) + (uid to yenile)
        sp(ctx).edit().putStringSet("es", m.map { "${it.key}|${it.value}" }.toHashSet()).commit()
    }
    private fun esSil(ctx: Context, uid: String) {
        val m = esler(ctx) - uid
        sp(ctx).edit().putStringSet("es", m.map { "${it.key}|${it.value}" }.toHashSet()).commit()
    }
    /** Bu kişinin bütün kimlikleri: bir cüz bunlardan birine kayıtlıysa onundur */
    fun benler(ctx: Context): Set<String> = (esler(ctx).keys + cihaz(ctx)).filterTo(HashSet()) { it.isNotEmpty() }
    /** Yeni cüzlerin yazıldığı kimlik: bağlanmış tarayıcı, yoksa bu telefon */
    fun cuzKimligi(ctx: Context): String = (sp(ctx).getString("cuz_kimlik", "") ?: "").takeIf { it.isNotEmpty() && it in esler(ctx) } ?: cihaz(ctx)

    @Synchronized
    private fun jeton(ctx: Context, kim: String): String {
        if (kim.isEmpty() || kim == cihaz(ctx)) return jeton(ctx)
        esJetonlar[kim]?.let { (j, son) -> if (System.currentTimeMillis() < son) return j }
        val y = esler(ctx)[kim] ?: throw RuntimeException("Bu işlem için yetkiniz yok")
        val (uc, sure) = try { yenile(y) } catch (e: KimlikYok) { esSil(ctx, kim); throw RuntimeException("Bu cüzü aldığınız eski oturum kapanmış") }
        esJetonlar[kim] = uc.first to System.currentTimeMillis() + ((sure.toLongOrNull() ?: 3600) - 120) * 1000
        return uc.first
    }

    /** Web sayfasından gelen tarayıcı kimliğini doğrular; uid'ini verir (henüz bağlamaz) */
    fun tarayiciKim(yenileJetonu: String): String = yenile(yenileJetonu).first.third
    fun tarayiciBagliMi(ctx: Context, uid: String) = uid == cihaz(ctx) || cuzKimligi(ctx) == uid
    /** Kişi onaylayınca: tarayıcıyla uygulama aynı kişi sayılır */
    fun tarayiciBagla(ctx: Context, uid: String, yenileJetonu: String) {
        if (uid == cihaz(ctx)) return
        esEkle(ctx, uid, yenileJetonu)
        sp(ctx).edit().putString("cuz_kimlik", uid).commit()
    }

    /** Kişinin eski kimliklerinde kalan yöneticiliği bu telefonun kimliğine, cüzlerini cüz kimliğine geçirir.
     *  Yalnız kendi kimliklerinin yetkisiyle yazar; başkasının kaydına dokunamaz. Değişiklik olduysa true. */
    fun esitle(ctx: Context, h: Halka): Boolean {
        val es = esler(ctx).keys
        if (es.isEmpty()) return false
        val ana = cihaz(ctx); val hedef = cuzKimligi(ctx); val ben = benler(ctx)
        if (ana.isEmpty()) return false
        var degisti = false
        if (h.yonetici != ana && h.yonetici in es) runCatching { istek("PUT", "halkalar/${h.kod}/yonetici", JSONObject.quote(ana), h.yonetici); degisti = true }
        val eski = (h.cuzler.values.map { it.cihaz } + h.uyeler.map { it.uid }).filter { it in ben && it != hedef }.toSet()
        for (e in eski) if (runCatching { kimlikTasi(h, e, hedef, e) }.getOrDefault(false)) degisti = true
        return degisti
    }
    /** Listedeki bütün halkalarda [esitle] */
    fun hepsiniEsitle(ctx: Context) {
        if (esler(ctx).isEmpty()) return
        for ((kod, _) in halkalar(ctx)) runCatching { getir(kod)?.let { esitle(ctx, it) } }
    }

    /** Bir kimliğin cüzlerini ve kişi kaydını başka kimliğe geçirir. [yetki]: yazan kimlik (cüzün sahibi ya da yönetici) */
    private fun kimlikTasi(h: Halka, eski: String, yeni: String, yetki: String): Boolean {
        if (eski.isEmpty() || eski == yeni) return false
        var degisti = false
        // Davetlide kişinin yeni kimlikle ayrı kaydı varsa cüzler oraya geçer, yoksa eski kayıt yeni kimliğe bağlanır
        val yeniUye = if (h.tur == DAVET) h.uyeler.firstOrNull { it.uid == yeni } else null
        val eskiUyeler = h.uyeler.filter { it.uid == eski && it.id != yeniUye?.id }
        for (n in 1..30) {
            val c = h.cuzler[n] ?: continue
            if (c.cihaz != eski) continue
            val uye = if (yeniUye != null && c.uye.isNotEmpty()) yeniUye.id else c.uye
            istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(c.isim, c.durum, yeni, uye, c.sayfa).toString(), yetki)
            degisti = true
        }
        for (u in eskiUyeler) runCatching {
            if (yeniUye != null) istek("DELETE", "halkalar/${h.kod}/uyeler/${u.id}", null, yetki)
            else istek("PUT", "halkalar/${h.kod}/uyeler/${u.id}/uid", JSONObject.quote(yeni), yetki)
            degisti = true
        }
        return degisti
    }

    // ---------- "Bu cüz benim" onayı ----------
    fun talepGonder(ctx: Context, h: Halka, n: Int) {
        val kim = cuzKimligi(ctx)
        istek("PUT", "halkalar/${h.kod}/talepler/$kim", JSONObject().put("isim", isim(ctx).ifBlank { "İsimsiz" }.take(40)).put("no", n).put("t", System.currentTimeMillis()).toString(), kim)
    }
    /** Kişi vazgeçer (kendi talebi) ya da yönetici reddeder */
    fun talepSil(ctx: Context, h: Halka, t: HalkaTalep) { istek("DELETE", "halkalar/${h.kod}/talepler/${t.uid}", null, if (t.uid in benler(ctx)) t.uid else "") }
    /** Yönetici onaylar: cüzü alan eski kimliğin bu halkadaki bütün cüzleri isteyen kişiye geçer */
    fun talepOnayla(kod: String, t: HalkaTalep) {
        val h = getir(kod) ?: throw RuntimeException("Halka bulunamadı")
        val c = h.cuzler[t.no] ?: throw RuntimeException("${t.no}. cüz artık boş")
        if (c.cihaz.isEmpty()) throw RuntimeException("${t.no}. cüz henüz kabul edilmemiş, kişi listeden adını seçebilir")
        kimlikTasi(h, c.cihaz, t.uid, "")
        istek("DELETE", "halkalar/$kod/talepler/${t.uid}")
    }

    /** Ağ işlerinden önce çağrılır: giriş yoksa yapar (arka planda) */
    fun girisYap(ctx: Context) { jeton(ctx) }

    // ---------- Yerel liste ----------
    fun isim(ctx: Context) = sp(ctx).getString("isim", "") ?: ""
    fun setIsim(ctx: Context, v: String) = sp(ctx).edit().putString("isim", v.take(40)).apply()
    /** Listeden çıkarılan halka kodları: başka bir yazım listeyi eski haliyle geri yazsa bile bunlar görünmez */
    private fun silinenler(ctx: Context): Set<String> = sp(ctx).getStringSet("silinen", emptySet()) ?: emptySet()
    fun halkalar(ctx: Context): List<Pair<String, String>> {
        val sil = silinenler(ctx)
        return (sp(ctx).getString("liste", "") ?: "").split("\n").filter { it.contains('|') }
            .map { normalKod(it.substringBefore('|')) to it.substringAfter('|').trim() }
            .filter { it.first.length == 6 && it.first !in sil }.distinctBy { it.first }
    }
    private fun listeYaz(ctx: Context, l: List<Pair<String, String>>, sil: Set<String>) {
        sp(ctx).edit().putString("liste", l.joinToString("\n") { "${it.first}|${it.second.replace("\n", " ")}" })
            .putStringSet("silinen", HashSet(sil)).commit()
    }
    @Synchronized
    fun ekle(ctx: Context, kod: String, ad: String) {
        val k = normalKod(kod)
        val sil = silinenler(ctx) - k
        val l = halkalar(ctx).filter { it.first != k } + (k to ad)
        listeYaz(ctx, l, sil)
    }
    @Synchronized
    fun cik(ctx: Context, kod: String) {
        val k = normalKod(kod)
        val l = halkalar(ctx).filter { it.first != k }
        listeYaz(ctx, l, silinenler(ctx) + k)
    }

    /** Listedeki halkaları sunucuda yoklar: silinmiş olanları listeden çıkarır, adı değişenleri günceller.
     *  İnternet yoksa ya da bir istek başarısızsa o halkaya dokunmaz. Değişiklik olduysa true döner. */
    fun listeyiYokla(ctx: Context): Boolean {
        var degisti = false
        for ((kod, ad) in halkalar(ctx)) {
            val yeniAd = runCatching { istek("GET", "halkalar/$kod/ad").trim() }.getOrNull() ?: continue
            if (yeniAd == "null") {
                val r = runCatching { getir(kod) }
                if (r.isSuccess && r.getOrNull() == null) { cik(ctx, kod); degisti = true }
                continue
            }
            val a = runCatching { org.json.JSONTokener(yeniAd).nextValue() as? String }.getOrNull()?.replace("\n", " ")
            if (!a.isNullOrBlank() && a != ad) { ekle(ctx, kod, a); degisti = true }
        }
        return degisti
    }

    // ---------- Veritabanı ----------
    private lateinit var uygulama: Context
    fun baslat(ctx: Context) { uygulama = ctx.applicationContext }

    /** [kim]: yazan kimlik (boşsa bu telefonunki) */
    private fun istek(yontem: String, yol: String, govde: String? = null, kim: String = ""): String {
        val j = jeton(uygulama, kim)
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
        if (!o.has("yonetici") && !o.has("ad") && !o.has("cuzler")) return null  // silinmiş (yalnız kalıntı alan kalmış)
        val cz = HashMap<Int, HalkaCuz>()
        o.optJSONObject("cuzler")?.let { j -> for (k in j.keys()) { val c = j.optJSONObject(k) ?: continue; k.toIntOrNull()?.let { cz[it] = cuzOku(c) } } }
        o.optJSONArray("cuzler")?.let { a -> for (i in 0 until a.length()) { val c = a.optJSONObject(i) ?: continue; cz[i] = cuzOku(c) } }
        val uyeler = ArrayList<HalkaUye>()
        o.optJSONObject("uyeler")?.let { j ->
            for (k in j.keys()) { val u = j.optJSONObject(k) ?: continue; uyeler.add(HalkaUye(k, u.optString("isim"), liste(u.optString("cuzler")), u.optString("uid"))) }
        }
        val tur = o.optString("tur", ACIK).ifEmpty { ACIK }
        // Davetlide kişinin cüzleri, cüz tablosunda onun adına kayıtlı olanlardır (kendi seçip bıraktıkça değişir)
        // Açıkta kişi kaydı yalnız yöneticinin ad vererek ayırdığı cüzler içindir; cüzü kalmayan kayıt gösterilmez
        val uyelerSon = if (tur == ATAMA) uyeler else uyeler.map { u -> u.copy(cuzler = (1..30).filter { cz[it]?.uye == u.id }) }
            .filter { tur == DAVET || it.cuzler.isNotEmpty() }
        return Halka(kod, o.optString("ad", "Hatim halkası"), o.optInt("hatim"), cz,
            tur, o.optString("yonetici"), o.optInt("kisiBasi", KISI_BASI_EN_FAZLA).coerceIn(1, KISI_BASI_EN_FAZLA),
            o.optBoolean("serbest", true), uyelerSon.sortedBy { it.cuzler.firstOrNull() ?: 99 },
            o.optInt("sure").coerceIn(0, SURE_EN_FAZLA), o.optLong("baslangic", o.optLong("olusturma")), o.optLong("bitis"),
            o.optBoolean("kilit"), o.optBoolean("gizli"),
            o.optJSONObject("yardimcilar")?.let { j -> j.keys().asSequence().associateWith { j.optString(it) } } ?: emptyMap(),
            o.optJSONObject("hatirlatma")?.let { j -> HalkaHatirlatma(j.optString("m"), j.optLong("t"), j.optString("g"), j.optString("a")) }
                ?.takeIf { it.metin.isNotBlank() && it.t > 0 },
            o.optLong("resim").coerceAtLeast(0),
            o.optJSONObject("talepler")?.let { j -> j.keys().asSequence().mapNotNull { u -> j.optJSONObject(u)?.let { HalkaTalep(u, it.optString("isim"), it.optInt("no"), it.optLong("t")) } }
                .filter { it.no in 1..30 }.sortedBy { it.t }.toList() } ?: emptyList())
    }

    /** Yönetici ya da yardımcı mı? */
    fun yetkili(ctx: Context, h: Halka): Boolean { val b = cihaz(ctx); return b.isNotEmpty() && (h.yonetici == b || h.yardimcilar.containsKey(b)) }
    fun yardimciMi(ctx: Context, h: Halka): Boolean { val b = cihaz(ctx); return b.isNotEmpty() && h.yardimcilar.containsKey(b) }

    /** Halkadaki telefonu bağlı kişiler (uid → isim), yönetici hariç: yardımcı seçmek için */
    fun katilimcilar(h: Halka): List<Pair<String, String>> {
        val m = LinkedHashMap<String, String>()
        for (u in h.uyeler) if (u.uid.isNotEmpty()) m[u.uid] = u.isim
        for (n in 1..30) h.cuzler[n]?.let { c -> if (c.cihaz.isNotEmpty() && !m.containsKey(c.cihaz)) m[c.cihaz] = c.isim }
        for ((u, a) in h.yardimcilar) if (!m.containsKey(u)) m[u] = a
        m.remove(h.yonetici)
        return m.entries.map { it.key to it.value.ifBlank { "İsimsiz" } }
    }

    // ---------- Grup resmi ----------
    /** Resmin metni (base64 JPEG); yoksa null */
    fun resimGetir(kod: String): String? =
        (org.json.JSONTokener(istek("GET", "resimler/$kod")).nextValue() as? String)?.takeIf { it.isNotEmpty() }

    /** Yönetici: grup resmini koyar / değiştirir. Önce resim, sonra sürümü yazılır; yarıda kalırsa eski görünüm bozulmaz. */
    fun resimKoy(ctx: Context, kod: String, jpeg: ByteArray) {
        istek("PUT", "resimler/$kod", JSONObject.quote(GrupResmi.metin(jpeg)))
        val t = System.currentTimeMillis()
        istek("PUT", "halkalar/$kod/resim", t.toString())
        runCatching { GrupResmi.sakla(ctx, kod, t, jpeg) }
        runCatching { getir(kod)?.let { acikResim(it) } }
    }

    /** Yönetici: grup resmini kaldırır */
    fun resimKaldir(kod: String) {
        istek("DELETE", "halkalar/$kod/resim")
        runCatching { istek("DELETE", "acik/$kod/resim") }
        runCatching { istek("DELETE", "resimler/$kod") }
    }

    private fun acikResim(h: Halka) {
        if (h.tur == ACIK && !h.kilit && !h.gizli && h.resim > 0) istek("PUT", "acik/${h.kod}/resim", h.resim.toString())
    }

    // ---------- Grup yönetimi ----------
    fun kilitle(h: Halka, kilit: Boolean) {
        istek("PUT", "halkalar/${h.kod}/kilit", kilit.toString())
        if (h.tur == ACIK) { if (kilit || h.gizli) runCatching { istek("DELETE", "acik/${h.kod}") } else getir(h.kod)?.let { acikGuncelle(it, adDa = true) } }
    }
    fun gizle(h: Halka, gizli: Boolean) {
        istek("PUT", "halkalar/${h.kod}/gizli", gizli.toString())
        if (h.tur == ACIK) { if (gizli || h.kilit) runCatching { istek("DELETE", "acik/${h.kod}") } else getir(h.kod)?.let { acikGuncelle(it, adDa = true) } }
    }
    fun yardimciEkle(h: Halka, uid: String, isim: String) {
        if (h.yardimcilar.size >= YARDIMCI_EN_FAZLA && !h.yardimcilar.containsKey(uid)) throw RuntimeException("En çok $YARDIMCI_EN_FAZLA yardımcı seçilebilir")
        istek("PUT", "halkalar/${h.kod}/yardimcilar/$uid", JSONObject.quote(isim.ifBlank { "İsimsiz" }.take(40)))
    }
    fun yardimciCikar(h: Halka, uid: String) { istek("DELETE", "halkalar/${h.kod}/yardimcilar/$uid") }

    /** Gruptaki herkese hatırlatma: halkaya yazılır, üyelerin uygulaması yoklayıp bildirim gösterir */
    fun hatirlatmaGonder(ctx: Context, h: Halka, metin: String) {
        val m = metin.trim().take(HATIRLATMA_EN_FAZLA)
        if (m.isEmpty()) throw RuntimeException("Mesaj boş olamaz")
        val son = h.hatirlatma?.t ?: 0
        if (System.currentTimeMillis() - son < HATIRLATMA_ARA) throw RuntimeException("Az önce hatırlatma gönderildi, ${HATIRLATMA_ARA / 60000} dakika sonra tekrar deneyin")
        istek("PUT", "halkalar/${h.kod}/hatirlatma", JSONObject().put("m", m).put("t", mapOf(".sv" to "timestamp").let { JSONObject(it) })
            .put("g", cihaz(ctx)).put("a", isim(ctx).ifBlank { "Yönetici" }.take(40)).toString())
        sp(ctx).edit().putLong("hatirlatma_" + h.kod, System.currentTimeMillis() + 60000).apply()
    }

    /** Yeni gelen (başkasının gönderdiği, son 3 gün içindeki, görülmemiş) hatırlatmayı verir ve görüldü sayar */
    fun yeniHatirlatma(ctx: Context, h: Halka): HalkaHatirlatma? {
        val y = h.hatirlatma ?: return null
        val p = sp(ctx); val anahtar = "hatirlatma_" + h.kod
        val gorulen = p.getLong(anahtar, -1L)
        if (gorulen < 0) { p.edit().putLong(anahtar, y.t).apply(); return null }  // ilk yoklama: eski mesajı gösterme
        if (y.t <= gorulen) return null
        p.edit().putLong(anahtar, y.t).apply()
        if (y.gonderen in benler(ctx) || System.currentTimeMillis() - y.t > 3L * GUN) return null
        return y
    }

    /** Yönetici / yardımcı için: daha önce bildirilmemiş en yeni "bu cüz benim" isteği */
    fun yeniTalep(ctx: Context, h: Halka): HalkaTalep? {
        if (!yetkili(ctx, h)) return null
        val t = h.talepler.lastOrNull { it.uid !in benler(ctx) } ?: return null
        val p = sp(ctx); val anahtar = "talep_" + h.kod
        if (t.t <= p.getLong(anahtar, 0L)) return null
        p.edit().putLong(anahtar, t.t).apply()
        return t
    }

    /** Bitiş gününe göre süre (gün) — başlangıç gününden itibaren */
    fun sureGunu(h: Halka, bitis: java.time.LocalDate): Int {
        val z = java.time.ZoneId.systemDefault()
        val bas = java.time.Instant.ofEpochMilli(h.baslangic.takeIf { it > 0 } ?: System.currentTimeMillis()).atZone(z).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(bas, bitis).toInt()
    }
    fun sureDegistir(h: Halka, sure: Int) {
        sureKaydedilemedi = false
        sureYaz(h.kod, sure, h.baslangic.takeIf { it > 0 } ?: System.currentTimeMillis())
        if (sureKaydedilemedi) throw RuntimeException("Süre kaydedilemedi")
    }

    private const val GUN = 24L * 3600 * 1000
    const val SURE_EN_FAZLA = 365
    /** Son güne kaç takvim günü kaldı (0 = bugün son gün); süre yoksa null, süre geçtiyse -1 */
    fun kalanGun(h: Halka): Long? {
        if (h.bitis <= 0) return null
        if (System.currentTimeMillis() > h.bitis) return -1
        val z = java.time.ZoneId.systemDefault()
        return java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(z), java.time.Instant.ofEpochMilli(h.bitis).atZone(z).toLocalDate())
    }
    fun bitisGunu(h: Halka): java.time.LocalDate = java.time.Instant.ofEpochMilli(h.bitis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    /** Bu telefonun okunmamış cüzleri ve kalan sayfa sayısı */
    fun kalanSayfa(ctx: Context, h: Halka): Pair<List<Int>, Int> {
        val ben = benler(ctx)
        val l = (1..30).filter { val c = h.cuzler[it]; c != null && c.cihaz in ben && c.durum == 0 }
        return l to l.sumOf { (cuzSayfa(it) - (h.cuzler[it]?.sayfa ?: 0)).coerceAtLeast(0) }
    }

    /** Son süre yazımı sunucuda reddedildiyse true (veritabanı kuralları yeni alanlara izin vermiyorsa). */
    @Volatile var sureKaydedilemedi = false

    private fun sureYaz(kod: String, sure: Int, baslangic: Long) {
        val g = sure.coerceIn(0, SURE_EN_FAZLA)
        sureKaydedilemedi = runCatching {
            istek("PUT", "halkalar/$kod/sure", g.toString())
            istek("PUT", "halkalar/$kod/baslangic", baslangic.toString())
            istek("PUT", "halkalar/$kod/bitis", (if (g > 0) baslangic + g * GUN else 0L).toString())
        }.isFailure
    }

    fun olustur(ad: String, tur: String, kisiBasi: Int, serbest: Boolean, sure: Int = 0): String {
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
                sureKaydedilemedi = false; if (sure > 0) sureYaz(kod, sure, System.currentTimeMillis())
                if (tur == ACIK) acikGuncelle(getir(kod) ?: return kod, adDa = true)
                return kod
            }
        }
        throw RuntimeException("Kod üretilemedi")
    }

    /** Yönetici ayarları */
    fun ayarla(h: Halka, tur: String, kisiBasi: Int, serbest: Boolean, ad: String = h.ad, sure: Int = h.sure) {
        val yeniAd = ad.trim().take(60).ifEmpty { h.ad }
        if (yeniAd != h.ad) istek("PUT", "halkalar/${h.kod}/ad", JSONObject.quote(yeniAd))
        sureKaydedilemedi = false
        if (sure != h.sure) sureYaz(h.kod, sure, h.baslangic.takeIf { it > 0 } ?: System.currentTimeMillis())
        istek("PUT", "halkalar/${h.kod}/tur", JSONObject.quote(tur))
        istek("PUT", "halkalar/${h.kod}/kisiBasi", kisiBasi.coerceIn(1, KISI_BASI_EN_FAZLA).toString())
        istek("PUT", "halkalar/${h.kod}/serbest", serbest.toString())
        if (tur == ACIK) getir(h.kod)?.let { acikGuncelle(it, adDa = true) } else runCatching { istek("DELETE", "acik/${h.kod}") }
    }
    /** Yönetici halkayı herkes için siler. Kurallar tüm halkayı silmeye izin vermiyorsa alan alan siler. */
    fun halkaSil(ctx: Context, h: Halka) {
        // Resim, yönetici kaydı dururken silinir (kurallar yöneticiye bakar)
        if (h.resim > 0) runCatching { istek("DELETE", "resimler/${h.kod}") }
        runCatching { istek("DELETE", "acik/${h.kod}") }
        if (runCatching { istek("DELETE", "halkalar/${h.kod}") }.isFailure) {
            for (n in 1..30) if (h.cuzler[n] != null) runCatching { istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
            for (u in h.uyeler) runCatching { istek("DELETE", "halkalar/${h.kod}/uyeler/${u.id}") }
            for (f in listOf("ad", "tur", "kisiBasi", "serbest", "sure", "baslangic", "bitis", "hatim", "kilit", "gizli", "hatirlatma", "yardimcilar", "resim", "talepler")) runCatching { istek("DELETE", "halkalar/${h.kod}/$f") }
            istek("DELETE", "halkalar/${h.kod}/yonetici")
        }
        cik(ctx, h.kod)
        runCatching { HatimHatirlatici.planla(ctx) }
    }
    fun yoneticiDevret(kod: String, uid: String) { istek("PUT", "halkalar/$kod/yonetici", JSONObject.quote(uid)) }

    fun cuzSayfa(no: Int) = (if (no < 30) Mushaf.CUZ_SAYFA[no] else Mushaf.SAYFA_SAYISI + 1) - Mushaf.CUZ_SAYFA[no - 1]

    private fun cuzJson(isim: String, durum: Int, cihaz: String, uye: String, sayfa: Int = 0) =
        JSONObject().put("isim", isim.ifBlank { "İsimsiz" }.take(40)).put("durum", durum).put("cihaz", cihaz).put("t", System.currentTimeMillis())
            .apply { if (uye.isNotEmpty()) put("uye", uye); if (durum == 0 && sayfa > 0) put("s", sayfa) }

    /** Boşsa cüzü alır. 1: alındı, 0: başkası almış, 2: kişi sınırı doldu, 3: grup kilitli */
    fun cuzAl(ctx: Context, kod: String, no: Int, uye: String = ""): Int {
        val h = getir(kod) ?: return 0
        val ben = benler(ctx)
        val mevcut = h.cuzler[no]
        if (mevcut != null) return if (mevcut.cihaz in ben) 1 else 0
        if (h.kilit && uye.isEmpty() && !yetkili(ctx, h)) return 3
        if ((uye.isEmpty() || h.tur != ATAMA) && h.cuzler.values.count { it.cihaz in ben } >= EN_FAZLA) return 2
        val kim = h.uyeler.firstOrNull { it.id == uye }?.uid?.takeIf { it in ben } ?: cuzKimligi(ctx)
        istek("PUT", "halkalar/$kod/cuzler/$no", cuzJson(isim(ctx), 0, kim, uye).toString(), if (yetkili(ctx, h)) "" else kim)
        if (h.tur == DAVET && uye.isNotEmpty()) runCatching { uyeListeYaz(kod, uye) }
        acikGuncelleSessiz(kod)
        return 1
    }

    // ---------- Cüzde kalınan yer: "yer_KOD_N" = sayfa|o andaki kayıtlı sayfa sayısı|hatim no ----------
    /** Halkadaki cüzü okurken açılan Mushaf sayfasını hatırlar; cüzün dışındaki sayfalar yeri değiştirmez. [h] bilinmiyorsa null */
    fun yerYaz(ctx: Context, kod: String, no: Int, sayfa: Int, h: Halka?) {
        val bas = Mushaf.CUZ_SAYFA[no - 1]
        if (sayfa !in bas until bas + cuzSayfa(no)) return
        val e = sp(ctx).getString("yer_${kod}_$no", null)?.split('|')
        val s = h?.cuzler?.get(no)?.sayfa ?: e?.getOrNull(1)?.toIntOrNull() ?: 0
        val hatim = h?.hatim ?: e?.getOrNull(2)?.toIntOrNull() ?: -1
        sp(ctx).edit().putString("yer_${kod}_$no", "$sayfa|$s|$hatim").putString("yer_son", "$kod|$no").apply()
    }

    /** Cüzün açılacağı sayfa: kalınan yer. Kişi sonradan "şu kadar sayfa okudum" yazdıysa onun devamı, hiçbiri yoksa cüzün başı */
    fun yer(ctx: Context, kod: String, no: Int, h: Halka?): Int {
        val bas = Mushaf.CUZ_SAYFA[no - 1]; val son = bas + cuzSayfa(no) - 1
        val cz = h?.cuzler?.get(no)
        if (cz?.durum == 1) return bas
        val e = sp(ctx).getString("yer_${kod}_$no", null)?.split('|')?.map { it.toIntOrNull() ?: 0 }?.takeIf { it.size == 3 && (h == null || it[2] < 0 || it[2] == h.hatim) }
        val s = cz?.sayfa ?: 0
        return (if (e == null || (cz != null && s != e[1])) bas + s else e[0]).coerceIn(bas, son)
    }

    /** En son bir halkadan okunan cüz ("KOD" to N), hâlâ [sayfa] sayfasında kalınmışsa */
    fun yerSon(ctx: Context, sayfa: Int): Pair<String, Int>? {
        val (kod, n) = sp(ctx).getString("yer_son", null)?.split('|')?.takeIf { it.size == 2 } ?: return null
        val no = n.toIntOrNull()?.takeIf { it in 1..30 } ?: return null
        return (kod to no).takeIf { sp(ctx).getString("yer_${kod}_$no", null)?.substringBefore('|') == "$sayfa" }
    }

    /** Okunmuş, bırakılmış ya da önceki hatimden kalan yerler silinir */
    fun yerTemizle(ctx: Context, h: Halka) {
        val ben = benler(ctx); val d = sp(ctx).edit(); var var_ = false
        for (n in 1..30) {
            val e = sp(ctx).getString("yer_${h.kod}_$n", null)?.split('|') ?: continue
            val cz = h.cuzler[n]; val hatim = e.getOrNull(2)?.toIntOrNull() ?: -1
            if (cz == null || cz.durum == 1 || cz.cihaz !in ben || (hatim >= 0 && hatim != h.hatim)) { d.remove("yer_${h.kod}_$n"); var_ = true }
        }
        if (var_) d.apply()
    }

    /** Kendi cüzünü güncelle (okundu / sayfa); üye bağlantısı korunur */
    fun yaz(ctx: Context, kod: String, no: Int, durum: Int, sayfa: Int = 0, uye: String = "") {
        val once = runCatching { JSONObject(istek("GET", "halkalar/$kod/cuzler/$no")) }.getOrNull()
        val u = uye.ifEmpty { once?.optString("uye") ?: "" }
        val ben = benler(ctx)
        val kim = once?.optString("cihaz")?.takeIf { it in ben } ?: cuzKimligi(ctx)
        istek("PUT", "halkalar/$kod/cuzler/$no", cuzJson(isim(ctx).ifBlank { once?.optString("isim") ?: "" }, durum, kim, u, sayfa).toString(), kim)
        // Kişisel sayaç: "Okudum" denince artar, "Okunmadı" denince geri alınır
        val onceOkundu = once?.optInt("durum") == 1 && once.optString("cihaz") in ben
        if (durum == 1 && !onceOkundu) okunanEkle(ctx, 1) else if (durum == 0 && onceOkundu) okunanEkle(ctx, -1)
        acikGuncelleSessiz(kod)
    }

    /** Yönetici / yardımcı: başka bir kişinin cüzlerini onun adına okundu (1) / okunmadı (0) yapar.
     *  Cüz o kişide kalır; bağlantıyı hiç açmamış olsa da çalışır. Dönen: değişen cüzler. */
    fun adinaIsaretle(kod: String, cuzler: List<Int>, durum: Int, isim: String): List<Int> {
        val h = getir(kod) ?: throw RuntimeException("Halka bulunamadı")
        val l = cuzler.filter { n -> h.cuzler[n]?.let { it.isim == isim && it.durum != durum } == true }
        if (l.isEmpty()) throw RuntimeException("Cüzün durumu az önce değişmiş, sayfa yenilendi")
        for (n in l) h.cuzler[n]!!.let { c -> istek("PUT", "halkalar/$kod/cuzler/$n", cuzJson(c.isim, durum, c.cihaz, c.uye).toString()) }
        acikGuncelleSessiz(kod)
        return l
    }

    // ---------- İstatistik ----------
    /** Bu kişinin bugüne kadar okuduğu cüz sayısı (telefonda tutulur, Google hesabıyla eşitlenir). Hiç sayılmadıysa -1. */
    fun okunanToplam(ctx: Context): Int = sp(ctx).getInt("okunan_toplam", -1)
    @Synchronized
    private fun okunanEkle(ctx: Context, d: Int) {
        val p = sp(ctx); val v = p.getInt("okunan_toplam", -1)
        if (v < 0) return  // ilk açılışta mevcut duruma göre başlatılır
        p.edit().putInt("okunan_toplam", (v + d).coerceAtLeast(0)).apply()
    }
    @Synchronized
    fun okunanBaslat(ctx: Context, v: Int) { if (okunanToplam(ctx) < 0) sp(ctx).edit().putInt("okunan_toplam", v).apply() }

    /** Halkalarım listesindeki halkaları aynı anda getirir (silinmiş / ulaşılamayanlar atlanır) */
    fun halkalarimiGetir(ctx: Context): List<Halka> {
        val sonuc = java.util.concurrent.ConcurrentHashMap<String, Halka>()
        val l = halkalar(ctx)
        l.map { (kod, _) -> Thread { runCatching { getir(kod) }.getOrNull()?.let { sonuc[kod] = it } }.also { it.start() } }.forEach { it.join(20000) }
        if (l.isNotEmpty() && sonuc.isEmpty()) throw java.io.IOException("Halkalara ulaşılamadı")
        return l.mapNotNull { sonuc[it.first] }
    }

    fun istatistik(ctx: Context): HatimIstatistik {
        val ben = cihaz(ctx); val benler = benler(ctx)
        val hl = halkalarimiGetir(ctx)
        fun benim(c: HalkaCuz) = c.cihaz in benler
        var aldim = 0; var okuyorum = 0; var okudum = 0
        var bos = 0; var alinan = 0; var okunuyor = 0; var okunan = 0
        var gAcik = 0; var gDolu = 0; var gBitti = 0
        val kisiler = LinkedHashMap<String, Pair<String, Int>>()
        for (h in hl) {
            val biten = (1..30).count { h.cuzler[it]?.durum == 1 }
            val dolu = (1..30).count { h.cuzler[it] != null }
            when { biten == 30 -> gBitti++; dolu == 30 -> gDolu++; else -> gAcik++ }
            for (n in 1..30) {
                val c = h.cuzler[n]
                when {
                    c == null -> bos++
                    c.durum == 1 -> okunan++
                    c.sayfa > 0 -> okunuyor++
                    else -> alinan++
                }
                if (c != null && benim(c)) when { c.durum == 1 -> okudum++; c.sayfa > 0 -> okuyorum++; else -> aldim++ }
                if (c != null && c.durum == 1) {
                    val anahtar = (if (benim(c)) ben else c.cihaz).ifEmpty { if (c.uye.isNotEmpty()) "${h.kod}/${c.uye}" else "ad:" + c.isim }
                    val (ad, say) = kisiler[anahtar] ?: (c.isim.ifBlank { "İsimsiz" } to 0)
                    kisiler[anahtar] = ad to say + 1
                }
            }
        }
        okunanBaslat(ctx, okudum)
        return HatimIstatistik(
            okunanToplam(ctx).coerceAtLeast(okudum), aldim, okuyorum, okudum,
            hl.size, hl.sumOf { it.hatim }, hl.sumOf { h -> h.hatim * 30 + (1..30).count { h.cuzler[it]?.durum == 1 } },
            hl.count { ben.isNotEmpty() && it.yonetici == ben },
            gAcik, gDolu, gBitti, bos, alinan, okunuyor, okunan,
            hl.filter { it.hatim > 0 }.sortedByDescending { it.hatim }.take(10).map { it.ad to it.hatim },
            kisiler.entries.map { (k, v) -> Triple(v.first, v.second, k == ben) }.sortedByDescending { it.second }.take(10)
        )
    }

    fun aralikOkudum(ctx: Context, kod: String, bas: Int, son: Int, mevcut: Halka): List<Int> {
        val atlanan = ArrayList<Int>(); val ben = benler(ctx)
        for (n in 1..30) {
            val cb = Mushaf.CUZ_SAYFA[n - 1]; val cs = cb + cuzSayfa(n) - 1
            val ortak = minOf(son, cs) - maxOf(bas, cb) + 1
            if (ortak <= 0) continue
            val cz = mevcut.cuzler[n]
            if (cz == null || cz.cihaz !in ben) { if (cz?.durum != 1) atlanan.add(n); continue }
            if (cz.durum == 1) continue
            val top = minOf(cuzSayfa(n), cz.sayfa + ortak)
            if (top >= cuzSayfa(n)) yaz(ctx, kod, n, 1, uye = cz.uye) else yaz(ctx, kod, n, 0, top, cz.uye)
        }
        return atlanan
    }

    /** [sahip]: kendi cüzünü bırakanın o cüzdeki kimliği (yönetici boşaltıyorsa boş) */
    fun birak(kod: String, no: Int, uye: String = "", sahip: String = "") {
        istek("DELETE", "halkalar/$kod/cuzler/$no", null, sahip)
        if (uye.isNotEmpty()) runCatching { uyeListeYaz(kod, uye) }
        acikGuncelleSessiz(kod)
    }

    /** Davetli üyenin kayıtlı cüz listesini cüz tablosuna göre yeniler (eski sürümler bu listeyi kullanır) */
    private fun uyeListeYaz(kod: String, uye: String) {
        val g = getir(kod) ?: return
        if (g.tur != DAVET) return
        val l = (1..30).filter { g.cuzler[it]?.uye == uye }
        istek("PATCH", "halkalar/$kod/uyeler/$uye", JSONObject().put("cuzler", l.joinToString(",")).toString(), if (uye in benler(uygulama)) uye else "")
    }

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

    /** Boş cüz verilebilecek kişi: [uye] kişi kaydı (yoksa boş), [uid] bağlı telefon (kabul etmediyse boş) */
    data class Kisi(val isim: String, val uid: String, val uye: String, val cuzler: List<Int>)

    /** Halkadaki herkes: kişi kayıtları + cüz almış olanlar. [haric]: listede gösterilmeyecek kimlikler (kendisi) */
    fun kisiler(h: Halka, haric: Collection<String>): List<Kisi> {
        val l = ArrayList<Kisi>()
        for (u in h.uyeler) l.add(Kisi(u.isim.ifBlank { "İsimsiz" }, u.uid, u.id, (1..30).filter { h.cuzler[it]?.uye == u.id || (u.uid.isNotEmpty() && h.cuzler[it]?.cihaz == u.uid) }))
        for (n in 1..30) {
            val c = h.cuzler[n] ?: continue
            if (c.cihaz.isEmpty() || l.any { it.uid == c.cihaz }) continue
            l.add(Kisi(c.isim.ifBlank { "İsimsiz" }, c.cihaz, "", (1..30).filter { h.cuzler[it]?.cihaz == c.cihaz }))
        }
        for ((u, a) in h.yardimcilar) if (l.none { it.uid == u }) l.add(Kisi(a.ifBlank { "İsimsiz" }, u, "", emptyList()))
        return l.filter { it.uid.isEmpty() || it.uid !in haric }.sortedBy { it.isim.lowercase(java.util.Locale("tr")) }
    }

    /** Yönetici / yardımcı: boş cüzleri bir kişiye verir. [k] null ise [isim] adına ayrılır, kişi bağlantıdan adını seçip kabul eder.
     *  Dönen: verilen cüzler (o sırada başkasının aldıkları atlanır). */
    fun cuzVer(kod: String, istenen: List<Int>, k: Kisi?, isim: String = ""): List<Int> {
        val h = getir(kod) ?: throw RuntimeException("Halka bulunamadı")
        val bos = istenen.distinct().filter { it in 1..30 && h.cuzler[it] == null }.sorted()
        if (bos.isEmpty()) throw RuntimeException("Bu cüzü az önce başkası aldı")
        val u = if (k != null && k.uye.isNotEmpty()) h.uyeler.firstOrNull { it.id == k.uye } else null
        when {
            k == null -> uyeKaydet(h, null, isim, bos)
            u != null && (h.tur != ACIK || u.uid.isEmpty()) -> uyeKaydet(h, u.id, u.isim, (u.cuzler + bos).distinct().sorted())
            k.uid.isNotEmpty() -> {
                for (n in bos) istek("PUT", "halkalar/$kod/cuzler/$n", cuzJson(k.isim, 0, k.uid, "").toString())
                acikGuncelleSessiz(kod)
            }
            else -> throw RuntimeException("Kişi artık halkada değil")
        }
        return bos
    }

    fun uyeCikar(h: Halka, u: HalkaUye) {
        u.cuzler.forEach { n -> if (h.cuzler[n]?.uye == u.id) istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
        istek("DELETE", "halkalar/${h.kod}/uyeler/${u.id}")
    }

    /** Yönetici belirler: kişi listeden adını seçer, cüzleri telefonuna bağlanır */
    fun uyeSahiplen(ctx: Context, h: Halka, u: HalkaUye) {
        if (u.uid.isNotEmpty() && u.uid !in benler(ctx)) throw RuntimeException("Bu isim başka bir telefonda kabul edilmiş")
        val ben = u.uid.ifEmpty { cuzKimligi(ctx) }
        istek("PUT", "halkalar/${h.kod}/uyeler/${u.id}/uid", JSONObject.quote(ben), ben)
        if (isim(ctx).isBlank()) setIsim(ctx, u.isim)
        for (n in u.cuzler) {
            val c = h.cuzler[n]
            if (c != null && c.uye == u.id) istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(u.isim, c.durum, ben, u.id, c.sayfa).toString(), ben)
        }
    }

    /** Davetli halka: bağlantıyı açan kişi boş cüzlerden istediklerini seçer (toplam en çok EN_FAZLA).
     *  Dönen: (alınan cüzler, başkası almış olduğu için alınamayanlar) */
    fun davetCuzSec(ctx: Context, kod: String, secilen: List<Int>): Pair<List<Int>, List<Int>> {
        val h = getir(kod) ?: throw RuntimeException("Halka bulunamadı")
        val benler = benler(ctx)
        val uyem = h.uyeler.firstOrNull { it.uid in benler || it.id in benler }
        val ben = uyem?.uid?.takeIf { it in benler } ?: cuzKimligi(ctx)
        val uyeId = uyem?.id ?: ben
        if (h.kilit && uyem == null && !yetkili(ctx, h)) throw RuntimeException("Bu grup kilitli, yeni katılım kapalı")
        val mevcut = (1..30).filter { h.cuzler[it]?.uye == uyeId || h.cuzler[it]?.cihaz in benler }
        val hak = (EN_FAZLA - mevcut.size).coerceAtLeast(0)
        val istek = secilen.distinct().filter { it in 1..30 && it !in mevcut }
        val bos = istek.filter { h.cuzler[it] == null }.take(hak)
        val dolu = istek.filter { h.cuzler[it] != null }
        val ad = isim(ctx).ifBlank { "İsimsiz" }.take(40)
        if (uyem == null)
            istek("PUT", "halkalar/$kod/uyeler/$ben", JSONObject().put("isim", ad).put("cuzler", mevcut.joinToString(","))
                .put("uid", ben).put("t", System.currentTimeMillis()).toString(), ben)
        val alinan = ArrayList<Int>()
        for (n in bos) if (runCatching { istek("PUT", "halkalar/$kod/cuzler/$n", cuzJson(ad, 0, ben, uyeId).toString(), ben) }.isSuccess) alinan.add(n)
        // Kayıt başka bir kimliğiyle açılmışsa bu listeyi yalnız yönetici değiştirebilir; cüz tablosu yeterli
        if (uyeId == ben) istek("PATCH", "halkalar/$kod/uyeler/$ben", JSONObject().put("isim", ad).put("cuzler", (mevcut + alinan).sorted().joinToString(",")).toString(), ben)
        return alinan to (dolu + (bos - alinan.toSet()))
    }

    /** Davetlide yeni hatimde her kişinin cüzleri, aldığı cüz sayısı kadar ileri kayar (1, 2 → 3, 4).
     *  Kişilerin cüz sayısı farklıysa çakışan cüz bir sonraki boş cüze geçer. */
    fun davetKaydir(uyeler: List<HalkaUye>): Map<String, List<Int>> {
        val dolu = HashSet<Int>(); val sonuc = LinkedHashMap<String, List<Int>>()
        for (u in uyeler.filter { it.cuzler.isNotEmpty() }.sortedBy { it.cuzler.first() }) {
            val k = u.cuzler.size
            val yeni = ArrayList<Int>()
            for (c in u.cuzler) {
                var t = ((c - 1 + k) % 30) + 1
                var dongu = 0
                while (t in dolu && dongu < 30) { t = t % 30 + 1; dongu++ }
                if (t in dolu) continue
                dolu.add(t); yeni.add(t)
            }
            sonuc[u.id] = yeni.sorted()
        }
        return sonuc
    }

    /** 30 cüz bitince yeni hatim. Üyelerin cüzleri grup kadar (kişi başı cüz sayısı) kayar; serbest alınanlar boşalır. */
    fun yeniHatim(h: Halka) {
        val kaydir = h.kisiBasi
        val davetYeni = if (h.tur == DAVET) davetKaydir(h.uyeler) else emptyMap()
        istek("PUT", "halkalar/${h.kod}/hatim", (h.hatim + 1).toString())
        if (h.sure > 0) runCatching { sureYaz(h.kod, h.sure, System.currentTimeMillis()) }
        else runCatching { istek("PUT", "halkalar/${h.kod}/baslangic", System.currentTimeMillis().toString()) }
        for (n in 1..30) if (h.cuzler[n] != null) runCatching { istek("DELETE", "halkalar/${h.kod}/cuzler/$n") }
        // Açıkta adına cüz ayrılanların kaydı bu hatimle biter
        if (h.tur == ACIK) for (u in h.uyeler) runCatching { istek("DELETE", "halkalar/${h.kod}/uyeler/${u.id}") }
        if (h.tur != ACIK) for (u in h.uyeler) {
            val yeni = if (h.tur == DAVET) davetYeni[u.id] ?: continue else u.cuzler.map { ((it - 1 + kaydir) % 30) + 1 }.sorted()
            runCatching { istek("PATCH", "halkalar/${h.kod}/uyeler/${u.id}", JSONObject().put("cuzler", yeni.joinToString(",")).toString()) }
            for (n in yeni) runCatching { istek("PUT", "halkalar/${h.kod}/cuzler/$n", cuzJson(u.isim, 0, u.uid, u.id).toString()) }
        }
        acikGuncelleSessiz(h.kod)
    }

    // ---------- Herkese açık hatimler listesi ----------
    private fun acikGuncelle(h: Halka, adDa: Boolean = false) {
        if (h.tur != ACIK) return
        if (h.kilit || h.gizli) { runCatching { istek("DELETE", "acik/${h.kod}") }; return }
        if (adDa) istek("PUT", "acik/${h.kod}/ad", JSONObject.quote(h.ad.take(60)))
        if (adDa) runCatching { acikResim(h) }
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
            val h = AcikHalka(k, a.optString("ad"), a.optInt("bos"), a.optInt("biten"), a.optLong("t"), bildirim, b?.has(ben) == true, a.optLong("resim").coerceAtLeast(0))
            if (h.ad.isBlank() || h.bildirim >= 2 || h.bos <= 0 || h.t < sinir) continue
            l.add(h)
        }
        // Silinmiş halkaların dizindeki artıkları: halka gerçekten var mı diye bakılır, yoksa listeden düşer ve dizinden silinmeye çalışılır
        val var_ = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
        l.map { h -> Thread { runCatching { var_[h.kod] = istek("GET", "halkalar/${h.kod}/ad").trim() != "null" } }.also { it.start() } }.forEach { it.join(15000) }
        val temiz = l.filter { var_[it.kod] != false }
        l.filter { var_[it.kod] == false }.forEach { h -> runCatching { istek("DELETE", "acik/${h.kod}") } }
        return temiz.sortedWith(compareByDescending<AcikHalka> { it.bos }.thenByDescending { it.t })
    }

    fun bildir(ctx: Context, kod: String) { istek("PUT", "acik/$kod/bildir/${cihaz(ctx)}", "true") }
}

/** Süreli hatimlerde son 3 günde (son gün dahil) her akşam 20:00'de okunmamış cüzü olana hatırlatma */
object HatimHatirlatici {
    const val ID = 341
    /** Üyelere gönderilen hatırlatmaların bildirim kimliği (halka sırasına göre artar) */
    const val MESAJ_ID = 370
    /** "Bu cüz benim" onayı bekleyen yöneticiye bildirim */
    const val TALEP_ID = 460
    const val UYARI_GUN = 3
    private const val REQ = 340
    private const val REQ_YOKLA = 342
    private const val ACTION = "HATIM_HATIRLAT"
    const val ACTION_YOKLA = "HATIM_YOKLA"

    fun planla(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(ctx, REQ, Intent(ctx, HatimAlarmReceiver::class.java).apply { action = ACTION },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val yokla = PendingIntent.getBroadcast(ctx, REQ_YOKLA, Intent(ctx, HatimAlarmReceiver::class.java).apply { action = ACTION_YOKLA },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (OrtakHatim.halkalar(ctx).isEmpty()) { am.cancel(pi); am.cancel(yokla); return }
        // Grup hatırlatmaları için saatte bir (pil dostu, kesin olmayan) yoklama
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HOUR,
            AlarmManager.INTERVAL_HOUR, yokla)
        val simdi = java.time.LocalDateTime.now()
        var t = simdi.toLocalDate().atTime(20, 0)
        if (!t.isAfter(simdi)) t = t.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    fun kontrol(ctx: Context) {
        OrtakHatim.baslat(ctx)
        OrtakHatim.halkalar(ctx).forEachIndexed { i, (kod, _) ->
            val r = runCatching { OrtakHatim.getir(kod) }
            if (r.isSuccess && r.getOrNull() == null) { OrtakHatim.cik(ctx, kod); return@forEachIndexed }
            val h = r.getOrNull() ?: return@forEachIndexed
            val kalan = OrtakHatim.kalanGun(h) ?: return@forEachIndexed
            if (kalan !in 0..UYARI_GUN.toLong()) return@forEachIndexed
            val (cuzler, sayfa) = OrtakHatim.kalanSayfa(ctx, h)
            if (cuzler.isEmpty()) return@forEachIndexed
            val gun = if (kalan == 0L) "Bugün son gün." else "$kalan gün kaldı."
            Alarmlar.bildir(ctx, ID + i, "\u201C${h.ad}\u201D hatmi", "$gun Henüz $sayfa sayfan var (${cuzler.joinToString(", ")}. cüz).", acilis = "hatim:$kod")
        }
    }

    /** Halkalarda yönetici / yardımcının gönderdiği yeni hatırlatmaları bildirim olarak gösterir */
    fun mesajYokla(ctx: Context) {
        OrtakHatim.baslat(ctx)
        OrtakHatim.halkalar(ctx).forEachIndexed { i, (kod, _) ->
            val h = runCatching { OrtakHatim.getir(kod) }.getOrNull() ?: return@forEachIndexed
            OrtakHatim.yeniTalep(ctx, h)?.let { t ->
                Alarmlar.bildir(ctx, TALEP_ID + i, "\u201C${h.ad}\u201D onayınızı bekliyor", "${t.isim}, ${t.no}. cüzün kendisine ait olduğunu söylüyor.", acilis = "hatim:$kod")
            }
            val y = OrtakHatim.yeniHatirlatma(ctx, h) ?: return@forEachIndexed
            Alarmlar.bildir(ctx, MESAJ_ID + i, "\u201C${h.ad}\u201D \u00B7 ${y.gonderenAd}", y.metin, uzun = y.metin, acilis = "hatim:$kod")
        }
    }
}

class HatimAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val bekle = goAsync()
        val yokla = intent.action == HatimHatirlatici.ACTION_YOKLA
        Thread {
            try { runCatching { if (yokla) HatimHatirlatici.mesajYokla(ctx) else HatimHatirlatici.kontrol(ctx) } }
            finally { if (!yokla) runCatching { HatimHatirlatici.planla(ctx) }; bekle.finish() }
        }.start()
    }
}
