#!/usr/bin/env python3
"""setup-hosted-epocroot: the EPOCROOT for the hosted kernel (libsymbian*.so) from GitHub sources only.

scripts/setup-epocroot.sh builds the full EPOCROOT (Raptor, the 2009 ARM compiler, the Symbian PDK 4.0a from
archive.org) needed to compose phone ROMs. The hosted kernel needs much less: the EPL kernel sources, our baseport and
patches, and the exported headers. This script assembles just that from the Symbian Foundation's EPL mirrors:

  build/epocroot/epoc32/include/        public API headers (SymbianSource/oss.API_REF.Public_API), then every header
                                        the kernel package exports itself (PRJ_EXPORTS of its bld.inf files)
  build/epocroot/sf/os/kernelhwsrv/     the kernel, patched as setup-epocroot.sh patches it
  build/epocroot/sf/adapt/qemu/         the Syborg baseport, patched
  build/epocroot/sf/os/graphics/...     the surface manager driver

  scripts/setup-hosted-epocroot.py [--force] [--external DIR] [--device ID]

Do not run it over an EPOCROOT made by setup-epocroot.sh (it refuses): the PDK's headers are the reference there.
"""
import argparse
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
E = os.path.join(ROOT, 'build/epocroot')
STAMP = os.path.join(E, '.hosted-only')
INC = os.path.join(E, 'epoc32/include')
PACKAGES = ('oss.API_REF.Public_API', 'oss.FCL.sf.os.kernelhwsrv', 'oss.FCL.sf.adapt.Qemu', 'oss.FCL.sf.os.graphics')
# the export-path macros of platform_paths.hrh the kernel package uses
LAYERS = {'SYMBIAN_OS_LAYER_PUBLIC_EXPORT_PATH': '', 'SYMBIAN_OS_LAYER_PLATFORM_EXPORT_PATH': 'platform/'}


def pins():
    """sources.lock: {directory: (url, commit)}"""
    out = {}
    for line in open(os.path.join(ROOT, 'sources.lock')):
        w = line.split()
        if len(w) == 4 and w[0] == 'git':
            out[w[1]] = (w[2], w[3])
    return out


def fetch(external):
    lock = pins()
    for name in PACKAGES:
        url, commit = lock[name]
        d = os.path.join(external, name)
        if os.path.isdir(os.path.join(d, '.git')):
            have = subprocess.run(['git', '-C', d, 'rev-parse', 'HEAD'], capture_output=True, text=True).stdout.strip()
            if have == commit:
                continue
        print('>> fetching %s %s' % (name, commit[:12]), flush=True)
        os.makedirs(d, exist_ok=True)
        subprocess.run(['git', 'init', '-q', d], check=True)
        subprocess.run(['git', '-C', d, 'fetch', '-q', '--depth', '1', url, commit], check=True)
        subprocess.run(['git', '-C', d, 'checkout', '-q', '--force', 'FETCH_HEAD'], check=True)


def copy(src, dst):
    if os.path.isdir(dst):
        return
    print('>> copying %s' % os.path.relpath(dst, ROOT), flush=True)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copytree(src, dst, symlinks=True, ignore=shutil.ignore_patterns('.git'))


def apply_patches(pkg, dirs):
    """the same order and stamp file as setup-epocroot.sh: by file name across the directories, each once"""
    stamp = os.path.join(pkg, '.patches-applied')
    done = set(open(stamp).read().split()) if os.path.exists(stamp) else set()
    todo = sorted((n, os.path.join(d, n)) for d in dirs if os.path.isdir(d) for n in os.listdir(d) if n.endswith('.patch'))
    for name, path in todo:
        if name in done:
            continue
        with open(path, 'rb') as f:
            r = subprocess.run(['patch', '-d', pkg, '-p1', '--forward', '-s'], stdin=f, capture_output=True, text=True)
        if r.returncode:
            sys.exit('patch %s failed:\n%s%s' % (name, r.stdout, r.stderr))
        with open(stamp, 'a') as f:
            f.write(name + '\n')
    print('>> %d patches on %s' % (len(todo), os.path.relpath(pkg, ROOT)))


