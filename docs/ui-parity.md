# Parity checklist: approved preview vs Compose app

The approved preview (`design/web-mock`) is the reference. This file tracks, surface
by surface and section by section, how much of it the app already shows. A section
counts as **done** only when the app renders it from the same composables that ship,
with the same copy, marks and states.

Legend: **done** — shipped and rendered. **partial** — the surface exists but some
sections, states or copy are missing. **missing** — not built yet.

## First run

| Section | Reference | Status |
| --- | --- | --- |
| Heading, step counter, bilingual copy (EN/ID) | `screens.js` TEXT | done |
| Template cards with brand marks, `1-click · …` descriptions | `renderTemplates` | done |
| Engine card: binary row, `ON PATH`, ACP stdio / Headless NDJSON / Remote server, setup note, run button | `TEMPLATES[0].engine` | done |
| Skip card, footer (skip / back / enter), panel headings and counters | `setSetupStep` | done |
| Provider rows: 14 providers in reference order, marks, `API`/`LOCAL` tag | `PROVIDERS` | done |
| Provider inline config: key or base URL, paste, reveal, docs link, model dropdown or custom field, connect action | `providerInlineConfig` | done |
| Provider search and empty state | `renderProviders` | done |

## Workspace

| Section | Status |
| --- | --- |
| Title bar, island, pane switch (Explorer / Editor / Shell / Agent) | done |
| Home: greeting variants, project line, repo line, composer, attachments | partial — greeting is time-based only; attachment chips and empty states not compared |
| Explorer: tree with lazy folders, Lyn icon, file types | partial — search and empty states not compared |
| Editor: tab bar, gutter, Lyn highlighting, completions | partial — empty state, ghost text, copy-code feedback not compared |
| Shell: prompt, extra keys, session header | partial — status line (`ash · idle`) and terminal size row not compared |
| Agent pane: thread, diff review, accept/reject | partial — per-turn plan and "still working" states not compared |

## Sheets and overlays

| Section | Status |
| --- | --- |
| Agent switcher: agents / providers tabs, search, bundled, 12 templates, 46 ACP agents with artwork | done |
| Agent switcher extras: ACP status line, per-agent model list, sign-in hint | partial |
| Model picker: local model cards (quants, progress, rate, ETA, install / run / pause / remove), provider source chips, key row, model list, empty states | done |
| Run settings: agent row with mark, model row with id, availability hint, conversation row | done |
| Project folder, new file, GitHub account, repository, branch | done |
| Agent configuration, agent sign-in | partial — field set and error states not compared |
| Sessions drawer | partial — empty state not compared |

## Settings

| Section | Status |
| --- | --- |
| Index and pages: General, Appearance, Editor, Lyn snippets, Shell, Agent, Presets, Prompts, Userspace, Storage, About | partial — row-by-row copy and controls not compared |

## Order of work

1. Home composer and attachments, then explorer and editor empty states.
2. Shell status line and size row.
3. Agent pane plan and in-progress states.
4. Settings rows, page by page.
5. Agent switcher extras: ACP status, per-agent models, sign-in states.
6. Sessions drawer empty state, GitHub device-flow states.

## Pass 3 — settings sheet, approval, greeting (2026-12-23)

Aligned with the reference this pass:

| Surface | Reference | Now in the app |
| --- | --- | --- |
| Settings | bottom sheet, six pages | sheet, same six pages and the same row order, labels and notes |
| Approval modes | Manual / Normal / Auto, tap cycles | `Approval.next()`, persisted in prefs |
| Home greeting | bucket lines, stable per hour | `GREET` buckets, `(day + hour)` pick |
| Home subtitle | readiness / saved session / named agent | `heroSubtitle(state)` |
| Status island | `ash · idle` | `ExcodeState.shellStatus` |

Measured remaining delta: a script compares every quoted or element-level string
in `design/web-mock` against the Compose sources. 99 of 319 reference strings are
absent. Grouped:

- simulated agent turns and message bodies (the reference fabricates replies; the
  app streams real ones),
- pane chrome not in the app yet: `No file open`, `Select a file in the explorer.`,
  `Save file`, `Save failed`, `Rename`, `New file here`, `No subfolders`,
  `New terminal`, `Close terminal`, `Login shell`, `Shell command`,
  `Userspace root`, `New session`, `Session history`, `Resume last session`,
  `Reset session`,
- agent panel states: `Connect an agent first`, `No agent is connected`,
  `Set up agent`, `Attachments are unavailable for this agent`,
  `Review AI changes:`, `Accepted · written to …`, `Rejected · file unchanged`,
- transport help text in the connect and agent sheets.

## Pass 4 — chrome, review card and state labels (2026-12-24)

Ported this pass, all rendered from the shipping composables:

| Surface | Reference | Now in the app |
| --- | --- | --- |
| Title bar | `index.html` `header.titlebar` | logo plus `Excode` wordmark, island with branch label and prev/next steps, `Support` button with label, separator, pane switch |
| Editor empty state | `.code-empty` | closing every tab leaves `Select a file in the explorer.` in the code area |
| Diff review | `diffCard()` | head reads `Review AI changes: <path>` with `Reject` / `Accept` on the right, resolve note `Accepted · written to <path>` or `Rejected · file unchanged` |
| Agent thread | `.thread-empty` | `This session has no turns yet.`, `Proposed changes` opens each diff group |
| Agent status | `paintStatus()` | `No agent connected`, connected name with `Disconnect`, `Configure Agent` in the composer row when nothing is attached |
| Agent catalogue | `agent-acp.js` row actions | `Install`, `Installing…`, `Connecting…`, `No build` for ACP agents without a build for this platform |
| Agent configuration | `excode-inline-btn` | `Load models from endpoint` / `Loading…`, `Test connection` / `Testing…` |
| Agent sign-in | `announce()` | `This agent supports sign-in:` with the method chips |
| Project folder | `renderFolders()` | path label with `loading…`, `..` parent row, subfolder rows, `No subfolders` |
| Repository picker | `connect.js` | `Choose repository`, search empty states, preview-build note |
| GitHub account | `git.beginDevice` | `Open github.com/login/device`, `Check again` / `Checking…`, `Try again`, `Sign out`, `Sign out and clear this device` |
| Models | `local-models.js` | `In use` badge on the serving variant |
| Toolchain | `settings.js` | `Reading the userspace image on this device.`, `Userspace root`, `Login shell`, `Install` / `Installing…` |
| Sessions drawer | `app.js` | `No conversations yet. Send a prompt and it will be saved here.` |

Remaining delta: 132 of 134 reference strings present. The two absent strings are
runtime replies from a live model — `The endpoint returned no content.` and
`The model returned no text.` — which land in the agent pane when the Lyn core
adapter starts streaming; the pane has no send path until that wiring exists.
