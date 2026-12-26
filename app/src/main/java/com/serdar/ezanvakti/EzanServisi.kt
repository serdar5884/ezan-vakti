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
        /** Şu an ezan okunuyor mu (sesli uyarı üstüne konuşmasın) */
        @Volatile var okunuyor = false
            private set
        val MAKAMLAR = arrayOf("Sabâ", "Râst", "Hicâz", "Segâh", "Uşşâk")
        val ADLAR = arrayOf("Sabah (İmsak)", "Öğle", "İkindi", "Akşam", "Yatsı")

        /** Uygulamayla gelen hazır ezan sesleri (res/raw): dosya adı → görünen ad */
        // Kayıt: Wikimedia Commons "Beautiful adhan.ogg" (CC0, kamu malı)
        val HAZIR = listOf(
            "ezan_tam" to "Tam ezan (2:34)"
        )
        const val VARSAYILAN = "ezan_tam"
        fun hazirUri(ctx: Context, dosya: String) = "android.resource://${ctx.packageName}/raw/$dosya"
        /** Hazır sesse adı, değilse null */
        fun hazirAd(ses: String): String? = HAZIR.firstOrNull { ses.endsWith("/raw/${it.first}") }?.second

        /** Vakit için çalınacak ses: kullanıcı seçmediyse uygulamanın tam ezanı */
        fun etkinSes(ctx: Context, p: Ayarlar, t: Int): String = p.ezanSes(t).ifEmpty { hazirUri(ctx, VARSAYILAN) }

        /** Vakit girdiğinde çağrılır: i = VakitHesap index'i (0,2,3,4,5). */
        fun vakitGirdi(ctx: Context, vakitIndex: Int) {
            val p = Ayarlar(ctx)
            val t = Takip.VAKIT_INDEX.indexOf(vakitIndex)
            if (t < 0 || !p.ezanAcik || !p.ezanVakit(t)) return
            val ses = etkinSes(ctx, p, t)
            if (!kosullarUygun(ctx, p)) return
            if (!sesOkunabilir(ctx, ses)) {
                // Dosya silinmiş ya da erişim izni kalkmış: sessizce geçme, sesli uyarı ver
                sesliYedek(ctx, VakitHesap.ADLAR[vakitIndex]); return
            }
            val i = Intent(ctx, EzanServisi::class.java).putExtra("ses", ses).putExtra("ad", VakitHesap.ADLAR[vakitIndex])
            try { ctx.startForegroundService(i) } catch (_: Exception) {
                // Arka plandan servis başlatılamadı (çoğunlukla pil kısıtlaması) → sesli bildirimle uyar
                Alarmlar.bildir(ctx, 51, "${VakitHesap.ADLAR[vakitIndex]} vakti girdi",
                    "Ezan okunamadı. Telefonun pil ayarlarında Ezan Vakti için \"Kısıtlama yok\" seçeneğini açın.")
            }
        }

        /** "Ezanı dene": seçilen vaktin ezanını, vakit girmiş gibi bildirimiyle hemen çalar.
         *  t = ezan sırası (0 sabah … 4 yatsı). Gerçek vakitte okunmasını engelleyecek bir durum varsa
         *  açıklamasını döner (deneme yine de çalar); ses dosyası açılamıyorsa çalmaz. */
        fun dene(ctx: Context, t: Int): Pair<Boolean, String?> {
            val p = Ayarlar(ctx)
            val ses = etkinSes(ctx, p, t)
            if (!sesOkunabilir(ctx, ses)) return false to "Bu vaktin ezan sesi açılamıyor. Sesi yeniden seçin."
            val vi = Takip.VAKIT_INDEX[t]
            ctx.startForegroundService(Intent(ctx, EzanServisi::class.java).putExtra("ses", ses).putExtra("ad", VakitHesap.ADLAR[vi]))
            val uyari = when {
                !p.ezanAcik -> "Ezan anahtarı kapalı: gerçek vakitte okunmaz."
                !p.ezanVakit(t) -> "${ADLAR[t]} için ezan kapalı: gerçek vakitte okunmaz."
                !kosullarUygun(ctx, p) -> "Telefon titreşim veya sessizde: bu ayarla gerçek vakitte ezan okunmaz. " +
                    "\"Telefon titreşim veya sessizdeyken ezan okunsun mu?\" ayarını açabilirsiniz."
                !Alarmlar.tamZamanliIzinVar(ctx) -> "\"Alarmlar ve hatırlatıcılar\" izni kapalı: gerçek vakitte ezan okunamayabilir."
                else -> null
            }
            return true to uyari
        }

        /** Zil modu ve telefon görüşmesi: ezan okunabilir mi? */
        private fun kosullarUygun(ctx: Context, p: Ayarlar): Boolean {
            val am = ctx.getSystemService(AudioManager::class.java)
            // Görüşme sırasında ezan çalmaz
            if (am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION) return false
            if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL || p.ezanSessizde) return true
            // Telefonu namaz için uygulama sessize aldıysa ve öncesinde zil açıktıysa ezan yine okunur
            return p.oncekiZil == AudioManager.RINGER_MODE_NORMAL
        }

        /** Seçilen ses dosyası hâlâ açılabiliyor mu? */
        fun sesOkunabilir(ctx: Context, ses: String): Boolean = runCatching {
            ctx.contentResolver.openAssetFileDescriptor(Uri.parse(ses), "r")?.close(); true
        }.getOrDefault(false)

        /** Ezan çalamadığında sesli (normal kanal) bildirim */
        fun sesliYedek(ctx: Context, ad: String) {
            Alarmlar.bildir(ctx, 51, "$ad vakti girdi",
                "Ezan sesi okunamadı: dosya bulunamadı ya da erişim izni kalktı. Ezan ayarlarından sesi yeniden seçin.")
        }

        /** Bu vakit için ezan okunacak mı (bildirim sesini kısmak için) */
        fun okunacak(ctx: Context, vakitIndex: Int): Boolean {
            val p = Ayarlar(ctx)
            val t = Takip.VAKIT_INDEX.indexOf(vakitIndex)
            if (t < 0 || !p.ezanAcik || !p.ezanVakit(t)) return false
            val ses = etkinSes(ctx, p, t)
            return kosullarUygun(ctx, p) && sesOkunabilir(ctx, ses)
        }
    }

    private var oynatici: MediaPlayer? = null
    private var odak: android.media.AudioFocusRequest? = null
    private var oturum: android.media.session.MediaSession? = null
    private var vakitAdi = "Namaz"

    /** Ses tuşuna basınca ezan sussun (oynatma oturumu ses tuşlarını yakalar) */
    private fun sesTusuDinle() {
        runCatching {
            val o = android.media.session.MediaSession(this, "EzanVakti")
            o.setPlaybackToRemote(object : android.media.VolumeProvider(android.media.VolumeProvider.VOLUME_CONTROL_RELATIVE, 1, 1) {
                override fun onAdjustVolume(direction: Int) { if (direction != 0) bitir() }
            })
            o.setPlaybackState(android.media.session.PlaybackState.Builder()
                .setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 1f)
                .setActions(android.media.session.PlaybackState.ACTION_STOP).build())
            o.setCallback(object : android.media.session.MediaSession.Callback() {
                override fun onStop() { bitir() }
                override fun onPause() { bitir() }
            })
            o.isActive = true
            oturum = o
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "DURDUR") { bitir(); return START_NOT_STICKY }
        val ses = intent?.getStringExtra("ses") ?: run { bitir(); return START_NOT_STICKY }
        val ad = intent.getStringExtra("ad") ?: "Namaz"
        vakitAdi = ad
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
            .setContentText("Ezan okunuyor · susturmak için ses tuşuna basın")
            .setContentIntent(ac)
            .setDeleteIntent(durdur)
            .addAction(Notification.Action.Builder(null, "Durdur", durdur).build())
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(ID, n)

        okunuyor = true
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
                setOnPreparedListener { it.start(); sesTusuDinle() }
                setOnCompletionListener { bitir() }
                setOnErrorListener { _, _, _ -> sesliYedek(this@EzanServisi, vakitAdi); bitir(); true }
                prepareAsync()
            } catch (_: Exception) { sesliYedek(this@EzanServisi, vakitAdi); bitir() }
        }
        return START_NOT_STICKY
    }

    private fun bitir() {
        okunuyor = false
        oynatici?.let { runCatching { it.stop() }; it.release() }
        oynatici = null
        odak?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; odak = null
        oturum?.let { runCatching { it.isActive = false; it.release() } }; oturum = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        okunuyor = false
        oynatici?.release(); oynatici = null
        odak?.let { runCatching { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } }; odak = null
        oturum?.let { runCatching { it.isActive = false; it.release() } }; oturum = null
        super.onDestroy()
    }
}
