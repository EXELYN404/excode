#!/usr/bin/env python3
"""Turn the ACP registry into shipped marks and a Kotlin index.

The agent switcher lists every agent the ACP registry publishes, each with its
own mark. Both have to be in the app: the app runs offline, so the list and the
marks are generated here instead of being fetched at runtime.

    python3 scripts/sync-agent-marks.py [--refresh]

Sources, in order: the cached `~/.excode/registry.json`, then the CDN. Marks land
in `android/app/src/main/res/drawable-nodpi/` and
`preview/src/wasmJsMain/composeResources/drawable/` as tinted 64 px PNGs, because
the registry artwork is single-colour SVG built for `currentColor`.
"""

import argparse
import io
import json
import pathlib
import re
import sys
import urllib.parse
import urllib.request

import cairosvg
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
CACHE = pathlib.Path.home() / ".excode"
REGISTRY_URL = "https://cdn.agentclientprotocol.com/registry/v1/latest/registry.json"
USER_AGENT = "Excode/1.3 (+https://github.com/EXELYN404/excode)"
TINT = "#ededed"
SIZE = 64

ANDROID_DRAWABLES = ROOT / "android/app/src/main/res/drawable-nodpi"
PREVIEW_DRAWABLES = ROOT / "preview/src/wasmJsMain/composeResources/drawable"
KOTLIN_INDEX = ROOT / "android/app/src/main/java/com/exelyn/excode/ui/agent/AcpRegistry.kt"
ANDROID_MAP = ROOT / "android/app/src/main/java/com/exelyn/excode/platform/AcpMarks.kt"
PREVIEW_MAP = ROOT / "preview/src/wasmJsMain/kotlin/com/exelyn/excode/preview/AcpMarks.kt"


def fetch(url: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=30) as response:
        return response.read()


def registry(refresh: bool) -> dict:
    cached = CACHE / "registry.json"
    if refresh or not cached.is_file():
        data = json.loads(fetch(REGISTRY_URL))
        CACHE.mkdir(parents=True, exist_ok=True)
        cached.write_text(json.dumps(data, indent=1))
        return data
    return json.loads(cached.read_text())


def mark_id(agent_id: str) -> str:
    return "acp_" + re.sub(r"[^a-z0-9]+", "_", agent_id.lower()).strip("_")


# Vendors publish their own artwork at their own host. The registry only ships
# single-colour SVG, so the colour logo comes from the vendor's icon endpoint and
# the SVG is the fallback for agents that publish nothing fetchable.
BRAND_HOSTS = {
    "amp-acp": "ampcode.com",
    "antigravity-acp": "antigravity.google",
    "auggie": "augmentcode.com",
    "autohand": "autohand.ai",
    "bob": "bob.ibm.com",
    "claude-acp": "claude.com",
    "cline": "cline.bot",
    "codebuddy-code": "codebuddy.cn",
    "codex-acp": "openai.com",
    "cortex-code": "snowflake.com",
    "corust-agent": "corust.ai",
    "crow-cli": "crow-ai.dev",
    "cursor": "cursor.com",
    "deepagents": "langchain.com",
    "devin": "devin.ai",
    "dimcode": "dimagent.cn",
    "dirac": "dirac.run",
    "factory-droid": "factory.ai",
    "fast-agent": "fast-agent.ai",
    "gemini": "geminicli.com",
    "github-copilot-cli": "github.com",
    "gitlab-duo": "gitlab.com",
    "glm-acp-agent": "z.ai",
    "goose": "block.xyz",
    "grok-build": "x.ai",
    "harn": "harnlang.com",
    "junie": "junie.jetbrains.com",
    "kilo": "kilo.ai",
    "kimchi": "kimchi.dev",
    "kimi": "kimi.com",
    "kimi-code": "kimi.com",
    "kiro": "kiro.dev",
    "minimax-code": "agent.minimax.io",
    "minion-code": "minioncode.com",
    "mistral-vibe": "mistral.ai",
    "muse-code": "dev.meta.ai",
    "nova": "compassap.ai",
    "opencode": "opencode.ai",
    "opencode-v2": "opencode.ai",
    "pi-acp": "pi.dev",
    "poolside": "poolside.ai",
    "qoder": "qoder.com",
    "qwen-code": "qwen.ai",
    "sigit": "sigit.dev",
    "stakpak": "stakpak.dev",
    "vtcode": "vtcode.dev",
}

