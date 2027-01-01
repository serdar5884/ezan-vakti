"""Serhendî hatme duası ezber sesleri: HatmeDuasi.kt'deki her kısmın okunuşunu Türkçe Google sesiyle
(tr-TR-Wavenet-E) okutur ve app/src/main/assets/hatme_ses/<sıra>.mp3 olarak kaydeder (1'den başlar).
Metin değişirse o kısım yeniden üretilir (hatme_ses/ozet.txt). Anahtar: GOOGLE_TTS_API_KEY."""
import base64, hashlib, html, json, os, re, subprocess, sys, tempfile, urllib.request

KOK = os.path.dirname(os.path.abspath(__file__))
KAYNAK = os.path.join(KOK, "..", "..", "app", "src", "main", "java", "com", "serdar", "ezanvakti", "HatmeDuasi.kt")
HEDEF = os.path.join(KOK, "..", "..", "app", "src", "main", "assets", "hatme_ses")
ANAHTAR = os.environ.get("GOOGLE_TTS_API_KEY", "").strip()
SES = os.environ.get("SES", "").strip() or "tr-TR-Wavenet-E"
HIZ = float(os.environ.get("HIZ", "") or "0.9")
if not ANAHTAR:
    sys.exit("GOOGLE_TTS_API_KEY yok")


def kisimlar():
    """Kisim(...) blokları içindeki p("arapça", "okunuş", "anlam") çağrılarından okunuşları toplar."""
    t = open(KAYNAK, encoding="utf-8").read()
    bloklar = re.split(r"\n\s*Kisim\(", t)[1:]
    sonuc = []
    for b in bloklar:
        ok = re.findall(r'p\("(?:[^"\\]|\\.)*",\s*"((?:[^"\\]|\\.)*)",', b)
        if ok:
            sonuc.append(ok)
    return sonuc


def ssml(parcalar):
    ic = '<break time="450ms"/>'.join(html.escape(p.replace("\\'", "'")) for p in parcalar)
    return f"<speak>{ic}</speak>"


def uret(s):
    govde = json.dumps({"input": {"ssml": s}, "voice": {"languageCode": "tr-TR", "name": SES},
                        "audioConfig": {"audioEncoding": "MP3", "speakingRate": HIZ, "sampleRateHertz": 24000}}).encode()
    istek = urllib.request.Request("https://texttospeech.googleapis.com/v1/text:synthesize", data=govde,
                                   headers={"Content-Type": "application/json", "X-Goog-Api-Key": ANAHTAR})
    with urllib.request.urlopen(istek, timeout=90) as y:
        return base64.b64decode(json.load(y)["audioContent"])


os.makedirs(HEDEF, exist_ok=True)
ozet_yol = os.path.join(HEDEF, "ozet.txt")
eski = dict(l.split(" ", 1) for l in open(ozet_yol).read().split("\n") if " " in l) if os.path.exists(ozet_yol) else {}
yeni = {}
ks = kisimlar()
print(len(ks), "kısım")
for i, parcalar in enumerate(ks, 1):
    s = ssml(parcalar)
    oz = hashlib.md5(f"{SES} {HIZ} {s}".encode()).hexdigest()
    yol = os.path.join(HEDEF, f"{i}.mp3")
    yeni[str(i)] = oz
    if eski.get(str(i)) == oz and os.path.exists(yol):
        continue
    ham = tempfile.mktemp(suffix=".mp3")
    open(ham, "wb").write(uret(s))
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", ham, "-ac", "1", "-ar", "22050", "-b:a", "40k", yol], check=True)
    print(i, os.path.getsize(yol))
for f in os.listdir(HEDEF):
    if f.endswith(".mp3") and f[:-4] not in yeni:
        os.remove(os.path.join(HEDEF, f))
open(ozet_yol, "w").write("\n".join(f"{k} {v}" for k, v in yeni.items()) + "\n")
