# EXCODE v1.1.2 — Android

Security release: the agent workspace is reachable, and every boundary the audit
listed is enforced and covered by a test.

## Package
- `excode-1.1.2-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35
- versionCode 4

## Security
- Agent configuration is validated when it is saved: hosted endpoints must be
  `https`, plain `http` is accepted only on loopback, socket endpoints must live
  in app storage, and a CLI binary must be a path relative to app storage. A
  refused save writes nothing.
- Agent credentials live in the Android Keystore envelope; the key is never
  written to ordinary preferences.
- The agent has its own workspace tab, so the patch review gate is part of the
  normal flow: accept stays disabled unless the target resolves inside the
  project.
- The local channel refuses any peer that is not this app's uid, requires the
  per-run token, and waits for the engine acknowledgement before it queues work.
- Workspace content sent to an agent is fenced with a per-turn nonce, so a file
  cannot close the fence by containing the marker.

## Verification
- 63 unit tests, 0 failures; the Android workflow runs them before it assembles
  the package.
- Static engine check: 12 modules, 28 dispatched methods, 14 allowed events.
- Every pinned model digest re-checked against the publisher.

## Known limitation
This package does not bundle the Lyn core engine. The engine build product is
`libexcode_core.so`, which requires the Lyn toolchain (`lyn build core/lyn`);
that toolchain is not published, so no binary can be produced yet. The editor,
workspace, agent configuration and settings run normally; terminal sessions and
model downloads start working once the engine library is added to the package.

---

# EXCODE v1.1.1 — Android

Launcher icon now uses the original Excode mark.

## Package
- `excode-1.1.1-arm64-v8a.apk`, signed with the Exelyn Research release key
- versionCode 3

## Fixes
- The adaptive launcher icon, the round icon and every legacy mipmap now carry
  the original mark — orange chevron, centre bar, teal chevron — on the same
  `#0E1116` tile as the desktop icon. The placeholder hexagon is gone.
- Mark palette unified across the launcher, the splash and the in-app mark:
  `#FF9E21 → #FF6328`, `#FF7D25`, `#2DE0C9 → #11ABB7`.
- Monochrome layer added for themed icons.

---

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
