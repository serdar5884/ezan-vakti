#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r Eski.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell cmd appops set $P SCHEDULE_EXACT_ALARM allow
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
kurulum() {
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 12
for i in $(seq 1 30); do var "isn't responding" && { dokun "Wait"; sleep 2; }; var 'text="Başlayalım"' && break; sleep 3; done
dokun "Başlayalım"; sleep 3
for i in 1 2 3 4 5 6; do var "Bismillah" && break; dokun "Devam"; sleep 3; done
dokun "Bismillah"; sleep 8
}
export TZ=Europe/Istanbul
KAYIT=ekranlar/sonuc.txt
yaz() { echo "$@" >> $KAYIT; }
SP=/data/data/$P/shared_prefs
gorunum() { adb shell cat $SP/ezan.xml | grep -o 'name="anaGorunum">[^<]*'; }
ac() { adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
kapat() { adb shell am force-stop $P; sleep 1; }
sola() { adb shell input swipe 900 $1 250 $1 200; sleep 2; }
saga() { adb shell input swipe 200 $1 850 $1 200; sleep 2; }
ayar() { # sed ifadesi ile ezan.xml
  kapat; adb shell cat $SP/ezan.xml > /tmp/e.xml; python3 - "$@" <<'PY'
import sys,re
s=open('/tmp/e.xml',encoding='utf-8').read()
for a in sys.argv[1:]:
    tur,ad,deg=a.split('|')
    s=re.sub(r'\s*<(string|float|int|boolean|long) name="%s"[^>]*?(/>|>[^<]*</string>)'%re.escape(ad),'',s)
    yeni='<string name="%s">%s</string>'%(ad,deg) if tur=='s' else '<%s name="%s" value="%s" />'%({'f':'float','b':'boolean','i':'int'}[tur],ad,deg)
    s=s.replace('</map>',yeni+'\n</map>')
open('/tmp/e.xml','w',encoding='utf-8').write(s)
PY
  adb push /tmp/e.xml /data/local/tmp/e.xml >/dev/null; adb shell "cat /data/local/tmp/e.xml > $SP/ezan.xml"; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell cmd alarm set-timezone Europe/Istanbul
saat() { adb shell "date $1" >/dev/null 2>&1; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; }

# 0) Eski sürüm: önce görüntüleri
bolumler() { # önek
  git_ kuran; snap $1_kuran; adb shell am start -n $P/.MainActivity --es sayfa vakit >/dev/null 2>&1; sleep 3; kapat; ac; sleep 7
  dokun "Menü"; sleep 3; dokun "Ramazan"; sleep 4; snap $1_ramazan; adb shell input keyevent 4; sleep 1; }
kurulum; gec; sleep 2; snap 00_eski_ana
saat 122616302026.00
bolumler 01_once
# 1) Üstüne yeni sürüm: ilk açılışta hava ipucu bir kez
kapat; adb install -r EzanVakti.apk >> ekranlar/kurulum.txt 2>&1
ac; for i in 1 2 3 4 5 6 7 8; do sleep 2; snap 02_guncel_$i; done; dump 02
yaz "ipucu metni: $(grep -c 'Yarının ve diğer günlerin' ekranlar/02.xml)"
dokun "°"; sleep 3; snap 04_hava_sayfasi; yaz "tanitim: $(adb shell cat $SP/tanitim.xml | tr -d '\n')"
adb shell input keyevent 4; sleep 2; kapat; ac; sleep 7; bolumler 03_sonra
for t in "Sade Krem" "Gece Siyahı"; do ayar "s|tema|$t" "b|temaSecildi|true"; bolumler "03_$(echo $t | tr -c 'A-Za-z\n' _)"; done
ayar "s|tema|Zeytin Bahçesi"
ac; sleep 9; snap 05_ikinci_acilis; dump 05; yaz "ikinci açılışta ipucu: $(grep -c 'Yarının ve diğer' ekranlar/05.xml)"
sleep 6; dump 05
# Kaydırıcının ortası
Y=$(python3 - <<'PY'
import re
x=open('ekranlar/05.xml',encoding='utf-8').read()
m=re.search(r'class="android.widget.HorizontalScrollView"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print((int(m.group(2))+int(m.group(4)))//2 if m else 900)
PY
); yaz "Y=$Y"
snap 10_sayac
sola $Y; snap 11_zamanlar; yaz "1: $(gorunum)"; kapat; ac; sleep 6; snap 11_zamanlar_acilis
sola $Y; snap 12_minareler; yaz "2: $(gorunum)"; kapat; ac; sleep 6; snap 12_minareler_acilis; dump 12
sola $Y; snap 13_hilal; yaz "3: $(gorunum)"; kapat; ac; sleep 6; snap 13_hilal_acilis; dump 13
sola $Y; yaz "son sayfada sola: $(gorunum)"; snap 13_hilal_son
# Fotoğrafın üstünden dikey kaydırma sayfayı kaydırmalı, görünüm değişmemeli
adb shell input swipe 540 $((Y+150)) 540 $((Y-500)) 300; sleep 1; snap 14_dikey; yaz "dikey: $(gorunum)"
adb shell input swipe 540 700 540 1900 300; sleep 1
saga $Y; yaz "geri 2: $(gorunum)"; saga $Y; yaz "geri 1: $(gorunum)"; saga $Y; yaz "geri 0: $(gorunum)"; snap 15_sayac_geri; kapat; ac; sleep 6; snap 15_sayac_acilis
# Sekmelerle geçiş ve sürüklerken ara kare
dokun "Hilal ve cami"; sleep 2; snap 16_sekme_hilal; yaz "sekme: $(gorunum)"
dokun "Işıklı minareler"; sleep 2; snap 16_sekme_minare; yaz "sekme: $(gorunum)"
adb shell input swipe 900 $Y 300 $Y 2500 & sleep 1.6; snap 17_ara_kare; wait $!; sleep 1
dokun "Işıklı minareler"; sleep 2
# Başka gün
dokun "Pzt"; sleep 2; snap 18_baska_gun; yaz "başka gün: $(gorunum)"
# 1 saatten az, son 15 dk, gece
kapat; saat 122617162026.00; ac; sleep 6; snap 20_az_minare; sleep 2; snap 20_az_minare_b; dokun "Hilal ve cami"; sleep 2; snap 20_az_hilal
kapat; saat 122617402026.00; ac; sleep 6; snap 21_son15_hilal
# Vakit ekrandayken değişsin
kapat; saat 122617462026.30; ac; sleep 5; snap 22_vakit_once; for i in 1 2 3 4 5; do sleep 25; snap 22_vakit_$i; done
kapat; saat 122620102026.00; ac; sleep 6; snap 23_gece_hilal; dokun "Işıklı minareler"; sleep 2; snap 23_gece_minare
# Temalar
saat 122616302026.00
for t in "Sade Krem" "Kabul Kapısı" "Zümrüt Gece" "Gece Siyahı" "Papatya" "Fenerli Akşam"; do
  ayar "s|tema|$t" "b|temaSecildi|true"; ac; sleep 6; snap "30_tema_$(echo $t | tr -c 'A-Za-z\n' _)"; done
ayar "s|anaGorunum|sayac" "s|tema|Sade Krem"; ac; sleep 6; snap 31_sayac_krem
# Büyük yazı + küçük ekran
adb shell settings put system font_scale 1.3; ayar "f|yaziOlcek|1.3" "s|anaGorunum|hilal"; ac; sleep 7; snap 40_buyuk_yazi
adb shell wm size 720x1280; adb shell wm density 320; kapat; ac; sleep 8; snap 41_kucuk_buyuk
adb shell settings put system font_scale 1.0; ayar "f|yaziOlcek|1.0" "s|anaGorunum|minareler"; ac; sleep 8; snap 42_kucuk_normal
adb shell wm size reset; adb shell wm density reset
# Yatay ekran
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 4; snap 43_yatay; adb shell settings put system user_rotation 0; sleep 3
# İngilizce
kapat; adb shell cat $SP/ceviri.xml 2>/dev/null | head -5 >> $KAYIT
adb shell "echo '<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?><map><string name=\"dil\">en</string></map>' > $SP/ceviri.xml"; ac; sleep 7; snap 44_ingilizce
adb shell "echo '<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?><map><string name=\"dil\">tr</string></map>' > $SP/ceviri.xml"
# 5 dakika sonra dönüş: başka sayfadan ana sayfaya, kalınan görünümle
kapat; ac; sleep 6; dokun "Hilal ve cami"; sleep 2; adb shell am start -n $P/.MainActivity --es sayfa kuran >/dev/null; sleep 3; adb shell input keyevent 3; sleep 312; ac; sleep 1; snap 50_donus_1sn; sleep 4; snap 50_donus; yaz "dönüş: $(gorunum)"
# Sıfırdan kurulum: tur bitmeden hava ipucu çıkmaz; tur bitince çıkar, boş yere dokununca kapanır
kapat; adb shell pm clear $P >/dev/null; kurulum; snap 60_tur; sleep 4; snap 60_tur_b
yaz "tur sırasında hava kaydı: $(adb shell cat $SP/tanitim.xml 2>/dev/null | grep -c hava)"
gec; sleep 2; adb shell input swipe 540 700 540 1900 300; for i in 1 2 3 4 5; do sleep 2; snap 61_tur_sonrasi_$i; done
dokun "Günün zamanları"; sleep 2; snap 62_kapandi; yaz "tanitim: $(adb shell cat $SP/tanitim.xml | tr -d '\n')"
adb logcat -d > /tmp/l.txt; grep -E "FotoVakit|HavaTest|FATAL" /tmp/l.txt | tail -40 > ekranlar/gunluk.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
