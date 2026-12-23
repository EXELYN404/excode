#!/usr/bin/env python3
"""Serve the wasm build of the Compose screens.

The preview compiles `android/app/src/main/java/com/exelyn/excode/ui/` for the
browser through the `preview` Gradle module. It is the app's own composables, not
a second implementation, so it shows the interface as it ships and accepts real
input. Renders for a recorded approval still come from `ScreenShots.kt`.

    python3 scripts/preview-web.py --build --port 12001
"""

import argparse
import functools
import http.server
import pathlib
import shutil
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DIST = ROOT / "preview/build/dist/wasmJs/productionExecutable"

MIME = {
    ".wasm": "application/wasm",
    ".js": "text/javascript",
    ".mjs": "text/javascript",
    ".ttf": "font/ttf",
    ".otf": "font/otf",
    ".woff": "font/woff",
    ".woff2": "font/woff2",
    ".png": "image/png",
    ".json": "application/json",
}


class Handler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, **MIME}

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, fmt, *args):
        sys.stderr.write("%s\n" % (fmt % args))


def build() -> None:
    gradle = shutil.which("gradle")
    if gradle is None:
        sys.exit("gradle is not on PATH")
    subprocess.run([gradle, "wasmJsBrowserDistribution"], cwd=ROOT / "preview", check=True)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--build", action="store_true", help="run the wasm distribution task first")
    parser.add_argument("--port", type=int, default=12001)
    args = parser.parse_args()

    if args.build or not DIST.is_dir():
        build()
    if not (DIST / "index.html").is_file():
        sys.exit("no distribution at %s" % DIST)

    server = http.server.ThreadingHTTPServer(
        ("0.0.0.0", args.port), functools.partial(Handler, directory=str(DIST))
    )
    print("serving %s on http://0.0.0.0:%d" % (DIST, args.port), flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
