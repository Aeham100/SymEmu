# Nokia N70

**No firmware is in this folder.** Nokia's firmware is copyrighted and no permission to redistribute it was found.

| | |
|---|---|
| Model number | RM-84 |
| System | Symbian 8.1a, S60 2nd Edition Feature Pack 3 |
| In Qembian | **Boots.** Boots to its home screen and menu. The first start takes about 3.5 minutes. No sound, network or memory card. |

## Package record

The package Qembian's profile is made for. "Not recorded" means that no source found gives the value.

| Field | Value |
|---|---|
| Device | Nokia N70 |
| Model number | RM-84 |
| Firmware version | 5.1003.3.0.1 |
| Product code | not recorded |
| Release information | Software of 2010-01-20 ([Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/)) |
| Original source website | Not recorded. Qembian's notes name the archive `Nokia_N70-1_RM-84_V14.0_SW_5.1003.3.0.1.zip` (SHA-256 `b56ef6c82bacc748d651638900c36087870da3225a3f8db425e9790ab06c1576`), not where it came from |
| File format | Nokia BB5 flash files (FIASCO containers): `.C0` and `.V05` |
| File size | not recorded |
| SHA-256 | see "Files" |
| Redistribution license | None. No permission to redistribute it was found |
| Compatibility | Boots, see above |

### Files

File names, and checksums where the project recorded them ([Qembian's notes](../../docs/devices/nokia-n70-rm84/bring-up.md)). Compare your own files with these.

| File | Content | Size | SHA-256 |
|---|---|---|---|
| `RM84_51003301.C0` | System image | not recorded | `b74582bd8052906ae9d7b22a53b6b01a86b574fb11493da70a3099bc4776af4f` |
| `RM84_51003301.V05` | Languages | not recorded | `e6893e9f19fd1a93e0b36136fa89d61c174233bb29328fe1f6cd15051337e190` |
| `RM84_51003301.UDA` | User data as shipped (not used) | not recorded | `489baeebca6fde592e88be39152644316a1b53ebc88460099528541ad45b94f3` |

## Known versions

Newest first. The list may be incomplete, and none of them can be downloaded here.

| Version | Date | Source |
|---|---|---|
| 5.1003.3.0.1 | 2010-01-20 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0737.3.0.1 | 2007-09-13 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0717.3.0.1 (Vodafone) | 2007-04-27 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0705.3.0.1 | 2007-01-30 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0638.3.0.1 | 2006-09-18 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0624.2.1.2 (Wind) | 2006-06-14 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0616.2.0.3 | 2006-04-24 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 5.0609.2.0.1 | 2006-03-01 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 3.0546.2.3 | 2005-11-18 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 2.0539.1.2 | 2005-10-19 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 2.0537.1.7 (TIM) | 2005-09-18 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |
| 2.0536.0.2 | 2005-09-12 | [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/132-firmware-nokia-n70-by-iulo/) |

A plain date is the one the software itself carries, or that the source lists beside the version. "Released" is the day the update
came out.

## Copies seen online

Uploaded to the Internet Archive by users, **without a permission from Nokia**. They are listed as a research result, not as a
download source, and were not downloaded. More in [SOURCES.md](../SOURCES.md).

- `Nokia_BB5_firmwares`, a ZIP for RM-84
- `n70romdump`, 5.0705.3.0.1, 38,936,567 bytes: a memory dump of a phone, not flash files

## Building an image

Commands run in the main folder of this repository, after the setup in [BUILDING.md](../BUILDING.md). The files must be yours.

```sh
mkdir -p eka1/rm84_rom eka1/rm84/core eka1/rm84/output/rom && cp YOUR_FILES/RM84_51003301.* eka1/rm84_rom/
python3 -I tools/fiasco.py eka1/rm84_rom/RM84_51003301.C0 --out eka1/rm84/fiasco/core
python3 -I tools/fiasco.py eka1/rm84_rom/RM84_51003301.V05 --out eka1/rm84/fiasco/v05
python3 -I eka1/tools/xzip_core.py 'eka1/rm84/fiasco/core/SOS*CORE@00070000.hdr' 'eka1/rm84/fiasco/core/SOS*CORE@00070400.bin' \
    eka1/rm84/core/ROM.bin --rofs eka1/rm84/output/rom/rofs.img
python3 -I eka1/tools/rom_manifest.py eka1/rm84/core
python3 -I eka1/tools/port_exports.py eka1/rm84/core/ROM.bin eka1/rm84/core/files.json eka1/rm84/core/analysis/user-exports.tsv
python3 -I eka1/tools/rm1_nand.py eka1/rm84/core/nand.img --rofs eka1/rm84/output/rom/rofs.img \
    --rofx eka1/rm84/fiasco/v05/_pre@01ae0000.bin --user-start 0x2600000
python3 eka1/tools/ngage_phone.py --model nokian70    # test it in a window
python3 tools/symemu/pack.py nokia-n70              # package for SymEmu
```

Without a PC: the Firmware Builder in SymEmu makes the same package on the Android device
([guide](../../docs/symemu/FIRMWARE-BUILDER.md)).

## Compatibility

- Qembian's board is made for 5.1003.3.0.1. Another version will probably not start.

More: [Qembian's notes](../../docs/devices/nokia-n70-rm84/bring-up.md), [How it was done](../../docs/devices/nokia-n70-rm84/how-it-was-done.md).
