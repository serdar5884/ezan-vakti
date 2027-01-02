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

/** Halka sayaç: solda dolan halka içinde kalan süre, sağda kutular içinde 6 vakit. */
class WidgetHalka : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        WidgetGuncelle.hepsi(ctx)
    }
}

/** Zaman çizgisi: günün vakitleri bir çizgi üzerinde, geçen kısım dolu. */
class WidgetCizgi : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        WidgetGuncelle.hepsi(ctx)
    }
}

/** Yatay vakit şeridi: konum, kalan süre ve 6 vakit (simgeli). */
class WidgetSerit : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        WidgetGuncelle.hepsi(ctx)
    }
}

object WidgetGuncelle {
    val HL = intArrayOf(R.id.w_hl0, R.id.w_hl1, R.id.w_hl2, R.id.w_hl3, R.id.w_hl4, R.id.w_hl5)
    val AD = intArrayOf(R.id.w_ad0, R.id.w_ad1, R.id.w_ad2, R.id.w_ad3, R.id.w_ad4, R.id.w_ad5)
    val SAAT = intArrayOf(R.id.w_saat0, R.id.w_saat1, R.id.w_saat2, R.id.w_saat3, R.id.w_saat4, R.id.w_saat5)
    /** İçinde bulunulan vaktin kutusunu çevreleyen çerçeveler */
    val CR = intArrayOf(R.id.w_cr0, R.id.w_cr1, R.id.w_cr2, R.id.w_cr3, R.id.w_cr4, R.id.w_cr5)

    /** İçinde bulunulan vakit (imsaktan önce: dünün yatsısı) */
    fun bulunulan(d: Durum) = if (d.simdikiIndex == -1) 5 else d.simdikiIndex

    internal fun acPi(ctx: Context) = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Kalan süre "SS:DD" (saniyesiz, yukarı yuvarlanmış dakika). */
    /** "6 saat 44 dk" / "44 dakika" */
    /** Kalan süre sayacı: sistem saymayı kendisi yapar (uygulama kapalı/uykuda olsa da akar). */
    fun sayac(rv: RemoteViews, id: Int, hedefMs: Long, bicim: String? = null) {
        val taban = android.os.SystemClock.elapsedRealtime() + (hedefMs - System.currentTimeMillis())
        rv.setChronometerCountDown(id, true)
        rv.setChronometer(id, taban, bicim, true)
    }

    /** Kalan süre, saniye küçük: büyük sayaç "4:44", yanında küçük sayaç ":38".
     *  İkisi de aynı tabandan sistem sayacı (birlikte akar, uygulama kapalıyken de).
     *  Büyük sayacın sondaki ":ss" kısmı eksi sağ boşlukla, küçük sayacın baştaki "4:44" kısmı
     *  eksi sol boşlukla kutunun dışında kalır ve görünmez. Genişlikler cihazın yazı tipiyle ölçülür. */
    fun sayacSnKucuk(ctx: Context, rv: RemoteViews, id: Int, ikId: Int, snId: Int, hedefMs: Long, buyukSp: Float, kucukSp: Float) {
        val sn = (hedefMs - System.currentTimeMillis()).coerceAtLeast(0) / 1000
        // 1 saatten fazla: yalnız saat:dakika ("4:31"), saniye gizli.
        // 1 saatten az: dakika büyük, saniye küçük ("16" + ":56"). Geçiş tam dakika başında olur,
        // dakikalık yenileme o an görünümü değiştirir.
        val saniyeli = sn < 3600
        rv.setViewVisibility(ikId, if (saniyeli) View.VISIBLE else View.GONE)
        rv.setViewVisibility(snId, if (saniyeli) View.VISIBLE else View.GONE)
        sayac(rv, id, hedefMs)
        sayac(rv, snId, hedefMs)
        val ham = android.text.format.DateUtils.formatElapsedTime(sn)
        val yazi = ham
        val kes = yazi.length - 3
        val n = yazi.length
        val pB = olcer(ctx, buyukSp)
        val bSon = pB.measureText(yazi) - pB.getRunAdvance(yazi, 0, n, 0, n, false, kes)
        rv.setViewPadding(id, 0, 0, -Math.ceil((bSon + pB.textSize * 0.02f).toDouble()).toInt(), 0)
        // Küçük sayaç baştaki "4:42:" kısmını gizler, ":" ayrı yazıdır (rakam kenarı görünmesin diye
        // arada pay kalır). Küçük boyda yazı tipi yuvarlaması farklı olabildiğinden iki ölçümün büyüğü + pay.
        val pK = olcer(ctx, kucukSp)
        val m = ham.length
        val kOn = maxOf(pK.getRunAdvance(ham, 0, m, 0, m, false, m - 2),
            pK.apply { isSubpixelText = true; isLinearText = true }.getRunAdvance(ham, 0, m, 0, m, false, m - 2))
        rv.setViewPadding(snId, -Math.ceil((kOn + pK.textSize * 0.04f).toDouble()).toInt(), 0, 0, 0)
    }

