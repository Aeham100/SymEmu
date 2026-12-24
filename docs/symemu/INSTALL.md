# Installing SymEmu

## What you need

- Android 10 or newer.
- An ARM processor. 64-bit ARM runs everything; 32-bit ARM runs the Nokia 808 only. Intel and AMD devices are not supported.
- For the Nokia 808: 3 GB of memory and memory pages of 4 KB. SymEmu's start check tells you.
- Your own firmware for every phone except the included Open Symbian.

## Install

1. On the [Releases](https://github.com/Aeham100/SymEmu/releases) page, download `SymEmu-<version>.apk`. The file ending in
   `-debug.apk` is for developers: a debugger can attach to it, and it is slower.
2. Open it. Android asks once whether your browser or file manager may install apps: allow it, then choose **Install**.
3. Open SymEmu and start **Open Symbian**. If a blue screen with a command line appears, the emulator works on your device.

With a PC: `adb install -r SymEmu-<version>.apk`

## Update

Install the newer APK over the old one. Your phones and settings stay. All versions so far are signed with the same key, the
project's public test key, and the debug APK too, so each one installs over the others (Android refuses an older version over a
newer one). If a later version changes the key, Android will ask you to uninstall first; that also deletes the phones you added,
so export them in the Firmware Manager before.

## Language and theme

Open **Settings** (the gear on the home screen, or the Floating Ball).

- **Language:** 20 languages, or the language of your Android. The app changes at once. On Android 13 and newer the same choice is also in
  Android's settings, under the app's languages.
- **Theme:** Light, Dark or System default.

Both stay after a restart and after an update.

## The Floating Ball

The round button at the edge of the screen. Touch it for a menu, drag it where you like it, change it or turn it off in
**Settings → Floating Ball**. It needs no permission inside SymEmu. [More](FLOATING-BALL.md)

## Add a phone

- A phone before Symbian 9 (7650 to N90, Communicators, P800 to P910i): make its package on the device,
  [FIRMWARE-BUILDER.md](FIRMWARE-BUILDER.md).
- A later phone: make its package on a PC, [FIRMWARE.md](FIRMWARE.md), copy the `.symphone` file to the device and choose
  **My Devices → Add a phone package**.

## Remove

Uninstalling SymEmu deletes all phones and projects with it. Exported packages stay where you saved them.
