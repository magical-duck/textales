from pathlib import Path
import sqlite3, zipfile, hashlib, json
root=Path(__file__).resolve().parents[1]
apk=root/'outputs/PastTracks-0.7.0-debug.apk'
with zipfile.ZipFile(apk) as archive:
    assert not any('test_markers' in n for n in archive.namelist())
    asset=root/'android/app/src/main/assets/markers.sqlite'
    assert archive.read('assets/markers.sqlite')==asset.read_bytes()
    photos=[n for n in archive.namelist() if '/marker-photos/' in n]
    assert len(photos)==3
with sqlite3.connect(asset) as db:
    records,eligible=db.execute('select count(*),sum(eligible) from markers').fetchone()
    assert db.execute("select count(*) from markers where id like 'test:%'").fetchone()[0]==0
    assert db.execute("select count(*) from markers where eligible=1 and (private_property!=0 or condition!='In Situ' or lat is null or lon is null or trim(text)='')").fetchone()[0]==0
audit=json.loads((root/'reports/data-audit.json').read_text())
for name,expected in audit['source_hashes'].items():
    assert hashlib.sha256((root/name).read_bytes()).hexdigest()==expected
assert records==audit['counts']['records'] and eligible==audit['counts']['eligible']
assert apk.stat().st_size<16000000
result={'records':records,'eligible':eligible,'apk_bytes':apk.stat().st_size,'no_test_asset':True,'source_hashes_verified':True,'bundled_marker_photos':photos}
(root/'reports/suggestions-package-verification.json').write_text(json.dumps(result,indent=2))
print(json.dumps(result,indent=2))
