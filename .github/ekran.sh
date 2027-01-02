#!/bin/bash
mkdir -p ekranlar
sleep 20; adb wait-for-device; adb shell getprop sys.boot_completed
adb shell settings put global hide_error_dialogs 1
sleep 30; adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 25
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dump() { timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/$1.xml >/dev/null 2>&1; }
# Metni içeren ilk öğeye dokun
dokun() {
  timeout 25 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  b=$(python3 - "$1" <<'PY'
import sys,re
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n)
    if (tx and t in tx.group(1)) or (cd and t in cd.group(1)):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())
        print((a+c)//2,(b+d)//2);break
PY
)
  if grep -q "isn't responding" /tmp/u.xml 2>/dev/null; then adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1; adb shell input keyevent 4; echo ANR >> ekranlar/dokunma.txt; fi
  echo "$1 -> $b" >> ekranlar/dokunma.txt
  [ -n "$b" ] && adb shell input tap $b
}
git_() { adb shell am start -n $P/.MainActivity --es sayfa "$1" >/dev/null 2>&1; sleep 4; }
gec() { for i in 1 2 3 4 5 6; do dokun "Geç" || break; sleep 1; grep -q "Geç -> $" ekranlar/dokunma.txt && break; done; }
# Durum çubuğu: demo modu (12:00, dolu pil, bildirim yok)
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 01_ana
# Arapça metin kutusunda belirli bir yüksekliğe dokun (oran: 0..1)
metindokun() {
  timeout 25 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  b=$(python3 - "$1" "$2" <<'PY'
import sys,re
o=float(sys.argv[1]); ox=float(sys.argv[2]); x=open('/tmp/u.xml',encoding='utf-8').read(); en=None
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0); tx=re.search(r' text="([^"]*)"',n)
    if not tx: continue
    ar=sum(1 for c in tx.group(1) if '\u0621'<=c<='\u064A')
    if ar>20 and (en is None or ar>en[0]):
        en=(ar,tuple(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())))
if en:
    a,b,c,d=en[1]; print(int(a+(c-a)*ox), int(b+(d-b)*o))
PY
)
  echo "metin $1 $2 -> $b" >> ekranlar/dokunma.txt
  [ -n "$b" ] && adb shell input tap $b
}
git_ kuran; sleep 2; snap 02_kuran
dokun "Okumaya başla"; sleep 8; dump 02b; gec; sleep 2
for i in 1 2 3 4 5 6; do dokun "İleri"; sleep 1; done; dokun "Başla"; sleep 2
snap 03_fatiha; dump 03_fatiha
metindokun 0.59 0.83; sleep 3; snap 04_ayet_sayfasi; dump 04_ayet_sayfasi
dokun "Seçmeye devam"; sleep 2; metindokun 0.72 0.83; sleep 2; snap 05_coklu_secim; dump 05_coklu_secim
dokun "Tamam"; sleep 3; snap 06_coklu_sayfa; dump 06_coklu_sayfa
adb shell input keyevent 4; sleep 2
metindokun 0.59 0.83; sleep 3; dokun "Meal"; sleep 3; snap 07_meal
adb shell input keyevent 4; sleep 2
metindokun 0.59 0.83; sleep 3; dokun "Okunuş"; sleep 6; snap 08_okunus
adb shell input keyevent 4; sleep 2
metindokun 0.59 0.83; sleep 3; dokun "Beğen"; sleep 3; snap 09_begen
dokun "Not Ekle"; sleep 2; adb shell input text "Sabah%snamazinda%soku"; sleep 1; dokun "Kaydet"; sleep 2
metindokun 0.59 0.83; sleep 3; snap 10_notlu; dump 10_notlu
dokun "Vakf"; sleep 2; snap 11_vakf_aciklama
adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1
metindokun 0.45 0.5; sleep 3; snap 12_baska_ayet
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
