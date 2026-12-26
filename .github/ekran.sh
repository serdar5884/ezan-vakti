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

kurulum; gec; sleep 1; saat 122616302026.00; kapat
adb install -r EzanVakti.apk >> ekranlar/kurulum.txt 2>&1
ac; for i in 1 2 3 4 5 6 7 8 9; do sleep 1; snap b01_guncel_$i; done
adb shell input tap 60 1290; sleep 1; dump b02
Y=800
for a in zamanlar minareler hilal; do sola $Y; snap b03_$a; yaz "$a: $(gorunum)"; kapat; ac; sleep 6; snap b03_${a}_acilis; done
saga $Y; yaz "geri: $(gorunum)"
dokun "Ana ekran sayacı ekle"; sleep 4; snap b04_widget_sayfasi; adb shell input keyevent 4; sleep 3; snap b04_geri; yaz "widget sayfasından dönüş: $(gorunum)"
dokun "Ayarlar"; sleep 4; snap b05_ayarlar
for i in 1 2 3 4 5; do dump b05; grep -q 'text="ANA EKRAN SAYACI"' ekranlar/b05.xml && break; adb shell input swipe 540 1700 540 900 400; sleep 1; done
adb shell input swipe 540 1700 540 1100 400; sleep 2; snap b06_sayac_bolumu; dokun "Tüm widget"; sleep 3; snap b06_acik
dokun "Dil / Language" ; sleep 1
dokun "Hilal ve cami"; sleep 4; snap b07_ekle; dokun "Add to home"; sleep 4; adb shell input keyevent 3; sleep 4; snap b07_anaekran
kapat; ac; sleep 6; dokun "Ramazan &"; sleep 4; snap b08_ramazan; adb shell input keyevent 4; sleep 1; git_ kuran; snap b08_kuran
ayar "s|tema|Gece Siyahı" "b|temaSecildi|true" "s|anaGorunum|hilal"; ac; sleep 6; snap b09_koyu; dokun "Ayarlar"; sleep 4; snap b09_koyu_ayar
kapat; adb shell "echo '<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?><map><string name=\"dil\">en</string></map>' > $SP/ceviri.xml"; ac; sleep 7; snap b10_ingilizce
adb logcat -d > /tmp/l.txt; grep -E "FotoVakit|HavaTest|FATAL" /tmp/l.txt | tail -40 > ekranlar/gunluk.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
