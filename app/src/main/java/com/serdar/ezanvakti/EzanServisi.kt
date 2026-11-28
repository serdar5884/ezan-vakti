package com.serdar.ezanvakti

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder

/** Vakit girince seçilen ezan kaydını çalan ön plan servisi ("Durdur" düğmeli bildirimle). */
class EzanServisi : Service() {
    companion object {
        const val KANAL = "ezan_okunuyor"
        private const val ID = 50
        val MAKAMLAR = arrayOf("Sabâ", "Râst", "Hicâz", "Segâh", "Uşşâk")
        val ADLAR = arrayOf("Sabah (İmsak)", "Öğle", "İkindi", "Akşam", "Yatsı")

        /** Vakit girdiğinde çağrılır: i = VakitHesap index'i (0,2,3,4,5). */
        fun vakitGirdi(ctx: Context, vakitIndex: Int) {
            val p = Ayarlar(ctx)
            val t = Takip.VAKIT_INDEX.indexOf(vakitIndex)
            if (t < 0 || !p.ezanAcik || !p.ezanVakit(t)) return
            val ses = p.ezanSes(t)
            if (ses.isEmpty()) return
            val am = ctx.getSystemService(AudioManager::class.java)
            // Telefonu namaz için uygulamanın kendisi sessize aldıysa ezan yine okunur
            val bizimSessiz = p.oncekiZil != -1
            if (!p.ezanSessizde && !bizimSessiz && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val i = Intent(ctx, EzanServisi::class.java).putExtra("ses", ses).putExtra("ad", VakitHesap.ADLAR[vakitIndex])
            try { ctx.startForegroundService(i) } catch (_: Exception) {
                // Android 12+: kesin alarm izni yoksa arka plandan servis başlatılamaz → kullanıcıyı uyar
                Alarmlar.bildir(ctx, 51, "${VakitHesap.ADLAR[vakitIndex]} vakti girdi",
                    "Ezan okunamadı. Ezanın okunabilmesi için Ayarlar › İzinler'den \"Alarmlar ve hatırlatıcılar\" iznini verin.")
            }
        }

        /** Bu vakit için ezan okunacak mı (bildirim sesini kısmak için) */
        fun okunacak(ctx: Context, vakitIndex: Int): Boolean {
            val p = Ayarlar(ctx)
            val t = Takip.VAKIT_INDEX.indexOf(vakitIndex)
            return t >= 0 && p.ezanAcik && p.ezanVakit(t) && p.ezanSes(t).isNotEmpty()
        }
    }

    private var oynatici: MediaPlayer? = null
    private var odak: android.media.AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "DURDUR") { bitir(); return START_NOT_STICKY }
        val ses = intent?.getStringExtra("ses") ?: run { bitir(); return START_NOT_STICKY }
        val ad = intent.getStringExtra("ad") ?: "Namaz"
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(KANAL, "Ezan okunuyor", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null); description = "Ezan okunurken görünen bildirim"
            })
        }
        val durdur = PendingIntent.getService(this, 1, Intent(this, EzanServisi::class.java).setAction("DURDUR"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val ac = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle("$ad vakti başladı")
            .setContentText("Ezan okunuyor")
            .setContentIntent(ac)
            .setDeleteIntent(durdur)
            .addAction(Notification.Action.Builder(null, "Durdur", durdur).build())
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(ID, n)

        oynatici?.release()
        // Müzik vb. çalıyorsa ezan süresince dursun
        val aa = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        odak = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(aa).build().also {
            getSystemService(AudioManager::class.java).requestAudioFocus(it)
        }
        oynatici = MediaPlayer().apply {
            try {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(this@EzanServisi, Uri.parse(ses))
                setWakeMode(this@EzanServisi, android.os.PowerManager.PARTIAL_WAKE_LOCK)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { bitir() }
                setOnErrorListener { _, _, _ -> bitir(); true }
                prepareAsync()
            } catch (_: Exception) { bitir() }
        }
        return START_NOT_STICKY
    }

    private fun bitir() {
        oynatici?.let { runCatching { it.stop() }; it.release() }
        oynatici = null
        odak?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; odak = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { oynatici?.release(); oynatici = null; super.onDestroy() }
}
