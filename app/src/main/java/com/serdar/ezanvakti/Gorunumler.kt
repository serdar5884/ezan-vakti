package com.serdar.ezanvakti

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Geri sayım halkası: geçen süre kadar dolan halka, ucunda güneş/ay. */
class HalkaView(ctx: Context, private val t: Tema) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var gece = false
    /** Sıradaki vakte kalan dakika: halkanın rengi buna göre değişir (az kalınca kırmızı) */
    var kalanDk = 999f
        set(v) { field = v; invalidate() }
    private val d = ctx.resources.displayMetrics.density

    private fun karis(a: Int, b: Int, o: Float): Int {
        val k = o.coerceIn(0f, 1f)
        return Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt())
    }

    /** 60 dk üstü tema rengi → 30 dk sarı → 15 dk turuncu → 0 kırmızı (yumuşak geçiş) */
    fun halkaRengi(): Int {
        val sari = Color.parseColor("#FFC233"); val turuncu = Color.parseColor("#FF8A3D"); val kirmizi = Color.parseColor("#F0453A")
        val dk = kalanDk
        return when {
            dk >= 60f -> t.vurgu2 ?: t.vurgu
            dk >= 30f -> karis(sari, t.vurgu2 ?: t.vurgu, (dk - 30f) / 30f)
            dk >= 15f -> karis(turuncu, sari, (dk - 15f) / 15f)
            else -> karis(kirmizi, turuncu, dk / 15f)
        }
    }
    private val nabiz = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arka = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 7 * d
        color = if (t.koyu) Color.parseColor("#26FFFFFF") else Color.parseColor("#1F000000")
    }
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 7 * d; strokeCap = Paint.Cap.ROUND
    }
    private val gunes = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hale = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 16 * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rect, 0f, 360f, false, arka)
        val hr = halkaRengi()
        // Son 15 dakikada halkanın çevresinde nabız gibi atan kırmızı ışık
        if (kalanDk < 15f) {
            val faz = (System.currentTimeMillis() % 1400L) / 1400f
            val a = (1f - faz)
            nabiz.color = hr; nabiz.alpha = (a * 150).toInt(); nabiz.strokeWidth = (7 + 14 * faz) * d
            c.drawArc(rect, 0f, 360f, false, nabiz)
            postInvalidateDelayed(40)
        }
        on.shader = SweepGradient(cx, cy, intArrayOf(hr and 0x55FFFFFF, hr, hr), floatArrayOf(0f, 0.6f, 1f))
            .also { val m = Matrix(); m.setRotate(-90f, cx, cy); it.setLocalMatrix(m) }
        c.drawArc(rect, -90f, 360f * oran, false, on)
        val aci = Math.toRadians((-90.0 + 360.0 * oran))
        val gx = cx + r * cos(aci).toFloat(); val gy = cy + r * sin(aci).toFloat()
        val renk = if (gece) Color.parseColor("#F4F1DE") else Color.parseColor("#FFD86B")
        hale.shader = RadialGradient(gx, gy, 18 * d, intArrayOf(renk and 0x88FFFFFF.toInt(), 0), null, Shader.TileMode.CLAMP)
        c.drawCircle(gx, gy, 18 * d, hale)
        gunes.color = renk
        c.drawCircle(gx, gy, 10 * d, gunes)
    }
}

/** Zikirmatik sayacı: 4 görünüm (0 Halka, 1 Tesbih, 2 Yay, 3 Boncuk dizisi). */
class ZikirHalka(ctx: Context, private val t: Tema) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var stil = 0
        set(v) { field = v; invalidate() }
    /** Tesbih/boncuk görünümlerindeki tane sayısı ve o ana kadar çekilen toplam */
    var tane = 33
    var sayac = 0
    private val d = ctx.resources.displayMetrics.density
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeWidth = 3.2f * d }
    private val taneP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ic = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halka = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * d }
    private val ahsap = Color.parseColor("#D9C49B")
    private val ip = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d; strokeCap = Paint.Cap.ROUND }

    private fun karis(a: Int, b: Int, k: Float) = Color.rgb(
        (Color.red(a) * (1 - k) + Color.red(b) * k).toInt(), (Color.green(a) * (1 - k) + Color.green(b) * k).toInt(), (Color.blue(a) * (1 - k) + Color.blue(b) * k).toInt())

    private fun boncuk(c: Canvas, x: Float, y: Float, r: Float, renk: Int) {
        taneP.shader = RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.5f,
            intArrayOf(karis(renk, Color.WHITE, 0.55f), renk, karis(renk, Color.BLACK, 0.38f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, taneP); taneP.shader = null
    }

    override fun onDraw(c: Canvas) {
        when (stil) {
            1 -> tesbih(c)
            2 -> yay(c)
            3 -> dizi(c)
            else -> eski(c)
        }
    }

    /** 1 · Tesbih: parlak taneli halka, yumuşak iç disk, altta altın başlıklı püskül */
    private fun tesbih(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f - 16 * d
        val r = min(cx, cy + 16 * d) - 30 * d
        val n = tane.coerceIn(2, 99)
        val dolu = if (oran >= 1f) n else (oran * n).toInt()
        val br = (Math.PI * r / n * 0.9).toFloat().coerceIn(3.5f * d, 10f * d)
        val yesil = karis(t.vurgu, Color.parseColor("#0B3B2A"), 0.55f)
        val altin = Color.parseColor("#C9A24B")
        // yumuşak iç disk
        ic.shader = RadialGradient(cx, cy, r - br, intArrayOf(
            if (t.koyu) Color.parseColor("#26FFFFFF") else Color.WHITE,
            if (t.koyu) Color.parseColor("#0AFFFFFF") else Color.parseColor("#F1EEE4")), floatArrayOf(0.4f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r - br * 0.6f, ic); ic.shader = null
        // ip
        ip.color = karis(yesil, Color.BLACK, 0.2f); ip.strokeWidth = 1.4f * d
        c.drawCircle(cx, cy, r, ip)
        val golge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(if (t.koyu) 70 else 38, 0, 0, 0) }
        for (i in 0 until n) {
            val a = Math.toRadians(90.0 + i * 360.0 / n)
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            val ayrac = n >= 22 && i != 0 && i % 11 == 0     // 33'lük tesbihte her 11. tane ayraç
            c.drawCircle(x + 1.2f * d, y + 1.8f * d, br, golge)
            val simdiki = i == dolu && oran < 1f
            boncuk(c, x, y, if (simdiki) br * 1.12f else br, if (ayrac) altin else if (i < dolu) yesil else ahsap)
            if (simdiki) { halka.color = altin; halka.strokeWidth = 1.6f * d; c.drawCircle(x, y, br * 1.3f, halka) }
            // parlama
            taneP.color = Color.argb(150, 255, 255, 255)
            c.drawCircle(x - br * 0.34f, y - br * 0.4f, br * 0.2f, taneP)
        }
        halka.strokeWidth = 2.5f * d
        // imame: iri tane + altın halka + püskül
        val ty = cy + r + br * 0.4f
        c.drawCircle(cx + 1.2f * d, ty + br * 1.9f + 1.8f * d, br * 1.25f, golge)
        boncuk(c, cx, ty + br * 1.9f, br * 1.25f, yesil)
        halka.color = altin; halka.strokeWidth = 2f * d
        c.drawCircle(cx, ty + br * 1.9f, br * 0.55f, halka)
        val bas = ty + br * 3.2f
        taneP.color = altin
        c.drawRoundRect(cx - 5.5f * d, bas, cx + 5.5f * d, bas + 4.5f * d, 2f * d, 2f * d, taneP)
        taneP.color = yesil
        c.drawRoundRect(cx - 7f * d, bas + 4f * d, cx + 7f * d, bas + 12f * d, 4f * d, 4f * d, taneP)
        ip.color = yesil; ip.strokeWidth = 1.5f * d
        for (k in -3..3) {
            val yy = bas + 11f * d
            val p = android.graphics.Path().apply { moveTo(cx + k * 1.8f * d, yy); quadTo(cx + k * 3.6f * d, yy + 9 * d, cx + k * 4.4f * d, yy + 21 * d) }
            c.drawPath(p, ip)
        }
        ip.strokeWidth = 1.6f * d
    }

    /** 2 · Yay: kalın ilerleme yayı ve parlayan uç */
    private fun yay(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 16 * d
        val rect = android.graphics.RectF(cx - r, cy - r, cx + r, cy + r)
        halka.strokeWidth = 14 * d; halka.strokeCap = Paint.Cap.ROUND
        halka.color = if (t.koyu) Color.parseColor("#22FFFFFF") else Color.parseColor("#1A000000")
        c.drawArc(rect, 135f, 270f, false, halka)
        val sw = 270f * oran
        if (sw > 0.5f) {
            halka.color = t.vurgu
            c.drawArc(rect, 135f, sw, false, halka)
            val a = Math.toRadians(135.0 + sw)
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            taneP.shader = RadialGradient(x, y, 15 * d, intArrayOf((t.vurgu and 0x00FFFFFF) or 0x99000000.toInt(), 0), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, 15 * d, taneP); taneP.shader = null
            taneP.color = Color.WHITE; c.drawCircle(x, y, 4 * d, taneP)
        }
        halka.strokeCap = Paint.Cap.BUTT; halka.strokeWidth = 2.5f * d
        // iç yumuşak disk
        val ir = r - 26 * d
        ic.shader = RadialGradient(cx, cy, ir, intArrayOf(
            if (t.koyu) Color.parseColor("#22FFFFFF") else Color.WHITE,
            if (t.koyu) Color.parseColor("#08FFFFFF") else Color.parseColor("#F4F1E8")), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, ir, ic); ic.shader = null
        // başlangıç/bitiş çentikleri
        taneP.color = (t.vurgu and 0x00FFFFFF) or 0x88000000.toInt()
        for (k in 0..10) {
            val a = Math.toRadians(135.0 + k * 27.0)
            c.drawCircle(cx + (ir - 6 * d) * cos(a).toFloat(), cy + (ir - 6 * d) * sin(a).toFloat(), 1.6f * d, taneP)
        }
    }

    /** 3 · Boncuk dizisi: yatay ip üstünde kayan taneler (çekilen sol, kalan sağ) */
    private fun dizi(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val y = h * 0.84f
        val br = 11 * d; val ad = br * 2.35f
        val dolgu = karis(t.vurgu, Color.BLACK, if (t.koyu) 0.05f else 0.2f)
        // ip hafifçe sarkar
        ip.color = (t.vurgu and 0x00FFFFFF) or 0x77000000
        val yol = android.graphics.Path().apply { moveTo(0f, y - 6 * d); quadTo(w / 2, y + 10 * d, w, y - 6 * d) }
        c.drawPath(yol, ip)
        val n = tane.coerceIn(2, 99)
        val gec = if (sayac > 0 && sayac % n == 0) n else sayac % n
        val yarim = (w / 2 / ad).toInt() + 1
        for (k in -yarim..yarim) {
            val idx = gec + k            // k<=0: çekilmiş taneler
            val x = w / 2 + k * ad
            val egri = ((x - w / 2) / (w / 2)).let { it * it }
            val yy = y + 10 * d * (1 - egri) - 6 * d * 0f - 2 * d
            val kalan = idx > gec
            val ge = idx < 0 || idx > n
            if (ge) continue
            val renk = if (!kalan) dolgu else ahsap
            val olc = if (k == 0) br * 1.18f else br
            boncuk(c, x, yy - (if (k == 0) 3 * d else 0f), olc, renk)
        }
        // seçili tane işaretçisi
        taneP.color = t.vurgu
        val px = w / 2
        val path = android.graphics.Path().apply { moveTo(px - 6 * d, y + 30 * d); lineTo(px + 6 * d, y + 30 * d); lineTo(px, y + 22 * d); close() }
        c.drawPath(path, taneP)
    }

    /** 0 · Halka (ilk tasarım): dışta çentikler, içte tesbih taneleri */
    private fun eski(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 4 * d
        val n = 72
        val dolu = (oran * n).toInt()
        val bos = if (t.koyu) Color.parseColor("#26FFFFFF") else Color.parseColor("#1F000000")
        for (i in 0 until n) {
            val a = Math.toRadians(-90.0 + i * 360.0 / n)
            val uz = if (i % 6 == 0) 14 * d else 10 * d
            cizgi.color = if (i < dolu) t.vurgu else bos
            c.drawLine(cx + (r - uz) * cos(a).toFloat(), cy + (r - uz) * sin(a).toFloat(),
                cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat(), cizgi)
        }
        val ir = r - 26 * d
        ic.shader = RadialGradient(cx, cy, ir, intArrayOf(
            if (t.koyu) Color.parseColor("#26FFFFFF") else Color.WHITE,
            if (t.koyu) Color.parseColor("#0AFFFFFF") else Color.parseColor("#F4F1E8")), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, ir, ic); ic.shader = null
        val tr = ir - 8 * d
        val tn = 33
        for (i in 0 until tn) {
            val a = Math.toRadians(-90.0 + i * 360.0 / tn)
            taneP.color = if (i < (oran * tn).toInt()) t.vurgu else (t.vurgu and 0x00FFFFFF) or 0x55000000
            c.drawCircle(cx + tr * cos(a).toFloat(), cy + tr * sin(a).toFloat(), 3.4f * d, taneP)
        }
        halka.color = (t.vurgu and 0x00FFFFFF) or 0x99000000.toInt()
        c.drawCircle(cx, cy, tr - 9 * d, halka)
    }
}

