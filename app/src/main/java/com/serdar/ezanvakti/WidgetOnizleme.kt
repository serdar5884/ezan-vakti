package com.serdar.ezanvakti

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.LinearLayout

/** YALNIZ TEST DALI: widget'ları uygulama içinde barındırıp ekran görüntüsü almak için. */
class WidgetOnizleme : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringExtra("sabitle")?.let { ad ->
            val t = YeniWidgetlar.LISTE.first { it.sinif.simpleName == ad }
            AppWidgetManager.getInstance(this).requestPinAppWidget(ComponentName(this, t.sinif), null, null); return
        }
        val host = AppWidgetHost(this, 4711); host.deleteHost(); host.startListening()
        val m = AppWidgetManager.getInstance(this); val dp = resources.displayMetrics.density
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding((10 * dp).toInt(), (34 * dp).toInt(), (10 * dp).toInt(), 0)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#4C6A86"), Color.parseColor("#7C9A94"), Color.parseColor("#3F5F7E")))
        }
        val sayfa = listOf(
            listOf(listOf(WidgetGokyuzu::class.java) to 190, listOf(WidgetKandiller::class.java) to 190, listOf(WidgetCini::class.java) to 190, listOf(WidgetMinareler::class.java) to 190),
            listOf(listOf(WidgetHilalCami::class.java) to 280, listOf(WidgetYarim::class.java) to 190, listOf(WidgetInce::class.java) to 96, listOf(WidgetMini::class.java, WidgetMini::class.java) to 96),
            listOf(listOf(WidgetTakvim::class.java, WidgetKartpostal::class.java) to 290, listOf(WidgetKemerliHilal::class.java, WidgetKemer::class.java) to 280, listOf(WidgetKadran::class.java, WidgetAksamGece::class.java) to 195),
            listOf(listOf(WidgetSaydam::class.java, WidgetKemer::class.java) to 200, listOf(WidgetGokyuzu::class.java) to 150, listOf(WidgetCini::class.java) to 150, listOf(WidgetBuyuk::class.java) to 150))[intent.getIntExtra("s", 0)]
        for ((sinifler, yuk) in sayfa) {
            val satir = LinearLayout(this); val en = 391 / sinifler.size
            for (cls in sinifler) {
                val cn = ComponentName(this, cls); val info = m.installedProviders.first { it.provider == cn }
                val id = host.allocateAppWidgetId()
                m.bindAppWidgetIdIfAllowed(id, cn, Bundle().apply { for (k in listOf("appWidgetMinWidth", "appWidgetMaxWidth")) putInt(k, en); for (k in listOf("appWidgetMinHeight", "appWidgetMaxHeight")) putInt(k, yuk) })
                satir.addView(host.createView(this, id, info).apply { setPadding(0, 0, 0, 0) }, LinearLayout.LayoutParams((en * dp).toInt(), (yuk * dp).toInt()))
            }
            ll.addView(satir)
        }
        setContentView(ll)
        Thread {
            for (i in 1..3) { val t = System.nanoTime(); WidgetGuncelle.hepsi(applicationContext); android.util.Log.i("YeniWidgetTest", "tur $i: ${(System.nanoTime() - t) / 1_000_000} ms"); Thread.sleep(2500) }
        }.start()
    }
}
