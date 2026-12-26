package com.serdar.ezanvakti

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.lang.ref.SoftReference
import java.util.concurrent.ConcurrentHashMap

/** Çizimli ve fotoğraflı widget'ların ortak davranışı (çizim: WidgetCizim.kt) */
abstract class YeniWidgetTemel : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        YeniWidgetlar.unut(ids); WidgetGuncelle.hepsi(ctx); Alarmlar.planla(ctx)
    }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) { WidgetGuncelle.hepsi(ctx) }
    override fun onEnabled(ctx: Context) { Alarmlar.planla(ctx) }
    override fun onDeleted(ctx: Context, ids: IntArray) { YeniWidgetlar.unut(ids) }
}
class WidgetGokyuzu : YeniWidgetTemel()
class WidgetKandiller : YeniWidgetTemel()
class WidgetKemer : YeniWidgetTemel()
class WidgetKadran : YeniWidgetTemel()
class WidgetTakvim : YeniWidgetTemel()
class WidgetSaydam : YeniWidgetTemel()
class WidgetMini : YeniWidgetTemel()
class WidgetCini : YeniWidgetTemel()
class WidgetMinareler : YeniWidgetTemel()
class WidgetHilalCami : YeniWidgetTemel()
class WidgetKemerliHilal : YeniWidgetTemel()
class WidgetKartpostal : YeniWidgetTemel()
class WidgetYarim : YeniWidgetTemel()
class WidgetAksamGece : YeniWidgetTemel()
class WidgetInce : YeniWidgetTemel()

object YeniWidgetlar {
    class Tanim(val sinif: Class<*>, val tasarim: WidgetCizim.Tasarim, val aciklama: String, val boyut: String, val onizleme: Int, val fotolu: Boolean = false,
                /** resmi zamanla değişenler (güneşin, okun yeri): kaç dakikada bir yeniden çizilir */
                val dakikada: Int = 0)

    val LISTE by lazy { listOf(
        Tanim(WidgetGokyuzu::class.java, WidgetCizim.GOKYUZU, "Güneş ve hilal gün boyu ilerler, gökyüzü vakte göre değişir", "4×2", R.drawable.widget_onizleme_gokyuzu, dakikada = 10),
        Tanim(WidgetKandiller::class.java, WidgetCizim.KANDILLER, "Sıradaki vaktin kandili yanar", "4×2", R.drawable.widget_onizleme_kandiller),
        Tanim(WidgetCini::class.java, WidgetCizim.CINI, "Çini kenarlı, altı vakit listeli", "4×2", R.drawable.widget_onizleme_cini),
        Tanim(WidgetTakvim::class.java, WidgetCizim.TAKVIM, "Tarih ve altı vakit bir arada", "2×3", R.drawable.widget_onizleme_takvim),
        Tanim(WidgetKemer::class.java, WidgetCizim.KEMER, "Mihrap biçiminde, kalan süre ve sıradaki iki vakit", "2×2", R.drawable.widget_onizleme_kemer),
        Tanim(WidgetKadran::class.java, WidgetCizim.KADRAN, "24 saatlik kadranda günün vakitleri", "2×2", R.drawable.widget_onizleme_kadran, dakikada = 10),
        Tanim(WidgetSaydam::class.java, WidgetCizim.SAYDAM, "Arka plansız, yalnız yazı", "2×2", R.drawable.widget_onizleme_saydam),
        Tanim(WidgetMini::class.java, WidgetCizim.MINI, "En küçüğü, yalnız kalan süre", "2×1", R.drawable.widget_onizleme_mini),
        Tanim(WidgetHilalCami::class.java, WidgetCizim.HILAL, "Cami, hilal ve altı vakit", "4×3", R.drawable.widget_onizleme_hilalcami, true),
        Tanim(WidgetMinareler::class.java, WidgetCizim.MINARELER, "Gece ışıklı minareler ve altı vakit", "4×2", R.drawable.widget_onizleme_minareler, true),
        Tanim(WidgetYarim::class.java, WidgetCizim.YARIM, "Solda kalan süre, sağda cami", "4×2", R.drawable.widget_onizleme_yarim, true),
        Tanim(WidgetInce::class.java, WidgetCizim.INCE, "Tek satır, kubbe ve hilal", "4×1", R.drawable.widget_onizleme_ince, true),
        Tanim(WidgetKemerliHilal::class.java, WidgetCizim.KEMERLI, "Kemer içinde cami ve hilal", "2×3", R.drawable.widget_onizleme_kemerlihilal, true),
        Tanim(WidgetKartpostal::class.java, WidgetCizim.KARTPOSTAL, "Üstte gece resmi, altta kalan süre", "2×3", R.drawable.widget_onizleme_kartpostal, true),
        Tanim(WidgetAksamGece::class.java, WidgetCizim.AKSAMGECE, "Akşam olunca resmi kendiliğinden geceye döner", "2×2", R.drawable.widget_onizleme_aksamgece, true)
    ) }

