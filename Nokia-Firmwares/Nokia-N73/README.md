# Nokia N73

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-132, RM-133 (also the Music Edition) |
| Symbian version | Symbian 9.1 |
| Symbian editions | S60 3rd Edition |
| Firmware format | Nokia BB5 flash files (FIASCO containers): core `.fpsx` and language file `.V..` |
| Version SymEmu is made for | 3.0717.1.4.1 (RM-132) and 4.0839.42.2.1 (RM-133) |
| In SymEmu | Both boot to the home screen and menu in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 4.0839.42.2.1 (RM-133, Music Edition) | 2008-09-27 | English, German, Russian, Bulgarian, Romanian, Ukrainian (language file V05) | unknown | [Profile](../../models/nokia-n73-rm133/firmware/4.0839.42.2.1/firmware.toml) |
| 3.0717.1.4.1 (RM-132) | 2007-04-23 | Chinese (PRC) and one unnamed language (language file V16) | unknown | [Profile](../../models/nokia-n73-rm132/firmware/3.0717.1.4.1/firmware.toml), [Model page](../../models/nokia-n73-rm132/README.md) |
| 3.0713.1.0.2 (RM-133) | unknown | unknown | unknown | [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html) |
| 3.0638.0.0.3 (RM-133, Music Edition) | unknown | unknown | unknown | [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `N73_3.0717.1.4.1_western_C00_PRD_cc.fpsx` | RM-132: core | yes | unknown | `d708a376e57c0d42dbe83bec94a1c7119598ff13b0e630954314ab9712edad05` |
| `N73_rofx_3.0717.1.4.1_PRD.V16` | RM-132: languages | yes | unknown | `0efd5eb42072f8a00bf294c532777410fe64834b0adbf5bf602da15f23552fcf` |
| `N73_4.0839.42.2.1_western_C00_PRD_cc.fpsx` | RM-133: core | yes | unknown | unknown |
| `N73_rofx_4.0839.42.2.1_PRD.V05` | RM-133: languages | yes | unknown | unknown |

SymEmu's tools look for exactly these names. The exception is the language file, whose ending `.V..` may have any number.

The checksums are there so that you can compare your own files (`sha256sum FILE`). They come from this repository's
[list of tested files](../../README.qembian.md), not from files in this folder.

## Compatibility

- Both boot to the home screen and menu in Qembian on a PC. Not tried on Android yet.
- The two type codes have their own profile each. Do not mix their files.
- With the language file V16 the RM-132 starts in Chinese.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-n73-rm132
python3 tools/device.py build nokia-n73-rm132 --kernel
python3 tools/symemu/pack.py nokia-n73-rm132
```

For the RM-133 files, write `nokia-n73-rm133` instead of `nokia-n73-rm132`.

The last command writes `build/symemu/phones/nokia-n73-rm132.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
- [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html): "How to check your Firmware Version", Nokia inside blog, 2 April 2008. A list made by its author.

[Back to the collection](../README.md)
