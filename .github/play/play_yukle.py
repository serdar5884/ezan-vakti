"""Play Console'a anahtarsız (Workload Identity Federation) girişle AAB yükler.

Kimlik bilgisi google-github-actions/auth adımının yazdığı dosyadan gelir
(GOOGLE_APPLICATION_CREDENTIALS). JSON hizmet hesabı anahtarı gerekmez.

Kullanım:
  python play_yukle.py dene                      # yalnız bağlantı ve izin denemesi, hiçbir şey yüklemez
  python play_yukle.py yukle DOSYA.aab AD        # AAB'yi üretim kanalına taslak olarak yükler
"""
import sys

import google.auth
from google.auth.transport.requests import AuthorizedSession

PAKET = "com.serdar.ezanvakti"
KANAL = "production"
API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + PAKET
YUKLEME = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/" + PAKET


def oturum():
    kimlik, _ = google.auth.default(scopes=["https://www.googleapis.com/auth/androidpublisher"])
    return AuthorizedSession(kimlik)


def kontrol(yanit, ne):
    if yanit.status_code >= 300:
        print(f"HATA ({ne}): {yanit.status_code} {yanit.text}")
        sys.exit(1)
    return yanit.json() if yanit.content else {}


def dene():
    s = oturum()
    duzen = kontrol(s.post(f"{API}/edits", json={}), "düzenleme aç")
    eid = duzen["id"]
    print("Play bağlantısı tamam, düzenleme açıldı:", eid)
    try:
        kanallar = kontrol(s.get(f"{API}/edits/{eid}/tracks"), "kanalları oku")
        for k in kanallar.get("tracks", []):
            surumler = [f"{r.get('name', '?')} ({r.get('status')})" for r in k.get("releases", [])]
            print(f"  {k['track']}: {', '.join(surumler) or 'boş'}")
    finally:
        s.delete(f"{API}/edits/{eid}")
        print("Düzenleme silindi, Play'de hiçbir şey değişmedi.")


def yukle(dosya, ad):
    s = oturum()
    eid = kontrol(s.post(f"{API}/edits", json={}), "düzenleme aç")["id"]
    with open(dosya, "rb") as f:
        paket = kontrol(
            s.post(
                f"{YUKLEME}/edits/{eid}/bundles?uploadType=media",
                data=f,
                headers={"Content-Type": "application/octet-stream"},
                timeout=900,
            ),
            "AAB yükle",
        )
    kod = str(paket["versionCode"])
    print("AAB yüklendi, sürüm kodu:", kod)
    kontrol(
        s.put(
            f"{API}/edits/{eid}/tracks/{KANAL}",
            json={"track": KANAL, "releases": [{"name": ad, "versionCodes": [kod], "status": "draft"}]},
        ),
        "kanala taslak ekle",
    )
    y = s.post(f"{API}/edits/{eid}:commit")
    if y.status_code >= 300 and "changesNotSentForReview" in y.text:
        y = s.post(f"{API}/edits/{eid}:commit?changesNotSentForReview=true")
    kontrol(y, "kaydet")
    print(f"Tamam: {ad} ({kod}) Play Console'da {KANAL} kanalına taslak olarak eklendi.")


if __name__ == "__main__":
    if sys.argv[1:2] == ["dene"]:
        dene()
    elif sys.argv[1:2] == ["yukle"] and len(sys.argv) == 4:
        yukle(sys.argv[2], sys.argv[3])
    else:
        print(__doc__)
        sys.exit(2)
