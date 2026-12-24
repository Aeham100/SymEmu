# Nokia N70

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-84 |
| Symbian version | Symbian 8.1a |
| Symbian editions | S60 2nd Edition, Feature Pack 3 |
| Firmware format | Nokia BB5 flash files (FIASCO containers): `.C0` system image and `.V..` variant |
| Version SymEmu is made for | 5.1003.3.0.1 |
| In SymEmu | Boots to its home screen and menu in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 5.1003.3.0.1 | unknown | unknown | unknown | [Device page](../../docs/devices/nokia-n70-rm84/bring-up.md) |
| 5.0737 (files `RM84_50737301`) | unknown | unknown | unknown | [Device page](../../docs/devices/nokia-n70-rm84/bring-up.md) |
| 5.0705.3.0.1 | 2007-01-30 | unknown | unknown | [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged. Files can come inside a ZIP; unpack other archives first.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM84_51003301.C0` | System image | yes | unknown | `b74582bd8052906ae9d7b22a53b6b01a86b574fb11493da70a3099bc4776af4f` |
| `RM84_51003301.V05` | Variant | optional | unknown | `e6893e9f19fd1a93e0b36136fa89d61c174233bb29328fe1f6cd15051337e190` |

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[page about this phone](../../docs/devices/nokia-n70-rm84/bring-up.md), not from files in this folder.

## Compatibility

- Boots to its home screen and menu in Qembian on a PC. Not tried on Android yet.
- The Firmware Builder has been tested with made-up files only, not with real firmware yet.
- The emulated board is made for 5.1003.3.0.1. Another version will probably not start.
- The lens cover can be opened and closed from the phone's menu in the app.

## Installation

No PC is needed. In SymEmu:

1. Copy the files of your own phone to the Android device.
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
