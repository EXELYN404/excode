"""Agent Client Protocol client.

Talks to any agent listed in the ACP registry: installs it on demand, speaks
JSON-RPC 2.0 over stdio, streams session updates to the UI, and gates every
file write and permission request behind an explicit decision.

Only the Python standard library is used, matching the rest of the preview
server. Nothing here writes outside the workspace.
"""

from __future__ import annotations

import base64
import difflib
import hashlib
import re
import json
import os
import platform
import shutil
import subprocess
import tarfile
import tempfile
import threading
import time
import urllib.request
import zipfile
from pathlib import Path

import engine
import models

REGISTRY_URL = "https://cdn.agentclientprotocol.com/registry/v1/latest/registry.json"
STATE_DIR = Path(os.environ.get("EXCODE_HOME", Path.home() / ".excode"))
AGENTS_DIR = STATE_DIR / "agents"
STATE_FILE = STATE_DIR / "agents.json"
REGISTRY_TTL = 600
USER_AGENT = "Excode/1.1 (+https://github.com/EXELYN404/excode)"

_registry_lock = threading.Lock()
_registry_cache: dict | None = None
_registry_at = 0.0


def platform_tag() -> str:
    machine = platform.machine().lower()
    arch = "aarch64" if machine in ("aarch64", "arm64") else "x86_64"
    if platform.system() == "Darwin":
        return f"darwin-{arch}"
    if platform.system() == "Windows":
        return f"windows-{arch}"
    return f"linux-{arch}"


# The Exelyn engine ships with Exelyn Userspace, so it is not downloaded from the
# catalog: it is resolved from the environment or PATH and listed ahead of every
# remote agent.
BUNDLED_ENGINE = {
    "id": "exelyn",
    "name": "Exelyn Agent",
    "version": "engine",
    "description": "Bundled engine · no setup",
    "license": "MIT",
    "repository": "https://github.com/EXELYN404/exelyn-babu",
    "bundled": True,
    "supported": True,
}


def resolve_engine() -> dict | None:
    """Locate the bundled engine: an ACP binary, or the CLI with its acp verb."""
    override = os.environ.get("EXELYN_ACP_BIN") or os.environ.get("EXELYN_BIN")
    candidates = [override] if override else []
    candidates += [shutil.which("exelyn-acp"), shutil.which("exelyn")]
    for candidate in candidates:
        if not candidate:
            continue
        path = Path(candidate).expanduser()
        if not path.is_file():
            continue
        args = [] if path.name.startswith("exelyn-acp") else ["acp"]
        return {"cmd": str(path), "args": args, "version": "bundled", "kind": "bundled"}
    return None


def _read_json(path: Path, fallback):
    try:
        return json.loads(path.read_text())
    except (OSError, ValueError):
        return fallback


def _write_json(path: Path, value) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(json.dumps(value, indent=1))
    tmp.replace(path)


