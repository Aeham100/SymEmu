#!/usr/bin/env bash
# Runs the APK in an arm64 Android (redroid, Android in a container: the runner's own CPU runs the app's native code) and
# takes pictures of it. No phone firmware: the 808's start check, the app's screens and the built-in open-source Symbian.
# Then android-ui-test.py uses the app through its screens: languages, themes, Firmware Builder, import and export.
# Usage: [ANDROID=14.0.0] android-test.sh APK OUTDIR    (needs docker, adb, python3-pil, binder in the kernel)
set -uo pipefail
export ANDROID_SERIAL=localhost:15555        # not 5555: adb would list that one twice (emulator-5554)
APK=$1; OUT=$2; P=com.symemu.android; mkdir -p "$OUT"
sh_() { timeout 40 adb shell "$@" 2>&1 | tr -d '\r'; }
shot() { timeout 40 adb exec-out screencap -p > "$OUT/$1.png"; echo "picture $1: $(stat -c %s "$OUT/$1.png") bytes, on top: $(sh_ dumpsys activity activities | grep -oE 'topResumedActivity.*|mResumedActivity.*' | sed -n 1p | cut -c1-140)"; }
fail=0; bad() { echo "BAD: $*"; fail=1; }

# the phone's own picture has to be on the screen, not only its keys around a black hole
phone() { shot "$1"; python3 "$(dirname "$0")/phone-picture.py" "$OUT/$1.png" || bad "no picture from the phone: $1"; }

image=redroid/redroid:${ANDROID:-14.0.0}_64only-latest
docker pull -q "$image" || { image=redroid/redroid:$ANDROID-latest; docker pull -q "$image"; }     # the older ones have 32-bit parts
docker run -d --privileged --name android -p 15555:5555 "$image" \
  androidboot.redroid_width=720 androidboot.redroid_height=1480 androidboot.redroid_dpi=320 androidboot.redroid_gpu_mode=guest > /dev/null || exit 1
for _ in $(seq 100); do
  adb connect localhost:15555 > /dev/null 2>&1
  [ "$(sh_ getprop sys.boot_completed)" = 1 ] && break
  adb devices | grep -q "$ANDROID_SERIAL.*offline" && adb disconnect "$ANDROID_SERIAL" > /dev/null      # connected too early, it stays offline
  sleep 3
done
echo "Android $(sh_ getprop ro.build.version.release), $(sh_ getprop ro.product.cpu.abilist), kernel $(sh_ uname -r), page $(sh_ getconf PAGE_SIZE)"
[ "$(sh_ getprop sys.boot_completed)" = 1 ] || { docker logs android | tail; echo "BAD: Android did not start"; timeout 40 adb logcat -d -b all | grep -aE 'FATAL|Fatal signal|Abort message|SystemServer|died|crash' | tail -40 | cut -c1-260; exit 1; }
adb root > /dev/null 2>&1; sleep 2; adb connect localhost:15555 > /dev/null 2>&1
adb install -g "$APK" || exit 1

sh_ settings put secure immersive_mode_confirmations confirmed      # Android's "Viewing full screen" notice takes the first keys
adb logcat -c
sh_ am start -W -n $P/.HomeActivity | grep -E 'Status|TotalTime|Error'
sleep 4; shot 1-home

sh_ am start -W -n $P/.MainActivity --es action preflight | grep -E 'Status|Error'
sleep 12; shot 2-808-check
# without firmware the app offers no start check: its program by hand, as the app's user. Steps 1-6 are the host's (memory
# layout, threads, signals, generated code)
lib=$(sh_ dumpsys package $P | sed -n 's/.*legacyNativeLibraryDir=//p' | sed -n 1p)/arm64/libsymbian.so
uid=$(sh_ stat -c %u /data/data/$P)
sh_ "cd /data/data/$P && su $uid sh -c 'PROBE_FD=1 $lib --preflight'; echo end \$?" > "$OUT/preflight.txt"
grep -a '^PROBE' "$OUT/preflight.txt" | grep -av ' lowmap ' | cut -c1-160
{ grep -qa '^PROBE 6 jit-chain ok' "$OUT/preflight.txt" && ! grep -qa '^PROBE [1-6] .* fail' "$OUT/preflight.txt"; } || bad "the 808 program's start check"

unzip -Z1 "$APK" > "$OUT/apk-files.txt"; grep -F assets/ "$OUT/apk-files.txt"
if grep -qx assets/open-symbian/rom.img.gzip "$OUT/apk-files.txt"; then
  sh_ am start -W -n $P/.EmulatorActivity --es phone open-symbian | grep -E 'Status|Error'
  sleep 25; phone 3-open-symbian
  sh_ input text help; sh_ input keyevent 66; sleep 5; phone 4-open-symbian-help
  # the same by touch, on the app's own keys: "ps" and Enter (places for this 720x1480 screen)
  sh_ input keyevent 62; sleep 1             # help's "Press any key to continue"
  for at in "684 1150" "120 1245" "655 1430"; do sh_ input swipe $at $at 120; sleep 1; done; sleep 4; phone 5-open-symbian-touch
  sh_ "cat /data/data/$P/files/data/*/engine.log" | tail -20 > "$OUT/engine.txt"
  [ -n "$(sh_ pidof $P:qemu)" ] || bad "the QEMU process is gone"
else
  bad "no built-in ROM in this APK"
fi
python3 -u "$(dirname "$0")/android-ui-test.py" "$OUT" || fail=1
timeout 40 adb logcat -d > "$OUT/logcat.txt"
grep -aE "FATAL EXCEPTION|Fatal signal|UnsatisfiedLink|dlopen failed" "$OUT/logcat.txt" | grep -av bluetooth && bad "a crash in the log"      # the container has no Bluetooth chip, Android's service dies of it
grep -aE ' (E|F|W) (AndroidRuntime|DEBUG|libc|SymEmu)|SymEmu' "$OUT/logcat.txt" | tail -60 > "$OUT/crash.txt"
[ $fail = 0 ] || {      # whether Android's own services died first
  echo "-- services:"; adb logcat -d -b all | grep -aE "gralloc-mapper is missing|hwservicemanager|lowmemorykiller|lmkd|serviceDied|binderDied|has died" | head -12 | cut -c1-220
  adb shell getprop | tr -d '\r' | grep -E "init.svc.*(gralloc|hwservice|composer|surfaceflinger)"
  echo "-- kernel:"; sudo dmesg | grep -iE "oom|killed process|out of memory|segfault|init: .*(exited|killed|signal|crash)" | tail -15 | cut -c1-220; free -m | sed -n 2p
}
exit $fail
