#!/usr/bin/env python3
"""Start the native 808 file-server probe and the headless GL server."""
import argparse
from contextlib import contextmanager
import fcntl
import os
from pathlib import Path
import subprocess
import sys
import tempfile

if __package__:
    from . import htest
else:
    import htest

DEVICE = 'nokia-808-rm807'
DIRECTORY = Path(htest.ROOT)/'build/hosted/x64'
KERNEL = Path(htest.OUT)/'x64/kn_efile'


def prepare():
    if not (DIRECTORY/'hybrid.args').is_file():
        raise SystemExit('run python3 tools/hosted/compose_x64.py first')
    htest.DEVICE = DEVICE
    subprocess.run([sys.executable, 'tools/hosted/htest_x64.py', '--build-only', 'kn_efile'],
                   cwd=htest.ROOT, check=True)
    os.environ.setdefault('EGL_PLATFORM', 'surfaceless')
    os.environ.setdefault('GLDIRECT', '0')
    os.environ.setdefault('GLSERVER_ARGS', '--same-host')


@contextmanager
def drives(directory, persist):
    directory.mkdir(parents=True, exist_ok=True)
    with (directory/'drive.lock').open('a') as lock:
        try:
            fcntl.flock(lock, (fcntl.LOCK_EX if persist else fcntl.LOCK_SH) | fcntl.LOCK_NB)
        except BlockingIOError:
            raise SystemExit(f'AMD64 drives already in use in {directory}')
        yield


@contextmanager
def machine(directory, args, persist):
    with tempfile.TemporaryDirectory(dir=directory) as tmp:
        channel = str(Path(tmp)/'glchan')
        try:
            htest.gl_setup(None, channel)
            env = dict(os.environ, ROM_ARGS=str(args), GLCHAN=channel, NVPERSIST='1' if persist else '0')
            yield env, Path(tmp)
        finally:
            htest.gl_stop()
            htest.GL_SERVERS.clear()
            log = Path(channel + '.log')
            if log.exists():
                log.replace(directory/'glserver.log')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--seconds', type=int, default=90, help='run time before checking guest services')
    parser.add_argument('--persist', action='store_true', help='write changes to the local C: and E: drives')
    options = parser.parse_args()
    if not 1 <= options.seconds <= 3600:
        parser.error('--seconds must be between 1 and 3600')
    os.chdir(htest.ROOT)
    prepare()
    with drives(DIRECTORY, options.persist), machine(DIRECTORY, DIRECTORY/'hybrid.args', options.persist) as (env, _):
        env['PROBE_MS'] = f'{options.seconds * 1000:x}'
        return subprocess.run([KERNEL], env=env, timeout=options.seconds + 40).returncode


if __name__ == '__main__':
    sys.exit(main())