    /** Widget'ta şu an duran resmin tanımı ve sayacının yeri: değişmediyse yalnız sayaç yenilenir (pil ve bellek için) */
    private class Son(val anahtar: String, val yer: WidgetCizim.Yer)
    private val son = ConcurrentHashMap<Int, Son>()
    fun unut(ids: IntArray) { ids.forEach { son.remove(it) } }

    internal class ResKaynak(val ctx: Context) : WidgetCizim.Kaynak {
        override fun font(ad: String): Typeface = when (ad) {
            WidgetCizim.SAAT -> Typeface.DEFAULT_BOLD
            WidgetCizim.SAAT_ORTA -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            "saat_duz" -> Typeface.SANS_SERIF
            else -> yazilar.getOrPut(ad) { ctx.resources.getFont(when (ad) {
                "jakarta_kalin" -> R.font.jakarta_kalin; "cormorant_kalin" -> R.font.cormorant_kalin
                "playfair_kalin" -> R.font.playfair_kalin; "great_vibes" -> R.font.great_vibes; else -> R.font.jakarta }) }
        }
        override fun foto(ad: String): Bitmap = fotolar[ad]?.get() ?: BitmapFactory.decodeResource(ctx.resources, when (ad) {
            "gece" -> R.drawable.widget_foto_gece; "yan" -> R.drawable.widget_foto_yan; else -> R.drawable.widget_foto_on
        }, BitmapFactory.Options().apply { inScaled = false }).also { fotolar[ad] = SoftReference(it) }
    }
    private val yazilar = ConcurrentHashMap<String, Typeface>()
    private val fotolar = ConcurrentHashMap<String, SoftReference<Bitmap>>()

    fun hepsi(ctx: Context, m: AppWidgetManager, d: Durum, p: Ayarlar, konum: String, uyari: Boolean) {
        val var_ = LISTE.mapNotNull { t -> m.getAppWidgetIds(ComponentName(ctx, t.sinif)).takeIf { it.isNotEmpty() }?.let { t to it } }
        if (var_.isEmpty()) return
        val v = veri(d, p, konum); val kay = ResKaynak(ctx)
        // Bir widget'taki aksilik diğerlerini durdurmasın
        for ((t, ids) in var_) for (id in ids) runCatching { yenile(ctx, m, id, t, v, d.sonrakiZaman, uyari, kay) }
            .onFailure { android.util.Log.e("YeniWidget", t.tasarim.ad, it) }
    }

    /** seciliGun ve vakitler: uygulamanın ana sayfasında başka bir gün seçiliyse o günün saatleri; cevir: uygulama dili */
    internal fun veri(d: Durum, p: Ayarlar, konum: String, seciliGun: java.time.LocalDate? = null, vakitler: LongArray? = null, cevir: ((String) -> String)? = null): WidgetCizim.Veri {
        val dilim = java.time.ZoneId.systemDefault(); val an = java.time.ZonedDateTime.now(dilim); val gun = seciliGun ?: an.toLocalDate()
        val ms = vakitler ?: LongArray(6) { if (it == d.sonrakiIndex) d.sonrakiZaman else d.bugun[it] }
        val h = Takvim.hicri(gun, p.hicriFark)
        return WidgetCizim.Veri(
            saat = Array(6) { Alarmlar.saat(ms[it]) },
            dk = IntArray(6) { java.time.Instant.ofEpochMilli(ms[it]).atZone(dilim).let { z -> z.hour * 60 + z.minute } },
            simdi = an.hour * 60 + an.minute, sonraki = d.sonrakiIndex, bulunulan = WidgetGuncelle.bulunulan(d),
            gun = gun.dayOfMonth, ayYil = Takvim.AYLAR[gun.monthValue - 1].uppercase(java.util.Locale("tr")) + " " + gun.year, gunAdi = Takvim.GUNLER[gun.dayOfWeek.value - 1],
            hicri = h.toString().let { cevir?.invoke(it) ?: it }, hicriKisa = "${h.gun} ${h.ayAdi}", il = konum.substringAfterLast(", ").ifBlank { konum },
            adlar = if (cevir == null) VakitHesap.ADLAR else Array(6) { cevir(VakitHesap.ADLAR[it]) },
            yonelmeYazi = cevir?.invoke(VakitHesap.ADLAR[d.sonrakiIndex]), vurgulu = vakitler == null)
    }

