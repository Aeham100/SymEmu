#!/usr/bin/env python3
"""Build and run the freestanding AMD64 loader and x32 hosted tests directly on Linux."""
import argparse
import os
import sys
import subprocess
from pathlib import Path
import htest as ht

H = Path(ht.SRC)
OUT = Path(ht.OUT) / 'x64'
N = H / 'nucleus'
X = H / 'xlat'
COMMON = ['gcc', '-g', '-O2', '-ffreestanding', '-fno-stack-protector', '-fno-builtin',
          '-mno-red-zone', '-Wno-misleading-indentation', '-mgeneral-regs-only', '-Wall', '-Wextra', '-Wno-unused-parameter']
IMAGE = COMMON + ['-mx32', '-fno-pie', '-fno-pic', '-fno-exceptions', '-fno-omit-frame-pointer',
                  '-fno-unwind-tables', '-fno-asynchronous-unwind-tables', '-I', H/'rt', '-I', H/'rt/x64']


def loader():
    dirs = [N, H/'guest', *(X/d for d in ('decode', 'ir', 'helpers', 'a64', 'x64'))]
    sources = [N/f for f in ('nucleus.c', 'nu_probe.c', 'nu_check.c', 'x64/start-x64.S', 'x64/nu_x64.c')]
    sources += [X/f for f in ('decode/xd_decode.c', 'ir/xi.c', 'ir/xi_lift.c', 'helpers/xh_int.c',
                              'helpers/xh_vfp.c', 'a64/xb_a64_helpers.c', 'x64/xb_x64_emit.c')]
    exe = OUT/'nucleus'
    headers = [p for d in dirs for p in d.glob('*.h')] + list((X/'decode/gen').glob('*')) + [H/'rt/x64/syscall.h']
    if ht.newer(exe, sources + headers + [__file__]):
        subprocess.run(COMMON + ['-std=c11', '-DNU_X64_LOADER', '-Werror', '-fPIE', '-nostdlib', '-static-pie', '-Wl,-z,noexecstack',
                                 '-o', exe] + [a for d in dirs for a in ('-I', d)] + sources, check=True)
    return exe


def obj(src, flags=()):
    src = Path(src)
    o = OUT/(src.parent.name + '_' + src.name + '.o')
    if ht.newer(o, [src, __file__] + list((H/'rt').glob('**/*.h')) + list(N.glob('*.h')) + ht.nk_headers()):
        subprocess.run(IMAGE + list(flags) + ['-c', src, '-o', o], check=True)
    return o


def link(name, objs, nucleus):
    image, exe = OUT/(name + '.img'), OUT/name
    if ht.newer(image, objs):
        subprocess.run(['ld', '-m', 'elf32_x86_64', '-static', '-e', '_start', '-Ttext-segment=' + ht.IMAGE_BASE,
                        '-z', 'noexecstack', '-o', image, *objs], check=True)
    ht.combine(nucleus, image, exe)
    return exe


def nanokernel():
    if not Path(ht.EKA).is_dir() or not Path(ht.EINC).is_dir():
        raise SystemExit('Missing EKA2 tree or PDK headers in build/epocroot')
    nk = H/'nkern/linux'
    flags = ht.kernel_flags_a64()
    srcs = [ht.fixed_source(str(Path(ht.EKA)/'nkern'/(n+'.cpp'))) for n in ht.NKERN_GENERIC]
    srcs += sorted(nk.glob('*.cpp')) + sorted((nk/'x64').glob('*.cpp'))
    return [obj(p, flags) for p in srcs] + [obj(nk/'x64/resume.S')]


