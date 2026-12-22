#!/usr/bin/env python3
"""Generates the README banner and the four UI showcase SVGs from the repo palette."""
import base64
import io
import pathlib
import re

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "docs"

BG = "#000000"
PANEL = "#0A0A0A"
RAISED = "#101010"
LINE = "#242424"
LINE_SOFT = "#1A1A1A"
FG = "#EDEDED"
MUTED = "#A1A1A1"
SUBTLE = "#878787"
BLUE = "#62A6FF"
PINK = "#F05B8D"
GREEN = "#58C760"
YELLOW = "#F99902"
PURPLE = "#B675F1"
CYAN = "#14CBB7"
RED = "#F56464"
COMMENT = "#7C7C7C"

SANS = "ui-sans-serif,-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif"
MONO = "ui-monospace,'SFMono-Regular',Menlo,Consolas,'Liberation Mono',monospace"

MARK_PATHS = """<path d="M74,220 L219,220 L454,505 L218,804 L73,804 L308,505 Z">
    <linearGradient id="gL" x1="74" y1="220" x2="218" y2="804" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#FFA221"/><stop offset="1" stop-color="#FF5729"/>
    </linearGradient>
  </path>"""


def mark(x, y, size, uid="m"):
    s = size / 1024.0
    return f"""<g transform="translate({x},{y}) scale({s})">
  <path d="M74,220 L219,220 L454,505 L218,804 L73,804 L308,505 Z" fill="url(#{uid}L)"/>
  <path d="M492,347 L532,347 L532,677 L492,677 Z" fill="url(#{uid}B)"/>
  <path d="M950,220 L805,220 L569,505 L805,804 L950,804 L715,505 Z" fill="url(#{uid}R)"/>
</g>"""


def defs(uid="m"):
    return f"""<defs>
  <linearGradient id="{uid}L" x1="74" y1="220" x2="218" y2="804" gradientUnits="userSpaceOnUse">
    <stop offset="0" stop-color="#FFA221"/><stop offset="1" stop-color="#FF5729"/>
  </linearGradient>
  <linearGradient id="{uid}B" x1="512" y1="347" x2="512" y2="677" gradientUnits="userSpaceOnUse">
    <stop offset="0" stop-color="#FFAE20"/><stop offset="1" stop-color="#FF4D2A"/>
  </linearGradient>
  <linearGradient id="{uid}R" x1="950" y1="220" x2="805" y2="804" gradientUnits="userSpaceOnUse">
    <stop offset="0" stop-color="#2EE3CA"/><stop offset="1" stop-color="#0CA1B3"/>
  </linearGradient>
</defs>"""


LOCKUP = ROOT / "preview" / "assets" / "excode" / "wordmark-dark.png"


def build_lockup(width=900):
    """Crops the original lockup to its ink box and stores a README-sized copy."""
    im = Image.open(LOCKUP).convert("RGBA")
    im = im.crop(im.getbbox())
    height = round(im.height * width / im.width)
    im = im.resize((width, height), Image.LANCZOS)
    target = OUT / "showcase" / "lockup.png"
    im.save(target, optimize=True)
    return target


def wordmark(x, y, width, path=None):
    data = base64.b64encode((path or OUT / "showcase" / "lockup.png").read_bytes()).decode()
    im = Image.open(path or OUT / "showcase" / "lockup.png")
    height = width * im.height / im.width
    return (f'<image x="{x}" y="{y}" width="{width}" height="{height:.1f}" '
            f'href="data:image/png;base64,{data}"/>')


def text(x, y, value, size=12, fill=FG, family=SANS, weight=400, anchor="start", spacing="0"):
    return (f'<text x="{x}" y="{y}" font-family="{family}" font-size="{size}" fill="{fill}" '
            f'font-weight="{weight}" text-anchor="{anchor}" letter-spacing="{spacing}" '
            f'xml:space="preserve">{value}</text>')


