# SymEmu 1.0.0-beta1.5 – Firmware Builder & Customization Update

Classic Symbian phones on Android, based on [Qembian](https://github.com/emgfc/qembian).

## New

- **Firmware Builder.** Makes the phone package of 22 phones before Symbian 9 (Nokia 7650 to N90, N-Gage, Communicators, 7710,
  Sony Ericsson P800 to P910i) from your own phone's flash files, on the Android device, without a PC. It recognises the
  files, chooses the phone, checks checksums and versions, shows its progress, explains errors, and keeps your projects.
  [How it works](FIRMWARE-BUILDER.md)
- **Firmware Manager.** Shows, checks, exports and removes the phones on your device.
- **20 languages.** English, Arabic, Spanish, French, German, Italian, Portuguese, Brazilian Portuguese, Russian, Turkish, Persian,
  Hindi, Chinese (simplified and traditional), Japanese, Korean, Indonesian, Vietnamese, Polish and Ukrainian. The app changes at
  once and remembers your choice. Arabic and Persian run from right to left.
- **Dark Mode**, Light Mode and System Default, on every screen.
- **New Settings:** Appearance, Language, Firmware, Emulator (performance, graphics, audio, input controls) and About, with the
  open-source licenses.

## Fixed

- Turning the device while a phone package was being added lost the progress and the result.
- Too little memory while adding a package ended the app; now it gives a message.
- The Nokia 808 page drew its texts anew twice a second even when nothing had changed.

## Which APK

- `SymEmu-1.0.0-beta1.5.apk` is the one to install: Android 10 and newer. ARM64 devices get everything; 32-bit ARM devices get the
  Nokia 808 only.
- `SymEmu-1.0.0-beta1.5-debug.apk` is the same app for developers (a debugger can attach).
- Both are signed with the project's public test key, like beta1, so they install over it and your phones stay. If a later version
  has another key, Android will ask you to uninstall first, which also deletes the phones you added: export them before.

[Installing, step by step](INSTALL.md)

## What has been tested, and what has not

| | State |
|---|---|
| The app | Used through its screens on Android 10, 11, 12, 13, 14 and 15 (ARM64, in a container) and on Android 16 (Google's emulator, without starting a phone). Not yet tried on a real device |
| Languages and themes | Each of the 20 languages chosen in the running app: no English left on its main screens, still there after a restart. Each theme chosen, and still there after a restart. The translations were not checked by native speakers |
| Firmware Builder | For nine phones, at least one of each kind of firmware file, it makes the same images as Qembian's own PC tools, from made-up test files in the makers' formats. **Not yet tried with a real firmware file** |
| Open Symbian | Starts and takes commands by keyboard and touch |
| Nokia 808 | Qembian ran it on real Android phones. SymEmu's version passes its start check, but has not been tried with firmware |
| 35 phones marked "Boots on PC" | Boot to the home screen in Qembian on a PC. Not tried in this app |
| 12 phones marked "Experimental" | Stop before a usable home screen, or were never started |

## Known limits

- No firmware is included, and none is offered for download.
- Phones from Symbian 9 on (N73, N95, E71, 5800, N8, 808 and others) still need a PC to make their package
  ([how](FIRMWARE.md)): each needs a kernel built for it. The Firmware Builder recognises their files and says so.
- A phone works best with the firmware version Qembian was made for; the Firmware Builder names it and warns about others.
- MP3 and AAC are silent on all phones. Phones before S60 3rd Edition have no sound at all.
- The phones are offline: the app has no internet permission. They do not use Android's camera, GPS or mobile network either.
- The 808 needs a device with 4 KB memory pages. Some new devices use 16 KB pages.
- A save state takes about 120 MB. Phones before Symbian 9 and those with GPU graphics have none.
- Speed on real devices is not measured yet. The first start of an older phone can show a black screen for minutes while it
  formats its memory.
