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

/* ── Backend ───────────────────────────────────────────────────────────────── */

async function apiGet(route, params, signal) {
  const query = new URLSearchParams(params || {}).toString();
  const res = await fetch(query ? `${route}?${query}` : route, { cache: "no-store", signal });
  return res.json();
}

async function apiPost(route, body) {
  const res = await fetch(route, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body || {}),
  });
  return res.json();
}

function toast(text, isError) {
  let node = $("#toast");
  if (!node) {
    node = el("div", "toast");
    node.id = "toast";
    document.body.append(node);
  }
  node.textContent = text;
  node.classList.toggle("is-error", !!isError);
  node.classList.add("is-visible");
  clearTimeout(node._timer);
  node._timer = setTimeout(() => node.classList.remove("is-visible"), 2600);
}

/* ── Workspace data ────────────────────────────────────────────────────────── */

const DOCS = {};


let TREE = [];
const DIRS = new Map();

function openDirs() {
  const open = new Set();
  const mark = (nodes) => nodes.forEach((node) => {
    if (!node.dir) return;
    if (node.open) open.add(node.path);
    const kids = DIRS.get(node.path);
    if (kids) mark(kids);
  });
  mark(TREE);
  return open;
}

function applyOpen(nodes, open) {
  nodes.forEach((node) => {
    if (!node.dir) return;
    node.open = open.has(node.path);
    const kids = DIRS.get(node.path);
    if (kids) applyOpen(kids, open);
  });
}

async function loadDir(path, force) {
  if (!force && DIRS.has(path)) return DIRS.get(path);
  const res = await apiGet("/api/tree", { path, depth: 1 });
  if (res.error) throw new Error(res.error);
  const nodes = (res.tree || []).map((node) => ({ ...node, open: false }));
  DIRS.set(path, nodes);
  return nodes;
}

async function hydrate(nodes, open) {
  for (const node of nodes) {
    if (!node.dir) continue;
    node.open = open.has(node.path);
    if (!node.open) continue;
    try {
      await hydrate(await loadDir(node.path), open);
    } catch (err) {
      node.open = false;
      toast(`${node.path}: ${err.message}`, true);
    }
  }
}

function openTreeMenu(node, x, y) {
  closeTreeMenu();
  const menu = el("div", "treemenu");
  menu.id = "treemenu";
  const item = (label, run) => {
    const button = el("button", "treemenu-item", label);
    button.type = "button";
    button.addEventListener("click", () => {
      closeTreeMenu();
      run();
    });
    menu.append(button);
  };
  if (node.dir) item("New file here", () => createFile(node.path));
  item("Rename", () => renamePath(node.path));
  item("Delete", () => deletePath(node.path, node.dir));
  menu.style.left = `${Math.min(x, window.innerWidth - 190)}px`;
  menu.style.top = `${Math.min(y, window.innerHeight - 150)}px`;
  document.body.append(menu);
  setTimeout(() => document.addEventListener("click", closeTreeMenu, { once: true }), 0);
}

function closeTreeMenu() {
  $("#treemenu")?.remove();
}

function ask(options) {
  return new Promise((resolve) => {
    const sheet = $("#sheet-ask");
    $("#ask-title").textContent = options.title || "New file";
    $("#ask-label").textContent = options.label || "PATH";
    const input = $("#ask-input");
    input.value = options.value || "";
    input.placeholder = options.placeholder || "";
    const confirm = $("#ask-confirm");
    confirm.textContent = options.confirm || "Create";
    sheet.hidden = false;
    setTimeout(() => {
      input.focus();
      const dot = input.value.lastIndexOf(".");
      const cut = input.value.lastIndexOf("/") + 1;
      if (dot > cut) input.setSelectionRange(cut, dot);
      else input.select();
    }, 60);

    const finish = (value) => {
      sheet.hidden = true;
      input.blur();
      confirm.removeEventListener("click", onConfirm);
      input.removeEventListener("keydown", onKey);
      sheet.querySelectorAll("[data-close]").forEach((node) => node.removeEventListener("click", onCancel));
      resolve(value);
    };
    const onConfirm = () => finish(input.value.trim() || null);
    const onCancel = () => finish(null);
    const onKey = (event) => {
      if (event.key === "Enter") {
        event.preventDefault();
        onConfirm();
      }
    };
    confirm.addEventListener("click", onConfirm);
    input.addEventListener("keydown", onKey);
    sheet.querySelectorAll("[data-close]").forEach((node) => node.addEventListener("click", onCancel));
  });
}

const LYN_SCAFFOLD = `// ${""}\nmodule main\n\nfn main() -> Int {\n    println("hello from Lyn")\n    return 0\n}\n`;

async function createFile(base) {
  const name = await ask({ title: "New file", label: "PATH", value: base ? `${base}/` : "", confirm: "Create" });
  if (!name) return;
  const seed = name.endsWith(".lyn") ? LYN_SCAFFOLD.replace("// ", `// ${name.split("/").pop()}`) : "";
  const res = await apiPost("/api/newfile", { path: name, content: seed });
  if (res.error === "exists") return openFile(name);
  if (res.error) return toast(res.error, true);
  await loadTree();
  openFile(name);
}

async function renamePath(path) {
  const to = await ask({ title: "Rename", label: "NEW PATH", value: path, confirm: "Rename" });
  if (!to || to === path) return;
  const res = await apiPost("/api/rename", { path, to });
  if (res.error) return toast(res.error, true);
  if (DOCS[path] !== undefined) {
    DOCS[to] = DOCS[path];
    delete DOCS[path];
  }
  state.tabs = state.tabs.map((tab) => (tab === path ? to : tab));
  if (state.active === path) state.active = to;
  await loadTree();
  renderTabs();
  syncEditor();
  toast(`Renamed to ${to}`);
}

async function deletePath(path, isDir) {
  const answer = await ask({
    title: `Delete ${isDir ? "folder" : "file"}`,
    label: path,
    value: path,
    confirm: "Delete",
  });
  if (answer !== path) return;
  const res = await apiPost("/api/delete", { path });
  if (res.error) return toast(res.error, true);
  delete DOCS[path];
  state.dirty.delete(path);
  state.tabs = state.tabs.filter((tab) => tab !== path);
  if (state.active === path) state.active = state.tabs[0] || null;
  await loadTree();
  renderTabs();
  syncEditor();
  toast(`Deleted ${isDir ? "folder" : "file"} ${path}`);
}

async function loadTree() {
  const open = openDirs();
  DIRS.clear();
  try {
    const res = await apiGet("/api/tree", { depth: 1 });
    if (res.error) throw new Error(res.error);
    if (res.root) state.root = res.root;
    TREE = (res.tree || []).map((node) => ({ ...node, open: false }));
  } catch (err) {
    toast(`Workspace unavailable: ${err.message}`, true);
    TREE = [];
  }
  await hydrate(TREE, open);
  renderTree();
  return TREE;
}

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
  folder: "~/excode",
  shell: "ash · idle",
  agentConfigured: false,
  agentLabel: "no agent configured",
  history: [],
  root: "",
};

function islandCards() {
  return [
    { icon: "i-folder", label: state.folder },
    { icon: "i-terminal", label: state.shell },
    { icon: "i-cpu", label: state.agentConfigured ? `${state.agentLabel} · configured` : "no agent configured" },
  ];
}



