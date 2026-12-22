/* Onboarding flow and agent-first home.
   Ported from src/components/onboarding/{Onboarding,WelcomePage,ConnectAIPage}.tsx
   and src/components/onboarding/data.ts. Uses the shared $ / $$ / el / icon helpers from app.js. */

const appEl = $("#app");
const STORE_KEY = "excode-onboarding";

const LANG = (new URLSearchParams(location.search).get("lang") || navigator.language || "en")
  .toLowerCase()
  .startsWith("id") ? "id" : "en";
const TEXT = {
  apiHelp: { en: "Don't have an API key? Get one here", id: "Belum punya API key? Dapatkan di sini" },
  paste: { en: "Paste", id: "Tempel" },
  pasted: { en: "Pasted", id: "Ditempel" },
  saveConnect: { en: "Save & Connect", id: "Simpan & Hubungkan" },
  runShell: { en: "Run in Exelyn Shell", id: "Jalankan di Exelyn Shell" },
  quickMeta: { en: "LOCAL EXELYN SHELL", id: "EXELYN SHELL LOKAL" },
  tplTitle: { en: "Choose Agent Template", id: "Pilih Template Agent" },
  tplSub: {
    en: "Pick the agent you want to run, then connect it to a provider or an existing CLI session.",
    id: "Pilih agent yang ingin dijalankan, lalu hubungkan ke provider atau sesi CLI yang sudah ada.",
  },
  provTitle: { en: "Select Provider & API Key", id: "Pilih Provider & API Key" },
  provSub: {
    en: "All providers are listed below. Open one to paste its API key, or keep your local CLI session.",
    id: "Semua provider tersedia di bawah. Buka salah satu untuk menempel API key, atau lanjutkan dengan sesi CLI lokal.",
  },
  skipCli: { en: "Use existing CLI session", id: "Gunakan sesi CLI yang sudah ada" },
  skipCliSub: { en: "Skip API key · {agent} runs on the local Exelyn Shell", id: "Lewati API key · {agent} berjalan di Exelyn Shell lokal" },
  connectEnter: { en: "Connect & Enter Excode", id: "Hubungkan & Masuk Excode" },
  templateTag: { en: "template", id: "template" },
  panelTpl: { en: "AGENT TEMPLATE", id: "TEMPLATE AGENT" },
  panelProv: { en: "SELECT PROVIDER & API KEY", id: "PILIH PROVIDER & API KEY" },
  footerSkip: { en: "Skip for now", id: "Lewati dulu" },
  footerBack: { en: "Back", id: "Kembali" },
  footerNext: { en: "Enter ExCode", id: "Masuk Excode" },
  engBinary: { en: "Binary", id: "Binary" },
  engOnPath: { en: "ON PATH", id: "DI PATH" },
  engTransport: { en: "Transport", id: "Transport" },
  engAdvanced: { en: "Advanced transport", id: "Transport lanjutan" },
  engConnecting: { en: "Starting {agent}", id: "Menjalankan {agent}" },
  engConnectingSub: {
    en: "The built-in engine starts on its own. No keys, no extra setup.",
    id: "Engine bawaan berjalan otomatis. Tanpa key, tanpa setup tambahan.",
  },
  oneTap: { en: "1-click · ready", id: "1-klik · siap" },
  engNote: {
    en: "{agent} keeps its own provider, model and key settings. Run {setup} once in Exelyn Shell to configure them.",
    id: "{agent} menyimpan sendiri pengaturan provider, model, dan key. Jalankan {setup} sekali di Exelyn Shell untuk mengaturnya.",
  },
};

function t(key) {
  return TEXT[key][LANG];
}

const LOCAL_BRANDS = { exelyn: "assets/exelyn/exelyn-agent-mark.png" };

// Official marks, bundled so the picker works offline. Single-colour files are
// painted through a mask in the brand's own colour.
const BRAND_ICONS = {
  openai: { file: "openai.svg", mono: true, color: "#ffffff" },
  openrouter: { file: "openrouter.svg", mono: true, color: "#6467F2" },
  groq: { file: "groq.svg", mono: true, color: "#F55036" },
  xai: { file: "xai.svg", mono: true, color: "#ffffff" },
  ollama: { file: "ollama.svg", mono: true, color: "#ffffff" },
  opencode: { file: "opencode.svg", mono: true, color: "#ffffff" },
  nvidia: { file: "nvidia-color.svg" },
  mistral: { file: "mistral-color.svg" },
  deepseek: { file: "deepseek-color.svg" },
  claude: { file: "claude-color.svg" },
  gemini: { file: "gemini-color.svg" },
};

const BRAND_DIR = "assets/brands/";

function brandLogo(id, size) {
  const spec = BRAND_ICONS[id];
  if (spec && spec.mono) {
    const url = BRAND_DIR + spec.file;
    const mask = el("span");
    Object.assign(mask.style, {
      display: "block",
      width: size + "px",
      height: size + "px",
      flex: "none",
      background: spec.color,
      WebkitMaskImage: `url(${url})`,
      maskImage: `url(${url})`,
      WebkitMaskRepeat: "no-repeat",
      maskRepeat: "no-repeat",
      WebkitMaskPosition: "center",
      maskPosition: "center",
      WebkitMaskSize: "contain",
      maskSize: "contain",
    });
    return mask;
  }
  if (!spec) {
    const img = el("img");
    img.src = LOCAL_BRANDS[id] || "assets/excode/app-icon.png";
    img.alt = "Exelyn";
    img.draggable = false;
    img.style.width = size + "px";
    img.style.height = size + "px";
    img.style.objectFit = LOCAL_BRANDS[id] ? "cover" : "contain";
    img.style.borderRadius = Math.round(size * 0.26) + "px";
    img.style.boxShadow = "0 0 0 1px #2e2e2e";
    if (LOCAL_BRANDS[id]) img.style.transform = "scale(1.25)";
    return img;
  }
  const img = el("img");
  img.src = BRAND_DIR + spec.file;
  img.alt = id;
  img.draggable = false;
  img.style.width = (spec.light ? size - 6 : size) + "px";
  img.style.height = (spec.light ? size - 6 : size) + "px";
  img.style.objectFit = "contain";
  if (!spec.light) return img;
  const plate = el("span");
  Object.assign(plate.style, {
    display: "flex",
    alignItems: "center",
    justifyContent: "center",
    width: size + "px",
    height: size + "px",
    borderRadius: Math.round(size * 0.26) + "px",
    background: "#f2f2f2",
    flex: "none",
  });
  plate.append(img);
  return plate;
}



