# Building an image from your own firmware

How the firmware files of your own phone become an image that Qembian can start. Eight steps; the commands for each phone are on its page.

**Limits, before you start**

- Use only firmware that you are authorized to access and change. This guide does not say where to download any.
- It works for phones that have a Qembian profile, in the version the profile is made for. No tool turns any Nokia firmware into a working
  image.
- **What was tested for this guide** (December 2026): `identify.py`, `layout.py`, `fiasco.py`, `xzip_core.py`, `dct4_extract.py`,
  `romimg.py` and `sha256sum`, on this repository's made-up test files and its Open Symbian ROM. No real Nokia firmware was at hand,
  so all other commands come from Qembian's notes and were not run.

All commands run in the main folder of this repository, on Linux. `YOUR_FILES` is the folder with your firmware.

## 1. Obtain authorized files

- **Your own PC or backup.** Nokia's PC programs kept firmware on the disk. For the service program Phoenix it is one folder per model number
  in `C:\Program Files\Nokia\Phoenix\Products\`.
- **From the rights holder**, with a written permission.
- Without any firmware you can still try SymEmu: "Open Symbian" is built from open source.

Dial `*#0000#` on the phone to see its version and model number. If the battery can be removed, the
product code is on the label below it.

Keep the files in `roms/`, which Git ignores. `firmware/` is **not** ignored: files there would be published with the next commit.

## 2. Identify a package

```sh
python3 -I tools/fw/identify.py YOUR_FILES           # a folder, one file, or a ZIP, RAR or 7z archive
python3 -I tools/fw/identify.py YOUR_FILES --json    # the same for scripts
```

It prints the phone, the model number, the version, the part each file plays, and which profiles use this version. RAR and 7z archives need
`unar` or `7z` on the PC. Example with the test files, shortened:

```text
Nokia 6630 (RM-1), software ?   [name]
  registry: known
  profiles with this firmware: none
    rofs2   27     RM1_6.050340.v27
    core           RM1_6.050340_B4.C0R
```

| File ending | What it is |
|---|---|
| `.C0`, `.C00`, `.C0R`, `.c00`, `core.fpsx`, `_c00_combined.bin` | core: kernel and system files |
| `.V05`, `.v17`, `rofs2.fpsx`, `_v05_variant.bin` | languages (rofs2) |
| `rofs3.fpsx` | customer or operator variant (rofs3) |
| `uda.fpsx`, `.UDA`, `.01U` | user data as shipped, optional |
| `.C1`, `.6C1` with `.26`, `.677` | DCT4 phones (7650, 6600): system image with its language file |
| `.vpl`, `.dcp` | which files belong to a product code; not firmware |

## 3. Inspect the contents

```sh
python3 -I tools/fw/layout.py FLASH_FILE       # the parts of a BB5 file
python3 -I tools/romimg.py ROM_IMAGE           # header and file list of an extracted ROM
python3 -I tools/rofs.py ROFS_IMAGE            # file list of an extracted ROFS
```

`-I` keeps Python from loading code out of the folder you are in. Use it for every firmware file you did not make yourself.

## 4. Extract the supported formats

| Format | Phones here | Tool |
|---|---|---|
| ZIP, RAR, 7z | packages | 7-Zip |
| Nokia's Windows installers (`setup.exe`) | packages | `python3 -I tools/fw/unpack.py SETUP.EXE NEW_FOLDER` reads them without running them |
| DCT4 flash records | 7650, 6600 | `eka1/tools/eka1_extract.py`, `eka1/dct4_extract.py` |
| BB5 FIASCO container | N70 and all later ones | `python3 -I tools/fiasco.py FILE --out DIR` |
| compressed core (XZIP) | N70 | `eka1/tools/xzip_core.py` |
| ROFS, Nokia's read-only file system | N70 and later | `python3 -I tools/rofs.py IMAGE --extract PATH OUT` |
| user data (a FAT drive) | N95, N95 8GB, E71, 5800, N8, 808 | `python3 -I tools/fw/uda.py info FILE` |

For phones from Symbian 9 on, one command does all of this after the import in step 6: `python3 tools/fw/inventory.py --device ID`.

The formats, in short:

- **DCT4:** the file is a list of records with an address and a checksum each. Put together they form the ROM and the language area.
- **FIASCO (BB5):** a header, then named parts in chunks: loaders, modem software, `SOS+CORE` (the ROM), `SOS+ROFS` (the system files).
- **Details from a real phone:** [N95 8GB](../docs/devices/nokia-n95-8gb-rm320/n95-firmware-inventory.md), [N70](../docs/devices/nokia-n70-rm84/bring-up.md),
  [6600](../docs/devices/nokia-6600-nhl10/bring-up.md).

## 5. Check that the files are intact

