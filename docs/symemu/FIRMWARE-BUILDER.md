# The Firmware Builder

The Firmware Builder makes a phone package (`.symphone`) out of the original flash files of your own phone, on the Android
device, without a PC. It does the same work as qembian's extractors and `tools/symemu/pack.py` do on a PC.

It works on real firmware files only. It contains no firmware, downloads none, and makes no stand-in for a missing file: a
package without a complete Symbian system image is not built.

**What is tested.** For eleven phones, at least one of every file kind below, automated tests build the same made-up flash files
with the app and with qembian's extractors and compare every image by size and SHA-256. The whole way through the screens is
tested too (choosing files, checking, building, exporting, importing). It has not been tried with a real firmware file, and
no phone built this way has been started on a real Android device yet. If you try it, a report with the findings the builder
shows is welcome.

## Step by step

1. Get the flash files of your phone: the ones the maker's service software installs (`C:\Program Files\Nokia\Phoenix\Products\...`
   on a service PC, for example). Unpack installers and RAR archives on a PC first. ZIP files can stay as they are.
2. In SymEmu, open **Firmware Builder** and choose **New project**. Or choose a phone under "Phones you can add" and then
   **Build its package**.
3. **Add firmware files.** You can choose several at once, or one after the other, in any order. SymEmu reads the content and says
   what each file is.
