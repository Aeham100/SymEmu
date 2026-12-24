#!/usr/bin/env python3
"""Uses the installed app the way a person does, through Android's own screen reader interface (uiautomator) and touch:
  languages   each of the 20 from the selector, at once and after the app was stopped; nothing left in English; right to left
  themes      dark, light and system default, each after the app was stopped
  firmware    the Firmware Builder from flash files picked in Android's file picker to the exported package, whose images are
              compared with the ones the PC tools made (tests/symemu_builder_fixtures.py: made-up files in the makers' formats,
              no firmware); then removing the phone, importing the exported package, checking it and starting it
  3650        its two files, the language file first: each in its own place, also after a restart; removed, chosen again, replaced
  ball        the Floating Ball: every entry of its menu, dragging, turning, its settings, over other apps with and without the
              permission, and around a running phone, which stays on behind the other screens
Usage: android-ui-test.py OUTDIR    after android-test.sh installed the app. adb runs as root; needs Pillow."""
import gzip, hashlib, json, os, re, subprocess, sys, time, zipfile
import xml.etree.ElementTree as ET
from PIL import Image

OUT = sys.argv[1]
TOP = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
APP = TOP + '/android-hosted/app/src'
P = 'com.symemu.android'
SCREENS_ONLY = bool(os.environ.get('SCREENS_ONLY'))        # this Android cannot run a phone (android-screens-test.sh)
FIX = APP + '/test/resources/builder'
bad = []
BARS = [48, 1380]          # of 1480: Android's own bars are above and below


def fail(s):
    print('BAD:', s, flush=True)
    bad.append(s)


def adb(*a, binary=False, timeout=60):
    try:
        r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout)
        return r.stdout if binary else (r.stdout + r.stderr).decode('utf-8', 'replace').replace('\r', '')
    except subprocess.TimeoutExpired:
        return b'' if binary else 'timeout'


def sh(s, **k):
    return adb('shell', s, **k)


# ---- the app's words

def strings(folder):
    out = {}
    for e in ET.parse(f'{APP}/main/res/{folder}/strings.xml').getroot():
        out[e.get('name')] = re.sub(r'\\(.)', lambda m: {'n': '\n'}.get(m[1], m[1]), e.text or '')
    return out


FOLDER = {'zh-Hans': 'values-b+zh+Hans', 'zh-Hant': 'values-b+zh+Hant', 'pt-PT': 'values-pt', 'pt-BR': 'values-pt-rBR', 'id': 'values-in', 'en': 'values'}
src = open(f'{APP}/main/java/com/symemu/android/Look.kt', encoding='utf-8').read()
LANGS = dict(re.findall(r'"([A-Za-z-]+)" to "([^"]+)"', src[src.index('val LANGUAGES'):src.index('private fun prefs')]))
WORDS = {t: strings(FOLDER.get(t, 'values-' + t)) for t in LANGS}
EN = WORDS['en']


# ---- the screen

class Node:
    def __init__(self, e):
        self.text, self.desc, self.cls, self.pkg = (e.get(k) or '' for k in ('text', 'content-desc', 'class', 'package'))
        self.text, self.desc = (re.sub('[\u2066\u2069]', '', t) for t in (self.text, self.desc))      # the marks around a name in Arabic
        self.checked = e.get('checked') == 'true'
        self.enabled = e.get('enabled') == 'true'
        self.focused = e.get('focused') == 'true'
        self.x0, self.y0, self.x1, self.y1 = map(int, re.findall(r'-?\d+', e.get('bounds')))

    def free(self):
        return BARS[0] <= (self.y0 + self.y1) // 2 <= BARS[1]

    def tap(self):
        sh(f'input tap {(self.x0 + self.x1) // 2} {(self.y0 + self.y1) // 2}')
        time.sleep(0.7)


def screen():
    for _ in range(6):
        said = sh('rm -f /data/local/tmp/w.xml; uiautomator dump /data/local/tmp/w.xml')
        x = adb('exec-out', 'cat /data/local/tmp/w.xml', binary=True).decode('utf-8', 'replace')
        if x.startswith('<?xml'):
            try:
                return [Node(e) for e in ET.fromstring(x).iter('node') if int(re.findall(r'-?\d+', e.get('bounds'))[3]) > int(re.findall(r'-?\d+', e.get('bounds'))[1])]
            except ET.ParseError as e:
                said = str(e)
        time.sleep(1.5)
    print('  no screen from uiautomator:', said.strip()[:200])
    return []


def texts(nodes):
    return [n.text for n in nodes if n.text]


def match(n, want):
    return bool(want.search(n.text) or want.search(n.desc)) if hasattr(want, 'search') else want in (n.text, n.desc)


