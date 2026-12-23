#!/usr/bin/env bash
# SymEmu's QEMU engine: one QEMU 11.1.3 with both of qembian's board families, the Syborg board (Symbian^3, S60 3rd
# and 5th Edition, UIQ 3) and the EKA1 boards (S60 1st and 2nd Edition, S80, S90, UIQ 2).
#   scripts/build-qemu-symemu.sh tree      the patched source tree only (build/symemu/qemu-src)
#   scripts/build-qemu-symemu.sh android   build/symemu/jniLibs/arm64-v8a/libsymemu-qemu.so (arm64 only: QEMU 11 has
#                                          no 32-bit hosts). Needs the NDK (ANDROID_NDK) and the hosted app's
#                                          dependencies (tools/hosted/android/gl_deps.sh)
#   scripts/build-qemu-symemu.sh host      build/symemu/host/qemu-system-arm for this PC, the same boards without
#                                          sound and GL: for tests
# The upstream builds stay as they are (build-qemu-modern.sh, build-qemu-ngage.sh, android/native/build.sh); this
# one applies both patch sets to one tree. One ngage patch meets a qemu-modern patch in the same function: its rebased
# copy is android/native/patches/ngage/.
#   QEMU_SRC=DIR   a QEMU 11.1.3 source tree to copy instead of downloads/qemu-11.1.3.tar.xz (with subprojects/dtc and
#                  subprojects/keycodemapdb in place, as the release tarball has them)
#   LTO=1          link-time optimisation (a few percent faster, needs about 6 GB of RAM)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; cd "$ROOT"
STEP="${1:-android}"; VER=11.1.3
B="$ROOT/build/symemu"; mkdir -p "$B/logs"
SRC="$B/qemu-src"; [ "$STEP" = host ] && SRC="$B/qemu-src-host"      # the two builds name other board files
JOBS="${JOBS:-$(nproc)}"
PKGCONF="${PKG_CONFIG:-$(command -v pkg-config || command -v pkgconf || true)}"; unset PKG_CONFIG   # QEMU's configure would use it for the target too

