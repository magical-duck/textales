"""Download licensed Commons thumbnails and preserve their attribution metadata."""
import sys
import html
import json
import re
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'reports/gallery-candidates'
DEST.mkdir(parents=True, exist_ok=True)
FILES = {
    'alamo': 'Mission San Antonio aka Alamo.jpg',
    'san_jacinto': 'San Jacinto monument.jpg',
    'capitol': 'Texas State Capitol building-front left front oblique view.JPG',
    'mission': 'Mission San Jos\u00e9 July 2017 1.jpg',
    'reunion': 'Reunion Tower - Hyatt Regency.jpg',
    'canyon': 'Santa Elena Canyon BIBE.jpg',
}

def fetch(url):
    request = urllib.request.Request(url, headers={'User-Agent': 'PastTracks/0.6 educational offline gallery'})
    with urllib.request.urlopen(request, timeout=45) as response:
        return response.read()

records = json.loads((DEST/'metadata.json').read_text(encoding='utf-8')) if (DEST/'metadata.json').exists() else []
for key, title in FILES.items():
    if len(sys.argv)>1 and key not in sys.argv[1:]:
        continue
    query = urllib.parse.urlencode(dict(action='query', format='json', titles='File:'+title,
        prop='imageinfo', iiprop='url|extmetadata', iiurlwidth=1280))
    data = json.loads(fetch('https://commons.wikimedia.org/w/api.php?'+query))
    info = next(iter(data['query']['pages'].values()))['imageinfo'][0]
    metadata = info['extmetadata']
    plain = lambda field: html.unescape(re.sub('<[^>]+>', '', metadata.get(field, {}).get('value', '')))
    photo = fetch(info.get('thumburl', info['url']).split('?')[0])
    (DEST / (key+'.jpg')).write_bytes(photo)
    record = dict(key=key, title=title, source=info['descriptionurl'], artist=plain('Artist'),
                  license=plain('LicenseShortName'), license_url=plain('LicenseUrl'),
                  width=info.get('thumbwidth'), height=info.get('thumbheight'), bytes=len(photo))
    records = [old for old in records if old["key"] != key]
    records.append(record)
    print(json.dumps(record), flush=True)
    (DEST/'metadata.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')
