# Nokia C7

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-675; RM-691 (C7 Astound, T-Mobile USA) |
| System | Symbian^3, later Symbian Anna and Nokia Belle |
| In Qembian | **No profile.** Qembian and SymEmu have no profile for this phone, so they cannot run it. |

## Package record

The package this page describes, because Qembian uses none. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia C7 |
| Model number | RM-675; RM-691 (C7 Astound, T-Mobile USA) |
| Firmware version | 111.040.1511 (Belle Refresh), the newest one found |
| Product code | not recorded |
| Release information | Released 2012-08-27 ([AAS news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php)) |
| Original source website | Not known |
| File format | Probably BB5 `.fpsx` files like the N8. Not checked: the project has never seen files of this phone |
| File size | not recorded |
| SHA-256 | not recorded |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | No profile, see above |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 111.040.1511 (Belle Refresh) | released 2012-08-27 | [AAS news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php) |
| 111.030.0609 (Belle) | released 2012-02-07 | [AAS news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 025.007 (Anna) | 2011-09-16 | [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 024.001 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 022.014 (Anna) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 014.002 (PR 1.2) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 013.016 (PR 1.1) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 011.012 (first version sold) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 024.002 (C7 Astound) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 020.037 (C7 Astound, first version sold) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `Nokia_BB5_firmwares`, a ZIP for RM-675

## Building an image

Not possible today. Somebody first has to write a profile for this phone, with the phone's own flash files at hand:
[adding-a-device.md](../../docs/adding-a-device.md). `python3 -I tools/fw/identify.py YOUR_FILES` at least tells you what your
files are.

## Compatibility

- The C7 is close to the N8, but their firmware is not exchangeable.
- The C7 Astound was updated to Anna at most ([source](https://lpcwiki.miraheze.org/wiki/Nokia_C7)).
