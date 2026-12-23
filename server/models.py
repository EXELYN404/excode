"""Local model catalog, installer and runtime supervisor.

Weights never ship inside the repository. The catalog pins a publisher, a file,
a byte size and a SHA-256; the installer streams the file from the publisher
into the app's own state directory, resumes an interrupted transfer, verifies
the hash and only then hands the path to the runtime.

The runtime is the bundled native inference server, started on loopback. It
speaks the OpenAI chat API, so the agent and Ask mode reach it through the
provider that already exists — nothing in the engine knows a local model is
behind it.
"""

import hashlib
import http.client
import http.server
import json
import os
import shutil
import signal
import socket
import ssl
import subprocess
import threading
import time
import urllib.error
import urllib.request
from urllib.parse import urlparse
from pathlib import Path

STATE_DIR = Path(os.environ.get("EXCODE_HOME", Path.home() / ".excode"))
MODELS_DIR = STATE_DIR / "models"
RUNTIME_LOG = MODELS_DIR / "runtime.log"
TLS_DIR = MODELS_DIR / "tls"

CONTEXT = 8192
CHUNK = 262144

CATALOG = [
    {
        "id": "qwen2.5-0.5b",
        "name": "Qwen2.5 0.5B Instruct",
        "vendor": "Qwen",
        "params": "0.5B",
        "context": 32768,
        "license": "Apache-2.0",
        "note": "Quickest replies. Short edits, explanations and shell commands.",
        "repo": "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
        "variants": {
            "Q4_K_M": {
                "file": "qwen2.5-0.5b-instruct-q4_k_m.gguf",
                "size": 491400032,
                "sha256": "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
            },
            "Q8_0": {
                "file": "qwen2.5-0.5b-instruct-q8_0.gguf",
                "size": 675710816,
                "sha256": "ca59ca7f13d0e15a8cfa77bd17e65d24f6844b554a7b6c12e07a5f89ff76844e",
            },
        },
    },
    {
        "id": "qwen3-0.6b",
        "name": "Qwen3 0.6B",
        "vendor": "Qwen",
        "params": "0.6B",
        "context": 32768,
        "license": "Apache-2.0",
        "note": "Small and quick. Fits short edits, explanations and shell help.",
        "repo": "unsloth/Qwen3-0.6B-GGUF",
        "variants": {
            "Q4_K_M": {
                "file": "Qwen3-0.6B-Q4_K_M.gguf",
                "size": 396705472,
                "sha256": "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a",
            },
            "Q8_0": {
                "file": "Qwen3-0.6B-Q8_0.gguf",
                "size": 639447744,
                "sha256": "e150ed544dfe6016930c026a93913a5e3184181ebfe6ab2223ae01dd0491784c",
            },
        },
    },
    {
        "id": "lfm2.5-1.2b",
        "name": "LFM2.5 1.2B Instruct",
        "vendor": "Liquid AI",
        "params": "1.2B",
        "context": 32768,
        "license": "LFM Open License v1.0",
        "note": "Stronger reasoning for multi-file work. Non-commercial terms apply.",
        "repo": "LiquidAI/LFM2.5-1.2B-Instruct-GGUF",
        "variants": {
            "Q4_K_M": {
                "file": "LFM2.5-1.2B-Instruct-Q4_K_M.gguf",
                "size": 730895168,
                "sha256": "b1b3de114215d9507409a662a501a631095a479a419584e8a2ded6304b19b4f5",
            },
            "Q8_0": {
                "file": "LFM2.5-1.2B-Instruct-Q8_0.gguf",
                "size": 1246253888,
                "sha256": "f6b981dcb86917fa463f78a362320bd5e2dc45445df147287eedb85e5a30d26a",
            },
        },
    },
    {
        "id": "qwen2.5-1.5b",
        "name": "Qwen2.5 1.5B Instruct",
        "vendor": "Qwen",
        "params": "1.5B",
        "context": 32768,
        "license": "Apache-2.0",
        "note": "Balanced reasoning across a few files at a time.",
        "repo": "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
        "variants": {
            "Q4_K_M": {
                "file": "qwen2.5-1.5b-instruct-q4_k_m.gguf",
                "size": 1117320736,
                "sha256": "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
            },
            "Q8_0": {
                "file": "qwen2.5-1.5b-instruct-q8_0.gguf",
                "size": 1894532128,
                "sha256": "d7efb072e7724d25048a4fda0a3e10b04bdef5d06b1403a1c93bd9f1240a63c8",
            },
        },
    },
    {
        "id": "qwen3-1.7b",
        "name": "Qwen3 1.7B",
        "vendor": "Qwen",
        "params": "1.7B",
        "context": 32768,
        "license": "Apache-2.0",
        "note": "Multi-step edits with a visible reasoning pass.",
        "repo": "unsloth/Qwen3-1.7B-GGUF",
        "variants": {
            "Q4_K_M": {
                "file": "Qwen3-1.7B-Q4_K_M.gguf",
                "size": 1107409472,
                "sha256": "b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897",
            },
            "Q8_0": {
                "file": "Qwen3-1.7B-Q8_0.gguf",
                "size": 1834426944,
                "sha256": "0becaa825564295d82e9af4d008bca5f8b7f5f73bf1c6a0b58f7c53ef26b47fd",
            },
        },
    },
]

