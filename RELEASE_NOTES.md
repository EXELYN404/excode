# EXCODE v1.3.3 — Android

The agent surface is now one flow for every agent, and the transcript renders
code the way the editor does.

## Package
- `excode-1.3.3-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35
- versionCode 9

## Agents
- The ACP catalogue carries 46 agents with vendor artwork; 44 run on device. Each
  row shows the vendor mark at its own plate or ink colour.
- One setup sheet replaces the per-agent forms. It reads the agent's auth kind and
  shows only the steps that apply: install, sign in, API key, model.
- Sign in opens the vendor's own page in a browser tab. The sheet watches
  `<root>/.excode/agents/<id>/auth.json` and connects itself the moment the vendor
  returns, with no second confirmation.
- Providers keep their key step and their model list; a local endpoint such as
  Ollama skips credentials entirely.
- The bundled engine skips straight to model choice.

## Interface
- Transcript turns render Markdown: inline code, fenced blocks with a language and
  file header, Lyn token colouring, and copy to clipboard, in Home and the Agent
  pane alike.
- The Home thread drops the bubble frame for the label-and-body layout the
  reference uses.
- The model sheet lists the five on-device builds with their quantisations and
  hides provider ids that the local catalogue already covers.

## Validation
- 85 unit tests pass; the UI gallery carries 33 renders, including the setup flow
  for a hosted agent, a provider, and the bundled engine.

---

# EXCODE v1.3.1 — Android

The Exelyn Shell now runs in the engine. The terminal panel is a real pty served
by the Lyn core, not a local simulation.

**v1.3.0 is withdrawn.** Its engine was packaged correctly but bionic refused to
map it: a static executable must present a 64-byte aligned TLS segment, and the
linker emitted 8. On a device the service started, found nothing it could
execute, and the panel fell back to its local simulation. v1.3.1 raises the
header after the link (`scripts/align-tls.py`), asserts it in CI, and runs the
channel smoke suite against the device architecture under user-mode emulation.

## Package
- `excode-1.3.1-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35
- versionCode 7

## Terminal
- `pty.lyn` opens the master, forks the shell into a new session with the
  terminal as its controlling tty, sets the window size, sets the workspace as
  the working directory and passes only allowlisted environment entries.
- Shell preference follows the userspace path: `ash`, then `mksh`, `dash`, `sh`,
  then the system shell.
- The engine loop polls the channel and the pty together, so output reaches the
  panel while the engine is idle, with no thread per session.
- `pty.data` carries text with escape sequences, carriage returns and control
  bytes removed, because the panel renders lines; `pty.exit` carries the status,
  decoded from `WIFEXITED`/`WIFSIGNALED`.
- Methods added: `shell.start`, `shell.write`, `shell.resize`, `shell.stop`.
  A second `shell.start` on a live session is refused with `session_exists`.
- The panel sizes the pty from its own measured width and height, so rotation
  and full-screen layout change the window the shell sees.
- Ctrl, Escape and the arrow keys now reach the shell as control bytes and
  cursor sequences; on a pane without an engine they keep the local fallback.

## Engine loading
- The static image is a PIE with no `NEEDED` entries and no interpreter, so
  Android executes it from `nativeLibraryDir`.
- Its PT_TLS alignment is raised to 64 bytes, which is what bionic checks before
  it maps an executable.
- Both are asserted in the pipeline; the release job additionally runs the whole
  channel suite on the AArch64 image under `qemu-aarch64-static`.

## Verification
- Engine: 7 modules verify with 0 errors, 20 unit tests pass (6 of them for the
  terminal text filter), 22 channel smoke checks pass on the host and on the
  device architecture, including a live shell session that echoes a marker,
  resizes, stops and reports its exit.
- App: the terminal session is covered by the smoke run, not by a JVM test,
  because the contract is the socket; the unit suite still gates the package.

## Note
- Editor, agent, models and distro panels remain Kotlin surfaces; the engine now
  owns the channel, the workspace, the confinement, the redaction and the
  terminal.

---

# EXCODE v1.2.0 — Android

The core engine ships inside the package. It is compiled from the Lyn sources
with the published Lyn 1.3.0 toolchain and cross-compiled to a static AArch64
executable, so the app no longer carries an engine it cannot start.

## Package
- `excode-1.2.0-arm64-v8a.apk`, signed with the Exelyn Research release key
- Application id `com.exelyn.excode`, minimum Android 8.0 (API 26), target API 35
- versionCode 5

## Engine
- `lib/arm64-v8a/libexcode_core.so` is a static ELF executable: no `NEEDED`
  entries, no interpreter, 626 KB stripped. Android requires exactly this shape
  before it will run a file from `nativeLibraryDir`.
- The engine binds `run/core.sock`, publishes `run/core.token` with owner-only
  permissions, refuses a peer whose kernel-reported uid is not the app's, and
  demands the token in the first frame before it answers anything.
- Methods served over the channel: `hello`, `core.meta`, `support.info`,
  `security.policy`, `ping`, `workspace.list`, `workspace.read`,
  `workspace.write`, `workspace.mkdir`, `workspace.remove`.
- Every path crosses `sandbox.lyn` first: relative paths only, `..` folding,
  control-byte refusal, symlink resolution against the workspace root, and write
  denials for `.git/hooks`, `.git/config`, `.git/modules`, `.git/worktrees` and
  `.excode/runtime`.
- File contents returned to the app pass through `secrets.lyn`, so a token or
  private key that a workspace file happens to hold is masked on the way out.
- The support channel travels with the engine instead of being compiled into
  the app.

## Build path
- `scripts/build-engine.sh` downloads the pinned Lyn toolchain, verifies the
  archive against the publisher's checksum, verifies and tests every module,
  builds the engine for the host, drives the channel smoke test, then emits C
  and cross-compiles the Android artefact into `jniLibs`.
- The Android workflow runs that script before Gradle, and the package check
  fails when the engine is missing, is not an ELF image, is not AArch64
  `ET_EXEC`, or links a shared libc.

## Verification
- Engine: 5 modules verify with 0 errors, 14 unit tests pass, 16 channel smoke
  checks pass.
- App: 63 unit tests, 0 failures; the Android workflow runs them before it
  assembles the package.

## Note
- The editor, terminal and agent surfaces in the app still use the local Kotlin
  paths; their engine methods (`buffer`, `syntax`, `pty`, `agent`, `models`,
  `distro`) are the next increment. This release makes the engine real, present
  and testable, not yet the single path for every panel.

---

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
