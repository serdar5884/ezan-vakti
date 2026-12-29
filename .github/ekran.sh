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
snap 01_ana; dump 01_ana

# Eski (604 sayfalık) kayıtlarla açılış: kaldığı yer, yer imi, hatim
kur() {
  adb shell am force-stop $P; sleep 2
  for f in ezan kuran hatim; do adb exec-out run-as $P cat shared_prefs/$f.xml > /tmp/$f.xml 2>/dev/null; done
  python3 - "$1" <<'PY'
import sys,re
def yaz(ad,kv):
    try: x=open(f'/tmp/{ad}.xml',encoding='utf-8').read()
    except Exception: x=''
    if '<map' not in x: x="<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n"
    x=x.replace('<map />','<map>\n</map>')
    for k in list(kv)+['sayfa_duzeni']:
        x=re.sub(r'\s*<int name="%s"[^>]*/>'%k,'',x); x=re.sub(r'\s*<string name="%s">.*?</string>'%k,'',x,flags=re.S)
    e=''.join(f'    <int name="{k}" value="{v}" />\n' if isinstance(v,int) else f'    <string name="{k}">{v}</string>\n' for k,v in kv.items())
    open(f'/tmp/{ad}.xml','w',encoding='utf-8').write(x.replace('</map>',e+'</map>'))
yaz('ezan',{'kaldigiSayfa':int(sys.argv[1])})
yaz('kuran',{'yerimleri':'591|86|3|1767000000000\n604|112|0|1767000000000'})
yaz('hatim',{'sayfalar':'1'*590+'0'*14})
PY
  for f in ezan kuran hatim; do adb push /tmp/$f.xml /data/local/tmp/$f.xml >/dev/null; adb shell chmod 644 /data/local/tmp/$f.xml; adb shell "run-as $P sh -c 'mkdir -p shared_prefs; cp /data/local/tmp/$f.xml shared_prefs/$f.xml'"; done
  adb shell am start -n $P/.MainActivity >/dev/null; sleep 8; gec
}
kur 591; snap 02_ana_591; dump 02_ana_591
git_ kuran; gec; snap 03_kuran; dump 03_kuran
dokun "devam et"; sleep 9; gec; sleep 2; snap 04_sayfa590; dump 04_sayfa590
adb shell input swipe 540 1700 540 700 500; sleep 2; snap 05_sayfa590_asagi; dump 05_sayfa590_asagi
kur 604; snap 06_ana_604; dump 06_ana_604
dokun "s. 604"; sleep 9; gec; sleep 2; snap 07_sayfa604; dump 07_sayfa604
for f in ezan kuran hatim; do adb exec-out run-as $P cat shared_prefs/$f.xml | grep -E "kaldigiSayfa|yerimleri|^604|^605|sayfa_duzeni|sayfalar" > ekranlar/kayit_$f.txt; done
adb logcat -d -b crash > ekranlar/cokme.txt
adb shell pidof $P > ekranlar/calisiyor.txt
true
