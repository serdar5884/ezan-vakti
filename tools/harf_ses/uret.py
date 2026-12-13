"""Kur'an Öğreniyorum sesleri: liste.tsv'deki her Arapça metin için Google Text-to-Speech ile
MP3 üretir ve app/src/main/assets/harf_ses/<md5>.mp3 olarak kaydeder. Uygulama bu dosyayı bulursa
telefonun kendi sesi yerine onu çalar. Anahtar: GOOGLE_TTS_API_KEY ortam değişkeni."""
import base64, json, os, re, subprocess, sys, tempfile, time, urllib.request, urllib.error

KOK = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(KOK, "..", "..", "app", "src", "main", "assets", "harf_ses")
ANAHTAR = os.environ.get("GOOGLE_TTS_API_KEY", "").strip()
SES = os.environ.get("SES", "").strip() or "ar-XA-Chirp3-HD-Charon"
HIZ = float(os.environ.get("HIZ", "") or "0.85")
YENIDEN = os.environ.get("YENIDEN", "") == "evet"
YEDEK_SES = "ar-XA-Wavenet-B"  # ana ses tek heceyi bazen sessiz döndürüyor; o zaman bu denenir
SURUM = "v3"  # v3: Türkiye hattı işaretleri (dik esre, ٰ) standart yazıma çevrilir, kısa metinler yavaş ve uzun okunur
KISA_HIZ = float(os.environ.get("KISA_HIZ", "") or "0.7")  # harf, hece ve tek kelimelik med örnekleri

if not ANAHTAR:
    sys.exit("GOOGLE_TTS_API_KEY yok: repo ayarlarına secret olarak ekleyin.")
os.makedirs(HEDEF, exist_ok=True)
isaret = os.path.join(HEDEF, "ses.txt")
eski = open(isaret).read().strip() if os.path.exists(isaret) else ""
if eski != f"{SES} {HIZ} {KISA_HIZ} {SURUM}":
    YENIDEN = True  # ses değişti: hepsi aynı sesle yeniden üretilsin


HAREKE = set("\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652\u0653\u0654\u0655\u0656\u0670")


def tts_metni(metin):
    """Türkiye hattındaki işaretleri Google'ın doğru okuyacağı standart yazıma çevirir.
    Dik esre (ٖ) → esre; ardından ye yoksa (بِهٖ) uzun i için ye eklenir. Ötre/üstün sonrası harekesiz
    med harfi zaten uzatma olarak okunur. ٰ (kısa elif) → üstün + elif, اٰ → آ, Allah lafzı standart yazılır."""
    t = metin.replace("\u0653", "")  # uzatma işareti: Google kullanmıyor
    t = re.sub("لّٰه", "لَّه", t)  # Allah lafzı
    t = t.replace("اٰ", "آ")
    t = re.sub("\u0670ى", "\u064Eى", t)  # عَلٰى, هُدٰى
    t = re.sub("\u0670و(?=[\u064B-\u0652]*ة)", "\u064Eا", t)  # صَلٰوةَ → صَلَاة
    t = t.replace("\u0670", "\u064Eا")  # هٰذَا → هَاذَا
    t = re.sub("\u0656(?!ي)", "\u0650ي", t)  # بِهٖ → بِهِي
    t = t.replace("\u0656", "\u0650")  # قٖيلَ → قِيلَ
    t = re.sub("\u0657(?!و)", "\u064Fو", t)  # إِنَّهٗ → إِنَّهُو (uzun u)
    t = t.replace("\u0657", "\u064F")
    t = re.sub("(^|\\s)اَل", "\\1ال", t)  # harf-i tarif: hemzesiz yazılır
    # harekeli elif hemzedir: اَ → أَ, اُ → أُ, اِ → إِ
    t = re.sub("ا(?=[\u064E\u064F])", "أ", t)
    t = re.sub("ا(?=\u0650)", "إ", t)
    t = re.sub("ا(?=\u0652)", "أ", t)  # اِقْرَاْ → اِقْرَأْ
    return t


def harf_sayisi(metin):
    return sum(1 for c in metin if c not in HAREKE and not c.isspace())


