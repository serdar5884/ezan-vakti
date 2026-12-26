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
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2

adb shell settings put secure immersive_mode_confirmations confirmed
dene() { a=$1; shift; adb shell am force-stop $P; adb shell am start -W -n $P/.WidgetDene "$@" >/dev/null 2>&1; sleep 3; snap $a; }
for s in 0 1 2 3; do
  dene e_$s --es s $s --es eski 1 --es kb 1.106
  dene y_$s --es s $s --es kb 1.106
  dene n_$s --es s $s
  dene k_$s --es s $s --es kb 0.88 --es ke 0.95 --es sira 3
  dene u_$s --es s $s --es kb 1.25 --es ke 1.08 --es sira 3 --es sn 11050
  dene o_$s --es s $s --es kb 1.106 --es sira 0 --es sn 39130
  dene b_$s --es s $s --es kb 1.106 --es buyut 1.25 --es sira 3 --es sn 3590
done
adb shell settings put system font_scale 1.3
for s in 1 2; do dene f_$s --es s $s --es kb 1.106 --es sira 1 --es sn 582 --es uyari 1; done
adb shell settings put system font_scale 1.0
adb shell am force-stop $P
for w in WidgetKartpostal WidgetYarim; do
  adb shell am start -n $P/.WidgetDene --es sabitle $w >/dev/null 2>&1; sleep 5; dokun "Add to home"; sleep 3
done
adb shell input keyevent 3; sleep 4; snap a1; adb shell input swipe 900 1200 150 1200 300; sleep 2; snap a2
sleep 62; snap a3
adb logcat -d -b crash > ekranlar/cokme.txt; adb logcat -d | grep -i "YeniWidget\|Error inflating\|AppWidgetHostView" > ekranlar/gunluk.txt
