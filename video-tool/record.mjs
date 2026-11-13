// Tourne les plans de la vidéo de présentation dans l'application lancée en local.
//   node record.mjs            → tous les plans
//   node record.mjs reservation inspection   → certains plans
// Les MP4 bruts sont écrits dans ./out/clips/.
import { createRequire } from 'module';
import { mkdirSync } from 'fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';
import { startRecording } from './lib/recorder.mjs';
import { CURSOR_SCRIPT, human } from './lib/human.mjs';
import { scenes as carScenes } from './scenes.mjs';
import { scenes as bikeScenes } from './scenes-velo.mjs';

const require = createRequire(import.meta.url);
const { chromium, devices } = require('playwright');
const here = dirname(fileURLToPath(import.meta.url));
// VARIANT=velo : la version « atelier vélo », tournée sur l'Atelier Rayon Vert
const bike = process.env.VARIANT === 'velo';
const scenes = bike ? bikeScenes : carScenes;
const OUT = resolve(here, bike ? 'out/clips-velo' : 'out/clips');
mkdirSync(OUT, { recursive: true });

export const config = {
  base: process.env.BASE_URL || 'http://localhost:4200',
  api: process.env.API_URL || 'http://localhost:8080/api',
  mail: process.env.MAIL_CATCHER_URL || 'http://localhost:4599',
  password: process.env.DEMO_PASSWORD || 'Test1234!',
  owner: process.env.OWNER_EMAIL || (bike ? 'demo.velo@monpetitatelier.fr' : 'demo@monpetitatelier.fr'),
  client: process.env.CLIENT_EMAIL || (bike ? 'lea.martin@example.com' : 'camille.durand@example.com'),
  slug: process.env.GARAGE_SLUG || (bike ? 'atelier-rayon-vert' : 'garage-des-tilleuls'),
};

const FORMATS = {
  desktop: { ctx: { viewport: { width: 1152, height: 648 }, deviceScaleFactor: 1920 / 1152 }, size: { width: 1920, height: 1080 } },
  mobile: { ctx: { ...devices['iPhone 13'], deviceScaleFactor: 2 }, size: { width: 780, height: 1328 } },
};

const wanted = process.argv.slice(2);
const browser = await chromium.launch({ args: ['--lang=fr-FR'] });
for (const scene of scenes) {
  if (wanted.length && !wanted.includes(scene.name)) continue;
  const fmt = FORMATS[scene.format];
  const ctx = await browser.newContext({ ...fmt.ctx, locale: 'fr-FR', timezoneId: 'Europe/Paris' });
  await ctx.addInitScript(() => {
    localStorage.setItem('cookiesNoticeAck', new Date().toISOString());
    localStorage.setItem('pwa_install_dismissed', String(Date.now()));
  });
  await ctx.addInitScript(CURSOR_SCRIPT, { touch: scene.format === 'mobile' });
  const page = await ctx.newPage();
  const h = human(page);
  const tools = { page, h, config, ctx, api, login: (email) => login(page, email) };
  let stop;
  try {
    await scene.prepare?.(tools);
    stop = await startRecording(page, resolve(here, 'out/frames', (bike ? 'velo-' : '') + scene.name), fmt.size);
    await h.sleep(400);
    await scene.play(tools);
    await h.sleep(scene.tail ?? 900);
    const info = await stop(resolve(OUT, `${scene.name}.mp4`));
    console.log(`✅ ${scene.name} — ${info.seconds.toFixed(1)} s, ${info.frames} images`);
  } catch (e) {
    await page.screenshot({ path: resolve(OUT, `${scene.name}-ERREUR.png`) }).catch(() => {});
    console.log(`❌ ${scene.name} — ${e.message.split('\n')[0]}`);
    if (stop) await stop(resolve(OUT, `${scene.name}-ERREUR.mp4`)).catch(() => {});
  }
  await ctx.close();
}
await browser.close();

async function api(email) {
  const res = await fetch(`${config.api}/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password: config.password }) });
  const body = await res.json();
  const get = async (path) => (await fetch(`${config.api}/${path}`, { headers: { Authorization: `Bearer ${body.token}` } })).json();
  return { get, garageId: body.garageId };
}

async function login(page, email) {
  await page.goto(`${config.base}/login`);
  await page.fill('input[type=email]', email);
  await page.fill('input[type=password]', config.password);
  await page.click('button[type=submit]');
  await page.waitForURL(u => !u.toString().includes('/login'), { timeout: 15000 });
  await page.waitForLoadState('networkidle').catch(() => {});
}
