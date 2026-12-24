# Nokia E61

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-89 |
| Symbian version | Symbian 9.1 |
| Symbian editions | S60 3rd Edition |
| Firmware format | Nokia BB5 flash files (FIASCO containers), with the ending `.bin`: core and language variant |
| Version SymEmu is made for | 3.0633.09.04 |
| In SymEmu | Boots to its home screen in Qembian on a PC. Not tried on Android yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 3.0633.09.04 | 2006-11-20 | unknown | 0530150 | [Profile](../../models/nokia-e61-rm89/firmware/3.0633.09.04/firmware.toml), [Blog](https://nokiainside.blogspot.com/2008/04/how-to-check-your-firmware-version.html) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

SymEmu needs the original flash files, unchanged and with their original names.

| File | What it is | Needed | Size | SHA-256 |
|---|---|---|---|---|
| `rm89_m128_h20_ks_prod_306330904_c00_combined.bin` | Core | yes | unknown | unknown |
| `rm89_..._v05_variant.bin` | Languages | yes | unknown | unknown |

SymEmu's tools look for exactly these names. Files for another language or region have other names: to use them, first change
the names in the phone's [profile](../../models/nokia-e61-rm89/firmware/3.0633.09.04/firmware.toml).

`...` stands for a part of the name that differs between packages.

No checksum of these files is recorded in this repository, so none is given.

## Compatibility

- Boots to its home screen in Qembian on a PC. Not tried on Android yet.
- The key table is borrowed from the E72 and E90, so single letter keys may be wrong.
- The E61i (RM-227) and E62 (RM-88) are other phones.

## Installation

This phone needs a Linux PC once, to make its package. First set up the tools as in [FIRMWARE.md](../../docs/symemu/FIRMWARE.md).
Then, in the repository's folder:

```sh
python3 tools/fw/store.py import /path/to/your/files
python3 tools/fw/inventory.py --device nokia-e61-rm89
python3 tools/device.py build nokia-e61-rm89 --kernel
python3 tools/symemu/pack.py nokia-e61-rm89
```

The last command writes `build/symemu/phones/nokia-e61-rm89.symphone`. Copy it to the Android device and choose **Add a phone package** in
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
