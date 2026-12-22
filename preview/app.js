/* Excode for Android — preview behaviour.
   Pane switching, file tree, Lyn editor, PTY shell, AI panel, extra keys. */

const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

function el(tag, cls, text) {
  const node = document.createElement(tag);
  if (cls) node.className = cls;
  if (text != null) node.textContent = text;
  return node;
}

function icon(id, size) {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("width", size);
  svg.setAttribute("height", size);
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "currentColor");
  svg.setAttribute("stroke-width", "2");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
  use.setAttribute("href", `#${id}`);
  svg.append(use);
  return svg;
}

/* ── Workspace data ────────────────────────────────────────────────────────── */

const DOCS = {
  "core/lyn/src/main.lyn": `// EXCODE Core Engine — bootstrap and IPC dispatch.
mod fs
mod pty
mod buffer
mod syntax
mod agent
mod distro
mod ipc

use core::log

pub const VERSION: str = "0.1.0"
const SOCKET: str = "excode/core.sock"

pub fn main(args: &[str]) -> i32 {
    let socket = ipc::endpoint(SOCKET)
    let listener = ipc::listen(&socket) or return 1

    log::info("excode-core \${VERSION} listening on \${socket}")
    defer { listener.close() }

    loop {
        let conn = listener.accept() or continue
        ipc::serve(conn)
    }
    return 0
}

pub fn dispatch(frame: ipc::Frame) -> ipc::Reply {
    match frame.method {
        "fs.list"    => fs::list(frame.params),
        "fs.read"    => fs::read(frame.params),
        "fs.write"   => fs::write(frame.params),
        "pty.open"   => pty::open(frame.params),
        "pty.write"  => pty::write(frame.params),
        "pty.resize" => pty::resize(frame.params),
        "buf.open"   => buffer::open(frame.params),
        "buf.edit"   => buffer::edit(frame.params),
        "buf.save"   => buffer::save(frame.params),
        "lang.index" => syntax::index(frame.params),
        "agent.list" => agent::list(frame.params),
        "agent.run"  => agent::run(frame.params),
        _ => ipc::Reply::error("unknown_method"),
    }
}
`,
  "core/lyn/src/pty.lyn": `// PTY bridge: one master fd per terminal session, non-blocking reads,
// output forwarded to the UI as \`pty.data\` events.
use core::io
use core::os
use core::mem::{Region, Vec}

pub type Handle = u32
pub const READ_CHUNK: usize = 16_384

pub struct Session {
    pub handle: Handle,
    master: i32,
    slave: i32,
    pub shell: str,
    pub cols: u16,
    pub rows: u16,
    region: Region,
}

static mut SESSIONS: Vec<Session> = Vec::new()
static mut NEXT_HANDLE: Handle = 1

pub fn open(params: ipc::Params) -> ipc::Reply {
    let shell = params.str("shell", "/system/bin/sh")
    let cols = params.u16("cols", 80)
    let rows = params.u16("rows", 24)

    let pair = os::openpty(cols, rows)?          // [master, slave]
    let env = os::userspace_env()                // PATH, HOME, TERM=xterm-256color
    let pid = os::fork()
    return ipc::Reply::handle(pair.master, pid)
}
`,
  "core/lyn/lyn.json": `{
  "name": "excode-core",
  "version": "0.1.0",
  "entry": "src/main.lyn",
  "target": "aarch64-linux-android",
  "allocator": "region",
  "opt": "release",
  "modules": ["fs", "pty", "buffer", "syntax", "agent", "distro", "ipc"]
}
`,
};

const TREE = [
  {
    name: "src", dir: true, open: true, children: [
      {
        name: "components", dir: true, children: [
          { name: "TitleBar.tsx" }, { name: "Sidebar.tsx" }, { name: "StatusBar.tsx" },
          { name: "FileTree.tsx" }, { name: "AiPanel.tsx" }, { name: "TerminalPanel.tsx" },
        ],
      },
      {
        name: "editor", dir: true, children: [
          { name: "Editor.tsx" }, { name: "TabBar.tsx" }, { name: "AiDiffPane.tsx" },
        ],
      },
      { name: "App.tsx" }, { name: "index.css" },
    ],
  },
  {
    name: "core", dir: true, open: true, children: [
      {
        name: "lyn", dir: true, open: true, children: [
          {
            name: "src", dir: true, open: true, children: [
              { name: "main.lyn" }, { name: "pty.lyn" }, { name: "fs.lyn" },
              { name: "buffer.lyn" }, { name: "syntax.lyn" }, { name: "agent.lyn" },
              { name: "distro.lyn" }, { name: "ipc.lyn" },
            ],
          },
          { name: "lyn.json" },
        ],
      },
    ],
  },
  {
    name: "android", dir: true, children: [
      { name: "app", dir: true, children: [{ name: "build.gradle.kts" }, { name: "AndroidManifest.xml" }] },
      { name: "settings.gradle.kts" }, { name: "build.gradle.kts" },
    ],
  },
  { name: "preview", dir: true, children: [{ name: "index.html" }, { name: "styles.css" }, { name: "app.js" }] },
  { name: "package.json" },
  { name: "README.md" },
];

