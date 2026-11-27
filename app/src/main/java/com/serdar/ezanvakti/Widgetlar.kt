package com.serdar.ezanvakti

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

class WidgetBuyuk : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        WidgetGuncelle.hepsi(ctx)
    }
    override fun onEnabled(ctx: Context) { Alarmlar.planla(ctx) }
}

class WidgetKucuk : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        WidgetGuncelle.hepsi(ctx)
    }
    override fun onEnabled(ctx: Context) { Alarmlar.planla(ctx) }
}

object WidgetGuncelle {
    val HL = intArrayOf(R.id.w_hl0, R.id.w_hl1, R.id.w_hl2, R.id.w_hl3, R.id.w_hl4, R.id.w_hl5)
    val AD = intArrayOf(R.id.w_ad0, R.id.w_ad1, R.id.w_ad2, R.id.w_ad3, R.id.w_ad4, R.id.w_ad5)
    val SAAT = intArrayOf(R.id.w_saat0, R.id.w_saat1, R.id.w_saat2, R.id.w_saat3, R.id.w_saat4, R.id.w_saat5)

    private fun acPi(ctx: Context) = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Kalan süre "SS:DD" (saniyesiz, yukarı yuvarlanmış dakika). */
    fun kalanYazi(ms: Long): String {
        val dk = ((ms.coerceAtLeast(0) + 59_999) / 60_000)
        return String.format("%02d:%02d", dk / 60, dk % 60)
    }

    private fun yukseklikDp(m: AppWidgetManager, id: Int): Int {
        val o = m.getAppWidgetOptions(id)
        val maxH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val minH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return if (maxH > 0) maxH else if (minH > 0) minH else 120
    }

    private fun renkle(rv: RemoteViews, t: Tema, d: Durum, satirli: Boolean) {
        val zemin = if (t.koyu) t.orta else t.menu
        val kutu = if (t.koyu) t.ust else t.vurgu
        rv.setInt(R.id.w_zemin, "setColorFilter", zemin)
        rv.setInt(R.id.w_zemin, "setImageAlpha", 238)
        rv.setTextColor(R.id.w_etiket, Color.WHITE)
        rv.setTextColor(R.id.w_sayac, if (t.koyu) t.vurgu else Color.WHITE)
        rv.setTextColor(R.id.w_konum, Color.parseColor("#CCFFFFFF"))
        if (satirli) {
            rv.setInt(R.id.w_kutu, "setColorFilter", kutu)
            val vurgulu = if (d.simdikiIndex == -1) 5 else d.simdikiIndex
            for (i in 0 until 6) {
                val aktif = i == vurgulu
                rv.setViewVisibility(HL[i], if (aktif) View.VISIBLE else View.GONE)
                rv.setInt(HL[i], "setColorFilter", t.vurgu)
                val renk = if (aktif) t.vurguYazi else t.yazi
                rv.setTextColor(AD[i], renk)
                rv.setTextColor(SAAT[i], renk)
                rv.setTextViewText(AD[i], VakitHesap.ADLAR[i])
                rv.setTextViewText(SAAT[i], Alarmlar.saat(d.bugun[i]))
            }
        } else {
            rv.setInt(R.id.w_zemin, "setColorFilter", kutu)
            rv.setTextColor(R.id.w_sonraki, Color.WHITE)
        }
    }

