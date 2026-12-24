# Nokia 808 PureView

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-807 |
| System | Nokia Belle, Feature Pack 1 and 2 |
| In Qembian | **Boots, also on Android.** Boots to its home screen, on a PC and in Qembian's Android app on real devices. No FM radio. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia 808 PureView |
| Model number | RM-807 |
| Firmware version | 113.010.1508 |
| Product code | not recorded |
| Release information | Software of 2012-10-15, Feature Pack 2 ([Profile](../../models/nokia-808-rm807/firmware/113.010.1508/firmware.toml)) |
| Original source website | Not recorded |
| File format | Nokia BB5 flash files (FIASCO containers), all `.fpsx`: core, languages, customer variant, user data |
| File size | not recorded |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, also on Android, see above |

### Files

File names, and checksums where the project recorded them ([Checksum list](../../README.qembian.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM-807_113.010.1508_79u_prd.core.fpsx` | Core | not recorded | `0087c148cbeebd7a0fd1f8a119d8233d8189c8a4e78ff26a571598c24d5f5c4d` |
| `RM-807_113.010.1508_04.01_Russian_…_prd.rofs2.fpsx` | Languages | not recorded | not recorded |
| `RM-807_113.010.1508_C00.01_…_prd.rofs3.fpsx` | Customer variant | not recorded | not recorded |
| `RM-807_113.010.1508_U11.01_….uda.fpsx` | User data as shipped (optional) | not recorded | not recorded |

`…` stands for a part of the name that the project did not record.

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 113.010.1508 (Feature Pack 2) | 2012-10-15 | [Profile](../../models/nokia-808-rm807/firmware/113.010.1508/firmware.toml) |
| 113.010.1507 (Feature Pack 2, some regions) | not given | [AAS news](https://allaboutsymbian.com/flow/item/15846_Nokia_Belle_FP2_for_the_808_Pu.php) |
| 113.010.1506 (Feature Pack 2) | released 2012-10-02 | [PhoneDB](https://phonedb.net/index.php?m=repository&id=1270&c=nokia_808_pureview_symbian_belle_feature_pack_2_firmware_ota_update_v113.010.1506&d=detailed_specs) |
| 112.020.0311 (Feature Pack 1) | 2012-06-26 | [Profile](../../models/nokia-808-rm807/firmware/112.020.0311/firmware.toml) |
| 112.020.0310 (Feature Pack 1) | released 2012-06-21 | [AAS news](http://www.allaboutsymbian.com/flow/item/15096_The_Nokia_808_PureView_gets_it.php) |
| 112.020.0309 (first version sold) | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `rm-807-112.020.0311`, 112.020.0311, 236,324,399 bytes
- `rm-807-113.010.1507-global`, 113.010.1507, 2,018,078,864 bytes
- two items with 113.010.1508: product code 059P6W5 (white, UK), 307,680,033 bytes, and 059P4K3 (white, USA), 284,858,940 bytes

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-808-rm807
python3 tools/device.py build nokia-808-rm807 --variant camera-hostbridge --kernel
python3 tools/symemu/pack.py nokia-808-rm807    # package for SymEmu
```

This makes the package for Android, where the 808 runs without QEMU.

## Compatibility

- On Android the device must run programs with 4 KB memory pages. SymEmu checks this.
- Qembian also has a profile for 112.020.0311. The SymEmu package is made from 113.010.1508 only.

More: [Phone profile](../../models/nokia-808-rm807/model.toml), [Phone packages](../../docs/symemu/FIRMWARE.md).
