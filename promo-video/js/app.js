/* EXCODE launch film — interactive player. */

(() => {
  'use strict';

  const DURATION = 60;
  const FPS = 60;
  const params = new URLSearchParams(location.search);
  const isStatic = params.has('static') || params.has('frame');
  const isStageOnly = params.has('stage');
  const stage = document.getElementById('stage');
  const frame = document.querySelector('.stage-frame');
  const wrap = document.getElementById('viewWrap');
  const under = document.querySelector('.player__understage');
  const playBtn = document.getElementById('btnPlay');
  const iconPlay = playBtn.querySelector('.i-play');
  const iconPause = playBtn.querySelector('.i-pause');
  const scrub = document.getElementById('scrubInput');
  const fill = document.getElementById('scrubFill');
  const mapHead = document.getElementById('mapHead');
  const timeNow = document.getElementById('timeNow');
  const frameCount = document.getElementById('frameCount');
  const statusEl = document.getElementById('playStatus');
  const audioBtn = document.getElementById('btnAudio');
  const audioLabel = document.getElementById('audioLabel');
  const iSound = audioBtn.querySelector('.i-sound');
  const iMute = audioBtn.querySelector('.i-mute');
  const fpsEl = document.getElementById('fps');
  const sfxBars = Array.from(document.querySelectorAll('#sfxBars i'));
  const cueLabel = document.getElementById('cueLabel');
  const stagePoster = document.getElementById('stagePoster');
  const chapters = Array.from(document.querySelectorAll('.chapter'));
  const wavBtn = document.getElementById('downloadWav');
  const wavStatus = document.getElementById('wavStatus');

  let film = null;
  let time = 0;
  let playing = false;
  let startWall = 0;
  let startFilm = 0;
  let dirty = true;
  let lastUi = -1;
  let activeChapter = -1;
  let audioTimer = 0;

  const pad = (n, w = 2) => String(n).padStart(w, '0');

  function fmt(t) {
    const s = Math.min(DURATION, Math.max(0, t));
    const m = Math.floor(s / 60);
    const sec = Math.floor(s % 60);
    const cs = Math.floor((s % 1) * 100);
    return pad(m) + ':' + pad(sec) + '.' + pad(cs);
  }

  function chapterFor(t) {
    let idx = 0;
    film.chapters.forEach((c, i) => { if (t >= c.at) idx = i; });
    return idx;
  }

  function setChapterUi(idx) {
    if (idx === activeChapter) return;
    activeChapter = idx;
    chapters.forEach((b, i) => b.classList.toggle('is-active', i === idx));
  }

  function updateUi(t) {
    const p = t / DURATION;
    if (Math.abs(t - lastUi) < 0.001) return;
    lastUi = t;
    timeNow.textContent = fmt(t);
    frameCount.textContent = 'frame ' + pad(Math.min(3600, Math.round(t * FPS)), 4) + ' / 3600';
    fill.style.width = (p * 100).toFixed(3) + '%';
    mapHead.style.left = (p * 100).toFixed(3) + '%';
    if (!scrubbing) scrub.value = String(t);
    setChapterUi(chapterFor(t));
  }

  let scrubbing = false;

  function seek(t, fromUser) {
    time = Math.min(DURATION, Math.max(0, t));
    lastUi = -1;
    dirty = true;
    if (film) {
      film.renderAt(time);
      updateUi(time);
    }
    if (fromUser && playing) {
      clearTimeout(audioTimer);
      window.PromoAudio.stop();
      audioTimer = setTimeout(() => {
        if (playing) window.PromoAudio.play(time);
      }, 130);
    }
  }

  function play() {
    if (!film) return;
    if (time >= DURATION - 0.001) seek(0);
    playing = true;
    startFilm = time;
    startWall = performance.now() + 70;
    window.PromoAudio.play(time);
    iconPlay.style.display = 'none';
    iconPause.style.display = '';
    statusEl.textContent = 'playing';
    statusEl.classList.add('is-live');
  }

  function pause() {
    playing = false;
    window.PromoAudio.stop();
    iconPlay.style.display = '';
    iconPause.style.display = 'none';
    statusEl.textContent = 'paused';
    statusEl.classList.remove('is-live');
  }

  function toggle() {
    if (playing) pause();
    else play();
  }

  function tick(now) {
    stagePoster.classList.toggle('is-hidden', playing || time > 0.5);

    if (playing) {
      const elapsed = Math.max(0, (now - startWall) / 1000);
      const t = startFilm + elapsed;
      if (t >= DURATION) {
        time = DURATION;
        film.renderAt(time);
        updateUi(time);
        pause();
        timeNow.textContent = fmt(DURATION);
        frameCount.textContent = 'frame 3600 / 3600';
      } else {
        time = t;
        film.renderAt(t);
        updateUi(t);
      }
      dirty = false;
    } else if (dirty && film) {
      film.renderAt(time);
      updateUi(time);
      dirty = false;
    }

    if (playing) {
      const level = window.PromoAudio.getLevel();
      sfxBars.forEach((bar, i) => {
        const shape = [0.55, 0.85, 1, 0.7, 0.45][i];
        const h = Math.max(2, Math.round(level * shape * 14));
        bar.style.height = h + 'px';
      });
      cueLabel.textContent = window.PromoAudio.cueAt(time) || '—';
    } else {
      sfxBars.forEach((bar) => { bar.style.height = '2px'; });
      cueLabel.textContent = 'idle';
    }

    frames++;
    if (now - fpsMark > 500) {
      fpsEl.textContent = String(Math.round((frames * 1000) / (now - fpsMark)));
      frames = 0;
      fpsMark = now;
    }
    requestAnimationFrame(tick);
  }

  let frames = 0;
  let fpsMark = performance.now();

  function fit() {
    if (document.body.classList.contains('is-stage-only')) {
      const scale = Math.min(window.innerWidth / 1080, window.innerHeight / 1440) * 0.985;
      frame.style.width = (1080 * scale).toFixed(2) + 'px';
      frame.style.height = (1440 * scale).toFixed(2) + 'px';
      stage.style.transform = 'scale(' + scale.toFixed(5) + ')';
      return;
    }
    if (document.body.classList.contains('is-static')) {
      frame.style.width = '1080px';
      frame.style.height = '1440px';
      stage.style.transform = 'scale(1)';
      return;
    }
    const availH = wrap.clientHeight - (under && under.offsetHeight ? under.offsetHeight + 12 : 0);
    const availW = wrap.clientWidth;
    const scale = Math.max(0.1, Math.min(availW / 1080, availH / 1440));
    frame.style.width = (1080 * scale).toFixed(2) + 'px';
    frame.style.height = (1440 * scale).toFixed(2) + 'px';
    stage.style.transform = 'scale(' + scale.toFixed(5) + ')';
  }

  function setAudioUi(on) {
    audioBtn.setAttribute('aria-pressed', String(on));
    audioLabel.textContent = on ? 'Audio on' : 'Audio off';
    iSound.style.display = on ? '' : 'none';
    iMute.style.display = on ? 'none' : '';
  }

  function wire() {
    playBtn.addEventListener('click', toggle);
    document.getElementById('btnBack').addEventListener('click', () => seek(time - 1, true));
    document.getElementById('btnFwd').addEventListener('click', () => seek(time + 1, true));

    scrub.addEventListener('pointerdown', () => { scrubbing = true; });
    scrub.addEventListener('input', () => {
      scrubbing = true;
      seek(parseFloat(scrub.value), true);
    });
    scrub.addEventListener('change', () => {
      scrubbing = false;
      seek(parseFloat(scrub.value), true);
    });
    window.addEventListener('pointerup', () => {
      if (scrubbing) {
        scrubbing = false;
        seek(time, true);
      }
    });

    chapters.forEach((btn) => {
      btn.addEventListener('click', () => {
        const t = parseFloat(btn.dataset.t);
        seek(t, true);
        if (!playing) play();
      });
    });

    audioBtn.addEventListener('click', () => {
      const next = !window.PromoAudio.isEnabled();
      window.PromoAudio.setEnabled(next, playing ? time : null);
      setAudioUi(next);
    });

    wavBtn.addEventListener('click', async () => {
      const label = wavBtn.innerHTML;
      wavBtn.disabled = true;
      wavBtn.textContent = 'Rendering…';
      wavStatus.textContent = 'Mixing cues offline…';
      try {
        const result = await window.PromoAudio.renderWav();
        const blob = result.blob;
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'excode-launch-sfx-48k.wav';
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 4000);
        wavStatus.textContent = 'Ready · ' + result.seconds.toFixed(1) + ' s · peak ' + result.peakDb +
          ' dBFS · RMS ' + result.rmsDb + ' dB · 48 kHz stereo';
      } catch (err) {
        wavStatus.textContent = 'Render failed: ' + (err && err.message ? err.message : err);
      } finally {
        wavBtn.disabled = false;
        wavBtn.innerHTML = label;
      }
    });

    window.addEventListener('keydown', (e) => {
      if (e.target && /INPUT|TEXTAREA|SELECT/.test(e.target.tagName)) return;
      if (e.code === 'Space') { e.preventDefault(); toggle(); }
      else if (e.code === 'ArrowRight') { e.preventDefault(); seek(time + (e.shiftKey ? 1 / 60 : 1), true); }
      else if (e.code === 'ArrowLeft') { e.preventDefault(); seek(time - (e.shiftKey ? 1 / 60 : 1), true); }
      else if (e.key === 'm' || e.key === 'M') { audioBtn.click(); }
      else if (e.key === 'f' || e.key === 'F') { toggleFull(); }
      else if (/^[1-5]$/.test(e.key)) { chapters[parseInt(e.key, 10) - 1].click(); }
    });

    document.addEventListener('visibilitychange', () => {
      if (document.hidden && playing) pause();
    });

    const player = document.getElementById('player');
    const fullBtn = document.getElementById('btnFull');
    const toggleFull = () => {
      if (document.fullscreenElement) document.exitFullscreen();
      else if (player.requestFullscreen) player.requestFullscreen();
    };
    fullBtn.addEventListener('click', toggleFull);
    document.querySelector('.stage-frame').addEventListener('dblclick', toggleFull);
    stagePoster.addEventListener('click', () => { if (!playing) play(); });

    window.addEventListener('resize', fit);
    if (window.ResizeObserver) new ResizeObserver(fit).observe(wrap);
  }

  function buildBoot() {
    const boot = document.createElement('div');
    boot.className = 'boot';
    boot.innerHTML = '<div class="boot__mark"><img src="assets/exelyn/exelyn-logo.png" alt=""></div>' +
      '<div class="boot__label">EXELYN RESEARCH</div>' +
      '<div class="boot__sub">preparing preview</div>';
    document.body.appendChild(boot);
    return boot;
  }

  function init() {
    film = window.PromoFilm;
    if (!film) return;

    const boot = isStatic ? null : buildBoot();
    document.documentElement.classList.add('is-ready');

    if (isStageOnly) {
      document.body.classList.add('is-stage-only');
      document.querySelectorAll('.player__top, .player__side, .player__bar, .player__understage').forEach((el) => {
        el.style.display = 'none';
      });
      const main = document.querySelector('.player__main');
      main.style.padding = '0';
      main.style.alignItems = 'center';
      main.style.justifyContent = 'center';
      const vp = document.querySelector('.player__viewport');
      vp.style.height = '100vh';
      vp.style.justifyContent = 'center';
    }

    if (isStatic) {
      document.body.classList.add('is-static');
      document.querySelectorAll('.player__top, .player__side, .player__bar, .player__understage').forEach((el) => {
        el.style.display = 'none';
      });
      document.querySelector('.player__main').style.padding = '0';
      document.querySelector('.player__main').style.gap = '0';
      document.querySelector('.player__viewport').style.gap = '0';
      document.querySelector('.player__main').style.display = 'block';
      document.querySelector('.player__viewport').style.display = 'block';
      document.querySelector('.player__viewport').style.alignItems = 'stretch';
      document.querySelector('.stage-frame').style.border = '0';
      document.querySelector('.stage-frame').style.borderRadius = '0';
      document.querySelector('.stage-frame').style.boxShadow = 'none';
    }

    wire();

    const tParam = params.has('frame') ? parseFloat(params.get('frame')) / FPS : parseFloat(params.get('t') || '0');
    const initial = Number.isFinite(tParam) ? Math.min(DURATION, Math.max(0, tParam)) : 0;

    time = initial;
    lastUi = -1;
    fit();
    film.renderAt(time);
    updateUi(time);
    window.__onChapter = setChapterUi;
    window.__PROMO__ = {
      seek: (t) => { pause(); seek(t); },
      play,
      pause,
      get time() { return time; },
      duration: DURATION,
      fps: FPS,
      stage,
      frame,
    };

    const ready = () => {
      if (boot) {
        boot.classList.add('is-done');
        setTimeout(() => boot.remove(), 420);
      }
      fit();
      film.renderAt(time);
      window.__PROMO_READY__ = true;
    };

    const fonts = document.fonts ? document.fonts.ready : Promise.resolve();
    const images = Array.from(document.images)
      .filter((img) => !img.complete)
      .map((img) => new Promise((res) => { img.onload = res; img.onerror = res; }));
    Promise.race([
      Promise.all([fonts, Promise.all(images)]),
      new Promise((res) => setTimeout(res, 2500)),
    ]).then(ready);

    requestAnimationFrame(tick);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init, { once: true });
  } else {
    init();
  }
})();