    fun hepsi(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        val d = Vakit.durum(ctx)
        val p = Ayarlar(ctx)
        val t = Temalar.secili(ctx)
        val kalan = kalanYazi(d.sonrakiZaman - System.currentTimeMillis())
        val etiket = VakitHesap.YONELME[d.sonrakiIndex]

        val buyukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetBuyuk::class.java))
        for (id in buyukIds) {
            val ince = yukseklikDp(m, id) < 100
            val rv = RemoteViews(ctx.packageName, if (ince) R.layout.widget_ince else R.layout.widget_buyuk)
            renkle(rv, t, d, true)
            rv.setTextViewText(R.id.w_etiket, if (ince) "$etiket kalan" else etiket)
            rv.setTextViewText(R.id.w_sayac, kalan)
            rv.setTextViewText(R.id.w_konum, p.konumAdi)
            rv.setOnClickPendingIntent(R.id.w_kok, acPi(ctx))
            m.updateAppWidget(id, rv)
        }

        val kucukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetKucuk::class.java))
        for (id in kucukIds) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_kucuk)
            renkle(rv, t, d, false)
            rv.setTextViewText(R.id.w_etiket, "$etiket kalan")
            rv.setTextViewText(R.id.w_sayac, kalan)
            rv.setTextViewText(R.id.w_sonraki, "${VakitHesap.ADLAR[d.sonrakiIndex]} ${Alarmlar.saat(d.sonrakiZaman)} • ${p.konumAdi}")
            rv.setOnClickPendingIntent(R.id.w_kok, acPi(ctx))
            m.updateAppWidget(id, rv)
        }

        DurumBildirimi.guncelle(ctx, d)
        dakikaPlanla(ctx, buyukIds.isNotEmpty() || kucukIds.isNotEmpty() || p.durumModu != 3)
    }

    /** Ekran açıkken her dakika başında yenile (uyandırmayan alarm, pil harcamaz). */
    private fun dakikaPlanla(ctx: Context, aktif: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 103,
            Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "DAKIKA" },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
        if (!aktif) return
        val zaman = (System.currentTimeMillis() / 60_000 + 1) * 60_000 + 300
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, zaman, pi)
            else am.set(AlarmManager.RTC, zaman, pi)
        } catch (e: SecurityException) {
            am.set(AlarmManager.RTC, zaman, pi)
        }
    }
}

/** Bildirim çubuğunda sürekli duran sayaç ve vakit tablosu. */
object DurumBildirimi {
    const val KANAL = "durum_cubugu"
    private const val ID = 7

    fun kanal(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null) {
            val k = NotificationChannel(KANAL, "Bildirim çubuğu sayacı", NotificationManager.IMPORTANCE_LOW)
            k.description = "Sıradaki vakte kalan süre ve günün vakitleri"
            k.setShowBadge(false)
            k.setSound(null, null)
            k.enableVibration(false)
            nm.createNotificationChannel(k)
        }
    }

    private fun dakikaIkonu(dk: Long): Icon {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
            textSize = if (dk >= 10) 70f else 84f
        }
        val y = 48f - (p.descent() + p.ascent()) / 2f
        c.drawText(dk.toString(), 48f, y, p)
        return Icon.createWithBitmap(b)
    }

    fun guncelle(ctx: Context, d: Durum = Vakit.durum(ctx)) {
        val ayar = Ayarlar(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val mod = ayar.durumModu
        if (mod == 3) { nm.cancel(ID); return }
        kanal(ctx)
        val t = Temalar.secili(ctx)
        val kalanMs = d.sonrakiZaman - System.currentTimeMillis()
        val kalanDk = (kalanMs.coerceAtLeast(0) + 59_999) / 60_000
        val ad = VakitHesap.ADLAR[d.sonrakiIndex]
        val baslik = if (mod == 2) "${ayar.konumAdi} • Sıradaki: $ad ${Alarmlar.saat(d.sonrakiZaman)}"
        else "$ad vaktine ${WidgetGuncelle.kalanYazi(kalanMs)} kaldı"
        val vurgulu = if (d.simdikiIndex == -1) 5 else d.simdikiIndex

        fun gorunum(layout: Int, tabloZorla: Boolean): RemoteViews {
            val rv = RemoteViews(ctx.packageName, layout)
            rv.setTextViewText(R.id.n_baslik, baslik)
            val tablo = mod != 1 || tabloZorla
            rv.setViewVisibility(R.id.n_tablo, if (tablo) View.VISIBLE else View.GONE)
            for (i in 0 until 6) {
                rv.setTextViewText(WidgetGuncelle.SAAT[i], Alarmlar.saat(d.bugun[i]))
                val aktif = i == vurgulu
                rv.setViewVisibility(WidgetGuncelle.HL[i], if (aktif) View.VISIBLE else View.GONE)
                rv.setInt(WidgetGuncelle.HL[i], "setColorFilter", t.vurgu)
                rv.setInt(WidgetGuncelle.HL[i], "setImageAlpha", 70)
            }
            return rv
        }

        val ikon = if (ayar.sonSaatDakika && kalanDk in 1..60) dakikaIkonu(kalanDk)
        else Icon.createWithResource(ctx, R.drawable.ic_bildirim)
        val ac = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(ctx, KANAL)
            .setSmallIcon(ikon)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setColor(t.vurgu)
            .setContentTitle(baslik)
            .setCustomContentView(gorunum(R.layout.notif_kucuk, false))
            .setCustomBigContentView(gorunum(R.layout.notif_buyuk, true))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setContentIntent(ac)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { }
    }
}
