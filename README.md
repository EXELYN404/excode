<div align="center">

<img src="./docs/banner.svg" alt="EXCODE — agent-first code workspace for Android" width="100%">

# EXCODE

**A local-first code workspace for Android, built on the Lyn core engine.**

[![Version](https://img.shields.io/badge/version-1.1.2-ededed?style=flat-square)](./RELEASE_NOTES.md)
[![Core](https://img.shields.io/badge/core-Lyn%201.3-1f6feb?style=flat-square)](./core/lyn)
[![Platform](https://img.shields.io/badge/platform-Android%208%2B-3ddc84?style=flat-square)](./android)
[![UI](https://img.shields.io/badge/ui-Jetpack%20Compose-4285f4?style=flat-square)](./android/app/src/main/java/com/exelyn/excode/ui)
[![Engine](https://img.shields.io/badge/engine-ACP%20stdio-8957e5?style=flat-square)](./core/lyn/src/agent.lyn)
[![CI](https://img.shields.io/badge/ci-GitHub%20Actions-2088ff?style=flat-square)](./.github/workflows/android.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-6e7681?style=flat-square)](./LICENSE)

[Preview](./preview) · [Architecture](#architecture) · [Install](#install) · [Build](#build) · [Custom agents](#adding-a-custom-agent) · [Releases](https://github.com/EXELYN404/excode/releases)

</div>

---

EXCODE is a native Android workspace for writing and running code on the device
itself. The interface is Jetpack Compose, the logic is a Lyn core engine, and the
terminal is a real PTY into the Exelyn userspace. There is no remote control
channel, no hosted backend, and no WebView in the runtime path.

The editor treats Lyn as a first-class language: `.lyn` files get their own icon,
token-level highlighting, completion, and structural snippets.

## Contents

- [Architecture](#architecture)
- [Feature surface](#feature-surface)
- [Settings](#settings)
- [Technical specification](#technical-specification)
- [Repository layout](#repository-layout)
- [Build](#build)
- [Adding a custom agent](#adding-a-custom-agent)
- [Interactive preview](#interactive-preview)
- [Documentation](#documentation)

## Architecture

The UI never calls the operating system directly. Every filesystem, PTY, buffer,
and agent operation is a frame on a local Unix socket, served by the Lyn core.

```mermaid
flowchart TB
    subgraph UI["Jetpack Compose UI"]
        direction LR
        EX["Explorer"]
        ED["Editor"]
        SH["Shell"]
        AG["Agent"]
        XK["Extra Keys Bar"]
    end

    subgraph BRIDGE["CoreBridge"]
        direction LR
        REQ["request(id, method, params)"]
        EVT["event(pty.data · agent.delta · agent.diff)"]
    end

    subgraph CORE["Lyn core engine · excode-core"]
        direction TB
        IPC["ipc — framing, fan-out"]
        FS["fs — workspace, atomic writes"]
        BUF["buffer — piece table"]
        SYN["syntax — tokens, snippets"]
        PTYM["pty — sessions, resize"]
        AGM["agent — Acp · Cli · Rest · Socket"]
        MOD["models — catalog · install · runtime"]
    end

    subgraph HOST["Device"]
        UP["Exelyn userspace · ash · coreutils"]
        EN["Agent engine · exelyn acp"]
        RT["Local runtime · model weights"]
    end

    UI --> BRIDGE --> IPC
    IPC --> FS
    IPC --> BUF
    IPC --> SYN
    IPC --> PTYM
    IPC --> AGM
    PTYM -->|"master fd"| UP
    AGM -->|"JSON-RPC 2.0 stdio"| EN
    IPC --> MOD
    MOD -->|"verified weights"| RT
    AGM -->|"OpenAI chat · loopback"| RT
```

The agent layer normalises four transports onto one event stream
(`agent.delta`, `agent.thought`, `agent.tool`, `agent.diff`, `agent.done`), so a
turn looks the same whether it came from the built-in engine, a CLI binary, an
OpenAI-compatible endpoint, or a local socket server.

## Feature surface

| Area | What it does |
| --- | --- |
| Workspace tabs | Full-height panes for Explorer, Editor, Shell and Agent, switched by tap or swipe; each pane owns the screen while the keyboard is open |
| Extra keys bar | `Tab` `Ctrl` `Esc` `←` `↑` `↓` `→` plus `{ } ( ) [ ] ; : = " ' / \| ~`, docked above the IME |
| Editor | Piece-table buffer, Lyn highlighting, completion, snippets, undo, offset-accurate cursor mapping |
| Lyn language | Extension registration, file icon, keyword/type/operator token classes, module and function snippets |
| Shell | PTY sessions running `ash`/`mksh`/`dash` inside the Exelyn userspace, with `SIGWINCH` on rotate |
| Agent | Agent switcher, one-tap presets, streaming transcript, tool calls, diff review with Accept / Reject |
| Settings | Eleven pages covering startup, appearance, editor, snippets, shell, agents, prompts, userspace, storage and about; every value persists across restarts |
| Userspace | Package index, installed set, Lyn toolchain status |
| On-device models | Qwen3 0.6B and LFM2.5 1.2B Instruct installed from inside the app, verified by SHA-256, loaded on demand and served to the engine over a loopback OpenAI-compatible endpoint |

### On-device models

Weights are fetched from the publisher, checked against a pinned SHA-256, and
kept in the app's own storage; the app never depends on a second app or a browser
to install a model. A loaded model becomes a provider the engine already speaks,
so Agent and Ask turns run against the same local endpoint.

| Model | Params | Context | Q4_K_M | Q8_0 | Licence |
| --- | --- | --- | --- | --- | --- |
| `qwen3-0.6b` | 0.6B | 8k | 397 MB | 639 MB | Apache-2.0 |
| `lfm2.5-1.2b` | 1.2B | 8k | 731 MB | 1.19 GB | LFM Open License v1.0 |

Transfers resume from the byte they stopped at, a paused install keeps its
partial file, and the runtime maps the weights rather than copying them.

<div align="center">
  <table>
    <tr>
      <td align="center"><img src="./docs/showcase/home.svg" width="230" alt="Workspace home"><br><sub>Workspace</sub></td>
      <td align="center"><img src="./docs/showcase/editor.svg" width="230" alt="Lyn editor"><br><sub>Lyn editor</sub></td>
      <td align="center"><img src="./docs/showcase/shell.svg" width="230" alt="Exelyn shell"><br><sub>Exelyn shell</sub></td>
      <td align="center"><img src="./docs/showcase/agent.svg" width="230" alt="Custom agent"><br><sub>Custom agent</sub></td>
    </tr>
  </table>
</div>

## Settings

One entry point from the status bar, then a two-level surface: a categorised
index and a page per category. Rows are 56 dp tall, controls are thumb-sized,
and every value is written to `SharedPreferences` the moment it changes, so a
page can be left mid-scroll and nothing is lost.

| Page | Controls |
| --- | --- |
| General | Restore last workspace, reopen editors, confirm before delete, auto-save mode, update channel |
| Appearance | Colour scheme (system/dark/light), density, interface scale, editor font size, line height, line numbers |
| Editor | Inline completions, ghost-text delay, tab size, auto-close brackets, word wrap, format on save, snippet index |
| Lyn snippets | `fn`, `mod`, `struct`, `match`, `test` templates, ready to copy |
| Exelyn Shell | Login shell (`ash`/`mksh`/`dash`), terminal font size, scrollback, cursor shape, extra keys bar, shell-integration snippet |
| Agent | Active agent, approval gate, streaming, turn timeout, provider keys, preset entry point |
| Agent presets | CLI, OpenAI-compatible REST, and local socket templates |
| Prompts | Separate system prompts for Agent, Ask and Plan modes |
| Userspace | Runtime version, Lyn toolchain, package index with install state |
| Storage | Workspace location, project data, engine size, cache clear, workspace export |
| About | Version, engine, backend model, documentation, release notes, support channel |

The same surface exists in three places and stays in step: `preview/settings.js`
for design review, `android/.../ui/settings/SettingsSurface.kt` for the app, and
the desktop panel in `src/components/settings/` for parity checks. Preview deep
links open a page directly: `#settings/agent`, `#settings/shell`, and so on.

## Technical specification

| Property | Value |
| --- | --- |
| Application id | `com.exelyn.excode` |
| Minimum Android | 8.0 (API 26) |
| Target Android | 15 (API 35) |
| ABI | `arm64-v8a` |
| UI toolkit | Jetpack Compose, Material 3 |
| Core language | Lyn 0.1, ahead-of-time, explicit allocation |
| UI ↔ core transport | Unix domain socket, one JSON frame per line, 1 MiB cap |
| Text model | Piece table: original buffer + append log, coalesced on edit |
| Terminal | `openpty` + `fork` + `execve`, non-blocking master, 16 KiB reads |
| Agent transports | ACP stdio · CLI NDJSON · REST/SSE · Unix socket |
| Approval gate | `session/request_permission` → diff sheet → Accept / Reject |
| Steady-state footprint | ≤ 150 MB total runtime |
| Release signing | Keystore in Actions secrets, `assembleRelease` in CI |

## Repository layout

```
excode/
├── android/                        Android application
│   ├── app/src/main/java/com/exelyn/excode/
│   │   ├── MainActivity.kt         edge-to-edge host
│   │   ├── core/                   CoreBridge, CoreService
│   │   └── ui/
│   │       ├── shell/              workspace tabs, extra keys bar, primitives
│   │       ├── explorer/           lazy directory tree
│   │       ├── editor/             Lyn syntax, editor pane
│   │       ├── terminal/           shell pane
│   │       ├── agent/              agent switcher, presets, diff review
│   │       ├── settings/           settings surface, persisted preferences
│   │       └── theme/              colour and type tokens
│   └── app/build.gradle.kts
├── core/lyn/                       Lyn core engine
│   ├── src/main.lyn                process entry point
│   ├── src/ipc.lyn                 channel, handshake, dispatch, event loop
│   ├── src/pty.lyn                 terminal session, window size, visible text
│   ├── src/ffi.lyn                 kernel entry points used by the engine
│   ├── src/sandbox.lyn             path confinement, symlink and control-byte refusal
│   ├── src/secrets.lyn             credential redaction
│   ├── src/support.lyn             support channel descriptor
│   ├── src/*_test.lyn              engine tests, run beside the modules
│   ├── c/excode_core.h             transport shim: sockets, peer credentials, framing
│   └── lyn.json                    module manifest
├── preview/                        interactive UI preview (browser)
├── docs/                           banner, showcase art, language reference
└── .github/workflows/android.yml   CI build and signing
```

## Install

The signed package is published on the [releases page](https://github.com/EXELYN404/excode/releases):

```bash
curl -LO https://github.com/EXELYN404/excode/releases/download/v1.3.1-android/excode-1.3.1-arm64-v8a.apk
adb install -r excode-1.3.1-arm64-v8a.apk
```

## Build

The APK is built by CI, which is also where the release key lives.

```bash
gh workflow run android.yml --ref main
gh run watch
gh run download --name excode-android-apk
```

A tag that ends in `-android` builds the package, attaches it to that release
and leaves the desktop workflow untouched:

```bash
git tag v1.3.1-android && git push origin v1.3.1-android
```

Before publishing, the workflow inspects the package: development sources
(`preview/`, `server/`, `core/`) and development markers must not appear inside
the APK, and the step fails when either is found.

A local build needs JDK 17 and the Android SDK with `platforms;android-35` and
`build-tools;35.0.0`:

```bash
cd android
gradle assembleRelease     # signed when EXCODE_KEYSTORE is exported
gradle assembleDebug       # unsigned, installable over adb
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Signing is read from the environment, so no key material is stored in the
repository:

| Variable | Purpose |
| --- | --- |
| `EXCODE_KEYSTORE` | path to the `.jks` file |
| `EXCODE_KEYSTORE_PASSWORD` | store password |
| `EXCODE_KEY_ALIAS` | key alias |
| `EXCODE_KEY_PASSWORD` | key password |

The core engine is compiled with the Lyn toolchain. `scripts/build-engine.sh`
pins the toolchain version, verifies the download against the published
checksum, verifies and tests every module, runs the engine on the host against
its real channel, then cross-compiles the static AArch64 binary into
`android/app/src/main/jniLibs/arm64-v8a/libexcode_core.so`:

```bash
scripts/build-engine.sh             # full pipeline, needs an Android NDK
scripts/build-engine.sh host        # toolchain, tests and host smoke run
```

Lyn has no Android target of its own, so the release path is
`lyn build --emit-c` followed by the NDK clang driver with `-static`. The
result is a static PIE: no `NEEDED` entries and no interpreter, which is what
Android requires before it will execute a file from `nativeLibraryDir`.

Bionic additionally refuses to map an executable whose TLS segment is
under-aligned (64 bytes on AArch64). `lld` derives that header from the widest
thread-local object in the image, which is one word, so the pipeline raises it
after the link and asserts the result:

```bash
scripts/align-tls.py android/app/src/main/jniLibs/arm64-v8a/libexcode_core.so
scripts/align-tls.py android/app/src/main/jniLibs/arm64-v8a/libexcode_core.so --check
```

Before a release, the same smoke suite runs against the device architecture
under user-mode emulation, so a binary that bionic would reject fails CI rather
than a phone:

```bash
sudo apt-get install -y qemu-user-static
printf '#!/bin/sh\nexec qemu-aarch64-static %s "$@"\n' \
  "$PWD/android/app/src/main/jniLibs/arm64-v8a/libexcode_core.so" > run-arm.sh
chmod +x run-arm.sh && python3 scripts/engine-smoke.py ./run-arm.sh
```

```bash
python3 scripts/engine-smoke.py build/excode-core   # channel contract
python3 scripts/verify_models.py                   # pinned model digests
```

## Adding a custom agent

An agent is a JSON descriptor. Open **Configure Agent → Custom Agent**, pick a
transport, and fill in the fields; the same descriptor can be committed to
`.excode/agents.json` in a workspace.

| Transport | Use when | Required fields |
| --- | --- | --- |
| `acp` | the engine speaks ACP over stdio | `binary`, optional `args` |
| `cli` | the tool prints NDJSON per line | `binary`, `args` |
| `rest` | the provider is OpenAI-compatible | `base`, `model`, `key` |
| `socket` | your own local server | `endpoint` |

```json
{
  "agents": [
    {
      "id": "local-ollama",
      "name": "Ollama (local)",
      "transport": "rest",
      "base": "http://127.0.0.1:11434/v1",
      "model": "qwen2.5-coder:7b",
      "key": "ollama"
    },
    {
      "id": "my-cli",
      "name": "My CLI agent",
      "transport": "cli",
      "binary": "my-agent",
      "args": ["--json"]
    }
  ]
}
```

Events expected from a `cli` agent, one JSON object per line:

```json
{"type":"message","text":"Reading src/main.lyn"}
{"type":"tool","name":"read_file","args":{"path":"src/main.lyn"}}
{"type":"diff","path":"src/main.lyn","patch":"@@"}
```

A `socket` agent receives `{"prompt":"…","cwd":"…"}` on connect and answers with
the same event objects.

## Interactive preview

`preview/` is the UI surface used for design review before a build. It runs in
any browser and mirrors the Compose layout, including onboarding, the one-tap
agent setup, the editor, the shell, and the diff review.

It is served by `server/app.py`, which also provides the workspace API the
browser talks to: a real file tree, file reads and writes, a PTY-backed shell,
and the agent transports (CLI, OpenAI-compatible REST/SSE, Unix socket). Every
control in the preview acts on those endpoints, so the surface behaves like the
shipped app instead of a scripted demo.

```bash
EXCODE_WORKSPACE=~/excode PORT=12001 python3 server/app.py
```

| Endpoint | Purpose |
| --- | --- |
| `GET /api/state` | workspace root, shell, live session count |
| `GET /api/tree` | directory tree with paths |
| `GET /api/file?path=` · `POST /api/file` | read and write a file |
| `POST /api/newfile` · `/api/rename` · `/api/delete` | workspace edits |
| `POST /api/shell/start` · `/api/shell/input` · `GET /api/shell/output` | PTY session |
| `POST /api/agent/chat` · `/api/agent/cli` · `/api/agent/http` | agent transports |
| `GET /api/agent/ping` · `/api/agent/which` | connection tests |

The shell endpoints execute commands inside the workspace, so bind the server to
localhost or a private network. It is a development surface, not a public
service.

## Security

The editor, the terminal and every agent run inside the storage of one
application, so the boundaries are enforced in code and described explicitly.

- Workspace confinement: absolute paths, `..` segments and symbolic links are
  refused; `.git/hooks`, `.git/config` and the engine runtime are not writable
  through the file API.
- Terminal confinement: a fixed shell list, a workspace working directory and a
  cleared, deterministic environment.
- Channel authentication: an owner-only socket, a peer-uid check and a per-run
  capability token, with a request rate limit.
- Agent mediation: no filesystem or terminal capability is delegated to an
  agent, patches are reviewed before they apply, and patch targets are confined.
- Turn budgets: bounded wall clock, events, bytes and tool calls, with no
  automatic retry.
- Credentials: Keystore-enveloped at rest, transport-policy gated in flight, and
  scrubbed from every string that leaves the engine.

[`docs/security-model.md`](./docs/security-model.md) maps each threat to the code
that handles it. [`SECURITY.md`](./SECURITY.md) describes reporting.

## Documentation

- [`docs/lyn-language.md`](./docs/lyn-language.md) — Lyn language reference
- [`docs/security-model.md`](./docs/security-model.md) — threat model and controls
- [`AGENTS.md`](./AGENTS.md) — repository rules
- [`RELEASE_NOTES.md`](./RELEASE_NOTES.md) — release history

## Support

Excode is developed in the open by Exelyn Research. The engine, the userspace
and the Lyn toolchain are released without a paid tier; support keeps the builds
signed and the devices tested.

- Tribe: [sociabuzz.com/exelynresearch/tribe](https://sociabuzz.com/exelynresearch/tribe)
- Releases: [github.com/EXELYN404/excode/releases](https://github.com/EXELYN404/excode/releases)

## License

Apache License 2.0. See [`LICENSE`](./LICENSE).
