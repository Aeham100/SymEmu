"""Execute ARM and Thumb cases via the native SysV AMD64 emitter and compare to the independent IR evaluator."""
import json
import os
import platform
import random
import struct
import subprocess
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import xlat_insn_test as xt  # noqa: E402


def build_amd64(exe):
    x = Path(xt.X)
    src = [s for s in xt.MODULE_SRC if not s.endswith('xe_eval.c')]
    subprocess.run(['cc', *xt.CFLAGS, '-O2', '-D_GNU_SOURCE', *xt.INC, '-I', x / 'x64', '-I', x / 'a64',
                    *src, x / 'a64/xb_a64_helpers.c', x / 'x64/xb_x64_emit.c', x / 'x64/tests/xt_x64.c',
                    x / 'tests/xt_eval.c', '-o', exe], check=True)


@unittest.skipUnless(platform.machine() == 'x86_64' and platform.system() == 'Linux', 'Linux AMD64')
class Native(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.exe = Path(xt._tmp) / 'xt_x64'
        build_amd64(cls.exe)

    def compare(self, cases):
        self.assertTrue(cases)
        for pos in range(0, len(cases), 1024):
            batch = cases[pos:pos + 1024]
            data = b''.join(c.pack() for c in batch)
            def run(exe):
                p = subprocess.run([exe], input=data, capture_output=True, timeout=60)
                self.assertEqual(p.returncode, 0, (pos, p.stderr[-500:]))
                self.assertEqual(len(p.stdout), len(batch) * xt.RES.size)
                return p.stdout
            expected, actual = run(xt.eval_exe()), run(self.exe)
            if expected != actual:
                for i, (e, a) in enumerate(zip(xt.RES.iter_unpack(expected), xt.RES.iter_unpack(actual))):
                    if e != a:
                        c = batch[i]
                        self.fail((pos + i, c.isa, c.code.hex(), hex(c.cpsr), xt.differences(e, a)))
        print(f'AMD64 matched {len(cases)} cases')

    def test_enumerated(self):
        rows, _ = xt.gd.enumerate_all(xt.gd.parse())
        encs = [(r['isa'], bytes.fromhex(r['bytes'])) for r in rows if r['opts'] == 0]
        self.compare([c for c, _ in xt.build_cases(encs, int(os.getenv('XT_ENUM_STATES', '2')), 2)])

    @unittest.skipUnless(os.path.exists(xt.census_path()), 'run insn_census.py --encodings')
    def test_firmware(self):
        rnd = random.Random(808)
        per = int(os.getenv('XT_PER_CLASS', '60'))
        encs = [e for group in xt.census_pool().values() for e in rnd.sample(group, min(per, len(group)))]
        self.compare([c for c, _ in xt.build_cases(encs, 2, 808)])

    def test_euser_exports(self):
        # Relocate short windows to the harness code region. Compare execution up to a trap,
        # without assuming the relocated snippets have their original surroundings.
        sys.path.insert(0, str(Path(xt.ROOT) / 'tools/hosted/arm64'))
        import insn_census as census
        paths = census.device_paths(os.getenv('SYBORG_DEVICE', 'nokia-808-rm807'))
        if not Path(paths['core_json']).exists():
            self.skipTest('no extracted core')
        meta = json.loads(Path(paths['core_json']).read_text())
        image = Path(paths['core_flat']).read_bytes()
        f = next(f for f in meta['files'] if f['path'].lower().endswith('/euser.dll'))
        code, base, _, _, exports = census.xip_job(image, meta['base'], f)
        rnd = random.Random(808)
        cases = []
        for addr, thumb in sorted(set(exports)):
            isa = 'T' if thumb else 'A'
            pc = (xt.THUMB_REGION if thumb else xt.ARM_REGION) + 0x1000 + (addr & 2)
            snippet = code[addr - base:addr - base + 56]
            regs = [xt.SCRATCH + 512 if i in (0, 1, 13) else rnd.getrandbits(32) for i in range(15)]
            cases.append(xt.Case(isa, snippet + xt.trap(isa), pc, regs, rnd.randrange(16) << 28,
                                 0, (0, 0), [0] * 16, rnd.randbytes(1024)))
        self.compare(cases)

    def test_blocks(self):
        cases = [c for _, c in xt.regress_cases()]
        # All conditions, ADC/SBC, shifts across the five-bit x86 count boundary, SVC, exclusive pair.
        for cond in range(15):
            for flags in range(16):
                for count in (0, 1, 31, 32, 33, 63, 255, 256):
                    words = [(cond << 28) | 0x00b02001, 0xe0d23001, 0xe1b0b410, 0xe1b05430,
                             0xe1b06450, 0xe1b07470, 0xe1989f9f, 0xe188af91, 0xef000033, xt.ARM_UDF]
                    regs = [0x80000001, 0xffffffff, 0, 0, count, 0, 0, 0, xt.SCRATCH] + [0] * 6
                    cases.append(xt.Case('A', struct.pack('<10I', *words), xt.ARM_REGION, regs, flags << 28,
                                         0, (0, 0), [0] * 16, bytes(1024)))
        self.compare(cases)


if __name__ == '__main__':
    unittest.main()