/* ── Attachments ───────────────────────────────────────────────────────────── */

const attachButton = $("#attach");
const attachInput = $("#attach-input");
const attachStrip = $("#attachments");
const pending = [];

const TEXT_EXT = [".lyn", ".md", ".txt", ".json", ".jsonc", ".js", ".ts", ".tsx", ".jsx", ".py", ".sh", ".css", ".html", ".yml", ".yaml", ".toml", ".rs", ".go", ".c", ".h", ".csv", ".log"];

function attachSupport() {
  const acp = window.ExcodeAcp;
  if (acp && acp.isActive()) {
    const caps = acp.capabilities() || {};
    return { image: !!caps.image, text: true, agent: acp.name() };
  }
  const cfg = agentConfig();
  if (!cfg) return { image: false, text: false, agent: "" };
  return { image: Boolean(cfg.vision), text: true, agent: cfg.name };
}

function prettySize(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function paintAttachState() {
  const support = attachSupport();
  const any = support.image || support.text;
  attachButton.setAttribute("aria-disabled", String(!any));
  attachButton.classList.toggle("is-off", !any);
  const accept = [support.text ? TEXT_EXT.join(",") : "", support.image ? "image/*" : ""].filter(Boolean).join(",");
  attachInput.accept = accept;
  attachStrip.hidden = pending.length === 0;
  attachButton.title = any
    ? support.image ? "Attach files or images" : "Attach text files"
    : "Attachments are unavailable for this agent";
}

function paintAttachments() {
  attachStrip.replaceChildren();
  pending.forEach((item) => {
    const chip = el("div", "attach-chip");
    if (item.kind === "image" && item.preview) {
      const img = el("img", "attach-thumb");
      img.src = item.preview;
      img.alt = "";
      chip.append(img);
    } else {
      chip.append(el("span", "attach-ext", (item.name.split(".").pop() || "file").slice(0, 4)));
    }
    const text = el("span", "attach-name");
    text.append(el("b", "", item.name));
    text.append(el("span", "", prettySize(item.size)));
    chip.append(text);
    const remove = el("button", "attach-remove", "\u00d7");
    remove.type = "button";
    remove.setAttribute("aria-label", `Remove ${item.name}`);
    remove.addEventListener("click", () => {
      const at = pending.indexOf(item);
      if (at >= 0) pending.splice(at, 1);
      paintAttachments();
      paintAttachState();
    });
    chip.append(remove);
    attachStrip.append(chip);
  });
  attachStrip.hidden = pending.length === 0;
}

async function addFiles(files) {
  const support = attachSupport();
  for (const file of files) {
    const isImage = file.type.startsWith("image/");
    if (isImage && !support.image) {
      toast(`${support.agent || "This agent"} accepts text prompts only, so images cannot be attached.`, true);
      continue;
    }
    if (!isImage && !support.text) {
      toast(`${support.agent || "This agent"} does not accept file attachments.`, true);
      continue;
    }
    if (file.size > 12 * 1024 * 1024) {
      toast(`${file.name} is larger than the 12 MB attachment limit.`, true);
      continue;
    }
    const data = await readAsDataURL(file);
    const res = await apiPost("/api/upload", { name: file.name, mime: file.type || "text/plain", data });
    if (res.error) {
      toast(res.error, true);
      continue;
    }
    pending.push({ ...res, preview: isImage ? data : "" });
  }
  paintAttachments();
  paintAttachState();
}

function readAsDataURL(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ""));
    reader.onerror = () => reject(new Error("the file could not be read"));
    reader.readAsDataURL(file);
  });
}

attachButton.addEventListener("click", () => {
  const support = attachSupport();
  if (!support.image && !support.text) {
    const named = support.agent ? `${support.agent} is not connected` : "No agent is connected";
    toast(`${named}. Attachments become available once an agent that accepts them is running.`, true);
    return;
  }
  attachInput.value = "";
  attachInput.click();
});

attachInput.addEventListener("change", () => {
  if (attachInput.files && attachInput.files.length) addFiles([...attachInput.files]);
});

function takeAttachments() {
  const items = pending.splice(0, pending.length);
  paintAttachments();
  paintAttachState();
  return items;
}

function describeAttachments() {
  return pending
    .map((item) => (item.kind === "image" ? `- image: ${item.name}` : `- file: ${item.name}`))
    .join("\n");
}

/* ── Sessions ──────────────────────────────────────────────────────────────── */

function agentLabelNow() {
  const acp = window.ExcodeAcp;
  if (acp && acp.isActive()) return acp.name();
  const cfg = agentConfig();
  return cfg ? cfg.name : "agent";
}

function startSession() {
  if (window.ExcodeThread) window.ExcodeThread.start(agentLabelNow());
}

function recordEvent(event) {
  if (window.ExcodeThread) window.ExcodeThread.note(event);
}

function persistSession() {
  if (window.ExcodeThread) window.ExcodeThread.persist();
  paintHistory();
}

function renderStoredSession(session) {
  thread.replaceChildren();
  (session.events || []).forEach((event) => {
    if (event.type === "user") {
      addMessage("You", event.text || "");
      return;
    }
    if (event.type === "assistant") {
      const body = addMessage(session.agent || "agent", "");
      if (window.ExcodeThread) body.append(window.ExcodeThread.render(event.text || ""));
      else body.textContent = event.text || "";
      return;
    }
    if (event.type === "tool" && event.title) {
      const row = el("div", "act");
      row.append(el("span", "act-dot"));
      row.append(el("span", "act-kind", event.kind || "tool"));
      row.append(el("span", "act-title", event.title));
      thread.append(row);
      return;
    }
    /* Approvals were answered inside the turn they belong to. Replaying them
     * as cards buries the conversation, so the tool rows carry the record. */
  });
  if (!session.events || !session.events.length) {
    const empty = el("div", "thread-empty", "This session has no turns yet.");
    thread.append(empty);
  }
  $("#home").classList.toggle("has-thread", !!thread.childElementCount);
  ThreadScroll.toBottom(true);
}

function resumeSession(id) {
  const store = window.ExcodeThread;
  if (!store) return;
  const session = id ? store.find(id) : store.list()[0];
  if (!session) return false;
  store.adopt(session);
  renderStoredSession(session);
  closeDrawer();
  return true;
}

function newSession() {
  closeDrawer();
  resetThread();
  startSession();
  setPane("home");
  requestAnimationFrame(() => composer.focus());
}

function paintHistory() {
  const host = $("#history-list");
  if (!host || !window.ExcodeThread) return;
  host.replaceChildren();
  const list = window.ExcodeThread.list();
  if (!list.length) {
    host.append(el("p", "drawer-empty", "No conversations yet. Send a prompt and it will be saved here."));
    return;
  }
  list.forEach((session) => {
    const row = el("button", "drawer-row");
    row.type = "button";
    const title = el("span", "drawer-row-title", session.title || "Untitled session");
    const meta = el("span", "drawer-row-meta", `${session.agent || "agent"} · ${relativeTime(session.at)} · ${session.events.length} events`);
    row.append(title, meta);
    row.addEventListener("click", () => resumeSession(session.id));
    host.append(row);
  });
}

function relativeTime(at) {
  const diff = Math.max(0, Date.now() - (at || Date.now()));
  const mins = Math.round(diff / 60000);
  if (mins < 1) return "just now";
  if (mins < 60) return `${mins}m ago`;
  const hours = Math.round(mins / 60);
  if (hours < 24) return `${hours}h ago`;
  return `${Math.round(hours / 24)}d ago`;
}

