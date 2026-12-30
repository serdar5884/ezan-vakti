package com.serdar.ezanvakti

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * Sonuç ekranındaki tek bir hata ya da tecvid notu (hatalar ekranında bir kart).
 * dogru / okunan boşsa kart karşılaştırma kutusu göstermez; arapca = kutulardaki yazı Kur'an yazı tipiyle çizilir.
 */
class EzberHata(val grup: Int, val kelime: Int, val kelimeSon: Int, val tur: Tur, val baslik: String, val aciklama: String,
                val dogru: String = "", val okunan: String = "", val fazla: Boolean = false) {
    enum class Tur { YANLIS, ATLANAN, NOT }
}

/** Biten okumanın özeti: sayılar, çubuklar ve anlaşılır dille hatalar. Kur'an ezberi ve namaz duaları ortak kullanır. */
class EzberSonuc(val kelimeler: List<String>, val grup: IntArray, val grupNo: List<Int>, val durum: IntArray,
                 val hatalar: List<EzberHata>, val degerlendirilen: Int, val dogru: Int, val duyulmayan: Int, val hatasizGrup: Int,
                 val ezber: Int, val harf: Int, val tecvid: Int,
                 val yardim: Int = 0, val yardimGrup: Set<Int> = emptySet()) {   // hafızın okuyup düzelttiği kelime sayısı; ezber, harf, tecvid yüzdedir (-1 = ölçülmedi)
    val hatali get() = degerlendirilen - dogru
    val dogruluk get() = if (degerlendirilen > 0) dogru * 100 / degerlendirilen else 0
    val gercekHatalar get() = hatalar.filter { it.tur != EzberHata.Tur.NOT }
    val notlar get() = hatalar.filter { it.tur == EzberHata.Tur.NOT }
    /** Sonuna kadar okundu mu (duyulmayan kelime okunmuş sayılır, atlanan ayet sayılmaz) */
    val tamam get() = durum.none { it == 0 || it == 4 }
    fun grupKelimeleri(g: Int): IntRange = grup.indexOfFirst { it == g }..grup.indexOfLast { it == g }

    companion object {
        /** Söyleyişle ilgili notlar; kalanlar tecvid notudur */
        private val SOYLEYIS = setOf("letter", "vowel", "dropped", "added", "shadda")

        /**
         * durum: 1 doğru, 2 hatalı, 3 atlandı, 5 duyulmadı, 6 hafız düzeltti (hata olarak gösterilmez), 0 ve 4 okunmadı.
         * yardimli: okurken hafızın düzelttiği kelime (sonradan doğru okunmuş olabilir)
         * sayilan: kelime doğru hatırlandığı hâlde seçilen seviyede hata sayılan notları (yoksa null)
         * okunan: hatalı kelimede duyulanın ekrana yazılacak hâli
         */
        fun hesapla(kelimeler: List<String>, grup: IntArray, grupNo: List<Int>, durum: IntArray, modelli: Boolean,
                    notlar: (Int) -> List<OkumaNotu>, sayilan: (Int) -> List<OkumaNotu>?, fazla: (Int) -> String?, okunan: (Int) -> String?,
                    yardimli: (Int) -> Boolean = { false }): EzberSonuc {
            val h = ArrayList<EzberHata>(); val nt = ArrayList<EzberHata>()
            var deg = 0; var dogru = 0; var duyulmayan = 0; var hatirlanan = 0; var harfTemiz = 0; var tecvidTemiz = 0
            var w = 0
            while (w < kelimeler.size) {
                val g = grup[w]; val f = fazla(w)
                if (f != null && durum[w] in 1..3) h.add(EzberHata(g, w, w, EzberHata.Tur.YANLIS, "Fazladan okudunuz",
                    "İşaretli kelimeden sonra metinde olmayan bir şey duyuldu.", "Buraya eklenmez", f, true))
                when (durum[w]) {
                    3 -> {
                        // art arda atlanan kelimeler tek hata olarak gösterilir
                        var son = w
                        while (son + 1 < kelimeler.size && durum[son + 1] == 3 && grup[son + 1] == g && fazla(son) == null) son++
                        val n = son - w + 1; deg += n
                        val sonu = w > 0 && grup[w - 1] == g && (son + 1 == kelimeler.size || grup[son + 1] != g) && n > 1
                        val a = kelimeler.subList(w, son + 1)
                        h.add(EzberHata(g, w, son, EzberHata.Tur.ATLANAN,
                            if (sonu) "Sonunu okumadınız" else if (n == 1) "Kelimeyi atladınız" else "$n kelimeyi atladınız",
                            if (n == 1) "İşaretli kelime okunmadan geçildi." else "İşaretli kelimeler okunmadan geçildi.",
                            if (n <= 3) a.joinToString(" ") { sade(it) } else "", if (n <= 3) "Okunmadı" else ""))
                        w = son + 1; continue
                    }
                    1, 2 -> {
                        deg++
                        val s = if (durum[w] == 2) sayilan(w) else null
                        val hatirladi = durum[w] == 1 || s != null
                        if (durum[w] == 1 && f == null) dogru++
                        if (hatirladi) {
                            val l = notlar(w)
                            if (f == null) hatirlanan++
                            if (l.none { it.kural in SOYLEYIS }) harfTemiz++
                            if (l.none { it.kural !in SOYLEYIS }) tecvidTemiz++
                            if (s != null && s.isNotEmpty()) h.add(nottan(s, g, w, EzberHata.Tur.YANLIS))
                            val kalan = if (s == null) l else l.filter { it !in s }
                            if (kalan.isNotEmpty()) nt.add(nottan(kalan, g, w, EzberHata.Tur.NOT))
                        } else {
                            val o = okunan(w)
                            h.add(EzberHata(g, w, w, EzberHata.Tur.YANLIS, "Yanlış okudunuz",
                                "İşaretli kelimenin yerine başka bir şey duyuldu.", sade(kelimeler[w]), o ?: "Anlaşılamadı"))
                        }
                    }
                    5 -> duyulmayan++
                }
                w++
            }
            val okunanSoz = (kelimeler.indices).count { durum[it] == 1 || (durum[it] == 2 && sayilan(it) != null) }
            var temizGrup = 0
            for (g in grupNo.indices) {
                val l = kelimeler.indices.filter { grup[it] == g }
                if (l.isNotEmpty() && l.all { durum[it] == 1 && fazla(it) == null && !yardimli(it) }) temizGrup++
            }
            fun oran(a: Int, b: Int) = if (b > 0) a * 100 / b else -1
            return EzberSonuc(kelimeler, grup, grupNo, durum, h + nt, deg, dogru, duyulmayan, temizGrup,
                oran(hatirlanan, deg), if (modelli) oran(harfTemiz, okunanSoz) else -1, if (modelli) oran(tecvidTemiz, okunanSoz) else -1,
                kelimeler.indices.count { yardimli(it) }, kelimeler.indices.filter { yardimli(it) }.map { grup[it] }.toSet())
        }

        /** Vakıf işaretleri tek kelime gösterilirken yazılmaz */
        fun sade(k: String) = k.filter { it !in '\u06D6'..'\u06DC' && it != '\u0615' }

        private fun hareke(a: String) = when (a) { "üstün" -> "Üstün (e, a)"; "esre" -> "Esre (i)"; "ötre" -> "Ötre (u)"; else -> a }
        private fun buyuk(s: String) = s.replaceFirstChar { it.titlecase(java.util.Locale("tr")) }

        /** Kontrol notlarını başlık, sade açıklama ve karşılaştırmaya çevirir; ilk önemli not başlık olur, kalanlar açıklamaya eklenir */
        private fun nottan(l: List<OkumaNotu>, g: Int, w: Int, tur: EzberHata.Tur): EzberHata {
            val n = l.firstOrNull { it.agir } ?: l.first()
            val m = n.mesaj
            val ad = m.substringBefore(" yapılmadı").substringBefore(" kısa:").substringBefore(" uzun:").substringBefore(":")
                .replaceFirstChar { it.lowercase(java.util.Locale("tr")) }
            fun satir(b: String) = m.lineSequence().firstOrNull { it.startsWith(b) }?.substringAfter(": ") ?: ""
            var baslik: String; var acik: String; var d = ""; var o = ""
            when (n.kural) {
                "vowel" -> { baslik = "Hareke yanlış"; d = satir("Olması gereken"); o = satir("Senin okuduğun")
                    acik = "İşaretli kelimede $d yerine $o okundu."; d = hareke(d); o = hareke(o) }
                "letter" -> { baslik = "Harf yanlış"; d = satir("Olması gereken"); o = satir("Senin okuduğun"); acik = "İşaretli kelimede bir ses başka duyuldu." }
                "dropped" -> { baslik = "Harf okunmadı"; d = m.substringAfter(": "); o = "Okunmadı"; acik = "İşaretli kelimede bir ses duyulmadı." }
                "added" -> { baslik = "Fazladan ses"; d = "Buraya eklenmez"; o = m.substringAfter(": "); acik = "İşaretli kelimede fazladan bir ses duyuldu." }
                "shadda" -> { baslik = "Şedde okunmadı"; acik = "İşaretli kelimedeki şeddeli harf bastırılarak okunur."; d = "Şeddeli"; o = "Şeddesiz" }
                "madd" -> {
                    if ("yapılmadı" in m) { baslik = "Uzatmadınız"; acik = "İşaretli yerde ses uzatılmalıydı ($ad)."; d = "Uzatılır"; o = "Kısa okundu" }
                    else {
                        baslik = if (" uzun:" in m) "Fazla uzattınız" else "Az uzattınız"
                        acik = "İşaretli yerdeki uzatmanın süresi farklı ($ad)."
                        d = m.substringAfterLast(": ").substringBefore(" yerine"); o = m.substringAfter("yerine ").replace("medsiz", "Uzatılmadı")
                    }
                }
                "madd_added" -> { baslik = "Gereksiz uzatma"; acik = "İşaretli kelimede uzatılmayan bir ses uzatıldı." }
                "madd_uneven" -> { baslik = "Uzatmalar eşit değil"; acik = "Aynı tür uzatma her yerde aynı süre tutulur ($ad)." }
                "qalqalah" -> { baslik = "Kalkale belli değil"; acik = "İşaretli kelimede sâkin ${m.substringBefore(" harfinde")} harfi hafifçe titretilerek okunur (kalkale)." }
                "ikhfa" -> { baslik = "İhfa eksik"; acik = if ("kısa" in m) "Genizden gelen ses kısa kaldı (ihfa)." else "Nûn açık okundu; genizden, gizlenerek okunur (ihfa)." }
                "iqlab" -> { baslik = "İklab eksik"; acik = "Nûn, be harfinden önce genizden mîm gibi okunur (iklab)." }
                "ghunnah" -> { baslik = "Gunne kısa"; acik = "Şeddeli nûn ve mîmde ses genizden iki hareke tutulur (gunne)." }
                "idgham_ghunnah" -> { baslik = "İdğam eksik"; acik = "Nûn sonraki harfe genizden katılarak okunur (gunneli idğam)." }
                "idgham" -> { baslik = "İdğam eksik"; acik = "Nûn okunmaz, sonraki harfe katılır (idğam)." }
                else -> { baslik = "Okuma farkı"; acik = buyuk(m.replace("\n", ", ")) }
            }
            if (d.isEmpty() || o.isEmpty()) { d = ""; o = "" }
            val kalan = l.filter { it !== n }.map { it.mesaj.replace("\n", ", ") }.distinct()
            if (kalan.isNotEmpty()) acik += "\nAyrıca: " + kalan.joinToString(" · ")
            if (tur == EzberHata.Tur.NOT) acik += " Hata sayılmadı."
            return EzberHata(g, w, w, tur, baslik, acik, buyuk(d), buyuk(o))
        }
    }
}