def find(want, scroll=0, last=False, seconds=0):
    """the first (or last) thing on the screen with this text; scrolls down for it, and up again: a swipe can go too far"""
    end = time.time() + seconds
    while True:
        up, was = 0, None
        for i in range(2 * scroll + 1):
            now = screen()
            hits = [n for n in now if match(n, want)]
            # since Android 15 a page also runs under the bars, where a touch is Android's: up with what is there
            if hits and not any(n.free() for n in hits):
                sh('input swipe 360 900 360 660 300' if hits[0].y0 > BARS[0] else 'input swipe 360 660 360 900 300')
                time.sleep(0.8)
                hits = [n for n in screen() if match(n, want)]
            hits = [n for n in hits if n.free()]
            if hits:
                return hits[-1 if last else 0]
            at_end = was is not None and [(n.text, n.y0) for n in now] == was
            was = [(n.text, n.y0) for n in now]
            if scroll and not up and (i >= scroll or at_end):
                up, was = 1, None
            elif at_end or i == 2 * scroll:
                break
            if scroll:
                sh('input swipe 360 660 360 1150 350' if up else 'input swipe 360 1150 360 560 350')
                time.sleep(0.6)
        if time.time() >= end:
            return None
        time.sleep(1)


def tap(want, scroll=0, last=False, seconds=4):
    n = find(want, scroll, last, seconds)
    if n is None:
        shot('missing-%d' % (len(bad) + 1))
        fail(f'not on the screen: {getattr(want, "pattern", want)!r}; there is {texts(screen())[:14]}')
        return False
    n.tap()
    return True


def back(n=1):
    for _ in range(n):
        sh('input keyevent 4')
        time.sleep(0.7)


def start(activity, *extra):
    s = sh(f'am start -W -n {P}/.{activity} ' + ' '.join(extra))
    if 'Status: ok' not in s:
        fail(f'{activity} did not start: {s.strip()[-300:]}')
    time.sleep(1.2)


def stop():
    sh(f'am force-stop {P}')
    time.sleep(0.6)


def shot(name):
    p = f'{OUT}/{name}.png'
    with open(p, 'wb') as f:
        f.write(adb('exec-out', 'screencap', '-p', binary=True))
    return p


def phone_shot(name):
    """Open Symbian runs: its picture has to be there, soon"""
    for _ in range(5):
        p = shot(name)
        r = subprocess.run([sys.executable, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'phone-picture.py'), p], capture_output=True, text=True)
        if r.returncode == 0:
            return
        time.sleep(3)
    fail(f'no picture from the phone: {name},{r.stdout.rstrip()}{r.stderr[-200:]}')


def light(name):
    """how light the screen is, 0-255"""
    try:
        im = Image.open(shot(name)).convert('L').resize((36, 74))
        return sum(im.getdata()) / (36 * 74)
    except Exception as e:
        fail(f'no picture {name}: {e}')
        return -1


# ---- languages

def english_left(tag, nodes):
    w, out = WORDS[tag], []
    english = {v: k for k, v in EN.items() if re.search('[a-z]{3}', v) and '%' not in v}
    for n in nodes:
        if n.pkg != P:
            continue
        for t in {n.text, n.desc}:
            for part in [t, *re.split(r' · |: |\n|, ', t)]:
                if part in english and w[english[part]] != part and part not in LANGS.values():
                    out.append(part)
            if re.search(r'%\d\$|[\u200e\u200f]{4}', t):       # a text without its values, or in Android's test language
                out.append(t)
    return sorted(set(out))


def choose_language(tag, was):
    """was: the language the app has now ('' = Android's, English here)"""
    start('SettingsActivity')
    if not tap(WORDS[was or 'en']['set_language'], last=True):          # the first is the heading above it
        return False
    if not tap(LANGS[tag], scroll=8):
        return False
    time.sleep(1.6)
    return True


MENU = ('home', 'start_emulator', 'builder', 'my_devices', 'settings', 'close_menu')


def ball(w=EN):
    """the Floating Ball on this screen (the settings have a switch of the same name)"""
    return next((n for n in screen() if n.desc == w['ball'] and n.cls.endswith('ImageView')), None)


