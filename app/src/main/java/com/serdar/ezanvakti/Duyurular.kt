package com.serdar.ezanvakti

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.app.Notification
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONArray
import org.json.JSONObject

data class Duyuru(val baslik: String, val metin: String, val zaman: Long, val sayfa: String?, val link: String?, val id: String)

/** Yönetici duyuruları: Firebase Cloud Messaging, "duyuru" konusu */
object Duyurular {
    const val KONU = "duyuru"
    // Sesli ve ekranda beliren kanal (eski "duyuru" kanalı sessiz/orta önemdeydi; kanallar sonradan değiştirilemez)
    const val KANAL = "duyuru_sesli"
    private const val ESKI_KANAL = "duyuru"

    /** Uygulama açıkken yeni duyuru gelince (ana sayfadaki rozet hemen güncellensin) */
    @Volatile var dinleyici: (() -> Unit)? = null
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("duyurular", Context.MODE_PRIVATE)

    fun acik(c: Context) = sp(c).getBoolean("acik", true)
    fun ayarla(c: Context, a: Boolean) { sp(c).edit().putBoolean("acik", a).apply(); abone(c) }

    fun abone(c: Context) {
        runCatching {
            val f = FirebaseMessaging.getInstance()
            if (acik(c)) f.subscribeToTopic(KONU) else f.unsubscribeFromTopic(KONU)
            // Yeni sürüm sinyali: duyurular kapalı olsa da güncelleme uyarısı gelsin
            f.subscribeToTopic("surum")
        }
    }

    fun kanal(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null)
            nm.createNotificationChannel(NotificationChannel(KANAL, "Duyurular", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Uygulamadan duyuru ve paylaşımlar"
                enableVibration(true)
                setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build())
            })
        runCatching { if (nm.getNotificationChannel(ESKI_KANAL) != null) nm.deleteNotificationChannel(ESKI_KANAL) }
    }

    fun liste(c: Context): List<Duyuru> {
        val a = runCatching { JSONArray(sp(c).getString("liste", "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Duyuru(o.optString("b"), o.optString("m"), o.optLong("z"), o.optString("s").ifEmpty { null }, o.optString("l").ifEmpty { null }, o.optString("id"))
        }
    }

    fun okunmamis(c: Context) = sp(c).getInt("yeni", 0)
    fun okundu(c: Context) = sp(c).edit().putInt("yeni", 0).apply()

    fun ekle(c: Context, baslik: String, metin: String, sayfa: String?, link: String?, id: String, zaman: Long = System.currentTimeMillis()) {
        if (baslik.isBlank() && metin.isBlank()) return
        val l = liste(c)
        if (l.any { it.id == id } || l.any { it.baslik == baslik && it.metin == metin && Math.abs(zaman - it.zaman) < 6 * 3600_000L }) return
        val yeni = (listOf(Duyuru(baslik, metin, zaman, sayfa, link, id)) + l).sortedByDescending { it.zaman }
        val a = JSONArray()
        yeni.take(50).forEach { d ->
            a.put(JSONObject().put("b", d.baslik).put("m", d.metin).put("z", d.zaman).put("s", d.sayfa ?: "").put("l", d.link ?: "").put("id", d.id))
        }
        sp(c).edit().putString("liste", a.toString()).putInt("yeni", okunmamis(c) + 1).apply()
    }

    const val GECMIS = "https://raw.githubusercontent.com/serdar5884/ezan-vakti/main/duyuru/kuyruk.json"

    /** Panelden gönderilmiş duyuruları internetten çek (kaçırılanlar da listeye gelsin) */
    fun uzaktan(c: Context): Boolean = runCatching {
        val b = (java.net.URL(GECMIS + "?t=" + System.currentTimeMillis() / 60000).openConnection() as java.net.HttpURLConnection).run {
            connectTimeout = 8000; readTimeout = 8000; inputStream.bufferedReader().use { it.readText() }
        }
        val a = JSONArray(b); var oncekiSayi = liste(c).size
        for (i in a.length() - 1 downTo 0) {
            val o = a.getJSONObject(i)
            if (o.optString("durum") != "gonderildi") continue
            ekle(c, o.optString("baslik"), o.optString("metin"), o.optString("sayfa").ifEmpty { null }, o.optString("link").ifEmpty { null },
                o.optString("id"), o.optLong("gonderim", o.optLong("zaman")))
        }
        liste(c).size != oncekiSayi
    }.getOrDefault(false)

    /** Uygulama kapalıyken sistemin gösterdiği duyuru bildirimlerini listeye al */
    fun topla(c: Context) {
        runCatching {
            val nm = c.getSystemService(NotificationManager::class.java)
            for (s in nm.activeNotifications) {
                val n = s.notification
                if (n.channelId != KANAL && n.channelId != ESKI_KANAL && s.tag?.startsWith("FCM") != true) continue
                val e = n.extras
                val b = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                val m = e.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                ekle(c, b, m, null, null, "n" + s.postTime)
            }
        }
    }
}

class DuyuruServisi : FirebaseMessagingService() {
    override fun onNewToken(token: String) { Duyurular.abone(this) }

    override fun onMessageReceived(m: RemoteMessage) {
        // Yeni sürüm yayımlandı sinyali (yalnız veri): hemen kontrol et, eskiyse "güncelle" bildirimi çıkar
        if (m.data["tur"] == "surum") { runCatching { Guncelleme.kontrol(applicationContext, zorla = true) }; return }
        if (!Duyurular.acik(this)) return
        val baslik = m.notification?.title ?: m.data["baslik"] ?: ""
        val metin = m.notification?.body ?: m.data["metin"] ?: ""
        val sayfa = m.data["sayfa"]; val link = m.data["link"]
        Duyurular.ekle(this, baslik, metin, sayfa, link, m.data["id"] ?: m.messageId ?: System.currentTimeMillis().toString())
        Duyurular.kanal(this)
        val ac = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("duyuru", true).apply { sayfa?.let { putExtra("sayfa", it) }; link?.let { putExtra("link", it) } }
        val pi = PendingIntent.getActivity(this, (System.currentTimeMillis() % 100000).toInt(), ac, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, Duyurular.KANAL)
            .setSmallIcon(R.drawable.ic_bildirim).setContentTitle(baslik).setContentText(metin)
            .setStyle(Notification.BigTextStyle().bigText(metin)).setAutoCancel(true).setContentIntent(pi)
            .setTimeoutAfter(BildirimTemizlik.SURE)   // okunmazsa 3 saat sonra kalkar
        m.notification?.imageUrl?.let { u ->
            runCatching { java.net.URL(u.toString()).openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let { bmp ->
                b.setLargeIcon(bmp).setStyle(Notification.BigPictureStyle().bigPicture(bmp).setSummaryText(metin))
            }
        }
        getSystemService(NotificationManager::class.java).notify((System.currentTimeMillis() % 100000).toInt(), b.build())
        Duyurular.dinleyici?.let { f -> android.os.Handler(android.os.Looper.getMainLooper()).post { f() } }
    }
}