const TEMPLATES = [
  {
    id: "exelyn",
    name: "Exelyn Agent",
    desc: "1-click · built-in engine",
    cmd: "exelyn",
    engine: {
      bin: "exelyn",
      alias: "exelyn-babu",
      setup: "exelyn --setup",
      transports: [
        {
          id: "acp",
          label: "ACP stdio",
          cmd: "exelyn acp",
          desc: "JSON-RPC 2.0 over stdio · sessions, tool calls, permission gate",
          methods: ["initialize", "session/new", "session/prompt", "session/cancel"],
        },
        {
          id: "headless",
          label: "Headless NDJSON",
          cmd: 'exelyn run "<task>" --json',
          desc: "One task per invocation · newline-delimited event stream",
          methods: ["run", "event", "result"],
        },
        {
          id: "serve",
          label: "Remote server",
          cmd: "exelyn serve",
          desc: "HTTP + NDJSON on 127.0.0.1:4096 · attach and approval endpoints",
          methods: ["/api/daemon/sessions", "attach <id>", "approval <id>"],
        },
      ],
    },
  },
  { id: "opencode", name: "OpenCode", desc: "1-click · local CLI", cmd: "opencode" },
  { id: "claude", name: "Claude Code", desc: "1-click · local CLI", cmd: "claude" },
  { id: "gemini", name: "Gemini CLI", desc: "1-click · local CLI", cmd: "gemini" },
  { id: "custom", name: "Custom Agent", desc: "Any CLI or endpoint", cmd: null },
];

function renderTemplates() {
  const host = $("#template-list");
  host.replaceChildren();

  TEMPLATES.forEach((tpl) => {
    const selected = onb.template && onb.template.id === tpl.id;
    const card = el("button", `template-card${selected ? " is-selected" : ""}`);
    card.type = "button";
    card.dataset.template = tpl.id;
    card.setAttribute("aria-pressed", String(selected));

    const logo = el("span", "template-logo");
    logo.append(tpl.cmd ? brandLogo(tpl.id, 26) : icon("i-cpu", 24));
    card.append(logo);
    card.append(el("span", "template-name", tpl.name));
    card.append(el("span", "template-desc", tpl.desc));

    card.addEventListener("click", () => selectTemplate(tpl));
    host.append(card);
  });
}

function selectTemplate(tpl) {
  onb.template = tpl;
  onb.provider = null;
  onb.model = "";
  onb.showKey = false;
  $("#setup-skip-sub").textContent = t("skipCliSub").replace("{agent}", tpl.name);
  renderTemplates();

  if (tpl.cmd) {
    connectTemplate(tpl);
    return;
  }
  renderProviders();
  setSetupStep(2);
}

function connectTemplate(tpl) {
  const card = $$(".template-card").find((node) => node.getAttribute("data-template") === tpl.id);
  if (card) {
    card.classList.add("is-connecting");
    card.setAttribute("aria-busy", "true");
  }
  const index = AGENTS.findIndex((agent) => agent.id === tpl.id);
  if (index >= 0) {
    onb.agent = index;
    paintAgentRow();
  }
  $("#connect-title").textContent = t("engConnecting").replace("{agent}", tpl.name);
  $("#connect-sub").textContent = t("engConnectingSub");
  setTimeout(finishOnboarding, 620);
}

function setSetupStep(step) {
  onb.step = step;
  $("#setup-step1").hidden = step !== 1;
  $("#setup-step2").hidden = step !== 2;
  $("#connect-title").textContent = t(step === 1 ? "tplTitle" : "provTitle");
  $("#connect-sub").textContent = t(step === 1 ? "tplSub" : "provSub");
  $("#connect-step").innerHTML = step === 1 ? "01 <span>/ 02</span>" : "02 <span>/ 02</span>";
  $("#setup-skip b").textContent = t("skipCli");
  $("#panel-tpl-title").textContent = t("panelTpl");
  $("#panel-prov-title").textContent = t("panelProv");
  if (step === 2) renderSetupChip();
}

function renderSetupChip() {
  const chip = $("#setup-chip");
  chip.replaceChildren();
  if (!onb.template) return;

  const logo = el("span", "setup-chip-logo");
  logo.append(onb.template.cmd ? brandLogo(onb.template.id, 13) : icon("i-cpu", 13));
  chip.append(logo, el("span", null, onb.template.name), el("span", "setup-chip-tag", t("templateTag")));
}

const onb = {
  screen: "welcome",
  provider: null,
  template: null,
  step: 1,
  model: "",
  showKey: false,
  agent: 0,
  folder: 0,
  configReturn: false,
};

/* ── Flow control ──────────────────────────────────────────────────────────── */

function showScreen(name) {
  onb.screen = name;
  $$(".screen").forEach((node) => node.classList.toggle("is-active", node.dataset.screen === name));
}

function finishOnboarding() {
  localStorage.setItem(STORE_KEY, "true");
  appEl.dataset.stage = "workspace";
  window.Excode.setPane("home");
}

window.ExcodeFlow = { finish: finishOnboarding, show: showScreen };

/* ── Welcome ───────────────────────────────────────────────────────────────── */

/* ── Connect AI ────────────────────────────────────────────────────────────── */