/** Tema arka planı: gradyan, yıldızlar, hilal ve cami silüeti. */
class ArkaPlanView(ctx: Context, private val t: Tema) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    companion object {
        // Aynı tema fotoğrafı birden çok arka planda (karşılama, ana kök, tema değişimi) tek kopya tutulur
        private var sonId = 0
        private var sonFoto: Bitmap? = null
        fun fotoAl(res: android.content.res.Resources, rid: Int): Bitmap {
            sonFoto?.let { if (sonId == rid) return it }
            // drawable-nodpi: yoğunluğa göre büyütülmez (720×1280 ≈ 3,5 MB; eskiden 33–59 MB)
            val b = BitmapFactory.decodeResource(res, rid, BitmapFactory.Options().apply { inScaled = false })
            sonId = rid; sonFoto = b
            return b
        }
    }
    private var foto: Bitmap? = null
    private val rnd = java.util.Random(7)
    private val yildizlar = List(40) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * 0.5f, 0.5f + rnd.nextFloat() * 1.0f, 0.2f + rnd.nextFloat() * 0.8f) }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // Hareketli tema: süzülen bulutlar ve yükselen nur zerreleri
    private val bulutlar = List(6) { floatArrayOf(rnd.nextFloat(), 0.04f + rnd.nextFloat() * 0.55f, 0.7f + rnd.nextFloat() * 0.8f, 0.006f + rnd.nextFloat() * 0.01f) }
    private val nurlar = List(28) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), 1.2f + rnd.nextFloat() * 2.2f, 0.015f + rnd.nextFloat() * 0.03f, rnd.nextFloat() * 6.28f) }
    private val bas = System.currentTimeMillis()
    private var nurIsik: android.graphics.Bitmap? = null
    private fun isik(): android.graphics.Bitmap = nurIsik ?: run {
        val s = (24 * d).toInt().coerceAtLeast(8)
        val b = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
        val pp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(s / 2f, s / 2f, s / 2f, intArrayOf(Color.argb(230, 255, 236, 170), Color.argb(90, 255, 222, 140), Color.argb(0, 255, 222, 140)),
                floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        }
        Canvas(b).drawCircle(s / 2f, s / 2f, s / 2f, pp); nurIsik = b; b
    }
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun bulut(c: Canvas, x: Float, y: Float, o: Float) {
        p.shader = null; p.color = Color.argb(105, 255, 255, 255)
        val r = 26 * d * o
        c.drawCircle(x, y, r, p); c.drawCircle(x + r * 1.1f, y - r * 0.35f, r * 1.25f, p)
        c.drawCircle(x + r * 2.3f, y, r * 0.95f, p); c.drawOval(x - r * 0.6f, y - r * 0.2f, x + r * 3.1f, y + r * 0.75f, p)
    }
    private fun hareket(c: Canvas, w: Float, h: Float) {
        val sn = (System.currentTimeMillis() - bas) / 1000f
        // üstten süzülen yumuşak ışık
        p.shader = android.graphics.RadialGradient(w * 0.5f, -h * 0.05f, w * 0.9f,
            intArrayOf(Color.argb((60 + 25 * kotlin.math.sin(sn * 0.5f)).toInt(), 255, 244, 205), Color.argb(0, 255, 244, 205)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h * 0.8f, p); p.shader = null
        for (b in bulutlar) {
            val gen = 110 * d * b[2] * 3.2f
            val x = ((b[0] * (w + gen) + sn * b[3] * w) % (w + gen)) - gen
            bulut(c, x, b[1] * h, b[2])
        }
        val ib = isik()
        for (n in nurlar) {
            val y = (1f - ((n[1] + sn * n[3]) % 1.1f)) * h
            val x = n[0] * w + kotlin.math.sin(sn * 0.6f + n[4]) * 14 * d
            val boy = n[2] * 5 * d
            bp.alpha = (150 + 100 * kotlin.math.sin(sn * 1.3f + n[4])).toInt().coerceIn(40, 255)
            c.drawBitmap(ib, null, android.graphics.RectF(x - boy, y - boy, x + boy, y + boy), bp)
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (t.hareketli) invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // Not: gradyan, kalemin saydamlığıyla çarpılır; önceki çizimden kalan düşük alfa
        // arka planı saydam yapıyordu. Her çizimde tam opak başla.
        p.color = Color.BLACK
        p.alpha = 255
        p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(t.ust, t.orta, t.alt), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        t.resim?.let { rid ->
            // Fotoğraf: ekranı dolduracak şekilde ortalanır, üstüne okunurluk için perde çekilir
            val bmp = foto ?: fotoAl(resources, rid).also { foto = it }
            val s = maxOf(w / bmp.width, h / bmp.height)
            val m = Matrix().apply { setScale(s, s); postTranslate((w - bmp.width * s) / 2f, (h - bmp.height * s) / 2f) }
            // Erkek temalarında fotoğraf yarı saydam: yazılar daha rahat okunsun
            bp.alpha = when { !t.erkekOzel -> 255; t.ad == "Medine Şafağı" -> 217; else -> 140 }
            c.drawBitmap(bmp, m, bp)
            bp.alpha = 255
            val perde = if (t.koyu) Color.BLACK else Color.WHITE
            p.shader = LinearGradient(0f, 0f, 0f, h,
                intArrayOf(Color.argb(if (t.koyu) 110 else 150, Color.red(perde), Color.green(perde), Color.blue(perde)),
                    Color.argb(if (t.koyu) 30 else 40, Color.red(perde), Color.green(perde), Color.blue(perde)),
                    Color.argb(if (t.koyu) 40 else 40, Color.red(perde), Color.green(perde), Color.blue(perde)),
                    Color.argb(if (t.koyu) 150 else 170, Color.red(perde), Color.green(perde), Color.blue(perde))),
                floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null
        }
        if (t.hareketli) { hareket(c, w, h); p.shader = null }
        if (t.koyu && t.resim == null) {
            for (y in yildizlar) {
                p.color = Color.argb((y[3] * 45).toInt(), 255, 255, 255)
                c.drawCircle(y[0] * w, y[1] * h, y[2] * d, p)
            }
            // hilal
            val hx = w - 34 * d; val hy = h * 0.42f; val hr = 16 * d
            p.color = Color.argb(38, 246, 231, 176)
            val hilal = Path().apply {
                addCircle(hx, hy, hr, Path.Direction.CW)
                op(Path().apply { addCircle(hx + hr * 0.45f, hy - hr * 0.25f, hr * 0.85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            }
            c.drawPath(hilal, p)
        }
        // cami silüeti
        p.color = if (t.koyu) Color.argb(28, 0, 0, 0) else Color.argb(9, 0, 0, 0)
        val taban = h
        val sil = Path()
        val kubbeX = w * 0.5f; val kubbeR = w * 0.16f
        sil.moveTo(0f, taban)
        sil.lineTo(0f, taban - 40 * d)
        sil.lineTo(kubbeX - kubbeR * 2.2f, taban - 40 * d)
        sil.lineTo(kubbeX - kubbeR * 2.2f, taban - 60 * d)
        sil.quadTo(kubbeX - kubbeR * 1.6f, taban - 95 * d, kubbeX - kubbeR, taban - 60 * d)
        sil.lineTo(kubbeX - kubbeR, taban - 70 * d)
        sil.cubicTo(kubbeX - kubbeR, taban - 70 * d - kubbeR * 1.1f, kubbeX + kubbeR, taban - 70 * d - kubbeR * 1.1f, kubbeX + kubbeR, taban - 70 * d)
        sil.lineTo(kubbeX + kubbeR, taban - 60 * d)
        sil.quadTo(kubbeX + kubbeR * 1.6f, taban - 95 * d, kubbeX + kubbeR * 2.2f, taban - 60 * d)
        sil.lineTo(kubbeX + kubbeR * 2.2f, taban - 40 * d)
        sil.lineTo(w, taban - 40 * d)
        sil.lineTo(w, taban)
        sil.close()
        c.drawPath(sil, p)
        for (mx in floatArrayOf(kubbeX - kubbeR * 2.7f, kubbeX + kubbeR * 2.7f)) {
            c.drawRect(mx - 5 * d, taban - 170 * d, mx + 5 * d, taban - 40 * d, p)
            val uc = Path().apply { moveTo(mx - 6 * d, taban - 170 * d); lineTo(mx, taban - 200 * d); lineTo(mx + 6 * d, taban - 170 * d); close() }
            c.drawPath(uc, p)
            c.drawRect(mx - 8 * d, taban - 140 * d, mx + 8 * d, taban - 134 * d, p)
        }
        if (t.hareketli && isAttachedToWindow) postInvalidateDelayed(40)
    }
}

/** Kıble pusulası. */
class PusulaView(ctx: Context) : View(ctx) {
    var kuzey = 0f          // telefonun baktığı yön (derece)
        set(v) { field = v; invalidate() }
    var kible = 0f          // kıblenin kuzeye göre açısı
        set(v) { field = v; invalidate() }

    private val d = ctx.resources.displayMetrics.density
    private val kadran = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4F1E6") }
    private val cerceve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 6 * d; color = Color.parseColor("#C9A44C")
    }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B4A3C"); strokeWidth = 2 * d }
    private val harf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B4A3C"); textAlign = Paint.Align.CENTER; textSize = 20 * d; typeface = Typeface.DEFAULT_BOLD
    }
    private val kirmizi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C0392B") }
    private val igne = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B08D35") }
    private val kabe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B1B1B") }
    private val kabeSerit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C9A44C") }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 8 * d
        c.drawCircle(cx, cy, r, kadran)
        c.drawCircle(cx, cy, r, cerceve)
        c.save()
        c.rotate(-kuzey, cx, cy)
        for (i in 0 until 72) {
            val a = Math.toRadians(i * 5.0)
            val uz = if (i % 6 == 0) 16 * d else 8 * d
            c.drawLine(
                cx + (r - 6 * d) * sin(a).toFloat(), cy - (r - 6 * d) * cos(a).toFloat(),
                cx + (r - 6 * d - uz) * sin(a).toFloat(), cy - (r - 6 * d - uz) * cos(a).toFloat(), cizgi
            )
        }
        val yonler = arrayOf("K", "D", "G", "B")
        for (i in 0 until 4) {
            c.save(); c.rotate(i * 90f, cx, cy)
            c.drawText(yonler[i], cx, cy - r + 48 * d, if (i == 0) kirmizi.apply { textSize = 20 * d; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD } else harf)
            c.restore()
        }
        // kıble iğnesi
        c.rotate(kible, cx, cy)
        val p = Path()
        p.moveTo(cx, cy - r + 62 * d)
        p.lineTo(cx + 12 * d, cy)
        p.lineTo(cx, cy + 22 * d)
        p.lineTo(cx - 12 * d, cy)
        p.close()
        c.drawPath(p, igne)
        // Kâbe simgesi
        val ky = cy - r + 70 * d
        c.drawRect(cx - 14 * d, ky - 14 * d, cx + 14 * d, ky + 14 * d, kabe)
        c.drawRect(cx - 14 * d, ky - 7 * d, cx + 14 * d, ky - 3 * d, kabeSerit)
        c.restore()
        c.drawCircle(cx, cy, 7 * d, cizgi)
        // Sabit üst işaret: telefonun baktığı yön; kıbleye dönünce yeşil olur
        var fark = ((kible - kuzey) % 360f + 360f) % 360f
        if (fark > 180f) fark -= 360f
        isaret.color = if (kotlin.math.abs(fark) < 5f) Color.parseColor("#1FA65A") else Color.parseColor("#C0392B")
        val ust = cy - r - 4 * d
        c.drawPath(Path().apply {
            moveTo(cx, ust + 20 * d); lineTo(cx - 11 * d, ust - 2 * d); lineTo(cx + 11 * d, ust - 2 * d); close()
        }, isaret)
    }
    private val isaret = Paint(Paint.ANTI_ALIAS_FLAG)
}

/** Mushaf tarzı süslü sure başlığı: lacivert çini zemin, altın çerçeve, ortada krem kartuş. */
/** Sure başlığı: İznik desenli zemin, ortada lacivert kartuşta altın sure adı, iniş yeri ve ayet sayısı. */
class SureBasligi(ctx: Context, private val ad: String, private val yaziTipi: Typeface?, private val sureNo: Int = 0) : View(ctx) {
    companion object {
        private var zemin: android.graphics.Bitmap? = null
        private val MEDENI = setOf(2, 3, 4, 5, 8, 9, 22, 24, 33, 47, 48, 49, 55, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110)
        private fun arapRakam(n: Int) = n.toString().map { (it - '0' + 0x0660).toChar() }.joinToString("")
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val altin = Color.parseColor("#E2BE72")
    private val zeminBmp: android.graphics.Bitmap? = zemin ?: runCatching {
        android.graphics.BitmapFactory.decodeResource(ctx.resources, R.drawable.sure_baslik_zemin)
    }.getOrNull().also { zemin = it }

    override fun onMeasure(w: Int, h: Int) {
        val gen = MeasureSpec.getSize(w)
        setMeasuredDimension(gen, (gen * 416f / 1884f).toInt())
    }

    private fun yaz(c: Canvas, metin: String, y: Float, boyut: Float, maks: Float, renk: Int) {
        p.textSize = boyut; p.color = renk
        val g = p.measureText(metin)
        if (g > maks) p.textSize = boyut * maks / g
        c.drawText(metin, width / 2f, y - (p.descent() + p.ascent()) / 2, p)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val b = zeminBmp
        if (b != null) c.drawBitmap(b, null, RectF(0f, 0f, w, h), p)
        else { p.color = Color.parseColor("#1D2350"); c.drawRect(0f, 0f, w, h, p) }
        p.textAlign = Paint.Align.CENTER; p.typeface = yaziTipi
        p.setShadowLayer(h * 0.012f, 0f, h * 0.006f, 0x66000000)
        val alt = sureNo in 1..114
        yaz(c, ad, h * (if (alt) 0.40f else 0.50f), h * 0.25f, w * 0.20f, altin)
        if (alt) {
            p.clearShadowLayer()
            yaz(c, if (sureNo in MEDENI) "مَدَنِيَّة" else "مَكِّيَّة", h * 0.645f, h * 0.10f, w * 0.12f, altin)
            val ayetSayisi = Kuran.sureler.getOrNull(sureNo - 1)?.ayetSayisi ?: 0
            if (ayetSayisi > 0) yaz(c, "آيَاتُهَا " + arapRakam(ayetSayisi), h * 0.775f, h * 0.085f, w * 0.12f, Color.parseColor("#D7C9A0"))
        }
        p.clearShadowLayer()
    }
}

/** Ayet sonu süsü: çift halka içinde Arapça-Hint rakamıyla ayet numarası. */
class AyetSpan(private val no: Int, private val renk: Int) : android.text.style.ReplacementSpan() {
    private fun rakam(n: Int) = n.toString().map { ('٠' + (it - '0')) }.joinToString("")

    override fun getSize(p: Paint, t: CharSequence?, s: Int, e: Int, fm: Paint.FontMetricsInt?): Int =
        (p.textSize * 1.05f).toInt()

    override fun draw(c: Canvas, t: CharSequence?, s: Int, e: Int, x: Float, top: Int, y: Int, bottom: Int, p: Paint) {
        val r = p.textSize * 0.44f
        val cx = x + p.textSize * 0.525f
        val cy = y - p.textSize * 0.30f
        val eski = Paint(p)
        val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = renk; strokeWidth = p.textSize * 0.045f }
        c.drawCircle(cx, cy, r, q)
        q.strokeWidth = p.textSize * 0.025f
        c.drawCircle(cx, cy, r * 0.8f, q)
        // küçük süs noktaları
        q.style = Paint.Style.FILL
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            c.drawCircle(cx + r * 1.08f * cos(a).toFloat(), cy + r * 1.08f * sin(a).toFloat(), p.textSize * 0.03f, q)
        }
        val tp = Paint(eski).apply {
            color = renk; textAlign = Paint.Align.CENTER
            textSize = p.textSize * (if (no >= 100) 0.34f else 0.42f)
        }
        c.drawText(rakam(no), cx, cy - (tp.descent() + tp.ascent()) / 2, tp)
    }
}

/** Dokunmaları çocuklardan önce dinleyip yatay kaydırmayı yakalayan kap (sayfa çevirme). */
class KaydirmaKap(ctx: Context, private val kaydir: (Int) -> Unit) : android.widget.FrameLayout(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private var x0 = 0f; private var y0 = 0f; private var t0 = 0L
    private var surukle = false; private var karar = false
    /** Parmakla birlikte kayan görünüm (sayfa içeriği). Yoksa eski davranış: sadece kaydırma yönü. */
    var hedef: View? = null
    /** Bu yönde sayfa var mı (yoksa lastik etkisi) */
    var izin: (Int) -> Boolean = { true }
    /** true: sayfa kaymaz, hafifçe yana giderek solar (yumuşak geçiş) */
    var yumusak = false
    /** true: sayfa, kenarındaki sırt etrafında kitap yaprağı gibi döner */
    var yaprak = false
    private fun yaprakAyarla(h: View, dx: Float) {
        if (h.cameraDistance < 8000 * d) h.cameraDistance = 9000 * d
        h.pivotY = h.height / 2f
        h.pivotX = if (dx > 0) h.width.toFloat() else 0f
    }
    private var hiz = android.view.VelocityTracker.obtain()

    /** İki parmakla büyütme/küçültme: bırakınca toplam oranla çağrılır (ör. yazı boyutunu ayarlamak için). Null ise kapalı. */
    var yakinlastir: ((Float) -> Unit)? = null
    private var olcekModu = false
    private var olcek = 1f
    private val olcekAlgi = android.view.ScaleGestureDetector(ctx, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: android.view.ScaleGestureDetector): Boolean {
            hedef?.let { it.pivotX = d.focusX - it.left; it.pivotY = d.focusY - it.top }
            return true
        }
        override fun onScale(d: android.view.ScaleGestureDetector): Boolean {
            olcek = (olcek * d.scaleFactor).coerceIn(0.5f, 2.2f)
            // Önizleme: bırakana kadar sayfa görsel olarak büyür/küçülür
            hedef?.let { it.scaleX = olcek; it.scaleY = olcek }
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean {
        val h = hedef
        val yk = yakinlastir
        if (yk != null && h != null) {
            if (e.actionMasked == android.view.MotionEvent.ACTION_POINTER_DOWN && !olcekModu) {
                // İkinci parmak geldi: kaydırma ve dokunmalar iptal, yakınlaştırma başlar
                olcekModu = true; olcek = 1f; surukle = false; karar = true
                h.animate().cancel(); h.translationX = 0f; h.rotationY = 0f; h.alpha = 1f
                val iptal = android.view.MotionEvent.obtain(e).apply { action = android.view.MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(iptal); iptal.recycle()
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            if (olcekModu) {
                olcekAlgi.onTouchEvent(e)
                if (e.actionMasked == android.view.MotionEvent.ACTION_UP || e.actionMasked == android.view.MotionEvent.ACTION_CANCEL) {
                    olcekModu = false
                    val oran = olcek; olcek = 1f
                    h.scaleX = 1f; h.scaleY = 1f
                    if (kotlin.math.abs(oran - 1f) > 0.06f) yk(oran)
                }
                return true
            }
            olcekAlgi.onTouchEvent(e)
        }
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                x0 = e.rawX; y0 = e.rawY; t0 = e.eventTime; surukle = false; karar = false
                hiz.clear(); hiz.addMovement(e)
                h?.animate()?.cancel()
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                hiz.addMovement(e)
                val dx = e.rawX - x0; val dy = e.rawY - y0
                if (h != null && !karar && (kotlin.math.abs(dx) > 14 * d || kotlin.math.abs(dy) > 14 * d)) {
                    karar = true
                    surukle = kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.3f
                    if (surukle) {
                        val iptal = android.view.MotionEvent.obtain(e).apply { action = android.view.MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(iptal); iptal.recycle()
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                if (surukle && h != null) {
                    val yon = if (dx > 0) 1 else -1
                    if (yaprak) {
                        yaprakAyarla(h, dx)
                        val o = (dx / width.coerceAtLeast(1)).coerceIn(-1f, 1f)
                        h.rotationY = o * (if (izin(yon)) 90f else 12f)
                        h.alpha = 1f - kotlin.math.abs(o) * 0.25f
                    } else if (yumusak) {
                        h.translationX = dx * (if (izin(yon)) 0.3f else 0.1f)
                        h.alpha = (1f - kotlin.math.abs(dx) / width.coerceAtLeast(1) * 1.8f).coerceIn(0.25f, 1f)
                    } else h.translationX = if (izin(yon)) dx else dx * 0.25f
                    return true
                }
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                hiz.addMovement(e)
                if (surukle && h != null) {
                    surukle = false
                    hiz.computeCurrentVelocity(1000)
                    val vx = hiz.xVelocity; val dx = e.rawX - x0; val w = width.toFloat()
                    val yon = if (dx > 0) 1 else -1
                    val gec = e.actionMasked == android.view.MotionEvent.ACTION_UP && izin(yon) &&
                        (kotlin.math.abs(dx) > w * 0.22f || (kotlin.math.abs(vx) > 700 * d && vx * dx > 0))
                    if (gec && yaprak) {
                        yaprakAyarla(h, dx)
                        h.animate().rotationY(yon * 90f).alpha(0.7f).setDuration(170)
                            .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
                            .withEndAction { h.rotationY = 0f; h.alpha = 1f; kaydir(yon) }.start()
                    } else if (yaprak) {
                        h.animate().rotationY(0f).alpha(1f).setDuration(220)
                            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
                    } else if (gec && yumusak) {
                        h.animate().alpha(0f).translationX(yon * 40 * d).setDuration(150)
                            .setInterpolator(android.view.animation.AccelerateInterpolator())
                            .withEndAction { kaydir(yon) }.start()
                    } else if (gec) {
                        h.animate().translationX(yon * w).setDuration(170)
                            .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
                            .withEndAction { kaydir(yon) }.start()
                    } else {
                        h.animate().translationX(0f).alpha(1f).setDuration(220)
                            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
                    }
                    return true
                }
                if (h == null && e.actionMasked == android.view.MotionEvent.ACTION_UP) {
                    val dx = e.rawX - x0; val dy = e.rawY - y0
                    val v = kotlin.math.abs(dx) / ((e.eventTime - t0).coerceAtLeast(1))
                    if (kotlin.math.abs(dx) > 80 * d && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.6f && (kotlin.math.abs(dx) > 140 * d || v > 0.5f)) {
                        kaydir(if (dx > 0) 1 else -1)
                        val iptal = android.view.MotionEvent.obtain(e).apply { action = android.view.MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(iptal); iptal.recycle()
                        return true
                    }
                }
            }
        }
        return super.dispatchTouchEvent(e)
    }
}

/** Tebrik kartı: 0 krem-çiçekli, 1 yeşil-altın, 2 gece mavisi. Yazılar ortalanır ve kaydırılır. */
/** Tebrik kartı: 8 tasarım, özel yazı tipleri, Arapça ifade, başlık ve mesaj. */
class TebrikKarti(ctx: Context, private val stil: Int, private val baslik: String, private val mesaj: String,
                  private val arapca: String = "", private val okunus: String = "", private val kaynak: String = "",
                  private val arapBuyuk: Boolean = false) : View(ctx) {
    companion object {
        val STILLER = arrayOf("Bahar", "Zümrüt", "Gece", "İznik", "Mihrap", "Yıldız", "Fener", "Sade")
        private val fontlar = HashMap<Int, Typeface?>()
        private var desen: Bitmap? = null
    }
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun font(id: Int): Typeface = fontlar.getOrPut(id) { runCatching { context.resources.getFont(id) }.getOrNull() } ?: Typeface.SERIF
    private val elYazisi get() = font(R.font.great_vibes)
    private val playfair get() = font(R.font.playfair_kalin_italik)
    private val playfairDuz get() = font(R.font.playfair_kalin)
    private val cormorant get() = font(R.font.cormorant_kalin)
    private val cormorantItalik get() = font(R.font.cormorant_italik)
    private val arapFont get() = font(R.font.scheherazade)

    private fun cicek(c: Canvas, x: Float, y: Float, r: Float, renk: Int) {
        p.style = Paint.Style.FILL; p.shader = null
        for (k in 0 until 5) {
            val a = Math.toRadians(k * 72.0 - 90)
            p.color = renk
            c.drawOval(RectF(x + r * 0.55f * cos(a).toFloat() - r * 0.5f, y + r * 0.55f * sin(a).toFloat() - r * 0.5f,
                x + r * 0.55f * cos(a).toFloat() + r * 0.5f, y + r * 0.55f * sin(a).toFloat() + r * 0.5f), p)
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f * d; p.color = Color.parseColor("#33A08A5C")
        c.drawCircle(x, y, r * 1.05f, p)
        p.style = Paint.Style.FILL; p.color = Color.parseColor("#E0B84C"); c.drawCircle(x, y, r * 0.22f, p)
    }

    private fun yaprak(c: Canvas, x: Float, y: Float, uz: Float, aci: Float, renk: Int) {
        c.save(); c.rotate(aci, x, y)
        p.style = Paint.Style.FILL; p.color = renk
        c.drawOval(RectF(x, y - uz * 0.18f, x + uz, y + uz * 0.18f), p)
        c.restore()
    }

    private fun hilal(c: Canvas, x: Float, y: Float, r: Float, renk: Int) {
        p.style = Paint.Style.FILL; p.shader = null; p.color = renk
        c.drawPath(Path().apply {
            addCircle(x, y, r, Path.Direction.CW)
            op(Path().apply { addCircle(x + r * 0.4f, y - r * 0.2f, r * 0.85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }, p)
        yildiz(c, x + r * 0.95f, y - r * 0.45f, r * 0.22f, renk)
    }

    private fun yildiz(c: Canvas, x: Float, y: Float, r: Float, renk: Int, kose: Int = 5) {
        p.style = Paint.Style.FILL; p.color = renk
        c.drawPath(Path().apply {
            for (i in 0 until kose * 2) {
                val a = Math.PI * i / kose - Math.PI / 2
                val rr = if (i % 2 == 0) r else r * 0.45f
                val px = x + (rr * cos(a)).toFloat(); val py = y + (rr * sin(a)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }, p)
    }

    /** Sekiz köşeli yıldız (geometrik desen için) */
    private fun sekizKose(c: Canvas, x: Float, y: Float, r: Float) {
        c.drawRect(x - r, y - r, x + r, y + r, p)
        c.save(); c.rotate(45f, x, y); c.drawRect(x - r, y - r, x + r, y + r, p); c.restore()
    }

    private fun fener(c: Canvas, x: Float, ip: Float, boy: Float) {
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = Color.parseColor("#C9A44C")
        c.drawLine(x, 0f, x, ip, p)
        // ışık
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(x, ip + boy * 0.55f, boy * 1.6f, Color.parseColor("#66FFD27A"), 0, Shader.TileMode.CLAMP)
        c.drawCircle(x, ip + boy * 0.55f, boy * 1.6f, p); p.shader = null
        val g = boy * 0.32f
        val govde = Path().apply {
            moveTo(x - g * 0.45f, ip + boy * 0.12f); lineTo(x + g * 0.45f, ip + boy * 0.12f)
            lineTo(x + g, ip + boy * 0.45f); lineTo(x + g * 0.75f, ip + boy * 0.85f)
            lineTo(x - g * 0.75f, ip + boy * 0.85f); lineTo(x - g, ip + boy * 0.45f); close()
        }
        p.shader = LinearGradient(x, ip, x, ip + boy, Color.parseColor("#FFE7A3"), Color.parseColor("#F29E38"), Shader.TileMode.CLAMP)
        c.drawPath(govde, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = Color.parseColor("#8A5A14"); c.drawPath(govde, p)
        c.drawLine(x, ip + boy * 0.12f, x, ip + boy * 0.85f, p)
        p.style = Paint.Style.FILL; p.color = Color.parseColor("#8A5A14")
        c.drawPath(Path().apply { moveTo(x - g * 0.5f, ip + boy * 0.12f); lineTo(x, ip); lineTo(x + g * 0.5f, ip + boy * 0.12f); close() }, p)
        c.drawRect(x - g * 0.6f, ip + boy * 0.85f, x + g * 0.6f, ip + boy * 0.92f, p)
    }

    private fun duzen(s: String, w: Int, boyut: Float, renk: Int, tf: Typeface, golge: Boolean = false): android.text.StaticLayout {
        val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = boyut; color = renk; typeface = tf
            if (golge) setShadowLayer(4 * d, 0f, 2 * d, 0x55000000)
        }
        return android.text.StaticLayout.Builder.obtain(s, 0, s.length, tp, w)
            .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.12f).setIncludePad(false).build()
    }

    private fun ayrac(c: Canvas, cx: Float, y: Float, gen: Float, renk: Int) {
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = renk
        c.drawLine(cx - gen / 2, y, cx - 10 * d, y, p); c.drawLine(cx + 10 * d, y, cx + gen / 2, y, p)
        p.style = Paint.Style.FILL
        c.drawPath(Path().apply { moveTo(cx, y - 5 * d); lineTo(cx + 5 * d, y); lineTo(cx, y + 5 * d); lineTo(cx - 5 * d, y); close() }, p)
    }

    /** Paylaşım ayarları: zemini karartma (0–0.8) ve bulanıklaştırma (0–1) */
    var karartma = 0f
        set(v) { field = v; invalidate() }
    var bulaniklik = 0f
        set(v) { field = v; invalidate() }

    private var baslikRenk = 0; private var mesajRenk = 0; private var altRenk = 0; private var arapRenk = 0
    private var baslikFont: Typeface = Typeface.SERIF; private var mesajFont: Typeface = Typeface.SERIF; private var baslikOlcek = 0.13f
    private var metinX = 0.11f; private var metinGen = 0.78f; private var dikeyKay = 0f; private var golge = false

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val yol = Path().apply { addRoundRect(RectF(0f, 0f, w, h), 22 * d, 22 * d, Path.Direction.CW) }
        c.save(); c.clipPath(yol)
        if (bulaniklik > 0.01f) {
            // küçük çizip büyütmek: zemin bulanıklaşır, yazılar keskin kalır
            val o = 1f / (1f + bulaniklik * 14f)
            val bmp = Bitmap.createBitmap(maxOf(1, (w * o).toInt()), maxOf(1, (h * o).toInt()), Bitmap.Config.ARGB_8888)
            val bc = Canvas(bmp); bc.scale(o, o)
            zemin(bc, w, h)
            c.drawBitmap(bmp, null, RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            bmp.recycle()
        } else zemin(c, w, h)
        if (karartma > 0.01f) {
            c.drawColor(Color.argb((karartma * 255).toInt(), 0, 0, 0))
            if (karartma > 0.3f && stil in setOf(0, 3, 4, 7)) {
                // açık tasarım karartılınca yazılar açık renge döner
                baslikRenk = Color.WHITE; mesajRenk = Color.parseColor("#F4F4F4"); arapRenk = Color.parseColor("#F2D58A")
                altRenk = Color.parseColor("#E6E6E6"); golge = true
            }
        }
        yazilar(c, w, h)
        c.restore()
    }

    private fun zemin(c: Canvas, w: Float, h: Float) {
        p.style = Paint.Style.FILL; p.shader = null; p.alpha = 255
        baslikFont = elYazisi; mesajFont = cormorant; baslikOlcek = 0.13f
        metinX = 0.11f; metinGen = 0.78f; dikeyKay = 0f; golge = false
        when (stil) {
            0 -> { // Bahar: suluboya ve çiçek dalı
                p.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#FBF6EA"), Color.parseColor("#EFE6D0"), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                for ((x, y, r) in listOf(Triple(0.8f, 0.15f, 0.35f), Triple(0.9f, 0.85f, 0.3f), Triple(0.2f, 0.9f, 0.25f))) {
                    p.shader = RadialGradient(w * x, h * y, w * r, Color.parseColor("#33C9B98E"), 0, Shader.TileMode.CLAMP)
                    c.drawCircle(w * x, h * y, w * r, p)
                }
                p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = Color.parseColor("#7A5A3A")
                c.drawPath(Path().apply { moveTo(0f, h * 0.05f); quadTo(w * 0.25f, h * 0.12f, w * 0.42f, h * 0.02f) }, p)
                c.drawPath(Path().apply { moveTo(0f, h * 0.05f); quadTo(w * 0.12f, h * 0.25f, w * 0.06f, h * 0.45f) }, p)
                val yesil = Color.parseColor("#8FA88A")
                for ((x, y, a) in listOf(Triple(0.15f, 0.08f, 20f), Triple(0.3f, 0.06f, -30f), Triple(0.08f, 0.22f, 70f), Triple(0.1f, 0.35f, 110f), Triple(0.38f, 0.04f, 15f)))
                    yaprak(c, w * x, h * y, w * 0.11f, a, yesil)
                for ((x, y, r) in listOf(Triple(0.12f, 0.12f, 0.07f), Triple(0.26f, 0.1f, 0.055f), Triple(0.07f, 0.29f, 0.06f), Triple(0.36f, 0.08f, 0.04f), Triple(0.04f, 0.42f, 0.04f)))
                    cicek(c, w * x, h * y, w * r, Color.parseColor("#FFFDF7"))
                // sağ alt köşeye küçük dal
                for ((x, y, a) in listOf(Triple(0.9f, 0.92f, 200f), Triple(0.82f, 0.96f, 170f), Triple(0.95f, 0.82f, 250f)))
                    yaprak(c, w * x, h * y, w * 0.09f, a, yesil)
                cicek(c, w * 0.9f, h * 0.9f, w * 0.05f, Color.parseColor("#FFFDF7"))
                baslikRenk = Color.parseColor("#2E5B45"); mesajRenk = Color.parseColor("#2A2620"); altRenk = Color.parseColor("#A08A5C"); arapRenk = Color.parseColor("#A0783C")
                metinX = 0.2f; metinGen = 0.72f; dikeyKay = h * 0.05f
            }
            1 -> { // Zümrüt: yeşil zemin, çift altın çerçeve, hilal
                p.shader = RadialGradient(w / 2, h * 0.35f, h * 0.8f, Color.parseColor("#13644F"), Color.parseColor("#04201A"), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                p.style = Paint.Style.STROKE; p.color = Color.parseColor("#C9A44C")
                p.strokeWidth = 2 * d; c.drawRoundRect(RectF(14 * d, 14 * d, w - 14 * d, h - 14 * d), 14 * d, 14 * d, p)
                p.strokeWidth = 1 * d; c.drawRoundRect(RectF(20 * d, 20 * d, w - 20 * d, h - 20 * d), 10 * d, 10 * d, p)
                for ((x, y) in listOf(14f to 14f, w / d - 14f to 14f, 14f to h / d - 14f, w / d - 14f to h / d - 14f)) yildiz(c, x * d, y * d, 7 * d, Color.parseColor("#E9C46A"), 8)
                hilal(c, w / 2, h * 0.14f, w * 0.06f, Color.parseColor("#E9C46A"))
                baslikRenk = Color.parseColor("#F2D16B"); mesajRenk = Color.parseColor("#F3EEDF"); altRenk = Color.parseColor("#C9A44C"); arapRenk = Color.parseColor("#E9C46A")
                baslikFont = playfair; baslikOlcek = 0.1f; mesajFont = cormorantItalik; dikeyKay = h * 0.03f
            }
            2 -> { // Gece: yıldızlı gök ve cami silueti
                p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#0A1230"), Color.parseColor("#1B2A5A"), Color.parseColor("#3B3566")), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                val rnd = java.util.Random(11)
                for (i in 0 until 70) { p.color = Color.argb(50 + rnd.nextInt(140), 255, 255, 255); c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.6f, (0.5f + rnd.nextFloat() * 1.3f) * d, p) }
                p.shader = RadialGradient(w * 0.78f, h * 0.13f, w * 0.25f, Color.parseColor("#44F2D16B"), 0, Shader.TileMode.CLAMP)
                c.drawCircle(w * 0.78f, h * 0.13f, w * 0.25f, p); p.shader = null
                hilal(c, w * 0.78f, h * 0.13f, w * 0.075f, Color.parseColor("#F6DD8A"))
                p.color = Color.parseColor("#0B1024")
                val kx = w / 2; val kr = w * 0.17f; val t = h; val taban = t - h * 0.07f
                c.drawPath(Path().apply {
                    moveTo(0f, t); lineTo(0f, taban); lineTo(kx - kr, taban)
                    cubicTo(kx - kr, taban - kr * 1.25f, kx + kr, taban - kr * 1.25f, kx + kr, taban)
                    lineTo(w, taban); lineTo(w, t); close()
                }, p)
                for (mx in floatArrayOf(kx - kr * 1.6f, kx + kr * 1.5f)) {
                    c.drawRect(mx, t - h * 0.3f, mx + kr * 0.1f, t, p)
                    c.drawPath(Path().apply { moveTo(mx - kr * 0.02f, t - h * 0.3f); lineTo(mx + kr * 0.05f, t - h * 0.36f); lineTo(mx + kr * 0.12f, t - h * 0.3f); close() }, p)
                }
                baslikRenk = Color.parseColor("#F2C94C"); mesajRenk = Color.parseColor("#F4F1E6"); altRenk = Color.parseColor("#AFC0E8"); arapRenk = Color.parseColor("#F2C94C")
                mesajFont = cormorantItalik; dikeyKay = -h * 0.04f; golge = true
            }
            3 -> { // İznik: çini bantlar
                c.drawColor(Color.parseColor("#FBF6E8"))
                val bmp = desen ?: runCatching { BitmapFactory.decodeResource(resources, R.drawable.sure_baslik_zemin) }.getOrNull().also { desen = it }
                val bh = w * 416f / 1884f
                if (bmp != null) {
                    // yalnız kenar desenleri: ortadaki kartuş yerine yan bölümleri kullan
                    val sol = Rect(0, 0, (bmp.width * 0.32f).toInt(), bmp.height)
                    val sag = Rect((bmp.width * 0.68f).toInt(), 0, bmp.width, bmp.height)
                    val yarim = w / 2
                    c.drawBitmap(bmp, sol, RectF(0f, 0f, yarim, bh), p); c.drawBitmap(bmp, sag, RectF(yarim, 0f, w, bh), p)
                    c.save(); c.rotate(180f, w / 2, h - bh / 2)
                    c.drawBitmap(bmp, sol, RectF(0f, h - bh, yarim, h), p); c.drawBitmap(bmp, sag, RectF(yarim, h - bh, w, h), p)
                    c.restore()
                }
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = Color.parseColor("#2C5AA0")
                c.drawRoundRect(RectF(w * 0.07f, bh + 8 * d, w * 0.93f, h - bh - 8 * d), 16 * d, 16 * d, p)
                baslikRenk = Color.parseColor("#1D3E7A"); mesajRenk = Color.parseColor("#2A2A35"); altRenk = Color.parseColor("#2C5AA0"); arapRenk = Color.parseColor("#2A8FA0")
                baslikFont = playfairDuz; baslikOlcek = 0.095f
            }
            4 -> { // Mihrap: gül kurusu, altın kemer
                p.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#FBE9E7"), Color.parseColor("#F1C9C8"), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                val l = w * 0.1f; val r = w * 0.9f; val alt = h * 0.92f; val omuz = h * 0.36f
                val kemer = Path().apply {
                    moveTo(l, alt); lineTo(l, omuz)
                    cubicTo(l, h * 0.16f, w / 2 - w * 0.1f, h * 0.12f, w / 2, h * 0.05f)
                    cubicTo(w / 2 + w * 0.1f, h * 0.12f, r, h * 0.16f, r, omuz)
                    lineTo(r, alt); close()
                }
                p.color = Color.parseColor("#FFF8F4"); c.drawPath(kemer, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * d; p.color = Color.parseColor("#C9A44C"); c.drawPath(kemer, p)
                c.save(); c.scale(0.93f, 0.95f, w / 2, alt); p.strokeWidth = 1 * d; c.drawPath(kemer, p); c.restore()
                fener(c, w / 2, h * 0.11f, w * 0.13f)
                for ((x, y, a) in listOf(Triple(0.05f, 0.95f, -60f), Triple(0.12f, 0.98f, -20f), Triple(0.95f, 0.95f, 240f), Triple(0.88f, 0.98f, 200f)))
                    yaprak(c, w * x, h * y, w * 0.1f, a, Color.parseColor("#9DB39A"))
                cicek(c, w * 0.08f, h * 0.93f, w * 0.045f, Color.parseColor("#E8A3A8")); cicek(c, w * 0.92f, h * 0.93f, w * 0.045f, Color.parseColor("#E8A3A8"))
                baslikRenk = Color.parseColor("#8C3B4A"); mesajRenk = Color.parseColor("#3A2A2D"); altRenk = Color.parseColor("#A0707A"); arapRenk = Color.parseColor("#B08A3C")
                metinX = 0.15f; metinGen = 0.7f; dikeyKay = h * 0.08f
            }
            5 -> { // Yıldız: lacivert geometrik desen
                c.drawColor(Color.parseColor("#0E1A3D"))
                p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = Color.argb(45, 226, 190, 114)
                val adim = w / 5
                var yy = 0f
                while (yy < h + adim) { var xx = 0f; while (xx < w + adim) { sekizKose(c, xx, yy, adim * 0.32f); xx += adim }; yy += adim }
                p.style = Paint.Style.FILL
                p.shader = RadialGradient(w / 2, h / 2, w * 0.55f, Color.parseColor("#F21A2B5E"), Color.parseColor("#001A2B5E"), Shader.TileMode.CLAMP)
                c.drawCircle(w / 2, h / 2, w * 0.55f, p); p.shader = null
                p.style = Paint.Style.STROKE; p.color = Color.parseColor("#E2BE72"); p.strokeWidth = 1.6f * d
                c.drawCircle(w / 2, h / 2, w * 0.44f, p); p.strokeWidth = 0.8f * d; c.drawCircle(w / 2, h / 2, w * 0.42f, p)
                p.style = Paint.Style.FILL
                for (i in 0 until 16) { val a = i * Math.PI / 8; yildiz(c, w / 2 + (w * 0.44f * cos(a)).toFloat(), h / 2 + (w * 0.44f * sin(a)).toFloat(), 4 * d, Color.parseColor("#E2BE72"), 4) }
                baslikRenk = Color.parseColor("#F2D58A"); mesajRenk = Color.parseColor("#EEF0FA"); altRenk = Color.parseColor("#C9A44C"); arapRenk = Color.parseColor("#E2BE72")
                baslikFont = playfair; baslikOlcek = 0.09f; mesajFont = cormorantItalik; metinX = 0.17f; metinGen = 0.66f
            }
            6 -> { // Fener: gün batımı ve asılı fenerler
                p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#2B1B4A"), Color.parseColor("#7A2E5A"), Color.parseColor("#D9603B"), Color.parseColor("#F4A259")), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                fener(c, w * 0.18f, h * 0.06f, w * 0.15f); fener(c, w * 0.5f, h * 0.12f, w * 0.12f); fener(c, w * 0.82f, h * 0.04f, w * 0.16f)
                p.color = Color.parseColor("#3A1830"); p.alpha = 200
                c.drawPath(Path().apply {
                    moveTo(0f, h); lineTo(0f, h * 0.9f); quadTo(w * 0.25f, h * 0.86f, w * 0.5f, h * 0.9f); quadTo(w * 0.75f, h * 0.94f, w, h * 0.88f); lineTo(w, h); close()
                }, p); p.alpha = 255
                baslikRenk = Color.parseColor("#FFF1D6"); mesajRenk = Color.parseColor("#FFF7EA"); altRenk = Color.parseColor("#FFE2B8"); arapRenk = Color.parseColor("#FFD27A")
                mesajFont = cormorantItalik; dikeyKay = h * 0.08f; golge = true
            }
            else -> { // Sade: büyük Arapça filigran
                c.drawColor(Color.parseColor("#FFFDF8"))
                p.style = Paint.Style.STROKE; p.color = Color.parseColor("#C9A44C")
                p.strokeWidth = 1.2f * d; c.drawRect(16 * d, 16 * d, w - 16 * d, h - 16 * d, p)
                p.strokeWidth = 0.6f * d; c.drawRect(21 * d, 21 * d, w - 21 * d, h - 21 * d, p)
                if (arapca.isNotEmpty() && arapca.length <= 40) {
                    val l = duzen(arapca, (w * 0.95f).toInt(), w * 0.2f, Color.argb(22, 31, 107, 74), arapFont)
                    c.save(); c.translate(w * 0.025f, (h - l.height) / 2); l.draw(c); c.restore()
                }
                baslikRenk = Color.parseColor("#1F6B4A"); mesajRenk = Color.parseColor("#2B2B2B"); altRenk = Color.parseColor("#B08A3C"); arapRenk = Color.parseColor("#B08A3C")
                baslikFont = playfairDuz; baslikOlcek = 0.095f
            }
        }
    }

    private fun yazilar(c: Canvas, w: Float, h: Float) {
        // ---- yazılar (uzun metinler sığana kadar küçültülür)
        val gen = (w * metinGen).toInt(); val x = w * metinX; val cx = x + gen / 2f
        val bantH = if (stil == 3) w * 416f / 1884f + 14 * d else 0f
        val sigma = (h - 2 * bantH) * (if (stil == 4 || stil == 6) 0.68f else 0.8f) - 40 * d
        // Sade tasarımda Arapça filigran olarak arkada; uzun Arapça metinde (ayet, dua) yine metin olarak da yazılır
        val arapYaz = arapca.isNotEmpty() && (stil != 7 || arapca.length > 40 || arapBuyuk)
        var olcek = 1f
        var ar: android.text.StaticLayout? = null; var ok: android.text.StaticLayout? = null
        var bl: android.text.StaticLayout; var ml: android.text.StaticLayout; var kl: android.text.StaticLayout? = null
        var bosluk: Float; var toplam: Float
        var deneme = 0
        while (true) {
            bosluk = 14 * d * olcek
            ar = if (arapYaz) duzen(arapca, gen, w * (if (arapBuyuk) 0.16f else 0.058f) * olcek, arapRenk, arapFont, golge) else null
            ok = if (okunus.isNotEmpty()) duzen(okunus, gen, w * 0.042f * olcek, (mesajRenk and 0x00FFFFFF) or 0xBB000000.toInt(), cormorantItalik, golge) else null
            bl = duzen(baslik, gen, w * baslikOlcek * olcek, baslikRenk, baslikFont, golge)
            ml = duzen(mesaj, gen, w * 0.064f * olcek, mesajRenk, mesajFont, golge)
            kl = if (kaynak.isNotEmpty()) duzen(kaynak, gen, w * 0.036f * olcek, (altRenk and 0x00FFFFFF) or 0xEE000000.toInt(), cormorantItalik, golge) else null
            toplam = (ar?.height?.plus(bosluk) ?: 0f).toFloat() + (ok?.height?.plus(bosluk) ?: 0f).toFloat() +
                bl.height + bosluk * 2 + ml.height + (kl?.height?.plus(bosluk) ?: 0f).toFloat()
            if (toplam <= sigma || ++deneme > 12) break
            olcek *= 0.9f
        }
        var y = (h - toplam) / 2 + dikeyKay * (if (toplam > h * 0.6f) 0.3f else 1f)
        ar?.let { c.save(); c.translate(x, y); it.draw(c); c.restore(); y += it.height + bosluk }
        ok?.let { c.save(); c.translate(x, y); it.draw(c); c.restore(); y += it.height + bosluk }
        c.save(); c.translate(x, y); bl.draw(c); c.restore(); y += bl.height + bosluk
        ayrac(c, cx, y, gen * 0.45f, (baslikRenk and 0x00FFFFFF) or 0xAA000000.toInt()); y += bosluk
        c.save(); c.translate(x, y); ml.draw(c); c.restore(); y += ml.height + bosluk
        kl?.let { c.save(); c.translate(x, y); it.draw(c); c.restore() }
        val alt = duzen("Ezan Vaktim · Google Play'de\nInstagram · @kabulkapisi", w.toInt(), w * 0.028f, altRenk, Typeface.create("sans-serif-medium", Typeface.NORMAL))
        val altY = when (stil) { 3 -> h - w * 416f / 1884f - 8 * d - alt.height - 6 * d; 4 -> h * 0.965f - alt.height; else -> h - 19 * d - alt.height }
        c.save(); c.translate(0f, altY); alt.draw(c); c.restore()
        // "Instagram · @kabulkapisi" satırının yeri: dokununca Instagram açılır
        if (alt.lineCount > 1) {
            val yg = alt.getLineWidth(1) / 2 + 12 * d
            instaAlan.set(w / 2 - yg, altY + alt.getLineTop(1) - 8 * d, w / 2 + yg, altY + alt.getLineBottom(1) + 10 * d)
        }
    }

    private val instaAlan = RectF()
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        // küçük önizlemelerde (tasarım seçimi) dokunma normal çalışır
        if (width < 200 * d || instaAlan.isEmpty || !instaAlan.contains(e.x, e.y)) return super.onTouchEvent(e)
        if (e.action == android.view.MotionEvent.ACTION_UP) {
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Dualar.INSTAGRAM))) }
        }
        return true
    }
}

/** Seri halkası: günlük hedefin dolum oranı, ortada hilal ve yıldız. */
class AlevHalka(ctx: Context, private val oran: Float, private val renk: Int, private val bos: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9 * d; strokeCap = Paint.Cap.ROUND }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy) - 7 * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        p.color = bos; c.drawArc(rect, 0f, 360f, false, p)
        p.color = Color.parseColor("#F5B400"); c.drawArc(rect, -90f, 360f * oran.coerceIn(0f, 1f), false, p)
        // Ortada alev yerine hilal ve yıldız (hedef dolunca tam parlak)
        val dolu = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#E9A800"); alpha = if (oran >= 1f) 255 else 120 }
        val hr = r * 0.46f; val hx = cx - r * 0.06f
        val hilal = Path().apply {
            addCircle(hx, cy, hr, Path.Direction.CW)
            op(Path().apply { addCircle(hx + hr * 0.42f, cy - hr * 0.18f, hr * 0.82f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }
        c.drawPath(hilal, dolu)
        // beş köşeli yıldız: hilalin açık tarafında
        val sx = hx + hr * 0.62f; val sy = cy - hr * 0.12f; val dr = hr * 0.34f
        val yildiz = Path()
        for (i in 0 until 10) {
            val a = Math.toRadians((-90 + i * 36).toDouble()); val rr = if (i % 2 == 0) dr else dr * 0.42f
            val px = sx + (rr * kotlin.math.cos(a)).toFloat(); val py = sy + (rr * kotlin.math.sin(a)).toFloat()
            if (i == 0) yildiz.moveTo(px, py) else yildiz.lineTo(px, py)
        }
        yildiz.close(); c.drawPath(yildiz, dolu)
    }
}

/** Basit sütun grafiği (0..1 oranlar). */
class IlerlemeGrafik(ctx: Context, private val oranlar: List<Float>, private val etiketler: List<String>,
                     private val renk: Int, private val yaziRenk: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val sol = 34 * d; val alt = 22 * d; val ust = 8 * d
        val w = width - sol; val h = height - alt - ust
        p.textSize = 10.5f * d; p.color = yaziRenk; p.textAlign = Paint.Align.RIGHT
        for (k in 0..4) {
            val y = ust + h - h * k / 4f
            c.drawText("%${k * 25}", sol - 6 * d, y + 4 * d, p)
            p.strokeWidth = 1 * d; p.alpha = 50; c.drawLine(sol, y, width.toFloat(), y, p); p.alpha = 255
        }
        val n = oranlar.size
        val bw = w / n
        p.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val x = sol + bw * i + bw * 0.15f
            val bh = h * oranlar[i].coerceIn(0f, 1f)
            p.shader = LinearGradient(0f, ust + h - bh, 0f, ust + h, (renk and 0x00FFFFFF) or 0x66000000, (renk and 0x00FFFFFF) or 0x10000000, Shader.TileMode.CLAMP)
            c.drawRect(x, ust + h - bh, x + bw * 0.7f, ust + h, p)
            p.shader = null; p.color = renk; p.strokeWidth = 2.5f * d
            if (bh > 0) c.drawLine(x, ust + h - bh, x + bw * 0.7f, ust + h - bh, p)
            p.color = yaziRenk; c.drawText(etiketler[i], x + bw * 0.35f, height - 6 * d, p)
        }
    }
}

/** Kutlama konfetisi: yukarıdan patlayıp süzülen renkli kağıtlar. */
class KonfetiView(ctx: Context, private val bitince: () -> Unit) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val renkler = intArrayOf(0xFFE5484D.toInt(), 0xFFF5B400.toInt(), 0xFF3DD68C.toInt(), 0xFF2F80ED.toInt(),
        0xFFB45CE6.toInt(), 0xFFFF8A3D.toInt(), 0xFF22C3E6.toInt(), 0xFFFF5FA2.toInt())
    private class Parca(var x: Float, var y: Float, var vx: Float, var vy: Float, var aci: Float, val donus: Float,
                        val w: Float, val h: Float, val renk: Int, val yuvarlak: Boolean, val faz: Float)
    private val parcalar = ArrayList<Parca>()
    private var bas = 0L
    private val sure = 4200L
    private val r = java.util.Random()

    private fun patlat(cx: Float, cy: Float, n: Int) {
        repeat(n) {
            val a = Math.toRadians(-90.0 + (r.nextFloat() - 0.5) * 140).toFloat()
            val hiz = (9 + r.nextFloat() * 14) * d
            parcalar.add(Parca(cx, cy, cos(a) * hiz, sin(a) * hiz, r.nextFloat() * 360, (r.nextFloat() - 0.5f) * 24,
                (5 + r.nextFloat() * 6) * d, (9 + r.nextFloat() * 8) * d, renkler[r.nextInt(renkler.size)], r.nextInt(5) == 0, r.nextFloat() * 6))
        }
    }

    override fun onDraw(c: Canvas) {
        if (bas == 0L) {
            bas = System.currentTimeMillis()
            patlat(width * 0.2f, height * 0.75f, 90); patlat(width * 0.8f, height * 0.75f, 90); patlat(width * 0.5f, height * 0.55f, 70)
        }
        val t = System.currentTimeMillis() - bas
        val solma = if (t > sure - 900) ((sure - t) / 900f).coerceIn(0f, 1f) else 1f
        for (q in parcalar) {
            q.vy += 0.42f * d; q.vx *= 0.985f; q.vy = min(q.vy, 5.5f * d)
            q.x += q.vx + sin((t / 260f) + q.faz) * 0.8f * d; q.y += q.vy; q.aci += q.donus
            p.color = q.renk; p.alpha = (255 * solma).toInt()
            c.save(); c.translate(q.x, q.y); c.rotate(q.aci)
            val olcek = abs(cos(Math.toRadians((q.aci * 2).toDouble()))).toFloat().coerceAtLeast(0.2f)
            if (q.yuvarlak) c.drawCircle(0f, 0f, q.w * 0.6f, p)
            else c.drawRect(-q.w / 2, -q.h / 2 * olcek, q.w / 2, q.h / 2 * olcek, p)
            c.restore()
        }
        if (t < sure) postInvalidateOnAnimation() else post { bitince() }
    }
}

/** Sayfa sayfa kayan, kendiliğinden ilerleyen kart şeridi (elle de kaydırılabilir).
 *  Yüksekliği o an görünen kartın boyuna göre yumuşakça değişir. */
class SayfaliKaydirici(ctx: Context, private val aralikMs: Long = 6000, private val maxOran: Float = 0.38f, private val degisken: Boolean = false) : android.widget.HorizontalScrollView(ctx) {
    val ic = android.widget.LinearLayout(ctx).apply {
        orientation = android.widget.LinearLayout.HORIZONTAL; isBaselineAligned = false; gravity = android.view.Gravity.TOP
    }
    var sayfaDegisti: ((Int) -> Unit)? = null
    /** Yana her kayışta çağrılır (görünür olan sayfa o an hazırlansın) */
    var kaydi: (() -> Unit)? = null
    var sayfa = 0; private set
    /** İlk yerleşimde (ve ekran dönünce) kaydırmadan bu sayfada durulur */
    private var yerlestir = false
    fun basla(i: Int) { sayfa = i; yerlestir = true }
    private var sonDokunma = 0L
    private var basX = 0f; private var basY = 0f; private var basScroll = 0
    private var yatayKaydirma = false
    private val esik = android.view.ViewConfiguration.get(ctx).scaledTouchSlop
    private var gorunenH = 0
    private var animator: android.animation.ValueAnimator? = null
    private val adim = object : Runnable {
        override fun run() {
            val n = ic.childCount
            if (n > 1 && android.os.SystemClock.uptimeMillis() - sonDokunma > aralikMs) git((sayfa + 1) % n)
            postDelayed(this, aralikMs)
        }
    }

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        addView(ic, LayoutParams(-2, -2))
    }

    fun ekle(v: View) { ic.addView(v, android.widget.LinearLayout.LayoutParams(if (width > 0) width else 1, -2)) }

    /** Tüm kartlar aynı boyda: en uzun kart kadar, ama ekranın en fazla %46'sı */
    private var sabitH = 0

    /** Değişken yükseklik: her sayfa kendi boyunda, geçişte yükseklik yumuşakça değişir */
    private var sayfaH = IntArray(0)
    private var yukAnim: android.animation.ValueAnimator? = null

    fun git(i: Int) {
        val n = ic.childCount; if (n == 0) return
        sayfa = ((i % n) + n) % n
        smoothScrollTo(sayfa * width, 0)
        if (degisken && sayfa < sayfaH.size && gorunenH > 0 && sayfaH[sayfa] != gorunenH) {
            yukAnim?.cancel()
            yukAnim = android.animation.ValueAnimator.ofInt(gorunenH, sayfaH[sayfa]).apply {
                duration = 260
                addUpdateListener { gorunenH = it.animatedValue as Int; requestLayout() }
                start()
            }
        }
        sayfaDegisti?.invoke(sayfa)
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val gen = MeasureSpec.getSize(wSpec)
        if (degisken) {
            if (sayfaH.size != ic.childCount) sayfaH = IntArray(ic.childCount)
            for (k in 0 until ic.childCount) {
                val c = ic.getChildAt(k)
                c.layoutParams.height = -2
                val g = if (gen > 0) gen else maxOf(1, c.layoutParams.width)
                if (gen > 0 && c.layoutParams.width != gen) { c.layoutParams.width = gen; ic.forceLayout() }
                c.measure(MeasureSpec.makeMeasureSpec(g, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
                sayfaH[k] = c.measuredHeight
            }
            if (yukAnim?.isRunning != true) gorunenH = sayfaH.getOrElse(sayfa) { 0 }
            super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(gorunenH, MeasureSpec.EXACTLY))
            setMeasuredDimension(measuredWidth, gorunenH)
            return
        }
        var enUzun = 0
        for (k in 0 until ic.childCount) {
            val c = ic.getChildAt(k)
            val g = if (gen > 0) gen else maxOf(1, c.layoutParams.width)
            c.measure(MeasureSpec.makeMeasureSpec(g, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            enUzun = maxOf(enUzun, c.measuredHeight)
        }
        sabitH = minOf(enUzun, (resources.displayMetrics.heightPixels * maxOran).toInt())
        // her kart aynı boya uzar (içindeki kart match_parent)
        for (k in 0 until ic.childCount) {
            val c = ic.getChildAt(k)
            c.layoutParams.height = sabitH
            // kısa kartın içeriği ortalansın
            ((c as? android.view.ViewGroup)?.getChildAt(0) as? android.widget.LinearLayout)?.let { it.gravity = it.gravity or android.view.Gravity.CENTER_VERTICAL }
        }
        super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(sabitH, MeasureSpec.EXACTLY))
        setMeasuredDimension(measuredWidth, sabitH)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && w != ow) yerlestir = true
        if (w > 0 && w != ow) post {
            for (i in 0 until ic.childCount) ic.getChildAt(i).layoutParams.width = w
            ic.requestLayout(); scrollTo(sayfa * w, 0)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (yerlestir && width > 0 && ic.width >= ic.childCount * width) { yerlestir = false; scrollTo(sayfa * width, 0) }
    }

    override fun onScrollChanged(l: Int, t: Int, ol: Int, ot: Int) { super.onScrollChanged(l, t, ol, ot); kaydi?.invoke() }

    override fun onInterceptTouchEvent(e: android.view.MotionEvent): Boolean {
        sonDokunma = android.os.SystemClock.uptimeMillis()
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { basX = e.x; basY = e.y; basScroll = scrollX; yatayKaydirma = false; animator?.cancel() }
            android.view.MotionEvent.ACTION_MOVE -> {
                val dx = Math.abs(e.x - basX); val dy = Math.abs(e.y - basY)
                if (!yatayKaydirma && dx > esik && dx > dy) {
                    yatayKaydirma = true
                    parent?.requestDisallowInterceptTouchEvent(true)   // dikey kaydırma kartı kapmasın
                }
            }
        }
        return super.onInterceptTouchEvent(e)
    }

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        sonDokunma = android.os.SystemClock.uptimeMillis()
        if (e.actionMasked == android.view.MotionEvent.ACTION_MOVE) {
            val dx = Math.abs(e.x - basX); val dy = Math.abs(e.y - basY)
            if (!yatayKaydirma && dx > esik && dx > dy) { yatayKaydirma = true; parent?.requestDisallowInterceptTouchEvent(true) }
        }
        val r = super.onTouchEvent(e)
        if (e.actionMasked == android.view.MotionEvent.ACTION_UP || e.actionMasked == android.view.MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
            if (width > 0) {
                // kısa bir sürükleme bile yeterli: genişliğin %12'si
                val fark = scrollX - basScroll
                val hedef = when {
                    fark > width * 0.12f -> basScroll / width + 1
                    fark < -width * 0.12f -> basScroll / width - 1
                    else -> Math.round(basScroll.toFloat() / width)
                }.coerceIn(0, ic.childCount - 1)
                post { git(hedef) }
            }
        }
        return r
    }

    /** Fırlatma kendi başına kaydırmasın; sayfa ACTION_UP'ta seçilir */
    override fun fling(velocityX: Int) {}

    override fun onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(adim); postDelayed(adim, aralikMs) }
    override fun onDetachedFromWindow() { removeCallbacks(adim); animator?.cancel(); yukAnim?.cancel(); super.onDetachedFromWindow() }
}

/** Oynatıcı diski: iç içe halkalar, çalarken dönen ince çizgiler. */
class DiskView(ctx: Context, private val renk: Int) : View(ctx) {
    var caliyor = false
        set(v) { field = v; invalidate() }
    var yazi = ""
    var yaziTipi: Typeface? = null
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var aci = 0f
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy) - 4 * d
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, r, intArrayOf((renk and 0x00FFFFFF) or 0x55000000, (renk and 0x00FFFFFF) or 0x10000000, 0), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        p.style = Paint.Style.STROKE
        for (k in 0 until 4) { p.color = (renk and 0x00FFFFFF) or ((0x60 - k * 0x12) shl 24); p.strokeWidth = 1.2f * d; c.drawCircle(cx, cy, r * (0.55f + k * 0.12f), p) }
        // dönen kesik halka
        c.save(); c.rotate(aci, cx, cy)
        p.color = renk; p.strokeWidth = 2.5f * d; p.strokeCap = Paint.Cap.ROUND
        val rr = r * 0.93f
        for (k in 0 until 36) { val a = k * 10f; if (k % 3 != 0) c.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), a, 4f, false, p) }
        c.restore()
        p.style = Paint.Style.FILL; p.color = (renk and 0x00FFFFFF) or 0x33000000
        c.drawCircle(cx, cy, r * 0.48f, p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.typeface = yaziTipi; p.textSize = r * 0.2f
        val g = p.measureText(yazi); if (g > r * 0.85f) p.textSize *= r * 0.85f / g
        c.drawText(yazi, cx, cy - (p.descent() + p.ascent()) / 2, p)
        if (caliyor) { aci = (aci + 0.6f) % 360f; postInvalidateOnAnimation() }
    }
}

