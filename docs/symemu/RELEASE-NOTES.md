# SymEmu 1.0.0-beta1

The first version of SymEmu: classic Symbian phones on Android, based on [Qembian](https://github.com/emgfc/qembian).

## Which APK

- One APK for Android 10 and newer. ARM64 devices get everything; 32-bit ARM devices get the Nokia 808 only.
- It is signed with the project's public test key. A later version signed with another key cannot update it: Android will ask
  you to uninstall first, which also deletes the phones you added.

## What you can do with it

- Start **Open Symbian** right after installing. It is Symbian's own kernel, file server, window server and text
  shell, built from the Symbian Foundation's published sources. There is no phone interface in it: you get a blue screen with a
  command line. Type `help`, `dir` or `ps`.
- Add phones from your own firmware. A PC turns the firmware into one `.symphone` file ([how](FIRMWARE.md)); the app adds it
  with Android's file picker.
- On-screen keys for each phone, touch, lids and slides, outer displays, save states (phones without GPU graphics), sound.

## What has been tested, and what has not

| | State |
|---|---|
| The app and Open Symbian | Start, and take commands by keyboard and touch, in an ARM64 Android 14 (in a container on a server). Not yet tried on a real phone |
| Nokia 808 | Qembian ran it on real Android phones. SymEmu's version passes its start check on Android 14, but has not been tried with firmware: not its new sound, and not its new package format |
| 35 phones marked "Boots on PC" | Boot to the home screen in Qembian on a PC. Not tried in this app |
| 12 phones marked "Experimental" | Stop before a usable home screen, or were never started |

## Known limits

- No firmware is included, and none is offered for download.
- MP3 and AAC are silent on all phones. Older phones (before S60 3rd Edition) have no sound at all.
- The phones are offline: the app has no internet permission. They do not use Android's camera, GPS or mobile network either.
- The 808 needs a device with 4 KB memory pages. Some new devices use 16 KB pages.
- A save state takes about 120 MB.
- Speed on real devices is not measured yet. The first start of an older phone can show a black screen for minutes while it
  formats its memory.

## Fixed on the way

- The open-source ROM did not start: a compiler optimisation made Symbian's program loader look for drive Z: under the wrong
  number (`patches/linux_build/0001-gcce-release-no-strict-aliasing.patch`).
