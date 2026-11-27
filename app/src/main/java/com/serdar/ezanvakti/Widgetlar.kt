package com.serdar.ezanvakti

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews

class WidgetBuyuk : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onEnabled(ctx: Context) { Alarmlar.planla(ctx) }
}

class WidgetKucuk : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onEnabled(ctx: Context) { Alarmlar.planla(ctx) }
}

object WidgetGuncelle {
    private val SATIR = intArrayOf(R.id.w_satir0, R.id.w_satir1, R.id.w_satir2, R.id.w_satir3, R.id.w_satir4, R.id.w_satir5)
    private val AD = intArrayOf(R.id.w_ad0, R.id.w_ad1, R.id.w_ad2, R.id.w_ad3, R.id.w_ad4, R.id.w_ad5)
    private val SAAT = intArrayOf(R.id.w_saat0, R.id.w_saat1, R.id.w_saat2, R.id.w_saat3, R.id.w_saat4, R.id.w_saat5)

    private fun acPi(ctx: Context) = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun hepsi(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        val d = Vakit.durum(ctx)
        val p = Ayarlar(ctx)
        val kalan = d.sonrakiZaman - System.currentTimeMillis()
        val base = SystemClock.elapsedRealtime() + kalan
        val etiket = VakitHesap.YONELME[d.sonrakiIndex]
        // Gece yarısı sonrası imsaktan önce de "bugünün" listesi gösterilir; vurgulu satır yatsı olur.
        val vurgulu = if (d.simdikiIndex == -1) 5 else d.simdikiIndex

        val buyukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetBuyuk::class.java))
        if (buyukIds.isNotEmpty()) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_buyuk)
            rv.setTextViewText(R.id.w_etiket, etiket)
            rv.setChronometer(R.id.w_sayac, base, null, true)
            rv.setChronometerCountDown(R.id.w_sayac, true)
            rv.setTextViewText(R.id.w_konum, p.konumAdi)
            for (i in 0 until 6) {
                rv.setTextViewText(AD[i], VakitHesap.ADLAR[i])
                rv.setTextViewText(SAAT[i], Alarmlar.saat(d.bugun[i]))
                rv.setInt(SATIR[i], "setBackgroundResource", if (i == vurgulu) R.drawable.w_secili else 0)
            }
            rv.setOnClickPendingIntent(R.id.w_kok, acPi(ctx))
            m.updateAppWidget(buyukIds, rv)
        }

        val kucukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetKucuk::class.java))
        if (kucukIds.isNotEmpty()) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_kucuk)
            rv.setTextViewText(R.id.w_etiket, "$etiket kalan")
            rv.setChronometer(R.id.w_sayac, base, null, true)
            rv.setChronometerCountDown(R.id.w_sayac, true)
            rv.setTextViewText(R.id.w_sonraki, "${VakitHesap.ADLAR[d.sonrakiIndex]} ${Alarmlar.saat(d.sonrakiZaman)}")
            rv.setTextViewText(R.id.w_konum, p.konumAdi)
            rv.setOnClickPendingIntent(R.id.w_kok, acPi(ctx))
            m.updateAppWidget(kucukIds, rv)
        }
    }
}
