"""Play Console'a anahtarsız (Workload Identity Federation) girişle AAB yükler.

Kimlik bilgisi google-github-actions/auth adımının yazdığı dosyadan gelir
(GOOGLE_APPLICATION_CREDENTIALS). JSON hizmet hesabı anahtarı gerekmez.

Kullanım:
  python play_yukle.py dene                      # yalnız bağlantı ve izin denemesi, hiçbir şey yüklemez
  python play_yukle.py yukle DOSYA.aab AD [draft|completed] [KANAL]   # AAB'yi kanala yükler (varsayılan: kapalı test, taslak; KANAL=production üretim)
"""
import sys
from urllib.parse import quote

import google.auth
from google.auth.transport.requests import AuthorizedSession

PAKET = "com.serdar.ezanvakti"
# Kapalı test kanalı. Play'deki adı "Ezanvaktim " (sonunda boşluk olabilir), bu yüzden adı boşluksuz karşılaştırılır.
KANAL = "Ezanvaktim"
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


def kanal_bul(s, eid, ad=None):
    ad = ad or KANAL
    if ad == "production":
        return "production", []
    kanallar = kontrol(s.get(f"{API}/edits/{eid}/tracks"), "kanalları oku").get("tracks", [])
    for k in kanallar:
        if k["track"].strip().lower() == ad.lower():
            return k["track"], kanallar
    print(f"HATA: Play'de '{ad}' adlı kanal bulunamadı. Kanallar: {[k['track'] for k in kanallar]}")
    s.delete(f"{API}/edits/{eid}")
    sys.exit(1)


def dene():
    s = oturum()
    duzen = kontrol(s.post(f"{API}/edits", json={}), "düzenleme aç")
    eid = duzen["id"]
    print("Play bağlantısı tamam, düzenleme açıldı:", eid)
    try:
        hedef, kanallar = kanal_bul(s, eid)
        print(f"Hedef kanal bulundu: '{hedef}'")
        for k in kanallar:
            surumler = [f"{r.get('name', '?')} ({r.get('status')})" for r in k.get("releases", [])]
            print(f"  {k['track']}: {', '.join(surumler) or 'boş'}")
    finally:
        s.delete(f"{API}/edits/{eid}")
        print("Düzenleme silindi, Play'de hiçbir şey değişmedi.")


def yukle(dosya, ad, durum="draft", kanal=None):
    s = oturum()
    eid = kontrol(s.post(f"{API}/edits", json={}), "düzenleme aç")["id"]
    hedef, _ = kanal_bul(s, eid, kanal)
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
            f"{API}/edits/{eid}/tracks/{quote(hedef, safe='')}",
            json={"track": hedef, "releases": [{"name": ad, "versionCodes": [kod], "status": durum}]},
        ),
        "kanala taslak ekle",
    )
    y = s.post(f"{API}/edits/{eid}:commit")
    if y.status_code >= 300 and "changesNotSentForReview" in y.text:
        y = s.post(f"{API}/edits/{eid}:commit?changesNotSentForReview=true")
    kontrol(y, "kaydet")
    print(f"Tamam: {ad} ({kod}) Play Console'da '{hedef}' kanalına eklendi (durum: {durum}).")


def yayinla(kod, ad, kanal="production"):
    """Önceden yüklenmiş sürüm kodunu kanala 'completed' olarak koyar ve incelemeye gönderir (yükleme yapmaz)."""
    s = oturum()
    eid = kontrol(s.post(f"{API}/edits", json={}), "düzenleme aç")["id"]
    hedef, _ = kanal_bul(s, eid, kanal)
    kontrol(
        s.put(
            f"{API}/edits/{eid}/tracks/{quote(hedef, safe='')}",
            json={"track": hedef, "releases": [{"name": ad, "versionCodes": [str(kod)], "status": "completed"}]},
        ),
        "kanala yayın ekle",
    )
    kontrol(s.post(f"{API}/edits/{eid}:commit"), "kaydet ve incelemeye gönder")
    print(f"Tamam: {ad} ({kod}) '{hedef}' kanalında yayına (incelemeye) gönderildi.")


if __name__ == "__main__":
    if sys.argv[1:2] == ["yayinla"] and len(sys.argv) in (4, 5):
        yayinla(*sys.argv[2:])
        sys.exit(0)
    if sys.argv[1:2] == ["dene"]:
        dene()
    elif sys.argv[1:2] == ["yukle"] and len(sys.argv) in (4, 5, 6) and (len(sys.argv) == 4 or sys.argv[4] in ("draft", "completed")):
        yukle(*sys.argv[2:])
    else:
        print(__doc__)
        sys.exit(2)