def load_registry(force: bool = False) -> dict:
    """Registry index, cached in memory and on disk so the list survives restarts."""
    global _registry_cache, _registry_at
    with _registry_lock:
        fresh = _registry_cache and time.time() - _registry_at < REGISTRY_TTL
        if fresh and not force:
            return _registry_cache
        try:
            request = urllib.request.Request(REGISTRY_URL, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
            with urllib.request.urlopen(request, timeout=20) as response:
                data = json.load(response)
            _registry_cache, _registry_at = data, time.time()
            _write_json(STATE_DIR / "registry.json", data)
            return data
        except Exception:
            if _registry_cache:
                return _registry_cache
            cached = _read_json(STATE_DIR / "registry.json", None)
            if cached:
                _registry_cache, _registry_at = cached, time.time()
                return cached
            raise


ATTACH_DIR = STATE_DIR / "attachments"
_icon_lock = threading.Lock()


def attachment_path(attach_id: str) -> Path | None:
    """Resolve an upload id to its file, refusing anything outside the store."""
    if not attach_id or not attach_id.replace("-", "").isalnum():
        return None
    target = ATTACH_DIR / attach_id
    return target if target.is_file() else None


def icon_svg(agent_id: str) -> str:
    """Registry mark for an agent, cached on disk so the list renders offline."""
    cache = STATE_DIR / "icons" / f"{agent_id}.svg"
    if cache.exists():
        try:
            return cache.read_text("utf-8")
        except OSError:
            return ""
    entry = next((a for a in load_registry().get("agents", []) if a["id"] == agent_id), None)
    url = (entry or {}).get("icon")
    if not url:
        return ""
    try:
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(request, timeout=15) as response:
            body = response.read().decode("utf-8", "replace")
    except Exception:
        return ""
    if "<svg" not in body:
        return ""
    with _icon_lock:
        cache.parent.mkdir(parents=True, exist_ok=True)
        cache.write_text(body, "utf-8")
    return body


def distribution_for(entry: dict, tag: str | None = None) -> tuple[str, dict] | None:
    """Pick a runnable distribution for this machine: a binary, or an npx package."""
    tag = tag or platform_tag()
    dist = entry.get("distribution") or {}
    binary = dist.get("binary") or {}
    if tag in binary:
        return "binary", binary[tag]
    npx = dist.get("npx")
    if npx:
        return "npx", npx
    return None


# Agents that can be told to ask before touching the workspace. The file is only
# written when the agent has no configuration of its own, so a user's config wins.
AGENT_POLICIES = {
    "opencode": (
        ".config/opencode/opencode.json",
        {
            "$schema": "https://opencode.ai/config.json",
            "permission": {"edit": "ask", "bash": "ask", "webfetch": "ask"},
        },
    ),
}


def ensure_policy(agent_id: str) -> None:
    policy = AGENT_POLICIES.get(agent_id)
    if not policy:
        return
    relative, payload = policy
    path = STATE_DIR / relative
    if path.exists():
        return
    _write_json(path, payload)


def installed() -> dict:
    return _read_json(STATE_FILE, {})


def _binary_path(agent_id: str) -> Path:
    return AGENTS_DIR / agent_id / "bin"


def public_entry(entry: dict) -> dict:
    tag = platform_tag()
    picked = distribution_for(entry, tag)
    state = installed().get(entry["id"], {})
    return {
        "id": entry.get("id"),
        "name": entry.get("name"),
        "version": entry.get("version"),
        "description": entry.get("description", ""),
        "license": entry.get("license", ""),
        "repository": entry.get("repository", ""),
        "icon": entry.get("icon", ""),
        "runtime": picked[0] if picked else None,
        "supported": picked is not None,
        "installed": bool(state.get("cmd")) and Path(state["cmd"]).exists(),
        "installedVersion": state.get("version", ""),
    }


def entry_for(agent_id: str) -> dict:
    """Bundled engine first; otherwise the remote catalog entry."""
    if agent_id == BUNDLED_ENGINE["id"]:
        return BUNDLED_ENGINE
    return next((a for a in load_registry().get("agents", []) if a.get("id") == agent_id), {})


def catalog() -> list[dict]:
    data = load_registry()
    engine = dict(BUNDLED_ENGINE)
    engine["installed"] = resolve_engine() is not None
    if not engine["installed"]:
        engine["description"] = "Engine binary not found"
    return [engine, *[public_entry(entry) for entry in data.get("agents", [])]]


def _download(url: str, target: Path, expected: str | None) -> None:
    digest = hashlib.sha256()
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=300) as response, target.open("wb") as handle:
        while True:
            chunk = response.read(1 << 16)
            if not chunk:
                break
            digest.update(chunk)
            handle.write(chunk)
    if expected and digest.hexdigest() != expected:
        target.unlink(missing_ok=True)
        raise ValueError("checksum mismatch; the download was discarded")