const ICON_BY_EXT = {
  tsx: "react", ts: "typescript", js: "javascript", css: "css", html: "html",
  json: "json", md: "markdown", lyn: "lyn", kts: "file", xml: "html", svg: "svg",
};

function iconName(name, isDir, expanded) {
  if (isDir) return expanded ? "folder-open" : "folder";
  const ext = name.includes(".") ? name.split(".").pop().toLowerCase() : "";
  return ICON_BY_EXT[ext] || "file";
}

function iconSrc(name, isDir, expanded) {
  return `assets/icons/${iconName(name, isDir, expanded)}.svg`;
}

/* ── State ─────────────────────────────────────────────────────────────────── */

const state = {
  pane: "explorer",
  tabs: ["core/lyn/src/main.lyn", "core/lyn/src/pty.lyn", "core/lyn/lyn.json"],
  active: "core/lyn/src/main.lyn",
  dirty: new Set(),
  ctrl: false,
  island: 0,
};

const ISLAND = [
  { icon: "i-clipboard", label: "Review PTY bridge" },
  { icon: "i-commit", label: "2 commits ahead · 3 changed" },
  { icon: "i-dollar", label: "$0.00 total" },
  { icon: "i-branch", label: "main · 3 changed" },
];

/* ── Panes ─────────────────────────────────────────────────────────────────── */

function setPane(name) {
  state.pane = name;
  $$(".pane").forEach((pane) => pane.classList.toggle("is-active", pane.dataset.pane === name));
  $$("#titlebar-actions .tabbtn").forEach((btn) => btn.classList.toggle("is-active", btn.dataset.pane === name));
  if (name !== "editor") hideCompletions();
  if (name === "editor") requestAnimationFrame(syncEditor);
}

$$("#titlebar-actions .tabbtn").forEach((btn) => btn.addEventListener("click", () => setPane(btn.dataset.pane)));

/* Swipe between panes on the content area. */
(function swipe() {
  const order = ["home", "explorer", "editor", "shell"];
  let startX = 0;
  let startY = 0;
  let tracking = false;

  const panes = $("#panes");
  panes.addEventListener("pointerdown", (e) => {
    if (e.target.closest("textarea, input, .tree")) return;
    tracking = true;
    startX = e.clientX;
    startY = e.clientY;
  });
  panes.addEventListener("pointerup", (e) => {
    if (!tracking) return;
    tracking = false;
    const dx = e.clientX - startX;
    const dy = e.clientY - startY;
    if (Math.abs(dx) < 56 || Math.abs(dx) < Math.abs(dy) * 1.4) return;
    const next = order[Math.max(0, Math.min(order.length - 1, order.indexOf(state.pane) + (dx < 0 ? 1 : -1)))];
    setPane(next);
  });
})();

/* ── File tree ─────────────────────────────────────────────────────────────── */

const treeEl = $("#tree");

function renderTree() {
  treeEl.replaceChildren();
  const walk = (nodes, depth) => {
    nodes.forEach((node) => {
      const row = el("button", "tree-row");
      row.type = "button";
      row.style.paddingLeft = `${depth * 12 + 6}px`;

      const chev = el("span", "tree-chevron");
      if (node.dir) chev.append(icon(node.open ? "i-chevron-down" : "i-chevron-right", 12));
      row.append(chev);

      const img = el("img", "tree-icon");
      img.src = iconSrc(node.name, node.dir, node.open);
      img.alt = "";
      row.append(img);

      const name = el("span", `tree-name${node.name.startsWith(".") ? " is-dim" : ""}`, node.name);
      row.append(name);

      row.addEventListener("click", () => {
        if (node.dir) {
          node.open = !node.open;
          renderTree();
        } else {
          openFile(node.path);
        }
      });

      treeEl.append(row);
      if (node.dir && node.open && node.children) walk(node.children, depth + 1);
    });
  };
  walk(TREE, 0);
}

