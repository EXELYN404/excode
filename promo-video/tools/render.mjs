#!/usr/bin/env node
/**
 * Renders the launch film to MP4.
 *
 * Every frame is produced by the deterministic engine at t = frame / 60, so a
 * frame is reproducible regardless of machine speed. Frames are piped straight
 * into ffmpeg (no frame dumps on disk), then the SFX track is synthesised with
 * OfflineAudioContext and muxed as 48 kHz AAC.
 *
 *   node tools/render.mjs --out dist/excode-launch-film.mp4
 *   node tools/render.mjs --limit 30 --out /tmp/probe.mp4
 */

import { createServer } from 'node:http';
import { createReadStream, promises as fs } from 'node:fs';
import { spawn } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const FPS = 60;
const WIDTH = 1080;
const HEIGHT = 1440;
const TOTAL_FRAMES = 60 * FPS;

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.woff2': 'font/woff2',
  '.wav': 'audio/wav',
};

const args = new Map();
for (let i = 2; i < process.argv.length; i++) {
  const key = process.argv[i];
  if (!key.startsWith('--')) continue;
  const value = process.argv[i + 1];
  if (value === undefined || value.startsWith('--')) {
    args.set(key.slice(2), 'true');
  } else {
    args.set(key.slice(2), value);
    i++;
  }
}

const outFile = path.resolve(ROOT, args.get('out') || 'dist/excode-launch-film.mp4');
const crf = args.get('crf') || '16';
const preset = args.get('preset') || 'medium';
const firstFrame = Number(args.get('from') || 0);
const limit = args.has('limit') ? Number(args.get('limit')) : TOTAL_FRAMES - firstFrame;
const lastFrame = Math.min(TOTAL_FRAMES, firstFrame + limit);
const ffmpeg = process.env.FFMPEG_PATH || 'ffmpeg';
const chromiumPath = process.env.CHROMIUM_PATH || undefined;

const workDir = path.join(ROOT, '.render');
const videoPath = path.join(workDir, 'video.mp4');
const wavPath = path.join(workDir, 'sfx.wav');

const started = Date.now();
const log = (...m) => console.log('[' + ((Date.now() - started) / 1000).toFixed(1) + 's]', ...m);

function startServer() {
  const server = createServer(async (req, res) => {
    const rel = decodeURIComponent((req.url || '/').split('?')[0]);
    const file = path.join(ROOT, rel === '/' ? 'index.html' : rel);
    if (!file.startsWith(ROOT)) {
      res.writeHead(403).end();
      return;
    }
    try {
      const stat = await fs.stat(file);
      if (!stat.isFile()) throw new Error('not a file');
      res.writeHead(200, {
        'Content-Type': MIME[path.extname(file)] || 'application/octet-stream',
        'Content-Length': stat.size,
        'Cache-Control': 'no-store',
      });
      createReadStream(file).pipe(res);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain' }).end('not found');
    }
  });
  return new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => resolve(server));
  });
}

function runFfmpeg(argv, stdio) {
  const proc = spawn(ffmpeg, argv, { stdio });
  const done = new Promise((resolve, reject) => {
    proc.on('error', reject);
    proc.on('close', (code) => {
      if (code === 0) resolve();
      else reject(new Error('ffmpeg exited with code ' + code));
    });
  });
  return { proc, done };
}

function pngSize(buffer) {
  return { width: buffer.readUInt32BE(16), height: buffer.readUInt32BE(20) };
}

