package com.serdar.ezanvakti

import android.content.Context
import android.widget.FrameLayout

/** Reklam altyapısı için yer tutucu. Şu an hiçbir reklam SDK'sı yok ve hiçbir alan gösterilmez. */
object Reklam {
    /** Reklamlar açık mı (ileride uzaktan/ayardan açılabilir). */
    const val ACIK = false

    /** Uygun reklam yerleri: Keşfet altı, takvim, dini günler, duyurular, kutsal mekânlar. */
    val YERLER = setOf("kesfet", "takvim", "dini_gunler", "duyurular", "mekanlar")

    fun aktif(ctx: Context, yer: String): Boolean = ACIK && yer in YERLER

    /** AdMob eklendiğinde banner burada kaba yerleştirilecek. */
    @Suppress("UNUSED_PARAMETER")
    fun yukle(ctx: Context, kap: FrameLayout, yer: String) { }
}
// Sürüm 1.0.153 (Play kapalı test)
