#!/usr/bin/env python3
"""Small made-up flash files for the tests of the app's Firmware Builder, one set per kind of phone. They have the makers' file
formats and random content; no byte of them comes from a phone.

  python3 tests/symemu_builder_fixtures.py        writes android-hosted/app/src/test/resources/builder/{<phone>/<file>,expected.json}

expected.json: phone -> its files' roles, and the images (size, SHA-256) that qembian's own Python extractors make of these files.
FirmwareBuilderTest.kt builds the same files with the app's builder and compares; symemu_builder_test.py runs the extractors again.
"""
import gzip, hashlib, json, os, random, shutil, struct, subprocess, sys, tempfile, zlib
from pathlib import Path

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'android-hosted/app/src/test/resources/builder')
for p in ('eka1', 'eka1/tools', 'tools/fw', 'tools', 'tools/symemu'):
    sys.path.insert(0, os.path.join(ROOT, p))
import dct4_extract, eka1_extract, pack, ra2_extract, rae3_extract, rm1_nand, xzip_core     # noqa: E402

BASE = 0x50000000
rnd = random.Random()


def noise(n):
    return rnd.randbytes(n)


# ---- a small Symbian ROM: header, root list, folders, files, the kernel where the phone's board expects it

def rom(size, kernel, fill=0):
    img = bytearray([fill]) * size
    struct.pack_into('<I', img, 0, 0xEA000100)
    img[0x80:0x84] = bytes([6, 1]) + struct.pack('<H', 1234)
    k = kernel - BASE
    at = [0x200 if k > 0x3000 else k + 0x1000 & ~15]       # before or behind the kernel

    def put(data, where=None):
        o = where if where is not None else at[0]
        img[o:o + len(data)] = data
        if where is None:
            at[0] = (o + len(data) + 15) & ~15
            if o < k + 3000 and at[0] > k:
                raise ValueError('the kernel is in the way')
        return BASE + o

    def folder(items):
        d = b''
        for name, addr, n, attr in items:
            d += struct.pack('<IIBB', n, addr, attr, len(name)) + name.encode('utf-16le')
            d += bytes(-len(d) % 4)
        # TRomDir.iSize counts the entries after this field, not the field itself (e32rom.h).
        return put(struct.pack('<I', len(d)) + d)
    if fill:                                    # the folders are programmed flash also where the rest is blank
        img[0x84:0x200] = bytes(0x17C)
    f = [noise(700), noise(33), b'']
    kern = noise(3000)
    put(kern, k)
    libs = folder([('EUSER.DLL', put(f[0]), len(f[0]), 1), ('EKern.exe', kernel, len(kern), 5), ('empty.txt', BASE, 0, 1)])
    data = folder([('caf\u00e9 \u4e2d.rsc', put(f[1]), len(f[1]), 1)])
    system = folder([('Libs', libs, 0, 0x10), ('Data', data, 0, 0x10)])
    root = folder([('System', system, 0, 0x10)])
    roots = put(struct.pack('<III', 1, 0, root))
    struct.pack_into('<8I', img, 0x8C, BASE, size, roots, BASE + 0x100, 0x80001000, kernel, kernel, 0x12345678)
    return img


def pieces(img, lo, hi, step, blank):
    """the parts of img[lo:hi] that are not blank, cut into records"""
    for o in range(lo, hi, step):
        d = bytes(img[o:min(o + step, hi)])
        if d.strip(bytes([blank])):
            yield o, d


# ---- Nokia's Phoenix files

def head(tokens=b'\xc2\x04DCT4\xf3\x00\x03abc', count=2):
    return b'\xa2' + struct.pack('>II', 4 + len(tokens), count) + tokens


def r14(addr, d, extra=0):
    h = addr.to_bytes(4, 'big') + bytes([(dct4_extract.checksum(d) + extra) & 255]) + len(d).to_bytes(3, 'big')
    return b'\x14' + h + bytes([dct4_extract.checksum(h)]) + d


def r21(addr, d):
    return b'\x21' + bytes(6) + addr.to_bytes(4, 'big') + b'\0' + len(d).to_bytes(3, 'big') + b'\0' + d


def r2e(dev, addr, d):
    return b'\x2e' + dev.to_bytes(2, 'big') + (addr >> 9).to_bytes(2, 'big') + b'\0' + len(d).to_bytes(3, 'big') + b'\0' + d


