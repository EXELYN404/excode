/* Conversation surface: markdown, code, diffs, plans and the local session log.
 *
 * Rendering is offline and allocation-light: one pass of markdown blocks, a
 * small tokenizer per language, and no innerHTML for model output. The session
 * log stores raw events so a thread can be rebuilt exactly after a reload.
 */
(function () {
  "use strict";

  const STORE_KEY = "excode-sessions";
  const MAX_SESSIONS = 20;
  const MAX_EVENTS = 600;

  /* ── tokens ────────────────────────────────────────────────────────────── */

  const LANGS = {
    lyn: {
      kw: /^(fn|let|mut|const|if|else|elif|for|in|while|loop|match|case|return|break|continue|import|from|as|export|module|struct|enum|trait|impl|use|pub|self|true|false|nil|and|or|not|try|catch|throw|spawn|await|yield)$/,
      type: /^(i8|i16|i32|i64|u8|u16|u32|u64|f32|f64|bool|str|char|byte|void|any|list|map|set|option|result|ptr|Task|Channel)$/,
      meta: /^(async|unsafe|inline|extern|comptime|static)$/,
    },
    js: {
      kw: /^(const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|new|class|extends|super|this|import|export|from|default|async|await|try|catch|finally|throw|typeof|instanceof|in|of|delete|void|yield|static|get|set)$/,
      type: /^(true|false|null|undefined|NaN|Infinity)$/,
      meta: /^(window|document|console|Math|JSON|Object|Array|Promise|Map|Set)$/,
    },
    json: { kw: /^(true|false|null)$/, type: /^-?\d+(\.\d+)?$/, meta: /^"[^"]*"(?=\s*:)/ },
    py: {
      kw: /^(def|class|return|if|elif|else|for|while|import|from|as|with|try|except|finally|raise|yield|lambda|pass|break|continue|global|nonlocal|assert|del|in|is|not|and|or|async|await)$/,
      type: /^(True|False|None|int|str|float|bool|list|dict|set|tuple|bytes)$/,
      meta: /^(self|cls|print|len|range|open|super)$/,
    },
    sh: {
      kw: /^(if|then|else|elif|fi|for|while|do|done|case|esac|function|return|export|local|source|set|unset|read|exit)$/,
      type: /^-{1,2}[a-zA-Z][\w-]*$/,
      meta: /^(\$\(|\$\{|\$[A-Za-z_])/,
    },
    sql: {
      kw: /^(select|from|where|group|order|by|having|limit|offset|join|left|right|inner|outer|full|on|as|and|or|not|null|insert|into|values|update|set|delete|create|table|index|drop|alter|add|column|distinct|case|when|then|else|end|union|all|primary|key|foreign|references|default|asc|desc|conflict|do|nothing|returning)$/i,
      type: /^(int|integer|bigint|text|varchar|char|boolean|bool|timestamp|date|numeric|serial|uuid|json|jsonb)$/i,
      meta: /^(count|sum|avg|min|max|coalesce|now|lower|upper)$/i,
    },
    yaml: {
      kw: /^(true|false|null|yes|no|on|off)$/i,
      meta: /^(&|\*|!)/,
    },
    toml: {
      kw: /^(true|false)$/,
      type: /^\d{4}-\d{2}-\d{2}/,
    },
  };

  const ALIASES = {
    lyn: "lyn", javascript: "js", js: "js", jsx: "js", ts: "js", typescript: "js", tsx: "js",
    json: "json", jsonc: "json", python: "py", py: "py", sh: "sh", bash: "sh", shell: "sh",
    zsh: "sh", console: "sh", html: "html", css: "css", diff: "diff", patch: "diff",
    sql: "sql", postgres: "sql", postgresql: "sql", sqlite: "sql", mysql: "sql",
    yaml: "yaml", yml: "yaml", toml: "toml", ini: "toml",
  };

  function tokenize(code, lang) {
    const out = [];
    const push = (text, cls) => {
      if (text) out.push({ text, cls });
    };
    if (!lang || lang === "text") {
      push(code, "");
      return out;
    }
    let i = 0;
    const nh = LANGS[lang];
    while (i < code.length) {
      const rest = code.slice(i);
      const ch = code[i];
      let m;

      if (lang === "json") {
        if ((m = /^"[^"\n]*"(?=\s*:)/.exec(rest))) { push(m[0], "t-key"); i += m[0].length; continue; }
        if ((m = /^"[^"\n]*"/.exec(rest))) { push(m[0], "t-str"); i += m[0].length; continue; }
        if ((m = /^-?\d+(\.\d+)?([eE][+-]?\d+)?/.exec(rest))) { push(m[0], "t-num"); i += m[0].length; continue; }
        if ((m = /^(true|false|null)/.exec(rest))) { push(m[0], "t-kw"); i += m[0].length; continue; }
        push(ch, "t-punc");
        i += 1;
        continue;
      }

      const hashStyle = /^(sh|py|yaml|toml|sql)$/.test(lang);
      const comment = /^\/\/[^\n]*/.exec(rest)
        || (hashStyle ? /^#[^\n]*/.exec(rest) : null)
        || (lang === "sql" ? /^--[^\n]*/.exec(rest) : null);
      if ((m = comment)) {
        push(m[0], "t-com");
        i += m[0].length;
        continue;
      }
      if ((m = /^\/\*[\s\S]*?\*\//.exec(rest))) { push(m[0], "t-com"); i += m[0].length; continue; }
      if (lang === "html" && (m = /^<!--[\s\S]*?-->/.exec(rest))) { push(m[0], "t-com"); i += m[0].length; continue; }
      if ((m = /^"(?:[^"\\\n]|\\.)*"?|^'(?:[^'\\\n]|\\.)*'?|^`(?:[^`\\]|\\.)*`?/.exec(rest))) {
        push(m[0], "t-str");
        i += m[0].length;
        continue;
      }
      if (lang === "yaml" && (m = /^[ \t]*[\w.\/-]+(?=\s*:)/.exec(rest))) { push(m[0], "t-key"); i += m[0].length; continue; }
      if ((m = /^\d[\w.]*(\.\d+)?/.exec(rest))) { push(m[0], "t-num"); i += m[0].length; continue; }
      if ((m = /^[A-Za-z_$][\w$]*/.exec(rest))) {
        const word = m[0];
        let cls = "";
        const atCommand = lang === "sh" && /(^|[\n;|&(])\s*$/.test(code.slice(0, i));
        if (nh && nh.kw && nh.kw.test(word)) cls = "t-kw";
        else if (nh && nh.type && nh.type.test(word)) cls = "t-type";
        else if (nh && nh.meta && nh.meta.test(word)) cls = "t-meta";
        else if (atCommand) cls = "t-fn";
        else if (code[i + word.length] === "(") cls = "t-fn";
        push(word, cls);
        i += word.length;
        continue;
      }
      if ((m = /^(=>|->|::|==|!=|<=|>=|&&|\|\||\+=|-=|\*=|\/=|\?\?|\?\.)/.exec(rest))) {
        push(m[0], "t-op");
        i += m[0].length;
        continue;
      }
      if ("{}()[];,:=".includes(ch)) { push(ch, "t-punc"); i += 1; continue; }
      push(ch, "");
      i += 1;
    }
    return out;
  }

  /* A fence without a language still deserves colour. These probes are ordered
   * from most to least specific so a Python file is never read as shell. */
  function guessLang(code) {
    const text = String(code || "");
    if (!text.trim()) return "";
    if (/^\s*\{\s*"/m.test(text) && /"\s*:/.test(text)) return "json";
    if (/<(!doctype|html|div|span|head|body|script|style)\b/i.test(text)) return "html";
    if (/^\s*(def|class)\s+\w+|^\s*(import|from)\s+[\w.]+(\s+import)?\s*$/m.test(text)) return "py";
    if (/\bfn\s+\w+\s*\(|\blet\s+mut\b|\bimport\s+\w+::|\bmatch\s+\w+\s*\{/.test(text)) return "lyn";
    if (/\b(const|let|var|function)\s+\w+|=>|\bconsole\./.test(text)) return "js";
    if (/^\s*(select|insert into|update|delete from|create table|alter table)\b/im.test(text)) return "sql";
    if (/^\s*[\w.-]+\s*:\s*\S/m.test(text) && !/[{};]/.test(text)) return "yaml";
    if (/^\s*(#!\/|\$\s)/m.test(text) || /\b(echo|chmod|mkdir|grep|sed|awk|cat|ls)\b/.test(text)) return "sh";
    if (/[.#]?[\w-]+\s*\{[^}]*;[^}]*\}/.test(text)) return "css";
    return "";
  }

  function highlight(code, rawLang) {
    const lang = ALIASES[(rawLang || "").toLowerCase()] || "";
    const frag = document.createDocumentFragment();
    if (lang === "diff") {
      code.split("\n").forEach((line) => {
        const cls = line.startsWith("+") ? "d-add" : line.startsWith("-") ? "d-del" : line.startsWith("@@") ? "d-hunk" : "d-ctx";
        const row = el("span", `d-line ${cls}`, line || " ");
        frag.append(row, document.createTextNode("\n"));
      });
      return frag;
    }
    tokenize(code, lang).forEach((token) => {
      if (!token.cls) frag.append(document.createTextNode(token.text));
      else frag.append(el("span", token.cls, token.text));
    });
    return frag;
  }

  /* ── primitives ────────────────────────────────────────────────────────── */

  function el(tag, cls, text) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  }

  function copyButton(code) {
    const button = el("button", "code-copy", "Copy");
    button.type = "button";
    button.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(code);
        button.textContent = "Copied";
        setTimeout(() => { button.textContent = "Copy"; }, 1400);
      } catch (err) {
        button.textContent = "Blocked";
        setTimeout(() => { button.textContent = "Copy"; }, 1400);
      }
    });
    return button;
  }

  /* ── fenced blocks ─────────────────────────────────────────────────────── */

  /* Models write fences in every shape: indented inside a list, with a file
   * path after the language, four backticks, tildes, or no language at all.
   * One scanner feeds both the renderer and the apply cards so the two can
   * never disagree about what counts as code. */
  const FENCE = /^(\s*)(`{3,}|~{3,})[ \t]*([^\n]*)$/;

  function parseInfo(info) {
    const parts = String(info || "").trim().split(/\s+/).filter(Boolean);
    let lang = "";
    let file = "";
    parts.forEach((part) => {
      if (!file && (part.includes("/") || part.includes(".") || part.includes("\\"))) file = part;
      else if (!lang) lang = part;
    });
    return { lang, file };
  }

  function scanFences(text) {
    const lines = String(text || "").split("\n");
    const found = [];
    let i = 0;
    while (i < lines.length) {
      const open = FENCE.exec(lines[i]);
      if (!open) { i += 1; continue; }
      const indent = open[1].length;
      const char = open[2][0];
      const length = open[2].length;
      const close = new RegExp(`^\\s*\\${char}{${length},}\\s*$`);
      const start = i;
      i += 1;
      const body = [];
      while (i < lines.length && !close.test(lines[i])) {
        let strip = 0;
        while (strip < indent && lines[i][strip] === " ") strip += 1;
        body.push(lines[i].slice(strip));
        i += 1;
      }
      const closed = i < lines.length;
      if (closed) i += 1;
      const meta = parseInfo(open[3]);
      found.push({ start, end: i, closed, lang: meta.lang, file: meta.file, code: body.join("\n") });
    }
    return found;
  }

  function blocks(text) {
    return scanFences(text).map((block) => ({ lang: block.lang, file: block.file, code: block.code }));
  }

  function codeBlock(code, lang, file) {
    const body = code.replace(/\n$/, "");
    const resolved = lang || guessLang(body);
    const wrap = el("div", "code-block");
    const head = el("div", "code-head");
    head.append(el("span", "code-lang", (resolved || "text").toLowerCase()));
    if (file) head.append(el("span", "code-path", file));
    head.append(copyButton(code));
    const pre = el("pre", "code-pre");
    const codeEl = el("code", "code-body");
    codeEl.append(highlight(body, resolved));
    pre.append(codeEl);
    wrap.append(head, pre);
    return wrap;
  }

  /* ── markdown ──────────────────────────────────────────────────────────── */

  function inline(text, host) {
    const pattern = /(`[^`]+`)|(\*\*[^*]+\*\*)|(\*[^*\n]+\*)|(\[[^\]]+\]\((https?:\/\/[^)\s]+)\))|(https?:\/\/[^\s<>)]+)/g;
    let last = 0;
    let m;
    while ((m = pattern.exec(text))) {
      if (m.index > last) host.append(document.createTextNode(text.slice(last, m.index)));
      const chunk = m[0];
      if (m[1]) host.append(el("code", "md-code", chunk.slice(1, -1)));
      else if (m[2]) host.append(el("strong", "", chunk.slice(2, -2)));
      else if (m[3]) host.append(el("em", "", chunk.slice(1, -1)));
      else if (m[4]) {
        const link = el("a", "md-link", m[4].slice(1, m[4].indexOf("]")));
        link.href = m[5];
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        host.append(link);
      } else if (m[6]) {
        const link = el("a", "md-link", chunk);
        link.href = chunk;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        host.append(link);
      }
      last = m.index + chunk.length;
    }
    if (last < text.length) host.append(document.createTextNode(text.slice(last)));
  }

  function renderMarkdown(text) {
    const frag = document.createDocumentFragment();
    const lines = text.split("\n");
    const fences = new Map();
    scanFences(text).forEach((block) => fences.set(block.start, block));
    let i = 0;
    while (i < lines.length) {
      const line = lines[i];

      const fence = fences.get(i);
      if (fence) {
        frag.append(codeBlock(fence.code, fence.lang, fence.file));
        i = fence.end;
        continue;
      }

      if (/^\s*$/.test(line)) { i += 1; continue; }

      const heading = /^(#{1,4})\s+(.*)$/.exec(line);
      if (heading) {
        const node = el(`h${Math.min(heading[1].length + 2, 6)}`, "md-h");
        inline(heading[2], node);
        frag.append(node);
        i += 1;
        continue;
      }

      if (/^>\s?/.test(line)) {
        const quote = el("blockquote", "md-quote");
        while (i < lines.length && /^>\s?/.test(lines[i]) && !fences.has(i)) {
          const p = el("p", "");
          inline(lines[i].replace(/^>\s?/, ""), p);
          quote.append(p);
          i += 1;
        }
        frag.append(quote);
        continue;
      }

      if (/^(\s*)([-*+]|\d+\.)\s+/.test(line)) {
        const ordered = /^\s*\d+\.\s+/.test(line);
        const list = el(ordered ? "ol" : "ul", "md-list");
        while (i < lines.length && /^(\s*)([-*+]|\d+\.)\s+/.test(lines[i]) && !fences.has(i)) {
          const item = el("li", "");
          inline(lines[i].replace(/^\s*([-*+]|\d+\.)\s+/, ""), item);
          list.append(item);
          i += 1;
        }
        frag.append(list);
        continue;
      }

      if (/^\|.*\|/.test(line) && i + 1 < lines.length && /^\|[\s:|-]+\|$/.test(lines[i + 1])) {
        const table = el("table", "md-table");
        const headRow = el("tr", "");
        line.split("|").slice(1, -1).forEach((cell) => {
          const th = el("th", "");
          inline(cell.trim(), th);
          headRow.append(th);
        });
        table.append(el("thead", "")).append(headRow);
        i += 2;
        const body = el("tbody", "");
        while (i < lines.length && /^\|.*\|/.test(lines[i])) {
          const row = el("tr", "");
          lines[i].split("|").slice(1, -1).forEach((cell) => {
            const td = el("td", "");
            inline(cell.trim(), td);
            row.append(td);
          });
          body.append(row);
          i += 1;
        }
        table.append(body);
        const scroller = el("div", "md-table-wrap");
        scroller.append(table);
        frag.append(scroller);
        continue;
      }

      if (/^\s*([-*_])\1{2,}\s*$/.test(line)) {
        frag.append(el("hr", "md-rule"));
        i += 1;
        continue;
      }

      const para = [line];
      i += 1;
      while (i < lines.length && !/^\s*$/.test(lines[i]) && !fences.has(i)
        && !/^(#{1,4})\s+/.test(lines[i]) && !/^>\s?/.test(lines[i])
        && !/^(\s*)([-*+]|\d+\.)\s+/.test(lines[i]) && !/^\|.*\|/.test(lines[i])) {
        para.push(lines[i]);
        i += 1;
      }
      const p = el("p", "md-p");
      inline(para.join("\n"), p);
      frag.append(p);
    }
    return frag;
  }

  /* ── diff ──────────────────────────────────────────────────────────────── */

  function diffView(patch) {
    const wrap = el("div", "diff-view");
    const lines = String(patch || "").split("\n");
    let added = 0;
    let removed = 0;
    const counts = el("div", "diff-counts");
    lines.forEach((line) => {
      if (line.startsWith("+++") || line.startsWith("---")) return;
      if (line.startsWith("+")) added += 1;
      if (line.startsWith("-")) removed += 1;
    });
    if (added) counts.append(el("span", "diff-add-n", `+${added}`));
    if (removed) counts.append(el("span", "diff-del-n", `-${removed}`));
    wrap.append(counts);
    const pre = el("pre", "diff-pre");
    lines.forEach((line) => {
      const cls = line.startsWith("@@") ? "d-hunk"
        : line.startsWith("+++") || line.startsWith("---") ? "d-file"
        : line.startsWith("+") ? "d-add"
        : line.startsWith("-") ? "d-del"
        : "d-ctx";
      pre.append(el("span", `d-line ${cls}`, line || " "));
    });
    wrap.append(pre);
    return wrap;
  }

  /* ACP sends edits as before/after text, not as a patch. Diff the two sides
   * on a line basis, capped so a large file cannot stall a frame. */
  function linePatch(oldText, newText, path) {
    const name = path || "file";
    const head = [`--- a/${name}`, `+++ b/${name}`];
    const a = String(oldText || "").split("\n");
    const b = String(newText || "").split("\n");
    if (a.length * b.length > 250000) {
      return head.concat(["@@"], b.map((line) => `+${line}`)).join("\n");
    }
    const width = b.length + 1;
    const dp = new Int32Array((a.length + 1) * width);
    for (let i = a.length - 1; i >= 0; i -= 1) {
      for (let j = b.length - 1; j >= 0; j -= 1) {
        dp[i * width + j] = a[i] === b[j]
          ? dp[(i + 1) * width + j + 1] + 1
          : Math.max(dp[(i + 1) * width + j], dp[i * width + j + 1]);
      }
    }
    const out = ["@@"];
    let i = 0;
    let j = 0;
    while (i < a.length && j < b.length) {
      if (a[i] === b[j]) {
        out.push(` ${a[i]}`);
        i += 1;
        j += 1;
      } else if (dp[(i + 1) * width + j] >= dp[i * width + j + 1]) {
        out.push(`-${a[i]}`);
        i += 1;
      } else {
        out.push(`+${b[j]}`);
        j += 1;
      }
    }
    while (i < a.length) { out.push(`-${a[i]}`); i += 1; }
    while (j < b.length) { out.push(`+${b[j]}`); j += 1; }
    return head.concat(out).join("\n");
  }

  function diffPair(oldText, newText, path) {
    return diffView(linePatch(oldText, newText, path));
  }

  /* ── plan ──────────────────────────────────────────────────────────────── */

  function planView(entries) {
    const list = Array.isArray(entries) ? entries : [];
    const card = el("div", "plan-card");
    const done = list.filter((entry) => entry.status === "completed").length;
    const head = el("div", "plan-head");
    head.append(el("span", "plan-title", "Plan"));
    head.append(el("span", "plan-count", `${done}/${list.length}`));
    const bar = el("div", "plan-bar");
    const fill = el("span", "plan-fill");
    fill.style.width = list.length ? `${Math.round((done / list.length) * 100)}%` : "0%";
    bar.append(fill);
    head.append(bar);
    card.append(head);
    const rows = el("ol", "plan-list");
    list.forEach((entry) => {
      const status = entry.status || "pending";
      const row = el("li", `plan-row is-${status}`);
      row.append(el("span", "plan-dot"));
      row.append(el("span", "plan-text", entry.content || entry.title || ""));
      if (status === "in_progress") row.append(el("span", "plan-tag", "now"));
      rows.append(row);
    });
    card.append(rows);
    return card;
  }

  /* ── session log ───────────────────────────────────────────────────────── */

  function readStore() {
    try {
      const value = JSON.parse(localStorage.getItem(STORE_KEY) || "[]");
      return Array.isArray(value) ? value : [];
    } catch (err) {
      return [];
    }
  }

  function writeStore(list) {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(list.slice(0, MAX_SESSIONS)));
    } catch (err) {
      /* storage full: the live thread still works */
    }
  }

  let current = null;

  function start(agent) {
    const project = window.ExcodeGit ? window.ExcodeGit.describe() : null;
    current = {
      id: `s${Date.now().toString(36)}`,
      agent: agent || "agent",
      title: "",
      at: Date.now(),
      events: [],
      project: project || null,
      brief: window.ExcodeGit ? window.ExcodeGit.brief() : "",
    };
    return current;
  }

  function ensure(agent) {
    if (!current) start(agent);
    return current;
  }

  function note(event) {
    const session = ensure();
    if (!session) return;
    session.events.push(event);
    if (session.events.length > MAX_EVENTS) session.events.splice(0, session.events.length - MAX_EVENTS);
    if (!session.title && event.type === "user" && event.text) {
      session.title = event.text.slice(0, 64);
    }
    current.at = Date.now();
  }

  function persist() {
    if (!current) return;
    const list = readStore().filter((item) => item.id !== current.id);
    list.unshift(JSON.parse(JSON.stringify(current)));
    writeStore(list);
  }

  function list() {
    return readStore();
  }

  function find(id) {
    return readStore().find((item) => item.id === id) || null;
  }

  function adopt(session) {
    current = JSON.parse(JSON.stringify(session));
    return current;
  }

  function active() {
    return current;
  }

  window.ExcodeThread = {
    render: renderMarkdown,
    blocks,
    highlight,
    codeBlock,
    diff: diffView,
    diffPair,
    plan: planView,
    start,
    ensure,
    note,
    persist,
    list,
    find,
    adopt,
    active,
    el,
    guessLang,
  };
})();
