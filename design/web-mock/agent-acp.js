/* Agent Client Protocol panel.
 *
 * The registry is fetched from the ACP CDN, agents are installed on demand and
 * driven over JSON-RPC through the local server. Every tool call that touches
 * the workspace arrives as a decision card, so nothing is written silently.
 */
(function () {
  "use strict";

  const API = {
    registry: "/api/acp/registry",
    state: "/api/acp/state",
    install: "/api/acp/install",
    prepare: "/api/acp/prepare",
    connect: "/api/acp/connect",
    auth: "/api/acp/auth",
    verify: "/api/acp/verify",
    prompt: "/api/acp/prompt",
    decision: "/api/acp/decision",
    model: "/api/acp/model",
    cancel: "/api/acp/cancel",
    disconnect: "/api/acp/disconnect",
  };

  const state = {
    agents: [],
    active: null,
    models: [],
    model: "",
    promptCaps: {},
    seq: 0,
    busy: false,
    installed: {},
  };

  function node(tag, cls, text) {
    const element = document.createElement(tag);
    if (cls) element.className = cls;
    if (text !== undefined) element.textContent = text;
    return element;
  }

  async function post(path, body) {
    const response = await fetch(path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body || {}),
    });
    return response.json();
  }

  async function get(path) {
    const response = await fetch(path);
    return response.json();
  }

  function toast(message, bad) {
    if (window.Excode && window.Excode.toast) window.Excode.toast(message, bad);
  }

  /* ── registry list ─────────────────────────────────────────────────────── */

  const BRAND = {
    "amp-acp": "#F34E3F",
    "antigravity-acp": "#4285F4",
    auggie: "#F97316",
    autohand: "#E5484D",
    bob: "#0F62FE",
    "claude-acp": "#D97757",
    cline: "#8B5CF6",
    "codebuddy-code": "#2FB344",
    "codex-acp": "#10A37F",
    "cortex-code": "#7C5CFC",
    "corust-agent": "#7C8B9A",
    "crow-cli": "#C9C9C9",
    deepagents: "#4F46E5",
    devin: "#0294DE",
    dimcode: "#F5A524",
    dirac: "#6366F1",
    "factory-droid": "#FF6B35",
    gemini: "#3186FF",
    "github-copilot-cli": "#C9C9C9",
    "gitlab-duo": "#FC6D26",
    "glm-acp-agent": "#3859FF",
    goose: "#00D2A8",
    "grok-build": "#C9C9C9",
    harn: "#94A3B8",
    junie: "#47E054",
    kilo: "#00A3FF",
    kimchi: "#F43F5E",
    kimi: "#1783FF",
    "kimi-code": "#1783FF",
    kiro: "#9046FF",
    "minimax-code": "#E7352C",
    "mistral-vibe": "#FA500F",
    "muse-code": "#8B5CF6",
    nova: "#22C55E",
    opencode: "#C9C9C9",
    "opencode-v2": "#C9C9C9",
    "pi-acp": "#64748B",
    poolside: "#4137FF",
    qoder: "#2ADB5C",
    "qwen-code": "#615CED",
    sigit: "#0EA5E9",
    stakpak: "#F97316",
    vtcode: "#14B8A6",
  };

  const markCache = new Map();

  function markFor(agent) {
    const plate = node("span", "acp-icon");
    plate.style.setProperty("--mark", BRAND[agent.id] || "#C9C9C9");
    const cached = markCache.get(agent.id);
    if (cached) {
      plate.append(cached.cloneNode(true));
      return plate;
    }
    const fallback = node("span", "acp-initial", (agent.name || "?").slice(0, 1));
    plate.append(fallback);
    fetch(`/api/acp/icon?id=${encodeURIComponent(agent.id)}`)
      .then((res) => (res.ok ? res.text() : ""))
      .then((svg) => {
        if (!svg || !svg.includes("<svg")) return;
        const holder = node("span", "acp-svg");
        holder.innerHTML = svg;
        const node0 = holder.firstElementChild;
        if (node0) {
          node0.removeAttribute("width");
          node0.removeAttribute("height");
          node0.setAttribute("focusable", "false");
        }
        markCache.set(agent.id, holder);
        plate.replaceChildren(holder.cloneNode(true));
      })
      .catch(() => {});
    return plate;
  }

  function badge(text) {
    const pill = node("span", "acp-badge", text);
    return pill;
  }

  function rowFor(agent) {
    const row = node("button", "acp-row");
    row.type = "button";
    row.dataset.id = agent.id;
    row.append(markFor(agent));

    const text = node("span", "acp-text");
    const head = node("span", "acp-title");
    head.append(node("span", "acp-name", agent.name));
    if (agent.needsAuth && !agent.authenticated) head.append(badge("Sign-in required"));
    if (agent.supported && !agent.installed) head.append(badge(agent.version ? `v${agent.version}` : "Catalog"));
    text.append(head);

    const meta = [agent.license, agent.runtime].filter(Boolean).join(" · ");
    text.append(node("span", "acp-desc", agent.description || meta));
    row.append(text);

    const action = node("button", `acp-btn${agent.installed ? "" : " is-primary"}`);
    action.type = "button";
    if (!agent.supported) {
      action.textContent = "No build";
      action.disabled = true;
    } else if (state.active && state.active.id === agent.id) {
      action.textContent = "Disconnect";
      action.className = "acp-btn is-ghost";
    } else if (!agent.installed) {
      action.textContent = "Install";
    } else if (agent.needsAuth && !agent.authenticated) {
      action.textContent = "Set up";
    } else {
      action.textContent = "Connect";
    }
    if (!agent.supported) row.disabled = true;

    action.addEventListener("click", (event) => {
      event.stopPropagation();
      if (state.active && state.active.id === agent.id) disconnect();
      else run(agent, action);
    });
    row.append(action);
    row.addEventListener("click", () => {
      if (state.active && state.active.id === agent.id) return;
      run(agent, action);
    });
    return row;
  }

  const ENGINE_MARK = "assets/excode/app-icon.png";

  /* The bundled engine is the one agent nothing has to install, sign into or
   * configure, so it leads the list like any other row. */
  function engineRow(agent) {
    const row = node("button", "acp-row is-engine");
    row.type = "button";
    row.dataset.id = agent.id;

    const plate = node("span", "acp-icon");
    const img = document.createElement("img");
    img.src = ENGINE_MARK;
    img.alt = "";
    img.className = "acp-mark mark-color";
    plate.append(img);
    row.append(plate);

    const text = node("span", "acp-text");
    const head = node("span", "acp-title");
    head.append(node("span", "acp-name", agent.name));
    if (!agent.installed) head.append(badge("not installed"));
    text.append(head);
    text.append(node("span", "acp-desc", agent.description || "Bundled engine · no setup"));
    row.append(text);

    const connected = state.active && state.active.id === agent.id;
    const action = node("button", `acp-btn${connected ? " is-ghost" : agent.installed ? "" : " is-primary"}`);
    action.type = "button";
    action.textContent = connected ? "Disconnect" : agent.installed ? "Connect" : "Locate";
    row.append(action);

    const run = async () => {
      if (connected) {
        disconnect();
        return;
      }
      if (!agent.installed) {
        toast("Exelyn engine not found on this device. Install Exelyn Userspace or set EXELYN_BIN.", true);
        return;
      }
      action.textContent = "Connecting…";
      action.disabled = true;
      await connectAgent({ ...agent, icon: ENGINE_MARK });
      paintRegistry(document.querySelector("#acp-list"));
      action.disabled = false;
    };
    action.addEventListener("click", (event) => {
      event.stopPropagation();
      run();
    });
    row.addEventListener("click", run);
    return row;
  }

  function paintRegistry(host) {
    if (!host) return;
    host.replaceChildren();
    const engine = state.agents.find((agent) => agent.bundled);
    if (engine) host.append(engineRow(engine));
    const supported = state.agents.filter((agent) => agent.supported && !agent.bundled);
    const unsupported = state.agents.filter((agent) => !agent.supported && !agent.bundled);
    supported.forEach((agent) => host.append(rowFor(agent)));
    if (unsupported.length) {
      host.append(node("div", "acp-note", `${unsupported.length} agents publish no build for this platform.`));
    }
  }

  async function loadRegistry(force) {
    const data = await get(API.registry + (force ? "?refresh=1" : ""));
    state.agents = data.agents || [];
    state.platform = data.platform;
    return state.agents;
  }

  /* ── engine models ─────────────────────────────────────────────────────── */

  const engine = { data: null };

  function bundledActive() {
    return Boolean(state.active && state.active.bundled);
  }

  async function loadEngine(force) {
    if (engine.data && !force) return engine.data;
    try {
      engine.data = await get("/api/engine");
    } catch (err) {
      engine.data = null;
    }
    return engine.data;
  }

  function engineModels(data) {
    return (data?.models || []).map((name) => ({ value: name, name }));
  }

  /* The bundled engine reports no model list over ACP, so its picker is filled
   * from the provider it is configured with. */
  async function syncEngineModels() {
    if (!bundledActive()) return;
    const data = await loadEngine(true);
    if (!data) return;
    state.models = engineModels(data);
    state.model = data.model || "";
    paintModelPicker();
  }

  function paintModelSource() {
    const strip = document.querySelector("#model-source");
    const row = document.querySelector("#model-providers");
    const keyRow = document.querySelector("#model-keyrow");
    if (!strip || !row || !keyRow) return;
    if (!bundledActive() || !engine.data) {
      strip.hidden = true;
      return;
    }
    const data = engine.data;
    strip.hidden = false;
    row.replaceChildren(...(data.providers || []).map((provider) => {
      const chip = node("button", "msrc-chip");
      chip.type = "button";
      chip.textContent = provider.name;
      chip.title = provider.detail || "";
      chip.classList.toggle("is-on", provider.id === data.provider);
      chip.addEventListener("click", () => chooseProvider(provider.id));
      return chip;
    }));
    const chosen = (data.providers || []).find((provider) => provider.id === data.provider);
    const needsKey = Boolean(chosen && chosen.needsKey && !data.hasKey);
    keyRow.hidden = !needsKey;
    const sub = document.querySelector("#model-sub");
    if (sub) {
      sub.textContent = needsKey
        ? `Paste a ${chosen.name} key, then pick a model.`
        : `Models served by ${chosen ? chosen.name : data.provider}.`;
    }
  }

  async function chooseProvider(id) {
    if (!engine.data || engine.data.provider === id) return;
    try {
      const data = await post("/api/engine", { provider: id, model: "" });
      engine.data = data;
      state.models = engineModels(data);
      state.model = data.model || "";
      paintModelPicker();
      window.Excode?.setModelOptions?.(engineModels(data).map((item) => ({ id: item.value, name: item.name })),
        `Models served by ${(data.providers || []).find((p) => p.id === data.provider)?.name || data.provider}.`);
      paintModelSource();
    } catch (err) {
      toast(err.message, true);
    }
  }

  function wireModelSource() {
    document.querySelector("#model-key")?.addEventListener("change", async (event) => {
      const key = event.target.value.trim();
      if (!key || !engine.data) return;
      try {
        engine.data = await post("/api/engine", {
          provider: engine.data.provider,
          model: engine.data.model,
          apiKey: key,
        });
        event.target.value = "";
        paintModelSource();
        toast("Key saved");
      } catch (err) {
        toast(err.message, true);
      }
    });
  }

  function refreshEngine() {
    return loadEngine(true).then((data) => {
      if (data && bundledActive()) return syncEngineModels();
      return null;
    });
  }

  /* ── setup gate ────────────────────────────────────────────────────────── */

  function setupEls() {
    return {
      sheet: document.querySelector("#sheet-agent-setup"),
      title: document.querySelector("#setup-title"),
      sub: document.querySelector("#setup-sub"),
      agent: document.querySelector("#setup-agent"),
      state: document.querySelector("#setup-state"),
      login: document.querySelector("#setup-login"),
      verify: document.querySelector("#setup-verify"),
      note: document.querySelector("#setup-note"),
    };
  }

  function setupState(text, tone) {
    const { state: host } = setupEls();
    if (!host) return;
    host.textContent = text;
    host.dataset.tone = tone || "idle";
  }

  function openSetup(agent) {
    const els = setupEls();
    if (!els.sheet) return;
    state.pendingSetup = agent;
    els.sheet.hidden = false;
    els.title.textContent = `Set up ${agent.name}`;
    els.sub.textContent = "This agent needs an account before it can run inside Excode.";
    els.agent.replaceChildren(markFor(agent), node("b", "", agent.name));
    els.login.textContent = `Login with ${agent.name}`;
    els.login.disabled = false;
    setupState("Waiting for you to start the sign-in.", "idle");
    els.note.textContent = "A browser window opens on the agent's own sign-in page. Excode detects the moment it completes.";
  }

  function closeSetup() {
    const { sheet } = setupEls();
    if (sheet) sheet.hidden = true;
  }

  async function startAuth(agent) {
    const els = setupEls();
    const method = (agent.authMethods || [])[0];
    if (!method) {
      setupState("This agent did not publish a sign-in method.", "bad");
      return;
    }
    els.login.disabled = true;
    setupState("Starting the sign-in flow…", "busy");
    const started = await post(API.auth, { methodId: method.id });
    if (started.error) {
      els.login.disabled = false;
      setupState(started.error, "bad");
      return;
    }
    await watchAuth(agent);
  }

  async function watchAuth(agent) {
    const els = setupEls();
    const deadline = Date.now() + 300000;
    let cursor = 0;
    let verified = false;
    while (Date.now() < deadline) {
      await new Promise((resolve) => setTimeout(resolve, 1500));
      let data;
      try {
        data = await get(`/api/acp/events?since=${cursor}`);
      } catch (err) {
        continue;
      }
      cursor = data.cursor || cursor;
      for (const event of data.events || []) {
        if (event.type !== "auth") continue;
        if (event.state === "link" && event.url) {
          window.open(event.url, "_blank", "noopener,noreferrer");
          setupState("Browser opened. Finish the sign-in there.", "busy");
        }
        if (event.state === "done") {
          setupState("Sign-in reported. Checking the agent…", "busy");
          verified = await verifyAgent(agent);
        }
        if (event.state === "error") setupState(event.message || "Sign-in failed.", "bad");
      }
      if (verified) {
        setupState("Signed in. Connecting…", "good");
        await connectAgent(agent);
        return;
      }
    }
    els.login.disabled = false;
    setupState("Still waiting for the sign-in signal.", "idle");
    els.note.textContent = "If the browser already finished, press Check again and Excode will test the agent directly.";
  }

  async function verifyAgent(agent) {
    setupState("Testing the agent with a short prompt…", "busy");
    const result = await post(API.verify, { id: agent.id });
    if (result.ok) {
      agent.authenticated = true;
      setupState("The agent answered. Sign-in confirmed.", "good");
      return true;
    }
    setupState(result.message || "The agent still rejects requests.", "bad");
    return false;
  }

  async function connectAgent(agent) {
    try {
      const session = await post(API.connect, { id: agent.id });
      if (session.error) throw new Error(session.error);
      agent.authenticated = true;
      adopt(agent, session);
      toast(`${agent.name} connected`);
    } catch (err) {
      toast(err.message, true);
      setupState(err.message, "bad");
    }
  }

  /* ── install and connect ───────────────────────────────────────────────── */

  async function run(agent, button) {
    const action = button || document.querySelector(`.acp-row[data-id="${agent.id}"] .acp-btn`);
    if (action) action.disabled = true;
    try {
      if (!agent.installed) {
        if (action) action.textContent = "Installing…";
        const result = await post(API.install, { id: agent.id });
        if (result.error) throw new Error(result.error);
        agent.installed = true;
        agent.installedVersion = result.version;
      }
      if (action) action.textContent = "Checking…";
      const prepared = await post(API.prepare, { id: agent.id });
      if (prepared.error) throw new Error(prepared.error);
      agent.authMethods = prepared.authMethods || [];
      agent.promptCapabilities = prepared.promptCapabilities || {};
      agent.needsAuth = agent.authMethods.length > 0;
      agent.authenticated = Boolean(prepared.authenticated);
      if (agent.needsAuth && !agent.authenticated) {
        paintRegistry(document.querySelector("#acp-list"));
        openSetup(agent);
        return;
      }
      if (action) action.textContent = "Connecting…";
      await connectAgent(agent);
    } catch (err) {
      toast(err.message, true);
    } finally {
      if (action) action.disabled = false;
      paintRegistry(document.querySelector("#acp-list"));
    }
  }

  function adopt(agent, session) {
    state.active = { id: agent.id, name: agent.name, icon: agent.icon || "", bundled: Boolean(agent.bundled) };
    localStorage.removeItem("excode-agent");
    localStorage.setItem("excode-agent-kind", "acp");
    const modelOption = (session.configOptions || []).find((option) => option.id === "model");
    state.models = (modelOption && modelOption.options) || [];
    state.model = (modelOption && modelOption.currentValue) || "";
    state.promptCaps = session.promptCapabilities || {};
    state.seq = 0;
    paintStatus();
    window.Excode?.paintAgentRow?.();
    window.Excode?.paintGreeting?.();
    paintModelPicker();
    paintRegistry(document.querySelector("#acp-list"));
    closeSheet();
    if (agent.bundled) syncEngineModels().then(() => window.Excode?.paintGreeting?.());
    announce(session);
    window.Excode?.paintAttachState?.();
    window.Excode?.paintComposerModel?.();
  }

  /* Bundled marks are full-colour artwork; catalog marks are monochrome SVG
   * that the sheet tints to white. */
  function isRaster(src) {
    return /\.(png|webp|jpe?g)(\?|$)/i.test(String(src || ""));
  }

  function announce(session) {
    const thread = document.querySelector("#thread");
    if (!thread) return;
    const wrap = node("div", "msg");
    const label = node("div", "msg-label");
    if (state.active.icon) {
      const logo = node("img", "msg-logo");
      logo.src = state.active.icon;
      logo.alt = "";
      if (isRaster(state.active.icon)) logo.classList.add("mark-color");
      label.append(logo);
    }
    label.append(document.createTextNode(state.active.name));
    wrap.append(label);
    const body = node("div", "msg-body", "");
    body.append(node("div", "acp-hello", state.models.length
      ? `Session ready · ${state.models.length} models available`
      : "Session ready"));
    if ((session.authMethods || []).length) {
      const auth = node("div", "acp-auth");
      auth.append(node("span", "acp-auth-label", "This agent supports sign-in:"));
      session.authMethods.forEach((method) => auth.append(node("code", "acp-auth-method", method.id)));
      body.append(auth);
    }
    wrap.append(body);
    thread.append(wrap);
    document.querySelector("#home")?.classList.add("has-thread");
    window.ExcodeScroll?.toBottom(true);
  }

  function paintStatus() {
    const host = document.querySelector("#acp-status");
    if (!host) return;
    host.replaceChildren();
    if (!state.active) {
      host.append(node("span", "acp-status-idle", "No agent connected"));
      return;
    }
    const dot = node("span", "acp-dot");
    host.append(dot, node("span", "acp-status-name", state.active.name));
    const disconnect = node("button", "acp-link", "Disconnect");
    disconnect.type = "button";
    disconnect.addEventListener("click", () => disconnect());
    host.append(disconnect);
  }

  /* The agent panel offers the same picker as the run sheet: one branded list,
   * opened on demand, instead of a native dropdown per surface. */
  function paintModelPicker() {
    const host = document.querySelector("#acp-models");
    if (!host) return;
    host.replaceChildren();
    if (!state.active || !state.models.length) {
      host.hidden = true;
      return;
    }
    host.hidden = false;
    host.append(node("div", "acp-model-label", "Model"));
    const current = state.models.find((option) => option.value === state.model);
    const button = node("button", "modelbtn");
    button.type = "button";
    const mark = node("span", "modelbtn-caret");
    mark.innerHTML = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><use href="#i-chevron-down"/></svg>';
    const text = node("span", "modelbtn-text");
    const name = current ? current.name : "Agent default";
    text.append(node("b", "", name));
    if (current && current.value !== name) text.append(node("small", "", current.value));
    button.append(text, mark);
    button.addEventListener("click", () => {
      window.Excode?.openModelSheet?.(models(), state.active?.bundled
        ? "Served by the engine provider on this device."
        : "Reported by the running agent.");
    });
    host.append(button);
    if (window.Excode?.paintRunSheet && !document.querySelector("#sheet-run")?.hidden) {
      window.Excode.paintRunSheet();
    }
    window.Excode?.paintComposerModel?.();
  }

  function models() {
    return state.models.map((option) => ({ id: option.value, name: option.name || option.value }));
  }

  async function setModel(id) {
    if (bundledActive()) {
      try {
        const key = document.querySelector("#model-key")?.value.trim() || "";
        const data = await post("/api/engine", {
          provider: engine.data?.provider,
          model: id,
          apiKey: key,
        });
        if (data.error) throw new Error(data.error);
        engine.data = data;
        state.models = engineModels(data);
        state.model = data.model || id;
        paintModelPicker();
        paintModelSource();
        window.Excode?.paintGreeting?.();
        window.Excode?.setModelOptions?.(engineModels(data).map((item) => ({ id: item.value, name: item.name })));
        return true;
      } catch (err) {
        toast(err.message, true);
        return false;
      }
    }
    const previous = state.model;
    state.model = id;
    const result = await post(API.model, { value: id });
    if (result.error) {
      state.model = previous;
      toast(result.error, true);
      return false;
    }
    paintModelPicker();
    window.Excode?.paintGreeting?.();
    return true;
  }

  async function disconnect() {
    await post(API.disconnect, {});
    state.active = null;
    state.models = [];
    state.model = "";
    localStorage.removeItem("excode-agent-kind");
    paintStatus();
    paintModelPicker();
    paintRegistry(document.querySelector("#acp-list"));
    window.Excode?.paintAgentRow?.();
    window.Excode?.paintGreeting?.();
    window.Excode?.paintAttachState?.();
  }

  function closeSheet() {
    const sheet = document.querySelector("#sheet-agent");
    if (sheet) sheet.hidden = true;
  }

  /* ── conversation ──────────────────────────────────────────────────────── */

  function send(text, attachments) {
    if (!state.active) {
      toast("Connect an agent first", true);
      return;
    }
    window.Excode?.recordEvent?.({ type: "user", text });
    if (state.busy) {
      toast("The agent is still working on the previous turn", true);
      return;
    }
    const add = window.Excode?.addMessage;
    const body = add ? add(state.active.name, "") : node("div", "msg-body");
    body.classList.add("is-streaming");

    const thoughtBox = node("details", "acp-thought");
    thoughtBox.hidden = true;
    const thoughtLabel = node("summary", "", "Thinking");
    thoughtBox.append(thoughtLabel);
    const thoughtText = node("div", "acp-thought-text");
    thoughtBox.append(thoughtText);
    body.append(thoughtBox);

    /* Everything the agent does lands here, in arrival order. */
    const flow = node("div", "turn-flow");
    body.append(flow);

    state.busy = true;
    paintSend();
    document.querySelector("#chat-tab")?.classList.add("is-running");
    document.querySelector("#chat-tab")?.classList.remove("has-unread");
    stream(text, {
      body, flow, thoughtBox, thoughtLabel, thoughtText, attachments,
      text: "", seg: null, group: null, plan: null, queued: false,
    })
      .catch((err) => {
        body.classList.add("is-notice");
        body.textContent = err.message;
      })
      .finally(() => {
        state.busy = false;
        paintSend();
        body.classList.remove("is-streaming");
      });
  }

  async function stream(text, ui) {
    ui.attachments = ui.attachments || [];
    const response = await fetch(API.prompt, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ text, since: state.seq, attachments: ui.attachments || [] }),
    });
    if (!response.ok || !response.body) throw new Error(`agent stream failed (${response.status})`);
    const reader = response.body.getReader();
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
        const payload = line.slice(5).trim();
        if (payload === "[DONE]") return;
        let event;
        try {
          event = JSON.parse(payload);
        } catch (err) {
          continue;
        }
        state.seq = Math.max(state.seq, event.seq || 0);
        apply(event, ui);
      }
    }
  }

  /* ── turn timeline ──────────────────────────────────────────────────────── */

  /* Narration, tool calls and questions arrive in a specific order, and the
   * reader must see that order: a closing summary belongs under the commands
   * that produced it, not above them. Each burst of text is its own block; a
   * run of tool calls shares one collapsible group. */
  function openSegment(ui) {
    const root = node("div", "turn-seg is-live");
    const body = node("div", "turn-seg-body");
    root.append(body);
    ui.flow.append(root);
    ui.seg = { root, body, text: "", dirty: false };
    ui.segs = ui.segs || [];
    ui.segs.push(ui.seg);
    ui.group = null;
    return ui.seg;
  }

  /* An event burst can open and close several segments before a frame runs, so
   * the flush renders every dirty block instead of only the newest one. */
  function flushSegments(ui) {
    (ui.segs || []).forEach((seg) => {
      if (!seg.dirty) return;
      seg.dirty = false;
      if (window.ExcodeThread) seg.body.replaceChildren(window.ExcodeThread.render(seg.text));
      else seg.body.textContent = seg.text;
    });
  }

  function queueSegment(ui) {
    if (ui.seg) ui.seg.dirty = true;
    if (ui.queued) return;
    ui.queued = true;
    requestAnimationFrame(() => {
      ui.queued = false;
      flushSegments(ui);
      window.ExcodeScroll?.toBottom(false);
    });
  }

  function closeSegment(ui) {
    if (!ui.seg) return;
    ui.seg.root.classList.remove("is-live");
    ui.seg.dirty = true;
    flushSegments(ui);
    ui.seg = null;
  }

  function ensureGroup(ui) {
    if (ui.group) return ui.group;
    const root = node("div", "act-group is-open");
    const head = node("button", "act-group-head");
    head.type = "button";
    const count = node("span", "act-group-count", "");
    head.append(count, node("span", "act-group-chevron", ""));
    const body = node("div", "act-group-body");
    head.addEventListener("click", () => root.classList.toggle("is-open"));
    root.append(head, body);
    ui.flow.append(root);
    ui.group = { root, head, count, body, rows: 0 };
    return ui.group;
  }

  function paintGroup(group, running) {
    const label = `${group.rows} ${group.rows === 1 ? "step" : "steps"}`;
    group.count.textContent = running ? `${label} · running` : label;
  }

  function finishGroups(ui) {
    ui.flow.querySelectorAll(".act-group").forEach((root) => {
      const rows = root.querySelectorAll(".act").length;
      const count = root.querySelector(".act-group-count");
      if (count) count.textContent = `${rows} ${rows === 1 ? "step" : "steps"}`;
      const detailed = Boolean(root.querySelector(".act-body"));
      root.classList.toggle("is-open", detailed || rows <= 3);
    });
  }

  function paintPlan(ui, event) {
    if (!window.ExcodeThread || !(event.entries || []).length) return;
    if (!ui.plan) {
      ui.plan = node("div", "turn-plan");
      ui.flow.append(ui.plan);
    }
    ui.plan.replaceChildren(window.ExcodeThread.plan(event.entries));
  }

  function apply(event, ui) {
    switch (event.type) {
      case "message":
        if (!ui.seg) openSegment(ui);
        ui.seg.text += event.text;
        ui.text += event.text;
        queueSegment(ui);
        break;
      case "thought":
        if (!ui.thoughtAt) ui.thoughtAt = Date.now();
        ui.thoughtBox.hidden = false;
        ui.thoughtText.textContent += event.text;
        break;
      case "tool":
        closeSegment(ui);
        paintTool(ui, event);
        if (event.title) window.Excode?.recordEvent?.({ type: "tool", title: event.title, kind: event.kind });
        break;
      case "plan":
        closeSegment(ui);
        paintPlan(ui, event);
        break;
      case "decision":
        closeSegment(ui);
        paintDecision(ui, event);
        window.Excode?.recordEvent?.({
          type: "decision",
          kind: (event.decision || {}).kind,
          title: (event.decision || {}).title,
        });
        window.Excode?.persistSession?.();
        break;
      case "applied":
        closeSegment(ui);
        ui.flow.append(node("div", "acp-applied", `Written · ${shortPath(event.path)}`));
        window.Excode?.refreshTree?.();
        break;
      case "rejected":
        break;
      case "granted":
        window.Excode?.refreshTree?.();
        break;
      case "usage":
        if (event.used && event.size) {
          ui.body.dataset.context = `${Math.round((event.used / event.size) * 100)}%`;
        }
        break;
      case "error":
        ui.body.classList.add("is-notice");
        ui.body.textContent = event.message;
        break;
      case "turn":
        closeSegment(ui);
        finishGroups(ui);
        ui.flow.querySelectorAll(".review.is-settled").forEach((card) => card.remove());
        if (ui.text) window.Excode?.recordEvent?.({ type: "assistant", text: ui.text });
        window.Excode?.persistSession?.();
        document.querySelector("#chat-tab")?.classList.remove("is-running");
        if (document.querySelector(".pane.is-active")?.dataset.pane !== "home") {
          document.querySelector("#chat-tab")?.classList.add("has-unread");
        }
        if (ui.thoughtAt) {
          const seconds = Math.max(1, Math.round((Date.now() - ui.thoughtAt) / 1000));
          ui.thoughtLabel.textContent = `Thought for ${seconds}s`;
        }
        if (event.state === "cancelled") ui.body.classList.remove("is-streaming");
        ui.thoughtBox.open = false;
        break;
      case "auth":
      case "prepared":
        break;
      default:
        break;
    }
    window.ExcodeScroll?.toBottom(false);
  }

  function paintSend() {
    const button = document.querySelector("#send");
    if (!button) return;
    button.classList.toggle("is-stop", state.busy);
    button.setAttribute("aria-label", state.busy ? "Stop" : "Send");
    const use = button.querySelector("use");
    if (use) use.setAttribute("href", state.busy ? "#i-x" : "#i-arrow-up");
  }

  async function cancel() {
    await post(API.cancel, {});
    toast("Turn stopped");
  }

  function shortPath(path) {
    const text = String(path || "");
    const parts = text.split("/").filter(Boolean);
    if (parts.length <= 2) return text;
    return "…/" + parts.slice(-2).join("/");
  }

  /* Tool content is where agents put the interesting part: the diff they wrote
   * or the output they got. Show it inside the row, expanded. */
  function toolEntry(entry) {
    if (!entry) return null;
    if (entry.type === "diff" && window.ExcodeThread) {
      return window.ExcodeThread.diffPair(entry.oldText, entry.newText, entry.path);
    }
    const inner = entry.content || entry;
    if (inner && inner.type === "text" && inner.text) {
      const text = String(inner.text).slice(0, 4000);
      const pre = node("pre", "act-pre code-pre");
      const lang = window.ExcodeThread?.guessLang?.(text) || "";
      if (window.ExcodeThread && lang) pre.append(window.ExcodeThread.highlight(text, lang));
      else pre.textContent = text;
      return pre;
    }
    return null;
  }

  function paintTool(ui, event) {
    let row = null;
    if (event.id) {
      row = [...ui.flow.querySelectorAll(".act")].find((item) => item.dataset.tool === event.id) || null;
    }
    if (!row) {
      const group = ensureGroup(ui);
      row = node("div", "act");
      row.dataset.tool = event.id || `t${Date.now().toString(36)}`;
      row.append(node("span", "act-dot"));
      row.append(node("span", "act-kind", event.kind || "tool"));
      row.append(node("span", "act-title", event.title || ""));
      group.body.append(row);
      group.rows += 1;
      paintGroup(group, true);
    }
    if (event.title) {
      const title = row.querySelector(".act-title");
      if (title) title.textContent = event.title;
    }
    const where = (event.locations || []).map((item) => shortPath(item.path)).join(" ");
    if (where) {
      let path = row.querySelector(".act-path");
      if (!path) {
        path = node("span", "act-path");
        row.append(path);
      }
      path.textContent = where;
    }
    if (event.status) row.dataset.status = event.status;

    if (Array.isArray(event.content) && event.content.length) {
      const blocks = event.content.map(toolEntry).filter(Boolean);
      row.querySelector(".act-body")?.remove();
      if (blocks.length) {
        const holder = node("div", "act-body");
        blocks.forEach((block) => holder.append(block));
        row.append(holder);
        row.classList.add("has-body");
        if (ui.group) ui.group.root.classList.add("is-open");
      }
    }
  }

  /* A decision is a question, not a document. It stays only while it is open,
   * then leaves the timeline; the tool row that follows is the record.
   * Approval mode decides which questions are asked at all. */
  const answered = new Set();

  function autoChoice(event, data) {
    if (!window.ExcodeApproval || !window.ExcodeApproval.allows(data.kind)) return null;
    if (event.mode === "write") return { choice: "accept", optionId: null };
    const options = data.options || [];
    const allow = options.find((item) => item.kind === "allow_once")
      || options.find((item) => item.kind === "allow_always");
    if (!allow) return null;
    return { choice: "select", optionId: allow.optionId };
  }

  function logAuto(ui, data, note) {
    if (!ui || !ui.flow) return;
    const title = data.title || "Action";
    const existing = [...ui.flow.querySelectorAll(".act:not(.is-auto)")]
      .find((row) => row.querySelector(".act-title")?.textContent === title);
    const row = existing || node("div", "act");
    row.classList.add("is-auto");
    if (!existing) {
      row.append(node("span", "act-dot"));
      row.append(node("span", "act-kind", String(data.kind || "tool").toLowerCase()));
      row.append(node("span", "act-title", title));
      const group = ensureGroup(ui);
      group.body.append(row);
      group.rows += 1;
      paintGroup(group, true);
    }
    if (!row.querySelector(".act-auto-note")) {
      row.append(node("span", "act-auto-note", note));
    }
  }

  function paintDecision(ui, event) {
    const data = event.decision || {};
    const id = data.id;
    if (id && answered.has(id)) return;

    const auto = id ? autoChoice(event, data) : null;
    if (auto) {
      answered.add(id);
      logAuto(ui, data, "auto");
      post(API.decision, { id, choice: auto.choice, optionId: auto.optionId })
        .then((result) => {
          if (result.error) toast(result.error, true);
        })
        .catch(() => toast("Could not reach the agent", true));
      return;
    }

    const card = node("div", "review");
    if (id) card.dataset.id = id;

    const where = (data.locations || []).map((item) => shortPath(item.path)).join(" ");
    const rawTitle = String(data.title || "Approval needed");
    const title = rawTitle.startsWith("/") && where ? where : rawTitle;

    const head = node("div", "review-head");
    head.append(node("span", "review-kind", String(data.kind || "edit").toUpperCase()));
    head.append(node("span", "review-title", title));
    card.append(head);

    if (where && where !== title) card.append(node("div", "review-path", where));
    if (data.diff) {
      const text = data.diff.slice(0, 4000);
      if (window.ExcodeThread && /^(---|\+\+\+|@@|\+|\s)/m.test(text)) {
        card.append(window.ExcodeThread.diff(text));
      } else {
        const pre = node("pre", "review-body");
        pre.textContent = text;
        card.append(pre);
      }
    }
    if (data.rawInput && data.rawInput.command) {
      const pre = node("pre", "review-body");
      pre.textContent = "$ " + String(data.rawInput.command).slice(0, 600);
      card.append(pre);
    }

    const actions = node("div", "review-actions");
    const settle = (label) => {
      answered.add(id);
      card.classList.add("is-settled");
      card.querySelector(".review-always")?.remove();
      actions.replaceChildren(node("span", "review-done", label));
      window.setTimeout(() => card.classList.add("is-leaving"), 320);
      window.setTimeout(() => card.remove(), 720);
    };
    const decide = async (choice, optionId, label) => {
      settle(label);
      const result = await post(API.decision, { id, choice, optionId });
      if (result.error) toast(result.error, true);
    };
    const button = (label, className, run) => {
      const item = node("button", `review-btn ${className}`, label);
      item.type = "button";
      item.addEventListener("click", run);
      return item;
    };

    if (event.mode === "write") {
      actions.append(
        button("Reject", "is-reject", () => decide("reject", null, "Rejected")),
        button("Approve", "is-approve", () => decide("accept", null, "Approved")),
      );
      card.append(actions);
    } else {
      const options = data.options || [];
      const once = options.find((item) => item.kind === "allow_once");
      const always = options.find((item) => item.kind === "allow_always");
      const never = options.find((item) => item.kind === "reject_once");
      if (never) actions.append(button("Reject", "is-reject", () => decide("select", never.optionId, "Rejected")));
      if (once) actions.append(button("Approve", "is-approve", () => decide("select", once.optionId, "Approved")));
      if (!once && !never) actions.append(button("Reject", "is-reject", () => decide("reject", null, "Rejected")));
      if (!once && always) actions.append(button("Approve", "is-approve", () => decide("select", always.optionId, "Approved")));
      card.append(actions);
      if (always) {
        card.append(button("Always allow this session", "review-always", () => decide("select", always.optionId, "Always allowed")));
      }
    }

    /* The agent can ask again while the first card is still open. Replacing by
     * id keeps one card per question instead of a stack of duplicates. */
    const existing = id ? ui.flow.querySelector(`.review[data-id="${id}"]`) : null;
    if (existing) existing.replaceWith(card);
    else ui.flow.append(card);
    window.ExcodeScroll?.toBottom(true);
  }

  function wireTabs() {
    const tabs = document.querySelector("#agent-tabs");
    if (!tabs) return;
    tabs.addEventListener("click", (event) => {
      const button = event.target.closest(".seg-btn");
      if (!button) return;
      const name = button.dataset.tab;
      tabs.querySelectorAll(".seg-btn").forEach((item) => {
        const on = item === button;
        item.classList.toggle("is-on", on);
        item.setAttribute("aria-selected", String(on));
      });
      document.querySelector("#pane-acp").hidden = name !== "acp";
      document.querySelector("#pane-providers").hidden = name !== "providers";
    });
  }

  function wireSetup() {
    const { login, verify, sheet } = setupEls();
    if (!sheet) return;
    sheet.querySelectorAll("[data-close]").forEach((item) => item.addEventListener("click", closeSetup));
    login?.addEventListener("click", () => {
      const agent = state.agents.find((item) => item.needsAuth && !item.authenticated) || state.pendingSetup;
      if (agent) startAuth(agent);
    });
    verify?.addEventListener("click", async () => {
      const agent = state.pendingSetup;
      if (!agent) return;
      if (await verifyAgent(agent)) await connectAgent(agent);
    });
  }

  async function boot() {
    const host = document.querySelector("#acp-list");
    if (!host) return;
    wireTabs();
    wireSetup();
    wireModelSource();
    paintStatus();
    try {
      await loadRegistry(false);
      const snapshot = await get(API.state);
      state.seq = snapshot.seq || 0;
      state.installed = snapshot.installed || {};
      if (snapshot.active) {
        const engine = (state.agents || []).find((item) => item.bundled && item.id === snapshot.agentId);
        localStorage.setItem("excode-agent-kind", "acp");
        state.active = {
          id: snapshot.agentId || snapshot.agent || "agent",
          name: snapshot.agent || "Agent",
          icon: engine ? ENGINE_MARK : "",
          bundled: Boolean(engine),
        };
        const modelOption = (snapshot.configOptions || []).find((option) => option.id === "model");
        state.models = (modelOption && modelOption.options) || [];
        state.model = (modelOption && modelOption.currentValue) || "";
        paintStatus();
        paintModelPicker();
        window.Excode?.paintGreeting?.();
        if (engine) syncEngineModels().then(() => window.Excode?.paintGreeting?.());
      }
      paintRegistry(host);
    } catch (err) {
      host.replaceChildren(node("div", "acp-note", `Registry unavailable: ${err.message}`));
    }
  }

  async function ensure() {
    if (state.active) return true;
    try {
      const snapshot = await get(API.state);
      state.seq = snapshot.seq || state.seq;
      if (snapshot.active) {
        const engine = (state.agents || []).find((item) => item.bundled && item.id === snapshot.agentId);
        state.active = {
          id: snapshot.agentId || "agent",
          name: snapshot.agent || "Agent",
          icon: engine ? ENGINE_MARK : "",
          bundled: Boolean(engine),
        };
        const modelOption = (snapshot.configOptions || []).find((option) => option.id === "model");
        state.models = (modelOption && modelOption.options) || [];
        state.model = (modelOption && modelOption.currentValue) || "";
        localStorage.setItem("excode-agent-kind", "acp");
        paintStatus();
        paintModelPicker();
        window.Excode?.paintAgentRow?.();
        window.Excode?.paintGreeting?.();
        return true;
      }
      const bundled = (state.agents || []).find((item) => item.bundled);
      if (!bundled) return false;
      const session = await post(API.connect, { id: bundled.id });
      if (session.error) return false;
      adopt(bundled, session);
      return true;
    } catch {
      return false;
    }
  }

  window.ExcodeAcp = {
    boot,
    ensure,
    capabilities: () => state.promptCaps,
    send,
    disconnect,
    models,
    icon: () => (state.active && state.active.icon) || "",
    model: () => state.model,
    engineModel: () => state.model || engine.data?.model || "",
    bundled: bundledActive,
    setModel,
    cancel,
    busy: () => state.busy,
    isActive: () => !!state.active,
    name: () => (state.active ? state.active.name : ""),
    refreshEngine,
    paintModelSource,
  };

  /* Ask answers through the engine provider, so its model is known before any
   * agent connects. */
  loadEngine().then(() => window.Excode?.paintComposerModel?.());

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
