"""Farklı Google Arapça seslerle aynı birkaç kelimenin örneğini üretir (karşılaştırma için).
Her ses için tek dosya: kelimeler arasında kısa sessizlik. Anahtar: GOOGLE_TTS_API_KEY."""
import base64, json, os, subprocess, sys, tempfile, urllib.request

ANAHTAR = os.environ["GOOGLE_TTS_API_KEY"].strip()
KOK = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(KOK, "cikti")
os.makedirs(HEDEF, exist_ok=True)
KELIMELER = ["قِيلَ", "بِي", "دِينِ"]
ISTENEN = ["ar-XA-Chirp3-HD-Charon", "ar-XA-Chirp3-HD-Orus", "ar-XA-Chirp3-HD-Fenrir", "ar-XA-Chirp3-HD-Iapetus",
           "ar-XA-Chirp3-HD-Algieba", "ar-XA-Wavenet-B", "ar-XA-Wavenet-C", "ar-XA-Neural2-B"]


def api(yol, govde=None):
    istek = urllib.request.Request("https://texttospeech.googleapis.com/v1/" + yol,
                                   data=json.dumps(govde).encode() if govde else None,
                                   headers={"Content-Type": "application/json", "X-Goog-Api-Key": ANAHTAR})
    with urllib.request.urlopen(istek, timeout=60) as y:
        return json.load(y)


sesler = [v["name"] for v in api("voices?languageCode=ar-XA")["voices"]]
print("Arapça sesler:", " ".join(sorted(sesler)))
for ad in [s for s in ISTENEN if s in sesler]:
    parcalar = []
    for k in KELIMELER:
        ayar = {"audioEncoding": "MP3", "sampleRateHertz": 24000, "speakingRate": 0.7}
        try:
            veri = base64.b64decode(api("text:synthesize", {"input": {"text": k},
                                    "voice": {"languageCode": "ar-XA", "name": ad}, "audioConfig": ayar})["audioContent"])
        except Exception as e:
            print("HATA", ad, k, e); break
        f = tempfile.NamedTemporaryFile(suffix=".mp3", delete=False); f.write(veri); f.close(); parcalar.append(f.name)
    else:
        girdi = []
        for p in parcalar:
            girdi += ["-i", p]
        n = len(parcalar)
        filtre = "".join(f"[{i}:a]aresample=24000,apad=pad_dur=0.7[a{i}];" for i in range(n)) + \
                 "".join(f"[a{i}]" for i in range(n)) + f"concat=n={n}:v=0:a=1,aformat=channel_layouts=mono[o]"
        cikti = os.path.join(HEDEF, ad.replace("ar-XA-", "") + ".mp3")
        subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", *girdi, "-filter_complex", filtre,
                        "-map", "[o]", "-b:a", "48k", cikti], check=True)
        print("tamam", cikti)