DEFAULT_QUANT = "Q4_K_M"

_LOCK = threading.Lock()
_TRANSFERS: dict[str, dict] = {}
_RUNTIME: dict = {"proc": None, "pid": 0, "key": "", "base": "", "port": 0, "state": "stopped", "error": "", "secure_port": 0}
_SHIM: dict = {"server": None, "thread": None}
_PREVIOUS: dict = {}
RUNTIME_STATE = MODELS_DIR / "runtime.json"
PREVIOUS_FILE = MODELS_DIR / "previous-engine.json"


def entry(model_id: str) -> dict | None:
    return next((item for item in CATALOG if item["id"] == model_id), None)


def variant(model_id: str, quant: str) -> tuple[dict, dict] | tuple[None, None]:
    item = entry(model_id)
    if not item:
        return None, None
    chosen = quant if quant in item["variants"] else DEFAULT_QUANT
    return item, item["variants"].get(chosen)


def _state(payload: dict | None = None) -> dict:
    if payload is None:
        try:
            return json.loads(RUNTIME_STATE.read_text())
        except (OSError, ValueError):
            return {}
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    RUNTIME_STATE.write_text(json.dumps(payload))
    return payload


def _local_bases() -> set[str]:
    return set(_state().get("bases", []))


def _loopback(base: str) -> bool:
    host = urlparse(base).hostname or ""
    return host in ("127.0.0.1", "localhost", "::1")


def _usable(base: str) -> bool:
    """A loopback endpoint is only worth returning to while something answers."""
    if not base or not _loopback(base):
        return True
    try:
        urllib.request.urlopen(f"{base.rstrip('/')}/models", timeout=2)
        return True
    except urllib.error.HTTPError:
        return True
    except (OSError, urllib.error.URLError, ValueError):
        return False


def _fallback() -> dict:
    import engine

    return {"provider": "ollama", "model": "", "base": engine.BY_ID["ollama"]["base"], "apiKey": ""}


def _previous() -> dict:
    try:
        return json.loads(PREVIOUS_FILE.read_text())
    except (OSError, ValueError):
        return {}


def model_path(model_id: str, quant: str) -> Path:
    return MODELS_DIR / model_id / f"{quant}.gguf"


def runtime_binary() -> str:
    """Path to the bundled inference server, if this build carries one."""
    for candidate in (
        os.environ.get("EXELYN_LLAMA_SERVER", ""),
        str(STATE_DIR / "runtime" / "llama-server"),
        shutil.which("llama-server") or "",
    ):
        if candidate and Path(candidate).is_file() and os.access(candidate, os.X_OK):
            return candidate
    runtime_dir = STATE_DIR / "runtime"
    if runtime_dir.is_dir():
        for found in sorted(runtime_dir.glob("*/llama-server")):
            if os.access(found, os.X_OK):
                return str(found)
    return ""


def _sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def _transfer(key: str) -> dict:
    with _LOCK:
        return _TRANSFERS.setdefault(
            key,
            {"state": "idle", "bytes": 0, "total": 0, "speed": 0.0, "error": "", "started": 0.0, "stop": False},
        )


