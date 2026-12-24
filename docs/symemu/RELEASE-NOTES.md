# SymEmu 1.0.0-beta2.0.1 – Firmware and menu fixes

Classic Symbian phones on Android, based on [Qembian](https://github.com/emgfc/qembian).

## Fixed

- **Firmware Builder, Nokia 3650:** the system-image check now includes all three flash banks instead of measuring only the
  first 16 MB. `NHL83041.7C1` remains the **System image** and `NHL83041.726` remains the **Language and content image**.
  The ROM directory reader also uses Symbian's entry-byte size correctly.
- **Emulator session:** the old hamburger menu button is gone, so it no longer duplicates the Floating Ball menu. The
  Floating Ball is unchanged, and Back still opens the phone's own menu for save states, keys and other phone actions.
- A project made with beta1.5 is put right when you open it. You do not have to choose the files again.
- **Black phone picture on some Android 12 systems.** Seen on a test system only, not on Google's own Android 12.

## New

- **Home screen.** Quick actions, your phones, what you did last, and the phones SymEmu knows, each with what is known about it.
- **Floating Ball.** A round button you can drag anywhere: Home, Start Emulator, Firmware Builder, My Devices, Settings. Its
  icon, size, opacity, position and vibration are yours to choose. Over other apps only if you turn it on and Android allows it.
  [How it works](FLOATING-BALL.md)
- **Firmware Builder.** A card for each part: the file's name, kind and size, and whether it fits. Choose, replace and remove
  each part by itself; a chosen file is replaced only after a question. More mistakes are found before building.
  [How it works](FIRMWARE-BUILDER.md)
- **My Devices** is a screen of its own.
- A running phone stays on behind SymEmu's other screens, and the home screen leads back to it.

Everything is in all 20 languages, and in the dark and the light theme.

## Which APK

- `SymEmu-1.0.0-beta2.0.1.apk` is the one to install: Android 10 and newer. ARM64 devices get everything; 32-bit ARM devices get the
  Nokia 808 only.
- `SymEmu-1.0.0-beta2.0.1-debug.apk` is the same app for developers (a debugger can attach).
- Both are signed with the project's public test key, like beta1 and beta1.5, so they install over it and your phones stay. If a later version
  has another key, Android will ask you to uninstall first, which also deletes the phones you added: export them before.

[Installing, step by step](INSTALL.md)

## What has been tested, and what has not

| | State |
|---|---|
| The app | Used through its screens on Android 10, 11, 12, 13, 14 and 15 (ARM64, in a container) and on Android 16 (Google's emulator, without starting a phone). Not yet tried on a real device |
| Languages and themes | Each of the 20 languages chosen in the running app: no English left on its main screens, still there after a restart. Each theme chosen, and still there after a restart. The translations were not checked by native speakers |
| Firmware Builder | Only with made-up test files in the makers' formats, **not yet with a real firmware file**. For eleven phones, at least one of each kind of file, it makes the same images as Qembian's own PC tools. The Nokia 3650 regression uses a synthetic three-bank image; its two files were added in both orders, removed, chosen by hand and replaced, also after a restart |
| Open Symbian | Starts, shows its picture and takes commands by keyboard and touch on Android 10 to 15 |
| Nokia 808 | Qembian ran it on real Android phones. SymEmu's version passes its start check, but has not been tried with firmware |
| Floating Ball | Every entry of its menu, dragging, turning the device, a restart, its settings, over other apps with and without the permission, and around running Open Symbian. The emulator's old hamburger button is removed; Back still opens the phone menu |
| 37 phones marked "Boots on PC" | Boot to the home screen in Qembian on a PC. Not tried in this app |
| 10 phones marked "Experimental" | Stop before a usable home screen, or were never started |

## Known limits

- No firmware is included, and none is offered for download.
- Phones from Symbian 9 on (N73, N95, E71, 5800, N8, 808 and others) still need a PC to make their package
  ([how](FIRMWARE.md)): each needs a kernel built for it. The Firmware Builder recognises their files and says so.
- A phone works best with the firmware version Qembian was made for; the Firmware Builder names it and warns about others.
- MP3 and AAC are silent on all phones. Phones before S60 3rd Edition have no sound at all.
- The phones are offline: the app has no internet permission. They do not use Android's camera, GPS or mobile network either.
- The 808 needs a device with 4 KB memory pages. Some new devices use 16 KB pages.
- A save state takes about 120 MB. Phones before Symbian 9 and those with GPU graphics have none.
- One phone runs at a time. The ball over other apps goes away when Android ends SymEmu's process; it comes back when you open SymEmu.
- Speed on real devices is not measured yet. The first start of an older phone can show a black screen for minutes while it
  formats its memory.