async function main() {
  await fs.mkdir(workDir, { recursive: true });
  await fs.mkdir(path.dirname(outFile), { recursive: true });

  const { chromium } = await import('playwright');
  const server = await startServer();
  const port = server.address().port;
  log('serving', ROOT, 'on port', port);

  const browser = await chromium.launch({
    executablePath: chromiumPath,
    args: [
      '--force-color-profile=srgb',
      '--force-device-scale-factor=1',
      '--hide-scrollbars',
      '--font-render-hinting=none',
    ],
  });

  const page = await browser.newPage({
    viewport: { width: WIDTH, height: HEIGHT },
    deviceScaleFactor: 1,
  });
  page.on('pageerror', (err) => log('page error:', err.message));

  await page.goto('http://127.0.0.1:' + port + '/?static=1', { waitUntil: 'load' });
  await page.waitForFunction('window.__PROMO_READY__ === true', null, { timeout: 90000 });
  await page.evaluate(() => document.fonts.ready.then(() => true));
  // Freeze decorative CSS motion so a captured frame depends only on t.
  await page.addStyleTag({
    content: '*,*::before,*::after{transition:none!important;animation:none!important}',
  });

  const rect = await page.evaluate(() => {
    const r = document.getElementById('stage').getBoundingClientRect();
    return { x: r.x, y: r.y, width: r.width, height: r.height };
  });
  if (rect.x !== 0 || rect.y !== 0 || rect.width !== WIDTH || rect.height !== HEIGHT) {
    throw new Error('stage is ' + JSON.stringify(rect) + ', expected 0,0 ' + WIDTH + 'x' + HEIGHT);
  }

  // Capture the viewport through CDP: same pixels as an element screenshot but
  // ~2x faster, which keeps a full 3 600 frame pass inside a CI budget.
  const cdp = await page.context().newCDPSession(page);
  const capture = async () => {
    const shot = await cdp.send('Page.captureScreenshot', {
      format: 'png',
      fromSurface: true,
      captureBeyondViewport: false,
      optimizeForSpeed: true,
    });
    return Buffer.from(shot.data, 'base64');
  };

  await page.evaluate((t) => window.__PROMO__.seek(t), firstFrame / FPS);
  const probe = await capture();
  const size = pngSize(probe);
  if (size.width !== WIDTH || size.height !== HEIGHT) {
    throw new Error('captured ' + size.width + 'x' + size.height + ', expected ' + WIDTH + 'x' + HEIGHT);
  }
  log('stage verified at', size.width + 'x' + size.height);

  const { proc: encoder, done: encoding } = runFfmpeg(
    [
      '-y', '-hide_banner', '-loglevel', 'error',
      '-f', 'image2pipe', '-framerate', String(FPS), '-c:v', 'png', '-i', '-',
      '-an', '-c:v', 'libx264', '-preset', preset, '-crf', crf,
      '-pix_fmt', 'yuv420p', '-r', String(FPS), '-g', String(FPS * 2),
      '-movflags', '+faststart', videoPath,
    ],
    ['pipe', 'inherit', 'inherit'],
  );

  let stdinError = null;
  encoder.stdin.on('error', (err) => { stdinError = err; });
  const writeFrame = (buffer) =>
    new Promise((resolve, reject) => {
      if (stdinError) return reject(stdinError);
      if (encoder.stdin.write(buffer)) resolve();
      else encoder.stdin.once('drain', resolve);
    });

  const total = lastFrame - firstFrame;
  for (let frame = firstFrame; frame < lastFrame; frame++) {
    await page.evaluate((t) => window.__PROMO__.seek(t), frame / FPS);
    const buffer = await capture();
    await writeFrame(buffer);
    const done = frame - firstFrame + 1;
    if (done % 120 === 0 || done === total) {
      const elapsed = (Date.now() - started) / 1000;
      const rate = done / elapsed;
      const eta = (total - done) / rate;
      log('frame ' + done + '/' + total, '·', rate.toFixed(1) + ' fps', '· eta ' + Math.round(eta) + 's');
    }
  }

  encoder.stdin.end();
  await encoding;
  log('video stream encoded');

  const audio = await page.evaluate(async () => {
    const result = await window.PromoAudio.renderWav();
    const bytes = new Uint8Array(await result.blob.arrayBuffer());
    let binary = '';
    const chunk = 0x8000;
    for (let i = 0; i < bytes.length; i += chunk) {
      binary += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
    }
    return { base64: btoa(binary), peakDb: result.peakDb, rmsDb: result.rmsDb, seconds: result.seconds };
  });
  await fs.writeFile(wavPath, Buffer.from(audio.base64, 'base64'));
  const peak = Number(audio.peakDb);
  const rms = Number(audio.rmsDb);
  log(
    'sfx track rendered ·', Number(audio.seconds).toFixed(2) + 's',
    '· peak', (Number.isFinite(peak) ? peak.toFixed(1) : String(audio.peakDb)) + ' dB',
    '· rms', (Number.isFinite(rms) ? rms.toFixed(1) : String(audio.rmsDb)) + ' dB',
  );

  const { done: muxing } = runFfmpeg(
    [
      '-y', '-hide_banner', '-loglevel', 'error',
      '-i', videoPath, '-i', wavPath,
      '-c:v', 'copy', '-c:a', 'aac', '-b:a', '256k', '-ar', '48000', '-ac', '2',
      '-shortest', '-movflags', '+faststart', outFile,
    ],
    ['ignore', 'inherit', 'inherit'],
  );
  await muxing;

  const stat = await fs.stat(outFile);
  log('wrote', path.relative(ROOT, outFile), (stat.size / 1048576).toFixed(1) + ' MiB');

  await browser.close();
  server.close();
  if (!args.has('keep')) {
    await fs.rm(videoPath, { force: true });
    await fs.rm(wavPath, { force: true });
    await fs.rmdir(workDir).catch(() => {});
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
