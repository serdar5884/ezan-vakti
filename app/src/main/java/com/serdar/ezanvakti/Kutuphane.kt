package com.serdar.ezanvakti

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Kütüphane: uygulamaya gömülü olmayan, istenince indirilen ve çevrimdışı okunup aranan eserler.
 * Her eserin verisi repo içindeki veri/kutuphane/<id>.tsv.gz dosyasıdır (gzip'li, UTF-8).
 * Satır biçimi: bölüm \t başlık \t metin \t açıklama \t kaynak \t arapça (isteğe bağlı)   ("#" ile başlayan satırlar yok sayılır)
 */
object Kutuphane {
    private const val VERI = "https://raw.githubusercontent.com/serdar5884/ezan-vakti/main/veri/kutuphane"

    data class Eser(
        val id: String,
        val ad: String,
        val yazar: String,
        val kisa: String,            // listede görünen bir satır
        val tanitim: String,         // "Bu içerikte ne var?" metni
        val maddeler: List<String>,  // tikli maddeler
        val kaynak: String,          // künye: eser, çeviren, yayıncı
        val lisans: String,          // kullanım izni / telif notu
        val surum: String,
        val boyut: Long,             // indirilen .gz boyutu
        val sha256: String,
        val acikBoyut: Long,         // telefonda kapladığı yer
        val birim: String = "hadis",
        /** Uygulamanın içinde gelen veriden okunur, indirme gerekmez */
        val gomulu: Boolean = false,
        /** Arşivde: veri ve kod durur ama kütüphanede gösterilmez. Geri açmak için false yapın. */
        val arsivde: Boolean = false,
        /** Kitabın tamamı için resmî bağlantılar (ad, adres) */
        val baglantilar: List<Pair<String, String>> = emptyList(),
    ) {
        val adres get() = "$VERI/$id.tsv.gz"
    }

    data class Madde(val bolum: String, val baslik: String, val metin: String, val aciklama: String, val kaynak: String, val arapca: String = "") {
        /** Aramada kullanılan sadeleştirilmiş metin */
        val ara: String by lazy { sade("$bolum $baslik $metin $aciklama $kaynak") + " " + harekesiz(arapca) }
    }

    /** Tüm eserler (arşivdekiler dahil) */
    val TUM_ESERLER = listOf(
        Eser(
            id = "kuran_diyanet",
            ad = "Kur'an-ı Kerîm ve Meali",
            yazar = "Diyanet İşleri Başkanlığı",
            kisa = "114 sûre, 6236 ayet · Arapça metin ve meal",
            tanitim = "Türkiye hattıyla Kur'an-ı Kerîm ve Diyanet İşleri Başkanlığı'nın Türkçe meali, ayet ayet. Arapça bölümde Diyanet metni esas alınmıştır, yazım gösterimi uyarlanmıştır. " +
                "Sûrelere göre okuyabilir, mealde ya da sûre adında arayarak aradığınız ayeti bulabilirsiniz.",
            maddeler = listOf("Arapça metin ve Türkçe meal, ayet ayet", "114 sûre, sûre sûre okuma", "Mealde çevrimdışı arama"),
            kaynak = "Kur'an-ı Kerîm (Türkiye hattı) ve Kur'an-ı Kerîm Meali, Diyanet İşleri Başkanlığı. Arapça bölümde Diyanet metni esas alınmıştır, yazım gösterimi uyarlanmıştır.",
            lisans = "Uygulamanın Kur'an bölümündeki metin ve mealle aynıdır; uygulamayla birlikte gelir.",
            surum = "1", boyut = 0L, sha256 = "", acikBoyut = 0L, birim = "ayet", gomulu = true,
        ),
        Eser(
            id = "hadis_ansiklopedisi",
            ad = "Hadis Ansiklopedisi",
            yazar = "HadeethEnc.com",
            kisa = "2.150 hadis · Arapça aslı, Türkçe çevirisi ve açıklaması",
            tanitim = "Tercümeli Nebevî Hadisler Ansiklopedisi'nin Türkçesi. Sahih hadisler Arapça asıllarıyla, Türkçe çevirileri, " +
                "kısa açıklamaları ve hadisten çıkan faydalarla birlikte konularına göre sıralanmıştır.",
            maddeler = listOf("Konularına göre sıralanmış hadisler", "Arapça asıl metin + Türkçe çeviri ve açıklama", "Çevrimdışı arama ve okuma"),
            kaynak = "Tercümeli Nebevî Hadisler Ansiklopedisi, HadeethEnc.com (Türkçe), 14.12.2026 tarihli veri",
            lisans = "HadeethEnc.com'un kullanım şartlarına göre metinler değiştirilmeden, kaynağı belirtilerek ve ücretsiz sunulur.",
            surum = "1",
            boyut = 1_637_626L,
            sha256 = "dabd476a0ef3974b5d17e17da60eb7da23e472a7093c801eaddf64c2ec1ba3ff",
            acikBoyut = 5_645_397L,
            arsivde = true, // 14.12.2026: kullanıcı isteğiyle şimdilik kaldırıldı, arşivde duruyor
        ),
        Eser(
            id = "riyazussalihin",
            ad = "Riyâzü's-Sâlihîn",
            yazar = "İmam Nevevî",
            kisa = "Seçme hadisler · 370 hadis, 33 konu",
            tanitim = "İmam Nevevî'nin meşhur hadis kitabı Riyâzü's-Sâlihîn'den seçilmiş kısa, orta ve uzun hadisler. " +
                "Hz. Peygamber'in (s.a.v.) hayatın her alanına dair sözleri konularına göre sıralanmıştır. " +
                "Bu seçki kitabın tamamı değildir; hadis numaraları kitaptaki gibidir.",
            maddeler = listOf("Konularına göre sıralanmış 370 hadis", "Her hadisin kaynağı ve kitaptaki numarası", "Çevrimdışı arama ve okuma"),
            kaynak = "Riyâzü's-Sâlihîn, Metin ve Çeviri (Diyanet İşleri Başkanlığı Yayınları, 3 cilt) çevirisinden seçki",
            lisans = "Uygulamadaki Hadisler bölümündeki seçkiye ek olarak 53 uzun hadis içerir. Uygulamayla birlikte gelir.",
            surum = "2",
            boyut = 27_622L,
            sha256 = "f499385baf898eae12c4e63dbf671d42a5faac5175ceb4c9797f937a60645a2a",
            acikBoyut = 82_172L,
            gomulu = true, // 14.12.2026: küçük olduğu için uygulamaya gömüldü (assets/kutuphane)
            baglantilar = listOf(
                "1. Cilt" to "https://dijital.diyanet.gov.tr/e-kitap/riyazus-salihin-metin-ve-ceviri-1/dib/hadis-ve-siyer/2335",
                "2. Cilt" to "https://dijital.diyanet.gov.tr/e-kitap/riyazus-salihin-metin-ve-ceviri-2/dib/hadis-ve-siyer/2336",
                "3. Cilt" to "https://dijital.diyanet.gov.tr/e-kitap/riyazus-salihin-metin-ve-ceviri-3/dib/hadis-ve-siyer/386",
            ),
        ),
        Eser(
            id = "hatme_serhendi",
            ad = "Serhendî Hatme Duası",
            yazar = "Nakşibendî hatmesinin duası",
            kisa = "Arapça metin, okunuş ve Türkçe meal · tam silsile",
            tanitim = "Nakşibendî hatmesinin (hatm-i hâcegân) sonunda okunan dua. Hatmenin sevabı Peygamber Efendimiz'e, ehl-i beyt ve ashaba, " +
                "Şâh-ı Nakşibend'den İmam-ı Rabbânî Ahmed Serhendî'ye, Mevlânâ Hâlid'den Seyyid Muhammed Sâkî'ye kadar silsile büyüklerine bağışlanır. " +
                "Dua adını silsileden alır; İmam-ı Rabbânî'nin kendi kaleme aldığı bir metin değildir. Silsiledeki isimler cemaatten cemaate değişebilir.",
            maddeler = listOf("Arapça metin, okunuş ve Türkçe meal", "Giriş, bağış, silsile ve kapanış bölümleri", "Ezber bölümünde bölüm bölüm ezberlenebilir"),
            kaynak = "Yaygın okunan Serhendî hatme duası metni. Arapça metin okunuştan yazılmıştır; okunuş ve meal Ezan Vaktim'e aittir.",
            lisans = "Klasik dua metnidir. Meal uygulama için yazılmıştır; uygulamayla birlikte gelir.",
            surum = "1", boyut = 0L, sha256 = "", acikBoyut = 0L, birim = "dua", gomulu = true,
        ),
    )

    /** Kütüphanede görünen eserler */
    val ESERLER get() = TUM_ESERLER.filter { !it.arsivde }

    fun bul(id: String?) = ESERLER.firstOrNull { it.id == id }

    fun sade(t: String) = t.lowercase(Locale("tr"))
        .replace('â', 'a').replace('î', 'i').replace('û', 'u').replace('ê', 'e').replace('ô', 'o')
        .replace('’', '\'').replace('‘', '\'').replace('`', '\'')

    private fun klasor(ctx: Context) = File(ctx.filesDir, "kutuphane").apply { mkdirs() }
    private fun dosya(ctx: Context, e: Eser) = File(klasor(ctx), "${e.id}.tsv")
    private fun isaret(ctx: Context, e: Eser) = File(klasor(ctx), "${e.id}.ok")
    private fun gecici(ctx: Context, e: Eser) = File(klasor(ctx), "${e.id}.tsv.gz.part")

    /** Arapça harflerden hareke ve işaretleri atar (aramada) */
    fun harekesiz(t: String) = if (t.isEmpty()) "" else t.filter { it !in '\u064B'..'\u065F' && it !in '\u06D6'..'\u06ED' && it != '\u0670' }
        .replace('\u0671', '\u0627').replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')

    /** İndirilip açılmış mı (hangi sürüm olursa olsun); gömülü eserler hep hazırdır */
    fun indi(ctx: Context, e: Eser) = e.gomulu || (isaret(ctx, e).exists() && dosya(ctx, e).length() > 0)
    /** İnmiş ama uygulamadaki sürümden eski */
    fun eski(ctx: Context, e: Eser) = !e.gomulu && indi(ctx, e) && runCatching { isaret(ctx, e).readText().trim() }.getOrDefault("") != e.surum
    fun kaplanan(ctx: Context, e: Eser) = if (!e.gomulu && indi(ctx, e)) dosya(ctx, e).length() else 0L

    fun sil(ctx: Context, e: Eser) {
        isaret(ctx, e).delete(); dosya(ctx, e).delete(); gecici(ctx, e).delete()
        synchronized(onbellek) { onbellek.remove(e.id) }
    }

    @Volatile var inen: String? = null
        private set
    @Volatile private var iptal = false
    fun iptalEt() { iptal = true }

    /**
     * Eseri indirir (yarıda kalırsa kaldığı yerden devam eder), SHA-256 ile doğrular ve açar.
     * ilerleme(inen, toplam) arka plan iş parçacığından çağrılır. Başarıda null, hatada açıklama döner.
     */
    fun indir(ctx: Context, e: Eser, ilerleme: (Long, Long) -> Unit): String? {
        synchronized(this) {
            if (inen != null) return "Başka bir indirme sürüyor"
            inen = e.id; iptal = false
        }
        try {
            val f = gecici(ctx, e)
            if (f.exists() && f.length() > e.boyut) f.delete()
            var deneme = 0
            while (f.length() < e.boyut) {
                if (iptal) return "İndirme durduruldu"
                val hata = parca(e, f, ilerleme)
                if (hata != null) {
                    if (iptal) return "İndirme durduruldu"
                    if (++deneme >= 4) return hata
                    Thread.sleep(1500L * deneme)
                }
            }
            if (sha256(f) != e.sha256) { f.delete(); return "İndirilen dosya bozuk çıktı, tekrar deneyin" }
            val acik = File(klasor(ctx), "${e.id}.tsv.tmp")
            java.util.zip.GZIPInputStream(f.inputStream().buffered()).use { g -> acik.outputStream().use { g.copyTo(it, 64 * 1024) } }
            val hedef = dosya(ctx, e); hedef.delete()
            if (!acik.renameTo(hedef)) return "Dosya açılamadı, telefonda yer var mı bakın"
            f.delete()
            isaret(ctx, e).writeText(e.surum)
            synchronized(onbellek) { onbellek.remove(e.id) }
            ilerleme(e.boyut, e.boyut)
            return null
        } catch (x: Exception) {
            return "İndirme tamamlanamadı: ${x.message ?: x.javaClass.simpleName}"
        } finally { inen = null }
    }

    private fun parca(e: Eser, f: File, ilerleme: (Long, Long) -> Unit): String? {
        val bas = if (f.exists()) f.length() else 0L
        val c = URL(e.adres).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "EzanVakti")
        if (bas > 0) c.setRequestProperty("Range", "bytes=$bas-")
        return try {
            val kod = c.responseCode
            if (kod != 200 && kod != 206) return "Sunucu yanıtı $kod"
            val ekle = kod == 206 && bas > 0
            java.io.RandomAccessFile(f, "rw").use { raf ->
                if (ekle) raf.seek(bas) else raf.setLength(0)
                var n0 = if (ekle) bas else 0L
                val t = ByteArray(32 * 1024)
                c.inputStream.use { g ->
                    while (true) {
                        if (iptal) return "İndirme durduruldu"
                        val n = g.read(t); if (n < 0) break
                        raf.write(t, 0, n); n0 += n
                        ilerleme(minOf(n0, e.boyut), e.boyut)
                    }
                }
            }
            null
        } catch (x: Exception) {
            "Bağlantı kesildi (${x.javaClass.simpleName})"
        } finally { c.disconnect() }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { g -> val t = ByteArray(64 * 1024); while (true) { val n = g.read(t); if (n < 0) break; md.update(t, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private val onbellek = HashMap<String, List<Madde>>()

    fun bellekte(e: Eser) = synchronized(onbellek) { onbellek.containsKey(e.id) }

    /** İnmiş eserin maddeleri (ilk okumada dosyadan yüklenir, sonra bellekte tutulur). */
    fun maddeler(ctx: Context, e: Eser): List<Madde> {
        synchronized(onbellek) { onbellek[e.id]?.let { return it } }
        if (!indi(ctx, e)) return emptyList()
        if (e.gomulu && (e.id == "kuran_diyanet" || e.id == "hatme_serhendi")) {
            val l = if (e.id == "hatme_serhendi") HatmeDuasi.maddeler() else kuranMaddeleri(ctx)
            synchronized(onbellek) { onbellek[e.id] = l }
            return l
        }
        val okuyucu = if (e.gomulu) {
            // Önceki sürümde indirilmiş kopya artık gereksiz
            runCatching { dosya(ctx, e).delete(); isaret(ctx, e).delete() }
            // Derleme .gz varlıkları açıp uzantısını siliyor; düz .tsv okunur, yoksa .gz denenir
            runCatching { ctx.assets.open("kutuphane/${e.id}.tsv") }.getOrNull()?.bufferedReader(Charsets.UTF_8)
                ?: java.util.zip.GZIPInputStream(ctx.assets.open("kutuphane/${e.id}.tsv.gz")).bufferedReader(Charsets.UTF_8)
        } else dosya(ctx, e).bufferedReader(Charsets.UTF_8)
        val l = ArrayList<Madde>()
        okuyucu.useLines { satirlar ->
            for (s in satirlar) {
                if (s.isBlank() || s.startsWith("#")) continue
                val p = s.split('\t')
                fun al(i: Int) = p.getOrElse(i) { "" }.replace("\\n", "\n").trim()
                l.add(Madde(al(0), al(1), al(2), al(3), al(4), al(5)))
            }
        }
        synchronized(onbellek) { onbellek[e.id] = l }
        return l
    }

    private fun kuranMaddeleri(ctx: Context): List<Madde> {
        val meal = Mushaf.gomuluMeal(ctx, "tr.diyanet")
        val l = ArrayList<Madde>(6300)
        for (s in Kuran.sureler) {
            val bolum = "${s.no}. ${s.ad}"
            for (a in 1..s.ayetSayisi) {
                val ar = Kuran.diyanetMetin(ctx, s.no, a) ?: ""
                val m = meal[s.no * 1000 + a] ?: ""
                if (ar.isEmpty() && m.isEmpty()) continue
                l.add(Madde(bolum, "${s.ad} Sûresi, $a. ayet", m, "", "${s.ad}, $a", ar))
            }
        }
        return l
    }

    fun bolumler(m: List<Madde>): List<String> = m.map { it.bolum }.filter { it.isNotEmpty() }.distinct()

    /** Tüm kelimeleri içeren maddeler */
    fun ara(m: List<Madde>, sorgu: String): List<Madde> {
        val k = harekesiz(sade(sorgu)).split(' ', '\t').filter { it.isNotBlank() }
        if (k.isEmpty()) return m
        return m.filter { md -> k.all { md.ara.contains(it) } }
    }

    /** Okumada kalınan yer: eser başına son açılan bölüm */
    fun sonBolum(ctx: Context, e: Eser): String? = ctx.getSharedPreferences("kutuphane", Context.MODE_PRIVATE).getString("bolum_${e.id}", null)
    fun setSonBolum(ctx: Context, e: Eser, b: String?) = ctx.getSharedPreferences("kutuphane", Context.MODE_PRIVATE).edit().putString("bolum_${e.id}", b).apply()
}
