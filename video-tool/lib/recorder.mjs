// Enregistre une page par le « screencast » de Chromium (images JPEG horodatées),
// puis les assemble en MP4 à cadence fixe. Meilleure qualité que recordVideo de Playwright.
import { mkdirSync, writeFileSync, rmSync } from 'fs';
import { join } from 'path';
import { execFileSync } from 'child_process';

export async function startRecording(page, workDir, { width, height, quality = 92 } = {}) {
  rmSync(workDir, { recursive: true, force: true });
  mkdirSync(workDir, { recursive: true });
  const cdp = await page.context().newCDPSession(page);
  const frames = [];
  let n = 0;
  let running = true;
  // Captures en boucle (≈30 images/s) : contrairement au screencast, elles sont à la
  // résolution réelle de l'écran simulé (deviceScaleFactor compris).
  const loop = (async () => {
    while (running) {
      const t = Date.now() / 1000;
      try {
        const { data } = await cdp.send('Page.captureScreenshot', { format: 'jpeg', quality, optimizeForSpeed: true });
        const file = join(workDir, `f${String(n++).padStart(6, '0')}.jpg`);
        writeFileSync(file, Buffer.from(data, 'base64'));
        frames.push({ file, t });
      } catch { await new Promise(r => setTimeout(r, 30)); }
    }
  })();
  const startedAt = Date.now() / 1000;

  return async function stop(outFile, { fps = 30 } = {}) {
    const endedAt = Date.now() / 1000;
    running = false;
    await loop;
    if (!frames.length) throw new Error('aucune image capturée');
    const lines = [];
    for (let i = 0; i < frames.length; i++) {
      const next = i + 1 < frames.length ? frames[i + 1].t : endedAt;
      const d = Math.max(next - frames[i].t, 0.001);
      lines.push(`file '${frames[i].file}'`, `duration ${d.toFixed(4)}`);
    }
    lines.push(`file '${frames[frames.length - 1].file}'`);
    const list = join(workDir, 'list.txt');
    writeFileSync(list, lines.join('\n'));
    execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', list,
      '-vf', `scale=${width}:${height}:force_original_aspect_ratio=decrease,pad=${width}:${height}:(ow-iw)/2:(oh-ih)/2:color=white,fps=${fps},format=yuv420p`,
      '-c:v', 'libx264', '-crf', '16', '-preset', 'medium', outFile]);
    return { frames: frames.length, seconds: endedAt - startedAt };
  };
}