```sh
cd YOUR_FILES
sha256sum -- * > SHA256SUMS      # once, when you get the files
sha256sum -c SHA256SUMS          # later: every line must say OK
```

Compare with the phone's page where it lists a checksum. The tools check more: `eka1_extract.py` and `dct4_extract.py` report wrong record
checksums, `store.py import` records the SHA-256 of each file, and `inventory.py` compares it again.

Do not go on with a file that fails. A changed ("cooked") firmware fails here too.

## 6. Prepare a compatible image

**Once per PC.** Needs podman (or Docker with `ENGINE=docker`) and about 15 GB of disk:

```sh
scripts/fetch.sh                            # pinned sources, with checksums
scripts/setup-epocroot.sh
scripts/build-hosttools.sh
scripts/build-kernel.sh                     # the open-source Symbian kernel
scripts/build-qemu-modern.sh --container    # QEMU for phones from Symbian 9 on
scripts/build-qemu-ngage.sh                 # QEMU for the 7650, 6600 and N70
```

One optional part, the OpenGL ES library for 3D graphics, needs Nokia's S60 SDK, which nobody may redistribute; the commands are in
[Qembian's README](../README.qembian.md#building). Without it the build leaves the library out.

The 7650, 6600 and N70 need only the last script: they run their own kernel. It uses the QEMU sources that `fetch.sh` gets, and QEMU's build
packages on the PC (listed in [Containerfile.modern](../container/Containerfile.modern)).

**Per phone,** for example the N95 8GB:

```sh
python3 tools/fw/store.py import YOUR_FILES                     # copies them to roms/
python3 tools/fw/inventory.py --device nokia-n95-8gb-rm320      # extracts them
python3 tools/device.py build nokia-n95-8gb-rm320 --kernel      # builds the image
```

`device.py build` does not only repack the firmware. It puts Qembian's kernel and drivers in the place of the phone's own ones, because the
emulator does not have the phone's chips. That is why each phone, and each version, needs a profile. To write one:
[adding-a-device.md](../docs/adding-a-device.md).

| Phone | ID | Kind |
|---|---|---|
| [7650](Nokia-7650/README.md), [6600](Nokia-6600/README.md), [N70](Nokia-N70/README.md) | `nokia-7650`, `nokia-6600`, `nokia-n70` | own kernel; commands on the phone's page |
| [N73](Nokia-N73/README.md) | `nokia-n73-rm133`, `nokia-n73-rm132` | Qembian's kernel |
| [N95](Nokia-N95/README.md), [N95 8GB](Nokia-N95-8GB/README.md) | `nokia-n95-rm159`, `nokia-n95-8gb-rm320` | Qembian's kernel |
| [E61](Nokia-E61/README.md), [E71](Nokia-E71/README.md) | `nokia-e61-rm89`, `nokia-e71-rm346` | Qembian's kernel |
| [5800](Nokia-5800/README.md), [N8](Nokia-N8/README.md) | `nokia-5800-rm356`, `nokia-n8-rm596` | Qembian's kernel |
| [808](Nokia-808/README.md) | `nokia-808-rm807` | Qembian's kernel; on Android without QEMU |
| [C7](Nokia-C7/README.md), [E7](Nokia-E7/README.md) | none | not possible yet |

## 7. Test it with Qembian

The phone window needs the Python module `PyQt6`, and building the N70 image needs `numpy`.

Phones from Symbian 9 on:

```sh
python3 tools/instance.py create test nokia-n95-8gb-rm320
python3 tools/sydb/sydb.py phone test --fresh
```

7650, 6600 and N70:

```sh
python3 eka1/tools/ngage_phone.py --model nokia6600     # or nokia7650, nokian70
```

A first start can show nothing for a while: about a minute on the 6600, 3.5 minutes on the N70. Then check, in this order:

1. The home screen, or the first questions about time and city, appear.
2. The keys and the menu work.
3. It stays up for 10 minutes without restarting.
4. A second start works and keeps the settings.

Qembian's levels for "how far does it work" are in [adding-a-device.md](../docs/adding-a-device.md), step 6. Write down only what you saw: a phone that
reaches its wizard does not "work".

For Android, make a package and add it in SymEmu with **Add a phone package**:

```sh
python3 tools/symemu/pack.py nokia-n95-8gb-rm320    # build/symemu/phones/nokia-n95-8gb-rm320.symphone
```

## 8. Document the build

So that others can repeat it, note these points. None of them contains firmware:

- phone, model number, version, product code
- name, size and SHA-256 of each file you used, and where you got it
- the commit of this repository (`git rev-parse HEAD`) and the commands
- the level reached, what does not work, and the exact error text

Never publish the flash files, extracted files, images, `.symphone` packages or a phone's memory dump: they all contain firmware.
