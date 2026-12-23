# Excode preview — complete surface inventory

Everything the preview (`design/web-mock/`) puts on screen, element by element, with the
id that binds it and the state that decides what it shows. This is a checklist, not a
design document: if an element is not listed here it does not exist in the preview.

Captured by rendering the mock against the preview server (`server/app.py` at `a8ab763`,
workspace seeded with a small Lyn project) at 430 × 932, then walking every reachable
state. States that need a live agent or a signed-in GitHub account were read from the
renderers that produce them (`github.js`, `connect.js`, `agent-acp.js`, `local-models.js`,
`thread.js`, `settings.js`, `app.js`).

Legend: **id** — element id in the mock · *(state)* — when it is visible · **▸** — what a tap does.

---

## 0. Chrome that is always on screen

### 0.1 Title bar (`.titlebar`)

| # | Element | id | Text / content | Condition |
| - | ------- | -- | -------------- | --------- |
| 1 | Session history | `chat-history` | sidebar icon | only on Home |
| 2 | Logo | — | `assets/excode/app-icon.png` | always |
| 3 | Product name | — | `Excode` | always |
| 4 | Island | `island` | 9 px icon + label + prev/next chevrons | always |
| 4a | Island · card 1 | `island-label` | `~/excode` (workspace path), icon `i-folder` | cycle |
| 4b | Island · card 2 | `island-label` | `ash · idle` (shell and state), icon `i-terminal` | cycle |
| 4c | Island · card 3 | `island-label` | `{agent} · configured` or `no agent configured`, icon `i-cpu` | cycle |
| 4d | Prev / next | `island-prev`, `island-next` | chevrons | always |
| 5 | Save | `save-file` | check icon | only when the buffer is dirty |
| 6 | Support | `open-support` | heart icon + word `Support` | always ▸ opens the tribe page |
| 7 | New session | `new-session` | home icon | always ▸ clears the thread |
| 8 | Separator | `.titlebar-sep` | — | always |
| 9 | Chat tab | `chat-tab` | message icon | ▸ Home; dot while a turn streams (`is-running`), dot when an answer landed off-pane (`has-unread`) |
| 10 | Explorer tab | — (`data-pane=explorer`) | files icon | ▸ Explorer |
| 11 | Editor tab | — (`data-pane=editor`) | code icon | ▸ Editor |
| 12 | Shell tab | — (`data-pane=shell`) | terminal icon | ▸ Exelyn Shell |

### 0.2 Status bar (`.statusbar`)

| # | Element | id | Text | Notes |
| - | ------- | -- | ---- | ----- |
| 1 | Branch | — | branch icon + `main` | |
| 2 | Language | `st-lang` | `Lyn` | follows the open file |
| 3 | Caret | `st-pos` | `Ln 1, Col 1` | live |
| 4 | Encoding | — | `UTF-8` | static |
| 5 | Settings | `open-settings` | gear | ▸ Settings sheet |

### 0.3 Extra keys bar (`#extrakeys`, `.extrakeys`)

Shown whenever a `textarea` or `input` has focus — composer, editor buffer, shell prompt, sheet search and sheet fields. Two rows.

Row 1 (`keys-mod`), 8 keys:

| Esc | Tab | Ctrl | ← | ↑ | ↓ | → | ⌫ |
| --- | --- | ---- | - | - | - | - | - |

- `Esc`, `Tab`, `Ctrl` are word keys; `Ctrl` is a latch (`#key-ctrl`, stays lit for the
  next key).
- The four arrows and backspace are icon keys.
- A key goes to the focused input; with nothing focused it goes to the editor buffer. `Tab`
  inserts four spaces.

Row 2 (`keys-sym`), 19 symbol keys:

`{` `}` `(` `)` `[` `]` `;` `:` `=` `"` `'` `/` `|` `~` `_` `-` `<` `>` `$`

---

## 1. First run

### 1.1 Welcome (`[data-screen="welcome"]`)

