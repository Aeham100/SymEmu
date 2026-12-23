#!/usr/bin/env python3
"""Uses the installed app the way a person does, through Android's own screen reader interface (uiautomator) and touch:
  languages   each of the 20 from the selector, at once and after the app was stopped; nothing left in English; right to left
  themes      dark, light and system default, each after the app was stopped
  firmware    the Firmware Builder from flash files picked in Android's file picker to the exported package, whose images are
              compared with the ones the PC tools made (tests/symemu_builder_fixtures.py: made-up files in the makers' formats,
              no firmware); then removing the phone, importing the exported package, checking it and starting it
Usage: android-ui-test.py OUTDIR    after android-test.sh installed the app. adb runs as root; needs Pillow."""
import hashlib, json, os, re, subprocess, sys, time, zipfile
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
    """the first (or last) thing on the screen with this text; scrolls down for it"""
    end = time.time() + seconds
    while True:
        for i in range(scroll + 1):
            hits = [n for n in screen() if match(n, want)]
            # since Android 15 a page also runs under the bars, where a touch is Android's: up with what is there
            if hits and not any(n.free() for n in hits):
                sh('input swipe 360 900 360 660 300' if hits[0].y0 > BARS[0] else 'input swipe 360 660 360 900 300')
                time.sleep(0.8)
                hits = [n for n in screen() if match(n, want)]
            hits = [n for n in hits if n.free()]
            if hits:
                return hits[-1 if last else 0]
            if i < scroll:
                sh('input swipe 360 1150 360 560 350')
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
        for k in ('on_device', 'add_package', 'builder', 'can_add'):
            if w[k] not in texts(home):
                fail(f'{tag}: the first screen has no {k} ({w[k]!r}) after a restart: {texts(home)[:8]}')
        gear = next((n for n in home if n.desc == w['settings']), None)
        if gear is None:
            fail(f'{tag}: no settings button')
        elif (gear.x0 < 360) != (tag in ('ar', 'fa')):
            fail(f'{tag}: the settings button is on the wrong side ({gear.x0})')
        left = english_left(tag, home)
        shot(f'l-{tag}-1')
        for name, act in (('2', 'SettingsActivity'), ('3', 'BuilderActivity'), ('4', 'ManagerActivity'), ('5', 'MainActivity')):
            start(act)
            nodes = screen()
            left += english_left(tag, nodes)
            if tag in ('ar', 'fa', 'ja') or name == '2':
                shot(f'l-{tag}-{name}')
            if name == '2':                                 # each part of the settings, and what is behind it
                sh('input swipe 360 1200 360 300 300')
                time.sleep(0.8)
                left += english_left(tag, screen())
                for k in ('performance', 'graphics', 'audio', 'input', 'version', 'release_info'):
                    if tap(w[k], scroll=2, last=k == 'version'):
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


def build(phone, name, pictures):
    want = json.load(open(FIX + '/expected.json'))[phone]
    for f in want['files'].values():
        adb('push', f'{FIX}/{phone}/{f}', '/sdcard/Download/' + f)
    sh('content call --uri content://media --method scan_volume --arg external_primary')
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
    adb('push', f'{FIX}/ngageqd/RH2941.026', '/sdcard/Download/wrong.symphone')
    sh('content call --uri content://media --method scan_volume --arg external_primary')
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
        if not {EN['files'], 'RH2941.0C1', EN['components']} & set(s):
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
        m = find(w['emu_menu'], seconds=2)
        if m is not None:
            m.tap()
            shot('a-menu')
            left = english_left('ar', screen())
            if left:
                fail(f'ar: English is left in the menu: {left}')
        else:
            fail(f'no menu button: {[n.desc or n.text for n in screen()][:14]}')
        stop()
        choose_language('en', 'ar')
        stop()


m = re.findall(r'(?:navigationBars|NAVIGATION_BAR)\b[^\n]*?rame=\[0,(\d+)\]\[720,1480\]', sh('dumpsys window'))
if m:
    BARS[1] = int(m[0])
print(f'Android\'s bars: above {BARS[0]}, below {BARS[1]}' + ('' if m else ' (not said by Android)'))
sh('settings put system accelerometer_rotation 0; settings put global window_animation_scale 0; settings put global transition_animation_scale 0')
for f in (themes, firmware, rotate, rtl_dark, languages):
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
