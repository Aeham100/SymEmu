# SymEmu

Symbian Emulator for Android

A Qembian-based project bringing classic Nokia Symbian phones to Android.

<p align="center">SymEmu

Experience classic Symbian on your Android device.

</p>---

About

SymEmu is an Android-focused fork of "Qembian" (https://github.com/emgfc/qembian), an open-source project for running original Nokia S60 and Sony Ericsson UIQ Symbian firmware.

The goal of SymEmu is to provide a redesigned Android application while preserving Qembian's original emulation and hosted-kernel technology.

Features

- Native Android application.
- No root required.
- Nokia Symbian Belle emulation.
- Touchscreen support.
- GPU-accelerated graphics.
- Audio support.
- Virtual Nokia device experience.
- Firmware importing.
- Emulator diagnostics.
- ARM32 and ARM64 execution paths where supported.

Note: The initial Android implementation is based on Qembian's Nokia 808 hosted application. Other device profiles and Symbian versions are future expansion goals, not guaranteed Android features.

Supported Android Versions

Requirement| Support
Android 10+| Upstream baseline
ARM64| Supported
ARM32| Supported
Root access| Not required
Firmware| User-provided

Actual device compatibility depends on CPU architecture, kernel, memory page size, and other system requirements.

Supported Symbian Devices

The upstream Qembian project has boot-tested devices including:

- Nokia 808 PureView
- Nokia N8
- Nokia N95 8GB
- Nokia 5800 XpressMusic
- Nokia N73
- Nokia E61
- Sony Ericsson P1i
- Sony Ericsson P990i

These are upstream project capabilities, not a claim that every device currently works in the Android app.

Installation

1. Download the SymEmu APK from the GitHub Releases page.
2. Install it on a compatible Android device.
3. Open SymEmu.
4. Import your legally obtained compatible firmware.
5. Follow the compatibility checks.
6. Start the emulator.

No firmware is included in the standard APK.

Building from Source

Requirements

- Linux x86-64 development environment.
- Git.
- Python 3.11 or newer.
- Android SDK and NDK.
- Java/Gradle toolchain required by the project.
- Android device with ADB for testing.

Clone the repository

git clone https://github.com/YOUR_USERNAME/SymEmu.git

cd SymEmu

Build the native Android dependencies

Follow the upstream Qembian build instructions and prepare the hosted Android dependencies.

tools/hosted/android/gl_deps.sh

python3 tools/hosted/htest.py \
  --arch arm \
  --rom nokia-808-rm807 \
  --build-only kn_efile

Build the APK

tools/hosted/android/m1.sh build

Install

tools/hosted/android/m1.sh install

Additional build details are available in the upstream "Android Hosted README" (https://github.com/emgfc/qembian/tree/master/android-hosted).

Build commands and package configuration must be updated as needed for the SymEmu fork.

Project Roadmap

- [x] Identify Qembian as the upstream project.
- [x] Select the native Android implementation as the starting point.
- [ ] Create SymEmu fork.
- [ ] Replace Qembian branding.
- [ ] Create SymEmu application icon.
- [ ] Redesign Android interface.
- [ ] Update Android application ID.
- [ ] Improve device selection.
- [ ] Improve firmware management.
- [ ] Test Android compatibility.
- [ ] Publish first debug APK.
- [ ] Publish signed release APK.
- [ ] Expand supported Symbian device profiles.

Screenshots

Screenshots will be added after the SymEmu Android interface is implemented.

Firmware Disclaimer

SymEmu does not distribute Nokia or Sony Ericsson firmware, copyrighted ROM images, or proprietary SDKs.

Users must supply firmware files they are legally entitled to use.

Credits

SymEmu is based on the work of:

- "Qembian" (https://github.com/emgfc/qembian)
- "QEMU" (https://www.qemu.org/)
- "Symbian Foundation" (https://www.eclipse.org/)
- Nokia and the original Symbian contributors.

All original licenses and third-party copyright notices must be preserved.

License

SymEmu will retain the applicable licenses of the upstream components.

Qembian's own code is MIT licensed, with certain components under EPL-1.0 and GPL-2.0-or-later. Individual third-party components retain their respective licenses.

See the "upstream LICENSE" (https://github.com/emgfc/qembian/blob/master/LICENSE) and individual source-file notices.

---

SymEmu

Classic Symbian. Modern Android.

A community-driven project dedicated to preserving the Symbian experience.