def rect(x, y, w, h, r=0, fill="none", stroke="none", sw=1, opacity=None):
    o = f' opacity="{opacity}"' if opacity is not None else ""
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" '
            f'stroke="{stroke}" stroke-width="{sw}"{o}/>')


def circle(cx, cy, r, fill=FG, stroke="none"):
    return f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" stroke="{stroke}"/>'


def heart(x, y, s=12, color=FG):
    k = s / 24.0
    return (f'<g transform="translate({x},{y}) scale({k})" fill="none" stroke="{color}" '
            f'stroke-width="2" stroke-linecap="round" stroke-linejoin="round">'
            f'<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21.2l8.8-8.8a5.5 5.5 0 0 0 0-7.8z"/></g>')


# ── banner ───────────────────────────────────────────────────────────────────

def banner():
    w, h = 1600, 420
    body = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">',
            defs("b"),
            rect(0, 0, w, h, 0, "#09090B"),
            f'<ellipse cx="240" cy="120" rx="320" ry="220" fill="#FF5729" opacity="0.10"/>',
            f'<ellipse cx="1380" cy="330" rx="300" ry="220" fill="#0CA1B3" opacity="0.10"/>',
            rect(0, 0, w, h, 0, "none", "#1F1F1F"),
            wordmark(96, 116, 520),
            text(100, 282, "Agent-first code workspace for Android", 30, MUTED, SANS, 500),
            text(100, 320, "Native Compose interface  ·  Lyn core engine  ·  Exelyn userspace PTY", 19, SUBTLE),
            rect(100, 348, 214, 34, 8, "none", "#2A2A2A"),
            heart(116, 358, 13, MUTED),
            text(140, 370, "Support Exelyn Research", 14, MUTED, SANS, 500),
            text(1440, 358, "EXELYN RESEARCH", 14, SUBTLE, SANS, 600, "end", "3"),
            "</svg>"]
    (OUT / "banner.svg").write_text("\n".join(body))


# ── phone chrome ─────────────────────────────────────────────────────────────

W, H = 440, 900


def phone(inner, title_right=None):
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
             defs("p"),
             rect(0, 0, W, H, 0, BG),
             # titlebar
             rect(0, 0, W, 44, 0, BG),
             rect(0, 43, W, 1, 0, LINE),
             mark(12, 13, 18, "p"),
             text(38, 29, "Excode", 13, FG, SANS, 600),
             rect(150, 11, 132, 22, 11, "#141414", "#242424"),
             f'<circle cx="162" cy="22" r="3" fill="{GREEN}"/>',
             text(171, 26, "userspace ready", 9.5, MUTED),
             rect(288, 9, 96, 26, 8, "none", LINE),
             heart(298, 16, 12, MUTED),
             text(316, 27, "Support", 10.5, MUTED, SANS, 500),
             ]
    parts += inner
    parts.append("</svg>")
    return "\n".join(parts)


def statusbar(left="main", mid="Lyn   Ln 12, Col 3", right="UTF-8"):
    return [rect(0, H - 26, W, 26, 0, "#050505"),
            rect(0, H - 26, W, 1, 0, LINE),
            text(14, H - 9, left, 10, SUBTLE, MONO),
            text(W / 2, H - 9, mid, 10, SUBTLE, MONO, 400, "middle"),
            text(W - 14, H - 9, right, 10, SUBTLE, MONO, 400, "end")]


def extra_keys():
    keys = ["Tab", "Ctrl", "Esc", "←", "↑", "↓", "→", "{", "}", "(", ")", "[", "]", ";", ":", "=", '"', "'", "/", "|", "~"]
    out = [rect(0, H - 68, W, 40, 0, "#060606"), rect(0, H - 68, W, 1, 0, LINE)]
    x = 8
    for k in keys:
        w = 30 if len(k) > 1 else 22
        out.append(rect(x, H - 62, w, 28, 6, RAISED, LINE_SOFT))
        out.append(text(x + w / 2, H - 43, k, 10.5, MUTED, MONO, 400, "middle"))
        x += w + 4
        if x > W - 34:
            break
    return out