function openDrawer() {
  const drawer = $("#history-drawer");
  if (!drawer) return;
  paintHistory();
  drawer.hidden = false;
}

function closeDrawer() {
  const drawer = $("#history-drawer");
  if (drawer) drawer.hidden = true;
}

function syncSessionControls() {
  const split = $("#chat-history");
  if (split) split.hidden = state.pane !== "home";
}

/* ── Panes ─────────────────────────────────────────────────────────────────── */

function setPane(name) {
  state.pane = name;
  syncSessionControls();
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

function paintFolderMeta() {
  const meta = $("#folder-meta");
  if (!meta) return;
  meta.textContent = TREE.length ? `${TREE.length} items` : "";
}

function renderTree() {
  treeEl.replaceChildren();
  paintFolderMeta();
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

      row.addEventListener("click", async () => {
        if (!node.dir) {
          openFile(node.path);
          return;
        }
        node.open = !node.open;
        renderTree();
        if (!node.open || DIRS.has(node.path)) return;
        const row = treeEl.querySelector(`.tree-row[data-path="${CSS.escape(node.path)}"]`);
        row?.classList.add("is-loading");
        try {
          await loadDir(node.path);
        } catch (err) {
          node.open = false;
          toast(`${node.path}: ${err.message}`, true);
        }
        renderTree();
      });
      row.addEventListener("contextmenu", (e) => {
        e.preventDefault();
        openTreeMenu(node, e.clientX, e.clientY);
      });
      let hold;
      row.addEventListener("touchstart", (e) => {
        const touch = e.touches[0];
        hold = setTimeout(() => openTreeMenu(node, touch.clientX, touch.clientY), 480);
      }, { passive: true });
      row.addEventListener("touchend", () => clearTimeout(hold));
      row.addEventListener("touchmove", () => clearTimeout(hold), { passive: true });

      treeEl.append(row);
      const kids = node.dir && node.open ? DIRS.get(node.path) : null;
      if (kids) walk(kids, depth + 1);
    });
  };
  walk(TREE, 0);
}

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
  const save = $("#save-file");
  if (save) save.hidden = state.dirty.size === 0;
}

async function openFile(path) {
  if (!path) return;
  if (!state.tabs.includes(path)) state.tabs.push(path);
  state.active = path;
  setPane("editor");
  renderTabs();
  if (!(path in DOCS)) {
    try {
      const res = await apiGet("/api/file", { path });
      DOCS[path] = res.error ? "" : res.content;
      if (res.error) toast(`${path}: ${res.error}`, true);
    } catch (err) {
      DOCS[path] = "";
      toast(`${path}: ${err.message}`, true);
    }
  }
  syncEditor();
}

