#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 10
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
snap 1_acilis
adb shell input tap 540 2090; sleep 2; snap 2_adim
adb shell input tap 540 2090; sleep 2; snap 3_adim
adb shell input tap 540 2090; sleep 2; snap 4_adim
adb shell input tap 540 2090; sleep 3; snap 5_adim
adb logcat -d | grep -E "FATAL|AndroidRuntime: Process|ezanvakti" | tail -40 > ekranlar/hatalar.txt