function markPaths(nodes, prefix = "") {
  nodes.forEach((node) => {
    node.path = prefix ? `${prefix}/${node.name}` : node.name;
    if (node.children) markPaths(node.children, node.path);
  });
}
markPaths(TREE);

/* ── Tabs ──────────────────────────────────────────────────────────────────── */

const tabbar = $("#tabbar");

function renderTabs() {
  tabbar.replaceChildren();
  state.tabs.forEach((path) => {
    const active = path === state.active;
    const name = path.split("/").pop();
    const tab = el("div", `tab${active ? " is-active" : ""}`);

    if (state.dirty.has(path)) {
      tab.append(el("span", "tab-dot"));
    } else {
      const img = el("img", "tab-icon");
      img.src = iconSrc(name, false, false);
      img.alt = "";
      tab.append(img);
    }

    tab.append(el("span", "tab-name", name));

    const close = el("button", "tab-close");
    close.type = "button";
    close.append(icon("i-x", 11));
    close.addEventListener("click", (e) => {
      e.stopPropagation();
      state.tabs = state.tabs.filter((p) => p !== path);
      state.dirty.delete(path);
      if (state.active === path) state.active = state.tabs[0] || null;
      renderTabs();
      syncEditor();
    });
    tab.append(close);

    tab.addEventListener("click", () => openFile(path));
    tabbar.append(tab);
  });
}

function openFile(path) {
  if (!path) return;
  if (!state.tabs.includes(path)) state.tabs.push(path);
  state.active = path;
  setPane("editor");
  renderTabs();
  syncEditor();
}

/* ── Editor ────────────────────────────────────────────────────────────────── */

const codeEl = $("#code");
const codeInput = $("#code-input");
const gutterInner = $("#gutter-inner");
const activeLine = $("#active-line");
const codeScroll = $("#code-scroll");
const completions = $("#completions");
const stPos = $("#st-pos");
const stLang = $("#st-lang");

const LINE_HEIGHT = 21.45;
const PAD_Y = 8;
let charWidth = 7.8;

function syncEditor() {
  const known = !!state.active && state.active in DOCS;
  const text = known ? DOCS[state.active] : "";
  codeInput.value = text;
  codeInput.readOnly = !known;
  $("#code-empty").hidden = known;
  codeInput.selectionStart = codeInput.selectionEnd = 0;
  paint();
  codeInput.scrollTop = 0;
  codeInput.scrollLeft = 0;
  syncScroll();
  setStatusLanguage(state.active);
}

function paint() {
  const text = codeInput.value;
  codeEl.innerHTML = Lyn.highlight(text) + "\n";
  const lines = text.split("\n").length;
  let numbers = "";
  for (let i = 1; i <= lines; i += 1) numbers += `<div class="gutter-line">${i}</div>`;
  gutterInner.innerHTML = numbers;
  updateCaret();
}

function syncScroll() {
  codeEl.style.transform = `translate(${-codeInput.scrollLeft}px, ${-codeInput.scrollTop}px)`;
  gutterInner.style.transform = `translateY(${-codeInput.scrollTop}px)`;
  positionActiveLine();
}

function caret() {
  const before = codeInput.value.slice(0, codeInput.selectionStart || 0);
  const line = before.split("\n").length - 1;
  const col = before.length - before.lastIndexOf("\n") - 1;
  return { line, col, index: codeInput.selectionStart || 0 };
}

function positionActiveLine() {
  const { line } = caret();
  activeLine.style.top = `${PAD_Y + line * LINE_HEIGHT - codeInput.scrollTop}px`;
  $$(".gutter-line", gutterInner).forEach((node, i) => node.classList.toggle("is-active", i === line));
}

function updateCaret() {
  const { line, col } = caret();
  stPos.textContent = `Ln ${line + 1}, Col ${col + 1}`;
  positionActiveLine();
}

function setStatusLanguage(path) {
  if (!path) return;
  stLang.textContent = path.endsWith(".lyn") ? "Lyn" : path.endsWith(".json") ? "JSON" : "Plain";
}

