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
snap 00a_acilis; dokun "Başlayalım"; sleep 2; snap 00b_kurulum
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 00_ana
ez() { adb shell am start -n $P/.MainActivity --es ezt "$1" >/dev/null 2>&1; sleep 8; }
geri() { adb shell input keyevent 4; sleep 2; }
git_ ezber; sleep 2; snap 01_ezber_ana
ez ezber:113; gec; dokun "Anladım"; sleep 3; adb shell input swipe 540 700 540 1700 300; sleep 2; snap 02_ezberden_oku; dump 02_ezberden_oku
dokun "Ayarlar"; sleep 2; snap 03_ayarlar; geri
dokun "Hafız düzeltsin"; dokun "Sonda göster"; sleep 2; snap 04_hata_secimi; geri
dokun "Tecvidsiz"; sleep 2; snap 05_kontrol; geri
dokun "A+"; dokun "A+"; sleep 1; snap 06_buyuk_yazi; dokun "A−"; dokun "A-"; dokun "A−"; dokun "A-"
ez bak:113; snap 07_bakarak_oku
ez dinle:113; snap 08_dinle_tekrar
ez ezber:2; snap 09_bakara_ezberden
adb shell input swipe 540 1500 540 700 400; sleep 2; snap 10_bakara_kaydirma
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