def _install(key: str, item: dict, chosen: dict, quant: str) -> None:
    state = _transfer(key)
    dest = model_path(item["id"], quant)
    part = dest.with_suffix(".gguf.part")
    try:
        dest.parent.mkdir(parents=True, exist_ok=True)
        have = part.stat().st_size if part.exists() else 0
        if have > chosen["size"]:
            part.unlink()
            have = 0
        free = shutil.disk_usage(dest.parent).free
        if free < chosen["size"] - have:
            raise OSError(
                f"not enough space: {(chosen['size'] - have) / 1e6:.0f} MB needed, {free / 1e6:.0f} MB free"
            )
        state.update({"state": "downloading", "total": chosen["size"], "bytes": have, "error": "", "started": time.time()})
        url = f"https://huggingface.co/{item['repo']}/resolve/main/{chosen['file']}"
        request = urllib.request.Request(url)
        request.add_header("User-Agent", "excode")
        if have:
            request.add_header("Range", f"bytes={have}-")
        with urllib.request.urlopen(request, timeout=60) as response:
            if have and response.status != 206:
                have = 0
                state["bytes"] = 0
            with part.open("ab" if have else "wb") as handle:
                window_at, window_bytes = time.time(), state["bytes"]
                while True:
                    if state["stop"]:
                        state["state"] = "paused"
                        state["speed"] = 0.0
                        return
                    block = response.read(CHUNK)
                    if not block:
                        break
                    handle.write(block)
                    state["bytes"] += len(block)
                    now = time.time()
                    if now - window_at >= 0.5:
                        state["speed"] = (state["bytes"] - window_bytes) / (now - window_at)
                        window_at, window_bytes = now, state["bytes"]
        if state["bytes"] < chosen["size"]:
            raise OSError(f"transfer ended early at {state['bytes']} of {chosen['size']} bytes")
        state["state"] = "verifying"
        state["speed"] = 0.0
        if _sha256(part) != chosen["sha256"]:
            part.unlink()
            raise OSError("checksum mismatch; the file was discarded, install again")
        part.replace(dest)
        state.update({"state": "installed", "bytes": chosen["size"], "total": chosen["size"]})
    except Exception as exc:  # noqa: BLE001
        state.update({"state": "error", "error": str(exc), "speed": 0.0})


def install(model_id: str, quant: str = DEFAULT_QUANT) -> dict:
    item, chosen = variant(model_id, quant)
    if not item:
        raise ValueError("unknown model")
    quant = quant if quant in item["variants"] else DEFAULT_QUANT
    dest = model_path(item["id"], quant)
    if dest.is_file():
        return status()
    key = f"{item['id']}:{quant}"
    state = _transfer(key)
    if state["state"] in ("downloading", "verifying"):
        return status()
    state.update({"stop": False, "state": "downloading", "error": ""})
    threading.Thread(target=_install, args=(key, item, chosen, quant), daemon=True).start()
    return status()


def pause(model_id: str, quant: str = DEFAULT_QUANT) -> dict:
    item, _ = variant(model_id, quant)
    if item:
        _transfer(f"{item['id']}:{quant}")["stop"] = True
    return status()


def cancel(model_id: str, quant: str = DEFAULT_QUANT) -> dict:
    item, _ = variant(model_id, quant)
    if not item:
        return status()
    key = f"{item['id']}:{quant}"
    state = _transfer(key)
    state["stop"] = True
    time.sleep(0.2)
    part = model_path(item["id"], quant).with_suffix(".gguf.part")
    if part.exists():
        part.unlink()
    state.update({"state": "idle", "bytes": 0, "speed": 0.0, "error": ""})
    return status()


def remove(model_id: str, quant: str = DEFAULT_QUANT) -> dict:
    item, _ = variant(model_id, quant)
    if not item:
        return status()
    if _RUNTIME["key"] == f"{item['id']}:{quant}":
        stop()
    path = model_path(item["id"], quant)
    for candidate in (path, path.with_suffix(".gguf.part")):
        if candidate.exists():
            candidate.unlink()
    _transfer(f"{item['id']}:{quant}").update({"state": "idle", "bytes": 0, "speed": 0.0, "error": ""})
    return status()


def _free_port(preferred: int = 0) -> int:
    if preferred:
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
            try:
                sock.bind(("127.0.0.1", preferred))
                return preferred
            except OSError:
                pass
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def _healthy(base: str) -> bool:
    try:
        with urllib.request.urlopen(f"{base}/health", timeout=2) as response:
            return response.status == 200
    except (OSError, urllib.error.URLError, TimeoutError):
        return False


def _alive(pid: int) -> bool:
    if not pid:
        return False
    try:
        os.kill(pid, 0)
        return True
    except OSError:
        return False


