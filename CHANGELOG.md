# Changelog

SymEmu's own changes. What came from Qembian is in Qembian's history.

## 1.0.0-beta2.0.1 (2026-12-23)

### Fixed

- **Firmware Builder, Nokia 3650:** the system-image check now includes all three flash banks instead of measuring only the
  first 16 MB. The MCU and language file are distinguished by their contents, and the ROM directory reader uses Symbian's
  entry-byte size correctly.
- **Emulator session:** removed the old hamburger menu button. The Floating Ball remains available; Back still opens the
  phone's own menu for save states, keys and the other phone actions.

## 1.0.0-beta2.0 (2026-12-24)

### Fixed

- **Firmware Builder, Nokia 3650:** the language file `NHL83041.726` was taken for the system image, and the language and content
  image stayed empty. The language files of the early Nokia phones rewrite the ROM's first block, so they start with a valid
  ROM header, and every file with such a header counted as a system image. Now a file is a system image only when its data
  fills the ROM. The same mistake could happen with the 7650, N-Gage, N-Gage QD, 3660, 6600, 3230, 7610, 6670 and 6260.
- The order in which files are added no longer matters, and one part's file never takes the place of another's.
- Projects made with beta1.5 are put right when they are opened.
- **Running phones:** the phone's picture was black at times on an Android 12 test system with software graphics, also with
  beta1.5. Google's own Android 12 shows the same pixel format rightly. The app now uses the more common RGBA_8888, which
  both show, and the tests check that the phone's picture is really on the screen.

### Added

- **New home screen:** quick actions, your phones, recent activity (last session, added phones, projects), and a list of the
  phones SymEmu knows, each with what is known about it. **My Devices** is a screen of its own.
- **Floating Ball:** a movable button with a small menu on every screen. Icon, size, opacity, position, vibration; one place for
  the upright and one for the lying screen. Over other apps only if you turn it on and Android allows it.
  [How it works](docs/symemu/FLOATING-BALL.md)
- **Firmware Builder:** a card for each part with the file's name, kind, size and whether it fits; choose, replace and remove
  each part by itself. A chosen file is replaced only after a question.
- The check before building also finds a file used twice, a language file made for another ROM size, and a file of another phone.
- A running phone stays on behind SymEmu's other screens, and the home screen leads back to it.

### Changed

- The parts of a project have ids of their own (`system_image`, `language_content_image`, ...).
- The Nokia 3650 and 3660 are marked "Boots on PC": Qembian's notes record both running, with the camera.
- New icons. A new permission, "Display over other apps", used only for the ball outside SymEmu and off until you allow it.

## 1.0.0-beta1.5 (2026-12-24)

### Added

- **Firmware Builder:** makes the package of 22 phones before Symbian 9 from their original flash files, on the Android device.
  It recognises the files by content, chooses the phone, checks checksums and versions, shows progress, can be stopped, and
  explains errors. Projects are saved and can be opened again. [How it works](docs/symemu/FIRMWARE-BUILDER.md)
- **Firmware Manager:** shows, checks, exports and removes the phone packages on the device.
- **20 languages** with a selector in Settings: English, Arabic, Spanish, French, German, Italian, Portuguese, Brazilian
  Portuguese, Russian, Turkish, Persian, Hindi, Chinese (simplified and traditional), Japanese, Korean, Indonesian, Vietnamese,
  Polish and Ukrainian. Arabic and Persian run from right to left.
- **Dark, light and system themes** for all screens and the controls around a running phone, with a fading change.
- Open-source licenses in the app.
- `tools/symemu/pack.py --app-assets`; tests for the builder, the translations, and the app's screens on Android 10 to 16.

### Changed

- **Settings** are in five parts: Appearance, Language, Firmware, Emulator (performance, graphics, audio, input) and About.
- Long work (adding, checking, building, exporting) goes on when you turn the device or leave the screen.
- System errors are explained in the chosen language instead of Android's English texts.

### Fixed

- Turning the device while a phone package was being added lost the progress and the result, and let a second one start.
- Too little memory while adding a package ended the app; now it gives a message.
- The Nokia 808 page drew its texts anew twice a second even when nothing had changed.

## 1.0.0-beta1 (2026-12-23)

The first version: the hosted Nokia 808, QEMU with Qembian's boards for 47 more phones, Open Symbian, phone packages, on-screen
keys, save states, sound.
