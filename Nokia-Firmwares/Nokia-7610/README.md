# Nokia 7610

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RH-51 |
| Symbian version | Symbian 7.0s |
| Symbian editions | S60 2nd Edition, Feature Pack 1 |
| Firmware format | Nokia DCT4 flash files: one system image (MCU) and one language and settings file (PPM) |
| Version SymEmu is made for | the files `PE706420`, see below |
| In SymEmu | Boots to its home screen in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 7.0642.0 | unknown | unknown | unknown | [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html) |
| 4.20 (files `PE706420`) | unknown | unknown | unknown | [Device page](../../docs/devices/nokia-7610-rh51/bring-up.md) |

These two rows are probably the same firmware: this repository calls it V 4.20, while the file number 706420 matches the
7.0642.0 of the other source. Compare your file names, not only the version number.

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged. Files can come inside a ZIP; unpack other archives first.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RH51_52_67_68PE706420.C1` | System image (MCU), shared with the 6670 | yes | unknown | unknown |
| `RH51PE706420.26` | Language and settings (PPM) of the 7610 | yes | unknown | unknown |

No checksum of these files is recorded in this repository, so none is given.

## Compatibility

- Boots to its home screen in Qembian on a PC. Not tried on Android yet.
- The Firmware Builder has been tested with made-up files only, not with real firmware yet.
- The emulated board is made for the files `PE706420`. Another version will probably not start.
- The 6670 uses the same system image but its own PPM file (`RH67...`). Take the one that starts with `RH51`.

## Installation

No PC is needed. In SymEmu:

1. Copy both files of your own phone to the Android device.
2. Open **Firmware Builder**, choose **New project** and add the files.
3. Run **Check**. It says whether the files are the ones SymEmu knows.
4. Choose **Build the package**, then **Add it to this device**.

All steps and messages: [FIRMWARE-BUILDER.md](../../docs/symemu/FIRMWARE-BUILDER.md).

These notes are about SymEmu. They do not explain how to flash a real phone.

## Legal status and official sources

- **Redistribution: not authorized.** No permission from the rights holders is known, so the firmware is neither stored nor linked here.
- **Your own copy:** use only files that you got lawfully for your own phone:
  [how to provide your own firmware](../README.md#how-to-provide-your-own-firmware).
- **Official download: none known.** Microsoft
  [ended Nokia's update service](https://allaboutsymbian.com/news/item/21114_Symbian_over_the_air_and_Nokia.php) at the end of December 2015.
  Its "Nokia Software Recovery Tool" was
  [reported to work again](https://allaboutsymbian.com/news/item/21767_Nokia_Software_Recovery_Tool_N.php) in October 2016, but not for phones
  before Symbian^3 such as this one.

## Sources

- Files of this repository (profile, device page, checksum list). Their data was read from the firmware itself.
- [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html): "How to check your Firmware Version", Nokia inside blog, 2 April 2008. A list made by its author.

[Back to the collection](../README.md)