/** Ses dalgası görünümlü ilerleme çubuğu; dokununca o noktaya sarar. */
class DalgaView(ctx: Context, private val renk: Int, private val bos: Int, private val sar: (Float) -> Unit) : View(ctx) {
    var oran = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val yukseklik = FloatArray(64) { i -> (0.3f + 0.7f * Math.abs(sin(i * 0.7) * cos(i * 0.23 + 1))).toFloat() }
    override fun onDraw(c: Canvas) {
        val n = yukseklik.size; val bw = width.toFloat() / n
        for (i in 0 until n) {
            val h = height * yukseklik[i]
            p.color = if ((i + 0.5f) / n <= oran) renk else bos
            c.drawRoundRect(RectF(i * bw + bw * 0.2f, (height - h) / 2, i * bw + bw * 0.8f, (height + h) / 2), bw * 0.3f, bw * 0.3f, p)
        }
    }
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        if (e.actionMasked == android.view.MotionEvent.ACTION_UP) sar((e.x / width).coerceIn(0f, 1f))
        return true
    }
}

/** Kelimeleri sağdan sola, satır satır dizen kap (kelime kelime meal için). */
class KelimeAkis(ctx: Context, private val bosluk: Int, private val soldan: Boolean = false) : android.view.ViewGroup(ctx) {
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val gen = MeasureSpec.getSize(wSpec)
        var x = 0; var y = 0; var satirH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.measure(MeasureSpec.makeMeasureSpec(gen, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            if (x > 0 && x + c.measuredWidth > gen) { x = 0; y += satirH + bosluk; satirH = 0 }
            x += c.measuredWidth + bosluk; satirH = maxOf(satirH, c.measuredHeight)
        }
        setMeasuredDimension(gen, y + satirH)
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val gen = r - l
        var x = 0; var y = 0; var satirH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (x > 0 && x + c.measuredWidth > gen) { x = 0; y += satirH + bosluk; satirH = 0 }
            // sağdan sola
            if (soldan) c.layout(x, y, x + c.measuredWidth, y + c.measuredHeight)
            else c.layout(gen - x - c.measuredWidth, y, gen - x, y + c.measuredHeight)
            x += c.measuredWidth + bosluk; satirH = maxOf(satirH, c.measuredHeight)
        }
    }
}