| # | Element | id | Line 1 | Line 2 | ▸ |
| - | ------- | -- | ------ | ------ | - |
| 1 | GitHub | `welcome-github` | `Sign in with GitHub` | `Pick a repository and branch — the agent opens your project` | opens the GitHub sheet |
| 2 | Continue | `welcome-open` | `Continue without login` | `~/excode` (current folder) | workspace, Explorer |
| 3 | New project | `welcome-new` | `New Lyn project` | `main.lyn, lyn.json, src/` | workspace, Editor |
| 4 | Agent | `welcome-agent` | `Connect an agent` | `CLI binary, OpenAI-compatible API, local socket` | opens the agent sheet |
| 5 | Skip | `welcome-skip` | `Skip setup` | — | workspace, Home |

Header: app icon, wordmark, tagline `Workspace, Exelyn Shell and your agent run on this device.`
Footer: `Excode 1.1.1 · Exelyn Research` + `Skip setup`.

### 1.2 GitHub sheet (`#sheet-github`) — four states

Head: eyebrow `GITHUB / ACCOUNT`, title, subtitle, close button (×).

**State A — intro**

- Title `Connect GitHub`, sub `Choose a repository, and the agent starts from your project.`
- Card `GitHub as your identity` — `No Excode account and no server in the middle: the token lives on this device and the agent works on the repo you pick.`
- Three points: `Repository and branch first, then the agent reads the project` · `Token stays in the device keystore, never in the repo` · `Public repos by default; private access is a separate grant`
- `Continue with GitHub` (`gh-connect`)
- `Use an access token instead` (`gh-token-toggle`)
- Preview note: `The OAuth client for the device build is not registered yet, so this build signs you in against sample repositories. Repository data shown here is local.`

**State B — token**

- `gh-token-input`, placeholder `ghp_… or github_pat_…`
- `Use this token` (`gh-token-save`)
- toggle label becomes `Hide token field`

**State C — device flow**

- Device code (`YJ52-DUWJ`) + copy button (`gh-copy`)
- Steps `1 Open github.com/login/device on any browser` · `2 Enter the code above` · `3 Approve the request, then come back here`
- Link button `Open github.com/login/device`
- Live countdown `Waiting for approval… 15:00` (`gh-wait-status`), then `Code expired`
- `Cancel`
- `Scope` — `public_repo read:user. The code expires in 15 minutes.`

**State D — error**

- Message + `Try again` (`gh-retry`)
- `Use an access token instead`

**State E — connected**

- Title becomes `GitHub account`, sub `Repositories and branches this device can reach.`
- Repository list (see 1.3) inline, signed-in identity, `Sign out`

### 1.3 Repository sheet (`#sheet-repo`)

Head: eyebrow `PROJECT CONTEXT`, title, sub, back (`repo-back`, hidden on the repo step), close.

**Repos step**

- Title `Choose a repository`, sub `The agent receives the repo, its branch and top-level structure.`
- Search `repo-search`, placeholder `Search repositories`
- Rows (`repo-row`): `owner/name` + tag `private` + description (or `No description`) + language dot + language + `· default {branch}`; active row gets a check
- Empty state `No repository matches that search.`
- `Sign out` (`repo-signout`)
- Foot `Preview build · sample repositories. Signing in on the device build lists your own repos.`

**Branches step**

- Title `{owner}/{name}`, sub `Pick the branch the agent works on.`
- Search `branch-search`, placeholder `Search branches`
- Rows (`repo-row`): branch icon + name + tag `default` when it is the default; active row gets a check
- Empty state `No branch matches that search.`
- Foot `Shallow clone · depth 1. Commits go to a new branch, then a pull request.`
- ▸ a branch: closes the sheet, toast `Agent context: {owner}/{repo} · {branch}`

### 1.4 Agent sheet (`#sheet-agent`)

Head: eyebrow `UNIVERSAL AGENT`, title `Choose an agent`, sub `The bundled engine runs as-is. Any ACP agent or OpenAI-compatible provider can join it.`, close.

