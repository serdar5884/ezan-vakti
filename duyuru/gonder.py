"""Kuyruktaki zamanı gelmiş duyuruları Firebase Cloud Messaging ile 'duyuru' konusuna gönderir."""
import json, os, time, sys
import requests
from google.oauth2 import service_account
from google.auth.transport.requests import Request

YOL = os.path.join(os.path.dirname(__file__), "kuyruk.json")
kuyruk = json.load(open(YOL, encoding="utf-8"))
simdi = int(time.time() * 1000)
bekleyen = [d for d in kuyruk if d.get("durum") == "bekliyor" and int(d.get("zaman", 0)) <= simdi]
if not bekleyen:
    print("Gönderilecek duyuru yok"); sys.exit(0)

anahtar = os.environ.get("FCM_ANAHTAR", "").strip()
if not anahtar:
    for d in bekleyen: d["durum"] = "hata"; d["hata"] = "FCM_ANAHTAR GitHub Secret'i eklenmemiş"
    json.dump(kuyruk, open(YOL, "w", encoding="utf-8"), ensure_ascii=False, indent=1); sys.exit(0)

bilgi = json.loads(anahtar)
kimlik = service_account.Credentials.from_service_account_info(bilgi, scopes=["https://www.googleapis.com/auth/firebase.messaging"])
kimlik.refresh(Request())
url = f"https://fcm.googleapis.com/v1/projects/{bilgi['project_id']}/messages:send"

for d in bekleyen:
    bildirim = {"title": d.get("baslik", ""), "body": d.get("metin", "")}
    if d.get("resim"): bildirim["image"] = d["resim"]
    veri = {"id": str(d.get("id", ""))}
    if d.get("sayfa"): veri["sayfa"] = d["sayfa"]
    if d.get("link"): veri["link"] = d["link"]
    mesaj = {"message": {"topic": "duyuru", "notification": bildirim, "data": veri,
                         "android": {"priority": "high", "notification": {"channel_id": "duyuru_sesli", "sound": "default"}}}}
    r = requests.post(url, json=mesaj, headers={"Authorization": f"Bearer {kimlik.token}"}, timeout=30)
    if r.ok:
        d["durum"] = "gonderildi"; d["gonderim"] = int(time.time() * 1000); d.pop("hata", None)
        print("Gönderildi:", d.get("baslik"))
    else:
        d["durum"] = "hata"; d["hata"] = r.text[:300]
        print("Hata:", r.status_code, r.text[:300])

json.dump(kuyruk, open(YOL, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