/** Günün 24 saatlik şeridi: vakit dilimleri, gecenin bölümleri ve şimdiki an */
class GunSeridi(ctx: Context, private val v: LongArray, private val yarinImsak: Long, private val israk: Long, private val kusluk: Long,
                private val simdi: Long?, private val vurgu: Int, private val yazi: Int, private val yazi2: Int, private val cizgi: Int, private val uyari: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (156 * d).toInt())

    override fun onDraw(c: Canvas) {
        val bas = v[0]; val son = yarinImsak; val top = (son - bas).toFloat()
        fun x(t: Long) = ((t - bas) / top).coerceIn(0f, 1f) * width
        val cetvelH = 20 * d; val anaUst = cetvelH + 2 * d; val anaH = 70 * d; val geceUst = anaUst + anaH + 6 * d; val geceH = 30 * d
        // Saat cetveli
        p.textSize = 10 * d; p.color = yazi2; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = false
        val z = java.time.ZoneId.systemDefault()
        var t = java.time.Instant.ofEpochMilli(bas).atZone(z).withMinute(0).withSecond(0).withNano(0).plusHours(1)
        while (t.toInstant().toEpochMilli() < son) {
            val xx = x(t.toInstant().toEpochMilli())
            p.strokeWidth = 1 * d; p.color = (yazi2 and 0x00FFFFFF) or (0x66 shl 24)
            c.drawLine(xx, cetvelH - 4 * d, xx, cetvelH, p)
            if (t.hour % 3 == 0) { p.color = yazi2; c.drawText("%02d".format(t.hour), xx, cetvelH - 7 * d, p) }
            t = t.plusHours(1)
        }
        // Ana dilimler
        val dilimler = listOf(
            Triple("Sabah", v[0], v[1]), Triple("Kerahat", v[1], israk), Triple("Kuşluk", israk, v[2]),
            Triple("Öğle", v[2], v[3]), Triple("İkindi", v[3], v[4]), Triple("Akşam", v[4], v[5]), Triple("Yatsı", v[5], son))
        dilimler.forEachIndexed { i, (ad, a, b) ->
            val x1 = x(a); val x2 = x(b)
            val icinde = simdi != null && simdi in a until b
            p.style = Paint.Style.FILL
            p.color = when {
                icinde -> vurgu
                ad == "Kerahat" -> (uyari and 0x00FFFFFF) or (0x33 shl 24)
                else -> (vurgu and 0x00FFFFFF) or ((if (i % 2 == 0) 0x2A else 0x44) shl 24)
            }
            c.drawRoundRect(RectF(x1 + 1 * d, anaUst, x2 - 1 * d, anaUst + anaH), 6 * d, 6 * d, p)
            val etiket = if (ad == "Kerahat") "" else ad
            p.color = if (icinde) Color.WHITE else yazi; p.textSize = 12 * d; p.isFakeBoldText = true
            val gen = p.measureText(etiket)
            if (etiket.isNotEmpty()) {
                if (gen < x2 - x1 - 6 * d) { p.textAlign = Paint.Align.CENTER; c.drawText(etiket, (x1 + x2) / 2, anaUst + anaH / 2 + 4 * d, p) }
                else if (x2 - x1 > 13 * d) {
                    c.save(); c.translate((x1 + x2) / 2 + 4 * d, anaUst + anaH / 2); c.rotate(-90f)
                    p.textAlign = Paint.Align.CENTER; c.drawText(etiket, 0f, 0f, p); c.restore()
                }
            }
        }
        // Gece bölümleri (akşamdan imsaka)
        val gece = son - v[4]
        p.style = Paint.Style.FILL; p.color = (yazi2 and 0x00FFFFFF) or (0x22 shl 24)
        c.drawRoundRect(RectF(x(v[4]), geceUst, x(son), geceUst + geceH), 6 * d, 6 * d, p)
        // Teheccüd: gecenin son üçte biri
        p.color = (vurgu and 0x00FFFFFF) or (0x44 shl 24)
        c.drawRoundRect(RectF(x(v[4] + gece * 2 / 3), geceUst, x(son), geceUst + geceH), 6 * d, 6 * d, p)
        p.textSize = 10.5f * d; p.isFakeBoldText = true; p.textAlign = Paint.Align.CENTER
        for ((oran, ad) in listOf(1f / 3 to "⅓", 0.5f to "½", 2f / 3 to "⅔", 5f / 6 to "Seher")) {
            val xx = x(v[4] + (gece * oran).toLong())
            p.color = vurgu; p.strokeWidth = 1.5f * d; c.drawLine(xx, geceUst, xx, geceUst + geceH, p)
            p.color = yazi; c.drawText(ad, xx, geceUst + geceH / 2 + 4 * d, p)
        }
        p.color = yazi2; p.textAlign = Paint.Align.LEFT; p.isFakeBoldText = false; p.textSize = 10.5f * d
        val gx = x(v[4]) - p.measureText("Gece") - 6 * d
        if (gx > 0) c.drawText("Gece", gx, geceUst + geceH / 2 + 4 * d, p)
        // Şimdi
        if (simdi != null && simdi in bas until son) {
            val xx = x(simdi)
            p.color = uyari; p.strokeWidth = 2.5f * d
            c.drawLine(xx, anaUst - 2 * d, xx, geceUst + geceH + 4 * d, p)
            val saat = java.time.Instant.ofEpochMilli(simdi).atZone(z).let { "%02d:%02d".format(it.hour, it.minute) }
            p.textSize = 11 * d; p.isFakeBoldText = true
            val w = p.measureText(saat) + 12 * d
            val lx = (xx - w / 2).coerceIn(0f, width - w)
            val ly = geceUst + geceH + 6 * d
            p.style = Paint.Style.FILL; c.drawRoundRect(RectF(lx, ly, lx + w, ly + 18 * d), 9 * d, 9 * d, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; c.drawText(saat, lx + w / 2, ly + 13 * d, p)
        }
    }
}

