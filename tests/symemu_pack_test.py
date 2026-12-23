"""tools/symemu/pack.py against the app: the same option list, the same phones and screens, keys the app can show, and a
package of a phone with stand-in files. Needs no firmware. Run: python3 -m unittest tests.symemu_pack_test"""
import json
import os
import re
import sys
import tempfile
import tomllib
import unittest
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path[:0] = [os.path.join(ROOT, 'tools', 'symemu'), os.path.join(ROOT, 'tools')]
import pack  # noqa: E402

KT = os.path.join(ROOT, 'android-hosted/app/src/main/java/com/symemu/android')


def kt(name):
    with open(os.path.join(KT, name)) as f:
        return f.read()


def phones():
    """id -> (core, width, height, pad) from Phones.kt"""
    out = {}
    for m in re.finditer(r'eka([12])\("([^"]+)", "[^"]+", "[^"]+", \w+, Proof\.\w+(?:, (\d+), (\d+))?(.*)', kt('Phones.kt')):
        w, h = (int(m[3]), int(m[4])) if m[3] else ((176, 208) if m[1] == '1' else (240, 320))
        pad = re.search(r'Pad\.(\w+)', m[5])
        out[m[2]] = (int(m[1]), w, h, pad[1] if pad else 'NUMERIC')
    return out


class PackTest(unittest.TestCase):
    def test_options(self):
        opts = re.search(r'val OPTIONS = setOf\((.*?)\)', kt('PhonePackage.kt'))[1]
        self.assertEqual(sorted(re.findall(r'"([^"]+)"', opts)), sorted(pack.OPTIONS))
        self.assertIn('const val SCHEMA = %d\n' % pack.SCHEMA, kt('PhonePackage.kt'))

    def test_the_app_knows_every_phone(self):
        p = phones()
        self.assertEqual({i for i, v in p.items() if v[0] == 1}, set(pack.EKA1))
        self.assertEqual({i for i, v in p.items() if v[0] == 2}, set(pack.eka2_ids()))
        for i, (_, w, h, _) in pack.EKA1.items():
            self.assertEqual(p[i][1:3], (w, h), i)

    def test_every_phone_has_the_keys_its_layout_needs(self):
        import device
        need = {'NUMERIC': set('0123456789') | {'up', 'down', 'ok'}, 'FRONT': {'menu'},
                'QWERTY': set('qwertyuiopasdfghjklzxcvbnm') | {'up', 'down', 'space', 'enter', 'clear'}}
        for i, (core, w, h, pad) in phones().items():
            if core == 1:
                keys = pack.KEYS[pack.EKA1[i][3]]
            else:
                prof = device.load(i)
                with open(device.device_file(prof, 'keymap.toml'), 'rb') as f:
                    keys = pack.eka2_keys(tomllib.load(f))
                d = device.get(prof, 'board.display', {})
                self.assertEqual((d.get('width', 240), d.get('height', 320)), (w, h), i)
            self.assertFalse(need[pad] - set(keys), i)

    def test_package(self):
        with tempfile.TemporaryDirectory() as d:
            rom, table = os.path.join(d, 'my rom.img'), os.path.join(d, 'sub', 'my rom.img')
            os.makedirs(os.path.dirname(table))
            for f, b in ((rom, b'rom'), (table, b'other')):
                with open(f, 'wb') as o:
                    o.write(b)
            b = pack.Bundle()
            args = pack.fix_args(['-M', 'syborg', '-nic', 'user', '-kernel', rom, '-global', 'syborg-x.table=' + table,
                                  '-global', 'syborg-x.missing=/nowhere/x'], b)
            self.assertEqual(args, ['-M', 'syborg', '-kernel', '@BUNDLE@/my_rom.img', '-global', 'syborg-x.table=@BUNDLE@/1-my_rom.img'])
            with self.assertRaises(pack.PackError):
                pack.fix_args(['-chardev', 'socket'], b)
            out = os.path.join(d, 'x.symphone')
            pack.write('ngage', dict(name='N-Gage', width=176, height=208, args=args, keys={}, drives=[]), b, out)
            with zipfile.ZipFile(out) as z:
                self.assertEqual(z.namelist()[0], 'phone.json')       # the app reads it as a stream
                j = json.loads(z.read('phone.json'))
                self.assertEqual([f['name'] for f in j['files']], z.namelist()[1:])
                self.assertEqual(z.read('my_rom.img'), b'rom')


if __name__ == '__main__':
    unittest.main()
