#!/usr/bin/env python3
"""A phone package for the SymEmu app: one .symphone file, made on the PC from your own firmware (docs/symemu/FIRMWARE.md).

  python3 tools/symemu/pack.py --list                      the phones, and which of them are ready to pack here
  python3 tools/symemu/pack.py nokia-n95-8gb-rm320 [-o FILE]

Before that, build or extract the phone the way qembian does it:
  EKA2 phones (Symbian 9.1 and later)   tools/device.py build ID
  EKA1 phones (Symbian 6.0 to 8.1)      the extractors in eka1/tools/
  Nokia 808                             tools/device.py build nokia-808-rm807 --variant camera-hostbridge
Then copy the file to the Android phone and open it in SymEmu ("Add a phone package").

A .symphone file is a zip. For QEMU phones: phone.json first (schema 1: id, name, width, height, args, keys, drives,
files with size and SHA-256), then the files. @BUNDLE@ in args is the installed package, @DATA@ the phone's own writable
directory; the app adds the host side (screen, sound, storage) itself and accepts only the options in OPTIONS. For the
808: the pack of tools/hosted/android/firmware_pack.py (manifest.json and its QSPARSE files).
Packages hold firmware: keep them private.
"""
import argparse
import hashlib
import json
import os
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SCHEMA = 1
# what a package may say to QEMU (PhonePackage.kt has the same list; tests/symemu_pack_test.py compares them)
OPTIONS = ('-M', '-cpu', '-m', '-global', '-kernel', '-dtb', '-bios', '-rtc')
CARD_MB = 1024
HOSTED = 'nokia-808-rm807'

# app id -> (ngage_run.py model, width, height, key set)
EKA1 = {
    'nokia-7650': ('nokia7650', 176, 208, 's60'), 'ngageqd': ('ngageqd', 176, 208, 's60'), 'ngage': ('ngage', 176, 208, 'ngage'),
    'nokia-3650': ('nokia3650', 176, 208, 's60'), 'nokia-3660': ('nokia3660', 176, 208, 's60'),
    'nokia-6600': ('nokia6600', 176, 208, 's60'), 'nokia-3230': ('nokia3230', 176, 208, 's60'),
    'nokia-6260': ('nokia6260', 176, 208, '6260'), 'nokia-6670': ('nokia6670', 176, 208, 's60'),
    'nokia-7610': ('nokia7610', 176, 208, 's60'), 'nokia-6630': ('nokia6630', 176, 208, 'bb5'),
    'nokia-6680': ('nokia6680', 176, 208, 'bb5'), 'nokia-n70': ('nokian70', 176, 208, 'bb5cam'),
    'nokia-n72': ('nokian72', 176, 208, 'bb5cam'), 'nokia-n90': ('nokian90', 352, 416, 'bb5cam'),
    'nokia-9210': ('nokia9210', 640, 200, '9210'), 'nokia-9210i': ('nokia9210i', 640, 200, '9210'),
    'nokia-9500': ('nokia9500', 640, 200, '9500'),
    'nokia-7710': ('nokia7710', 640, 320, '7710'), 'se-p800': ('p800', 208, 320, 'p910'),
    'se-p900': ('p900', 208, 320, 'p910'), 'se-p910i': ('p910i', 208, 320, 'p910'),
}

DIGITS = {str(i): str(i) for i in range(10)}
LETTERS = {c: c for c in 'abcdefghijklmnopqrstuvwxyz'}
ARROWS = {'up': 'up', 'down': 'down', 'left': 'left', 'right': 'right'}
S60 = dict(DIGITS, **ARROWS, lsk='f1', rsk='f2', call='f3', end='f4', menu='f5', ok='ret', clear='backspace', edit='shift',
           power='f12', star='kp_multiply', hash='f10')
BB5 = dict(S60, edit='f6', hash='f8')
del BB5['power']                       # ekeyp's matrix has no power key (nokia6630_keys.h)
QWERTY = dict(DIGITS, **ARROWS, **LETTERS, space='spc', enter='ret', clear='backspace', shift='shift', ctrl='ctrl', esc='esc',
              tab='tab', comma='comma', dot='dot')
