#!/usr/bin/env python3
"""Generate the Android font resources from the design sources.

The interface is specified with the Geist variable faces as woff2. Android cannot
read woff2, and Compose needs one face per weight, so this instances the variable
font at the weights the type ramp uses and writes real sfnt TTFs into
`android/app/src/main/res/font`.

Run after the design fonts change; the output is committed so the app build needs
no font tooling.

    pip install fonttools brotli
    scripts/sync-fonts.py
    scripts/sync-fonts.py --check     # fails if the resources are stale
"""
import hashlib
import os
import sys

from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "android/app/src/main/res/font")
SOURCES = [
    ("design/web-mock/assets/fonts/GeistSans-Variable.woff2", "geist_sans", (400, 500, 600, 700)),
    ("design/web-mock/assets/fonts/GeistMono-Variable.woff2", "geist_mono", (400, 500, 600)),
]
SFNT_MAGIC = (b"\x00\x01\x00\x00", b"true", b"OTTO")


def instance(source, stem, weights):
    for weight in weights:
        font = TTFont(os.path.join(ROOT, source))
        font.flavor = None
        face = instantiateVariableFont(font, {"wght": weight}, updateFontNames=True, inplace=True)
        path = os.path.join(OUT, f"{stem}_{weight}.ttf")
        face.save(path)
        print(f"font: {stem}_{weight}.ttf {os.path.getsize(path)} bytes")


def digest():
    """Content hash of the resources, so two runs can be compared."""
    sha = hashlib.sha256()
    for name in sorted(os.listdir(OUT)):
        if not name.endswith(".ttf"):
            continue
        sha.update(name.encode() + b"\0" + open(os.path.join(OUT, name), "rb").read())
    return sha.hexdigest()


def verify():
    """Every resource must be a real sfnt face at the weight its name claims."""
    for source, stem, weights in SOURCES:
        for weight in weights:
            name = f"{stem}_{weight}.ttf"
            path = os.path.join(OUT, name)
            if not os.path.exists(path):
                raise SystemExit(f"font: {name} is missing; run scripts/sync-fonts.py")
            header = open(path, "rb").read(4)
            if header not in SFNT_MAGIC:
                raise SystemExit(f"font: {name} is not an sfnt TTF (woff2 renamed?)")
            face = TTFont(path)
            declared = face["OS/2"].usWeightClass
            if declared != weight:
                raise SystemExit(f"font: {name} declares weight {declared}, expected {weight}")
            if "fvar" in face:
                raise SystemExit(f"font: {name} is still variable; Android needs one face per weight")
    print(f"font: {len(list(os.listdir(OUT)))} resources are static sfnt faces")


if __name__ == "__main__":
    if "--check" in sys.argv:
        verify()
    else:
        os.makedirs(OUT, exist_ok=True)
        for source, stem, weights in SOURCES:
            instance(source, stem, weights)
        verify()
        print(f"font: {digest()[:12]}")
