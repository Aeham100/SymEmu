"""Check EKA1 keyboard shortcuts without a QEMU process or ROM."""
import os
import sys
import unittest
from pathlib import Path
from unittest.mock import patch

os.environ.setdefault('QT_QPA_PLATFORM', 'offscreen')
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'eka1/tools'))
try:
    from PyQt6 import QtCore, QtWidgets, QtTest
except ImportError:
    QtWidgets = None


@unittest.skipUnless(QtWidgets, 'PyQt6 required')
class PhoneKeys(unittest.TestCase):
    def test_missing_side_keys_and_lost_function_keys(self):
        import ngage_phone as phone
        app = QtWidgets.QApplication.instance() or QtWidgets.QApplication([])
        for model, keys in [('nokia3230', (6,)), ('nokia6260', (6, 7, 8)),
                            ('nokian70', (9, 10, 11)), ('nokian72', (9, 10, 11)),
                            ('nokian90', (9, 10, 11, 13, 14))]:
            with self.subTest(model=model), patch.object(phone.ns, 'Qmp'):
                window = phone.Phone('test', 1, model)
                window.timer.stop()
                for key in keys:
                    window.qmp.cmd.reset_mock()
                    QtTest.QTest.keyClick(window, getattr(QtCore.Qt.Key, 'Key_F%d' % key))
                    events = [c.kwargs['events'][0]['data'] for c in window.qmp.cmd.call_args_list]
                    self.assertEqual([(e['key']['data'], e['down']) for e in events],
                                     [('f%d' % key, True), ('f%d' % key, False)])
                window.deleteLater()


if __name__ == '__main__':
    unittest.main()
