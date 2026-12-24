# Nokia E71

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-346 |
| Symbian version | Symbian 9.2 |
| Symbian editions | S60 3rd Edition, Feature Pack 1 |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core `.c00` and language file `.v..` |
| Version SymEmu is made for | 300.21.012 |
| In SymEmu | Experimental: does not start yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 500.21.009, 501.21.001 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 410.21.010, 410.21.013 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 300.21.012 | 2009-06-18 | unknown | unknown | [Profile](../../models/nokia-e71-rm346/firmware/300.21.012/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 210.21.006 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 200.21.118 | 2008-11-27 | unknown | unknown | [Profile](../../models/nokia-e71-rm346/firmware/200.21.118/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 110.07.127 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 100.07.76 (first version sold, with 100.07.81) | 2008-06-08 | unknown | unknown | [Profile](../../models/nokia-e71-rm346/firmware/100.07.76/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `rm346_300.21.012_prd.c00` | Core | yes | unknown | unknown |
| `rm346_300.21.012_prd.v14` | Languages | yes | unknown | unknown |
| `rm346_300.21.012.01U` | User data as shipped | optional | unknown | unknown |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-e71-rm346/firmware/300.21.012/firmware.toml).

No checksum of these files is recorded in this repository, so none is given.

## Compatibility

- Experimental: does not start yet.
- A package can be made, but the phone does not reach a usable screen. This is for developers.
- Qembian also has profiles for 200.21.118 and 100.07.76. The package for the app is made from 300.21.012 only.
- The app shows a number keypad for this phone, not its letter keys.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-e71-rm346
python3 tools/device.py build nokia-e71-rm346 --kernel
python3 tools/symemu/pack.py nokia-e71-rm346
```

The last command writes `build/symemu/phones/nokia-e71-rm346.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