def languages():
    was = 'en'
    for tag in LANGS:
        w = WORDS[tag]
        n0 = len(bad)
        if not choose_language(tag, was):
            back(2)
            continue
        was = tag
        if w['set_firmware'] not in texts(screen()) and not find(w['set_firmware'], seconds=4):
            fail(f'{tag}: the settings did not change at once: {texts(screen())[:8]}')
        stop()
        start('HomeActivity')
        home = screen()
        for k in ('welcome', 'quick', 'start_emulator', 'builder', 'my_devices', 'import_fw', 'recent_sessions'):
            if w[k] not in texts(home):
                fail(f'{tag}: the first screen has no {k} ({w[k]!r}) after a restart: {texts(home)[:8]}')
        gear = next((n for n in home if n.desc == w['settings']), None)
        if gear is None:
            fail(f'{tag}: no settings button')
        elif (gear.x0 < 360) != (tag in ('ar', 'fa')):
            fail(f'{tag}: the settings button is on the wrong side ({gear.x0})')
        left = english_left(tag, home)
        shot(f'l-{tag}-1')
        sh('input swipe 360 1200 360 300 300')
        time.sleep(0.8)
        home = screen()
        left += english_left(tag, home)
        if w['recent'] not in texts(home):
            fail(f'{tag}: the first screen has no recent activity: {texts(home)[-8:]}')
        if tag in ('ar', 'de', 'ja'):
            shot(f'l-{tag}-1-below')
        b = ball(w)
        if b is None:
            fail(f'{tag}: no Floating Ball')
        else:
            b.tap()
            menu = screen()
            left += english_left(tag, menu)
            for k in MENU:
                if w[k] not in texts(menu):
                    fail(f'{tag}: the Floating Ball\'s menu has no {k}: {texts(menu)[-8:]}')
            if tag in ('ar', 'de', 'ja'):
                shot(f'l-{tag}-ball')
            back()
        for name, act in (('2', 'SettingsActivity'), ('3', 'BuilderActivity'), ('4', 'ManagerActivity'), ('5', 'MainActivity'), ('6', 'DevicesActivity')):
            start(act)
            nodes = screen()
            left += english_left(tag, nodes)
            if name == '6':
                for k in ('on_device', 'add_package', 'builder', 'can_add'):
                    if w[k] not in texts(nodes):
                        fail(f'{tag}: My Devices has no {k} ({w[k]!r}): {texts(nodes)[:8]}')
            if tag in ('ar', 'fa', 'ja') or name == '2':
                shot(f'l-{tag}-{name}')
            if name == '2':                                 # each part of the settings, and what is behind it
                sh('input swipe 360 1200 360 300 300')
                time.sleep(0.8)
                left += english_left(tag, screen())
                for k in ('performance', 'graphics', 'audio', 'input', 'position', 'version', 'release_info'):
                    if tap(w[k], scroll=5, last=k == 'version'):
                        s = screen()
                        left += english_left(tag, s)
                        if len(texts(s)) < 2 or w['performance'] in texts(s) and k != 'performance':
                            fail(f'{tag}: nothing opened for {k}: {texts(s)[:5]}')
                        if tag == 'fa' and k in ('performance', 'release_info'):
                            shot(f'l-{tag}-2-{k}')
                        back()
            if name == '3':                                 # an open project
                if tap(re.compile('^Nokia N-Gage QD')):
                    left += english_left(tag, screen())
                    sh('input swipe 360 1200 360 300 300')
                    time.sleep(0.8)
                    left += english_left(tag, screen())
                    if tag in ('ar', 'ja'):
                        shot(f'l-{tag}-project')
        if left:
            fail(f'{tag}: English is left: {sorted(set(left))[:12]}')
        stop()
        print(f'language {tag}: ' + ('ok' if len(bad) == n0 else 'BAD'), flush=True)
    if choose_language('en', was):
        print('language: English again')
    stop()


# ---- themes

def themes():
    sh('cmd uimode night no')
    labels = [EN[k] for k in ('system_default', 'theme_light', 'theme_dark')]

    def choose(label):
        start('SettingsActivity')
        row = find(EN['theme'])
        if row is None:
            return fail('no theme setting')
        row.tap()
        n = find(label, last=True, seconds=8)
        if n is None:
            return fail(f'no theme {label}')
        n.tap()
        time.sleep(2)

    for label, night, dark in ((labels[2], 'no', True), (labels[1], 'yes', False), (labels[0], 'yes', True), (labels[0], 'no', False)):
        sh('cmd uimode night ' + night)
        time.sleep(1)
        choose(label)
        name = 't-' + label.split()[0].lower() + ('-night' if night == 'yes' else '-day')
        now = light(name + '-settings')
        stop()
        start('HomeActivity')
        later = light(name + '-home')
        ok = all((v < 90) == dark and (v > 170) != dark for v in (now, later))
        print(f'theme {label}, Android {"dark" if night == "yes" else "light"}: lightness {now:.0f}, after a restart {later:.0f}: {"ok" if ok else "BAD"}', flush=True)
        if not ok:
            fail(f'theme {label}')
        stop()
    choose(labels[2])           # the rest of the test in the dark
    stop()


# ---- firmware

def pick_by_keys(name):
    """Android 11's `input tap` does not say that it is a finger, and the file list of that version ignores such touches"""
    for i in range(32):
        sh('input keyevent ' + ('61' if i % 4 == 0 else '20'))          # Tab: the next part of the screen; down: the next file
        s = screen()
        n = next((x for x in s if x.text.startswith(name)), None)
        if n is not None and any(f.focused and f.x0 <= n.x0 and f.y0 <= n.y0 and f.x1 >= n.x1 and f.y1 >= n.y1 and f.y1 - f.y0 < 300 for f in s):
            sh('input keyevent 66')
            time.sleep(2)
            if not any('documentsui' in x.pkg for x in screen()):
                return True
    return False