async function saveActive() {
  const path = state.active;
  if (!path || !(path in DOCS)) return;
  try {
    const res = await apiPost("/api/file", { path, content: DOCS[path] });
    if (res.ok) {
      state.dirty.delete(path);
      renderTabs();
      toast(`Saved ${path}`);
    } else {
      toast(res.error || "Save failed", true);
    }
  } catch (err) {
    toast(`Save failed: ${err.message}`, true);
  }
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

function lineHeight() {
  const value = parseFloat(getComputedStyle(codeInput).lineHeight);
  return Number.isFinite(value) ? value : 21.45;
}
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
  activeLine.style.top = `${PAD_Y + line * lineHeight() - codeInput.scrollTop}px`;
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
  let top = scroll.top - pane.top + PAD_Y + (line + 1) * lineHeight() - codeInput.scrollTop;

  const width = completions.offsetWidth || 200;
  const height = completions.offsetHeight || 120;
  left = Math.max(8, Math.min(left, pane.width - width - 8));
  if (top + height > pane.height - 8) top = Math.max(8, top - lineHeight() - height);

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
    key.dataset.key = symbol;
    key.setAttribute("aria-label", symbol);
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

  if (state.pane === "shell" && window.shellPress) {
    if (key === "ctrl") {
      state.ctrl = !state.ctrl;
      $("#key-ctrl").classList.toggle("is-on", state.ctrl);
      return;
    }
    if (window.shellPress(key, symbol)) return;
  }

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

/* ── Extra keys ───────────────────────────────────────────────────────────── */

const app = $("#app");
const extrakeys = $("#extrakeys");

function submit() {
  const node = document.activeElement;
  if (node === composer) return sendMessage();
  if (node === termInput) return shellRaw("\r");
  if (node === codeInput) return insertText("\n");
}

function showKeyboard(show) {
  extrakeys.hidden = !show;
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

const termOut = el("div", "term-out");
termOut.id = "term-out";
termOut.setAttribute("role", "log");
termOut.setAttribute("aria-live", "off");
const termBar = el("form", "term-bar");
const termPrompt = el("span", "term-prompt", "$");
const termInput = el("input", "term-in");
termInput.id = "term-in";
termInput.autocomplete = "off";
termInput.spellcheck = false;
termInput.setAttribute("aria-label", "Shell command");
termInput.placeholder = "Command";
termBar.append(termPrompt, termInput);
termEl.append(termOut, termBar);

const term = window.ExcodeTerm.create(termOut, { cols: 100, rows: 30 });

let shellId = null;
let shellCursor = 0;
let shellPending = null;
let shellFitFrame = 0;

function shellGeometry() {
  const style = getComputedStyle(termOut);
  const font = `${style.fontSize} ${style.fontFamily}`;
  const charWidth = window.ExcodeTerm.measureChar(font) || 7;
  const lineHeight = parseFloat(style.lineHeight) || parseFloat(style.fontSize) * 1.5 || 18;
  const pad = 24;
  const cols = Math.max(24, Math.floor((termOut.clientWidth - pad) / charWidth));
  const rows = Math.max(6, Math.floor((termOut.clientHeight - pad * 0.6) / lineHeight));
  return { cols, rows };
}

function fitShell(notify) {
  if (termOut.clientWidth < 40 || termOut.clientHeight < 40) return;
  const { cols, rows } = shellGeometry();
  if (!term.resize(cols, rows)) return;
  if (notify && shellId) apiPost("/api/shell/resize", { id: shellId, cols, rows }).catch(() => {});
}

async function startShell() {
  if (shellId) return shellId;
  if (shellPending) return shellPending;
  shellPending = (async () => {
    fitShell(false);
    const res = await apiPost("/api/shell/start", { cols: term.state.cols, rows: term.state.rows });
    if (!res.id) throw new Error(res.error || "could not start the shell");
    shellId = res.id;
    shellCursor = 0;
    apiPost("/api/shell/resize", { id: shellId, cols: term.state.cols, rows: term.state.rows }).catch(() => {});
    readerLoop();
    return shellId;
  })();
  try {
    return await shellPending;
  } finally {
    shellPending = null;
  }
}

/* The server holds a read open until the shell writes, so output arrives with
   the round trip instead of on a poll tick. Input pauses that read, because the
   input request itself returns the echo: one round trip per keystroke, and no
   way for two responses to interleave the same cursor range. */
let shellAbort = null;
let readerBusy = null;
let readerPaused = false;

async function readerLoop() {
  while (shellId) {
    if (readerPaused) {
      await new Promise((r) => setTimeout(r, 8));
      continue;
    }
    const id = shellId;
    const controller = new AbortController();
    shellAbort = controller;
    readerBusy = (async () => {
      try {
        const res = await apiGet("/api/shell/output", { id, since: shellCursor, wait: 15 }, controller.signal);
        if (typeof res.cursor === "number") {
          if (res.chunk) appendShell(res.chunk);
          shellCursor = res.cursor;
        }
        if (res.alive === false) {
          term.write("\r\n[shell exited]\r\n");
          shellId = null;
          return;
        }
      } catch (err) {
        if (err.name === "AbortError") return;
        await new Promise((r) => setTimeout(r, 220));
      }
    })();
    await readerBusy;
  }
}

async function pauseReader() {
  readerPaused = true;
  shellAbort?.abort();
  if (readerBusy) await readerBusy.catch(() => {});
}

function appendShell(text) {
  term.write(text);
}

/* Keystrokes are coalesced and sent in order: the PTY must see them exactly as
   typed, or readline redraws land in the wrong place. */
let inputBuffer = "";
let inputTimer = 0;
let inputChain = Promise.resolve();

function shellRaw(data) {
  inputBuffer += data;
  if (inputTimer) return inputChain;
  inputTimer = setTimeout(() => {
    inputTimer = 0;
    const payload = inputBuffer;
    inputBuffer = "";
    inputChain = inputChain.then(() => postInput(payload)).catch(() => {});
  }, 8);
  return inputChain;
}

async function postInput(data) {
  try {
    await startShell();
    await pauseReader();
    const res = await apiPost("/api/shell/input", { id: shellId, data, since: shellCursor });
    if (typeof res.cursor === "number") {
      if (res.chunk) appendShell(res.chunk);
      shellCursor = res.cursor;
    }
    if (res.alive === false) shellId = null;
  } catch (err) {
    term.write(`\r\n[${err.message}]\r\n`);
  } finally {
    readerPaused = false;
  }
}

/* The bar is a keyboard bridge, not an editor: every keystroke goes to the
   PTY so completion, history and cursor keys behave like the real thing. */
const SHELL_KEYSYM = {
  Enter: "\r",
  Backspace: "\x7f",
  Tab: "\t",
  Escape: "\x1b",
  ArrowUp: "\x1b[A",
  ArrowDown: "\x1b[B",
  ArrowLeft: "\x1b[D",
  ArrowRight: "\x1b[C",
  Home: "\x1b[H",
  End: "\x1b[F",
  Delete: "\x1b[3~",
  PageUp: "\x1b[5~",
  PageDown: "\x1b[6~",
};

function controlOf(ch) {
  const upper = ch.toUpperCase();
  return String.fromCharCode(upper.charCodeAt(0) - 64);
}

function unlatchCtrl() {
  state.ctrl = false;
  $("#key-ctrl")?.classList.remove("is-on");
}

termBar.addEventListener("submit", (e) => {
  e.preventDefault();
  termInput.value = "";
  shellRaw("\r");
});

termInput.addEventListener("keydown", (e) => {
  if (e.isComposing) return;
  if (e.ctrlKey && !e.metaKey && /^[a-zA-Z]$/.test(e.key)) {
    e.preventDefault();
    shellRaw(controlOf(e.key));
    unlatchCtrl();
    return;
  }
  if (state.ctrl) {
    if (e.key.length === 1 && !e.metaKey) {
      e.preventDefault();
      shellRaw(controlOf(e.key));
      unlatchCtrl();
      return;
    }
    unlatchCtrl();
  }
  const seq = SHELL_KEYSYM[e.key];
  if (seq) {
    e.preventDefault();
    shellRaw(seq);
    return;
  }
  if (e.key.length === 1 && !e.metaKey && !e.altKey) {
    e.preventDefault();
    shellRaw(e.key);
  }
});

/* Soft keyboards report Unidentified and only raise input events. */
termInput.addEventListener("input", (e) => {
  if (e.isComposing) return;
  const text = termInput.value;
  if (!text) return;
  termInput.value = "";
  shellRaw(text);
});

termInput.addEventListener("compositionend", () => {
  const text = termInput.value;
  termInput.value = "";
  if (text) shellRaw(text);
});

if ("ResizeObserver" in window) {
  const observer = new ResizeObserver(() => {
    if (shellFitFrame) return;
    shellFitFrame = requestAnimationFrame(() => {
      shellFitFrame = 0;
      fitShell(true);
    });
  });
  observer.observe(termOut);
}

/* Keys the bar offers for the editor are control sequences in the shell. */
const SHELL_KEYS = {
  tab: "\t",
  escape: "\x1b",
  backspace: "\x7f",
  left: "\x1b[D",
  right: "\x1b[C",
  up: "\x1b[A",
  down: "\x1b[B",
};

function shellPress(key, symbol) {
  if (key === "symbol") {
    shellRaw(symbol);
    return true;
  }
  const seq = SHELL_KEYS[key];
  if (!seq) return false;
  if (state.ctrl) {
    state.ctrl = false;
    $("#key-ctrl")?.classList.remove("is-on");
    if (key === "up") return shellRaw("\x1b[1;5A"), true;
    if (key === "down") return shellRaw("\x1b[1;5B"), true;
    if (key === "left") return shellRaw("\x1b[1;5D"), true;
    if (key === "right") return shellRaw("\x1b[1;5C"), true;
  }
  shellRaw(seq);
  return true;
}

window.shellPress = shellPress;

async function stopShell() {
  if (!shellId) return;
  const id = shellId;
  shellId = null;
  shellAbort?.abort();
  try {
    await apiPost("/api/shell/stop", { id });
  } catch (err) {
    /* session already gone */
  }
}

document.addEventListener("click", (event) => {
  const closer = event.target.closest("[data-close]");
  if (!closer) return;
  const sheet = closer.closest(".sheet");
  if (!sheet || sheet.id === "sheet-ask") return;
  if (sheet.id === "sheet") window.ExcodeSettings?.close();
  else sheet.hidden = true;
});

document.addEventListener("keydown", (event) => {
  if (event.key !== "Escape") return;
  const open = [...document.querySelectorAll(".sheet")].filter((sheet) => !sheet.hidden);
  if (!open.length) return;
  event.preventDefault();
  const top = open[open.length - 1];
  if (top.id === "sheet") window.ExcodeSettings?.close();
  else if (top.id === "sheet-ask") return;
  else top.hidden = true;
});

window.addEventListener("pagehide", () => {
  if (!shellId) return;
  navigator.sendBeacon("/api/shell/stop", JSON.stringify({ id: shellId }));
  shellId = null;
});

function buildTerminal() {
  if (!shellId) startShell().catch((err) => appendShell(`[${err.message}]\n`));
  setTimeout(() => termInput.focus(), 30);
}

$("#term-new").addEventListener("click", async () => {
  await stopShell();
  term.clear();
  termInput.value = "";
  startShell().catch((err) => term.write(`[${err.message}]\r\n`));
});

$("#term-close").addEventListener("click", () => setPane("editor"));

/* ── AI panel ──────────────────────────────────────────────────────────────── */

const thread = $("#thread");
const composer = $("#composer");

/* One scroll policy for the conversation: stay pinned to the newest line while
 * content grows, and let go the moment the reader scrolls up. Watching the
 * subtree is what keeps the last frame of a streamed answer visible — a single
 * scroll call after append lands short, because markdown, code blocks and
 * wrapping all add height afterwards. */
const ThreadScroll = (() => {
  let host = null;
  let pinned = true;
  let queued = false;

  function distance() {
    if (!host) return 0;
    return host.scrollHeight - host.clientHeight - host.scrollTop;
  }

  function pin() {
    queued = false;
    if (!host) return;
    host.scrollTop = host.scrollHeight;
  }

  function schedule() {
    if (!pinned || queued) return;
    queued = true;
    requestAnimationFrame(pin);
  }

  function attach(node) {
    if (!node) return;
    host = node;
    host.addEventListener("scroll", () => {
      pinned = distance() <= 48;
    }, { passive: true });
    new MutationObserver(schedule).observe(host, { childList: true, subtree: true, characterData: true });
    new ResizeObserver(() => {
      if (pinned) schedule();
    }).observe(host);
  }

  return {
    attach,
    toBottom(force) {
      if (force) pinned = true;
      if (pinned) schedule();
    },
    pinned: () => pinned,
  };
})();

ThreadScroll.attach(thread);
window.ExcodeScroll = ThreadScroll;

function msgLabel(text) {
  const label = el("div", "msg-label");
  const acp = window.ExcodeAcp;
  if (acp && acp.isActive() && text === acp.name() && acp.icon()) {
    const src = acp.icon();
    const img = el("img", "msg-logo");
    img.src = src;
    img.alt = "";
    if (/\.(png|webp|jpe?g)(\?|$)/i.test(src)) img.classList.add("mark-color");
    label.append(img);
  }
  label.append(document.createTextNode(text));
  return label;
}

function addMessage(role, content) {
  const wrap = el("div", role === "You" ? "msg is-user" : "msg");
  wrap.append(msgLabel(role));
  const body = el("div", "msg-body");
  if (content && window.ExcodeThread && role !== "You") {
    body.append(window.ExcodeThread.render(content));
  } else {
    body.textContent = content;
  }
  wrap.append(body);
  thread.append(wrap);
  $("#home").classList.add("has-thread");
  ThreadScroll.toBottom(true);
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

/* ── Greeting ──────────────────────────────────────────────────────────────── */

/* Time says hello, state says what to do next. The pick is stable for the hour
 * so the screen does not flicker on every repaint. */
const GREET = {
  morning: ["Good morning", "Morning", "Early start"],
  afternoon: ["Good afternoon", "Afternoon", "Back at it"],
  evening: ["Good evening", "Evening", "Ready when you are"],
  night: ["Working late", "Still up", "Quiet hours"],
};

function greetBucket(hour) {
  if (hour >= 5 && hour < 11) return "morning";
  if (hour >= 11 && hour < 17) return "afternoon";
  if (hour >= 17 && hour < 22) return "evening";
  return "night";
}

function paintGreeting() {
  const title = $("#greet-title");
  const sub = $("#greet-sub");
  if (!title || !sub) return;

  const now = new Date();
  const lines = GREET[greetBucket(now.getHours())];
  const day = Math.floor((now - new Date(now.getFullYear(), 0, 0)) / 86400000);
  title.textContent = lines[(day + now.getHours()) % lines.length];

  const project = window.ExcodeGit ? window.ExcodeGit.describe() : null;
  const agentReady = Boolean(window.ExcodeAcp?.isActive?.() || agentConfig());
  let text;
  if (project && project.kind === "github") {
    text = `The agent works on ${project.label} at ${project.branch}. Describe the change you want.`;
  } else if (!agentReady) {
    text = "Connect an agent once, then describe the change you want. Everything runs on this device.";
  } else if (window.ExcodeAcp?.isActive?.() && window.ExcodeAcp.model?.()) {
    text = `${window.ExcodeAcp.name()} on ${window.ExcodeAcp.model()}. Describe the change you want.`;
  } else if (window.ExcodeThread && window.ExcodeThread.list().length) {
    text = "Your last session is saved. Start a new turn, or reopen it from the chat tab.";
  } else {
    text = "Workspace, Exelyn Shell and your agent run on this device.";
  }
  sub.textContent = text;
}

const APPROVAL_KEY = "excode-approval";
const APPROVAL_MODES = ["manual", "normal", "auto"];
const APPROVAL_LABEL = { manual: "Manual", normal: "Normal", auto: "Auto" };
const APPROVAL_HINT = {
  manual: "Approval: every action waits for you",
  normal: "Approval: reads run on their own, writes and commands wait",
  auto: "Approval: the agent acts without asking",
};
const READ_ONLY_KIND = /^(read|fetch|search|list|glob|grep|inspect|view|think|plan)/;

function approvalMode() {
  const stored = localStorage.getItem(APPROVAL_KEY);
  return APPROVAL_MODES.includes(stored) ? stored : "normal";
}

function approvalAllows(kind) {
  const mode = approvalMode();
  if (mode === "auto") return true;
  if (mode === "normal") return READ_ONLY_KIND.test(String(kind || "").toLowerCase());
  return false;
}

function paintApproval() {
  const button = $("#approval");
  const label = $("#approval-label");
  if (!button || !label) return;
  const mode = approvalMode();
  button.dataset.mode = mode;
  button.title = APPROVAL_HINT[mode];
  button.classList.toggle("is-on", mode !== "normal");
  label.textContent = APPROVAL_LABEL[mode];
}

function cycleApproval() {
  const next = APPROVAL_MODES[(APPROVAL_MODES.indexOf(approvalMode()) + 1) % APPROVAL_MODES.length];
  localStorage.setItem(APPROVAL_KEY, next);
  paintApproval();
  toast(APPROVAL_HINT[next]);
}

const AGENT_KEY = "excode-agent";

function agentKind() {
  return localStorage.getItem("excode-agent-kind") || "custom";
}

function agentConfig() {
  try {
    return JSON.parse(localStorage.getItem(AGENT_KEY) || "null");
  } catch (err) {
    return null;
  }
}

function setAgentConfig(config) {
  if (config) localStorage.setItem(AGENT_KEY, JSON.stringify(config));
  else localStorage.removeItem(AGENT_KEY);
  state.agentConfigured = !!config;
  state.agentLabel = config ? config.name : "no agent configured";
  renderIsland();
  if (window.Excode && window.Excode.paintAgentRow) window.Excode.paintAgentRow();
}

function noticeTurn(text) {
  const wrap = el("div", "msg");
  wrap.append(msgLabel("Assistant"));
  const body = el("div", "msg-body is-notice");
  body.textContent = text;
  wrap.append(body);
  const action = el("button", "msg-action", "Configure Agent");
  action.type = "button";
  action.addEventListener("click", () => {
    const sheet = $("#sheet-agent");
    if (sheet) sheet.hidden = false;
  });
  wrap.append(action);
  thread.append(wrap);
  ThreadScroll.toBottom(true);
}

function workspaceContext() {
  const active = state.active ? `Open file: ${state.active}` : "No file open";
  const rows = [];
  const walk = (nodes, depth) => nodes.forEach((node) => {
    if (rows.length > 60) return;
    rows.push(`${"  ".repeat(depth)}${node.name}${node.dir ? "/" : ""}`);
    const kids = node.dir && node.open ? DIRS.get(node.path) : null;
    if (kids) walk(kids, depth + 1);
  });
  walk(TREE, 0);
  return `${active}\nWorkspace root: ${state.root || "workspace"}\nTree:\n${rows.join("\n")}`;
}

const BLOCK_LANGS = { html: "index.html", css: "styles.css", js: "app.js", lyn: "main.lyn", json: "config.json", md: "NOTES.md" };

function parseBlocks(text) {
  if (window.ExcodeThread && window.ExcodeThread.blocks) return window.ExcodeThread.blocks(text);
  return [];
}

function countDiff(before, after) {
  const oldLines = new Set((before || "").split("\n"));
  const newLines = new Set(after.split("\n"));
  let added = 0;
  let removed = 0;
  after.split("\n").forEach((line) => { if (!oldLines.has(line)) added += 1; });
  (before || "").split("\n").forEach((line) => { if (!newLines.has(line)) removed += 1; });
  return { added, removed };
}

async function renderApplyCards(body, text) {
  const blocks = parseBlocks(text).filter((block) => block.code.trim());
  if (!blocks.length) return;
  const wrap = el("div", "apply-list");
  wrap.append(el("div", "apply-title", "Proposed changes"));

  for (const block of blocks) {
    const target = block.file || BLOCK_LANGS[block.lang] || "snippet.txt";
    const card = el("div", "apply-card");
    const head = el("div", "apply-head");
    head.append(icon("i-file-code", 12));
    head.append(el("span", "apply-path", target));

    let before = "";
    try {
      const res = await apiGet("/api/file", { path: target });
      before = res.error ? "" : res.content;
    } catch (err) {
      before = "";
    }
    const { added, removed } = countDiff(before, block.code);
    head.append(el("span", "apply-stat", before ? `+${added} −${removed}` : `new · ${block.code.split("\n").length} lines`));
    card.append(head);

    /* The fenced block above already shows the content; the card carries the
     * path, the diff size and the decision. */
    const actions = el("div", "apply-actions");
    const accept = el("button", "apply-accept", "Accept");
    accept.type = "button";
    const reject = el("button", "apply-reject", "Reject");
    reject.type = "button";
    actions.append(reject, accept);
    card.append(actions);

    const write = async () => {
      const res = await apiPost("/api/file", { path: target, content: block.code });
      if (res.error) {
        toast(res.error, true);
        return false;
      }
      DOCS[target] = block.code;
      state.dirty.delete(target);
      actions.replaceChildren(el("span", "apply-done", `Written · ${target}`));
      card.classList.add("is-accepted");
      await loadTree();
      return true;
    };

    reject.addEventListener("click", () => {
      card.classList.add("is-rejected");
      actions.replaceChildren(el("span", "apply-done", "Rejected"));
    });
    accept.addEventListener("click", async () => {
      if (await write()) toast(`Applied ${target}`);
    });

    wrap.append(card);
    if (window.ExcodeApproval && window.ExcodeApproval.auto()) {
      card.classList.add("is-auto");
      if (await write()) toast(`Auto-applied ${target}`);
    }
  }
  body.after(wrap);
  ThreadScroll.toBottom(true);
}

async function streamApi(cfg, prompt, body) {
  state.history.push({ role: "user", content: prompt });
  const res = await fetch("/api/agent/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      endpoint: cfg.endpoint,
      key: cfg.key,
      model: cfg.model,
      messages: [
        {
          role: "system",
          content: [
            `You are ${cfg.name}, the coding agent inside Excode on this device.`,
            "Answer with complete files in fenced blocks. Put the relative path in the fence info, for example ```html src/index.html.",
            "Prefer a small number of complete files over fragments. Never invent shell output.",
            "Workspace context:",
            workspaceContext(),
          ].join("\n"),
        },
        ...state.history,
      ],
    }),
  });
  if (!res.ok || !res.body) throw new Error(`agent endpoint returned ${res.status}`);
  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let answer = "";
  for (;;) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const frames = buffer.split("\n\n");
    buffer = frames.pop() || "";
    for (const frame of frames) {
      const line = frame.split("\n").find((l) => l.startsWith("data:"));
      if (!line) continue;
      const data = line.slice(5).trim();
      if (!data || data === "[DONE]") continue;
      let payload;
      try {
        payload = JSON.parse(data);
      } catch (err) {
        continue;
      }
      if (payload.error) throw new Error(payload.error);
      if (payload.delta) {
        answer += payload.delta;
        if (window.ExcodeThread) {
          body.replaceChildren(window.ExcodeThread.render(answer));
        } else {
          body.textContent = answer;
        }
        ThreadScroll.toBottom(false);
      }
    }
  }
  state.history.push({ role: "assistant", content: answer });
  if (!answer) body.textContent = "The endpoint returned no content.";
  else await renderApplyCards(body, answer);
  recordEvent({ type: "assistant", text: answer });
  persistSession();
}

