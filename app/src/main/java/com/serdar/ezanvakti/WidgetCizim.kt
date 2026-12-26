package com.serdar.ezanvakti

import android.graphics.*
import kotlin.math.*

/**
 * Yeni widget'ların (Gökyüzü, Kandiller, … fotoğraflılar) çizimi. Her tasarım tek resme çizilir;
 * kalan süre resmin üstüne sistem sayacıyla konur (bkz. YeniWidgetlar.kt). Birim dp'dir, tuval ölçeklidir.
 */
object WidgetCizim {
    /** Çizimde kullanılan bilgiler */
    class Veri(
        val saat: Array<String>, val dk: IntArray, val simdi: Int,
        val sonraki: Int, val bulunulan: Int,
        val gun: Int, val ayYil: String, val gunAdi: String,
        val hicri: String, val hicriKisa: String, val il: String,
        /** Uygulama içi görünüm başka dildeyse çevrilmiş adlar; başka gün seçiliyse sıradaki vakit vurgulanmaz */
        val adlar: Array<String> = VakitHesap.ADLAR, val yonelmeYazi: String? = null, val vurgulu: Boolean = true
    ) {
        val ad get() = VakitHesap.ADLAR[sonraki]
        val yonelme get() = yonelmeYazi ?: VakitHesap.YONELME[sonraki]
        val sonraSaat get() = saat[sonraki]
        /** sıradakinden sonraki vakit: "Yatsı 19:15" */
        val ikinci get() = ((sonraki + 1) % 6).let { VakitHesap.ADLAR[it] + " " + saat[it] }
        val aksamOldu get() = bulunulan == 4 || bulunulan == 5
    }

    /** Sayacın yeri: x sol kenar (ya da orta), y yazı taban çizgisi, dp */
    class Sayac(val x: Float, val y: Float, val boy: Float, val renk: Int, val orta: Boolean = false,
                val golge: Boolean = false, val ince: Boolean = false, val acikZemin: Boolean = false)

    interface Kaynak { fun font(ad: String): Typeface; fun foto(ad: String): Bitmap }

    /** oranli: ana ekran resmi esnetirse biçimi bozulacak olan (yuvarlak kadran), esnetilmeden ortalanır */
    class Tasarim(val ad: String, val en: Float, val boy: Float, val enCokOran: Float, val oranli: Boolean = false, val ciz: Kalem.(Float, Float, Veri) -> Sayac)

    val GOKYUZU = Tasarim("Gökyüzü", 379f, 176f, 2f) { w, h, v -> gokyuzu(w, h, v) }
    val KANDILLER = Tasarim("Kandiller", 379f, 176f, 2f) { w, h, v -> kandiller(w, h, v) }
    val KEMER = Tasarim("Kemer", 183f, 194f, 1.2f) { w, h, v -> kemer(w, h, v) }
    val KADRAN = Tasarim("Kadran", 183f, 183f, 9f, oranli = true) { w, h, v -> kadran(w, h, v) }
    val TAKVIM = Tasarim("Takvim yaprağı", 183f, 284f, 1.35f) { w, h, v -> takvim(w, h, v) }
    val SAYDAM = Tasarim("Saydam", 183f, 146f, 9f) { w, h, v -> saydam(w, h, v) }
    val MINI = Tasarim("Mini", 183f, 84f, 1f) { w, h, v -> mini(w, h, v) }
    val CINI = Tasarim("Çini", 379f, 176f, 2f) { w, h, v -> cini(w, h, v) }
    val MINARELER = Tasarim("Işıklı minareler", 379f, 176f, 2f) { w, h, v -> minareler(w, h, v) }
    val HILAL = Tasarim("Hilal ve cami", 379f, 262f, 2f) { w, h, v -> hilalCami(w, h, v) }
    val KEMERLI = Tasarim("Kemerli hilal", 183f, 262f, 1.2f) { w, h, v -> kemerliHilal(w, h, v) }
    val KARTPOSTAL = Tasarim("Kartpostal", 183f, 262f, 1.6f) { w, h, v -> kartpostal(w, h, v) }
    val YARIM = Tasarim("Yarım fotoğraf", 379f, 176f, 2f) { w, h, v -> yarim(w, h, v) }
    val AKSAMGECE = Tasarim("Akşam ve gece", 183f, 183f, 2f) { w, h, v -> aksamGece(w, h, v) }
    val INCE = Tasarim("İnce şerit", 379f, 84f, 1.4f) { w, h, v -> ince(w, h, v) }
    val HEPSI = listOf(GOKYUZU, KANDILLER, KEMER, KADRAN, TAKVIM, SAYDAM, MINI, CINI, MINARELER, HILAL, KEMERLI, KARTPOSTAL, YARIM, AKSAMGECE, INCE)

    /** Kenarda gölge için bırakılan boşluk (dp) */
    const val PAY = 6f

    /** Çizim sonucu: resim ve sayacın resim içindeki yeri (px) */
    class Sonuc(val resim: Bitmap, val sayac: Yer)
    /** resimEn, resimBoy: resmin ekrandaki eni ve boyu (px); sayacın yeri bunlara oranla kurulur */
    class Yer(val x: Float, val y: Float, val boy: Float, val s: Sayac, val resimEn: Float, val resimBoy: Float)

    private class Olcu(val k: Float, val w: Float, val h: Float, val dx: Float, val dy: Float)
    private fun olcu(t: Tasarim, enPx: Int, boyPx: Int, yog: Float): Olcu {
        val aw = enPx / yog - 2 * PAY; val ah = boyPx / yog - 2 * PAY
        val k = min(aw / t.en, ah / t.boy).coerceAtLeast(0.3f)
        val w = aw / k
        // Biçimi bozulmasın diye boy sınırlanır, artan yer üstte ve altta boş kalır
        val h = min(ah / k, w * t.enCokOran * t.boy / t.en)
        return Olcu(k, w, h, PAY * yog, (boyPx - h * k * yog) / 2)
    }

