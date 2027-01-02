#!/bin/bash
mkdir -p ekranlar
adb wait-for-device; sleep 20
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
for j in 1 2 3; do dokun "Close app"; sleep 2; done
snap 00_hosgeldin
dokun "Başlayalım"; sleep 3; snap 01_konum
adb shell input swipe 540 1700 540 700 400; sleep 2; snap 01b_konum_asagi
dokun "Devam Et"; sleep 3; snap 02_bildirim
adb shell input swipe 540 1700 540 700 400; sleep 2; snap 02b_bildirim_asagi
dokun "Devam Et"; sleep 3; snap 03_tema
adb shell input swipe 900 1250 200 1250 400; sleep 2; snap 03b_tema_kaydir
adb shell input tap 540 1250; sleep 3; snap 03c_tema_secildi
dokun "Büyüt"; sleep 8; adb wait-for-device; dokun "Close app"; sleep 2; snap 03d_yazi_buyuk
dokun "Devam Et"; sleep 3; snap 04_gorunum
adb shell input swipe 100 1000 950 1000 400; sleep 3; snap 04b_gorunum
adb shell input swipe 100 1000 950 1000 400; sleep 3; snap 04c_gorunum
adb shell input swipe 950 1000 100 1000 400; sleep 2; adb shell input swipe 950 1000 100 1000 400; sleep 2; adb shell input swipe 950 1000 100 1000 400; sleep 3; snap 04d_gorunum
dokun "Devam Et"; sleep 3; snap 05_son
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 06_ana
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
exit 0
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
snap 01_ana; dump 01_ana
# Keşfet şeridinde Namaz Rehberi'ni bul
for i in 1 2 3 4; do
  adb shell input swipe 1000 1500 150 1500 500; sleep 1
  dump x; grep -q 'text="Namaz Rehberi"' ekranlar/x.xml && break
done
dokun "Namaz Rehberi"; sleep 3; snap 03_namaz; dump 03_namaz
dokun "Sabah"; sleep 3; snap 03b_sabah; dump 03b_sabah
adb shell input swipe 540 1800 540 900 400; sleep 2; snap 03c_sabah_asagi
git_ kuran; snap 04_kuran
dokun "Bakara"; sleep 5; gec; sleep 2; snap 05_mushaf
git_ kible; snap 06_kible
git_ zikir; adb shell input tap 540 1650; sleep 1; adb shell input tap 540 1650; sleep 1; adb shell input tap 540 1650; sleep 1; snap 07_zikir
git_ hatim; snap 08_hatim
git_ dualar; snap 09_dualar
git_ kutuphane; snap 10_kutuphane
git_ takvim; snap 11_takvim
# Tanıtım videosu: kısa gezinti kaydı
adb shell screenrecord --bit-rate 10000000 --time-limit 75 /sdcard/tanitim.mp4 &
REC=$!
sleep 2
git_ kuran; sleep 1; adb shell input keyevent 4; sleep 1
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3
adb shell input swipe 540 1700 540 1000 600; sleep 2; adb shell input swipe 540 1000 540 1700 600; sleep 2
git_ kuran; sleep 2; dokun "Bakara"; sleep 4; adb shell input swipe 900 1200 150 1200 500; sleep 3
git_ kible; sleep 4
git_ zikir; for i in 1 2 3 4 5 6; do adb shell input tap 540 1650; sleep 0.6; done; sleep 1
for i in 1 2 3; do adb shell input swipe 1000 1500 150 1500 500; sleep 0.5; done
git_ hatim; sleep 3
git_ takvim; sleep 3; adb shell input swipe 540 1800 540 900 600; sleep 3
git_ kutuphane; sleep 3
git_ dualar; sleep 4
wait $REC
adb pull /sdcard/tanitim.mp4 ekranlar/tanitim.mp4 >/dev/null 2>&1
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