async function runCliAgent(cfg, prompt, body) {
  const args = [...(cfg.args || []), prompt];
  const res = await apiPost("/api/agent/cli", { binary: cfg.binary, args });
  if (res.error) throw new Error(res.error);
  const pre = el("pre", "msg-pre");
  const text = [res.stdout, res.stderr].filter(Boolean).join("\n");
  pre.textContent = text || `exited with status ${res.status}`;
  body.replaceChildren(pre);
  if (res.stdout) await renderApplyCards(body, res.stdout);
}

async function callSocketAgent(cfg, prompt, body) {
  const res = await apiPost("/api/agent/http", {
    url: `http://unix:${cfg.socket}:/`,
    body: { prompt, cwd: state.folder },
  });
  if (res.error) throw new Error(res.error);
  const pre = el("pre", "msg-pre");
  pre.textContent = res.body || `HTTP ${res.status}`;
  body.replaceChildren(pre);
}

function explainAgentError(message) {
  if (/HTTP 40[13]/.test(message)) {
    return `the provider refused this key (${message.slice(0, 60)}). Check that the key has API access enabled, or pick another model.`;
  }
  if (/HTTP 404/.test(message)) return `the endpoint or model was not found (${message.slice(0, 60)}).`;
  if (/HTTP 410/.test(message)) return `that model was retired by the provider (${message.slice(0, 60)}). Pick another model.`;
  if (/HTTP 429/.test(message)) return "the provider is rate limiting this key. Wait a moment and send again.";
  return message;
}