tree() {
    if [ ! -f "$SRC/.symemu" ]; then
        rm -rf "$SRC"; mkdir -p "$SRC"
        if [ -n "${QEMU_SRC:-}" ]; then cp -a "$QEMU_SRC/." "$SRC/"
        else
            [ -f "downloads/qemu-$VER.tar.xz" ] || scripts/fetch.sh
            tar -C "$SRC" --strip-components=1 -xJf "downloads/qemu-$VER.tar.xz"
        fi
        : > "$SRC/.symemu"
    fi
    local p f
    for p in patches/qemu-modern/*.patch patches/qemu-ngage/*.patch android/native/patches/*.patch; do
        f="android/native/patches/ngage/$(basename "$p")"
        case "$p" in patches/qemu-ngage/*) [ -f "$f" ] && p="$f" ;; esac
        grep -qxF "$p" "$SRC/.symemu" && continue
        echo ">> $p"; patch -s -d "$SRC" -p1 --forward < "$p"; echo "$p" >> "$SRC/.symemu"
    done
    cp -u src/qemu-syborg/hw/arm/syborg*.{c,h,inc} src/syvg/syvg.h src/syvg/vg2_fn.h src/qemu-ngage/hw/arm/*.[ch] "$SRC/hw/arm/"
    cp -u src/qemu-syborg/ui/avrec.c "$SRC/ui/"
    cp -u android/native/symemu_android.c "$SRC/hw/arm/"
    cp -u android/native/aaudio.c "$SRC/audio/"
    grep -q 'config SYBORG' "$SRC/hw/arm/Kconfig" || cat >> "$SRC/hw/arm/Kconfig" <<'K'

config SYBORG
    bool
    default y
    depends on TCG && ARM
    select PTIMER

config NGAGE
    bool
    default y
    depends on TCG && ARM
    select PFLASH_CFI01
    select OMAP
K
}

# the boards' line in hw/arm/meson.build: EXTRA = more source files, ARGS = meson declare_dependency arguments
boards() {
    local syb nga
    syb=$( (cd src/qemu-syborg/hw/arm && ls syborg*.c; for x in $EXTRA; do echo "$x"; done) | sed "s/.*/'&'/" | paste -sd, -)
    nga=$( (cd src/qemu-ngage/hw/arm && ls ./*.c) | sed "s#^\./##;s/.*/'&'/" | paste -sd, -)
    cp "$SRC/hw/arm/meson.build" "$B/meson.build.new"
    sed -i "/CONFIG_SYBORG/d;/CONFIG_NGAGE/d" "$B/meson.build.new"
    sed -i "1a arm_common_ss.add(when: 'CONFIG_SYBORG', if_true: [files($syb), declare_dependency($ARGS)])\narm_common_ss.add(when: 'CONFIG_NGAGE', if_true: files($nga))" "$B/meson.build.new"
    cmp -s "$B/meson.build.new" "$SRC/hw/arm/meson.build" || cp "$B/meson.build.new" "$SRC/hw/arm/meson.build"
}

# what a phone emulator does not use
OFF="--disable-docs --disable-tools --disable-guest-agent --disable-werror --disable-sdl --disable-gtk --disable-vnc
 --disable-spice --disable-curses --disable-opengl --disable-kvm --disable-xen --disable-linux-aio
 --disable-linux-io-uring --disable-libusb --disable-usb-redir --disable-curl --disable-libssh --disable-gnutls
 --disable-nettle --disable-gcrypt --disable-libudev --disable-seccomp --disable-slirp --disable-vhost-user
 --disable-vhost-net --disable-cap-ng --disable-attr --disable-numa --disable-pipewire --disable-alsa --disable-pa
 --disable-oss --disable-jack --disable-sndio --disable-plugins --disable-selinux --disable-libdw --disable-png
 --disable-zstd --disable-bzip2 --disable-lzo --disable-snappy --disable-fuse --disable-libpmem --disable-rbd
 --disable-libiscsi --disable-libnfs --disable-vde --disable-netmap --disable-l2tpv3 --disable-tpm --disable-u2f
 --disable-smartcard --disable-virtfs --disable-qcow1 --disable-vdi --disable-vvfat --disable-dmg
 --disable-parallels --disable-bochs --disable-cloop --disable-qed --disable-vpc --disable-vhdx
 --disable-pixman --disable-dbus-display --enable-fdt=internal"

android() {
    local NDK="${ANDROID_NDK:-$HOME/Android/Sdk/ndk/28.2.13676358}" API=29
    local TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64" D="$ROOT/build/android-hosted/deps/arm64-v8a" T="$B/tc" BLD="$B/android"
    [ -x "$TC/bin/aarch64-linux-android$API-clang" ] || { echo "no NDK at $NDK (set ANDROID_NDK)"; exit 1; }
    for f in prefix/lib/libglib-2.0.a syvg/libsyvg.a include/epoxy/gl.h; do
        [ -f "$D/$f" ] || { echo "no $D/$f: run tools/hosted/android/gl_deps.sh"; exit 1; }
    done
    tree
    mkdir -p "$T" "$BLD"
    # the names QEMU's configure derives from --cross-prefix
    printf '#!/bin/sh\nexec "%s" "$@"\n' "$TC/bin/aarch64-linux-android$API-clang" > "$T/aarch64-linux-android-cc"
    printf '#!/bin/sh\nexec "%s" "$@"\n' "$TC/bin/aarch64-linux-android$API-clang++" > "$T/aarch64-linux-android-c++"
    for t in ar nm ranlib strip objcopy readelf; do
        printf '#!/bin/sh\nexec "%s" "$@"\n' "$TC/bin/llvm-$t" > "$T/aarch64-linux-android-$t"
    done
    printf '#!/bin/sh\nexec env PKG_CONFIG_LIBDIR="%s" PKG_CONFIG_PATH= "%s" "$@"\n' "$D/prefix/lib/pkgconfig" "$PKGCONF" > "$T/aarch64-linux-android-pkg-config"
    chmod +x "$T"/*
    EXTRA=symemu_android.c
    ARGS="compile_args: ['-DSYBORG_NO_FFMPEG', '-I$D/include'], link_args: ['$D/syvg/libsyvg.a', '-lc++_static', '-lc++abi', '-lEGL', '-lGLESv1_CM', '-lGLESv3', '-landroid', '-llog', '-laaudio']"
    boards
    # baseline ARMv8.0, atomics chosen at run time (outline atomics): Android 10 phones with Cortex-A53/A73 cores
    # have no LSE. (upstream's -march=armv8.2-a build stops on them with SIGILL)
    local LTOF=--disable-lto; [ "${LTO:-0}" = 1 ] && LTOF=--enable-lto
    if [ ! -f "$BLD/build.ninja" ]; then
        # shellcheck disable=SC2086
        (cd "$BLD" && PATH="$T:$PATH" "$SRC/configure" --cross-prefix=aarch64-linux-android- \
            --cc=aarch64-linux-android-cc --cxx=aarch64-linux-android-c++ --host-cc=cc \
            "--extra-cflags=-fPIC -moutline-atomics -include $ROOT/android/native/include/android_compat.h" \
            "--extra-cxxflags=-fPIC -moutline-atomics" --disable-pie $LTOF --target-list=arm-softmmu $OFF \
            > "$B/logs/android-configure.log" 2>&1) || { tail -40 "$B/logs/android-configure.log"; exit 1; }
    fi
    (cd "$BLD" && PATH="$T:$PATH" ninja -k 0 -j "$JOBS" -d keeprsp qemu-system-arm > "$B/logs/android-build.log" 2>&1) ||
        { grep -E 'error|FAILED' "$B/logs/android-build.log" | head -40; exit 1; }
    # the same link as the executable, as a shared library without system/main.c (android/native/symemu_android.c
    # starts it), so the app can load it
    local CMD; CMD=$(cd "$BLD" && ninja -t commands qemu-system-arm | tail -1)
    if [ -f "$BLD/qemu-system-arm.rsp" ]; then
        sed -e 's#qemu-system-arm.p/system_main.c.o##g' -e 's#\(^\| \)-pie\( \|$\)# #g' "$BLD/qemu-system-arm.rsp" > "$BLD/engine.rsp"
        CMD=$(echo "$CMD" | sed -e 's#@qemu-system-arm.rsp#@engine.rsp#')
    fi
    CMD=$(echo "$CMD" | sed -e 's#qemu-system-arm.p/system_main.c.o##g' -e 's#\(^\| \)-pie\( \|$\)# #g')
    echo "$CMD" > "$BLD/engine.cmd"
    sed -i -e 's#-o qemu-system-arm\( \|$\)#-shared -Wl,-soname,libsymemu-qemu.so -o libsymemu-qemu.so #' "$BLD/engine.cmd"
    [ -f "$BLD/engine.rsp" ] && sed -i -e 's#-o qemu-system-arm\( \|$\)#-shared -Wl,-soname,libsymemu-qemu.so -o libsymemu-qemu.so #' "$BLD/engine.rsp"
    # only the JNI functions are visible: nothing of glib or QEMU meets another library's symbols
    printf '{ global: Java_*; local: *; };\n' > "$BLD/engine.map"
    (cd "$BLD" && PATH="$T:$PATH" sh -c "$(cat engine.cmd) -Wl,--version-script=engine.map -Wl,--no-undefined-version -Wl,-z,max-page-size=16384" ) > "$B/logs/android-link.log" 2>&1 ||
        { tail -20 "$B/logs/android-link.log"; exit 1; }
    mkdir -p "$B/jniLibs/arm64-v8a"
    "$TC/bin/llvm-strip" --strip-unneeded -o "$B/jniLibs/arm64-v8a/libsymemu-qemu.so" "$BLD/libsymemu-qemu.so"
    ls -l "$B/jniLibs/arm64-v8a/libsymemu-qemu.so"
}

host() {
    local BLD="$B/host"; mkdir -p "$BLD"
    tree
    # no GL here: syborg-gl.c compiles against the NDK's GLES headers and its GL calls stay unresolved, so run it with
    # -global syborg-gl.backend=off; every other device is the real one
    local INC="${ANDROID_NDK:-$HOME/Android/Sdk/ndk/28.2.13676358}/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include"
    python3 android/native/gen_epoxy_shim.py "$INC" "$B/host-include" src/qemu-syborg/hw/arm/syborg*.[ch] src/syvg/*.cpp src/syvg/*.h
    for d in EGL GLES GLES2 GLES3 KHR; do ln -sfn "$INC/$d" "$B/host-include/$d"; done
    EXTRA=""
    ARGS="compile_args: ['-DSYBORG_NO_FFMPEG', '-DWL_EGL_PLATFORM', '-I$B/host-include'], link_args: ['$ROOT/build/syvg/libsyvg.a', '-lstdc++', '-Wl,--unresolved-symbols=ignore-all']"
    scripts/build-syvg.sh > "$B/logs/syvg-host.log" 2>&1 || { tail -20 "$B/logs/syvg-host.log"; exit 1; }
    boards
    if [ ! -f "$BLD/build.ninja" ]; then
        # shellcheck disable=SC2086
        (cd "$BLD" && "$SRC/configure" --target-list="${TARGETS:-arm-softmmu}" $OFF > "$B/logs/host-configure.log" 2>&1) ||
            { tail -40 "$B/logs/host-configure.log"; exit 1; }
    fi
    (cd "$BLD" && ninja -k 0 -j "$JOBS" > "$B/logs/host-build.log" 2>&1) || { grep -E 'error|FAILED' "$B/logs/host-build.log" | head -40; exit 1; }
    ls -l "$BLD/qemu-system-arm"
}

case "$STEP" in
tree) tree ;;
android) android ;;
host) host ;;
*) sed -n 2,20p "$0"; exit 1 ;;
esac
