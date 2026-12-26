#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell cmd appops set $P SCHEDULE_EXACT_ALARM allow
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
gec() { for i in 1 2 3 4 5 6; do dokun "Geç" || break; sleep 1; grep -q "Geç -> $" ekranlar/dokunma.txt && break; done; }
# Durum çubuğu: demo modu (12:00, dolu pil, bildirim yok)
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
adb shell settings put global hide_error_dialogs 1
var() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; grep -q "$1" /tmp/u.xml; }
for i in $(seq 1 30); do var "isn't responding" && { dokun "Wait"; sleep 2; }; var 'text="Başlayalım"' && break; sleep 3; done
dokun "Başlayalım"; sleep 3
for i in 1 2 3 4 5 6; do var "Bismillah" && break; dokun "Devam"; sleep 3; done
dokun "Bismillah"; sleep 8
gec; sleep 2
var 'Anasayfa' || { snap 00_kurulamadi; exit 1; }
snap 01_ana; dump 01_ana
adb shell input tap 540 60 >/dev/null 2>&1
dokun "Ana ekran sayacı ekle"; sleep 5; snap 02_dugme_sayfa; dump 02
adb shell input swipe 540 1900 540 400 600; sleep 2; snap 02b_sayfa_asagi
adb shell input keyevent 4; sleep 3; snap 03_geri
git_ ayar; snap 04_ayar_ust; dump 04
for i in 1 2 3 4; do var "Tüm widget" && break; adb shell input swipe 540 1700 540 900 500; sleep 1; done; sleep 1
snap 05_ayar_bolum; dump 05
dokun "Işıklı minareler"; sleep 4; snap 06_ekle_penceresi; dokun "Cancel"; sleep 2
dokun "Tüm widget"; sleep 3; snap 07_acik_1
for i in 2 3 4 5 6; do adb shell input swipe 540 1900 540 600 700; sleep 2; snap 07_acik_$i; done
for i in 1 2 3; do var "Daralt" && break; adb shell input swipe 540 1700 540 1000 500; sleep 1; done
dokun "Daralt"; sleep 2; snap 08_daraldi
git_ ayar_koyu; for i in 1 2 3 4; do var "Tüm widget" && break; adb shell input swipe 540 1700 540 900 500; sleep 1; done; sleep 1; snap 09_koyu
adb shell am start -n $P/.MainActivity >/dev/null 2>&1; sleep 2; dokun "Anasayfa"; sleep 3; snap 10_koyu_ana
git_ ayar; dokun "Dil / Language"; sleep 2; snap 11_dil; dokun "English"; sleep 60; snap 12_ingilizce; dump 12
git_ ayar; sleep 6; snap 13_ingilizce_ayar; dump 13
dokun "Dil / Language"; sleep 2; dokun "Türkçe"; sleep 6; snap 14_turkce
adb logcat -d -b crash > ekranlar/cokme.txt
