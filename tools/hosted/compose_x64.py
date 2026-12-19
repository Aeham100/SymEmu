"""Build the Nokia 808 hosted-only ROM. The x32 kernel supplies all kernel-side code."""
from pathlib import Path
import os
import shutil
import subprocess
import struct
import sys
import tempfile
import htest

sys.path.insert(0, str(Path(htest.ROOT)/'tools'))
import device
import romcompose as rc

DEVICE = 'nokia-808-rm807'
OUT = Path(htest.ROOT)/'build/hosted/x64'


def modules(profile):
    # Base Syborg extension order from base_syborg.iby, with the profile's omissions.
    extensions = 'lcd.dll elocd.ldd epointer.dll medint.pdd exstart.dll ekeyb.dll mednvmemory.pdd'.split()
    devices = ['euart1.pdd', 'ecomm.ldd', 'pipelib.ldd']
    for line in device.standins_oby(profile):
        kind, name, suffix, *alias = line.split()
        (extensions if kind == 'extension' else devices).append((alias or [name])[0] + '.' + suffix)
    omit = profile['kernel']['omit_baseport']
    return [x for x in extensions if x not in omit], [x for x in devices if x not in omit]


def kernel_image(profile):
    # HostedFindModule resolves by filename. Supply ROM headers and extension links
    # only. No kernel-side ARM code from this image can run on hardware.
    data, rom, files = rc.load(device.paths(profile)['core_flat'])
    base = rom.base
    stock = {f['path'].lower().split('/')[-1]: f for f in files if 'image' in f}
    extensions, drivers = modules(profile)
    out = bytearray(data[:4096])
    entries = []
    offsets = {}
    for name in ['ekern.exe', *extensions, *drivers]:
        suffix = name.split('.')[-1]
        template = {'exe': 'ekern.exe', 'ldd': 'ecomm.ldd', 'pdd': 'medint.pdd', 'dll': 'exstart.dll'}[suffix]
        f = stock[template]
        off = f['addr'] - base
        fields = list(struct.unpack_from('<30I', data, off))
        start = len(out)
        offsets[name] = start
        code = base + start + 128
        fields[4:17] = [code, code, 0, 4, 4, 0, 0, 0, 0, 0, 0, 0, 0]
        kind = 0x80000000 if suffix == 'exe' else 0x20000000 if name in extensions else 0x10000000
        fields[22] = kind | (fields[22] & 0xffff)
        fields[24:26] = [0, 0]
        fields[27] = fields[29] = 0
        out += struct.pack('<30I', *fields) + bytes(12)
        entries.append(('Sys/Bin/' + name, base + start, 132, f['att']))
    dirs, root, addresses = rc.emit_dirs(rc.build_tree(entries), base + len(out))
    out += dirs
    rootlist = base + len(out)
    out += struct.pack('<III', 1, rom.u32(rom.rootlist + 4), root)
    def entry(name):
        return addresses['Sys/Bin/' + name]
    def put(offset, value):
        struct.pack_into('<I', out, offset, value)
    for index, name in enumerate(extensions[:-1]):
        put(offsets[name] + 100, entry(extensions[index+1]))
    put(144, len(out))
    put(148, rootlist)
    put(160, entry('ekern.exe'))
    put(188, 0)
    put(204, 0)
    put(208, entry(extensions[0]))
    return out


def main():
    profile = device.load(DEVICE)
    OUT.mkdir(parents=True, exist_ok=True)
    env = os.environ.copy()
    local = OUT/'toolchain/usr/bin/arm-none-eabi-gcc'
    gcc = str(local) if local.exists() else shutil.which('arm-none-eabi-gcc')
    if gcc:
        env['GCEBE_PREFIX'] = gcc[:-4]
    env['GCEBE_PATCHES'] = str(OUT/'gcebe-patches.txt')
    subprocess.run(['bash', 'src/gcebe/build.sh', '--device', DEVICE], env=env, check=True)
    profile['composition']['patches'] = env['GCEBE_PATCHES']
    kernel = OUT/'kernel.img'
    kernel.write_bytes(kernel_image(profile))
    profile['rom']['omit_patches'].extend(['H-hwrm-hostbridge', 'H-clock-hostbridge', 'H-location-hostbridge',
                                           'H-808-pixel-id'])
    # A running kernel can still have the last image mapped.
    with tempfile.TemporaryDirectory(dir=OUT) as stage:
        image = device.build(profile, 'em-battery', standins=False, out=str(Path(stage)/'hybrid.img'),
                             hosted_kernel=str(kernel))
        for suffix in ('.manifest', '.rofs', ''):
            Path(image + suffix).replace(OUT/('hybrid.img' + suffix))
    image = str(OUT/'hybrid.img')
    directory, args = htest.rom_setup(DEVICE, hosted_image=image)
    if not args:
        raise SystemExit('Missing EUSER stubs in composed image')
    args = args.replace('/rom/', directory + '/')
    # Always use local writable drives. Never point NVPERSIST at a shared seed.
    args = ''.join(line for line in args.splitlines(True) if not line.startswith('nvmem'))
    for drive in profile['board']['drives']:
        if drive['kind'] not in ('nvmem', 'nvmem2'):
            continue
        path = OUT/drive['image']
        if not path.exists():
            size = drive['size']
            with path.open('xb') as f:
                f.truncate(int(size[:-1]) << {'M': 20, 'G': 30}[size[-1]])
        args += f"{drive['kind']} {path}\n"
    (OUT/'hybrid.args').write_text(args)


if __name__ == '__main__':
    main()