def r19(dev, word, d):
    return b'\x19' + bytes(3) + dev.to_bytes(2, 'big') + word.to_bytes(3, 'big') + b'\0' + len(d).to_bytes(3, 'big') + b'\0' + d


def r28(d, kind=1):
    return bytes([0x28, 0, 0, 0, 0, 0x12, 0x34, kind]) + struct.pack('>I', len(d)) + bytes(3) + b'\x99' + d


def dct4(b, kernel):
    """a phone's two files as they really are: a system image as large as its ROM, in its flash banks (with a hole, a repeated part and
    an old file's sum; the 3650 has three), and a small language file that writes the boot block again, so that it starts with the same ROM header"""
    size = b.get('rom') or 0x11E0000                    # the 3650's and 3660's flash is mapped so (ngage.c); their ROMs' sizes are not known here
    img = rom(size, kernel, 0xFF)
    rec = [r21(0, bytes(img[:300]))]
    if b.get('large'):
        # NHL-8: chip 0 is 7 MB, chip 1 is 4 MB at flash 0x02000000, and
        # chip 2 follows it at flash 0x04000000 (src/qemu-ngage/hw/arm/ngage.c).
        low = 0x700000
        img[low - 64:low] = noise(64)               # the first chip's end
        for i, o in enumerate(range(0, low, 0x10000)):
            if o != 0x300000:                       # an erased hole inside chip 0
                rec.append(r14(max(o, 300), bytes(img[max(o, 300):o + 0x10000]), extra=1 if i == 1 else 0))
        rec.insert(3, r14(0x240, bytes(img[0x240:0x300])))                # the same bytes twice
        rec += [b'\x20\0\0' + struct.pack('>H', 5) + b'\0hello']
        for physical, at, length in ((0x02000000, low, 0x400000),
                                     (0x04000000, low + 0x400000, size - low - 0x400000)):
            for o in range(0, length, 0x10000):
                n = min(0x10000, length - o)
                rec.append(r14(physical + o, bytes(img[at + o:at + o + n])))
    else:
        low = min(size, 1 << 24)
        img[low - 64:low] = noise(64)               # the lower bank's end
        up = noise(5000) if size > low else b''
        img[low:low + len(up)] = up
        for i, o in enumerate(range(0, low, 0x10000)):
            if o != 0x700000:                       # the hole
                rec.append(r14(max(o, 300), bytes(img[max(o, 300):o + 0x10000]), extra=1 if i == 1 else 0))
        rec.insert(3, r14(0x240, bytes(img[0x240:0x300])))                # the same bytes twice
        rec += [b'\x20\0\0' + struct.pack('>H', 5) + b'\0hello']
        if up:
            rec += [r14(0x02000000, up[:3000]), b'\x25\x03abc', r14(0x02000000 + 3000, up[3000:] + b'\xff' * (size - low - len(up)))]
    rec += [b'\x26' + bytes(9)]
    # the boot block of the language file: another time, checksum and digest (docs/eka1-ngage-questions.md, Q28)
    boot = bytearray(img[:0x10000])
    for at, n in ((0x84, 8), (0xA8, 4), (0x180, 8), (0x8F00, 24)):
        boot[at:at + n] = noise(n)
    a, c = noise(1200), noise(1024)
    ppm = [r14(0x02330000, a[:600]), r14(0x02330000 + 600, a[600:]), r2e(1, 0x40000, c[:512]), r14(0x02520000, noise(77)), r2e(1, 0x40200, c[512:]),
           r2e(2, 0x40400, noise(512)), r21(0x02600000, noise(300)), r21(0, bytes(boot[:300])), r14(300, bytes(boot[300:]))]
    if b.get('large'):
        ppm.append(r14(0x02700000, noise(500) + b'\xff' * 0x130000))        # 1.3 MB, as the 3650's
    return {'system_image': head() + b''.join(rec), 'language_content_image': head(b'', 0) + b''.join(ppm)}


def dct4_images(d, f):
    src = eka1_extract.choose_rom_source([eka1_extract.load_source(Path(p)) for p in f.values()])         # finds the system image itself
    out = {'ROM.bin': bytes(eka1_extract.reconstruct_rom(src)[0].data)}
    o = Path(os.path.join(d, 'ppm'))
    dct4_extract.extract(Path(f['language_content_image']), o, rom=False)
    out.update(folder(o, 'ppm/'))
    return out