def install(agent_id: str) -> dict:
    if agent_id == BUNDLED_ENGINE["id"]:
        found = resolve_engine()
        if not found:
            raise ValueError("Exelyn engine not found. Set EXELYN_BIN or install Exelyn Userspace.")
        saved = installed()
        saved[agent_id] = found
        _write_json(STATE_FILE, saved)
        return found
    data = load_registry()
    entry = next((a for a in data.get("agents", []) if a.get("id") == agent_id), None)
    if not entry:
        raise ValueError(f"unknown agent: {agent_id}")
    picked = distribution_for(entry)
    if not picked:
        raise ValueError(f"{entry['name']} has no build for {platform_tag()}")
    kind, spec = picked

    if kind == "npx":
        state = installed()
        state[agent_id] = {
            "version": entry["version"],
            "cmd": "npx",
            "args": ["-y", spec["package"], *spec.get("args", [])],
            "kind": "npx",
        }
        _write_json(STATE_FILE, state)
        return state[agent_id]

    target_dir = AGENTS_DIR / agent_id
    if target_dir.exists():
        shutil.rmtree(target_dir)
    target_dir.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        archive = Path(tmp) / "archive"
        _download(spec["archive"], archive, spec.get("sha256"))
        if tarfile.is_tarfile(archive):
            with tarfile.open(archive) as tar:
                tar.extractall(target_dir, filter="data")
        elif zipfile.is_zipfile(archive):
            with zipfile.ZipFile(archive) as bundle:
                bundle.extractall(target_dir)
        else:
            raise ValueError("unsupported archive format")

    cmd = spec.get("cmd", "").lstrip("./")
    binary = (target_dir / cmd) if cmd else None
    if not binary or not binary.is_file():
        candidates = [p for p in target_dir.rglob("*") if p.is_file() and os.access(p, os.X_OK)]
        binary = candidates[0] if candidates else None
    if not binary:
        raise ValueError("the archive did not contain an executable")
    binary.chmod(0o755)

    state = installed()
    state[agent_id] = {
        "version": entry["version"],
        "cmd": str(binary),
        "args": spec.get("args", []),
        "kind": "binary",
    }
    _write_json(STATE_FILE, state)
    return state[agent_id]


class Decision:
    def __init__(self, kind: str, payload: dict):
        self.id = payload["id"]
        self.kind = kind
        self.payload = payload
        self.event = threading.Event()
        self.choice: str | None = None