# ── screens ──────────────────────────────────────────────────────────────────

def home():
    b = []
    b += [wordmark(140, 88, 160)]
    b += [text(W / 2, 192, "Start a task with your agent,", 11.5, MUTED, SANS, 400, "middle")]
    b += [text(W / 2, 207, "or open a local project.", 11.5, MUTED, SANS, 400, "middle")]

    y = 240
    b += [text(18, y, "AGENT", 9.5, SUBTLE, SANS, 600, "start", "1.2")]
    b += [rect(14, y + 10, W - 28, 52, 12, RAISED, LINE)]
    b += [rect(26, y + 22, 28, 28, 8, "#151515", "#2A2A2A")]
    b += [mark(32, y + 28, 16, "p")]
    b += [text(64, y + 32, "Exelyn Agent", 12.5, FG, SANS, 600)]
    b += [text(64, y + 47, "built-in · zero setup", 10, SUBTLE, MONO)]
    b += [text(W - 32, y + 40, "⌄", 13, SUBTLE, SANS, 400, "middle")]

    y = 322
    b += [text(18, y, "PROJECT", 9.5, SUBTLE, SANS, 600, "start", "1.2")]
    b += [rect(14, y + 10, W - 28, 52, 12, RAISED, LINE)]
    b += [rect(26, y + 24, 24, 24, 6, "none", "#2A2A2A")]
    b += [text(64, y + 32, "~/excode", 12.5, FG, SANS, 600)]
    b += [text(64, y + 47, "core · android · preview", 10, SUBTLE, MONO)]

    y = 404
    b += [rect(14, y, (W - 34) / 2, 42, 10, FG)]
    b += [text(14 + (W - 34) / 4, y + 26, "+   New Lyn Project", 11.5, "#000", SANS, 600, "middle")]
    b += [rect(W / 2 + 3, y, (W - 34) / 2, 42, 10, "none", LINE)]
    b += [text(W / 2 + 3 + (W - 34) / 4, y + 26, "Open Folder", 11.5, FG, SANS, 500, "middle")]
    b += [rect(14, y + 50, (W - 34) / 2, 42, 10, "none", LINE)]
    b += [text(14 + (W - 34) / 4, y + 76, "Configure Agent", 11.5, FG, SANS, 500, "middle")]
    b += [rect(W / 2 + 3, y + 50, (W - 34) / 2, 42, 10, "none", LINE)]
    b += [text(W / 2 + 3 + (W - 34) / 4, y + 76, "Open Shell", 11.5, FG, SANS, 500, "middle")]

    y = 522
    b += [text(18, y, "RECENT SESSIONS", 9.5, SUBTLE, SANS, 600, "start", "1.2")]
    sessions = [("Bounded PTY read loop", "pty.lyn · 12m ago"),
                ("Lyn syntax highlighting", "src/components/editor · 2h ago"),
                ("Exelyn userspace bootstrap", "android/ · yesterday")]
    for i, (title, meta) in enumerate(sessions):
        top = y + 12 + i * 56
        b += [rect(14, top, W - 28, 48, 10, PANEL, LINE)]
        b += [rect(26, top + 13, 22, 22, 6, "none", "#2A2A2A")]
        b += [text(64, top + 20, title, 11.5, FG, SANS, 500)]
        b += [text(64, top + 35, meta, 9.5, SUBTLE, MONO)]

    b += [rect(14, 726, W - 28, 62, 12, PANEL, LINE)]
    b += [text(28, 750, "Ask about this workspace", 11.5, SUBTLE)]
    b += [rect(28, 760, 62, 20, 6, RAISED, LINE_SOFT)]
    b += [text(40, 774, "+  Agent", 9.5, MUTED, SANS, 500)]
    b += [circle(W - 38, 758, 13, FG)]
    b += [text(W - 38, 762, "↑", 12, "#000", SANS, 600, "middle")]
    b += statusbar("main", "Lyn   Ln 1, Col 1", "UTF-8")
    return phone(b)


