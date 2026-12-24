# Building the SymEmu app

## The easy way: GitHub Actions

Every push builds everything from source ([android.yml](../../.github/workflows/android.yml)): both 808 kernels, the QEMU
engine and the app with its unit tests and lint. Then it runs the APK in arm64 Androids
([android-test.yml](../../.github/workflows/android-test.yml)). Open the run on the repository's Actions page and download
the artifact **SymEmu**; it holds the debug and the release APK. The parts that did not change come from a cache.

[open-symbian-rom.yml](../../.github/workflows/open-symbian-rom.yml) builds the ROM inside the app and commits it to the
branch in `android-hosted/app/src/main/assets/open-symbian/`, with its sources and checksum in `SOURCES.txt`.

## On your own PC

A Linux x86-64 machine with these packages (Ubuntu 24.04 names):

    gcc-aarch64-linux-gnu g++-aarch64-linux-gnu binutils-aarch64-linux-gnu clang lld llvm ninja-build pkg-config
    flex bison device-tree-compiler xxd python3-venv        and from pip: meson 1.6.1

and the Android SDK with `platforms;android-36`, `build-tools;36.0.0`, `cmake;3.22.1` and `ndk;28.2.13676358`; JDK 17.

```sh
export ANDROID_HOME=/path/to/sdk ANDROID_NDK=/path/to/sdk/ndk/28.2.13676358
scripts/fetch.sh                                         # QEMU's source among others (sources.lock); or only that file
python3 scripts/setup-hosted-epocroot.py                 # Symbian's kernel sources, patched, in build/epocroot
python3 tools/hosted/htest.py --arch arm --rom nokia-808-rm807 --build-only kn_efile
python3 tools/hosted/htest.py --arch a64 --rom nokia-808-rm807 --build-only kn_efile
tools/hosted/android/gl_deps.sh                          # glib, OpenVG and GL headers for both ABIs
scripts/build-qemu-symemu.sh android                     # libsymemu-qemu.so (arm64)
cd android-hosted && ./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

The APKs are in `android-hosted/app/build/outputs/apk/`. In Android Studio, open the folder `android-hosted` after the
steps before the last one: Gradle packs the native parts but does not build the kernels or QEMU.

| Part | Built by | In the APK |
|---|---|---|
| hosted 808 kernel, arm64 and ARM32 | `tools/hosted/htest.py` | `libsymbian.so` (arm64), `libsymbian32.so` (both ABIs) |
| its GL server, and the starter with the sound output | CMake, from Gradle | `libhostedgl.so`, `libhostedjni.so` |
| QEMU 11.1.3 with qembian's boards | `scripts/build-qemu-symemu.sh`, `android/native/` | `libsymemu-qemu.so` (arm64 only) |
| Symbian's text shell | `open-symbian-rom.yml` | `assets/open-symbian/` |

On a 32-bit-only phone the app offers just the 808: QEMU 11 has no 32-bit hosts.

## Signing

Both APKs are signed with `android-hosted/app/debug.keystore`, which is in the repository so that every build installs over
the one before it. That key is public: anyone can sign with it, so it is for tests and early betas only. For your own
releases make a key and name it in the environment; the release APK is then signed with yours:

```sh
keytool -genkeypair -keystore ~/symemu.keystore -alias symemu -keyalg RSA -keysize 4096 -validity 10000
export SYMEMU_KEYSTORE=~/symemu.keystore SYMEMU_KEYSTORE_PASSWORD=... SYMEMU_KEY=symemu
```

Keep the key and its password out of git, and keep a copy: without it you cannot update an app people have installed.

## Releases

1. Set `versionName` and `versionCode` in `android-hosted/app/build.gradle.kts`, push, and wait for "Android APK" to pass.
2. On GitHub, publish a release with the tag `v` + `versionName` (for example `v1.0.0-beta2.0.1`) on that commit.

`.github/workflows/release.yml` then attaches the release and the debug APK that were built and tested for the tagged commit. It refuses a failed
build, a tag that does not fit the APK's version, and code changed since the build.

## Tests

```sh
pip install numpy                                # some extractors the Firmware Builder is compared with
python3 -m unittest tests.symemu_pack_test tests.hosted_sound_test tests.android_hosted_app_test \
  tests.symemu_builder_test tests.symemu_strings_test
cd android-hosted && ./gradlew testDebugUnitTest
.github/scripts/android-test.sh APK OUTDIR      # an arm64 Linux machine with Docker and binder
```

The last one starts the APK in a real Android (`ANDROID=10.0.0` to `15.0.0`), then uses the app like a person
(`android-ui-test.py`): it chooses each of the 20 languages and looks for English that is left, changes the theme and restarts the app, and
takes made-up flash files through the Firmware Builder, the export, the import and the emulator. Android 16 does not start in a
container on GitHub's machines: `android-screens-test.sh` does the same in Google's emulator on an x86 PC, except starting a phone.
