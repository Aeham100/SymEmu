"""The hosted board's sound (src/hosted/variant/hsnd.cpp) and the app's reader (soundring.h), compiled for this PC with
stand-ins for the kernel: tones in the guest's formats come out of the ring with their pitch and level.
Run: python3 -m unittest tests.hosted_sound_test"""
import os, shutil, subprocess, tempfile, unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KERN = r'''
#pragma once
#include <stdint.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <fcntl.h>
typedef int32_t TInt; typedef uint32_t TUint32; typedef uint32_t TUint; typedef uint64_t TUint64; typedef int64_t TInt64;
typedef int32_t TInt32; typedef int16_t TInt16; typedef int8_t TInt8; typedef uint8_t TUint8; typedef void TAny; typedef int TBool;
typedef uintptr_t TLinAddr; typedef uint32_t TPhysAddr;
enum { EFalse, ETrue, KErrNone = 0, KErrNoMemory = -4 };
struct SThread { int iNThread; };
static inline SThread* LxSelf() { return 0; }
struct NKern { enum { EInterrupt }; static int CurrentContext() { return 1; } static int DisableAllInterrupts() { return 0; } static void RestoreInterrupts(int) {} };
extern uint64_t Now;
static inline uint64_t hnow_ns() { return Now; }
#define hsys syscall
#define hmmap(a, l, p, f, d, o) mmap((void*)(a), l, p, f, d, o)
#define HMAP_FAILED(m) ((m) == MAP_FAILED)
#define hlseek lseek
#define hgetenv getenv
#define hprintf printf
static inline int hthread(int (*)(void*), void*, void*, int, volatile int*) { return 1; }
static inline void hsleep_us(int) {}
static inline void hpfutex_wait(volatile int*, int) {}
static inline void hpfutex_wake(volatile int*, int) {}
static inline void hfutex_wake(volatile int*, int) {}
'''
MAIN = r'''
#include "variant/hsnd.cpp"
#include "soundring.h"
#include <math.h>
#include <vector>
#include <assert.h>
uint64_t Now = 1000000000ull;
static uint8_t Ring[65536];
TLinAddr HostedPhysicalToLinear(TPhysAddr a, TUint32) { return a == 0x20000000u ? (TLinAddr)Ring : 0; }
static TInt Raised;
void HostedRaiseIrq(TInt) { ++Raised; }
void HostedLowerIrq(TInt) {}
TInt HostedIoAttach(TUint32, TUint32, TUint32 (*)(TAny*, TUint32), void (*)(TAny*, TUint32, TUint32), TAny*) { return 0; }
static void W(int r, uint32_t v) { SndWrite(0, 0x100 + 4 * r, v); }
static uint32_t R(int r) { return SndRead(0, 0x100 + 4 * r); }
static uint8_t alaw(int v) {                    // G.711 encoder, by searching the device's own decoder
	SSlot s; memset(&s, 0, sizeof s); s.iFormat = F_ALAW; s.iRingSize = 1;
	int best = 0, bd = 1 << 30;
	for (int i = 0; i < 256; ++i) { uint8_t b = i; int d = abs(Sample(s, &b, 0) - v); if (d < bd) { bd = d; best = i; } }
	return best;
}
// writes 1 s of a tone (left 440 Hz, right 880 Hz when stereo) in steps, reads the output as the app does
static void tone(const char* name, int fmt, int rate, int ch, int planar, int gain) {
	uint32_t ss = fmt == F_S16 ? 2 : fmt >= F_S24_32 ? 4 : 1, fb = ss * ch, size = planar ? 4 * planar * fb : 8192, w = 0;
	std::vector<uint8_t> in(rate / 1000 * 1000 * fb);
	uint32_t frames = in.size() / fb;
	if (planar) frames -= frames % planar;
	for (uint32_t i = 0; i < frames; ++i) for (int c = 0; c < ch; ++c) {
		int v = lrint(12000 * sin(2 * M_PI * (c ? 880 : 440) * i / rate));
		int32_t s = fmt == F_S24_32 ? v * 256 : fmt == F_S32 ? v * 65536 : fmt == F_S8 ? v / 256 : fmt == F_ALAW ? alaw(v) : v;
		uint32_t at = planar ? (i / planar * planar * ch + c * planar + i % planar) * ss : i * fb + c * ss;
		memcpy(&in[at], &s, ss);
	}
	W(1, fmt); W(2, rate); W(3, ch); W(4, 0x20000000u); W(5, size); W(8, size / 2); W(9, gain); W(14, planar); W(0, 1);
	const uint32_t* out = (const uint32_t*)Out;
	uint32_t pos = sr_written(out), total = frames * fb, t0 = pos;
	std::vector<int16_t> pcm; int16_t buf[960];
	bool ended = false;
	for (int step = 0; step < 400 && !ended; ++step) {
		uint32_t room = size - (w - R(7)), n = total - w < room ? total - w : room;
		for (uint32_t i = 0; i < n; ++i) Ring[(w + i) % size] = in[w + i];
		if (n) { w += n; W(6, w); }
		if (w == total) W(0, 16);
		Now += step % 3 ? 5000000 : 5333333;
		SndRead(0, 8);
		int k; while ((k = sr_take(out, &pos, buf, 480)) > 0) pcm.insert(pcm.end(), buf, buf + 2 * k);
		ended = R(11) & ST_EOS;
	}
	assert(ended && !(R(11) & ST_RUN));
	int len = pcm.size() / 2;
	printf("%s: %d frames", name, len);
	assert(abs((int)(sr_written(out) - t0) - len) == 0 && abs(len - 48000) < 600);
	for (int c = 0; c < 2; ++c) {
		int cross = 0; double e = 0; int a = 2400, b = 45600;
		for (int i = a; i < b; ++i) { cross += pcm[2 * i - 2 + c] < 0 && pcm[2 * i + c] >= 0; e += (double)pcm[2 * i + c] * pcm[2 * i + c]; }
		double hz = cross / ((b - a) / 48000.0), amp = sqrt(2 * e / (b - a)), want = 12000.0 * gain / 256;
		printf("  %.0f Hz level %.0f", hz, amp);
		assert(fabs(hz - (c && ch == 2 ? 880 : 440)) < 3 && fabs(amp - want) < want * 0.04);
	}
	puts("");
	W(0, 2);
}
int main(int, char** v) {
	int fd = open(v[1], O_RDWR | O_CREAT, 0600); assert(ftruncate(fd, SR_BYTES) == 0);
	setenv("HOST_SOUND", v[1], 1);
	assert(HostedSndAttach() == 0 && Out && Out[0] == SR_MAGIC && Out[2] == SR_RATE && Out[3] == SR_FRAMES && KOutData == SR_DATA);
	SndWrite(0, 7 * 4, 1);
	tone("s16 48000 stereo", F_S16, 48000, 2, 0, 256);
	tone("s16 44100 stereo", F_S16, 44100, 2, 0, 256);
	tone("s16 8000 mono", F_S16, 8000, 1, 0, 128);
	tone("s16 48000 planar", F_S16, 48000, 2, 480, 256);
	tone("s24 48000 stereo", F_S24_32, 48000, 2, 0, 256);
	tone("s32 44100 planar", F_S32, 44100, 2, 441, 256);
	tone("s8 22050 mono", F_S8, 22050, 1, 0, 256);
	tone("alaw 8000 mono", F_ALAW, 8000, 1, 0, 256);
	assert(Raised > 0);
	// a stream kept open with silence stops writing after a second; an MP3 ring drains without output
	W(1, F_S16); W(2, 48000); W(3, 2); W(4, 0x20000000u); W(5, 8192); W(14, 0); W(0, 1);
	memset(Ring, 0, sizeof Ring);
	uint32_t before = Out[4], w = 0;
	for (int i = 0; i < 600; ++i) { uint32_t n = 8192 - (w - R(7)); w += n; W(6, w); Now += 5000000; }
	uint32_t wrote = Out[4] - before; printf("silence: %u of 144000 frames written\n", wrote); assert(wrote >= 47000 && wrote <= 49000);
	W(0, 2); W(1, F_MP3); W(5, 8192); W(0, 1); W(6, 8000);
	before = Out[4]; uint32_t r0 = R(7); Now += 50000000; assert(R(7) - r0 == 800 && Out[4] == before);
	// a reader that fell behind skips to 40 ms
	uint32_t pos = Out[4] - 12000; int16_t buf[960];
	assert(sr_take((const uint32_t*)Out, &pos, buf, 480) == 480 && Out[4] - pos == SR_START - 480);
	puts("ok");
}
'''


