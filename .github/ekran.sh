#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell cmd appops set $P SCHEDULE_EXACT_ALARM allow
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
adb shell settings put global hide_error_dialogs 1
var() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; grep -q "$1" /tmp/u.xml; }
for i in $(seq 1 30); do var "isn't responding" && { dokun "Wait"; sleep 2; }; var 'text="Başlayalım"' && break; sleep 3; done
dokun "Başlayalım"; sleep 3
for i in 1 2 3 4 5 6; do var "Bismillah" && break; dokun "Devam"; sleep 3; done
dokun "Bismillah"; sleep 8
gec; sleep 2
var 'Anasayfa' || { snap 00_kurulamadi; exit 1; }
snap 01_ana; dump 01_ana


export TZ=Europe/Istanbul
KAYIT=ekranlar/sonuc.txt
yaz() { echo "$@" >> $KAYIT; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell cmd alarm set-timezone Europe/Istanbul; sleep 3
yaz "tz: $(adb shell getprop persist.sys.timezone) $(adb shell date)"
# Uygulamanın son ses oynatıcı olayları ve bildirimleri
sesler() { adb shell dumpsys audio > /tmp/a.txt; grep -E "USAGE_NOTIFICATION_EVENT|usage=5|NOTIFICATION_EVENT" /tmp/a.txt | tail -6 >> $KAYIT; }
bild() { adb shell dumpsys notification --noredact > /tmp/n.txt; python3 - >> $KAYIT <<'PY'
import re
x=open('/tmp/n.txt',encoding='utf-8',errors='replace').read()
for m in re.finditer(r'NotificationRecord\(.*?pkg=com\.serdar\.ezanvakti.*?(?=NotificationRecord\(|\Z)',x,re.S):
    b=m.group(0)
    i=re.search(r' id=(\d+)',b); c=re.search(r'channel=(\S+)',b); f=re.search(r'flags=(\S+)',b); t=re.search(r'android\.title=(.*)',b)
    if i and i.group(1) in('20','99','50'): print('  BILDIRIM id',i.group(1),'kanal',c and c.group(1),'flags',f and f.group(1),'|',t and t.group(1).strip())
PY
}
servis() { adb shell dumpsys activity services $P | grep -c SesliUyariServisi; }
# Sıradaki hatırlatma alarmının 12 sn öncesine gider
hatirlatmaya() {
  adb shell dumpsys alarm > /tmp/al.txt
  z=$(python3 - <<'PY'
import re
x=open('/tmp/al.txt',encoding='utf-8',errors='replace').read()
a=[m for m in re.findall(r'tag=\*walarm\*:HATIRLAT\s*\n\s*type=\S+ origWhen=(\S+ \S+)',x)]
print(min(a)[:19] if a else '')
PY
)
  yaz "== $1: hatırlatma alarmı $z"
  [ -z "$z" ] && { grep -n -A3 HATIRLAT /tmp/al.txt | head -12 >> $KAYIT; return; }
  e=$(date -d "$z" +%s); adb shell date @$((e-12)) >/dev/null; yaz "saat: $(adb shell date)"
}
bitince() { yaz "ilk an:"; bild; yaz "servis: $(servis)"; sleep 6; yaz "sonra:"; bild; sesler; yaz "servis: $(servis)"; }

adb shell am start -n $P/.MainActivity >/dev/null 2>&1; sleep 2
# Ayar sayfası: menüden
dokun "Bildirimler ve alarm ayarları"; sleep 3; snap 02_panel; dump 02_panel
var 'Vakit bildirimleri' || { dokun "⚙ Ayarlar"; sleep 3; }
for i in 1 2 3 4; do var 'text="Vakit bildirimleri"' && break; adb shell input swipe 540 1700 540 900 400; sleep 1; done
dokun "Vakit bildirimleri"; sleep 4; snap 03_kapali; dump 03_kapali
yaz "== dinle (kapalıyken)"; adb logcat -c; dokun "Sesli uyarıyı dinle"; sleep 1; snap 04_dinle; bitince
# Aç: anahtara dokun
b=$(python3 - <<'PY'
import re
x=open('ekranlar/03_kapali.xml',encoding='utf-8').read()
m=re.search(r'class="android.widget.Switch"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)
PY
)
adb shell input tap $b; sleep 2; snap 05_acik_uyarili; dump 05
dokun "Kapalı"; sleep 1; dokun "5 dk önce"; sleep 2; snap 06_on_dk; dump 06
yaz "ayar: $(adb shell cat /data/data/$P/shared_prefs/ezan.xml | grep -oE 'name="(sesliUyari|once[0-5])"[^/]*' | tr '\n' ' ')"
dokun "Kapalı"; sleep 2; snap 06b_gunes
yaz "ayar: $(adb shell cat /data/data/$P/shared_prefs/ezan.xml | grep -oE 'name="(sesliUyari|once[0-5])"[^/]*' | tr '\n' ' ')"
adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
zil() { adb shell dumpsys audio | grep -A2 "Ringer mode" | tr '\n' ' ' >> $KAYIT; yaz ""; }
hatirlatmaya "normal zil"; sleep 13; bitince
adb shell cmd media_session volume --stream 2 --set 0 >> $KAYIT 2>&1; sleep 2; zil
hatirlatmaya "zil kısık (titreşim)"; sleep 13; bitince
adb shell am start -n $P/.MainActivity >/dev/null 2>&1; sleep 3; dokun "Sesli uyarıyı dinle"; sleep 1; snap 10_titresim_dinle
adb shell cmd media_session volume --stream 2 --set 5 >> $KAYIT 2>&1; sleep 2; zil
hatirlatmaya "zil açık"; sleep 13; bitince

adb shell appwidget grantbind --package $P --user 0 > ekranlar/grantbind.txt 2>&1
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell cmd alarm set-timezone Europe/Istanbul; adb shell setprop persist.sys.timezone Europe/Istanbul
onizle() { # sayfa, ad
  adb shell am force-stop $P; adb shell am start -n $P/.WidgetOnizleme --ei s $1 >/dev/null 2>&1; sleep 9; snap $2; }
saat() { adb shell "date $1" >> ekranlar/tarih.txt 2>&1; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; }
saat 122616302026.00
for s in 0 1 2 3; do onizle $s 30_ikindi_$s; done
saat 122617162026.00
for s in 0 1 2; do onizle $s 31_az_$s; done
saat 122620102026.00
onizle 0 32_gece_0; onizle 2 32_gece_2
saat 122616302026.00
adb shell am force-stop $P
for w in WidgetHilalCami WidgetMini WidgetKadran WidgetTakvim; do
  adb shell am force-stop $P; adb shell am start -n $P/.WidgetOnizleme --es sabitle $w >/dev/null 2>&1; sleep 6; snap 40_ekle_$w
  dokun "Add to home"; sleep 3
done
adb shell input keyevent 3; sleep 5; snap 41_anaekran
adb shell input swipe 900 1500 150 1500 300; sleep 3; snap 41_anaekran_b
sleep 62; snap 42_anaekran_b_sonra; adb shell input keyevent 3; sleep 2; snap 42_anaekran_sonra
adb shell am start -n $P/.MainActivity --es sayfa widget >/dev/null 2>&1; sleep 6; snap 43_liste
for i in 1 2 3 4 5 6 7 8 9; do adb shell input swipe 540 1900 540 400 500; sleep 1; done; sleep 2; snap 44_liste_son
adb shell dumpsys batterystats --reset >/dev/null 2>&1
adb logcat -d > /tmp/l.txt; grep -iE "SesliUyari|ForegroundService|MediaPlayer|ezanvakti.*(FATAL|Exception)" /tmp/l.txt | tail -60 > ekranlar/gunluk.txt; grep -iE "YeniWidget" /tmp/l.txt | tail -60 > ekranlar/widget_log.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
