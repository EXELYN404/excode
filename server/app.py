#!/usr/bin/env python3
"""Excode preview server.

Serves the preview UI and backs it with the same capabilities the Android app
exposes locally: a workspace on disk, a real shell over a PTY, and agent
transports that talk to whatever endpoint the user configures.

Standard library only. Every shell starts with a scrubbed environment and a
working directory pinned inside the workspace.
"""

from __future__ import annotations

import argparse
import base64
import atexit
import json
import os
import pty
import re
import select
import shutil
import signal
import sys
import socket
import subprocess
import threading
import time
import urllib.error
import urllib.request
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

sys.path.insert(0, str(Path(__file__).resolve().parent))
import acp  # noqa: E402  (local module next to this file)
import engine  # noqa: E402
import models as local_models  # noqa: E402

PREVIEW_DIR = Path(__file__).resolve().parent.parent / "preview"
WORKSPACE = Path(os.environ.get("EXCODE_WORKSPACE", "/tmp/excode-workspace")).resolve()
SEED_DIR = Path(__file__).resolve().parent.parent
SHELL = os.environ.get("EXCODE_SHELL", "/bin/bash")
LYN_COMPILER = os.environ.get("EXCODE_LYNC", "lync")
SHELL_RC = Path("/tmp/excode-shell-rc")
MAX_READ = 2 * 1024 * 1024


def default_ls_colors() -> str:
    dircolors = shutil.which("dircolors")
    if dircolors:
        try:
            out = subprocess.run(
                [dircolors, "-b", "sh"],
                capture_output=True,
                text=True,
                timeout=4,
            ).stdout
            if "LS_COLORS" in out:
                for line in out.splitlines():
                    if line.startswith("LS_COLORS="):
                        return line.split("=", 1)[1].strip().strip("'\"")
        except (OSError, subprocess.SubprocessError):
            pass
    return "di=01;34:ln=01;36:ex=01;32:*.tar=01;31:*.gz=01;31:*.zip=01;31"


LS_COLORS_DEFAULT = default_ls_colors()


def scrub_env() -> dict:
    keep = {"PATH", "LANG", "TERM"}
    env = {k: v for k, v in os.environ.items() if k in keep}
    env.setdefault("PATH", "/usr/local/bin:/usr/bin:/bin")
    env["HOME"] = str(WORKSPACE)
    env["TERM"] = "xterm-256color"
    env["COLORTERM"] = "truecolor"
    env["CLICOLOR"] = "1"
    env["CLICOLOR_FORCE"] = "1"
    env["LS_COLORS"] = LS_COLORS_DEFAULT
    env["GREP_COLORS"] = "mt=01;32:fn=35:ln=32:se=36"
    env["PAGER"] = "cat"
    env["GIT_PAGER"] = "cat"
    env["SYSTEMD_PAGER"] = "cat"
    env["GIT_CONFIG_COUNT"] = "0"
    env.pop("LANG", None)
    return env


def seed_workspace() -> None:
    if (WORKSPACE / "core").is_dir():
        return
    WORKSPACE.mkdir(parents=True, exist_ok=True)
    core = SEED_DIR / "core"
    if core.is_dir():
        shutil.copytree(core, WORKSPACE / "core", dirs_exist_ok=True)
    readme = SEED_DIR / "README.md"
    if readme.is_file():
        shutil.copy2(readme, WORKSPACE / "README.md")


def safe_path(raw: str) -> Path:
    rel = (raw or "").strip().lstrip("/")
    target = (WORKSPACE / rel).resolve()
    if target != WORKSPACE and WORKSPACE not in target.parents:
        raise ValueError("outside workspace")
    return target


TOOLCHAIN_PROBES = [
    ("coreutils", "ls", ("--version",), "base"),
    ("bash", "bash", ("--version",), "shell"),
    ("ash", "ash", ("--help",), "shell"),
    ("dash", "dash", ("-c", "echo dash"), "shell"),
    ("mksh", "mksh", ("-c", "echo mksh",), "shell"),
    ("busybox", "busybox", ("--help",), "base"),
    ("git", "git", ("--version",), "tool"),
    ("python3", "python3", ("--version",), "tool"),
    ("node", "node", ("--version",), "tool"),
    ("lync", "lync", ("--version",), "lyn"),
]


def probe_binary(path: str, args: tuple[str, ...]) -> str:
    try:
        proc = subprocess.run(
            [path, *args],
            capture_output=True,
            text=True,
            timeout=4,
            env=scrub_env(),
            cwd=str(WORKSPACE),
        )
    except (OSError, subprocess.SubprocessError):
        return ""
    text = (proc.stdout or proc.stderr or "").strip()
    first = text.splitlines()[0].strip() if text else ""
    return first[:72]