def picker(name):
    """Android's file picker is open: takes the file from Downloads"""
    for turn in range(3):
        n = find(re.compile('^' + re.escape(name)), seconds=5, scroll=1 if turn else 0)
        if n is not None:
            n.tap()
            time.sleep(1.5)
            # some versions select first and want a button
            b = next((x for x in screen() if x.pkg != P and x.text.lower() in ('select', 'open')), None)
            if b is not None:
                b.tap()
                time.sleep(1.5)
            for _ in range(3):
                if not any('documentsui' in x.pkg for x in screen()):
                    return True
                time.sleep(1.5)
            if pick_by_keys(name):
                return True
        roots = next((x for x in screen() if x.desc == 'Show roots'), None)
        if roots is not None:
            roots.tap()
        d = find('Downloads', last=turn == 1, seconds=3)
        if d is not None:
            d.tap()
        time.sleep(1.5)
    shot('picker-' + name)
    fail(f'the file picker does not show {name}: {texts(screen())[:20]}')
    back(2)
    return False


def done(title, seconds=240):
    """waits for the sheet that ends long work"""
    end = time.time() + seconds
    while time.time() < end:
        s = screen()
        for n in s:
            if match(n, title):
                return s
        for k in ('build_failed', 'not_added', 'not_exported'):
            if EN[k] in texts(s):
                shot('failed')
                fail(f'{EN[k]}: {texts(s)}')
                back()
                return None
        time.sleep(1.5)
    shot('timeout')
    fail(f'no {getattr(title, "pattern", title)!r} after {seconds} s: {texts(screen())[:14]}')
    return None


def ready(name):
    return re.compile(re.escape(EN['is_ready'].replace('%1$s', name)))


def compare(path, phone, want):
    try:
        z = zipfile.ZipFile(path)
        info = json.loads(z.read('phone.json'))
        got = {n: [len(b), hashlib.sha256(b).hexdigest()] for n in z.namelist() if n != 'phone.json' for b in [z.read(n)]}
    except Exception as e:
        return fail(f'{phone}: the exported package cannot be read: {e}')
    if info['id'] != phone:
        fail(f'{phone}: the package says {info["id"]}')
    wrong = [n for n, v in want['images'].items() if got.get(n) != v]
    print(f'{phone}: exported package {os.path.getsize(path)} bytes, {len(got)} files, {len(want["images"])} images, ' + ('all as made by the PC tools' if not wrong else f'WRONG: {wrong}'), flush=True)
    if wrong:
        fail(f'{phone}: images differ: {wrong}')


def give(phone, f, to=None):
    """one of the made-up files into the device's Downloads; the large ones are kept compressed"""
    p = f'{FIX}/{phone}/{f}'
    if not os.path.exists(p):
        with gzip.open(p + '.gz') as z, open(f'{OUT}/{f}', 'wb') as o:
            o.write(z.read())
        p = f'{OUT}/{f}'
    adb('push', p, '/sdcard/Download/' + (to or f))
    sh(f'touch "/sdcard/Download/{to or f}"')               # the newest is at the top of the file picker
    if p.startswith(OUT):
        os.remove(p)


def scan():
    sh('content call --uri content://media --method scan_volume --arg external_primary')


def build(phone, name, pictures):
    want = json.load(open(FIX + '/expected.json'))[phone]
    for f in want['files'].values():
        give(phone, f)
    scan()
    start('BuilderActivity')
    tap(EN['new_project'])
    time.sleep(1)
    for f in want['files'].values():
        if not tap(EN['add_files'], scroll=2) or not picker(f):
            return False
        if find(f, seconds=8) is None:
            shot('not-added')
            fail(f'{phone}: {f} is not in the project: {texts(screen())[:12]}')
            return False
    s = texts(screen())
    print(f'{phone}: the project after its files: {s[:12]}')
    if pictures:
        shot('b-1-project')
    if name not in s:                                       # more than one phone may fit the files
        tap(EN['choose_phone']) if EN['choose_phone'] in s else find(re.compile(r'›')).tap()
        tap(name, scroll=5)
    if not tap(EN['validate'], scroll=5, last=True):
        return False
    time.sleep(2.5)
    if pictures:
        shot('b-2-checked')
    t0 = time.time()
    tap(EN['build'], scroll=6)
    if pictures:
        shot('b-3-building')
    if done(EN['build_done']) is None:
        return False
    print(f'{phone}: built in {time.time() - t0:.0f} s')
    if pictures:
        shot('b-4-done')
    back()
    out = f'/sdcard/Download/{phone}.symphone'
    sh('rm -f ' + out)
    if not tap(EN['export'], scroll=7):
        return False
    b = find(re.compile('^save$', re.I), seconds=8)         # the picker's own button
    if b is None:
        shot('no-save')
        fail(f'no Save in the file picker: {texts(screen())[:14]}')
        return False
    if pictures:
        shot('b-5-export')
    b.tap()
    if done(EN['exported']) is None:
        return False
    back()
    adb('pull', out, f'{OUT}/{phone}.symphone')
    compare(f'{OUT}/{phone}.symphone', phone, want)
    if not tap(EN['install'], scroll=7):
        return False
    if done(ready(name)) is None:
        return False
    back()
    print(f'{phone}: added', flush=True)
    return True


