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
ez() { adb shell am start -n $P/.MainActivity --es ezt "$1" >/dev/null 2>&1; }
geri() { adb shell input keyevent 4; sleep 2; }
for a in 1 2 3 4 5 6; do curl -s -o /tmp/$a.mp3 https://everyayah.com/data/Ghamadi_40kbps/11400$a.mp3; echo "file /tmp/$a.mp3" >> /tmp/l.txt; done
ffmpeg -v error -y -f concat -safe 0 -i /tmp/l.txt -ar 16000 -ac 1 /tmp/nas.wav
for h in 50:kisik 25:normal; do   # ortalama -50 dB (ses tanıma mikrofonu) ve -25 dB
  ffmpeg -v error -y -i /tmp/nas.wav -af "volume=-$(( ${h%%:*} - 19 ))dB" -f s16le /tmp/${h##*:}.pcm
  adb push /tmp/${h##*:}.pcm /data/local/tmp/ >/dev/null; adb shell chmod 644 /data/local/tmp/${h##*:}.pcm
  adb shell run-as $P cp /data/local/tmp/${h##*:}.pcm files/${h##*:}.pcm
done
adb shell run-as $P ls -l files > ekranlar/dosyalar.txt 2>&1
adb logcat -c
ez hazirla; for i in $(seq 1 40); do adb logcat -d -s EZTEST | grep -q "model" && break; sleep 3; done
adb shell cmd media_session volume --stream 3 --set 15 > ekranlar/ses.txt 2>&1
adb shell cmd media_session volume --stream 2 --set 0 >> ekranlar/ses.txt 2>&1
adb shell dumpsys audio | grep -i -A3 "ringer mode\|STREAM_MUSIC" | head -40 >> ekranlar/ses.txt
guc() { echo "$(adb shell date +%H:%M:%S.%3N) $1" >> ekranlar/zaman.txt; }
olc() { adb shell dumpsys media.audio_flinger > ekranlar/flinger_$1.txt; }
ez gercek::kisik.pcm; sleep 25
dokun "Geç"; sleep 2; dokun "Geç"; sleep 1; snap 40_sonuc
ses() { for i in $(seq 1 $2); do adb shell input keyevent $1; done; sleep 1; }
ez cal:yeni:3; sleep 1; ses 24 15   # medya sesi en yüksek (volumeControlStream)
adb shell dumpsys media.audio_flinger | grep "Stream volumes" > ekranlar/duzey.txt
sleep 4
guc eski-1; ez cal:eski:3; sleep 4; olc 1
guc yeni-1; ez cal:yeni:3; sleep 4; olc 2
dokun "Okumamı dinle"; guc dugme-okumam; sleep 6; olc 3
ez hatalar; sleep 3; snap 41_hatalar
dokun "Kendi sesiniz"; guc dugme-kendi; sleep 4; olc 4; snap 42_kendi
dokun "Doğrusunu dinle"; guc dugme-dogru; sleep 9; olc 5
guc son; geri
ez cal:yeni:3; sleep 1; ses 25 18; adb shell dumpsys media.audio_flinger | grep "Stream volumes" >> ekranlar/duzey.txt; sleep 4
ez cal:yeni:3; sleep 1; snap 43_ses_kapali
adb logcat -d -s EZTEST > ekranlar/eztest.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
