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
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
dokun "Başlayalım"; sleep 2; dokun "Devam"; sleep 2; dokun "Devam"; sleep 2; dokun "Bismillah"; sleep 6
for i in 1 2 3 4 5 6; do dokun "Geç"; sleep 1; done
git_ grupdeneme; sleep 2; snap 01_ust
for i in 1 2 3; do adb shell input swipe 540 1800 540 700 500; sleep 2; snap 0$((i+1))_asagi; done
git_ grupdeneme2; sleep 2; snap 05_hatirlatma
dokun "Hatmin bitmesine"; sleep 1; snap 06_hazir
adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1
git_ grupdeneme; sleep 2
for i in 1 2 3; do adb shell input swipe 540 1800 540 700 500; sleep 1; done
dokun "Hatim süresini"; sleep 2; snap 07_sure
adb shell input keyevent 4; sleep 1
dokun "Grup yardımcıları"; sleep 2; snap 08_yardimci
adb shell input keyevent 4; sleep 1
git_ grupdeneme3; sleep 2; snap 09_dua
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