def editor():
    b = []
    b += [rect(0, 44, W, 34, 0, PANEL), rect(0, 77, W, 1, 0, LINE)]
    b += [rect(10, 52, 108, 22, 6, "#161616", "#2A2A2A")]
    b += [text(22, 67, "main.lyn", 10.5, FG, MONO)]
    b += [text(104, 67, "×", 9, SUBTLE)]
    b += [text(130, 67, "ipc.lyn", 10.5, SUBTLE, MONO)]

    b += [text(16, 96, "core / lyn / main.lyn", 9.5, SUBTLE, MONO)]
    b += [rect(0, 106, W, H - 106 - 68, 0, PANEL)]

    code = [
        ("1", "mod ipc", [("mod", PINK), (" ipc", FG)]),
        ("2", "", []),
        ("3", "pub const VERSION: str = \"1.3.0\"", [("pub const ", PINK), ("VERSION", FG), (": ", FG), ("str", BLUE), (" = ", PINK), ("\"1.3.0\"", GREEN)]),
        ("4", "", []),
        ("5", "pub fn dispatch(frame: ipc::Frame) -> ipc::Reply {", [("pub fn ", PINK), ("dispatch", PURPLE), ("(frame: ", FG), ("ipc::Frame", BLUE), (") -> ", FG), ("ipc::Reply", BLUE), (" {", FG)]),
        ("6", "    match frame.method {", [("    match", PINK), (" frame.method {", FG)]),
        ("7", "        \"fs.list\" => fs::list(frame.params),", [("        ", FG), ("\"fs.list\"", GREEN), (" => ", PINK), ("fs::list", PURPLE), ("(frame.params),", FG)]),
        ("8", "        \"pty.open\" => pty::open(frame.params),", [("        ", FG), ("\"pty.open\"", GREEN), (" => ", PINK), ("pty::open", PURPLE), ("(frame.params),", FG)]),
        ("9", "        \"support.info\" => support::info(frame.params),", [("        ", FG), ("\"support.info\"", GREEN), (" => ", PINK), ("support::info", PURPLE), ("(frame.params),", FG)]),
        ("10", "        _ => ipc::Reply::error(\"unknown_method\"),", [("        _ => ", FG), ("ipc::Reply::error", PURPLE), ("(", FG), ("\"unknown_method\"", GREEN), ("),", FG)]),
        ("11", "    }", [("    }", FG)]),
        ("12", "}", [("}", FG)]),
        ("13", "", []),
        ("14", "// every reply is one line of JSON on the socket", [("// every reply is one line of JSON on the socket", COMMENT)]),
        ("15", "fn reply(id: i64, body: Map) -> ipc::Reply {", [("fn ", PINK), ("reply", PURPLE), ("(id: ", FG), ("i64", BLUE), (", body: ", FG), ("Map", BLUE), (") -> ", FG), ("ipc::Reply", BLUE), (" {", FG)]),
        ("16", "    return ipc::Reply { id, body }", [("    return ", PINK), ("ipc::Reply", BLUE), (" { id, body }", FG)]),
        ("17", "}", [("}", FG)]),
        ("18", "", []),
    ]
    y = 130
    for num, _, spans in code:
        b += [text(30, y, num, 10, "#3A3A3A", MONO, 400, "end")]
        x = 42
        for txt, color in spans:
            b += [text(x, y, txt.replace("<", "&lt;").replace(">", "&gt;").replace("&", "&amp;").replace("&amp;lt;", "&lt;").replace("&amp;gt;", "&gt;"), 10.5, color, MONO)]
            x += len(txt) * 6.3
        y += 20

    b += [rect(0, H - 68, W, 40, 0, "#060606"), rect(0, H - 68, W, 1, 0, LINE)]
    keys = ["Tab", "Ctrl", "Esc", "←", "↑", "↓", "→", "{", "}", "(", ")", "[", "]", ";", ":", "=", '"', "/", "|", "~"]
    x = 8
    for k in keys:
        w = 30 if len(k) > 1 else 22
        b += [rect(x, H - 62, w, 28, 6, RAISED, LINE_SOFT)]
        b += [text(x + w / 2, H - 43, k, 10.5, MUTED, MONO, 400, "middle")]
        x += w + 4
    b += statusbar("main", "Lyn   Ln 9, Col 30", "UTF-8")
    return phone(b)


