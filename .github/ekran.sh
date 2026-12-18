#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 12
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/$1.xml >/dev/null 2>&1; }
# Metni içeren ilk öğeye dokun
dokun() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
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
  echo "$1 -> $b" >> ekranlar/dokunma.txt
  [ -n "$b" ] && adb shell input tap $b
}
git_() { adb shell am start -n $P/.MainActivity --es sayfa "$1" >/dev/null 2>&1; sleep 4; }
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
snap 01_ana; dump 01_ana
adb shell input swipe 540 1800 540 700 400; sleep 2; snap 02_ana_asagi; dump 02_ana_asagi
dokun "Namaz Rehberi"; sleep 3; snap 03_namaz; dump 03_namaz
adb shell input keyevent 4; sleep 2
git_ kuran; snap 04_kuran; dump 04_kuran
dokun "Bakara"; sleep 5; snap 05_mushaf; dump 05_mushaf
adb shell input keyevent 4; sleep 2
git_ kible; snap 06_kible
git_ zikir; snap 07_zikir
git_ hatim; snap 08_hatim
git_ dualar; snap 09_dualar
git_ kutuphane; snap 10_kutuphane
git_ takvim; snap 11_takvim
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