codeInput.addEventListener("input", () => {
  if (state.active) {
    DOCS[state.active] = codeInput.value;
    state.dirty.add(state.active);
    renderTabs();
  }
  paint();
  syncScroll();
  updateCompletions();
});

codeInput.addEventListener("scroll", syncScroll);
codeInput.addEventListener("click", () => { updateCaret(); updateCompletions(); });
codeInput.addEventListener("keyup", updateCaret);

codeInput.addEventListener("keydown", (e) => {
  if (e.key === "Tab") {
    e.preventDefault();
    insertText("    ");
  }
  if (e.key === "Enter" && !completions.hidden && selectedCompletion) {
    e.preventDefault();
    applyCompletion(selectedCompletion);
  }
});

/* ── Completions ───────────────────────────────────────────────────────────── */

let completionItems = [];
let selectedCompletion = null;

function prefixBeforeCaret() {
  const { index } = caret();
  const before = codeInput.value.slice(0, index);
  const match = before.match(/[A-Za-z_][A-Za-z0-9_]*$/);
  return match ? match[0] : "";
}

function updateCompletions() {
  if (state.pane !== "editor") return hideCompletions();
  const prefix = prefixBeforeCaret();
  if (prefix.length < 1) return hideCompletions();

  const items = Lyn.complete(prefix, 6);
  if (!items.length) return hideCompletions();

  completionItems = items;
  selectedCompletion = items[0];
  completions.replaceChildren();

  items.forEach((item, i) => {
    const row = el("button", `completion${i === 0 ? " is-selected" : ""}`);
    row.type = "button";
    row.append(el("span", "completion-kind", item.kind));
    row.append(el("span", "completion-label", item.label));
    row.append(el("span", "completion-detail", item.detail));
    row.addEventListener("mousedown", (e) => {
      e.preventDefault();
      applyCompletion(item);
    });
    completions.append(row);
  });

  placeCompletions();
  completions.hidden = false;
}

function placeCompletions() {
  const { line, col } = caret();
  const pane = $("#panes").getBoundingClientRect();
  const scroll = codeScroll.getBoundingClientRect();

  let left = scroll.left - pane.left + 12 + col * charWidth - codeInput.scrollLeft;
  let top = scroll.top - pane.top + PAD_Y + (line + 1) * LINE_HEIGHT - codeInput.scrollTop;

  const width = completions.offsetWidth || 200;
  const height = completions.offsetHeight || 120;
  left = Math.max(8, Math.min(left, pane.width - width - 8));
  if (top + height > pane.height - 8) top = Math.max(8, top - LINE_HEIGHT - height);

  completions.style.left = `${left}px`;
  completions.style.top = `${top}px`;
}

function hideCompletions() {
  completions.hidden = true;
  completionItems = [];
  selectedCompletion = null;
}

function applyCompletion(item) {
  const { index } = caret();
  const before = codeInput.value.slice(0, index);
  const prefix = (before.match(/[A-Za-z_][A-Za-z0-9_]*$/) || [""])[0];
  const start = index - prefix.length;
  const template = item.body || item.label;

  let body = "";
  let cursor = -1;
  let last = 0;
  const pattern = /\$\{(\d+):([^}]*)\}|\$0/g;
  let match;
  while ((match = pattern.exec(template)) !== null) {
    body += template.slice(last, match.index);
    if (cursor < 0) cursor = body.length;
    if (match[2] != null) body += match[2];
    last = pattern.lastIndex;
  }
  body += template.slice(last);
  if (cursor < 0) cursor = body.length;

  codeInput.value = codeInput.value.slice(0, start) + body + codeInput.value.slice(index);
  codeInput.selectionStart = codeInput.selectionEnd = start + cursor;
  DOCS[state.active] = codeInput.value;
  state.dirty.add(state.active);
  renderTabs();
  paint();
  syncScroll();
  hideCompletions();
  codeInput.focus();
}

/* ── Extra keys ────────────────────────────────────────────────────────────── */

const MOD_KEYS = [
  { label: "Esc", key: "escape" },
  { label: "Tab", key: "tab" },
  { label: "Ctrl", key: "ctrl" },
  { iconId: "i-arrow-left", key: "left" },
  { iconId: "i-arrow-up", key: "up" },
  { iconId: "i-arrow-down", key: "down" },
  { iconId: "i-arrow-right", key: "right" },
  { iconId: "i-backspace", key: "backspace" },
];

