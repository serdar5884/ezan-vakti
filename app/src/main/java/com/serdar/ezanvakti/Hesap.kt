package com.serdar.ezanvakti

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Google hesabıyla isteğe bağlı üyelik + bulut senkronu.
 *
 * Hatim halkaları için zaten kullanılan anonim Firebase hesabı Google'a bağlanır (aynı uid kalır);
 * başka telefonda aynı Google hesabıyla girilince aynı uid'e dönülür.
 * Senkron: telefondaki ayar dosyalarının (SharedPreferences) tamamı, cihaza özgü olanlar hariç,
 * Realtime Database'de kullanicilar/<uid> altına sıkıştırılmış tek kayıt olarak yazılır.
 * Birleştirme anahtar anahtar üç yollu yapılır (son eşitlenen hal = taban).
 */
object Hesap {
    private fun sp(c: Context) = c.getSharedPreferences("hesap", Context.MODE_PRIVATE)

    /** Senkrona girmeyen, cihaza özgü dosyalar */
    private val HARIC_DOSYA = setOf("hesap", "guncelleme", "alarm_durum", "kuran_model", "durum_simge", "duyurular", "bildirim_ses", "tanitim", "adet_takvimi", "zekat", "kurulum")
    /** Senkrona girmeyen anahtarlar (dosya/anahtar) */
    private val HARIC_ANAHTAR = setOf("ortak_hatim/jeton", "ortak_hatim/yenile", "ortak_hatim/uid", "ortak_hatim/jeton_son", "ezan/ozelGun", "ezan/sonGorulme", "ezan/anaGorunum")

    private fun haric(yol: String) = yol.substringBefore('/') in HARIC_DOSYA || yol in HARIC_ANAHTAR

    // ---------- Durum ----------
    fun girisli(c: Context) = sp(c).getBoolean("google", false)
    fun ad(c: Context) = sp(c).getString("ad", "") ?: ""
    fun eposta(c: Context) = sp(c).getString("eposta", "") ?: ""
    fun sonSenkron(c: Context) = sp(c).getLong("son", 0L)
    fun sonHata(c: Context) = sp(c).getString("hata", "") ?: ""

    /** Firebase'de Google girişi açılıp google-services.json yenilenince oluşan web istemci kimliği */
    fun webIstemci(c: Context): String? {
        val id = c.resources.getIdentifier("default_web_client_id", "string", c.packageName)
        return if (id == 0) null else c.getString(id).ifBlank { null }
    }

    /** Telefondaki uygulamanın imza sertifikasının SHA-1'i (Firebase'e kayıtlı olanla karşılaştırmak için) */
    fun imzaSha1(c: Context): String = runCatching {
        // Play imza anahtarı yenilendiyse geçmişteki anahtarlar da listelenir (en son kullanılan önce)
        val imzalar = if (android.os.Build.VERSION.SDK_INT >= 28) {
            val si = c.packageManager.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!
            (si.apkContentsSigners.toList() + if (si.hasMultipleSigners()) emptyList() else si.signingCertificateHistory.toList().reversed()).distinct()
        } else @Suppress("DEPRECATION")
            c.packageManager.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures!!.toList()
        imzalar.joinToString("\nönceki: ") { imza -> java.security.MessageDigest.getInstance("SHA-1").digest(imza.toByteArray()).joinToString(":") { "%02X".format(it) } }
    }.getOrDefault("okunamadı")