def firmware():
    if not build('ngageqd', 'Nokia N-Gage QD', True):
        return stop()
    # away with the phone, then back from the exported file
    start('ManagerActivity')
    shot('m-1-manager')
    tap(re.compile('^Nokia N-Gage QD'))
    shot('m-2-phone')
    tap(EN['remove_phone'], scroll=2)
    tap(EN['remove'], last=True)
    time.sleep(1)
    if find(EN['mgr_empty'], seconds=3) is None:
        fail(f'the phone is still there: {texts(screen())}')
    if 'phone.json' in sh(f'ls /data/data/{P}/files/phones/ngageqd'):
        fail('the removed phone left its files')
    tap(EN['import_fw'])
    if picker('ngageqd.symphone') and done(ready('Nokia N-Gage QD')):
        back()
        tap(re.compile('^Nokia N-Gage QD'))
        tap(EN['check_files'], scroll=2)
        if done(EN['files_ok'], 60):
            print('ngageqd: removed, imported again, all files intact')
            back()
    # a file that is no package
    give('ngageqd', 'RH2941.026', 'wrong.symphone')
    scan()
    start('ManagerActivity')
    tap(EN['import_fw'])
    if picker('wrong.symphone'):
        s = find(EN['not_added'], seconds=20)
        t = texts(screen())
        print('a file that is no package:', t[:4])
        if s is None or EN['pack_not'] not in t:
            fail(f'no error for a file that is no package: {t[:6]}')
        back()
    # QEMU takes the package the app made. The ROM is made up, so no Symbian can start: the engine must run it
    if not SCREENS_ONLY:
        engine()
    sh('cmd uimode night no')
    stop()
    if build('nokia-6680', 'Nokia 6680', False):           # the other kind: a compressed core, a 69 MB NAND image
        start('HomeActivity')
        shot('h-dark-phones')
    stop()


def engine():
    start('EmulatorActivity', '--es', 'phone', 'ngageqd')
    time.sleep(12)
    shot('e-1-dark')
    if not sh(f'pidof {P}:qemu').strip():
        fail('the engine did not run the package: ' + sh(f'tail -5 /data/data/{P}/files/data/ngageqd/engine.log'))
    else:
        print('ngageqd: the engine runs the package')


def rotate():
    """a turned screen makes the activities again; an open project stays open"""
    sh('settings put system accelerometer_rotation 0')
    start('BuilderActivity')
    if tap(re.compile('^Nokia N-Gage QD')):
        sh('settings put system user_rotation 1')
        time.sleep(3)
        s = texts(screen())
        shot('r-landscape')
        if not {EN['phone'], 'RH2941.0C1', EN['components']} & set(s):
            fail(f'the project is gone after turning the screen: {s[:8]}')
        sh('settings put system user_rotation 0')
        time.sleep(2)
    stop()


def rtl_dark():
    """Arabic in the dark theme, also around a running phone"""
    if choose_language('ar', ''):
        w = WORDS['ar']
        shot('a-settings')
        tap(w['theme'])
        shot('a-themes')
        back()
        start('HomeActivity')
        shot('a-home')
        start('DevicesActivity')
        tap('Open Symbian')
        shot('a-phone')
        t = texts(screen())
        if not any(w['continue_from'].split('%')[0] in x for x in t):
            fail(f'ar: no saved state to go on with: {t}') if not SCREENS_ONLY else None
        for x in t:                                         # Android's own words: when it was saved, how much it uses
            if re.search(r'[a-z]', x) and not re.search('Symbian|SymEmu|Nokia|QEMU|Edition|Android|ROM', x) and re.search('[\u0600-\u06ff]', x):
                fail(f'ar: English in {x!r}')
        stop()
        if SCREENS_ONLY:
            choose_language('en', 'ar')
            return stop()
        start('EmulatorActivity', '--es', 'phone', 'ngageqd')
        time.sleep(6)
        shot('a-emulator')
        if find(w['emu_menu'], seconds=1) is not None:
            fail('the emulator still has its old hamburger menu button')
        b = ball(w)
        if b is None:
            fail(f'no Floating Ball on the emulator: {[n.desc or n.text for n in screen()][:14]}')
        else:
            b.tap()
            shot('a-menu')
            left = english_left('ar', screen())
            if left:
                fail(f'ar: English is left in the menu: {left}')
        stop()
        choose_language('en', 'ar')
        stop()


# ---- the Nokia 3650's two files

SYSTEM, CONTENT = 'NHL83041.7C1', 'NHL83041.726'


