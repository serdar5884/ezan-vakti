package com.serdar.ezanvakti

import java.time.LocalDate
import kotlin.math.abs
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.*

/**
 * Diyanet İşleri Başkanlığı yöntemine uygun namaz vakti hesabı.
 * İmsak: güneş ufkun 18° altında, Yatsı: 17° altında, İkindi: asr-ı evvel (gölge = 1 boy).
 * Diyanet temkinleri: Güneş -7 dk, Öğle +5 dk, İkindi +4 dk, Akşam +7 dk.
 * Sonuçlar dakikaya aşağı yuvarlanır (Diyanet takvimi ile birebir eşleşir).
 */
object VakitHesap {

    val ADLAR = arrayOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")
    /** Widget / sayaç için yönelme hali: "Öğleye kalan" */
    val YONELME = arrayOf("İmsaka", "Güneşe", "Öğleye", "İkindiye", "Akşama", "Yatsıya")
    private val TEMKIN = intArrayOf(0, -7, 5, 4, 7, 0)

    /** Yuvarlanmamış vakitler (gece yarısından dakika) — ilçe farkı için. */
    fun hamDakika(tarih: LocalDate, enlem: Double, boylam: Double): DoubleArray {
        val tz = ZoneId.systemDefault().rules.getOffset(tarih.atStartOfDay(ZoneId.systemDefault()).plusHours(12).toInstant()).totalSeconds / 3600.0
        val s = hamSaatler(tarih.year, tarih.monthValue, tarih.dayOfMonth, enlem, boylam, tz)
        return DoubleArray(6) { s[it] * 60.0 }
    }

