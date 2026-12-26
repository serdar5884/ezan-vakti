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

git_ x; adb shell am start -n $P/.MainActivity >/dev/null 2>&1; sleep 2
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
adb shell cmd appops set $P SCHEDULE_EXACT_ALARM allow; sleep 1; dokun "10 dk önce"; for i in 1 2 3 4 5 6 7 8 9; do sleep 1; var '"10 dk önce' && break; dokun "önce  "; done
yaz "ayar: $(adb shell cat /data/data/$P/shared_prefs/ezan.xml | grep -oE 'name="(sesliUyari|once[0-5])"[^/]*' | tr '\n' ' ')"
adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
# 1) Ekran kapalı, uygulama arka planda: sesli
adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell input keyevent KEYCODE_SLEEP; sleep 2
hatirlatmaya "ekran kapalı"; sleep 13; bitince; adb shell input keyevent KEYCODE_WAKEUP; sleep 2; snap 07_kilit
adb shell wm dismiss-keyguard; sleep 2
# 2) Ekran açık: sesli, üstten bildirim
hatirlatmaya "ekran açık"; sleep 13; snap 08_ust_bildirim; bitince; adb shell cmd statusbar expand-notifications; sleep 2; snap 09_golge; adb shell cmd statusbar collapse
# 3) Rahatsız Etmeyin: konuşmaz, normal bildirim
adb shell cmd notification set_dnd priority; hatirlatmaya "rahatsız etmeyin"; sleep 13; bitince; adb shell cmd notification set_dnd off
# 4) Zil 0 / titreşim
adb shell cmd audio set-ringer-mode VIBRATE >> $KAYIT 2>&1; adb shell dumpsys audio | grep -iE "ringer mode" -A3 | head -6 >> $KAYIT
hatirlatmaya "titreşim"; sleep 13; bitince
adb shell cmd audio set-ringer-mode NORMAL >> $KAYIT 2>&1
# 5) Uygulama süreci öldürülmüş: sesli
adb shell am kill $P; sleep 2; yaz "pid: $(adb shell pidof $P)"; hatirlatmaya "süreç kapalı"; sleep 13; bitince
adb logcat -d > /tmp/l.txt; grep -iE "SesliUyari|ForegroundService|MediaPlayer|ezanvakti.*(FATAL|Exception)" /tmp/l.txt | tail -60 > ekranlar/gunluk.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
