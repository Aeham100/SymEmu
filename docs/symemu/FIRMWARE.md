# Phone packages: your own firmware in SymEmu

SymEmu comes with one ready phone, "Open Symbian", built from the Symbian Foundation's EPL sources. Every other phone needs a
package made from **your own phone's flash files**. No firmware is in the app or this repository, and packages hold firmware:
keep them to yourself.

**For the 22 phones before Symbian 9 you need no PC:** the [Firmware Builder](FIRMWARE-BUILDER.md) in the app makes the package. This page
is the way on a PC. It is the only one for the later phones and the 808, because they need a kernel built for each phone.

    flash files  ->  qembian's tools on a PC  ->  one .symphone file  ->  "Add a phone package" in the app

You need a Linux PC with this repository, Python 3.11 or newer and about 15 GB of disk. EKA2 phones also need podman or
Docker ([README.qembian.md](../../README.qembian.md), "Building"). `python3 tools/symemu/pack.py --list` shows every
phone's ID and whether it is ready to pack.

## Symbian 9.1 and later (S60 3rd Edition on, UIQ 3, Symbian^3, Belle)

Once per PC:

```sh
scripts/fetch.sh && scripts/setup-epocroot.sh && scripts/build-hosttools.sh && scripts/build-kernel.sh
```

Per phone, with the N95 8GB as the example:

```sh
python3 tools/fw/store.py import /path/to/flash-files          # recognises the phone and files them under roms/
python3 tools/fw/inventory.py --device nokia-n95-8gb-rm320
python3 tools/device.py build nokia-n95-8gb-rm320 --kernel
python3 tools/symemu/pack.py nokia-n95-8gb-rm320               # -> build/symemu/phones/nokia-n95-8gb-rm320.symphone
```

OpenGL ES games also need the guest's GL library, which is built with Nokia's S60 SDK before `device.py build`
([README.qembian.md](../../README.qembian.md), "Building").

The firmware versions qembian was tested with, and their checksums, are in [README.qembian.md](../../README.qembian.md),
"Firmware". Another version needs a profile first: [adding-a-device.md](../adding-a-device.md).

## Nokia 808

The 808 runs without QEMU. Import and inventory as above, then:

```sh
python3 tools/device.py build nokia-808-rm807 --variant camera-hostbridge --kernel
python3 tools/symemu/pack.py nokia-808-rm807
```

## Older phones (Symbian 6.0 to 8.1, UIQ 2, Series 80 and 90)

The app can do this itself: [FIRMWARE-BUILDER.md](FIRMWARE-BUILDER.md). On a PC:

These need no kernel build and no containers, only the extraction of their flash files. Each phone's page has its file
names and commands:

| Phones | Extractor | Pages |
|---|---|---|
| N-Gage, N-Gage QD, 7650, 3650, 3660, 6600, 7610, 6670, 3230, 6260 | `eka1/tools/eka1_extract.py`, `eka1/dct4_extract.py` | [eka1/README.md](../../eka1/README.md), `docs/devices/nokia-*` |
| 6630, 6680, N70, N72, N90 | `eka1/tools/eka1_extract.py`, `rm1_nand.py` | `docs/devices/nokia-6680-rm36`, ... |
| 9500, 7710 | `eka1/tools/ra2_extract.py` | `docs/devices/nokia-9500-ra2`, `docs/devices/nokia-7710-rm12` |
| 9210, 9210i | `eka1/tools/rae3_extract.py` | `docs/devices/nokia-9210-rae3` |
| P800, P900, P910i | described on their pages | `docs/devices/se-*`, [semc-firmware.md](../semc-firmware.md) |

Then `python3 tools/symemu/pack.py nokia-6600` (or another ID).

## On the Android phone

Copy the `.symphone` file over (USB, cloud, a card), open SymEmu, choose "Add a phone package" and pick it. The app checks
each file's SHA-256 while it copies them into its own storage; you can delete the `.symphone` file afterwards.

What the phone writes goes into its own data, never into the package, so you can erase a phone and start fresh without
adding it again. Older phones format their memory at the first start and show nothing for a while: about a minute for a
6600, and several for a 6680.

## What to expect

- The app shows how far each phone is known to get. "Boots on PC" means that qembian reached that state in its own QEMU on a
  PC; it says nothing yet about speed on Android.
- Save states work on the QEMU phones from Symbian 9.1 on that draw in software. The other phones keep their own memory
  but cannot be saved mid-run.
- Older phones have no sound in the emulator. Newer ones and the 808 play ringing, key and game sounds, but not MP3 or AAC
  files: this build has no decoder for them.
- E71, E72 and E5-00 have a number keypad here, because qembian has no letter keys for them yet.
- Moving parts (the 9500's lid, the 7650's slide, the P800 to P910i's flip, the N90's fold, the lens covers) are in the
  phone's menu.

## If a package is refused

| The app says | What to do |
|---|---|
| "... is damaged or missing in the package" | the copy is incomplete: copy the package again |
| "The package has format N. This version of SymEmu reads format 1" | update the app, or make the package again with this repository |
| "This is not a phone package" | the file was not made by `pack.py` or the Firmware Builder, or it was unpacked and zipped again |
| "The package asks for something a phone package may not do" | the same: the app runs only the options those two write |
