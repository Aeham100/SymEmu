# Nokia firmware collection

One folder for each of 15 Nokia Symbian phones: which firmware exists, which files SymEmu needs, and how to use the firmware of
your own phone.

**There is no firmware here.** Nokia's firmware is copyrighted, and no permission to pass it on is known for any of these phones. Firmware
is added only when its rights holder allows that. Until then each folder holds one page that explains what is missing.

## Phones

| Nokia Device | Symbian Edition | Firmware Status |
|---|---|---|
| [Nokia 7650](Nokia-7650/README.md) | S60 1st Edition | Needs firmware |
| [Nokia 7610](Nokia-7610/README.md) | S60 2nd Edition | Needs firmware |
| [Nokia N70](Nokia-N70/README.md) | S60 2nd Edition | Needs firmware |
| [Nokia N73](Nokia-N73/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia N95](Nokia-N95/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia N95 8GB](Nokia-N95-8GB/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia 5800](Nokia-5800-XpressMusic/README.md) | S60 5th Edition | Needs firmware |
| [Nokia N97](Nokia-N97/README.md) | S60 5th Edition | Needs firmware |
| [Nokia N8](Nokia-N8/README.md) | Symbian^3 / Anna / Belle | Needs firmware |
| [Nokia C7](Nokia-C7/README.md) | Symbian^3 / Anna / Belle | Needs firmware |
| [Nokia E7](Nokia-E7/README.md) | Symbian^3 / Anna / Belle | Needs firmware |
| [Nokia E61](Nokia-E61/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia E71](Nokia-E71/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia E72](Nokia-E72/README.md) | S60 3rd Edition | Needs firmware |
| [Nokia 808 PureView](Nokia-808-PureView/README.md) | Nokia Belle | Needs firmware |

| Status | Meaning |
|---|---|
| Needs firmware | no firmware here and no authorized source known: use your own |
| Authorized source | the rights holder offers the firmware for download; the phone's page links it |
| Verified | the firmware is in this folder, with its permission and its SHA-256 |

A status changes only when there is proof for it.

### The same phones in SymEmu

| Phone | Type code | Symbian version | Firmware SymEmu is made for | State | Package is made |
|---|---|---|---|---|---|
| [Nokia 7650](Nokia-7650/README.md) | NHL-2NA | Symbian 6.1 | 5.06 | Boots on PC | on the Android device |
| [Nokia 7610](Nokia-7610/README.md) | RH-51 | Symbian 7.0s | files `PE706420` | Boots on PC | on the Android device |
| [Nokia N70](Nokia-N70/README.md) | RM-84 | Symbian 8.1a | 5.1003.3.0.1 | Boots on PC | on the Android device |
| [Nokia N73](Nokia-N73/README.md) | RM-132, RM-133 | Symbian 9.1 | 3.0717.1.4.1 (RM-132) and 4.0839.42.2.1 (RM-133) | Boots on PC | on a PC |
| [Nokia N95](Nokia-N95/README.md) | RM-159 | Symbian 9.2 | 35.0.002 | Experimental | on a PC |
| [Nokia N95 8GB](Nokia-N95-8GB/README.md) | RM-320, RM-321 | Symbian 9.2 | 35.0.001 (RM-320) | Boots on PC | on a PC |
| [Nokia 5800](Nokia-5800-XpressMusic/README.md) | RM-356 | Symbian 9.4 | 31.0.101 | Boots on PC | on a PC |
| [Nokia N97](Nokia-N97/README.md) | RM-505 | Symbian 9.4 | 20.0.019 | Experimental | on a PC |
| [Nokia N8](Nokia-N8/README.md) | RM-596 | Symbian^3 | 011.012 | Boots on PC | on a PC |
| [Nokia C7](Nokia-C7/README.md) | RM-675, RM-691 | Symbian^3 | none yet | No profile | not possible yet |
| [Nokia E7](Nokia-E7/README.md) | RM-626 | Symbian^3 | none yet | No profile | not possible yet |
| [Nokia E61](Nokia-E61/README.md) | RM-89 | Symbian 9.1 | 3.0633.09.04 | Boots on PC | on a PC |
| [Nokia E71](Nokia-E71/README.md) | RM-346 | Symbian 9.2 | 300.21.012 | Experimental | on a PC |
| [Nokia E72](Nokia-E72/README.md) | RM-530 | Symbian 9.3 | 091.003 | Experimental | on a PC |
| [Nokia 808 PureView](Nokia-808-PureView/README.md) | RM-807 | Symbian (Nokia Belle) | 113.010.1508 | Runs on Android | on a PC |