    /** enPx x boyPx: widget'ın ekrandaki boyutu; olcek: resmin küçültme oranı (bellek için) */
    fun ciz(t: Tasarim, enPx: Int, boyPx: Int, yog: Float, v: Veri, kaynak: Kaynak, azami: Float = 900_000f): Sonuc {
        val kucult = min(1f, sqrt(azami / (enPx.toFloat() * boyPx)))
        val bmp = Bitmap.createBitmap((enPx * kucult).roundToInt().coerceAtLeast(1), (boyPx * kucult).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val o = olcu(t, enPx, boyPx, yog)
        val cv = Canvas(bmp)
        cv.scale(kucult, kucult); cv.translate(o.dx, o.dy); cv.scale(o.k * yog, o.k * yog)
        val s = t.ciz(Kalem(cv, kaynak), o.w, o.h, v)
        return Sonuc(bmp, Yer(o.dx + s.x * o.k * yog, o.dy + s.y * o.k * yog, s.boy * o.k * yog, s, enPx.toFloat(), boyPx.toFloat()))
    }

    // ------------------------------------------------------------------ yardımcılar
    private fun c(s: String, a: Float = 1f): Int = (Color.parseColor(s) and 0x00FFFFFF) or ((a * 255).roundToInt().coerceIn(0, 255) shl 24)

    class Kalem(val cv: Canvas, val kay: Kaynak) {
        fun boya(renk: String = "#000000", a: Float = 1f) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply { color = c(renk, a) }
        fun cizgi(renk: String, a: Float, kal: Float, kesik: FloatArray? = null) = boya(renk, a).apply {
            style = Paint.Style.STROKE; strokeWidth = kal; strokeCap = Paint.Cap.ROUND
            if (kesik != null) pathEffect = DashPathEffect(kesik, 0f)
        }
        fun bulanik(renk: String, a: Float, r: Float) = boya(renk, a).apply { maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL) }
        fun gecis(x0: Float, y0: Float, x1: Float, y1: Float, renk: IntArray, yer: FloatArray? = null) =
            boya().apply { shader = LinearGradient(x0, y0, x1, y1, renk, yer, Shader.TileMode.CLAMP) }
        fun nur(x: Float, y: Float, r: Float, renk: IntArray, yer: FloatArray? = null) =
            boya().apply { shader = RadialGradient(x, y, r, renk, yer, Shader.TileMode.CLAMP) }
        fun olc(t: String, f: String, s: Float) = boya().apply { typeface = kay.font(f); textSize = s; isSubpixelText = true }.measureText(t)

        /** Yazı. hiza: -1 sol, 0 orta, 1 sağ. enCok: sığmazsa yazı küçülür */
        fun yaz(t: String, x: Float, y: Float, f: String, s: Float, renk: String, a: Float = 1f, hiza: Int = -1, golge: Float = 0f, enCok: Float = 0f, ara: Float = 0f): Float {
            val p = boya(renk, a).apply {
                typeface = kay.font(f); textSize = s; isSubpixelText = true; isLinearText = true; letterSpacing = ara
                textAlign = when (hiza) { 0 -> Paint.Align.CENTER; 1 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
            }
            var g = p.measureText(t)
            if (enCok > 0 && g > enCok) { p.textSize = s * enCok / g; g = enCok }
            if (golge > 0) cv.drawText(t, x, y + 1f, Paint(p).apply { color = c("#000000", golge); maskFilter = BlurMaskFilter(2.4f, BlurMaskFilter.Blur.NORMAL) })
            cv.drawText(t, x, y, p)
            return g
        }
        fun kutuGolge(x: Float, y: Float, w: Float, h: Float, r: Float, a: Float = .28f) =
            cv.drawRoundRect(x, y + 2f, x + w, y + h + 2f, r, r, bulanik("#000000", a, 4f))
        fun kutu(w: Float, h: Float, r: Float) { kutuGolge(0f, 0f, w, h, r) }
        inline fun kirp(w: Float, h: Float, r: Float, x: Float = 0f, y: Float = 0f, ic: () -> Unit) {
            // Yumuşak kenar: köşeler clip yerine katman maskesiyle kesilir
            val n = cv.saveLayer(x, y, x + w, y + h, null)
            ic()
            maske(Path().apply { addRoundRect(x, y, x + w, y + h, r, r, Path.Direction.CW) }, x, y, x + w, y + h)
            cv.restoreToCount(n)
        }
        inline fun kirpYol(yol: Path, w: Float, h: Float, ic: () -> Unit) {
            val n = cv.saveLayer(0f, 0f, w, h, null)
            ic(); maske(yol, 0f, 0f, w, h)
            cv.restoreToCount(n)
        }
        fun maske(yol: Path, l: Float, t: Float, r: Float, b: Float) {
            val dis = Path().apply { addRect(l - 2, t - 2, r + 2, b + 2, Path.Direction.CW); fillType = Path.FillType.EVEN_ODD; addPath(yol) }
            cv.drawPath(dis, boya().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        }
        inline fun yerde(x: Float, y: Float, k: Float = 1f, aci: Float = 0f, ic: () -> Unit) {
            val n = cv.save(); cv.translate(x, y); if (aci != 0f) cv.rotate(aci); if (k != 1f) cv.scale(k, k); ic(); cv.restoreToCount(n)
        }
        /** Resmin ox ortalı, uy'den başlayan, g genişliğindeki parçasını kutuya doldurur (oran bozulmaz, resmin dışına taşmaz) */
        fun foto(ad: String, x: Float, y: Float, w: Float, h: Float, ox: Float, uy: Float, g: Float) {
            val b = kay.foto(ad); val bw = b.width.toFloat(); val bh = b.height.toFloat()
            var sw = min(g, bw); var sh = sw * h / w
            if (sh > bh) { sh = bh; sw = sh * w / h }
            val sx = (ox - sw / 2).coerceIn(0f, bw - sw); val sy = uy.coerceIn(0f, bh - sh)
            val m = Matrix().apply { setRectToRect(RectF(sx, sy, sx + sw, sy + sh), RectF(x, y, x + w, y + h), Matrix.ScaleToFit.FILL) }
            cv.save(); cv.clipRect(x, y, x + w, y + h); cv.drawBitmap(b, m, boya()); cv.restore()
        }
        fun perde(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, h: Float, renk: IntArray, yer: FloatArray? = null) =
            cv.drawRect(0f, 0f, w, h, gecis(x0, y0, x1, y1, renk, yer))
        /** Altı vakit yan yana: adlar y'de, saatler 17 dp altında */
        fun vakitler(w: Float, y: Float, v: Veri, ad: String = "#FFFFFF", saat: String = "#FFFFFF", vurgu: String = "#FFD98A", adA: Float = .8f) {
            val k = w / 6 * .965f; val x0 = (w - k * 6) / 2
            for (i in 0 until 6) {
                val x = x0 + k * (i + .5f); val a = v.vurgulu && i == v.sonraki
                yaz(v.adlar[i], x, y, if (a) KALIN else DUZ, 10.5f, if (a) vurgu else ad, if (a) 1f else adA, 0, enCok = k - 2)
                yaz(v.saat[i], x, y + 17, SAAT, 14f, if (a) vurgu else saat, 1f, 0)
            }
        }
    }

    const val DUZ = "jakarta"; const val KALIN = "jakarta_kalin"; const val SAAT = "saat"; const val SAAT_ORTA = "saat_orta"

    // ------------------------------------------------------------------ ortak şekiller
    private fun Kalem.cami(x: Float, y: Float, k: Float, p: Paint) = yerde(x, y, k) {
        fun kubbe(kx: Float, ky: Float, r: Float, alem: Boolean) {
            val u = .92f
            cv.drawPath(Path().apply {
                moveTo(kx - r, ky); cubicTo(kx - r, ky - r * u * .75f, kx - r * .45f, ky - r * u, kx, ky - r * u * 1.08f)
                cubicTo(kx + r * .45f, ky - r * u, kx + r, ky - r * u * .75f, kx + r, ky); close()
            }, p)
            if (alem) { cv.drawRect(kx - .5f, ky - r * u * 1.08f - r * .28f, kx + .5f, ky - r * u, p); cv.drawCircle(kx, ky - r * u * 1.08f - r * .2f, max(.9f, r * .05f), p) }
        }
        for ((mx, h) in listOf(-46f to 74f, 46f to 74f, -33f to 60f, 33f to 60f)) {
            val g = 3.2f
            cv.drawRect(mx - g / 2, -h * .8f, mx + g / 2, 0f, p)
            cv.drawRect(mx - g * .95f, -h * .58f, mx + g * .95f, -h * .55f, p); cv.drawRect(mx - g * .95f, -h * .8f, mx + g * .95f, -h * .775f, p)
            cv.drawPath(Path().apply { moveTo(mx - g * .6f, -h * .8f); lineTo(mx, -h); lineTo(mx + g * .6f, -h * .8f); close() }, p)
        }
        cv.drawRect(-34f, -18f, 34f, 0f, p); cv.drawRect(-19f, -28f, 19f, 0f, p)
        kubbe(0f, -27f, 19f, true)
        for (s in floatArrayOf(-24f, 24f)) kubbe(s, -17f, 9.5f, true)
        for (s in floatArrayOf(-13f, 13f)) kubbe(s, -26f, 5f, false)
    }

    private fun Kalem.hilalSekli(x: Float, y: Float, r: Float, p: Paint) {
        val dis = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        val ic = Path().apply { addCircle(x - r * .42f, y - r * .22f, r * .86f, Path.Direction.CW) }
        cv.drawPath(Path().apply { op(dis, ic, Path.Op.DIFFERENCE) }, p)
    }

    private fun Kalem.kandil(x: Float, uz: Float, yanik: Boolean, k: Float, renk: String? = null) {
        val alt = renk ?: if (yanik) "#E9C46A" else "#B79A56"
        cv.drawLine(x, 0f, x, uz, cizgi(alt, if (yanik) .9f else .6f, .9f))
        yerde(x, uz, k) {
            if (yanik) cv.drawCircle(0f, 21f, 46f, nur(0f, 21f, 46f, intArrayOf(c("#FFD97A", .75f), c("#FFC24D", .28f), c("#FFC24D", 0f)), floatArrayOf(0f, .4f, 1f)))
            val m = boya(alt)
            cv.drawCircle(0f, 2f, 2.2f, cizgi(alt, 1f, 1.1f))
            cv.drawPath(Path().apply { moveTo(-8f, 12f); cubicTo(-7f, 7f, -2f, 7f, 0f, 3.5f); cubicTo(2f, 7f, 7f, 7f, 8f, 12f); close() }, m)
            cv.drawRoundRect(-10f, 11.5f, 10f, 14.1f, 1.2f, 1.2f, m)
            val govde = Path().apply { moveTo(-8.5f, 14f); lineTo(-11.5f, 24f); lineTo(-7f, 34f); lineTo(7f, 34f); lineTo(11.5f, 24f); lineTo(8.5f, 14f); close() }
            cv.drawPath(govde, gecis(0f, 14f, 0f, 34f, if (yanik) intArrayOf(c("#FFF6CF"), c("#FFC95C")) else intArrayOf(c("#FFFFFF", .2f), c("#FFFFFF", .07f))))
            if (yanik) {
                cv.drawPath(Path().apply { moveTo(0f, 17f); cubicTo(4f, 23f, 4.5f, 26f, 0f, 30f); cubicTo(-4.5f, 26f, -4f, 23f, 0f, 17f) }, boya("#FF9A2E", .9f))
                cv.drawCircle(0f, 26.6f, 1.7f, boya("#FFF7DA"))
            }
            cv.drawPath(govde, cizgi(alt, 1f, 1.2f))
            for (dx in floatArrayOf(-3.4f, 3.4f)) { cv.drawLine(dx * .95f, 14f, dx * 1.35f, 24f, cizgi(alt, .8f, .8f)); cv.drawLine(dx * 1.35f, 24f, dx * .85f, 34f, cizgi(alt, .8f, .8f)) }
            cv.drawRoundRect(-8.5f, 33.6f, 8.5f, 36f, 1.1f, 1.1f, m)
            cv.drawPath(Path().apply { moveTo(-5f, 36f); lineTo(5f, 36f); lineTo(0f, 42f); close() }, m); cv.drawCircle(0f, 43.6f, 1.3f, m)
        }
    }

    private fun kemerYolu(x: Float, y: Float, w: Float, h: Float, t: Float) = Path().apply {
        val o = x + w / 2; val r = 9f
        moveTo(x, y + h - r); lineTo(x, y + t); cubicTo(x, y + t * .42f, x + w * .27f, y + t * .3f, o, y)
        cubicTo(x + w * .73f, y + t * .3f, x + w, y + t * .42f, x + w, y + t); lineTo(x + w, y + h - r)
        quadTo(x + w, y + h, x + w - r, y + h); lineTo(x + r, y + h); quadTo(x, y + h, x, y + h - r); close()
    }

    // ------------------------------------------------------------------ 1 Gökyüzü
    /** Gökyüzü renkleri: 0 imsak, 1 sabah, 2 öğle, 3 ikindi, 4 akşam, 5 gece. Son iki renk: tepe ve yer. */
    private val GOK = arrayOf(
        arrayOf("#1E2A5E", "#5B5A94", "#D98A8A", "#FFD0A0", "#5A4A78", "#231F47"),
        arrayOf("#1F62B0", "#3F8AD2", "#7DB7E6", "#E3EEF0", "#5F93A8", "#173A4C"),
        arrayOf("#1C5CAB", "#3A84D0", "#74B1E4", "#CFE5F1", "#5388A6", "#15374B"),
        arrayOf("#2F4C86", "#7E6FA0", "#E58F72", "#FBC98A", "#6A4766", "#2A2145"),
        arrayOf("#1B1F4F", "#4A3A78", "#A8577F", "#F0936B", "#3F2B58", "#1B1538"),
        arrayOf("#070C28", "#101A46", "#1E2C66", "#36458A", "#1A2350", "#080B24"))

    private fun Kalem.gokyuzu(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 26f)
        val r = GOK[v.bulunulan.coerceIn(0, 5)]; val gunduz = v.bulunulan in 1..3
        val uf = h - 54; val o = w / 2; val rx = (w - 56) / 2; val ry = uf - 24
        kirp(w, h, 26f) {
            cv.drawRect(0f, 0f, w, h, gecis(0f, 0f, 0f, uf, IntArray(4) { c(r[it]) }, floatArrayOf(0f, .42f, .78f, 1f)))
            // Gündüz güneşten akşama güneş, gece akşamdan güneşe hilal aynı yay üzerinde yürür
            fun oran(dk: Int): Float { val b = if (gunduz) v.dk[1] else v.dk[4]; val s = if (gunduz) v.dk[4] else v.dk[1]
                return (Math.floorMod(dk - b, 1440).toFloat() / Math.floorMod(s - b, 1440).coerceAtLeast(1)).coerceIn(0f, 1f) }
            fun nokta(f: Float) = (o - rx * cos(PI * f).toFloat()) to (uf - ry * sin(PI * f).toFloat())
            val f = oran(v.simdi); val (sx, sy) = nokta(f)
            val rast = java.util.Random(7)
            if (gunduz) {
                cv.drawCircle(sx, sy, 95f, nur(sx, sy, 95f, intArrayOf(c("#FFE9B0", .75f), c("#FFD58A", .25f), c("#FFD58A", 0f)), floatArrayOf(0f, .45f, 1f)))
            } else {
                val cok = if (v.bulunulan == 5) 1f else .5f
                for (i in 0 until 46) cv.drawCircle(rast.nextFloat() * w, rast.nextFloat() * uf * .8f, .4f + rast.nextFloat() * .7f, boya("#FFFFFF", (.25f + rast.nextFloat() * .65f) * cok))
                cv.drawCircle(sx, sy, 60f, nur(sx, sy, 60f, intArrayOf(c("#FFF3CF", .35f), c("#FFF3CF", 0f))))
            }
            if (v.bulunulan != 5) for (yy in floatArrayOf(.33f, .54f, .72f)) for (i in 0 until 4) {
                val x = -20 + rast.nextFloat() * (w - 20); val g = 60 + rast.nextFloat() * 70; val y = uf * yy + rast.nextFloat() * 12 - 6
                cv.drawRoundRect(x, y, x + g, y + 3.2f, 1.6f, 1.6f, bulanik("#FFFFFF", .15f, 1.6f))
            }
            val yay = RectF(o - rx, uf - ry, o + rx, uf + ry)
            cv.drawArc(yay, 180f, 180f, false, cizgi("#FFFFFF", .55f, 1.3f, floatArrayOf(1.2f, 5f)))
            cv.drawArc(yay, 180f, 180f * f, false, cizgi(if (gunduz) "#FFE7A8" else "#E6E9FF", if (gunduz) .95f else .7f, 2f))
            for (i in if (gunduz) intArrayOf(2, 3) else intArrayOf(5, 0)) { val (x, y) = nokta(oran(v.dk[i])); cv.drawCircle(x, y, 3.4f, boya("#FFF3D0")) }
            if (gunduz) { cv.drawCircle(sx, sy, 12f, bulanik("#FFF1BE", .45f, 4f)); cv.drawCircle(sx, sy, 9f, nur(sx - 2, sy - 2, 11f, intArrayOf(c("#FFFBE6"), c("#FFD873")))) }
            else hilalSekli(sx, sy, 10f, boya("#FFF3CF"))
            cv.drawPath(Path().apply { moveTo(0f, uf - 4); cubicTo(w * .185f, uf - 18, w * .317f, uf + 2, w * .5f, uf - 5); cubicTo(w * .66f, uf - 12, w * .844f, uf, w, uf - 14); lineTo(w, h); lineTo(0f, h); close() }, boya(r[4], .75f))
            val yer = boya(r[5]); cami(w - 72, uf + 3, .78f, yer)
            cv.drawPath(Path().apply { moveTo(0f, uf + 4); cubicTo(w * .237f, uf - 4, w * .528f, uf + 7, w, uf - 1); lineTo(w, h); lineTo(0f, h); close() }, yer)
            yaz(v.yonelme, o, uf - 63, KALIN, 14f, "#FFFFFF", .97f, 0, .35f)
            vakitler(w, h - 30, v, adA = .75f)
        }
        return Sayac(o, uf - 16, 46f, Color.WHITE, orta = true, golge = true)
    }

    // ------------------------------------------------------------------ 2 Kandiller
    private fun Kalem.kandiller(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 26f); val ek = (h - 176).coerceAtLeast(0f)
        var x0 = 20f
        kirp(w, h, 26f) {
            cv.drawRect(0f, 0f, w, h, gecis(0f, 0f, 0f, h, intArrayOf(c("#07291F"), c("#0E4535"), c("#14604A"))))
            val uz = floatArrayOf(18f, 30f, 14f, 26f, 20f, 32f); val k = (w - 20) / 6
            for (i in 0 until 6) kandil(10 + k * (i + .5f), uz[i] + ek * .55f, i == v.sonraki, 1.08f)
            for (i in 0 until 6) {
                val x = 10 + k * (i + .5f); val a = i == v.sonraki
                yaz(VakitHesap.ADLAR[i], x, h - 78, if (a) KALIN else DUZ, 10.5f, if (a) "#FFDF93" else "#FFFFFF", if (a) 1f else .75f, 0)
                yaz(v.saat[i], x, h - 61, SAAT, 14f, if (a) "#FFDF93" else "#FFFFFF", 1f, 0)
            }
            cv.drawLine(20f, h - 49, w - 20, h - 49, cizgi("#E9C46A", .35f, .8f))
            x0 += yaz(v.yonelme + " kalan", 20f, h - 17, DUZ, 13f, "#FFDF93") + 9
            yaz(v.il, w - 20, h - 29, DUZ, 11.5f, "#FFFFFF", .85f, 1, enCok = 120f); yaz(v.hicri, w - 20, h - 14, DUZ, 11.5f, "#FFFFFF", .85f, 1, enCok = 128f)
        }
        return Sayac(x0, h - 15, 32f, Color.WHITE)
    }

