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
    private lateinit var host: AppWidgetHost
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringExtra("tema")?.let { Ayarlar(this).tema = it }
        host = AppWidgetHost(this, 4711)
        host.deleteHost()
        host.startListening()
        val m = AppWidgetManager.getInstance(this)
        val dp = resources.displayMetrics.density
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * dp).toInt(), (40 * dp).toInt(), (16 * dp).toInt(), 0)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#1E4E6E"), Color.parseColor("#3A87B5"), Color.parseColor("#C9783E")))
        }
        val liste = listOf(WidgetKucuk::class.java to 104, WidgetSerit::class.java to 84, WidgetHalka::class.java to 150, WidgetBuyuk::class.java to 150, WidgetCizgi::class.java to 150)
        for ((cls, yuk) in liste) {
            val cn = ComponentName(this, cls)
            val info = m.installedProviders.first { it.provider == cn }
            val id = host.allocateAppWidgetId()
            m.bindAppWidgetIdIfAllowed(id, cn)
            val v = host.createView(this, id, info)
            ll.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (yuk * dp).toInt()).apply { bottomMargin = (10 * dp).toInt() })
        }
        setContentView(ll)
        WidgetGuncelle.hepsi(this)
    }
}