KEYS = {
    's60': S60, 'ngage': dict(S60, music='f7', radio='f6'), '6260': dict(S60, volup='f7', voldown='f8'), 'bb5': BB5,
    'bb5cam': dict(BB5, camera='f10'),
    '9210': dict(QWERTY, cmd1='f1', cmd2='f2', cmd3='f3', cmd4='f4', menu='f9', app1='f5', app2='f6', app3='f7', app4='f8',
                 app5='f11', app6='f12', app7='insert', app8='delete'),
    '9500': dict(QWERTY, cmd1='f9', cmd2='f10', cmd3='f11', cmd4='f12', menu='menu', fn='alt', app1='f1', app2='f2', app3='f3',
                 app4='f4', app5='f5', app6='f6', app7='f7', app8='f8', star='kp_multiply', hash='backslash'),
    '7710': dict(ARROWS, ok='ret', menu='f1', app1='f2', call='f3', end='f4', clear='esc'),
    'p910': dict(DIGITS, up='up', down='down', ok='ret', clear='backspace', side='f8', star='kp_multiply', hash='backslash',
                 lsk='f5', rsk='f7'),
}
# the QWERTY phones' keymap.toml names -> the app's (KeypadView.kt)
QNAMES = {'qspace': 'space', 'qenter': 'enter', 'qshift': 'shift', 'qshiftr': 'shift_r', 'qfn': 'fn', 'qfnr': 'fn_r', 'qctrl': 'ctrl',
          'qcomma': 'comma', 'qdot': 'dot', 'qtab': 'tab', 'back': 'clear'}

