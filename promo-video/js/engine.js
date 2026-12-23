/* EXCODE launch film — deterministic scene engine.
   Every visual state is a pure function of film time t (0..60s), so scrubbing,
   frame grabs and offline rendering all agree. */

(() => {
  'use strict';

  const DURATION = 60;
  const FPS = 60;
  const W = 3200;
  const H = 3600;
  const STAGE_W = 1080;
  const STAGE_H = 1440;

  const $ = (sel) => document.querySelector(sel);
  const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
  const lerp = (a, b, p) => a + (b - a) * p;
  const seg = (t, a, b) => clamp((t - a) / (b - a));
  const smooth = (p) => p * p * (3 - 2 * p);
  const easeOut = (p) => 1 - Math.pow(1 - p, 3);
  const easeIn = (p) => p * p * p;
  const easeInOut = (p) => (p < 0.5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2);

  /* ── catalogue data ──────────────────────────────────────────────── */

  const AGENT_SEED = [
    { name: 'Exelyn Agent', desc: 'built-in · zero setup', logo: 'assets/exelyn/exelyn-agent-mark.png', cover: true },
    { name: 'OpenCode', desc: 'local CLI · exelyn shell', logo: 'assets/providers/opencode.svg', plate: true },
    { name: 'Claude Code', desc: 'local CLI · exelyn shell', logo: 'assets/providers/claude-color.svg' },
    { name: 'Gemini CLI', desc: 'local CLI · exelyn shell', logo: 'assets/providers/gemini-color.svg' },
    { name: 'Custom CLI', desc: 'any binary on PATH', glyph: 'CLI' },
  ];

  const AGENT_TRANSPORTS = [
    ['CLI · ash', 'PTY · NDJSON'],
    ['CLI · mksh', 'PTY · NDJSON'],
    ['CLI · dash', 'PTY · NDJSON'],
    ['REST · SSE', 'OpenAI-compatible'],
    ['REST · JSON', 'OpenAI-compatible'],
    ['Socket · HTTP', '127.0.0.1'],
    ['Socket · UDS', 'unix domain'],
    ['ACP · stdio', 'JSON-RPC 2.0'],
    ['ACP · NDJSON', 'headless'],
    ['Local · PATH', 'any binary'],
  ];

  const TRANSPORT_ACCENT = {
    CLI: '#58c760',
    REST: '#62a6ff',
    Socket: '#14cbb7',
    ACP: '#b675f1',
    Local: '#f99902',
  };

  const AGENTS = AGENT_SEED.slice();
  for (let i = AGENTS.length; i < 46; i++) {
    const [name, desc] = AGENT_TRANSPORTS[(i - AGENT_SEED.length) % AGENT_TRANSPORTS.length];
    AGENTS.push({ name, desc, glyph: String(i + 1).padStart(2, '0') });
  }

  const PROVIDERS = [
    { label: 'Anthropic', icon: 'anthropic.svg', light: true },
    { label: 'OpenAI', icon: 'openai.svg', light: true },
    { label: 'NVIDIA', icon: 'nvidia-color.svg' },
    { label: 'Gemini', icon: 'gemini-color.svg' },
    { label: 'OpenRouter', icon: 'openrouter-color.svg' },
    { label: 'Mistral', icon: 'mistral-color.svg' },
    { label: 'DeepSeek', icon: 'deepseek-color.svg' },
    { label: 'Groq', icon: 'groq.svg', light: true },
    { label: 'Cohere', icon: 'cohere-color.svg' },
    { label: 'xAI', icon: 'xai.svg', light: true },
    { label: 'Ollama', icon: 'ollama.svg', light: true },
    { label: 'LM Studio', icon: 'lmstudio.svg', light: true },
    { label: 'vLLM', icon: 'vllm-color.svg' },
    { label: 'Custom Endpoint', glyph: '>_' },
  ];

  const CODE = [
    '<span class="tk-com">// OpenCode · bounded PTY bridge</span>',
    '<span class="tk-kw">use</span> core::ipc',
    '',
    '<span class="tk-kw">pub</span> <span class="tk-kw">struct</span> <span class="tk-fn">Bridge</span> {',
    '    <span class="tk-kw">pub</span> fd: pty::<span class="tk-ty">Fd</span>,',
    '    <span class="tk-kw">pub</span> frame: ipc::<span class="tk-ty">Frame</span>,',
    '}',
    '',
    '<span class="tk-kw">pub</span> <span class="tk-kw">fn</span> <span class="tk-fn">read_loop</span>(b: &amp;<span class="tk-ty">Bridge</span>) -&gt; <span class="tk-ty">i32</span> {',
    '    <span class="tk-kw">let</span> n = b.fd.<span class="tk-fn">read</span>(buf, <span class="tk-num">0</span>..<span class="tk-num">4096</span>)',
    '    <span class="tk-kw">if</span> n == <span class="tk-num">0</span> { <span class="tk-kw">return</span> <span class="tk-num">0</span> }',
    '    ipc::<span class="tk-fn">emit</span>(b.frame, buf.<span class="tk-fn">slice</span>(<span class="tk-num">0</span>, n))',
    '    <span class="tk-kw">return</span> <span class="tk-num">0</span>',
    '}',
  ];

  /* ── camera: critically damped spring toward keyed targets ───────── */

  const CAMERA_KEYS = [
    [0.0, 1160, 940, 0.9],
    [2.0, 1160, 930, 0.97],
    [5.0, 1170, 1010, 1.0],
    [6.4, 1290, 1170, 1.02],
    [8.0, 1470, 1520, 1.06],
    [9.0, 1600, 1600, 1.2],
    [10.4, 1600, 1700, 1.33],
    [11.8, 1600, 1948, 1.14],
    [13.3, 1600, 1890, 1.28],
    [14.6, 1600, 1720, 1.34],
    [18.5, 1600, 1760, 1.36],
    [19.6, 1600, 1815, 1.34],
    [21.1, 1600, 1900, 1.38],
    [24.0, 1600, 1904, 1.38],
    [25.3, 1600, 2060, 1.49],
    [26.4, 1600, 2245, 1.6],
    [28.0, 1600, 2150, 1.57],
    [30.0, 1600, 1945, 1.56],
    [34.0, 1600, 2030, 1.55],
    [36.4, 1600, 2060, 1.55],
    [38.0, 1600, 1980, 1.47],
    [39.4, 1760, 1860, 1.38],
    [41.0, 2010, 1430, 1.28],
    [43.4, 2165, 1205, 1.2],
    [46.0, 2165, 1120, 1.18],
    [47.6, 2165, 1180, 1.18],
    [50.4, 2140, 2410, 1.16],
    [52.0, 2060, 2360, 1.06],
    [53.0, 1880, 2080, 0.92],
    [54.0, 1750, 1930, 0.8],
    [55.0, 1740, 1880, 0.71],
    [56.4, 1690, 1840, 0.65],
    [60.0, 1690, 1840, 0.65],
  ];

  /* Keyframe times are arrival times, not targets to chase. A monotone
     cubic spline through them keeps the camera moving across a whole
     chapter instead of easing into every key and stalling, and the
     Fritsch–Carlson limiter keeps the path inside the keyed framing so a
     move never overshoots the composition it is heading for. */

  const CAM_SUB = 480;
  const CAM_OMEGA = 18;

  function buildTrack(values) {
    const ts = CAMERA_KEYS.map((k) => k[0]);
    const n = ts.length;
    const slope = [];
    for (let i = 0; i < n - 1; i++) slope.push((values[i + 1] - values[i]) / (ts[i + 1] - ts[i]));

    const m = new Array(n).fill(0);
    for (let i = 1; i < n - 1; i++) {
      m[i] = slope[i - 1] * slope[i] <= 0 ? 0 : (slope[i - 1] + slope[i]) / 2;
    }
    for (let i = 0; i < n - 1; i++) {
      if (slope[i] === 0) {
        m[i] = 0;
        m[i + 1] = 0;
        continue;
      }
      const a = m[i] / slope[i];
      const b = m[i + 1] / slope[i];
      const s = a * a + b * b;
      if (s > 9) {
        const k = 3 / Math.sqrt(s);
        m[i] = k * a * slope[i];
        m[i + 1] = k * b * slope[i];
      }
    }

    return (t) => {
      if (t <= ts[0]) return values[0];
      if (t >= ts[n - 1]) return values[n - 1];
      let i = 0;
      while (i < n - 2 && ts[i + 1] <= t) i++;
      const h = ts[i + 1] - ts[i];
      const u = (t - ts[i]) / h;
      const u2 = u * u;
      const u3 = u2 * u;
      return (2 * u3 - 3 * u2 + 1) * values[i] +
        (u3 - 2 * u2 + u) * h * m[i] +
        (-2 * u3 + 3 * u2) * values[i + 1] +
        (u3 - u2) * h * m[i + 1];
    };
  }

  const trackX = buildTrack(CAMERA_KEYS.map((k) => k[1]));
  const trackY = buildTrack(CAMERA_KEYS.map((k) => k[2]));
  const trackZ = buildTrack(CAMERA_KEYS.map((k) => Math.log(k[3])));

  const camera = (() => {
    const n = DURATION * CAM_SUB + 1;
    const cx = new Float32Array(n);
    const cy = new Float32Array(n);
    const cz = new Float32Array(n);
    const dt = 1 / CAM_SUB;
    const w = CAM_OMEGA;
    const k = w * w;
    const c = 2 * w;

    let x = trackX(0);
    let y = trackY(0);
    let z = trackZ(0);
    let vx = 0;
    let vy = 0;
    let vz = 0;

    for (let i = 0; i < n; i++) {
      const t = i / CAM_SUB;
      vx += (k * (trackX(t) - x) - c * vx) * dt;
      vy += (k * (trackY(t) - y) - c * vy) * dt;
      vz += (k * (trackZ(t) - z) - c * vz) * dt;
      x += vx * dt;
      y += vy * dt;
      z += vz * dt;
      cx[i] = x;
      cy[i] = y;
      cz[i] = z;
    }
    return { cx, cy, cz, n };
  })();

  function cameraAt(t) {
    const p = clamp(t * CAM_SUB, 0, camera.n - 1);
    const i = Math.floor(p);
    const f = p - i;
    const j = i + 1 < camera.n ? i + 1 : i;
    return {
      x: camera.cx[i] + (camera.cx[j] - camera.cx[i]) * f,
      y: camera.cy[i] + (camera.cy[j] - camera.cy[i]) * f,
      z: Math.exp(camera.cz[i] + (camera.cz[j] - camera.cz[i]) * f),
    };
  }

  /* ── dom ─────────────────────────────────────────────────────────── */

  const els = {};
  const particles = [];
  const reveal = { lines: [], chars: [], index: -1, caret: null, hiddenAll: false, caretCount: -1 };
  const cache = { typed: -1 };

  function buildAgents() {
    const grid = $('#agentGrid');
    const frag = document.createDocumentFragment();
    AGENTS.forEach((agent, i) => {
      const card = document.createElement('div');
      card.className = 'agent-card';
      card.dataset.index = String(i);
      if (i === 1) card.id = 'cardOpenCode';

      const logo = document.createElement('div');
      logo.className = 'agent-card__logo';
      if (agent.logo) {
        const wrap = document.createElement('span');
        if (agent.plate) wrap.className = 'plate';
        const img = document.createElement('img');
        img.src = agent.logo;
        img.alt = '';
        img.loading = 'eager';
        wrap.appendChild(img);
        logo.appendChild(wrap);
      } else {
        const glyph = document.createElement('span');
        glyph.className = 'glyph';
        glyph.textContent = agent.glyph;
        const accent = TRANSPORT_ACCENT[agent.name.split(' ')[0]] || '#8f8f8f';
        glyph.style.color = accent;
        glyph.style.borderColor = accent + '44';
        logo.appendChild(glyph);
      }

      const name = document.createElement('div');
      name.className = 'agent-card__name';
      name.textContent = agent.name;

      const desc = document.createElement('div');
      desc.className = 'agent-card__desc';
      desc.textContent = agent.desc;

      const pick = document.createElement('span');
      pick.className = 'agent-card__pick';
      pick.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3.4" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>';

      card.append(logo, name, desc, pick);
      frag.appendChild(card);
    });
    grid.appendChild(frag);
    els.agentGrid = grid;
    els.openCode = $('#cardOpenCode');
    els.agentClip = document.querySelector('.agents__clip');
  }

  function buildProviders() {
    const grid = $('#providerGrid');
    const frag = document.createDocumentFragment();
    const cards = [];
    PROVIDERS.forEach((provider, i) => {
      const card = document.createElement('div');
      card.className = 'provider-card';
      card.dataset.index = String(i);

      const plate = document.createElement('span');
      plate.className = 'provider-card__plate' + (provider.light ? ' is-light' : '');
      if (provider.icon) {
        const img = document.createElement('img');
        img.src = 'assets/providers/' + provider.icon;
        img.alt = '';
        img.loading = 'eager';
        plate.appendChild(img);
      } else {
        const glyph = document.createElement('span');
        glyph.className = 'glyph';
        glyph.style.cssText = 'font-family:var(--mono);font-size:10px;color:#9a9a9a';
        glyph.textContent = provider.glyph;
        plate.appendChild(glyph);
      }

      const name = document.createElement('span');
      name.className = 'provider-card__name';
      name.textContent = provider.label;

      const check = document.createElement('span');
      check.className = 'provider-card__check';
      check.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>';

      card.append(plate, name, check);
      cards.push(card);
      frag.appendChild(card);

      if (i === 4) {
        const detail = document.createElement('div');
        detail.className = 'provider-detail';
        detail.id = 'providerDetail';
        detail.innerHTML = '<div class="provider-detail__inner">' +
          '<div class="field"><div class="field__label"><span>API Key</span><span>OpenRouter</span></div>' +
          '<div class="field__box" id="keyBox"><span class="field__dots" id="keyDots"></span>' +
          '<span class="field__eye"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0"/><circle cx="12" cy="12" r="3"/></svg></span>' +
          '</div></div>' +
          '<div class="provider-detail__acts"><span class="connect-ok" id="connectOk"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>Connected</span>' +
          '<span class="btn-connect" id="btnConnect">Connect<svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12h14"/><path d="m12 5 7 7-7 7"/></svg></span></div>' +
          '</div>';
        frag.appendChild(detail);
      }
    });
    grid.appendChild(frag);

    els.providerGrid = grid;
    els.providerCards = cards;
    els.providerClip = document.querySelector('.providers__clip');
    els.providerDetail = $('#providerDetail');
    els.btnConnect = $('#btnConnect');
    els.connectOk = $('#connectOk');
    els.keyBox = $('#keyBox');
    els.keyDots = $('#keyDots');
    const dots = document.createDocumentFragment();
    for (let i = 0; i < 16; i++) dots.appendChild(document.createElement('i'));
    els.keyDots.appendChild(dots);
    els.detailDots = Array.from(els.keyDots.querySelectorAll('i'));
  }

  function buildCode() {
    const body = $('#codeBody');
    const frag = document.createDocumentFragment();
    const tmp = document.createElement('div');
    CODE.forEach((html, lineNo) => {
      const line = document.createElement('div');
      line.className = 'code__line';
      const ln = document.createElement('span');
      ln.className = 'code__ln';
      ln.textContent = String(lineNo + 1);
      const text = document.createElement('span');
      text.className = 'code__text';
      tmp.innerHTML = html || '';
      const chars = [];
      Array.from(tmp.childNodes).forEach((node) => {
        if (node.nodeType === 3) {
          for (const ch of node.textContent) chars.push({ ch, cls: 'tk-plain' });
        } else {
          const cls = node.className || 'tk-plain';
          for (const ch of node.textContent) chars.push({ ch, cls });
        }
      });
      chars.forEach((c) => {
        const span = document.createElement('span');
        span.className = 'ch ' + c.cls;
        span.textContent = c.ch;
        span.style.color = 'transparent';
        text.appendChild(span);
      });
      line.append(ln, text);
      frag.appendChild(line);
      reveal.lines.push({ el: line, text, chars, ln, first: 0, count: chars.length });
    });
    body.appendChild(frag);

    reveal.chars = [];
    reveal.lines.forEach((line, li) => {
      line.first = reveal.chars.length;
      line.el.style.display = 'none';
      line.chars.forEach((c, ci) => {
        reveal.chars.push({ ...c, span: line.text.children[ci], line: li });
      });
    });

    reveal.caret = document.createElement('span');
    reveal.caret.className = 'stream-caret';
    els.codeBody = body;
  }

  function buildParticles() {
    const layer = $('#pulses');
    const defs = [
      { path: $('#pOrigin'), color: '#7ff3e4', count: 4, start: 7.4, speed: 0.34, r: 2.6 },
      { path: $('#pLyn'), color: '#cbb0ff', count: 3, start: 39.8, speed: 0.42, r: 2.6 },
      { path: $('#pShell'), color: '#ffcf88', count: 3, start: 39.8, speed: 0.42, r: 2.6 },
    ];
    defs.forEach((def) => {
      const len = def.path.getTotalLength();
      for (let i = 0; i < def.count; i++) {
        const g = document.createElementNS('http://www.w3.org/2000/svg', 'g');
        const halo = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
        halo.setAttribute('r', String(def.r * 2.6));
        halo.setAttribute('fill', def.color);
        halo.setAttribute('opacity', '0.16');
        const core = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
        core.setAttribute('r', String(def.r));
        core.setAttribute('fill', def.color);
        g.append(halo, core);
        layer.appendChild(g);
        particles.push({
          g,
          path: def.path,
          len,
          color: def.color,
          start: def.start,
          speed: def.speed,
          phase: i / def.count,
        });
      }
    });
  }

  function init() {
    els.world = $('#world');
    els.stage = $('#stage');
    els.fade = $('#stageFade');
    els.hud = $('.stage__hud');
    els.hudChapter = $('#hudChapter');
    els.originTile = $('.origin__tile');
    els.shimmer = $('#shimmer');
    els.originMask = $('.origin__mask');
    els.originName = $('#originName');
    els.originSub = $('#originSub');
    els.originEyebrow = $('.origin__eyebrow');
    els.specBadge = $('#specBadge');
    els.screens = {
      welcome: document.querySelector('[data-screen="welcome"]'),
      agents: document.querySelector('[data-screen="agents"]'),
      providers: document.querySelector('[data-screen="providers"]'),
      chat: document.querySelector('[data-screen="chat"]'),
    };
    els.cards = Array.from(document.querySelectorAll('.wcard'));
    els.ctaStart = $('#ctaStart');
    els.ctaRipple = $('#ctaRipple');
    els.msgUser = $('#msgUser');
    els.steps = [$('#step0'), $('#step1'), $('#step2')];
    els.codeBlock = $('#codeBlock');
    els.diffCard = $('#diffCard');
    els.toolCard = $('#toolCard');
    els.chatActs = $('.chat__acts');
    els.chatEmpty = $('#chatEmpty');
    els.accept = $('#btnAccept');
    els.acceptLabel = $('#acceptLabel');
    els.acceptCheck = $('#acceptCheck');
    els.acceptRipple = $('#acceptRipple');
    els.tagline = $('#tagline');
    els.nodeLyn = $('#nodeLyn');
    els.nodeShell = $('#nodeShell');
    els.nodeDevice = $('#nodeDevice');
    els.termCmd = $('#termCmd');
    els.termCaret = $('#termCaret');
    els.termLines = [$('#termL1'), $('#termL2'), $('#termL3'), $('#termL4')];
    els.agentTick = $('#agentTick');
    els.pOrigin = $('#pOrigin');
    els.pOriginGlow = $('#pOriginGlow');
    els.pLyn = $('#pLyn');
    els.pLynGlow = $('#pLynGlow');
    els.pShell = $('#pShell');
    els.pShellGlow = $('#pShellGlow');
    els.dots = {
      origin: $('#dotOrigin'),
      device: $('#dotDevice'),
      lynStart: $('#dotLynStart'),
      lynEnd: $('#dotLynEnd'),
      shellStart: $('#dotShellStart'),
      shellEnd: $('#dotShellEnd'),
    };

    [els.pOrigin, els.pLyn, els.pShell].forEach((p) => p.setAttribute('pathLength', '1'));
    [els.pOriginGlow, els.pLynGlow, els.pShellGlow].forEach((p) => p.setAttribute('pathLength', '1'));

    buildAgents();
    buildProviders();
    buildCode();
    buildParticles();

    els.termCharSpans = Array.from({ length: 17 }, (_, i) =>
      '<span class="ch tk-plain">' + 'lyn build --release'[i] + '</span>'
    );
  }

  /* ── render steps ────────────────────────────────────────────────── */

  const CHAPTERS = [
    { at: 0, num: '01', name: 'Origin' },
    { at: 8, num: '02', name: 'Excode' },
    { at: 24, num: '03', name: 'Agent Run' },
    { at: 38, num: '04', name: 'Ecosystem' },
    { at: 52, num: '05', name: 'Architecture' },
  ];

  let lastTick = -1;
  let lastChapter = -1;
  let lastCaretLine = -1;

  function renderCamera(t) {
    const c = cameraAt(t);
    els.world.style.transform =
      'translate(' + STAGE_W / 2 + 'px,' + STAGE_H / 2 + 'px) scale(' + c.z.toFixed(5) +
      ') translate(' + (-c.x).toFixed(2) + 'px,' + (-c.y).toFixed(2) + 'px)';
  }

  function renderWorld(t) {
    const appear = easeOut(seg(t, 0, 1.9));
    els.world.style.opacity = String(0.04 + appear * 0.96);
    const hudIn = easeOut(seg(t, 2.2, 3.1));
    const hudMask = 1 - easeInOut(seg(t, 9.4, 10.1));
    els.hud.style.opacity = String(hudIn * hudMask * 0.82);
    els.fade.style.opacity = String(easeInOut(seg(t, 58.5, 60)));
  }

  function renderOrigin(t) {
    const logoIn = seg(t, 0.35, 1.9);
    els.originTile.style.transform = 'scale(' + (0.92 + 0.08 * easeOut(logoIn)).toFixed(4) + ')';
    els.originTile.style.opacity = String(clamp(logoIn * 1.4));
    els.originEyebrow.style.opacity = String(easeOut(seg(t, 3.1, 3.9)));

    const sweep = seg(t, 2.15, 2.95);
    els.shimmer.style.transform = 'translateX(' + lerp(-62, 168, easeInOut(sweep)).toFixed(2) + '%)';
    els.shimmer.style.opacity = sweep > 0 && sweep < 1 ? '1' : '0';

    const rev = easeOut(seg(t, 2.0, 3.0));
    els.originName.style.transform = 'translateY(' + ((1 - rev) * 104).toFixed(2) + '%)';
    els.originName.style.opacity = String(clamp(rev * 1.6));

    const sub = easeOut(seg(t, 2.85, 3.7));
    els.originSub.style.opacity = String(sub);
    els.originSub.style.letterSpacing = lerp(1.2, 4.6, sub).toFixed(2) + 'px';
  }

  function pathProgress(t, a, b) {
    return easeInOut(seg(t, a, b));
  }

  function renderCircuit(t) {
    const p1 = pathProgress(t, 5.0, 7.7);
    const p2 = pathProgress(t, 38.0, 40.0);
    setDash(els.pOrigin, els.pOriginGlow, p1);
    setDash(els.pLyn, els.pLynGlow, p2);
    setDash(els.pShell, els.pShellGlow, p2);

    dot(els.dots.origin, t >= 5.0 ? 1 : 0);
    dot(els.dots.device, p1 >= 0.985 ? 1 : 0);
    dot(els.dots.lynStart, p2 >= 0.985 ? 1 : 0);
    dot(els.dots.lynEnd, p2 >= 0.985 ? 1 : 0);
    dot(els.dots.shellStart, p2 >= 0.985 ? 1 : 0);
    dot(els.dots.shellEnd, p2 >= 0.985 ? 1 : 0);

    particles.forEach((p) => {
      const local = (t - p.start);
      if (local < 0) {
        p.g.style.opacity = '0';
        return;
      }
      const u = ((local * p.speed + p.phase) % 1 + 1) % 1;
      const pt = p.path.getPointAtLength(u * p.len);
      p.g.setAttribute('transform', 'translate(' + pt.x.toFixed(2) + ',' + pt.y.toFixed(2) + ')');
      const edge = Math.min(1, u / 0.08, (1 - u) / 0.08);
      p.g.style.opacity = String(clamp(edge) * 0.95);
    });
  }

  function setDash(path, glow, progress) {
    const offset = String(1 - progress);
    path.style.strokeDasharray = '1 1';
    path.style.strokeDashoffset = offset;
    glow.style.strokeDasharray = '1 1';
    glow.style.strokeDashoffset = offset;
  }

  function dot(el, show) {
    el.style.transform = 'scale(' + (show ? 1 : 0) + ')';
    el.style.opacity = show ? '1' : '0';
  }

  function renderScreens(t) {
    const s = els.screens;

    // welcome 0 – 13.35
    const welcomeOut = easeInOut(seg(t, 13.0, 13.35));
    s.welcome.style.transform = 'translateX(' + (-welcomeOut * 100).toFixed(2) + '%)';
    s.welcome.style.opacity = String(1 - welcomeOut);
    s.welcome.style.zIndex = '1';

    // agents 13.0 – 19.35
    const agentsIn = easeOut(seg(t, 13.02, 13.4));
    const agentsOut = easeInOut(seg(t, 19.0, 19.35));
    s.agents.style.transform = 'translateX(' + ((1 - agentsIn) * 100 - agentsOut * 100).toFixed(2) + '%)';
    s.agents.style.opacity = String(agentsIn * (1 - agentsOut));
    s.agents.style.zIndex = '2';

    // providers 19.0 – 24.35
    const provIn = easeOut(seg(t, 19.02, 19.4));
    const provOut = easeInOut(seg(t, 24.0, 24.35));
    s.providers.style.transform = 'translateX(' + ((1 - provIn) * 100 - provOut * 100).toFixed(2) + '%)';
    s.providers.style.opacity = String(provIn * (1 - provOut));
    s.providers.style.zIndex = '3';

    // chat 24.0 – end
    const chatIn = easeOut(seg(t, 24.02, 24.42));
    s.chat.style.transform = 'translateX(' + ((1 - chatIn) * 100).toFixed(2) + '%)';
    s.chat.style.opacity = String(chatIn);
    s.chat.style.zIndex = '4';

    // spec badge
    const badge = easeOut(seg(t, 8.5, 9.4)) * (1 - easeInOut(seg(t, 13.6, 14.4)));
    els.specBadge.style.opacity = String(badge);
    els.specBadge.style.transform = 'translateX(-50%) translateY(' + ((1 - badge) * -10).toFixed(2) + 'px)';

    // welcome cards stagger
    els.cards.forEach((card, i) => {
      const start = 9.0 + i * 0.12;
      const p = easeOut(seg(t, start, start + 0.55));
      card.style.opacity = String(p);
      card.style.transform = 'translateY(' + ((1 - p) * 30).toFixed(2) + 'px) scale(' + (0.955 + p * 0.045).toFixed(4) + ')';
    });

    // CTA press + ripple
    const press = seg(t, 12.45, 12.7);
    const pressScale = 1 - 0.035 * Math.sin(press * Math.PI);
    els.ctaStart.style.transform = 'scale(' + pressScale.toFixed(4) + ')';
    const rip = seg(t, 12.5, 12.95);
    els.ctaRipple.style.left = '50%';
    els.ctaRipple.style.top = '50%';
    els.ctaRipple.style.width = '180px';
    els.ctaRipple.style.height = '180px';
    els.ctaRipple.style.transform = 'translate(-50%,-50%) scale(' + (rip * 2.1).toFixed(3) + ')';
    els.ctaRipple.style.opacity = String(rip > 0 && rip < 1 ? (1 - rip) * 0.55 : 0);

    // agent grid scroll
    if (t > 13.4 && t < 19.5) {
    const scrollP = easeInOut(seg(t, 14.2, 17.75));
    const backP = easeOut(seg(t, 17.9, 18.35));
    const maxScroll = 1460;
    const y = -maxScroll * scrollP * (1 - backP);
    els.agentGrid.style.transform = 'translateY(' + y.toFixed(2) + 'px)';
    const speed = Math.abs(scrollP - easeInOut(seg(t - 0.06, 14.2, 17.75))) * maxScroll / 0.06;
    els.agentGrid.style.filter = 'blur(' + Math.min(1.5, speed / 280).toFixed(2) + 'px)';

    const tick = 1 + Math.round(45 * scrollP);
    if (tick !== lastTick) {
      lastTick = tick;
      els.agentTick.textContent = String(tick).padStart(2, '0');
    }

    const pick = easeOut(seg(t, 18.45, 18.75));
    if (els.openCode) {
      els.openCode.classList.toggle('is-selected', t >= 18.45);
      const pickEl = els.openCode.querySelector('.agent-card__pick');
      if (pickEl) pickEl.style.transform = 'scale(' + pick.toFixed(3) + ')';
    }
    }

    // providers scroll + accordion
    if (t > 19.4 && t < 24.6) {
    const pScroll = easeInOut(seg(t, 19.5, 20.65));
    const pBack = easeOut(seg(t, 20.65, 21.2));
    els.providerGrid.style.transform = 'translateY(' + (-46 * pScroll * (1 - pBack)).toFixed(2) + 'px)';

    const open = t >= 21.3;
    if (els.providerCards[4]) {
      els.providerCards[4].classList.toggle('is-open', open);
      els.providerCards[4].querySelector('.provider-card__check').style.opacity = open ? '1' : '0';
    }
    const expand = easeInOut(seg(t, 21.3, 21.85));
    els.providerDetail.style.height = (expand * 108).toFixed(2) + 'px';
    els.providerDetail.style.opacity = String(seg(t, 21.35, 21.8));

    const dotsN = Math.round(clamp((t - 22.0) / 1.05) * 16);
    els.detailDots.forEach((d, i) => {
      const on = i < dotsN;
      d.style.opacity = on ? '1' : '0';
      const pop = on ? clamp((t - 22.0 - i * 0.065) * 6) : 0;
      d.style.transform = 'scale(' + (0.6 + pop * 0.4).toFixed(2) + ')';
    });
    els.keyBox.classList.toggle('is-focused', t >= 22.0 && t < 23.4);

    const cpress = seg(t, 23.18, 23.38);
    els.btnConnect.style.transform = 'scale(' + (1 - 0.05 * Math.sin(cpress * Math.PI)).toFixed(3) + ')';
    const connected = t >= 23.3;
    els.connectOk.style.opacity = connected ? '1' : '0';
    els.btnConnect.style.opacity = connected ? '0.42' : '1';
    }

    // chat
    if (t > 24.35) {
    const emptyOut = 1 - easeInOut(seg(t, 25.15, 25.45));
    els.chatEmpty.style.display = emptyOut > 0.01 ? '' : 'none';
    els.chatEmpty.style.opacity = String(emptyOut);

    const userIn = easeOut(seg(t, 24.6, 25.05));
    els.msgUser.style.opacity = String(userIn);
    els.msgUser.style.transform = 'translateY(' + ((1 - userIn) * 12).toFixed(2) + 'px)';

    const stepTimes = [27.1, 28.15, 29.0];
    els.steps.forEach((step, i) => {
      const p = easeOut(seg(t, stepTimes[i], stepTimes[i] + 0.35));
      step.style.display = p > 0 ? '' : 'none';
      step.style.opacity = String(p);
      step.style.transform = 'translateY(' + ((1 - p) * 8).toFixed(2) + 'px)';
      const mark = step.querySelector('.step__mark');
      const done = t >= (stepTimes[i + 1] || 35.4);
      if (done) {
        if (!mark.dataset.done) {
          mark.dataset.done = '1';
          mark.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>';
        }
      } else if (mark.dataset.done) {
        mark.dataset.done = '';
        mark.innerHTML = '<span class="step__spin"></span>';
      }
    });

    const toolIn = easeOut(seg(t, 28.55, 28.95));
    els.toolCard.style.display = toolIn > 0 ? '' : 'none';
    els.toolCard.style.opacity = String(toolIn);
    els.toolCard.style.transform = 'translateY(' + ((1 - toolIn) * 8).toFixed(2) + 'px)';

    els.codeBlock.style.display = t >= 29.35 ? '' : 'none';
    els.codeBlock.style.opacity = String(easeOut(seg(t, 29.35, 29.95)));
    els.codeBlock.style.transform = 'translateY(' + ((1 - easeOut(seg(t, 29.35, 29.95))) * 10).toFixed(2) + 'px)';

    renderCodeStream(t);

    const diffIn = easeOut(seg(t, 35.05, 35.55));
    els.diffCard.style.display = diffIn > 0 ? '' : 'none';
    els.chatActs.style.display = diffIn > 0 ? '' : 'none';
    els.diffCard.style.opacity = String(diffIn);
    els.diffCard.style.transform = 'translateY(' + ((1 - diffIn) * 16).toFixed(2) + 'px)';

    const apress = seg(t, 36.15, 36.38);
    els.accept.style.transform = 'scale(' + (1 - 0.04 * Math.sin(apress * Math.PI)).toFixed(3) + ')';
    const accepted = t >= 36.3;
    els.accept.classList.toggle('is-done', accepted);
    els.acceptLabel.textContent = accepted ? 'Accepted' : 'Accept';
    els.acceptCheck.style.opacity = accepted ? '1' : '0';
    const arip = seg(t, 36.2, 36.7);
    els.acceptRipple.style.left = '50%';
    els.acceptRipple.style.top = '50%';
    els.acceptRipple.style.width = '240px';
    els.acceptRipple.style.height = '240px';
    els.acceptRipple.style.transform = 'translate(-50%,-50%) scale(' + (arip * 2).toFixed(3) + ')';
    els.acceptRipple.style.opacity = String(arip > 0 && arip < 1 ? (1 - arip) * 0.4 : 0);
    }
  }

  function renderCodeStream(t) {
    const start = 29.55;
    const end = 34.6;
    const total = reveal.chars.length;
    const count = Math.round(clamp(seg(t, start, end)) * total);

    if (count !== reveal.index) {
      if (count > reveal.index) {
        for (let i = Math.max(0, reveal.index); i < count; i++) {
          reveal.chars[i].span.style.color = '';
        }
      } else {
        for (let i = count; i < reveal.index; i++) {
          reveal.chars[i].span.style.color = 'transparent';
        }
      }
      reveal.index = count;
    }

    reveal.lines.forEach((line) => {
      line.el.style.display = count > line.first ? '' : 'none';
    });

    const last = reveal.chars[Math.min(Math.max(count, 1), total) - 1];
    const line = last ? reveal.lines[last.line] : reveal.lines[0];
    if (line && reveal.caretCount !== count) {
      if (count < total && reveal.chars[count].line === last.line) {
        line.text.insertBefore(reveal.caret, reveal.chars[count].span);
      } else {
        line.text.appendChild(reveal.caret);
      }
      reveal.caretCount = count;
    }
    reveal.caret.style.opacity = t >= start && t < 35.2 ? (Math.sin(t * 13) > -0.2 ? '1' : '0.25') : '0';
  }

  function renderEcosystem(t) {
    const lynReveal = easeOut(seg(t, 38.0, 39.4));
    const shellReveal = easeOut(seg(t, 38.2, 39.6));
    els.nodeLyn.style.opacity = String(lynReveal);
    els.nodeShell.style.opacity = String(shellReveal);

    const lynPulse = Math.sin(seg(t, 40.3, 41.3) * Math.PI);
    els.nodeLyn.style.borderColor = 'rgba(182,117,241,' + (0.17 + lynPulse * 0.55).toFixed(3) + ')';
    els.nodeLyn.style.boxShadow = '0 40px 90px -40px #000, 0 0 ' + (lynPulse * 70).toFixed(1) + 'px rgba(182,117,241,' + (lynPulse * 0.35).toFixed(3) + ')';
    els.nodeLyn.style.transform = 'scale(' + (1 + lynPulse * 0.008).toFixed(4) + ')';

    const shellPulse = Math.sin(seg(t, 46.2, 47.2) * Math.PI);
    els.nodeShell.style.borderColor = 'rgba(249,153,2,' + (0.17 + shellPulse * 0.4).toFixed(3) + ')';
    els.nodeShell.style.transform = 'scale(' + (1 + shellPulse * 0.006).toFixed(4) + ')';

    // terminal typing
    const cmd = 'lyn build --release';
    const typed = Math.round(clamp(seg(t, 46.8, 50.85)) * cmd.length);
    if (typed !== cache.typed) {
      cache.typed = typed;
      let html = '';
      for (let i = 0; i < cmd.length; i++) {
        html += '<span class="ch tk-plain" style="color:' + (i < typed ? '#ededed' : 'transparent') + '">' + cmd[i] + '</span>';
      }
      els.termCmd.innerHTML = html;
    }
    els.termCaret.style.opacity = t >= 46.6 && t < 58 ? '1' : '0';

    const lineTimes = [51.0, 51.08, 51.16, 51.26];
    els.termLines.forEach((line, i) => {
      line.style.opacity = t >= lineTimes[i] ? '1' : '0';
      line.style.transform = 'translateY(' + (t >= lineTimes[i] ? 0 : 4) + 'px)';
    });

    // device glow in act two
    const dev = easeOut(seg(t, 7.7, 8.9));
    els.nodeDevice.style.opacity = String(dev);
  }

  function renderOverlays(t) {
    const tag = seg(t, 56.0, 57.1);
    els.tagline.style.opacity = String(easeOut(tag));
    els.tagline.style.letterSpacing = lerp(0.62, 0.18, easeOut(tag)).toFixed(3) + 'em';
    els.tagline.style.transform = 'translateX(-50%) translateY(' + ((1 - easeOut(tag)) * 14).toFixed(2) + 'px)';

    let idx = 0;
    for (let i = 0; i < CHAPTERS.length; i++) if (t >= CHAPTERS[i].at) idx = i;
    if (idx !== lastChapter) {
      lastChapter = idx;
      els.hudChapter.innerHTML = '<b>' + CHAPTERS[idx].num + '</b> · ' + CHAPTERS[idx].name;
      if (typeof window.__onChapter === 'function') window.__onChapter(idx);
    }
  }

  function renderAt(t) {
    const tt = clamp(t, 0, DURATION);
    renderCamera(tt);
    renderWorld(tt);
    renderOrigin(tt);
    renderCircuit(tt);
    renderScreens(tt);
    renderEcosystem(tt);
    renderOverlays(tt);
  }

  window.PromoFilm = {
    duration: DURATION,
    fps: FPS,
    chapters: CHAPTERS,
    renderAt,
    cameraAt,
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init, { once: true });
  } else {
    init();
  }
})();