def find_nocase(path):
    """path, or the file that differs from it in letter case only (Symbian's build ran on Windows)"""
    if os.path.exists(path):
        return path
    d, n = os.path.split(path)
    if d and not os.path.isdir(d):
        d = find_nocase(d)
        if d is None:
            return None
    for x in os.listdir(d):
        if x.lower() == n.lower():
            return os.path.join(d, x)
    return None


def exports(inf):
    """(source file, destination below epoc32/include) for each PRJ_EXPORTS line of a bld.inf; #if blocks are taken
    whole (the kernel package guards alternatives of one header only by SYMBIAN_OLD_EXPORT_LOCATION and .zip files)"""
    section, text = '', re.sub(r'/\*.*?\*/', '', open(inf, errors='ignore').read(), flags=re.S)
    for line in text.splitlines():
        line = line.split('//')[0].strip()
        if not line or line.startswith('#'):
            continue
        if line.lower().startswith('prj_'):
            section = line.lower()
            continue
        if section != 'prj_exports' or line.startswith(':'):
            continue
        m = re.match(r'(\S+)\s+(\w+)\s*\(\s*([^)]*?)\s*\)\s*$', line)
        if not m or m.group(2) not in LAYERS:
            continue
        src = os.path.normpath(os.path.join(os.path.dirname(inf), m.group(1).replace('\\', '/')))
        dst = m.group(3).replace('\\', '/')
        if dst == '' or dst.endswith('/'):
            dst += os.path.basename(src)
        yield src, LAYERS[m.group(2)] + dst


def export_headers(pkg):
    """copy a package's own PRJ_EXPORTS over the public API headers. A header the package exports to platform/ must not
    stay in the public directory too: the API mirror is older, comes first in the search path and would hide it
    (hal_data.h without EDigitiserOrientation_default)."""
    n, missing, public, platform = 0, [], set(), set()
    for d, _dirs, names in sorted(os.walk(pkg)):
        for name in sorted(names):
            if not name.lower().endswith('.inf'):
                continue
            for src, dst in exports(os.path.join(d, name)):
                real = find_nocase(src)
                if real is None or os.path.isdir(real):
                    missing.append(src)
                    continue
                out = os.path.join(INC, dst.lower())       # Raptor lower-cases what it exports; the sources include so
                os.makedirs(os.path.dirname(out), exist_ok=True)
                shutil.copyfile(real, out)
                n += 1
                (platform if dst.startswith('platform/') else public).add(dst.lower())
                if dst != dst.lower():                     # and the name as written, for sources that keep the case
                    alias = os.path.join(INC, dst)
                    os.makedirs(os.path.dirname(alias), exist_ok=True)
                    shutil.copyfile(real, alias)
    for dst in platform:
        rel = dst[len('platform/'):]
        old = None if rel in public else find_nocase(os.path.join(INC, rel))
        if old:
            os.remove(old)
    print('>> %d headers exported from %s (%d listed but absent)' % (n, os.path.relpath(pkg, ROOT), len(missing)))