# Agents whose published icon is a banner, a photo or a placeholder: keep the
# registry mark, drawn in the vendor's own colour.
MARK_ONLY = {
    "autohand": "#E8E8E8",
    "corust-agent": "#7C8CFF",
    "goose": "#EDEDED",
    "kilo": "#EDEDED",
    "minion-code": "#9AA4B2",
    "nova": "#8B5CF6",
    "opencode": "#EDEDED",
    "opencode-v2": "#EDEDED",
    "sigit": "#9AA4B2",
    "vtcode": "#22D3EE",
}

INK = {
    "amp-acp": "#EDEDED", "antigravity-acp": "#6C8CFF", "auggie": "#EDEDED",
    "autohand": "#E8E8E8", "bob": "#1C64F2", "claude-acp": "#D97757",
    "cline": "#4B9EFF", "codebuddy-code": "#2E7BF6", "codex-acp": "#10A37F",
    "cortex-code": "#29B5E8", "corust-agent": "#7C8CFF", "crow-cli": "#7C3AED",
    "cursor": "#EDEDED", "deepagents": "#3B82F6", "devin": "#4C6FFF",
    "dimcode": "#EDEDED", "dirac": "#EDEDED", "factory-droid": "#EDEDED",
    "fast-agent": "#FFD24A", "gemini": "#8E75F0", "github-copilot-cli": "#EDEDED",
    "gitlab-duo": "#FC6D26", "glm-acp-agent": "#EDEDED", "goose": "#EDEDED",
    "grok-build": "#EDEDED", "harn": "#4ADE80", "junie": "#4ADE80",
    "kilo": "#EDEDED", "kimchi": "#FF6A3D", "kimi": "#EDEDED", "kimi-code": "#EDEDED",
    "kiro": "#8B5CF6", "minimax-code": "#2B6BFF", "minion-code": "#9AA4B2",
    "mistral-vibe": "#FF7000", "muse-code": "#0866FF", "nova": "#8B5CF6",
    "opencode": "#EDEDED", "opencode-v2": "#EDEDED", "pi-acp": "#EDEDED",
    "poolside": "#3D5AFE", "qoder": "#EDEDED", "qwen-code": "#8B5CF6",
    "sigit": "#9AA4B2", "stakpak": "#0EA5A5", "vtcode": "#22D3EE",
}


def host_of(agent: dict) -> str:
    host = BRAND_HOSTS.get(agent["id"], "")
    if host:
        return host
    for key in ("website", "repository"):
        value = agent.get(key) or ""
        parsed = urllib.parse.urlparse(value).netloc
        if parsed:
            return parsed.replace("www.", "")
    return ""


def vendor_icon(agent: dict):
    """The vendor's own icon at 128 px, cached on disk between runs."""
    host = host_of(agent)
    if not host:
        return None
    cached = CACHE / "brand" / f"{agent['id']}.png"
    if cached.is_file():
        return Image.open(cached).convert("RGBA")
    for url in (
        f"https://www.google.com/s2/favicons?domain={host}&sz=128",
        f"https://icons.duckduckgo.com/ip3/{host}.ico",
    ):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            raw = urllib.request.urlopen(request, timeout=20).read()
            image = Image.open(io.BytesIO(raw)).convert("RGBA")
        except Exception:
            continue
        if image.size[0] < 32:
            continue
        cached.parent.mkdir(parents=True, exist_ok=True)
        image.save(cached)
        return image
    return None