const SYM_KEYS = ["{", "}", "(", ")", "[", "]", ";", ":", "=", '"', "'", "/", "|", "~", "_", "-", "<", ">", "$"];

function buildKeys() {
  const mod = $("#keys-mod");
  const sym = $("#keys-sym");
  mod.replaceChildren();
  sym.replaceChildren();

  MOD_KEYS.forEach((spec) => {
    const key = el("button", "key");
    key.type = "button";
    if (spec.label) key.textContent = spec.label;
    else key.append(icon(spec.iconId, 14));
    key.dataset.key = spec.key;
    if (spec.key === "ctrl") key.id = "key-ctrl";
    key.addEventListener("mousedown", (e) => e.preventDefault());
    key.addEventListener("click", () => press(spec.key, null));
    mod.append(key);
  });

  SYM_KEYS.forEach((symbol) => {
    const key = el("button", "key is-sym", symbol);
    key.type = "button";
    key.addEventListener("mousedown", (e) => e.preventDefault());
    key.addEventListener("click", () => press("symbol", symbol));
    sym.append(key);
  });
}

function target() {
  const node = document.activeElement;
  if (node && (node.tagName === "TEXTAREA" || node.tagName === "INPUT")) return node;
  return state.pane === "editor" ? codeInput : null;
}

function insertText(text) {
  const node = target();
  if (!node) return;
  node.setRangeText(text, node.selectionStart, node.selectionEnd, "end");
  node.dispatchEvent(new Event("input", { bubbles: true }));
}

function press(key, symbol) {
  const node = target();

  if (key === "ctrl") {
    state.ctrl = !state.ctrl;
    $("#key-ctrl").classList.toggle("is-on", state.ctrl);
    return;
  }

  if (key === "escape") {
    if (state.ctrl) {
      node?.blur();
      state.ctrl = false;
      $("#key-ctrl").classList.remove("is-on");
      return;
    }
    hideCompletions();
    node?.blur();
    return;
  }

  if (!node) return;

  if (key === "tab") {
    insertText("    ");
    return;
  }

  if (key === "symbol") {
    insertText(symbol);
    return;
  }

  if (key === "backspace") {
    const start = node.selectionStart;
    const end = node.selectionEnd;
    if (start === end && start > 0) {
      node.setRangeText("", start - 1, start, "end");
    } else {
      node.setRangeText("", start, end, "end");
    }
    node.dispatchEvent(new Event("input", { bubbles: true }));
    return;
  }

  const delta = key === "left" ? -1 : key === "right" ? 1 : key === "up" ? -1 : 1;
  if (key === "left" || key === "right") {
    node.selectionStart = node.selectionEnd = Math.max(0, node.selectionStart + delta);
  } else if (node === codeInput) {
    const { line, col } = caret();
    const lines = codeInput.value.split("\n");
    const targetLine = Math.max(0, Math.min(lines.length - 1, line + delta));
    const colAt = Math.min(col, lines[targetLine].length);
    let index = 0;
    for (let i = 0; i < targetLine; i += 1) index += lines[i].length + 1;
    codeInput.selectionStart = codeInput.selectionEnd = index + colAt;
    updateCaret();
  }
}

/* ── Keyboard (system IME stand-in) ────────────────────────────────────────── */

const app = $("#app");
const extrakeys = $("#extrakeys");
const ime = $("#ime");

function buildIme() {
  const rows = [
    "qwertyuiop".split(""),
    "asdfghjkl".split(""),
    null,
    null,
  ];

  const r1 = $("#ime-row-1");
  rows[0].forEach((ch) => r1.append(imeKey(ch, ch)));

  const r2 = $("#ime-row-2");
  rows[1].forEach((ch) => r2.append(imeKey(ch, ch)));

  const r3 = $("#ime-row-3");
  const shift = imeKey("", null, "is-wide is-fn");
  shift.append(icon("i-shift", 15));
  r3.append(shift);
  "zxcvbnm".split("").forEach((ch) => r3.append(imeKey(ch, ch)));
  const back = imeKey("", "backspace", "is-wide is-fn");
  back.append(icon("i-backspace", 17));
  r3.append(back);

  const r4 = $("#ime-row-4");
  r4.append(imeKey("123", null, "is-wide is-fn"));
  r4.append(imeKey(",", ","));
  r4.append(imeKey("", " ", "is-space"));
  r4.append(imeKey(".", "."));
  const enter = imeKey("", "enter", "is-wide is-fn");
  enter.append(icon("i-enter", 16));
  r4.append(enter);
}