def toolchain_report() -> dict:
    packages = []
    for name, binary, args, kind in TOOLCHAIN_PROBES:
        found = shutil.which(binary)
        entry = {"name": name, "kind": kind, "present": bool(found), "path": found or "", "version": "", "size": 0}
        if found:
            entry["version"] = probe_binary(found, args)
            try:
                entry["size"] = Path(found).stat().st_size
            except OSError:
                entry["size"] = 0
        packages.append(entry)
    shells = [{"name": p["name"], "path": p["path"]} for p in packages if p["kind"] == "shell" and p["present"]]
    compiler = next(p for p in packages if p["name"] == "lync")
    coreutils = next(p for p in packages if p["name"] == "coreutils")
    return {
        "userspace": {"shell": Path(SHELL).name, "shells": shells, "coreutils": coreutils, "root": "/"},
        "compiler": {"declared": LYN_COMPILER, "present": compiler["present"], "path": compiler["path"], "version": compiler["version"]},
        "packages": packages,
    }


def has_entries(path: Path) -> bool:
    try:
        for entry in os.scandir(path):
            if not entry.name.startswith("."):
                return True
    except OSError:
        return False
    return False


def build_tree(path: Path, depth: int = 0) -> list:
    """List one directory. depth 0 walks the whole subtree, 1 stops at entries."""
    entries = []
    try:
        children = sorted(path.iterdir(), key=lambda p: (not p.is_dir(), p.name.lower()))
    except OSError:
        return entries
    for child in children:
        if child.name.startswith("."):
            continue
        node = {"name": child.name, "path": str(child.relative_to(WORKSPACE))}
        if child.is_dir():
            node["dir"] = True
            if depth == 1:
                node["hasChildren"] = has_entries(child)
            elif depth != 1:
                node["children"] = build_tree(child, max(depth - 1, 0))
        else:
            try:
                node["size"] = child.stat().st_size
            except OSError:
                node["size"] = 0
        entries.append(node)
    return entries


class Shell:
    def __init__(self) -> None:
        self.lock = threading.Lock()
        self.buffer = ""
        self.alive = True
        self.touched = time.time()
        self.event = threading.Event()
        pid, fd = pty.fork()
        if pid == 0:  # child
            os.chdir(WORKSPACE)
            env = scrub_env()
            name = Path(SHELL).name
            if name == "bash":
                argv = [SHELL, "--noprofile", "--rcfile", str(SHELL_RC), "-i"]
            else:
                env["ENV"] = str(SHELL_RC)
                argv = [SHELL, "-i"]
            os.execvpe(SHELL, argv, env)
        self.pid = pid
        self.fd = fd
        threading.Thread(target=self._pump, daemon=True).start()

    def _pump(self) -> None:
        while self.alive:
            try:
                ready, _, _ = select.select([self.fd], [], [], 0.2)
            except (OSError, ValueError):
                break
            if not ready:
                continue
            try:
                data = os.read(self.fd, 65536)
            except OSError:
                break
            if not data:
                break
            with self.lock:
                self.buffer += data.decode("utf-8", "replace")
                if len(self.buffer) > 400_000:
                    drop = len(self.buffer) - 400_000
                    self.buffer = self.buffer[drop:]
            self.event.set()
        with self.lock:
            self.alive = False
        self.event.set()

    def write(self, data: str) -> None:
        if self.alive:
            os.write(self.fd, data.encode())
            self.touched = time.time()

    def read_since(self, since: int):
        self.touched = time.time()
        with self.lock:
            if since < 0 or since > len(self.buffer):
                since = 0
            return self.buffer[since:], len(self.buffer)

    def wait_since(self, since: int, timeout: float):
        """Hold the request until the shell writes, so echo needs no polling."""
        self.touched = time.time()
        deadline = time.time() + timeout
        while True:
            with self.lock:
                if since < 0 or since > len(self.buffer):
                    since = 0
                if len(self.buffer) > since or not self.alive:
                    return self.buffer[since:], len(self.buffer)
            remaining = deadline - time.time()
            if remaining <= 0:
                return "", since
            self.event.wait(min(remaining, 0.4))
            self.event.clear()

    def resize(self, cols: int, rows: int) -> None:
        import fcntl
        import struct
        import termios

        try:
            fcntl.ioctl(self.fd, termios.TIOCSWINSZ, struct.pack("HHHH", rows, cols, 0, 0))
        except OSError:
            pass

    def close(self) -> None:
        self.alive = False
        self.event.set()
        for action in (lambda: os.kill(self.pid, signal.SIGHUP), lambda: os.close(self.fd)):
            try:
                action()
            except OSError:
                pass


SHELLS = {}
WORKSPACE_LOCK = threading.Lock()
MAX_SHELLS = 6
SHELL_IDLE_SECONDS = 900
SHELL_LOCK = threading.Lock()

ANSI = re.compile(r"\x1b\[[0-9;?]*[a-zA-Z]|\x1b\][^\x07]*\x07|\x1b[()][A-Z0-9]")


