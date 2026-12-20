#!/bin/bash
# Test: güncelleme sonrası Hayırla Geldiniz (birleştirme yok)
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb logcat -c
basla() { adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 15; }
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
dokun() {
  for k in 1 2 3 4; do
    rm -f /tmp/u.xml; adb shell uiautomator dump /sdcard/u.xml >> ekranlar/dump.txt 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
    [ -s /tmp/u.xml ] || { sleep 3; continue; }
    grep -q "isn't responding" /tmp/u.xml || break
    w=$(python3 -c "import re;x=open('/tmp/u.xml',encoding='utf-8').read();m=re.search(r'text=\"Wait\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x);print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else print('')")
    echo "ANR -> $w" >> ekranlar/dokunma.txt; [ -n "$w" ] && adb shell input tap $w; sleep 5
  done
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
  [ -z "$b" ] && b="$2"
  [ -n "$b" ] && adb shell input tap $b
}
basla
snap 00_yeni_kurulum
dokun "Başlayalım" "540 2230"; sleep 2; snap 00b; dokun "Devam" "540 2100"; sleep 2; snap 00c; dokun "Devam" "540 2100"; sleep 2
snap 01_kurulum_son
dokun "Bismillah" "540 2230"; sleep 5
snap 02_ana
# Aynı sürümle yeniden aç: karşılama çıkmamalı
adb shell am force-stop $P; sleep 2; basla; snap 03_ayni_surum_yeniden
# Eski sürümden güncellenmiş gibi: karsilamaSurum'u sil
adb shell am force-stop $P; sleep 2
adb shell "run-as $P sed -i '/karsilamaSurum/d' /data/data/$P/shared_prefs/ezan.xml" > ekranlar/runas.txt 2>&1
adb shell "run-as $P cat /data/data/$P/shared_prefs/ezan.xml" | grep -c karsilamaSurum >> ekranlar/runas.txt
basla; snap 04_guncelleme_sonrasi
dokun "Bismillah" "540 2230"; sleep 5; snap 05_bismillah_sonra
adb shell am force-stop $P; sleep 2; basla; snap 06_tekrar_acilis
adb shell "run-as $P ls -la shared_prefs" >> ekranlar/runas.txt 2>&1
adb logcat -d -b crash > ekranlar/cokme.txt
