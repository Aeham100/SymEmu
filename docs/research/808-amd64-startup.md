# Hosted 808 on AMD64 Linux, 2026-12-19

The [phone launcher](../../tools/sydb/amd64.py) starts kn_efile and glserver as
userspace processes on the host Linux kernel. The former packages the x86-64
loader and translator with the x32 build of the Symbian EKA2 kernel. ARM user
code still needs dynamic translation. No QEMU, Linux guest, VM or second Linux
boot is involved. See the [native build notes](../../src/hosted/xlat/x64/README.md).

## Black screen after the dots

The existing build/hosted/x64/phone.log reached startup phase 2 and then
reported signal 11 in mmfaudioserverstart.exe::!AudioProcessingEngine,
PC 804c2138 in EUser, destination 4a990000. The same log identifies 4a990000
as the base of the 1 MiB MdaifDriver DSP window. This happened even though
the hosted sound device is a silent sink. Belle still plays the startup tone.

The [driver](../../src/standins/aamdaifdriver/aamdaifdriver.cpp) uses a physical
commit backed by board memory. The Linux mapping succeeded but the page
state tracked by lxwin32.cpp still said reserved. The [AMD64 dispatcher](../../src/hosted/nucleus/x64/nu_x64.c)
checks guest rights before each access. The first store was refused. The
earlier test verified only that kernel pointers to the two aliases saw the
same data.

[Physical commit and decommit](../../src/hosted/memmodel/linux/mchunk.cpp)
now update the [virtual memory page state](../../src/hosted/memmodel/linux/lxwin32.cpp)
on successful remap, including rollback of a partially mapped page list.
The kn_efile physical commit test also checks the guest-visible bounds and
loss of access on decommit. The translator's access checks are unchanged.

## Validation and speed

The first post-fix probe used the initialized unnamed AMD64 drive images with
private writes, Intel UHD 620, and the existing hybrid image. Sampling the
composed frame twice a second showed the hands animation at 188–190 s, the
phase 3 property around 201 s and a language picker around 216.5 s. This is
the setup UI of the AMD64 drives, separate from the initialized QEMU phone.

At 180 seconds the runner reported 760 million dispatcher passes, 2.97 million
translations and 2.00 million evictions. It rechecks guest code on hits, uses
a separate block cache per thread, and changes page permissions twice on
each emission. The aggregate translation clock spans thread preemptions.
A reported maximum of several seconds is insufficient evidence that a single
translation needed that much CPU time. To attribute costs, measure thread
CPU inside the translation path and separate lifting, emission, permission
changes and dispatch. A shared cache for immutable ROM blocks is worth
testing if repeated translations dominate. Retain guest permission checks
and account for thread lifetime, executable memory and concurrent eviction.

The final interactive run on the rebuilt image reached phase 2 at 191.4 s,
opened the 48 kHz audio stream at 192.4 s, reached phase 3 at 205.4 s and
showed the language picker at 220.9 s. Confirming the preselected language
brought up the Home screen around 240.5 s. A tap opened the app menu.
Those writes were private to the run. The saved drives will still prompt.
The early part overlapped another test, so use these as milestones only.
Local screenshots are in build/lap-profile/verify/{home,menu}.png.

A longer probe also exposed two issues in unrelated checks. Stream
/proc/self/maps through complete line prefixes to reach the kernel heap
even after 64 KiB of mappings. Require DLL membership as well as ownership
of the active writable static data window in HostedWsdLive. Both checks and
the physical-page checks passed in the rebuilt 93-second probe. One of 68
checks failed, the [known local-window fragmentation test](../hosted-eka2/arm64/hacks.md#L133).
It passed in the first 305-second probe. The allocation policy was unchanged.