function imeKey(label, value, extra = "") {
  const key = el("button", `ime-key ${extra}`.trim(), label || null);
  key.type = "button";
  key.addEventListener("mousedown", (e) => e.preventDefault());
  key.addEventListener("click", () => {
    if (value === "backspace") return press("backspace", null);
    if (value === "enter") return submit();
    if (value) insertText(value);
  });
  return key;
}

function submit() {
  const node = document.activeElement;
  if (node === composer) return sendMessage();
  if (node && node.id === "term-in") return runCommand(node.value);
  if (node === codeInput) return insertText("\n");
}

function showKeyboard(show) {
  extrakeys.hidden = !show;
  ime.hidden = !show;
  app.classList.toggle("is-keyboard", show);
  if (show) {
    extrakeys.scrollTop = 0;
  }
}

document.addEventListener("focusin", (e) => {
  const node = e.target;
  if (node.matches("textarea, input")) showKeyboard(true);
});

document.addEventListener("focusout", () => {
  setTimeout(() => {
    const node = document.activeElement;
    if (!node || !node.matches("textarea, input")) showKeyboard(false);
    if (node !== codeInput) hideCompletions();
  }, 120);
});

/* ── Terminal ──────────────────────────────────────────────────────────────── */

const termEl = $("#term");

const SHELL_BANNER = [
  { text: "excode-core 0.1.0 · userspace aarch64 · ash 1.36", cls: "term-dim" },
  { text: "coreutils static · workspace mounted at ~/excode", cls: "term-dim" },
];

function termLine(text, cls) {
  const line = el("div", `term-line ${cls || ""}`.trim());
  line.textContent = text;
  return line;
}

function scrollTerm() {
  termEl.scrollTop = termEl.scrollHeight;
}

function buildTerminal() {
  termEl.replaceChildren();
  SHELL_BANNER.forEach((line) => termEl.append(termLine(line.text, line.cls)));
  appendPrompt();
}

function appendPrompt() {
  const row = el("div", "term-line term-prompt-line");
  row.style.display = "flex";

  const prompt = el("span", "term-prompt", "exelyn@android:~/excode$ ");
  row.append(prompt);

  const input = el("input", "term-in");
  input.id = "term-in";
  input.autocomplete = "off";
  input.spellcheck = false;
  input.setAttribute("aria-label", "Terminal input");
  row.append(input);

  termEl.append(row);
  input.addEventListener("keydown", (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      runCommand(input.value);
    }
  });
  scrollTerm();
  return input;
}

const COMMANDS = {
  ls: () => [
    ["core  android  preview  src  package.json  README.md", "term-blue"],
  ],
  "lyn build": () => [
    ["compiling excode-core v0.1.0 (aarch64-linux-android)", "term-dim"],
    ["[7/7] linking libexcode_core.so", "term-dim"],
    ["finished in 1.42s · 0 warnings · 0 errors", "term-green"],
  ],
  "lyn check": () => [["checked 8 modules · 0 diagnostics", "term-green"]],
  "agent list": () => [
    ["build    cli      /usr/local/bin/claude", "term-dim"],
    ["review   rest     https://openrouter.ai/api/v1", "term-dim"],
    ["local    socket   /run/excode/agent.sock", "term-dim"],
  ],
  "distro list": () => [
    ["ash 1.36        installed", "term-dim"],
    ["coreutils 9.5   installed", "term-dim"],
    ["lyn 0.1.0       installed", "term-dim"],
    ["git 2.47        available", "term-dim"],
  ],
  pwd: () => [["/data/data/com.exelyn.excode/files/home/excode", "term-dim"]],
  help: () => [
    ["ls · lyn build · lyn check · agent list · distro list · pwd · clear", "term-dim"],
  ],
};

function runCommand(raw) {
  const value = raw.trim();
  const input = $("#term-in");
  const row = input?.parentElement;
  if (row) {
    row.replaceChildren(el("span", "term-prompt", "exelyn@android:~/excode$ "), el("span", "", value));
  }

  if (value === "clear") {
    termEl.replaceChildren();
    appendPrompt();
    return;
  }

  const handler = COMMANDS[value];
  if (handler) {
    handler().forEach(([text, cls]) => termEl.append(termLine(text, cls)));
  } else if (value) {
    termEl.append(termLine(`ash: ${value.split(" ")[0]}: not found`, "term-red"));
  }

  appendPrompt();
  $("#term-in")?.focus();
}

