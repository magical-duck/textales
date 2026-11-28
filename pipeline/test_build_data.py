import unittest
import sqlite3
from build_data import ROOT, clean, in_texas_box, resolve_geometry


class DataRulesTests(unittest.TestCase):
    def test_whitespace(self):
        self.assertEqual(clean('  \t '), '')
        self.assertEqual(clean('A\n  B'), 'A B')

    def test_bad_coordinates(self):
        for lat, lon in [(0, 0), (30, 97), (float('nan'), -97), (30, float('inf'))]:
            self.assertFalse(in_texas_box(lat, lon))
        self.assertTrue(in_texas_box(30.2, -97.7))

    def test_ambiguous_identity_is_quarantined(self):
        point = dict(marker_id=1, valid=True)
        self.assertEqual(resolve_geometry({'MarkerNum': 1}, [point, point])[1], 'duplicate_gis_atlas_id')
        self.assertEqual(resolve_geometry({'MarkerNum': 2}, [point])[1], 'marker_id_conflict')
        self.assertIs(resolve_geometry({'MarkerNum': 1}, [point])[0], point)

    def test_bundled_database_integrity_and_exclusions(self):
        path = ROOT / 'android/app/src/main/assets/markers.sqlite'
        with sqlite3.connect(f'{path.as_uri()}?mode=ro', uri=True) as db:
            self.assertEqual(db.execute('PRAGMA integrity_check').fetchone()[0], 'ok')
            self.assertEqual(db.execute('SELECT count(*) FROM markers').fetchone()[0], 17369)
            self.assertEqual(db.execute('SELECT count(*) FROM markers WHERE eligible=1').fetchone()[0], 13257)
            invalid = db.execute('''SELECT count(*) FROM markers WHERE eligible=1 AND
                (lat IS NULL OR lon IS NULL OR private_property IS NULL OR private_property!=0
                 OR condition!='In Situ' OR trim(text)='' OR exclusion_reason!='')''').fetchone()[0]
            self.assertEqual(invalid, 0)
            self.assertEqual(db.execute("SELECT count(*) FROM markers WHERE exclusion_reason LIKE '%marker_id_conflict%' AND lat IS NOT NULL").fetchone()[0],0)


if __name__ == '__main__':
    unittest.main()