"Boots on PC" means that the phone reached its home screen in Qembian on a PC; on Android it is untested. "Experimental" phones do not
reach a usable home screen yet. The app uses the same words. "No profile" means that the phone is not in the app.

## How to provide your own firmware

1. **Get the files of your own phone.** On a PC with Nokia's service software Phoenix they are in a folder for each type code under
   `C:\Program Files\Nokia\Phoenix\Products\`. The PC that once updated or repaired your phone, or a backup of it, may still have them.
2. **Check that they are the right ones.** The phone's page names the version and the files. Dial `*#0000#` on the phone to see its own
   version and type code.
3. **Compare the checksum** where the page gives one:

   ```sh
   sha256sum FILE
   python3 tools/fw/identify.py FILE     # says what a flash file is
   ```

4. **Make the phone's package** as its page explains, and add it to SymEmu.

Owning a phone does not include the right to publish its firmware, and the rules for private copies differ between countries. Files from
unofficial download sites are not authorized just because they can be downloaded. If you are not sure, ask the rights holder.

Keep your files out of Git. The folder `roms/`, where `tools/fw/store.py` puts them, is ignored by Git; **`Nokia-Firmwares/` is not**. Packages
(`.symphone`) contain firmware too.

## Adding authorized firmware

Firmware can be added when all of this is true:

- The rights holder, or a licence from the rights holder, allows everybody to redistribute it. The permission is saved next to the files as
  `PERMISSION.md`, with its source and date. "Abandoned", "free to download" or "uploaded by others" is not a permission.
- The files are complete and original. No empty files, stand-ins or changed images.
- The same files are not in the collection yet.

Each version gets its own folder. The flash files keep their original names: those say what each file is, and SymEmu's tools look for them.

```text
Nokia-Firmwares/
  Nokia-<model>/
    README.md
    <type code>/<firmware version>/<product code>/
      PERMISSION.md
      SHA256SUMS
      <original flash files>
```

The phone's page then lists model, Symbian version, firmware version, product code, region, languages, format, size in bytes and SHA-256 of each
file. `sha256sum -c SHA256SUMS` has to pass before the status becomes "Verified".

**Large files:** GitHub refuses files over 100 MB in normal Git, and the full Anna image for the N8 and its relatives was
[about 290 MB](https://allaboutsymbian.com/news/item/13196_Symbian_Anna_now_available_for.php). Such files would need
Git LFS. It is not set up, because there is nothing to store.

## Legal status and official sources

- **No redistribution permission is known** for any phone here. The search for one was last done in December 2026.
- **Open source does not cover it.** The Symbian Foundation published its source code under an open licence. That is what SymEmu's "Open Symbian"
  is built from. The firmware of these phones is a different, closed product.
- **The official update service has ended.** Microsoft [stopped it](https://allaboutsymbian.com/news/item/21114_Symbian_over_the_air_and_Nokia.php)
  for all Nokia Belle and Symbian phones at the end of December 2015.
- **Nokia Software Recovery Tool:** in October 2016 it was
  [reported to work again](https://allaboutsymbian.com/news/item/21767_Nokia_Software_Recovery_Tool_N.php), for Symbian^3, Anna and Belle phones
  only. In December 2026 Microsoft's download link for it led to the Bing start page. No other official download was found.
- Copies on other sites are not linked here, because nothing shows that they are authorized.

If you hold rights to one of these firmwares and want to allow its redistribution, or if something here is wrong, please open an issue.

## About the data

Type codes, file names, dates and checksums come from this repository ([README.qembian.md](../README.qembian.md), `models/`,
[docs/](../docs/device-matrix.md)); other version numbers come from the web page linked beside them. Those pages were mostly written by users,
not by Nokia. What no source gives is marked "unknown". No version, link or checksum here is an estimate.

More: [FIRMWARE.md](../docs/symemu/FIRMWARE.md) (packages on a PC), [FIRMWARE-BUILDER.md](../docs/symemu/FIRMWARE-BUILDER.md) (packages on the Android
device), [INSTALL.md](../docs/symemu/INSTALL.md) (the app).
