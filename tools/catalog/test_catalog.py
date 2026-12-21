import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import catalog


class PackageTest(unittest.TestCase):
    def test_real_assets_and_repeatability(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            first = catalog.build(out, '7.41f', 1)
            second = catalog.build(out, '7.41f', 2)
            for kind in ('data', 'images'):
                self.assertEqual(first[kind], second[kind])
            with ZipFile(out / (first['data']['sha256'] + '.zip')) as archive:
                names = json.loads(archive.read('items/names.json'))
                sections = json.loads(archive.read('items/list.json'))
                self.assertEqual(set(names), {row['name'] for row in sections})
                self.assertTrue(all('responses.json' not in f for f in archive.namelist()))
                for key in names:
                    for lang in ('ru', 'en'):
                        self.assertTrue(json.loads(archive.read(f'items/{key}/{lang}/description.json'))['name'])

    def test_missing_locale_stops_publication(self):
        read = catalog.read
        def incomplete(path):
            if path == 'heroes/kez/ru/description.json':
                raise FileNotFoundError(path)
            return read(path)
        with tempfile.TemporaryDirectory() as tmp, patch.object(catalog, 'read', incomplete):
            with self.assertRaises(FileNotFoundError):
                catalog.build(Path(tmp), '7.41f', 1)

    def test_partial_index_stops_publication(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(catalog, 'read', return_value=[]):
            with self.assertRaises(ValueError):
                catalog.build(Path(tmp), '7.41f', 1)


if __name__ == '__main__':
    unittest.main()
