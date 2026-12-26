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
snap 01_ana
adb shell appwidget grantbind --package $P --user 0 > ekranlar/grantbind.txt 2>&1
adb root >/dev/null 2>&1; sleep 3
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell cmd alarm set-timezone Europe/Istanbul; adb shell setprop persist.sys.timezone Europe/Istanbul
onizle() { # sayfa, ad
  adb shell am force-stop $P; adb shell am start -n $P/.WidgetOnizleme --ei s $1 >/dev/null 2>&1; sleep 9; snap $2; }
saat() { adb shell "date $1" >> ekranlar/tarih.txt 2>&1; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; }
saat 122616302026.00
for s in 0 1 2 3; do onizle $s 30_ikindi_$s; done
saat 122617162026.00
for s in 0 1 2 3; do onizle $s 31_az_$s; done
sleep 65; snap 31_az_3_bir_dk_sonra
saat 122620102026.00
for s in 0 1 2; do onizle $s 32_gece_$s; done
saat 122617402026.00
onizle 1 33_uyari_1; onizle 2 33_uyari_2
saat 122609302026.00
onizle 0 34_sabah_0; onizle 1 34_sabah_1
# Gerçek ana ekrana ekleme
saat 122616302026.00
adb shell am force-stop $P
for w in WidgetGokyuzu WidgetAksamGece WidgetMini; do
  adb shell am start -n $P/.WidgetOnizleme --es sabitle $w >/dev/null 2>&1; sleep 5; snap 40_ekle_$w
  dokun "Add to home"; sleep 3
done
adb shell am force-stop com.nothing 2>/dev/null; adb shell input keyevent 3; sleep 4; snap 41_anaekran; adb shell input swipe 900 1200 150 1200 300; sleep 2; snap 41_anaekran_b
sleep 62; snap 42_anaekran_sonra
adb shell am start -n $P/.MainActivity --es sayfa widget >/dev/null 2>&1; sleep 6; snap 43_liste
for i in 1 2 3 4 5; do adb shell input swipe 540 1900 540 500 700; sleep 2; snap 44_liste_$i; done
adb logcat -d -b crash > ekranlar/cokme.txt
adb logcat -d | grep -i "YeniWidget\|AppWidget\|RemoteViews" | tail -200 > ekranlar/widget_log.txt