Strip above the tabs:

- `acp-status` — idle `No agent connected`; connected: colour dot + agent name + `Disconnect`
- `acp-models` — model count strip for the connected agent (hidden while idle)

Segmented control `agent-tabs`: `Agents` · `Providers`.

**Agents tab (`pane-acp`, `acp-list`)**

- Engine row first: mark, `Exelyn Agent`, badge `not installed` or `NOT INSTALLED` + `Engine binary not found`, action `Locate` / `Connect` / `Disconnect`
- One row per ACP agent from the registry: mark (raster or tinted SVG), name, badges
  (`Sign-in required`, `v{version}`), description, action `Install` / `Set up` / `Connect` /
  `Disconnect` / `No build` (disabled)
- Note at the end: `{n} agents publish no build for this platform.`
- Registry error state: `Registry unavailable: {message}`

**Providers tab (`pane-providers`)**

- Search `agent-search`, placeholder `Search providers`
- 12 rows: `NVIDIA NIM` (REST / SSE · integrate.api.nvidia.com), `OpenRouter`
  (REST / SSE · any routed model), `Groq` (REST / SSE · low latency), `OpenAI`
  (REST / SSE · api.openai.com), `DeepSeek` (REST / SSE · chat and reasoner), `Mistral`
  (REST / SSE · large and small), `xAI` (REST / SSE · grok), `Ollama (local)`
  (REST / SSE · 127.0.0.1:11434), `OpenCode` (local CLI · exelyn shell), `Claude Code`
  (local CLI · exelyn shell), `Gemini CLI` (local CLI · exelyn shell), `Local socket agent`
  (HTTP / Unix socket · 127.0.0.1)
- Selected row carries a check

### 1.5 Configure agent (`#sheet-agent-config`)

Head: eyebrow `UNIVERSAL AGENT`, title `Configure agent`, sub per transport, close.
Agent row `config-agent-row` (mark, name, meta), then fields by transport:

**Bundled engine** — `BINARY` / `ON PATH` (`exelyn`), collapsible `Advanced` with transport
cards (label + command each), methods strip (`code` chips), note `{agent} runs {setup}`.

**Local CLI** — `BINARY` / `ON PATH` (`claude`), `ARGUMENTS` / `BEFORE PROMPT` (`-p  (optional)`),
note `The binary is resolved inside the Exelyn Shell environment.`

**REST / SSE** — `ENDPOINT` / `BASE URL` (`https://host/v1`), `API KEY` / `NOT REQUIRED` or
`STORED ON THIS DEVICE` (secret field + `PASTE`), `MODEL` / `MODEL ID` with
`Load models from endpoint` (becomes `{n} models · pick one`), `INPUT` / `PROMPT CONTENT`
switch `Text only` ⇄ `Images accepted`, note `The key stays in this device's storage and is
sent only to the endpoint above.`

**Local socket** — `SOCKET` / `UNIX DOMAIN` (`/run/excode/agent.sock`), note `Requests are sent
as newline-delimited JSON frames.`

Actions: `Test connection` (`agent-test`), `Save agent` (`agent-save`).

### 1.6 Agent setup (`#sheet-agent-setup`)

Head: eyebrow `AGENT SETUP`, title `Set up {agent}`, sub `This agent needs an account before it
can run inside Excode.`, close.

- Agent chip (`setup-agent`): mark + name
- State line (`setup-state`, `data-tone`):
  idle `Waiting for you to start the sign-in.` · busy `Starting the sign-in flow…` /
  `Browser opened. Finish the sign-in there.` / `Sign-in reported. Checking the agent…` /
  `Testing the agent with a short prompt…` · good `Signed in. Connecting…` ·
  bad `Sign-in failed.` / `This agent did not publish a sign-in method.`
- Buttons `Login with {agent}` (`setup-login`), `Check again` (`setup-verify`)
- Note `A browser window opens on the agent's own sign-in page. Excode detects the moment it completes.`
  (after a timeout: `If the browser already finished, press Check again and Excode will test the agent directly.`)