def kernel_headers():
    root = Path(ht.ROOT)
    k = Path(ht.EKA)/'kernel'
    table = k/'execpers_map.h'
    maps = sorted((root/'personalities').glob('*/exec.map'))
    generator = root/'tools/personality/gen_exec_map.py'
    if (not table.exists() or 'EXEC92_MAX_FAST' not in table.read_text()
            or any(f.stat().st_mtime > table.stat().st_mtime for f in [generator, k/'execs.txt', *maps])):
        subprocess.run([sys.executable, '-I', generator, k/'execs.txt', table,
                        *(f'{m.parent.name}={m}' for m in maps)], check=True)
    keys = root/'build/epocroot/sf/adapt/qemu/baseport/syborg/keyboard/syborg_keyboard_map.h'
    if not keys.exists():
        keys.write_bytes(subprocess.check_output([sys.executable, root/'tools/device.py', 'gen',
                                                  'keymap-header', ht.DEVICE]))
    return [table, keys]


def run_env(name, stock):
    if name not in ('kn_boot', 'kn_efile') or os.getenv('ROM_ARGS'):
        return None
    hybrid = Path(ht.ROOT)/'build/hosted/x64/hybrid.args'
    if not stock and hybrid.exists():
        return dict(os.environ, ROM_ARGS=str(hybrid))
    directory, args = ht.rom_setup(ht.DEVICE, stock_core=stock)
    if not args and name == 'kn_boot' and not stock:
        directory, args = ht.rom_setup(ht.DEVICE, stock_core=True)
    if not args:
        raise SystemExit('Missing 808 ROM. Import the firmware for kn_boot or compose the hybrid for kn_efile.')
    args = args.replace('/rom/', directory + '/')
    if ht.SEED_SHARE:
        args = args.replace('/seed/', str(ht.SEED_SHARE) + '/')
    path = OUT/(name + '.args')
    path.write_text(args)
    print(args.splitlines()[0], flush=True)
    return dict(os.environ, ROM_ARGS=str(path))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('tests', nargs='*')
    parser.add_argument('--stock-core', action='store_true', help='use the original 808 core (kn_efile needs hybrid drivers to finish)')
    parser.add_argument('--build-only', action='store_true')
    args = parser.parse_args()
    OUT.mkdir(exist_ok=True, parents=True)
    ht.KCPU = 'x64'
    ht.DEVICE = 'nokia-808-rm807'
    nucleus = loader()
    rt = [obj(H/'rt'/p) for p in ('hrt.c', 'x64/start.S', 'x64/hrt_cpu.c')]
    tests = {p.stem: p for d in (H/'tests', H/'tests/x64') for p in d.glob('[nt]*.c*')
             if not p.read_text().startswith('// htest-arch: arm')}
    failures = []
    nk = []
    selected = [n for n in args.tests if n.startswith('kn_')]
    if selected:
        nk = nanokernel()
        (OUT/'obj').mkdir(exist_ok=True)
        def link_kernel(o, name, objs):
            return link(name, [o, *objs], nucleus)
        headers = kernel_headers() + list((H/'rt').glob('**/*.h')) + [Path(__file__)]
        ht.kernel_layer(str(OUT), list(map(str, rt)), list(map(str, nk)), headers,
                        link_kernel, list(map(str, IMAGE)), selected)
        tests.update({p.stem: p for p in (H/'tests').glob('kn_*.cpp')})
    for name in args.tests or sorted(tests):
        if name not in tests:
            parser.error('unknown test ' + name)
        if name.startswith('kn_'):
            exe = OUT/name
        else:
            exe = None
        kernel = name.startswith('nk_')
        if kernel and not nk:
            nk = nanokernel()
        if not exe:
            test = obj(tests[name], ht.kernel_flags_a64() if kernel else [])
            exe = link(name, [test, *(nk if kernel else []), *rt], nucleus)
        if not args.build_only:
            print(name, flush=True)
            try:
                timeout = 30
                if name == 'kn_efile':
                    timeout += int(os.getenv('PROBE_MS', '0'), 16) / 1000
                if subprocess.run([exe], env=run_env(name, args.stock_core), timeout=timeout).returncode:
                    failures.append(name)
            except subprocess.TimeoutExpired:
                failures.append(name)
    if failures:
        raise SystemExit('failed: ' + ', '.join(failures))


if __name__ == '__main__':
    main()