$("#term-new").addEventListener("click", () => {
  termEl.replaceChildren();
  appendPrompt();
});

$("#term-close").addEventListener("click", () => setPane("editor"));

/* ── AI panel ──────────────────────────────────────────────────────────────── */

const thread = $("#thread");
const composer = $("#composer");

function msgLabel(text) {
  return el("div", "msg-label", text);
}

function addMessage(role, content) {
  const wrap = el("div", "msg");
  wrap.append(msgLabel(role));
  const body = el("div", "msg-body");
  body.textContent = content;
  wrap.append(body);
  thread.append(wrap);
  $("#home").classList.add("has-thread");
  thread.scrollTop = thread.scrollHeight;
  return body;
}

function toolCard(name, args) {
  const card = el("div", "toolcard");
  const head = el("div", "toolcard-head");
  head.append(icon("i-file-code", 11));
  head.append(el("span", "toolcard-name", name));
  head.append(el("span", "toolcard-args", args));
  head.append(icon("i-chevron-down", 11));
  card.append(head);
  return card;
}

const DIFF_LINES = [
  { text: "let n = io::read(master, buf)", kind: "del" },
  { text: "emit(buf)", kind: "del" },
  { text: "let n = io::read(master, buf, READ_CHUNK)", kind: "add" },
  { text: "emit(buf.slice(0, n))", kind: "add" },
];

function diffCard(file) {
  const card = el("div", "diffcard");

  const head = el("div", "diffhead");
  const title = el("span", "difftitle");
  title.append(document.createTextNode("Review AI changes: "));
  title.append(el("b", null, file));
  head.append(title);

  const reject = el("button", "btn btn-reject");
  reject.type = "button";
  reject.append(icon("i-x", 12), document.createTextNode("Reject"));
  const accept = el("button", "btn btn-accept");
  accept.type = "button";
  accept.append(icon("i-check", 12), document.createTextNode("Accept"));
  head.append(reject, accept);
  card.append(head);

  const body = el("div", "diffbody");
  DIFF_LINES.forEach((line) => {
    const row = el("div", `diffline is-${line.kind}`);
    row.append(el("span", "mark", line.kind === "add" ? "+" : "-"));
    row.append(el("span", null, line.text));
    body.append(row);
  });
  card.append(body);

  const resolve = (accepted) => {
    body.remove();
    head.querySelectorAll(".btn").forEach((b) => b.remove());
    const note = el("div", "diffresolved", accepted ? "Accepted · written to core/lyn/src/pty.lyn" : "Rejected · file unchanged");
    card.append(note);
  };
  accept.addEventListener("click", () => resolve(true));
  reject.addEventListener("click", () => resolve(false));

  return card;
}

function resetThread() {
  thread.replaceChildren();
  $("#home").classList.remove("has-thread");
  composer.value = "";
  composer.style.height = "auto";
}

function openSession(session) {
  resetThread();
  addMessage("You", session.prompt);

  const reply = el("div", "msg");
  reply.append(msgLabel("Assistant"));
  reply.append(el("div", "msg-body", session.reply));
  reply.append(toolCard("Read file", session.file));
  reply.append(diffCard(session.diff));
  thread.append(reply);
  thread.scrollTop = thread.scrollHeight;
}

function sendMessage() {
  const text = composer.value.trim();
  if (!text) return;
  composer.value = "";
  composer.style.height = "auto";
  addMessage("You", text);

  const wrap = el("div", "msg");
  wrap.append(msgLabel("Assistant"));
  const body = el("div", "msg-body");
  wrap.append(body);
  thread.append(wrap);

  const answer = "Reading the active buffer. I will propose the smallest edit that keeps the reader bounded and the IPC frame intact.";
  let i = 0;
  const timer = setInterval(() => {
    body.textContent = answer.slice(0, i);
    thread.scrollTop = thread.scrollHeight;
    i += 2;
    if (i > answer.length) {
      clearInterval(timer);
      body.textContent = answer;
      wrap.append(toolCard("Edit file", "core/lyn/src/pty.lyn"));
      wrap.append(diffCard("pty.lyn"));
      thread.scrollTop = thread.scrollHeight;
    }
  }, 16);
}