/** Doluluk halkası (sonuç yüzdesi, kontrol ilerlemesi); ortasında istenirse yazı */
class EzberHalka(ctx: Context, private val renk: Int, private val iz: Int, private val kalinlik: Float,
                 private val yazi: String = "", yaziRenk: Int = 0, yaziTipi: Typeface? = null, private val zemin: Int = 0) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = kalinlik; strokeCap = Paint.Cap.ROUND }
    private val z = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zemin }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = yaziRenk; typeface = yaziTipi; textAlign = Paint.Align.CENTER }
    private val r = RectF()
    override fun onDraw(c: Canvas) {
        val cap = minOf(width, height).toFloat(); val cx = width / 2f; val cy = height / 2f
        if (zemin != 0) c.drawCircle(cx, cy, cap / 2, z)
        val pay = kalinlik / 2 + if (zemin != 0) kalinlik * 0.7f else 0f
        r.set(cx - cap / 2 + pay, cy - cap / 2 + pay, cx + cap / 2 - pay, cy + cap / 2 - pay)
        p.color = iz; c.drawArc(r, 0f, 360f, false, p)
        if (oran > 0f) { p.color = renk; c.drawArc(r, -90f, 360f * oran, false, p) }
        if (yazi.isNotEmpty()) {
            t.textSize = cap * 0.25f
            val en = cap - 2 * kalinlik - cap * 0.12f
            t.measureText(yazi).let { if (it > en) t.textSize *= en / it }
            c.drawText(yazi, cx, cy - (t.ascent() + t.descent()) / 2, t)
        }
    }
}

