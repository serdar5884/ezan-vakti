package com.serdar.ezanvakti

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Cuma namazında ve (isteğe bağlı) vakitlerde telefonu sessize alır, süre bitince eski haline döndürür.
 * Kaçırılmaması için: kesin alarm + uygulama/alarm her çalıştığında "şu an pencerenin içinde miyiz" kontrolü.
 */
object Sessiz {
    private const val REQ_BASLA = 110
    private const val REQ_BITIR = 111

    data class Pencere(val baslangic: Long, val bitis: Long, val neden: String)

    fun dndIzniVar(ctx: Context): Boolean =
        ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    /** Bugün ve sonraki 7 günün sessiz pencereleri (sıralı). */
    fun pencereler(ctx: Context): List<Pencere> {
        val p = Ayarlar(ctx)
        val liste = mutableListOf<Pencere>()
        val bugun = LocalDate.now()
        for (g in 0..7) {
            val gun = bugun.plusDays(g.toLong())
            val v = Vakit.bugunIcin(ctx, gun)
            val cuma = gun.dayOfWeek == DayOfWeek.FRIDAY
            if (cuma && p.cumaSessiz) {
                liste.add(Pencere(v[2], v[2] + p.cumaSessizDk * 60_000L, "Cuma namazı"))
            }
            if (p.vakitSessiz) {
                for (i in intArrayOf(0, 2, 3, 4, 5)) {
                    if (i == 2 && cuma && p.cumaSessiz) continue
                    if (!p.vakitSessizAcik(i)) continue
                    liste.add(Pencere(v[i], v[i] + p.vakitSessizDk * 60_000L, "${VakitHesap.ADLAR[i]} namazı"))
                }
            }
        }
        return liste.sortedBy { it.baslangic }
    }

    private fun pi(ctx: Context, req: Int, action: String, extra: (Intent) -> Unit = {}) =
        PendingIntent.getBroadcast(ctx, req, Intent(ctx, VakitAlarmReceiver::class.java).apply { this.action = action; extra(this) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun kur(ctx: Context, zaman: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        }
    }

    /** Alarmları kurar; şu an bir pencerenin içindeysek hemen sessize alır. */
    fun planla(ctx: Context) {
        val p = Ayarlar(ctx)
        val simdi = System.currentTimeMillis()
        val liste = pencereler(ctx)
        val aktif = liste.firstOrNull { simdi >= it.baslangic && simdi < it.bitis }
        if (aktif != null && p.sessizUygulanan != aktif.baslangic) uygula(ctx, aktif)
        // Süresi geçmiş ama geri açılmamış sessizlik varsa düzelt
        if (p.oncekiZil != -1 && p.sessizBitis in 1..simdi) geriAl(ctx)
        val sonraki = liste.firstOrNull { it.baslangic > simdi }
        if (sonraki != null) {
            kur(ctx, sonraki.baslangic, pi(ctx, REQ_BASLA, "SESSIZ_BASLA") {
                it.putExtra("b", sonraki.baslangic); it.putExtra("s", sonraki.bitis); it.putExtra("n", sonraki.neden)
            })
        } else ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, REQ_BASLA, "SESSIZ_BASLA"))
    }

    fun uygula(ctx: Context, pen: Pencere) {
        val p = Ayarlar(ctx)
        val am = ctx.getSystemService(AudioManager::class.java)
        if (p.oncekiZil == -1) p.oncekiZil = am.ringerMode
        val hedef = if (p.sessizTur == 1 && dndIzniVar(ctx)) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_VIBRATE
        try { am.ringerMode = hedef } catch (_: SecurityException) {
            try { am.ringerMode = AudioManager.RINGER_MODE_VIBRATE } catch (_: SecurityException) { }
        }
        p.sessizUygulanan = pen.baslangic
        p.sessizBitis = maxOf(p.sessizBitis, pen.bitis)
        kur(ctx, p.sessizBitis, pi(ctx, REQ_BITIR, "SESSIZ_BITIR"))
        Alarmlar.bildir(ctx, 40, "${pen.neden} için sessize alındı",
            "Telefon ${if (hedef == AudioManager.RINGER_MODE_SILENT) "sessiz" else "titreşim"} modunda. ${Alarmlar.saat(p.sessizBitis)}'de eski haline dönecek.",
            sessiz = true)
    }

    fun geriAl(ctx: Context) {
        val p = Ayarlar(ctx)
        val onceki = p.oncekiZil
        if (onceki != -1) {
            val am = ctx.getSystemService(AudioManager::class.java)
            // Kullanıcı bu arada sesi kendisi açtıysa dokunma
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                try { am.ringerMode = onceki } catch (_: SecurityException) {
                    try { am.ringerMode = AudioManager.RINGER_MODE_NORMAL } catch (_: SecurityException) {
                        Alarmlar.bildir(ctx, 41, "Telefon sessizde kaldı",
                            "Rahatsız Etmeyin izni kaldırıldığı için ses geri açılamadı. Lütfen telefonun sesini elle açın.")
                    }
                }
            }
        }
        p.oncekiZil = -1
        p.sessizBitis = 0L
        ctx.getSystemService(NotificationManager::class.java).cancel(40)
    }
}
