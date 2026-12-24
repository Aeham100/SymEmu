# Nokia N97

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-505 |
| Symbian version | Symbian 9.4 |
| Symbian editions | S60 5th Edition |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core `.C00`, languages (rofs2) `.V..`, customer variant (rofs3) `.fpsx` |
| Version SymEmu is made for | 20.0.019 |
| In SymEmu | Experimental: reaches the first-start wizard. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 22.0.110 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 21.0.045, 21.2.045 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.0.019 | 2009-10-13 | unknown | unknown | [Profile](../../models/nokia-n97-rm505/firmware/v_20.0.019/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.1.021, 20.2.019 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 11.0.021 | 2009-06-15 | unknown | unknown | [Profile](../../models/nokia-n97-rm505/firmware/11.0.021/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 10.0.012 (first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM-505_20.0.019_prd.core.C00` | Core | yes | unknown | unknown |
| `RM-505_20.0.019_prd.rofs2.V11` | Languages | yes | unknown | unknown |
| `RM-505_20.0.019_C01_prd.rofs3.fpsx` | Customer variant | yes | unknown | unknown |
| `RM505_507_20.0.019_uda_3_001.uda.fpsx` | User data as shipped | optional | unknown | unknown |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-n97-rm505/firmware/v_20.0.019/firmware.toml).

No checksum of these files is recorded in this repository, so none is given.

## Compatibility

- Experimental: reaches the first-start wizard.
- Qembian also has a profile for 11.0.021. The package for the app is made from 20.0.019 only.
- The N97 mini is another phone and is not part of this collection.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-n97-rm505
python3 tools/device.py build nokia-n97-rm505 --kernel
python3 tools/symemu/pack.py nokia-n97-rm505
```

The last command writes `build/symemu/phones/nokia-n97-rm505.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
