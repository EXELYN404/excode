#!/usr/bin/env bash
# Builds the Excode core engine with the Lyn toolchain and cross-compiles the
# AArch64 Android artifact that ships in jniLibs/arm64-v8a/libexcode_core.so.
#
# Requirements:
#   lyn  1.3.0 or newer on PATH (https://github.com/Exelyn-Research/lyn-lang)
#   ANDROID_NDK_HOME  points at an NDK with the linux-x86_64 LLVM toolchain
#
# Stages that cannot run yet are reported, not faked: the engine is being ported
# module by module to the current Lyn dialect.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
engine="$root/core/lyn"
out="$root/android/app/src/main/jniLibs/arm64-v8a"
abi="aarch64-linux-android26"

command -v lyn >/dev/null || { echo "lyn toolchain not found on PATH" >&2; exit 1; }
lyn version

# 1. Every module that has been ported must verify on its own.
shopt -s nullglob
modules=("$engine"/src/*.lyn)
fail=0
for m in "${modules[@]}"; do
  if ! lyn verify "$m" >/tmp/lyn-verify.out 2>&1; then
    echo "verify failed: $m" >&2
    cat /tmp/lyn-verify.out >&2
    fail=1
  fi
done
[ "$fail" -eq 0 ] || exit 2
echo "verified ${#modules[@]} module file(s)"

# 2. Tests live beside the modules so imports resolve in one compilation unit.
tests=("$engine"/src/*_test.lyn)
for t in "${tests[@]}"; do
  lyn test "$t"
done

# 3. The shipping artifact needs a complete engine entry point.
if ! lyn verify "$engine/src/main.lyn" >/tmp/lyn-main.out 2>&1; then
  echo "engine entry point not ported yet; no Android artifact produced" >&2
  tail -5 /tmp/lyn-main.out >&2
  exit 3
fi

ndk="${ANDROID_NDK_HOME:-/opt/android-sdk/ndk/27.2.12479018}"
cc="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/$abi-clang"
runtime="$(lyn doctor | awk -F': ' '/runtime/{print $2}')"
[ -x "$cc" ] || { echo "NDK clang not found: $cc" >&2; exit 4; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

lyn build "$engine/src/main.lyn" --release --emit-c "$work/core.c"
mkdir -p "$out"
# Static PIE: no NEEDED entries and no interpreter, so Android can exec it from
# nativeLibraryDir while the lib*.so name keeps it in the packaged ABI set.
"$cc" -O2 -static -I"$runtime" -o "$out/libexcode_core.so" \
  "$work/core.c" "$runtime"/rt_*.c

"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-all "$out/libexcode_core.so"
ls -l "$out/libexcode_core.so"
