#!/bin/bash
mkdir -p ekranlar
P=com.serdar.ezanvakti; K=ekranlar/sonuc.txt; SP=/data/data/$P/shared_prefs
NS='?ns=ezan-vakti-87e62-default-rtdb'
yaz() { echo "$(date +%T) $*" | tee -a $K; }
db() { curl -s -H "Authorization: Bearer owner" "http://127.0.0.1:9000/$1.json$NS"; }
snap() { adb exec-out screencap -p > ekranlar/$1.png; }
agac() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
var() { agac; grep -qi "$1" /tmp/u.xml; }
bekle() { for i in $(seq 1 12); do var "$1" && return 0; sleep 1; done; yaz "GÖRÜNMEDİ: $1"; return 1; }
# dokun METİN [kaçıncı, varsayılan ilk; -1 son]
dokun() {
  agac
  b=$(python3 - "$1" "${2:-0}" <<'PY'
import sys,re
k=lambda s:s.replace('İ','i').replace('I','i').replace('ı','i').lower()
t=k(sys.argv[1]);x=open('/tmp/u.xml',encoding='utf-8').read();l=[]
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n)
    if (tx and t in k(tx.group(1))) or (cd and t in k(cd.group(1))):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()); l.append(((a+c)//2,(b+d)//2))
i=int(sys.argv[2])
if l and (i<len(l)): print(*l[i])
PY
)
  yaz "dokun $1 -> $b"; [ -n "$b" ] && adb shell input tap $b; sleep 2
}
klavye() { adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent 4; sleep 1; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
adb install -r EzanVakti.apk > ekranlar/kurulum.txt 2>&1
for izin in POST_NOTIFICATIONS ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $P android.permission.$izin 2>/dev/null; done
adb emu geo fix 28.9784 41.0082 2>/dev/null
adb shell settings put global hide_error_dialogs 1
adb push .github/fb/foto.jpg /sdcard/DCIM/foto.jpg >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/foto.jpg >/dev/null
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 12
for i in $(seq 1 20); do var 'Başlayalım' && break; sleep 3; done
dokun "Başlayalım"; for i in 1 2 3 4 5 6; do var "Bismillah" && break; dokun "Devam"; done
dokun "Bismillah"; sleep 6
adb shell am force-stop $P
adb shell "echo '<?xml version=\"1.0\" encoding=\"utf-8\"?><map><string name=\"isim\">Ahmet</string></map>' > $SP/ortak_hatim.xml; chown \$(stat -c %u:%g $SP) $SP/ortak_hatim.xml; chmod 660 $SP/ortak_hatim.xml"
adb shell am start -n $P/.MainActivity --es sayfa hatim >/dev/null; sleep 6
bekle "Mahalle hatmi"; sleep 2; snap 01_katil
# Resimli yeni grup
dokun "Grup kur" -1; bekle "Grup resmi ekle"; snap 02_kur_bos
dokun "Grup resmi ekle"; sleep 5; snap 03_secici; cp /tmp/u.xml ekranlar/secici.xml
agac; cp /tmp/u.xml ekranlar/secici.xml
dokun "Photo taken" ; sleep 2; var "Kullan" || { dokun "Media grid" ; }
var "Kullan" || { adb shell input tap 180 1300; sleep 3; }
var "Kullan" || { adb shell input tap 180 900; sleep 3; }
bekle "Kullan"; snap 04_yerlestir
adb shell input swipe 540 1100 540 1300 400; sleep 1; snap 05_kaydirildi
dokun "Kullan" -1; bekle "Resmi değiştir"; snap 06_kur_resimli
dokun "Örn. Annem"; adb shell input text "Bozkurt%sailesi%shatmi"; sleep 1; klavye; snap 07_kur_dolu
dokun "Oluştur" -1; sleep 4; bekle "cüz okundu"; sleep 2; snap 08_grup
KOD=$(db halkalar | python3 -c "import json,sys;d=json.load(sys.stdin);print([k for k in d if not k.startswith('GRP')][0])")
yaz "yeni grup kod: $KOD, resim surumu: $(db halkalar/$KOD/resim), acik: $(db acik/$KOD | cut -c1-200)"
db resimler/$KOD > ekranlar/resim1.json; yaz "resim harf sayisi $(wc -c < ekranlar/resim1.json)"
dokun "Grup resmi"; sleep 1; snap 09_buyuk; dokun "Kapat" -1
adb shell input keyevent 4; sleep 5; snap 10_gruplarim
# Resimsiz grup + ayarlardan sonradan ekleme
dokun "Grup kur" -1; bekle "Grup resmi ekle"; dokun "Örn. Annem"; adb shell input text "Eski%sgrup"; sleep 1; klavye
dokun "Oluştur" -1; sleep 4; bekle "cüz okundu"; snap 11_resimsiz
KOD2=$(db halkalar | python3 -c "import json,sys;d=json.load(sys.stdin);print([k for k in d if d[k].get('ad')=='Eski grup'][0])"); yaz "eski grup $KOD2 resim: $(db halkalar/$KOD2/resim)"
ayarlar() { for i in 1 2 3 4 5 6 7; do var 'text="⚙ Ayarlar"' && break; adb shell input swipe 540 1800 540 900 400; sleep 1; done; dokun "⚙ Ayarlar"; }
sec() { sleep 4; dokun "Photo taken"; sleep 2; var "Kullan" || { adb shell input tap 180 1300; sleep 3; }; bekle "Kullan"; dokun "Kullan" -1; }
ayarlar; bekle "Grup resmi ekle"; snap 12_ayar_resimsiz
dokun "Grup resmi ekle"; sec; snap 13_ayar_resimli
dokun "Kaydet" -1; sleep 5; snap 14_eski_resimli
yaz "ayardan ekleme: $(db halkalar/$KOD2/resim) harf $(db resimler/$KOD2 | wc -c) acik $(db acik/$KOD2/resim)"
adb shell input keyevent 4; sleep 5; snap 15_gruplarim2
# Yeniden açılış: önbellekten gelsin (sunucuda resim silinmiş olsa da)
ls_() { adb shell ls -l /data/data/$P/cache/grup_resim; }; ls_ >> $K
# Kaldırma
dokun "Eski grup"; sleep 4; ayarlar; bekle "Resmi kaldır"; dokun "Resmi kaldır"; snap 16_kaldirildi_pencere; dokun "Kaydet" -1; sleep 4; snap 17_kaldirildi
yaz "kaldirma: surum $(db halkalar/$KOD2/resim) resim $(db resimler/$KOD2) acik $(db acik/$KOD2/resim)"
# Gruba katıl listesinde resimler (yeni açılış)
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity --es sayfa hatim >/dev/null; sleep 6; dokun "Gruba katıl"; sleep 5; snap 18_katil_liste
# Kurallar henüz değişmemişken: grup yine kurulmalı, resim için uyarı
curl -s -X PUT -H "Authorization: Bearer owner" --data-binary @/tmp/fb/eski-kural.json "http://127.0.0.1:9000/.settings/rules.json$NS" >> $K; echo >> $K
dokun "Grup kur" -1; bekle "Grup resmi ekle"; dokun "Grup resmi ekle"; sec; dokun "Örn. Annem"; adb shell input text "Kuralsiz"; sleep 1; klavye
adb shell screenrecord --time-limit 9 /sdcard/k.mp4 & 
dokun "Oluştur" -1; for i in 1 2 3 4; do snap 19_kuralsiz_$i; done; wait; adb pull /sdcard/k.mp4 /tmp/k.mp4 >/dev/null
yaz "eski kural: $(db halkalar | python3 -c "import json,sys;d=json.load(sys.stdin);print([(k,d[k].get('resim')) for k in d if d[k].get('ad')=='Kuralsiz'])")"
curl -s -X PUT -H "Authorization: Bearer owner" --data-binary @/tmp/fb/kural.json "http://127.0.0.1:9000/.settings/rules.json$NS" >> $K; echo >> $K
# Grubu silince resmi de gitsin
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity --es sayfa hatim >/dev/null; sleep 6; dokun "Bozkurt"; sleep 4
for i in 1 2 3 4 5 6 7 8; do var 'Halkayı sil' && break; adb shell input swipe 540 1800 540 900 400; sleep 1; done
dokun "Halkayı sil"; dokun "Sil" -1; sleep 4; yaz "silme: grup $(db halkalar/$KOD) resim $(db resimler/$KOD) acik $(db acik/$KOD)"; snap 20_silindi
adb logcat -d -b crash > ekranlar/cokme.txt; adb logcat -d | grep -i "ezanvakti" | grep -i " E " | tail -30 > ekranlar/hata.txt
yaz "calisiyor: $(adb shell pidof $P)"; cp /tmp/fb/log.txt ekranlar/fb-log.txt
true
