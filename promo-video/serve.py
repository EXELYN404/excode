#!/usr/bin/env python3
"""Dev preview server: static files, no caching, range requests, save-as links."""
import functools
import http.server
import os
import re
import socketserver
import sys
from urllib.parse import parse_qs, urlparse

RANGE_RE = re.compile(r"bytes=(\d*)-(\d*)")


class Handler(http.server.SimpleHTTPRequestHandler):
    _range_left = None

    def end_headers(self):
        self.send_header("Cache-Control", "no-store, must-revalidate")
        self.send_header("Pragma", "no-cache")
        self.send_header("Expires", "0")
        self.send_header("Accept-Ranges", "bytes")
        super().end_headers()

    def log_message(self, fmt, *args):
        pass

    def send_head(self):
        parsed = urlparse(self.path)
        query = parse_qs(parsed.query)
        self.path = parsed.path or "/"
        path = self.translate_path(self.path)

        if os.path.isdir(path) or not os.path.isfile(path):
            return super().send_head()

        size = os.path.getsize(path)
        start, end = 0, size - 1
        partial = False

        match = RANGE_RE.match(self.headers.get("Range") or "")
        if match:
            first, last = match.groups()
            if first:
                start = int(first)
                end = int(last) if last else size - 1
            elif last:
                start = max(0, size - int(last))
            end = min(end, size - 1)
            if start > end or start >= size:
                self.send_response(416)
                self.send_header("Content-Range", f"bytes */{size}")
                self.send_header("Content-Length", "0")
                self.end_headers()
                return None
            partial = True

        self.send_response(206 if partial else 200)
        self.send_header("Content-Type", self.guess_type(path))
        self.send_header("Content-Length", str(end - start + 1))
        if partial:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        if "download" in query:
            name = os.path.basename(path)
            self.send_header("Content-Disposition", f'attachment; filename="{name}"')
        self.end_headers()

        handle = open(path, "rb")
        handle.seek(start)
        self._range_left = end - start + 1
        return handle

    def copyfile(self, source, outputfile):
        left = self._range_left
        if left is None:
            return super().copyfile(source, outputfile)
        while left > 0:
            chunk = source.read(min(65536, left))
            if not chunk:
                break
            outputfile.write(chunk)
            left -= len(chunk)


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 12001
    root = os.path.dirname(os.path.abspath(__file__))
    handler = functools.partial(Handler, directory=root)
    socketserver.TCPServer.allow_reuse_address = True
    with socketserver.ThreadingTCPServer(("0.0.0.0", port), handler) as httpd:
        print(f"promo preview on http://0.0.0.0:{port}")
        httpd.serve_forever()


if __name__ == "__main__":
    main()
