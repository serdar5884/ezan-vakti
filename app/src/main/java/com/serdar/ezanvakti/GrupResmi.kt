package com.serdar.ezanvakti

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.LruCache
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors

/**
 * Ortak hatim grup resmi. Resim 320x320 JPEG'e küçültülüp veritabanında "resimler/KOD" altında metin olarak durur;
 * grubun kendi kaydında yalnız sürüm numarası ("resim") vardır. Böylece grup listesi ve saatlik yoklama ağırlaşmaz,
 * her telefon aynı resmi bir kez indirir. Yeniden kodlandığı için konum gibi EXIF bilgileri gitmez.
 */
object GrupResmi {
    const val KENAR = 320
    /** Kurallar en çok 45000 harf kabul eder; hedef bunun epey altında */
    private const val HEDEF_BAYT = 26000

    private val bellek = LruCache<String, Bitmap>(40)
    private val havuz = Executors.newFixedThreadPool(4)
    private val ana = Handler(Looper.getMainLooper())

    // ---------- Seçilen fotoğraf ----------
    /** Fotoğrafı belleği zorlamayacak boyutta ve doğru yönde açar */
    fun ac(ctx: Context, uri: Uri): Bitmap {
        val cr = ctx.contentResolver
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0 || o.outHeight <= 0) throw RuntimeException("Bu resim açılamadı")
        var ornek = 1
        while (maxOf(o.outWidth, o.outHeight) / (ornek * 2) >= 1200) ornek *= 2
        val b = cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = ornek }) }
            ?: throw RuntimeException("Bu resim açılamadı")
        val yon = runCatching {
            cr.openInputStream(uri).use { android.media.ExifInterface(it!!).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrDefault(1)
        val m = Matrix()
        when (yon) {
            2 -> m.postScale(-1f, 1f)
            3 -> m.postRotate(180f)
            4 -> m.postScale(1f, -1f)
            5 -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            6 -> m.postRotate(90f)
            7 -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            8 -> m.postRotate(270f)
            else -> return b
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    /** Kare resmi sınırın altına inene kadar kalitesini düşürerek JPEG yapar */
    fun sikistir(kare: Bitmap): ByteArray {
        var kalite = 82
        while (true) {
            val c = ByteArrayOutputStream()
            kare.compress(Bitmap.CompressFormat.JPEG, kalite, c)
            if (c.size() <= HEDEF_BAYT || kalite <= 30) return c.toByteArray()
            kalite -= 8
        }
    }

    fun metin(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)

    /** Sunucudan gelen metni açar. Başkası yazmış olabileceği için boyutu sınırlı açılır. */
    private fun coz(b: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0 || o.outWidth > 1024 || o.outHeight > 1024) return null
        return BitmapFactory.decodeByteArray(b, 0, b.size)
    }

    // ---------- Önbellek ----------
    private fun klasor(ctx: Context) = File(ctx.cacheDir, "grup_resim").apply { mkdirs() }
    private fun dosya(ctx: Context, kod: String, t: Long) = File(klasor(ctx), "${kod}_$t.jpg")

    fun sakla(ctx: Context, kod: String, t: Long, b: ByteArray) {
        klasor(ctx).listFiles { f -> f.name.startsWith("${kod}_") }?.forEach { it.delete() }
        // Yarım kalan yazım bozuk resim bırakmasın
        val g = File(klasor(ctx), "$kod.yeni"); g.writeBytes(b); g.renameTo(dosya(ctx, kod, t))
        coz(b)?.let { bellek.put("${kod}_$t", it) }
    }

    private fun getir(ctx: Context, kod: String, t: Long): Bitmap? {
        val anahtar = "${kod}_$t"
        bellek.get(anahtar)?.let { return it }
        val d = dosya(ctx, kod, t)
        if (d.exists()) { coz(d.readBytes())?.let { bellek.put(anahtar, it); return it }; d.delete() }
        val b = Base64.decode(OrtakHatim.resimGetir(kod) ?: return null, Base64.DEFAULT)
        if (coz(b) == null) return null
        sakla(ctx, kod, t, b)
        return bellek.get(anahtar)
    }

    /** Resmi görünüme koyar; yoksa ya da indirilemezse görünüm gizli kalır. Liste resimleri beklemeden açılır. */
    fun goster(iv: ImageView, kod: String, t: Long) {
        // Bu sırada görünüme başka bir resim konursa (tag değişirse) geç gelen resim onu ezmez
        val anahtar = "${kod}_$t"; iv.tag = anahtar
        val hazir = bellek.get(anahtar)
        if (hazir != null) { iv.setImageBitmap(hazir); iv.visibility = View.VISIBLE; return }
        val ctx = iv.context.applicationContext
        havuz.execute {
            val b = runCatching { getir(ctx, kod, t) }.getOrNull()
            ana.post { if (iv.tag != anahtar) return@post; if (b != null) { iv.setImageBitmap(b); iv.visibility = View.VISIBLE } else iv.visibility = View.GONE }
        }
    }

    /** Görünümü daire biçiminde keser */
    fun daire(v: View) {
        v.outlineProvider = object : ViewOutlineProvider() { override fun getOutline(g: View, o: Outline) { o.setOval(0, 0, g.width, g.height) } }
        v.clipToOutline = true
    }
}

/** Fotoğrafı parmakla kaydırıp yakınlaştırarak daireye yerleştirme */
@SuppressLint("ViewConstructor")
class ResimKirp(ctx: Context, private val b: Bitmap) : View(ctx) {
    private val m = Matrix()
    private var olcek = 1f; private var enAz = 1f
    private var x = 0f; private var y = 0f
    private var sonX = 0f; private var sonY = 0f; private var parmak = -1
    private val boya = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val golge = Paint().apply { color = Color.argb(150, 0, 0, 0) }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = ctx.resources.displayMetrics.density * 2 }
    private val disari = Path()
    private val yakinlastir = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val yeni = (olcek * d.scaleFactor).coerceIn(enAz, enAz * 6)
            val k = yeni / olcek
            x = d.focusX - (d.focusX - x) * k; y = d.focusY - (d.focusY - y) * k; olcek = yeni
            sinirla(); invalidate(); return true
        }
    })

    init { contentDescription = "Resmi kaydırıp yakınlaştırarak daireye yerleştirin" }

    override fun onMeasure(w: Int, h: Int) {
        val g = MeasureSpec.getSize(w)
        // Yatay ekranda pencereye sığsın
        val k = minOf(g, (resources.displayMetrics.heightPixels * 0.55f).toInt())
        setMeasuredDimension(k, k)
    }

    override fun onSizeChanged(w: Int, h: Int, ew: Int, eh: Int) {
        if (w == 0) return
        enAz = maxOf(w.toFloat() / b.width, h.toFloat() / b.height)
        if (ew > 0) { val k = w.toFloat() / ew; olcek *= k; x *= k; y *= k }
        else { olcek = enAz; x = (w - b.width * olcek) / 2; y = (h - b.height * olcek) / 2 }
        sinirla()
        disari.reset(); disari.fillType = Path.FillType.EVEN_ODD
        disari.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        disari.addCircle(w / 2f, h / 2f, w / 2f - cizgi.strokeWidth / 2, Path.Direction.CW)
    }

    private fun sinirla() {
        olcek = olcek.coerceAtLeast(enAz)
        x = x.coerceIn(minOf(0f, width - b.width * olcek), 0f)
        y = y.coerceIn(minOf(0f, height - b.height * olcek), 0f)
    }

    override fun onDraw(c: Canvas) {
        m.reset(); m.postScale(olcek, olcek); m.postTranslate(x, y)
        c.drawBitmap(b, m, boya)
        c.drawPath(disari, golge)
        c.drawCircle(width / 2f, height / 2f, width / 2f - cizgi.strokeWidth / 2, cizgi)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        yakinlastir.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); parmak = e.getPointerId(0); sonX = e.x; sonY = e.y }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(parmak)
                if (i >= 0) {
                    if (!yakinlastir.isInProgress) { x += e.getX(i) - sonX; y += e.getY(i) - sonY; sinirla(); invalidate() }
                    sonX = e.getX(i); sonY = e.getY(i)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == parmak) {
                val i = if (e.actionIndex == 0) 1 else 0
                parmak = e.getPointerId(i); sonX = e.getX(i); sonY = e.getY(i)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parmak = -1
        }
        return true
    }

    /** Görünen kareyi KENAR x KENAR resim olarak verir (saydam yerler beyaz olur) */
    fun sonuc(): Bitmap {
        val k = GrupResmi.KENAR.toFloat() / width
        val s = Bitmap.createBitmap(GrupResmi.KENAR, GrupResmi.KENAR, Bitmap.Config.ARGB_8888)
        // Büyük fotoğraf tek adımda küçülünce tırtıklanmasın diye önce ara boyuta iner
        val hedef = olcek * k
        var kaynak = b; var oran = 1f
        while (hedef / oran < 0.5f) { kaynak = Bitmap.createScaledBitmap(kaynak, (kaynak.width / 2).coerceAtLeast(1), (kaynak.height / 2).coerceAtLeast(1), true); oran /= 2 }
        val mt = Matrix().apply { postScale(hedef * b.width / kaynak.width, hedef * b.height / kaynak.height); postTranslate(x * k, y * k) }
        Canvas(s).apply { drawColor(Color.WHITE); drawBitmap(kaynak, mt, boya) }
        return s
    }
}
