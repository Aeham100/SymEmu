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
        if rel.count(os.sep) or rel.startswith('..'):
            continue
        for n in sorted(names):
            if n.endswith(('.bin', '.img')):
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


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0], epilog='See docs/symemu/FIRMWARE.md.')
    ap.add_argument('phone', nargs='?')
    ap.add_argument('-o', '--out')
    ap.add_argument('--variant', default='camera-hostbridge', help='the 808 ROM variant (default: %(default)s)')
    ap.add_argument('--list', action='store_true')
    a = ap.parse_args()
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