def _remembered_port(key: str) -> int:
    data = _state()
    if data.get("key") != key:
        return 0
    return urlparse(data.get("base", "")).port or 0


def _record(pid: int, key: str, base: str) -> None:
    data = _state()
    bases = [item for item in data.get("bases", []) if item != base][-7:] + [base]
    _state({"bases": bases, "pid": pid, "key": key, "base": base})


def _clear_record(base: str) -> None:
    data = _state()
    bases = [item for item in data.get("bases", []) if item != base]
    _state({"bases": bases, "pid": 0, "key": "", "base": ""})


def stop(restore: bool = True) -> dict:
    """Stop the runtime and put the engine back on the provider it had before."""
    base = _RUNTIME.get("base")
    proc = _RUNTIME.get("proc")
    pid = _RUNTIME.get("pid") or 0
    _stop_front()
    if proc and proc.poll() is None:
        proc.terminate()
        try:
            proc.wait(timeout=8)
        except subprocess.TimeoutExpired:
            proc.kill()
    elif _alive(pid):
        try:
            os.kill(pid, signal.SIGTERM)
        except OSError:
            pass
        deadline = time.time() + 8
        while time.time() < deadline and _alive(pid):
            time.sleep(0.15)
        if _alive(pid):
            try:
                os.kill(pid, signal.SIGKILL)
            except OSError:
                pass
    _RUNTIME.update({"proc": None, "pid": 0, "key": "", "base": "", "port": 0, "state": "stopped", "error": ""})
    if base:
        _clear_record(base)
    if restore and base:
        import engine

        saved = _previous() or dict(_PREVIOUS)
        if engine.current()["base"].startswith(base):
            engine.save(saved or _fallback())
        _PREVIOUS.clear()
        PREVIOUS_FILE.unlink(missing_ok=True)
    return status()


def _certificate() -> tuple[Path, Path]:
    """Self-signed loopback certificate for the local TLS front."""
    cert = TLS_DIR / "cert.pem"
    key = TLS_DIR / "key.pem"
    if cert.is_file() and key.is_file():
        return cert, key
    openssl = shutil.which("openssl")
    if not openssl:
        raise ValueError("openssl is required for the local secure channel")
    TLS_DIR.mkdir(parents=True, exist_ok=True)
    result = subprocess.run(
        [
            openssl, "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "3650",
            "-keyout", str(key), "-out", str(cert),
            "-subj", "/CN=127.0.0.1",
            "-addext", "subjectAltName=IP:127.0.0.1,DNS:localhost",
            "-addext", "basicConstraints=critical,CA:TRUE",
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=False,
    )
    if result.returncode != 0 or not cert.is_file():
        raise ValueError("could not create the local secure channel certificate")
    return cert, key


class _SecureFront(http.server.BaseHTTPRequestHandler):
    """Terminates TLS in front of the loopback runtime.

    Agent engines ship an OpenAI client that speaks TLS only; the runtime speaks
    plain HTTP on loopback, so this front gives the engine a local HTTPS base
    without exposing the runtime or its port outside the machine.
    """

    protocol_version = "HTTP/1.1"
    server_version = "ExcodeRuntimeFront"

    def log_message(self, *args) -> None:  # keep the console clean
        return

    def _relay(self, method: str) -> None:
        upstream = _RUNTIME.get("base") or ""
        if not upstream:
            self.send_error(503, "runtime offline")
            return
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else None
        parsed = urlparse(upstream)
        headers = {
            key: value
            for key, value in self.headers.items()
            if key.lower() not in ("host", "connection", "content-length", "accept-encoding")
        }
        conn = http.client.HTTPConnection(parsed.hostname, parsed.port, timeout=900)
        try:
            conn.request(method, self.path, body=body, headers=headers)
            reply = conn.getresponse()
        except OSError as exc:
            self.send_error(502, str(exc))
            return
        content_type = reply.getheader("Content-Type") or ""
        if reply.status >= 400 and "html" in content_type.lower():
            # The runtime answers errors with an HTML page; agents parse JSON.
            reply.read()
            payload = json.dumps({
                "error": {"message": f"local runtime rejected the request (HTTP {reply.status})", "type": "runtime_error"}
            }).encode()
            self.send_response(reply.status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Connection", "close")
            self.end_headers()
            self.close_connection = True
            self.wfile.write(payload)
            conn.close()
            return
        self.send_response(reply.status)
        for key, value in reply.getheaders():
            if key.lower() in ("transfer-encoding", "connection", "content-length", "keep-alive"):
                continue
            self.send_header(key, value)
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        try:
            while True:
                chunk = reply.read1(65536)
                if not chunk:
                    break
                self.wfile.write(chunk)
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError):
            pass
        finally:
            conn.close()

    def do_GET(self) -> None:
        self._relay("GET")

    def do_POST(self) -> None:
        self._relay("POST")


def _start_front() -> int:
    _stop_front()
    cert, key = _certificate()
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), _SecureFront)
    server.daemon_threads = True
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(cert, key)
    server.socket = context.wrap_socket(server.socket, server_side=True)
    thread = threading.Thread(target=server.serve_forever, kwargs={"poll_interval": 0.2}, daemon=True)
    thread.start()
    _SHIM.update({"server": server, "thread": thread})
    return server.server_address[1]


