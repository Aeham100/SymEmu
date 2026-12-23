"""Offscreen transport checks. No ROM or running daemon required."""
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
os.environ.setdefault('QT_QPA_PLATFORM', 'offscreen')
sys.path[:0] = [str(ROOT/'tools/sydb'), str(ROOT/'tools')]
sys.path.append(str(ROOT/'build/hosted/x64/qt/usr/lib/python3/dist-packages'))
from PyQt6 import QtWidgets
import amd64
from hosted import phone as display
import sydb

APP = QtWidgets.QApplication.instance() or QtWidgets.QApplication([])


class GuiTest(unittest.TestCase):
    def test_native_rings(self):
        with patch.object(amd64.NativePhone, 'start'), patch.object(amd64, 'instance_args'), \
             patch.object(sydb, 'Client', side_effect=AssertionError('daemon contacted')):
            w = amd64.NativePhone('/unused', 1)
        self.addCleanup(w.close)
        self.assertFalse(w.rec_btn.isEnabled())
        mm = bytearray(display.SHM_BYTES)
        struct.pack_into('<6I', mm, 0, display.MAGIC, 1, 2, 1, 8, 1)
        struct.pack_into('<I', mm, display.PIXELS, 0xff123456)
        w.mm, w.last_frame, w.started, w.elapsed, w.paused = mm, 0, 0, -1, False
        w.buttons['f8'][0].click()
        w.pointer(0, 0, True)
        w.pointer(.5, .5, True)
        w.pointer(1, 1, False)
        with patch.object(w, 'kernel', create=True) as kernel, patch.object(amd64.boot.htest, 'GL_SERVERS', [kernel]):
            kernel.poll.return_value = None
            w.tick()
            w.pause()
            self.assertTrue(w.paused)
            w.pause()
            self.assertFalse(w.paused)
        self.assertEqual(struct.unpack_from('<I', mm, display.KEY_HEAD)[0], 2)
        self.assertEqual(struct.unpack_from('<2I', mm, display.KEY_RING), (0x800000b4, 0xb4))
        self.assertEqual(struct.unpack_from('<I', mm, display.PTR_HEAD)[0], 3)
        self.assertEqual(struct.unpack_from('<2I', mm, display.PTR_RING + 16), (0x7fff7fff, 0))
        mm[display.PIXELS] = 0
        self.assertEqual(w.screen.img.pixel(0, 0), 0xff123456)
        self.assertIsNone(amd64.read_frame(mm, 1))
        struct.pack_into('<I', mm, 16, 0xffffffff)
        self.assertIsNone(amd64.read_frame(mm, 0))

    def test_drives_are_exclusive(self):
        with tempfile.TemporaryDirectory() as d:
            with amd64.boot.drives(Path(d), True), self.assertRaises(SystemExit):
                with amd64.boot.drives(Path(d), True):
                    self.fail('second writable instance')

    def test_legacy_phone_joins_running_daemon(self):
        for backend in ([], ['--backend', 'qemu']):
            with patch.object(sys, 'argv', ['sydb', 'phone', '--scale', '2', *backend]), \
                 patch.object(sydb, 'Client') as client, patch.object(amd64.phone, 'main', return_value=0) as main:
                client.return_value.call.return_value = {'uptime': 1}
                with self.assertRaisesRegex(SystemExit, '0'):
                    sydb.main()
                main.assert_called_once_with(sydb.DEFAULT_SESSION, 2.0)


if __name__ == '__main__':
    unittest.main()