$("#send").addEventListener("click", sendMessage);
composer.addEventListener("keydown", (e) => {
  if (e.key === "Enter" && !e.shiftKey) {
    e.preventDefault();
    sendMessage();
  }
});
composer.addEventListener("input", () => {
  composer.style.height = "auto";
  composer.style.height = `${Math.min(composer.scrollHeight, 96)}px`;
});

$("#new-chat").addEventListener("click", resetThread);
$("#mode").addEventListener("click", () => {
  const pill = $("#mode");
  const next = pill.textContent.trim().startsWith("Agent") ? "Ask" : "Agent";
  pill.replaceChildren(document.createTextNode(`${next} `), icon("i-chevron-down", 10));
  pill.classList.toggle("is-on", next !== "Agent");
});

/* ── Island ────────────────────────────────────────────────────────────────── */

function renderIsland() {
  const card = ISLAND[state.island];
  $("#island-label").textContent = card.label;
  const holder = $("#island .island-icon");
  holder.replaceWith(icon(card.icon, 9));
  const fresh = $("#island svg");
  fresh.classList.add("island-icon");
}

$("#island-prev").addEventListener("click", () => {
  state.island = (state.island + ISLAND.length - 1) % ISLAND.length;
  renderIsland();
});
$("#island-next").addEventListener("click", () => {
  state.island = (state.island + 1) % ISLAND.length;
  renderIsland();
});

/* ── Distro sheet ──────────────────────────────────────────────────────────── */

const PACKAGES = [
  { name: "ash", version: "1.36", meta: "runtime · 112 KB", installed: true },
  { name: "coreutils-static", version: "9.5", meta: "runtime · 1.4 MB", installed: true },
  { name: "busybox-extras", version: "1.37", meta: "runtime · 620 KB", installed: true },
  { name: "lyn", version: "0.1.0", meta: "toolchain · 9.2 MB", installed: true },
  { name: "lyn-lsp", version: "0.1.0", meta: "toolchain · 3.1 MB", installed: false },
  { name: "git", version: "2.47", meta: "util · 6.8 MB", installed: false },
  { name: "ripgrep", version: "14.1", meta: "util · 1.2 MB", installed: false },
  { name: "fd", version: "10.2", meta: "util · 890 KB", installed: false },
];

function renderPackages() {
  const host = $("#pkgs");
  host.replaceChildren();

  PACKAGES.forEach((pkg) => {
    const row = el("div", "pkg");
    const text = el("div");
    text.append(el("div", "pkg-name", `${pkg.name} ${pkg.version}`));
    text.append(el("div", "pkg-meta", pkg.meta));
    row.append(text);

    const action = el("button", `pkg-action${pkg.installed ? " is-done" : ""}`, pkg.installed ? "Installed" : "Install");
    action.type = "button";
    if (!pkg.installed) {
      action.addEventListener("click", () => {
        pkg.installed = true;
        renderPackages();
      });
    }
    row.append(action);
    host.append(row);
  });
}

const sheet = $("#sheet");

$("#open-settings").addEventListener("click", () => {
  renderPackages();
  sheet.hidden = false;
});

$$("[data-close]").forEach((node) => node.addEventListener("click", () => {
  const target = node.closest(".sheet");
  if (target) target.hidden = true;
}));

/* ── Boot ──────────────────────────────────────────────────────────────────── */

buildKeys();
buildIme();
renderTree();
renderTabs();
syncEditor();
buildTerminal();
resetThread();
renderIsland();

const PANES = ["home", "explorer", "editor", "shell"];
const hashPane = PANES.indexOf(location.hash.slice(1));
if (hashPane >= 0) setPane(PANES[hashPane]);
window.addEventListener("hashchange", () => {
  const i = PANES.indexOf(location.hash.slice(1));
  if (i >= 0) setPane(PANES[i]);
});

window.Excode = { setPane, openFile, resetThread, openSession };

document.fonts.ready.then(() => {
  const canvas = document.createElement("canvas");
  const ctx = canvas.getContext("2d");
  const style = getComputedStyle(codeInput);
  ctx.font = `${style.fontSize} ${style.fontFamily}`;
  charWidth = ctx.measureText("M").width || 7.8;
  paint();
  syncScroll();
});

window.addEventListener("resize", () => {
  if (!completions.hidden) placeCompletions();
});
