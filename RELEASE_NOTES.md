# EXCODE v1.1.0 — Android

Settings surface, splash screen and release visuals.

## Package
- `excode-1.1.0-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35
- versionCode 2

## Settings
- Eleven pages: General, Appearance, Editor, Lyn snippets, Exelyn Shell, Agent,
  Agent presets, Prompts, Userspace, Storage, About
- Controls sized for touch: 56 dp rows, 36 dp segments, 34 dp steppers
- Values persist in `SharedPreferences`; the sheet opens from a 40 dp header entry
- Userspace and toolchain manager folded into the same surface

## Shell and editor
- Splash theme with the Excode mark, edge-to-edge host
- Extra keys bar and PTY sessions unchanged
- Provider list for nine agent endpoints, three one-tap presets

## Preview
- `preview/settings.js` and `preview/settings.css` mirror the app surface
- Deep links: `#settings/agent`, `#settings/shell`, `#settings/userspace`

## Engine
- Lyn core over a local Unix socket: `fs`, `buffer`, `syntax`, `pty`, `agent`,
  `distro`, `support`
- Agent transports: ACP stdio, CLI NDJSON, REST/SSE, Unix socket

## Installation
Download the APK from the release, then install it on the device. The build is
arm64 only.

---

# EXCODE v1.0.0 — Android

First Android release of EXCODE, rebuilt on the Lyn core engine.

## Package
- `excode-1.0.0-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35

## Feature surface
- Full-height workspace tabs: Explorer, Editor, Shell, Agent
- Extra keys bar docked above the keyboard
- Lyn language support: `.lyn` registration, highlighting, completion, snippets
- Integrated PTY shell into the Exelyn userspace
- Universal agent panel with one-tap presets and diff review (Accept / Reject)
- Userspace and toolchain manager

## Engine
- Lyn core over a local Unix socket: `fs`, `buffer`, `syntax`, `pty`, `agent`, `distro`
- Agent transports: ACP stdio, CLI NDJSON, REST/SSE, Unix socket

## Installation
Download the APK from the release, then install it on the device. The build is
arm64 only.

---

# EXCODE v0.1.4

EXCODE v0.1.4 Linux release.

## Installers
- Debian package (.deb), Linux x86_64
- AppImage, Linux x86_64

## Installation
See README.md for automatic installation, step-by-step installation, and source build instructions.
