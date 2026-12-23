/* Excode settings surface — mirrors the desktop panel, laid out for touch. */

(function () {
  const SUPPORT_URL = "https://sociabuzz.com/exelynresearch/tribe";
  const STORE_KEY = "excode-settings";

  const DEFAULTS = {
    uiScale: 100,
    editorSize: 13,
    lineHeight: 1,
    lineNumbers: true,
    completions: true,
    brackets: true,
    wordWrap: false,
    tabSize: 1,
    shellSize: 12,
    extraKeys: true,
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

  function formatSize(bytes) {
    if (!bytes) return "";
    const units = ["B", "KB", "MB", "GB"];
    let value = bytes;
    let unit = 0;
    while (value >= 1024 && unit < units.length - 1) {
      value /= 1024;
      unit += 1;
    }
    return `${value >= 10 || unit === 0 ? Math.round(value) : value.toFixed(1)} ${units[unit]}`;
  }

  function pkgRow(name, desc, chip, state) {
    const node = el("div", `set-pkg${state ? " is-" + state : ""}`);
    const text = el("div", "set-row-text");
    text.append(el("div", "set-row-label", name));
    if (desc) text.append(el("div", "set-row-desc", desc));
    node.append(text, el("span", "set-chip", chip));
    return node;
  }

  async function loadToolchain(userspace, lyn, packages) {
    let data;
    try {
      const res = await fetch("/api/toolchain", { cache: "no-store" });
      data = await res.json();
    } catch (err) {
      userspace.replaceChildren(note(`Toolchain unavailable: ${err.message}`));
      lyn.replaceChildren();
      packages.replaceChildren();
      return;
    }
    if (data.error) {
      userspace.replaceChildren(note(data.error));
      return;
    }
    const space = data.userspace || {};
    userspace.replaceChildren();
    if (space.root) userspace.append(pkgRow("Userspace root", space.root, "mounted", "ok"));
    if (space.shell) {
      const login = (space.shells || []).find((shell) => shell.name === space.shell);
      userspace.append(pkgRow("Login shell", login ? login.path : space.shell, "default", "ok"));
    }
    (space.shells || []).forEach((shell) => {
      userspace.append(pkgRow(shell.name, shell.path, "ready", "ok"));
    });

    const compiler = data.compiler || {};
    lyn.replaceChildren();
    lyn.append(
      pkgRow(
        "Lyn compiler",
        compiler.present ? compiler.version || compiler.path : `${compiler.declared || "lync"} is not on PATH yet`,
        compiler.present ? "installed" : "missing",
        compiler.present ? "ok" : "off"
      )
    );

    packages.replaceChildren();
    (data.packages || []).forEach((pkg) => {
      const version = pkg.version && pkg.version !== pkg.name ? pkg.version : "";
      const desc = pkg.present ? version || pkg.path : `${pkg.kind} · not installed`;
      const chip = pkg.present ? formatSize(pkg.size) || "ready" : "missing";
      packages.append(pkgRow(pkg.name, desc, chip, pkg.present ? "ok" : "off"));
    });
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
      id: "display",
      title: "Display",
      sub: "Scale, type, rhythm",
      glyph: "i-eye",
      build(body) {
        body.append(groupLabel("SURFACE"));
        body.append(row(stepper("uiScale", 85, 115, 5, (v) => v + "%"), "Interface scale", "Scales text and controls together."));
        body.append(row(stepper("editorSize", 11, 20, 1, (v) => v + " px"), "Code size", "Monospace size in the editor."));
        body.append(stacked(segment("lineHeight", ["1.4", "1.6", "1.8"], true), "Line height", "Vertical rhythm of code lines."));
        body.append(groupLabel("CODE"));
        body.append(row(toggle("lineNumbers"), "Line numbers", "Show the gutter with absolute line numbers."));
        body.append(row(toggle("wordWrap"), "Word wrap", "Wrap long lines at the viewport edge."));
      },
    },
    {
      id: "editor",
      title: "Editor",
      sub: "Lyn language and behaviour",
      glyph: "i-code",
      build(body) {
        body.append(groupLabel("LYN"));
        body.append(note(".lyn files and lyn.json manifests get the Lyn file mark, syntax classes, snippets and inline completion."));
        body.append(row(toggle("completions"), "Inline completions", "Ghost text while you type. Tab accepts, Esc dismisses."));
        body.append(stacked(segment("tabSize", ["2", "4", "8"], true), "Tab size", "Indent width for Tab and auto-indent."));
        body.append(groupLabel("BEHAVIOUR"));
        body.append(row(toggle("brackets"), "Auto-close brackets", "Pair (), [], {} and quotes as you type."));
        body.append(note("Snippets are live in the editor: type fn, mod, struct, match or test and press Tab."));
      },
    },
    {
      id: "shell",
      title: "Exelyn Shell",
      sub: "Terminal and extra keys",
      glyph: "i-terminal",
      build(body) {
        body.append(groupLabel("SESSION"));
        body.append(row(stepper("shellSize", 10, 18, 1, (v) => v + " px"), "Terminal size", "Monospace size in the shell pane."));
        body.append(note("The shell runs inside the Exelyn userspace beside the workspace, so paths and permissions match the editor."));
        body.append(groupLabel("INPUT"));
        body.append(row(toggle("extraKeys"), "Extra keys bar", "Tab, Ctrl, Esc, arrows and code symbols above the keyboard."));
      },
    },
    {
      id: "agent",
      title: "Agent",
      sub: "Transport, model, attachments",
      glyph: "i-message",
      build(body) {
        const acp = window.ExcodeAcp;
        const active = acp && acp.isActive();
        const caps = active ? acp.capabilities() || {} : {};
        body.append(groupLabel("CONNECTION"));
        body.append(row(el("span", "set-chip", active ? acp.name() : "none"), "Active agent", active ? "ACP · running on this device" : "Open the agent picker to connect one."));
        const switchRow = el("button", "set-link");
        switchRow.type = "button";
        const switchLead = el("span", "set-link-icon");
        switchLead.append(icon("i-cpu", 15));
        const switchText = el("span", "set-row-text");
        switchText.append(el("span", "set-row-label", "Switch agent"), el("span", "set-row-desc", "ACP registry or a custom transport"));
        switchRow.append(switchLead, switchText, icon("i-chevron-right", 14));
        switchRow.addEventListener("click", () => {
          closeSheet();
          document.getElementById("sheet-agent").hidden = false;
        });
        body.append(switchRow);
        body.append(groupLabel("PROMPT CONTENT"));
        body.append(row(el("span", "set-chip", caps.image ? "accepted" : "unavailable"), "Images", "Sent to the agent as binary content."));
        body.append(row(el("span", "set-chip", "accepted"), "Text files", "Referenced by path so the agent reads them with its tools."));
        body.append(note("Excode reads these capabilities from the agent at connect time, so the attach button reflects what the running agent accepts."));
      },
    },
    {
      id: "toolchain",
      title: "Toolchain",
      sub: "Userspace, compiler, packages",
      glyph: "i-cpu",
      build(body) {
        body.append(groupLabel("USERSPACE"));
        const userspace = el("div", "set-pkg-list");
        userspace.append(el("p", "set-note", "Reading the userspace image on this device."));
        body.append(userspace);
        body.append(groupLabel("LYN TOOLCHAIN"));
        const lyn = el("div", "set-pkg-list");
        body.append(lyn);
        body.append(note("The release carries the compiler inside the userspace image. A host build only reports what its PATH exposes."));
        body.append(groupLabel("PACKAGES"));
        const packages = el("div", "set-pkg-list");
        body.append(packages);
        const rescan = el("button", "set-link set-rescan");
        rescan.type = "button";
        const rescanLead = el("span", "set-link-icon");
        rescanLead.append(icon("i-rotate", 15));
        const rescanText = el("span", "set-row-text");
        rescanText.append(el("span", "set-row-label", "Rescan"), el("span", "set-row-desc", "Re-read the userspace and compiler"));
        rescan.append(rescanLead, rescanText, icon("i-chevron-right", 14));
        body.append(rescan);
        body.append(note("Package actions run against the userspace image that ships with the release, so versions and paths here are the ones the shell uses."));
        loadToolchain(userspace, lyn, packages);
        rescan.addEventListener("click", () => {
          rescan.classList.add("is-busy");
          loadToolchain(userspace, lyn, packages).then(() => rescan.classList.remove("is-busy"));
        });
      },
    },
    {
      id: "about",
      title: "About",
      sub: "Version, engine, support",
      glyph: "i-settings",
      build(body) {
        body.append(groupLabel("EXCODE"));
        body.append(row(el("span", "set-chip", "1.1.1"), "Version", "Excode for Android · com.exelyn.excode"));
        body.append(row(el("span", "set-chip", "1.3.0"), "Lyn engine", "Ahead-of-time compilation, explicit allocation"));
        body.append(row(el("span", "set-chip", "local"), "Backend", "Runs on the device, no hosted service"));
        body.append(groupLabel("RESOURCES"));
        body.append(linkRow("about", "Documentation", "docs/lyn-language.md", "i-external"));
        body.append(linkRow("about", "Source", "github.com/EXELYN404/excode", "i-external"));
        body.append(groupLabel("WORKSPACE"));
        const reset = el("button", "set-link");
        reset.type = "button";
        const resetLead = el("span", "set-link-icon");
        resetLead.append(icon("i-rotate", 15));
        const resetText = el("span", "set-row-text");
        resetText.append(el("span", "set-row-label", "Reset onboarding"), el("span", "set-row-desc", "Show the first-run screens again"));
        reset.append(resetLead, resetText, icon("i-chevron-right", 14));
        reset.addEventListener("click", () => {
          try {
            localStorage.removeItem("excode-onboarding");
          } catch (err) {
            /* ignore */
          }
          location.reload();
        });
        body.append(reset);
        body.append(groupLabel("SUPPORT"));
        body.append(supportCard());
      },
    },
  ];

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
      el("p", "settings-sub", current ? current.sub : "Excode 1.1.1 · local workspace · Lyn 1.3.0")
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
      PAGES.filter((page) => ["display", "editor", "shell", "agent"].includes(page.id)).forEach((page) =>
        body.append(linkRow(page.id, page.title, page.sub, page.glyph))
      );
      body.append(groupLabel("SYSTEM"));
      PAGES.filter((page) => ["toolchain", "about"].includes(page.id)).forEach((page) =>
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