def shell():
    b = []
    b += [rect(0, 44, W, 32, 0, PANEL), rect(0, 75, W, 1, 0, LINE)]
    b += [text(16, 64, "EXELYN SHELL", 9.5, MUTED, SANS, 600, "start", "1.2")]
    b += [circle(112, 60, 3, GREEN)]
    b += [text(122, 64, "ash · aarch64", 9.5, SUBTLE, MONO)]
    b += [text(W - 16, 64, "＋  ×", 10, SUBTLE, MONO, 400, "end")]

    lines = [
        ("/exelyn/home/project", MUTED, MONO),
        ("$ lyn build", FG, MONO),
        ("  compiling excode-core v1.3.0 (aarch64-linux-android)", SUBTLE, MONO),
        ("  region allocator · 8 modules · 412 KB text", SUBTLE, MONO),
        ("  ✓ excode-core", GREEN, MONO),
        ("$ lyn run main.lyn", FG, MONO),
        ("  excode-core 1.3.0 · userspace aarch64 · ash 1.36", SUBTLE, MONO),
        ("  listening · core.sock", SUBTLE, MONO),
        ("$ lyn test core/lyn", FG, MONO),
        ("  buffer_test  12 passed", GREEN, MONO),
        ("  syntax_test   9 passed", GREEN, MONO),
        ("  support_test  3 passed", GREEN, MONO),
        ("$ ", FG, MONO),
    ]
    y = 110
    for value, color, fam in lines:
        b += [text(16, y, value, 10.5, color, fam)]
        y += 21
    b += [rect(30, 350, 7, 12, 1, MUTED)]

    b += [rect(0, 396, W, 1, 0, LINE_SOFT)]
    b += [text(16, 418, "SESSION", 9.5, SUBTLE, SANS, 600, "start", "1.2")]
    rows = [("pty.lyn", "session · 2 fds"), ("agent.lyn", "stdio · acp"), ("distro.lyn", "packages · 34 MB")]
    y = 436
    for name, meta in rows:
        b += [rect(14, y, W - 28, 40, 9, PANEL, LINE)]
        b += [text(28, y + 18, name, 11, FG, MONO)]
        b += [text(28, y + 32, meta, 9.5, SUBTLE, MONO)]
        y += 48

    b += extra_keys()
    b += statusbar("shell", "PID 4021 · ash", "aarch64")
    return phone(b)