### 1.7 Project folder (`#sheet-folder`)

Head: eyebrow `LOCAL WORKSPACE`, title `Project folder`, path label (`folder-path`), close.

- Rows: `..` / `parent`, then each subfolder with its absolute path
- Empty `No subfolders`
- `Parent folder` (`folder-up`), `Use this folder` (`folder-use`)

### 1.8 New file (`#sheet-ask`)

Head: eyebrow `WORKSPACE`, title `New file`, close. One field `PATH` (`ask-input`).
Actions `Cancel`, `Create` (`ask-confirm`).

---

## 2. Home (`pane-home`)

### 2.1 Hero

- Wordmark
- Greeting (`greet-title`) — one of three per bucket, picked by day + hour:
  morning `Good morning` / `Morning` / `Early start`; afternoon `Good afternoon` /
  `Afternoon` / `Back at it`; evening `Good evening` / `Evening` / `Ready when you are`;
  night `Working late` / `Still up` / `Quiet hours`
- Subtitle (`greet-sub`), five branches: GitHub project (`The agent works on {repo} at {branch}. Describe the change you want.`) ·
  no agent (`Connect an agent once, then describe the change you want. Everything runs on this device.`) ·
  agent + model (`{agent} on {model}. Describe the change you want.`) ·
  saved session (`Your last session is saved. Start a new turn, or reopen it from the chat tab.`) ·
  default (`Workspace, Exelyn Shell and your agent run on this device.`)

### 2.2 Context rows

| Row | id | Line 1 | Line 2 | ▸ |
| --- | -- | ------ | ------ | - |
| Folder | `folder-picker` | folder icon + path | `{n} items` | Project folder sheet |
| Repository | `repo-picker` | branch icon + `owner/name` or `Connect GitHub` | branch name | Repository sheet |

### 2.3 Actions

`New Lyn Project` (`new-lyn`, primary) · `Open Folder` (`open-folder`).

### 2.4 Thread

- Context chip (`thread-ctx`): icon + `{repo} · {branch}` + `Change` (`thread-ctx-change`) — only with a GitHub project
- Message list (`thread`) — see section 9
- Empty: nothing (the hero fills the space)

### 2.5 Composer

| # | Element | id | Content |
| - | ------- | -- | ------- |
| 1 | Attachment strip | `attachments` | one chip per file: extension badge or image thumb, name, size, `×` remove; hidden when empty |
| 2 | Input | `composer` | textarea, placeholder `Ask about this workspace` |
| 3 | Attach | `attach` | paperclip; dimmed (`is-off`) when the agent accepts nothing; tooltip `Attach files or images` / `Attach text files` / `Attachments are unavailable for this agent`; 12 MB limit per file |
| 4 | Mode | `mode` | pill `Agent` ⇄ `Ask` (ask mode answers without tools) |
| 5 | Model chip | `composer-model` | `~{model}` when a local runtime is loaded, otherwise the agent's model; ▸ model sheet |
| 6 | Approval | `approval` | dot + `Manual` / `Normal` / `Auto`; ▸ cycles and toasts the rule: `every action waits for you` / `reads run on their own, writes and commands wait` / `the agent acts without asking` |
| 7 | Run menu | `run-menu` | slider icon; ▸ run sheet |
| 8 | Send | `send` | arrow-up; becomes × (stop) while a turn streams |

### 2.6 Sessions drawer (`#history-drawer`)

- Head: `SESSIONS`, `New chat` (`history-new`)
- Rows: title (`Untitled session` when empty) + `{agent} · {relative} · {n} events`; a tap resumes that session
- Empty `No conversations yet. Send a prompt and it will be saved here.`
- Scrim closes

---

## 3. Explorer (`pane-explorer`)

- Panel head: folder icon, `WORKSPACE`, `New file` (`new-file`), `Refresh` (`refresh-tree`)
- Tree (`tree`): one row per entry, indentation by depth, chevron for folders, file mark by
  extension (`.lyn` gets the Lyn mark, `lyn.json` the manifest mark, others a generic file /
  image / archive mark); folders load children on first expand (lazy), spinner while loading
