/* Lyn language support for the preview: tokenizer, completion index, snippets.
   Token classes map 1:1 to the ExCode Dark syntax tokens in theme.json. */

const KEYWORDS = [
  "mod", "use", "pub", "fn", "let", "mut", "struct", "enum", "impl", "trait",
  "match", "loop", "defer", "return", "or", "and", "not", "if", "else", "for",
  "while", "break", "continue", "const", "static", "type", "as", "in", "where",
  "async", "await", "move", "ref", "self", "Self", "true", "false", "unsafe",
];

const TYPES = [
  "str", "bool", "char", "void", "i8", "i16", "i32", "i64", "u8", "u16", "u32",
  "u64", "usize", "isize", "f32", "f64", "Vec", "Option", "Result", "Region",
  "Handle", "Session", "Frame", "Params", "Reply", "Entry", "Path", "Buffer",
];

const BUILTINS = [
  "open", "write", "resize", "close", "listen", "accept", "serve", "endpoint",
  "list", "read", "index", "run", "install", "main", "dispatch", "info", "error",
];

const SNIPPETS = [
  {
    label: "fn",
    detail: "function",
    kind: "ƒ",
    body: "fn ${1:name}(${2:args}) -> ${3:i32} {\n    $0\n}",
  },
  {
    label: "pub fn",
    detail: "exported function",
    kind: "ƒ",
    body: "pub fn ${1:name}(${2:args}) -> ${3:Reply} {\n    $0\n}",
  },
  {
    label: "struct",
    detail: "struct",
    kind: "S",
    body: "pub struct ${1:Name} {\n    pub ${2:field}: ${3:str},\n    $0\n}",
  },
  {
    label: "impl",
    detail: "implementation",
    kind: "I",
    body: "impl ${1:Name} {\n    pub fn ${2:new}() -> Self {\n        $0\n    }\n}",
  },
  {
    label: "match",
    detail: "match arms",
    kind: "M",
    body: "match ${1:value} {\n    ${2:\"case\"} => ${3:result},\n    _ => ${4:fallback},\n}",
  },
  {
    label: "mod",
    detail: "module",
    kind: "m",
    body: "mod ${1:name}",
  },
  {
    label: "use",
    detail: "import",
    kind: "u",
    body: "use core::${1:log}",
  },
  {
    label: "loop",
    detail: "loop block",
    kind: "L",
    body: "loop {\n    $0\n}",
  },
  {
    label: "defer",
    detail: "deferred cleanup",
    kind: "D",
    body: "defer { ${1:resource}.close() }",
  },
];

const ESCAPES = { "&": "&amp;", "<": "&lt;", ">": "&gt;" };

function esc(text) {
  return text.replace(/[&<>]/g, (c) => ESCAPES[c]);
}

const IDENT = /[A-Za-z_][A-Za-z0-9_]*/y;
const NUMBER = /(?:0x[0-9a-fA-F_]+|\d[\d_]*(?:\.\d+)?)/y;
const OPERATOR = /->|=>|::|\?\||[+\-*/%=<>!&|^~?]+/y;

function span(cls, text) {
  return `<span class="tok-${cls}">${esc(text)}</span>`;
}

/* Scans `src` and returns highlighted HTML. Multi-line comments and strings
   stay inside a single token so the output keeps the source line count. */
function highlight(src) {
  let out = "";
  let i = 0;
  const n = src.length;

  while (i < n) {
    const ch = src[i];

    if (ch === "/" && src[i + 1] === "/") {
      let end = src.indexOf("\n", i);
      if (end < 0) end = n;
      out += span("comment", src.slice(i, end));
      i = end;
      continue;
    }

    if (ch === "/" && src[i + 1] === "*") {
      let end = src.indexOf("*/", i + 2);
      end = end < 0 ? n : end + 2;
      out += span("comment", src.slice(i, end));
      i = end;
      continue;
    }

    if (ch === '"') {
      let j = i + 1;
      while (j < n && src[j] !== '"') j += src[j] === "\\" ? 2 : 1;
      out += span("string", src.slice(i, Math.min(j + 1, n)));
      i = Math.min(j + 1, n);
      continue;
    }

    if (ch === "'" && src[i + 2] === "'") {
      out += span("string", src.slice(i, i + 3));
      i += 3;
      continue;
    }

    IDENT.lastIndex = i;
    const ident = IDENT.exec(src);
    if (ident) {
      const word = ident[0];
      let cls = "plain";
      if (KEYWORDS.includes(word)) cls = "keyword";
      else if (TYPES.includes(word)) cls = "type";
      else if (BUILTINS.includes(word)) cls = "function";
      else if (/^[A-Z][A-Z0-9_]*$/.test(word)) cls = "constant";
      else if (src[IDENT.lastIndex] === "(") cls = "function";
      out += cls === "plain" ? esc(word) : span(cls, word);
      i = IDENT.lastIndex;
      continue;
    }

    NUMBER.lastIndex = i;
    const num = NUMBER.exec(src);
    if (num) {
      out += span("number", num[0]);
      i = NUMBER.lastIndex;
      continue;
    }

    OPERATOR.lastIndex = i;
    const op = OPERATOR.exec(src);
    if (op) {
      out += span("operator", op[0]);
      i = OPERATOR.lastIndex;
      continue;
    }

    out += esc(ch);
    i += 1;
  }

  return out;
}

const INDEX = [
  ...SNIPPETS.map((s) => ({ label: s.label, detail: s.detail, kind: s.kind, body: s.body })),
  ...KEYWORDS.map((k) => ({ label: k, detail: "keyword", kind: "K" })),
  ...TYPES.map((t) => ({ label: t, detail: "type", kind: "T" })),
  ...BUILTINS.map((b) => ({ label: b, detail: "function", kind: "ƒ" })),
];

/* Returns up to `limit` entries whose label starts with `prefix`, snippets
   first because they carry the most value on a touch keyboard. */
function complete(prefix, limit = 6) {
  if (!prefix) return [];
  const lower = prefix.toLowerCase();
  const scored = [];
  for (const entry of INDEX) {
    const label = entry.label.toLowerCase();
    let rank = -1;
    if (label === lower) rank = 0;
    else if (label.startsWith(lower)) rank = 1;
    else if (label.includes(lower)) rank = 2;
    if (rank < 0) continue;
    scored.push({ entry, rank, weight: entry.body ? 0 : 1 });
  }
  scored.sort((a, b) => a.rank - b.rank || a.weight - b.weight || a.entry.label.length - b.entry.label.length);
  return scored.slice(0, limit).map((s) => s.entry);
}

window.Lyn = { highlight, complete, snippets: SNIPPETS, keywords: KEYWORDS };
