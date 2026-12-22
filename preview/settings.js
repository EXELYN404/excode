/* Excode settings surface — mirrors the desktop panel, laid out for touch. */

(function () {
  const SUPPORT_URL = "https://sociabuzz.com/exelynresearch/tribe";
  const STORE_KEY = "excode-settings";

  const PACKAGES = [
    { name: "ash", version: "1.36", meta: "runtime · 112 KB", installed: true },
    { name: "coreutils-static", version: "9.5", meta: "runtime · 1.4 MB", installed: true },
    { name: "busybox-extras", version: "1.37", meta: "runtime · 620 KB", installed: true },
    { name: "lyn", version: "1.3.0", meta: "toolchain · 9.2 MB", installed: true },
    { name: "lyn-lsp", version: "1.3.0", meta: "toolchain · 3.1 MB", installed: false },
    { name: "git", version: "2.47", meta: "util · 6.8 MB", installed: false },
    { name: "ripgrep", version: "14.1", meta: "util · 1.2 MB", installed: false },
    { name: "fd", version: "10.2", meta: "util · 890 KB", installed: false },
  ];

  const PROVIDERS = [
    { id: "anthropic", name: "Anthropic", hint: "Claude Sonnet 4.6 · Opus 4.8", key: true },
    { id: "openai", name: "OpenAI", hint: "GPT-4o · o3-mini", key: true },
    { id: "gemini", name: "Gemini", hint: "2.5 Pro · 2.5 Flash", key: true },
    { id: "openrouter", name: "OpenRouter", hint: "any routed model", key: true },
    { id: "groq", name: "Groq", hint: "Llama 3.3 70B · Kimi K2", key: true },
    { id: "deepseek", name: "DeepSeek", hint: "Chat · Reasoner", key: true },
    { id: "mistral", name: "Mistral", hint: "Large · Small", key: true },
    { id: "xai", name: "xAI", hint: "Grok 3 · Grok 3 Mini", key: true },
    { id: "ollama", name: "Ollama", hint: "http://127.0.0.1:11434/v1", key: false },
  ];

  const DEFAULTS = {
    restore: true,
    reopen: true,
    confirmDelete: true,
    autosave: 2,
    channel: 0,
    theme: 1,
    density: 0,
    uiScale: 100,
    editorSize: 13,
    lineHeight: 1,
    lineNumbers: true,
    completions: true,
    ghostDelay: 300,
    ghostUnit: 0,
    brackets: true,
    wordWrap: false,
    formatOnSave: false,
    tabSize: 1,
    shell: 0,
    shellSize: 12,
    scrollback: 1,
    cursor: 0,
    extraKeys: true,
    defaultAgent: "Exelyn Agent",
    approvals: true,
    streaming: true,
    timeout: 120,
    promptTab: 0,
  };

  const PROMPTS = {
    Agent: "You are the coding agent inside Excode. Work only inside the open workspace, prefer Lyn for new modules, and show a diff before writing.",
    Ask: "Answer questions about the open workspace. Quote the file and line you are reasoning about, and keep answers short.",
    Plan: "Draft an implementation plan with ordered steps, the files each step touches, and the checks that prove the step is done.",
  };

  const state = Object.assign({}, DEFAULTS, readStore());
  window.__excodeSettingsState = state;

  function readStore() {
    try {
      return JSON.parse(localStorage.getItem(STORE_KEY) || "{}");
    } catch {
      return {};
    }
  }

  function save() {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(state));
    } catch {}
    apply();
  }

  /* Settings are only real if they change the workspace, so every write paints
     the current values onto the document. */
  function apply() {
    const root = document.documentElement;
    const app = document.querySelector("#app");
    if (!app) return;

    root.style.setProperty("--editor-size", `${state.editorSize}px`);
    root.style.setProperty("--editor-line", `${(state.lineHeight || 1).toFixed(2)}`);
    root.style.setProperty("--shell-size", `${state.shellSize}px`);
    root.style.setProperty("--code-tabsize", String([2, 4, 8][state.tabSize] || 4));
    root.style.setProperty("--ui-scale", String((state.uiScale || 100) / 100));

    app.classList.toggle("no-gutter", !state.lineNumbers);
    app.classList.toggle("no-wrap", !state.wordWrap);
    app.classList.toggle("no-completions", !state.completions);
    app.classList.toggle("no-extrakeys", !state.extraKeys);
    app.classList.toggle("no-brackets", !state.brackets);

    document.dispatchEvent(new CustomEvent("excode:settings", { detail: { ...state } }));
  }

  window.ExcodeSettings = {
    get: () => ({ ...state }),
    apply,
    set(patch) {
      Object.assign(state, patch);
      save();
    },
  };

  document.addEventListener("DOMContentLoaded", () => setTimeout(apply, 0));

  /* ── DOM helpers ────────────────────────────────────────────────────────── */

  function el(tag, cls, text) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  }

  function icon(id, size = 16) {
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
    use.setAttribute("href", "#" + id);
    svg.append(use);
    return svg;
  }

  function toggle(key) {
    const button = el("button", "set-switch");
    button.type = "button";
    button.setAttribute("role", "switch");
    const paint = () => {
      button.classList.toggle("is-on", Boolean(state[key]));
      button.setAttribute("aria-checked", String(Boolean(state[key])));
    };
    paint();
    button.addEventListener("click", () => {
      state[key] = !state[key];
      save();
      paint();
    });
    return button;
  }

  function segment(key, options, compact) {
    const group = el("div", "set-segment" + (compact ? " is-compact" : ""));
    options.forEach((label, index) => {
      const button = el("button", "set-segment-item", label);
      button.type = "button";
      if (state[key] === index) button.classList.add("is-active");
      button.addEventListener("click", () => {
        state[key] = index;
        save();
        group.querySelectorAll(".set-segment-item").forEach((node, i) => {
          node.classList.toggle("is-active", i === index);
        });
      });
      group.append(button);
    });
    return group;
  }

  function stepper(key, min, max, step, format) {
    const wrap = el("div", "set-stepper");
    const label = el("span", "set-stepper-value", format(state[key]));
    const dec = el("button", "set-stepper-btn", "−");
    const inc = el("button", "set-stepper-btn", "+");
    [dec, inc].forEach((b) => (b.type = "button"));
    const paint = () => {
      label.textContent = format(state[key]);
      dec.disabled = state[key] <= min;
      inc.disabled = state[key] >= max;
    };
    dec.addEventListener("click", () => {
      state[key] = Math.max(min, state[key] - step);
      save();
      paint();
    });
    inc.addEventListener("click", () => {
      state[key] = Math.min(max, state[key] + step);
      save();
      paint();
    });
    paint();
    wrap.append(dec, label, inc);
    return wrap;
  }

  /* ── Row builders ───────────────────────────────────────────────────────── */

  function row(control, label, desc, extraClass) {
    const node = el("div", "set-row" + (extraClass ? " " + extraClass : ""));
    const text = el("div", "set-row-text");
    text.append(el("div", "set-row-label", label));
    if (desc) text.append(el("div", "set-row-desc", desc));
    node.append(text, control);
    return node;
  }

  function stacked(control, label, desc) {
    const node = el("div", "set-stack");
    const text = el("div", "set-row-text");
    text.append(el("div", "set-row-label", label));
    if (desc) text.append(el("div", "set-row-desc", desc));
    node.append(text, control);
    return node;
  }

  function linkRow(target, label, value, glyph) {
    const node = el("button", "set-link");
    node.type = "button";
    const lead = el("span", "set-link-icon");
    lead.append(icon(glyph || "i-chevron-right", 15));
    const text = el("span", "set-row-text");
    text.append(el("span", "set-row-label", label));
    if (value) text.append(el("span", "set-row-desc", value));
    const tail = el("span", "set-link-chevron");
    tail.append(icon("i-chevron-right", 14));
    node.append(lead, text, tail);
    node.addEventListener("click", () => go(target));
    return node;
  }

  function groupLabel(text) {
    return el("div", "set-group-label", text);
  }

  function note(text) {
    return el("p", "set-note", text);
  }

  function supportCard() {
    const card = el("section", "support-card");
    const head = el("div", "support-card-head");
    head.append(icon("i-heart", 15), el("h3", null, "Support Exelyn Research"));
    const copy = el(
      "p",
      null,
      "The engine, the userspace and the toolchain are built in the open. Support keeps the releases shipping."
    );
    const actions = el("div", "support-card-actions");
    const open = el("button", "support-primary", "Open tribe");
    open.type = "button";
    open.addEventListener("click", () => window.open(SUPPORT_URL, "_blank", "noopener,noreferrer"));
    actions.append(open, el("span", "support-link", "sociabuzz.com/exelynresearch/tribe"));
    card.append(head, copy, actions);
    return card;
  }

  /* ── Pages ──────────────────────────────────────────────────────────────── */

  const PAGES = [
    {
      id: "general",
      title: "General",
      sub: "Startup, sessions, updates",
      glyph: "i-sliders",
      build(body) {
        body.append(groupLabel("SESSION"));
        body.append(row(toggle("restore"), "Restore last workspace", "Reopen the folder you had open when the app closed."));
        body.append(row(toggle("reopen"), "Reopen editors", "Bring back the tabs from the previous session."));
        body.append(row(toggle("confirmDelete"), "Confirm before delete", "Ask before removing a file or a folder."));
        body.append(groupLabel("FILES"));
        body.append(stacked(segment("autosave", ["Off", "On focus", "Delay"]), "Auto-save", "Write buffer changes to disk."));
        body.append(groupLabel("UPDATES"));
        body.append(stacked(segment("channel", ["Stable", "Beta"]), "Update channel", "Release stream for the app and the Lyn toolchain."));
        body.append(note("Updates install from signed packages. The engine never contacts a network host unless an agent you configured does."));
      },
    },
    {
      id: "appearance",
      title: "Appearance",
      sub: "Theme, density, type",
      glyph: "i-eye",
      build(body) {
        body.append(groupLabel("THEME"));
        body.append(stacked(segment("theme", ["System", "Dark", "Light"]), "Colour scheme", "Dark is the default on every device."));
        body.append(stacked(segment("density", ["Compact", "Comfortable"]), "Density", "Row height across lists and panes."));
        body.append(row(stepper("uiScale", 85, 115, 5, (v) => v + "%"), "Interface scale", "Scales text and controls together."));
        body.append(groupLabel("EDITOR TYPE"));
        body.append(row(stepper("editorSize", 11, 20, 1, (v) => v + " px"), "Font size", "Monospace size in the editor and the shell."));
        body.append(stacked(segment("lineHeight", ["1.4", "1.6", "1.8"], true), "Line height", "Vertical rhythm of code lines."));
        body.append(row(toggle("lineNumbers"), "Line numbers", "Show the gutter with absolute line numbers."));
      },
    },
    {
      id: "editor",
      title: "Editor",
      sub: "Lyn language, completion, snippets",
      glyph: "i-code",
      build(body) {
        body.append(groupLabel("LANGUAGE"));
        body.append(note("Lyn is registered for .lyn files and lyn.json manifests: file icon, keyword/type/operator classes, snippets and completion."));
        body.append(row(toggle("completions"), "Inline completions", "Ghost text while you type — Tab accepts, Esc dismisses."));
        body.append(row(stepper("ghostDelay", 100, 1200, 100, (v) => v + " ms"), "Ghost text delay", "Wait time after typing stops."));
        body.append(stacked(segment("tabSize", ["2", "4", "8"], true), "Tab size", "Indent width for Tab and auto-indent."));
        body.append(groupLabel("BEHAVIOUR"));
        body.append(row(toggle("brackets"), "Auto-close brackets", "Pair (), [], {} and quotes as you type."));
        body.append(row(toggle("wordWrap"), "Word wrap", "Wrap long lines at the viewport edge."));
        body.append(row(toggle("formatOnSave"), "Format on save", "Run the Lyn formatter before writing."));
        body.append(groupLabel("SNIPPETS"));
        body.append(linkRow("snippets", "Lyn snippets", "fn · mod · struct · match · test"));
      },
    },
    {
      id: "snippets",
      title: "Lyn snippets",
      sub: "Bundled templates",
      glyph: "i-sparkle",
      build(body) {
        body.append(groupLabel("FUNCTIONS"));
        body.append(codeBlock("fn", "fn name(args: Type) -> Type {\n    return value\n}"));
        body.append(groupLabel("MODULES"));
        body.append(codeBlock("mod", "mod name\n\npub fn init() -> void {\n}"));
        body.append(groupLabel("TYPES"));
        body.append(codeBlock("struct", "pub struct Name {\n    field: Type,\n}"));
        body.append(groupLabel("CONTROL"));
        body.append(codeBlock("match", "match value {\n    Pattern => handle(value),\n    _ => fallback(),\n}"));
        body.append(codeBlock("test", "test \"name\" {\n    assert(actual == expected)\n}"));
      },
    },
    {
      id: "shell",
      title: "Exelyn Shell",
      sub: "PTY, shell, integration",
      glyph: "i-terminal",
      build(body) {
        body.append(groupLabel("SESSION"));
        body.append(stacked(segment("shell", ["ash", "mksh", "dash"]), "Login shell", "Runs inside the Exelyn userspace, not the host."));
        body.append(row(stepper("shellSize", 10, 18, 1, (v) => v + " px"), "Terminal font size", "Monospace size in the shell pane."));
        body.append(stacked(segment("scrollback", ["2k", "5k", "10k"], true), "Scrollback", "Lines kept in memory per session."));
        body.append(stacked(segment("cursor", ["Block", "Bar", "Underline"], true), "Cursor", "Shape drawn at the prompt."));
        body.append(groupLabel("INPUT"));
        body.append(row(toggle("extraKeys"), "Extra keys bar", "Tab, Ctrl, Esc, arrows and code symbols above the keyboard."));
        body.append(groupLabel("INTEGRATION"));
        body.append(note("Paste the snippet into ~/.profile, then reopen the session. Tabs then show a live directory and a status dot."));
        body.append(
          codeBlock(
            "ash",
            "__excode_prompt() {\n    local code=$?\n    printf '\\033]133;D;%s\\007' \"$code\"\n    printf '\\033]7;file://%s%s\\007' \"$HOSTNAME\" \"$PWD\"\n}\nPROMPT_COMMAND=\"__excode_prompt${PROMPT_COMMAND:+;$PROMPT_COMMAND}\""
          )
        );
      },
    },
    {
      id: "agent",
      title: "Agent",
      sub: "Providers, keys, approval",
      glyph: "i-message",
      build(body) {
        body.append(groupLabel("DEFAULT"));
        body.append(row(el("span", "set-chip", state.defaultAgent), "Active agent", "Switch agents from the Agent tab."));
        body.append(row(toggle("approvals"), "Require approval", "Every write waits for Accept in the diff sheet."));
        body.append(row(toggle("streaming"), "Stream responses", "Render tokens as they arrive."));
        body.append(row(stepper("timeout", 30, 600, 30, (v) => v + " s"), "Turn timeout", "Cancel a turn that stops responding."));
        body.append(groupLabel("PROVIDER KEYS"));
        body.append(note("Keys stay in the encrypted workspace store on this device. Nothing is uploaded by the app itself."));
        PROVIDERS.forEach((provider) => {
          const node = el("button", "set-provider");
          node.type = "button";
          const text = el("span", "set-row-text");
          text.append(el("span", "set-row-label", provider.name));
          text.append(el("span", "set-row-desc", provider.hint));
          const tail = el("span", "set-provider-state" + (provider.key ? "" : " is-local"), provider.key ? "Add key" : "Local");
          node.append(text, tail);
          node.addEventListener("click", () => {
            tail.textContent = provider.key ? "Key set" : "Local";
            tail.classList.add("is-set");
          });
          body.append(node);
        });
        body.append(linkRow("presets", "Agent presets", "One-tap templates for CLI, REST, socket"));
      },
    },
    {
      id: "presets",
      title: "Agent presets",
      sub: "One-tap templates",
      glyph: "i-sparkle",
      build(body) {
        const presets = [
          ["Custom CLI agent", "Runs a binary inside the Exelyn Shell", "i-terminal"],
          ["OpenAI-compatible REST", "OpenRouter, Groq, Ollama, any /v1 endpoint", "i-globe"],
          ["Local socket agent", "Your own server over Unix socket or HTTP", "i-cpu"],
        ];
        presets.forEach(([title, sub, glyph]) => {
          const node = el("button", "set-preset");
          node.type = "button";
          const mark = el("span", "set-preset-icon");
          mark.append(icon(glyph, 16));
          const text = el("span", "set-row-text");
          text.append(el("span", "set-row-label", title), el("span", "set-row-desc", sub));
          node.append(mark, text, el("span", "set-chip", "Use"));
          body.append(node);
        });
        body.append(note("A preset is a JSON descriptor. Commit it to .excode/agents.json to share it with a workspace."));
      },
    },
    {
      id: "prompts",
      title: "Prompts",
      sub: "Agent, ask and plan",
      glyph: "i-message",
      build(body) {
        body.append(stacked(segment("promptTab", ["Agent", "Ask", "Plan"]), "Mode", "Each mode keeps its own system prompt."));
        Object.entries(PROMPTS).forEach(([mode, text]) => {
          body.append(groupLabel(mode.toUpperCase()));
          const box = el("div", "set-prompt");
          box.append(el("p", null, text));
          body.append(box);
        });
      },
    },
    {
      id: "userspace",
      title: "Userspace",
      sub: "Packages and toolchain",
      glyph: "i-cpu",
      build(body) {
        body.append(groupLabel("RUNTIME"));
        body.append(row(el("span", "set-chip", "aarch64 · 34 MB"), "Exelyn userspace", "ash 1.36 · coreutils static"));
        body.append(row(el("span", "set-chip", "1.3.0"), "Lyn toolchain", "compiler · formatter · test runner"));
        body.append(groupLabel("PACKAGES"));
        PACKAGES.forEach((pkg) => {
          const node = el("div", "set-pkg");
          const text = el("div", "set-row-text");
          text.append(el("div", "set-row-label", pkg.name + " " + pkg.version));
          text.append(el("div", "set-row-desc", pkg.meta));
          const action = el("button", "pkg-action" + (pkg.installed ? " is-done" : ""), pkg.installed ? "Installed" : "Install");
          action.type = "button";
          action.addEventListener("click", () => {
            pkg.installed = true;
            action.textContent = "Installed";
            action.classList.add("is-done");
          });
          node.append(text, action);
          body.append(node);
        });
      },
    },
    {
      id: "storage",
      title: "Storage",
      sub: "Workspace and cache",
      glyph: "i-files",
      build(body) {
        body.append(groupLabel("WORKSPACE"));
        body.append(row(el("span", "set-chip", "internal"), "Location", "/data/data/com.exelyn.excode/files/workspace"));
        body.append(row(el("span", "set-chip", "18.4 MB"), "Project data", "source, index and session logs"));
        body.append(row(el("span", "set-chip", "412 KB"), "Engine", "excode-core, statically linked"));
        body.append(groupLabel("MAINTENANCE"));
        body.append(linkRow("storage", "Clear caches", "Index, thumbnails and stale sockets", "i-rotate"));
        body.append(linkRow("storage", "Export workspace", "Write a .tar of the open project", "i-arrow-down"));
      },
    },
    {
      id: "about",
      title: "About",
      sub: "Version, engine, support",
      glyph: "i-settings",
      build(body) {
        body.append(groupLabel("EXCODE"));
        body.append(row(el("span", "set-chip", "1.1.0"), "Version", "arm64-v8a · API 35"));
        body.append(row(el("span", "set-chip", "1.3.0"), "Lyn engine", "ahead-of-time, explicit allocation"));
        body.append(row(el("span", "set-chip", "local"), "Backend", "no remote control, no hosted service"));
        body.append(groupLabel("RESOURCES"));
        body.append(linkRow("about", "Documentation", "docs/lyn-language.md", "i-external"));
        body.append(linkRow("about", "Release notes", "github.com/EXELYN404/excode", "i-external"));
        body.append(groupLabel("SUPPORT"));
        body.append(supportCard());
      },
    },
  ];

  function codeBlock(label, code) {
    const box = el("div", "set-code");
    const head = el("div", "set-code-head");
    head.append(el("span", "set-code-label", label));
    const copy = el("button", "set-code-copy", "Copy");
    copy.type = "button";
    copy.addEventListener("click", () => {
      navigator.clipboard?.writeText(code).then(() => {
        copy.textContent = "Copied";
        setTimeout(() => (copy.textContent = "Copy"), 1600);
      }).catch(() => {});
    });
    head.append(copy);
    const pre = el("pre", "set-code-body", code);
    box.append(head, pre);
    return box;
  }

  /* ── Router ─────────────────────────────────────────────────────────────── */

  const panel = document.getElementById("settings-panel");
  const head = document.getElementById("settings-head");
  const body = document.getElementById("settings-body");
  let trail = [];

  function pageById(id) {
    return PAGES.find((page) => page.id === id);
  }

  function go(id) {
    trail.push(id);
    render();
    body.scrollTop = 0;
  }

  function back() {
    trail.pop();
    render();
  }

  function render() {
    const current = trail.length ? pageById(trail[trail.length - 1]) : null;
    head.replaceChildren();

    const lead = el("div", "settings-head-lead");
    if (current) {
      const backBtn = el("button", "settings-back");
      backBtn.type = "button";
      backBtn.setAttribute("aria-label", "Back");
      backBtn.append(icon("i-chevron-left", 18));
      backBtn.addEventListener("click", back);
      lead.append(backBtn);
    }
    const titles = el("div", "settings-titles");
    titles.append(el("h2", "settings-title", current ? current.title : "Settings"));
    titles.append(
      el("p", "settings-sub", current ? current.sub : "excode 1.1.0 · local workspace · Lyn 1.3.0")
    );
    lead.append(titles);

    const close = el("button", "settings-close");
    close.type = "button";
    close.setAttribute("aria-label", "Close settings");
    close.append(icon("i-x", 16));
    close.addEventListener("click", () => closeSheet());

    head.append(lead, close);

    body.replaceChildren();
    if (current) {
      current.build(body);
    } else {
      body.append(groupLabel("PREFERENCES"));
      PAGES.filter((page) => ["general", "appearance", "editor", "shell", "agent", "prompts"].includes(page.id)).forEach(
        (page) => body.append(linkRow(page.id, page.title, page.sub, page.glyph))
      );
      body.append(groupLabel("SYSTEM"));
      PAGES.filter((page) => ["userspace", "storage", "about"].includes(page.id)).forEach((page) =>
        body.append(linkRow(page.id, page.title, page.sub, page.glyph))
      );
      body.append(supportCard());
    }
  }

  function openSheet() {
    const sheet = document.getElementById("sheet");
    trail = [];
    render();
    sheet.hidden = false;
    panel.classList.remove("is-closing");
    panel.classList.add("is-open");
  }

  function closeSheet() {
    const sheet = document.getElementById("sheet");
    panel.classList.add("is-closing");
    panel.classList.remove("is-open");
    setTimeout(() => {
      sheet.hidden = true;
      panel.classList.remove("is-closing");
    }, 180);
  }

  window.ExcodeSettings = { open: openSheet, close: closeSheet };

  const deepLink = location.hash.match(/^#settings(?:\/([a-z-]+))?$/);
  if (deepLink) {
    openSheet();
    if (deepLink[1] && pageById(deepLink[1])) go(deepLink[1]);
  }
})();