def places():
    """what the builder shows in the two parts: the texts between their names"""
    out, now = {}, None
    for t in texts(sorted(screen(), key=lambda n: (n.y0, n.x0))):
        if t in (EN['role_core'], EN['role_ppm']):
            now = t
        elif now and re.match(r'NHL83041\.\w+$|other\.\w+$', t):
            out.setdefault(now, t)
        elif now and t in (EN['unused_files'], EN['options']):
            now = None
    return out


def expect(what, system, content):
    sh('input swipe 360 700 360 620 300')                   # both parts on the screen
    time.sleep(0.6)
    p = places()
    want = {k: v for k, v in ((EN['role_core'], system), (EN['role_ppm'], content)) if v}
    print(f'3650, {what}: {p}', flush=True)
    if p != want:
        shot('3650-' + re.sub(r'\W+', '-', what))
        fail(f'3650, {what}: {p} and not {want}; {texts(screen())[:24]}')


def nokia3650():
    give('nokia-3650', SYSTEM)
    give('nokia-3650', CONTENT)
    give('nokia-3660', 'NHL83050.826', 'other.826')         # another language file, with a name that says nothing
    scan()
    start('BuilderActivity')
    tap(EN['new_project'])
    time.sleep(1)
    if not tap(EN['add_files'], scroll=1) or not picker(CONTENT):
        return stop()
    find(CONTENT, seconds=8)
    if 'Nokia 3650' not in texts(screen()):
        fail(f'3650: not found from its language file: {texts(screen())[:10]}')
    expect('the language file alone', None, CONTENT)
    shot('3650-1-language')
    if not tap(EN['add_files'], scroll=1) or not picker(SYSTEM):
        return stop()
    find(SYSTEM, seconds=20)
    expect('both', SYSTEM, CONTENT)
    shot('3650-2-both')
    s = ' '.join(texts(screen()))
    if not re.search(r'19\sMB|18[.]\d+\sMB', s) or not re.search(r'1[.]\d+\sMB', s) or s.count(EN['fit_name']) != 2:
        fail(f'3650: sizes or states are missing: {s[:600]}')
    stop()
    start('BuilderActivity')
    tap(re.compile('^Nokia 3650'))
    time.sleep(1)
    expect('after a restart', SYSTEM, CONTENT)
    tap(f'{EN["remove"]}, {EN["role_ppm"]}', scroll=2)
    time.sleep(1)
    expect('without the language file', SYSTEM, None)
    tap(EN['validate'], scroll=6, last=True)
    time.sleep(3)
    if find(re.compile(re.escape(EN['check_missing'].replace('%1$s', CONTENT))), scroll=3) is None:
        fail(f'3650: the check does not name the missing file: {texts(screen())[:20]}')
    sh('input swipe 360 500 360 1300 200; input swipe 360 500 360 1300 200; input swipe 360 500 360 1300 200')
    time.sleep(1)
    # another file by hand, into the empty place; then the right one instead of it, after a question
    if tap(f'{EN["choose_file"]}, {EN["role_ppm"]}', scroll=3) and picker('other.826'):
        find('other.826', seconds=8)
        expect('another file by hand', SYSTEM, 'other.826')
        shot('3650-3-by-hand')
        if tap(f'{EN["replace"]}, {EN["role_ppm"]}', scroll=3) and picker(CONTENT):
            q = EN['replace_ask'].replace('%1$s', CONTENT).replace('%2$s', 'other.826')
            if find(q, seconds=8) is None:
                fail(f'3650: no question before a file is replaced: {texts(screen())[:8]}')
            shot('3650-4-question')
            tap(EN['replace'], last=True)
            time.sleep(1)
            expect('replaced', SYSTEM, CONTENT)
    stop()
    build('nokia-3650', 'Nokia 3650', False)
    stop()


# ---- the Floating Ball

def on_top():
    m = re.search(r'(?:topResumedActivity|mResumedActivity)[=: ]+ActivityRecord\{\S+ \S+ (\S+)', sh('dumpsys activity activities'))
    return m[1].split('/')[-1].strip('}') if m else '?'


def at(activity, seconds=6):
    end = time.time() + seconds
    while time.time() < end:
        if on_top().endswith(activity):
            return True
        time.sleep(0.5)
    return False


def choose(k):
    """opens the ball's menu and takes an entry"""
    b = ball()
    if b is None:
        shot('no-ball')
        return fail(f'no Floating Ball on {on_top()}')
    b.tap()
    now = screen()                                          # with the screen's own words, which can be the same: below the menu
    column = next((n.x0 for n in now if n.text == EN['close_menu']), None)
    n = next((n for n in now if n.text == EN[k] and n.x0 == column), None)
    if n is None:
        shot('no-entry')
        return fail(f'the Floating Ball\'s menu has no {k}: {texts(screen())[-10:]}')
    n.tap()
    time.sleep(1)