const MODE_KEY = "excode-composer-mode";

function composerMode() {
  return localStorage.getItem(MODE_KEY) === "ask" ? "ask" : "agent";
}

function paintMode() {
  const pill = $("#mode");
  if (!pill) return;
  const ask = composerMode() === "ask";
  pill.replaceChildren(document.createTextNode(`${ask ? "Ask" : "Agent"} `), icon("i-chevron-down", 10));
  pill.classList.toggle("is-on", ask);
  pill.title = ask
    ? "Ask: the model answers from the workspace context and runs no tools"
    : "Agent: the model can read, run commands and edit files";
  /* Nothing can ask for approval while no tool runs, but the control stays in
   * place so the setting is still visible and adjustable for agent turns. */
  const approval = $("#approval");
  if (approval) {
    approval.classList.toggle("is-idle", ask);
    approval.setAttribute("aria-disabled", ask ? "true" : "false");
    approval.title = ask
      ? "Approval mode applies to agent turns; Ask runs no tools"
      : "Approval mode";
  }
}

function setMode(mode) {
  localStorage.setItem(MODE_KEY, mode === "ask" ? "ask" : "agent");
  paintMode();
  if (mode === "ask") {
    toast("Ask mode — answers only, no tools run");
  }
}

let askAbort = null;