class Session:
    """One agent process and its ACP session."""

    def __init__(self, agent: dict, cwd: Path):
        self.agent = agent
        self.cwd = Path(cwd)
        self.proc: subprocess.Popen | None = None
        self.session_id: str | None = None
        self.events: list[dict] = []
        self.cond = threading.Condition()
        self.pending: dict[int, Decision] = {}
        self._next_id = 1
        self._responses: dict[int, dict] = {}
        self._response_cond = threading.Condition()
        self._closed = False
        self.capabilities: dict = {}
        self.prompt_caps: dict = {}
        self.auth_methods: list[dict] = []
        self.config_options: list[dict] = []
        self.authenticated = False
        self.busy = False
        self._auth_url = ""

    # ── plumbing ────────────────────────────────────────────────────────────

    def emit(self, event: dict) -> None:
        with self.cond:
            event["seq"] = len(self.events) + 1
            event["at"] = time.time()
            self.events.append(event)
            self.cond.notify_all()

    def _send(self, message: dict) -> None:
        if not self.proc or self.proc.stdin is None or self.proc.poll() is not None:
            raise RuntimeError("agent is not running")
        self.proc.stdin.write((json.dumps(message) + "\n").encode("utf-8"))
        self.proc.stdin.flush()

    def request(self, method: str, params: dict, timeout: float = 600.0) -> dict:
        with self.cond:
            request_id = self._next_id
            self._next_id += 1
        self._send({"jsonrpc": "2.0", "id": request_id, "method": method, "params": params})
        deadline = time.time() + timeout
        with self._response_cond:
            while request_id not in self._responses:
                remaining = deadline - time.time()
                if remaining <= 0:
                    raise TimeoutError(f"{method} timed out")
                self._response_cond.wait(min(remaining, 1.0))
            return self._responses.pop(request_id)

    def notify(self, method: str, params: dict) -> None:
        self._send({"jsonrpc": "2.0", "method": method, "params": params})

    def _read_loop(self) -> None:
        stream = self.proc.stdout
        assert stream is not None
        for raw in stream:
            line = raw.decode("utf-8", "replace").strip()
            if not line:
                continue
            try:
                message = json.loads(line)
            except json.JSONDecodeError:
                self.emit({"type": "log", "text": line[:400]})
                continue
            if "method" in message:
                self._handle_incoming(message)
            else:
                with self._response_cond:
                    self._responses[message["id"]] = message
                    self._response_cond.notify_all()
        self._shutdown("agent exited")

    def _handle_incoming(self, message: dict) -> None:
        method = message.get("method")
        params = message.get("params") or {}
        if method == "session/update":
            self._handle_update(params)
            return
        if method == "fs/read_text_file":
            self._handle_read(message, params)
            return
        if method == "fs/write_text_file":
            self._handle_write(message, params)
            return
        if method == "session/request_permission":
            self._handle_permission(message, params)
            return
        if method in ("session/close", "session/delete"):
            self._reply(message, {"ok": True})
            return
        self._reply_error(message, -32601, f"unsupported method: {method}")

    def _reply(self, message: dict, result: dict) -> None:
        try:
            self._send({"jsonrpc": "2.0", "id": message["id"], "result": result})
        except RuntimeError:
            pass

    def _reply_error(self, message: dict, code: int, detail: str) -> None:
        try:
            self._send({"jsonrpc": "2.0", "id": message["id"], "error": {"code": code, "message": detail}})
        except RuntimeError:
            pass

    # ── agent to client calls ───────────────────────────────────────────────

    def _inside(self, path: str) -> bool:
        try:
            resolved = Path(path).resolve()
        except OSError:
            return False
        return resolved == self.cwd or self.cwd in resolved.parents

    def _handle_read(self, message: dict, params: dict) -> None:
        path = params.get("path", "")
        if not self._inside(path):
            self._reply_error(message, -32000, "path is outside the workspace")
            return
        try:
            text = Path(path).read_text("utf-8", "replace")
        except OSError as exc:
            self._reply_error(message, -32000, str(exc))
            return
        self._reply(message, {"content": text})

    def _handle_write(self, message: dict, params: dict) -> None:
        path = params.get("path", "")
        content = params.get("content", "")
        if not self._inside(path):
            self._reply_error(message, -32000, "path is outside the workspace")
            return
        target = Path(path)
        before = target.read_text("utf-8", "replace") if target.exists() else ""
        diff = "".join(
            difflib.unified_diff(
                before.splitlines(keepends=True),
                content.splitlines(keepends=True),
                fromfile=f"a/{target.name}",
                tofile=f"b/{target.name}",
                n=3,
            )
        )
        decision = Decision("write", {
            "id": f"w{message['id']}",
            "path": path,
            "content": content,
            "diff": diff or "(new file)",
            "added": sum(1 for line in content.splitlines() if line),
            "created": not target.exists(),
        })
        self.pending[message["id"]] = decision
        self.emit({"type": "decision", "decision": decision.payload, "mode": "write"})

    def _handle_permission(self, message: dict, params: dict) -> None:
        tool = params.get("toolCall") or {}
        options = [
            {"optionId": option.get("optionId"), "name": option.get("name"), "kind": option.get("kind")}
            for option in params.get("options", [])
        ]
        decision = Decision("permission", {
            "id": f"p{message['id']}",
            "title": tool.get("title") or tool.get("name") or "Agent request",
            "kind": tool.get("kind", ""),
            "locations": tool.get("locations", []),
            "rawInput": tool.get("rawInput", {}),
            "options": options,
        })
        self.pending[message["id"]] = decision
        self.emit({"type": "decision", "decision": decision.payload, "mode": "permission"})

    def resolve(self, decision_id: str, choice: str, option_id: str | None = None) -> bool:
        for request_id, decision in list(self.pending.items()):
            if decision.id != decision_id:
                continue
            self.pending.pop(request_id, None)
            if decision.kind == "write":
                accepted = choice == "accept"
                if accepted:
                    target = Path(decision.payload["path"])
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_text(decision.payload["content"], "utf-8")
                    self._reply({"id": request_id}, {})
                    self.emit({"type": "applied", "path": str(target), "decision": decision_id})
                else:
                    self._reply_error({"id": request_id}, -32000, "the user rejected this change")
                    self.emit({"type": "rejected", "path": decision.payload["path"], "decision": decision_id})
                return True
            options = decision.payload.get("options", [])
            if choice == "reject":
                self._reply({"id": request_id}, {"outcome": {"outcome": "cancelled"}})
                self.emit({"type": "rejected", "decision": decision_id})
                return True
            picked = next((o for o in options if o["optionId"] == option_id), None) or options[0] if options else None
            if not picked:
                self._reply({"id": request_id}, {"outcome": {"outcome": "cancelled"}})
                return True
            self._reply({"id": request_id}, {"outcome": {"outcome": "selected", "optionId": picked["optionId"]}})
            self.emit({"type": "granted", "decision": decision_id, "option": picked["optionId"]})
            return True
        return False

    # ── session updates ─────────────────────────────────────────────────────

    def _handle_update(self, params: dict) -> None:
        update = params.get("update") or {}
        kind = update.get("sessionUpdate")
        if kind in ("agent_message_chunk", "agent_thought_chunk"):
            content = update.get("content") or {}
            text = content.get("text", "") if content.get("type") == "text" else ""
            if not text:
                return
            self.emit({
                "type": "thought" if kind == "agent_thought_chunk" else "message",
                "text": text,
                "messageId": update.get("messageId", ""),
            })
            return
        if kind == "tool_call":
            self.emit({
                "type": "tool",
                "id": update.get("toolCallId"),
                "title": update.get("title") or update.get("name") or "tool",
                "kind": update.get("kind", ""),
                "status": update.get("status", "pending"),
                "locations": [],
                "content": [],
            })
            return
        if kind == "tool_call_update":
            self.emit({
                "type": "tool",
                "id": update.get("toolCallId"),
                "title": update.get("title", ""),
                "kind": update.get("kind", ""),
                "status": update.get("status", ""),
                "locations": update.get("locations", []),
                "content": update.get("content", []),
            })
            return
        if kind == "plan":
            self.emit({"type": "plan", "entries": update.get("entries", [])})
            return
        if kind == "usage_update":
            self.emit({"type": "usage", "used": update.get("used"), "size": update.get("size"), "cost": update.get("cost")})
            return
        if kind == "available_commands_update":
            self.emit({"type": "commands", "commands": update.get("availableCommands", [])})
            return
        if kind == "session_info_update":
            self.emit({"type": "session", "title": update.get("title", "")})
            return
        self.emit({"type": "log", "text": f"unhandled update: {kind}"})

    # ── lifecycle ───────────────────────────────────────────────────────────

    def start(self, create: bool = True) -> dict:
        cmd = self.agent["cmd"]
        args = list(self.agent.get("args") or [])
        # Agents read their own provider credentials from the environment, so the
        # session inherits it and only pins the terminal-facing values.
        env = dict(os.environ)
        env.update({
            "HOME": str(STATE_DIR),
            "TERM": "xterm-256color",
            "LANG": "C.UTF-8",
        })
        if self.agent.get("bundled"):
            env.update(engine.env())
            secure = models.secure_endpoint()
            if secure and env.get("AI_PROVIDER") == "custom":
                env["EXELYN_CUSTOM_BASE_URL"] = secure[0]
                env["NODE_EXTRA_CA_CERTS"] = secure[1]
                env.update(models.local_env())
        env.update({str(k): str(v) for k, v in (self.agent.get("env") or {}).items()})
        self.emit({"type": "status", "state": "starting", "detail": f"{cmd} {' '.join(args)}".strip()})
        self.proc = subprocess.Popen(
            [cmd, *args],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            cwd=str(self.cwd),
            env=env,
            bufsize=0,
        )
        threading.Thread(target=self._read_loop, daemon=True).start()
        threading.Thread(target=self._stderr_loop, daemon=True).start()

        init = self.request("initialize", {
            "protocolVersion": 1,
            "clientCapabilities": {
                "fs": {"readTextFile": True, "writeTextFile": True},
                "terminal": False,
            },
        }, timeout=60)
        result = init.get("result") or {}
        if "error" in init:
            raise RuntimeError(init["error"].get("message", "initialize failed"))
        self.capabilities = result.get("agentCapabilities", {})
        self.prompt_caps = self.capabilities.get("promptCapabilities") or {}
        self.auth_methods = result.get("authMethods", [])
        if not create:
            self.emit({
                "type": "prepared",
                "agent": self.agent.get("name"),
                "authMethods": self.auth_methods,
                "promptCapabilities": self.prompt_caps,
            })
            return {
                "prepared": True,
                "authMethods": self.auth_methods,
                "promptCapabilities": self.prompt_caps,
            }
        return self.ensure_session()

    def ensure_session(self) -> dict:
        if self.session_id:
            return {
                "sessionId": self.session_id,
                "authMethods": self.auth_methods,
                "promptCapabilities": self.prompt_caps,
                "configOptions": self.config_options,
            }
        session = self.request("session/new", {"cwd": str(self.cwd), "mcpServers": []}, timeout=60)
        if "error" in session:
            raise RuntimeError(session["error"].get("message", "session/new failed"))
        payload = session.get("result") or {}
        self.session_id = payload.get("sessionId")
        self.config_options = payload.get("configOptions", [])
        self.emit({
            "type": "ready",
            "sessionId": self.session_id,
            "agent": self.agent.get("name"),
            "authMethods": self.auth_methods,
            "promptCapabilities": self.prompt_caps,
            "configOptions": self.config_options,
        })
        return {
            "sessionId": self.session_id,
            "authMethods": self.auth_methods,
            "promptCapabilities": self.prompt_caps,
            "configOptions": self.config_options,
        }

    def _stderr_loop(self) -> None:
        stream = self.proc.stderr if self.proc else None
        if not stream:
            return
        for raw in stream:
            line = raw.decode("utf-8", "replace").strip()
            if not line:
                continue
            self.emit({"type": "log", "text": line[:400]})
            link = re.search(r"https?://[^\s\"'<>]+", line)
            if link and not self._auth_url and ("auth" in line.lower() or "login" in line.lower() or "sign" in line.lower()):
                self._auth_url = link.group(0)
                self.emit({"type": "auth", "state": "link", "url": self._auth_url})

    def authenticate(self, method_id: str) -> None:
        if not self.proc or self.proc.poll() is not None:
            raise RuntimeError("agent is not running")
        self.emit({"type": "auth", "state": "starting", "method": method_id})

        def run() -> None:
            try:
                reply = self.request("authenticate", {"methodId": method_id}, timeout=900)
                if "error" in reply:
                    self.emit({"type": "auth", "state": "error", "message": reply["error"].get("message", "sign-in failed")})
                    return
                self.authenticated = True
                self.emit({"type": "auth", "state": "done", "method": method_id})
            except Exception as exc:  # noqa: BLE001
                self.emit({"type": "auth", "state": "error", "message": str(exc)})

        threading.Thread(target=run, daemon=True).start()

    def content(self, text: str, attachments: list[dict] | None) -> list[dict]:
        parts: list[dict] = []
        for item in attachments or []:
            path = Path(item.get("path", ""))
            if not path.is_file():
                continue
            if item.get("kind") == "image" and self.prompt_caps.get("image"):
                data = base64.b64encode(path.read_bytes()).decode("ascii")
                parts.append({
                    "type": "image",
                    "data": data,
                    "mimeType": item.get("mime") or "image/png",
                })
                continue
            if item.get("kind") == "image":
                continue
            body = path.read_text("utf-8", "replace")[:200000]
            if self.prompt_caps.get("embeddedContext"):
                parts.append({
                    "type": "resource",
                    "resource": {"uri": path.as_uri(), "mimeType": "text/plain", "text": body},
                })
            else:
                parts.append({"type": "text", "text": f'<file path="{path}">\n{body}\n</file>'})
        parts.append({"type": "text", "text": text})
        return parts

    def prompt(self, text: str, attachments: list[dict] | None = None) -> None:
        if not self.session_id:
            raise RuntimeError("no active session")
        self.busy = True
        self.emit({"type": "turn", "state": "start"})

        def run() -> None:
            try:
                reply = self.request("session/prompt", {
                    "sessionId": self.session_id,
                    "prompt": self.content(text, attachments),
                }, timeout=1800)
                if "error" in reply:
                    self.emit({"type": "error", "message": reply["error"].get("message", "prompt failed")})
                else:
                    result = reply.get("result") or {}
                    self.emit({
                        "type": "turn",
                        "state": "done",
                        "stopReason": result.get("stopReason"),
                        "usage": result.get("usage"),
                    })
            except Exception as exc:  # noqa: BLE001
                self.emit({"type": "error", "message": str(exc)})
            finally:
                self.busy = False

        threading.Thread(target=run, daemon=True).start()

    def set_model(self, value: str) -> dict:
        if not self.session_id:
            raise RuntimeError("no active session")
        reply = self.request("session/set_config_option", {
            "sessionId": self.session_id,
            "configId": "model",
            "value": value,
        }, timeout=30)
        if "error" in reply:
            reply = self.request("session/set_model", {"sessionId": self.session_id, "modelId": value}, timeout=30)
        if "error" in reply:
            raise RuntimeError(reply["error"].get("message", "could not switch model"))
        self.emit({"type": "model", "value": value})
        return reply.get("result") or {}

    def cancel(self) -> None:
        if self.session_id:
            try:
                self.notify("session/cancel", {"sessionId": self.session_id})
            except RuntimeError:
                pass
        for request_id, decision in list(self.pending.items()):
            self.pending.pop(request_id, None)
            if decision.kind == "write":
                self._reply_error({"id": request_id}, -32000, "cancelled")
            else:
                self._reply({"id": request_id}, {"outcome": {"outcome": "cancelled"}})
        self.emit({"type": "turn", "state": "cancelled"})

    def close(self) -> None:
        if self.proc and self.proc.poll() is None:
            try:
                self.proc.terminate()
                self.proc.wait(timeout=5)
            except Exception:  # noqa: BLE001
                self.proc.kill()
        self._shutdown("disconnected")

    def _shutdown(self, reason: str) -> None:
        if self._closed:
            return
        self._closed = True
        for request_id, decision in list(self.pending.items()):
            self.pending.pop(request_id, None)
            decision.event.set()
        self.emit({"type": "status", "state": "closed", "detail": reason})
        with self._response_cond:
            self._response_cond.notify_all()


