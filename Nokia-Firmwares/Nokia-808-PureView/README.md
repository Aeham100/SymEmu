# Nokia 808 PureView

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-807 |
| Symbian version | Symbian (Nokia Belle) |
| Symbian editions | Nokia Belle: Feature Pack 1, Feature Pack 2 |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core, languages (rofs2) and customer variant (rofs3), all `.fpsx` |
| Version SymEmu is made for | 113.010.1508 |
| In SymEmu | Runs on Android. Qembian has started it in its Android app on real devices. SymEmu uses the same engine for it, without QEMU. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 113.010.1508 (Feature Pack 2) | 2012-10-15 | Russian (language file 04.01) | unknown | [Profile](../../models/nokia-808-rm807/firmware/113.010.1508/firmware.toml), [FP2 news](https://allaboutsymbian.com/flow/item/15846_Nokia_Belle_FP2_for_the_808_Pu.php) |
| 112.020.0311 (Feature Pack 1) | 2012-06-26 | Euro 3 (language file 03.01) | unknown | [Profile](../../models/nokia-808-rm807/firmware/112.020.0311/firmware.toml) |
| 112.020.0309 (first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `RM-807_113.010.1508_79u_prd.core.fpsx` | Core | yes | unknown | `0087c148cbeebd7a0fd1f8a119d8233d8189c8a4e78ff26a571598c24d5f5c4d` |
| `RM-807_113.010.1508_04.01_Russian_..._prd.rofs2.fpsx` | Languages | yes | unknown | unknown |
| `RM-807_113.010.1508_C00.01_..._prd.rofs3.fpsx` | Customer variant | yes | unknown | unknown |
| `RM-807_113.010.1508_U11.01_....uda.fpsx` | User data as shipped | optional | unknown | unknown |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-808-rm807/firmware/113.010.1508/firmware.toml).

`...` stands for a part of the name that differs between packages.

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[list of tested files](../../README.qembian.md), not from files in this folder.

## Compatibility

- Runs on Android. Qembian has started it in its Android app on real devices. SymEmu uses the same engine for it, without QEMU.
- The Android device must run programs with 4 KB memory pages. The app checks this on the 808's page.
- The package for the app is made from 113.010.1508 only.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-808-rm807
python3 tools/device.py build nokia-808-rm807 --variant camera-hostbridge --kernel
python3 tools/symemu/pack.py nokia-808-rm807
```

The last command writes `build/symemu/phones/nokia-808-rm807.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
- [FP2 news](https://allaboutsymbian.com/flow/item/15846_Nokia_Belle_FP2_for_the_808_Pu.php): All About Symbian on Belle Feature Pack 2 for the 808, 2 October 2012.

[Back to the collection](../README.md)