    // ---------- Google kimliği (Credential Manager) ----------
    /** Google hesap seçicisini açar; sonuç ana iş parçacığında döner: (googleKimlikJetonu, hataMesajı) */
    fun googleSec(a: Activity, sonuc: (String?, String?) -> Unit) {
        val web = webIstemci(a) ?: return sonuc(null, "Google girişi henüz hazır değil (sunucu ayarı bekleniyor).")
        val istek = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(web).build()).build()
        CredentialManager.create(a).getCredentialAsync(a, istek, CancellationSignal(), a.mainExecutor,
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(r: GetCredentialResponse) {
                    val k = r.credential
                    if (k is CustomCredential && k.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        runCatching { GoogleIdTokenCredential.createFrom(k.data).idToken }
                            .onSuccess { sonuc(it, null) }.onFailure { sonuc(null, "Google yanıtı okunamadı") }
                    } else sonuc(null, "Google hesabı alınamadı")
                }
                override fun onError(e: GetCredentialException) {
                    val ayrinti = (e.errorMessage?.toString() ?: e.message ?: "").trim()
                    // Kullanıcı pencereyi kendisi kapattıysa sessiz kal; hesap seçildikten sonra
                    // Google'ın geri çevirmesi de bu türle gelir ("[16] Account reauth failed" gibi), onu göster.
                    val kullaniciKapatti = e is GetCredentialCancellationException &&
                        (ayrinti.isEmpty() || ayrinti.contains("cancelled by the user", true) || ayrinti.contains("canceled by the user", true))
                    when {
                        kullaniciKapatti -> sonuc(null, null)
                        e is NoCredentialException -> sonuc(null, "Telefonda Google hesabı bulunamadı")
                        else -> sonuc(null, "Google girişi tamamlanamadı.\n\nGoogle'ın yanıtı: ${ayrinti.ifEmpty { e.type }}\n\nUygulama imzası (SHA-1): ${imzaSha1(a)}")
                    }
                }
            })
    }

    // ---------- Firebase Auth (REST) ----------
    private fun postJson(adres: String, govde: JSONObject): Pair<Int, JSONObject> {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000; c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        try {
            c.outputStream.use { it.write(govde.toString().toByteArray()) }
            val kod = c.responseCode
            val metin = (if (kod in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            return kod to runCatching { JSONObject(metin) }.getOrDefault(JSONObject())
        } finally { c.disconnect() }
    }

    private fun hataKodu(o: JSONObject) = o.optJSONObject("error")?.optString("message").orEmpty().ifEmpty { o.optString("errorMessage") }

    /** Google kimliğiyle Firebase'e girer; bağla=true ise bu telefonun anonim hesabını Google'a bağlamayı dener. */
    private fun idpGiris(c: Context, googleJeton: String, bagla: Boolean): JSONObject {
        fun dene(anonim: String?): Pair<Int, JSONObject> {
            val g = JSONObject().put("postBody", "id_token=" + URLEncoder.encode(googleJeton, "UTF-8") + "&providerId=google.com")
                .put("requestUri", "http://localhost").put("returnSecureToken", true).put("returnIdpCredential", false)
            if (anonim != null) g.put("idToken", anonim)
            return postJson("https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=${OrtakHatim.API}", g)
        }
        val anonim = if (bagla) runCatching { OrtakHatim.gecerliJeton(c) }.getOrNull() else null
        var (kod, o) = dene(anonim)
        val hata = hataKodu(o)
        // Bu Google hesabı başka bir telefonda zaten bağlanmışsa: o hesaba gir
        if (anonim != null && (kod !in 200..299 || hata.isNotEmpty())) {
            val r = dene(null); kod = r.first; o = r.second
        }
        if (kod !in 200..299 || !o.has("idToken")) {
            val h = hataKodu(o)
            throw RuntimeException(when {
                h.contains("OPERATION_NOT_ALLOWED") -> "Google girişi sunucuda henüz açılmamış."
                h.contains("INVALID_IDP_RESPONSE") -> "Google kimliği doğrulanamadı."
                else -> "Giriş yapılamadı ($kod${if (h.isNotEmpty()) " $h" else ""})"
            })
        }
        return o
    }

    /** Google ile giriş + ilk senkron. Ağ işi: arka planda çağır. Döner: telefona buluttan veri geldi mi */
    fun girisYap(c: Context, googleJeton: String): Boolean {
        // Google hesabı başka telefonda bağlandıysa kimlik değişir; bu telefonun önceki kimliği saklanır ki onunla alınan cüzler sahipsiz kalmasın
        val onceki = if (girisli(c)) "" else OrtakHatim.cihaz(c)
        val o = idpGiris(c, googleJeton, true)
        if (onceki.isNotEmpty() && onceki != o.getString("localId") && onceki == OrtakHatim.cihaz(c)) OrtakHatim.esEkle(c, onceki, OrtakHatim.yenilemeJetonu(c))
        OrtakHatim.oturumYaz(c, o.getString("idToken"), o.getString("refreshToken"), o.getString("localId"), o.optString("expiresIn", "3600"))
        val ad = o.optString("displayName").ifEmpty { o.optString("fullName") }
        sp(c).edit().putBoolean("google", true).putString("uid", o.getString("localId"))
            .putString("ad", ad).putString("eposta", o.optString("email")).remove("hata").commit()
        // Hatim halkalarında görünen ad boşsa Google adı kullanılsın
        if (OrtakHatim.isim(c).isBlank() && ad.isNotBlank()) OrtakHatim.setIsim(c, ad)
        tabanSil(c) // yeni hesapla ilk senkron: taban yok
        return try { senkron(c) } finally { Thread { runCatching { OrtakHatim.hepsiniEsitle(c.applicationContext) } }.start() }
    }

    /** Çıkış: telefondaki veriler kalır, bulut senkronu durur. */
    fun cikis(c: Context) {
        OrtakHatim.oturumSil(c)
        sp(c).edit().clear().commit()
        tabanSil(c)
    }

    /**
     * Hesabı ve buluttaki tüm verileri siler. Firebase silme için yakın tarihli giriş istediğinden
     * önce Google kimliğiyle yeniden girilir. Ağ işi: arka planda çağır.
     */
    fun hesabiSil(c: Context, googleJeton: String) {
        val o = idpGiris(c, googleJeton, false)
        val uid = o.getString("localId"); val j = o.getString("idToken")
        if (uid != sp(c).getString("uid", "")) throw RuntimeException("Seçilen Google hesabı, girişli hesapla aynı değil.")
        dbIstek("DELETE", "kullanicilar/$uid", j, null)
        val (kod, r) = postJson("https://identitytoolkit.googleapis.com/v1/accounts:delete?key=${OrtakHatim.API}", JSONObject().put("idToken", j))
        if (kod !in 200..299) throw RuntimeException("Hesap silinemedi (${hataKodu(r)})")
        cikis(c)
    }

    // ---------- Veritabanı ----------
    private fun dbIstek(yontem: String, yol: String, jeton: String, govde: String?): String {
        val c = URL("${OrtakHatim.DB}/$yol.json?auth=$jeton").openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000; c.requestMethod = yontem
        try {
            if (govde != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(govde.toByteArray()) }
            }
            val kod = c.responseCode
            if (kod == 401 || kod == 403) throw RuntimeException("Bulut izni yok (veritabanı kuralı eksik olabilir)")
            if (kod !in 200..299) throw RuntimeException("Sunucu hatası $kod")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun sikistir(s: String): String {
        val b = ByteArrayOutputStream(); GZIPOutputStream(b).use { it.write(s.toByteArray()) }
        return Base64.encodeToString(b.toByteArray(), Base64.NO_WRAP)
    }
    private fun ac(s: String): String = GZIPInputStream(Base64.decode(s, Base64.DEFAULT).inputStream()).use { it.readBytes().toString(Charsets.UTF_8) }

    // ---------- Anlık görüntü: "dosya/anahtar" -> {"t":tür,"v":değer} ----------
    private fun dosyaAdlari(c: Context): List<String> =
        File(c.applicationInfo.dataDir, "shared_prefs").listFiles()?.map { it.name.removeSuffix(".xml") }
            ?.filterNot { it in HARIC_DOSYA || it.startsWith("com.google") || it.contains("firebase", true) || it.startsWith("WebView") || it.startsWith("androidx") }
            ?: emptyList()

    private fun anlik(c: Context): Map<String, String> {
        val m = HashMap<String, String>()
        for (ad in dosyaAdlari(c)) for ((k, v) in c.getSharedPreferences(ad, Context.MODE_PRIVATE).all) {
            val yol = "$ad/$k"
            if (yol in HARIC_ANAHTAR || '/' in ad) continue
            val o = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "S").put("v", JSONArray(v.map { it.toString() }.sorted()))
                else -> continue
            }
            m[yol] = o.toString()
        }
        return m
    }

    private fun haritaJson(m: Map<String, String>) = JSONObject().apply { for ((k, v) in m) put(k, JSONObject(v)) }.toString()
    private fun jsonHarita(s: String): Map<String, String> = JSONObject(s).let { o -> o.keys().asSequence().associateWith { o.getJSONObject(it).toString() } }

    private fun tabanDosya(c: Context) = File(c.noBackupFilesDir, "senkron_taban.json")
    private fun tabanOku(c: Context): Map<String, String>? = runCatching { jsonHarita(tabanDosya(c).readText()) }.getOrNull()
    private fun tabanYaz(c: Context, m: Map<String, String>) { runCatching { tabanDosya(c).writeText(haritaJson(m)) } }
    private fun tabanSil(c: Context) { tabanDosya(c).delete() }

    private fun kumeBirlesim(a: String, b: String): String {
        val x = JSONObject(a); val y = JSONObject(b)
        if (x.optString("t") != "S" || y.optString("t") != "S") return a
        val s = sortedSetOf<String>()
        for (o in listOf(x, y)) { val d = o.getJSONArray("v"); for (i in 0 until d.length()) s.add(d.getString(i)) }
        return JSONObject().put("t", "S").put("v", JSONArray(s.toList())).toString()
    }

    /** Birleştirilmiş sonucu telefona yazar (yalnız değişen anahtarlar) */
    private fun uygula(c: Context, yerel: Map<String, String>, sonuc: Map<String, String>) {
        val ed = HashMap<String, android.content.SharedPreferences.Editor>()
        fun e(dosya: String) = ed.getOrPut(dosya) { c.getSharedPreferences(dosya, Context.MODE_PRIVATE).edit() }
        for (k in yerel.keys - sonuc.keys) { val d = k.substringBefore('/'); e(d).remove(k.substringAfter('/')) }
        for ((k, v) in sonuc) {
            if (yerel[k] == v) continue
            val d = k.substringBefore('/'); if (d in HARIC_DOSYA || k in HARIC_ANAHTAR) continue
            val a = k.substringAfter('/'); val x = JSONObject(v)
            when (x.getString("t")) {
                "b" -> e(d).putBoolean(a, x.getBoolean("v"))
                "i" -> e(d).putInt(a, x.getInt("v"))
                "l" -> e(d).putLong(a, x.getLong("v"))
                "f" -> e(d).putFloat(a, x.getDouble("v").toFloat())
                "s" -> e(d).putString(a, x.getString("v"))
                "S" -> { val ar = x.getJSONArray("v"); e(d).putStringSet(a, (0 until ar.length()).map { ar.getString(it) }.toSet()) }
            }
        }
        ed.values.forEach { it.commit() }
    }

    /**
     * Telefon ile bulutu eşitler. Ağ işi: arka planda çağır.
     * Döner: buluttan gelen değişiklik telefona yazıldı mı (ekran yenilenmeli mi)
     */
    @Synchronized
    fun senkron(c: Context): Boolean {
        if (!girisli(c)) return false
        try {
            val uid = sp(c).getString("uid", "") ?: ""
            val j = OrtakHatim.gecerliJeton(c)
            if (OrtakHatim.cihaz(c) != uid) { // oturum düşmüş (hesap başka yerde silinmiş olabilir)
                sp(c).edit().clear().commit(); tabanSil(c)
                return false
            }
            val bulutHam = dbIstek("GET", "kullanicilar/$uid", j, null)
            val bulutO = runCatching { JSONObject(bulutHam) }.getOrNull()
            val bulutTum: Map<String, String> = bulutO?.optString("v")?.takeIf { it.isNotEmpty() }?.let { jsonHarita(ac(it)) } ?: emptyMap()
            // Önceki sürümlerin buluta yazdığı, artık senkrona girmeyen kayıtlar ayıklanır ve buluttan silinir
            val bulut = bulutTum.filterKeys { !haric(it) }
            val yerel = anlik(c)
            val taban = tabanOku(c)
            val ilk = taban == null
            val t = (taban ?: emptyMap()).filterKeys { !haric(it) }
            val sonuc = HashMap<String, String>()
            for (k in yerel.keys + bulut.keys + t.keys) {
                val l = yerel[k]; val b = bulut[k]; val o = t[k]
                val v = when {
                    l == b -> l
                    l == o -> b          // yalnız bulutta değişmiş
                    b == o -> l          // yalnız telefonda değişmiş
                    l == null -> b       // çakışma: biri silmiş, öbürü değiştirmiş → değeri koru
                    b == null -> l
                    else -> if (ilk) kumeBirlesim(b, l) else kumeBirlesim(l, b) // ilk girişte bulut, sonra telefon öncelikli; kümeler birleşir
                }
                if (v != null) sonuc[k] = v
            }
            val telefonDegisti = sonuc != yerel
            if (telefonDegisti) uygula(c, yerel, sonuc)
            if (sonuc != bulutTum || bulutO == null) {
                val govde = JSONObject().put("v", sikistir(haritaJson(sonuc))).put("t", System.currentTimeMillis()).put("s", 1)
                dbIstek("PUT", "kullanicilar/$uid", j, govde.toString())
            }
            tabanYaz(c, sonuc)
            sp(c).edit().putLong("son", System.currentTimeMillis()).remove("hata").apply()
            return telefonDegisti
        } catch (e: Exception) {
            sp(c).edit().putString("hata", e.message ?: "Eşitlenemedi").apply()
            throw e
        }
    }
}