- ▸ file opens it in the editor; ▸ folder toggles
- Empty workspace: no rows

---

## 4. Editor (`pane-editor`)

- Tab bar (`tabbar`): one tab per open file — file mark, name, dirty dot, `×` close; active tab raised
- Gutter (`gutter` → `gutter-inner`): absolute line numbers, current line highlighted
- Active line band (`active-line`)
- Code layer (`code`): tokenised Lyn (keyword, type, function, string, number, comment, operator)
- Caret proxy (`code-input`): textarea that owns the caret; updates `Ln x, Col y`
- Empty state (`code-empty`): `Select a file in the explorer.`
- Save appears in the title bar while dirty
- Completions popup (`completions`, not a sheet): rows of icon + label + kind
  (`ƒ fn function`, `K fn keyword`, `ƒ pub fn exported function`). The first row is selected;
  Enter accepts it, a tap accepts any row. The popup closes when the caret moves, the pane
  changes, or the prefix stops matching. Arrows do not move the selection in the preview.

---

## 5. Exelyn Shell (`pane-shell`)

- Panel head: terminal icon, session tab `1` with state dot, `New terminal` (`term-new`,
  restarts the shell), `Close terminal` (`term-close`, returns to the Editor); extra sessions
  add tabs `2`, `3`…
- Output (`term` → `term-out`): ANSI colour, wrapped at the pane width
- Prompt row (`term-in`): input, placeholder `Command`, history on ↑ ↓, Ctrl-l clears

---

## 6. Model sheet (`#sheet-model`)

Head: eyebrow `MODEL`, title `Choose a model`, sub `On-device models run without an agent.
Connect an agent to reach hosted providers.`, close.

- `ON THIS DEVICE` + `{n} MB on disk` (`model-local`)
- One card per local model: mark, name, vendor, `{params}` `{ctx}k ctx` `{size}` `{license}`,
  quant chips (`Q4_K_M`, `Q8_0`, installed chip carries a dot), blurb, status line
  (`Installed · loads on demand` / `Loaded on port {n}` / `Loading` / `Verifying` / `Failed`),
  actions `Use` / `Stop` / `Install`, `⋯` (`Model actions`)
- `⋯` opens `Remove · frees {size}` for installed variants
- Download in progress: track + `Verifying checksum` or `{pct}%`, `{done} of {total}`,
  `{rate} MB/s`, `{n}s left`
- Runtime note `Local runtime on port {n}` / `Starting the local runtime`
- Search `model-search`, placeholder `Search models`
- Agent model list under the local block: rows from the connected agent, or
  `This agent reports no model list.`
- Provider source strip (`model-source`) while the bundled engine is connected: one chip per
  provider with the active one lit; choosing a provider re-lists models and rewrites the
  subtitle to `Models served by {provider}.`; when that provider needs a key the strip shows
  `model-keyrow` (`model-key`, a secret field) and the subtitle reads
  `Paste a {provider} key, then pick a model.`

---

## 7. Run sheet (`#sheet-run`)

Head: eyebrow `RUN SETTINGS`, title `Model & agent`, sub `Everything this chat runs on, in one
place.`, close.

| Row | id | Left | Right |
| --- | -- | ---- | ----- |
| Agent | `run-agent` | `AGENT`, agent icon + name or `No agent connected` | `Change` |
| Model | `run-model-btn` | `MODEL`, mark + model name + id or `No model yet` / `configure an agent first` | caret |
| — | `run-model-hint` | `Pick the model this agent should use.` / `Custom transports set the model in agent settings.` | — |
| Conversation | `new-chat` | `CONVERSATION`, `Start a new chat` | icon |

---

## 8. Settings (`#sheet` → `#settings-panel`)

Head: back arrow (`settings-back`, pages only), title, sub `Excode 1.1.1 · local workspace ·
Lyn 1.3.0`, close (`settings-close`).

