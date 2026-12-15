#!/bin/bash
set -u
L=sonuc.txt; : > $L
DB=https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app
API=AIzaSyCSY3GDXeBz6gWuQu3hd1Nc77hh5ShCF8w
anon() { curl -s -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API" -H 'Content-Type: application/json' -d '{"returnSecureToken":true}'; }
ist() { set +u; local c; c=$(curl -s -o /tmp/cevap -w '%{http_code}' -X "$2" "$DB/$3.json?auth=$1" -H 'Content-Type: application/json' ${4:+-d "$4"}); echo "$c $5 | $2 $3" >> $L; }
J=$(anon); A=$(echo "$J" | jq -r .idToken); UA=$(echo "$J" | jq -r .localId); [ "$A" = null ] && { echo "anon hata: $J" >> $L; cat $L; exit 0; }
J=$(anon); B=$(echo "$J" | jq -r .idToken)
KOD=TST$(python3 -c "import random;print(''.join(random.choice('ABCDEFGHJKLMNPRSTUVYZ23456789') for _ in range(3)))")
echo "KOD $KOD" >> $L
NOW=$(($(date +%s)*1000)); GUN=86400000
ist "$A" PUT halkalar/$KOD/yonetici "\"$UA\"" "beklenen 200"
ist "$A" PUT halkalar/$KOD/ad '"Kural denemesi"' "beklenen 200"
ist "$A" PUT halkalar/$KOD/tur '"davet"' "beklenen 200"
ist "$A" PUT halkalar/$KOD/hatim 0 "beklenen 200"
ist "$A" PUT halkalar/$KOD/kisiBasi 5 "beklenen 200 (yeni sınır 5)"
ist "$A" PUT halkalar/$KOD/sure 7 "beklenen 200 (yönetici süre)"
ist "$A" PUT halkalar/$KOD/baslangic $NOW "beklenen 200"
ist "$A" PUT halkalar/$KOD/bitis $((NOW+7*GUN)) "beklenen 200"
ist "$A" PUT halkalar/$KOD/sure 400 "beklenen 400 (365 üstü)"
ist "$B" PUT halkalar/$KOD/sure 1 "beklenen 401 (yönetici değil)"
ist "$B" PUT halkalar/$KOD/bitis 1 "beklenen 401 (yönetici değil)"
ist "$B" PUT halkalar/$KOD/ad '"X"' "beklenen 401 (yönetici değil)"
echo "okunan: $(curl -s "$DB/halkalar/$KOD.json" | jq -c '{ad,tur,kisiBasi,sure,baslangic,bitis}')" >> $L
for f in sure baslangic bitis kisiBasi hatim tur ad yonetici; do ist "$A" DELETE halkalar/$KOD/$f "" "silme"; done
echo "silindikten sonra: $(curl -s "$DB/halkalar/$KOD.json")" >> $L
cat $L
