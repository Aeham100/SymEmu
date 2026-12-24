# Nokia N95 8GB

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-320; RM-321 (China, without WLAN) |
| System | Symbian 9.2, S60 3rd Edition Feature Pack 1 |
| In Qembian | **Boots.** Qembian's most complete phone: home screen, menus, applications and OpenGL ES work. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia N95 8GB |
| Model number | RM-320; RM-321 (China, without WLAN) |
| Firmware version | 35.0.001 |
| Product code | not recorded |
| Release information | Software of 2009-11-11 ([Profile](../../models/nokia-n95-8gb-rm320/firmware/35.0.001/firmware.toml), [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/)) |
| Original source website | Not recorded |
| File format | Nokia BB5 flash files (FIASCO containers): core `.C0R` and languages `.v13` |
| File size | not recorded |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Checksum list](../../README.qembian.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM-320_35.0.001_PR.C0R` | Core | not recorded | `018dc62b2378801d26aa86e76e019236c57ac756925dc00a99b354f5ecbccf95` |
| `RM-320_35.0.001_PR.v13` | Languages | not recorded | `9797555aa695f7424bd8fe5f1aaf918ea35da628f01bdaeef7f80f1073212a86` |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 35.0.001 | 2009-11-11 | [Profile](../../models/nokia-n95-8gb-rm320/firmware/35.0.001/firmware.toml), [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 31.0.015 | 2008-11-07 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 30.0.018 | 2008-07-23; the forum says 2008-07-15 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 20.0.016 (TIM) | 2008-02-28 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 15.0.015 | 2008-01-03; the forum says 2007-12-11 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 11.0.026 | 2007-11-01 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 10.0.021 | 2007-09-29 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0549487 | no operator brand | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| 0547856 | TIM | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `rm-320-euro-35.0.001-v-7.0-n-95-8-gb.exe.-7z`, 35.0.001, 135,734,878 bytes
- `Nokia_BB5_firmwares`, a ZIP for RM-320

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-n95-8gb-rm320
python3 tools/device.py build nokia-n95-8gb-rm320 --kernel
python3 tools/symemu/pack.py nokia-n95-8gb-rm320    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- The Chinese RM-321 has a draft profile (`nokia-n95-8gb-rm321`), but its firmware was not available to the project.

More: [What is inside this firmware](../../docs/devices/nokia-n95-8gb-rm320/n95-firmware-inventory.md), [What works](../../docs/devices/nokia-n95-8gb-rm320/n95-compatibility.md).