### 8.1 Index

Group `PREFERENCES`

| Row | Sub |
| --- | --- |
| `Display` | `Scale, type, rhythm` |
| `Editor` | `Lyn language and behaviour` |
| `Exelyn Shell` | `Terminal and extra keys` |
| `Agent` | `Transport, model, attachments` |

Group `SYSTEM`

| Row | Sub |
| --- | --- |
| `Toolchain` | `Userspace, compiler, packages` |
| `About` | `Version, engine, support` |

Support card: `Support Exelyn Research` — `The engine, the userspace and the toolchain are
built in the open. Support keeps the releases shipping.` + `Open tribe`
(`sociabuzz.com/exelynresearch/tribe`).

### 8.2 Display

Group `SURFACE`

| Row | Sub | Control |
| --- | --- | --- |
| `Interface scale` | `Scales text and controls together.` | stepper `− 100% +` |
| `Code size` | `Monospace size in the editor.` | stepper `− 13 px +` |
| `Line height` | `Vertical rhythm of code lines.` | segments `1.4` `1.6` `1.8` (1.6 on) |

Group `CODE`

| Row | Sub | Control |
| --- | --- | --- |
| `Line numbers` | `Show the gutter with absolute line numbers.` | switch, on |
| `Word wrap` | `Wrap long lines at the viewport edge.` | switch, off |

### 8.3 Editor

Group `LYN` — note `.lyn files and lyn.json manifests get the Lyn file mark, syntax classes,
snippets and inline completion.`

| Row | Sub | Control |
| --- | --- | --- |
| `Inline completions` | `Ghost text while you type. Tab accepts, Esc dismisses.` | switch, on |
| `Tab size` | `Indent width for Tab and auto-indent.` | segments `2` `4` `8` (4 on) |

Group `BEHAVIOUR`

| Row | Sub | Control |
| --- | --- | --- |
| `Auto-close brackets` | `Pair (), [], {} and quotes as you type.` | switch, on |

Note: `Snippets are live in the editor: type fn, mod, struct, match or test and press Tab.`

### 8.4 Exelyn Shell

Group `SESSION`

| Row | Sub | Control |
| --- | --- | --- |
| `Terminal size` | `Monospace size in the shell pane.` | stepper `− 12 px +` |

Note: `The shell runs inside the Exelyn userspace beside the workspace, so paths and
permissions match the editor.`

Group `INPUT`

| Row | Sub | Control |
| --- | --- | --- |
| `Extra keys bar` | `Tab, Ctrl, Esc, arrows and code symbols above the keyboard.` | switch, on |

### 8.5 Agent

Group `CONNECTION`

| Row | Value | Action |
| --- | ----- | ------ |
| `Active agent` | agent name or `none` — `Open the agent picker to connect one.` | `Switch agent` (`set-link`) |

Group `PROMPT CONTENT`

| Row | Sub | Value |
| --- | --- | --- |
| `Images` | `Sent to the agent as binary content.` | `unavailable` |
| `Text files` | `Referenced by path so the agent reads them with its tools.` | `accepted` |

Note: `Excode reads these capabilities from the agent at connect time, so the attach button
reflects what the running agent accepts.`

### 8.6 Toolchain

Group `USERSPACE`

| Row | Value | Tag |
| --- | ----- | --- |
| `Userspace root` | `/` | `mounted` |
| `Login shell` | `/usr/bin/bash` | `default` |
| `bash` | `/usr/bin/bash` | `ready` |
| `dash` | `/usr/bin/dash` | `ready` |

Group `LYN TOOLCHAIN` — `Lyn compiler` · `lync is not on PATH yet` · `missing` · note `The
release carries the compiler inside the userspace image. A host build only reports what its
PATH exposes.`

