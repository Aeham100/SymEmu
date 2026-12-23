#!/usr/bin/env bash
# ARM graphics DLLs for the native hosted 808 using the PDK headers and ARM EABI GCC.
set -euo pipefail
cd "$(dirname "$0")/.."
root=$PWD
out=$root/build/hosted/x64
sdk=$out/pdk/epoc32
mkdir -p "$out" cache/pdk4.0a
if [[ -x $out/toolchain/usr/bin/arm-none-eabi-gcc ]]; then
  export PATH="$out/toolchain/usr/bin:$PATH"
fi
command -v arm-none-eabi-g++ >/dev/null || { echo 'Need gcc-arm-none-eabi and binutils-arm-none-eabi' >&2; exit 1; }
if [[ ! -f $sdk/release/armv5/urel/usrt4_0.lib || ! -f $sdk/release/armv5/lib/euser.dso ]]; then
  for part in lib urel; do
    archive=binaries_armv5_$part.7z.zip
    [[ -f cache/pdk4.0a/$archive ]] || unzip -jn downloads/PDK_4_0a.zip "*/$archive" -d cache/pdk4.0a
    7z x -y -bd -o"$out/pdk" "cache/pdk4.0a/$archive" 'epoc32/release/armv5/lib/*.dso' \
      epoc32/release/armv5/urel/{edll,usrt4_0}.lib
  done
fi
if [[ ! -d $sdk/include ]]; then
  cp -as "$root/build/epocroot/epoc32/include" "$sdk/"
fi
for name in EGL VG KHR GLES GLES2; do ln -sfn "$name" "$sdk/include/${name,,}"; done
ln -sfn Symbian_OS.hrh "$sdk/include/variant/symbian_os.hrh"

# Same converter revision and patches as the modern container, built locally.
if [[ ! -x $out/elf2e32 ]]; then
  rev=6a1d311f54098d2e41e43c2117bfbfe08ba00f11
  [[ -d external/elf2e32_next ]] || git clone https://github.com/fedor4ever/elf2e32_next.git external/elf2e32_next
  mkdir -p "$out/converter"
  git -C external/elf2e32_next archive "$rev" | tar -x -C "$out/converter"
  (
    cd "$out/converter"
    for p in "$root"/patches/elf2e32_next/*.patch; do patch -s -p1 < "$p"; done
    mkdir -p obj
    find lib src \( -name '*.c' -o -name '*.cpp' \) -print0 | xargs -0 -P4 -n1 bash -c '
      case "$0" in *.c) cc=(cc);; *) cc=(c++ -std=c++14 -include cstdint -fpermissive -w);; esac
      "${cc[@]}" -O1 -Iinclude -Isrc -Ilib/elf -Ilib/e32 -Ilib/getopt -c "$0" -o "obj/${0//\//_}.o"'
    c++ -o "$out/elf2e32" obj/*.o
  )
fi
S3SDK="$sdk" ELF2E32="$out/elf2e32" KHR_PREFIX=arm-none-eabi bash src/khr/build.sh --device nokia-808-rm807
