set +e
DB=https://ezan-vakti-87e62-default-rtdb.europe-west1.firebasedatabase.app
API=AIzaSyCSY3GDXeBz6gWuQu3hd1Nc77hh5ShCF8w
: > sonuc.txt
for k in HNK6MC EYL5SJ; do
  echo "== $k" >> sonuc.txt
  for f in tur ad olusturma kisiBasi serbest sure; do echo -n "$f=" >> sonuc.txt; curl -s "$DB/halkalar/$k/$f.json" >> sonuc.txt; echo >> sonuc.txt; done
  echo -n "cuzler=" >> sonuc.txt; curl -s "$DB/halkalar/$k/cuzler.json?shallow=true" >> sonuc.txt; echo >> sonuc.txt
done
T=$(curl -s -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API" -H 'Content-Type: application/json' -d '{"returnSecureToken":true}' | python3 -c 'import sys,json;print(json.load(sys.stdin).get("idToken",""))')
echo "== acik" >> sonuc.txt
curl -s "$DB/acik.json?auth=$T" | python3 -c 'import sys,json
d=json.load(sys.stdin) or {}
for k,v in d.items(): print(k, {x:(y if x!="bildir" else len(y)) for x,y in v.items()})' >> sonuc.txt
date -u >> sonuc.txt