    // ------------------------------------------------------------------ 3 Kemer
    private fun Kalem.kemer(w: Float, h: Float, v: Veri): Sayac {
        val m = 14f; val g = w - 2 * m; val o = w / 2
        cv.save(); cv.translate(0f, 2f); cv.drawPath(kemerYolu(m, 0f, g, h, 86f), bulanik("#000000", .3f, 4f)); cv.restore()
        cv.drawPath(kemerYolu(m, 0f, g, h, 86f), gecis(0f, 0f, 0f, h, intArrayOf(c("#9C6E49"), c("#6E472B"))))
        cv.drawPath(kemerYolu(m + 4, 6f, g - 8, h - 10, 82f), cizgi("#EBCB92", .95f, 1.2f))
        val ic = kemerYolu(m + 11, 17f, g - 22, h - 28, 76f)
        cv.drawPath(ic, gecis(0f, 17f, 0f, h, intArrayOf(c("#FFFBF3"), c("#F6E8D3"))))
        kirpYol(ic, w, h) { cv.translate(0f, 17f); kandil(o, 10f, true, .86f, "#A8713A"); cv.translate(0f, -17f) }
        cv.drawPath(ic, cizgi("#EBCB92", 1f, 1f))
        yaz(v.yonelme, o, h - 106, "cormorant_kalin", 22f, "#8B5E3C", 1f, 0)
        for (s in floatArrayOf(-1f, 1f)) cv.drawLine(o + s * 30, h - 51, o + s * 6, h - 51, cizgi("#C9A06B", 1f, 1f))
        yerde(o, h - 51, aci = 45f) { cv.drawRect(-2.4f, -2.4f, 2.4f, 2.4f, boya("#C9A06B")) }
        yaz(v.ad + " " + v.sonraSaat, o, h - 32, SAAT_ORTA, 14f, "#6E472B", 1f, 0); yaz(v.ikinci, o, h - 15.5f, "saat_duz", 11.5f, "#8A6E58", 1f, 0)
        return Sayac(o, h - 63, 42f, Color.parseColor("#2E2219"), orta = true, acikZemin = true)
    }

