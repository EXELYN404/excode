#!/usr/bin/env python3
"""Re-checks every pinned model digest in the engine catalogue against upstream.

`core/lyn/src/models.lyn` compiles the repository, file name, byte size and
SHA-256 of each weight file into the engine. This script reads those values and
asks the publisher for the same file, so a stale or mistyped digest is caught
before a release rather than at install time on a phone.

Usage: python3 scripts/verify_models.py [--revision main]
Exit code is non-zero when a digest or size does not match.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOGUE = ROOT / "core" / "lyn" / "src" / "models.lyn"

MODEL = re.compile(r'id:\s*"([^"]+)".*?repo:\s*"([^"]+)"', re.S)
VARIANT = re.compile(
    r'quant:\s*"([^"]+)"\s*,\s*file:\s*"([^"]+)"\s*,\s*size:\s*([\d_]+)\s*,\s*sha256:\s*"([0-9a-f]{64})"',
    re.S,
)


def parse_catalogue() -> list[dict]:
    text = CATALOGUE.read_text()
    entries: list[dict] = []
    for block in text.split("models.push(Model {")[1:]:
        header = MODEL.search(block)
        if not header:
            continue
        model_id, repo = header.group(1), header.group(2)
        for quant, name, size, digest in VARIANT.findall(block):
            entries.append(
                {
                    "id": model_id,
                    "repo": repo,
                    "quant": quant,
                    "file": name,
                    "size": int(size.replace("_", "")),
                    "sha256": digest,
                }
            )
    return entries


def remote(url: str) -> tuple[str | None, int | None]:
    out = subprocess.run(["curl", "-sIL", "-m", "30", url], capture_output=True, text=True).stdout
    headers: dict[str, str] = {}
    for line in out.splitlines():
        if ":" in line:
            name, value = line.split(":", 1)
            headers[name.strip().lower()] = value.strip()
    digest = headers.get("x-linked-etag", "").strip('"').removeprefix("sha256:") or None
    size = headers.get("x-linked-size") or headers.get("content-length")
    return digest, int(size) if size and size.isdigit() else None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--revision", default="main")
    args = parser.parse_args()

    entries = parse_catalogue()
    if not entries:
        print("no pinned variants found; is the catalogue format still the same?")
        return 1

    failures = 0
    for entry in entries:
        url = f"https://huggingface.co/{entry['repo']}/resolve/{args.revision}/{entry['file']}"
        digest, size = remote(url)
        problems = []
        if digest is None:
            problems.append("no digest published")
        elif digest != entry["sha256"]:
            problems.append(f"digest {digest}")
        if size is not None and size != entry["size"]:
            problems.append(f"size {size}")
        state = "ok" if not problems else "MISMATCH"
        print(f"{state:8} {entry['id']:16} {entry['quant']:8} {entry['file']}")
        for problem in problems:
            print(f"         pinned {entry['sha256']} / {entry['size']}, upstream {problem}")
            failures += 1

    print(f"{len(entries)} variants checked, {failures} problem(s)")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