4. The phone is chosen by the files. When several phones fit, choose yours.
5. **Components** has a card for each file the phone needs, with the file's name, kind and size, and whether it fits.
   **Choose a file**, **Replace** and **Remove** change this one part only ([more](#each-file-in-its-own-place)).
6. **Options**, all of them optional:
   | Option | What it does |
   |---|---|
   | Name | the package's name in the Firmware Manager |
   | The phone's clock | this device's time, UTC, or a fixed date |
   | Replies of the radio chip | recorded answers from qembian that some phones need to start (not offered for the others) |
   | Only the parts the emulator reads | 9500 and 7710: leaves out what the emulator never looks at |
   | Smaller package | more compression, more time |
7. **Check** reads the files completely: checksums, the version, the Symbian system inside, the free storage. Each finding is good, a
   warning or an error. Errors prevent building; with a warning you can build, but the phone may not start.
8. **Build the package.** You can stop it at any time; nothing half-made is left behind.
9. **Add it to this device**, or **Export the package** to keep it or take it to another device.

Projects are saved by themselves, with copies of the firmware files, until you delete them. A changed project has to be built
again.

## Each file in its own place

A project keeps every part by its own id (`system_image`, `language_content_image`, `variant`, `user`, ...). Setting one never
changes another.

How a file gets its place:

1. **What it is** decides first. A file is a system image only when its data fills the phone's ROM. A header alone is not enough:
   the language file of the early Nokia phones rewrites the first block, so it starts with a valid ROM header too.
2. **Its name** decides between places that take the same kind of file, and says which phone it belongs to.
3. **You** can choose by hand. What you chose stays, also when more files are added.

The card says how sure SymEmu is:

| On the card | Meaning |
|---|---|
| ✓ Fits: the expected file name | right kind, and the name the emulator's board was made with |
| ✓ Fits: the expected firmware number | right kind, and the name starts like this phone's files |
| ! The right kind of file, but not the expected name | the name says nothing about the phone. Check that it is yours |
| ✕ | nothing chosen, the wrong kind, or a file of another phone |

- A place that has a file changes only after you say so. The same file cannot be added twice, and cannot take two places.
- Files that fit nowhere stay in the project under **Files without a place**. Touch one to see its SHA-256, to give it a place it
  fits, or to remove it.
- The files are copied into the project, so they are still there after a restart, and Android's permission for the original
  is not needed again.
- Another phone for the same project: the places are filled anew for it.

For example the Nokia 3650: `NHL83041.7C1` (about 19 MB) is the system image and `NHL83041.726` (about 1.3 MB) the language and
content image, whichever is added first. SymEmu 1.0.0-beta1.5 could mix the two up; a project made with it is put right when you
open it.

## Phones and files

The builder makes packages for the 22 phones before Symbian 9 that qembian has a board for. Qembian's boards patch fixed places of one
firmware version, so another version of the same phone will probably not start. The builder compares and warns.

| Phone | System image | Other files |
|---|---|---|
| Nokia 7650 | `NHL23250.6C1` | `NHL23250.677` |
| Nokia 3650 | `NHL83041.7C1` | `NHL83041.726` |
| Nokia 3660 ¹ | `NHL83050.*C1` | `NHL83050.826` |
| Nokia N-Gage | `nem440.3c1` | `nem440.326` |
| Nokia N-Gage QD | `RH2941.0C1` | `RH2941.026` |
| Nokia 6600 | `NHL105530.C1` | `NHL105530.26` |
| Nokia 3230 | `RM51PE507170.C1` | `RM51PE507170.26` |
| Nokia 7610 | `RH51_52_67_68PE706420.C1` | `RH51PE706420.26` |
| Nokia 6670 | `RH51_52_67_68PE706420.C1` | `RH67PE706420.26` |
| Nokia 6260 | `RM25PE505360.C1` | `RM25PE505360.26` |
| Nokia 6630 ² | `RM1_6.050340_B4.C0R` | `RM1_6.050340.v27` (optional) |
| Nokia 6680 | `RM36_5.050440_B5.C0R` | `RM36_5.050440.v27` (optional) |
| Nokia N70 ² | `RM84_51003301.C0` | `RM84_51003301.V05` (optional) |
| Nokia N72 ² | `RM180_50819401.C0` | `RM180_50819401.V05` (optional) |
| Nokia N90 ² | `5060773_RM42.C0` | `5060773_RM42.V05` (optional) |
| Nokia 9500 | `RA2n6270.c01` | `RA2n6270.l18`, `RA2n6270.u18` |
| Nokia 7710 | `RM12mPR4.10.0.c1u` | `RM12mPR4.10.0.V10` |
| Nokia 9210 | `RAE33004.130` | |
| Nokia 9210i | `RAE53006.000` | `RAE53006.00A` (optional) |
| Sony Ericsson P800 | `P800_Symbian_CXC162001_R2D02.sym.bin` | `P800_Language_5_Rolf_File.RLF.bin`, `P800_Language_5_EN.LNG.bin` |
| Sony Ericsson P900 | `P900_R5B02_Symbian.bin` | `P900_EMEA2_Rolf_File.RLF.bin`, `P900_EMEA2_IT_FR_DE.LNG.bin` |
| Sony Ericsson P910i | `P910i_R5B01_EU-EMEA-APAC_Symbian.bin` | `EAST-EMEA_Rolf_File.bin`, `EAST-EMEA_HU_RU_TR_PL_CS.bin` |

¹ The full name of its system image is not known, only how it starts and ends.
² The SHA-256 of the expected files is known, so the builder can tell the exact file from a changed one. For the other phones
it compares the name, the size and the place of the kernel.

Files can have any name. The names above are the ones the emulator's boards were made with; an equal name counts as a hint.

## Phones from Symbian 9 on

Firmware of the N73, N95, E71, 5800, N8, 808 and other later phones is recognised and refused with the reason: these phones need
qembian's open-source kernel, built for each phone on a PC, inside their system image. See [FIRMWARE.md](FIRMWARE.md). The app adds,
checks, exports and removes the packages made there.

## Firmware Manager

Settings → Firmware → **Firmware Manager** lists the phone packages on the device: size, Symbian version and the files they were made
from. **Check the files** reads every file again and compares its SHA-256. **Export the package** writes a `.symphone` file that
another device can import. **Remove** deletes the package and what is stored in the phone.

## When something is wrong

| The app says | Meaning |
|---|---|
| "These files fit none of the phones the builder can make" | the files were recognised, but belong to a phone that is not in the table |
| "This is not a firmware file SymEmu knows" | another format: a repacked file, a backup, an installer |
| "The file ends too early", "parts have a wrong checksum" | the file is damaged: copy it again |
| "... has the expected name but other content" | a changed ("cooked") firmware, or another variant. It may still work |
| "Another version than the one the emulator was made for" | the phone may not start: use the version from the table |
| "The two files belong to different firmware versions" | take both files from the same firmware package |
| "The files belong to another phone" | choose the right phone, or the right files |
| "Missing. Expected: ..." | this part has no file yet: choose one on its card |

## Inside

| Part | Where |
|---|---|
| file formats (Nokia flash records, BB5 containers, Series 80 records, Sony Ericsson images) | `android-hosted/app/src/main/java/com/symemu/android/FlashFile.kt` |
| the images for each phone, the checks, the package | `FirmwareBuilder.kt` |
| projects | `Projects.kt`, screens in `BuilderActivity.kt` and `ManagerActivity.kt` |
| phones, files, checksums, keys, radio replies | `assets/builder/`, written from qembian's own tables by `python3 tools/symemu/pack.py --app-assets android-hosted/app/src/main/assets/builder` |
| tests | `FirmwareBuilderTest.kt`, `tests/symemu_builder_test.py`; `tests/symemu_builder_fixtures.py` makes the test files |

A `.symphone` file is a ZIP: `phone.json` first (phone, screen, keys, QEMU's machine, and size and SHA-256 of each file), then the
files. The app takes only a short list of QEMU options from it, so a package cannot make the emulator open other files. Packages
hold firmware: keep them to yourself.
