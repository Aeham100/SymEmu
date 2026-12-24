# Nokia 7650

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | NHL-2NA (also written NHL-2) |
| System | Symbian 6.1, S60 1st Edition |
| In Qembian | **Boots.** Boots to its home screen; keypad and camera test picture work. Bluetooth, infrared and sound are untried. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia 7650 |
| Model number | NHL-2NA (also written NHL-2) |
| Firmware version | 5.06 |
| Product code | not recorded |
| Release information | Software of 2003-06-02. Nokia's package for it, "NHL-2NA Phone Data Package v.9.0 (MCU 5.06)", has a readme of 2003-07-29 ([Nokioteca list](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/), [Elektroda](https://www.elektroda.pl/rtvforum/topic203751.html)) |
| Original source website | Not recorded. Qembian's notes name the archive `NHL-02 v.05.06 7650.rar`, not where it came from |
| File format | Nokia DCT4 flash files: system image (MCU) and language file (PPM) |
| File size | not recorded |
| SHA-256 | not recorded |
| Redistribution license | None. The readme of the package says "Copyright © Nokia Corporation. All rights reserved." ([Elektroda](https://www.elektroda.pl/rtvforum/topic203751.html)) |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Qembian's notes](../../docs/devices/nokia-7650-nhl2/bring-up.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `NHL23250.6C1` | System image | not recorded | not recorded |
| `NHL23250.677` | Languages and settings | not recorded | not recorded |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 5.06 | 2003-06-02 | [Nokioteca list](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/) |
| 4.46 (Vodafone live!) | 2002-11-25 | [Nokioteca list](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

The 5.06 readme lists about 90 country and operator variants. They share the system image and differ in the language file. It also
names an older version 3.12.

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `Nokia_DCT4_firmwares`, file `7650 NHL-2NA.zip`, 438,106,007 bytes, version not given

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
mkdir -p eka1/nhl2_rom && cp YOUR_FILES/NHL23250.6C1 YOUR_FILES/NHL23250.677 eka1/nhl2_rom/
(cd eka1 && python3 tools/eka1_extract.py nhl2_rom/NHL23250.6C1 nhl2_rom/NHL23250.677 -o nhl2/output --report)
(cd eka1 && python3 dct4_extract.py nhl2_rom/NHL23250.6C1 nhl2_rom/NHL23250.677 -o nhl2/extracted)
python3 eka1/tools/ngage_phone.py --model nokia7650    # test it in a window
python3 tools/symemu/pack.py nokia-7650              # package for SymEmu
```

Without a PC: the Firmware Builder in SymEmu makes the same package on the Android device
([guide](../../docs/symemu/FIRMWARE-BUILDER.md)).

## Compatibility

- Qembian's board is made for 5.06. Another version will probably not start.

More: [Qembian's notes](../../docs/devices/nokia-7650-nhl2/bring-up.md).