    private fun olcer(ctx: Context, sp: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, ctx.resources.displayMetrics)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        fontFeatureSettings = "tnum"
    }

    fun kalanUzun(ms: Long): String {
        val dk = ((ms.coerceAtLeast(0) + 59_999) / 60_000)
        val s = dk / 60; val d = dk % 60
        return when { s == 0L -> "$d dakika"; d == 0L -> "$s saat"; else -> "$s saat $d dk" }
    }

    /** "1 sa 34 dk" / "34 dk" */
    fun kalanKisa(ms: Long): String {
        val dk = ((ms.coerceAtLeast(0) + 59_999) / 60_000)
        val sa = dk / 60; val d = dk % 60
        return when { sa == 0L -> "$d dk"; d == 0L -> "$sa sa"; else -> "$sa sa $d dk" }
    }

    fun kalanYazi(ms: Long): String {
        val dk = ((ms.coerceAtLeast(0) + 59_999) / 60_000)
        return String.format("%02d:%02d", dk / 60, dk % 60)
    }

    /** Widget renkleri: koyu temada temanın gece rengi, açık temada temanın vurgu renginin koyusu. */
    private fun karistir(a: Int, b: Int, o: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * o).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * o).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * o).toInt())

    private fun koyulas(c: Int, k: Float) = Color.rgb((Color.red(c) * k).toInt(), (Color.green(c) * k).toInt(), (Color.blue(c) * k).toInt())

    /** Açık zeminli widget kullanan temalar: iç kısım temadaki gibi krem, yazılar koyu, vurgu temanın kahvesi. */
    private val ACIK_WIDGET = mapOf("Sütlü Kahve" to "#FBF4EA", "Sade Krem" to "#FFFBF3")

    /** Widget renk paleti. Açık olmayan temalarda eski renkler aynen korunur. */
    class Palet(val acik: Boolean, val zemin: Int, val vurgu: Int, val yazi: Int, val yazi2: Int) {
        /** ikincil yazı: koyu widget'ta yarı saydam beyaz, açık widget'ta temanın ikincil yazı rengi */
        fun soluk(a: Int) = if (acik) yazi2 else Color.argb(a, 255, 255, 255)
        /** pasif vakit kutusu rengi ve saydamlığı */
        val kutu get() = if (acik) vurgu else Color.WHITE
        fun kutuAlfa(a: Int) = if (acik) 30 else a
        /** sıradaki vakit (dolu kutu) üstündeki yazı */
        fun aktifYazi(k: Float) = if (acik) Color.WHITE else koyulas(zemin, k)
        val uyariYazi get() = if (acik) Color.parseColor("#B5541B") else Color.parseColor("#FFD866")
        val uyariCerceve get() = if (acik) Color.parseColor("#D9822B") else Color.parseColor("#FFC83D")
        val cami get() = if (acik) vurgu else Color.WHITE
    }

    fun palet(t: Tema): Palet {
        ACIK_WIDGET[t.ad]?.let { return Palet(true, Color.parseColor(it), t.vurgu, t.yazi, t.yazi2) }
        // Daha açık ve renkli zemin: koyu temalarda temanın açık tonları, açık temalarda vurgu renginin beyaza karışmış hali
        val zemin = if (t.koyu) karistir(t.orta, t.alt, 0.7f) else if (t.ad == "Kabul Kapısı") koyulas(t.vurgu, 0.8f) else karistir(t.vurgu, Color.WHITE, 0.18f)
        val vurgu = if (t.koyu) t.vurgu else Color.parseColor("#FFE08A")
        return Palet(false, zemin, vurgu, Color.WHITE, Color.parseColor("#B3FFFFFF"))
    }

    private fun renkle(rv: RemoteViews, t: Tema, d: Durum, tablolu: Boolean) {
        val pl = palet(t)
        val zemin = pl.zemin
        val vurgu = pl.vurgu
        rv.setInt(R.id.w_zemin, "setColorFilter", zemin)
        rv.setInt(R.id.w_zemin, "setImageAlpha", 242)
        rv.setInt(R.id.w_cami, "setColorFilter", pl.cami)
        rv.setInt(R.id.w_cami, "setImageAlpha", if (pl.acik) 22 else 18)
        rv.setInt(R.id.w_cerceve, "setColorFilter", vurgu)
        rv.setInt(R.id.w_cerceve, "setImageAlpha", 230)
        rv.setTextColor(R.id.w_etiket, vurgu)
        rv.setTextColor(R.id.w_sonraki_ad, pl.yazi)
        rv.setTextColor(R.id.w_sonraki_saat, vurgu)
        rv.setTextColor(R.id.w_sayac, pl.yazi)
        rv.setTextColor(R.id.w_sayac_sn, pl.yazi); rv.setTextColor(R.id.w_sayac_ik, pl.yazi)
        rv.setTextColor(R.id.w_kaldi, pl.soluk(0xCC))
        rv.setTextColor(R.id.w_konum, pl.soluk(0xB3))
        if (tablolu) {
            // Her vakit kendi kutusunda; sıradaki vakit vurgu renginde dolu kutu
            val koyuYazi = pl.aktifYazi(0.4f)
            for (i in 0 until 6) {
                val aktif = i == d.sonrakiIndex
                rv.setViewVisibility(HL[i], View.VISIBLE)
                rv.setInt(HL[i], "setColorFilter", if (aktif) vurgu else pl.kutu)
                rv.setInt(HL[i], "setImageAlpha", if (aktif) 240 else pl.kutuAlfa(30))
                rv.setTextColor(AD[i], if (aktif) koyuYazi else pl.soluk(0xB3))
                rv.setTextColor(SAAT[i], if (aktif) koyuYazi else pl.yazi)
                rv.setTextViewText(AD[i], VakitHesap.ADLAR[i])
                rv.setTextViewText(SAAT[i], Alarmlar.saat(if (aktif) d.sonrakiZaman else d.bugun[i]))
                // İçinde bulunulan vakit vurgu renginde çerçeveli
                rv.setViewVisibility(CR[i], if (i == bulunulan(d)) View.VISIBLE else View.GONE)
                rv.setInt(CR[i], "setColorFilter", vurgu)
            }
            rv.setTextColor(R.id.w_hicri, pl.soluk(0xB3))
            rv.setTextColor(R.id.w_soz, if (pl.acik) pl.yazi else Color.parseColor("#DDFFFFFF"))
            rv.setInt(R.id.w_soz_cizgi, "setColorFilter", pl.kutu)
            rv.setInt(R.id.w_soz_cizgi, "setImageAlpha", if (pl.acik) 60 else 45)
        }
    }

    /** Ekran açılınca sayaç ve widget'lar hemen yenilensin. Ekran kapalıyken telefon dakikalık alarmları
     *  geciktirebildiği (Doze) için ekran açıldığında eski süre görünüyordu. Bu alıcı manifestte tanımlanamaz;
     *  uygulama süreci ayaktayken (her güncellemede) bir kez kaydedilir. */
    @Volatile private var ekranAlici: android.content.BroadcastReceiver? = null
    @Volatile private var sonPlan = 0L
    private fun ekranDinle(ctx: Context) {
        if (ekranAlici != null) return
        val app = ctx.applicationContext
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                runCatching { hepsi(c.applicationContext) }
                // Alarm planlaması ağır: arka planda ve en fazla 5 dakikada bir (saat/dilim değişince her zaman)
                val simdi = System.currentTimeMillis()
                val zorunlu = i.action == Intent.ACTION_TIME_CHANGED || i.action == Intent.ACTION_TIMEZONE_CHANGED
                if (!zorunlu && simdi - sonPlan < 5 * 60_000L) return
                sonPlan = simdi
                val uc = c.applicationContext
                Thread { runCatching { Alarmlar.planla(uc) } }.start()
            }
        }
        val f = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(r, f)
            ekranAlici = r
        }
    }

    fun hepsi(ctx: Context) {
        ekranDinle(ctx)
        val m = AppWidgetManager.getInstance(ctx)
        val d = Vakit.durum(ctx)
        val p = Ayarlar(ctx)
        val t = Temalar.secili(ctx)
        val kalan = kalanYazi(d.sonrakiZaman - System.currentTimeMillis())
        val konum = p.konumAdi.replace(" (Konumum)", "")
        // Son 15 dakika: yanıp sönen ayrı layout (layout değişince widget yeniden kurulur, yanıp sönme hemen başlar)
        val uyari = (d.sonrakiZaman - System.currentTimeMillis()) in 1..15 * 60_000L

        fun doldur(rv: RemoteViews, tablolu: Boolean) {
            renkle(rv, t, d, tablolu)
            rv.setTextViewText(R.id.w_sonraki_ad, VakitHesap.ADLAR[d.sonrakiIndex])
            rv.setTextViewText(R.id.w_sonraki_saat, Alarmlar.saat(d.sonrakiZaman))
            val (bSp, kSp) = if (tablolu) 28f to 15f else 27f to 14f
            sayacSnKucuk(ctx, rv, R.id.w_sayac, R.id.w_sayac_ik, R.id.w_sayac_sn, d.sonrakiZaman, bSp, kSp)
            sayacSnKucuk(ctx, rv, R.id.w_sayac2, R.id.w_sayac2_ik, R.id.w_sayac2_sn, d.sonrakiZaman, bSp, kSp)
            // Son 15 dakika: çerçeve ve kalan süre yanıp söner
            rv.setViewVisibility(R.id.w_uyari, if (uyari) View.VISIBLE else View.INVISIBLE)
            val pl = palet(t)
            rv.setInt(R.id.w_uyari, "setColorFilter", pl.uyariCerceve)
            val sRenk = if (uyari) pl.uyariYazi else pl.yazi
            val sRenk2 = if (uyari) (if (pl.acik) Color.argb(51, Color.red(pl.yazi), Color.green(pl.yazi), Color.blue(pl.yazi)) else Color.parseColor("#33FFFFFF")) else pl.yazi
            rv.setTextColor(R.id.w_sayac, sRenk); rv.setTextColor(R.id.w_sayac_sn, sRenk); rv.setTextColor(R.id.w_sayac_ik, sRenk)
            rv.setTextColor(R.id.w_sayac2, sRenk2); rv.setTextColor(R.id.w_sayac2_sn, sRenk2); rv.setTextColor(R.id.w_sayac2_ik, sRenk2)
            rv.setTextViewText(R.id.w_konum, "⌖ $konum")
            rv.setOnClickPendingIntent(R.id.w_kok, acPi(ctx))
        }

        val buyukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetBuyuk::class.java))
        for (id in buyukIds) {
            val rv = RemoteViews(ctx.packageName, if (uyari) R.layout.widget_buyuk_uyari else R.layout.widget_buyuk)
            doldur(rv, true)
            rv.setTextViewText(R.id.w_etiket, VakitHesap.ADLAR[d.sonrakiIndex].uppercase(java.util.Locale("tr")) + " · " + Alarmlar.saat(d.sonrakiZaman))
            rv.setTextViewText(R.id.w_konum, konum.substringAfterLast(", ").ifBlank { konum })
            rv.setTextViewText(R.id.w_hicri, Takvim.hicri(java.time.LocalDate.now(), p.hicriFark).toString())
            val soz = Hadisler.gunun()
            rv.setTextViewText(R.id.w_soz, "“${soz.metin}”  · ${soz.kaynak.substringBefore(",")}")
            // Kısa açılmışsa söz satırı gizlenir
            val opt = m.getAppWidgetOptions(id)
            val yuk = maxOf(opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
            rv.setViewVisibility(R.id.w_soz_kutu, if (yuk == 0 || yuk >= 135) View.VISIBLE else View.GONE)
            m.updateAppWidget(id, rv)
        }
        val kucukIds = m.getAppWidgetIds(ComponentName(ctx, WidgetKucuk::class.java))
        for (id in kucukIds) {
            val rv = RemoteViews(ctx.packageName, if (uyari) R.layout.widget_kucuk_uyari else R.layout.widget_kucuk)
            doldur(rv, false)
            // Yatay küçük widget: "Öğleye" + sayaç, yanında sıradaki 3 vakit
            val pl = palet(t)
            val vurgu = pl.vurgu
            rv.setTextViewText(R.id.w_etiket, VakitHesap.YONELME[d.sonrakiIndex])
            rv.setInt(R.id.w_ayrac, "setColorFilter", pl.kutu)
            rv.setInt(R.id.w_ayrac, "setImageAlpha", if (pl.acik) 70 else 60)
            val kAd = intArrayOf(R.id.w_k_ad0, R.id.w_k_ad1, R.id.w_k_ad2)
            val kSaat = intArrayOf(R.id.w_k_saat0, R.id.w_k_saat1, R.id.w_k_saat2)
            val kHl = intArrayOf(R.id.w_k_hl0, R.id.w_k_hl1, R.id.w_k_hl2)
            for (j in 0 until 3) {
                val vi = (d.sonrakiIndex + j) % 6
                val ilk = j == 0
                rv.setTextViewText(kAd[j], VakitHesap.ADLAR[vi])
                rv.setTextViewText(kSaat[j], Alarmlar.saat(if (ilk) d.sonrakiZaman else d.bugun[vi]))
                rv.setInt(kHl[j], "setColorFilter", if (ilk) vurgu else pl.kutu)
                rv.setInt(kHl[j], "setImageAlpha", if (ilk) 235 else pl.kutuAlfa(32))
                val yaziRenk = if (ilk) (if (pl.acik) Color.WHITE else Color.parseColor("#26310F")) else pl.yazi
                rv.setTextColor(kAd[j], if (ilk) yaziRenk else pl.soluk(0xCC))
                rv.setTextColor(kSaat[j], yaziRenk)
            }
            m.updateAppWidget(id, rv)
        }

        // Çizimli ve cami fotoğraflı widget'lar
        YeniWidgetlar.hepsi(ctx, m, d, p, konum, uyari)

        // Vakit şeridi
        val seritIds = m.getAppWidgetIds(ComponentName(ctx, WidgetSerit::class.java))
        val tr = java.util.Locale("tr")
        for (id in seritIds) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_serit)
            // Uzun açılan şeritte vakit adları da görünsün
            val opt = m.getAppWidgetOptions(id)
            val yukseklik = maxOf(opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
            val adGorun = if (yukseklik >= 100) android.view.View.VISIBLE else android.view.View.GONE
            for (sid in intArrayOf(R.id.s_ad0, R.id.s_ad1, R.id.s_ad2, R.id.s_ad3, R.id.s_ad4, R.id.s_ad5)) rv.setViewVisibility(sid, adGorun)
            // uygulamanın seçili temasının renkleri (diğer widget'larla aynı)
            val st = Temalar.secili(ctx)
            val sp = palet(st)
            val sZemin = sp.zemin
            val sVurgu = sp.vurgu
            rv.setInt(R.id.s_zemin, "setColorFilter", sZemin)
            rv.setInt(R.id.s_zemin, "setImageAlpha", 242)
            rv.setInt(R.id.s_cami, "setColorFilter", sp.cami)
            rv.setInt(R.id.s_cami, "setImageAlpha", if (sp.acik) 20 else 16)
            rv.setInt(R.id.s_cerceve, "setColorFilter", sVurgu)
            rv.setInt(R.id.s_cerceve, "setImageAlpha", 230)
            rv.setInt(R.id.s_konum_ik, "setColorFilter", sVurgu)
            rv.setTextColor(R.id.s_konum, sVurgu)
            rv.setTextColor(R.id.s_sayac, sp.yazi); rv.setTextColor(R.id.s_sayac_sn, sp.yazi); rv.setTextColor(R.id.s_sayac_ik, sp.yazi)
            rv.setTextColor(R.id.s_hedef, if (sp.acik) sp.yazi2 else Color.parseColor("#E6FFFFFF"))
            val il = konum.substringAfterLast(", ").ifBlank { konum }
            rv.setTextViewText(R.id.s_konum, il.uppercase(tr))
            sayacSnKucuk(ctx, rv, R.id.s_sayac, R.id.s_sayac_ik, R.id.s_sayac_sn, d.sonrakiZaman, 13f, 9f)
            rv.setTextViewText(R.id.s_hedef, VakitHesap.YONELME[d.sonrakiIndex].uppercase(tr) + " KALAN SÜRE")
            val sSaat = intArrayOf(R.id.s_saat0, R.id.s_saat1, R.id.s_saat2, R.id.s_saat3, R.id.s_saat4, R.id.s_saat5)
            val sHl = intArrayOf(R.id.s_hl0, R.id.s_hl1, R.id.s_hl2, R.id.s_hl3, R.id.s_hl4, R.id.s_hl5)
            val sIk = intArrayOf(R.id.s_ik0, R.id.s_ik1, R.id.s_ik2, R.id.s_ik3, R.id.s_ik4, R.id.s_ik5)
            val sCr = intArrayOf(R.id.s_cr0, R.id.s_cr1, R.id.s_cr2, R.id.s_cr3, R.id.s_cr4, R.id.s_cr5)
            for (j in 0 until 6) {
                val aktif = j == d.sonrakiIndex
                rv.setTextViewText(sSaat[j], Alarmlar.saat(if (aktif) d.sonrakiZaman else d.bugun[j]))
                rv.setInt(sHl[j], "setColorFilter", if (aktif) sVurgu else sp.kutu)
                rv.setInt(sHl[j], "setImageAlpha", if (aktif) 240 else sp.kutuAlfa(34))
                rv.setViewVisibility(sCr[j], if (j == bulunulan(d)) View.VISIBLE else View.GONE)
                rv.setInt(sCr[j], "setColorFilter", sVurgu)
                val koyuYazi = sp.aktifYazi(0.45f)
                rv.setInt(sIk[j], "setColorFilter", if (aktif) koyuYazi else sVurgu)
                rv.setTextColor(sSaat[j], if (aktif) koyuYazi else sp.yazi)
                rv.setTextColor(intArrayOf(R.id.s_ad0, R.id.s_ad1, R.id.s_ad2, R.id.s_ad3, R.id.s_ad4, R.id.s_ad5)[j], if (aktif) koyuYazi else sp.soluk(204))
            }
            rv.setOnClickPendingIntent(R.id.s_kok, acPi(ctx))
            m.updateAppWidget(id, rv)
        }

        // Zaman çizgisi
        val cizgiIds = m.getAppWidgetIds(ComponentName(ctx, WidgetCizgi::class.java))
        if (cizgiIds.isNotEmpty()) {
            val simdi = System.currentTimeMillis()
            val pl = palet(t)
            val zemin = pl.zemin
            val vurgu = pl.vurgu
            val NOKTA = intArrayOf(R.id.c_nokta0, R.id.c_nokta1, R.id.c_nokta2, R.id.c_nokta3, R.id.c_nokta4, R.id.c_nokta5)
            val SOL = intArrayOf(R.id.c_sol0, R.id.c_sol1, R.id.c_sol2, R.id.c_sol3, R.id.c_sol4, R.id.c_sol5)
            val SAG = intArrayOf(R.id.c_sag0, R.id.c_sag1, R.id.c_sag2, R.id.c_sag3, R.id.c_sag4, R.id.c_sag5)
            val CAD = intArrayOf(R.id.c_ad0, R.id.c_ad1, R.id.c_ad2, R.id.c_ad3, R.id.c_ad4, R.id.c_ad5)
            val CSAAT = intArrayOf(R.id.c_saat0, R.id.c_saat1, R.id.c_saat2, R.id.c_saat3, R.id.c_saat4, R.id.c_saat5)
            // Geçen vakitler: bugünün vakitlerinden şimdiden önce olanlar
            val gecen = (0 until 6).count { d.bugun[it] <= simdi }
            for (id in cizgiIds) {
                val rv = RemoteViews(ctx.packageName, R.layout.widget_cizgi)
                rv.setInt(R.id.c_zemin, "setColorFilter", zemin)
                rv.setInt(R.id.c_zemin, "setImageAlpha", 242)
                rv.setInt(R.id.c_cami, "setColorFilter", pl.cami)
                rv.setInt(R.id.c_cami, "setImageAlpha", if (pl.acik) 20 else 16)
                rv.setInt(R.id.c_cerceve, "setColorFilter", vurgu)
                rv.setInt(R.id.c_cerceve, "setImageAlpha", 230)
                val tr = java.util.Locale("tr")
                rv.setTextViewText(R.id.c_etiket, "SIRADAKİ · " + VakitHesap.ADLAR[d.sonrakiIndex].uppercase(tr) + " " + Alarmlar.saat(d.sonrakiZaman))
                rv.setTextColor(R.id.c_etiket, vurgu)
                sayacSnKucuk(ctx, rv, R.id.c_kalan, R.id.c_kalan_ik, R.id.c_kalan_sn, d.sonrakiZaman, 26f, 14f)
                rv.setTextColor(R.id.c_kalan, if (uyari) pl.uyariYazi else pl.yazi)
                rv.setTextColor(R.id.c_kalan_sn, if (uyari) pl.uyariYazi else pl.yazi); rv.setTextColor(R.id.c_kalan_ik, if (uyari) pl.uyariYazi else pl.yazi)
                rv.setTextViewText(R.id.c_konum, konum.substringAfterLast(", ").ifBlank { konum })
                rv.setTextColor(R.id.c_konum, pl.soluk(0xB3))
                // Açık widget'ta ilerleme çizgisi temanın kahvesiyle boyanır (Android 12 ve sonrası)
                if (pl.acik && Build.VERSION.SDK_INT >= 31) {
                    val dolu = android.content.res.ColorStateList.valueOf(vurgu)
                    val bos = android.content.res.ColorStateList.valueOf(Color.argb(55, Color.red(vurgu), Color.green(vurgu), Color.blue(vurgu)))
                    for (pb in SOL + SAG) {
                        rv.setColorStateList(pb, "setProgressTintList", dolu)
                        rv.setColorStateList(pb, "setProgressBackgroundTintList", bos)
                    }
                }
                for (i in 0 until 6) {
                    val gecti = i < gecen
                    val sirada = i == gecen && gecen < 6
                    rv.setInt(NOKTA[i], "setColorFilter", if (gecti) vurgu else if (pl.acik) pl.yazi2 else Color.WHITE)
                    rv.setInt(NOKTA[i], "setImageAlpha", if (gecti || sirada) 255 else 90)
                    // Çizgi: i ile i+1 arası, sağ yarısı ilk %50, sonraki noktanın sol yarısı ikinci %50
                    var parca = 0f
                    if (i == gecen - 1 && i < 5) {
                        val bas = d.bugun[i]; val son = d.bugun[i + 1]
                        parca = ((simdi - bas).toFloat() / (son - bas).coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                    val sag = if (i < gecen - 1) 100 else if (i == gecen - 1 && i < 5) (minOf(parca, 0.5f) * 200).toInt() else 0
                    rv.setProgressBar(SAG[i], 100, sag, false)
                    if (i > 0) {
                        val solOnce = i - 1
                        val sol = if (i < gecen) 100 else if (solOnce == gecen - 1) {
                            val bas = d.bugun[solOnce]; val son = d.bugun[i]
                            val p2 = ((simdi - bas).toFloat() / (son - bas).coerceAtLeast(1)).coerceIn(0f, 1f)
                            (((p2 - 0.5f).coerceAtLeast(0f)) * 200).toInt()
                        } else 0
                        rv.setProgressBar(SOL[i], 100, sol, false)
                    }
                    rv.setTextViewText(CAD[i], VakitHesap.ADLAR[i])
                    rv.setTextViewText(CSAAT[i], Alarmlar.saat(if (i == d.sonrakiIndex) d.sonrakiZaman else d.bugun[i]))
                    val vurguMu = i == d.sonrakiIndex
                    rv.setTextColor(CAD[i], if (vurguMu) vurgu else pl.soluk(0xB3))
                    rv.setTextColor(CSAAT[i], if (vurguMu) vurgu else pl.yazi)
                }
                rv.setOnClickPendingIntent(R.id.c_kok, acPi(ctx))
                m.updateAppWidget(id, rv)
            }
        }

        // Halka sayaç
        val halkaIds = m.getAppWidgetIds(ComponentName(ctx, WidgetHalka::class.java))
        if (halkaIds.isNotEmpty()) {
            val simdi = System.currentTimeMillis()
            val pl = palet(t)
            val zemin = pl.zemin
            val vurgu = pl.vurgu
            // Halka: önceki vakitten sıradakine geçen sürenin oranı
            val onceki = if (d.sonrakiIndex > 0 && d.sonrakiZaman == d.bugun[d.sonrakiIndex]) d.bugun[d.sonrakiIndex - 1]
                else if (d.sonrakiIndex == 0 && d.sonrakiZaman > d.bugun[5]) d.bugun[5] else d.sonrakiZaman - 6 * 3600_000L
            val oran = ((simdi - onceki).toFloat() / (d.sonrakiZaman - onceki).coerceAtLeast(1)).coerceIn(0f, 1f)
            val yo = ctx.resources.displayMetrics.density
            val boy = (92 * yo).toInt().coerceAtMost(360)
            val bmp = Bitmap.createBitmap(boy, boy, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            val kal = 7 * yo
            val r = RectF(kal / 2 + 2, kal / 2 + 2, boy - kal / 2 - 2, boy - kal / 2 - 2)
            val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = kal; strokeCap = Paint.Cap.ROUND }
            boya.color = if (pl.acik) Color.argb(45, Color.red(vurgu), Color.green(vurgu), Color.blue(vurgu)) else Color.argb(45, 255, 255, 255)
            cv.drawArc(r, 0f, 360f, false, boya)
            boya.color = if (uyari) pl.uyariYazi else vurgu
            if (oran > 0.005f) cv.drawArc(r, -90f, 360f * oran, false, boya)
            val ID_HL = intArrayOf(R.id.h_hl0, R.id.h_hl1, R.id.h_hl2, R.id.h_hl3, R.id.h_hl4, R.id.h_hl5)
            val ID_AD = intArrayOf(R.id.h_ad0, R.id.h_ad1, R.id.h_ad2, R.id.h_ad3, R.id.h_ad4, R.id.h_ad5)
            val ID_SAAT = intArrayOf(R.id.h_saat0, R.id.h_saat1, R.id.h_saat2, R.id.h_saat3, R.id.h_saat4, R.id.h_saat5)
            val ID_CR = intArrayOf(R.id.h_cr0, R.id.h_cr1, R.id.h_cr2, R.id.h_cr3, R.id.h_cr4, R.id.h_cr5)
            val koyuYazi = pl.aktifYazi(0.4f)
            for (id in halkaIds) {
                val rv = RemoteViews(ctx.packageName, R.layout.widget_halka)
                rv.setInt(R.id.h_zemin, "setColorFilter", zemin)
                rv.setInt(R.id.h_zemin, "setImageAlpha", 242)
                rv.setInt(R.id.h_cerceve, "setColorFilter", vurgu)
                rv.setInt(R.id.h_cerceve, "setImageAlpha", 230)
                rv.setImageViewBitmap(R.id.h_halka, bmp)
                sayacSnKucuk(ctx, rv, R.id.h_kalan, R.id.h_kalan_ik, R.id.h_kalan_sn, d.sonrakiZaman, 19f, 11f)
                rv.setTextColor(R.id.h_kalan, if (uyari) pl.uyariYazi else pl.yazi)
                rv.setTextColor(R.id.h_kalan_sn, if (uyari) pl.uyariYazi else pl.yazi); rv.setTextColor(R.id.h_kalan_ik, if (uyari) pl.uyariYazi else pl.yazi)
                rv.setTextViewText(R.id.h_hedef, VakitHesap.YONELME[d.sonrakiIndex])
                rv.setTextColor(R.id.h_hedef, vurgu)
                rv.setTextViewText(R.id.h_alt, konum.substringAfterLast(", ").ifBlank { konum } + " · " + Takvim.hicri(java.time.LocalDate.now(), p.hicriFark))
                rv.setTextColor(R.id.h_alt, pl.soluk(0xB3))
                for (i in 0 until 6) {
                    val aktif = i == d.sonrakiIndex
                    rv.setInt(ID_HL[i], "setColorFilter", if (aktif) vurgu else pl.kutu)
                    rv.setInt(ID_HL[i], "setImageAlpha", if (aktif) 240 else pl.kutuAlfa(30))
                    rv.setViewVisibility(ID_CR[i], if (i == bulunulan(d)) View.VISIBLE else View.GONE)
                    rv.setInt(ID_CR[i], "setColorFilter", vurgu)
                    rv.setTextViewText(ID_SAAT[i], Alarmlar.saat(if (aktif) d.sonrakiZaman else d.bugun[i]))
                    rv.setTextColor(ID_AD[i], if (aktif) koyuYazi else pl.soluk(0xC8))
                    rv.setTextColor(ID_SAAT[i], if (aktif) koyuYazi else pl.yazi)
                }
                rv.setOnClickPendingIntent(R.id.h_kok, acPi(ctx))
                m.updateAppWidget(id, rv)
            }
        }

        DurumBildirimi.guncelle(ctx, d)
        BildirimTemizlik.temizle(ctx)
        dakikaPlanla(ctx, buyukIds.isNotEmpty() || kucukIds.isNotEmpty() || seritIds.isNotEmpty() || cizgiIds.isNotEmpty() || halkaIds.isNotEmpty() || p.durumModu != 3)
    }

    /** Ekran açıkken her dakika başında yenile. Uyandırmayan alarm: telefon uyurken kurulmaz,
     *  ekran açılınca (SCREEN_ON) zaten hemen yenilenir. Böylece pil ve Play "aşırı uyandırma" sorunu olmaz. */
    private fun dakikaPlanla(ctx: Context, aktif: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 103,
            Intent(ctx, VakitAlarmReceiver::class.java).apply { action = "DAKIKA" },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
        if (!aktif) return
        val zaman = (System.currentTimeMillis() / 60_000 + 1) * 60_000 + 300
        val tur = AlarmManager.RTC
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(tur, zaman, pi) else am.set(tur, zaman, pi)
        } catch (e: SecurityException) {
            am.set(tur, zaman, pi)
        }
    }
}

