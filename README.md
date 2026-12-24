# SymEmu

Symbian Emulator for Android

A Qembian-based project bringing classic Nokia Symbian phones to Android.

<p align="center"><b>SymEmu</b><br>Experience classic Symbian on your Android device.</p>

---

## About

SymEmu is an Android-focused fork of [Qembian](https://github.com/emgfc/qembian), an open-source project for running original
Nokia S60 and Sony Ericsson UIQ Symbian firmware. It keeps Qembian's technology and puts it in a new Android application:

- **The Nokia 808 runs without an emulator:** Qembian's Symbian kernel runs as a normal Android program on your phone's
  processor.
- **47 other phones have a QEMU board** from Qembian, from the Nokia 9210 (2001) to the Nokia 701 (2011). 37 of them reach
  their home screen in Qembian on a PC; 10 are experimental and stop earlier or were never started. This needs a 64-bit
  phone.
- **One Symbian is included:** the kernel, window server and text shell from the Symbian Foundation's open sources.

**Status: beta, version 1.0.0-beta2.0.1.** The hosted 808 is the part Qembian proved on real Android phones. No phone with real
firmware has been tried in SymEmu's QEMU engine on Android yet. The app says for each phone what is known about it.

New in this version: a **new home screen**, the **Floating Ball**, and a **Firmware Builder** that puts each file in its own place
([changelog](CHANGELOG.md)).

<p>
<img src="docs/symemu/images/home.webp" width="240" alt="SymEmu's home screen in the dark theme: quick actions, and the Floating Ball at the right edge">
<img src="docs/symemu/images/floating-ball.webp" width="240" alt="The Floating Ball's menu: Home, Start Emulator, Firmware Builder, My Devices, Settings, Close Menu">
<img src="docs/symemu/images/firmware-builder.webp" width="240" alt="The Firmware Builder with a Nokia 3650 project: system image and language and content image, each with its own file (made with test files)">
</p>
<p>
<img src="docs/symemu/images/open-symbian.webp" width="240" alt="Open Symbian's text shell after the help command, with the on-screen keyboard">
<img src="docs/symemu/images/settings.webp" width="240" alt="The settings in the light theme">
<img src="docs/symemu/images/arabic.webp" width="240" alt="The home screen in Arabic, from right to left">
<img src="docs/symemu/images/808-check.webp" width="240" alt="The Nokia 808 page: each check of the Android phone with its result">
</p>

## Features

- Native Android application, no root.
- **Firmware Builder:** makes the phone package of 22 phones before Symbian 9 from your own phone's flash files, on the Android device
  ([how](docs/symemu/FIRMWARE-BUILDER.md)). Later phones need a PC for that.
- **Home screen:** quick actions, your phones, and what you did last.
- **Floating Ball:** a movable button with a small menu on every screen, and over other apps if you allow it
  ([how](docs/symemu/FLOATING-BALL.md)).
- **Firmware Manager:** checks, exports and removes the phones on your device.
- **20 languages:** English, Arabic, Spanish, French, German, Italian, Portuguese, Brazilian Portuguese, Russian, Turkish, Persian, Hindi,
  Chinese (simplified and traditional), Japanese, Korean, Indonesian, Vietnamese, Polish, Ukrainian. Arabic and Persian run from
  right to left. ([Corrections are welcome](docs/symemu/TRANSLATING.md).)
- **Dark, light or system theme** on every screen.
- A library of 48 phones, and one file per phone (`.symphone`) that you add with Android's file picker.
- Keys on the screen to match each phone: number keypad, full keyboard or front keys. Touch with several fingers where the
  phone had it.
- Lids, slides, flips and the outer displays of the phones that have them.
- Save states for the phones that draw in software (Symbian 9.1 and later).
- GPU-accelerated graphics for the 808, N8, E6-00 and 701.
- Sound for the 808 and the phones from S60 3rd Edition on. MP3 and AAC are not decoded yet.
- Start check and logs that say in plain words what is wrong.

## Requirements

| Requirement | Support |
|---|---|
| Android | 10 or newer |
| ARM64 | everything |
| ARM32 | the 808 only |
| Memory pages | 4 KB for the 808 |
| Root access | not required |
| Firmware | your own; none is included |

## Installation

1. Download the APK from the [Releases](https://github.com/Aeham100/SymEmu/releases) page.
2. Install it and open SymEmu.
3. Start "Open Symbian" to see whether the emulator runs on your phone.
4. For another phone, make its package from your own firmware: with the
   [Firmware Builder](docs/symemu/FIRMWARE-BUILDER.md) in the app (phones before Symbian 9), or
   [on a PC](docs/symemu/FIRMWARE.md) (all phones).

More: [docs/symemu/INSTALL.md](docs/symemu/INSTALL.md). What is tested and what is not: [release notes](docs/symemu/RELEASE-NOTES.md).

## Building

GitHub Actions builds everything on each push. For your own PC: [docs/symemu/BUILD.md](docs/symemu/BUILD.md).

## Roadmap

- [x] Identify Qembian as the upstream project.
- [x] Select the native Android implementation as the starting point.
- [x] Create SymEmu fork.
- [x] Replace Qembian branding.
- [x] Create SymEmu application icon.
- [x] Redesign Android interface.
- [x] Update Android application ID.
- [x] Improve device selection.
- [x] Improve firmware management.
- [x] Firmware Builder in the app (1.0.0-beta1.5). Not yet tried with a real firmware file.
- [x] 20 languages, dark and light themes (1.0.0-beta1.5).
- [x] New home screen and Floating Ball (1.0.0-beta2.0).
- [ ] Test Android compatibility on real phones.
- [x] Publish first APK (beta, signed with the test key).
- [ ] Publish signed release APK.
- [x] Expand supported Symbian device profiles.

## Firmware Disclaimer

SymEmu does not distribute Nokia or Sony Ericsson firmware, copyrighted ROM images, or proprietary SDKs. Users must supply
firmware files they are legally entitled to use.

## Credits

SymEmu is based on the work of:

- [Qembian](https://github.com/emgfc/qembian)
- [QEMU](https://www.qemu.org/)
- [Symbian Foundation](https://www.eclipse.org/)
- Nokia and the original Symbian contributors.

All original licenses and third-party copyright notices must be preserved. Upstream's own README is
[README.qembian.md](README.qembian.md).

## License

SymEmu retains the licenses of its upstream components. Qembian's own code is MIT licensed, with certain components under
EPL-1.0 and GPL-2.0-or-later. Individual third-party components retain their respective licenses. See [LICENSE](LICENSE) and
the individual source-file notices.

---

SymEmu: Classic Symbian. Modern Android.

A community-driven project dedicated to preserving the Symbian experience.