def _stop_front() -> None:
    server = _SHIM.get("server")
    if server:
        try:
            server.shutdown()
        except OSError:
            pass
        server.server_close()
    _SHIM.update({"server": None, "thread": None})
    _RUNTIME["secure_port"] = 0


def secure_endpoint() -> tuple[str, str] | None:
    """Local HTTPS base and trust anchor for engines that only speak TLS."""
    port = _RUNTIME.get("secure_port") or 0
    if not port or _RUNTIME.get("state") != "ready":
        return None
    cert, _ = _certificate()
    return f"https://127.0.0.1:{port}/v1", str(cert)


def local_env() -> dict:
    """Agent budgets that keep a turn inside the runtime's context window."""
    if not secure_endpoint():
        return {}
    return {
        "EXELYN_NATIVE_CONTEXT_CHARS": "12000",
        "EXELYN_NATIVE_MAX_TOKENS": "1024",
        "EXELYN_JSON_MAX_TOKENS": "768",
        "EXELYN_CONDENSER_LLM": "0",
        "EXELYN_CONDENSE_MIN_CHARS": "6000",
    }


def start(model_id: str, quant: str = DEFAULT_QUANT, wait: float = 90.0) -> dict:
    item, chosen = variant(model_id, quant)
    if not item:
        raise ValueError("unknown model")
    quant = quant if quant in item["variants"] else DEFAULT_QUANT
    key = f"{item['id']}:{quant}"
    path = model_path(item["id"], quant)
    if not path.is_file():
        raise ValueError("model is not installed")
    if _RUNTIME["key"] == key and _RUNTIME["state"] == "ready" and _healthy(_RUNTIME["base"]):
        return runtime_info()
    stop()
    binary = runtime_binary()
    if not binary:
        raise ValueError("local runtime is missing from this build")
    port = _free_port(_remembered_port(key))
    base = f"http://127.0.0.1:{port}"
    threads = max(1, (os.cpu_count() or 2) - 1)
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    log = RUNTIME_LOG.open("ab")
    proc = subprocess.Popen(
        [
            binary,
            "--model", str(path),
            "--alias", item["id"],
            "--host", "127.0.0.1",
            "--port", str(port),
            "--ctx-size", str(CONTEXT),
            "--threads", str(threads),
            "--jinja",
            "--no-webui",
        ],
        stdout=log,
        stderr=subprocess.STDOUT,
        stdin=subprocess.DEVNULL,
        start_new_session=True,
    )
    _RUNTIME.update({"proc": proc, "pid": proc.pid, "key": key, "base": base, "port": port, "state": "starting", "error": ""})
    _record(proc.pid, key, base)
    deadline = time.time() + wait
    while time.time() < deadline:
        if proc.poll() is not None:
            _RUNTIME.update({"state": "error", "error": "runtime exited during start; see runtime.log"})
            _clear_record(base)
            raise ValueError(_RUNTIME["error"])
        if _healthy(base):
            _RUNTIME["state"] = "ready"
            try:
                _RUNTIME["secure_port"] = _start_front()
            except (OSError, ValueError) as exc:
                _RUNTIME["secure_port"] = 0
                _RUNTIME["error"] = str(exc)
            return runtime_info()
        time.sleep(0.4)
    stop()
    raise ValueError("runtime did not become ready in time")


