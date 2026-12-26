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

adb shell wm size 1080x2460; adb shell wm density 440
# Eski sürümü kullanan, hiç kaydırmamış kişi güncelliyor: görünümü değişmemeli
kurulum; gec; sleep 1; saat 122618002026.00; kapat
adb install -r EzanVakti.apk >> ekranlar/kurulum.txt 2>&1
ac; sleep 7; snap c01_guncelleyen; yaz "güncelleyen: [$(gorunum)]"
# Temiz kurulum
adb shell pm clear $P >/dev/null; kurulum; sleep 2; snap c02_temiz_tur; gec; sleep 2; snap c02_temiz; yaz "temiz: [$(gorunum)]"
kapat; ac; sleep 6; snap c02_temiz_acilis
saga 900; yaz "kaydırınca: [$(gorunum)]"; kapat; ac; sleep 6; snap c03_kaydirinca; yaz "yeniden: [$(gorunum)]"
ram() { dokun "Ramazan &"; sleep 4; snap $1; }
ram c10_ramazan; adb shell input swipe 540 1700 540 1200 400; sleep 1; snap c10_ramazan_kaydir; adb shell input swipe 540 900 540 1700 300; sleep 1
dokun "Ana sayfa"; sleep 2; snap c11_ev; yaz "ev düğmesi sonrası ramazan açık mı: $(var 'Hayırlı Ramazanlar' && echo evet || echo hayir)"
for t in "Sütlü Kahve" "Gece Siyahı" "Papatya"; do ayar "s|tema|$t" "b|temaSecildi|true"; ac; sleep 6; ram "c12_$(echo $t | tr -c 'A-Za-z\n' _)"; done
ayar "s|tema|Zeytin Bahçesi"; saat 122616302026.00; ac; sleep 6; ram c13_aksam
saat 122703302026.00; kapat; ac; sleep 6; ram c13_gece
adb shell settings put system font_scale 1.3; ayar "f|yaziOlcek|1.3"; ac; sleep 7; for i in 1 2; do var 'Ramazan &' || adb shell input swipe 540 1500 540 1000 300; done; ram c14_buyuk_yazi
adb shell wm size 720x1280; adb shell wm density 320; adb shell settings put system font_scale 1.0; ayar "f|yaziOlcek|1.0"; ac; sleep 8; adb shell input swipe 360 900 360 600 300; sleep 1; ram c15_kucuk
adb shell wm size 1600x2560; adb shell wm density 320; kapat; ac; sleep 8; ram c16_tablet
adb shell wm size 1080x2460; adb shell wm density 440; kapat; ac; sleep 7; ram c17; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 5; snap c17_yatay; adb shell settings put system user_rotation 0; sleep 3
adb shell cmd overlay list | grep -i cutout > ekranlar/centik.txt; adb shell cmd overlay enable-exclusive --category com.android.internal.display.cutout.emulation.tall; sleep 4; kapat; ac; sleep 7; ram c18_uzun_centik
adb logcat -d > /tmp/l.txt; grep -E "FotoVakit|HavaTest|FATAL" /tmp/l.txt | tail -40 > ekranlar/gunluk.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
