#!/usr/bin/env python3
"""Build the UI gallery from renders of the app's own composables.

The gallery is the only UI review surface for the Android build. It carries no
interface code of its own: every image is a PNG produced by `ScreenShots.kt`,
which composes the same Kotlin screens the APK ships, so approving a gallery
screen approves the APK.

    android$ gradle app:testDebugUnitTest --tests com.exelyn.excode.ScreenShots
    python3 scripts/build-gallery.py
    python3 -m http.server 12000 --directory build/gallery
"""
import hashlib
import json
import os
import shutil
import subprocess
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = os.path.join(ROOT, "android/app/build/screenshots")
OUT = os.path.join(ROOT, "build/gallery")
FONTS = os.path.join(ROOT, "design/web-mock/assets/fonts")

SCREENS = {
    # first run
    "welcome": ("First run", "Entry: workspace, project and agent on one screen"),
    "connect-template": ("First run", "Agent template: bundled engine or a local CLI"),
    "connect-provider": ("First run", "Provider, model and key"),
    # workspace panes
    "workspace-home": ("Workspace", "Home: greeting, composer, agent state"),
    "home-attachments": ("Workspace", "Composer with attached files"),
    "home-thread": ("Workspace", "Thread: user turn and agent answer"),
    "home-ask": ("Workspace", "Composer in Ask mode"),
    "workspace-explorer": ("Workspace", "Explorer: lazy directory tree"),
    "workspace-editor": ("Workspace", "Editor: Lyn syntax, gutter, tabs"),
    "workspace-editor-completions": ("Workspace", "Editor: Lyn completion card"),
    "workspace-shell": ("Workspace", "Exelyn Shell: pty output, extra keys"),
    "workspace-agent": ("Workspace", "Agent: conversation and diff review"),
    # sheets
    "sheet-agent": ("Sheets", "Agent switcher: ACP agents and providers"),
    "sheet-agent-providers": ("Sheets", "Agent switcher: transport templates and providers"),
    "sheet-run": ("Sheets", "Model and agent for this chat"),
    "sheet-model": ("Sheets", "Model picker: local engine and provider models"),
    "sheet-folder": ("Sheets", "Project folder: local workspace"),
    "sheet-github": ("Sheets", "Connect GitHub: identity, token, repository"),
    "sheet-repo": ("Sheets", "Project context: repository"),
    "sheet-repo-branch": ("Sheets", "Project context: branch"),
    "sheet-agent-config": ("Sheets", "Configure agent: endpoint or binary, transport"),
    "sheet-agent-setup": ("Sheets", "Agent sign-in"),
    "sheet-new-file": ("Sheets", "New file path"),
    # overlays
    "drawer-sessions": ("Overlays", "Sessions drawer"),
    # settings
    "settings": ("Settings", "Index"),
    "settings-display": ("Settings", "Display: scale, type, rhythm"),
    "settings-editor": ("Settings", "Editor: Lyn language and behaviour"),
    "settings-shell": ("Settings", "Exelyn Shell: terminal and extra keys"),
    "settings-agent": ("Settings", "Agent: transport, model, attachments"),
    "settings-toolchain": ("Settings", "Toolchain: userspace, compiler, packages"),
    "settings-about": ("Settings", "About: version, engine, support"),
}
ORDER = list(SCREENS)

# The gallery hosts the reference design and the parity page as well, so a review
# link keeps working across rebuilds.
LINKS = {"mock": "design/web-mock", "compare": "design/parity"}


def commit():
    try:
        return subprocess.check_output(
            ["git", "-C", ROOT, "rev-parse", "--short", "HEAD"], text=True
        ).strip()
    except (OSError, subprocess.CalledProcessError):
        return "unknown"


def collect():
    manifest = os.path.join(SHOTS, "manifest.jsonl")
    if not os.path.exists(manifest):
        raise SystemExit("no renders yet: run the ScreenShots test first")
    entries = [json.loads(line) for line in open(manifest) if line.strip()]
    seen, rows = set(), []
    for entry in entries:
        if entry["name"] in seen or entry["name"] not in SCREENS:
            continue
        seen.add(entry["name"])
        group, detail = SCREENS[entry["name"]]
        source = os.path.join(SHOTS, entry["name"] + ".png")
        digest = hashlib.sha256(open(source, "rb").read()).hexdigest()
        rows.append(
            {
                "name": entry["name"],
                "group": group,
                "detail": detail,
                "width": entry["width"],
                "height": entry["height"],
                "version": entry["version"],
                "profile": entry["profile"],
                "sha256": digest,
            }
        )
    rows.sort(key=lambda row: ORDER.index(row["name"]))
    return rows


