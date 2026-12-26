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

ac() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $P/.MainActivity >/dev/null 2>&1; }
ev() { adb shell input keyevent KEYCODE_HOME; }
video() { adb shell screenrecord --bit-rate 8000000 --time-limit 12 /sdcard/$1.mp4 & sleep 2; }
al() { sleep 21; adb pull /sdcard/$1.mp4 ekranlar/$1.mp4 >/dev/null 2>&1; }
for a in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $a 1; done
al() { sleep 13; adb pull /sdcard/$1.mp4 ekranlar/$1.mp4 >/dev/null 2>&1; }
# (test: ana sayfaya dönüş 15 sn, karşılama 60 sn)
# A) Kapatılıp uzun aradan sonra açılış: karşılama
ev; sleep 2; adb shell am force-stop $P; sleep 65; video vA; ac; al vA; sleep 2; snap tA
# B) Kapatılıp hemen açılış: karşılama yok, ana sayfa
git_ kuran; ev; sleep 2; adb shell am force-stop $P; sleep 3; video vB; ac; al vB; sleep 2; snap tB
# C) Arka planda telefon kapatırsa, kısa ara: karşılama yok, ana sayfa
git_ kuran; ev; sleep 3; adb shell am kill $P; sleep 3; video vC; ac; al vC; sleep 2; snap tC
# D) Açık kalıp orta ara (15-60 sn): karşılama yok, ana sayfa
git_ kuran; ev; sleep 22; video vD; ac; al vD; snap tD
# E) Çok kısa ara: aynı sayfa
git_ kuran; ev; sleep 4; ac; sleep 3; snap tE
# F) Açık kalıp uzun ara: karşılama + ana sayfa
ev; sleep 66; video vF; ac; al vF; snap tF
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
