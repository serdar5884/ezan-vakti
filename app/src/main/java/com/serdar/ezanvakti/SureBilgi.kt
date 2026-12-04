package com.serdar.ezanvakti

/**
 * Sure hakkında kısa bilgi kartı verileri.
 * İniş yeri ve iniş sırası: Mısır (Diyanet mushaflarında da kullanılan) sıralaması.
 * Özetler uygulama için kısa olarak yazılmıştır; ayrıntılı tanıtım için Diyanet'in Kur'an sitesine bağlantı verilir.
 */
object SureBilgi {
    val ARAPCA = arrayOf(
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
        "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه",
        "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
        "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
        "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
        "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
        "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
        "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
        "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
        "المسد", "الإخلاص", "الفلق", "الناس"
    )

    /** İniş (nüzul) sırası */
    val INIS = intArrayOf(
        5, 87, 89, 92, 112, 55, 39, 88, 113, 51, 52, 53, 96, 72, 54, 70, 50, 69, 44, 45,
        73, 103, 74, 102, 42, 47, 48, 49, 85, 84, 57, 75, 90, 58, 43, 41, 56, 38, 59, 60,
        61, 62, 63, 64, 65, 66, 95, 111, 106, 34, 67, 76, 23, 37, 97, 46, 94, 105, 101, 91,
        109, 110, 104, 108, 99, 107, 77, 2, 78, 79, 71, 40, 3, 4, 31, 98, 33, 80, 81, 24,
        7, 82, 86, 83, 27, 36, 8, 68, 10, 35, 26, 9, 11, 12, 28, 1, 25, 100, 93, 14,
        30, 16, 13, 32, 19, 29, 17, 15, 18, 114, 6, 22, 20, 21
    )

    private val MEDINE = setOf(2, 3, 4, 5, 8, 9, 13, 22, 24, 33, 47, 48, 49, 55, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110)
    fun medineMi(no: Int) = no in MEDINE