    /** Verilen gün için 6 vaktin epoch milisaniye karşılığı. */
    fun vakitler(
        tarih: LocalDate,
        enlem: Double,
        boylam: Double,
        zone: ZoneId = ZoneId.systemDefault(),
        duzeltme: IntArray = IntArray(6)
    ): LongArray {
        val gece = tarih.atStartOfDay(zone)
        val tz = zone.rules.getOffset(gece.plusHours(12).toInstant()).totalSeconds / 3600.0
        val saatler = hamSaatler(tarih.year, tarih.monthValue, tarih.dayOfMonth, enlem, boylam, tz)
        val sonuc = LongArray(6)
        for (i in 0 until 6) {
            val saniye = saatler[i] * 3600.0 + TEMKIN[i] * 60.0
            val dakika = floor(saniye / 60.0).toLong() + duzeltme[i]
            // Duvar saatine göre ekle: yaz saati geçiş günlerinde kayma olmasın
            sonuc[i] = tarih.atStartOfDay().plusMinutes(dakika).atZone(zone).toInstant().toEpochMilli()
        }
        return sonuc
    }

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0; var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun gunes(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = Math.toRadians((357.529 + 0.98560028 * d).mod(360.0))
        val q = (280.459 + 0.98564736 * d).mod(360.0)
        val l = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)).mod(360.0))
        val e = Math.toRadians(23.439 - 0.00000036 * d)
        val ra = (Math.toDegrees(atan2(cos(e) * sin(l), cos(l))) / 15.0).mod(24.0)
        val dek = asin(sin(e) * sin(l))
        var eqt = q / 15.0 - ra
        eqt = (eqt + 12.0).mod(24.0) - 12.0
        return Pair(dek, eqt)
    }

    private fun hamSaatler(y: Int, m: Int, d: Int, lat: Double, lng: Double, tz: Double): DoubleArray {
        val jd = julian(y, m, d) - lng / 360.0
        val (dek, eqt) = gunes(jd + 0.5)
        val ogle = 12.0 + tz - lng / 15.0 - eqt
        val la = Math.toRadians(lat)
        fun ham(derece: Double) = (-sin(Math.toRadians(derece)) - sin(la) * sin(dek)) / (cos(la) * cos(dek))
        fun aci(derece: Double) = Math.toDegrees(acos(ham(derece).coerceIn(-1.0, 1.0))) / 15.0
        val dogus = 0.833
        val ikindiYukseklik = Math.toDegrees(atan(1.0 / (1.0 + tan(abs(la - dek)))))
        val gunDogusu = ogle - aci(dogus); val gunBatisi = ogle + aci(dogus)
        // Yüksek enlem: güneş 18°/17° altına inmiyorsa ya da gece çok kısaysa açı oranı yöntemi
        val gece = 24.0 - (gunBatisi - gunDogusu)
        var imsak = ogle - aci(18.0); var yatsi = ogle + aci(17.0)
        val enErkenImsak = gunDogusu - gece * 18.0 / 60.0
        val enGecYatsi = gunBatisi + gece * 17.0 / 60.0
        if (ham(18.0) !in -1.0..1.0 || imsak < enErkenImsak) imsak = enErkenImsak
        if (ham(17.0) !in -1.0..1.0 || yatsi > enGecYatsi) yatsi = enGecYatsi
        return doubleArrayOf(
            imsak,
            gunDogusu,
            ogle,
            ogle + aci(-ikindiYukseklik),
            gunBatisi,
            yatsi
        )
    }

    /** Güneşin verilen andaki azimutu (kuzeyden saat yönünde) ve yüksekliği (derece). */
    fun gunesKonumu(ms: Long, enlem: Double, boylam: Double): Pair<Double, Double> {
        val jd = ms / 86_400_000.0 + 2440587.5
        val (dek, eqt) = gunes(jd)
        val utc = ((ms / 3_600_000.0) % 24.0 + 24.0) % 24.0
        val h = Math.toRadians((utc + boylam / 15.0 + eqt - 12.0) * 15.0)
        val la = Math.toRadians(enlem)
        val yuk = asin(sin(la) * sin(dek) + cos(la) * cos(dek) * cos(h))
        val az = (Math.toDegrees(atan2(sin(h), cos(h) * sin(la) - tan(dek) * cos(la))) + 180.0).mod(360.0)
        return Pair(az, Math.toDegrees(yuk))
    }

    /**
     * Kıble saati: güneşin tam kıble yönünde (önünüzde) ya da tam arkasında olduğu anlar.
     * Dönüş: (zaman ms, true = güneş kıble yönünde / false = güneş arkada)
     */
    fun kibleSaatleri(tarih: LocalDate, enlem: Double, boylam: Double, zone: ZoneId = ZoneId.systemDefault()): List<Pair<Long, Boolean>> {
        val kible = kibleAcisi(enlem, boylam)
        val sonuc = mutableListOf<Pair<Long, Boolean>>()
        var t = tarih.atStartOfDay(zone).toInstant().toEpochMilli()
        val son = t + 86_400_000L
        fun fark(az: Double, hedef: Double) = ((az - hedef + 540.0) % 360.0) - 180.0
        var onceki: Pair<Double, Double>? = null
        while (t <= son) {
            val k = gunesKonumu(t, enlem, boylam)
            val o = onceki
            if (o != null && k.second > 3.0 && o.second > 3.0) {
                for ((hedef, onde) in listOf(kible to true, (kible + 180.0) % 360.0 to false)) {
                    val f1 = fark(o.first, hedef); val f2 = fark(k.first, hedef)
                    if (f1 <= 0 && f2 > 0 && f2 - f1 < 30) sonuc.add(Pair(t, onde))
                }
            }
            onceki = k; t += 60_000L
        }
        return sonuc
    }

    /** Kâbe'ye kıble açısı (kuzeyden saat yönünde derece). */
    fun kibleAcisi(enlem: Double, boylam: Double): Double {
        val kLat = Math.toRadians(21.4225)
        val kLng = Math.toRadians(39.8262)
        val la = Math.toRadians(enlem)
        val dl = kLng - Math.toRadians(boylam)
        val y = sin(dl)
        val x = cos(la) * tan(kLat) - sin(la) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0).mod(360.0)
    }

    /** Kâbe'ye uzaklık (km). */
    fun kabeUzaklik(enlem: Double, boylam: Double): Double {
        val r = 6371.0
        val la1 = Math.toRadians(enlem); val la2 = Math.toRadians(21.4225)
        val dla = la2 - la1; val dlo = Math.toRadians(39.8262 - boylam)
        val a = sin(dla / 2).pow(2) + cos(la1) * cos(la2) * sin(dlo / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}

/** Şu anki durum: içinde bulunulan vakit, sonraki vakit ve zamanları. */
data class Durum(
    val bugun: LongArray,
    val simdikiIndex: Int,      // -1: imsaktan önce (dünün yatsısı)
    val sonrakiIndex: Int,      // 0..5
    val sonrakiZaman: Long,
    val oncekiZaman: Long
)

object Vakit {
    fun bugunIcin(ctx: android.content.Context, tarih: LocalDate = LocalDate.now()): LongArray {
        val p = Ayarlar(ctx)
        // İl adı yoksa ya da tanınmıyorsa koordinata en yakın il kullanılır
        val ilAd = if (Iller.liste.any { it.ad == p.il }) p.il else Iller.enYakin(p.enlem, p.boylam).ad
        val duz = p.duzeltmeler()
        // Diyanet il tablosu yalnız Türkiye içinde ve konum o ilin merkezine yakınsa kullanılır.
        // Yurt dışında (ör. Berlin → en yakın il Edirne) tablo kullanılırsa vakitler saatlerce kayar.
        val ilMerkez = Iller.liste.firstOrNull { it.ad == ilAd }
        val turkiyede = ilMerkez != null && p.enlem in 35.7..42.3 && p.boylam in 25.5..45.0 &&
            mesafeKm(p.enlem, p.boylam, ilMerkez.enlem, ilMerkez.boylam) < 250.0
        if (turkiyede) VakitTablo.bul(ctx, ilAd, tarih)?.let { tablo0 ->
            // Kullanıcının vakit düzeltmesi (dakika) tabloya da uygulanır
            val tablo = LongArray(6) { i -> tablo0[i] + duz.getOrElse(i) { 0 } * 60_000L }
            // İlçe: il merkezinin tablo saatlerine, ilçe ile merkez arasındaki hesap farkı eklenir
            val merkez = Iller.liste.firstOrNull { it.ad == ilAd }
            val merkezSecili = p.konumAdi.startsWith("Merkez") || p.konumAdi == ilAd
            if (merkez != null && !merkezSecili && (abs(p.enlem - merkez.enlem) > 0.05 || abs(p.boylam - merkez.boylam) > 0.05)) {
                val ilce = VakitHesap.hamDakika(tarih, p.enlem, p.boylam)
                val il = VakitHesap.hamDakika(tarih, merkez.enlem, merkez.boylam)
                return LongArray(6) { i -> tablo[i] + Math.round(ilce[i] - il[i]) * 60_000L }
            }
            return tablo
        }
        return VakitHesap.vakitler(tarih, p.enlem, p.boylam, ZoneId.systemDefault(), duz)
    }

    /** İki koordinat arası yaklaşık mesafe (km, haversine) */
    fun mesafeKm(e1: Double, b1: Double, e2: Double, b2: Double): Double {
        val r = 6371.0
        val de = Math.toRadians(e2 - e1); val db = Math.toRadians(b2 - b1)
        val a = Math.sin(de / 2).let { it * it } + Math.cos(Math.toRadians(e1)) * Math.cos(Math.toRadians(e2)) * Math.sin(db / 2).let { it * it }
        return 2 * r * Math.asin(Math.sqrt(a))
    }

    fun durum(ctx: android.content.Context, simdi: Long = System.currentTimeMillis()): Durum {
        val bugunTarih = java.time.Instant.ofEpochMilli(simdi).atZone(ZoneId.systemDefault()).toLocalDate()
        val bugun = bugunIcin(ctx, bugunTarih)
        var sonraki = bugun.indexOfFirst { it > simdi }
        return if (sonraki == -1) {
            val yarin = bugunIcin(ctx, bugunTarih.plusDays(1))
            Durum(bugun, 5, 0, yarin[0], bugun[5])
        } else if (sonraki == 0) {
            val dun = bugunIcin(ctx, bugunTarih.minusDays(1))
            Durum(bugun, -1, 0, bugun[0], dun[5])
        } else {
            Durum(bugun, sonraki - 1, sonraki, bugun[sonraki], bugun[sonraki - 1])
        }
    }
}


/** Diyanet'in il bazlı resmi vakit tablosu (assets/vakit_tablo.txt): il|yyyy-MM-dd|İmsak|Güneş|Öğle|İkindi|Akşam|Yatsı */
object VakitTablo {
    // Yalnız gereken ilin satırları tutulur: 80 ilin tamamını (32 bin satır) ayrıştırmak açılışı yavaşlatıyordu
    private val iller = HashMap<String, Map<String, Array<String>>>()

    /** Seçili ilin tablosunu arka planda önceden yükler (ilk ekranda ana iş parçacığı beklemesin) */
    fun onYukle(ctx: android.content.Context) {
        runCatching {
            val p = Ayarlar(ctx)
            val il = if (Iller.liste.any { it.ad == p.il }) p.il else Iller.enYakin(p.enlem, p.boylam).ad
            ilYukle(ctx.applicationContext, il)
        }
    }

    @Synchronized
    private fun ilYukle(ctx: android.content.Context, il: String): Map<String, Array<String>> {
        iller[il]?.let { return it }
        val m = HashMap<String, Array<String>>(800)
        val on = "$il|"
        ctx.assets.open("vakit_tablo.txt").bufferedReader(Charsets.UTF_8).useLines { satirlar ->
            satirlar.forEach { s ->
                if (s.startsWith(on)) {
                    val p = s.split('|')
                    if (p.size == 8) m[p[1]] = arrayOf(p[2], p[3], p[4], p[5], p[6], p[7])
                }
            }
        }
        iller[il] = m
        return m
    }

    /** Tabloda o il ve gün varsa 6 vaktin epoch milisaniye karşılığı, yoksa null. */
    fun bul(ctx: android.content.Context, il: String, tarih: LocalDate): LongArray? {
        if (il.isBlank()) return null
        val v = runCatching { ilYukle(ctx, il)[tarih.toString()] }.getOrNull() ?: return null
        // Tablo Türkiye saatiyle yazılıdır; telefonun saat dilimi farklı olsa da doğru ana çevrilir
        val zone = ZoneId.of("Europe/Istanbul")
        return LongArray(6) { i ->
            val (h, m) = v[i].split(':').map { it.toInt() }
            tarih.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        }
    }
}
