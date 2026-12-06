#!/bin/bash
mkdir -p ekranlar
adb install -r EzanVakti.apk
adb shell pm grant com.serdar.ezanvakti android.permission.POST_NOTIFICATIONS || true
adb shell monkey -p com.serdar.ezanvakti -c android.intent.category.LAUNCHER 1
sleep 10
adb exec-out screencap -p > ekranlar/1_acilis.png
adb logcat -d -s AndroidRuntime:E > ekranlar/hatalar.txt
