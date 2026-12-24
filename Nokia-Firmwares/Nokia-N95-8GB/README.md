# Nokia N95 8GB

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-320 (international), RM-321 (China, without WLAN) |
| Symbian version | Symbian 9.2 |
| Symbian editions | S60 3rd Edition, Feature Pack 1 |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core `.C0R` and language file `.v..` |
| Version SymEmu is made for | 35.0.001 (RM-320) |
| In SymEmu | Boots to its home screen in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 35.0.001 | 2009-11-11 | unknown | unknown | [Profile](../../models/nokia-n95-8gb-rm320/firmware/35.0.001/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 31.0.015 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 30.0.018 | 2008-07-15 | unknown | unknown | [Forum](https://allaboutsymbian.com/forum/thread/58226/), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.0.016 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 15.0.015 | 2007-12-11 | unknown | unknown | [Forum](https://allaboutsymbian.com/forum/thread/58226/), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 11.0.026 | 2007-11-01 | unknown | unknown | [Forum](https://allaboutsymbian.com/forum/thread/58226/), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 10.0.021 (first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM-320_35.0.001_PR.C0R` | Core | yes | unknown | `018dc62b2378801d26aa86e76e019236c57ac756925dc00a99b354f5ecbccf95` |
| `RM-320_35.0.001_PR.v13` | Languages | optional | unknown | `9797555aa695f7424bd8fe5f1aaf918ea35da628f01bdaeef7f80f1073212a86` |

SymEmu's tools look for exactly these names. The exception is the language file, whose ending may be `.v10` to `.v19`.

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[list of tested files](../../README.qembian.md), not from files in this folder.

## Compatibility

- Boots to its home screen in Qembian on a PC. Not tried on Android yet.
- The Chinese RM-321 has a profile, but nobody has started it: its firmware was not available to the project.
- The first N95 (RM-159) is another phone with [its own page](../Nokia-N95/README.md).

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-n95-8gb-rm320
python3 tools/device.py build nokia-n95-8gb-rm320 --kernel
python3 tools/symemu/pack.py nokia-n95-8gb-rm320
```

The last command writes `build/symemu/phones/nokia-n95-8gb-rm320.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
- [Forum](https://allaboutsymbian.com/forum/thread/58226/): "Nokia N95 Firmware versions", All About Symbian forum.

[Back to the collection](../README.md)
