# Nokia E71

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-346; RM-357 and RM-493 (China) are variants |
| System | Symbian 9.2, S60 3rd Edition Feature Pack 1 |
| In Qembian | **Does not start.** An image can be built, but the phone does not reach a usable screen. For developers only. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia E71 |
| Model number | RM-346; RM-357 and RM-493 (China) are variants |
| Firmware version | 300.21.012 |
| Product code | not recorded |
| Release information | Software of 2009-06-18, released 2009-07-02 ([Profile](../../models/nokia-e71-rm346/firmware/300.21.012/firmware.toml), [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71)) |
| Original source website | Not recorded |
| File format | Nokia BB5 flash files (FIASCO containers): core `.c00` and languages `.v14` |
| File size | not recorded |
| SHA-256 | not recorded |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Does not start, see above |

### Files

File names, and checksums where the project recorded them ([Profile](../../models/nokia-e71-rm346/firmware/300.21.012/firmware.toml)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `rm346_300.21.012_prd.c00` | Core | not recorded | not recorded |
| `rm346_300.21.012_prd.v14` | Languages | not recorded | not recorded |
| `rm346_300.21.012.01U` | User data as shipped (optional) | not recorded | not recorded |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 510.21.009 | released 2011-03-19 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71) |
| 501.21.001 | released 2010-12-12 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 500.21.009 | released 2010-06-06 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 410.21.010 | released 2010-02-08 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 400.21.013 | released 2009-11-28 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71) |
| 300.21.012 | 2009-06-18 | [Profile](../../models/nokia-e71-rm346/firmware/300.21.012/firmware.toml) |
| 210.21.006 | released 2009-03-17 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 200.21.118 | 2008-11-27 | [Profile](../../models/nokia-e71-rm346/firmware/200.21.118/firmware.toml) |
| 110.07.127 | released 2008-10-09 | [Wikipedia copy](https://www.wikiwand.com/en/Nokia_E71), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 100.07.76 | 2008-06-08 | [Profile](../../models/nokia-e71-rm346/firmware/100.07.76/firmware.toml) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0561182 | no operator brand | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| 0559569 | no operator brand | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `rm-346`, 80,907,260 bytes, version not given
- `Nokia_BB5_firmwares`, a ZIP for RM-346

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-e71-rm346
python3 tools/device.py build nokia-e71-rm346 --kernel
python3 tools/symemu/pack.py nokia-e71-rm346    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- Qembian also has profiles for 200.21.118 and 100.07.76.
- SymEmu shows a number keypad for this phone, not its letter keys.

More: [Phone profile](../../models/nokia-e71-rm346/model.toml).
