package com.serdar.ezanvakti

import android.content.Context

/**
 * "Hafız düzeltsin": ezberden okurken yanlış, atlanan ya da fazladan okunan kelimede takip durur, seçili hafız
 * önceki, hatalı ve sonraki kelimeyi okur, sonra takip sürer. Birkaç saniye devam edilmezse ardından gelen 2 kelime de okunur. Harf, hareke ve tecvid farkları okumayı durdurmaz, sonuçta gösterilir.
 * Karar kuralları burada, ekran ve ses akışı MainActivity'dedir.
 */
object KelimeDuzelt {
    /** Kelime durumu: hafız okudu, okuyan devam etti (hata da doğru da sayılmaz) */
    const val DUZELTILDI = 6
    /** Aynı kelimede en çok bu kadar durulur: tanıma hatası okuyanı bir kelimede tutmasın */
    const val EN_COK = 2
    /** Hafız okuduktan sonra bu kadar ses çıkmazsa sonraki kelimeler de okunur (ms) */
    const val BEKLEME = 4000L
    /** Devam edilemeyince okunan kelime sayısı */
    const val EK = 2

    /** Çalınacak kayıt parçaları: art arda kelimeler ayet ayet ayrılır → [ayet sırası, ayetteki ilk ve son kelime (1'den)] */
    fun parcalar(ilk: Int, son: Int, ayetIdx: IntArray, ayetBas: IntArray): List<IntArray> =
        (ilk..son).filter { it in ayetIdx.indices }.groupBy { ayetIdx[it] }.toSortedMap()
            .map { (a, l) -> intArrayOf(a, l.first() - ayetBas[a] + 1, l.last() - ayetBas[a] + 1) }

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ezber", Context.MODE_PRIVATE)
    fun acik(ctx: Context) = sp(ctx).getBoolean("hafizDuzelt", false)
    fun setAcik(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("hafizDuzelt", v).apply()

    /** İlk kelime hatasının sırası (yoksa -1): yanlış (2), atlanan (3), durakta bambaşka duyulan ya da öncesinde fazladan kelime olan */
    fun ilkHata(durum: IntArray, son: Int, fazla: Map<Int, String> = emptyMap(), durakHata: List<Boolean> = emptyList()): Int =
        (0 until son).firstOrNull { durum[it] == 2 || durum[it] == 3 || durakHata.getOrElse(it) { false } || (it > 0 && fazla.containsKey(it - 1)) } ?: -1

    /**
     * Tek başına "atlandı" görünen çok kısa kelime (min, lem, hüve) çoğu zaman komşusuna katılarak okunmuş ve duyulmamıştır:
     * hata değil "duyulmadı" (5) sayılır. sesler(x): kelimenin beklenen okunuşu.
     */
    fun kisaAtlama(durum: IntArray, son: Int, sesler: (Int) -> String?) {
        for (x in 0 until son) if (durum[x] == 3 && (x == 0 || durum[x - 1] == 1) && (x + 1 >= son || durum[x + 1] == 1) && (sesler(x)?.length ?: 99) <= 4) durum[x] = 5
    }

    /** Sonuç okunan yerle ilgisiz: kelimelerin yarısı bile tutmuyor */
    fun uymuyor(u: KuranHakem.UygulamaSonucu): Boolean =
        (0 until u.son).count { u.durum[it] == 1 && !u.durakHata.getOrElse(it) { false } } * 2 < u.son

    /** Okuma sürerken gelen ara sonuçta hata kesin mi: arkasından en az iki kelime daha okundu ve ilki doğru duyuldu */
    fun kesin(durum: IntArray, son: Int, x: Int): Boolean = x in 0 until son && x + 2 < son && durum[x + 1] == 1

    /** Ara sonuçta hata olası: art arda iki ara sonuçta aynı kelime çıkarsa durulur */
    fun olasi(durum: IntArray, son: Int, x: Int): Boolean = x in 0 until son && ((x + 1 < son && durum[x + 1] == 1) || x + 2 < son)

    /** Sonucun [bas, son) kelimeleri */
    fun dilim(u: KuranHakem.UygulamaSonucu, bas: Int, son: Int): KuranHakem.UygulamaSonucu {
        val b = bas.coerceIn(0, u.son); val s = son.coerceIn(b, u.son)
        if (b == 0 && s == u.son) return u
        return KuranHakem.UygulamaSonucu(s - b, u.durum.copyOfRange(b, s), u.notlar.subList(b, s), u.duyulan.copyOfRange(b, s), u.bitis,
            u.fazla.filterKeys { it >= b && it < s - 1 }.mapKeys { it.key - b },
            if (u.zamanlar.size >= s) u.zamanlar.subList(b, s) else emptyList(),
            if (u.durakHata.size >= s) u.durakHata.subList(b, s) else emptyList())
    }

    /** Duyulanın [bas, bit) saniyeleri arasındaki sesleri */
    fun sonrasi(d: Duyulan, bas: Float, bit: Float = Float.MAX_VALUE): String =
        d.yazi.filterIndexed { i, _ -> i < d.zaman.size && d.zaman[i] >= bas && d.zaman[i] < bit }

    /** Son eşleşen kelimenin parçasına karışmış, kelimenin arkasından gelen sesler (harf iskeleti); yoksa boş */
    fun kuyruk(beklenen: String, parca: String): String {
        val b = KuranHakem.iskelet(beklenen); val p = KuranHakem.iskelet(parca)
        if (b.isEmpty() || p.length < b.length + 3) return ""
        val izin = if (b.length >= 5) 2 else if (b.length >= 2) 1 else 0
        val en = (maxOf(1, b.length - izin)..minOf(p.length - 3, b.length + izin)).minByOrNull { KuranHakem.iskeletMesafe(b, p.substring(0, it)) } ?: return ""
        return if (KuranHakem.iskeletMesafe(b, p.substring(0, en)) <= izin) p.substring(en) else ""
    }

    /**
     * Okuyan sustu, son eşleşen kelimeden sonra duyulan sesler (kalan) sıradaki kelime değil: yanlış kelime okuyup durmuştur.
     * Sıradaki kelimenin yarım başlangıcı ve önceki kelimelerin tekrarı hata sayılmaz.
     */
    fun kalanHata(kalan: String, sonraki: String, oncekiler: List<String>): Boolean {
        val k = KuranHakem.iskelet(kalan); val s = KuranHakem.iskelet(sonraki)
        if (k.length < 3 || s.isEmpty()) return false
        if (KuranHakem.iskeletYakin(sonraki, kalan) || s.startsWith(k) || k.startsWith(s) || KuranHakem.iskeletMesafe(sonraki, kalan) < 2) return false
        if (s.length > k.length && KuranHakem.iskeletMesafe(kalan, s.substring(0, k.length)) <= 1) return false
        return oncekiler.none { KuranHakem.iskeletMesafe(it, kalan) <= 1 || KuranHakem.iskelet(it).startsWith(k) || KuranHakem.iskelet(it).endsWith(k) }
    }

    class Baslangic(val kayma: Int, val sonuc: KuranHakem.UygulamaSonucu)

    /**
     * Hafız okuduktan sonra okuyan aynı kelimeden, sonrakinden, hafızın bıraktığı yerden ya da biraz geriden (âyet başından)
     * başlayabilir. Verilen kaymalar içinden duyulana en iyi uyan seçilir; hiçbiri uymuyorsa imlecin yeri kalır.
     * coz(kayma): imleç + kayma kelimesinden başlayarak değerlendirme. beklenen(kayma, n): oradaki n kelimenin okunuşu.
     */
    fun baslangic(kaymalar: List<Int>, d: Duyulan, beklenen: (Int, Int) -> String, coz: (Int) -> KuranHakem.UygulamaSonucu?): Baslangic? {
        fun puan(u: KuranHakem.UygulamaSonucu): Int {
            val dogru = (0 until u.son).count { u.durum[it] == 1 && !u.durakHata.getOrElse(it) { false } }
            return dogru - 2 * (u.son - dogru) - 2 * u.fazla.size
        }
        // Benzer kelimelerde (lem yelid / ve lem yûled) puan eşitse beklenen okunuşu duyulana en yakın yer seçilir
        fun fark(b: Baslangic) = KuranHakem.sesMesafe(beklenen(b.kayma, b.sonuc.son), d.yazi)
        val sifir = coz(0)
        var en = sifir?.let { Baslangic(0, it) }
        var enPuan = maxOf(0, sifir?.let { puan(it) } ?: 0)   // hiçbiri uymuyorsa 0 kalır
        for (k in kaymalar) {
            if (k == 0) continue
            val u = coz(k) ?: continue
            if (u.son == 0) continue
            // İleriden başlama yalnız okuma doğrudan o kelimeyle açıldıysa kabul edilir: başta duyulan ses yanlış tekrar olabilir
            if (k > 0) {
                val t = u.zamanlar.firstOrNull()?.get(0) ?: continue
                if (KuranHakem.iskelet(sonrasi(d, -1f, t)).length >= 2) continue
            }
            val p = puan(u)
            val e = en
            if (p > enPuan || (p == enPuan && p > 0 && e != null && fark(Baslangic(k, u)) < fark(e))) { enPuan = p; en = Baslangic(k, u) }
        }
        return en
    }
}
