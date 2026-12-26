package com.serdar.ezanvakti

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.*

/** YALNIZ TEST DALI: widget'ları, bildirilen ölçüden farklı gerçek ölçüde gösterir */
class WidgetDene : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        intent.getStringExtra("sabitle")?.let { ad ->
            android.appwidget.AppWidgetManager.getInstance(this).requestPinAppWidget(android.content.ComponentName(this, YeniWidgetlar.LISTE.first { it.sinif.simpleName == ad }.sinif), null, null); return }
        window.decorView.systemUiVisibility = 5894
        fun f(a: String, v: Float) = intent.getStringExtra(a)?.toFloat() ?: v
        val kb = f("kb", 1f); val ke = f("ke", 1f); val buyut = f("buyut", 1f); val sn = f("sn", 1183f).toLong(); val sira = f("sira", 5f).toInt(); val eski = f("eski", 0f) > 0; val uyari = f("uyari", 0f) > 0
        val dp = resources.displayMetrics.density; val ad = VakitHesap.ADLAR
        val saat = arrayOf("06:14", "07:44", "12:37", "15:02", "17:24", "18:45"); val dk = IntArray(6) { saat[it].split(":").let { p -> p[0].toInt() * 60 + p[1].toInt() } }
        val v = WidgetCizim.Veri(saat, dk, (dk[sira] - (sn / 60).toInt() + 1440) % 1440, sira, (sira + 5) % 6, 26, "ARALIK 2026", "Cumartesi", "17 Recep 1448", "17 Recep", "Sivas", ad)
        val W = WidgetCizim
        val sayfalar = listOf(
            listOf(listOf(W.GOKYUZU) to 178, listOf(W.KANDILLER) to 178, listOf(W.CINI) to 178, listOf(W.MINARELER) to 178),
            listOf(listOf(W.HILAL) to 282, listOf(W.YARIM) to 178, listOf(W.INCE) to 84, listOf(W.MINI) to 84),
            listOf(listOf(W.KEMER, W.KADRAN) to 178, listOf(W.SAYDAM, W.AKSAMGECE) to 178, listOf(W.KEMERLI, W.KARTPOSTAL) to 282),
            listOf(listOf(W.TAKVIM, W.KADRAN) to 282, listOf(W.SAYDAM, W.KEMER) to 150, listOf(W.AKSAMGECE, W.KADRAN) to 140))
        val ll = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((10 * dp).toInt(), (20 * dp).toInt(), 0, 0)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#4C6A86"), Color.parseColor("#7C9A94"), Color.parseColor("#3F5F7E"))) }
        val kay = YeniWidgetlar.ResKaynak(this); val hedef = System.currentTimeMillis() + sn * 1000 + 2500
        for ((ts, y) in sayfalar[f("s", 0f).toInt()]) { val satir = LinearLayout(this)
            for (t in ts) { val en = (if (ts.size == 1) 312 else 156) * buyut; val g = (en * dp).toInt(); val h = (y * buyut * dp).toInt()
                val bg = (g / ke).toInt(); val bh = (h / kb).toInt()
                val kutu = FrameLayout(this)
                val rv = if (eski) Eski.gorunum(this, t, bg, bh, dp, v, hedef, uyari, kay) else YeniWidgetlar.gorunum(this, t, bg, bh, dp, v, hedef, uyari, kay).first
                kutu.addView(rv.apply(applicationContext, kutu), FrameLayout.LayoutParams(-1, -1)); satir.addView(kutu, LinearLayout.LayoutParams(g, h)) }
            ll.addView(satir) }
        setContentView(ll)
    }
}

