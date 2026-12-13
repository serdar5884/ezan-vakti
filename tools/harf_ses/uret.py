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
SURUM = "v2"  # v2: sessizlik denetimi, baştaki/sondaki sessizliği kırpma, küçük dosya (16 kHz mono 24 kbps)

if not ANAHTAR:
    sys.exit("GOOGLE_TTS_API_KEY yok: repo ayarlarına secret olarak ekleyin.")
os.makedirs(HEDEF, exist_ok=True)
isaret = os.path.join(HEDEF, "ses.txt")
eski = open(isaret).read().strip() if os.path.exists(isaret) else ""
if eski != f"{SES} {HIZ} {SURUM}":
    YENIDEN = True  # ses değişti: hepsi aynı sesle yeniden üretilsin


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
    kirp = "silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.05"
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", ham, "-af",
                    f"{kirp},areverse,{kirp},areverse", "-ac", "1", "-ar", "16000", "-b:a", "24k", yol], check=True)


def sesli_uret(metin, hiz):
    """Duyulur bir kayıt dönene kadar sırayla dener: ana ses, ana ses + nokta, yedek ses, yedek ses + nokta."""
    for ad, girdi in ((None, metin), (None, metin + "."), (YEDEK_SES, metin), (YEDEK_SES, metin + ".")):
        veri = uret(girdi, hiz if ad is None else 0.85, ad)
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
            try:
                ham, kullanilan = sesli_uret(metin, HIZ if hiz_destek else None)
            except urllib.error.HTTPError as e:
                if e.code == 400 and hiz_destek:  # bu ses hız ayarını desteklemiyorsa hızsız dene
                    hiz_destek = False
                    ham, kullanilan = sesli_uret(metin, None)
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
open(isaret, "w").write(f"{SES} {HIZ} {SURUM}\n")
boyut = sum(os.path.getsize(os.path.join(HEDEF, f)) for f in os.listdir(HEDEF) if f.endswith(".mp3"))
print(f"{yeni} yeni ses üretildi, {hata} hata, toplam {len(satirlar)} metin, {boyut // 1024} KB, ses: {SES}, hız desteği: {hiz_destek}")
if yedek:
    print(f"Yedek sesle üretilen {len(yedek)} metin: " + " ".join(yedek))
sys.exit(1 if hata else 0)
