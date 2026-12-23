"""Native hosted 808 transport for the sydb phone window."""
from collections import deque
from contextlib import ExitStack
import mmap
import os
from pathlib import Path
import signal
import struct
import subprocess
import time

from PyQt6 import QtCore, QtGui, QtWidgets

import device
from hosted import boot_x64 as boot
from hosted.phone import MAGIC, PIXELS, SHM_BYTES, push_key, push_pointer
import phone


def instance_args(directory):
    # The hosted kernel and QEMU must never share writable drives. A named
    # instance gets its own blank sparse files, formatted by Belle on first boot.
    source = boot.DIRECTORY/'hybrid.args'
    if directory == boot.DIRECTORY:
        return source
    lines = []
    for line in source.read_text().splitlines():
        key, value = line.split(' ', 1)
        if key in ('nvmem', 'nvmem2'):
            image = directory/Path(value).name
            if len(os.fsencode(image)) > 120:
                raise SystemExit('AMD64 drive path exceeds the hosted kernel limit of 120 bytes')
            if not image.exists():
                with image.open('xb') as f:
                    f.truncate(Path(value).stat().st_size)
            line = f'{key} {image}'
        lines.append(line)
    target = directory/'hybrid.args'
    target.write_text('\n'.join(lines) + '\n')
    return target


def read_frame(mm, previous):
    magic, version, w, h, pitch, seq = struct.unpack_from('<6I', mm)
    if (magic != MAGIC or version != 1 or seq == previous or not w or not h or
            pitch != 4 * w or PIXELS + pitch * h > len(mm)):
        return None
    pixels = mm[PIXELS:PIXELS + pitch * h]
    if struct.unpack_from('<I', mm, 20)[0] != seq:
        return None
    return seq, QtGui.QImage(pixels, w, h, pitch, QtGui.QImage.Format.Format_RGB32).copy()


class NativePhone(phone.Phone):
    uses_daemon = False

    def device_profile(self):
        return device.load(boot.DEVICE)

    def device_keymap(self):
        return device.keymap(self.device_profile())

    def connect_session(self):
        self.setWindowTitle(self.windowTitle() + ' • AMD64')
        self.directory = Path(self.sdir)
        self.args = instance_args(self.directory)
        self.scan = {}
        for line in device.qemu_keymap(self.device_profile()):
            if not line.startswith('#'):
                key, code, *_ = line.split()
                self.scan.setdefault(key, int(code, 16))
        self.keys, self.moves = deque(), deque()
        self.resources = ExitStack()
        self.timer = QtCore.QTimer(self)
        self.timer.timeout.connect(self.tick)
        QtWidgets.QApplication.instance().aboutToQuit.connect(self.stop)
        self.start()

    def start(self):
        self.stop()
        try:
            env, tmp = self.resources.enter_context(boot.machine(self.directory, self.args, True))
            path = tmp/'phone.shm'
            with path.open('w+b') as f:
                f.truncate(SHM_BYTES)
                self.mm = self.resources.enter_context(mmap.mmap(f.fileno(), SHM_BYTES))
            env['PHONE'] = str(path)
            for name in ('PHONE_NODISPLAY', 'NOMIRROR'):
                env.pop(name, None)
            with (self.directory/'phone.log').open('wb') as log:
                self.kernel = subprocess.Popen([boot.KERNEL], env=env, stdout=log, stderr=subprocess.STDOUT,
                                               start_new_session=True)
            self.resources.callback(self.shutdown_kernel)
        except BaseException:
            self.stop()
            raise
        self.paused = False
        self.pause_btn.setText('Pause')
        self.set_power('on')
        self.screen.set_placeholder('Starting Belle…')
        self.last_frame = 0
        self.started = time.monotonic()
        self.timer.start(16)
        self.elapsed = -1

    def shutdown_kernel(self):
        if self.kernel.poll() is None:
            self.kernel.terminate()
            self.kernel.send_signal(signal.SIGCONT)
            try:
                self.kernel.wait(3)
            except subprocess.TimeoutExpired:
                self.kernel.kill()
                self.kernel.wait()

    def stop(self):
        self.timer.stop()
        self.keys.clear()
        self.moves.clear()
        self.resources.close()

    def reset(self):
        try:
            self.start()
        except (OSError, SystemExit, subprocess.SubprocessError) as exc:
            self.set_power('gone')
            self.set_status(session=str(exc))

    def pause(self):
        if self.kernel.poll() is None:
            self.kernel.send_signal(signal.SIGCONT if self.paused else signal.SIGSTOP)
            self.elapsed = -1
            self.paused = not self.paused
            self.pause_btn.setText('Resume' if self.paused else 'Pause')

    def send(self, qcode, down):
        if self.power != 'on':
            if down and qcode == self.power_qcode:
                self.reset()
        elif qcode in self.scan:
            self.keys.append((self.scan[qcode], down))

    def pointer(self, x, y, down):
        if self.power == 'on':
            if len(self.moves) >= 2 and self.moves[-2][2] == self.moves[-1][2] == down:
                self.moves.pop()
            self.moves.append((int(x * 32767), int(y * 32767), down))

    def tick(self):
        rc = self.kernel.poll()
        if rc is not None or boot.htest.GL_SERVERS[-1].poll() is not None:
            self.stop()
            self.set_power('off' if rc == 0 else 'gone')
            if rc != 0:
                self.set_status(session='Stopped • see phone.log and glserver.log')
            return
        if self.paused:
            self.set_status(session='AMD64 paused')
            return
        if struct.unpack_from('<I', self.mm)[0] == MAGIC:
            for pending, push in ((self.keys, push_key), (self.moves, push_pointer)):
                while pending and push(self.mm, *pending[0]):
                    pending.popleft()
            frame = read_frame(self.mm, self.last_frame)
            if frame:
                self.last_frame, image = frame
                self.screen.set_placeholder(None)
                self.screen.set_frame(image)
        elapsed = int(time.monotonic() - self.started)
        if elapsed != self.elapsed:
            self.elapsed = elapsed
            self.set_status(session='AMD64  %ds' % elapsed)


def run(sdir, scale):
    directory = Path(sdir)/'amd64' if sdir else boot.DIRECTORY
    os.chdir(boot.htest.ROOT)
    with boot.drives(directory, True):
        boot.prepare()
        print(f'AMD64 Nokia 808 • {directory}/phone.log', flush=True)
        return phone.main(str(directory), scale, window=NativePhone)