# The app's Firmware Builder makes the EKA1 packages on the Android device itself: the flash files it takes, per phone. The names are
# the files the boards were written against (docs/devices/); `app_assets` writes this table for the app. rom: the ROM header's size;
# the kernel's address comes from ngage_run.MODELS (a ROM with EKern.exe elsewhere is another firmware version).
# Each part of a firmware has its own id: system_image, language_content_image (a DCT4 phone's PPM), variant, user, ... A * in a name
# stands for any letters: the 3660's system image is not named in qembian's notes, only its language file is.
# keep: the records the 9500's board reads: number -> what its tag or content must hold.
SHA = {
    'RM1_6.050340_B4.C0R': '5fa64f072c060646cde277560bc2c6bb11cddbcef75b1a5d04e7be212b4cae3a',
    'RM1_6.050340.v27': 'ce31ab3101d19a2e0aaf2a58a3c71d813f713d59138c9c2ce1d58b15127d0ee4',
    'RM84_51003301.C0': 'b74582bd8052906ae9d7b22a53b6b01a86b574fb11493da70a3099bc4776af4f',
    'RM84_51003301.V05': 'e6893e9f19fd1a93e0b36136fa89d61c174233bb29328fe1f6cd15051337e190',
    'RM180_50819401.C0': '5359d7baa5a237a0e5bffa45e36d76a9300e9b29af18bd8c5a4f3fea3a2ed508',
    'RM180_50819401.V05': '790c9450ec01ec07abbf4de0f49fc7b639e7bdaab750d2e32dcf250ddcf83b63',
    '5060773_RM42.C0': '09d391c5d4cc2361d7ff5d6c5939ef9e988b2ac9c878ed13e590c2feee9696a9',
    '5060773_RM42.V05': '5171868a96f650da45aba327a71b0239676951743fbfec8e9d582c7683121a32',
}
BUILDER = {
    'nokia-7650': dict(family='dct4', rom=0xF00000, files=[('system_image', 'NHL23250.6C1'), ('language_content_image', 'NHL23250.677')]),
    'ngageqd': dict(family='dct4', rom=0x1170000, files=[('system_image', 'RH2941.0C1'), ('language_content_image', 'RH2941.026')]),
    'ngage': dict(family='dct4', rom=0x11C0000, files=[('system_image', 'nem440.3c1'), ('language_content_image', 'nem440.326')]),
    'nokia-3650': dict(family='dct4', files=[('system_image', 'NHL83041.7C1'), ('language_content_image', 'NHL83041.726')]),
    'nokia-3660': dict(family='dct4', files=[('system_image', 'NHL83050.*C1'), ('language_content_image', 'NHL83050.826')]),
    'nokia-6600': dict(family='dct4', rom=0x1600000, files=[('system_image', 'NHL105530.C1'), ('language_content_image', 'NHL105530.26')]),
    'nokia-3230': dict(family='dct4', rom=0x1B00000, files=[('system_image', 'RM51PE507170.C1'), ('language_content_image', 'RM51PE507170.26')]),
    'nokia-7610': dict(family='dct4', rom=0x1900000, files=[('system_image', 'RH51_52_67_68PE706420.C1'), ('language_content_image', 'RH51PE706420.26')]),
    'nokia-6670': dict(family='dct4', rom=0x1900000, files=[('system_image', 'RH51_52_67_68PE706420.C1'), ('language_content_image', 'RH67PE706420.26')]),
    'nokia-6260': dict(family='dct4', rom=0x1D00000, files=[('system_image', 'RM25PE505360.C1'), ('language_content_image', 'RM25PE505360.26')]),
    'nokia-6630': dict(family='bb5', rom=0xC00000, user=0x1000000, files=[('system_image', 'RM1_6.050340_B4.C0R'), ('variant?', 'RM1_6.050340.v27')]),
    'nokia-6680': dict(family='bb5', user=0x1000000, files=[('system_image', 'RM36_5.050440_B5.C0R'), ('variant?', 'RM36_5.050440.v27')]),
    'nokia-n70': dict(family='bb5', user=0x2600000, files=[('system_image', 'RM84_51003301.C0'), ('variant?', 'RM84_51003301.V05')]),
    'nokia-n72': dict(family='bb5', user=0x2600000, files=[('system_image', 'RM180_50819401.C0'), ('variant?', 'RM180_50819401.V05')]),
    'nokia-n90': dict(family='bb5', user=0x2600000, files=[('system_image', '5060773_RM42.C0'), ('variant?', '5060773_RM42.V05')]),
    'nokia-9500': dict(family='a2', rom=0x1200000, files=[('system_image', 'RA2n6270.c01'), ('variant', 'RA2n6270.l18'), ('user', 'RA2n6270.u18')],
                       keep={'system_image': {'01': 'C', '02': 'ROFS'}, 'variant': {'09': 'V', '06': 'ROFx'}, 'user': {'01': 'FAT'}}),
    'nokia-7710': dict(family='a2', rom=0x1B00000, files=[('system_image', 'RM12mPR4.10.0.c1u'), ('variant', 'RM12mPR4.10.0.V10')],
                       keep={'system_image': {'06': 'RM_12', '08': 'ROFS', '05': 'FAT'}, 'variant': {'02': 'ID10'}}),
    'nokia-9210': dict(family='linda', rom=0xBD0000, files=[('system_image', 'RAE33004.130')]),
    'nokia-9210i': dict(family='linda5', rom=0xFD0000, files=[('system_image', 'RAE53006.000'), ('variant?', 'RAE53006.00A')]),
    'se-p800': dict(family='se', rom=0x1000000, files=[('system_image', 'P800_Symbian_CXC162001_R2D02.sym.bin'),
                                                      ('rolf', 'P800_Language_5_Rolf_File.RLF.bin'), ('lng', 'P800_Language_5_EN.LNG.bin')]),
    'se-p900': dict(family='se', files=[('system_image', 'P900_R5B02_Symbian.bin'), ('rolf', 'P900_EMEA2_Rolf_File.RLF.bin'),
                                        ('fat', 'P900_EMEA2_IT_FR_DE.LNG.bin')]),
    'se-p910i': dict(family='se', rom=0x1B00000, files=[('system_image', 'P910i_R5B01_EU-EMEA-APAC_Symbian.bin'), ('rolf', 'EAST-EMEA_Rolf_File.bin'),
                                                        ('fat', 'EAST-EMEA_HU_RU_TR_PL_CS.bin')]),
}


class PackError(Exception):
    pass


def eka2_keys(keymap):
    """keymap.toml's keys -> the app's name: the first host key"""
    out = {}
    for k in keymap.get('keys', []):
        host = k.get('host') or []
        name = k['key']
        name = QNAMES.get(name, name[1] if re.fullmatch(r'q[a-z]', name) else name)
        if host:
            out.setdefault(name, host[0])
    return out


class Bundle:
    """the files of a package: a source path -> its name in the zip"""

    def __init__(self):
        self.files = {}                 # name -> path

    def take(self, path, sub=''):
        path = os.path.abspath(path)
        base = sub + re.sub(r'[^\w.-]', '_', os.path.basename(path))
        name, n = base, 1
        while self.files.get(name, path) != path:
            name, n = '%s%d-%s' % (sub, n, base[len(sub):]), n + 1
        self.files[name] = path
        return '@BUNDLE@/' + name


