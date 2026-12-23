#!/usr/bin/env python3
"""Render the vendor artwork from the design sources into app drawables.

The design carries every provider and agent logo as an SVG in
`design/web-mock/assets/brands`. Android cannot read SVG, and Compose resources
for the browser build need PNG too, so this renders both targets from one source.

Marks drawn with `currentColor` have no palette of their own. They ship twice: as
white glyphs for dark surfaces, and as `_dark` glyphs for the light plate the
vendors publish them on.

    pip install cairosvg
    scripts/sync-brands.py
"""
import os
from xml.sax.saxutils import escape

import cairosvg

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "design/web-mock/assets/brands")
OUT_DIRS = [
    os.path.join(ROOT, "android/app/src/main/res/drawable-nodpi"),
    os.path.join(ROOT, "preview/src/wasmJsMain/composeResources/drawable"),
]
SIZE = 192

# name in the app -> (file in the design, needs a light plate)
BRANDS = {
    "anthropic": ("anthropic.svg", True),
    "openai": ("openai.svg", True),
    "nvidia": ("nvidia-color.svg", False),
    "gemini": ("gemini-color.svg", False),
    "openrouter": ("openrouter-color.svg", False),
    "mistral": ("mistral-color.svg", False),
    "deepseek": ("deepseek-color.svg", False),
    "groq": ("groq.svg", True),
    "cohere": ("cohere-color.svg", False),
    "xai": ("xai.svg", True),
    "ollama": ("ollama.svg", True),
    "lmstudio": ("lmstudio.svg", True),
    "vllm": ("vllm-color.svg", False),
    "claude": ("claude-color.svg", False),
    "opencode": ("opencode.svg", True),
}
FOREGROUND = {"white": "#FFFFFF", "dark": "#111111"}

# Marks drawn as a single path carry the vendor's tint on dark surfaces, the way
# the reference sets them with a mask.
TINTS = {
    "openai": "#FFFFFF",
    "anthropic": "#FFFFFF",
    "groq": "#F55036",
    "openrouter": "#6467F2",
    "xai": "#FFFFFF",
    "ollama": "#FFFFFF",
    "lmstudio": "#FFFFFF",
    "opencode": "#FFFFFF",
}


def render(svg: str, color: str, out: str) -> None:
    body = open(os.path.join(SRC, svg), encoding="utf-8").read()
    body = body.replace('fill="currentColor"', f'fill="{color}"')
    cairosvg.svg2png(bytestring=body.encode(), write_to=out, output_width=SIZE, output_height=SIZE)


def main() -> None:
    for target in OUT_DIRS:
        os.makedirs(target, exist_ok=True)
        for name, (svg, plate) in BRANDS.items():
            white = "white" if plate else None
            if plate:
                render(svg, FOREGROUND["white"], os.path.join(target, f"brand_{name}.png"))
                render(svg, FOREGROUND["dark"], os.path.join(target, f"brand_{name}_dark.png"))
            else:
                render(svg, FOREGROUND["white"], os.path.join(target, f"brand_{name}.png"))
            tint = TINTS.get(name)
            if tint:
                render(svg, tint, os.path.join(target, f"brand_{name}_tint.png"))
            if plate:
                print(f"brand_{name}: white + dark" + (" + tint" if tint else ""))
            else:
                print(f"brand_{name}: colour" + (" + tint" if tint else ""))


if __name__ == "__main__":
    main()
