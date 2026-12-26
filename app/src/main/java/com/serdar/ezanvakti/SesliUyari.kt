package com.serdar.ezanvakti

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder

/**
 * Önceden hatırlatmada kalan süreyi sesli söyler: "Ezana on dakika kaldı".
 * Cümleler uygulamanın içinde hazır kayıttır (assets/sesli_uyari, Google Text-to-Speech tr-TR-Wavenet-E); internet gerekmez.
 */
object SesliUyari {
    const val KANAL = "vakit_sesli_uyari"
    /** Hatırlatma bundan fazla geciktiyse söylenen süre yanlış olur: konuşulmaz, yalnız bildirim gelir */
    private const val EN_COK_GECIKME = 90_000L

    /** i: VakitHesap sırası (1 güneş: ezanı olmadığı için "Güneşin doğmasına ... kaldı") */
    private fun dosya(i: Int, dk: Int) = "sesli_uyari/${if (i == 1) "gunes" else "ezan"}_$dk.mp3"

    private fun kayitVar(ctx: Context, i: Int, dk: Int) = runCatching { ctx.assets.openFd(dosya(i, dk)).close(); true }.getOrDefault(false)

    /** Şu an konuşmaya engel olan durum (kullanıcıya gösterilecek cümle); yoksa null */
    fun engel(ctx: Context): String? {
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        return when {
            am.mode != AudioManager.MODE_NORMAL -> "Telefon görüşmesi sırasında sesli uyarı konuşmaz."
            nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL -> "Rahatsız Etmeyin açık: sesli uyarı konuşmaz."
            am.ringerMode != AudioManager.RINGER_MODE_NORMAL -> "Telefon sessizde veya titreşimde: sesli uyarı konuşmaz."
            am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0 -> "Bildirim sesi kısık: sesli uyarı duyulmaz."
            else -> null
        }
    }

    /** Hatırlatmayı sesli verir. Sesli verilemiyorsa false döner; o zaman normal bildirim gösterilmelidir. */
    fun hatirlat(ctx: Context, i: Int, dk: Int, zaman: Long, baslik: String, metin: String): Boolean {
        if (dk <= 0 || !Ayarlar(ctx).sesliUyari || !kayitVar(ctx, i, dk)) return false
        if (kotlin.math.abs(System.currentTimeMillis() - zaman) > EN_COK_GECIKME) return false
        // Ezan ya da uygulamada Kur'an okunurken üstüne konuşulmaz; ezber gibi mikrofonla kayıt yapılırken de susulur
        if (engel(ctx) != null || EzanServisi.okunuyor || MainActivity.okumaSuruyor()) return false
        if (ctx.getSystemService(AudioManager::class.java).activeRecordingConfigurations.isNotEmpty()) return false
        // Kullanıcı vakit bildirimlerini telefon ayarından kapattıysa sesli de verilmez
        val kanal = ctx.getSystemService(NotificationManager::class.java).getNotificationChannel(Alarmlar.kanal(ctx))
        if (kanal?.importance == NotificationManager.IMPORTANCE_NONE) return false
        return baslat(ctx, i, dk, 20, baslik, metin)
    }

    /** "Dinle": uyarıyı bildirimiyle birlikte hemen verir. Seçili ilk hatırlatma süresini söyler (seçili yoksa 10 dk).
     *  Dönen metin kullanıcıya gösterilir (null: söylenecek bir şey yok). */
    fun dene(ctx: Context): String? {
        val p = Ayarlar(ctx)
        val i = (0 until 6).firstOrNull { p.onceDk(it) > 0 && it != 1 } ?: (if (p.onceDk(1) > 0) 1 else 2)
        val dk = p.onceDk(i).takeIf { it > 0 && kayitVar(ctx, i, it) } ?: 10
        val e = engel(ctx)
        if (e != null) return e
        return if (baslat(ctx, i, dk, 99, "Sesli uyarı denemesi", "Vakit yaklaşınca kalan süre böyle söylenir.")) null else "Ses çalınamadı."
    }

    private fun baslat(ctx: Context, i: Int, dk: Int, id: Int, baslik: String, metin: String): Boolean = try {
        ctx.startForegroundService(Intent(ctx, SesliUyariServisi::class.java)
            .putExtra("dosya", dosya(i, dk)).putExtra("id", id).putExtra("baslik", baslik).putExtra("metin", metin))
        true
    } catch (_: Exception) { false }   // arka plandan servis başlatılamadı (izin ya da pil kısıtlaması)

    /** Bildirim sesi çalmayan, titreşen kanal: ses yerine konuşma duyulur */
    fun kanalOlustur(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) != null) return
        nm.createNotificationChannel(NotificationChannel(KANAL, "Sesli uyarı", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Vakte kalan süre sesli söylenirken gelen bildirim"
            setSound(null, null); enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        })
    }
}

/** Kaydı ekran kapalıyken de kesilmeden çalan kısa ömürlü servis; bitince bildirim normal hatırlatma olarak kalır. */
class SesliUyariServisi : Service() {
    private var oynatici: MediaPlayer? = null
    private var odak: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val dosya = intent?.getStringExtra("dosya") ?: run { stopSelf(); return START_NOT_STICKY }
        val id = intent.getIntExtra("id", 20)
        val baslik = intent.getStringExtra("baslik") ?: ""; val metin = intent.getStringExtra("metin") ?: ""
        // Ses verilemezse hatırlatma kaybolmasın: normal (kendi sesiyle gelen) bildirime dönülür
        fun yedek() { birak(); stopForeground(STOP_FOREGROUND_DETACH); Alarmlar.bildir(this, id, baslik, metin); stopSelf() }
        try {
            SesliUyari.kanalOlustur(this)
            val n = Alarmlar.bildirimKur(this, id, baslik, metin, SesliUyari.KANAL)
            if (Build.VERSION.SDK_INT >= 29) startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(id, n)
            birak()
            val aa = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            // Müzik vb. çalıyorsa cümle bitene kadar dursun
            odak = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(aa).build().also {
                getSystemService(AudioManager::class.java).requestAudioFocus(it)
            }
            val mp = MediaPlayer(); oynatici = mp
            mp.setAudioAttributes(aa)
            assets.openFd(dosya).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            mp.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK)
            mp.setOnCompletionListener { birak(); stopForeground(STOP_FOREGROUND_DETACH); stopSelf() }
            mp.setOnErrorListener { _, _, _ -> yedek(); true }
            mp.prepare(); mp.start()
        } catch (_: Exception) { yedek() }
        return START_NOT_STICKY
    }

    private fun birak() {
        oynatici?.let { runCatching { it.release() } }; oynatici = null
        odak?.let { runCatching { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } }; odak = null
    }

    override fun onDestroy() { birak(); super.onDestroy() }
}
