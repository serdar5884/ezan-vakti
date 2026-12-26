import json,urllib.request,base64,time
NS='?ns=ezan-vakti-87e62-default-rtdb'
def koy(y,v):
    r=urllib.request.Request('http://127.0.0.1:9000/'+y+'.json'+NS,data=json.dumps(v).encode(),method='PUT',headers={'Authorization':'Bearer owner'})
    urllib.request.urlopen(r).read()
t=int(time.time()*1000)
G=[('GRPAAA','Cuma akşamı hatmi',0,12,3),('GRPBBB','Dedemiz için hatim',None,9,8),('GRPCCC','Mahalle hatmi',1,20,2),('GRPDDD','Ramazan hazırlığı',2,4,11)]
for k,ad,r,biten,bos in G:
    cz={str(n):{'isim':'Üye %d'%n,'durum':1 if n<=biten else 0,'cihaz':'x%d'%n,'t':t} for n in range(1,31-bos)}
    h={'yonetici':'baska','ad':ad,'olusturma':t,'hatim':1,'tur':'acik','kisiBasi':1,'serbest':True,'cuzler':cz}
    a={'ad':ad,'bos':bos,'biten':biten,'t':t}
    if r is not None:
        h['resim']=t; a['resim']=t; koy('resimler/'+k,base64.b64encode(open('/tmp/fb/t%d.jpg'%r,'rb').read()).decode())
    koy('halkalar/'+k,h); koy('acik/'+k,a)
print('tohum tamam')
