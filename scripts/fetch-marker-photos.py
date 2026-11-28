from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import urllib.request, re, html, json, io
from PIL import Image
root=Path(__file__).resolve().parents[1]
out=root/'android/app/src/main/assets/marker-photos'; out.mkdir(exist_ok=True)
records={}
def fetch(pair):
    atlas, number=pair
    source=f'https://historicalcommission.harriscountytx.gov/Historical-Markers/Historical-Marker-Inventory/Marker-Details/{number}'
    try:
        req=urllib.request.Request(source,headers={'User-Agent':'PastTracks photo viewer'})
        page=urllib.request.urlopen(req,timeout=45).read().decode('utf-8')
        urls=re.findall(r'https://historicalcommission\.harriscountytx\.gov/Portals/historicalcommission/Images/'+str(number)+r'_[^"<>]+',page)
        if not urls: return (atlas,{'error':'No matching photos'})
        url=html.unescape(urls[0]); data=urllib.request.urlopen(url,timeout=45).read()
        image=Image.open(io.BytesIO(data)).convert('RGB'); image.thumbnail((640,640))
        image.save(out/f'{atlas}.jpg',quality=86)
        return atlas,{'source':source,'image':url,'credit':'Harris County Historical Commission','bytes':(out/f'{atlas}.jpg').stat().st_size}
    except Exception as e: return atlas,{'error':str(e)}
with ThreadPoolExecutor(max_workers=4) as pool:
    records=dict(pool.map(fetch,[('5201011675',11675),('5201010711',10711),('5201010663',10663),('5201012467',12467)]))
(root/'reports/marker-photo-sources.json').write_text(json.dumps(records,indent=2),encoding='utf-8')
print(json.dumps(records,indent=2))
