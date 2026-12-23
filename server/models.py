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
import json
import os
import shutil
import signal
import socket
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

CONTEXT = 8192
CHUNK = 262144

CATALOG = [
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
]

DEFAULT_QUANT = "Q4_K_M"

_LOCK = threading.Lock()
_TRANSFERS: dict[str, dict] = {}
_RUNTIME: dict = {"proc": None, "pid": 0, "key": "", "base": "", "port": 0, "state": "stopped", "error": ""}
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


def _free_port() -> int:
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
    port = _free_port()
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
    elif pid or base:
        _clear_record(base)

    import engine

    settings = engine.current()
    if settings["base"] and _loopback(settings["base"]) and not _usable(settings["base"]):
        engine.save(_previous() or _fallback())
        PREVIOUS_FILE.unlink(missing_ok=True)


def shutdown() -> None:
    stop()
