#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb shell settings put global auto_time_zone 0
adb shell service call alarm 3 s16 Europe/Istanbul >/dev/null 2>&1
adb shell cmd alarm set-timezone Europe/Istanbul >/dev/null 2>&1
# Sivas merkez
adb emu geo fix 37.0161 39.7500 2>/dev/null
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
gec() { for i in 1 2 3 4 5 6; do dokun "Geç" || break; sleep 1; grep -q "Geç -> $" ekranlar/dokunma.txt && break; done; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 01_ana; dump 01_ana
adb shell input keyevent 3; sleep 3
adb shell cmd statusbar expand-notifications; sleep 3
dump 02_bildirim_kapali
snap 02_bildirim_kapali
# ilk daraltılmış sayaç bildiriminin okuna dokun (açık hâl)
dokun "Expand"; grep -q "Expand -> $" ekranlar/dokunma.txt && adb shell input tap 964 1222; sleep 2
snap 03_bildirim_acik; dump 03_bildirim_acik
# Tabloyu gizleyen mod (yalnız sayaç) — küçük görünüm
adb shell cmd statusbar collapse; sleep 1
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3
adb shell dumpsys notification --noredact > ekranlar/bildirim.txt 2>&1
adb logcat -d -b crash > ekranlar/cokme.txt