# ---- Nokia's BB5 files (the first ones, with Symbian 8)

def fiasco(records):
    out = b'\xb2' + struct.pack('>I', 6) + bytes(6) + bytes(3)
    for kind, name, to, d in records:
        if kind == 'part':
            desc = bytes(20) + name.encode().ljust(12, b'\0') + bytes(5) + struct.pack('>II', len(d), to)
            out += b'\x5d\x01\x27' + bytes([len(desc)]) + desc
        else:
            desc = bytes(6) + struct.pack('>II', len(d), to)
            out += b'\x54\x01\x17' + bytes([len(desc)]) + desc
        out += b'\x77' + d
    return out


def rofs(magic, base, files, limit):
    """a ROFS: header, entries, then the content; files = (name, data or None, address or None). -> image, addresses"""
    ent = b''
    where = 0x30
    size = sum((0x1E + 2 * len(n) + 3) & ~3 for n, _, _ in files)
    data = b''
    at = []
    for n, d, a in files:
        if a is None:
            a = base + (where + size + 15 & ~15) + len(data)
            data += d + bytes(-len(d) % 16)
        at.append(a)
        e = struct.pack('<H', 0x1E + 2 * len(n)) + hashlib.md5(n.encode()).digest() + bytes([0x1E, 1]) + struct.pack('<II', len(d), a) + bytes([0, len(n)]) + n.encode('utf-16le')
        ent += e + bytes(-len(e) % 4)
    img = bytearray(where + size + 15 & ~15)
    img[where:where + size] = ent
    img += data
    img[0:4] = magic
    struct.pack_into('<I', img, 8, base + 0x30)
    struct.pack_into('<II', img, 0x10, base + where, size)
    struct.pack_into('<I', img, 0x24, len(img))
    struct.pack_into('<I', img, 0x2C, limit)
    return bytes(img), at


def bb5(b, kernel, moved=0):
    size = b.get('rom', 0xC00000)
    img = rom(size, kernel)
    z = zlib.compressobj(9, zlib.DEFLATED, -15)
    stream = z.compress(bytes(0x30) + bytes(img[:size - 0xF000])) + z.flush()
    body = noise(8000)
    limit = 0x20000
    core, at = rofs(b'ROFS', 0, [('one.txt', body[:3000], None), ('two.app', body[3000:], None), ('nothing', b'', 0)], limit)
    first = (b'\xa3\x95\x97\x80' + noise(0x3CC) + stream)[:0x400]
    rest = stream[0x30:]
    rest += b'\xff' * ((0x10000 - 0x400 - len(rest)) % 0x10000) + b'\xff' * 0x10000 + core
    lo = 0x00020400
    chunks = [('data', '', lo + o, rest[o:o + 0x8000]) for o in range(0, len(rest), 0x8000)]
    chunks[1], chunks[2] = chunks[2], chunks[1]                          # the places count, not the order
    c = fiasco([('part', 'OTHER', 0, noise(40)), ('data', '', 0x100, noise(200)), ('part', 'SOS*CORE', lo - 0x400, first)] + chunks)
    x, _ = rofs(b'ROFx', limit, [('one.txt', body[:3000], at[0] - moved), ('two.app', body[3000:], at[1] - 4 * moved), ('new.txt', noise(500), None)], 0)
    v = fiasco([('data', '', 0x01060000, x[:700]), ('data', '', 0x01060000 + 700, x[700:])])
    return {'system_image': c, 'variant': v}


def bb5_images(d, f, user):
    for r in f:
        subprocess.run([sys.executable, os.path.join(ROOT, 'tools/fiasco.py'), f[r], '--out', os.path.join(d, r)], check=True, stdout=subprocess.DEVNULL)

    def part(r, end, start):
        n = [n for n in os.listdir(os.path.join(d, r)) if n.startswith(start) and n.endswith(end)]
        return read(os.path.join(d, r, n[0]))
    image, _, _, files = xzip_core.unpack(part('system_image', '.hdr', 'SOS'), part('system_image', '.bin', 'SOS'))
    nand, _ = rm1_nand.build(files, part('variant', '.bin', '_pre') if 'variant' in f else b'', user)
    return {'ppm/ROM.bin': image, 'ppm/nand.img': nand}


