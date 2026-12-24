# Nokia N8

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-596 |
| Symbian version | Symbian^3 |
| Symbian editions | Symbian^3, Symbian Anna, Nokia Belle, Belle Refresh |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core, languages (rofs2) and customer variant (rofs3), all `.fpsx` |
| Version SymEmu is made for | 011.012 |
| In SymEmu | Boots to its home screen in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 111.040.1511 (Belle Refresh) | 2012-07-28 | Russian (language file 04.01) | unknown | [Profile](../../models/nokia-n8-rm596/firmware/111.040.1511/firmware.toml), [Refresh news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php) |
| 111.030.0609 (Belle) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs), [Belle news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php) |
| 025.007 (Anna) | 2011-09-16 | Russian (language file 05.01) | 059G159 | [Profile](../../models/nokia-n8-rm596/firmware/025.007/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 22.014 (Anna) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 14.002 (Symbian^3, PR 1.2) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 013.016 (Symbian^3, PR 1.1) | 2011-01-27 | Russian (language file 04.01) | 0598981 | [Profile](../../models/nokia-n8-rm596/firmware/013.016/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 011.012 (Symbian^3, first version sold) | 2010-09-18 | Europe: Euro 1, UK and Ireland | 0598980 | [Profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml), [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 011.012 (Symbian^3) | 2010-09-18 | China: Chinese (PRC) | 0598807 | [Device page](../../docs/devices/nokia-n8-rm596/bring-up.md) |

The repository writes 011.012, 013.016 and 025.007 where the wiki writes 11.012, 13.016 and 25.007. They are the same
versions. The regions listed are those of the packages Qembian was tested with; others exist.

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM-596_011.012_79.92_prd.core.fpsx` | Core | yes | unknown | `8e02d3b419778a5f02fa52043cb506f0382df31d4ded6859565610ec2e2403f1` |
| `RM-596_011.012_..._Euro_1_..._prd.rofs2.fpsx` | Languages | yes | unknown | unknown |
| `RM-596_011.012_00.01_..._prd.rofs3.fpsx` | Customer variant | yes | unknown | unknown |
| `RM-596_111.040.1511_79u_prd.core.fpsx` | Core of Belle Refresh | not for the app | unknown | `beb56bfd9ce71f58eccd21377789061fd6b78a14404fe02ac2a78c94f0b9700f` |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml).

`...` stands for a part of the name that differs between packages.

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[list of tested files](../../README.qembian.md), not from files in this folder.

## Compatibility

- Boots to its home screen in Qembian on a PC. Not tried on Android yet.
- The package for the app is made from 011.012 only.
- Qembian on a PC also has profiles for 013.016 (`nokia-n8-rm596-v13`), 025.007 (`nokia-n8-rm596-v25`) and 111.040.1511 (`nokia-n8-rm596-v111`).

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-n8-rm596
python3 tools/device.py build nokia-n8-rm596 --kernel
python3 tools/symemu/pack.py nokia-n8-rm596
```

The last command writes `build/symemu/phones/nokia-n8-rm596.symphone`. Copy it to the Android device and choose **Add a phone package** in
SymEmu. The package contains your firmware: do not publish it.

These notes are about SymEmu. They do not explain how to flash a real phone.

## Legal status and official sources

- **Redistribution: not authorized.** No permission from the rights holders is known, so the firmware is neither stored nor linked here.
- **Your own copy:** use only files that you got lawfully for your own phone:
  [how to provide your own firmware](../README.md#how-to-provide-your-own-firmware).
- **Official download: none confirmed.** Microsoft
  [ended Nokia's update service](https://allaboutsymbian.com/news/item/21114_Symbian_over_the_air_and_Nokia.php) at the end of December 2015. Its
  "Nokia Software Recovery Tool" was
  [reported to work again](https://allaboutsymbian.com/news/item/21767_Nokia_Software_Recovery_Tool_N.php) in October 2016, for Symbian^3, Anna
  and Belle phones. In December 2026 Microsoft's download link for it led to the Bing start page.

## Sources

- Files of this repository (profile, device page, checksum list). Their data was read from the firmware itself.
- [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs): "Nokia firmware change logs", Nokia Developer Wiki, copy of 14 July 2012. Written by users; the page says that it is not an official Nokia page.
- [Belle news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php): All About Symbian on the Nokia Belle update, February 2012.
- [Refresh news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php): All About Symbian on Belle Refresh, 27 August 2012.

[Back to the collection](../README.md)