/** Kontrol ekranındaki ses dalgası: ilerledikçe soldan sağa renklenir */
class EzberDalga(ctx: Context, private val renk: Int, private val iz: Int) : View(ctx) {
    private val boy = intArrayOf(8, 14, 24, 34, 20, 12, 28, 40, 30, 16, 10, 22, 36, 26, 14, 32, 20, 12, 24, 34, 18, 10, 16, 8)
    var oran = 0f
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val adim = width / boy.size.toFloat(); val en = adim * 0.5f
        for (i in boy.indices) {
            val b = height * boy[i] / 42f
            p.color = if ((i + 1f) / boy.size <= oran + 0.001f) renk else iz
            c.drawRoundRect(i * adim + (adim - en) / 2, height / 2f - b / 2, i * adim + (adim + en) / 2, height / 2f + b / 2, en / 2, en / 2, p)
        }
    }
}

/** Ayet içinde hatalı kelimeyi yuvarlak köşeli açık zemin ve alt çizgiyle işaretler */
class EzberIsaret(private val renk: Int, private val r: Float) : android.text.style.ReplacementSpan() {
    private fun pay(p: Paint) = p.textSize * 0.16f
    override fun getSize(p: Paint, t: CharSequence, s: Int, e: Int, fm: Paint.FontMetricsInt?): Int {
        if (fm != null) p.getFontMetricsInt(fm)
        return (p.getRunAdvance(t, s, e, s, e, true, e) + 2 * pay(p)).toInt()
    }
    override fun draw(c: Canvas, t: CharSequence, s: Int, e: Int, x: Float, top: Int, y: Int, bottom: Int, p: Paint) {
        val en = p.getRunAdvance(t, s, e, s, e, true, e) + 2 * pay(p)
        val eski = p.color
        p.color = (renk and 0x00FFFFFF) or 0x26000000
        c.drawRoundRect(x, y - p.textSize * 0.95f, x + en, y + p.textSize * 0.42f, r, r, p)
        p.color = renk
        c.drawRoundRect(x + pay(p), y + p.textSize * 0.42f - r * 0.12f, x + en - pay(p), y + p.textSize * 0.42f + r * 0.2f, r * 0.16f, r * 0.16f, p)
        c.drawTextRun(t, s, e, s, e, x + pay(p), y.toFloat(), true, p)
        p.color = eski
    }
}
