# Research: websites and tools

Looked at in December 2026. A website that hosts firmware is only a lead: it does not show that the files may be redistributed.

## Result

| Question | Answer |
|---|---|
| Nokia phone firmware with a license to redistribute it | none found, for any of the 13 phones |
| Symbian software that may be redistributed | the Symbian Foundation's source code, EPL-1.0. No phone's firmware |
| Files downloaded or uploaded for this collection | none |

## Websites on the research list

| Website | What is there | Firmware you may share |
|---|---|---|
| [nokia.com](https://www.nokia.com/) | networks, AI, data centers | none found |
| nokia.com/developers/ | the page could not be opened, on two attempts | not known |
| [archive.org](https://archive.org/) | many Nokia firmware uploads by users, see below | none found |
| Symbian Foundation | closed; its last code release is [described here](https://web.archive.org/web/20100207135147/http:/www.symbian.org/news-and-media/2010/02/04/symbian-completes-biggest-open-source-migration-project-ever). Copies of the code: [SymbianSource](https://github.com/SymbianSource) | source code only |
| [eclipse.org](https://www.eclipse.org/legal/epl/epl-v10.html) | the text of the license; no Symbian code or firmware found | |
| [Qembian](https://github.com/emgfc/qembian) | the emulator, its tools and notes. "Nokia firmware and SDKs are not part of this project" | none |
| Navifirm | [login required since April 2013](https://blog.gsmarena.com/nokia-locks-down-navifirm-no-more-firmware-downloads-without-authenticated-access/), when Nokia closed the free access | none |

## Further websites found

| Website | Used for |
|---|---|
| [Nokia firmware change logs](https://web.archive.org/web/20120714120217/http:/www.developer.nokia.com/Community/Wiki/Nokia_firmware_change_logs) | versions and changes. Written by users of Nokia's developer wiki |
| [Nokioteca](https://www.nokioteca.net/home/forum/index.php?/topic/15991-lista-firmware-telefoni-nokia-actual-firmware-versions-nokia/) (Italian) | version histories with dates |
| [Symbian-City](http://symbian-city.blogspot.com/p/firmware-nokia.html) (Italian) | latest versions; [product codes](http://symbian-city.blogspot.com/p/product-code-nokia.html) |
| [All About Symbian](https://allaboutsymbian.com/) | news on updates, the end of the update service; [N95 versions](https://allaboutsymbian.com/forum/thread/58226/) |
| [Elektroda](https://www.elektroda.pl/rtvforum/topic203751.html) (Polish) | the readme of Nokia's 7650 package, with its copyright line |
| [PhoneDB](https://phonedb.net/index.php?m=repository) | release dates of updates |

These lists were made by users, not by Nokia, and sometimes disagree. The phone pages name the source of every value.

## Firmware copies on the Internet Archive

Uploaded by users. No item shows a permission from Nokia. They are named as a research result and are **not linked, not downloaded and not
recommended**. The archive gives MD5 and SHA-1 values for its files, not SHA-256.

| Item | Phone and version | Size in bytes |
|---|---|---|
| `Nokia_DCT4_firmwares` | [7650](Nokia-7650/README.md), [6600](Nokia-6600/README.md) and others | 438,106,007 and 1,580,542,778 for these two |
| `Nokia_BB5_firmwares` (access restricted) | [N70](Nokia-N70/README.md), [N73](Nokia-N73/README.md), [N95](Nokia-N95/README.md), [N95 8GB](Nokia-N95-8GB/README.md), [E61](Nokia-E61/README.md), [E71](Nokia-E71/README.md), [5800](Nokia-5800/README.md), [N8](Nokia-N8/README.md), [C7](Nokia-C7/README.md), [E7](Nokia-E7/README.md) and others | about 797 GB in all |
| `n70romdump` | N70, 5.0705.3.0.1, a memory dump | 38,936,567 |
| `rm-159-euro-35.0.002-v-8.0` | N95, 35.0.002 | 144,652,316 |
| `rm-320-euro-35.0.001-v-7.0-n-95-8-gb.exe.-7z` | N95 8GB, 35.0.001 | 135,734,878 |
| `rm-346` | E71, version not given | 80,907,260 |
| `nokia-5800-rm-356-0559388-60.0.003-v-001` | 5800, 60.0.003 | 199,096,239 |
| `rm-596-firmware`, `nokian8withmanyproduct` | N8, 111.040.1511 | several files |
| `rm-596-025.007` | N8, 025.007 | several files |
| `rm-596-025.007-n-8-00.7z` | N8, 025.007 | 301,769,330 |
| `e-7-00-rm-626-v-111.040.1511-vietnam-full` | E7, 111.040.1511 | 247,930,244 |
| `rm-626` | E7, version not given | several files |
| `rm-807-112.020.0311` | [808](Nokia-808/README.md), 112.020.0311 | 236,324,399 |
| `rm-807-113.010.1507-global` | 808, 113.010.1507 | 2,018,078,864 |
| two items, product codes 059P6W5 and 059P4K3 | 808, 113.010.1508 | 307,680,033 and 284,858,940 |

### The Public Domain Mark is not a permission

The item `rm-596-025.007-n-8-00.7z` carries the "Public Domain Mark", and so does one changed N8 firmware. That mark is a label which
[the person who uploads something](https://creativecommons.org/publicdomain/mark/1.0/) can choose; Creative Commons says that this person gives no
warranty. Here the uploader chose it, not Nokia. Nokia's firmware is not in the public domain, so the files were not copied.

## Tools

| Tool | What it does | License |
|---|---|---|
| [Qembian](https://github.com/emgfc/qembian) (`tools/fw/`, `tools/fiasco.py`, `tools/rofs.py`, `tools/romimg.py`, `eka1/tools/`) | identifies, unpacks and rebuilds firmware; used in [BUILDING.md](BUILDING.md) | MIT, EPL-1.0, GPL-2.0-or-later |
| [QEMU](https://www.qemu.org/) | the emulator below Qembian | [GPL-2.0](https://www.qemu.org/docs/master/about/license.html) |
| [7-Zip](https://www.7-zip.org/) | ZIP, RAR, 7z, CAB | mostly LGPL |
| [EKA2L1](https://github.com/EKA2L1/EKA2L1) | another Symbian emulator, with its own [firmware import](https://eka2l1.github.io/quickstart/basic/installdevice/) | GPL-3.0 |
| [Dumber](https://github.com/EKA2L1/Dumber) | copies the system files out of your own phone, for EKA2L1 | MIT |
| [NokiaCooker](https://github.com/IlSocio/Symbian-NokiaCooker-Win) | Windows editor for Nokia flash files | GPL-3.0 |
| [0xFFFF](https://github.com/pali/0xFFFF) | FIASCO unpacker for Nokia's Maemo devices, not for these phones | GPL-3.0 |
| [rombrowser](https://github.com/Florin9doi/rombrowser), [romdump](https://github.com/Florin9doi/romdump), [E32Explorer](https://github.com/mrRosset/E32Explorer) | look into ROMs and Symbian programs | no license given, so not copied |
| [buildtools](https://github.com/SymbianSource/oss.FCL.sf.os.buildtools) | Symbian's own ROM building tools (`imgtools_os`) | EPL-1.0 |
| [awesome-symbian](https://github.com/hstsethi/awesome-symbian) | a list of Symbian links | CC0 |

Only the tools of this repository were run for these pages. The others are described from their own pages.
