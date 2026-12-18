#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION 2>/dev/null
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION 2>/dev/null
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 12
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
adb shell wm size > ekranlar/boyut.txt
snap 1_acilis
adb shell input tap 540 2200; sleep 2; snap 2_adim
adb shell input tap 540 2200; sleep 2; snap 3_adim
adb shell input tap 540 2200; sleep 3; snap 4_adim
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ekranlar/ui.xml >/dev/null 2>&1
adb logcat -d -b crash > ekranlar/cokme.txt
adb logcat -d | grep -E "FATAL|DEBUG|AndroidRuntime|ezanvakti" | tail -120 > ekranlar/hatalar.txt
adb shell pidof $P > ekranlar/calisiyor.txt