def runtime_info() -> dict:
    proc = _RUNTIME.get("proc")
    alive = bool(proc and proc.poll() is None) or _alive(_RUNTIME.get("pid") or 0)
    return {
        "state": _RUNTIME["state"] if alive else "stopped",
        "key": _RUNTIME["key"] if alive else "",
        "base": f"{_RUNTIME['base']}/v1" if alive else "",
        "port": _RUNTIME["port"] if alive else 0,
        "error": _RUNTIME["error"],
    }


def _bytes_on_disk(part: Path, state: dict, current: str) -> int:
    if current in ("downloading", "verifying"):
        return state["bytes"]
    try:
        return part.stat().st_size
    except OSError:
        return 0


def status() -> dict:
    models = []
    for item in CATALOG:
        variants = []
        for quant, chosen in item["variants"].items():
            path = model_path(item["id"], quant)
            part = path.with_suffix(".gguf.part")
            state = _transfer(f"{item['id']}:{quant}")
            installed = path.is_file()
            if installed:
                current = "installed"
            elif state["state"] in ("downloading", "verifying", "error"):
                current = state["state"]
            elif part.exists():
                current = "paused"
            else:
                current = "idle"
            variants.append(
                {
                    "quant": quant,
                    "size": chosen["size"],
                    "file": chosen["file"],
                    "state": current,
                    "bytes": chosen["size"] if installed else _bytes_on_disk(part, state, current),
                    "speed": 0.0 if installed else state["speed"],
                    "error": state["error"],
                }
            )
        models.append(
            {
                "id": item["id"],
                "name": item["name"],
                "vendor": item["vendor"],
                "params": item["params"],
                "context": item["context"],
                "license": item["license"],
                "note": item["note"],
                "variants": variants,
            }
        )
    used = sum(
        chosen["size"]
        for item in CATALOG
        for quant, chosen in item["variants"].items()
        if model_path(item["id"], quant).is_file()
    )
    return {
        "runtime": runtime_info(),
        "runtimeAvailable": bool(runtime_binary()),
        "used": used,
        "context": CONTEXT,
        "models": models,
    }


def activate(model_id: str, quant: str = DEFAULT_QUANT) -> dict:
    """Load a local model and point the engine at it."""
    info = start(model_id, quant)
    import engine  # local import keeps this module importable on its own

    if not _previous() and not _PREVIOUS:
        before = engine.current()
        if before["base"] not in _local_bases() and _usable(before["base"]):
            _PREVIOUS.update(before)
            MODELS_DIR.mkdir(parents=True, exist_ok=True)
            PREVIOUS_FILE.write_text(json.dumps(before))
    engine.save({"provider": "custom", "base": info["base"], "model": model_id, "apiKey": ""})
    return {"runtime": info, "engine": engine.describe()}


def recover() -> None:
    """Adopt a runtime left by a previous process, or move the engine off a dead one."""
    data = _state()
    pid = int(data.get("pid") or 0)
    base = str(data.get("base") or "")
    if pid and base and _alive(pid) and _healthy(base):
        _RUNTIME.update(
            {
                "proc": None,
                "pid": pid,
                "key": str(data.get("key") or ""),
                "base": base,
                "port": int(urlparse(base).port or 0),
                "state": "ready",
                "error": "",
            }
        )
        try:
            _RUNTIME["secure_port"] = _start_front()
        except (OSError, ValueError):
            _RUNTIME["secure_port"] = 0
    elif pid or base:
        _clear_record(base)

    import engine

    settings = engine.current()
    if settings["base"] and _loopback(settings["base"]) and not _usable(settings["base"]):
        engine.save(_previous() or _fallback())
        PREVIOUS_FILE.unlink(missing_ok=True)


def revive() -> dict | None:
    """Reload the local runtime when the engine still points at one that stopped.

    Returns the runtime info when a restart happened, otherwise None.
    """
    import engine

    base = (engine.current().get("base") or "").rstrip("/")
    if not base or not _loopback(base) or _healthy(base):
        return None
    model_id = (engine.current().get("model") or "").strip()
    item, _ = variant(model_id, DEFAULT_QUANT)
    if not item:
        return None
    installed = [q for q in item["variants"] if model_path(item["id"], q).is_file()]
    if not installed:
        raise RuntimeError("That local model is no longer installed. Install it again in the model picker.")
    info = start(item["id"], installed[0])
    engine.save({"provider": "custom", "base": info["base"], "model": item["id"], "apiKey": ""})
    return info


def shutdown() -> None:
    stop()
