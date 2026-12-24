# Nokia 5800 XpressMusic

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-356 (RM-428: Latin America) |
| Symbian version | Symbian 9.4 |
| Symbian editions | S60 5th Edition |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core `.C00`, languages (rofs2) `.V..`, customer variant (rofs3) `.fpsx` |
| Version SymEmu is made for | 31.0.101 |
| In SymEmu | Boots to its home screen and menu, with touch, in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 60.0.003 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 52.0.007 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 51.2.007 (RM-428) | unknown | Latin America | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 51.0.006 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 50.0.005 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 40.0.005 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 31.0.101 | 2009-09-16 | unknown | unknown | [Profile](../../models/nokia-5800-rm356/firmware/31.0.101/firmware.toml) |
| 31.0.008, 31.2.008 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 30.0.11 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 21.0.025 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.0.012 | 2009-01-26 | unknown | unknown | [Profile](../../models/nokia-5800-rm356/firmware/20.0.012/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 11.0.002, 11.0.008, 11.0.009 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 10.0.010 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 10.0.009 (first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM-356_31.0.101_prd.core.C00` | Core | yes | unknown | `bffaa4b9fb0e727934aa1ffb55ed48f98403f767227f4c746dc27cfe5ea834fb` |
| `RM-356_31.0.101_prd.rofs2.V05` | Languages | yes | unknown | `671054fe238ca5634b493f898ad1e415760c5b3b0fdc148c67af61c3fcb23812` |
| `RM-356_31.0.101_C01_prd.rofs3.fpsx` | Customer variant | yes | unknown | `1ce5ca18b5f923b64d10318a52fc61999e338f525d781692ea5611fff7407c1e` |

SymEmu's tools look for exactly these names. The exception is the language file, whose ending `.V..` may have any number.

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[list of tested files](../../README.qembian.md), not from files in this folder.

## Compatibility

- Boots to its home screen and menu, with touch, in Qembian on a PC. Not tried on Android yet.
- Qembian also has a profile for 20.0.012, which has not been started yet. The package for the app is made from 31.0.101 only.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-5800-rm356
python3 tools/device.py build nokia-5800-rm356 --kernel
python3 tools/symemu/pack.py nokia-5800-rm356
```

The last command writes `build/symemu/phones/nokia-5800-rm356.symphone`. Copy it to the Android device and choose **Add a phone package** in
SymEmu. The package contains your firmware: do not publish it.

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
- [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs): "Nokia firmware change logs", Nokia Developer Wiki, copy of 14 July 2012. Written by users; the page says that it is not an official Nokia page.

[Back to the collection](../README.md)