# ---- Series 80 and 90: records with packed images

def sub(tag, d, packed=True, load=0x10600000):
    z = zlib.compressobj(9, zlib.DEFLATED, -15)
    body = z.compress(d) + z.flush() if packed else d
    return struct.pack('<9I', ra2_extract.SUB, 1, 2, len(d), int(packed), 3, len(body), load, load) + tag.encode().ljust(20, b'\0') + body


def a2(b, kernel):
    text = struct.pack('<I', ra2_extract.TEXT) + b'001T CRC Disabled\0'
    fat = b'\xe9\x00\x90EPOC\0\0\0\0' + noise(900)
    core = sub('%s' % ('001C24070606.27(00)' if 'user' in b['need'] else 'V4.10.0 0538 RM-12'), bytes(rom(0x40000, kernel)))
    any_ = sub('001T24070606.27(00)', noise(400), packed=False)
    sets = {}
    for role, keep in b['keep'].items():
        n = max(int(i) for i in keep) + 2
        rec = [r28(b'', 2) if i == 0 else r28(text, 4) if i == n - 1 else r28(any_) for i in range(n)]
        for i, what in keep.items():
            rec[int(i)] = r28({'ROFS': b'ROFS' + noise(500), 'ROFx': b'ROFx' + noise(300), 'FAT': fat, 'C': core, 'RM_12': core,
                               'V': sub('001V24070606.27(18)', noise(600)), 'ID10': sub('Variant ID10', noise(600))}[what])
        sets[role] = head(b'', 0) + b''.join(rec)
    return sets


def a2_images(d, f):
    o = os.path.join(d, 'ppm')
    quiet(ra2_extract.main, [*f.values(), '-o', o])
    return folder(o, 'ppm/')


# ---- the 9210 and 9210i: two 8-bit chips side by side

def lanes(a, b):
    out = bytearray(2 * len(a))
    out[0::2], out[1::2] = a, b
    return bytes(out)


def linda(b, kernel):
    img = rom(b['rom'], kernel, 0xFF)
    img[0x400000 + 0x210:0x400000 + 0x400] = noise(0x1F0)
    img[0x800000:0x800100] = noise(0x100)
    img[0x9D0100:0x9D0180] = noise(0x80)
    rec = []
    for o in range(0, 0x4000, 0x800):
        rec.append(r19(1, o, lanes(img[o:o + 0x800], img[0x400000 + o:0x400000 + o + 0x800])))
    rec.append(r19(8, rae3_extract.DEV8_ROM_BASE, lanes(img[0x800000:0x800100], noise(0x100))))
    rec.append(r14(0x021D0100, bytes(img[0x9D0100:0x9D0180])))
    return {'system_image': head(b'', 0) + b''.join(rec)}


def linda5(b, kernel):
    img = rom(b['rom'], kernel, 0xFF)
    img[0x800000 + 0x300:0x800000 + 0x700] = noise(0x400)
    rec = [r19(1, o, lanes(img[o:o + 0x800], img[0x800000 + o:0x800000 + o + 0x800])) for o in range(0, 0x4000, 0x800)]
    rec += [r14(0x007D0000, noise(256)), r14(0x013A0000, noise(300)), r14(0x017D0000, noise(0x200))]
    return {'system_image': head(b'', 0) + b''.join(rec), 'variant': head(b'', 0) + r14(0x01500000, noise(700)) + r14(0x007E0000, noise(90))}


# ---- Sony Ericsson

def se(b, kernel):
    def pre(addr, d):
        return struct.pack('<II', addr, len(d)) + d + bytes(48)
    out = {'system_image': pre(0x90000000, bytes(rom(0x40000, kernel))), 'rolf': pre(0x91D00000, b'ROLF' + noise(700))}
    if 'lng' in b['need']:
        out['lng'] = pre(0xB0000000, noise(1500))
    else:
        boot = bytearray(noise(4096))
        boot[0:11] = b'\xeb\x3c\x90EPOC\0\0\0\0'
        struct.pack_into('<HBHBHHBH', boot, 11, 512, 8, 1, 2, 512, 0x6000, 0xF8, 96)
        boot[510:512] = b'\x55\xaa'
        out['fat'] = b'\0\0\0\0\x05' + struct.pack('<I', len(boot)) + bytes(boot) + bytes(20)
    return out