    // ------------------------------------------------------------------ 4 Kadran
    private fun Kalem.kadran(w: Float, h: Float, v: Veri): Sayac {
        val o = w / 2; val oy = h / 2; val r = min(w, h) / 2 - 2
        fun aci(dk: Int) = (dk / 1440f * 360 + 90) % 360   // öğle (12) üstte
        cv.drawCircle(o, oy + 2, r, bulanik("#000000", .32f, 4f))
        cv.drawCircle(o, oy, r, nur(o, oy - 20, r * 1.3f, intArrayOf(c("#24345F"), c("#0E1734"))))
        cv.drawCircle(o, oy, r - 1, cizgi("#F2C94C", .9f, 1.6f))
        val q = r - 15; val kt = RectF(o - q, oy - q, o + q, oy + q)
        val renk = arrayOf("#8E7CC3", "#8CC9F0", "#FFD25E", "#FF9F45", "#E8627C", "#5468B5")
        for (i in 0 until 6) {
            val a0 = aci(v.dk[i]); val gen = ((aci(v.dk[(i + 1) % 6]) - a0) % 360 + 360) % 360; val a = i == v.bulunulan
            cv.drawArc(kt, a0 + 1.4f, (gen - 2.8f).coerceAtLeast(1f), false, cizgi(renk[i], if (a) 1f else .6f, if (a) 15f else 11f).apply { strokeCap = Paint.Cap.BUTT })
        }
        for (s in 0 until 24) {
            val a = Math.toRadians(aci(s * 60).toDouble()); val b = s % 6 == 0; val r1 = q - 11; val r2 = r1 - if (b) 5f else 2.5f
            cv.drawLine(o + r1 * cos(a).toFloat(), oy + r1 * sin(a).toFloat(), o + r2 * cos(a).toFloat(), oy + r2 * sin(a).toFloat(), cizgi("#FFFFFF", if (b) .8f else .35f, 1.1f))
        }
        for ((s, t) in listOf(12 to "12", 18 to "18", 0 to "00", 6 to "06")) {
            val a = Math.toRadians(aci(s * 60).toDouble()); val u = q - 24
            yaz(t, o + u * cos(a).toFloat(), oy + u * sin(a).toFloat() + 3.6f, SAAT_ORTA, 10f, "#FFFFFF", .7f, 0)
        }
        yerde(o, oy, aci = aci(v.simdi)) {
            val ok = Path().apply { moveTo(q + 11, 0f); lineTo(q - 15, -5.5f); lineTo(q - 15, 5.5f); close() }
            cv.drawPath(ok, bulanik("#000000", .4f, 2f)); cv.drawPath(ok, boya("#FFFFFF"))
        }
        yaz(v.yonelme, o, oy - 17, KALIN, 12.5f, "#F2C94C", 1f, 0); yaz(v.sonraSaat, o, oy + 35, SAAT_ORTA, 13f, "#FFFFFF", .85f, 0)
        return Sayac(o, oy + 18, 34f, Color.WHITE, orta = true)
    }