function askLabel() {
  const model = window.ExcodeAcp?.engineModel?.() || "";
  return model ? `Ask · ${model.replace(/:latest$/, "")}` : "Ask";
}

async function askTurn(text, files) {
  const body = addMessage(askLabel(), "");
  body.classList.add("is-streaming");
  const notes = files.length
    ? files.map((item) => `${item.name} (${prettySize(item.size)})`).join(", ")
    : "";
  const question = notes ? `${text}\n\nAttached: ${notes}` : text;
  const messages = [
    {
      role: "system",
      content: [
        "You are the answer pane inside Excode, a code editor running on this device.",
        "Answer the question using the workspace context below. You have no tools: you cannot run commands, read files or change anything, so never claim you did.",
        "Be concise and concrete. Use fenced code blocks with a relative path when you show code.",
        "Workspace context:",
        workspaceContext(),
      ].join("\n"),
    },
    ...state.history.filter((item) => item.role !== "system").slice(-8),
    { role: "user", content: question },
  ];
  state.history.push({ role: "user", content: question });
  askAbort = new AbortController();
  let answer = "";
  try {
    const res = await fetch("/api/ask", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ messages }),
      signal: askAbort.signal,
    });
    if (!res.ok || !res.body) {
      const detail = await res.json().catch(() => ({}));
      throw new Error(explainAgentError(detail.error || `ask failed (${res.status})`));
    }
    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = "";
    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const frames = buffer.split("\n\n");
      buffer = frames.pop() || "";
      for (const frame of frames) {
        const line = frame.split("\n").find((part) => part.startsWith("data:"));
        if (!line) continue;
        const data = line.slice(5).trim();
        if (!data || data === "[DONE]") continue;
        let payload;
        try {
          payload = JSON.parse(data);
        } catch (err) {
          continue;
        }
        if (payload.error) throw new Error(explainAgentError(payload.error));
        if (payload.delta) {
          answer += payload.delta;
          body.replaceChildren(window.ExcodeThread ? window.ExcodeThread.render(answer) : document.createTextNode(answer));
          ThreadScroll.toBottom(false);
        }
      }
    }
    if (!answer) body.textContent = "The model returned no text.";
    state.history.push({ role: "assistant", content: answer });
    recordEvent({ type: "assistant", text: answer });
    persistSession();
  } catch (err) {
    if (err.name === "AbortError") {
      body.textContent = answer || "Stopped.";
    } else {
      body.classList.add("is-notice");
      body.textContent = err.message;
    }
  } finally {
    body.classList.remove("is-streaming");
    askAbort = null;
  }
}

async function sendMessage() {
  const text = composer.value.trim();
  if (!text) return;
  composer.value = "";
  composer.style.height = "auto";
  addMessage("You", text);
  recordEvent({ type: "user", text, context: window.ExcodeGit ? window.ExcodeGit.describe() : null });

  const files = takeAttachments();
  const support = attachSupport();

  if (composerMode() === "ask") {
    askTurn(text, files);
    return;
  }

  const brief = window.ExcodeGit ? window.ExcodeGit.brief() : "";
  const turn = brief ? `${brief}\n\n---\n\n${text}` : text;

  const cfg = agentConfig();
  if (window.ExcodeAcp && (agentKind() === "acp" || !cfg)) {
    if (!window.ExcodeAcp.isActive() && window.ExcodeAcp.ensure) await window.ExcodeAcp.ensure();
    if (window.ExcodeAcp.isActive()) {
      window.ExcodeAcp.send(turn, files);
      return;
    }
  }

  if (!cfg) {
    noticeTurn("No agent configured. Add a provider or a CLI binary, then send the turn again.");
    return;
  }

  const body = addMessage(cfg.name, "");
  body.classList.add("is-streaming");
  let prompt = text;
  if (files.length) {
    const named = files.map((item) => `${item.name} (${prettySize(item.size)})`).join(", ");
    prompt = `${text}\n\nAttached: ${named}`;
  }
  if (brief) prompt = `${brief}\n\n---\n\n${prompt}`;
  try {
    if (cfg.type === "api") await streamApi(cfg, prompt, body);
    else if (cfg.type === "socket") await callSocketAgent(cfg, prompt, body);
    else await runCliAgent(cfg, prompt, body);
  } catch (err) {
    body.classList.remove("is-streaming");
    body.classList.add("is-notice");
    body.textContent = `${cfg.name}: ${explainAgentError(err.message)}`;
  }
  body.classList.remove("is-streaming");
}

$("#send").addEventListener("click", () => {
  if (askAbort) {
    askAbort.abort();
    return;
  }
  if (window.ExcodeAcp && window.ExcodeAcp.busy()) {
    window.ExcodeAcp.cancel();
    return;
  }
  sendMessage();
});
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

$("#new-chat").addEventListener("click", () => {
  newSession();
  $("#sheet-run").hidden = true;
});

$("#new-session").addEventListener("click", newSession);
$("#chat-tab").addEventListener("click", () => {
  setPane("home");
  if (!thread.childElementCount) resumeSession();
});
$("#chat-history").addEventListener("click", openDrawer);
$("#history-new").addEventListener("click", newSession);
$$("#history-drawer [data-close]").forEach((node) => node.addEventListener("click", closeDrawer));

function paintRunSheet() {
  const acp = window.ExcodeAcp;
  const acpOn = agentKind() === "acp" && acp && acp.isActive();
  const cfg = agentConfig();
  const name = $("#run-agent-name");
  const iconHost = $("#run-agent-icon");
  const hint = $("#run-model-hint");

  name.textContent = acpOn ? acp.name() : cfg ? cfg.name : "No agent connected";
  const logo = acpOn ? acpLogo(17) : null;
  iconHost.replaceChildren(logo || icon(acpOn ? "i-cpu" : "i-terminal", 15));

  const list = acpOn ? acp.models() : [];
  const current = list.find((item) => item.id === acp?.model?.());
  const managed = acpOn && !list.length;
  const bundled = Boolean(acpOn && acp?.bundled?.());
  paintModelTrigger({
    name: current ? current.name : managed ? "Agent default" : cfg ? cfg.model || "Agent default" : "No model yet",
    id: current && current.id !== current.name
      ? current.id
      : managed ? "chosen by the agent" : "configure an agent first",
    enabled: Boolean(list.length),
  });
  hint.textContent = list.length
    ? bundled
      ? `${list.length} models available on this device.`
      : `${list.length} models reported by the running agent.`
    : acpOn
      ? "This agent manages its own model."
      : "Custom transports set the model in agent settings.";
}

/* ── Model picker ──────────────────────────────────────────────────────────── */

const modelSheet = $("#sheet-model");
const modelListEl = $("#model-list");
const modelSearch = $("#model-search");
let modelOptions = [];
let modelPick = null;
let modelQuery = "";

function paintModelTrigger(state) {
  const button = $("#run-model-btn");
  const name = $("#run-model-name");
  const id = $("#run-model-id");
  const mark = $("#run-model-mark");
  if (!button || !name || !id || !mark) return;
  name.textContent = state.name;
  id.textContent = state.id;
  button.disabled = !state.enabled;
  button.classList.toggle("is-muted", !state.enabled);
  mark.replaceChildren(icon(state.enabled ? "i-cpu" : "i-sliders", 14));
}

