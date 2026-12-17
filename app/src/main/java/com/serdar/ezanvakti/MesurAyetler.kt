package com.serdar.ezanvakti

/**
 * En çok okunan / aranan ayetler: Kur'an okuma ve Ezber sayfalarında kısayol,
 * sure aramasında da adıyla ("kürsi", "amenerrasulu"…) bulunur.
 */
object MesurAyetler {
    data class Ayet(val ad: String, val sure: Int, val bas: Int, val son: Int, val aramalar: List<String>) {
        val yer get() = "${Kuran.sureler.getOrNull(sure - 1)?.ad ?: ""} " + (if (bas == son) "$bas" else "$bas–$son")
    }

    val LISTE = listOf(
        Ayet("Âyetü'l-Kürsî", 2, 255, 255, listOf("ayetel kursi", "ayetelkursi", "ayet el kursi", "kursi", "ayetul kursi")),
        Ayet("Âmenerrasûlü", 2, 285, 286, listOf("amenerrasulu", "amener rasulu", "amenerrasul", "amene rasulu", "bakara son", "bakaranin son")),
        Ayet("Bakara'nın başı", 2, 1, 5, listOf("elif lam mim", "zalikel kitabu", "bakara bas")),
        Ayet("Lev Enzelnâ (Haşr sonu)", 59, 21, 24, listOf("lev enzelna", "hasr son", "huvallahullezi", "huvallahu")),
        Ayet("Lekad Câeküm", 9, 128, 129, listOf("lekad caekum", "lekad", "tevbe son", "hasbiyallah")),
        Ayet("Şehidallâhu", 3, 18, 19, listOf("sehidallahu", "sehidallah")),
        Ayet("Kulillâhümme Mâlikel Mülk", 3, 26, 27, listOf("kulillahumme", "malikel mulk", "kul allahumme")),
        Ayet("Rabbenâ Âtinâ", 2, 201, 201, listOf("rabbena atina", "rabbena")),
        Ayet("Rabbenâ Lâ Tüziğ", 3, 8, 8, listOf("rabbena la tuzig", "la tuzig kulubena")),
        Ayet("Rabbenağfirlî", 14, 40, 41, listOf("rabbenagfirli", "rabbic alni", "rabbicalni")),
        Ayet("Rabbişrahlî Sadrî", 20, 25, 28, listOf("rabbisrahli", "rabbisrah li sadri", "sadri")),
        Ayet("Hz. Yûnus'un duası", 21, 87, 87, listOf("yunus duasi", "la ilahe illa ente", "subhaneke inni")),
        Ayet("İnnallâhe ve Melâiketehû", 33, 56, 56, listOf("innallahe ve melaiketehu", "salavat ayeti", "salli")),
        Ayet("Hasbünallâh", 3, 173, 173, listOf("hasbunallah", "hasbunallahu ve nimel vekil")),
        Ayet("Ve Men Yettekıllâh", 65, 2, 3, listOf("ve men yettekillah", "yettekillahe", "rizik ayeti", "talak")),
        Ayet("Nûr Âyeti", 24, 35, 35, listOf("nur ayeti", "allahu nurus semavati")),
        Ayet("Ve İn Yekâd", 68, 51, 52, listOf("ve in yekad", "nazar ayeti", "nazar"))
    )

    /** Türkçe ve şapkalı harfler, boşluk ve kesme atılarak sadeleştirilir ("Âyetü'l-Kürsî" → "ayetulkursi") */
    fun sade(x: String): String {
        val sb = StringBuilder()
        for (c in x.lowercase(java.util.Locale("tr"))) when (c) {
            'â', 'à' -> sb.append('a'); 'î', 'ı' -> sb.append('i'); 'û', 'ü' -> sb.append('u'); 'ô', 'ö' -> sb.append('o')
            'ş' -> sb.append('s'); 'ğ' -> sb.append('g'); 'ç' -> sb.append('c')
            else -> if (c.isLetterOrDigit()) sb.append(c)
        }
        return sb.toString()
    }

    /** Arama metnine uyan ayetler (en az 3 harf) */
    fun ara(metin: String): List<Ayet> {
        val q = sade(metin)
        if (q.length < 3) return emptyList()
        return LISTE.filter { a -> sade(a.ad).contains(q) || a.aramalar.any { val t = sade(it); t.contains(q) || q.contains(t) } }
    }
}