@unittest.skipUnless(shutil.which('c++') or shutil.which('g++'), 'needs a C++ compiler')
class HostedSound(unittest.TestCase):
    def test_mix(self):
        with tempfile.TemporaryDirectory() as d:
            for sub in ('variant', 'include', 'kernel'):
                os.mkdir(os.path.join(d, sub))
            shutil.copy(os.path.join(ROOT, 'src/hosted/variant/hsnd.cpp'), os.path.join(d, 'variant'))
            for name, text in (('include/hosted_layout.h', '#define HOSTED_IO_BASE 0xC6000000u\n'),
                               ('kernel/kern_priv.h', KERN), ('main.cpp', MAIN)):
                with open(os.path.join(d, name), 'w') as f:
                    f.write(text)
            exe = os.path.join(d, 't')
            subprocess.run([shutil.which('c++') or shutil.which('g++'), '-std=gnu++17', '-O1', '-w', '-fsanitize=undefined', '-fno-sanitize-recover',
                            '-I', d, '-I', os.path.join(ROOT, 'android-hosted/app/src/main/cpp'),
                            os.path.join(d, 'main.cpp'), '-o', exe], check=True)
            r = subprocess.run([exe, os.path.join(d, 'sound.shm')], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertTrue(r.stdout.endswith('ok\n'), r.stdout)
            print(r.stdout)


if __name__ == '__main__':
    unittest.main()
