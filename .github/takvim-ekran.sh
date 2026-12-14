#!/bin/bash
# Takvim önizleme ekranları (yalnız takvim-yeni dalı)
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION 2>/dev/null
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 15
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
snap 0_acilis
for i in 1 2 3 4 5; do adb shell input tap 540 2090; sleep 2; done
snap 1_karsilama_sonrasi
adb shell input keyevent 4; sleep 2
adb shell am start -n $P/.MainActivity --es ac takvim > /dev/null 2>&1; sleep 5
snap 2_takvim_ust
adb shell input swipe 540 1800 540 700 600; sleep 2
snap 3_takvim_orta
adb shell input swipe 540 1800 540 700 600; sleep 2
snap 4_takvim_alt
adb shell am start -n $P/.MainActivity --es ac takvim_ay > /dev/null 2>&1; sleep 5
snap 5_takvim_aylik
adb logcat -d -b crash > ekranlar/cokme.txt 2>&1
adb logcat -d | grep -E "FATAL|AndroidRuntime|ezanvakti|DEBUG" | tail -120 > ekranlar/hatalar.txt
