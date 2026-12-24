# Nokia 6600

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | NHL-10 |
| System | Symbian 7.0s, S60 2nd Edition |
| In Qembian | **Boots.** Boots to its home screen, "but that's mostly it", as Qembian puts it. The first start shows a white screen for about a minute. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia 6600 |
| Model number | NHL-10 |
| Firmware version | 5.53 (05.53.0) |
| Product code | not recorded |
| Release information | Software of 2004-12-30. Another list says 2005-07-07 ([Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/), [Nokioteca list](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/)) |
| Original source website | Not recorded. Qembian's notes name the archive `NHL-10 v.05.53 6600.rar`, not where it came from |
| File format | Nokia DCT4 flash files: system image (MCU) and language file (PPM) |
| File size | 24,811,598 bytes (both files) |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Qembian's notes](../../docs/devices/nokia-6600-nhl10/bring-up.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `NHL105530.C1` | System image | 23,285,863 bytes | only shortened: `12ca6e0d…f53c6f1` |
| `NHL105530.26` | Languages and settings | 1,525,735 bytes | only shortened: `d5452212…28d1e2` |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 5.53.0 | 2004-12-30 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 5.27.0 | 2004-06-28 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 5.24.1 | 2004-06-08 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 4.17.0 | 2004-04-23 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 4.09.1 | 2004-02-26 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 3.48.0 | 2003-11-27 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 3.44.1 | 2003-11-03 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 3.42.1 | 2003-10-16 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |
| 3.38.3 | 2003-09-22 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/113-lista-firmware-nokia-6600/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `Nokia_DCT4_firmwares`, file `6600 NHL-10.zip`, 1,580,542,778 bytes, version not given

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
mkdir -p eka1/nhl10_rom && cp YOUR_FILES/NHL105530.C1 YOUR_FILES/NHL105530.26 eka1/nhl10_rom/
(cd eka1 && python3 tools/eka1_extract.py nhl10_rom/NHL105530.C1 nhl10_rom/NHL105530.26 -o nhl10/output --report)
(cd eka1 && python3 dct4_extract.py nhl10_rom/NHL105530.C1 nhl10_rom/NHL105530.26 -o nhl10/extracted)
python3 eka1/tools/ngage_phone.py --model nokia6600    # test it in a window
python3 tools/symemu/pack.py nokia-6600              # package for SymEmu
```

Without a PC: the Firmware Builder in SymEmu makes the same package on the Android device
([guide](../../docs/symemu/FIRMWARE-BUILDER.md)).

## Compatibility

- Qembian's board is made for 5.53. Another version will probably not start.

More: [Qembian's notes](../../docs/devices/nokia-6600-nhl10/bring-up.md).