def fix_args(args, bundle):
    """device.py's arguments with every file taken into the bundle, without what the app adds or cannot do"""
    out, i = [], 0
    while i < len(args):
        opt = args[i]
        val = args[i + 1] if i + 1 < len(args) else None
        i += 2
        if opt == '-nic':               # no user-mode network in the Android build
            continue
        if opt not in OPTIONS or val is None:
            raise PackError('unexpected QEMU option %s' % opt)
        head, eq, path = val.partition('=')
        if val.startswith('/'):
            val = bundle.take(val)
        elif eq and path.startswith('/'):
            if not os.path.isfile(path):        # (the reply table of a phone without one, for example)
                continue
            val = head + '=' + bundle.take(path)
        out += [opt, val]
    return out


def eka2(pid, bundle):
    import tomllib
    sys.path.insert(0, os.path.join(ROOT, 'tools'))
    os.environ['SYBORG_DEVICE'] = pid
    import device as dm
    prof = dm.load(pid)
    p = dm.paths(prof)
    if not os.path.exists(p['rom']):
        raise PackError('no ROM: python3 tools/device.py build %s' % pid)
    args = fix_args(dm.qemu_args(prof, p['rom']) + ['-kernel', p['rom'], '-dtb', p['dtb']], bundle)
    if os.path.exists(p['rom'] + '.rofs'):      # the ROFS the board finds beside the ROM
        bundle.files[os.path.basename(p['rom']) + '.rofs'] = p['rom'] + '.rofs'
    c_img = os.path.join(p['dir'], 'gen', 'symemu-c.img')
    os.makedirs(os.path.dirname(c_img), exist_ok=True)
    if not os.path.exists(c_img):
        import subprocess
        subprocess.check_call([sys.executable, os.path.join(ROOT, 'tools', 'device.py'), 'drive-image', pid, '--kind', 'nvmem', '--out', c_img])
    bundle.files['c.img'] = c_img
    with open(dm.device_file(prof, 'keymap.toml'), 'rb') as f:
        keys = eka2_keys(tomllib.load(f))
    d = dm.get(prof, 'board.display', {})
    return dict(name=prof.get('name', pid), width=d.get('width', 240), height=d.get('height', 320), args=args, keys=keys,
                drives=[{'file': 'nvmemory.img', 'from': 'c.img'}, {'file': 'nvmemory2.img', 'size_mb': CARD_MB}])


def eka1_model(pid):
    sys.path.insert(0, os.path.join(ROOT, 'eka1', 'tools'))
    import ngage_run
    return ngage_run.MODELS[EKA1[pid][0]]


def image_files(d):
    """what a board may read below its ppm= directory: images, one directory level down at most"""
    out = []
    for sub, _, names in os.walk(d):
        rel = os.path.relpath(sub, d)
        if rel.count(os.sep) or rel.startswith('..') or rel == 'blocks':       # blocks/: dct4_extract.py's single records
            continue
        for n in sorted(names):
            if n.endswith(('.bin', '.img')) and n != 'header.bin':
                out.append(('' if rel == '.' else rel + '/') + n)
    return sorted(out)


def eka1(pid, bundle):
    machine, w, h, kset = EKA1[pid]
    m = eka1_model(pid)
    if not os.path.exists(m['rom']):
        raise PackError('no ROM at %s: extract the firmware first (docs/eka1-ngage.md)' % os.path.relpath(m['rom'], ROOT))
    if not os.path.isdir(m['ppm']):
        raise PackError('no images at %s: extract the firmware first (docs/eka1-ngage.md)' % os.path.relpath(m['ppm'], ROOT))
    for n in image_files(m['ppm']):
        bundle.files['ppm/' + n] = os.path.join(m['ppm'], n)
    rom = next(('@BUNDLE@/' + n for n, p in bundle.files.items() if os.path.realpath(p) == os.path.realpath(m['rom'])), None)
    mach = m['machine'] + ',ppm=@BUNDLE@/ppm,flash=@DATA@/flash.bin'
    if os.path.exists(m['isi']):
        mach += ',isi=' + bundle.take(str(m['isi']))
    return dict(name=pid, width=w, height=h, args=['-M', mach, '-bios', rom or bundle.take(str(m['rom'])), '-rtc', 'base=localtime'],
                keys=KEYS[kset], drives=[])


def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def write(pid, info, bundle, out):
    files = [{'name': n, 'size': os.path.getsize(p), 'sha256': sha256(p)} for n, p in sorted(bundle.files.items())]
    phone = dict(schema=SCHEMA, id=pid, **info, files=files)
    tmp = out + '.part'
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        z.writestr('phone.json', json.dumps(phone, indent=1))
        for n, p in sorted(bundle.files.items()):
            z.write(p, n)
    os.replace(tmp, out)
    return phone


