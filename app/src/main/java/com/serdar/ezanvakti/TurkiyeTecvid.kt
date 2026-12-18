package com.serdar.ezanvakti

/**
 * Türkiye hattı (Diyanet metni) için kurala dayalı tecvid işaretleyici.
 * Harekeli metni Medine hattındaki tecvid verisiyle aynı biçime çevirir ("[q[قْ]"),
 * böylece Mushaf.tecvidMetni ile aynı renkler, açıklama kartı ve dokunma çalışır.
 * Metnin harfleri değişmez; yalnızca işaret eklenir.
 */
object TurkiyeTecvid {
    private const val FATHA = 0x64E; private const val DAMMA = 0x64F; private const val KASRA = 0x650
    private const val SUKUN = 0x652; private const val SEDDE = 0x651; private const val MED = 0x653
    private const val DIK = 0x670; private const val KESRE_ELIF = 0x656; private const val HEMZE_UST = 0x654
    private const val ELIF = 0x627; private const val ELIF_M = 0x649; private const val LAM = 0x644; private const val NUN = 0x646
    private const val MIM = 0x645; private const val HE = 0x647; private const val VAV = 0x648; private const val YA = 0x64A
    private const val BA = 0x628; private const val RA = 0x631; private const val TATVIL = 0x640

    private val HEMZE = "ءأإؤئ".map { it.code }.toSet()
    private val IZHAR = "هعحغخ".map { it.code }.toSet()
    private val KALKALE = "قطبجد".map { it.code }.toSet()
    private val IHFA = "تثجدذزسشصضطظفقك".map { it.code }.toSet()
    private val YNMV = "ينمو".map { it.code }.toSet()
    private val UZUN = "اويى".map { it.code }.toSet()
    private val MUTECANIS = setOf("دت", "تد", "تط", "طت", "ذظ", "ثذ", "بم")
    private val MUTEKARIB = setOf("لر", "قك")

    private fun isaret(cp: Int) = cp in 0x610..0x61A || cp in 0x64B..0x65F || cp == DIK || cp in 0x6D6..0x6ED ||
        cp in 0x8D3..0x8FF || cp == 0x200C || cp in 0x10EFD..0x10EFF

    private class Kume(val harf: Int, val bas: Int, var son: Int) {
        val isaretler = HashSet<Int>(4)
        fun var_(x: Int) = x in isaretler
        val hareke get() = var_(FATHA) || var_(DAMMA) || var_(KASRA)
        val tenvin get() = var_(0x64B) || var_(0x64C) || var_(0x64D)
        val ciplak get() = !hareke && !tenvin && !var_(SUKUN) && !var_(SEDDE) && !var_(DIK) && !var_(KESRE_ELIF) && !var_(MED)
        val bosluk get() = harf == ' '.code
        val harfMi get() = !bosluk && harf != TATVIL
        val hemze get() = harf in HEMZE || var_(HEMZE_UST) || (harf == ELIF && (hareke || var_(DIK) || var_(MED)))
    }

    private fun kumeler(t: String): List<Kume> {
        val l = ArrayList<Kume>(t.length); var i = 0
        while (i < t.length) {
            val cp = t.codePointAt(i); val k = Kume(cp, i, i + Character.charCount(cp)); i = k.son
            while (i < t.length) {
                val m = t.codePointAt(i); if (!isaret(m)) break
                k.isaretler.add(m); i += Character.charCount(m); k.son = i
            }
            l.add(k)
        }
        return l
    }

    fun isaretle(t: String): String = runCatching { isaretleYap(t) }.getOrDefault(t)

