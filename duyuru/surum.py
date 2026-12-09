"""Yeni sürüm yayımlanınca 'surum' konusuna yalnız-veri FCM mesajı gönderir.
Uygulama mesajı alınca sürümünü kontrol eder; eskiyse kullanıcıya güncelleme bildirimi gösterir."""
import json, os, sys
import requests
from google.oauth2 import service_account
from google.auth.transport.requests import Request

anahtar = os.environ.get("FCM_ANAHTAR", "").strip()
if not anahtar:
    print("FCM_ANAHTAR yok, sürüm sinyali gönderilmedi"); sys.exit(0)
bilgi = json.loads(anahtar)
kimlik = service_account.Credentials.from_service_account_info(bilgi, scopes=["https://www.googleapis.com/auth/firebase.messaging"])
kimlik.refresh(Request())
url = f"https://fcm.googleapis.com/v1/projects/{bilgi['project_id']}/messages:send"
mesaj = {"message": {"topic": "surum", "data": {"tur": "surum", "no": sys.argv[1] if len(sys.argv) > 1 else ""},
                     "android": {"priority": "high", "ttl": "86400s"}}}
r = requests.post(url, json=mesaj, headers={"Authorization": f"Bearer {kimlik.token}"}, timeout=30)
print("Sürüm sinyali:", r.status_code, r.text[:200])
