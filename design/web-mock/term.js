/* Grid terminal for the shell pane.
 *
 * The PTY emits ANSI, so the pane keeps a cell grid instead of appending text:
 * carriage returns overwrite the current line, erase and cursor sequences move
 * across the grid, and SGR maps to spans. Rendering is incremental — a line is
 * rebuilt only when its cells changed — so a poll that appends one line touches
 * one node.
 */
(function () {
  "use strict";

  const BASE = [
    "#0b0b0b", "#e2566a", "#4ec97a", "#e3b341", "#5aa9e6", "#c084fc", "#3fc1c9", "#d7d7d7",
    "#6b6b6b", "#ff7b8a", "#7ee1a0", "#f6d365", "#84c1ff", "#d8b4fe", "#7ce7ec", "#ffffff",
  ];
  const CUBE = [0, 95, 135, 175, 215, 255];

  const PALETTE = (() => {
    const table = BASE.slice();
    for (let r = 0; r < 6; r += 1) {
      for (let g = 0; g < 6; g += 1) {
        for (let b = 0; b < 6; b += 1) table.push(`rgb(${CUBE[r]},${CUBE[g]},${CUBE[b]})`);
      }
    }
    for (let i = 0; i < 24; i += 1) {
      const level = 8 + i * 10;
      table.push(`rgb(${level},${level},${level})`);
    }
    return table;
  })();

  const ATTR = { bold: 1, dim: 2, italic: 4, underline: 8, inverse: 16, strike: 32 };

  const blank = (fg, bg) => ({ ch: " ", fg: fg || null, bg: bg || null, at: 0 });

  function newLine(cols) {
    const cells = new Array(cols);
    for (let i = 0; i < cols; i += 1) cells[i] = blank();
    return { cells, version: 0, el: null };
  }

  function measureChar(font) {
    const probe = document.createElement("span");
    probe.textContent = "M".repeat(40);
    probe.style.cssText = "position:absolute;visibility:hidden;white-space:pre;left:-9999px;top:0";
    if (font) probe.style.font = font;
    document.body.append(probe);
    const width = probe.getBoundingClientRect().width / 40;
    probe.remove();
    return width || 7;
  }

  function create(host, opts) {
    const options = Object.assign({ cols: 100, rows: 30, scrollback: 1200 }, opts);
    const grid = document.createElement("div");
    grid.className = "tgrid";
    host.append(grid);

    const s = {
      cols: options.cols,
      rows: options.rows,
      x: 0,
      y: 0,
      wrap: false,
      fg: null,
      bg: null,
      at: 0,
      top: 0,
      bottom: options.rows - 1,
      cursorVisible: true,
      saved: null,
      screen: [],
      scrollback: [],
      alt: null,
      pending: "",
      dirty: new Set(),
      frame: 0,
      following: true,
    };

    for (let i = 0; i < s.rows; i += 1) s.screen.push(newLine(s.cols));

    const elOf = (line) => {
      if (!line.el) {
        line.el = document.createElement("div");
        line.el.className = "tline";
      }
      return line.el;
    };

    const markDirty = (line) => {
      line.version += 1;
      s.dirty.add(line);
    };

    const lineAt = (row) => s.screen[Math.max(0, Math.min(s.screen.length - 1, row))];

    const rebuild = () => {
      const frag = document.createDocumentFragment();
      for (const line of s.scrollback) frag.append(elOf(line));
      for (const line of s.screen) frag.append(elOf(line));
      grid.replaceChildren(frag);
    };

    const pushScrollback = (line) => {
      s.scrollback.push(line);
      if (s.scrollback.length > options.scrollback) {
        const dropped = s.scrollback.shift();
        if (dropped.el) dropped.el.remove();
        dropped.el = null;
      }
    };

    /* Scrolling moves one node, not the grid: the line that leaves the screen
       keeps its element and its place, so a burst of output only paints the
       rows that actually changed. */
    const scrollUp = () => {
      if (s.top !== 0) {
        const out = s.screen.splice(s.top, 1)[0];
        if (out.el) out.el.remove();
        s.screen.splice(s.bottom, 0, newLine(s.cols));
        rebuild();
        for (const line of s.screen) markDirty(line);
        return;
      }
      if (s.alt) {
        const out = s.screen.shift();
        if (out.el) out.el.remove();
      } else {
        pushScrollback(s.screen.shift());
      }
      const fresh = newLine(s.cols);
      s.screen.push(fresh);
      grid.append(elOf(fresh));
      markDirty(fresh);
    };

    const scrollDown = () => {
      if (s.top !== 0) {
        const out = s.screen.splice(s.bottom, 1)[0];
        if (out.el) out.el.remove();
        s.screen.splice(s.top, 0, newLine(s.cols));
        rebuild();
        for (const line of s.screen) markDirty(line);
        return;
      }
      const out = s.screen.pop();
      if (out.el) out.el.remove();
      const fresh = newLine(s.cols);
      s.screen.unshift(fresh);
      grid.prepend(elOf(fresh));
      markDirty(fresh);
    };

    const newline = () => {
      s.wrap = false;
      if (s.y === s.bottom) scrollUp();
      else if (s.y < s.rows - 1) s.y += 1;
    };

    const put = (ch) => {
      if (s.wrap) {
        s.x = 0;
        newline();
      }
      const line = lineAt(s.y);
      const cell = line.cells[s.x];
      if (!cell) return;
      cell.ch = ch;
      cell.fg = s.fg;
      cell.bg = s.bg;
      cell.at = s.at;
      markDirty(line);
      if (s.x === s.cols - 1) s.wrap = true;
      else s.x += 1;
    };

    const eraseRange = (line, from, to, keepBg) => {
      const end = Math.min(to, line.cells.length - 1);
      for (let i = Math.max(0, from); i <= end; i += 1) {
        line.cells[i] = blank(null, keepBg ? s.bg : null);
      }
      markDirty(line);
    };

    const clearScreen = (mode) => {
      if (mode === 2 || mode === 3) {
        for (const line of s.screen) eraseRange(line, 0, s.cols - 1, false);
        if (mode === 3) {
          for (const line of s.scrollback) if (line.el) line.el.remove();
          s.scrollback = [];
        }
        return;
      }
      if (mode === 0) {
        eraseRange(lineAt(s.y), s.x, s.cols - 1, false);
        for (let row = s.y + 1; row < s.rows; row += 1) eraseRange(s.screen[row], 0, s.cols - 1, false);
        return;
      }
      for (let row = 0; row < s.y; row += 1) eraseRange(s.screen[row], 0, s.cols - 1, false);
      eraseRange(lineAt(s.y), 0, s.x, false);
    };

    const clearLine = (mode) => {
      const line = lineAt(s.y);
      if (mode === 1) eraseRange(line, 0, s.x, true);
      else if (mode === 2) eraseRange(line, 0, s.cols - 1, true);
      else eraseRange(line, s.x, s.cols - 1, true);
    };

    const moveTo = (row, col) => {
      s.y = Math.max(0, Math.min(s.rows - 1, row));
      s.x = Math.max(0, Math.min(s.cols - 1, col));
      s.wrap = false;
    };

    const sgr = (list) => {
      const params = list.length ? list : [0];
      for (let i = 0; i < params.length; i += 1) {
        const p = params[i];
        if (p === 0) {
          s.fg = null;
          s.bg = null;
          s.at = 0;
        } else if (p === 1) s.at |= ATTR.bold;
        else if (p === 2) s.at |= ATTR.dim;
        else if (p === 3) s.at |= ATTR.italic;
        else if (p === 4) s.at |= ATTR.underline;
        else if (p === 7) s.at |= ATTR.inverse;
        else if (p === 9) s.at |= ATTR.strike;
        else if (p === 22) s.at &= ~(ATTR.bold | ATTR.dim);
        else if (p === 23) s.at &= ~ATTR.italic;
        else if (p === 24) s.at &= ~ATTR.underline;
        else if (p === 27) s.at &= ~ATTR.inverse;
        else if (p === 29) s.at &= ~ATTR.strike;
        else if (p >= 30 && p <= 37) s.fg = PALETTE[p - 30];
        else if (p === 39) s.fg = null;
        else if (p >= 40 && p <= 47) s.bg = PALETTE[p - 40];
        else if (p === 49) s.bg = null;
        else if (p >= 90 && p <= 97) s.fg = PALETTE[p - 82];
        else if (p >= 100 && p <= 107) s.bg = PALETTE[p - 92];
        else if (p === 38 || p === 48) {
          const target = p === 38 ? "fg" : "bg";
          const kind = params[i + 1];
          if (kind === 5) {
            s[target] = PALETTE[params[i + 2]] || null;
            i += 2;
          } else if (kind === 2) {
            s[target] = `rgb(${params[i + 2] || 0},${params[i + 3] || 0},${params[i + 4] || 0})`;
            i += 4;
          }
        }
      }
    };

    const enterAlt = () => {
      if (s.alt) return;
      s.alt = { screen: s.screen, x: s.x, y: s.y };
      s.screen = [];
      for (let i = 0; i < s.rows; i += 1) s.screen.push(newLine(s.cols));
      rebuild();
      moveTo(0, 0);
    };

    const leaveAlt = () => {
      if (!s.alt) return;
      for (const line of s.screen) if (line.el) line.el.remove();
      s.screen = s.alt.screen;
      moveTo(s.alt.y, s.alt.x);
      s.alt = null;
      rebuild();
      for (const line of s.screen) markDirty(line);
    };

    const csi = (flag, body, final) => {
      const params = body
        .replace(/[:>]/g, ";")
        .split(";")
        .map((part) => (part === "" ? 0 : Number(part)))
        .filter((n) => !Number.isNaN(n));
      const n = params[0] || 1;

      switch (final) {
        case "A": moveTo(s.y - n, s.x); break;
        case "B": moveTo(s.y + n, s.x); break;
        case "C": moveTo(s.y, s.x + n); break;
        case "D": moveTo(s.y, s.x - n); break;
        case "E": moveTo(s.y + n, 0); break;
        case "F": moveTo(s.y - n, 0); break;
        case "G": moveTo(s.y, n - 1); break;
        case "H":
        case "f": moveTo((params[0] || 1) - 1, (params[1] || 1) - 1); break;
        case "d": moveTo(n - 1, s.x); break;
        case "J": clearScreen(params[0] || 0); break;
        case "K": clearLine(params[0] || 0); break;
        case "L": {
          for (let i = 0; i < n; i += 1) {
            const out = s.screen.splice(s.bottom, 1)[0];
            if (out && out.el) out.el.remove();
            s.screen.splice(s.y, 0, newLine(s.cols));
          }
          rebuild();
          for (const line of s.screen) markDirty(line);
          break;
        }
        case "M": {
          for (let i = 0; i < n; i += 1) {
            const out = s.screen.splice(s.y, 1)[0];
            if (out && out.el) out.el.remove();
            s.screen.splice(s.bottom, 0, newLine(s.cols));
          }
          rebuild();
          for (const line of s.screen) markDirty(line);
          break;
        }
        case "P": eraseRange(lineAt(s.y), s.x, s.x + n - 1, false); break;
        case "X": eraseRange(lineAt(s.y), s.x, s.x + n - 1, true); break;
        case "S": for (let i = 0; i < n; i += 1) scrollUp(); break;
        case "T": for (let i = 0; i < n; i += 1) scrollDown(); break;
        case "m": sgr(params); break;
        case "r": {
          s.top = Math.max(0, Math.min(s.rows - 1, (params[0] || 1) - 1));
          s.bottom = Math.max(s.top, Math.min(s.rows - 1, (params[1] || s.rows) - 1));
          moveTo(0, 0);
          break;
        }
        case "s": s.saved = { x: s.x, y: s.y }; break;
        case "u": if (s.saved) moveTo(s.saved.y, s.saved.x); break;
        case "h":
        case "l": {
          if (flag !== "?") break;
          const on = final === "h";
          for (const mode of params) {
            if (mode === 25) s.cursorVisible = on;
            else if (mode === 1049 || mode === 1047 || mode === 47) {
              if (on) enterAlt();
              else leaveAlt();
            }
          }
          break;
        }
        default:
          break;
      }
    };

    /* Escapes can split across polls, so an incomplete tail is kept. */
    const feed = (text) => {
      const input = s.pending + text;
      s.pending = "";
      let i = 0;
      while (i < input.length) {
        const ch = input[i];
        if (ch === "\x1b") {
          const next = input[i + 1];
          if (next === undefined) {
            s.pending = input.slice(i);
            break;
          }
          if (next === "[") {
            let j = i + 2;
            let flag = "";
            if (input[j] === "?" || input[j] === ">" || input[j] === "!") {
              flag = input[j];
              j += 1;
            }
            while (j < input.length && !/[@-~]/.test(input[j])) j += 1;
            if (j >= input.length) {
              s.pending = input.slice(i);
              break;
            }
            csi(flag, input.slice(i + 2 + flag.length, j), input[j]);
            i = j + 1;
            continue;
          }
          if (next === "]") {
            let j = i + 2;
            while (j < input.length && input[j] !== "\x07" && !(input[j] === "\x1b" && input[j + 1] === "\\")) j += 1;
            if (j >= input.length) {
              s.pending = input.slice(i);
              break;
            }
            i = input[j] === "\x07" ? j + 1 : j + 2;
            continue;
          }
          if (next === "(" || next === ")") {
            i += 3;
            continue;
          }
          if (next === "7") {
            s.saved = { x: s.x, y: s.y };
            i += 2;
            continue;
          }
          if (next === "8") {
            if (s.saved) moveTo(s.saved.y, s.saved.x);
            i += 2;
            continue;
          }
          i += 2;
          continue;
        }
        if (ch === "\r") {
          s.x = 0;
          s.wrap = false;
          i += 1;
          continue;
        }
        if (ch === "\n") {
          newline();
          i += 1;
          continue;
        }
        if (ch === "\b") {
          if (s.x > 0) s.x -= 1;
          s.wrap = false;
          i += 1;
          continue;
        }
        if (ch === "\t") {
          const stop = Math.min(s.cols - 1, (Math.floor(s.x / 8) + 1) * 8);
          while (s.x < stop) put(" ");
          s.x = Math.min(s.cols - 1, stop);
          i += 1;
          continue;
        }
        if (ch === "\x07" || ch === "\x00" || ch === "\x0e" || ch === "\x0f") {
          i += 1;
          continue;
        }
        const code = input.codePointAt(i);
        const glyph = String.fromCodePoint(code);
        put(glyph);
        i += glyph.length;
      }
    };

    const styleKey = (cell) => `${cell.fg || ""}|${cell.bg || ""}|${cell.at}`;

    const paintSpan = (span, cell) => {
      const fg = cell ? cell.fg : null;
      const bg = cell ? cell.bg : null;
      const at = cell ? cell.at : 0;
      if (at & ATTR.inverse) {
        span.style.background = fg || "currentColor";
        span.style.color = bg || "#0b0b0b";
      } else {
        if (fg) span.style.color = fg;
        if (bg) span.style.background = bg;
      }
      if (at & ATTR.bold) span.style.fontWeight = "600";
      if (at & ATTR.dim) span.style.opacity = ".72";
      if (at & ATTR.italic) span.style.fontStyle = "italic";
      if (at & ATTR.underline) span.style.textDecoration = "underline";
      if (at & ATTR.strike) span.style.textDecoration = "line-through";
    };

    const buildLine = (line, cursorCol) => {
      const el = elOf(line);
      const frag = document.createDocumentFragment();
      let run = "";
      let key = null;
      let sample = null;
      let end = line.cells.length;
      if (cursorCol < end) end = Math.max(end, 0);
      while (end > 0 && line.cells[end - 1].ch === " " && line.cells[end - 1].bg === null && end - 1 !== cursorCol) {
        end -= 1;
      }

      const flushRun = () => {
        if (!run) return;
        const span = document.createElement("span");
        span.textContent = run;
        paintSpan(span, sample);
        frag.append(span);
        run = "";
        sample = null;
      };

      for (let i = 0; i < end; i += 1) {
        const cell = line.cells[i];
        if (i === cursorCol) {
          flushRun();
          const caret = document.createElement("span");
          caret.className = "tcaret";
          caret.textContent = cell.ch === " " ? " " : cell.ch;
          frag.append(caret);
          key = null;
          continue;
        }
        const cellKey = styleKey(cell);
        if (cellKey !== key) {
          flushRun();
          key = cellKey;
          sample = cell;
        }
        run += cell.ch;
      }
      flushRun();

      /* A caret past the last cell still needs a node to sit on. */
      if (cursorCol >= line.cells.length) {
        const caret = document.createElement("span");
        caret.className = "tcaret";
        caret.textContent = " ";
        frag.append(caret);
      }

      el.replaceChildren(frag);
      line.version = 0;
    };

    let lastCursorRow = -1;

    const flush = () => {
      s.frame = 0;
      const following = s.following;
      const cursorRow = s.cursorVisible ? s.y : -1;
      if (cursorRow !== lastCursorRow) {
        const stale = s.screen[lastCursorRow];
        if (stale) markDirty(stale);
        lastCursorRow = cursorRow;
      }
      if (s.dirty.size) {
        const rows = new Map();
        for (let i = 0; i < s.screen.length; i += 1) rows.set(s.screen[i], i);
        for (const line of s.dirty) {
          const row = rows.has(line) ? rows.get(line) : -1;
          buildLine(line, row === cursorRow ? s.x : -1);
        }
        s.dirty.clear();
      }
      if (following && host.scrollTop !== host.scrollHeight) host.scrollTop = host.scrollHeight;
    };

    const schedule = () => {
      if (!s.frame) s.frame = requestAnimationFrame(flush);
    };

    host.addEventListener("scroll", () => {
      s.following = host.scrollHeight - host.scrollTop - host.clientHeight < 24;
    });

    const write = (text) => {
      feed(text);
      schedule();
    };

    const clear = () => {
      s.screen = [];
      s.scrollback = [];
      s.alt = null;
      s.pending = "";
      grid.replaceChildren();
      for (let i = 0; i < s.rows; i += 1) s.screen.push(newLine(s.cols));
      s.top = 0;
      s.bottom = s.rows - 1;
      moveTo(0, 0);
      rebuild();
      for (const line of s.screen) markDirty(line);
      schedule();
    };

    const resize = (cols, rows) => {
      const nextCols = Math.max(24, Math.floor(cols));
      const nextRows = Math.max(6, Math.floor(rows));
      if (nextCols === s.cols && nextRows === s.rows) return false;
      for (const line of s.screen) {
        while (line.cells.length < nextCols) line.cells.push(blank());
        if (line.cells.length > nextCols) line.cells.length = nextCols;
      }
      if (nextRows < s.rows) {
        /* Keep the cursor row on screen: drop the empty tail when the content
           sits at the top, scroll into history when it does not. */
        if (s.y < nextRows) {
          const tail = s.screen.splice(nextRows);
          for (const line of tail) if (line.el) line.el.remove();
        } else {
          const count = s.rows - nextRows;
          const head = s.screen.splice(0, count);
          for (const line of head) {
            if (line.el) line.el.remove();
            if (!s.alt) pushScrollback(line);
          }
          s.y -= count;
        }
      } else {
        while (s.screen.length < nextRows) s.screen.push(newLine(nextCols));
      }
      s.cols = nextCols;
      s.rows = nextRows;
      s.top = 0;
      s.bottom = nextRows - 1;
      s.x = Math.min(s.x, nextCols - 1);
      s.y = Math.min(s.y, nextRows - 1);
      rebuild();
      for (const line of s.screen) markDirty(line);
      schedule();
      return true;
    };

    rebuild();
    for (const line of s.screen) markDirty(line);
    flush();

    return { write, clear, resize, state: s, host };
  }

  window.ExcodeTerm = { create, measureChar };
})();
