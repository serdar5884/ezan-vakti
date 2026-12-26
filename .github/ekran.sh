#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti; K=ekranlar/sonuc.txt; SP=/data/data/$P/shared_prefs
NS='?ns=ezan-vakti-87e62-default-rtdb'
yaz() { echo "$(date +%T) $*" | tee -a $K; }
db() { curl -s -H "Authorization: Bearer owner" "http://127.0.0.1:9000/$1.json$NS"; }
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
agac() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
var() { agac; grep -qi "$1" /tmp/u.xml; }
bekle() { for i in $(seq 1 12); do var "$1" && return 0; sleep 1; done; yaz "GÖRÜNMEDİ: $1"; return 1; }
# dokun METİN [kaçıncı, varsayılan ilk; -1 son]
dokun() {
  agac
  b=$(python3 - "$1" "${2:-0}" <<'PY'
import sys,re
k=lambda s:s.replace('İ','i').replace('I','i').replace('ı','i').lower()
t=k(sys.argv[1]);x=open('/tmp/u.xml',encoding='utf-8').read();l=[]
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n)
    if (tx and t in k(tx.group(1))) or (cd and t in k(cd.group(1))):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()); l.append(((a+c)//2,(b+d)//2))
i=int(sys.argv[2])
if l and (i<len(l)): print(*l[i])
PY
)
  yaz "dokun $1 -> $b"; [ -n "$b" ] && adb shell input tap $b; sleep 2
}
klavye() { adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent 4; sleep 1; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell settings put global hide_error_dialogs 1
adb push .github/fb/foto.jpg /sdcard/DCIM/foto.jpg >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/foto.jpg >/dev/null
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 12
for i in $(seq 1 20); do var 'Başlayalım' && break; sleep 3; done
dokun "Başlayalım"; for i in 1 2 3 4 5 6; do var "Bismillah" && break; dokun "Devam"; done
dokun "Bismillah"; sleep 6
adb shell am force-stop $P
adb shell "echo '<?xml version=\"1.0\" encoding=\"utf-8\"?><map><string name=\"isim\">Ahmet</string></map>' > $SP/ortak_hatim.xml; chown \$(stat -c %u:%g $SP) $SP/ortak_hatim.xml; chmod 660 $SP/ortak_hatim.xml"
adb shell am start -n $P/.MainActivity --es sayfa hatim >/dev/null; sleep 6
bekle "Mahalle hatmi"; sleep 2; snap 01_katil
ayarlar() { for i in 1 2 3 4 5 6 7; do var 'text="⚙ Ayarlar"' && break; adb shell input swipe 540 1800 540 900 400; sleep 1; done; dokun "⚙ Ayarlar"; }
sec() { sleep 4; dokun "Photo taken" "$1"; sleep 2; bekle "Kullan"; }
dokun "Grup kur" -1; bekle "Grup resmi ekle"; dokun "Grup resmi ekle"; sec 0; snap 31_yatay
adb shell input swipe 300 1100 900 1100 500; sleep 1; snap 32_saga
adb shell input swipe 900 1100 100 1100 500; adb shell input swipe 900 1100 100 1100 500; sleep 1; snap 33_sola
adb shell "input motionevent DOWN 540 1100; input motionevent UP 540 1100; input motionevent DOWN 540 1100; input motionevent MOVE 540 1200; input motionevent MOVE 540 1350; input motionevent MOVE 540 1500; input motionevent UP 540 1500"; sleep 1; snap 34_yakin
dokun "Kullan" -1; dokun "Örn. Annem"; adb shell input text "Kirpma"; sleep 1; klavye; dokun "Oluştur" -1; sleep 5; dokun "Grup resmi"; sleep 1; snap 35_sonuc
adb logcat -d -b crash > ekranlar/cokme.txt; adb logcat -d | grep -i "ezanvakti" | grep -i " E " | tail -30 > ekranlar/hata.txt
yaz "calisiyor: $(adb shell pidof $P)"; cp /tmp/fb/log.txt ekranlar/fb-log.txt
true
