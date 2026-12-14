"""HadeethEnc (hadeethenc.com) Türkçe hadis ansiklopedisini API'den çekip kütüphane biçimine çevirir.

Çıktı: veri/kutuphane/hadis_ansiklopedisi.tsv.gz
Satır: bölüm \t başlık \t metin \t açıklama \t kaynak \t arapça   (satır sonları \\n olarak kaçırılır)

Kullanım şartları (https://hadeethenc.com/en/home/developers): çeviri metni anlamı değişecek şekilde
değiştirilmez, kaynak olarak HadeethEnc.com gösterilir, uygunsuz reklam konmaz, hadisler ücretsiz okunur.
Bu betik metinlere dokunmaz; yalnız boşluk/satır sonu düzenler.
"""
import concurrent.futures as cf, gzip, hashlib, json, os, sys, time, urllib.request, datetime

API = "https://hadeethenc.com/api/v1"
DIL = "tr"

def al(yol, deneme=5):
    for i in range(deneme):
        try:
            r = urllib.request.urlopen(urllib.request.Request(API + yol, headers={"User-Agent": "EzanVakti-kutuphane"}), timeout=60)
            return json.loads(r.read().decode("utf-8"))
        except Exception as e:
            if i == deneme - 1: raise
            time.sleep(2 * (i + 1))

def temiz(t):
    t = (t or "").replace("\r", "").replace("\t", " ").strip()
    return "\\n".join(s.strip() for s in t.split("\n") if s.strip())

kategoriler = al(f"/categories/list/?language={DIL}")
kat = {str(k["id"]): k for k in kategoriler}
def kok(kid):
    k = kat[kid]
    while k.get("parent_id"):
        k = kat[str(k["parent_id"])]
    return k
# kök kategorilerin sırası
kokler = [str(k["id"]) for k in al(f"/categories/roots/?language={DIL}")]
print("kategori:", len(kat), "kök:", len(kokler), file=sys.stderr)

# her hadisin ilk görüldüğü en alt kategori
hadis_kat = {}
def derinlik(kid):
    n, k = 0, kat[kid]
    while k.get("parent_id"):
        k = kat[str(k["parent_id"])]; n += 1
    return n
def kok_sira(kid):
    r = str(kok(kid)["id"])
    return kokler.index(r) if r in kokler else 99
# en alt kategoriler önce: hadis en özel konusuna yazılır
for kid in sorted(kat, key=lambda x: (kok_sira(x), -derinlik(x), int(x))):
    sayfa = 1
    while True:
        d = al(f"/hadeeths/list/?language={DIL}&category_id={kid}&page={sayfa}&per_page=100")
        for h in d.get("data", []):
            hadis_kat.setdefault(str(h["id"]), kid)
        son = int(d.get("meta", {}).get("last_page") or 1)
        if sayfa >= son: break
        sayfa += 1
print("hadis:", len(hadis_kat), file=sys.stderr)

def tek(hid):
    return hid, al(f"/hadeeths/one/?language={DIL}&id={hid}")

veri = {}
with cf.ThreadPoolExecutor(4) as ex:
    for i, (hid, h) in enumerate(ex.map(tek, list(hadis_kat))):
        veri[hid] = h
        if i % 200 == 0: print(i, file=sys.stderr)

import re
def ingilizce(t):
    return bool(re.search(r"\b(of|the|and|on|for|in|Leasing|Rulings|Virtue|Merit)\b|'s\b", t or ""))

satirlar = []
def sira(hid):
    return (kok_sira(hadis_kat[hid]), int(hadis_kat[hid]), int(hid))
for hid in sorted(veri, key=sira):
    h = veri[hid]
    metin = temiz(h.get("hadeeth"))
    if not metin: continue
    alt = kat[hadis_kat[hid]]
    aciklama = temiz(h.get("explanation"))
    ip = [temiz(x) for x in (h.get("hints") or []) if temiz(x)]
    if ip: aciklama = (aciklama + "\\n\\n" if aciklama else "") + "Hadisten çıkan faydalar:\\n" + "\\n".join("• " + x for x in ip)
    kaynak = " · ".join(x for x in [temiz(h.get("attribution")), temiz(h.get("grade"))] if x)
    # Türkçeye çevrilmemiş (İngilizce kalmış) alt konu adlarında bir üst konunun adı kullanılır
    while ingilizce(alt["title"]) and alt.get("parent_id"):
        alt = kat[str(alt["parent_id"])]
    baslik = temiz(alt["title"]) if str(alt["id"]) != str(kok(hadis_kat[hid])["id"]) else ""
    satirlar.append("\t".join([temiz(kok(hadis_kat[hid])["title"]), baslik, metin, aciklama, kaynak, temiz(h.get("hadeeth_ar"))]))

bugun = datetime.date.today().isoformat()
icerik = f"#eser\thadis_ansiklopedisi\n#kaynak\tHadeethEnc.com ({DIL}), {bugun}\n" + "\n".join(satirlar) + "\n"
hedef = sys.argv[1]
os.makedirs(os.path.dirname(hedef), exist_ok=True)
with gzip.GzipFile(hedef, "wb", mtime=0, compresslevel=9) as g:
    g.write(icerik.encode("utf-8"))
b = open(hedef, "rb").read()
print(json.dumps({"satir": len(satirlar), "boyut": len(b), "sha256": hashlib.sha256(b).hexdigest(), "acik": len(icerik.encode("utf-8")), "tarih": bugun}))