def agent():
    b = []
    b += [rect(0, 44, W, 32, 0, PANEL), rect(0, 75, W, 1, 0, LINE)]
    b += [mark(14, 50, 16, "p")]
    b += [text(40, 64, "Exelyn Agent", 11.5, FG, SANS, 600)]
    b += [rect(128, 51, 74, 20, 10, "#141414", "#2A2A2A")]
    b += [text(165, 65, "built-in", 9, MUTED, MONO, 400, "middle")]
    b += [text(W - 16, 64, "⋯", 12, SUBTLE, SANS, 400, "end")]

    b += [text(16, 104, "YOU", 9, SUBTLE, SANS, 600, "start", "1.2")]
    b += [text(16, 122, "Add a bounded read loop to the PTY bridge", 11.5, FG, SANS)]
    b += [text(16, 152, "AGENT", 9, SUBTLE, SANS, 600, "start", "1.2")]
    b += [text(16, 170, "Reading pty.lyn and the session registry.", 11.5, MUTED, SANS)]
    b += [rect(14, 184, W - 28, 28, 8, RAISED, LINE_SOFT)]
    b += [text(26, 202, "read_file", 10, CYAN, MONO)]
    b += [text(96, 202, "pty.lyn", 10, MUTED, MONO)]
    b += [text(W - 26, 202, "✓", 10, GREEN, MONO, 400, "end")]

    b += [text(16, 236, "Patching the reader", 11.5, FG, SANS)]
    b += [rect(14, 250, W - 28, 148, 10, PANEL, LINE)]
    b += [rect(14, 250, W - 28, 26, 10, "#141414"), rect(14, 264, W - 28, 12, 0, "#141414")]
    b += [text(26, 268, "pty.lyn", 10, MUTED, MONO)]
    b += [text(W - 26, 268, "+4 −4", 9.5, SUBTLE, MONO, 400, "end")]
    diff = [("−", "    let n = fd.read(buf)", RED, "#2A1010"),
            ("−", "    if n > 0 { emit(buf) }", RED, "#2A1010"),
            ("+", "    loop {", GREEN, "#0E2412"),
            ("+", "        let n = fd.read(buf[0..4096])", GREEN, "#0E2412"),
            ("+", "        if n == 0 { break }", GREEN, "#0E2412"),
            ("+", "        emit(buf[0..n])", GREEN, "#0E2412")]
    y = 288
    for sign, code, color, bg in diff:
        b += [rect(14, y - 12, W - 28, 18, 0, bg)]
        b += [text(26, y, sign, 10, color, MONO)]
        b += [text(40, y, code, 9.5, FG, MONO)]
        y += 18

    b += [rect(14, 414, (W - 34) / 2, 40, 10, "none", LINE)]
    b += [text(14 + (W - 34) / 4, 439, "Reject", 11.5, MUTED, SANS, 500, "middle")]
    b += [rect(W / 2 + 3, 414, (W - 34) / 2, 40, 10, FG)]
    b += [text(W / 2 + 3 + (W - 34) / 4, 439, "Accept", 11.5, "#000", SANS, 600, "middle")]

    b += [rect(14, 480, W - 28, 1, 0, LINE_SOFT)]
    b += [text(16, 508, "TOOLS", 9, SUBTLE, SANS, 600, "start", "1.2")]
    tools = [("write_file", "pty.lyn"), ("run_tests", "core/lyn"), ("shell", "lyn build")]
    y = 522
    for name, arg in tools:
        b += [rect(14, y, W - 28, 34, 8, PANEL, LINE)]
        b += [text(26, y + 22, name, 10, CYAN, MONO)]
        b += [text(110, y + 22, arg, 10, SUBTLE, MONO)]
        b += [text(W - 26, y + 22, "done", 9, GREEN, MONO, 400, "end")]
        y += 42

    b += [rect(14, 726, W - 28, 62, 12, PANEL, LINE)]
    b += [text(28, 750, "Reply to Exelyn Agent", 11.5, SUBTLE)]
    b += [text(28, 774, "Tab  Ctrl  Esc   ← ↑ ↓ →", 9, "#4A4A4A", MONO)]
    b += [circle(W - 38, 758, 13, FG)]
    b += [text(W - 38, 762, "↑", 12, "#000", SANS, 600, "middle")]
    b += statusbar("agent", "diff ready · 1 file", "ACP")
    return phone(b)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "showcase").mkdir(exist_ok=True)
    build_lockup()
    banner()
    (OUT / "showcase" / "home.svg").write_text(home())
    (OUT / "showcase" / "editor.svg").write_text(editor())
    (OUT / "showcase" / "shell.svg").write_text(shell())
    (OUT / "showcase" / "agent.svg").write_text(agent())
    print("generated banner + 4 showcase screens")


if __name__ == "__main__":
    main()
