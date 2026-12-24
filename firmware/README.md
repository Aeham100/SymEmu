# Nokia firmware collection

Which firmware exists for 13 Nokia Symbian phones, which files Qembian and SymEmu need, and how to build an image from the firmware of
your own phone.

> **There is no firmware in this folder.** The search of December 2026 found no Nokia phone firmware that anybody may redistribute.
> Files are added only when their rights holder allows it.

- [BUILDING.md](BUILDING.md): from your own firmware files to an image that Qembian can start
- [SOURCES.md](SOURCES.md): the websites and tools found, and what each one allows

## Supported devices

| Phone | Model number | System | In Qembian | Firmware here |
|---|---|---|---|---|
| [Nokia 7650](Nokia-7650/README.md) | NHL-2NA (also written NHL-2) | Symbian 6.1, S60 1st Edition | Boots | none |
| [Nokia 6600](Nokia-6600/README.md) | NHL-10 | Symbian 7.0s, S60 2nd Edition | Boots | none |
| [Nokia N70](Nokia-N70/README.md) | RM-84 | Symbian 8.1a, S60 2nd Edition Feature Pack 3 | Boots | none |
| [Nokia N73](Nokia-N73/README.md) | RM-133 and RM-132 | Symbian 9.1, S60 3rd Edition | Boots | none |
| [Nokia N95](Nokia-N95/README.md) | RM-159 | Symbian 9.2, S60 3rd Edition Feature Pack 1 | Starts, unfinished | none |
| [Nokia N95 8GB](Nokia-N95-8GB/README.md) | RM-320 | Symbian 9.2, S60 3rd Edition Feature Pack 1 | Boots | none |
| [Nokia E61](Nokia-E61/README.md) | RM-89 | Symbian 9.1, S60 3rd Edition | Boots | none |
| [Nokia E71](Nokia-E71/README.md) | RM-346 | Symbian 9.2, S60 3rd Edition Feature Pack 1 | Does not start | none |
| [Nokia 5800 XpressMusic](Nokia-5800/README.md) | RM-356 | Symbian 9.4, S60 5th Edition | Boots | none |
| [Nokia N8](Nokia-N8/README.md) | RM-596 | Symbian^3, later Symbian Anna and Nokia Belle | Boots | none |
| [Nokia C7](Nokia-C7/README.md) | RM-675 | Symbian^3, later Symbian Anna and Nokia Belle | No profile | none |
| [Nokia E7](Nokia-E7/README.md) | RM-626 | Symbian^3, later Symbian Anna and Nokia Belle | No profile | none |
| [Nokia 808 PureView](Nokia-808/README.md) | RM-807 | Nokia Belle, Feature Pack 1 and 2 | Boots, also on Android | none |

| In Qembian | Meaning |
|---|---|
| Boots | reaches its home screen on a PC, but not everything works: see the phone's page |
| Starts, unfinished | reaches the first-start wizard only |
| Does not start | an image can be built, but there is no usable screen |
| No profile | Qembian cannot run this phone |

## Available versions

"Available" means known, not downloadable. Each phone's page has the full list with dates and sources.