/** Ramazan köşesi başlığı: saate göre renk değiştiren gök, hilal, yıldızlar, asılı fenerler ve kavisli alt kenar. */
class RamazanGok(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val yol = Path()
    private fun renkler(): IntArray {
        val s = java.time.LocalTime.now().hour
        return when (s) {
            in 5..7 -> intArrayOf(Color.parseColor("#3E5C8A"), Color.parseColor("#E39A62"))
            in 8..15 -> intArrayOf(Color.parseColor("#2E7FA8"), Color.parseColor("#9CCBDE"))
            in 16..19 -> intArrayOf(Color.parseColor("#B4561E"), Color.parseColor("#E08A3C"))
            else -> intArrayOf(Color.parseColor("#0E1B3A"), Color.parseColor("#2A2F5E"))
        }
    }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val r = renkler()
        val kavis = 34 * d
        yol.reset(); yol.moveTo(0f, 0f); yol.lineTo(w, 0f); yol.lineTo(w, h - kavis)
        yol.quadTo(w / 2, h + kavis * 0.6f, 0f, h - kavis); yol.close()
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, r[0], r[1], Shader.TileMode.CLAMP)
        c.drawPath(yol, p); p.shader = null
        // yıldızlar
        p.color = Color.argb(150, 255, 236, 190)
        val rnd = java.util.Random(7)
        repeat(22) { c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.55f, (0.8f + rnd.nextFloat() * 1.4f) * d, p) }
        // hilal
        p.color = Color.argb(235, 255, 226, 150)
        val hx = w * 0.82f; val hy = h * 0.2f; val hr = 16 * d
        c.drawCircle(hx, hy, hr, p)
        p.color = r[0]; c.drawCircle(hx + hr * 0.45f, hy - hr * 0.2f, hr * 0.85f, p)
        // asılı fenerler
        fun fener(x: Float, ip: Float, boy: Float) {
            p.color = Color.argb(160, 255, 214, 140); p.strokeWidth = 1.4f * d; p.style = Paint.Style.STROKE
            c.drawLine(x, 0f, x, ip, p)
            p.style = Paint.Style.FILL; p.color = Color.argb(225, 233, 180, 90)
            val g = boy * 0.42f
            yol.reset(); yol.moveTo(x - g * 0.5f, ip); yol.lineTo(x + g * 0.5f, ip); yol.lineTo(x + g, ip + boy * 0.3f)
            yol.lineTo(x + g * 0.8f, ip + boy); yol.lineTo(x - g * 0.8f, ip + boy); yol.lineTo(x - g, ip + boy * 0.3f); yol.close()
            c.drawPath(yol, p)
            p.color = Color.argb(200, 255, 240, 200); c.drawCircle(x, ip + boy * 0.6f, g * 0.38f, p)
        }
        fener(w * 0.1f, h * 0.38f, 34 * d); fener(w * 0.22f, h * 0.22f, 26 * d); fener(w * 0.9f, h * 0.45f, 32 * d)
        p.style = Paint.Style.FILL
    }
}
