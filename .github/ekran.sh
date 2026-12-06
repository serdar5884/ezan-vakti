#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti
adb shell getprop ro.product.cpu.abilist > ekranlar/abi.txt
{ adb install -r EzanVakti.apk; adb shell pm list packages | grep serdar; } > ekranlar/kurulum.txt 2>&1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > ekranlar/baslat.txt 2>&1
sleep 12
adb exec-out screencap -p > ekranlar/1_acilis.png
adb logcat -d | grep -E "AndroidRuntime|ezanvakti|FATAL" | tail -60 > ekranlar/hatalar.txt
