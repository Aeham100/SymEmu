# Nokia C7

**Firmware status: Needs firmware.** This folder holds only this page. No permission to redistribute this phone's firmware is known,
so you need the firmware of your own phone.

| | |
|---|---|
| Type code | RM-675 (C7-00), RM-691 (C7 Astound, T-Mobile USA) |
| Symbian version | Symbian^3 |
| Symbian editions | Symbian^3, Symbian Anna, Nokia Belle, Belle Refresh |
| Firmware format | Probably the same as the N8: BB5 flash files (FIASCO containers), `.fpsx`. Not checked: the project has not seen files of this phone |
| Version SymEmu is made for | none yet |
| In SymEmu | No profile: SymEmu and Qembian cannot run this phone yet. |

## Known firmware versions

Versions that a source names, newest first. The list may be incomplete. None of them can be downloaded here.

| Version | Date | Region and languages | Product code | Source |
|---|---|---|---|---|
| 111.040.1511 (Belle Refresh) | unknown | unknown | unknown | [Refresh news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php) |
| 111.030.0609 (Belle) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs), [Belle news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php) |
| 25.007 (Anna) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 24.001 | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 22.014 (Anna) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 14.002 (Symbian^3, PR 1.2) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 13.016 (Symbian^3, PR 1.1) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 11.012 (Symbian^3, first version sold) | unknown | unknown | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 24.002 (C7 Astound) | unknown | USA | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.037 (C7 Astound, first version sold) | unknown | USA | unknown | [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

"Date" is the date of the software itself, not the day of its release. "unknown" means that neither this repository nor the listed
source gives the value.

## Firmware requirements

File names, sizes and checksums are unknown: the project has not seen the firmware of this phone, and nothing is guessed here.

## Compatibility

- No profile: SymEmu and Qembian cannot run this phone yet.
- The C7 is close to the N8, but that does not make their firmware exchangeable. Do not use N8 files as C7 files.
- The C7 Astound was updated to Anna at most ([C7 page](https://lpcwiki.miraheze.org/wiki/Nokia_C7)).

## Installation

SymEmu cannot use firmware of this phone yet, so there is nothing to install. First somebody has to write a device profile:
[adding-a-device.md](../../docs/adding-a-device.md) explains how. It takes a Linux PC and the flash files of your own phone.

`python3 tools/fw/identify.py /path/to/your/files` reports what a set of flash files is. It changes nothing.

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

- [Wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs): "Nokia firmware change logs", Nokia Developer Wiki, copy of 14 July 2012. Written by users; the page says that it is not an official Nokia page.
- [Belle news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php): All About Symbian on the Nokia Belle update, February 2012.
- [Refresh news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php): All About Symbian on Belle Refresh, 27 August 2012.
- [C7 page](https://lpcwiki.miraheze.org/wiki/Nokia_C7): "Nokia C7-00", Legacy Portable Computing Wiki.

[Back to the collection](../README.md)
