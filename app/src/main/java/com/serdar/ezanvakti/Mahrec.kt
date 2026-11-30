package com.serdar.ezanvakti

data class Harf(val harf: String, val ad: String, val bolge: String, val mahrec: String, val dikkat: String = "")

/** Harflerin mahreçleri (çıkış yerleri) ve sıfatları */
object Mahrec {
    val BOLGELER = linkedMapOf(
        "Boğaz" to "Halk: boğazın alt, orta ve üst kısmından çıkan harfler",
        "Dil" to "Lisan: dilin kökü, ortası, kenarları ve ucuyla çıkan harfler",
        "Dudaklar" to "Şefeteyn: dudaklarla çıkan harfler",
        "Ağız boşluğu" to "Cevf: ağız ve boğaz boşluğundan, uzatılarak çıkan med harfleri",
        "Geniz" to "Hayşûm: gunne sesi buruna yakın genizden çıkar"
    )

    val HARFLER = listOf(
        Harf("ء", "Hemze", "Boğaz", "Boğazın en alt kısmından, ses telleri hizasından kesik olarak çıkar.", "Ayn (ع) ile karıştırılmamalı; hemze kısa ve kesiktir."),
        Harf("ه", "He (Hâ-i hevvez)", "Boğaz", "Boğazın en alt kısmından, hemzenin hemen üstünden nefesle çıkar.", "Ha (ح) ile karıştırılmamalı; he daha yumuşak ve nefeslidir."),
        Harf("ع", "Ayn", "Boğaz", "Boğazın orta kısmından, boğaz hafifçe sıkılarak çıkar.", "Hemze (ء) gibi okunmamalı; boğaz ortasında sıkıştırılmış bir sestir."),
        Harf("ح", "Ha (Hâ-i hutti)", "Boğaz", "Boğazın orta kısmından, boğaz daraltılarak nefesle çıkar.", "He (ه) ve Hı (خ) ile karıştırılmamalı; hırıltısız, temiz bir nefes sesidir."),
        Harf("غ", "Ğayn", "Boğaz", "Boğazın üst kısmından (ağza yakın), kalın olarak çıkar.", "Kalın okunur; Türkçe 'ğ' gibi yumuşatılmamalı."),
        Harf("خ", "Hı", "Boğaz", "Boğazın üst kısmından (ağza yakın), hırıltılı ve kalın olarak çıkar.", "Ha (ح) ile karıştırılmamalı."),
        Harf("ق", "Kaf", "Dil", "Dilin en arka kökü ile yumuşak damak (küçük dilin hizası) arasından çıkar.", "Kef (ك) ile karıştırılmamalı; kaf daha geriden ve kalındır."),
        Harf("ك", "Kef", "Dil", "Kaf'ın biraz önünden, dil kökü ile damak arasından ince olarak çıkar.", "Kaf (ق) gibi kalınlaştırılmamalı."),
        Harf("ج", "Cim", "Dil", "Dilin ortası ile üst damağın ortası arasından çıkar.", "Türkçe 'c' gibi yumuşak değil, sert ve net okunur."),
        Harf("ش", "Şın", "Dil", "Dilin ortası ile üst damağın ortası arasından, ses ağızda yayılarak çıkar."),
        Harf("ي", "Ye", "Dil", "Dilin ortası ile üst damak arasından çıkar. Med harfi olduğunda (ـِي) ağız boşluğundan uzatılır."),
        Harf("ض", "Dad", "Dil", "Dilin yan kenarlarından biri (genellikle sol) ile üst azı dişlerinin iç tarafından çıkar.", "Dal (د) ya da Zı (ظ) gibi okunmamalı; kalın ve uzunca bir sestir."),
        Harf("ل", "Lam", "Dil", "Dilin ön kenarları ile üst ön dişlerin diplerine kadar olan damaktan çıkar.", "Allah lafzında, önce üstün ya da ötre varsa kalın okunur."),
        Harf("ن", "Nun", "Dil", "Dilin ucu ile üst ön dişlerin üstündeki damaktan çıkar; gunnesi genizden gelir."),
        Harf("ر", "Ra", "Dil", "Dilin ucu ile nun'un biraz gerisindeki damaktan, dil hafifçe titreyerek çıkar.", "Çok titretilmemeli. Harekesine göre kalın ya da ince okunur."),
        Harf("ط", "Tı", "Dil", "Dilin ucu ile üst ön dişlerin dibinden, dil kökü yukarı kalkarak kalın çıkar.", "Te (ت) ile karıştırılmamalı; tı kalın ve dolgundur."),
        Harf("د", "Dal", "Dil", "Dilin ucu ile üst ön dişlerin dibinden çıkar.", "Sâkin olunca kalkale ile okunur."),
        Harf("ت", "Te", "Dil", "Dilin ucu ile üst ön dişlerin dibinden ince olarak çıkar.", "Tı (ط) gibi kalınlaştırılmamalı."),
        Harf("ص", "Sad", "Dil", "Dilin ucu ile alt ön dişlerin iç tarafından, dil kökü kalkarak kalın ve ıslıklı çıkar.", "Sin (س) ile karıştırılmamalı; sad kalındır."),
        Harf("ز", "Ze", "Dil", "Dilin ucu ile alt ön dişlerin iç tarafından, vızıltılı (ıslıklı) çıkar.", "Zel (ذ) ve Zı (ظ) ile karıştırılmamalı; dil dişler arasına çıkmaz."),
        Harf("س", "Sin", "Dil", "Dilin ucu ile alt ön dişlerin iç tarafından, ince ve ıslıklı çıkar.", "Se (ث) ve Sad (ص) ile karıştırılmamalı."),
        Harf("ظ", "Zı", "Dil", "Dilin ucu ile üst ön dişlerin uçlarından (dil dişler arasında), kalın olarak çıkar.", "Zel (ذ)'in kalın olanıdır; Ze (ز) gibi okunmamalı."),
        Harf("ذ", "Zel", "Dil", "Dilin ucu ile üst ön dişlerin uçlarından (dil dişler arasında, peltek) ince olarak çıkar.", "Ze (ز) gibi okunmamalı; dil ucu dişler arasına değer."),
        Harf("ث", "Se", "Dil", "Dilin ucu ile üst ön dişlerin uçlarından (peltek) nefesle çıkar.", "Sin (س) gibi okunmamalı; dil ucu dişler arasına değer."),
        Harf("ف", "Fe", "Dudaklar", "Alt dudağın iç kısmı ile üst ön dişlerin uçlarından çıkar."),
        Harf("ب", "Be", "Dudaklar", "İki dudağın birbirine kapanmasıyla çıkar.", "Sâkin olunca kalkale ile okunur."),
        Harf("م", "Mim", "Dudaklar", "İki dudağın birbirine kapanmasıyla çıkar; gunnesi genizden gelir."),
        Harf("و", "Vav", "Dudaklar", "İki dudak yuvarlanıp tam kapanmadan çıkar. Med harfi olduğunda (ـُو) ağız boşluğundan uzatılır.", "Türkçe 'v' gibi dudak dişe değmez."),
        Harf("ا", "Elif (med)", "Ağız boşluğu", "Üstünlü harften sonra gelen elif, ağız ve boğaz boşluğundan uzatılarak okunur."),
        Harf("ـّن ـّم", "Gunne", "Geniz", "Şeddeli nun ve mim ile ihfâ, iklâb ve idğamdaki gunne sesi genizden çıkar.")
    )

