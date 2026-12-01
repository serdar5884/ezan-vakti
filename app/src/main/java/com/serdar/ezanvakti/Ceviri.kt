package com.serdar.ezanvakti

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.Spanned
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import org.json.JSONObject
import java.io.File

/** Uygulama içi çeviri: Google ML Kit (telefonda), dini terimler için sözlük ve önbellek */
object Ceviri {
    val DILLER = listOf("tr" to "Türkçe", "en" to "English", "de" to "Deutsch", "fr" to "Français",
        "nl" to "Nederlands", "ru" to "Русский", "ar" to "العربية")

    private val KOD = mapOf("en" to TranslateLanguage.ENGLISH, "de" to TranslateLanguage.GERMAN, "fr" to TranslateLanguage.FRENCH,
        "nl" to TranslateLanguage.DUTCH, "ru" to TranslateLanguage.RUSSIAN, "ar" to TranslateLanguage.ARABIC)

    /** Dini terimler: çeviriden önce hedef dildeki doğru karşılığıyla değiştirilir. Sıra: en, ru, ar (diğer Latin dilleri en'i kullanır) */
    private val TERIM: List<Triple<String, String, Pair<String, String>>> = listOf(
        Triple("Esmâ-ül Hüsnâ", "Asma ul-Husna", "Асма уль-Хусна" to "الأسماء الحسنى"),
        Triple("Hatme Katıl & Başlat", "Join & Start a Khatm", "Хатм: присоединиться и начать" to "انضم وابدأ ختمة"),
        Triple("Kur'an Öğreniyorum", "Learning the Quran", "Учу Коран" to "أتعلم القرآن"),
        Triple("Kerahat vakti", "makruh time", "время макрух" to "وقت الكراهة"),
        Triple("Kerahat", "Makruh time", "Время макрух" to "وقت الكراهة"),
        Triple("İmsakiye", "Prayer timetable", "Расписание намазов" to "إمساكية"),
        Triple("İmsak", "Imsak (Fajr)", "Имсак" to "الإمساك"),
        Triple("Öğle", "Dhuhr", "Зухр" to "الظهر"),
        Triple("İkindi", "Asr", "Аср" to "العصر"),
        Triple("Akşam namazı", "Maghrib prayer", "намаз Магриб" to "صلاة المغرب"),
        Triple("Akşam", "Maghrib", "Магриб" to "المغرب"),
        Triple("Yatsı", "Isha", "Иша" to "العشاء"),
        Triple("İşrak", "Ishraq", "Ишрак" to "الإشراق"),
        Triple("Kuşluk", "Duha", "Духа" to "الضحى"),
        Triple("Evvâbîn", "Awwabin", "Аввабин" to "الأوابين"),
        Triple("Teheccüd", "Tahajjud", "Тахаджуд" to "التهجد"),
        Triple("Seher", "Sahar", "Сахар" to "السحر"),
        Triple("Ezan", "Adhan", "Азан" to "الأذان"),
        Triple("ezan", "adhan", "азан" to "الأذان"),
        Triple("Kıble", "Qibla", "Кибла" to "القبلة"),
        Triple("kıble", "qibla", "кибла" to "القبلة"),
        Triple("Hatim", "Khatm", "Хатм" to "ختمة"),
        Triple("hatim", "khatm", "хатм" to "ختمة"),
        Triple("hatmi", "khatm", "хатм" to "ختمة"),
        Triple("Cüzler", "Juz", "Джузы" to "الأجزاء"),
        Triple("cüzler", "juz", "джузы" to "الأجزاء"),
        Triple("Cüz", "Juz", "Джуз" to "الجزء"),
        Triple("cüz", "juz", "джуз" to "الجزء"),
        Triple("Kur'an-ı Kerim", "the Holy Quran", "Священный Коран" to "القرآن الكريم"),
        Triple("Kur'an", "Quran", "Коран" to "القرآن"),
        Triple("Ayetler", "Ayahs", "Аяты" to "الآيات"),
        Triple("Ayet", "Ayah", "Аят" to "الآية"),
        Triple("ayet", "ayah", "аят" to "آية"),
        Triple("Hadisler", "Hadiths", "Хадисы" to "الأحاديث"),
        Triple("Hadis", "Hadith", "Хадис" to "الحديث"),
        Triple("Dualar", "Duas", "Дуа" to "الأدعية"),
        Triple("Dua", "Dua", "Дуа" to "الدعاء"),
        Triple("Zikirmatik", "Dhikr counter", "Счётчик зикра" to "عداد الذكر"),
        Triple("Zikir", "Dhikr", "Зикр" to "الذكر"),
        Triple("Zekât", "Zakat", "Закят" to "الزكاة"),
        Triple("fitre", "fitrah", "фитр" to "الفطرة"),
        Triple("Hicri", "Hijri", "Хиджри" to "الهجري"),
        Triple("Kandil", "Kandil night", "Кандиль" to "القنديل"),
        Triple("Mahreç", "Makhraj", "Махрадж" to "المخرج"),
        Triple("Tecvid", "Tajweed", "Таджвид" to "التجويد"),
        Triple("Üstün", "Fatha", "Фатха" to "الفتحة"),
        Triple("Esre", "Kasra", "Касра" to "الكسرة"),
        Triple("Ötre", "Damma", "Дамма" to "الضمة"),
        Triple("Cezm", "Sukun", "Сукун" to "السكون"),
        Triple("Şedde", "Shadda", "Шадда" to "الشدة"),
        Triple("Tenvin", "Tanwin", "Танвин" to "التنوين"),
        Triple("Elif-Bâ", "Alif-Ba", "Алиф-ба" to "الألف باء"),
        Triple("Hutbe", "Khutbah", "Хутба" to "الخطبة"),
        Triple("hutbe", "khutbah", "хутба" to "خطبة"),
        Triple("Fıkıh & İlmihal", "Fiqh & Ilmihal", "Фикх и ильмихаль" to "الفقه والعلم الحال"),
        Triple("Ezan Vaktim", "Ezan Vaktim", "Ezan Vaktim" to "Ezan Vaktim")
    ).sortedByDescending { it.first.length }

