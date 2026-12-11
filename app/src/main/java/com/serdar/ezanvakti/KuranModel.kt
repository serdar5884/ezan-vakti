package com.serdar.ezanvakti

import android.content.Context
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Kur'an'a özel okuma kontrolü ve tecvid için indirilen model (uygulamaya gömülü değildir).
 * Model: Hisnlabs/tajweed-v2 (Apache-2.0). Whisper-base kodlayıcısı + CTC başlığı; sesi
 * Kur'an fonetik yazısına çevirir. Ezberde beklenen ayetle hizalanarak kelime ve tecvid kontrolü yapılır.
 */
object KuranModel {
    /** acilan: inen dosya gzip ise açılmış hâlinin adı (inen dosya açıldıktan sonra silinir) */
    data class Parca(val ad: String, val adres: String, val boyut: Long, val sha256: String, val acilan: String? = null)

    private const val VERI = "https://raw.githubusercontent.com/serdar5884/ezan-vakti/main/veri"
    /** Hisnlabs/tajweed-v2 (sürüm b3b0503) model-int8.onnx, onnxruntime 1.32 ile ORT biçimine çevrilmiş hâli */
    const val MODEL = "kuran_model.ort"
    private const val BOYUT_FONETIK = 1_218_127L
    private const val SHA_FONETIK = "4d44b54135d757662ed32242dabe62735a1d4e6d02182ef2e4ccb597757c503d"

    /** Ezberde Kur'an'a özel tanıma kullanılsın mı (model indiyse varsayılan açık) */
    fun kullan(ctx: Context) = ctx.getSharedPreferences("kuran_model", Context.MODE_PRIVATE).getBoolean("kullan", true) && hazir(ctx)
    fun setKullan(ctx: Context, v: Boolean) = ctx.getSharedPreferences("kuran_model", Context.MODE_PRIVATE).edit().putBoolean("kullan", v).apply()

    val PARCALAR = listOf(
        Parca("$MODEL.gz", "$VERI/$MODEL.gz", 16_330_515L,
            "0bd6ee182cc6152b1c350c611a46ee0b718341c288239ab6852567fa8010f549", acilan = MODEL),
        Parca(Fonetik.DOSYA, "$VERI/kuran_fonetik.tsv.gz", BOYUT_FONETIK, SHA_FONETIK),
    )

    val toplamBoyut: Long get() = PARCALAR.sumOf { it.boyut }
    /** İndirilip açıldıktan sonra telefonda kapladığı yer */
    const val ACIK_BOYUT = 23_233_288L + BOYUT_FONETIK

    fun klasor(ctx: Context) = File(ctx.filesDir, "kuran_model").apply { mkdirs() }
    fun dosya(ctx: Context, ad: String) = File(klasor(ctx), ad)

    /** Tüm parçalar inmiş ve doğrulanmış mı */
    fun hazir(ctx: Context): Boolean = PARCALAR.all { parcaHazir(ctx, it) }

    private fun parcaHazir(ctx: Context, p: Parca): Boolean {
        if (!File(klasor(ctx), p.ad + ".ok").exists()) return false
        return if (p.acilan != null) dosya(ctx, p.acilan).length() > 0 else dosya(ctx, p.ad).length() == p.boyut
    }

    fun kaplananAlan(ctx: Context): Long = klasor(ctx).listFiles()?.sumOf { it.length() } ?: 0L

    fun sil(ctx: Context) { klasor(ctx).deleteRecursively() }

    @Volatile var iniyor = false
        private set
    @Volatile private var iptal = false
    fun iptalEt() { iptal = true }

    /**
     * Parçaları indirir (yarıda kalırsa kaldığı yerden devam eder) ve SHA-256 ile doğrular.
     * ilerleme(inen, toplam) arka plan iş parçacığından çağrılır. Hata olursa açıklamasını döndürür, başarıda null.
     */
    fun indir(ctx: Context, ilerleme: (Long, Long) -> Unit): String? {
        if (iniyor) return "İndirme zaten sürüyor"
        iniyor = true; iptal = false
        try {
            val toplam = toplamBoyut
            var onceki = 0L
            for (p in PARCALAR) {
                val f = dosya(ctx, p.ad)
                val ok = File(klasor(ctx), p.ad + ".ok")
                if (parcaHazir(ctx, p)) { onceki += p.boyut; ilerleme(onceki, toplam); continue }
                ok.delete()
                if (f.exists() && f.length() > p.boyut) f.delete()
                var deneme = 0
                while (f.length() < p.boyut) {
                    if (iptal) return "İndirme durduruldu"
                    val hata = parcaIndir(p, f) { inen -> ilerleme(onceki + inen, toplam) }
                    if (hata != null) {
                        if (++deneme >= 4) return hata
                        Thread.sleep(1500L * deneme)
                    }
                }
                if (sha256(f) != p.sha256) { f.delete(); return "İndirilen dosya bozuk çıktı, tekrar deneyin" }
                if (p.acilan != null) {
                    val gecici = dosya(ctx, p.acilan + ".tmp")
                    java.util.zip.GZIPInputStream(f.inputStream().buffered()).use { g -> gecici.outputStream().use { g.copyTo(it, 64 * 1024) } }
                    val hedef = dosya(ctx, p.acilan); hedef.delete()
                    if (!gecici.renameTo(hedef)) return "Model açılamadı, telefonda yer var mı bakın"
                    f.delete()
                }
                ok.writeText("1")
                onceki += p.boyut
                ilerleme(onceki, toplam)
            }
            return null
        } catch (e: Exception) {
            return "İndirme tamamlanamadı: ${e.message ?: e.javaClass.simpleName}"
        } finally { iniyor = false }
    }

    private fun parcaIndir(p: Parca, f: File, ilerleme: (Long) -> Unit): String? {
        val bas = if (f.exists()) f.length() else 0L
        val c = URL(p.adres).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "EzanVakti")
        if (bas > 0) c.setRequestProperty("Range", "bytes=$bas-")
        return try {
            val kod = c.responseCode
            if (kod != 200 && kod != 206) return "Sunucu yanıtı $kod"
            val ekle = kod == 206 && bas > 0
            RandomAccessFile(f, "rw").use { raf ->
                if (ekle) raf.seek(bas) else raf.setLength(0)
                var inen = if (ekle) bas else 0L
                val tampon = ByteArray(64 * 1024)
                c.inputStream.use { girdi ->
                    while (true) {
                        if (iptal) return "İndirme durduruldu"
                        val n = girdi.read(tampon); if (n < 0) break
                        raf.write(tampon, 0, n); inen += n
                        ilerleme(inen)
                    }
                }
            }
            null
        } catch (e: Exception) {
            "Bağlantı kesildi (${e.javaClass.simpleName})"
        } finally { c.disconnect() }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { g -> val t = ByteArray(64 * 1024); while (true) { val n = g.read(t); if (n < 0) break; md.update(t, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