const PROVIDERS = [
  { id: "anthropic", label: "Anthropic", icon: "anthropic.svg", light: true, group: "api", keyLabel: "API Key", keyPlaceholder: "sk-ant-...", models: ["claude-sonnet-4-6", "claude-opus-4-8", "claude-haiku-4-5"], docs: "https://console.anthropic.com/settings/keys" },
  { id: "openai", label: "OpenAI", icon: "openai.svg", light: true, group: "api", keyLabel: "API Key", keyPlaceholder: "sk-...", models: ["gpt-4o", "gpt-4o-mini", "o3-mini"], docs: "https://platform.openai.com/api-keys" },
  { id: "nvidia", label: "NVIDIA", icon: "nvidia-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "nvapi-...", models: ["meta/llama-3.3-70b-instruct", "nvidia/llama-3.1-nemotron-70b-instruct"], docs: "https://build.nvidia.com/settings/api-keys" },
  { id: "gemini", label: "Gemini", icon: "gemini-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "AIza...", models: ["gemini-2.5-pro", "gemini-2.5-flash"], docs: "https://aistudio.google.com/app/apikey" },
  { id: "openrouter", label: "OpenRouter", icon: "openrouter-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "sk-or-...", models: [], customModels: true, docs: "https://openrouter.ai/keys" },
  { id: "mistral", label: "Mistral", icon: "mistral-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "...", models: ["mistral-large-latest", "mistral-small-latest"], docs: "https://console.mistral.ai/api-keys/" },
  { id: "deepseek", label: "DeepSeek", icon: "deepseek-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "sk-...", models: ["deepseek-chat", "deepseek-reasoner"], docs: "https://platform.deepseek.com/api_keys" },
  { id: "groq", label: "Groq", icon: "groq.svg", light: true, group: "api", keyLabel: "API Key", keyPlaceholder: "gsk_...", models: ["llama-3.3-70b-versatile", "moonshotai/kimi-k2"], docs: "https://console.groq.com/keys" },
  { id: "cohere", label: "Cohere", icon: "cohere-color.svg", group: "api", keyLabel: "API Key", keyPlaceholder: "...", models: ["command-r-plus", "command-r"], docs: "https://dashboard.cohere.com/api-keys" },
  { id: "xai", label: "xAI", icon: "xai.svg", light: true, group: "api", keyLabel: "API Key", keyPlaceholder: "xai-...", models: ["grok-3", "grok-3-mini"], docs: "https://console.x.ai/" },
  { id: "ollama", label: "Ollama", icon: "ollama.svg", light: true, group: "local", keyLabel: "Base URL", keyPlaceholder: "http://localhost:11434", models: [], customModels: true },
  { id: "lmstudio", label: "LM Studio", icon: "lmstudio.svg", light: true, group: "local", keyLabel: "Base URL", keyPlaceholder: "http://localhost:1234", models: [], customModels: true },
  { id: "vllm", label: "vLLM", icon: "vllm-color.svg", group: "local", keyLabel: "Base URL", keyPlaceholder: "http://localhost:8000", models: [], customModels: true },
  { id: "custom", label: "Custom Endpoint", icon: null, glyph: "i-terminal", group: "api", keyLabel: "API Key", keyPlaceholder: "sk-...", models: [], customModels: true, customEndpoint: true },
];

const providerSearch = $("#provider-search");

function initials(provider) {
  return el("span", null, provider.label.slice(0, 2));
}

function providerCard(provider) {
  const selected = onb.provider && onb.provider.id === provider.id;

  const card = el("button");
  card.type = "button";
  card.setAttribute("aria-pressed", String(selected));
  Object.assign(card.style, {
    display: "flex",
    alignItems: "center",
    gap: "11px",
    padding: "11px 12px",
    width: "100%",
    minWidth: "0",
    background: selected ? "#202020" : "#111111",
    border: `1px solid ${selected ? "#eeeeee" : "#292929"}`,
    borderRadius: "9px",
    cursor: "pointer",
    textAlign: "left",
    fontFamily: "inherit",
  });

  const logo = el("div");
  Object.assign(logo.style, {
    width: "36px",
    height: "36px",
    flexShrink: "0",
    display: "flex",
    alignItems: "center",
    justifyContent: "center",
    background: provider.light ? "#f2f2f2" : "#090909",
    border: "1px solid " + (provider.light ? "#f2f2f2" : "#292929"),
    borderRadius: "8px",
  });

  if (provider.icon) {
    const img = el("img");
    img.src = BRAND_DIR + provider.icon;
    img.alt = provider.label;
    Object.assign(img.style, {
      width: provider.light ? "21px" : "25px",
      height: provider.light ? "21px" : "25px",
      objectFit: "contain",
    });
    img.addEventListener("error", () => {
      const fallback = initials(provider);
      Object.assign(fallback.style, { fontSize: "12px", fontWeight: "700", color: "#aaa" });
      img.replaceWith(fallback);
    });
    logo.append(img);
  } else if (provider.glyph) {
    const g = icon(provider.glyph, 17);
    g.style.color = "#bdbdbd";
    logo.append(g);
  } else {
    const fallback = initials(provider);
    Object.assign(fallback.style, { fontSize: "12px", fontWeight: "700", color: "#aaa" });
    logo.append(fallback);
  }
  card.append(logo);

  const name = el("span", null, provider.label);
  Object.assign(name.style, {
    flex: "1",
    minWidth: "0",
    fontSize: "12px",
    fontWeight: selected ? "650" : "500",
    color: selected ? "#fff" : "#aaa",
    overflow: "hidden",
    textOverflow: "ellipsis",
    whiteSpace: "nowrap",
  });
  card.append(name);

  if (selected) {
    const check = icon("i-check", 14);
    check.style.flexShrink = "0";
    card.append(check);
  }

  card.addEventListener("click", () => {
    const same = onb.provider && onb.provider.id === provider.id;
    onb.provider = same ? null : provider;
    onb.model = onb.provider ? provider.models[0] || "" : "";
    onb.showKey = false;
    renderProviders();
  });

  return card;
}

function renderProviders() {
  const list = $("#provider-list");
  list.replaceChildren();

  const query = providerSearch.value.trim().toLowerCase();
  const items = query
    ? PROVIDERS.filter((provider) => provider.label.toLowerCase().includes(query))
    : PROVIDERS;

  $("#provider-count").textContent = `${items.length} AVAILABLE`;

  if (!items.length) {
    list.append(el("div", "excode-provider-empty-search", "No provider found."));
    return;
  }

  items.forEach((provider) => {
    list.append(providerCard(provider));
    if (onb.provider && onb.provider.id === provider.id) list.append(providerInlineConfig(provider));
  });
}

function modelDropdown(provider) {
  const options = provider.customModels
    ? [...provider.models, "Custom model…"]
    : [...provider.models];

  const wrap = el("div");
  wrap.style.position = "relative";

  const trigger = el("button");
  trigger.type = "button";
  Object.assign(trigger.style, {
    display: "flex",
    alignItems: "center",
    justifyContent: "space-between",
    gap: "8px",
    width: "100%",
    background: "#101010",
    border: "1px solid #292929",
    borderRadius: "8px",
    color: "var(--fg-default)",
    fontSize: "13px",
    padding: "11px 13px",
    fontFamily: "inherit",
    cursor: "pointer",
  });

  const value = el("span", null, onb.model || options[0] || "Model name");
  value.style.cssText = "flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;text-align:left";
  trigger.append(value);

  const chevron = icon("i-chevron-down", 14);
  chevron.style.color = "#777";
  trigger.append(chevron);

  const menu = el("div");
  Object.assign(menu.style, {
    position: "absolute",
    top: "calc(100% + 4px)",
    left: "0",
    right: "0",
    background: "#171717",
    border: "1px solid #333",
    borderRadius: "9px",
    boxShadow: "0 12px 35px rgba(0,0,0,.55)",
    zIndex: "9999",
    padding: "5px",
    maxHeight: "200px",
    overflowY: "auto",
    display: "none",
  });

  options.forEach((option) => {
    const row = el("button", null, option);
    row.type = "button";
    Object.assign(row.style, {
      display: "flex",
      alignItems: "center",
      width: "100%",
      padding: "8px 9px",
      border: "0",
      borderRadius: "6px",
      background: option === onb.model ? "#242424" : "transparent",
      color: option === onb.model ? "#fff" : "#bbb",
      fontSize: "12px",
      fontFamily: "inherit",
      textAlign: "left",
      cursor: "pointer",
    });
    row.addEventListener("click", () => {
      onb.model = option === "Custom model…" ? "" : option;
      value.textContent = onb.model || "Model name";
      menu.style.display = "none";
    });
    menu.append(row);
  });

  trigger.addEventListener("click", () => {
    menu.style.display = menu.style.display === "none" ? "block" : "none";
  });

  document.addEventListener("mousedown", (event) => {
    if (!wrap.contains(event.target)) menu.style.display = "none";
  });

  wrap.append(trigger, menu);
  return wrap;
}

function providerInlineConfig(provider) {
  const wrap = el("div", "provider-inline");
  const masked = provider.group !== "local";

  if (provider.customEndpoint) {
    const endpoint = textInput(provider.endpoint, "https://host/v1", true);
    endpoint.addEventListener("input", () => { provider.endpoint = endpoint.value; });
    const field = el("div", "provider-inline-field");
    field.append(el("span", "provider-inline-label", "Base URL"), endpoint);
    wrap.append(field);
  }

  const keyField = el("div", "provider-inline-field");
  keyField.append(el("span", "provider-inline-label", masked ? "API Key" : "Base URL"));

  const row = el("div", "excode-key-input-wrap");
  row.append(icon(masked ? "i-key" : "i-globe", 15));

  const input = el("input");
  input.type = masked && !onb.showKey ? "password" : "text";
  input.placeholder = masked ? "••••••••••••••••" : provider.keyPlaceholder;
  input.setAttribute("aria-label", masked ? "API key" : "Base URL");
  Object.assign(input.style, {
    flex: "1",
    minWidth: "0",
    border: "0",
    background: "transparent",
    outline: "none",
    color: "var(--fg-default)",
    fontSize: "12px",
    padding: "10px 4px",
    fontFamily: "inherit",
  });
  input.addEventListener("input", () => { provider.key = input.value; });
  row.append(input);

  if (masked) {
    const paste = el("button", "excode-key-paste", t("paste"));
    paste.type = "button";
    paste.addEventListener("click", async () => {
      try {
        const text = (await navigator.clipboard.readText()).trim();
        if (!text) return;
        input.value = text;
        provider.key = text;
        paste.textContent = t("pasted");
        setTimeout(() => { paste.textContent = t("paste"); }, 1400);
      } catch {
        input.focus();
      }
    });
    row.append(paste);

    const toggle = el("button", "excode-key-toggle");
    toggle.type = "button";
    toggle.setAttribute("aria-label", onb.showKey ? "Hide API key" : "Show API key");
    toggle.append(icon(onb.showKey ? "i-eye-off" : "i-eye", 15));
    toggle.addEventListener("click", () => {
      onb.showKey = !onb.showKey;
      input.type = onb.showKey ? "text" : "password";
      toggle.replaceChildren(icon(onb.showKey ? "i-eye-off" : "i-eye", 15));
    });
    row.append(toggle);
  }

  keyField.append(row);

  if (provider.docs) {
    const link = el("a", "excode-provider-docs");
    link.href = provider.docs;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    link.append(document.createTextNode(t("apiHelp")), icon("i-arrow-right", 12));
    keyField.append(link);
  }
  wrap.append(keyField);

  const modelField = el("div", "provider-inline-field");
  modelField.append(el("span", "provider-inline-label", "Model"));
  if (provider.models.length) {
    modelField.append(modelDropdown(provider));
  } else {
    const model = textInput(provider.model, provider.group === "local" ? "llama3.2, mistral…" : "Model name", true);
    model.addEventListener("input", () => { provider.model = model.value; });
    modelField.append(model);
  }
  wrap.append(modelField);

  const actions = el("div", "provider-inline-actions");
  const connect = el("button", "excode-navbtn", t("connectEnter"));
  connect.type = "button";
  connect.addEventListener("click", finishOnboarding);
  actions.append(connect);
  wrap.append(actions);

  return wrap;
}

const AGENTS = [
  { id: "exelyn", name: "Exelyn Agent", meta: "built-in · zero setup", icon: "i-terminal", brand: "exelyn", type: "engine", binary: "exelyn", transport: "acp", sub: "Exelyn engine · ACP over stdio, NDJSON headless, remote server" },
  { id: "nvidia", brand: "nvidia", name: "NVIDIA NIM", meta: "REST / SSE · integrate.api.nvidia.com", icon: "i-sparkle", type: "api", endpoint: "https://integrate.api.nvidia.com/v1", model: "meta/llama-3.3-70b-instruct", key: "", sub: "OpenAI-compatible chat completions hosted by NVIDIA NIM" },
  { id: "openrouter", brand: "openrouter", name: "OpenRouter", meta: "REST / SSE · any routed model", icon: "i-globe", type: "api", endpoint: "https://openrouter.ai/api/v1", model: "anthropic/claude-sonnet-4.6", key: "", sub: "OpenAI-compatible gateway · one key for many models" },
  { id: "groq", brand: "groq", name: "Groq", meta: "REST / SSE · low latency", icon: "i-globe", type: "api", endpoint: "https://api.groq.com/openai/v1", model: "llama-3.3-70b-versatile", key: "", sub: "OpenAI-compatible endpoint served by Groq" },
  { id: "openai", brand: "openai", name: "OpenAI", meta: "REST / SSE · api.openai.com", icon: "i-globe", type: "api", endpoint: "https://api.openai.com/v1", model: "gpt-4o-mini", key: "", sub: "OpenAI-compatible chat completions" },
  { id: "deepseek", brand: "deepseek", name: "DeepSeek", meta: "REST / SSE · chat and reasoner", icon: "i-globe", type: "api", endpoint: "https://api.deepseek.com/v1", model: "deepseek-chat", key: "", sub: "OpenAI-compatible endpoint served by DeepSeek" },
  { id: "mistral", brand: "mistral", name: "Mistral", meta: "REST / SSE · large and small", icon: "i-globe", type: "api", endpoint: "https://api.mistral.ai/v1", model: "mistral-large-latest", key: "", sub: "OpenAI-compatible endpoint served by Mistral" },
  { id: "xai", brand: "xai", name: "xAI", meta: "REST / SSE · grok", icon: "i-globe", type: "api", endpoint: "https://api.x.ai/v1", model: "grok-3-mini", key: "", sub: "OpenAI-compatible endpoint served by xAI" },
  { id: "ollama", brand: "ollama", name: "Ollama (local)", meta: "REST / SSE · 127.0.0.1:11434", icon: "i-cpu", type: "api", endpoint: "http://127.0.0.1:11434/v1", model: "llama3.2", key: "", keyless: true, sub: "Local OpenAI-compatible server, no key required" },
  { id: "custom-api", name: "Custom endpoint", meta: "any OpenAI-compatible URL", icon: "i-globe", type: "api", endpoint: "", model: "", key: "", sub: "Point Excode at any OpenAI-compatible base URL" },
  { id: "opencode", name: "OpenCode", meta: "local CLI · exelyn shell", icon: "i-terminal", brand: "opencode", type: "cli", binary: "opencode", sub: "Open source CLI agent · runs inside Exelyn Shell" },
  { id: "claude", name: "Claude Code", meta: "local CLI · exelyn shell", icon: "i-terminal", brand: "claude", type: "cli", binary: "claude", sub: "Anthropic CLI agent · runs inside Exelyn Shell" },
  { id: "gemini", name: "Gemini CLI", meta: "local CLI · exelyn shell", icon: "i-terminal", brand: "gemini", type: "cli", binary: "gemini", sub: "Google CLI agent · runs inside Exelyn Shell" },
  { id: "socket", name: "Local socket agent", meta: "HTTP / Unix socket · 127.0.0.1", icon: "i-cpu", type: "socket", socket: "/run/excode/agent.sock", sub: "Local socket · HTTP over a Unix domain socket" },
  { id: "custom", name: "Custom CLI binary", meta: "any binary on PATH", icon: "i-terminal", type: "cli", binary: "my-agent", sub: "Custom CLI · any binary resolvable on PATH" },
];

function pickRow(item, selected, onSelect) {
  const row = el("button", `pickrow${selected ? " is-selected" : ""}`);
  row.type = "button";
  row.setAttribute("aria-pressed", String(selected));

  const logo = el("span", "pickrow-logo");
  logo.append(item.brand ? brandLogo(item.brand, 15) : icon(item.icon || "i-folder", 15));
  row.append(logo);

  const body = el("span", "pickrow-body");
  body.append(el("span", "pickrow-name", item.name));
  body.append(el("span", "pickrow-meta", item.meta));
  row.append(body);

  if (selected) {
    const check = icon("i-check", 14);
    check.classList.add("pickrow-check");
    row.append(check);
  }

  row.addEventListener("click", onSelect);
  return row;
}

function savedAgent() {
  try {
    return JSON.parse(localStorage.getItem("excode-agent") || "null");
  } catch (err) {
    return null;
  }
}

function acpLogo(size) {
  const src = window.ExcodeAcp && window.ExcodeAcp.icon && window.ExcodeAcp.icon();
  if (!src) return null;
  const img = el("img", "acp-mark");
  img.src = src;
  img.alt = "";
  img.style.cssText = `width:${size}px;height:${size}px`;
  return img;
}

function paintAgentRow() {
  if (agentKind() === "acp" && window.ExcodeAcp && window.ExcodeAcp.isActive()) {
    const holderAcp = $("#agent-picker .home-row-icon");
    $("#agent-name").textContent = window.ExcodeAcp.name();
    $("#agent-meta").textContent = "ACP · connected";
    if (holderAcp) holderAcp.replaceChildren(acpLogo(17) || icon("i-cpu", 15));
    state.agentConfigured = true;
    state.agentLabel = window.ExcodeAcp.name();
    return;
  }
  const saved = savedAgent();
  const preset = saved ? AGENTS.find((agent) => agent.id === saved.id) : null;
  const holder = $("#agent-picker .home-row-icon");

  if (!saved) {
    $("#agent-name").textContent = "No agent configured";
    $("#agent-meta").textContent = "Tap to choose a preset";
    holder.replaceChildren(icon("i-cpu", 15));
    return;
  }

  $("#agent-name").textContent = saved.name;
  $("#agent-meta").textContent = preset
    ? preset.meta
    : saved.type === "api"
      ? `${saved.model || "model"} · ${(saved.endpoint || "").replace(/^https?:\/\//, "")}`
      : saved.binary || saved.type;
  holder.replaceChildren(preset && preset.brand ? brandLogo(preset.brand, 15) : icon("i-cpu", 15));
}

window.Excode = window.Excode || {};
window.Excode.paintAgentRow = paintAgentRow;

function renderAgents() {
  const host = $("#agent-list");
  host.replaceChildren();
  const query = ($("#agent-search")?.value || "").trim().toLowerCase();
  const acpActive = !!window.ExcodeAcp?.isActive?.();
  AGENTS.forEach((agent, index) => {
    if (query && !`${agent.name} ${agent.meta}`.toLowerCase().includes(query)) return;
    host.append(
      pickRow(agent, !acpActive && onb.agent === index, () => {
        onb.agent = index;
        paintAgentRow();
        renderAgents();
        $("#sheet-agent").hidden = true;
        renderAgentConfig();
        $("#sheet-agent-config").hidden = false;
      }),
    );
  });
}

let browsePath = null;

async function renderFolders(path) {
  const host = $("#folder-list");
  const label = $("#folder-path");
  host.replaceChildren();
  label.textContent = "loading…";

  let data;
  try {
    const res = await fetch(`/api/dirs${path ? `?path=${encodeURIComponent(path)}` : ""}`);
    data = await res.json();
  } catch (err) {
    label.textContent = err.message;
    return;
  }
  if (data.error) {
    label.textContent = data.error;
    return;
  }

  browsePath = data.path;
  label.textContent = data.path;

  const row = (name, meta, onPick, isCurrent) => {
    const button = el("button", `pickrow${isCurrent ? " is-selected" : ""}`);
    button.type = "button";
    const logo = el("span", "pickrow-logo");
    logo.append(icon("i-folder", 15));
    const body = el("span", "pickrow-body");
    body.append(el("span", "pickrow-name", name));
    if (meta) body.append(el("span", "pickrow-meta", meta));
    button.append(logo, body);
    button.addEventListener("click", onPick);
    host.append(button);
  };

  row("..", "parent", () => renderFolders(data.parent));
  data.dirs.forEach((dir) => row(dir.name, dir.path, () => renderFolders(dir.path)));
  if (!data.dirs.length) host.append(el("p", "pickrow-empty", "No subfolders"));
}

async function useFolder() {
  if (!browsePath) return;
  const res = await fetch("/api/workspace", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ path: browsePath }),
  }).then((r) => r.json());
  if (res.error) return toast(res.error, true);
  $("#sheet-folder").hidden = true;
  $("#folder-name").textContent = res.root;
  await window.Excode.loadTree();
  window.Excode.setPane("explorer");
  toast(`Workspace: ${res.root}`);
}

/* ── Configure agent sheet ─────────────────────────────────────────────────── */

function configField(label, hint, control) {
  const field = el("div", "excode-config-field");
  const row = el("div", "excode-config-label-row");
  const name = el("label", null, label);
  name.style.cssText = "font-size:10px;color:#777;text-transform:uppercase;letter-spacing:1px;font-weight:700";
  row.append(name, el("span", "excode-field-optional", hint));
  field.append(row, control);
  return field;
}

function textInput(value, placeholder, mono) {
  const input = el("input");
  input.type = "text";
  input.value = value || "";
  input.placeholder = placeholder;
  Object.assign(input.style, {
    width: "100%",
    background: "#101010",
    border: "1px solid #292929",
    borderRadius: "8px",
    color: "var(--fg-default)",
    fontSize: "13px",
    padding: "11px 13px",
    outline: "none",
    fontFamily: mono ? "var(--font-mono)" : "inherit",
  });
  return input;
}

function secretInput(agent) {
  const wrap = el("div", "excode-key-input-wrap");
  wrap.append(icon("i-key", 15));
  const input = el("input");
  input.type = "password";
  input.value = agent.key || "";
  input.placeholder = "••••••••••••••••";
  input.setAttribute("aria-label", "API key");
  Object.assign(input.style, {
    flex: "1",
    minWidth: "0",
    border: "0",
    background: "transparent",
    outline: "none",
    color: "var(--fg-default)",
    fontSize: "13px",
    padding: "11px 4px",
    fontFamily: "var(--font-mono)",
  });
  input.addEventListener("input", () => { agent.key = input.value; });
  wrap.append(input);

  const paste = el("button", "excode-key-paste", t("paste"));
  paste.type = "button";
  paste.addEventListener("click", async () => {
    try {
      const text = (await navigator.clipboard.readText()).trim();
      if (!text) return;
      input.value = text;
      agent.key = text;
      paste.textContent = t("pasted");
      setTimeout(() => { paste.textContent = t("paste"); }, 1400);
    } catch {
      input.focus();
    }
  });
  wrap.append(paste);

  const toggle = el("button", "excode-key-toggle");
  toggle.type = "button";
  toggle.setAttribute("aria-label", "Show API key");
  toggle.append(icon("i-eye", 15));
  toggle.addEventListener("click", () => {
    const hidden = input.type === "password";
    input.type = hidden ? "text" : "password";
    toggle.replaceChildren(icon(hidden ? "i-eye-off" : "i-eye", 15));
  });
  wrap.append(toggle);
  return wrap;
}

function renderAgentConfig() {
  const agent = AGENTS[onb.agent];
  $("#config-agent-name").textContent = agent.name;
  const configIcon = $("#config-agent-row .home-row-icon");
  if (configIcon) configIcon.replaceChildren(agent.brand ? brandLogo(agent.brand, 15) : icon(agent.icon || "i-terminal", 15));
  $("#config-agent-meta").textContent = agent.meta;
  $("#config-agent-sub").textContent = agent.sub;

  const host = $("#config-fields");
  host.replaceChildren();

  if (agent.type === "engine") {
    const engine = TEMPLATES.find((tpl) => tpl.id === "exelyn").engine;
    const input = textInput(agent.binary, "exelyn", true);
    input.addEventListener("input", () => { agent.binary = input.value; });
    host.append(configField(t("engBinary"), t("engOnPath"), input));

    const advanced = el("details", "engine-advanced");
    advanced.append(el("summary", null, t("engAdvanced")));
    const grid = el("div", "engine-transports");
    engine.transports.forEach((item) => {
      const card = el("button", "engine-transport" + (item.id === agent.transport ? " is-active" : ""));
      card.type = "button";
      card.append(el("b", null, item.label));
      card.append(el("span", null, item.cmd));
      card.addEventListener("click", () => {
        agent.transport = item.id;
        renderAgentConfig();
      });
      grid.append(card);
    });
    advanced.append(grid);
    host.append(advanced);

    const methods = el("div", "engine-methods");
    const active = engine.transports.find((item) => item.id === agent.transport) || engine.transports[0];
    active.methods.forEach((name) => methods.append(el("code", null, name)));
    host.append(methods);

    const note = el("div", "excode-config-note");
    note.append(el("span", "excode-status-dot"));
    note.append(el("span", null, t("engNote").replace("{agent}", agent.name).replace("{setup}", engine.setup)));
    host.append(note);
    return;
  }

  if (agent.type === "cli") {
    const input = textInput(agent.binary, "claude", true);
    input.addEventListener("input", () => { agent.binary = input.value; });
    host.append(configField("Binary", "ON PATH", input));

    const args = textInput(agent.args || "", "-p  (optional)", true);
    args.addEventListener("input", () => { agent.args = args.value; });
    host.append(configField("Arguments", "BEFORE PROMPT", args));

    const note = el("div", "excode-config-note");
    note.append(el("span", "excode-status-dot"));
    note.append(el("span", null, "The binary is resolved inside the Exelyn Shell environment."));
    host.append(note);
    return;
  }

  if (agent.type === "api") {
    const endpoint = textInput(agent.endpoint, "https://host/v1", true);
    endpoint.addEventListener("input", () => { agent.endpoint = endpoint.value; });
    host.append(configField("Endpoint", "BASE URL", endpoint));

    host.append(configField("API Key", agent.keyless ? "NOT REQUIRED" : "STORED ON THIS DEVICE", secretInput(agent)));

    const model = textInput(agent.model, "model name", true);
    model.setAttribute("list", "agent-model-list");
    model.addEventListener("input", () => { agent.model = model.value; });
    const modelField = configField("Model", "MODEL ID", model);

    const list = el("datalist");
    list.id = "agent-model-list";
    modelField.append(list);

    const load = el("button", "excode-inline-btn", "Load models from endpoint");
    load.type = "button";
    load.addEventListener("click", async () => {
      const base = (agent.endpoint || "").replace(/\/$/, "");
      if (!base) return toast("Set the endpoint first", true);
      load.textContent = "Loading…";
      try {
        const res = await fetch(`/api/agent/models?url=${encodeURIComponent(base)}&key=${encodeURIComponent(agent.key || "")}`);
        const body = await res.json();
        if (body.error) throw new Error(body.error);
        list.replaceChildren(...body.models.map((id) => {
          const option = document.createElement("option");
          option.value = id;
          return option;
        }));
        load.textContent = `${body.models.length} models · pick one`;
        if (!agent.model && body.models.length) {
          agent.model = body.models[0];
          model.value = agent.model;
        }
      } catch (err) {
        load.textContent = "Load models from endpoint";
        toast(err.message, true);
      }
    });
    modelField.append(load);
    host.append(modelField);

    const vision = el("button", "excode-toggle" + (agent.vision ? " is-on" : ""));
    vision.type = "button";
    vision.setAttribute("role", "switch");
    vision.setAttribute("aria-checked", String(Boolean(agent.vision)));
    vision.append(el("span", "excode-toggle-track"));
    vision.append(el("span", "excode-toggle-label", agent.vision ? "Images accepted" : "Text only"));
    vision.addEventListener("click", () => {
      agent.vision = !agent.vision;
      vision.classList.toggle("is-on", agent.vision);
      vision.setAttribute("aria-checked", String(Boolean(agent.vision)));
      vision.querySelector(".excode-toggle-label").textContent = agent.vision ? "Images accepted" : "Text only";
    });
    host.append(configField("Input", "PROMPT CONTENT", vision));

    const note = el("div", "excode-config-note");
    note.append(el("span", "excode-status-dot"));
    note.append(el("span", null, "The key stays in this device's storage and is sent only to the endpoint above."));
    host.append(note);
    return;
  }

  const socket = textInput(agent.socket, "/run/excode/agent.sock", true);
  socket.addEventListener("input", () => { agent.socket = socket.value; });
  host.append(configField("Socket", "UNIX DOMAIN", socket));

  const note = el("div", "excode-config-note");
  note.append(el("span", "excode-status-dot"));
  note.append(el("span", null, "Requests are sent as newline-delimited JSON frames."));
  host.append(note);
}

/* ── Wiring ────────────────────────────────────────────────────────────────── */

function on(id, handler) {
  const node = $("#" + id);
  if (node) node.addEventListener("click", handler);
}

function wireOnboarding() {
  $("#setup-back-label").textContent = t("footerBack");
  $("#connect-skip").textContent = t("footerSkip");
  $("#connect-back-label").textContent = t("footerBack");
  $("#connect-next-label").textContent = t("footerNext");
  $("#welcome-skip").addEventListener("click", finishOnboarding);
  on("welcome-open", () => {
    finishOnboarding();
    window.Excode.setPane("explorer");
  });
  on("welcome-new", () => {
    finishOnboarding();
    window.Excode.setPane("editor");
  });
  on("welcome-agent", () => {
    const sheet = $("#sheet-agent");
    if (sheet) sheet.hidden = false;
  });

  providerSearch.addEventListener("input", renderProviders);
  $("#setup-back").addEventListener("click", () => setSetupStep(1));
  $("#setup-skip").addEventListener("click", finishOnboarding);
  $("#connect-back").addEventListener("click", () => {
    if (onb.step === 2) setSetupStep(1);
    else showScreen("welcome");
  });
  $("#connect-next").addEventListener("click", finishOnboarding);
  $("#connect-skip").addEventListener("click", finishOnboarding);

  $("#agent-search")?.addEventListener("input", () => renderAgents());
  $("#agent-picker").addEventListener("click", () => {
    renderAgents();
    $("#sheet-agent").hidden = false;
  });
  $("#folder-picker").addEventListener("click", async () => {
    $("#sheet-folder").hidden = false;
    const state = await fetch("/api/state").then((r) => r.json()).catch(() => ({}));
    await renderFolders(state.root);
  });
  $("#open-folder").addEventListener("click", async () => {
    $("#sheet-folder").hidden = false;
    const state = await fetch("/api/state").then((r) => r.json()).catch(() => ({}));
    await renderFolders(state.root);
  });
  $("#folder-up").addEventListener("click", () => {
    const parent = browsePath ? browsePath.replace(/\/[^/]+$/, "") || "/" : null;
    renderFolders(parent);
  });
  $("#folder-use").addEventListener("click", useFolder);
  $("#open-shell").addEventListener("click", () => {
    window.Excode.setPane("shell");
  });
  $("#configure-agent").addEventListener("click", () => {
    onb.configReturn = false;
    renderAgentConfig();
    $("#sheet-agent-config").hidden = false;
  });
  $("#config-agent-row").addEventListener("click", () => {
    onb.configReturn = true;
    $("#sheet-agent-config").hidden = true;
    renderAgents();
    $("#sheet-agent").hidden = false;
  });
  $("#agent-save").addEventListener("click", () => {
    const agent = AGENTS[onb.agent] || {};
    if (agent.type === "api") {
      if (!/^https?:\/\/.+/.test(agent.endpoint || "")) return toast("Endpoint must be an http(s) base URL", true);
      const local = /^https?:\/\/(127\.0\.0\.1|localhost|\[::1\])(:|\/|$)/.test(agent.endpoint || "");
      if (!agent.keyless && !local && !(agent.key || "").trim()) return toast("Paste the API key for this provider", true);
      if (!(agent.model || "").trim()) return toast("Pick a model id", true);
    }
    if ((agent.type === "cli" || agent.type === "engine") && !(agent.binary || "").trim()) {
      return toast("Set the binary to run", true);
    }
    const config = {
      id: agent.id,
      name: agent.name || "Agent",
      type: agent.type,
      endpoint: agent.endpoint,
      model: agent.model,
      key: agent.key,
      binary: agent.binary,
      args: (agent.args || "").split(" ").filter(Boolean),
      socket: agent.socket,
      transport: agent.transport,
      vision: Boolean(agent.vision),
    };
    window.ExcodeAcp?.disconnect?.();
    localStorage.setItem("excode-agent-kind", "custom");
    window.Excode.setAgentConfig(config);
    $("#agent-name").textContent = config.name;
    $("#agent-meta").textContent = agent.meta || "";
    $("#sheet-agent-config").hidden = true;
    paintAgentRow();
    state.history = [];
  });
  $("#agent-test").addEventListener("click", async () => {
    const button = $("#agent-test");
    const agent = AGENTS[onb.agent] || {};
    button.textContent = "Testing…";
    let label;
    try {
      if (agent.type === "api") {
        const base = (agent.endpoint || "").replace(/\/$/, "");
        const res = await fetch(`/api/agent/ping?url=${encodeURIComponent(`${base}/models`)}`);
        const body = await res.json();
        label = body.status ? `Reachable · HTTP ${body.status}` : body.error || "Unreachable";
      } else if (agent.type === "socket") {
        const res = await fetch(`/api/agent/ping?unix=${encodeURIComponent(agent.socket || "")}`);
        const body = await res.json();
        label = body.status ? `Socket answered · HTTP ${body.status}` : body.error || "No socket";
      } else {
        const res = await fetch(`/api/agent/which?binary=${encodeURIComponent(agent.binary || "")}`);
        const body = await res.json();
        label = body.path ? `Found · ${body.path}` : body.error || "Not on PATH";
      }
    } catch (err) {
      label = err.message;
    }
    button.textContent = label;
    setTimeout(() => { button.textContent = "Test connection"; }, 3200);
  });
  $("#reset-session").addEventListener("click", () => {
    localStorage.clear();
    location.hash = "";
    location.reload();
  });
  $("#new-lyn").addEventListener("click", async () => {
    const name = await window.Excode.ask({ title: "New Lyn project", label: "PROJECT NAME", value: "app", confirm: "Create" });
    if (!name) return;
    const res = await fetch("/api/project", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name }),
    }).then((r) => r.json());
    if (res.error) return toast(res.error, true);
    await window.Excode.loadTree();
    window.Excode.openFile(res.entry);
    toast(`Created ${res.path}`);
  });
}

/* ── Boot ──────────────────────────────────────────────────────────────────── */

fetch("/api/state").then((r) => r.json()).then((data) => {
  if (data.root) $("#folder-name").textContent = data.root;
}).catch(() => {});

renderTemplates();
renderProviders();
setSetupStep(1);
renderAgents();
paintAgentRow();
renderFolders();
renderAgentConfig();
paintAgentRow();
wireOnboarding();

/* Same first-run rule as the app: welcome until setup has been completed once,
   workspace afterwards. "Reset session" clears the flag and replays setup. */
const paneOrder = ["home", "explorer", "editor", "shell"];
const bootPane = paneOrder.indexOf(location.hash.slice(1));

if (localStorage.getItem(STORE_KEY) === "true") {
  appEl.dataset.stage = "workspace";
  window.Excode.setPane(bootPane >= 0 ? paneOrder[bootPane] : "home");
} else {
  appEl.dataset.stage = "onboarding";
  showScreen("welcome");
}
