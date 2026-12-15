set +e
DB=https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app
: > sonuc.txt
for k in UNE9KK T6U72N N4D5C9; do
  echo "== $k" >> sonuc.txt
  curl -s "$DB/halkalar/$k.json?shallow=true" >> sonuc.txt; echo >> sonuc.txt
  curl -s "$DB/halkalar/$k/ad.json" >> sonuc.txt; echo >> sonuc.txt
done
date -u >> sonuc.txt