def uret(metin, hiz, ad=None):
    ses = {"languageCode": "ar-XA", "name": ad or SES}
    ayar = {"audioEncoding": "MP3", "sampleRateHertz": 24000}
    if hiz is not None:
        ayar["speakingRate"] = hiz
    govde = json.dumps({"input": {"text": metin}, "voice": ses, "audioConfig": ayar}).encode()
    istek = urllib.request.Request("https://texttospeech.googleapis.com/v1/text:synthesize",
                                   data=govde, headers={"Content-Type": "application/json", "X-Goog-Api-Key": ANAHTAR})
    with urllib.request.urlopen(istek, timeout=60) as y:
        return base64.b64decode(json.load(y)["audioContent"])


def en_yuksek_db(yol):
    o = subprocess.run(["ffmpeg", "-hide_banner", "-i", yol, "-af", "volumedetect", "-f", "null", "-"],
                       capture_output=True, text=True).stderr
    m = re.search(r"max_volume: (-?[0-9.]+) dB", o)
    return float(m.group(1)) if m else -99.0


def kucult(ham, yol):
    """Baştaki ve sondaki sessizliği kırpar, 16 kHz mono 24 kbps MP3 olarak yazar."""
    bas = "silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.05"
    son = "silenceremove=start_periods=1:start_threshold=-60dB:start_silence=0.25"  # sesin sönümü kesilmesin
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", ham, "-af",
                    f"{bas},areverse,{son},areverse,apad=pad_dur=0.1", "-ac", "1", "-ar", "16000", "-b:a", "24k", yol],
                   check=True)


def sesli_uret(metin, hiz):
    """Duyulur bir kayıt dönene kadar sırayla dener: ana ses, ana ses + nokta, yedek ses, yedek ses + nokta."""
    for ad, girdi in ((None, metin), (None, metin + "."), (YEDEK_SES, metin), (YEDEK_SES, metin + ".")):
        veri = uret(girdi, hiz if ad is None else (hiz or 0.85), ad)
        with tempfile.NamedTemporaryFile(suffix=".mp3", delete=False) as g:
            g.write(veri)
        if en_yuksek_db(g.name) > -30:
            return g.name, ad or SES
        os.remove(g.name)
    return None, None


satirlar = [s.split("\t", 1) for s in open(os.path.join(KOK, "liste.tsv"), encoding="utf-8").read().splitlines() if "\t" in s]
gecerli = {h for h, _ in satirlar}
yeni = hata = 0
yedek = []
hiz_destek = True
for h, metin in satirlar:
    yol = os.path.join(HEDEF, h + ".mp3")
    if os.path.exists(yol) and not YENIDEN:
        continue
    for deneme in range(4):
        try:
            okunacak = tts_metni(metin)
            hiz = KISA_HIZ if harf_sayisi(metin) <= 3 else HIZ
            try:
                ham, kullanilan = sesli_uret(okunacak, hiz if hiz_destek else None)
            except urllib.error.HTTPError as e:
                if e.code == 400 and hiz_destek:  # bu ses hız ayarını desteklemiyorsa hızsız dene
                    hiz_destek = False
                    ham, kullanilan = sesli_uret(okunacak, None)
                else:
                    raise
            if ham is None:
                print(f"SESSİZ {h}: {metin}")
                hata += 1
                break
            kucult(ham, yol)
            os.remove(ham)
            if kullanilan != SES:
                yedek.append(metin)
            yeni += 1
            break
        except urllib.error.HTTPError as e:
            mesaj = e.read().decode(errors="replace")[:300]
            if e.code in (429, 500, 503) and deneme < 3:
                time.sleep(2 ** deneme)
                continue
            print(f"HATA {e.code} {h}: {mesaj}")
            hata += 1
            if e.code in (401, 403):
                sys.exit("Anahtar reddedildi; Text-to-Speech API açık mı, anahtar kısıtlaması bu API'yi kapsıyor mu?")
            break
# listede olmayan eski dosyaları sil
for f in os.listdir(HEDEF):
    if f.endswith(".mp3") and f[:-4] not in gecerli:
        os.remove(os.path.join(HEDEF, f))
open(isaret, "w").write(f"{SES} {HIZ} {KISA_HIZ} {SURUM}\n")
boyut = sum(os.path.getsize(os.path.join(HEDEF, f)) for f in os.listdir(HEDEF) if f.endswith(".mp3"))
print(f"{yeni} yeni ses üretildi, {hata} hata, toplam {len(satirlar)} metin, {boyut // 1024} KB, ses: {SES}, hız desteği: {hiz_destek}")
if yedek:
    print(f"Yedek sesle üretilen {len(yedek)} metin: " + " ".join(yedek))
sys.exit(1 if hata else 0)