    private const val HEMS = "فحثهشخصسكت"
    private const val SIDDET = "ءجدقطبكت"
    private const val TAVASSUT = "لنعمر"
    private const val ISTILA = "خصضغطقظ"
    private const val ITBAK = "صضطظ"
    private const val KALKALE = "قطبجد"
    private const val SAFIR = "صزس"

    fun sifatlar(h: Harf): List<String> {
        val c = h.harf.firstOrNull() ?: return emptyList()
        if (h.bolge == "Ağız boşluğu" || h.bolge == "Geniz") return emptyList()
        val l = mutableListOf<String>()
        l += if (c in HEMS) "Hems (nefesli)" else "Cehr (nefessiz, tok)"
        l += when (c) { in SIDDET -> "Şiddet (ses kesik)"; in TAVASSUT -> "Tavassut (orta)"; else -> "Rihvet (ses akar)" }
        l += if (c in ISTILA) "İsti'lâ (kalın)" else "İstifâl (ince)"
        if (c in ITBAK) l += "İtbâk (dil damağa kapanır)"
        if (c in KALKALE) l += "Kalkale"
        if (c in SAFIR) l += "Safîr (ıslıklı)"
        when (c) {
            'ر' -> { l += "Tekrîr"; l += "İnhirâf" }
            'ل' -> l += "İnhirâf"
            'ش' -> l += "Tefeşşî (ses yayılır)"
            'ض' -> l += "İstitâle (ses uzar)"
            'ن', 'م' -> l += "Gunne"
        }
        return l
    }

    val KARISANLAR = listOf(
        "س · ص · ث" to "Sin ince ve ıslıklı; Sad kalın ve ıslıklı; Se peltek (dil dişler arasında).",
        "ذ · ز · ظ" to "Zel peltek ve ince; Ze ıslıklı; Zı peltek ve kalın.",
        "ه · ح · خ" to "He boğazın dibinden yumuşak; Ha boğaz ortasından temiz nefes; Hı boğaz üstünden hırıltılı.",
        "ء · ع" to "Hemze kısa ve kesik; Ayn boğaz ortasında sıkıştırılarak.",
        "ت · ط" to "Te ince; Tı aynı yerden ama dil kökü kalkık, kalın.",
        "ك · ق" to "Kef ince ve önde; Kaf geride ve kalın.",
        "د · ض" to "Dal dil ucuyla; Dad dilin yan kenarıyla ve kalın."
    )
}
