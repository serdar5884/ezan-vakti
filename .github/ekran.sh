#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb shell settings put global hide_error_dialogs 1
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 12
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/$1.xml >/dev/null 2>&1; }
# Metni içeren ilk öğeye dokun
anr() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  if grep -q "isn't responding" /tmp/u.xml; then
    w=$(python3 -c "import re;x=open('/tmp/u.xml',encoding='utf-8').read();m=re.search(r'text=\"Wait\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',x);print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else None")
    echo "ANR -> $w" >> ekranlar/dokunma.txt; [ -n "$w" ] && [ "$w" != "None" ] && adb shell input tap $w; sleep 2
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  fi
}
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
dokun "Wait"; sleep 2; dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 01_ana; dump 01_ana
# Metni içeren öğenin satırında sola kaydır
kaydir() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  y=$(python3 - "$1" <<'PY'
import sys,re
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0); tx=re.search(r' text="([^"]*)"',n)
    if tx and t in tx.group(1):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()); print((b+d)//2);break
PY
)
  echo "kaydir $1 -> $y" >> ekranlar/dokunma.txt
  [ -n "$y" ] && adb shell input swipe 1000 $y 100 $y 400
}
asagi() { adb shell input swipe 540 1800 540 700 500; sleep 2; }
git_ kutuphane; snap 10_kutuphane
dokun "Serhendî Hatme Duası"; sleep 4; snap 11_eser; dump 11_eser
dokun "Silsile"; sleep 3; snap 14_silsile; dump 14_silsile
asagi; asagi; snap 15_silsile_asagi
dokun "Wait"; sleep 1; git_ ezber; sleep 2; dokun "Wait"; sleep 1; snap 20_ezber; dump 20_ezber
for i in 1 2 3 4 5 6 7 8; do adb shell input swipe 1000 1340 100 1340 300; sleep 1; done
snap 21_serit
dokun "Serhendî Hatme"; sleep 4; snap 22_hatme_ezber; dump 22_hatme_ezber
dokun "Silsile"; sleep 3; snap 25_silsile; dokun "Sadece Türkçe"; sleep 3; snap 26_turkce; dokun "Sadece Arapça"; sleep 3; snap 27_arapca; dokun "Arapça ve meal"; sleep 3; snap 28_arapca_meal; dokun "Hepsi"; sleep 2; dokun "Tamamı"; sleep 3; snap 29_tamami; asagi; asagi; snap 30_tamami_asagi
asagi; snap 23_hatme_ezber_asagi
adb shell input swipe 540 700 540 1800 500; sleep 2
dokun "Ezberden Oku"; sleep 3; snap 24_ezberden
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
