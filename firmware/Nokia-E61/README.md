# Nokia E61

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-89 |
| System | Symbian 9.1, S60 3rd Edition |
| In Qembian | **Boots.** Boots to its home screen. The key table is borrowed from the E72 and E90, so some keys may be wrong. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia E61 |
| Model number | RM-89 |
| Firmware version | 3.0633.09.04 |
| Product code | 0530150 ([Profile](../../models/nokia-e61-rm89/firmware/3.0633.09.04/firmware.toml)) |
| Release information | Software of 2006-11-20 ([Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/)) |
| Original source website | Not recorded. The profile names two archives, `RM-089 v.03.06 E-61.rar` and `Nokia_E61_RM-89_0530150_3.0633.09.04_V001.zip`, not where they came from |
| File format | Nokia BB5 flash files (FIASCO containers) with the ending `.bin` |
| File size | not recorded |
| SHA-256 | not recorded |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Profile](../../models/nokia-e61-rm89/firmware/3.0633.09.04/firmware.toml)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `rm89_m128_h20_ks_prod_306330904_c00_combined.bin` | Core | not recorded | not recorded |
| `rm89_…_v05_variant.bin` | Languages | not recorded | not recorded |

`…` stands for a part of the name that the project did not record.

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 3.0633.09.04 | 2006-11-20 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/), [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html) |
| 2.0618.06.10 (H3G) | 2006-08-22 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/) |
| 2.0618.06.05 | 2006-07-14 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/) |
| 1.0610.04.04 | 2006-04-19 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/) |
| 1.0533.47.14 | 2006-04-18 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/36079-firmware-nokia-e61-e61i-by-iulo/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0530093 | no operator brand | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| 0538678 | TIM | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| 0530150 | of the package Qembian used | [Profile](../../models/nokia-e61-rm89/firmware/3.0633.09.04/firmware.toml) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `Nokia_BB5_firmwares`, a ZIP for RM-89

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-e61-rm89
python3 tools/device.py build nokia-e61-rm89 --kernel
python3 tools/symemu/pack.py nokia-e61-rm89    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- The E61i (RM-227) and the E62 (RM-88) are other phones with other firmware.

More: [Qembian's notes](../../docs/devices/nokia-e61-rm89/bring-up.md).
