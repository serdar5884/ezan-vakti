#!/bin/bash
# Tanıtım videosu için sahne sahne kayıt (test dalı, main'e birleşmez)
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb wait-for-device; sleep 20
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 12
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/$1.xml >/dev/null 2>&1; }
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
gec() { for i in 1 2 3 4 5 6; do dokun "Geç" || break; sleep 1; grep -q "Geç -> $" ekranlar/dokunma.txt && break; done; }
kayit() { adb shell screenrecord --bit-rate 12000000 --time-limit $2 /sdcard/$1.mp4 & REC=$!; sleep 1; }
bitir() { wait $REC; adb pull /sdcard/$1.mp4 ekranlar/$1.mp4 >/dev/null 2>&1; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
dokun "Başlayalım"; sleep 2; dokun "Devam"; sleep 2; dokun "Devam"; sleep 2; dokun "Bismillah"; sleep 6
gec; sleep 2
snap 01_ana; dump 01_ana
# 1 ana sayfa
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3
kayit s1_ana 9; sleep 3; adb shell input swipe 540 1700 540 1100 900; sleep 2; adb shell input swipe 540 1100 540 1700 900; bitir s1_ana
# 2 Kur'an
git_ kuran; snap 02_kuran; dokun "Bakara"; sleep 5; gec; sleep 2; snap 03_mushaf
kayit s2_kuran 9; sleep 3; adb shell input swipe 900 1200 150 1200 600; sleep 3; bitir s2_kuran
snap 03b_mushaf2
# 3 Ezber
git_ ezber; snap 04_ezber; dump 04_ezber
kayit s3_ezber 9; sleep 2; dokun "Dualar"; sleep 2; dokun "Hatme"; sleep 2; dokun "Sûreler"; bitir s3_ezber
# 4 Kıble
git_ kible; snap 05_kible
kayit s4_kible 6; bitir s4_kible
# 5 Zikir
git_ zikir; kayit s5_zikir 7; for i in 1 2 3 4 5 6 7 8; do adb shell input tap 540 1650; sleep 0.5; done; bitir s5_zikir; snap 06_zikir
# 6 Ortak hatim
git_ ortak; snap 07_ortak; dump 07_ortak
kayit s6_ortak 7; sleep 3; dokun "Gruplarım"; sleep 2; dokun "Gruba katıl"; bitir s6_ortak
# 7 Kütüphane
git_ kutuphane; snap 08_kutuphane
kayit s7_kutuphane 7; sleep 3; adb shell input swipe 540 1700 540 900 900; bitir s7_kutuphane
# 8 Dualar / Esma / Takvim
git_ dualar; snap 09_dualar
git_ esma; snap 10_esma; kayit s8_esma 6; sleep 2; adb shell input swipe 540 1700 540 900 900; bitir s8_esma
git_ takvim; snap 11_takvim
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