def switch(k):
    """turns a switch of the settings, by the words below its name: the ball itself has the same name"""
    n = find(EN[k + '_note'], scroll=8)
    if n is None:
        return fail(f'no switch {k}')
    n.tap()
    time.sleep(0.8)


def over():
    """the ball's own windows over other apps"""
    return re.findall(r'Window\{\S+ \S+ SymEmu\}', sh('dumpsys window windows | grep "Window #"'))


def home():
    """the first screen from top to bottom, its row of phones, and lying"""
    stop()
    start('HomeActivity')
    for name, move in (('h-home-2', '360 1200 360 300 300'), ('h-home-3', '360 1300 360 200 300')):
        sh('input swipe ' + move)
        time.sleep(1)
        shot(name)
    row = find('Open Symbian', seconds=2)
    if row:
        sh(f'input swipe 560 {(row.y0 + row.y1) // 2} 60 {(row.y0 + row.y1) // 2} 250')
        time.sleep(1.5)
        shot('h-home-4')
    else:
        fail(f'the home screen does not show Open Symbian: {texts(screen())[:12]}')
    sh('settings put system user_rotation 1')
    time.sleep(3)
    shot('h-home-landscape')
    sh('settings put system user_rotation 0')
    time.sleep(3)
    stop()


def floating():
    sh(f'appops set {P} SYSTEM_ALERT_WINDOW deny; rm -f /data/data/{P}/files/ball.json')
    stop()
    start('HomeActivity')
    b = ball()
    if b is None or b.x1 < 700 or not 300 < b.y0 < 460:
        return fail(f'no Floating Ball at its first place: {b and (b.x0, b.y0, b.x1, b.y1)}')
    shot('f-1-home')
    b.tap()
    shot('f-2-menu')
    m = texts(screen())
    print('the ball\'s menu:', m[-7:])
    back()
    if not at('.HomeActivity') or EN['close_menu'] in texts(screen()):
        fail('Back does not close the ball\'s menu')
    for k, a in (('builder', '.BuilderActivity'), ('my_devices', '.DevicesActivity'), ('settings', '.SettingsActivity'), ('home', '.HomeActivity')):
        choose(k)
        if not at(a):
            fail(f'the ball\'s entry {k} leads to {on_top()}')
    choose('close_menu')
    if EN['close_menu'] in texts(screen()):
        fail('the ball\'s menu stays open')
    # a touch beside the ball reaches the screen; one on it only the ball
    b = ball()
    sh(f'input swipe {(b.x0 + b.x1) // 2} {(b.y0 + b.y1) // 2} 90 1000 500')
    time.sleep(1)
    b = ball()
    if b.x0 > 20 or not 900 < (b.y0 + b.y1) // 2 < 1100 or not at('.HomeActivity'):
        fail(f'dragged to the left, the ball is at {b.x0},{b.y0} on {on_top()}')
    stop()
    start('SettingsActivity')
    c = ball()
    if c is None or abs(c.y0 - b.y0) > 4 or c.x0 != b.x0:
        fail(f'the ball does not remember its place: {b.x0},{b.y0}, after a restart {c and (c.x0, c.y0)}')
    sh('settings put system user_rotation 1')
    time.sleep(3)
    d = ball()
    shot('f-3-landscape')
    if d is None or d.x0 < 0 or d.y0 < 0 or d.x1 > 1480 or d.y1 > 720:
        fail(f'turned, the ball is at {d and (d.x0, d.y0, d.x1, d.y1)}')
    sh('settings put system user_rotation 0')
    time.sleep(3)
    d = ball()
    if d is None or abs(d.y0 - b.y0) > 4 or d.x0 != b.x0:
        fail(f'turned back, the ball is at {d and (d.x0, d.y0)} and not {b.x0},{b.y0}')
    # its settings: off and on, the size, the first place
    switch('ball')
    if ball() is not None:
        fail('turned off, the ball is still there')
    switch('ball')
    if ball() is None:
        fail('turned on again, there is no ball')
    tap(EN['ball_size'], scroll=5)
    tap(EN['large'])
    b = ball()
    if b is None or b.x1 - b.x0 != 128:
        fail(f'large, the ball is {b and b.x1 - b.x0} pixels wide')
    shot('f-4-settings')
    tap(EN['ball_reset'], scroll=5)
    time.sleep(1)
    b = ball()
    if b is None or b.x1 < 700:
        fail('the ball is not back at its first place')
    print('ball: inside SymEmu tried', flush=True)
    # outside, without Android's permission
    switch('ball_outside')
    if find(EN['to_android'], seconds=3) is None:
        fail(f'nothing explains the permission: {texts(screen())[:8]}')
    shot('f-5-why')
    tap(EN['to_android'])
    time.sleep(2)
    print('the permission\'s page:', on_top())
    if on_top() == '.SettingsActivity':
        fail('Android\'s page for the permission did not open')
    for _ in range(4):
        if find(EN['ball_denied'], seconds=2):
            break
        back()
    else:
        fail(f'refused, SymEmu says nothing: {texts(screen())[:8]}')
    shot('f-6-refused')
    back()
    sh('input keyevent 3')
    time.sleep(2.5)
    if over():
        fail('without the permission there is a window over other apps')
    # with it
    sh(f'appops set {P} SYSTEM_ALERT_WINDOW allow')
    start('SettingsActivity')
    switch('ball_outside')
    if over():
        fail('the window over other apps is there while SymEmu is in front')
    sh('input keyevent 3')
    time.sleep(2.5)
    shot('f-7-outside')
    if not over():
        fail('with the permission there is no ball over other apps')
    else:
        sh(f'input tap {(b.x0 + b.x1) // 2} {(b.y0 + b.y1) // 2}')
        time.sleep(1)
        shot('f-8-outside-menu')
        n = next((n for n in screen() if n.text == EN['my_devices']), None)
        if n is None:
            fail(f'no menu over other apps: {texts(screen())[:10]}')
        else:
            n.tap()
            if not at('.DevicesActivity'):
                fail(f'from outside My Devices leads to {on_top()}')
            time.sleep(1)
            if over():
                fail('the window over other apps stays while SymEmu is in front')
    print('ball: outside SymEmu tried', flush=True)
    sh(f'rm -f /data/data/{P}/files/ball.json')
    stop()
    if not SCREENS_ONLY:
        behind()
    sh(f'appops set {P} SYSTEM_ALERT_WINDOW default')
    stop()


