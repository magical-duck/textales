"""Build an offline SQLite catalog without modifying the source exports."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / '.tools' / 'python'))
import argparse
import collections
import hashlib
import json
import math
import sqlite3
import openpyxl
import shapefile
from pyproj import CRS, Transformer

BOUNDS = (25.837377, 36.500704, -106.646646, -93.508292)


def clean(value):
    return ' '.join(str(value).split()) if value is not None else ''


def in_texas_box(lat, lon):
    return math.isfinite(lat) and math.isfinite(lon) and BOUNDS[0] <= lat <= BOUNDS[1] and BOUNDS[2] <= lon <= BOUNDS[3]


def resolve_geometry(row, candidates):
    """Never choose arbitrarily from duplicate keys or disagreeing identifiers."""
    if not candidates:
        return None, 'no_gis_match'
    if len(candidates) != 1:
        return None, 'duplicate_gis_atlas_id'
    item = candidates[0]
    if item['marker_id'] != row['MarkerNum']:
        return None, 'marker_id_conflict'
    if not item['valid']:
        return None, 'invalid_geometry'
    return item, None


def build(workbook, shp, output, report_dir):
    workbook, shp = Path(workbook), Path(shp)
    crs = CRS.from_wkt(shp.with_suffix('.prj').read_text())
    transformer = Transformer.from_crs(crs, 'EPSG:4326', always_xy=True)
    gis = collections.defaultdict(list)
    gis_counts = collections.Counter()
    reader = shapefile.Reader(str(shp), encoding='utf-8', encodingErrors='replace')
    for sr in reader.iterShapeRecords():
        record = sr.record.as_dict()
        lat = lon = float('nan')
        if sr.shape.shapeType == shapefile.POINT and len(sr.shape.points) == 1:
            lon, lat = transformer.transform(*sr.shape.points[0])
        valid = in_texas_box(lat, lon)
        gis[int(record['ATLAS_NUM'])].append(dict(marker_id=int(record['MarkerNum']), lat=lat, lon=lon, valid=valid))
        gis_counts['records'] += 1
        gis_counts['valid_geometry'] += int(valid)
        gis_counts['zero_attribute_coordinates'] += int(record['LATITUDE'] == 0 and record['LONGITUDE'] == 0)
        gis_counts['positive_attribute_longitude'] += int(record['LONGITUDE'] > 0)
    wb = openpyxl.load_workbook(workbook, read_only=True, data_only=True)
    iterator = wb['Data'].iter_rows(values_only=True)
    headers = next(iterator)
    rows = [dict(zip(headers, values)) for values in iterator]
    wb.close()
    for key in ('Atlas_Number', 'MarkerNum'):
        if len({r[key] for r in rows}) != len(rows) or any(r[key] is None for r in rows):
            raise ValueError(f'Missing/duplicate workbook key: {key}')
    output = Path(output)
    output.parent.mkdir(parents=True, exist_ok=True)
    temp = output.with_suffix('.tmp.sqlite')
    if temp.exists():
        temp.unlink()
    db = sqlite3.connect(temp)
    db.executescript('''
      PRAGMA user_version=1;
      CREATE TABLE metadata(key TEXT PRIMARY KEY, value TEXT NOT NULL);
      CREATE TABLE markers(
        id TEXT PRIMARY KEY, marker_num INTEGER NOT NULL, title TEXT NOT NULL,
        address TEXT NOT NULL, city TEXT NOT NULL, county TEXT NOT NULL,
        location_description TEXT NOT NULL, categories TEXT NOT NULL,
        designation_year INTEGER, private_property INTEGER, condition TEXT NOT NULL,
        text TEXT NOT NULL, lat REAL, lon REAL, coordinate_source TEXT,
        eligible INTEGER NOT NULL, exclusion_reason TEXT NOT NULL);
      CREATE INDEX marker_lat_lon ON markers(lat, lon);
      CREATE INDEX marker_eligible_lat ON markers(eligible, lat);
    ''')
    issues = []
    counts = collections.Counter()
    for row in rows:
        item, problem = resolve_geometry(row, gis.get(row['Atlas_Number'], []))
        reasons = []
        if problem:
            reasons.append(problem)
        text = clean(row['MarkerText'])
        condition = clean(row['ConditionText'])
        if not text:
            reasons.append('missing_text')
        if condition != 'In Situ':
            reasons.append('condition_requires_review')
        if row['PrivateProperty'] is not False:
            reasons.append('access_requires_review')
        eligible = not reasons
        counts['records'] += 1
        counts['located'] += int(item is not None)
        counts['eligible'] += int(eligible)
        if item and any(not row[k] for k in ('Utm_Zone', 'Utm_East', 'Utm_North')):
            counts['missing_utm_resolved_from_geometry'] += 1
        for reason in reasons:
            counts[reason] += 1
        if reasons:
            issues.append({'atlas_id': str(row['Atlas_Number']), 'marker_num': row['MarkerNum'], 'title': clean(row['Title']), 'reasons': reasons})
        db.execute('INSERT INTO markers VALUES (' + ','.join(['?'] * 17) + ')', (
            str(row['Atlas_Number']), row['MarkerNum'], clean(row['Title']), clean(row['Address']),
            clean(row['City']), clean(row['County']), clean(row['Loc_Desc']), clean(row['Code']), row['Year'],
            row['PrivateProperty'], condition, text, round(item['lat'], 7) if item else None,
            round(item['lon'], 7) if item else None, 'shp_geometry_nad83_to_wgs84' if item else None,
            int(eligible), ';'.join(reasons)))
    source_files = [workbook, shp, shp.with_suffix('.dbf'), shp.with_suffix('.prj'), shp.with_suffix('.shx')]
    sources = {str(p.relative_to(ROOT)) if p.is_relative_to(ROOT) else p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in source_files}
    metadata = {'schema_version': '1', 'dataset_version': '2026-08-23-v1', 'source': 'Texas Historical Commission local exports', 'source_hashes': json.dumps(sources, sort_keys=True), 'crs': crs.to_wkt(), 'counts': json.dumps(dict(counts), sort_keys=True)}
    db.executemany('INSERT INTO metadata VALUES (?,?)', metadata.items())
    db.commit()
    assert db.execute('PRAGMA integrity_check').fetchone()[0] == 'ok'
    assert db.execute('SELECT count(*) FROM markers WHERE eligible=1 AND (lat IS NULL OR lon IS NULL OR text="")').fetchone()[0] == 0
    db.close()
    temp.replace(output)
    report_dir = Path(report_dir)
    report_dir.mkdir(parents=True, exist_ok=True)
    report = {'workbook': str(workbook), 'gis': dict(gis_counts), 'counts': dict(counts), 'source_hashes': sources, 'database_bytes': output.stat().st_size, 'limitations': ['Texas bounding box is a coarse screen, not a state polygon or field accuracy guarantee.', 'Workbook UTM datum is unconfirmed; no UTM conversion or address geocoding fallback applied.', 'Duplicate GIS keys and disagreeing marker numbers are quarantined; no silent corrections.', 'Only In Situ, explicitly non-private markers with text and accepted geometry are eligible for automatic narration.']}
    (report_dir / 'data-audit.json').write_text(json.dumps(report, indent=2), encoding='utf-8')
    (report_dir / 'data-issues.json').write_text(json.dumps(issues, indent=2, ensure_ascii=False), encoding='utf-8')
    print(json.dumps(report, indent=2))
    return report


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--workbook', type=Path, default=next(ROOT.glob('Atlas*/Historical*.xlsx')))
    parser.add_argument('--shp', type=Path, default=ROOT / 'HistoricalMarkers_shp/HistoricalMarkers/HistoricalMarkers.shp')
    parser.add_argument('--output', type=Path, default=ROOT / 'android/app/src/main/assets/markers.sqlite')
    parser.add_argument('--report-dir', type=Path, default=ROOT / 'reports')
    args = parser.parse_args()
    build(args.workbook, args.shp, args.output, args.report_dir)
