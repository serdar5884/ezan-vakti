#!/bin/bash
mkdir -p ekranlar
cp .github/fb/test.mjs /tmp/fb/test.mjs
export HATIM_HTML=$GITHUB_WORKSPACE/docs/hatim.html CIKTI=$GITHUB_WORKSPACE/ekranlar APK=$GITHUB_WORKSPACE/EzanVakti.apk
(cd /tmp/fb && timeout 1100 node test.mjs) 2>&1 | tee ekranlar/sonuc.txt
adb logcat -d -b crash > ekranlar/cokme.txt; cp /tmp/fb/log.txt ekranlar/fb-log.txt
true