| Phone | Version Qembian is made for | Newest version found | Versions listed |
|---|---|---|---|
| [Nokia 7650](Nokia-7650/README.md#known-versions) | 5.06 | 5.06 | 2 |
| [Nokia 6600](Nokia-6600/README.md#known-versions) | 5.53 (05.53.0) | 5.53.0 | 9 |
| [Nokia N70](Nokia-N70/README.md#known-versions) | 5.1003.3.0.1 | 5.1003.3.0.1 | 12 |
| [Nokia N73](Nokia-N73/README.md#known-versions) | 4.0839.42.2.1 (RM-133), 3.0717.1.4.1 (RM-132) | 4.0839.42.2.1 | 21 |
| [Nokia N95](Nokia-N95/README.md#known-versions) | 35.0.002 | 35.0.002 | 10 |
| [Nokia N95 8GB](Nokia-N95-8GB/README.md#known-versions) | 35.0.001 | 35.0.001 | 7 |
| [Nokia E61](Nokia-E61/README.md#known-versions) | 3.0633.09.04 | 3.0633.09.04 | 5 |
| [Nokia E71](Nokia-E71/README.md#known-versions) | 300.21.012 | 510.21.009 | 10 |
| [Nokia 5800 XpressMusic](Nokia-5800/README.md#known-versions) | 31.0.101 | 60.0.003 | 14 |
| [Nokia N8](Nokia-N8/README.md#known-versions) | 011.012 | 111.040.1511 (Belle Refresh) | 7 |
| [Nokia C7](Nokia-C7/README.md#known-versions) | none | 111.040.1511 (Belle Refresh) | 10 |
| [Nokia E7](Nokia-E7/README.md#known-versions) | none | 111.040.1511 (Belle Refresh) | 6 |
| [Nokia 808 PureView](Nokia-808/README.md#known-versions) | 113.010.1508 | 113.010.1508 (Feature Pack 2) | 6 |

## Verified download sources

**For the firmware of these phones: none.** These are the official places and what is left of them:

| Source | State in December 2026 |
|---|---|
| [nokia.com](https://www.nokia.com/) | networks, AI and data centers; no phone firmware found |
| Nokia's update service for Symbian | [ended in December 2015](https://allaboutsymbian.com/news/item/21114_Symbian_over_the_air_and_Nokia.php) |
| Navifirm, Nokia's firmware server | [needs a Nokia service login since April 2013](https://blog.gsmarena.com/nokia-locks-down-navifirm-no-more-firmware-downloads-without-authenticated-access/) |
| Nokia Software Recovery Tool | [worked again in 2016](https://allaboutsymbian.com/news/item/21767_Nokia_Software_Recovery_Tool_N.php) for Symbian^3 and later phones; its download link is dead now |

What you **can** download legally is the source code of Symbian itself, published by the Symbian Foundation under the
[Eclipse Public License 1.0](https://www.eclipse.org/legal/epl/epl-v10.html) and kept at
[github.com/SymbianSource](https://github.com/SymbianSource). It is not the firmware of any phone. The "Open Symbian" system in SymEmu is
built from it.

## Required tools

| Tool | For | License |
|---|---|---|
| Linux PC (amd64), about 15 GB of disk | building | |
| [Python](https://www.python.org/) 3.11 or newer | every script here | PSF |
| podman or Docker, git, curl | the compilers and sources that Qembian fetches | open source |
| [Qembian](https://github.com/emgfc/qembian), contained in this repository | reading firmware, building and running images | [MIT, EPL-1.0 and GPL-2.0-or-later](../LICENSE) |
| [QEMU](https://www.qemu.org/) | the emulator below Qembian; its scripts build the right version | GPL-2.0 |
| [7-Zip](https://www.7-zip.org/) | unpacking ZIP, RAR and 7z archives | mostly LGPL |

A PC is not needed for the 7650, 6600 and N70: SymEmu's [Firmware Builder](../docs/symemu/FIRMWARE-BUILDER.md) works on the Android device.

## Extracting

```sh
python3 -I tools/fw/identify.py YOUR_FILES      # which phone and version is it?
python3 -I tools/fw/layout.py FLASH_FILE        # what is inside?
python3 -I tools/fiasco.py FLASH_FILE --out DIR # split it into its parts
```

These commands work on copies and never change your files. All formats and commands: [BUILDING.md](BUILDING.md#4-extract-the-supported-formats).

## Building

1. Get the firmware of your own phone and check it.
2. Set up Qembian's tools, once per PC.
3. Run the commands on the phone's page.
4. Test the image, then make a package for SymEmu.

The whole way, with its limits: [BUILDING.md](BUILDING.md).

## Compatibility

- Only the version in the table above is tested with Qembian. Another version of the same phone needs its own profile.
- A flash file is not an emulator image. Phones from Symbian 9 on need an open-source kernel that Qembian builds for each phone.
- Not every Nokia firmware can be made to run. The C7 and E7 have no profile, and the E71 does not start.
- Plain QEMU has none of these phones. It needs the boards that Qembian adds.

## Checking files with SHA-256

SHA-256 shows whether your file is the same as the one the project used. It does not show whether you may use or share it.

```sh
sha256sum FILE                                  # Linux
certutil -hashfile FILE SHA256                  # Windows
shasum -a 256 FILE                              # macOS
```

Compare the result with "Files" on the phone's page. A page gives a checksum only if the project recorded it from a real file; most
language files have none. A different checksum can also mean another region or version, so look at the file name first.

## Legal and copyright notices

- Nokia's phone firmware is copyrighted. Nokia's own package for the 7650 says
  ["Copyright © Nokia Corporation. All rights reserved."](https://www.elektroda.pl/rtvforum/topic203751.html)
- Who holds the rights today was not established. In 2016
  [Microsoft delivered the firmware from its own servers](https://allaboutsymbian.com/news/item/21767_Nokia_Software_Recovery_Tool_N.php).
- Old, no longer sold or free to download does not mean free to redistribute. A website that offers firmware does not give you a permission.
- Owning a phone does not include the right to publish its firmware. The rules for private copies differ between countries.
- Images and `.symphone` packages contain the firmware they were made from. Do not publish them either.
- Nokia and the phone names are trademarks of their owners. This project is not connected to Nokia.
- The texts in this folder have the [license of this repository](../LICENSE). This is not legal advice.

If you hold the rights to one of these firmwares and allow its redistribution, or if something here is wrong, please open an issue.

## Adding firmware that may be redistributed

Needed for every package:

- a permission or license from the rights holder that lets everybody redistribute it, saved as `PERMISSION.md` with its source and date
- the complete, original files; no empty files, stand-ins or changed images
- all fields of the "Package record" on the phone's page, and a `SHA256SUMS` file that passes `sha256sum -c SHA256SUMS`

```text
firmware/Nokia-<model>/<model number>/<version>/<product code>/
  PERMISSION.md
  SHA256SUMS
  <original files>
```

GitHub refuses files over 100 MB in normal Git; larger ones would need Git LFS, which is not set up here.

**Do not put your own firmware into this folder.** Git does not ignore it, so a commit would publish the files. Use `roms/`, which Git ignores.