def generate_execs(khw):
    """exec_enum.h, exec_user.h and exec_kernel.h: the user/kernel call tables, made from execs.txt by the kernel's own
    genexec.pl (Raptor's base/genexec step). The script asks for cpp options GCC dropped, so it gets today's names."""
    kdir = os.path.join(khw, 'kernel/eka/kernel')
    out = os.path.join(INC, 'platform')
    os.makedirs(os.path.join(out, 'kernel'), exist_ok=True)
    text = open(os.path.join(kdir, 'genexec.pl'), encoding='latin-1').read()
    fixed = text.replace('cpp -I- -I. -lang-c++ ', 'cpp -undef -nostdinc -x c++ -I. ')
    if fixed == text:
        sys.exit('genexec.pl: its cpp command line changed')
    script = os.path.join(E, 'genexec.pl')
    open(script, 'w', encoding='latin-1').write(fixed)
    subprocess.run(['perl', script, '-i', 'execs.txt', '-e', os.path.join(out, 'exec_enum.h'),
                    '-u', os.path.join(out, 'exec_user.h'), '-k', os.path.join(out, 'kernel/exec_kernel.h')],
                   cwd=kdir, check=True)
    n = len(re.findall(r'^\s*EExec\w+ = \d+', open(os.path.join(out, 'exec_enum.h')).read(), flags=re.M))
    if n < 250:
        sys.exit('genexec.pl made only %d execs' % n)
    # each Symbian version's call numbers -> this kernel's handlers (as tools/device.py build does)
    subprocess.run([sys.executable, '-I', os.path.join(ROOT, 'tools/personality/gen_exec_map.py'),
                    os.path.join(kdir, 'execs.txt'), os.path.join(kdir, 'execpers_map.h')]
                   + ['%s=personalities/%s/exec.map' % (p, p) for p in sorted(os.listdir(os.path.join(ROOT, 'personalities')))
                      if os.path.isfile(os.path.join(ROOT, 'personalities', p, 'exec.map'))], cwd=ROOT, check=True)
    print('>> %d kernel calls generated from execs.txt' % n)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--force', action='store_true', help='remove build/epocroot first')
    ap.add_argument('--external', default=os.path.join(ROOT, 'external'), help='where the pinned checkouts are')
    ap.add_argument('--device', default='nokia-808-rm807', help='the phone whose keyboard table the kernel gets')
    a = ap.parse_args()
    if os.path.isdir(E) and not os.path.exists(STAMP) and not a.force:
        sys.exit('build/epocroot was made by setup-epocroot.sh: leave it, or use --force')
    if a.force:
        shutil.rmtree(E, ignore_errors=True)
    os.makedirs(E, exist_ok=True)
    open(STAMP, 'w').write('made by scripts/setup-hosted-epocroot.py\n')
    fetch(a.external)
    x = lambda *p: os.path.join(a.external, *p)
    khw, qemu = os.path.join(E, 'sf/os/kernelhwsrv'), os.path.join(E, 'sf/adapt/qemu')
    copy(x('oss.API_REF.Public_API/epoc32/include'), INC)
    copy(x('oss.FCL.sf.os.kernelhwsrv'), khw)
    copy(x('oss.FCL.sf.adapt.Qemu/baseport'), os.path.join(qemu, 'baseport'))
    copy(x('oss.FCL.sf.os.graphics/graphicshwdrivers/surfacemgr'), os.path.join(E, 'sf/os/graphics/graphicshwdrivers/surfacemgr'))
    common = os.path.join(E, 'sf/os/graphics/graphicsutils/commongraphicsheaders')      # surface.h, surfacetypes.h
    copy(x('oss.FCL.sf.os.graphics/graphicsutils/commongraphicsheaders'), common)
    p = lambda *q: os.path.join(ROOT, *q)
    pers = sorted(os.path.join(p('personalities'), d, 'patches') for d in os.listdir(p('personalities')))
    apply_patches(khw, [p('patches/kernelhwsrv/platform'), p('patches/kernelhwsrv/policy')] + pers)
    apply_patches(qemu, [p('patches/qemu-baseport')])
    export_headers(khw)
    generate_execs(khw)
    export_headers(os.path.join(E, 'sf/os/graphics/graphicshwdrivers/surfacemgr'))
    export_headers(common)
    # the device's keyboard table, included by the baseport's syborg_keyboard.h (as scripts/build-syborg.sh makes it)
    keymap = subprocess.run([sys.executable, os.path.join(ROOT, 'tools/device.py'), 'gen', 'keymap-header', a.device],
                            cwd=ROOT, capture_output=True, check=True).stdout
    open(os.path.join(qemu, 'baseport/syborg/keyboard/syborg_keyboard_map.h'), 'wb').write(keymap)
    # the variant header is included by the name the ROM build uses
    v = os.path.join(INC, 'variant')
    if not os.path.exists(os.path.join(v, 'Symbian_OS.hrh')):
        shutil.copyfile(os.path.join(v, 'symbian_os.hrh'), os.path.join(v, 'Symbian_OS.hrh'))
    print('>> hosted EPOCROOT ready at build/epocroot')


if __name__ == '__main__':
    main()