    /** Adının kaynağı ve başlıca konuları (kısa) */
    val OZET = arrayOf(
        "Kur'an'ın açılış sûresi olduğu için \"başlangıç\" anlamında Fâtiha adını almıştır. Allah'a hamd, yalnız O'na kulluk ve doğru yola iletilme duasıdır; her namazda okunur.",
        "Adını Hz. Mûsâ dönemindeki inek kesme olayından alır. Kur'an'ın en uzun sûresidir; iman esasları, ibadetler, aile ve ticaret hükümleri ile Âyetü'l-Kürsî'yi içerir.",
        "Adını Hz. Meryem'in ailesi olan İmrân ailesinden alır. Tevhid, Hz. Îsâ ve Meryem kıssası, Bedir ve Uhud savaşlarından alınacak dersler işlenir.",
        "Kadınların hakları ve aile hukuku ağırlıklı olduğu için \"kadınlar\" anlamında Nisâ adını alır. Miras, yetimlerin korunması ve toplumsal adalet ele alınır.",
        "Adını Havârîlerin istediği gökten inen sofradan (mâide) alır. Ahde vefa, helal ve haramlar, Ehl-i kitapla ilişkiler konu edilir.",
        "Adını sığır, koyun, keçi ve deve gibi hayvanlar anlamındaki en'âmdan alır. Tevhid, şirkin reddi ve Hz. İbrâhîm'in putperestliğe karşı mücadelesi anlatılır.",
        "Adını cennetle cehennem arasındaki yüksek yerler anlamındaki A'râf'tan alır. Âdem kıssası ile Nûh, Hûd, Sâlih, Lût, Şuayb ve Mûsâ peygamberlerin mücadelesi anlatılır.",
        "Ganimetler anlamındaki enfâl kelimesinden adını alır. Bedir Savaşı, savaş ve barış ahlakı, mü'minlerin birlik içinde olması işlenir.",
        "Başında besmele bulunmayan tek sûredir; adını tövbe konusundan alır. Tebük Seferi, münafıkların tutumu ve antlaşmalara uyulması ele alınır.",
        "Adını Hz. Yûnus'tan alır. Vahyin hak oluşu, tevhid, ahiret ve Yûnus kavminin tövbe ederek kurtulması konu edilir.",
        "Adını Hz. Hûd'dan alır. Nûh, Hûd, Sâlih, İbrâhîm, Lût, Şuayb ve Mûsâ kıssalarıyla Peygamberimize sabır ve teselli verilir.",
        "Hz. Yûsuf'un hayatı baştan sona tek bir kıssa olarak anlatılır. Sabır, iffet, kardeşlik ve Allah'ın takdirine güven öne çıkar.",
        "Adını 13. âyette geçen gök gürültüsü (ra'd) kelimesinden alır. Allah'ın kudreti, vahyin gerçekliği ve iyilikle kötülüğün sonucu işlenir.",
        "Adını Hz. İbrâhîm'den ve onun Mekke için yaptığı duadan alır. Şükür, tevhid ve peygamberlerin kavimleriyle mücadelesi anlatılır.",
        "Adını Semûd kavminin yaşadığı Hicr bölgesinden alır. Kur'an'ın korunacağı müjdesi, Âdem ile İblîs kıssası ve helak edilen kavimler konu edilir.",
        "Adını bal arısı anlamındaki nahl kelimesinden alır. Allah'ın insanlara verdiği nimetler, şükür, adalet ve iyilik emri işlenir.",
        "Peygamberimizin geceleyin Mescid-i Harâm'dan Mescid-i Aksâ'ya götürülmesi (isrâ) ile başlar. Anne-babaya iyilik ve toplumsal ahlak ilkeleri öne çıkar.",
        "Adını Ashâb-ı Kehf'in sığındığı mağaradan alır. Mağara arkadaşları, Mûsâ ile Hızır ve Zülkarneyn kıssaları anlatılır.",
        "Adını Hz. Meryem'den alır. Zekeriyyâ, Yahyâ, Meryem, Îsâ ve İbrâhîm peygamberlerin kıssaları rahmet vurgusuyla anlatılır.",
        "Başındaki kesik harflerden (Tâ-Hâ) adını alır. Hz. Mûsâ'nın kıssası geniş biçimde anlatılır, Kur'an'ın zorluk için değil hatırlatma için indiği bildirilir.",
        "Pek çok peygamberden söz edildiği için \"peygamberler\" anlamında Enbiyâ adını alır. Tevhid, ahiret ve peygamberlerin ortak daveti işlenir.",
        "Adını hac ibadetinden alır. Haccın Hz. İbrâhîm'e dayanan esasları, kıyamet sahneleri ve mü'minlere savaş izni verilmesi konu edilir.",
        "Kurtuluşa eren mü'minlerin özellikleriyle başladığı için Mü'minûn adını alır. İnsanın yaratılış evreleri ve peygamberlerin daveti anlatılır.",
        "Adını Allah'ın göklerin ve yerin nuru olduğunu bildiren 35. âyetten alır. Aile mahremiyeti, iffet, iftiradan sakınma ve edep kuralları işlenir.",
        "Hakla batılı ayıran anlamında Kur'an'ın bir adı olan Furkân'dan adını alır. Rahmân'ın kullarının özellikleri sûrenin sonunda sayılır.",
        "Son âyetlerinde şairlerden söz edildiği için Şuarâ adını alır. Mûsâ, İbrâhîm, Nûh, Hûd, Sâlih, Lût ve Şuayb kıssaları anlatılır.",
        "Hz. Süleyman kıssasındaki karınca (neml) olayından adını alır. Süleyman ile Sebe melikesi, Mûsâ ve Sâlih kıssaları yer alır.",
        "Kıssalar anlamındaki kasas kelimesinden adını alır. Hz. Mûsâ'nın doğumundan peygamberliğine kadar hayatı ve Kârûn'un sonu anlatılır.",
        "Adını Allah'tan başkasına dayananları örümcek (ankebût) ağına benzeten 41. âyetten alır. İmanın sınanması ve sabır konu edilir.",
        "Rumların yenilgisinden sonra yeniden galip geleceğini bildiren âyetlerle başladığı için Rûm adını alır. Allah'ın kudretinin delilleri ve fıtrat işlenir.",
        "Adını oğluna öğütler veren hikmet sahibi Lokmân'dan alır. Anne-babaya iyilik, kibirden sakınma ve tevazu öğütlenir.",
        "Adını secde âyetinden (15) alır. Yaratılış, ahiret ve gerçek mü'minlerin Allah'a teslimiyetle secdeye kapanması anlatılır.",
        "Adını Hendek Savaşı'nda Medine'yi kuşatan birlikler (ahzâb) olayından alır. Peygamber ailesi, tesettür ve münafıkların tutumu ele alınır.",
        "Adını Yemen'de yaşamış Sebe halkından alır. Dâvûd ve Süleyman'a verilen nimetler ve nankörlük eden Sebe halkının sonu anlatılır.",
        "Yaratan anlamındaki Fâtır ismiyle başladığı için bu adı alır. Allah'ın yaratma kudreti ve O'ndan en çok âlimlerin saygıyla korktuğu vurgulanır.",
        "Başındaki kesik harflerden (Yâ-Sîn) adını alır; \"Kur'an'ın kalbi\" diye anılır. Risalet, öldükten sonra dirilme ve Allah'ın kudreti işlenir.",
        "Adını saf saf dizilen meleklerden alır. Tevhid, ahiret ve Nûh, İbrâhîm, İsmâil, Mûsâ, İlyâs, Lût ve Yûnus kıssaları anlatılır.",
        "Başındaki Sâd harfinden adını alır. Dâvûd, Süleyman ve Eyyûb kıssaları ile İblîs'in Âdem'e secde etmekten kaçınması anlatılır.",
        "Ahirette inkârcıların ve mü'minlerin bölük bölük (zümer) götürüleceğini bildiren âyetlerden adını alır. İhlas ve tövbenin kabulü öne çıkar.",
        "Bağışlayan anlamındaki Gâfir ismiyle başladığı için bu adı alır, Mü'min diye de anılır. Firavun ailesinden iman eden kişinin konuşması anlatılır.",
        "Âyetleri açıkça ayrıntılandırılmış anlamındaki fussilet kelimesinden adını alır. Kur'an'ın ilahi kaynağı ve kötülüğü iyilikle savma öğütlenir.",
        "Danışma anlamındaki şûrâ kelimesinden adını alır. İşlerin istişareyle yürütülmesi, vahyin mahiyeti ve mü'minlerin vasıfları işlenir.",
        "Dünya süsü anlamındaki zuhruf kelimesinden adını alır. Atalarını körü körüne taklit etmenin ve dünya malına aldanmanın yanlışlığı anlatılır.",
        "Adını 10. âyette geçen duman (duhân) kelimesinden alır. Kur'an'ın kutlu bir gecede indirilmesi ve Firavun'un sonu konu edilir.",
        "Kıyamette her ümmetin diz çökmüş (câsiye) hâlde bekleyeceğini bildiren 28. âyetten adını alır. Allah'ın âyetleri ve hesap günü işlenir.",
        "Âd kavminin yurdu olan Ahkâf'tan adını alır. Anne-babaya iyilik ve cinlerin Kur'an'ı dinleyip iman etmesi anlatılır.",
        "Peygamberimizin adının geçtiği 2. âyetten adını alır, Kıtâl diye de anılır. Savaş hükümleri ve münafıkların tutumu ele alınır.",
        "Hudeybiye Antlaşması'nın ardından inen ve apaçık bir zafer (fetih) müjdesiyle başlayan sûredir. Rıdvan Biatı anlatılır.",
        "Peygamberimizin odalarından (hucurât) söz eden 4. âyetten adını alır. Sosyal ahlak; alay, gıybet ve su-i zandan sakınma öğütlenir.",
        "Başındaki Kâf harfinden adını alır. Öldükten sonra dirilme, ölüm anı ve Allah'ın insana şah damarından daha yakın olduğu bildirilir.",
        "Tozutup savuran rüzgârlar (zâriyât) üzerine yeminle başlar. İnsanların ve cinlerin yalnızca Allah'a kulluk için yaratıldığı bildirilir.",
        "Hz. Mûsâ'ya vahyin geldiği Tûr dağına yeminle başlar. Ahiretteki cezayı ve mü'minlere verilecek nimetleri anlatır.",
        "Battığı zaman yıldıza (necm) yeminle başlar. Peygamberimizin vahyi alışı, Mi'rac ve herkesin kendi çabasının karşılığını alacağı bildirilir.",
        "Ayın yarılması (inşikâk-ı kamer) olayıyla başlar. \"Biz Kur'an'ı öğüt için kolaylaştırdık\" âyeti sûrede tekrarlanır.",
        "Rahmân ismiyle başlar. \"Rabbinizin hangi nimetlerini yalanlayabilirsiniz?\" sorusu 31 kez tekrar edilerek nimetler hatırlatılır.",
        "Kıyametin kopması anlamındaki vâkıa kelimesinden adını alır. İnsanların ahirette üç gruba ayrılacağı anlatılır.",
        "Demir anlamındaki hadîd kelimesinden adını alır. Allah yolunda harcama ve dünya hayatının geçiciliği öğütlenir.",
        "Kocası hakkında Peygamberimizle tartışan (mücâdele eden) kadının durumuyla başlar. Zıhar hükmü ve meclis adabı anlatılır.",
        "Nadîroğulları'nın Medine'den sürülmesi (haşr) olayından adını alır. Sonundaki âyetlerde Allah'ın güzel isimleri sayılır.",
        "İmtihan edilen kadın anlamındaki mümtehine kelimesinden adını alır. Müslüman olmayanlarla ilişkilerin ölçüleri belirlenir.",
        "Allah yolunda saf bağlayarak mücadele edenleri öven 4. âyetten adını alır. Sözle davranışın uyumlu olması öğütlenir.",
        "Cuma namazı emrinden adını alır. Cuma ezanı okununca alışverişin bırakılıp namaza koşulması emredilir.",
        "Münafıkların tutumunu anlattığı için Münâfikûn adını alır. Mal ve çocukların Allah'ı anmaya engel olmaması öğütlenir.",
        "Aldanma anlamındaki teğâbün kelimesinden adını alır. Kıyamet gününün kaybedenlerin ortaya çıktığı gün olduğu bildirilir.",
        "Boşanma (talâk) hükümlerinden adını alır. İddet ve Allah'tan sakınana bir çıkış yolu açılacağı müjdesi yer alır.",
        "Helali kendine haram kılma (tahrîm) olayıyla başlar. Aile içi ilişkiler ve samimi tövbe (tevbe-i nasûh) konu edilir.",
        "Hükümranlık anlamındaki mülk kelimesinden adını alır, Tebâreke diye de anılır. Hayatın ve ölümün bir imtihan için yaratıldığı bildirilir.",
        "Kaleme yeminle başlar, Nûn diye de anılır. Peygamberimizin yüce ahlakı ve bahçe sahiplerinin kıssası anlatılır.",
        "Kıyametin bir adı olan hâkka (gerçekleşecek olan) ile başlar. Helak edilen kavimler ve amel defterlerinin verilişi anlatılır.",
        "Yükselme yolları anlamındaki meâric kelimesinden adını alır. İnsanın sabırsız yaratılışı ve namaz kılanların vasıfları anlatılır.",
        "Hz. Nûh'un kavmini davetini ve onlar için yaptığı duayı anlatır; adını ondan alır.",
        "Kur'an'ı dinleyip iman eden bir grup cinden (cin) söz eder. Gaybı yalnızca Allah'ın bildiği vurgulanır.",
        "Örtüsüne bürünen (müzzemmil) diye Peygamberimize hitapla başlar. Gece namazı ve Kur'an'ı tertil ile okuma emredilir.",
        "Örtüsüne bürünen (müddessir) diye hitapla başlar. Kalkıp insanları uyarma emri, ilk inen âyetler arasındadır.",
        "Kıyamet gününe yeminle başlar. Ölümden sonra dirilme ve vahyin acele etmeden ezberlenmesi konu edilir.",
        "İnsanın yaratılışıyla başlar, Dehr diye de anılır. Yoksulu, yetimi ve esiri doyuranların cennetteki nimetleri anlatılır.",
        "Gönderilen rüzgârlara (mürselât) yeminle başlar. \"O gün vay yalanlayanların haline\" uyarısı sûrede tekrarlanır.",
        "Büyük haber (nebe') denilen kıyamet hakkındaki sorgulamayla başlar. Allah'ın kudretinin delilleri ve ahiret anlatılır.",
        "Canları söküp alan meleklere (nâziât) yeminle başlar. Mûsâ ile Firavun kıssası ve kıyametin dehşeti anlatılır.",
        "Peygamberimizin âmâ bir sahâbîye karşı yüzünü ekşitmesi (abese) olayıyla başlar. Her insana değer verilmesi öğretilir.",
        "Güneşin dürülmesi (tekvîr) gibi kıyamet alametleriyle başlar. Kur'an'ın şerefli bir elçi tarafından getirildiği bildirilir.",
        "Göğün yarılması (infitâr) ile başlar. İnsanların amellerini yazan değerli meleklerin varlığı hatırlatılır.",
        "Ölçü ve tartıda hile yapanları (mutaffifîn) kınayarak başlar. Ticarette dürüstlük ve ahiret hesabı öğütlenir.",
        "Göğün yarılması (inşikâk) ile başlar. Amel defterinin sağdan ve arkadan verilmesi anlatılır.",
        "Burçlarla dolu göğe yeminle başlar. Mü'minleri ateş dolu hendeklere atan Ashâbü'l-uhdûd kıssası anlatılır.",
        "Geceleyin gelen yıldıza (târık) yeminle başlar. Her nefsin üzerinde bir koruyucu bulunduğu bildirilir.",
        "\"Yüce Rabbinin adını tesbih et\" emriyle başlar. Arınanın kurtuluşa ereceği ve ahiretin daha hayırlı olduğu bildirilir.",
        "Kıyametin bir adı olan ve her şeyi kuşatan ğâşiye ile başlar. Devenin, göğün ve dağların yaratılışına dikkat çekilir.",
        "Fecir vaktine yeminle başlar. Âd, Semûd ve Firavun'un sonu ile \"huzura ermiş nefs\" hitabı yer alır.",
        "Mekke şehrine (beled) yeminle başlar. Köle azat etme ve yoksulu doyurma gibi sarp yokuşu aşmanın değeri anlatılır.",
        "Güneşe yeminle başlar. Nefsi arındıranın kurtuluşa erdiği ve Semûd kavminin sonu anlatılır.",
        "Geceye yeminle başlar. Cömertlik ve takvanın kolaylığa, cimriliğin zorluğa götürdüğü anlatılır.",
        "Kuşluk vaktine yeminle başlar. Peygamberimize teselli verilir, yetime ve isteyene iyilik emredilir.",
        "Göğsün açılması (inşirâh) müjdesiyle başlar, Elem Neşrah diye de anılır. \"Zorlukla beraber bir kolaylık vardır\" müjdesi verilir.",
        "İncir (tîn) ve zeytine yeminle başlar. İnsanın en güzel biçimde yaratıldığı bildirilir.",
        "Kur'an'ın ilk inen âyetleri olan \"Oku!\" emriyle başlar. Adını insanın yaratıldığı alak kelimesinden alır.",
        "Kur'an'ın indirildiği Kadir gecesini anlatır; o gecenin bin aydan hayırlı olduğu bildirilir.",
        "Apaçık delil anlamındaki beyyineden adını alır. Dinin ihlasla yalnız Allah'a has kılınması emredilir.",
        "Kıyametteki büyük sarsıntıyla (zilzâl) başlar. Zerre kadar iyilik ve kötülüğün karşılığının görüleceği bildirilir.",
        "Soluk soluğa koşan atlara (âdiyât) yeminle başlar. İnsanın Rabbine karşı nankörlüğü ve mal sevgisi anlatılır.",
        "Kıyametin bir adı olan kâria (kapıyı çalan) ile başlar. Tartıların ağır ve hafif gelmesinin sonucu anlatılır.",
        "Çoklukla övünme (tekâsür) yarışını kınar. Verilen nimetlerden hesaba çekileceğimiz hatırlatılır.",
        "Zamana (asr) yeminle başlar. İman edip salih amel işleyen, hakkı ve sabrı tavsiye edenler dışında insanın ziyanda olduğu bildirilir.",
        "Arkadan çekiştiren ve kusur arayanları (hümeze) kınar; mal yığmanın kişiyi ölümsüz kılmayacağı bildirilir.",
        "Kâbe'yi yıkmaya gelen fil sahiplerinin (Ebrehe ordusu) helak edilişini anlatır.",
        "Kureyş kabilesine yaz ve kış yolculuklarındaki nimetler hatırlatılır, Kâbe'nin Rabbine kulluk emredilir.",
        "Yardım ve iyiliği esirgeyenleri (mâûn) kınar. Yetimi itmek ve namazda gösteriş yapmak eleştirilir.",
        "Kur'an'ın en kısa sûresidir. Peygamberimize bol hayır (kevser) verildiği müjdelenir, namaz ve kurban emredilir.",
        "İnkârcılara (kâfirûn) hitap eder. \"Sizin dininiz size, benim dinim bana\" ilkesi bildirilir.",
        "Allah'ın yardımı (nasr) ve fethin geldiğini müjdeler; insanların bölük bölük İslâm'a girdiği anlatılır. Son inen sûrelerdendir.",
        "Ebû Leheb ve karısının akıbetini anlatır; Mesed (hurma lifi) ve Tebbet diye de anılır.",
        "Allah'ın birliğini en özlü şekilde anlattığı için İhlâs adını alır; Kur'an'ın üçte birine denk olduğu bildirilmiştir.",
        "Sabahın Rabbine (felak) sığınmayı öğretir. Karanlığın, büyünün ve hasedin şerrinden korunma duasıdır.",
        "İnsanların Rabbine, Melik'ine ve İlâh'ına sığınmayı öğretir. Vesvese veren şeytanın şerrinden korunma duasıdır."
    )

    /** Diyanet Kur'an sitesinde sûrenin sayfası */
    fun diyanetAdresi(no: Int) = "https://kuran.diyanet.gov.tr/mushaf/kuran-meal-1/" + slug(Kuran.sureler[no - 1].ad) + "-suresi-$no/ayet-1/diyanet-isleri-baskanligi-meali-1"

    private fun slug(ad: String): String {
        val tr = mapOf('â' to 'a', 'î' to 'i', 'û' to 'u', 'ç' to 'c', 'ğ' to 'g', 'ı' to 'i', 'ö' to 'o', 'ş' to 's', 'ü' to 'u', 'İ' to 'i', 'Â' to 'a')
        return ad.lowercase(java.util.Locale("tr")).map { tr[it] ?: it }.joinToString("")
            .replace("'", "").replace(" ", "-").replace(Regex("[^a-z0-9-]"), "")
    }
}
