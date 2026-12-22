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
    connect: "/api/acp/connect",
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

  function rowFor(agent) {
    const row = node("button", "acp-row");
    row.type = "button";
    row.dataset.id = agent.id;

    if (agent.icon) {
      const plate = node("span", "acp-icon");
      const mark = node("img", "acp-mark");
      mark.src = agent.icon;
      mark.alt = "";
      mark.loading = "lazy";
      plate.append(mark);
      row.append(plate);
    } else {
      row.append(node("span", "acp-icon acp-icon-fallback", (agent.name || "?").slice(0, 1)));
    }

    const text = node("span", "acp-text");
    text.append(node("span", "acp-name", agent.name));
    const meta = [agent.license, agent.version, agent.runtime].filter(Boolean).join(" · ");
    text.append(node("span", "acp-desc", agent.description || meta));
    row.append(text);

    const action = node("span", "acp-action");
    if (!agent.supported) action.textContent = "No build";
    else if (state.active && state.active.id === agent.id) action.textContent = "Connected";
    else if (agent.installed) action.textContent = "Connect";
    else action.textContent = "Install";
    if (!agent.supported) row.disabled = true;
    row.append(action);

    row.addEventListener("click", () => run(agent));
    return row;
  }

  function paintRegistry(host) {
    host.replaceChildren();
    const supported = state.agents.filter((agent) => agent.supported);
    const unsupported = state.agents.filter((agent) => !agent.supported);
    supported.forEach((agent) => host.append(rowFor(agent)));
    if (unsupported.length) {
      const note = node("div", "acp-note", `${unsupported.length} agents publish no build for this platform.`);
      host.append(note);
    }
  }

  async function loadRegistry(force) {
    const data = await get(API.registry + (force ? "?refresh=1" : ""));
    state.agents = data.agents || [];
    state.platform = data.platform;
    return state.agents;
  }

  /* ── install and connect ───────────────────────────────────────────────── */

  async function run(agent) {
    const host = document.querySelector("#acp-list");
    const row = host && host.querySelector(`.acp-row[data-id="${agent.id}"]`);
    const action = row && row.querySelector(".acp-action");
    if (row) row.disabled = true;

    try {
      if (!agent.installed) {
        if (action) action.textContent = "Installing…";
        const result = await post(API.install, { id: agent.id });
        if (result.error) throw new Error(result.error);
        agent.installed = true;
        agent.installedVersion = result.version;
      }
      if (action) action.textContent = "Connecting…";
      const session = await post(API.connect, { id: agent.id });
      if (session.error) throw new Error(session.error);
      adopt(agent, session);
      toast(`${agent.name} connected`);
    } catch (err) {
      toast(err.message, true);
      if (action) action.textContent = agent.installed ? "Connect" : "Install";
    } finally {
      if (row) row.disabled = false;
    }
  }

  function adopt(agent, session) {
    state.active = { id: agent.id, name: agent.name, icon: agent.icon || "" };
    localStorage.removeItem("excode-agent");
    localStorage.setItem("excode-agent-kind", "acp");
    const modelOption = (session.configOptions || []).find((option) => option.id === "model");
    state.models = (modelOption && modelOption.options) || [];
    state.model = (modelOption && modelOption.currentValue) || "";
    state.seq = 0;
    paintStatus();
    window.Excode?.paintAgentRow?.();
    paintModelPicker();
    paintRegistry(document.querySelector("#acp-list"));
    closeSheet();
    announce(session);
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
      label.append(logo);
    }
    label.append(document.createTextNode(state.active.name));
    wrap.append(label);
    const body = node("div", "msg-body", "");
    body.append(node("div", "acp-hello", `Session ready · ${state.models.length} models available`));
    if ((session.authMethods || []).length) {
      const auth = node("div", "acp-auth");
      auth.append(node("span", "acp-auth-label", "This agent supports sign-in:"));
      session.authMethods.forEach((method) => auth.append(node("code", "acp-auth-method", method.id)));
      body.append(auth);
    }
    wrap.append(body);
    thread.append(wrap);
    thread.scrollTop = thread.scrollHeight;
    document.querySelector("#home")?.classList.add("has-thread");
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
    const select = node("select", "acp-select");
    state.models.forEach((option) => {
      const item = node("option", "", option.name || option.value);
      item.value = option.value;
      if (option.value === state.model) item.selected = true;
      select.append(item);
    });
    select.addEventListener("change", async () => {
      const previous = state.model;
      state.model = select.value;
      const result = await post(API.model, { value: select.value });
      if (result.error) {
        state.model = previous;
        select.value = previous;
        toast(result.error, true);
        return;
      }
      toast(`Model set to ${select.options[select.selectedIndex].textContent}`);
    });
    host.append(select);
  }

  function models() {
    return state.models.map((option) => ({ id: option.value, name: option.name || option.value }));
  }

  async function setModel(id) {
    const previous = state.model;
    state.model = id;
    const result = await post(API.model, { value: id });
    if (result.error) {
      state.model = previous;
      toast(result.error, true);
      return false;
    }
    paintModelPicker();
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
  }

  function closeSheet() {
    const sheet = document.querySelector("#sheet-agent");
    if (sheet) sheet.hidden = true;
  }

  /* ── conversation ──────────────────────────────────────────────────────── */

  function send(text) {
    if (!state.active) {
      toast("Connect an agent first", true);
      return;
    }
    if (state.busy) {
      toast("The agent is still working on the previous turn", true);
      return;
    }
    const add = window.Excode?.addMessage;
    const body = add ? add(state.active.name, "") : node("div", "msg-body");
    body.classList.add("is-streaming");

    const thoughtBox = node("details", "acp-thought");
    thoughtBox.hidden = true;
    thoughtBox.append(node("summary", "", "Thinking"));
    const thoughtText = node("div", "acp-thought-text");
    thoughtBox.append(thoughtText);
    body.append(thoughtBox);

    const answer = node("div", "acp-answer");
    body.append(answer);
    const tools = node("div", "acp-tools");
    body.append(tools);
    const decisions = node("div", "acp-decisions");
    body.append(decisions);

    state.busy = true;
    paintSend();
    stream(text, body, answer, thoughtBox, thoughtText, tools, decisions)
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

  async function stream(text, body, answer, thoughtBox, thoughtText, tools, decisions) {
    const response = await fetch(API.prompt, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ text, since: state.seq }),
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
        apply(event, { body, answer, thoughtBox, thoughtText, tools, decisions });
      }
    }
  }

  function apply(event, ui) {
    switch (event.type) {
      case "message":
        ui.answer.textContent += event.text;
        break;
      case "thought":
        ui.thoughtBox.hidden = false;
        ui.thoughtText.textContent += event.text;
        break;
      case "tool":
        paintTool(ui.tools, event);
        break;
      case "decision":
        paintDecision(ui.decisions, event);
        break;
      case "applied":
        ui.answer.insertAdjacentElement("afterend", node("div", "acp-applied", `Written · ${shortPath(event.path)}`));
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
        if (event.state === "cancelled") ui.body.classList.remove("is-streaming");
        ui.thoughtBox.hidden = true;
        break;
      default:
        break;
    }
    const thread = document.querySelector("#thread");
    if (thread) thread.scrollTop = thread.scrollHeight;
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
    const parts = String(path || "").split("/");
    return parts.slice(-2).join("/");
  }

  function paintTool(host, event) {
    let row = host.querySelector(`[data-tool="${event.id}"]`);
    if (!row) {
      row = node("div", "act");
      row.dataset.tool = event.id;
      row.append(node("span", "act-dot"));
      row.append(node("span", "act-kind", event.kind || "tool"));
      row.append(node("span", "act-title", event.title || ""));
      host.append(row);
    }
    if (event.title) row.querySelector(".act-title").textContent = event.title;
    const where = (event.locations || []).map((item) => shortPath(item.path)).join(" ");
    let path = row.querySelector(".act-path");
    if (where) {
      if (!path) {
        path = node("span", "act-path");
        row.append(path);
      }
      path.textContent = where;
    }
    if (event.status) row.dataset.status = event.status;
  }

  function paintDecision(host, event) {
    const data = event.decision || {};
    const card = node("div", "review");
    card.dataset.id = data.id;

    const where = (data.locations || []).map((item) => shortPath(item.path)).join(" ");
    const rawTitle = String(data.title || "Approval needed");
    const title = rawTitle.startsWith("/") && where ? where : rawTitle;

    const head = node("div", "review-head");
    head.append(node("span", "review-kind", String(data.kind || "edit").toUpperCase()));
    head.append(node("span", "review-title", title));
    card.append(head);

    if (where && where !== title) card.append(node("div", "review-path", where));
    if (data.diff) {
      const pre = node("pre", "review-body");
      pre.textContent = data.diff.slice(0, 4000);
      card.append(pre);
    }
    if (data.rawInput && data.rawInput.command) {
      const pre = node("pre", "review-body");
      pre.textContent = "$ " + String(data.rawInput.command).slice(0, 600);
      card.append(pre);
    }

    const actions = node("div", "review-actions");
    const decide = async (choice, optionId, label) => {
      card.classList.add("is-settled");
      card.querySelector(".review-always")?.remove();
      actions.replaceChildren(node("span", "review-done", label));
      const result = await post(API.decision, { id: data.id, choice, optionId });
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
      card.append(actions);
      if (always) {
        card.append(button("Always allow this session", "review-always", () => decide("select", always.optionId, "Always allowed")));
      }
    }
    host.append(card);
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
      document.querySelector("#pane-custom").hidden = name !== "custom";
    });
  }

  async function boot() {
    const host = document.querySelector("#acp-list");
    if (!host) return;
    wireTabs();
    paintStatus();
    try {
      const snapshot = await get(API.state);
      state.seq = snapshot.seq || 0;
      state.installed = snapshot.installed || {};
      if (snapshot.active) {
        state.active = { id: snapshot.agent, name: snapshot.agent };
        const modelOption = (snapshot.configOptions || []).find((option) => option.id === "model");
        state.models = (modelOption && modelOption.options) || [];
        state.model = (modelOption && modelOption.currentValue) || "";
        paintStatus();
        paintModelPicker();
      }
      await loadRegistry(false);
      paintRegistry(host);
    } catch (err) {
      host.replaceChildren(node("div", "acp-note", `Registry unavailable: ${err.message}`));
    }
  }

  window.ExcodeAcp = {
    boot,
    send,
    disconnect,
    models,
    icon: () => (state.active && state.active.icon) || "",
    model: () => state.model,
    setModel,
    cancel,
    busy: () => state.busy,
    isActive: () => !!state.active,
    name: () => (state.active ? state.active.name : ""),
  };

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