def hosted(out, variant):
    sys.path.insert(0, os.path.join(ROOT, 'tools', 'hosted', 'android'))
    import firmware_pack
    d = os.path.join(firmware_pack.OUT, HOSTED)
    firmware_pack.pack(HOSTED, variant, d)
    man = json.load(open(os.path.join(d, 'manifest.json')))
    tmp = out + '.part'
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        z.write(os.path.join(d, 'manifest.json'), 'manifest.json')
        for f in man['files']:
            z.write(os.path.join(d, f['pack']), f['pack'])
    os.replace(tmp, out)


def eka2_ids():
    import tomllib
    out = []
    for n in sorted(os.listdir(os.path.join(ROOT, 'models'))):
        if n != HOSTED and os.path.exists(os.path.join(ROOT, 'models', n, 'model.toml')):
            out.append(n)
    return out


def app_assets(d):
    """the Firmware Builder's data for the app: one table and the answers of the phones' radio parts"""
    os.makedirs(d, exist_ok=True)
    phones = []
    tables = set()
    for pid, b in BUILDER.items():
        machine, w, h, kset = EKA1[pid]
        m = eka1_model(pid)
        isi = os.path.basename(str(m['isi'])) if os.path.exists(m['isi']) else None
        if isi:
            tables.add(isi)
        files = [dict({'role': r.rstrip('?'), 'name': n}, **({'optional': True} if r.endswith('?') else {}), **({'sha256': SHA[n]} if n in SHA else {}))
                 for r, n in b['files']]
        p = dict(id=pid, machine=machine, width=w, height=h, family=b['family'], kernel='%08x' % m['code'][0], files=files, keys=KEYS[kset])
        p.update({k: v for k, v in (('isi', isi), ('rom', b.get('rom')), ('user', b.get('user')), ('keep', b.get('keep'))) if v})
        phones.append(p)
    out = {'builder.json': '{"schema": %d, "phones": [\n%s\n]}\n' % (SCHEMA, ',\n'.join(json.dumps(p) for p in phones))}
    for n in sorted(tables):
        with open(os.path.join(ROOT, 'src', 'qemu-ngage', n)) as f:
            out[n] = f.read()
    for n, t in out.items():
        with open(os.path.join(d, n), 'w') as f:
            f.write(t)
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0], epilog='See docs/symemu/FIRMWARE.md.')
    ap.add_argument('phone', nargs='?')
    ap.add_argument('-o', '--out')
    ap.add_argument('--variant', default='camera-hostbridge', help='the 808 ROM variant (default: %(default)s)')
    ap.add_argument('--app-assets', metavar='DIR', help="write the app's Firmware Builder tables (android-hosted/app/src/main/assets/builder)")
    ap.add_argument('--list', action='store_true')
    a = ap.parse_args()
    if a.app_assets:
        print('%s: %s' % (a.app_assets, ', '.join(app_assets(a.app_assets))))
        return 0
    if a.list or not a.phone:
        for pid in sorted(EKA1):
            print('%-24s %s' % (pid, 'ready' if os.path.exists(eka1_model(pid)['rom']) else 'no firmware extracted'))
        for pid in eka2_ids():
            print('%-24s needs tools/device.py build %s' % (pid, pid))
        print('%-24s needs tools/device.py build %s' % (HOSTED, HOSTED))
        return 0
    out = os.path.abspath(a.out or os.path.join(ROOT, 'build', 'symemu', 'phones', a.phone + '.symphone'))
    os.makedirs(os.path.dirname(out), exist_ok=True)
    try:
        if a.phone == HOSTED:
            hosted(out, a.variant)
        elif a.phone in EKA1:
            b = Bundle()
            write(a.phone, eka1(a.phone, b), b, out)
        elif a.phone in eka2_ids():
            b = Bundle()
            write(a.phone, eka2(a.phone, b), b, out)
        else:
            raise PackError('unknown phone %s (--list)' % a.phone)
    except PackError as e:
        sys.exit('%s: %s' % (a.phone, e))
    print('%s: %.0f MB. Copy it to your Android phone and open it in SymEmu.' % (out, os.path.getsize(out) / 1e6))
    return 0


if __name__ == '__main__':
    sys.exit(main())
