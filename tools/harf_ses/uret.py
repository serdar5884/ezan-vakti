"""Kur'an Öğreniyorum sesleri: liste.tsv'deki her Arapça metin için Google Text-to-Speech ile
MP3 üretir ve app/src/main/assets/harf_ses/<md5>.mp3 olarak kaydeder. Uygulama bu dosyayı bulursa
telefonun kendi sesi yerine onu çalar. Anahtar: GOOGLE_TTS_API_KEY ortam değişkeni."""
import base64, json, os, sys, time, urllib.request, urllib.error

KOK = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(KOK, "..", "..", "app", "src", "main", "assets", "harf_ses")
ANAHTAR = os.environ.get("GOOGLE_TTS_API_KEY", "").strip()
SES = os.environ.get("SES", "").strip() or "ar-XA-Chirp3-HD-Charon"
HIZ = float(os.environ.get("HIZ", "") or "0.85")
YENIDEN = os.environ.get("YENIDEN", "") == "evet"

if not ANAHTAR:
    sys.exit("GOOGLE_TTS_API_KEY yok: repo ayarlarına secret olarak ekleyin.")
os.makedirs(HEDEF, exist_ok=True)
isaret = os.path.join(HEDEF, "ses.txt")
eski = open(isaret).read().strip() if os.path.exists(isaret) else ""
if eski and eski != f"{SES} {HIZ}":
    YENIDEN = True  # ses değişti: hepsi aynı sesle yeniden üretilsin


def uret(metin, hiz):
    ses = {"languageCode": "ar-XA", "name": SES}
    ayar = {"audioEncoding": "MP3", "sampleRateHertz": 24000}
    if hiz is not None:
        ayar["speakingRate"] = hiz
    govde = json.dumps({"input": {"text": metin}, "voice": ses, "audioConfig": ayar}).encode()
    istek = urllib.request.Request("https://texttospeech.googleapis.com/v1/text:synthesize",
                                   data=govde, headers={"Content-Type": "application/json", "X-Goog-Api-Key": ANAHTAR})
    with urllib.request.urlopen(istek, timeout=60) as y:
        return base64.b64decode(json.load(y)["audioContent"])


satirlar = [s.split("\t", 1) for s in open(os.path.join(KOK, "liste.tsv"), encoding="utf-8").read().splitlines() if "\t" in s]
gecerli = {h for h, _ in satirlar}
yeni = hata = 0
hiz_destek = True
for h, metin in satirlar:
    yol = os.path.join(HEDEF, h + ".mp3")
    if os.path.exists(yol) and not YENIDEN:
        continue
    for deneme in range(4):
        try:
            try:
                veri = uret(metin, HIZ if hiz_destek else None)
            except urllib.error.HTTPError as e:
                if e.code == 400 and hiz_destek:  # bu ses hız ayarını desteklemiyorsa hızsız dene
                    hiz_destek = False
                    veri = uret(metin, None)
                else:
                    raise
            open(yol, "wb").write(veri)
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
open(isaret, "w").write(f"{SES} {HIZ}\n")
print(f"{yeni} yeni ses üretildi, {hata} hata, toplam {len(satirlar)} metin, ses: {SES}, hız desteği: {hiz_destek}")
sys.exit(1 if hata else 0)