Group `PACKAGES` — rows with name, version line and size, tag `missing` when absent:
`coreutils` (ls 9.7, 155 KB) · `bash` (5.2.37, 1.2 MB) · `ash` (missing) · `dash` (127 KB) ·
`mksh` (missing) · `busybox` (missing) · `git` (2.47.3, 3.9 MB) · `python3` (3.13.15, 14 KB) ·
`node` (v24.22.3, 121 MB) · `lync` (missing)

Footer: `Rescan` — `Re-read the userspace and compiler` · note `Package actions run against the
userspace image that ships with the release, so versions and paths here are the ones the shell uses.`

### 8.7 About

Group `EXCODE`

| Row | Sub | Value |
| --- | --- | --- |
| `Version` | `Excode for Android · com.exelyn.excode` | `1.1.1` |
| `Lyn engine` | `Ahead-of-time compilation, explicit allocation` | `1.3.0` |
| `Backend` | `Runs on the device, no hosted service` | `local` |

Group `RESOURCES`: `Documentation` — `docs/lyn-language.md` · `Source` — `github.com/EXELYN404/excode`

Group `WORKSPACE`: `Reset onboarding` — `Show the first-run screens again`

Group `SUPPORT`: `Support Exelyn Research` + `Open tribe`

---

## 9. Agent session, inside the thread

Everything the agent does lands in the Home thread, in arrival order.

| # | Element | Behaviour |
| - | ------- | --------- |
| 1 | User message | right-aligned block with the prompt text |
| 2 | Agent message | `msg-label` = agent mark + agent name; body streams |
| 3 | Session notice (`acp-hello`) | `Session ready` or `Session ready · {n} models available` |
| 4 | Sign-in notice (`acp-auth`) | `This agent supports sign-in:` + `code` chip per method |
| 5 | Thinking (`acp-thought`) | collapsed `summary` `Thinking`, expands to the raw thought stream |
| 6 | Narration segment (`turn-seg`) | markdown: paragraphs, headings, lists, tables, blockquote, `---`, links, inline code, bold, italic |
| 7 | Code block (`code-block`) | language label + optional path + `Copy` (becomes `Copied`) |
| 8 | Action row (`act`) | kind chip (`tool`, `read`, `write`, `run`…), title, path; auto-approved rows carry `act-auto-note` |
| 9 | Action group (`act-group`) | collapsible `{n} steps` / `{n} steps · running` with chevron; open when 3 or fewer |
| 10 | Plan card (`plan-card`) | `Plan`, `{done}/{total}`, progress bar, rows with status dot (`pending` / `in_progress` + tag `now` / `completed`) |
| 11 | Diff view (`diff-view`) | `+{n}` `-{n}` counts, per-line add/del rows, monospace |
| 12 | Review card (`review`) | kind chip (`EDIT` / `COMMAND` / …), title, path, diff or `$ {command}`, actions |
| 12a | Write approval | `Reject` (`is-reject`) · `Approve` (`is-approve`) |
| 12b | Command approval | `Reject` · `Approve` · `Always allow this session` (`review-always`) |
| 12c | Settled | card collapses to `Rejected` / `Approved` / `Always allowed`, then leaves |
| 13 | Applied notice (`acp-applied`) | `Written · {path}`, refreshes the tree |
| 14 | Rejected notice | inline, styled as a notice |
| 15 | Streaming state | body gets `is-streaming`; send button becomes stop; chat tab shows `is-running` |
| 16 | Error | body becomes `is-notice` with the failure text |

Approval rules that the pill in the composer selects: `Manual` — every action waits;
`Normal` — reads (`read|fetch|search|list|glob|grep|inspect|view|think|plan`) run alone, writes
and commands wait; `Auto` — nothing waits.

---

## 10. Toasts

Bottom-anchored, single line, monospace, auto-dismiss. Used by: approval cycling, attachment
rejections (`This agent accepts text prompts only…`, `…is larger than the 12 MB attachment
limit.`), repo selection, registry or agent failures, downloads.

---

## 11. Present in the markup, unreachable in the flow

