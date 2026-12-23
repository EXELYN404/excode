/* EXCODE launch film — Web Audio cue sheet.
   The same scheduler feeds the live preview and the offline 48 kHz WAV render,
   so both stay sample-accurate to the timeline. */

(() => {
  'use strict';

  const RATE = 48000;
  const FILM = 60;
  let ctx = null;
  let active = null;
  let enabled = true;
  let analyser = null;
  let levelBuf = null;

  const CUES = [
    [0.0, 'sub swell'], [2.2, 'metal click'], [5.0, 'line draw'],
    [8.0, 'camera whoosh'], [9.0, 'card pops'], [12.5, 'cta tap'],
    [14.0, 'agent scroll'], [18.6, 'select lock'], [20.7, 'accordion'],
    [23.2, 'connect chime'], [24.6, 'send'], [27.5, 'token stream'],
    [35.5, 'accept chime'], [38.0, 'branch split'], [40.5, 'lyn lock-in'],
    [46.8, 'keystrokes'], [51.0, 'ready bell'], [52.0, 'pullback'],
    [56.0, 'shimmer'],
  ];

  function mulberry32(seed) {
    return function () {
      seed |= 0;
      seed = (seed + 0x6d2b79f5) | 0;
      let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  function makeNoise(c) {
    const len = Math.floor(c.sampleRate * 2);
    const buf = c.createBuffer(1, len, c.sampleRate);
    const data = buf.getChannelData(0);
    const rnd = mulberry32(0x51a7);
    for (let i = 0; i < len; i++) data[i] = rnd() * 2 - 1;
    return buf;
  }

  function bus(c, dest, pan) {
    const g = c.createGain();
    g.gain.value = 0.0001;
    if (c.createStereoPanner) {
      const p = c.createStereoPanner();
      p.pan.value = pan || 0;
      g.connect(p);
      p.connect(dest);
    } else {
      g.connect(dest);
    }
    return g;
  }

  function tone(c, dest, t, o) {
    const osc = c.createOscillator();
    osc.type = o.type || 'sine';
    osc.frequency.setValueAtTime(o.f, t);
    if (o.f2) osc.frequency.exponentialRampToValueAtTime(Math.max(1, o.f2), t + (o.glide || o.dur || 0.3));
    if (o.detune) osc.detune.setValueAtTime(o.detune, t);
    const g = bus(c, dest, o.pan || 0);
    const peak = o.gain == null ? 0.06 : o.gain;
    const a = o.attack == null ? 0.004 : o.attack;
    const d = o.dur == null ? 0.3 : o.dur;
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(peak, t + a);
    g.gain.exponentialRampToValueAtTime(0.0001, t + a + d);
    osc.connect(g);
    osc.start(t);
    osc.stop(t + a + d + 0.03);
    return osc;
  }

  function noiseHit(c, dest, t, o) {
    const src = c.createBufferSource();
    src.buffer = o.noise;
    src.loop = true;
    const flt = c.createBiquadFilter();
    flt.type = o.type || 'bandpass';
    flt.Q.value = o.q == null ? 1.1 : o.q;
    flt.frequency.setValueAtTime(o.f || 2000, t);
    if (o.f2) flt.frequency.exponentialRampToValueAtTime(Math.max(20, o.f2), t + (o.dur || 0.1));
    const g = bus(c, dest, o.pan || 0);
    const peak = o.gain == null ? 0.04 : o.gain;
    const a = o.attack == null ? 0.003 : o.attack;
    const d = o.dur == null ? 0.1 : o.dur;
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(peak, t + a);
    g.gain.exponentialRampToValueAtTime(0.0001, t + a + d);
    src.connect(flt);
    flt.connect(g);
    src.start(t, Math.random() * 1.4);
    src.stop(t + a + d + 0.03);
  }

  function masterEnvelope(c, m, base, t0) {
    const g = m.gain;
    g.setValueAtTime(t0 > 0.5 ? 0.9 : 0.0001, 0);
    if (t0 <= 0.5) g.exponentialRampToValueAtTime(0.9, base + 0.55);
    g.setValueAtTime(0.9, base + 58.5);
    g.linearRampToValueAtTime(0.0001, base + 59.98);
  }

  function scheduleAll(c, dest, base, from) {
    const noise = makeNoise(c);
    const on = (t) => t >= from - 0.02;
    const at = (t) => base + t;
    const rnd = mulberry32(0x2f7a);

    // ── 01 origin ──────────────────────────────────────────────────
    if (on(0)) {
      tone(c, dest, at(0), { type: 'sine', f: 55, f2: 49, glide: 4.6, dur: 4.6, gain: 0.2, attack: 1.2 });
      tone(c, dest, at(0), { type: 'triangle', f: 82.5, dur: 4.2, gain: 0.05, attack: 1.5 });
      noiseHit(c, dest, at(0), { noise, type: 'lowpass', f: 220, f2: 80, q: 0.7, dur: 3.4, gain: 0.028, attack: 1.1 });
    }
    if (on(2.2)) {
      noiseHit(c, dest, at(2.2), { noise, type: 'highpass', f: 3200, q: 0.8, dur: 0.055, gain: 0.07 });
      tone(c, dest, at(2.2), { type: 'sine', f: 2637, dur: 0.22, gain: 0.05 });
      tone(c, dest, at(2.21), { type: 'sine', f: 3951, dur: 0.14, gain: 0.03 });
    }
    if (on(5.0)) {
      noiseHit(c, dest, at(5.0), { noise, type: 'bandpass', f: 320, f2: 2600, q: 2.8, dur: 2.9, gain: 0.032, attack: 0.35, pan: -0.12 });
      tone(c, dest, at(5.0), { type: 'triangle', f: 220, f2: 520, glide: 2.8, dur: 2.8, gain: 0.028, attack: 0.25, pan: 0.08 });
    }

    // ── 02 excode ──────────────────────────────────────────────────
    if (on(8.0)) {
      noiseHit(c, dest, at(8.0), { noise, type: 'lowpass', f: 260, f2: 1500, q: 1.2, dur: 0.85, gain: 0.07, attack: 0.16, pan: -0.18 });
      noiseHit(c, dest, at(8.05), { noise, type: 'bandpass', f: 500, f2: 2100, q: 1.4, dur: 0.8, gain: 0.045, attack: 0.2, pan: 0.24 });
      tone(c, dest, at(8.0), { type: 'sine', f: 62, f2: 44, dur: 1.1, gain: 0.09, attack: 0.06 });
    }
    [520, 640, 760].forEach((f, i) => {
      const tt = 9.4 + i * 0.14;
      if (!on(tt)) return;
      tone(c, dest, at(tt), { type: 'sine', f, dur: 0.16, gain: 0.055, attack: 0.002, pan: i === 1 ? 0.06 : -0.06 });
      noiseHit(c, dest, at(tt), { noise, type: 'highpass', f: 2600, dur: 0.028, gain: 0.022 });
    });
    if (on(12.5)) {
      tone(c, dest, at(12.5), { type: 'sine', f: 150, f2: 96, dur: 0.12, gain: 0.08, attack: 0.002 });
      noiseHit(c, dest, at(12.5), { noise, type: 'highpass', f: 1900, dur: 0.045, gain: 0.05 });
      tone(c, dest, at(12.51), { type: 'sine', f: 1180, dur: 0.09, gain: 0.022 });
    }
    for (let i = 0; i < 46; i++) {
      const t = 14.0 + i * 0.095;
      if (!on(t)) continue;
      noiseHit(c, dest, at(t), {
        noise, type: 'bandpass', f: 2200 + (i % 5) * 190, q: 7, dur: 0.02, gain: 0.02,
        pan: (i % 2 ? 1 : -1) * 0.16,
      });
      tone(c, dest, at(t), { type: 'square', f: 860 + (i % 3) * 70, dur: 0.018, gain: 0.006 });
    }
    if (on(18.6)) {
      tone(c, dest, at(18.6), { type: 'sine', f: 880, dur: 0.5, gain: 0.05 });
      tone(c, dest, at(18.6), { type: 'sine', f: 1320, dur: 0.55, gain: 0.035 });
      tone(c, dest, at(18.6), { type: 'sine', f: 92, f2: 70, dur: 0.35, gain: 0.1, attack: 0.004 });
    }
    if (on(20.68)) {
      tone(c, dest, at(20.68), { type: 'sine', f: 300, f2: 430, glide: 0.14, dur: 0.16, gain: 0.045 });
      noiseHit(c, dest, at(20.68), { noise, type: 'bandpass', f: 1500, q: 2, dur: 0.05, gain: 0.02 });
    }
    if (on(23.2)) {
      [1046.5, 1568, 2093].forEach((f, i) => {
        tone(c, dest, at(23.2 + i * 0.045), { type: 'sine', f, dur: 1.1 - i * 0.2, gain: 0.045 - i * 0.012, attack: 0.008 });
      });
      tone(c, dest, at(23.42), { type: 'sine', f: 1046.5, dur: 0.8, gain: 0.018 });
    }

    // ── 03 agent run ───────────────────────────────────────────────
    if (on(24.6)) {
      noiseHit(c, dest, at(24.6), { noise, type: 'bandpass', f: 420, f2: 1900, q: 2, dur: 0.34, gain: 0.038, attack: 0.05, pan: 0.2 });
      tone(c, dest, at(24.6), { type: 'sine', f: 320, f2: 210, dur: 0.16, gain: 0.03, attack: 0.004, pan: 0.2 });
    }
    for (let i = 0; i < 64; i++) {
      const t = 27.5 + i * 0.11 + (rnd() - 0.5) * 0.03;
      if (!on(t)) continue;
      noiseHit(c, dest, at(t), {
        noise, type: 'bandpass', f: 3000 + rnd() * 2800, q: 8, dur: 0.016, gain: 0.013,
        pan: (rnd() - 0.5) * 0.5,
      });
      if (i % 3 === 0) tone(c, dest, at(t), { type: 'sine', f: 900 + rnd() * 500, dur: 0.014, gain: 0.004 });
    }
    if (on(35.5)) {
      tone(c, dest, at(35.5), { type: 'sine', f: 784, dur: 0.9, gain: 0.05 });
      tone(c, dest, at(35.56), { type: 'sine', f: 1174.7, dur: 1.15, gain: 0.04 });
      tone(c, dest, at(35.62), { type: 'sine', f: 1568, dur: 0.7, gain: 0.016 });
    }

    // ── 04 ecosystem ───────────────────────────────────────────────
    if (on(38.0)) {
      noiseHit(c, dest, at(38.0), { noise, type: 'bandpass', f: 320, f2: 1800, q: 1.6, dur: 0.9, gain: 0.05, attack: 0.12, pan: -0.62 });
      noiseHit(c, dest, at(38.03), { noise, type: 'bandpass', f: 520, f2: 2400, q: 1.6, dur: 0.9, gain: 0.05, attack: 0.12, pan: 0.62 });
      tone(c, dest, at(38.0), { type: 'sine', f: 64, f2: 40, dur: 1.25, gain: 0.08, attack: 0.05 });
    }
    if (on(40.5)) {
      tone(c, dest, at(40.5), { type: 'sine', f: 1320, dur: 0.7, gain: 0.04 });
      tone(c, dest, at(40.5), { type: 'sine', f: 1980, dur: 0.5, gain: 0.02 });
    }
    for (let i = 0; i < 24; i++) {
      const t = 46.8 + i * 0.168 + (rnd() - 0.5) * 0.02;
      if (!on(t)) continue;
      noiseHit(c, dest, at(t), { noise, type: 'bandpass', f: 1500 + rnd() * 1300, q: 5, dur: 0.02, gain: 0.018, pan: (rnd() - 0.5) * 0.3 });
      tone(c, dest, at(t), { type: 'triangle', f: 200 + rnd() * 160, dur: 0.03, gain: 0.01 });
    }
    if (on(51.0)) {
      [1568, 2093, 1046.5].forEach((f, i) => {
        tone(c, dest, at(51.0 + i * 0.05), { type: 'sine', f, dur: 1.2 - i * 0.15, gain: 0.042 - i * 0.01 });
      });
    }

    // ── 05 architecture ────────────────────────────────────────────
    if (on(52.0)) {
      noiseHit(c, dest, at(52.0), { noise, type: 'lowpass', f: 900, f2: 110, q: 0.9, dur: 1.6, gain: 0.07, attack: 0.25, pan: -0.3 });
      noiseHit(c, dest, at(52.06), { noise, type: 'lowpass', f: 1100, f2: 140, q: 0.9, dur: 1.6, gain: 0.06, attack: 0.25, pan: 0.3 });
      [55, 82.5, 110].forEach((f, i) => {
        tone(c, dest, at(52.0 + i * 0.02), { type: 'sine', f, dur: 4.6 - i * 0.4, gain: 0.06 - i * 0.012, attack: 0.8 });
      });
    }
    if (on(56.0)) {
      [2093, 2637, 3136].forEach((f, i) => {
        tone(c, dest, at(56.0 + i * 0.13), { type: 'sine', f, dur: 2.3 - i * 0.25, gain: 0.016, attack: 0.02 });
        tone(c, dest, at(56.42 + i * 0.13), { type: 'sine', f: f * 1.5, dur: 1.1, gain: 0.006, attack: 0.02 });
      });
    }
  }

  function masterBus(c, tap) {
    const m = c.createGain();
    m.gain.value = 0.0001;
    const comp = c.createDynamicsCompressor();
    comp.threshold.value = -18;
    comp.knee.value = 24;
    comp.ratio.value = 3;
    comp.attack.value = 0.004;
    comp.release.value = 0.26;
    m.connect(comp);
    const makeup = c.createGain();
    makeup.gain.value = 2.2;
    comp.connect(makeup);
    if (tap) {
      const an = c.createAnalyser();
      an.fftSize = 512;
      an.smoothingTimeConstant = 0.72;
      makeup.connect(an);
      an.connect(c.destination);
      analyser = an;
      levelBuf = new Uint8Array(an.fftSize);
    } else {
      makeup.connect(c.destination);
    }
    return m;
  }

  function getLevel() {
    if (!analyser || !levelBuf) return 0;
    analyser.getByteTimeDomainData(levelBuf);
    let sum = 0;
    for (let i = 0; i < levelBuf.length; i += 4) {
      const v = (levelBuf[i] - 128) / 128;
      sum += v * v;
    }
    return Math.min(1, Math.sqrt(sum / (levelBuf.length / 4)) * 3.4);
  }

  function cueAt(t) {
    let label = '';
    for (let i = 0; i < CUES.length; i++) {
      if (t >= CUES[i][0] - 0.02) label = CUES[i][1];
      else break;
    }
    return label;
  }

  function play(fromT) {
    stop();
    if (!enabled) return;
    if (!ctx || ctx.state === 'closed') {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return;
      ctx = new AC({ latencyHint: 'interactive' });
    }
    const c = ctx;
    if (c.state === 'suspended') c.resume();
    const base = c.currentTime + 0.07 - fromT;
    const m = masterBus(c, true);
    masterEnvelope(c, m, base, fromT);
    scheduleAll(c, m, base, fromT);
    active = { c, m };
  }

  function stop() {
    if (!active) return;
    const { c, m } = active;
    active = null;
    try {
      const now = c.currentTime;
      m.gain.cancelScheduledValues(now);
      m.gain.setValueAtTime(Math.max(0.0001, m.gain.value), now);
      m.gain.exponentialRampToValueAtTime(0.0001, now + 0.05);
    } catch (e) { /* context already gone */ }
    analyser = null;
    levelBuf = null;
    const closing = c;
    setTimeout(() => {
      if (closing !== ctx) return;
      closing.close().catch(() => {});
      ctx = null;
    }, 140);
  }

  function setEnabled(value, fromT) {
    enabled = Boolean(value);
    if (!enabled) stop();
    else if (fromT != null) play(fromT);
    return enabled;
  }

  function isEnabled() {
    return enabled;
  }

  function writeStr(view, off, str) {
    for (let i = 0; i < str.length; i++) view.setUint8(off + i, str.charCodeAt(i));
  }

  function encodeWav(buffer) {
    const channels = buffer.numberOfChannels;
    const frames = buffer.length;
    const bytes = 44 + frames * channels * 2;
    const ab = new ArrayBuffer(bytes);
    const view = new DataView(ab);
    writeStr(view, 0, 'RIFF');
    view.setUint32(4, bytes - 8, true);
    writeStr(view, 8, 'WAVE');
    writeStr(view, 12, 'fmt ');
    view.setUint32(16, 16, true);
    view.setUint16(20, 1, true);
    view.setUint16(22, channels, true);
    view.setUint32(24, buffer.sampleRate, true);
    view.setUint32(28, buffer.sampleRate * channels * 2, true);
    view.setUint16(32, channels * 2, true);
    view.setUint16(34, 16, true);
    writeStr(view, 36, 'data');
    view.setUint32(40, frames * channels * 2, true);
    const data = [];
    for (let ch = 0; ch < channels; ch++) data.push(buffer.getChannelData(ch));
    let off = 44;
    for (let i = 0; i < frames; i++) {
      for (let ch = 0; ch < channels; ch++) {
        const s = Math.max(-1, Math.min(1, data[ch][i]));
        view.setInt16(off, s < 0 ? s * 0x8000 : s * 0x7fff, true);
        off += 2;
      }
    }
    return new Blob([ab], { type: 'audio/wav' });
  }

  async function renderWav() {
    const OAC = window.OfflineAudioContext || window.webkitOfflineAudioContext;
    if (!OAC) throw new Error('Offline rendering is not available in this browser.');
    const offline = new OAC(2, RATE * FILM, RATE);
    const m = masterBus(offline, false);
    masterEnvelope(offline, m, 0, 0);
    scheduleAll(offline, m, 0, 0);
    const buffer = await offline.startRendering();
    let peak = 0;
    let sq = 0;
    let n = 0;
    for (let ch = 0; ch < buffer.numberOfChannels; ch++) {
      const data = buffer.getChannelData(ch);
      for (let i = 0; i < data.length; i += 7) {
        const v = Math.abs(data[i]);
        if (v > peak) peak = v;
        sq += v * v;
        n++;
      }
    }
    const rms = Math.sqrt(sq / Math.max(1, n));
    const db = (x) => (x > 0 ? (20 * Math.log10(x)).toFixed(1) : '-inf');
    return { blob: encodeWav(buffer), peakDb: db(peak), rmsDb: db(rms), seconds: buffer.duration };
  }

  window.PromoAudio = { play, stop, setEnabled, isEnabled, renderWav, getLevel, cueAt, RATE };
})();