    // ------------------------------------------------------------------ 5 Takvim yaprağı
    private fun Kalem.takvim(w: Float, h: Float, v: Veri): Sayac {
        val ust = 4f; val o = w / 2; val b = h - 4
        for ((d, r) in listOf(6f to "#E3DACA", 3f to "#EFE8DB")) cv.drawRoundRect(4 + d * .3f, d + 4, w - 4 - d * .3f, b + d - 2, 10f, 10f, boya(r))
        kutuGolge(4f, ust, w - 8, b - ust - 4, 12f, .3f)
        kirp(w - 8, b - ust - 4, 12f, 4f, ust) {
            cv.drawRect(0f, 0f, w, h, gecis(0f, 0f, 0f, h, intArrayOf(c("#FFFDF8"), c("#FBF5E9"))))
            cv.drawRect(0f, 0f, w, 38f, gecis(0f, 0f, 0f, 38f, intArrayOf(c("#C23B33"), c("#A62A26"))))
        }
        for (x in floatArrayOf(34f, w - 34)) { cv.drawCircle(x, 13f, 4.2f, boya("#5E1512")); cv.drawRoundRect(x - 1.7f, -4f, x + 1.7f, 12f, 1.7f, 1.7f, gecis(x - 2, 0f, x + 2, 0f, intArrayOf(c("#F4F4F4"), c("#9A9A9A")))) }
        yaz(v.ayYil, o, 31f, KALIN, 11.5f, "#FFFFFF", 1f, 0, ara = .09f)
        yaz(v.gun.toString(), o, 87f, "playfair_kalin", 53f, "#B4302B", 1f, 0)
        yaz(v.gunAdi, o, 105f, KALIN, 14f, "#2B2420", 1f, 0); yaz(v.hicri, o, 121f, DUZ, 11.5f, "#7D705E", 1f, 0, enCok = w - 36)
        val kesik = floatArrayOf(2.5f, 3f)
        cv.drawLine(18f, 130f, w - 18, 130f, cizgi("#C9BBA3", 1f, 1.1f, kesik))
        val adim = (h - 178) / 6; var y = 134f
        for (i in 0 until 6) {
            val a = i == v.sonraki; val t = y + adim / 2 + 4.6f
            if (a) cv.drawRoundRect(13f, y + adim / 2 - 8.8f, w - 13, y + adim / 2 + 8.8f, 6f, 6f, boya("#B4302B"))
            yaz(VakitHesap.ADLAR[i], 21f, t, if (a) KALIN else DUZ, 12f, if (a) "#FFFFFF" else "#4A4038"); yaz(v.saat[i], w - 21, t, SAAT, 13f, if (a) "#FFFFFF" else "#2B2420", 1f, 1); y += adim
        }
        cv.drawLine(18f, h - 42, w - 18, h - 42, cizgi("#C9BBA3", 1f, 1.1f, kesik))
        val g = olc(v.yonelme, DUZ, 12f); val x = o - (g + 7 + 42) / 2
        yaz(v.yonelme, x, h - 18, DUZ, 12f, "#7D705E")
        return Sayac(x + g + 7, h - 17, 22f, Color.parseColor("#B4302B"), acikZemin = true)
    }

