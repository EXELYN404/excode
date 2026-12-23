"""Provider and model settings for the bundled engine.

The engine reads its provider from the environment, so Excode keeps the choice
in its own state directory and hands it over when the session starts.
"""

import json
import os
import urllib.error
import urllib.request
from pathlib import Path
from urllib.parse import urlparse

STATE_DIR = Path(os.environ.get("EXCODE_HOME", Path.home() / ".excode"))
CONFIG_FILE = STATE_DIR / "engine.json"

PROVIDERS = [
    {
        "id": "ollama",
        "name": "Ollama",
        "detail": "Local models on this machine",
        "needsKey": False,
        "base": "http://127.0.0.1:11434",
        "models": "ollama",
    },
    {
        "id": "custom",
        "name": "OpenAI-compatible",
        "detail": "Any endpoint that speaks /chat/completions",
        "needsKey": False,
        "base": "https://api.openai.com/v1",
        "models": "openai",
    },
    {
        "id": "openrouter",
        "name": "OpenRouter",
        "detail": "One key, many models",
        "needsKey": True,
        "base": "https://openrouter.ai/api/v1",
        "models": "openai",
    },
    {
        "id": "groq",
        "name": "Groq",
        "detail": "Fast hosted inference",
        "needsKey": True,
        "base": "https://api.groq.com/openai/v1",
        "models": "openai",
    },
    {
        "id": "nvidia",
        "name": "NVIDIA NIM",
        "detail": "Hosted Nemotron models",
        "needsKey": True,
        "base": "https://integrate.api.nvidia.com/v1",
        "models": "openai",
    },
    {
        "id": "huggingface",
        "name": "Hugging Face",
        "detail": "Inference router",
        "needsKey": True,
        "base": "https://router.huggingface.co/v1",
        "models": "openai",
    },
]

BY_ID = {provider["id"]: provider for provider in PROVIDERS}


def _read() -> dict:
    try:
        data = json.loads(CONFIG_FILE.read_text())
    except (OSError, ValueError):
        return {}
    return data if isinstance(data, dict) else {}


def _write(data: dict) -> None:
    STATE_DIR.mkdir(parents=True, exist_ok=True)
    CONFIG_FILE.write_text(json.dumps(data, indent=2) + "\n")
    try:
        CONFIG_FILE.chmod(0o600)
    except OSError:
        pass


def current() -> dict:
    """Stored settings with defaults filled in."""
    stored = _read()
    provider = BY_ID.get(str(stored.get("provider") or ""), BY_ID["ollama"])
    return {
        "provider": provider["id"],
        "model": str(stored.get("model") or ""),
        "base": str(stored.get("base") or provider["base"]),
        "apiKey": str(stored.get("apiKey") or ""),
    }


def _probe_ollama(base: str) -> list[str]:
    with urllib.request.urlopen(f"{base.rstrip('/')}/api/tags", timeout=4) as res:
        payload = json.load(res)
    return [item.get("name", "") for item in payload.get("models", []) if item.get("name")]


def _probe_openai(base: str, api_key: str) -> list[str]:
    request = urllib.request.Request(f"{base.rstrip('/')}/models")
    if api_key:
        request.add_header("Authorization", f"Bearer {api_key}")
    with urllib.request.urlopen(request, timeout=6) as res:
        payload = json.load(res)
    items = payload.get("data") if isinstance(payload, dict) else payload
    return [item.get("id", "") for item in items or [] if item.get("id")]


def models(provider_id: str, base: str, api_key: str) -> list[str]:
    """Model ids the provider offers right now; empty when it cannot answer."""
    provider = BY_ID.get(provider_id, BY_ID["ollama"])
    try:
        if provider["models"] == "ollama":
            return sorted(_probe_ollama(base))
        return sorted(_probe_openai(base, api_key))
    except (OSError, ValueError, urllib.error.URLError, TimeoutError):
        return []


def probe(provider_id: str) -> dict:
    """Models a provider would offer, without saving the choice."""
    provider = BY_ID.get(provider_id)
    if not provider:
        return {"provider": provider_id, "base": "", "models": []}
    settings = current()
    api_key = settings["apiKey"] if settings["provider"] == provider["id"] else ""
    base = provider["base"] if settings["provider"] == provider["id"] else provider["base"]
    return {"provider": provider["id"], "base": base, "models": models(provider["id"], base, api_key)}