def clean(text: str) -> str:
    return ANSI.sub("", text)


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt: str, *args) -> None:
        return

    def send_json(self, payload, status: int = 200) -> None:
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.write_chunk(body)

    def write_chunk(self, body: bytes) -> bool:
        try:
            self.wfile.write(body)
        except (BrokenPipeError, ConnectionResetError):
            self.close_connection = True
            return False
        return True

    def read_json(self) -> dict:
        length = int(self.headers.get("Content-Length") or 0)
        if not length:
            return {}
        try:
            return json.loads(self.rfile.read(length).decode())
        except json.JSONDecodeError:
            return {}

    def serve_static(self, path: str) -> None:
        rel = path.lstrip("/") or "index.html"
        target = (PREVIEW_DIR / rel).resolve()
        if PREVIEW_DIR not in target.parents and target != PREVIEW_DIR:
            self.send_error(403)
            return
        if target.is_dir():
            target = target / "index.html"
        if not target.is_file():
            self.send_error(404)
            return
        body = target.read_bytes()
        ctype = {
            ".html": "text/html; charset=utf-8",
            ".js": "text/javascript; charset=utf-8",
            ".css": "text/css; charset=utf-8",
            ".svg": "image/svg+xml",
            ".png": "image/png",
            ".woff2": "font/woff2",
            ".json": "application/json",
        }.get(target.suffix, "application/octet-stream")
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        route = parsed.path
        query = parse_qs(parsed.query)
        if not route.startswith("/api/"):
            self.serve_static(route)
            return
        try:
            if route == "/api/state":
                self.send_json({
                    "root": str(WORKSPACE),
                    "shell": Path(SHELL).name,
                    "host": socket.gethostname(),
                    "sessions": len(SHELLS),
                })
                return
            if route == "/api/toolchain":
                self.send_json(toolchain_report())
                return
            if route == "/api/tree":
                raw = query.get("path", [""])[0]
                try:
                    depth = max(0, min(int(query.get("depth", ["0"])[0]), 16))
                except ValueError:
                    depth = 0
                try:
                    base = safe_path(raw)
                except ValueError:
                    self.send_json({"error": "outside workspace"}, 400)
                    return
                if base.is_file():
                    self.send_json({"error": "not a directory"}, 400)
                    return
                self.send_json({"root": str(WORKSPACE), "path": raw, "tree": build_tree(base, depth)})
                return
            if route == "/api/file":
                raw = query.get("path", [""])[0]
                target = safe_path(raw)
                if not target.is_file():
                    self.send_json({"error": "not a file"}, 404)
                    return
                if target.stat().st_size > MAX_READ:
                    self.send_json({"error": "file too large"}, 413)
                    return
                self.send_json({"path": raw, "content": target.read_text("utf-8", "replace")})
                return
            if route == "/api/search":
                needle = (query.get("q", [""])[0] or "").strip()
                hits = []
                if needle:
                    for file in WORKSPACE.rglob("*"):
                        if not file.is_file() or any(part.startswith(".") for part in file.parts):
                            continue
                        try:
                            if file.stat().st_size > 512 * 1024:
                                continue
                            for number, line in enumerate(file.read_text("utf-8", "replace").splitlines(), 1):
                                if needle in line:
                                    hits.append({"path": str(file.relative_to(WORKSPACE)), "line": number, "text": line.strip()[:160]})
                                    if len(hits) >= 200:
                                        break
                        except OSError:
                            continue
                        if len(hits) >= 200:
                            break
                self.send_json({"hits": hits})
                return
            if route == "/api/agent/ping":
                self.ping_agent(query)
                return
            if route == "/api/dirs":
                self.list_dirs(query)
                return
            if route == "/api/acp/icon":
                agent_id = (query.get("id", [""])[0] or "").strip()
                svg = acp.icon_svg(agent_id) if agent_id else ""
                if not svg:
                    self.send_json({"error": "no mark for this agent"}, 404)
                    return
                raw = svg.encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "image/svg+xml")
                self.send_header("Cache-Control", "public, max-age=86400")
                self.send_header("Content-Length", str(len(raw)))
                self.end_headers()
                self.wfile.write(raw)
                return
            if route == "/api/acp/registry":
                refresh = (query.get("refresh", ["0"])[0] or "0") not in ("0", "", "false")
                if refresh:
                    acp.load_registry(force=True)
                self.send_json({"platform": acp.platform_tag(), "agents": acp.catalog()})
                return
            if route == "/api/models":
                self.send_json(local_models.status())
                return
            if route == "/api/engine":
                asked = (query.get("provider", [""])[0] or "").strip()
                self.send_json(engine.probe(asked) if asked else engine.describe())
                return
            if route == "/api/acp/events":
                session = acp.MANAGER.active()
                since = int(query.get("since", ["0"])[0] or 0)
                if not session:
                    self.send_json({"events": [], "cursor": 0, "busy": False, "ready": False})
                    return
                with session.cond:
                    events = session.events[since:]
                self.send_json({
                    "events": events,
                    "cursor": len(session.events),
                    "busy": session.busy,
                    "ready": bool(session.session_id),
                    "authMethods": session.auth_methods,
                    "promptCapabilities": session.prompt_caps,
                    "authenticated": session.authenticated,
                })
                return
            if route == "/api/acp/state":
                session = acp.MANAGER.active()
                self.send_json({
                    "platform": acp.platform_tag(),
                    "installed": acp.installed(),
                    "active": bool(session and session.session_id),
                    "agent": session.agent.get("name") if session else None,
                    "agentId": session.agent.get("id") if session else None,
                    "sessionId": session.session_id if session else None,
                    "configOptions": session.config_options if session else [],
                    "seq": len(session.events) if session else 0,
                    "busy": bool(session and session.busy),
                    "authMethods": session.auth_methods if session else [],
                    "promptCapabilities": session.prompt_caps if session else {},
                    "authenticated": bool(session and session.authenticated),
                })
                return
            if route == "/api/agent/models":
                self.list_models(query)
                return
            if route == "/api/agent/which":
                binary = (query.get("binary", [""])[0] or "").strip()
                resolved = shutil.which(binary) if binary else None
                self.send_json({"path": resolved} if resolved else {"error": f"{binary or 'binary'} not on PATH"})
                return
            if route == "/api/shell/output":
                sid = query.get("id", [""])[0]
                since = int(query.get("since", ["0"])[0] or 0)
                shell = SHELLS.get(sid)
                if not shell:
                    self.send_json({"error": "no session", "alive": False, "chunk": "", "cursor": 0}, 404)
                    return
                wait = min(20.0, max(0.0, float(query.get("wait", ["0"])[0] or 0)))
                if wait:
                    chunk, cursor = shell.wait_since(since, wait)
                else:
                    chunk, cursor = shell.read_since(since)
                self.send_json({"chunk": chunk, "cursor": cursor, "alive": shell.alive})
                return
            self.send_json({"error": "unknown route"}, 404)
        except ValueError as exc:
            self.send_json({"error": str(exc)}, 400)
        except Exception as exc:  # noqa: BLE001
            self.send_json({"error": f"{type(exc).__name__}: {exc}"}, 500)

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        route = parsed.path
        payload = self.read_json()
        try:
            if route == "/api/upload":
                name = os.path.basename(payload.get("name") or "file")
                mime = payload.get("mime") or "application/octet-stream"
                raw = payload.get("data") or ""
                if "," in raw and raw.startswith("data:"):
                    raw = raw.split(",", 1)[1]
                try:
                    blob = base64.b64decode(raw, validate=True)
                except Exception:
                    self.send_json({"error": "the file could not be read"}, 400)
                    return
                if len(blob) > 12 * 1024 * 1024:
                    self.send_json({"error": "attachments are limited to 12 MB"}, 413)
                    return
                attach_id = f"{uuid.uuid4().hex}{Path(name).suffix[:16]}"
                acp.ATTACH_DIR.mkdir(parents=True, exist_ok=True)
                target = acp.ATTACH_DIR / attach_id
                target.write_bytes(blob)
                kind = "image" if mime.startswith("image/") else "text"
                self.send_json({
                    "id": attach_id,
                    "name": name,
                    "mime": mime,
                    "kind": kind,
                    "size": len(blob),
                })
                return
            if route == "/api/file":
                target = safe_path(payload.get("path", ""))
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(payload.get("content", ""), "utf-8")
                self.send_json({"ok": True, "path": payload.get("path", "")})
                return
            if route == "/api/mkdir":
                safe_path(payload.get("path", "")).mkdir(parents=True, exist_ok=True)
                self.send_json({"ok": True})
                return
            if route == "/api/newfile":
                target = safe_path(payload.get("path", ""))
                if target.exists():
                    self.send_json({"error": "exists"}, 409)
                    return
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(payload.get("content", ""), "utf-8")
                self.send_json({"ok": True})
                return
            if route == "/api/delete":
                target = safe_path(payload.get("path", ""))
                if target == WORKSPACE:
                    self.send_json({"error": "refusing to delete root"}, 400)
                    return
                if target.is_dir():
                    shutil.rmtree(target)
                elif target.exists():
                    target.unlink()
                self.send_json({"ok": True})
                return
            if route == "/api/rename":
                source = safe_path(payload.get("path", ""))
                dest = safe_path(payload.get("to", ""))
                if not source.exists():
                    self.send_json({"error": "missing"}, 404)
                    return
                dest.parent.mkdir(parents=True, exist_ok=True)
                source.rename(dest)
                self.send_json({"ok": True})
                return
            if route == "/api/shell/start":
                sid = f"s{int(time.time() * 1000)}"
                shell = Shell()
                if payload.get("cols") and payload.get("rows"):
                    shell.resize(int(payload["cols"]), int(payload["rows"]))
                with SHELL_LOCK:
                    while len(SHELLS) >= MAX_SHELLS:
                        oldest, stale = min(SHELLS.items(), key=lambda item: item[1].touched)
                        SHELLS.pop(oldest, None)
                        stale.close()
                    SHELLS[sid] = shell
                self.send_json({"id": sid})
                return
            if route == "/api/shell/input":
                shell = SHELLS.get(payload.get("id", ""))
                if not shell:
                    self.send_json({"error": "no session"}, 404)
                    return
                shell.write(payload.get("data", ""))
                if "since" in payload:
                    chunk, cursor = shell.wait_since(int(payload.get("since", 0) or 0), 0.5)
                    self.send_json({"chunk": chunk, "cursor": cursor, "alive": shell.alive})
                    return
                self.send_json({"ok": True})
                return
            if route == "/api/shell/resize":
                shell = SHELLS.get(payload.get("id", ""))
                if shell:
                    shell.resize(int(payload.get("cols", 80)), int(payload.get("rows", 24)))
                self.send_json({"ok": True})
                return
            if route == "/api/shell/stop":
                with SHELL_LOCK:
                    shell = SHELLS.pop(payload.get("id", ""), None)
                if shell:
                    shell.close()
                self.send_json({"ok": True})
                return
            if route == "/api/acp/install":
                self.send_json({"ok": True, **acp.install(payload.get("id", ""))})
                return
            if route == "/api/models/install":
                self.send_json(local_models.install(payload.get("id", ""), payload.get("quant", "")))
                return
            if route == "/api/models/pause":
                self.send_json(local_models.pause(payload.get("id", ""), payload.get("quant", "")))
                return
            if route == "/api/models/cancel":
                self.send_json(local_models.cancel(payload.get("id", ""), payload.get("quant", "")))
                return
            if route == "/api/models/remove":
                self.send_json(local_models.remove(payload.get("id", ""), payload.get("quant", "")))
                return
            if route == "/api/models/stop":
                live = acp.MANAGER.active()
                was_live = bool(live and live.agent.get("bundled"))
                stopped = local_models.stop()
                if was_live:
                    agent_id = live.agent.get("id") or "exelyn"
                    acp.MANAGER.disconnect()
                    try:
                        acp.MANAGER.connect(agent_id, WORKSPACE)
                    except (ValueError, RuntimeError):
                        pass
                self.send_json({"ok": True, "status": stopped})
                return
            if route == "/api/models/use":
                live = acp.MANAGER.active()
                was_live = bool(live and live.agent.get("bundled"))
                info = local_models.activate(payload.get("id", ""), payload.get("quant", ""))
                if was_live:
                    agent_id = live.agent.get("id") or "exelyn"
                    acp.MANAGER.disconnect()
                    try:
                        acp.MANAGER.connect(agent_id, WORKSPACE)
                    except (ValueError, RuntimeError):
                        pass
                self.send_json({"ok": True, **info, "status": local_models.status()})
                return
            if route == "/api/engine":
                live = acp.MANAGER.active()
                was_live = bool(live and live.agent.get("bundled"))
                saved = engine.save(payload)
                if was_live:
                    agent_id = live.agent.get("id") or "exelyn"
                    acp.MANAGER.disconnect()
                    try:
                        acp.MANAGER.connect(agent_id, WORKSPACE)
                    except (ValueError, RuntimeError):
                        pass
                self.send_json({"ok": True, "restarted": was_live, **saved})
                return
            if route == "/api/acp/prepare":
                self.send_json({"ok": True, **acp.MANAGER.prepare(payload.get("id", ""), WORKSPACE)})
                return
            if route == "/api/acp/connect":
                info = acp.MANAGER.connect(payload.get("id", ""), WORKSPACE)
                self.send_json({"ok": True, **info})
                return
            if route == "/api/acp/auth":
                session = acp.MANAGER.active()
                if not session:
                    self.send_json({"error": "no agent process"}, 400)
                    return
                session.authenticate(payload.get("methodId", ""))
                self.send_json({"ok": True})
                return
            if route == "/api/acp/verify":
                self.send_json(acp.MANAGER.verify(payload.get("id", ""), WORKSPACE))
                return
            if route == "/api/acp/prompt":
                session = acp.MANAGER.active()
                if not session or not session.session_id:
                    self.send_json({"error": "no agent session"}, 400)
                    return
                if not self.revive_local():
                    return
                session = acp.MANAGER.active()
                if not session or not session.session_id:
                    self.send_json({"error": "no agent session"}, 400)
                    return
                since = int(payload.get("since") or 0)
                attachments = []
                for item in payload.get("attachments") or []:
                    path = acp.attachment_path(str(item.get("id") or ""))
                    if path:
                        attachments.append({
                            "path": str(path),
                            "kind": item.get("kind") or "text",
                            "mime": item.get("mime") or "",
                            "name": item.get("name") or path.name,
                        })
                session.prompt(payload.get("text", ""), attachments)
                self.stream_acp(session, since)
                return
            if route == "/api/acp/decision":
                session = acp.MANAGER.active()
                if not session:
                    self.send_json({"error": "no agent session"}, 400)
                    return
                ok = session.resolve(payload.get("id", ""), payload.get("choice", ""), payload.get("optionId"))
                self.send_json({"ok": ok})
                return
            if route == "/api/acp/model":
                session = acp.MANAGER.active()
                if not session:
                    self.send_json({"error": "no agent session"}, 400)
                    return
                self.send_json({"ok": True, **session.set_model(payload.get("value", ""))})
                return
            if route == "/api/acp/cancel":
                session = acp.MANAGER.active()
                if session:
                    session.cancel()
                self.send_json({"ok": True})
                return
            if route == "/api/acp/disconnect":
                acp.MANAGER.disconnect()
                self.send_json({"ok": True})
                return
            if route == "/api/ask":
                self.stream_ask(payload)
                return
            if route == "/api/agent/chat":
                self.proxy_chat(payload)
                return
            if route == "/api/agent/http":
                self.proxy_http(payload)
                return
            if route == "/api/agent/cli":
                self.run_cli(payload)
                return
            if route == "/api/workspace":
                target = Path(payload.get("path", "")).expanduser().resolve()
                if not target.is_dir():
                    self.send_json({"error": "not a directory"}, 400)
                    return
                with WORKSPACE_LOCK:
                    globals()["WORKSPACE"] = target
                self.send_json({"root": str(target)})
                return
            if route == "/api/project":
                self.create_project(payload)
                return
            if route == "/api/workspace/reset":
                acp.MANAGER.disconnect()
                if WORKSPACE.exists():
                    shutil.rmtree(WORKSPACE)
                seed_workspace()
                self.send_json({"ok": True})
                return
            self.send_json({"error": "unknown route"}, 404)
        except ValueError as exc:
            self.send_json({"error": str(exc)}, 400)
        except Exception as exc:  # noqa: BLE001
            self.send_json({"error": f"{type(exc).__name__}: {exc}"}, 500)

    def list_dirs(self, query: dict) -> None:
        raw = (query.get("path", [""])[0] or "").strip()
        base = Path(raw).expanduser().resolve() if raw else Path.home().resolve()
        if not base.is_dir():
            self.send_json({"error": "not a directory"}, 200)
            return
        entries = []
        try:
            for child in sorted(base.iterdir(), key=lambda item: item.name.lower()):
                if child.name.startswith("."):
                    continue
                if child.is_dir():
                    entries.append({"name": child.name, "path": str(child)})
        except PermissionError:
            self.send_json({"error": "permission denied"}, 200)
            return
        self.send_json({"path": str(base), "parent": str(base.parent), "dirs": entries[:500]})

    def create_project(self, payload: dict) -> None:
        name = (payload.get("name", "") or "").strip().strip("/") or "project"
        rel = (payload.get("path", "") or name).strip().strip("/")
        try:
            root = safe_path(rel)
        except ValueError as exc:
            self.send_json({"error": str(exc)}, 400)
            return
        if root.exists() and any(root.iterdir()):
            self.send_json({"error": "folder already has files"}, 409)
            return
        (root / "src").mkdir(parents=True, exist_ok=True)
        module = re.sub(r"[^a-z0-9_]", "_", name.lower()) or "project"
        (root / "lyn.json").write_text(json.dumps({
            "name": module,
            "version": "0.1.0",
            "entry": "src/main.lyn",
            "targets": ["aarch64-linux-android"],
            "modules": ["src"],
        }, indent=2) + "\n")
        (root / "src" / "main.lyn").write_text(
            "// " + module + " · Lyn project scaffold\n"
            "use core::log\n\n"
            "pub fn main(args: &[str]) -> i32 {\n"
            "    log::info(\"hello from " + module + "\")\n"
            "    return 0\n"
            "}\n"
        )
        (root / "README.md").write_text(f"# {module}\n\nLyn project created in Excode.\n")
        self.send_json({"ok": True, "path": str(root.relative_to(WORKSPACE)), "entry": str((root / "src" / "main.lyn").relative_to(WORKSPACE))})

    def ping_agent(self, query: dict) -> None:
        url = (query.get("url", [""])[0] or "").strip()
        unix_path = (query.get("unix", [""])[0] or "").strip()
        key = (query.get("key", [""])[0] or "").strip()
        if unix_path:
            if not os.path.exists(unix_path):
                self.send_json({"error": "socket file does not exist"}, 200)
                return
            client = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
            client.settimeout(5)
            try:
                client.connect(unix_path)
                client.sendall(b"GET / HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n")
                head = client.recv(64).decode("utf-8", "replace")
                status = int(head.split(" ")[1]) if head.startswith("HTTP/") else 200
                self.send_json({"status": status})
            except OSError as exc:
                self.send_json({"error": f"{type(exc).__name__}: {exc}"})
            finally:
                client.close()
            return
        if not url.startswith("http"):
            self.send_json({"error": "url must be http(s)"}, 200)
            return
        request = urllib.request.Request(url, method="GET")
        if key:
            request.add_header("Authorization", f"Bearer {key}")
        try:
            with urllib.request.urlopen(request, timeout=15) as response:
                self.send_json({"status": response.status})
        except urllib.error.HTTPError as exc:
            self.send_json({"status": exc.code})
        except Exception as exc:  # noqa: BLE001
            self.send_json({"error": f"{type(exc).__name__}: {exc}"})

    def list_models(self, query: dict) -> None:
        base = (query.get("url", [""])[0] or "").rstrip("/")
        key = (query.get("key", [""])[0] or "").strip()
        if not base.startswith("http"):
            self.send_json({"error": "endpoint must be http(s)"}, 200)
            return
        request = urllib.request.Request(f"{base}/models", method="GET")
        if key:
            request.add_header("Authorization", f"Bearer {key}")
        try:
            with urllib.request.urlopen(request, timeout=25) as response:
                payload = json.loads(response.read().decode("utf-8", "replace"))
            items = payload.get("data") if isinstance(payload, dict) else None
            models = [item.get("id") for item in items or [] if isinstance(item, dict) and item.get("id")]
            self.send_json({"models": models[:400]})
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", "replace")[:300]
            self.send_json({"error": f"HTTP {exc.code}: {detail}"}, 200)
        except Exception as exc:  # noqa: BLE001
            self.send_json({"error": f"{type(exc).__name__}: {exc}"}, 200)

    def stream_acp(self, session, since: int) -> None:
        """Relay one agent turn as SSE until it finishes, the client leaves, or it times out."""
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        cursor = since
        deadline = time.time() + 1800
        finished = False
        try:
            while not finished and time.time() < deadline:
                with session.cond:
                    if len(session.events) <= cursor:
                        session.cond.wait(0.5)
                    batch = session.events[cursor:]
                for event in batch:
                    cursor = event["seq"]
                    self.wfile.write(b"data: " + json.dumps(event).encode() + b"\n\n")
                    self.wfile.flush()
                    if event.get("type") == "turn" and event.get("state") in ("done", "cancelled"):
                        finished = True
                    if event.get("type") == "error":
                        finished = True
                if not batch and session._closed and cursor >= len(session.events):
                    break
        except (BrokenPipeError, ConnectionResetError):
            pass
        finally:
            try:
                self.wfile.write(b"data: [DONE]\n\n")
                self.wfile.flush()
            except OSError:
                pass

    def revive_local(self) -> bool:
        """Reload a stopped local model and hand the new base to a live agent session."""
        try:
            info = local_models.revive()
        except (RuntimeError, ValueError) as exc:
            self.send_json({"error": str(exc)}, 409)
            return False
        if not info:
            return True
        live = acp.MANAGER.active()
        if live and live.agent.get("bundled"):
            agent_id = live.agent.get("id") or "exelyn"
            acp.MANAGER.disconnect()
            try:
                acp.MANAGER.connect(agent_id, WORKSPACE)
            except (ValueError, RuntimeError):
                pass
        return True

    def stream_ask(self, payload: dict) -> None:
        """Answer one question with the configured model, without tools."""
        messages = payload.get("messages") or []
        try:
            local_models.revive()
        except (RuntimeError, ValueError) as exc:
            self.send_json({"error": str(exc)}, 409)
            return
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        try:
            for piece in engine.stream_chat(messages):
                self.wfile.write(b"data: " + json.dumps({"delta": piece}).encode() + b"\n\n")
                self.wfile.flush()
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", "replace")[:400]
            self.wfile.write(b"data: " + json.dumps({"error": f"HTTP {exc.code}: {detail}"}).encode() + b"\n\n")
        except Exception as exc:  # noqa: BLE001
            self.wfile.write(b"data: " + json.dumps({"error": str(exc)}).encode() + b"\n\n")
        self.wfile.write(b"data: [DONE]\n\n")
        self.wfile.flush()

    def proxy_chat(self, payload: dict) -> None:
        endpoint = (payload.get("endpoint") or "").rstrip("/")
        key = payload.get("key") or ""
        model = payload.get("model") or ""
        messages = payload.get("messages") or []
        if not endpoint.startswith("http"):
            self.send_json({"error": "endpoint must be an http(s) URL"}, 400)
            return
        url = endpoint if endpoint.endswith("/chat/completions") else f"{endpoint}/chat/completions"
        body = json.dumps({"model": model, "messages": messages, "stream": True}).encode()
        request = urllib.request.Request(url, data=body, method="POST")
        request.add_header("Content-Type", "application/json")
        if key:
            request.add_header("Authorization", f"Bearer {key}")
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        try:
            with urllib.request.urlopen(request, timeout=120) as upstream:
                for raw in upstream:
                    line = raw.decode("utf-8", "replace").strip()
                    if not line.startswith("data:"):
                        continue
                    data = line[5:].strip()
                    if data == "[DONE]":
                        break
                    try:
                        frame = json.loads(data)
                    except json.JSONDecodeError:
                        continue
                    choice = (frame.get("choices") or [{}])[0]
                    delta = (choice.get("delta") or {}).get("content") or (choice.get("message") or {}).get("content") or ""
                    if delta:
                        self.wfile.write(b"data: " + json.dumps({"delta": delta}).encode() + b"\n\n")
                        self.wfile.flush()
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", "replace")[:400]
            self.wfile.write(b"data: " + json.dumps({"error": f"HTTP {exc.code}: {detail}"}).encode() + b"\n\n")
        except Exception as exc:  # noqa: BLE001
            self.wfile.write(b"data: " + json.dumps({"error": f"{type(exc).__name__}: {exc}"}).encode() + b"\n\n")
        self.wfile.write(b"data: [DONE]\n\n")
        self.wfile.flush()

    def proxy_http(self, payload: dict) -> None:
        url = payload.get("url") or ""
        body = payload.get("body") or {}
        if url.startswith("http://unix:"):
            _, rest = url.split("http://unix:", 1)
            sock_path, _, route = rest.partition(":")
            data = json.dumps(body).encode()
            client = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
            client.settimeout(30)
            client.connect(sock_path)
            client.sendall(
                f"POST {route or '/'} HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\n"
                f"Content-Length: {len(data)}\r\nConnection: close\r\n\r\n".encode() + data
            )
            raw = b""
            while True:
                chunk = client.recv(65536)
                if not chunk:
                    break
                raw += chunk
            client.close()
            _, _, body_bytes = raw.partition(b"\r\n\r\n")
            self.send_json({"status": 200, "body": body_bytes.decode("utf-8", "replace")[:20000]})
            return
        if not url.startswith("http"):
            self.send_json({"error": "url must be http(s)"}, 400)
            return
        request = urllib.request.Request(url, data=json.dumps(body).encode(), method="POST")
        request.add_header("Content-Type", "application/json")
        for header, value in (payload.get("headers") or {}).items():
            request.add_header(header, value)
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                self.send_json({"status": response.status, "body": response.read().decode("utf-8", "replace")[:20000]})
        except urllib.error.HTTPError as exc:
            self.send_json({"status": exc.code, "body": exc.read().decode("utf-8", "replace")[:4000]})
        except Exception as exc:  # noqa: BLE001
            self.send_json({"error": f"{type(exc).__name__}: {exc}"}, 502)

    def run_cli(self, payload: dict) -> None:
        binary = (payload.get("binary") or "").strip()
        args = payload.get("args") or []
        if not binary:
            self.send_json({"error": "binary required"}, 400)
            return
        resolved = shutil.which(binary)
        if not resolved:
            self.send_json({"error": f"{binary} is not on PATH inside the workspace shell"}, 404)
            return
        try:
            proc = subprocess.run([resolved, *args], cwd=WORKSPACE, env=scrub_env(), capture_output=True, text=True, timeout=120)
            self.send_json({
                "status": proc.returncode,
                "stdout": clean(proc.stdout)[-20000:],
                "stderr": clean(proc.stderr)[-8000:],
            })
        except subprocess.TimeoutExpired:
            self.send_json({"error": "timed out after 120s"}, 504)


