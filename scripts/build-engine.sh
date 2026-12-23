#!/usr/bin/env bash
# Builds the Lyn core engine: verify, test, host smoke run, then the AArch64
# Android artifact that ships as jniLibs/arm64-v8a/libexcode_core.so.
#
#   scripts/build-engine.sh          full pipeline, needs an Android NDK
#   scripts/build-engine.sh host     toolchain + tests + smoke run only
#
# The toolchain is pinned by version and verified against the checksum that the
# Lyn release publishes next to the archive, so a changed download cannot slip
# into a release build.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
engine="$root/core/lyn"
mode="${1:-full}"
lyn_version="${LYN_VERSION:-1.3.0}"
abi="aarch64-linux-android26"

lyn_bin() { command -v lyn || true; }

install_toolchain() {
  case "$(uname -s)/$(uname -m)" in
    Linux/x86_64) archive="lyn-linux-x86_64.tar.gz" ;;
    Linux/aarch64 | Linux/arm64) archive="lyn-linux-aarch64.tar.gz" ;;
    Darwin/arm64) archive="lyn-darwin-arm64.tar.gz" ;;
    Darwin/x86_64) archive="lyn-darwin-x86_64.tar.gz" ;;
    *) echo "unsupported host for the Lyn toolchain" >&2; exit 1 ;;
  esac
  base="https://github.com/Exelyn-Research/lyn-lang/releases/download/v${lyn_version}"
  dest="${RUNNER_TEMP:-/tmp}/lyn-toolchain"
  mkdir -p "$dest"
  curl -fsSL "$base/$archive" -o "$dest/$archive"
  curl -fsSL "$base/$archive.sha256" -o "$dest/$archive.sha256"
  expected="$(awk 'NR==1{print $1}' "$dest/$archive.sha256")"
  actual="$(cd "$dest" && sha256sum "$archive" | awk '{print $1}')"
  [ "$expected" = "$actual" ] || { echo "lyn checksum mismatch" >&2; exit 1; }
  tar -xzf "$dest/$archive" -C "$dest"
  export PATH="$dest/lyn-${1:-}/bin:$dest/lyn/bin:$PATH"
  echo "lyn toolchain $lyn_version from $base"
}

if [ -z "$(lyn_bin)" ]; then
  install_toolchain
  # The archive names its directory after the host triple; find the binary.
  export PATH="$(dirname "$(find "${RUNNER_TEMP:-/tmp}/lyn-toolchain" -type f -name lyn -perm -u+x | head -1)"):$PATH"
fi
lyn version

# The engine sources include the transport shim by name; teach the C driver
# where it lives for tests, host builds and the Android cross-compile alike.
export CPATH="$engine/c${CPATH:+:$CPATH}"

shopt -s nullglob
for module in "$engine"/src/*.lyn; do
  lyn verify "$module" >/dev/null
done
echo "verified $(ls "$engine"/src/*.lyn | wc -l) module file(s)"

for test_file in "$engine"/src/*_test.lyn; do
  lyn test "$test_file"
done

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

lyn build "$engine/src/main.lyn" --release --emit-c "$work/core.c"
runtime="$(lyn doctor | awk -F': ' '/runtime/{print $2}')"

cc -O2 -I "$engine/c" -I "$runtime" -o "$work/excode-core" "$work/core.c" "$runtime"/rt_*.c
echo "host engine: $(stat -c%s "$work/excode-core" 2>/dev/null || stat -f%z "$work/excode-core") bytes"
python3 "$root/scripts/engine-smoke.py" "$work/excode-core"

if [ "$mode" = "host" ]; then
  exit 0
fi

ndk="${ANDROID_NDK_HOME:-}"
if [ -z "$ndk" ]; then
  ndk="$(find /opt/android-sdk/ndk /usr/local/lib/android/sdk/ndk -maxdepth 1 -mindepth 1 -type d 2>/dev/null | sort -V | tail -1 || true)"
fi
[ -n "$ndk" ] || { echo "no Android NDK found; set ANDROID_NDK_HOME" >&2; exit 1; }
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
[ -x "$toolchain/$abi-clang" ] || { echo "NDK clang missing under $toolchain" >&2; exit 1; }

out="$root/android/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$out"
# Static PIE: no NEEDED entries and no interpreter, so Android can execute the
# file straight from nativeLibraryDir while the lib*.so name keeps it in the
# packaged ABI set.
"$toolchain/$abi-clang" -O2 -static -I "$engine/c" -I "$runtime" \
  -o "$out/libexcode_core.so" "$work/core.c" "$runtime"/rt_*.c
"$toolchain/llvm-strip" --strip-all "$out/libexcode_core.so"
"$root/scripts/align-tls.py" "$out/libexcode_core.so"

if ! "$toolchain/llvm-readelf" -d "$out/libexcode_core.so" | grep -q NEEDED; then
  echo "elf: static, $(stat -c%s "$out/libexcode_core.so") bytes"
else
  echo "elf: unexpected dynamic dependencies" >&2
  exit 1
fi
