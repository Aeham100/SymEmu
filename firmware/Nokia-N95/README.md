# Nokia N95

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-159 |
| System | Symbian 9.2, S60 3rd Edition Feature Pack 1 |
| In Qembian | **Starts, unfinished.** Reaches the first-start wizard, not a usable home screen. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia N95 |
| Model number | RM-159 |
| Firmware version | 35.0.002 |
| Product code | not recorded |
| Release information | Software of 2009-11-18. Two lists say 2009-11-11 ([Profile](../../models/nokia-n95-rm159/firmware/35.0.002/firmware.toml), [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html)) |
| Original source website | Not recorded |
| File format | Nokia BB5 flash files (FIASCO containers): core `.C0R` and languages `.v17` |
| File size | not recorded |
| SHA-256 | not recorded |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Starts, unfinished, see above |

### Files

File names, and checksums where the project recorded them ([Profile](../../models/nokia-n95-rm159/firmware/35.0.002/firmware.toml)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM-159_35.0.002_PR.C0R` | Core | not recorded | not recorded |
| `RM-159_35.0.002_PR.v17` | Languages | not recorded | not recorded |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 35.0.002 | 2009-11-18 | [Profile](../../models/nokia-n95-rm159/firmware/35.0.002/firmware.toml) |
| 31.0.017 | 2008-12-16 | [Profile](../../models/nokia-n95-rm159/firmware/31.0.017/firmware.toml), [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 31.0.014 | 2008-11-06 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 30.0.015 | 2008-07-15 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 21.0.016 | 2008-02-14 | [Profile](../../models/nokia-n95-rm159/firmware/21.0.016/firmware.toml), [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 20.0.015 | 2007-11-26; 2007-11-13 for TIM | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/) |
| 12.0.014 (regional) | 2007-06-19 | [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 12.0.013 | 2007-06-19 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 11.0.026 | 2007-04-17 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |
| 10.0.018 | 2007-03-15 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/62303-firmware-nokia-n95-n95-8gb-by-iulo/), [AAS forum](https://allaboutsymbian.com/forum/thread/58226/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0536062 | no operator brand | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `rm-159-euro-35.0.002-v-8.0`, 35.0.002, 144,652,316 bytes
- `Nokia_BB5_firmwares`, a ZIP for RM-159

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-n95-rm159
python3 tools/device.py build nokia-n95-rm159 --kernel
python3 tools/symemu/pack.py nokia-n95-rm159    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- Qembian also has profiles for 31.0.017 and 21.0.016; nobody has started them yet.
- The N95 8GB (RM-320) is another phone: see [its page](../Nokia-N95-8GB/README.md).

More: [Phone profile](../../models/nokia-n95-rm159/model.toml).
