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

ac() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $P/.MainActivity >/dev/null 2>&1; }
ev() { adb shell input keyevent KEYCODE_HOME; }
video() { adb shell screenrecord --bit-rate 8000000 --time-limit 20 /sdcard/$1.mp4 & sleep 2; }
al() { wait %+; adb pull /sdcard/$1.mp4 ekranlar/$1.mp4 >/dev/null 2>&1; }
for a in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $a 1; done
# 1) Kapatılıp simgeden açılış
adb shell am force-stop $P; sleep 2; video v1; ac; al v1; sleep 3; snap t1_sonra
# 2) Kur'an sayfası, kısa çıkış: aynı sayfa kalmalı
git_ kuran; snap t2_once; ev; sleep 6; ac; sleep 1; snap t2_kisa
# 3) Uzun çıkış: karşılama + ana sayfa
ev; sleep 26; video v3; ac; al v3; snap t3_sonra
# 4) Kategorisiz (widget) açılış: karşılamasız ana sayfa
git_ kuran; ev; sleep 26; adb shell am start -n $P/.MainActivity >/dev/null; sleep 0.8; snap t4_hemen; sleep 3; snap t4_sonra
# 5) Bildirim/hedefli açılış: karşılamasız hedef sayfa
git_ kuran; ev; sleep 26; adb shell am start -n $P/.MainActivity --es sayfa hatim >/dev/null; sleep 0.8; snap t5_hemen; sleep 3; snap t5_sonra
# 5b) Soğuk davet bağlantısı
adb shell am force-stop $P; sleep 2; adb shell am start -a android.intent.action.VIEW -d "ezanvakti://hatim?kod=AAAAAA" $P >/dev/null; sleep 6; snap t5b_davet
# 6) Ekran kapanıp açılınca sayfa kalmalı
git_ kuran; adb shell input keyevent KEYCODE_SLEEP; sleep 26; adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 3; snap t6_kilit
# 7) Açık menü penceresi varken uzun çıkış
git_ kuran; adb shell input keyevent 4; sleep 3; dokun "Menü"; sleep 2; snap t7_once; ev; sleep 26; video v7; ac; al v7; snap t7_sonra
# 8) Süreç arka planda öldürülünce (kayıtlı durumla dönüş)
git_ kuran; ev; sleep 3; adb shell am kill $P; sleep 2; adb shell pidof $P > ekranlar/t8_pid.txt; video v8; ac; al v8; snap t8_sonra
# 9) Kısa ekran
adb shell wm size 1080x1920; sleep 3; adb shell am force-stop $P; sleep 1; for v in a; do video v9; ac; al v9; done; snap t9_sonra; adb shell wm size reset
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