def reap_shells() -> None:
    while True:
        time.sleep(60)
        cutoff = time.time() - SHELL_IDLE_SECONDS
        with SHELL_LOCK:
            idle = [sid for sid, shell in SHELLS.items() if shell.touched < cutoff]
            for sid in idle:
                SHELLS.pop(sid).close()


def write_shell_rc() -> None:
    SHELL_RC.write_text(
        "PS1='\\[\\e[38;5;110m\\]\\w\\[\\e[0m\\] \\[\\e[38;5;108m\\]$\\[\\e[0m\\] '\n"
        "HISTFILE=/dev/null\n"
        "HISTSIZE=500\n"
        "unset PROMPT_COMMAND\n"
        "export PS1 HISTFILE HISTSIZE\n"
        "alias ls='ls --color=auto'\n"
        "alias grep='grep --color=auto'\n"
        "export CLICOLOR=1\n"
    )


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Excode preview server")
    parser.add_argument("--port", type=int, default=int(os.environ.get("PORT", "12001")))
    parser.add_argument("--directory", default=str(PREVIEW_DIR), help="directory served as the UI root")
    parser.add_argument("--workspace", default=str(WORKSPACE), help="directory exposed as the project workspace")
    parser.add_argument("--shell", default=SHELL, help="login shell for the terminal pane")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> None:
    global PREVIEW_DIR, WORKSPACE, SHELL
    args = parse_args(sys.argv[1:] if argv is None else argv)
    PREVIEW_DIR = Path(args.directory).resolve()
    WORKSPACE = Path(args.workspace).resolve()
    SHELL = args.shell
    seed_workspace()
    write_shell_rc()
    threading.Thread(target=reap_shells, daemon=True).start()
    atexit.register(local_models.shutdown)
    local_models.recover()
    server = ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    print(f"excode preview on :{args.port} · workspace {WORKSPACE} · ui {PREVIEW_DIR} · shell {SHELL}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