    // ------------------------------------------------------------------ 6 Saydam
    private fun Kalem.saydam(w: Float, h: Float, v: Veri): Sayac {
        val o = w / 2; val u = (h - 146) / 2
        yaz(v.yonelme, o, u + 31, "great_vibes", 28f, "#FFFFFF", 1f, 0, .5f)
        cv.drawLine(o - 44, u + 116, o + 44, u + 116, cizgi("#000000", .3f, 1.6f).apply { maskFilter = BlurMaskFilter(1.5f, BlurMaskFilter.Blur.NORMAL) })
        cv.drawLine(o - 44, u + 115, o + 44, u + 115, cizgi("#FFFFFF", .8f, .9f))
        yaz(v.ad + " " + v.sonraSaat + " · " + v.ikinci, o, u + 133, SAAT_ORTA, 12.2f, "#FFFFFF", 1f, 0, .55f, enCok = w - 8)
        return Sayac(o, u + 103, 66f, Color.WHITE, orta = true, golge = true, ince = true)
    }

    // ------------------------------------------------------------------ 7 Mini
    private fun Kalem.mini(w: Float, h: Float, v: Veri): Sayac {
        kutuGolge(0f, 0f, w, h, h / 2); cv.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, boya("#FFFFFF"))
        val m = h / 2; val r = m - 7
        // Sıradaki vaktin resmi: güneş ve akşam ufukta güneş, öğle ve ikindi gökte güneş, yatsı ve imsak hilal
        kirpYol(Path().apply { addCircle(m, m, r, Path.Direction.CW) }, w, h) {
            when (v.sonraki) {
                1, 4 -> {
                    cv.drawRect(0f, 0f, h, h, gecis(0f, 7f, 0f, h - 7, intArrayOf(c("#FFB65C"), c("#E8627C"))))
                    cv.drawCircle(m, m + 9, 13f, boya("#FFF1C9")); cv.drawRect(0f, m + 11, h, h, boya("#8C3B63"))
                    for (i in 0 until 3) cv.drawRoundRect(m - 13 + i * 3, m + 14 + i * 4.5f, m + 13 - i * 3, m + 15.8f + i * 4.5f, .9f, .9f, boya("#FFF1C9", .75f - .18f * i))
                }
                2, 3 -> {
                    cv.drawRect(0f, 0f, h, h, gecis(0f, 7f, 0f, h - 7, if (v.sonraki == 2) intArrayOf(c("#3F8FE0"), c("#A6D5F6")) else intArrayOf(c("#5C9BD6"), c("#FFDDA6"))))
                    cv.drawCircle(m, m, 24f, nur(m, m, 24f, intArrayOf(c("#FFF2B8", .8f), c("#FFF2B8", 0f)))); cv.drawCircle(m, m, 12f, boya("#FFDE73"))
                    cv.drawRoundRect(m - 26, m + 13, m + 6, m + 20, 3.5f, 3.5f, boya("#FFFFFF", .9f)); cv.drawRoundRect(m - 16, m + 8, m - 2, m + 20, 6f, 6f, boya("#FFFFFF", .9f))
                }
                else -> {
                    cv.drawRect(0f, 0f, h, h, gecis(0f, 7f, 0f, h - 7, intArrayOf(c("#121A48"), c(if (v.sonraki == 0) "#6A5A9C" else "#34418C"))))
                    hilalSekli(m + 1, m, 14f, boya("#FFE9A8"))
                    for ((x, y) in listOf(-17f to -10f, -12f to 13f, 18f to -15f, -20f to 3f)) cv.drawCircle(m + x, m + y, 1.1f, boya("#FFFFFF", .9f))
                }
            }
        }
        yaz(v.yonelme, h + 5, m - 13, KALIN, 13f, "#1F6F5C")
        return Sayac(h + 4, m + 21, 34f, Color.parseColor("#1C1F1E"), acikZemin = true)
    }

    // ------------------------------------------------------------------ 8 Çini
    private fun Kalem.cini(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 22f); val ek = (h - 176) / 2
        kirp(w, h, 22f) {
            cv.drawColor(c("#12858C"))
            val s = w / 11; val r = s / 2; val say = (h / s).toInt() + 2; val y0 = (h - (say - 1) * s) / 2
            val yildiz = Path().apply {
                for (i in 0 until 16) { val a = PI / 8 * i; val u = if (i % 2 == 0) r else r * .7654f; val x = (u * cos(a)).toFloat(); val y = (u * sin(a)).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
                close()
            }
            val zemin = boya("#FBFAF4"); val lacivert = cizgi("#1B3F8F", 1f, 1.6f); val mavi = boya("#1F4FA8"); val firuze = boya("#17949B"); val al = boya("#C8372D")
            for (j in 0 until say) for (i in -1..12) {
                val x = s * i + (w - 10 * s) / 2; val y = y0 + j * s
                yerde(x, y) {
                    cv.drawPath(yildiz, zemin); cv.drawPath(yildiz, lacivert)
                    for (k in 0 until 8) { cv.drawOval(3.2f, -1.9f, 10.6f, 1.9f, if (k % 2 == 0) mavi else firuze); cv.rotate(45f) }
                    cv.drawCircle(0f, 0f, 3.1f, al)
                }
                yerde(x + s / 2, y + s / 2) { for (k in 0 until 4) { cv.drawOval(1.8f, -2.1f, 8.6f, 2.1f, zemin); cv.rotate(90f) }; cv.drawCircle(0f, 0f, 2.1f, al) }
            }
            fun pano(e: Float) = Path().apply {
                val a = 27 - e; val b = 18 - e; val d = w - 27 + e; val g = h - 18 + e; val u = 16f
                moveTo(a + u, b); lineTo(d - u, b); cubicTo(d - u, b + 10, d - 8, b + u, d, b + u + 2); lineTo(d, g - u - 2); cubicTo(d - 8, g - u, d - u, g - 10, d - u, g)
                lineTo(a + u, g); cubicTo(a + u, g - 10, a + 8, g - u, a, g - u - 2); lineTo(a, b + u + 2); cubicTo(a + 8, b + u, a + u, b + 10, a + u, b); close()
            }
            cv.drawPath(pano(4f), boya("#1B3F8F")); cv.drawPath(pano(1.6f), al); cv.drawPath(pano(0f), boya("#FDFCF7"))
            yaz(v.yonelme, 46f, 55 + ek, "playfair_kalin", 17f, "#C8372D")
            yaz(v.il, 46f, 121 + ek, KALIN, 11.5f, "#0F747A", enCok = 106f); yaz(v.hicri, 46f, 136 + ek, DUZ, 11f, "#4C5A78", enCok = 106f)
            cv.drawLine(159f, 38f, 159f, h - 38, cizgi("#1B3F8F", .25f, 1f))
            val adim = (h - 64) / 6; val x0 = 172f; val x1 = w - 46
            for (i in 0 until 6) {
                val a = i == v.sonraki; val oy = 32 + adim * (i + .5f)
                if (a) cv.drawRoundRect(x0 - 7, oy - 9.2f, x1 + 7, oy + 9.2f, 9.2f, 9.2f, boya("#1B3F8F"))
                yaz(VakitHesap.ADLAR[i], x0 + 2, oy + 4.4f, if (a) KALIN else DUZ, 12f, if (a) "#FFFFFF" else "#33415F"); yaz(v.saat[i], x1 - 2, oy + 4.7f, SAAT, 13.5f, if (a) "#FFFFFF" else "#1B3F8F", 1f, 1)
            }
        }
        return Sayac(45f, 99 + ek, 45f, Color.parseColor("#1B3F8F"), acikZemin = true)
    }

    // ------------------------------------------------------------------ fotoğraflılar
    private fun Kalem.minareler(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 26f)
        kirp(w, h, 26f) {
            foto("gece", 0f, 0f, w, h, 438f, 10f, 842f)
            perde(0f, 0f, w * .42f, 0f, w, h, intArrayOf(c("#070E36", .5f), c("#070E36", 0f)))
            perde(0f, h - 84, 0f, h, w, h, intArrayOf(c("#060A22", 0f), c("#060A22", .72f), c("#060A22", .9f)), floatArrayOf(0f, .5f, 1f))
            yaz(v.yonelme, 21f, 40f, KALIN, 14f, "#FFC65A", 1f, -1, .4f); vakitler(w, h - 29, v)
        }
        return Sayac(19f, 86f, 46f, Color.WHITE, golge = true)
    }

    private fun Kalem.hilalCami(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 26f)
        kirp(w, h, 26f) {
            foto("on", 0f, 0f, w, h, 512f, 126f, 1012f)
            perde(0f, 0f, 0f, 90f, w, h, intArrayOf(c("#3B3F78", .5f), c("#3B3F78", 0f)))
            yaz(v.yonelme, 20f, 32f, KALIN, 14f, "#FFFFFF", 1f, -1, .45f)
            yaz(v.il, w - 20, 31f, KALIN, 11.5f, "#FFFFFF", 1f, 1, .55f, enCok = 130f); yaz(v.hicri, w - 20, 46f, DUZ, 11.5f, "#FFFFFF", 1f, 1, .55f, enCok = 140f)
            cv.drawRoundRect(8f, h - 52, w - 8, h - 8, 18f, 18f, boya("#FFFDFA", .93f)); vakitler(w, h - 33, v, "#5C5563", "#2B2540", "#A34A6A", 1f)
        }
        return Sayac(18f, 74f, 43f, Color.WHITE, golge = true)
    }

    private fun Kalem.kemerliHilal(w: Float, h: Float, v: Veri): Sayac {
        val m = 8f; val g = w - 2 * m; val o = w / 2; val yol = kemerYolu(m, 0f, g, h, 88f)
        cv.save(); cv.translate(0f, 2f); cv.drawPath(yol, bulanik("#000000", .34f, 4f)); cv.restore()
        kirpYol(yol, w, h) {
            foto("on", 0f, 0f, w, h, 520f, 112f, 760 * w / h)
            perde(0f, h - 122, 0f, h, w, h, intArrayOf(c("#1E1A3A", 0f), c("#1E1A3A", .86f), c("#1E1A3A", .95f)), floatArrayOf(0f, .42f, 1f))
        }
        cv.drawPath(kemerYolu(m + 1, 1.4f, g - 2, h - 2.4f, 87f), cizgi("#F3D9A0", 1f, 2.6f)); cv.drawPath(kemerYolu(m + 6.5f, 9f, g - 13, h - 15.5f, 83f), cizgi("#FFFFFF", .55f, .9f))
        yaz(v.yonelme, o, h - 72, "cormorant_kalin", 21f, "#F8DDA6", 1f, 0, .5f); yaz(v.sonraSaat, o, h - 13.5f, SAAT_ORTA, 12f, "#FFFFFF", .9f, 0)
        return Sayac(o, h - 33, 40f, Color.WHITE, orta = true)
    }

    private fun Kalem.kartpostal(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 20f); cv.drawRoundRect(0f, 0f, w, h, 20f, 20f, boya("#FFFDF8")); val a = h - 104
        kirp(w - 16, a - 8, 14f, 8f, 8f) { foto("gece", 8f, 8f, w - 16, a - 8, 499f, 10f, 570f) }
        yaz(v.yonelme, 18f, a + 24, KALIN, 13f, "#C26A12"); yaz(v.sonraSaat, w - 18, a + 61, SAAT_ORTA, 16f, "#C26A12", 1f, 1)
        cv.drawLine(18f, a + 71, w - 18, a + 71, cizgi("#16204F", .2f, 1f))
        val g = yaz(v.ikinci, 18f, a + 89, DUZ, 11.5f, "#5B6280"); yaz(v.hicriKisa, w - 18, a + 89, DUZ, 11.5f, "#5B6280", 1f, 1, enCok = w - 36 - g - 8)
        return Sayac(17f, a + 61, 38f, Color.parseColor("#16204F"), acikZemin = true)
    }

    private fun Kalem.yarim(w: Float, h: Float, v: Veri): Sayac {
        kutu(w, h, 26f); val x0 = 150f; val ek = (h - 176) / 2
        kirp(w, h, 26f) {
            foto("yan", x0 - 14, 0f, w - x0 + 14, h, 489f, 80f, 870f)
            cv.save(); cv.clipRect(x0 - 14, 0f, w, h); perde(0f, h - 66, 0f, h, w, h, intArrayOf(c("#062C2F", 0f), c("#062C2F", .85f))); cv.restore()
            fun kenar(p: Path) = p.apply { cubicTo(x0 - 14, h * .32f, x0 - 14, h * .68f, x0 + 34, h) }
            cv.drawPath(kenar(Path().apply { moveTo(0f, 0f); lineTo(x0 + 34, 0f) }).apply { lineTo(0f, h); close() }, gecis(0f, 0f, 0f, h, intArrayOf(c("#0F5F63"), c("#0A4448"))))
            cv.drawPath(kenar(Path().apply { moveTo(x0 + 34, 0f) }), cizgi("#F0D08A", 1f, 2.4f))
            yaz(v.yonelme, 21f, 47 + ek, "playfair_kalin", 18f, "#F0D08A"); yaz(v.ad + " " + v.sonraSaat, 21f, 118 + ek, SAAT_ORTA, 13.5f, "#FFFFFF", .95f)
            yaz(v.il, 21f, 144 + ek, DUZ, 11.5f, "#FFFFFF", .8f, enCok = 122f); yaz(v.hicri, 21f, 159 + ek, DUZ, 11.5f, "#FFFFFF", .8f, enCok = 138f)
            // Sağda sıradakinden sonraki üç vakit
            for (j in 0 until 3) { val i = (v.sonraki + 1 + j) % 6; val x = x0 + 62 + j * (w - x0 - 97) / 2
                yaz(VakitHesap.ADLAR[i], x, h - 28, DUZ, 10.5f, "#FFFFFF", .95f, 0, .4f); yaz(v.saat[i], x, h - 12, SAAT, 14f, "#FFFFFF", 1f, 0, .4f) }
        }
        return Sayac(19f, 94 + ek, 45f, Color.WHITE)
    }

    private fun Kalem.aksamGece(w: Float, h: Float, v: Veri): Sayac {
        // Akşam vaktinden imsaka kadar gece resmi, gündüz alacakaranlık resmi
        kutu(w, h, 26f); val gece = v.aksamOldu; val z = if (gece) "#060A22" else "#1B2A26"; val vr = if (gece) "#FFC65A" else "#FFDFA0"
        kirp(w, h, 26f) {
            if (gece) foto("gece", 0f, 0f, w, h, 466f, 10f, 720f) else foto("yan", 0f, 0f, w, h, 488f, 24f, 860f)
            perde(0f, h - 100, 0f, h, w, h, intArrayOf(c(z, 0f), c(z, .8f), c(z, .93f)), floatArrayOf(0f, .5f, 1f))
            yaz(v.yonelme, 18f, h - 53, KALIN, 13f, vr, 1f, -1, .4f); yaz(v.sonraSaat, w - 17, h - 15, SAAT_ORTA, 15f, vr, 1f, 1, .4f)
        }
        return Sayac(17f, h - 15, 37f, Color.WHITE)
    }

    private fun Kalem.ince(w: Float, h: Float, v: Veri): Sayac {
        val r = min(h / 2, 42f); kutu(w, h, r); val ek = (h - 84) / 2
        kirp(w, h, r) {
            foto("yan", 0f, 0f, w, h, 470f, 96f - ek, 924f)
            perde(0f, 0f, w * .5f, 0f, w, h, intArrayOf(c("#1D3440", .96f), c("#1D3440", .86f), c("#1D3440", 0f)), floatArrayOf(0f, .5f, 1f))
            yaz(v.yonelme, 30f, 29 + ek, KALIN, 13f, "#FFDFA0")
        }
        return Sayac(28f, 67 + ek, 38f, Color.WHITE)
    }
}