/** 1.0.358'deki yerleştirme, karşılaştırma için */
object Eski {
    fun gorunum(ctx: Context, t: WidgetCizim.Tasarim, enPx: Int, boyPx: Int, yog: Float, v: WidgetCizim.Veri, hedef: Long, uyari: Boolean, kay: WidgetCizim.Kaynak): RemoteViews {
        val r = WidgetCizim.ciz(t, enPx, boyPx, yog, v, kay); val rv = RemoteViews(ctx.packageName, yerlesim(r.sayac.s))
        rv.setImageViewBitmap(R.id.y_resim, r.resim); sayac(ctx, rv, r.sayac, enPx, hedef, uyari); return rv
    }
    private fun yerlesim(s: WidgetCizim.Sayac) = when {
        s.ince -> R.layout.eski_orta_ince
        s.orta -> if (s.golge) R.layout.eski_orta_golge else R.layout.eski_orta
        else -> if (s.golge) R.layout.eski_sol_golge else R.layout.eski_sol
    }

    /** Kalan süre: 1 saatten çoksa saat:dakika, azsa dakika ve küçük saniye (yöntem: WidgetGuncelle.sayacSnKucuk) */
    private fun sayac(ctx: Context, rv: RemoteViews, y: WidgetCizim.Yer, enPx: Int, hedef: Long, uyari: Boolean) {
        val sn = (hedef - System.currentTimeMillis()).coerceAtLeast(0) / 1000
        val boy = if (sn >= 36_000) y.boy * .82f else y.boy; val kucuk = y.boy * .5f
        val yazi = if (y.s.ince) Typeface.create("sans-serif-thin", Typeface.NORMAL) else Typeface.DEFAULT_BOLD
        fun olcer(px: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = px; typeface = yazi; fontFeatureSettings = "tnum" }
        val saniyeli = if (sn < 3600) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.y_say_ik, saniyeli); rv.setViewVisibility(R.id.y_say_sn, saniyeli)
        rv.setTextViewTextSize(R.id.y_say, TypedValue.COMPLEX_UNIT_PX, boy)
        rv.setTextViewTextSize(R.id.y_say_ik, TypedValue.COMPLEX_UNIT_PX, kucuk); rv.setTextViewTextSize(R.id.y_say_sn, TypedValue.COMPLEX_UNIT_PX, kucuk)
        val renk = if (!uyari) y.s.renk else if (y.s.acikZemin) Color.parseColor("#C2410C") else Color.parseColor("#FFD866")
        for (i in intArrayOf(R.id.y_say, R.id.y_say_ik, R.id.y_say_sn)) rv.setTextColor(i, renk)
        WidgetGuncelle.sayac(rv, R.id.y_say, hedef); WidgetGuncelle.sayac(rv, R.id.y_say_sn, hedef)
        val ham = android.text.format.DateUtils.formatElapsedTime(sn); val n = ham.length
        val pB = olcer(boy)
        val gizli = pB.measureText(ham) - pB.getRunAdvance(ham, 0, n, 0, n, false, n - 3)
        rv.setViewPadding(R.id.y_say, 0, 0, -Math.ceil((gizli + boy * .02f).toDouble()).toInt(), 0)
        val on = maxOf(olcer(kucuk).getRunAdvance(ham, 0, n, 0, n, false, n - 2),
            olcer(kucuk).apply { isSubpixelText = true; isLinearText = true }.getRunAdvance(ham, 0, n, 0, n, false, n - 2))
        rv.setViewPadding(R.id.y_say_sn, -Math.ceil((on + kucuk * .04f).toDouble()).toInt(), 0, 0, 0)
        // Kutunun yeri: taban çizgisi y'ye, solu (ya da ortası) x'e gelir
        val ust = (y.y + pB.fontMetrics.ascent).toInt().coerceAtLeast(0)
        if (y.s.orta) rv.setViewPadding(R.id.y_kap, (2 * y.x - enPx).toInt().coerceAtLeast(0), ust, (enPx - 2 * y.x).toInt().coerceAtLeast(0), 0)
        else rv.setViewPadding(R.id.y_kap, y.x.toInt(), ust, 0, 0)
    }
}
