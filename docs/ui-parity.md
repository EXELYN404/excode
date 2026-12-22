# UI parity contract

The browser preview in `preview/` is the reference render of the Android app, not a
separate product. Every surface below exists in both trees. A surface may not be
added to the preview before it exists in `android/`, and the app may not ship a
surface the preview does not show.

## Surfaces

| Surface | Preview | Android | State |
| --- | --- | --- | --- |
| First run: open workspace, new Lyn project, connect agent | `preview/index.html` `[data-screen="welcome"]` | `ui/start/WelcomeScreen.kt` | preview done, app pending |
| Agent connection: provider list, model, key, test | `[data-screen="connect"]`, `preview/screens.js` | `ui/start/ConnectScreen.kt` | preview done, app pending |
| Title bar: mark, wordmark, status island, support, pane tabs | `.titlebar`, `#island` | `ui/shell/TitleBar.kt` | preview done, app pending |
| Agent home: agent row, project row, actions, composer | `[data-pane="home"]` | `ui/home/HomePane.kt` | preview done, app pending |
| Explorer: lazy tree, per-language icons | `[data-pane="explorer"]` | `ui/explorer/ExplorerPane.kt` | both |
| Editor: file tabs, gutter, highlighting, completions | `[data-pane="editor"]` | `ui/editor/EditorPane.kt` | both |
| Exelyn Shell: session tabs, prompt, output | `[data-pane="shell"]` | `ui/terminal/ShellPane.kt` | both |
| Agent thread, tool card, diff with accept and reject | `.thread`, `#sheet-agent` | `ui/agent/AgentPane.kt` | both |
| Settings: 11 pages | `#settings-sheet`, `preview/settings.js` | `ui/settings/SettingsSurface.kt` | both |
| Status bar: branch, language, caret, encoding, settings | `.statusbar` | `ui/shell/StatusBar.kt` | preview done, app pending |
| Extra keys bar above the IME | `#extrakeys` | `ui/shell/ExtraKeysBar.kt` | both |

"app pending" means the surface is specified and rendered in the preview but not yet
implemented in Compose. Until it is, the preview is ahead of the app and must not be
described as shipped.

## Tokens

`preview/styles.css` `:root` and `ui/theme/Tokens.kt` carry the same values. The
preview palette is copied from `src/themes/excode-dark/theme.json`, so a change lands
in three places at once.

| Token | Preview | Compose |
| --- | --- | --- |
| `--bg-base` | `#000000` | `Excode.base` |
| `--bg-editor` | `#0a0a0a` | `Excode.editor` |
| `--fg-default` | `#ededed` | `Excode.fg` |
| `--fg-muted` | `#a1a1a1` | `Excode.muted` |
| `--border-default` | `#242424` | `Excode.line` |
| `--accent-blue` | `#62a6ff` | `Excode.blue` |
| `--accent-pink` | `#f05b8d` | `Excode.pink` |
| `--accent-green` | `#58c760` | `Excode.green` |
| `--accent-cyan` | `#14cbb7` | `Excode.cyan` |
| `--accent-purple` | `#b675f1` | `Excode.purple` |

Type: Geist Sans and Geist Mono in the preview, `ExcodeType.mono` and `ExcodeType.label`
in the app. The app bundles the same families in `android/app/src/main/res/font`.

## What the preview must not contain

- A simulated keyboard. The app shows the system IME; the preview shows the extra keys
  bar only.
- Canned agent replies, fake streaming, or invented diffs. A turn that has no agent
  shows the queued notice and a path to configure one.
- Invented runtime metrics: cost counters, token counts, memory or speed readouts.
  The status island shows only facts the app has: workspace path, shell state, agent
  state.
- Fake connection results. Test connection performs a real request against the
  configured endpoint and reports the status it got.
- Session history that the app cannot produce.

## How the preview reaches the same data as the app

`preview/` is not a static mock-up. It loads `server/app.py`, which serves the
same surface the Android build reaches through the Lyn core:

| Preview action | Backend call | App equivalent |
| --- | --- | --- |
| Explorer rows | `GET /api/tree` | `fs.list` over IPC |
| Open a file | `GET /api/file?path=` | `fs.read` |
| Save, Ctrl+S, tab dot | `POST /api/file` | `fs.write` |
| New file, rename, delete | `/api/newfile`, `/api/rename`, `/api/delete` | `fs.*` |
| Shell pane | `/api/shell/start`, `/api/shell/input`, `/api/shell/output` | `pty.*` |
| Agent turn (API) | `POST /api/agent/chat` (SSE relay) | `agent.delta` |
| Agent turn (CLI) | `POST /api/agent/cli` | `agent.run` in the shell |
| Agent turn (socket) | `POST /api/agent/http` | `agent.request` |
| Test connection | `/api/agent/ping`, `/api/agent/which` | same probes |

Consequences for review:

- The workspace shown is the directory the server was started on. Nothing is
  seeded into the UI.
- The shell prompt is the real prompt of the shell the server spawned.
- An agent turn runs the binary or endpoint that was saved, and a failure is
  shown as the error the transport returned.
- Settings that affect rendering (editor size, line height, gutter, wrap,
  completions, extra keys, shell size) write CSS variables and apply at once.
  Settings that only exist on a device (battery policy, notifications, install
  channel) persist but have no browser behaviour to drive.