| Surface | ids | Why it cannot be reached |
| ------- | --- | ------------------------ |
| Setup screen (`[data-screen="connect"]`) | `connect-title`, `connect-sub`, `connect-step`, `setup-step1`, `setup-step2`, `template-list`, `panel-tpl-title`, `setup-chip`, `setup-skip`, `setup-skip-sub`, `provider-search`, `provider-list`, `provider-count`, `connect-next`, `connect-back`, `connect-skip`, `setup-back` | `showScreen('connect')` is never called; every control is wired, the screen never appears. GitHub and agent setup happen in sheets instead. |

What that screen holds, for completeness: eyebrow `INITIAL SETUP / AI CONFIGURATION`, title
`Choose Agent Template`, sub `Pick the agent you want to run, then connect it to a provider or
an existing CLI session.`, step marker `01 / 02`; step 01 = `AGENT TEMPLATE` panel with
`5 TEMPLATES` over a template grid; step 02 = `SELECT PROVIDER & API KEY` panel with
`14 AVAILABLE`, a search field (placeholder `Search providers...`, `/` key hint), a
`Use existing CLI session` skip card (`Skip API key · already signed in on the local Exelyn
Shell`), footer `Skip for now` · `Back` · `Enter ExCode`.

Everything in that screen is duplicated by the agent sheet: templates map to the Providers
tab (`REST / SSE`, `local CLI`, `Local socket`, bundled engine).

---

## 12. Totals

Measured on the rendered page (buttons, inputs, textareas per surface):

| Surface | Interactive elements | Notes |
| ------- | -------------------- | ----- |
| Title bar | 12 | 10 buttons (history, save, support, new session, 4 pane tabs, island prev/next) + the island itself |
| Status bar | 1 | settings gear |
| Extra keys | 27 | 8 modifier/arrow keys + 19 symbols |
| Welcome | 5 | |
| GitHub sheet | 3 / 5 / 3 / 2 | intro, token, device flow, error |
| Repository sheet | search + rows + 1 | + `Sign out` on the repo step |
| Agent sheet · Agents | 46 rows + 2 tabs + status strip | 1 bundled engine + 45 registry rows, `Disconnect` when connected |
| Agent sheet · Providers | 12 rows + search | |
| Configure agent | 6 – 15 | depends on transport |
| Agent setup | 3 | login, verify, close |
| Project folder | 6 | parent row, 2 folders, up, use, close |
| New file | 5 | field, cancel, create, close, scrim |
| Home | 11 | 2 context rows, 2 actions, attach, mode, model, approval, run menu, send, composer |
| Explorer | 7 | new file, refresh, 5 tree rows |
| Editor | 2 + 3 | buffer, tab close + 3 completion rows |
| Exelyn Shell | 4 | tab, new, close, prompt |
| Model sheet | 22 | 5 cards × (2 quant chips + action + ⋯) + search + close |
| Run sheet | 4 | agent row, model row, new chat, close |
| Sessions drawer | 1 | new chat (rows appear once a session exists) |
| Settings index | 8 | 6 pages, close, support |
| Settings pages | 11 / 7 / 5 / 3 / 3 / 6 | Display, Editor, Shell, Agent, Toolchain, About |
| Agent session | 2 – 3 per card | Reject / Approve / Always allow, plus copy on code blocks |

45 ACP registry rows and 5 local-model cards carry the bulk of the surface area; everything
else is a small, fixed set of controls.

---

## 13. What the preview does not contain

Recorded so the next step measures the app against this list instead of an imagined one.

- No `General`, `Appearance`, `Snippets`, `Presets`, `Prompts`, `Userspace` or `Storage`
  settings pages. There are exactly six: Display, Editor, Exelyn Shell, Agent, Toolchain, About.
- No rules/memory view, no separate review panel, no command palette, no split editor.
- No repository *detail* sheet. Repository and branch are two steps of one sheet.
- No "preset template" screen. Templates are the Providers tab of the agent sheet.
- No onboarding step 01 / 02 screen in the flow (see 11).
- No tabs beyond the four panes: no source-control pane, no problems pane, no output pane.
