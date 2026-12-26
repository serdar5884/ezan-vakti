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
dokun "Başlayalım"; sleep 2
dokun "Devam"; sleep 2
dokun "Devam"; sleep 2
dokun "Bismillah"; sleep 6
gec; sleep 2
ez() { adb shell am start -n $P/.MainActivity --es ezt "$1" >/dev/null 2>&1; }
geri() { adb shell input keyevent 4; sleep 2; }
adb logcat -c
ez hazirla; for i in $(seq 1 40); do adb logcat -d -s EZTEST | grep -q "model" && break; sleep 3; done
ez "gizli:Üç_Aylar"; sleep 4.2; snap 01_kontrol; sleep 5; snap 02_sonuc; dump 02_sonuc
adb shell input swipe 540 1900 540 700 400; sleep 1; snap 03_sonuc_alt
dokun "Hataları gör"; sleep 2; snap 04_hatalar; dump 04_hatalar
adb shell input swipe 540 1800 540 700 600; sleep 1; snap 05_hatalar2
adb shell input swipe 540 1800 540 500 600; sleep 1; snap 06_hatalar3
adb shell input swipe 540 700 540 2000 200; adb shell input swipe 540 700 540 2000 200; sleep 1
dokun "Doğru okudum"; sleep 2; snap 07_dogru_okudum
dokun "Atlanan"; sleep 2; snap 08_filtre
geri; snap 09_geri_sonuc
adb shell input swipe 540 1900 540 700 400; sleep 1
dokun "Hataları tekrarla"; sleep 4; snap 10_tekrar
ez "yarim:Üç_Aylar"; sleep 9; snap 11_yarim; dokun "Bitir ve sonucu"; sleep 5; snap 12_yarim_sonuc
geri; snap 13_kapat
ez "hatasiz:Zeytin_Bahçesi"; sleep 9; snap 14_hatasiz
ez "gizli:Zümrüt_Gece"; sleep 4; snap 15_koyu_kontrol; sleep 5; snap 16_koyu_sonuc
dokun "Hataları gör"; sleep 2; snap 17_koyu_hatalar
ez "bakarak:Sütlü_Kahve"; sleep 9; snap 18_bakarak
ez "dua:Üç_Aylar"; sleep 2; snap 19_dua_kontrol; sleep 4; snap 20_dua_sonuc; dokun "Hataları gör"; sleep 2; snap 21_dua_hatalar
dokun "Bu bölümü tekrarla"; sleep 2; snap 22_dua_tekrar
ez "duatam:Üç_Aylar"; sleep 5.5; snap 23_dua_hatasiz
adb logcat -d -s EZTEST > ekranlar/eztest.txt
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
