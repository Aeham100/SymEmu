"""Checks for the local 808 hosted image, skipped without the imported firmware."""
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT/'tools/hosted'))
import compose_x64 as compose
import romimg


class HostedImage(unittest.TestCase):
    def test_driver_chain(self):
        profile = compose.device.load(compose.DEVICE)
        if not Path(compose.device.paths(profile)['core_flat']).exists():
            self.skipTest('808 firmware absent')
        rom = romimg.Rom(compose.kernel_image(profile))
        files = {f['addr']: f['path'].lower().split('/')[-1] for f in rom.walk()}
        self.assertEqual(files[rom.u32(rom.primary + 4)], 'ekern.exe')
        link = rom.extension
        names = []
        while link:
            address = rom.u32(link + 4)
            self.assertNotIn(files[address], names)
            names.append(files[address])
            info = rom.image(address)
            self.assertTrue(info['flags'] & 0x20000000)
            link = info['nextext']
        self.assertIn('mednvmemory.pdd', names)
        self.assertIn('mednvmem2.pdd', names)
        self.assertIn('medrofs.pdd', names)
        self.assertNotIn('epointer.dll', names)
        self.assertNotIn('mednand.pdd', files.values())

    def test_boot_arguments(self):
        path = compose.OUT/'hybrid.args'
        if not path.exists():
            self.skipTest('compose the hosted image first')
        args = dict(line.split(' ', 1) for line in path.read_text().splitlines())
        self.assertEqual(Path(args['rom']).stat().st_size, int(args['size'], 16))
        for key in ('replies', 'rofs', 'nvmem', 'nvmem2'):
            self.assertGreater(Path(args[key]).stat().st_size, 0)
            self.assertLessEqual(len(args[key]), 150 if key == 'replies' else 120)
        for key in ('nvmem', 'nvmem2'):
            self.assertEqual(Path(args[key]).resolve().parent, compose.OUT)


if __name__ == '__main__':
    unittest.main()