class Manager:
    """Holds the single active agent session, mirroring the app's one-agent model."""

    def __init__(self) -> None:
        self.session: Session | None = None
        self.lock = threading.Lock()

    def prepare(self, agent_id: str, cwd: Path) -> dict:
        """Start the agent and read its capabilities without opening a session."""
        state = installed().get(agent_id)
        if not state and agent_id == BUNDLED_ENGINE["id"]:
            state = resolve_engine()
            if not state:
                raise ValueError("Exelyn engine not found. Set EXELYN_BIN or install Exelyn Userspace.")
        if not state:
            raise ValueError("agent is not installed")
        ensure_policy(agent_id)
        with self.lock:
            session = self.session
            if not (session and session.agent.get("id") == agent_id and not session._closed):
                if session:
                    session.close()
                entry = entry_for(agent_id)
                session = Session({
                    "id": agent_id,
                    "name": entry.get("name", agent_id),
                    "cmd": state["cmd"],
                    "args": state.get("args", []),
                    "bundled": agent_id == BUNDLED_ENGINE["id"],
                }, cwd)
                self.session = session
                info = session.start(create=False)
            else:
                info = {
                    "prepared": True,
                    "authMethods": session.auth_methods,
                    "promptCapabilities": session.prompt_caps,
                    "authenticated": session.authenticated,
                }
        info["agent"] = {"id": agent_id, "name": session.agent["name"]}
        return info

    def connect(self, agent_id: str, cwd: Path) -> dict:
        self.prepare(agent_id, cwd)
        with self.lock:
            session = self.session
        info = session.ensure_session()
        info["agent"] = {"id": agent_id, "name": session.agent["name"]}
        return info

    def verify(self, agent_id: str, cwd: Path) -> dict:
        """Prove the agent can answer: a throwaway process runs one tiny prompt."""
        state = installed().get(agent_id)
        if not state and agent_id == BUNDLED_ENGINE["id"]:
            state = resolve_engine()
            if not state:
                raise ValueError("Exelyn engine not found. Set EXELYN_BIN or install Exelyn Userspace.")
        if not state:
            raise ValueError("agent is not installed")
        ensure_policy(agent_id)
        entry = entry_for(agent_id)
        probe = Session({
            "id": agent_id,
            "name": entry.get("name", agent_id),
            "cmd": state["cmd"],
            "args": state.get("args", []),
        }, cwd)
        try:
            probe.start()
            reply = probe.request("session/prompt", {
                "sessionId": probe.session_id,
                "prompt": [{"type": "text", "text": "Reply with the single word OK."}],
            }, timeout=120)
            if "error" in reply:
                return {"ok": False, "message": reply["error"].get("message", "no response")}
            return {"ok": True, "stopReason": (reply.get("result") or {}).get("stopReason")}
        except Exception as exc:  # noqa: BLE001
            return {"ok": False, "message": str(exc)}
        finally:
            probe.close()

    def active(self) -> Session | None:
        return self.session

    def disconnect(self) -> None:
        with self.lock:
            if self.session:
                self.session.close()
            self.session = None


MANAGER = Manager()
