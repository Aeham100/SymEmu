#!/usr/bin/env python3
"""The app's Firmware Builder and qembian's own extractors make the same images. The Kotlin half is FirmwareBuilderTest.kt: it builds
the made-up files in android-hosted/app/src/test/resources/builder and compares with expected.json. Here: expected.json is still what
the Python extractors make of these files, and the app's tables are what pack.py writes today."""
import json, os, sys, tempfile, unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import symemu_builder_fixtures as fx        # noqa: E402

try:
    import numpy                            # noqa: F401  (rm1_nand.py needs it)
except ImportError:
    numpy = None


class Builder(unittest.TestCase):
    def test_the_expected_images_are_the_extractors(self):
        with open(os.path.join(fx.OUT, 'expected.json')) as f:
            expected = json.load(f)
        self.assertEqual(sorted(expected), sorted(fx.SETS))
        self.assertEqual({fx.pack.BUILDER[p]['family'] for p in expected}, {b['family'] for b in fx.pack.BUILDER.values()})
        for pid, e in expected.items():
            if fx.pack.BUILDER[pid]['family'] == 'bb5' and not numpy:
                continue
            with self.subTest(pid):
                self.assertEqual(e['images'], fx.summary(fx.images(pid, {r: os.path.join(fx.OUT, pid, n) for r, n in e['files'].items()})))

    def test_the_apps_tables_are_current(self):
        d = os.path.join(fx.ROOT, 'android-hosted/app/src/main/assets/builder')
        with tempfile.TemporaryDirectory() as t:
            for n, text in fx.pack.app_assets(t).items():
                with open(os.path.join(d, n)) as f:
                    self.assertEqual(f.read(), text, n)
            self.assertEqual(sorted(os.listdir(d)), sorted(os.listdir(t)))

    def test_every_phone_of_the_builder_is_one_pack_py_can_make(self):
        self.assertEqual(sorted(fx.pack.BUILDER), sorted(fx.pack.EKA1))


if __name__ == '__main__':
    unittest.main()