    private fun isaretleYap(t: String): String {
        val cl = kumeler(t); val n = cl.size
        val kod = arrayOfNulls<Char>(n); val grup = IntArray(n); var g = 0
        fun ata(idx: List<Int>, k: Char) { g++; for (x in idx) if (kod[x] == null) { kod[x] = k; grup[x] = g } }
        fun ayniKelime(i: Int, j: Int) = (minOf(i, j) + 1 until maxOf(i, j)).none { cl[it].bosluk }
        fun sonraki(i: Int): Int? {
            var j = i + 1
            while (j < n) {
                val c = cl[j]
                if (c.bosluk) { j++; continue }
                if ((c.harf == ELIF || c.harf == ELIF_M) && c.ciplak && j == i + 1) { j++; continue }
                return j
            }
            return null
        }
        // ayet sonunda okunan son harf
        var sonHarf = -1
        for (j in n - 1 downTo 0) if (cl[j].harfMi && !((cl[j].harf == ELIF || cl[j].harf == ELIF_M) && cl[j].ciplak)) { sonHarf = j; break }

        for (i in 0 until n) {
            val c = cl[i]; val b = c.harf
            if (!c.harfMi) continue
            // Med işareti (~): muttasıl, munfasıl, lâzım
            if (c.var_(MED)) {
                val kap = arrayListOf(i); var j = i + 1
                while (j < n && cl[j].harf in UZUN && cl[j].ciplak) { kap.add(j); j++ }
                ata(kap, when {
                    j >= n || cl[j].bosluk -> 'p'
                    cl[j].hemze -> 'o'
                    cl[j].var_(SEDDE) || cl[j].var_(SUKUN) -> 'm'
                    else -> 'p'
                })
                continue
            }
            // Dik elif (lafzatullah hariç) ve kelime sonu sıla (هٖ)
            if (c.var_(DIK)) {
                if (!(b == LAM && c.var_(SEDDE) && i + 1 < n && cl[i + 1].harf == HE)) ata(listOf(i), 'n')
                continue
            }
            if (b == HE && c.var_(KESRE_ELIF) && (i + 1 >= n || cl[i + 1].bosluk)) { ata(listOf(i), 'n'); continue }
            // Ğunne
            if ((b == NUN || b == MIM) && c.var_(SEDDE)) { ata(listOf(i), 'g'); continue }
            // Nûn-ı sâkin ve tenvin
            val tenv = c.tenvin
            if ((b == NUN && c.var_(SUKUN)) || tenv) {
                val j = sonraki(i) ?: continue
                val x = cl[j]
                when {
                    x.hemze || x.harf in IZHAR -> {}
                    x.harf in YNMV -> if (tenv || !ayniKelime(i, j)) ata(listOf(i), 'a')
                    x.harf == LAM || x.harf == RA -> ata(listOf(i), 'u')
                    x.harf == BA -> ata(listOf(i), 'i')
                    x.harf in IHFA -> ata(listOf(i), 'f')
                }
                continue
            }
            // Mîm-i sâkin
            if (b == MIM && c.var_(SUKUN)) {
                val j = sonraki(i)
                if (j != null && cl[j].harf == BA) { ata(listOf(i), 'c'); continue }
                if (j != null && cl[j].harf == MIM) { ata(listOf(i), 'w'); continue }
            }
            // Mütecâniseyn / mütekâribeyn
            if (c.var_(SUKUN)) {
                val j = sonraki(i)
                if (j != null) {
                    val cift = String(Character.toChars(b)) + String(Character.toChars(cl[j].harf))
                    if (cift in MUTECANIS) { ata(listOf(i), 'd'); continue }
                    if (cift in MUTEKARIB) { ata(listOf(i), 'b'); continue }
                }
            }
            // Kalkale (sâkin ya da ayet sonunda)
            if (b in KALKALE && (c.var_(SUKUN) || (i == sonHarf && !c.var_(SEDDE)))) { ata(listOf(i), 'q'); continue }
            // Hemze-i vasl ve okunmayan elif
            if (b == ELIF && c.ciplak) {
                val kelimeBasi = i == 0 || cl[i - 1].bosluk
                val nx = if (i + 1 < n) cl[i + 1] else null
                if (nx != null && !nx.bosluk && (kelimeBasi || (cl[i - 1].hareke && !cl[i - 1].var_(MED) &&
                        (nx.var_(SUKUN) || nx.var_(SEDDE) || (nx.harf == LAM && nx.ciplak))))) {
                    if (i > 0) ata(listOf(i), 'h')
                    continue
                }
                if ((i + 1 >= n || cl[i + 1].bosluk) && i > 0 && cl[i - 1].harf == VAV && cl[i - 1].ciplak) { ata(listOf(i), 's'); continue }
            }
            // Lâm-ı şemsiyye
            if (b == LAM && c.ciplak && i + 1 < n && cl[i + 1].var_(SEDDE) && cl[i + 1].harf != LAM && i > 0 && cl[i - 1].harf == ELIF) {
                ata(listOf(i), 'l'); continue
            }
        }
        // Med-i ârız: ayet sonundaki son harften önceki uzun ünlü
        if (sonHarf > 0) {
            val j = sonHarf - 1; val c = cl[j]
            if (kod[j] == null && c.ciplak && (c.harf == VAV || c.harf == YA || c.harf == ELIF)) ata(listOf(j), 'r')
        }
        // Çıktı: "[kod[parça]"
        val sb = StringBuilder(t.length + 64); var i = 0
        while (i < n) {
            val k = kod[i]
            if (k == null) { sb.append(t, cl[i].bas, cl[i].son); i++; continue }
            var j = i
            while (j + 1 < n && grup[j + 1] == grup[i] && kod[j + 1] == k) j++
            sb.append('[').append(k).append('[').append(t, cl[i].bas, cl[j].son).append(']')
            i = j + 1
        }
        return sb.toString()
    }
}