def is_plate(image) -> bool:
    """True when the artwork is a full-bleed tile rather than a bare glyph."""
    width, height = image.size
    corners = [
        image.getpixel((1, 1)), image.getpixel((width - 2, 1)),
        image.getpixel((1, height - 2)), image.getpixel((width - 2, height - 2)),
    ]
    opaque = sum(1 for pixel in corners if pixel[3] > 200)
    box = image.getbbox()
    if box is None:
        return False
    coverage = (box[2] - box[0]) * (box[3] - box[1]) / float(width * height)
    return opaque == 4 and coverage > 0.9


def rounded(image, radius: float = 0.22):
    from PIL import ImageDraw

    mask = Image.new("L", image.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, image.size[0] - 1, image.size[1] - 1), radius=int(image.size[0] * radius), fill=255
    )
    result = image.copy()
    result.putalpha(mask)
    return result


def fit(image, size: int = SIZE):
    """Trim the padding, then place the art on a square canvas with a hair of margin."""
    box = image.getbbox()
    if box:
        image = image.crop(box)
    side = max(image.size)
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    canvas.paste(image, ((side - image.size[0]) // 2, (side - image.size[1]) // 2))
    return canvas.resize((size, size), Image.LANCZOS)


def brand_logo(agent: dict):
    """Colour logo and whether it is a plate, or None when the SVG mark is better."""
    if agent["id"] in MARK_ONLY:
        return None, False
    image = vendor_icon(agent)
    if image is None:
        return None, False
    plate = is_plate(image)
    art = image if plate else fit(image)
    art = art.resize((SIZE, SIZE), Image.LANCZOS)
    if plate:
        art = rounded(art)
    return art, plate


def icon_svg(agent: dict) -> str:
    """Registry artwork uses currentColor; flatten it to the vendor ink."""
    tint = INK.get(agent["id"], TINT)
    cached = CACHE / "icons" / f"{agent['id']}.svg"
    svg = cached.read_text() if cached.is_file() else ""
    if not svg:
        url = agent.get("icon") or ""
        if not url:
            return ""
        svg = fetch(url).decode("utf-8", "replace")
        cached.parent.mkdir(parents=True, exist_ok=True)
        cached.write_text(svg)
    svg = svg.replace("currentColor", tint)
    svg = re.sub(r'fill="(?:#000000|#000|black)"', f'fill="{tint}"', svg)
    svg = re.sub(r'stroke="(?:#000000|#000|black)"', f'stroke="{tint}"', svg)
    if "fill=" not in svg:
        svg = svg.replace("<svg", f'<svg fill="{tint}"', 1)
    return svg


def runtime_of(agent: dict) -> str:
    distribution = agent.get("distribution") or {}
    if distribution.get("npx"):
        return "npx"
    if distribution.get("uvx"):
        return "uvx"
    binary = distribution.get("binary") or {}
    if "linux-aarch64" in binary:
        return "binary"
    return "unpublished"


def supported_of(agent: dict) -> bool:
    return runtime_of(agent) != "unpublished"


def clean(text: str, limit: int = 96) -> str:
    text = re.sub(r"\s+", " ", (text or "").strip())
    if len(text) <= limit:
        return text
    return text[: limit - 1].rstrip(" ,.;:") + "\u2026"


def escape(text: str) -> str:
    return text.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def write_agents(agents: list, api_plates: dict) -> None:
    lines = [
        "package com.exelyn.excode.ui.agent",
        "",
        "/**",
        " * Every agent the ACP registry publishes, generated by",
        " * `scripts/sync-agent-marks.py`. The mark name resolves through",
        " * `ExcodeImages` to the PNG that ships beside this file.",
        " */",
        "data class AcpAgent(",
        "    val id: String,",
        "    val name: String,",
        "    val summary: String,",
        "    val license: String,",
        "    val runtime: String,",
        "    val supported: Boolean,",
        "    val plate: Boolean = false,",
        ") {",
        "    val mark: String get() = \"acp_\" + id.replace('-', '_')",
        "    val meta: String get() = if (license.isBlank()) runtime else \"$license \u00b7 $runtime\"",
        "}",
        "",
        "object AcpRegistry {",
        "    val agents: List<AcpAgent> = listOf(",
    ]
    for agent in agents:
        lines.append(
            "        AcpAgent("
            f'"{escape(agent["id"])}", '
            f'"{escape(agent["name"])}", '
            f'"{escape(clean(agent.get("description", "")))}", '
            f'"{escape(clean(agent.get("license", ""), 32))}", '
            f'"{runtime_of(agent)}", '
            f'{str(supported_of(agent)).lower()}, '
            f'{str(api_plates.get(agent["id"], False)).lower()},'
            "),"
        )
    lines += [
        "    )",
        "",
        "    val supported: List<AcpAgent> get() = agents.filter { it.supported }",
        "    val unpublished: Int get() = agents.count { !it.supported }",
        "",
        "    fun find(id: String): AcpAgent? = agents.firstOrNull { it.id == id }",
        "}",
        "",
    ]
    KOTLIN_INDEX.write_text("\n".join(lines))


def write_maps(agents: list) -> None:
    android = [
        "package com.exelyn.excode.platform",
        "",
        "import com.exelyn.excode.R",
        "",
        "/** Registry marks, generated by `scripts/sync-agent-marks.py`. */",
        "internal val acpMarks: Map<String, Int> = mapOf(",
    ]
    for agent in agents:
        android.append(f'    "{mark_id(agent["id"])}" to R.drawable.{mark_id(agent["id"])},')
    android += [")", ""]
    ANDROID_MAP.write_text("\n".join(android))

    preview = [
        "package com.exelyn.excode.preview",
        "",
        "import androidx.compose.runtime.Composable",
        "import androidx.compose.ui.graphics.painter.Painter",
        "import com.exelyn.excode.preview.resources.Res",
        "import com.exelyn.excode.preview.resources.*",
        "import org.jetbrains.compose.resources.painterResource",
        "",
        "/** Registry marks, generated by `scripts/sync-agent-marks.py`. */",
        "@Composable",
        "internal fun acpMarkPainter(name: String): Painter? = when (name) {",
    ]
    for agent in agents:
        preview.append(f'    "{mark_id(agent["id"])}" -> painterResource(Res.drawable.{mark_id(agent["id"])})')
    preview += ["    else -> null", "}", ""]
    PREVIEW_MAP.write_text("\n".join(preview))


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--refresh", action="store_true", help="re-fetch the registry before generating")
    args = parser.parse_args()

    data = registry(args.refresh)
    agents = sorted(data.get("agents", []), key=lambda a: a["name"].lower())
    if not agents:
        sys.exit("registry is empty")

    ANDROID_DRAWABLES.mkdir(parents=True, exist_ok=True)
    PREVIEW_DRAWABLES.mkdir(parents=True, exist_ok=True)

    missing = []
    api_plates = {}
    for agent in agents:
        name = f"{mark_id(agent['id'])}.png"
        logo, plate = brand_logo(agent)
        if logo is not None:
            for target in (ANDROID_DRAWABLES, PREVIEW_DRAWABLES):
                logo.save(target / name)
            api_plates[agent["id"]] = plate
            continue
        svg = icon_svg(agent)
        if not svg:
            missing.append(agent["id"])
            continue
        for target in (ANDROID_DRAWABLES, PREVIEW_DRAWABLES):
            cairosvg.svg2png(
                bytestring=svg.encode("utf-8"),
                write_to=str(target / name),
                output_width=SIZE,
                output_height=SIZE,
                background_color=None,
            )

    write_agents(agents, api_plates)
    write_maps(agents)

    total = sum(1 for a in agents if supported_of(a))
    print(f"{len(agents)} agents, {total} runnable here, {len(missing)} without artwork")
    if missing:
        print("no artwork: " + ", ".join(missing))


if __name__ == "__main__":
    main()
