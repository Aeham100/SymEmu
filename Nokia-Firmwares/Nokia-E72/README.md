# Nokia E72

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-530 |
| Symbian version | Symbian 9.3 |
| Symbian editions | S60 3rd Edition, Feature Pack 2 |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core, languages (rofs2) and customer variant (rofs3), all `.fpsx` |
| Version SymEmu is made for | 091.003 |
| In SymEmu | Experimental: reaches the first-start wizard. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 091.003 | 2012-04-03 | German (language file 07.01) | unknown | [Profile](../../models/nokia-e72-rm530/firmware/091.003/firmware.toml) |
| 081.003 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 071.004 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 054.005 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 052.005 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 051.018 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 031.023 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 022.007 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 21.024 (first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `rm530_091.003_prd.core.fpsx` | Core | yes | unknown | unknown |
| `rm530_091.003_07.01_German_QW3_prd.rofs2.fpsx` | Languages | yes | unknown | unknown |
| `rm530_091.003_C00.01_DEFAULT_prd.rofs3.fpsx` | Customer variant | yes | unknown | unknown |
| `rm530_091.003_U008.000_prd.uda.fpsx` | User data as shipped | optional | unknown | unknown |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-e72-rm530/firmware/091.003/firmware.toml).

No checksum of these files is recorded in this repository, so none is given.

## Compatibility

- Experimental: reaches the first-start wizard.
- The app shows a number keypad for this phone, not its letter keys.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-e72-rm530
python3 tools/device.py build nokia-e72-rm530 --kernel
python3 tools/symemu/pack.py nokia-e72-rm530
```

The last command writes `build/symemu/phones/nokia-e72-rm530.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