def describe() -> dict:
    settings = current()
    names = models(settings["provider"], settings["base"], settings["apiKey"])
    return {
        "providers": [
            {
                "id": provider["id"],
                "name": provider["name"],
                "detail": provider["detail"],
                "needsKey": provider["needsKey"],
                "base": provider["base"],
            }
            for provider in PROVIDERS
        ],
        "provider": settings["provider"],
        "model": settings["model"] or (names[0] if names else ""),
        "base": settings["base"],
        "hasKey": bool(settings["apiKey"]),
        "models": names,
    }


def save(payload: dict) -> dict:
    provider = BY_ID.get(str(payload.get("provider") or "ollama"), BY_ID["ollama"])
    stored = _read()
    same = stored.get("provider") == provider["id"]
    # An empty field means "keep what is already stored for this provider".
    api_key = str(payload.get("apiKey") or "").strip() or (stored.get("apiKey", "") if same else "")
    base = str(payload.get("base") or "").strip() or (stored.get("base", "") if same else "") or provider["base"]
    model = str(payload.get("model") or "").strip()
    if not model:
        names = models(provider["id"], base, api_key)
        model = names[0] if names else ""
    _write({"provider": provider["id"], "model": model, "base": base, "apiKey": api_key})
    return describe()


def env() -> dict:
    """Environment the bundled engine expects for the chosen provider."""
    settings = current()
    provider = settings["provider"]
    base = settings["base"].rstrip("/")
    values = {"AI_PROVIDER": provider}
    if settings["model"]:
        values["EXELYN_MODEL"] = settings["model"]
        # Pin every role to the chosen model; otherwise a role falls back to a
        # catalog default the machine may never have pulled.
        for role in ("DEFAULT", "BUILDER", "CHECKER", "RESEARCHER", "THINKER", "PLANNER", "CHATTER", "DECIDER", "VISION"):
            values[f"MODEL_{role}"] = settings["model"]
    if provider == "ollama":
        parsed = urlparse(base if "//" in base else f"//{base}")
        values["OLLAMA_HOST"] = parsed.hostname or "127.0.0.1"
        if parsed.port:
            values["OLLAMA_PORT"] = str(parsed.port)
        if settings["model"]:
            values["OLLAMA_MODEL"] = settings["model"]
    elif provider == "custom":
        values["EXELYN_CUSTOM_BASE_URL"] = base
        if settings["model"]:
            values["EXELYN_CUSTOM_MODEL"] = settings["model"]
        if settings["apiKey"]:
            values["EXELYN_CUSTOM_API_KEY"] = settings["apiKey"]
    elif provider == "huggingface":
        if settings["apiKey"]:
            values["HF_TOKEN"] = settings["apiKey"]
    else:
        key_name = {
            "openrouter": "OPENROUTER_API_KEY",
            "groq": "GROQ_API_KEY",
            "nvidia": "NVIDIA_API_KEY",
        }.get(provider)
        if key_name and settings["apiKey"]:
            values[key_name] = settings["apiKey"]
    return values


def stream_chat(messages: list[dict]):
    """Yield answer text for one chat turn.

    Ask mode has no tools and no agent loop: the same provider and model answer
    the question directly, so nothing is read or written on the user's behalf.
    """
    settings = current()
    provider = BY_ID.get(settings["provider"], BY_ID["ollama"])
    base = settings["base"].rstrip("/")
    model = settings["model"]
    if not model:
        names = models(provider["id"], base, settings["apiKey"])
        model = names[0] if names else ""
    if not model:
        raise ValueError("no model is selected")
    ollama = provider["models"] == "ollama"
    url = f"{base}/api/chat" if ollama else (
        base if base.endswith("/chat/completions") else f"{base}/chat/completions"
    )
    body = json.dumps({"model": model, "messages": messages, "stream": True}).encode()
    request = urllib.request.Request(url, data=body, method="POST")
    request.add_header("Content-Type", "application/json")
    if settings["apiKey"]:
        request.add_header("Authorization", f"Bearer {settings['apiKey']}")
    with urllib.request.urlopen(request, timeout=180) as upstream:
        for raw in upstream:
            line = raw.decode("utf-8", "replace").strip()
            if not line:
                continue
            if ollama:
                try:
                    frame = json.loads(line)
                except ValueError:
                    continue
                piece = (frame.get("message") or {}).get("content") or ""
            else:
                if not line.startswith("data:"):
                    continue
                data = line[5:].strip()
                if data == "[DONE]":
                    break
                try:
                    frame = json.loads(data)
                except ValueError:
                    continue
                choice = (frame.get("choices") or [{}])[0]
                piece = (choice.get("delta") or {}).get("content") or ""
            if piece:
                yield piece
