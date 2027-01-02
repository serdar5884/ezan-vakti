#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb root; sleep 3; adb wait-for-device
adb shell settings put global hide_error_dialogs 1
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.timezone Europe/Istanbul
adb shell "TZ=UTC date 010213102027.00"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null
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
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1210 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
kapat() { for j in 1 2 3; do dokun "Close app"; tail -1 ekranlar/dokunma.txt | grep -q "> $" && break; sleep 3; done; }
kapat; sleep 3; kapat
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
ez() { [ "$(adb shell dumpsys window | grep -c "Application Not Responding")" -gt 0 ] && kapat; adb shell am start -n $P/.MainActivity --es ezt "$1" >/dev/null 2>&1; sleep ${2:-5}; }
kay() { adb shell input swipe 540 1700 540 ${1:-900} 500; sleep 2; }
kapat; snap 01_ana; kay 700; snap 02_ana_alt; kay 700; snap 02_ana_alt2
for t in 0 1 2 3 4 5 Fenerli Zümrüt Papatya Bugenvil; do ez tema:$t 4; snap t_$t; done
ez tema:Zeytin 4
git_ kuran; snap 03_kuran
ez oku:3 9; dump 04; snap 04_mushaf; ez oku:50 7; snap 04b_mushaf
git_ ezber; snap 05_ezber
ez ezber:113 8; dokun "Anladım"; sleep 2; snap 06_ezberden; dump 06_ezberden
ez bak:113 8; snap 06b_bak; ez dinle:67 8; snap 06c_dinle
for n in 0 1 2 3; do ez ogren:$n 5; snap 07_ogren_$n; done
ez git:WIDGET_EKLE 5; snap 08_widget; kay; snap 08b_widget
ez git:CAMILER 15; snap 09_cami; dump 09_cami
git_ kible; snap 10_kible
git_ zikir; for i in 1 2 3 4 5 6 7; do adb shell input tap 540 1480; sleep 0.5; done; snap 11_zikir
git_ takvim; snap 12_takvim
git_ kutuphane; snap 13_kutuphane
git_ dualar; snap 14_dualar
ez git:TAKIP 4; snap 15_takip
ez git:HUTBE 9; snap 16_hutbe
ez git:IMSAKIYE 4; snap 17_imsakiye
ez git:TEBRIK 5; snap 18_tebrik
ez git:ESMA 4; snap 19_esma
ez git:NAMAZ 4; snap 20_namaz
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
