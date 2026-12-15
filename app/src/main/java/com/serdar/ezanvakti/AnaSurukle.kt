package com.serdar.ezanvakti

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs

/**
 * Ana sayfada bir bölümün kabı: basılı tutunca bölüm kalkar, sürüklenerek yeri değişir;
 * kımıldatmadan bırakılırsa menü (Ana sayfadan kaldır) açılır.
 * İç görünümlerin kendi uzun basması varsa (ör. namaz dairesi) ona dokunulmaz.
 */
@SuppressLint("ViewConstructor")
class BolumKap(c: Context, val anahtar: String, private val yonetici: AnaSurukle) : LinearLayout(c) {
    init { orientation = VERTICAL }

    private val esik = ViewConfiguration.get(c).scaledTouchSlop
    private var basX = 0f
    private var basY = 0f
    private var basRawY = 0f
    private var bekliyor = false
    private var tutuldu = false
    private var tasindi = false

    private val uzunBasma = Runnable {
        if (!bekliyor) return@Runnable
        bekliyor = false
        if (uzunTiklanir(this, basX, basY)) return@Runnable
        tutuldu = true; tasindi = false
        parent?.requestDisallowInterceptTouchEvent(true)
        yonetici.basla(this, basRawY)
    }

    /** Dokunulan noktadaki iç görünümlerden biri kendi uzun basmasını kullanıyor mu */
    private fun uzunTiklanir(v: View, x: Float, y: Float): Boolean {
        if (v !== this && v.isLongClickable) return true
        if (v is ViewGroup) for (i in v.childCount - 1 downTo 0) {
            val c = v.getChildAt(i)
            if (c.visibility != VISIBLE) continue
            val cx = x + v.scrollX - c.left - c.translationX
            val cy = y + v.scrollY - c.top - c.translationY
            if (cx >= 0 && cy >= 0 && cx < c.width && cy < c.height) return uzunTiklanir(c, cx, cy)
        }
        return false
    }

    private fun bekle(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                basX = e.x; basY = e.y; basRawY = e.rawY
                bekliyor = true; tutuldu = false
                removeCallbacks(uzunBasma)
                postDelayed(uzunBasma, ViewConfiguration.getLongPressTimeout().toLong() + 80)
            }
            MotionEvent.ACTION_MOVE -> if (bekliyor && (abs(e.x - basX) > esik || abs(e.y - basY) > esik)) {
                bekliyor = false; removeCallbacks(uzunBasma)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { bekliyor = false; removeCallbacks(uzunBasma) }
        }
    }

    private fun tasi(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!tasindi && abs(e.rawY - basRawY) > esik) tasindi = true
                if (tasindi) yonetici.tasi(this, e.rawY)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tutuldu = false
                parent?.requestDisallowInterceptTouchEvent(false)
                yonetici.birak(this, tasindi, e.actionMasked == MotionEvent.ACTION_CANCEL)
            }
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (tutuldu) { tasi(e); return true }
        bekle(e)
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (tutuldu) { tasi(e); return true }
        bekle(e)
        // İçeride dokunmayı alan yoksa da uzun basmayı izleyebilmek için olayları al
        return true
    }
}

/** Ana sayfadaki bölüm kaplarının sürüklenmesini yönetir */
class AnaSurukle(
    private val k: LinearLayout,
    private val dp: (Int) -> Int,
    private val titret: () -> Unit,
    private val menu: (BolumKap) -> Unit,
    private val sirayiKaydet: (List<String>) -> Unit,
) {
    private var surukle: BolumKap? = null
    private var ilkRawY = 0f
    private var ilkTop = 0
    private var ilkKaydirma = 0
    private var sonRawY = 0f
    private var degisti = false

    private fun kaydirici(): ScrollView? {
        var p = k.parent
        while (p != null) { if (p is ScrollView) return p; p = p.parent }
        return null
    }

    private val yerlesim = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> if (v === surukle) konumla() }

    private val otoKaydir = object : Runnable {
        override fun run() {
            val kap = surukle ?: return
            val sv = kaydirici() ?: return
            val yer = IntArray(2); sv.getLocationOnScreen(yer)
            val kenar = dp(90)
            val hiz = when {
                sonRawY < yer[1] + kenar -> -dp(14)
                sonRawY > yer[1] + sv.height - kenar -> dp(14)
                else -> 0
            }
            if (hiz != 0 && sv.canScrollVertically(hiz)) { sv.scrollBy(0, hiz); tasi(kap, sonRawY) }
            k.postDelayed(this, 16)
        }
    }

    fun basla(kap: BolumKap, rawY: Float) {
        surukle = kap
        ilkRawY = rawY; sonRawY = rawY
        ilkTop = kap.top
        ilkKaydirma = kaydirici()?.scrollY ?: 0
        degisti = false
        titret()
        kap.animate().scaleX(1.03f).scaleY(1.03f).alpha(0.93f).setDuration(140).start()
        kap.translationZ = dp(18).toFloat()
        kap.addOnLayoutChangeListener(yerlesim)
        k.postDelayed(otoKaydir, 16)
    }

    /** Parmağın olması gereken yerdeki üst kenar (k içinde) */
    private fun hedefTop(): Float = ilkTop + (sonRawY - ilkRawY) + ((kaydirici()?.scrollY ?: 0) - ilkKaydirma)

    private fun konumla() { surukle?.let { it.translationY = hedefTop() - it.top } }

    fun tasi(kap: BolumKap, rawY: Float) {
        sonRawY = rawY
        konumla()
        if (k.isLayoutRequested) return
        val orta = hedefTop() + kap.height / 2f
        // Sürüklenen kap yerinden kaldırılmaz (dokunma kopar); komşu kaplar öbür yanına alınır
        var oldu = true
        while (oldu) {
            oldu = false
            val i = k.indexOfChild(kap)
            val once = (i - 1 downTo 0).map { k.getChildAt(it) }.firstOrNull { it is BolumKap && it.visibility == View.VISIBLE }
            val sonra = (i + 1 until k.childCount).map { k.getChildAt(it) }.firstOrNull { it is BolumKap && it.visibility == View.VISIBLE }
            if (once != null && orta < once.top + once.height / 2f) {
                k.removeView(once); k.addView(once, k.indexOfChild(kap) + 1); oldu = true; degisti = true
            } else if (sonra != null && orta > sonra.top + sonra.height / 2f) {
                k.removeView(sonra); k.addView(sonra, k.indexOfChild(kap)); oldu = true; degisti = true
            }
            if (oldu) { k.requestLayout(); break }
        }
    }

    fun birak(kap: BolumKap, tasindi: Boolean, iptal: Boolean) {
        k.removeCallbacks(otoKaydir)
        kap.removeOnLayoutChangeListener(yerlesim)
        surukle = null
        kap.animate().translationY(0f).scaleX(1f).scaleY(1f).alpha(1f).setDuration(160)
            .withEndAction { kap.translationZ = 0f }.start()
        if (degisti) {
            sirayiKaydet((0 until k.childCount).mapNotNull { (k.getChildAt(it) as? BolumKap)?.anahtar })
        } else if (!tasindi && !iptal) menu(kap)
    }
}
