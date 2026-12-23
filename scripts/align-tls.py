#!/usr/bin/env python3
"""Raise the PT_TLS alignment of a static Android executable to 64 bytes.

Bionic refuses to map an executable whose TLS segment is underaligned:

    executable's TLS segment is underaligned: alignment is 8,
    needs to be at least 64 for ARM64 Bionic

lld sets the header to the alignment of the widest thread-local object it
linked, and the runtime's TLS block is a single word, so the header comes out at
8. The block itself does not change here: only its base alignment becomes
stricter, which is always safe and is what bionic asks for.

    scripts/align-tls.py android/app/src/main/jniLibs/arm64-v8a/libexcode_core.so
"""
import struct
import sys

PT_TLS = 7
P_ALIGN_OFFSET = 48
ALIGNMENT = 64


def align(path, want=ALIGNMENT, check_only=False):
    data = bytearray(open(path, "rb").read())
    if data[:4] != b"\x7fELF" or data[4] != 2 or data[5] != 1:
        raise SystemExit(f"{path}: not a little-endian ELF64 file")
    phoff = struct.unpack_from("<Q", data, 0x20)[0]
    phentsize = struct.unpack_from("<H", data, 0x36)[0]
    phnum = struct.unpack_from("<H", data, 0x38)[0]
    raised = 0
    tls_seen = False
    underaligned = []
    for index in range(phnum):
        header = phoff + index * phentsize
        if struct.unpack_from("<I", data, header)[0] != PT_TLS:
            continue
        tls_seen = True
        current = struct.unpack_from("<Q", data, header + P_ALIGN_OFFSET)[0]
        if current < want:
            underaligned.append(current)
            struct.pack_into("<Q", data, header + P_ALIGN_OFFSET, want)
            raised += 1
    if check_only:
        if underaligned:
            print(f"tls: underaligned TLS segment {underaligned} in {path}")
            return len(underaligned)
        print(f"tls: {path} meets the {want}-byte alignment")
        return 0
    if not tls_seen:
        print(f"tls: {path} carries no TLS segment")
        return 0
    if raised:
        open(path, "wb").write(data)
    print(f"tls: alignment {want} on {path}")
    return raised


if __name__ == "__main__":
    arguments = [value for value in sys.argv[1:] if value != "--check"]
    if len(arguments) != 1:
        raise SystemExit(__doc__)
    raised = align(arguments[0], check_only="--check" in sys.argv)
    if "--check" in sys.argv:
        raise SystemExit(1 if raised else 0)