    private val desen by lazy { TERIM.map { Regex("(?<![\\p{L}'])" + Regex.escape(it.first) + "(?![\\p{L}])") } }

    private fun terimle(s: String, dil: String): String {
        var r = s
        TERIM.forEachIndexed { i, (_, en, ruar) ->
            val k = when (dil) { "ru" -> ruar.first; "ar" -> ruar.second; else -> en }
            r = desen[i].replace(r) { k }
        }
        return r
    }

    private const val ON = "ceviri"
    fun dil(c: Context): String = c.getSharedPreferences(ON, Context.MODE_PRIVATE).getString("dil", "tr") ?: "tr"
    fun dilAdi(c: Context) = DILLER.firstOrNull { it.first == dil(c) }?.second ?: "Türkçe"
    fun acik(c: Context) = dil(c) != "tr"

    private var cevirmen: Translator? = null
    private var cevirmenDil = ""
    private val onbellek = HashMap<String, String>()
    private var onbellekDil = ""
    private val bekleyen = HashMap<String, MutableList<(String) -> Unit>>()
    private val ana = Handler(Looper.getMainLooper())
    private var kayitBekliyor = false

    private fun dosya(c: Context, d: String) = File(c.filesDir, "ceviri_$d.json")

    private fun yukle(c: Context, d: String) {
        if (onbellekDil == d) return
        onbellek.clear(); onbellekDil = d
        runCatching { val o = JSONObject(dosya(c, d).readText()); o.keys().forEach { onbellek[it] = o.getString(it) } }
    }

    private fun kaydet(c: Context) {
        if (kayitBekliyor) return
        kayitBekliyor = true
        val ac = c.applicationContext; val d = onbellekDil
        ana.postDelayed({
            kayitBekliyor = false
            val kopya = JSONObject(onbellek as Map<*, *>).toString()
            Thread { runCatching { dosya(ac, d).writeText(kopya) } }.start()
        }, 3000)
    }

    private fun cevirmen(c: Context): Translator? {
        val d = dil(c); val kod = KOD[d] ?: return null
        if (cevirmen == null || cevirmenDil != d) {
            cevirmen?.close()
            cevirmen = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.TURKISH).setTargetLanguage(kod).build())
            cevirmenDil = d
        }
        return cevirmen
    }

    /** Dil paketini indir ve dili seç */
    fun dilSec(c: Context, d: String, bitti: (Boolean) -> Unit) {
        val sp = c.getSharedPreferences(ON, Context.MODE_PRIVATE)
        if (d == "tr") { sp.edit().putString("dil", "tr").apply(); bitti(true); return }
        val kod = KOD[d] ?: return bitti(false)
        val t = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.TURKISH).setTargetLanguage(kod).build())
        t.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener { sp.edit().putString("dil", d).apply(); t.close(); bitti(true) }
            .addOnFailureListener { t.close(); bitti(false) }
    }

    private val ARAP = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
    private val HARF = Regex("\\p{L}{2,}")

    private fun cevrilebilir(s: String) = s.isNotBlank() && s.length < 1500 && HARF.containsMatchIn(s) && !ARAP.containsMatchIn(s)

    /** Önbellekte varsa çeviriyi hemen döndürür; yoksa aslını döndürür ve arka planda çevirir */
    fun t(c: Context, s: String, sonra: ((String) -> Unit)? = null): String {
        if (!acik(c) || !cevrilebilir(s)) return s
        val d = dil(c); yukle(c, d)
        onbellek[s]?.let { return it }
        val tr = cevirmen(c) ?: return s
        val liste = bekleyen[s]
        if (liste != null) { sonra?.let { liste.add(it) }; return s }
        bekleyen[s] = mutableListOf<(String) -> Unit>().also { l -> sonra?.let { l.add(it) } }
        tr.translate(terimle(s, d)).addOnSuccessListener { sonuc ->
            if (onbellekDil == d) { onbellek[s] = sonuc; kaydet(c) }
            bekleyen.remove(s)?.forEach { it(sonuc) }
        }.addOnFailureListener { bekleyen.remove(s) }
        return s
    }

    /** Görünüm ağacındaki yazıları çevirir */
    fun uygula(c: Context, v: View?) {
        if (v == null || !acik(c)) return
        when (v) {
            is EditText -> {}
            is TextView -> {
                val yazi = v.text ?: return
                if (yazi is Spanned && yazi.getSpans(0, yazi.length, Any::class.java).isNotEmpty()) return
                val s = yazi.toString()
                if (v.getTag(R.id.ceviri_son) == s) return
                val asil = s
                val sonuc = t(c, asil) { cev -> if (v.text?.toString() == asil) { v.setTag(R.id.ceviri_son, cev); v.text = cev } }
                if (sonuc != asil) { v.setTag(R.id.ceviri_son, sonuc); v.text = sonuc }
                if (v.hint != null) v.hint = t(c, v.hint.toString()) { cev -> v.hint = cev }
            }
            is ViewGroup -> for (i in 0 until v.childCount) uygula(c, v.getChildAt(i))
        }
        v.contentDescription?.let { cd -> if (cevrilebilir(cd.toString())) v.contentDescription = t(c, cd.toString()) }
    }
}