def se_images(d, f):
    import semc
    body = {r: semc.prefixed(read(p))[2] for r, p in f.items()}
    out = {'ppm/core/ROM.bin': body['system_image'], 'ppm/rolf.bin': body['rolf']}
    if 'lng' in body:
        out['ppm/lng.bin'] = body['lng']
    if 'fat' in body:
        b = body['fat']
        out['ppm/c.img'] = b + bytes(semc.fat_boot(b)['bytes'] - len(b))
    return out


# ----

def read(p):
    if not os.path.exists(p):
        with gzip.open(p + '.gz', 'rb') as f:           # a file of a phone's real size, nearly all of it blank
            return f.read()
    with open(p, 'rb') as f:
        return f.read()


def unpacked(phone, d):
    """the phone's files (role -> path), those that are kept compressed unpacked into d"""
    with open(os.path.join(OUT, 'expected.json')) as f:
        names = json.load(f)[phone]['files']
    out = {}
    for r, n in names.items():
        out[r] = os.path.join(OUT, phone, n)
        if not os.path.exists(out[r]):
            data = read(out[r])
            out[r] = os.path.join(d, n)
            with open(out[r], 'wb') as f:
                f.write(data)
    return out


def quiet(f, *a):
    import contextlib, io
    with contextlib.redirect_stdout(io.StringIO()):
        return f(*a)


def folder(d, prefix):
    d = str(d)
    return {prefix + n: read(os.path.join(d, n)) for n in pack.image_files(d)}


def images(pid, f):
    """what the Python extractors make of a phone's files: name in the package -> bytes"""
    b = pack.BUILDER[pid]
    with tempfile.TemporaryDirectory() as d:
        k = b['family']
        if k == 'dct4':
            return quiet(dct4_images, d, f)
        if k == 'bb5':
            return bb5_images(d, f, b['user'])
        if k == 'a2':
            return a2_images(d, f)
        if k == 'linda':
            return {'ppm/ROM.bin': rae3_extract.core_rom(read(f['system_image']))}
        if k == 'linda5':
            return {'ppm/ROM.bin': rae3_extract.rae5_image(read(f['system_image']), read(f['variant']) if 'variant' in f else None)}
        return se_images(d, f)


def summary(im):
    return {n: [len(d), hashlib.sha256(d).hexdigest()] for n, d in sorted(im.items())}


SETS = ['ngageqd', 'nokia-3650', 'nokia-3660', 'nokia-6630', 'nokia-6680', 'nokia-9500', 'nokia-7710', 'nokia-9210', 'nokia-9210i', 'se-p800', 'se-p910i']


def make(pid):
    b = dict(pack.BUILDER[pid], large=pid == 'nokia-3650', need=[r.rstrip('?') for r, _ in pack.BUILDER[pid]['files']])
    kernel = pack.eka1_model(pid)['code'][0]
    f = b['family']
    if f == 'bb5':
        return bb5(b, kernel, 12 if pid == 'nokia-6680' else 0)
    return {'dct4': dct4, 'a2': a2, 'linda': linda, 'linda5': linda5, 'se': se}[f](b, kernel)


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    expected = {}
    for pid in SETS:
        rnd.seed(pid)                           # a change of one phone's files leaves the others as they are
        names = {r.rstrip('?'): n.replace('*', '8') for r, n in pack.BUILDER[pid]['files']}
        os.makedirs(os.path.join(OUT, pid))
        with tempfile.TemporaryDirectory() as t:
            paths = {}
            for r, d in make(pid).items():
                paths[r] = os.path.join(t, names[r])
                with open(paths[r], 'wb') as f:
                    f.write(d)
                p = os.path.join(OUT, pid, names[r])
                with open(p + '.gz' if len(d) > 1 << 20 else p, 'wb') as f:
                    f.write(gzip.compress(d, 9, mtime=0) if len(d) > 1 << 20 else d)
            im = images(pid, paths)
            expected[pid] = dict(files={r: names[r] for r in paths}, images=summary(im))
            print('%-12s %8d bytes of files, %d images' % (pid, sum(os.path.getsize(p) for p in paths.values()), len(im)))
    with open(os.path.join(OUT, 'expected.json'), 'w') as f:
        json.dump(expected, f, indent=1)
        f.write('\n')


if __name__ == '__main__':
    main()