def style():
    return """
@font-face{font-family:'Geist Sans';src:url('fonts/GeistSans-Variable.woff2') format('woff2');font-weight:100 900}
@font-face{font-family:'Geist Mono';src:url('fonts/GeistMono-Variable.woff2') format('woff2');font-weight:100 900}
:root{--bg:#000;--panel:#0b0b0b;--line:#202020;--fg:#ededed;--muted:#a1a1a1;--accent:#f05b8d}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--fg);font:14px/1.5 'Geist Sans',system-ui,sans-serif}
header{padding:28px 32px 20px;border-bottom:1px solid var(--line)}
h1{margin:0 0 6px;font-size:20px;font-weight:600;letter-spacing:-.3px}
p.lede{margin:0;color:var(--muted);max-width:78ch}
code{font-family:'Geist Mono',monospace;font-size:12px;color:#cfcfcf}
.meta{margin-top:14px;display:flex;flex-wrap:wrap;gap:8px}
.chip{border:1px solid var(--line);border-radius:999px;padding:3px 10px;font-size:11px;color:var(--muted);
  font-family:'Geist Mono',monospace;text-decoration:none}
.chip.link{color:var(--fg);border-color:#3a3a3a}
.chip.link:hover{background:#ffffff12}
main{display:grid;grid-template-columns:minmax(240px,300px) 1fr;gap:0;min-height:calc(100vh - 150px)}
nav{border-right:1px solid var(--line);padding:16px 12px;display:flex;flex-direction:column;gap:18px}
nav h2{margin:0 0 6px;font-size:10px;letter-spacing:1.2px;text-transform:uppercase;color:var(--muted)}
nav a{display:block;padding:7px 10px;border-radius:7px;color:var(--fg);text-decoration:none;font-size:13px}
nav a span{display:block;color:var(--muted);font-size:11px}
nav a:hover{background:#ffffff10}
nav a.on{background:#ffffff14;box-shadow:inset 2px 0 0 var(--accent)}
.stage{padding:26px;display:flex;justify-content:center;align-items:flex-start}
figure{margin:0;max-width:412px;width:100%}
figure img{width:100%;border-radius:22px;border:1px solid #1c1c1c;box-shadow:0 24px 60px #0009;display:block}
figcaption{margin-top:12px;color:var(--muted);font-size:12px;font-family:'Geist Mono',monospace}
.empty{padding:40px;color:var(--muted)}
"""


def script():
    return """
const shots = [...document.querySelectorAll('[data-shot]')];
function show(name) {
  shots.forEach(s => { s.style.display = s.dataset.shot === name ? '' : 'none'; });
  document.querySelectorAll('nav a').forEach(a =>
    a.classList.toggle('on', a.dataset.target === name));
}
document.querySelectorAll('nav a').forEach(a =>
  a.addEventListener('click', e => { e.preventDefault(); show(a.dataset.target);
    history.replaceState(null, '', '#' + a.dataset.target); }));
show((location.hash || '#workspace-home').slice(1));
"""


def html(rows):
    groups = {}
    for row in rows:
        groups.setdefault(row["group"], []).append(row)
    nav, figures = [], []
    for group, entries in groups.items():
        nav.append(f"<h2>{group}</h2>")
        for entry in entries:
            nav.append(
                f'<a href="#{entry["name"]}" data-target="{entry["name"]}">{entry["name"]}'
                f'<span>{entry["detail"]}</span></a>'
            )
            figures.append(
                f'<figure data-shot="{entry["name"]}">'
                f'<img src="shots/{entry["name"]}.png" width="{entry["width"]}" '
                f'height="{entry["height"]}" alt="{entry["name"]}">'
                f"<figcaption>{entry['name']} · {entry['width']}×{entry['height']} px · "
                f"sha256 {entry['sha256'][:12]}</figcaption></figure>"
            )
    first = rows[0] if rows else None
    profile = first["profile"] if first else ""
    version = first["version"] if first else ""
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Excode UI gallery</title><style>{style()}</style></head>
<body>
<header>
  <h1>Excode for Android — UI gallery</h1>
  <p class="lede">Every screen below is rendered by <code>ScreenShots.kt</code> from the
  composables the APK ships. There is no second implementation: approving a screen here
  approves the same code, so the gallery cannot drift from the app. Renders are
  produced by the build, not drawn by hand.</p>
  <div class="meta">
    <span class="chip">version {version}</span>
    <span class="chip">commit {commit()}</span>
    <span class="chip">profile {profile}</span>
    <span class="chip">{next(iter(rows))["width"]}×{next(iter(rows))["height"]} px</span>
    <a class="chip link" href="https://github.com/EXELYN404/excode/releases/download/v{version}-android/excode-{version}-arm64-v8a.apk">APK {version}</a>
  </div>
</header>
<main><nav>{''.join(nav)}</nav><div class="stage">{
        ''.join(figures) if figures else '<p class="empty">No renders found.</p>'
    }</div></main>
<script>{script()}</script>
</body></html>
"""


def main():
    rows = collect()
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    os.makedirs(os.path.join(OUT, "shots"))
    os.makedirs(os.path.join(OUT, "fonts"), exist_ok=True)
    for row in rows:
        shutil.copy2(os.path.join(SHOTS, row["name"] + ".png"), os.path.join(OUT, "shots"))
    for face in ("GeistSans-Variable.woff2", "GeistMono-Variable.woff2"):
        source = os.path.join(FONTS, face)
        if os.path.exists(source):
            shutil.copy2(source, os.path.join(OUT, "fonts"))
    for name, source in LINKS.items():
        os.symlink(os.path.join(ROOT, source), os.path.join(OUT, name))
    open(os.path.join(OUT, "index.html"), "w").write(html(rows))
    open(os.path.join(OUT, "manifest.json"), "w").write(
        json.dumps({"commit": commit(), "built": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
                    "screens": rows}, indent=2)
    )
    print(f"gallery: {len(rows)} screens in {OUT}")


if __name__ == "__main__":
    main()
