#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION RECORD_AUDIO; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 25
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/$1.xml >/dev/null 2>&1; }
dokun() {
  for k in 1 2 3; do
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
    w=$(python3 -c "
import re;x=open('/tmp/u.xml',encoding='utf-8').read()
m=re.search(r'text=\"(Wait|Bekle)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',x)
print((int(m.group(2))+int(m.group(4)))//2,(int(m.group(3))+int(m.group(5)))//2) if m else print('')")
    [ -z "$w" ] && break
    echo "ANR Wait -> $w" >> ekranlar/dokunma.txt; adb shell input tap $w; sleep 3
  done
  b=$(python3 - "$1" <<'PY'
import sys,re
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n)
    if (tx and t==tx.group(1)) or (cd and t in cd.group(1)):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())
        print((a+c)//2,(b+d)//2);break
PY
)
  echo "$1 -> $b" >> ekranlar/dokunma.txt
  [ -n "$b" ] && adb shell input tap $b
}
gec() { for i in 1 2 3 4 5 6; do dokun "Geç" || break; sleep 1; grep -q "Geç -> $" ekranlar/dokunma.txt && break; done; }
dokun "Başlayalım"; sleep 2; dokun "Devam"; sleep 2; dokun "Devam"; sleep 2; dokun "Bismillah"; sleep 6; gec; sleep 2
adb shell am start -n $P/.MainActivity --es sayfa ezbertest >/dev/null 2>&1; sleep 8
dokun "Anladım"; sleep 2
snap 01_bakarak; dump 01_bakarak
dokun "Tecvidli kolay"; sleep 2; snap 02_kolay_dialog
adb shell input keyevent 4; sleep 1
dokun "Ezberden Oku"; sleep 3; snap 03_ezberden
adb logcat -d -b crash > ekranlar/cokme.txt
