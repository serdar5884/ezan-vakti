package com.serdar.ezanvakti

import android.animation.ValueAnimator
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.SystemClock
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance
import android.widget.TextView

/**
 * Ezberden okurken tanınan kelimeyi harf harf açar: her harf soluk başlar, netleşir.
 * Harfler ayrı parçalara bölünmez (bitişik yazım bozulmasın); kelimenin üstünde sağdan sola ilerleyen renk geçişi kullanılır.
 */
internal class HarfAcilis(private val tv: TextView) {
    private class Kelime(val bas: Int, val bit: Int, val basla: Float, val x: FloatArray, var renkten: Int) : CharacterStyle(), UpdateAppearance {
        var renge = renkten; var renkBas = 0f
        var gizlendi = 0L
        var kalem: Shader? = null
        override fun updateDrawState(tp: TextPaint) { kalem?.let { tp.shader = it } }
    }

    private val acilan = LinkedHashMap<Int, Kelime>()
    private val gizlenen = HashMap<Int, Kelime>()
    private var saat = 0f          // geçişin kendi saati (ms); geride kalınca hızlanır
    private var sira = 0f          // sıradaki kelimenin başlayacağı an
    private var sonKare = 0L
    private var calisiyor = false

    private val kare = object : Runnable {
        override fun run() {
            if (!tv.isAttachedToWindow) { calisiyor = false; bitir(); return }
            val simdi = SystemClock.uptimeMillis()
            ilerle((simdi - sonKare).coerceIn(0, 100).toFloat()); sonKare = simdi
            if (acilan.isEmpty()) calisiyor = false else tv.postOnAnimationDelayed(this, 16)
        }
    }

    /** Gizli kelime açıldı. Geçiş kurulamazsa kelime doğrudan görünür. */
    fun ac(w: Int, bas: Int, bit: Int, renk: Int) {
        // Ara sonuçta görünüp kaybolan kelime yeniden gelirse geçiş baştan başlamaz, kaldığı yerden sürer
        val eski = gizlenen.remove(w)?.takeIf { SystemClock.uptimeMillis() - it.gizlendi < 3000 }
        val k = eski?.also { it.renkten = renk; it.renge = renk } ?: run {
            if (!ValueAnimator.areAnimatorsEnabled()) return
            val x = harfYerleri(bas, bit) ?: return
            Kelime(bas, bit, maxOf(saat, sira), x, renk).also { sira = it.basla + x.size * ADIM + ARA }
        }
        ekle(w, k)
    }

    /** Görünen kelimenin rengi değişti: [yumusak] ise eski renkten yavaşça geçer */
    fun renk(w: Int, bas: Int, bit: Int, eski: Int, yeni: Int, yumusak: Boolean) {
        var k = acilan[w]
        if (k == null) {
            if (!yumusak || !ValueAnimator.areAnimatorsEnabled()) return
            k = Kelime(bas, bit, -1e9f, floatArrayOf(1f), eski)
            ekle(w, k)
        }
        k.renkten = if (yumusak) karistir(k.renkten, k.renge, renkOrani(k)) else yeni
        k.renge = yeni; k.renkBas = saat
        ciz(k)
    }

    fun gizle(w: Int) {
        val k = acilan.remove(w) ?: return
        metin()?.removeSpan(k)
        if (k.basla >= 0) { k.gizlendi = SystemClock.uptimeMillis(); gizlenen[w] = k }
    }

    /** Bütün geçişler hemen biter, kelimeler net görünür */
    fun bitir() {
        val sp = metin()
        acilan.values.forEach { sp?.removeSpan(it) }
        acilan.clear(); gizlenen.clear(); sira = saat
    }

    private fun metin() = tv.text as? Spannable

    private fun ekle(w: Int, k: Kelime) {
        val sp = metin() ?: return
        ciz(k)
        acilan[w] = k
        sp.setSpan(k, k.bas, k.bit, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (!calisiyor) { calisiyor = true; sonKare = SystemClock.uptimeMillis(); tv.postOnAnimation(kare) }
    }

    internal fun ilerle(ms: Float) {
        // Hızlı okuyuşta bekleyen kelimeler birikirse geçiş hızlanır
        saat += ms * ((sira - saat) / BIRIKME).coerceIn(1f, 10f)
        val i = acilan.values.iterator()
        while (i.hasNext()) {
            val k = i.next()
            if (saat >= k.basla + (k.x.size - 1) * ADIM + SOLUK && renkOrani(k) >= 1f) { i.remove(); metin()?.removeSpan(k) } else ciz(k)
        }
        tv.invalidate()
    }

    private fun renkOrani(k: Kelime) = if (k.renkten == k.renge) 1f else ((saat - k.renkBas) / RENK).coerceIn(0f, 1f)

    private fun ciz(k: Kelime) {
        val rgb = karistir(k.renkten, k.renge, renkOrani(k)) and 0x00FFFFFF
        val n = k.x.size
        val renkler = IntArray(maxOf(2, n)) { i ->
            val t = ((saat - k.basla - minOf(i, n - 1) * ADIM) / SOLUK).coerceIn(0f, 1f)
            ((t * t * (3 - 2 * t) * 255).toInt() shl 24) or rgb
        }
        val sag = k.x[0]; val sol = if (n > 1) k.x[n - 1] else sag - 1f
        val yer = if (n > 1) FloatArray(n) { (sag - k.x[it]) / (sag - sol) } else floatArrayOf(0f, 1f)
        k.kalem = LinearGradient(sag, 0f, sol, 0f, renkler, yer, Shader.TileMode.CLAMP)
    }

    private fun karistir(a: Int, b: Int, o: Float): Int {
        fun k(kay: Int): Int { val x = a ushr kay and 255; val y = b ushr kay and 255; return (x + (y - x) * o).toInt() shl kay }
        return (255 shl 24) or k(16) or k(8) or k(0)
    }

    /** Harflerin (harekeleriyle birlikte) satırdaki orta noktaları, sağdan sola; bulunamazsa null */
    private fun harfYerleri(bas: Int, bit: Int): FloatArray? {
        val lay = tv.layout ?: return null
        if (tv.isLayoutRequested || bit <= bas || bit >= lay.text.length) return null
        val satir = lay.getLineForOffset(bas)
        if (lay.getLineForOffset(bit - 1) != satir || bit > lay.getLineEnd(satir)) return null
        val m = lay.text
        val harf = (bas until bit).filter { it == bas || !isaret(m[it]) }
        val kenar = harf.map { lay.getPrimaryHorizontal(it) } + if (bit < lay.getLineEnd(satir)) lay.getPrimaryHorizontal(bit) else lay.getLineLeft(satir)
        val x = FloatArray(harf.size) { (kenar[it] + kenar[it + 1]) / 2 }
        for (i in 1 until x.size) if (x[i] >= x[i - 1]) x[i] = x[i - 1] - 0.5f   // birleşik harflerde yerler çakışabilir, sıra hep sağdan sola
        return x
    }

    private fun isaret(c: Char) = c in '\u06D6'..'\u06ED' || when (Character.getType(c).toByte()) {
        Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.FORMAT -> true
        else -> false
    }

    companion object {
        const val ADIM = 85f        // harf arası
        const val SOLUK = 420f      // bir harfin soluktan nete geçişi
        const val ARA = 90f         // kelimeler arası
        const val RENK = 500f       // son okunan rengin normale dönüşü
        const val BIRIKME = 1200f   // bundan fazla bekleyen birikirse hızlanır
    }
}
