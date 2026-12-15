#!/bin/bash
# Deneme halkası: A (yönetici, curl), B ve C (curl üyeleri), emülatör davet bağlantısıyla katılır.
set -u
mkdir -p ekranlar
L=ekranlar/kayit.txt
DB=https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app
API=AIzaSyCSY3GDXeBz6gWuQu3hd1Nc77hh5ShCF8w
P=com.serdar.ezanvakti
anon() { curl -s -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API" -H 'Content-Type: application/json' -d '{"returnSecureToken":true}'; }
ist() { # tok yöntem yol gövde
  local c; c=$(curl -s -o /tmp/cevap -w '%{http_code}' -X "$2" "$DB/$3.json?auth=$1" -H 'Content-Type: application/json' ${4:+-d "$4"}); echo "$c $2 $3" >> $L; echo "$c"; }
J=$(anon); A=$(echo "$J" | jq -r .idToken); UA=$(echo "$J" | jq -r .localId)
J=$(anon); B=$(echo "$J" | jq -r .idToken); UB=$(echo "$J" | jq -r .localId)
J=$(anon); C=$(echo "$J" | jq -r .idToken); UC=$(echo "$J" | jq -r .localId)
KOD=TST$(tr -dc 'ABCDEFGHJKLMNPRSTUVYZ23456789' < /dev/urandom | head -c 3)
echo "KOD $KOD" >> $L
NOW=$(($(date +%s)*1000)); GUN=86400000
ist $A PUT halkalar/$KOD/yonetici "\"$UA\"" >/dev/null
ist $A PUT halkalar/$KOD/ad '"Kılavuz hatmi"' >/dev/null
ist $A PUT halkalar/$KOD/olusturma $NOW >/dev/null
ist $A PUT halkalar/$KOD/hatim 0 >/dev/null
ist $A PUT halkalar/$KOD/tur '"davet"' >/dev/null
ist $A PUT halkalar/$KOD/kisiBasi 1 >/dev/null
ist $A PUT halkalar/$KOD/serbest true >/dev/null
echo "== yeni alanlar (yönetici) ==" >> $L
ist $A PUT halkalar/$KOD/sure 7 >/dev/null
ist $A PUT halkalar/$KOD/baslangic $((NOW-5*GUN)) >/dev/null
ist $A PUT halkalar/$KOD/bitis $((NOW+2*GUN)) >/dev/null
ist $A PUT halkalar/$KOD/ad '"Annem için hatim"' >/dev/null
echo "== yönetici olmayan (B) ad/süre değiştirmeyi dener: 401 beklenir ==" >> $L
ist $B PUT halkalar/$KOD/ad '"X"' >/dev/null
ist $B PUT halkalar/$KOD/sure 1 >/dev/null
echo "== üyeler ==" >> $L
ist $B PUT halkalar/$KOD/uyeler/$UB "{\"isim\":\"Ayşe\",\"cuzler\":\"1,2\",\"uid\":\"$UB\",\"t\":$NOW}" >/dev/null
for n in 1 2; do ist $B PUT halkalar/$KOD/cuzler/$n "{\"isim\":\"Ayşe\",\"durum\":$([ $n = 1 ] && echo 1 || echo 0),\"cihaz\":\"$UB\",\"uye\":\"$UB\",\"t\":$NOW}" >/dev/null; done
ist $C PUT halkalar/$KOD/uyeler/$UC "{\"isim\":\"Mehmet\",\"cuzler\":\"5,6,7\",\"uid\":\"$UC\",\"t\":$NOW}" >/dev/null
for n in 5 6 7; do ist $C PUT halkalar/$KOD/cuzler/$n "{\"isim\":\"Mehmet\",\"durum\":0,\"cihaz\":\"$UC\",\"uye\":\"$UC\",\"t\":$NOW}" >/dev/null; done
ist $B PATCH halkalar/$KOD/uyeler/$UB '{"cuzler":"1,2"}' >/dev/null

# ---- Web sayfası
( cd docs && python3 -m http.server 8123 >/dev/null 2>&1 & )
sleep 2
web() { google-chrome --headless=new --no-sandbox --hide-scrollbars --window-size=430,$2 --virtual-time-budget=9000 --screenshot=ekranlar/$1.png "http://localhost:8123/hatim.html?kod=$KOD${3:-}" >/dev/null 2>&1; }
web w1_davet_sayfasi 1500 "&cuz=9"

# ---- Emülatör
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 10
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dok() { # metni içeren ilk öğeye dokun
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  local b; b=$(python3 - "$1" <<'PY'
import sys,re
t=open('/tmp/u.xml',encoding='utf-8').read(); h=sys.argv[1]
for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t):
    if m.group(1)==h or (len(h)>2 and h in m.group(1)):
        x1,y1,x2,y2=map(int,m.groups()[1:]); print((x1+x2)//2,(y1+y2)//2); break
PY
)
  if [ -n "$b" ]; then adb shell input tap $b; echo "dokun '$1' $b" >> $L; else echo "BULUNAMADI '$1'" >> $L; fi
  sleep 2; }
snap 0_acilis
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell am start -a android.intent.action.VIEW -d "ezanvakti://hatim?kod=$KOD" $P > /dev/null 2>&1
sleep 8
snap 1_isim
adb shell input text "Ahmet"; sleep 1
dok "Tamam"; sleep 3
dok "9"; dok "10"; dok "11"
snap 2_cuz_sec
dok "Cüzleri al"; sleep 6
snap 3_halka_ust
adb shell input swipe 540 1700 540 700 400; sleep 2
snap 4_halka_tablo

# Emülatörün kimliği (root)
adb root >/dev/null 2>&1; sleep 3
adb shell cat /data/data/$P/shared_prefs/ortak_hatim.xml > /tmp/oh.xml 2>/dev/null
E=$(python3 -c "import re;t=open('/tmp/oh.xml').read();print(re.search(r'name=\"jeton\">([^<]*)<',t).group(1))" 2>/dev/null)
UE=$(python3 -c "import re;t=open('/tmp/oh.xml').read();print(re.search(r'name=\"uid\">([^<]*)<',t).group(1))" 2>/dev/null)
echo "emülatör uid ${UE:-yok}" >> $L
curl -s "$DB/halkalar/$KOD.json" | jq '{ad,tur,sure,baslangic,bitis,uyeler,cuzler: (.cuzler|tostring)}' > ekranlar/veri_1_katilim.json

# Hatırlatma bildirimi
adb shell am broadcast -n $P/.HatimAlarmReceiver -a HATIM_HATIRLAT >> $L 2>&1
sleep 8
adb shell cmd statusbar expand-notifications; sleep 2
snap 5_bildirim
adb shell cmd statusbar collapse; sleep 1

# Yöneticiyi emülatöre ver, ayarlar ve yeni hatim
ist $A PUT halkalar/$KOD/yonetici "\"$UE\"" >/dev/null
adb shell am start -a android.intent.action.VIEW -d "ezanvakti://hatim?kod=$KOD" $P > /dev/null 2>&1
sleep 6
for i in 1 2 3 4; do adb shell input swipe 540 1800 540 500 300; sleep 1; done
snap 6_yonetici
dok "⚙ Ayarlar"; sleep 2
snap 7_ayarlar
adb shell input keyevent KEYCODE_BACK; sleep 2
dok "Hatmi şimdi yenile"; sleep 2
snap 8_yenile_sor
dok "Başlat"; sleep 7
adb shell input swipe 540 600 540 1900 300; adb shell input swipe 540 600 540 1900 300; sleep 2
snap 9_yeni_hatim
curl -s "$DB/halkalar/$KOD.json" | jq '{hatim,sure,baslangic,bitis,uyeler,cuzler: (.cuzler|tostring)}' > ekranlar/veri_2_yeni_hatim.json
web w2_yeni_hatim_web 1500

adb logcat -d | grep -E "FATAL|AndroidRuntime" -A8 | head -60 > ekranlar/hatalar.txt
echo "== temizlik ==" >> $L
ist "${E:-$A}" DELETE halkalar/$KOD >/dev/null
curl -s "$DB/halkalar/$KOD.json" >> $L; echo >> $L
exit 0
