# Nokia N8

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-596 |
| System | Symbian^3, later Symbian Anna and Nokia Belle |
| In Qembian | **Boots.** Boots to its home screen. No sound; some screens are slow and some applications fail. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia N8 |
| Model number | RM-596 |
| Firmware version | 011.012 |
| Product code | 0598980 (Europe, UK and Ireland) ([Profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml)) |
| Release information | Software of 2010-09-18, the first version sold ([Profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml)) |
| Original source website | Not recorded. Qembian's notes name the archive `RM-596_011.012_euro.zip`, not where it came from |
| File format | Nokia BB5 flash files (FIASCO containers), all `.fpsx`: core, languages, customer variant |
| File size | not recorded |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Checksum list](../../README.qembian.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM-596_011.012_79.92_prd.core.fpsx` | Core | not recorded | `8e02d3b419778a5f02fa52043cb506f0382df31d4ded6859565610ec2e2403f1` |
| `RM-596_011.012_…_Euro_1_…_prd.rofs2.fpsx` | Languages | not recorded | not recorded |
| `RM-596_011.012_00.01_…_prd.rofs3.fpsx` | Customer variant | not recorded | not recorded |
| `RM-596_111.040.1511_79u_prd.core.fpsx` | Core of Belle Refresh | 131,593,310 ¹ | `beb56bfd9ce71f58eccd21377789061fd6b78a14404fe02ac2a78c94f0b9700f` |

`…` stands for a part of the name that the project did not record.

¹ The size is from the file list of the Internet Archive item `rm-596-firmware`. That file was not downloaded, so nobody checked
that it has this SHA-256.

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 111.040.1511 (Belle Refresh) | 2012-07-28; released 2012-08-27 | [Profile](../../models/nokia-n8-rm596/firmware/111.040.1511/firmware.toml), [AAS news](https://allaboutsymbian.com/news/item/15570_Belle_Refresh_starts_to_roll_o.php) |
| 111.030.0609 (Belle) | released 2012-02-07 | [AAS news](https://allaboutsymbian.com/news/item/14188_The_Nokia_Belle_update_roll_ou.php), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 025.007 (Anna) | 2011-09-16 | [Profile](../../models/nokia-n8-rm596/firmware/025.007/firmware.toml), [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html) |
| 022.014 (Anna) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 014.002 (PR 1.2) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 013.016 (PR 1.1) | 2011-01-27 | [Profile](../../models/nokia-n8-rm596/firmware/013.016/firmware.toml) |
| 011.012 (PR 1.0) | 2010-09-18 | [Profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0598980 | Europe, UK and Ireland | [Profile](../../models/nokia-n8-rm596/firmware/011.012/firmware.toml) |
| 0598981 | Russia | [Profile](../../models/nokia-n8-rm596/firmware/013.016/firmware.toml) |
| 059G159 | Russia, Anna | [Profile](../../models/nokia-n8-rm596/firmware/025.007/firmware.toml) |
| 0598807 | China | [Qembian's notes](../../docs/devices/nokia-n8-rm596/bring-up.md) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `rm-596-firmware` and `nokian8withmanyproduct`, 111.040.1511
- `rm-596-025.007`, 025.007
- `rm-596-025.007-n-8-00.7z`, 025.007, 301,769,330 bytes. Its uploader chose the "Public Domain Mark" ([what that
  means](../SOURCES.md#the-public-domain-mark-is-not-a-permission))
- `Nokia_BB5_firmwares`, a ZIP for RM-596

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-n8-rm596
python3 tools/device.py build nokia-n8-rm596 --kernel
python3 tools/symemu/pack.py nokia-n8-rm596    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- On a PC, Qembian also runs 013.016 (`nokia-n8-rm596-v13`), 025.007 (`nokia-n8-rm596-v25`) and 111.040.1511
  (`nokia-n8-rm596-v111`). The SymEmu package is made from 011.012 only.

More: [Qembian's notes](../../docs/devices/nokia-n8-rm596/bring-up.md).