/** Bildirim çubuğunda sürekli duran sayaç ve vakit tablosu. */
object DurumBildirimi {
    const val KANAL = "durum_cubugu"
    const val KANAL_KILIT = "durum_kilit"
    const val KANAL_GIZLI = "durum_gizli"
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
        if (nm.getNotificationChannel(KANAL_GIZLI) == null) {
            // En düşük önem: durum çubuğunda simge görünmez, sadece aşağı çekince görünür
            val k = NotificationChannel(KANAL_GIZLI, "Sayaç (simgesiz)", NotificationManager.IMPORTANCE_MIN)
            k.description = "Bildirim panelinde kalan süre; durum çubuğunda simge göstermez"
            k.setShowBadge(false); k.setSound(null, null); k.enableVibration(false)
            nm.createNotificationChannel(k)
        }
        if (nm.getNotificationChannel(KANAL_KILIT) == null) {
            // Sessiz ama kilit ekranında görünen kanal (önem: varsayılan, ses/titreşim yok)
            val k = NotificationChannel(KANAL_KILIT, "Kilit ekranında vakitler", NotificationManager.IMPORTANCE_DEFAULT)
            k.description = "Sıradaki vakit ve günün vakitleri kilit ekranında görünür"
            k.setShowBadge(false); k.setSound(null, null); k.enableVibration(false)
            k.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(k)
        }
    }

    /** Durum çubuğu simgesi: cami silüeti içinde kalan dakika (silüet beyaz, sayı şeffaf oyuk) */
    /** Durum çubuğu simgesi: beyaz hilal içinde dakika sayısı (rakamlar okunaklı kalacak şekilde). */
    private fun dakikaIkonu(dk: Long): Icon {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val hilal = android.graphics.Path().apply {
            addCircle(48f, 48f, 46f, android.graphics.Path.Direction.CW)
            val kesik = android.graphics.Path().apply { addCircle(70f, 48f, 44f, android.graphics.Path.Direction.CW) }
            op(kesik, android.graphics.Path.Op.DIFFERENCE)
        }
        c.drawPath(hilal, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL })
        val iki = dk >= 10
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
            textSize = if (iki) 50f else 66f
        }
        val y = 49f - (p.descent() + p.ascent()) / 2f
        c.drawText(dk.toString(), if (iki) 64f else 62f, y, p)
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
        else "$ad ${Alarmlar.saat(d.sonrakiZaman)} vaktine ${WidgetGuncelle.kalanUzun(kalanMs)} kaldı"
        // Başlıkta sonraki vaktin saati de görünür: "Yatsı 18:50 vaktine" (saat kalın)
        val sonrakiSaat = Alarmlar.saat(d.sonrakiZaman)
        val adSaat = android.text.SpannableString("$ad $sonrakiSaat vaktine").apply {
            setSpan(android.text.style.StyleSpan(Typeface.BOLD), ad.length + 1, ad.length + 1 + sonrakiSaat.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val vurgulu = if (d.simdikiIndex == -1) 5 else d.simdikiIndex

        fun gorunum(layout: Int, tabloZorla: Boolean): RemoteViews {
            val rv = RemoteViews(ctx.packageName, layout)
            if (mod == 2) {
                rv.setTextViewText(R.id.n_baslik, baslik)
                rv.setViewVisibility(R.id.n_sayac, View.GONE); rv.setViewVisibility(R.id.n_kaldi, View.GONE)
            } else {
                rv.setTextViewText(R.id.n_baslik, adSaat)
                rv.setViewVisibility(R.id.n_sayac, View.VISIBLE); rv.setViewVisibility(R.id.n_kaldi, View.VISIBLE)
                WidgetGuncelle.sayac(rv, R.id.n_sayac, d.sonrakiZaman)
            }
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

        val ikon = if (ayar.sonSaatDakika && kalanDk in 1..ayar.sonSaatSure.toLong()) dakikaIkonu(kalanDk)
        else Icon.createWithResource(ctx, R.drawable.ic_bos)
        val ac = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val kilit = ayar.kilitEkrani
        val sonSaat = ayar.sonSaatDakika && kalanDk in 1..ayar.sonSaatSure.toLong()
        // Kilit ekranı açıksa ya da son saatte dakika gösterilecekse simge görünür; aksi hâlde durum çubuğu boş kalır
        val n = Notification.Builder(ctx, when { kilit -> KANAL_KILIT; sonSaat -> KANAL; else -> KANAL_GIZLI })
            .setSmallIcon(ikon)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setColor(t.vurgu)
            .setContentTitle(baslik)
            .setCustomContentView(gorunum(R.layout.notif_kucuk, kilit))
            .setCustomBigContentView(gorunum(R.layout.notif_buyuk, true))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setContentIntent(ac)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            // Kendi grubu: uygulamanın başka bildirimleri (vakit, duyuru) çoğalınca sistem hepsini tek gruba toplar ve
            // durum çubuğunda grubun ilk simgesini gösterir; o simge bir daha yenilenmez (sayı donar). Ayrı grup buna engel olur.
            .setGroup(GRUP)
            .build()
        // kanal değişince eski kanaldaki bildirimi kaldırmak gerekmez: aynı ID ile yenisi gelir
        // Bazı telefonlar (HiOS, MIUI vb.) aynı bildirim güncellenince durum çubuğundaki simgeyi yenilemiyor,
        // ancak bildirim paneli açılınca yeniliyor. Dakika değiştiyse bildirimi kaldırıp yeniden göstererek simgeyi zorla yeniliyoruz.
        // Son gösterilen simge kalıcı tutulur: telefon uygulamayı arka planda kapatıp açınca da yenileme atlanmasın.
        val sp = ctx.getSharedPreferences("durum_simge", Context.MODE_PRIVATE)
        val simgeAnahtar = if (sonSaat) kalanDk.toInt() else -1
        val sonSimge = sp.getInt("son", Int.MIN_VALUE)
        try {
            if (simgeAnahtar != sonSimge && (simgeAnahtar != -1 || sonSimge != -1)) nm.cancel(ID)
            nm.notify(ID, n)
            if (simgeAnahtar != sonSimge) sp.edit().putInt("son", simgeAnahtar).apply()
        } catch (_: SecurityException) { }
    }
    private const val GRUP = "durum_sayaci"
}

/** Okunmayan bildirimler çubukta birikmesin: [SURE] geçenler kendiliğinden kalkar.
 *  Duyurular uygulama kapalıyken sistemce gösterildiğinden (süre verilemez) burada temizlenir; önce uygulamadaki listeye alınır. */
object BildirimTemizlik {
    const val SURE = 3 * 3600_000L
    /** Kalması gerekenler: sayaç (7), ezan okunuyor (50), sessiz mod (40, 41), Kur'an indirme (60) */
    private val KORU = setOf(7, 40, 41, 50, 60)

    fun temizle(ctx: Context) {
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            val simdi = System.currentTimeMillis()
            val sabit = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY
            val eski = nm.activeNotifications.filter { s ->
                !(s.tag == null && s.id in KORU) && (s.notification.flags and sabit) == 0 && simdi - s.postTime > SURE
            }
            if (eski.isEmpty()) return
            runCatching { Duyurular.topla(ctx) }
            eski.forEach { nm.cancel(it.tag, it.id) }
        }
    }
}
