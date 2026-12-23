#!/usr/bin/env bash
# The app's screens in Google's Android emulator on an x86 PC, for Android versions that do not run as a container. The emulator
# translates ARM apps, but not a phone's kernel or QEMU: only android-ui-test.py's part without a running phone.
# Usage: android-screens-test.sh APK OUTDIR API    (needs KVM, the Android SDK, python3-pil)
set -uo pipefail
APK=$1; OUT=$2; API=$3; mkdir -p "$OUT"
export ANDROID_SERIAL=emulator-5554 SCREENS_ONLY=1 PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
export ANDROID_AVD_HOME="$HOME/avd"; mkdir -p "$ANDROID_AVD_HOME"      # avdmanager and emulator look in different places otherwise
image="system-images;android-$API;google_apis;x86_64"
yes 2>/dev/null | sdkmanager --install emulator platform-tools "$image" > sdk.log 2>&1
[ -d "$ANDROID_HOME/${image//;//}" ] || { tail -c 2000 sdk.log; echo "BAD: no Android $API"; exit 1; }
echo no | avdmanager create avd -f -n t -k "$image" >> sdk.log 2>&1 || { tail sdk.log; exit 1; }
ini="$ANDROID_AVD_HOME/t.avd/config.ini"
sed -i -E '/^(hw.lcd|hw.ramSize|hw.keyboard|disk.dataPartition|skin|hw.cpu.ncore|showDeviceFrame)/d' "$ini"
printf '%s\n' hw.lcd.width=720 hw.lcd.height=1480 hw.lcd.density=320 hw.ramSize=6144 hw.cpu.ncore=4 hw.keyboard=yes disk.dataPartition.size=8G >> "$ini"
emulator -avd t -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > emulator.log 2>&1 &
for _ in $(seq 120); do [ "$(timeout 20 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done
s() { timeout 60 adb shell "$@" 2>&1 | tr -d '\r'; }
echo "Android $(s getprop ro.build.version.release), API $(s getprop ro.build.version.sdk), $(s getprop ro.product.cpu.abilist), $(s wm size)"
[ "$(s getprop sys.boot_completed)" = 1 ] || { tail -20 emulator.log; echo "BAD: Android did not start"; exit 1; }
adb root > /dev/null; sleep 3; adb wait-for-device; sleep 20
adb install -g "$APK" || exit 1
adb logcat -c
fail=0
python3 -u "$(dirname "$0")/android-ui-test.py" "$OUT" || fail=1
timeout 60 adb logcat -d > "$OUT/logcat.txt"
grep -aE "FATAL EXCEPTION|Fatal signal" -A4 "$OUT/logcat.txt" | grep -a symemu && { echo "BAD: a crash in the log"; fail=1; }
grep -aE ' (E|F|W) (AndroidRuntime|DEBUG|libc|SymEmu)' "$OUT/logcat.txt" | tail -60 > "$OUT/crash.txt"
exit $fail