def pid():
    return sh(f'pidof {P}:qemu').strip()


def behind():
    """a running phone stays on behind the other screens, and only the user turns it off"""
    start('DevicesActivity')
    tap('Open Symbian')
    s = texts(screen())
    tap(next((t for t in s if t.startswith(EN['continue_from'].split('%')[0])), EN['start']))
    if not at('.EmulatorActivity', 15):
        return fail(f'the phone did not start: {on_top()}')
    time.sleep(8)
    one = pid()
    phone_shot('f-9-phone')
    choose('start_emulator')                                # the phone is on: nothing happens
    if not at('.EmulatorActivity') or pid() != one:
        fail('Start Emulator over the running phone does something')
    choose('home')
    if not at('.HomeActivity') or pid() != one or not one:
        fail(f'the ball\'s Home turned the phone off, or did not leave it: {on_top()}, process {one!r}, now {pid()!r}')
    want = EN['ntf_running'].replace('%1$s', 'Open Symbian')
    if want not in texts(screen()):
        fail(f'the home screen does not say that the phone runs: {texts(screen())[:8]}')
    shot('f-10-running')
    tap(want)
    if not at('.EmulatorActivity') or pid() != one:
        fail(f'no way back to the running phone: {on_top()}')
    choose('settings')
    at('.SettingsActivity')
    back()
    if not at('.EmulatorActivity'):
        fail(f'Back from the settings leads to {on_top()}')
    # the state written when it was left: a new run, started by the home screen.
    # The emulator has no hamburger button; Back still opens its phone menu.
    time.sleep(6)
    back()
    tap(EN['load_state'])
    tap(EN['state_auto'])
    tap(EN['state_load'])
    time.sleep(10)
    if not at('.EmulatorActivity', 15) or pid() in ('', one):
        fail(f'the saved state was not loaded: {on_top()}, process {one}, now {pid()!r}')
    phone_shot('f-11-loaded')
    one = pid()
    choose('my_devices')
    at('.DevicesActivity')
    tap('Open Symbian')
    if EN['remove_phone'] in texts(screen()) or EN['erase_phone'] in texts(screen()):
        fail('a running phone can be erased')
    tap(EN['quit'])
    for _ in range(20):
        if not pid():
            break
        time.sleep(1)
    else:
        fail('the phone did not turn off')
    print(f'phone behind other screens: tried, on top now {on_top()}', flush=True)


m = re.findall(r'(?:navigationBars|NAVIGATION_BAR)\b[^\n]*?rame=\[0,(\d+)\]\[720,1480\]', sh('dumpsys window'))
if m:
    BARS[1] = int(m[0])
print(f'Android\'s bars: above {BARS[0]}, below {BARS[1]}' + ('' if m else ' (not said by Android)'))
sh('settings put system accelerometer_rotation 0; settings put global window_animation_scale 0; settings put global transition_animation_scale 0')
for f in (themes, firmware, nokia3650, rotate, home, floating, rtl_dark, languages):
    t = time.time()
    try:
        f()
    except Exception as e:
        import traceback
        traceback.print_exc()
        fail(f'{f.__name__}: {e!r}')
        shot('error-' + f.__name__)
        stop()
    print(f'-- {f.__name__}: {time.time() - t:.0f} s', flush=True)
print(f'{len(bad)} problems' if bad else 'all well')
for b in bad:
    print('BAD:', b[:600])
sys.exit(1 if bad else 0)