function paintModelList() {
  if (!modelListEl) return;
  modelListEl.replaceChildren();
  const needle = modelQuery.trim().toLowerCase();
  const list = modelOptions.filter((item) => !needle
    || `${item.name} ${item.id}`.toLowerCase().includes(needle));
  if (!list.length) {
    modelListEl.append(el("div", "repo-empty", modelOptions.length
      ? "No model matches that search."
      : "This agent reports no model list."));
    return;
  }
  const current = window.ExcodeAcp?.model?.() || "";
  list.forEach((item) => {
    const row = el("button", "modelrow");
    row.type = "button";
    row.dataset.model = item.id;
    const text = el("span", "modelrow-text");
    text.append(el("b", null, item.name));
    if (item.name !== item.id) text.append(el("small", null, item.id));
    row.append(text);
    if (item.id === current) {
      row.classList.add("is-active");
      row.append(icon("i-check", 12));
    }
    row.addEventListener("click", async () => {
      if (modelPick) await modelPick(item.id);
      modelSheet.hidden = true;
      paintRunSheet();
      if (window.Excode?.paintAcpModels) window.Excode.paintAcpModels();
    });
    modelListEl.append(row);
  });
}

function openModelSheet(options, hint) {
  window.ExcodeLocalModels?.refresh?.();
  modelOptions = options;
  modelPick = window.ExcodeAcp?.isActive()
    ? (id) => window.ExcodeAcp.setModel(id).then((ok) => { if (ok) toast(`Model set to ${id}`); return ok; })
    : null;
  modelQuery = "";
  if (modelSearch) modelSearch.value = "";
  const sub = $("#model-sub");
  if (sub) sub.textContent = hint || "Reported by the running agent.";
  paintModelList();
  modelSheet.hidden = false;
  window.ExcodeAcp?.paintModelSource?.();
  if (options.length > 8) requestAnimationFrame(() => modelSearch?.focus());
}

function setModelOptions(options, hint) {
  modelOptions = options || [];
  const sub = $("#model-sub");
  if (sub && hint) sub.textContent = hint;
  paintModelList();
}

if (modelSearch) {
  modelSearch.addEventListener("input", () => {
    modelQuery = modelSearch.value;
    paintModelList();
  });
}
if (modelSheet) {
  modelSheet.querySelectorAll("[data-close]").forEach((node) => node.addEventListener("click", () => {
    modelSheet.hidden = true;
  }));
}

function openAgentModels() {
  const acp = window.ExcodeAcp;
  const local = window.ExcodeLocalModels?.active?.() || null;
  if (!acp || !acp.isActive()) {
    if (!local) {
      toast("Connect an agent first", true);
      return;
    }
    openModelSheet([], "On-device models run without an agent. Connect an agent to reach hosted providers.");
    window.ExcodeLocalModels?.refresh?.();
    return;
  }
  openModelSheet(acp.models(), acp.bundled?.()
    ? "Served by the engine provider on this device."
    : "Reported by the running agent.");
}

function paintComposerModel() {
  const chip = $("#composer-model");
  if (!chip) return;
  const acp = window.ExcodeAcp;
  const model = acp && acp.isActive() ? acp.model() : "";
  const local = !model ? window.ExcodeLocalModels?.active?.() : null;
  chip.hidden = !model && !local;
  if (model) {
    chip.textContent = model.replace(/:latest$/, "");
    chip.title = `Model: ${model}`;
    return;
  }
  if (!local) return;
  chip.textContent = `~${local.id}`;
  chip.title = `Local model: ${local.id}${local.quant ? ` (${local.quant})` : ""}`;
}

$("#run-model-btn")?.addEventListener("click", openAgentModels);
$("#composer-model")?.addEventListener("click", openAgentModels);

$("#run-menu").addEventListener("click", () => {
  paintRunSheet();
  $("#sheet-run").hidden = false;
});

$("#run-agent").addEventListener("click", () => {
  $("#sheet-run").hidden = true;
  $("#sheet-agent").hidden = false;
  window.ExcodeAcp?.refreshEngine?.();
});

$("#approval")?.addEventListener("click", cycleApproval);
$("#mode").addEventListener("click", () => {
  setMode(composerMode() === "ask" ? "agent" : "ask");
});

/* ── Island ────────────────────────────────────────────────────────────────── */

function renderIsland() {
  const cards = islandCards();
  state.island = ((state.island % cards.length) + cards.length) % cards.length;
  const card = cards[state.island];
  $("#island-label").textContent = card.label;
  const holder = $("#island .island-icon");
  holder.replaceWith(icon(card.icon, 9));
  const fresh = $("#island svg");
  fresh.classList.add("island-icon");
}

$("#island-prev").addEventListener("click", () => {
  state.island = (state.island + islandCards().length - 1) % islandCards().length;
  renderIsland();
});
$("#island-next").addEventListener("click", () => {
  state.island = (state.island + 1) % islandCards().length;
  renderIsland();
});

/* ── Settings + support ───────────────────────────────────────────────────── */

const SUPPORT_URL = "https://sociabuzz.com/exelynresearch/tribe";

$$("#open-support, [data-support]").forEach((node) => node.addEventListener("click", () => {
  window.open(SUPPORT_URL, "_blank", "noopener,noreferrer");
}));

$("#open-settings").addEventListener("click", () => {
  window.ExcodeSettings.open();
});

$("#settings-scrim").addEventListener("click", () => {
  window.ExcodeSettings.close();
});

/* ── Boot ──────────────────────────────────────────────────────────────────── */

buildKeys();
paintApproval();
paintGreeting();
setAgentConfig(agentConfig());
startSession();
paintAttachState();
syncSessionControls();
loadTree();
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

window.ExcodeApproval = {
  mode: approvalMode,
  allows: approvalAllows,
  auto: () => approvalMode() === "auto",
  cycle: cycleApproval,
};

paintMode();

window.Excode = {
  termSize: () => ({ cols: term.state.cols, rows: term.state.rows }),
  setPane, openFile, resetThread, renderIsland, saveActive, loadTree, setAgentConfig,
  addMessage, newSession, resumeSession, persistSession, recordEvent, paintHistory,
  syncSessionControls, openDrawer, closeDrawer, paintAttachState, paintGreeting,
  openModelSheet, paintRunSheet, setModelOptions, paintComposerModel, openAgentModels,
  setMode, paintMode, composerMode,
};

$("#save-file").addEventListener("click", saveActive);
$("#new-file").addEventListener("click", () => createFile(""));
$("#refresh-tree").addEventListener("click", () => loadTree());

document.addEventListener("excode:settings", () => {
  const canvas = document.createElement("canvas");
  const ctx = canvas.getContext("2d");
  const style = getComputedStyle(codeInput);
  ctx.font = `${style.fontSize} ${style.fontFamily}`;
  charWidth = ctx.measureText("M").width || 7.8;
  paint();
  syncScroll();
});

document.addEventListener("keydown", (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
    e.preventDefault();
    saveActive();
  }
});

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

window.Excode = window.Excode || {};
window.Excode.addMessage = addMessage;
window.Excode.toast = toast;
window.Excode.refreshTree = () => loadTree();
window.Excode.ask = ask;
