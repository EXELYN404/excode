/* On-device models: install, load and unload local weights without leaving Excode.
 * The runtime speaks the OpenAI chat API on loopback, so a loaded model is just
 * another provider to the engine. */
(() => {
  const API = {
    list: "/api/models",
    install: "/api/models/install",
    pause: "/api/models/pause",
    cancel: "/api/models/cancel",
    remove: "/api/models/remove",
    use: "/api/models/use",
    stop: "/api/models/stop",
  };

  const ACTIVE = new Set(["downloading", "verifying", "starting", "stopping"]);
  const state = { data: null, busy: false, quant: {}, open: new Set(), timer: 0 };

  const el = (tag, cls, text) => {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  };

  const mb = (bytes) => `${(Number(bytes || 0) / 1048576).toFixed(0)} MB`;

  async function post(path, body) {
    const res = await fetch(path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body || {}),
    });
    const data = await res.json().catch(() => ({ error: `http_${res.status}` }));
    if (!res.ok || data.error) throw new Error(data.error || `http_${res.status}`);
    return data;
  }

  function quantOf(model) {
    const picked = state.quant[model.id];
    if (picked && model.variants.some((item) => item.quant === picked)) return picked;
    const installed = model.variants.find((item) => item.state === "installed");
    return installed ? installed.quant : model.variants[0].quant;
  }

  function variantOf(model) {
    const quant = quantOf(model);
    return model.variants.find((item) => item.quant === quant) || model.variants[0];
  }

  function footNote(model, variant) {
    const runtime = state.data?.runtime || {};
    if (runtime.state === "ready" && runtime.key === `${model.id}:${variant.quant}`) {
      return `Loaded on port ${runtime.port}`;
    }
    if (variant.state === "installed") return "Installed · loads on demand";
    if (variant.state === "verifying") return "Checking the file byte for byte";
    if (variant.state === "downloading") return "Downloads in the background";
    if (variant.state === "paused") return "Paused · resume anytime";
    if (variant.state === "error") return "Install did not finish";
    return "Downloads once, then runs offline";
  }

  function button(label, cls, onClick) {
    const node = el("button", `loc-btn${cls ? ` ${cls}` : ""}`, label);
    node.type = "button";
    node.addEventListener("click", onClick);
    return node;
  }

  async function act(path, model) {
    if (state.busy) return;
    state.busy = true;
    try {
      const data = await post(path, { id: model.id, quant: quantOf(model) });
      state.data = data.status || data;
      render();
      if (path === API.use || path === API.stop) {
        await window.ExcodeAcp?.refreshEngine?.();
        window.Excode?.paintComposerModel?.();
      }
    } catch (err) {
      window.Excode?.toast?.(err.message || "model action failed");
    } finally {
      state.busy = false;
      schedule();
    }
  }

  function actions(model, variant) {
    const runtime = state.data?.runtime || {};
    const wrap = el("div", "loc-actions");

    if (variant.state === "verifying") {
      wrap.append(el("span", "loc-badge is-busy", "Verifying"));
      wrap.append(button("Cancel", "is-quiet", () => act(API.cancel, model)));
      return wrap;
    }

    if (variant.state === "downloading" || variant.state === "paused") {
      const paused = variant.state === "paused";
      const toggle = paused ? API.install : API.pause;
      wrap.append(button(paused ? "Resume" : "Pause", paused ? "is-primary" : "", () => act(toggle, model)));
      wrap.append(button("Cancel", "is-quiet", () => act(API.cancel, model)));
      return wrap;
    }

    if (variant.state === "installed") {
      const key = `${model.id}:${variant.quant}`;
      const loaded = runtime.key === key;
      if (loaded && runtime.state === "ready") {
        wrap.append(el("span", "loc-badge is-live", "In use"));
        wrap.append(button("Stop", "is-quiet", () => act(API.stop, model)));
      } else if (loaded) {
        wrap.append(el("span", "loc-badge is-busy", runtime.state === "error" ? "Failed" : "Loading"));
        wrap.append(button("Stop", "is-quiet", () => act(API.stop, model)));
      } else {
        wrap.append(button("Use", "is-primary", () => act(API.use, model)));
      }
    } else {
      const install = button("Install", "is-primary", () => act(API.install, model));
      if (!state.data?.runtimeAvailable) {
        install.disabled = true;
        install.title = "Runtime is missing from this build";
      }
      wrap.append(install);
    }

    const more = el("button", "loc-more", "\u22ef");
    more.type = "button";
    more.setAttribute("aria-label", "Model actions");
    more.setAttribute("aria-expanded", state.open.has(model.id) ? "true" : "false");
    more.addEventListener("click", () => {
      if (state.open.has(model.id)) state.open.delete(model.id);
      else state.open.add(model.id);
      render();
    });
    wrap.append(more);
    return wrap;
  }

  function progress(model, variant) {
    const wrap = el("div", "loc-progress");
    const track = el("div", "loc-track");
    const fill = el("div", "loc-fill");
    const total = Number(variant.size || 0);
    const done = Number(variant.bytes || 0);
    const ratio = total ? Math.min(1, done / total) : 0;
    fill.style.width = `${(ratio * 100).toFixed(1)}%`;
    if (variant.state === "downloading") fill.classList.add("is-live");
    if (variant.state === "verifying") fill.classList.add("is-indeterminate");
    track.append(fill);
    wrap.append(track);

    const stats = el("div", "loc-stats");
    if (variant.state === "verifying") {
      stats.append(el("span", "loc-stat is-strong", "Verifying checksum"));
    } else {
      stats.append(el("span", "loc-stat is-strong", `${Math.round(ratio * 100)}%`));
      stats.append(el("span", "loc-stat", `${mb(done)} of ${mb(total)}`));
      const rate = Number(variant.speed || 0);
      if (variant.state === "downloading" && rate > 0) {
        stats.append(el("span", "loc-stat", `${(rate / 1048576).toFixed(1)} MB/s`));
        const left = Math.max(0, total - done) / rate;
        if (left > 0.5) stats.append(el("span", "loc-stat", `${Math.ceil(left)}s left`));
      }
    }
    wrap.append(stats);
    return wrap;
  }

  function card(model) {
    const variant = variantOf(model);
    const box = el("div", "loc-card");
    box.dataset.model = model.id;

    const head = el("div", "loc-head");
    const mark = el("div", "loc-mark");
    mark.innerHTML =
      '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3 4 7.5v9L12 21l8-4.5v-9L12 3Z"/><path d="M12 12 4 7.5M12 12l8-4.5M12 12v9"/></svg>';
    head.append(mark);

    const text = el("div", "loc-text");
    const title = el("div", "loc-title");
    title.append(el("b", "", model.name), el("span", "loc-vendor", model.vendor));
    const meta = el("div", "loc-meta");
    meta.append(
      el("span", "loc-stat", model.params),
      el("span", "loc-stat", `${Math.round((state.data.context || 4096) / 1024)}k ctx`),
      el("span", "loc-stat", mb(variant.size)),
      el("span", "loc-stat", model.license),
    );
    text.append(title, meta);
    head.append(text);

    if (model.variants.length > 1) {
      const group = el("div", "loc-quants");
      group.setAttribute("role", "group");
      group.setAttribute("aria-label", "Quantisation");
      for (const option of model.variants) {
        const chip = el("button", "loc-option", option.quant);
        chip.type = "button";
        chip.setAttribute("aria-pressed", option.quant === variant.quant ? "true" : "false");
        if (option.state === "installed") chip.append(el("span", "loc-option-dot"));
        if (ACTIVE.has(option.state)) chip.disabled = true;
        chip.addEventListener("click", () => {
          state.quant[model.id] = option.quant;
          render();
        });
        group.append(chip);
      }
      head.append(group);
    } else {
      head.append(el("span", "loc-quant", variant.quant));
    }
    box.append(head);

    if (model.note) box.append(el("p", "loc-note", model.note));
    if (ACTIVE.has(variant.state) || variant.state === "paused") box.append(progress(model, variant));
    if (variant.state === "error" && variant.error) box.append(el("div", "loc-error", variant.error));

    const foot = el("div", "loc-foot");
    foot.append(el("span", "loc-status", footNote(model, variant)));
    foot.append(actions(model, variant));
    box.append(foot);

    if (variant.state === "installed") {
      const manage = el("div", "loc-manage");
      manage.hidden = !state.open.has(model.id);
      manage.append(button(`Remove · frees ${mb(variant.size)}`, "is-quiet is-danger", () => act(API.remove, model)));
      box.append(manage);
    }
    return box;
  }

  function render() {
    const host = document.querySelector("#model-local");
    if (!host || !state.data || !Array.isArray(state.data.models)) return;
    host.replaceChildren();

    const row = el("div", "loc-head-row");
    row.append(el("span", "loc-eyebrow", "ON THIS DEVICE"));
    row.append(el("span", "loc-used", `${mb(state.data.used)} on disk`));
    host.append(row);

    for (const model of state.data.models) host.append(card(model));

    const runtime = state.data.runtime || {};
    if (runtime.state === "ready" || ACTIVE.has(runtime.state)) {
      const note = el("div", `loc-runtime${runtime.state === "ready" ? "" : " is-busy"}`);
      note.append(el("span", "loc-dot"));
      note.append(
        el("span", "loc-status", runtime.state === "ready" ? `Local runtime on port ${runtime.port}` : "Starting the local runtime"),
      );
      host.append(note);
    }
  }

  function schedule() {
    clearTimeout(state.timer);
    const live = (state.data?.models || []).some((model) => model.variants.some((item) => ACTIVE.has(item.state)));
    const runtime = state.data?.runtime || {};
    if (live || ACTIVE.has(runtime.state)) state.timer = setTimeout(load, 500);
  }

  async function load() {
    try {
      const res = await fetch(API.list);
      state.data = await res.json();
      render();
      schedule();
      window.Excode?.paintComposerModel?.();
    } catch {
      /* Keep the last snapshot on screen; the next open retries. */
    }
  }

  function active() {
    const runtime = state.data?.runtime || {};
    if (runtime.state !== "ready" || !runtime.key) return null;
    const [id, quant] = String(runtime.key).split(":");
    return { id, quant: quant || "" };
  }

  window.ExcodeLocalModels = { load, refresh: load, render, active };

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", load);
  else load();
})();
