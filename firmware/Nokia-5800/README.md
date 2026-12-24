# Nokia 5800 XpressMusic

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-356; RM-428 (Americas) |
| System | Symbian 9.4, S60 5th Edition |
| In Qembian | **Boots.** Boots to its home screen and menu, with touch. Some screens react slowly; most applications are untried. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia 5800 XpressMusic |
| Model number | RM-356; RM-428 (Americas) |
| Firmware version | 31.0.101 |
| Product code | not recorded |
| Release information | Software of 2009-09-16 ([Profile](../../models/nokia-5800-rm356/firmware/31.0.101/firmware.toml)) |
| Original source website | Not recorded |
| File format | Nokia BB5 flash files (FIASCO containers): core `.C00`, languages `.V05`, customer variant `.fpsx` |
| File size | not recorded |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Checksum list](../../README.qembian.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM-356_31.0.101_prd.core.C00` | Core | not recorded | `bffaa4b9fb0e727934aa1ffb55ed48f98403f767227f4c746dc27cfe5ea834fb` |
| `RM-356_31.0.101_prd.rofs2.V05` | Languages | not recorded | `671054fe238ca5634b493f898ad1e415760c5b3b0fdc148c67af61c3fcb23812` |
| `RM-356_31.0.101_C01_prd.rofs3.fpsx` | Customer variant | not recorded | `1ce5ca18b5f923b64d10318a52fc61999e338f525d781692ea5611fff7407c1e` |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 60.0.003 | 2011-09-22; released 2011-10-20 | [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html), [Wikipedia](https://en.wikipedia.org/wiki/Nokia_5800_XpressMusic) |
| 52.0.007 | released 2010-11 | [Wikipedia](https://en.wikipedia.org/wiki/Nokia_5800_XpressMusic), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 51.2.007 (RM-428) | released 2010-08 | [Wikipedia](https://en.wikipedia.org/wiki/Nokia_5800_XpressMusic), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 51.0.006 | listed 2010-08-09 | [PhoneDB](https://phonedb.net/index.php?m=repository&id=618&c=nokia_5800_xpressmusic_firmware_update_v51.0.006), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 50.0.005 | released 2010-04-19 | [Wikipedia](https://en.wikipedia.org/wiki/Nokia_5800_XpressMusic), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 40.0.005 | released 2010-01-13 | [Wikipedia](https://en.wikipedia.org/wiki/Nokia_5800_XpressMusic), [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 31.0.101 | 2009-09-16 | [Profile](../../models/nokia-5800-rm356/firmware/31.0.101/firmware.toml) |
| 31.0.008, 31.2.008 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 30.0.11 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 21.0.025 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 20.0.012 | 2009-01-26 | [Profile](../../models/nokia-5800-rm356/firmware/20.0.012/firmware.toml) |
| 11.0.008 | 2008-12-09 | [Nokioteca list](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/) |
| 11.0.002, 11.0.009 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |
| 10.0.009, 10.0.010 | not given | [Nokia wiki](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Product codes

A product code stands for one model, colour and region.

| Code | For | Source |
|---|---|---|
| 0558982 | Euro 1, red | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| 0559360 | Euro 1, blue | [Symbian-City](http://symbian-city.blogspot.com/p/product-code-nokia.html) |

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `nokia-5800-rm-356-0559388-60.0.003-v-001`, 60.0.003, product code 0559388, 199,096,239 bytes
- `Nokia_BB5_firmwares`, a ZIP for RM-356

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
python3 tools/fw/store.py import YOUR_FILES
python3 tools/fw/inventory.py --device nokia-5800-rm356
python3 tools/device.py build nokia-5800-rm356 --kernel
python3 tools/symemu/pack.py nokia-5800-rm356    # package for SymEmu
```

To test the image in a window on the PC, see step 7 of [BUILDING.md](../BUILDING.md).

## Compatibility

- Qembian also has a profile for 20.0.012; nobody has started it yet.

More: [Qembian's notes](../../docs/devices/nokia-5800-rm356/bring-up.md).
