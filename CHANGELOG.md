# Changelog

SymEmu's own changes. What came from Qembian is in Qembian's history.

## 1.0.0-beta1.5 (2026-12-23)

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
- `tools/symemu/pack.py --app-assets`; tests for the builder, the translations, and the app's screens on Android 12, 14 and 16.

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