    private fun yenile(ctx: Context, m: AppWidgetManager, id: Int, t: Tanim, v: WidgetCizim.Veri, hedef: Long, uyari: Boolean, kay: WidgetCizim.Kaynak) {
        val o = m.getAppWidgetOptions(id); val yog = ctx.resources.displayMetrics.density
        val yatay = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        var en = o.getInt(if (yatay) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        var boy = o.getInt(if (yatay) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (en <= 0 || boy <= 0) { en = (t.tasarim.en + 2 * WidgetCizim.PAY).toInt(); boy = (t.tasarim.boy + 2 * WidgetCizim.PAY).toInt() }
        val anahtar = listOf(en, boy, yog, v.sonraki, v.bulunulan, v.saat.joinToString(), v.gun, v.ayYil, v.hicri, v.il, if (t.dakikada > 0) v.simdi / t.dakikada else 0).joinToString("|")
        val eski = son[id]
        if (eski != null && eski.anahtar == anahtar) {
            m.partiallyUpdateAppWidget(id, RemoteViews(ctx.packageName, yerlesim(t.tasarim, eski.yer.s)).also { sayac(it, eski.yer, hedef, uyari) })
            return
        }
        val (rv, yer) = gorunum(ctx, t.tasarim, (en * yog).toInt(), (boy * yog).toInt(), yog, v, hedef, uyari, kay)
        m.updateAppWidget(id, rv)
        son[id] = Son(anahtar, yer)
    }

    /** Widget'ın bütün görünümü. enPx, boyPx: ana ekranın bildirdiği ölçü; gerçekte biraz uzun ya da kısa olabilir */
    internal fun gorunum(ctx: Context, t: WidgetCizim.Tasarim, enPx: Int, boyPx: Int, yog: Float, v: WidgetCizim.Veri, hedef: Long, uyari: Boolean, kay: WidgetCizim.Kaynak): Pair<RemoteViews, WidgetCizim.Yer> {
        val r = WidgetCizim.ciz(t, enPx, boyPx, yog, v, kay)
        val rv = RemoteViews(ctx.packageName, yerlesim(t, r.sayac.s))
        rv.setImageViewBitmap(R.id.y_resim, r.resim)
        rv.setContentDescription(R.id.y_resim, "${v.ad} ${v.sonraSaat}")
        rv.setOnClickPendingIntent(R.id.y_kok, WidgetGuncelle.acPi(ctx))
        yerlestir(rv, r.sayac); sayac(rv, r.sayac, hedef, uyari)
        return rv to r.sayac
    }

    private fun yerlesim(t: WidgetCizim.Tasarim, s: WidgetCizim.Sayac) = when {
        t.oranli -> R.layout.widget_yeni_orta_oranli
        s.ince -> R.layout.widget_yeni_orta_ince
        s.orta -> if (s.golge) R.layout.widget_yeni_orta_golge else R.layout.widget_yeni_orta
        else -> if (s.golge) R.layout.widget_yeni_sol_golge else R.layout.widget_yeni_sol
    }

    private val UST = intArrayOf(R.id.y_u0, R.id.y_u1, R.id.y_u2, R.id.y_u3, R.id.y_u4, R.id.y_u5, R.id.y_u6, R.id.y_u7, R.id.y_u8, R.id.y_u9)
    private val ALT = intArrayOf(R.id.y_a0, R.id.y_a1, R.id.y_a2, R.id.y_a3, R.id.y_a4, R.id.y_a5, R.id.y_a6, R.id.y_a7, R.id.y_a8, R.id.y_a9)
    private val SOL = intArrayOf(R.id.y_s0, R.id.y_s1, R.id.y_s2, R.id.y_s3, R.id.y_s4, R.id.y_s5, R.id.y_s6, R.id.y_s7, R.id.y_s8, R.id.y_s9)
    private val SAG = intArrayOf(R.id.y_g0, R.id.y_g1, R.id.y_g2, R.id.y_g3, R.id.y_g4, R.id.y_g5, R.id.y_g6, R.id.y_g7, R.id.y_g8, R.id.y_g9)

    private fun olcer(px: Float, ince: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = px; typeface = if (ince) Typeface.create("sans-serif-thin", Typeface.NORMAL) else Typeface.DEFAULT_BOLD; fontFeatureSettings = "tnum"
    }

    /** Sayaç kutusunun üst (ve sol) kenarını resmin yüzdesi olarak yerine koyar: bazı telefonlarda ana ekran widget'ı
     *  bildirdiğinden uzun gösterir, resim esner; sayaç da resimle birlikte kayar, etiketin üstüne binmez. */
    private fun yerlestir(rv: RemoteViews, y: WidgetCizim.Yer) {
        fun bol(oran: Float, once: IntArray, sonra: IntArray) {
            val n = Math.round(oran.coerceIn(0f, 1f) * 1023)
            for (i in 0 until 10) { val v = (n shr i) and 1 == 1
                rv.setViewVisibility(once[i], if (v) View.VISIBLE else View.GONE); rv.setViewVisibility(sonra[i], if (v) View.GONE else View.VISIBLE) }
        }
        bol((y.y + olcer(y.boy, y.s.ince).fontMetrics.ascent) / y.resimBoy, UST, ALT)
        if (!y.s.orta) bol(y.x / y.resimEn, SOL, SAG)
    }

    /** Kalan süre: 1 saatten çoksa saat:dakika, azsa dakika ve küçük saniye (yöntem: WidgetGuncelle.sayacSnKucuk) */
    private fun sayac(rv: RemoteViews, y: WidgetCizim.Yer, hedef: Long, uyari: Boolean) {
        val sn = (hedef - System.currentTimeMillis()).coerceAtLeast(0) / 1000
        val boy = if (sn >= 36_000) y.boy * .82f else y.boy; val kucuk = y.boy * .5f
        val saniyeli = if (sn < 3600) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.y_say_ik, saniyeli); rv.setViewVisibility(R.id.y_say_sn, saniyeli)
        rv.setTextViewTextSize(R.id.y_say, TypedValue.COMPLEX_UNIT_PX, boy)
        rv.setTextViewTextSize(R.id.y_say_ik, TypedValue.COMPLEX_UNIT_PX, kucuk); rv.setTextViewTextSize(R.id.y_say_sn, TypedValue.COMPLEX_UNIT_PX, kucuk)
        val renk = if (!uyari) y.s.renk else if (y.s.acikZemin) Color.parseColor("#C2410C") else Color.parseColor("#FFD866")
        for (i in intArrayOf(R.id.y_say, R.id.y_say_ik, R.id.y_say_sn)) rv.setTextColor(i, renk)
        WidgetGuncelle.sayac(rv, R.id.y_say, hedef); WidgetGuncelle.sayac(rv, R.id.y_say_sn, hedef)
        val ham = android.text.format.DateUtils.formatElapsedTime(sn); val n = ham.length
        val pB = olcer(boy, y.s.ince)
        val gizli = pB.measureText(ham) - pB.getRunAdvance(ham, 0, n, 0, n, false, n - 3)
        rv.setViewPadding(R.id.y_say, 0, 0, -Math.ceil((gizli + boy * .02f).toDouble()).toInt(), 0)
        val on = maxOf(olcer(kucuk, y.s.ince).getRunAdvance(ham, 0, n, 0, n, false, n - 2),
            olcer(kucuk, y.s.ince).apply { isSubpixelText = true; isLinearText = true }.getRunAdvance(ham, 0, n, 0, n, false, n - 2))
        rv.setViewPadding(R.id.y_say_sn, -Math.ceil((on + kucuk * .04f).toDouble()).toInt(), 0, 0, 0)
        // 10 saatten uzun sürede yazı küçülür, taban çizgisi yerinde kalsın
        rv.setViewPadding(R.id.y_kap, 0, (pB.fontMetrics.ascent - olcer(y.boy, y.s.ince).fontMetrics.ascent).toInt().coerceAtLeast(0), 0, 0)
    }
}
