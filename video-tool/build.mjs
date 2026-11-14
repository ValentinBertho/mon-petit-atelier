// Monte la vidéo à partir des plans tournés par record.mjs.
//   node build.mjs   → out/mon-petit-atelier-presentation.mp4
// Musique facultative : MUSIC=chemin/vers/musique.mp3 node build.mjs
import { createRequire } from 'module';
import { mkdirSync, existsSync, writeFileSync } from 'fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';
import { execFileSync } from 'child_process';
import { W, H, LAYOUT, frameHtml, captionHtml, cardHtml } from './lib/graphics.mjs';
import { startRecording } from './lib/recorder.mjs';

const require = createRequire(import.meta.url);
const { chromium } = require('playwright');
const here = dirname(fileURLToPath(import.meta.url));
const OUT = resolve(here, 'out');
const GFX = resolve(OUT, 'gfx');
mkdirSync(GFX, { recursive: true });
const FPS = 30;
const FADE = 0.5; // durée des fondus entre plans

// VARIANT=velo : la version « atelier vélo » (plans de out/clips-velo, tournés par VARIANT=velo node record.mjs)
const bike = process.env.VARIANT === 'velo';
const CLIPS = resolve(OUT, bike ? 'clips-velo' : 'clips');

// Le film : chaque plan = un clip, des tronçons accélérés [début, fin, vitesse], et son texte.
const CAR_FILM = [
  { card: 'intro', lines: ['Mon Petit <span>Atelier</span>', 'La gestion des ateliers indépendants, enfin simple', 'Auto · Moto · Vélo'], duration: 4 },
  { clip: 'reservation', format: 'mobile', cuts: [[0.3, 12, 1.6], [12, 30, 3], [30, 40, 1.4]],
    kicker: 'Réservation en ligne', title: 'Vos clients réservent, 24&nbsp;h/24', sub: 'Prestation, créneau, véhicule : c\'est confirmé, sans un coup de fil.' },
  { clip: 'tableau-de-bord', format: 'desktop', cuts: [[0.3, 99, 1.15]],
    kicker: 'Tableau de bord', title: 'Chaque matin, l\'essentiel', sub: 'Tout ce qui attend une action. La réservation de Léa ? Confirmée en un clic.' },
  { clip: 'agenda', format: 'desktop', cuts: [[0.3, 99, 1.45]],
    kicker: 'Agenda', title: 'Toute la semaine d\'un coup d\'œil', sub: 'Rendez-vous en ligne et au comptoir, au même endroit.' },
  { clip: 'inspection', format: 'mobile', cuts: [[0.3, 99, 2.2]],
    kicker: 'À l\'atelier', title: 'L\'inspection, point par point', sub: 'Vert, orange, rouge : saisi sur le téléphone, sous le capot.' },
  { clip: 'devis-client', format: 'mobile', cuts: [[0.3, 99, 1.2]],
    kicker: 'Devis', title: 'Accepté et signé du bout du doigt', sub: 'Le client reçoit son devis et le signe depuis son téléphone.' },
  { clip: 'facture', format: 'desktop', cuts: [[0.3, 99, 1.1]],
    kicker: 'Facturation', title: 'De l\'ordre de réparation à la facture', sub: 'Numérotée, avec les mentions légales, au format Factur-X.' },
  { clip: 'portail', format: 'mobile', cuts: [[0.3, 99, 1]],
    kicker: 'Espace client', title: 'Vos clients suivent tout', sub: 'Rendez-vous, réparations, documents et points à surveiller.' },
  { card: 'outro', lines: ['Mon Petit <span>Atelier</span>', 'Rendez-vous, réparations, devis, factures : tout au même endroit', 'monpetitatelier.app'], duration: 4.5 },
];

const BIKE_FILM = [
  { card: 'intro', lines: ['Mon Petit <span>Atelier</span>', 'La gestion des ateliers vélo, enfin simple', 'Révisions · Réparations · VAE · Cargos'], duration: 4 },
  { clip: 'reservation', format: 'mobile', cuts: [[0.3, 12, 1.9], [12, 32, 3.2], [32, 42, 1.5]],
    kicker: 'Réservation en ligne', title: 'Vos clients réservent, 24&nbsp;h/24', sub: 'Prestation, créneau, type de vélo : c\'est confirmé, sans un coup de fil.' },
  { clip: 'tableau-de-bord', format: 'desktop', cuts: [[0.3, 99, 1.15]],
    kicker: 'Tableau de bord', title: 'Chaque matin, l\'essentiel', sub: 'La pièce du cargo en retard, la transmission à facturer, la réservation de Chloé à confirmer.' },
  { clip: 'reception', format: 'mobile', cuts: [[0.3, 99, 1.9]],
    kicker: 'Accueil du vélo', title: 'Le PV d\'entrée, au comptoir', sub: 'Cadre, roues, freins, transmission : l\'état du vélo noté avant l\'intervention.' },
  { clip: 'inspection', format: 'mobile', cuts: [[0.3, 99, 2.9]],
    kicker: 'À l\'atelier', title: 'L\'inspection, point par point', sub: 'Chaîne, freins, batterie du VAE : vert, orange ou rouge, sur le téléphone.' },
  { clip: 'devis-client', format: 'mobile', cuts: [[0.3, 99, 1.2]],
    kicker: 'Devis', title: 'Accepté et signé du bout du doigt', sub: 'Le client reçoit son devis et le signe depuis son téléphone.' },
  { clip: 'facture', format: 'desktop', cuts: [[0.3, 99, 1.1]],
    kicker: 'Facturation', title: 'De l\'ordre de réparation à la facture', sub: 'Numérotée, avec les mentions légales, au format Factur-X.' },
  { clip: 'portail', format: 'mobile', cuts: [[0.3, 99, 1]],
    kicker: 'Espace client', title: 'Le carnet de santé du vélo', sub: 'Vos clients voient ce qui est à surveiller, et reviennent chez vous.' },
  { card: 'outro', lines: ['Mon Petit <span>Atelier</span>', 'Pensé aussi pour les ateliers vélo', 'monpetitatelier.app'], duration: 4.5 },
];

// Vidéos courtes par module (≈ 45 s) : FILM=reservation ou FILM=commercial, avec ou sans VARIANT=velo
const BOOKING_FILM = (b) => [
  { card: 'intro', lines: ['Mon Petit <span>Atelier</span>', 'La réservation en ligne', b ? 'Pour les ateliers vélo' : 'Pour les garages indépendants'], duration: 3.5 },
  { clip: 'lien-reservation', format: 'desktop', cuts: [[0.3, 99, 1.95]],
    kicker: 'Votre page de réservation', title: 'Un lien et une affiche, prêts à partager', sub: 'Sur votre site, vos réseaux, ou au comptoir avec le QR code.' },
  { clip: 'reservation', format: 'mobile', cuts: b ? [[0.3, 12, 2.1], [12, 32, 3.6], [32, 42, 1.7]] : [[0.3, 12, 1.9], [12, 30, 3.4], [30, 43, 1.7]],
    kicker: 'Côté client', title: 'Il réserve en deux minutes, 24&nbsp;h/24', sub: b ? 'Prestation, créneau, type de vélo, puis un code reçu par e-mail.' : 'Prestation, créneau, véhicule, puis un code reçu par e-mail.' },
  { clip: 'tableau-de-bord', format: 'desktop', cuts: [[0.3, 99, 1.65]],
    kicker: 'Côté atelier', title: 'La demande vous attend', sub: `La réservation ${b ? 'de Chloé' : 'de Léa'} arrive dans « À traiter ». Confirmée en un clic.` },
  { clip: 'email-confirmation', format: 'mobile', cuts: [[0.3, 99, 1.1]],
    kicker: 'Côté client', title: 'Le client est prévenu', sub: 'E-mail de confirmation, puis un rappel avant le rendez-vous.' },
  { clip: 'agenda', format: 'desktop', cuts: [[0.3, 99, 1.4]],
    kicker: 'Agenda', title: 'Toute la semaine d\'un coup d\'œil', sub: 'Rendez-vous en ligne et au comptoir, au même endroit.' },
  { card: 'outro', lines: ['Mon Petit <span>Atelier</span>', 'Moins de coups de fil, plus de temps à l\'atelier', 'monpetitatelier.app'], duration: 4 },
];

const COMMERCIAL_FILM = (b) => [
  { card: 'intro', lines: ['Mon Petit <span>Atelier</span>', 'Devis et factures', b ? 'Pour les ateliers vélo' : 'Pour les garages indépendants'], duration: 3.5 },
  { clip: 'devis', format: 'desktop', cuts: [[0.3, 99, 1.75]],
    kicker: 'Devis', title: 'Un devis en quelques clics', sub: b ? 'Le client, son vélo, les pièces du catalogue : prêt et envoyé.' : 'Le client, son véhicule, les pièces du catalogue : prêt et envoyé.' },
  { clip: 'devis-client', format: 'mobile', cuts: [[0.3, 99, 1.2]],
    kicker: 'Côté client', title: 'Accepté et signé du bout du doigt', sub: 'Le client signe depuis son téléphone. Vous êtes prévenu aussitôt.' },
  { clip: 'facture', format: 'desktop', cuts: [[0.3, 99, 1.1]],
    kicker: 'Facture', title: 'De l\'ordre de réparation à la facture', sub: 'Numérotée, avec les mentions légales, au format Factur-X.' },
  { clip: 'paiement', format: 'desktop', cuts: [[0.3, 99, 1.25]],
    kicker: 'Règlements', title: 'Acomptes et soldes suivis', sub: 'Chaque règlement daté, avec son mode de paiement. Le reste à payer toujours à jour.' },
  { card: 'outro', lines: ['Mon Petit <span>Atelier</span>', 'Du devis au règlement, sans ressaisie', 'monpetitatelier.app'], duration: 4 },
];

const CLIENT_FILM = (b) => [
  { card: 'intro', lines: ['Mon Petit <span>Atelier</span>', 'L\'espace client', b ? 'Ce que vivent les clients de votre atelier vélo' : 'Ce que vivent les clients de votre garage'], duration: 3.5 },
  { clip: 'client-accueil', format: 'mobile', cuts: [[0.3, 99, 1.45]],
    kicker: 'Espace client', title: 'Tout au même endroit, sans mot de passe', sub: 'Le client se connecte par un lien reçu par e-mail : rendez-vous, réparations, factures.' },
  { clip: 'client-suivi', format: 'mobile', cuts: [[0.3, 99, 1.45]],
    kicker: 'Suivi', title: 'Il suit la réparation en direct', sub: b ? 'Où en est son vélo, et le détail des travaux, sans appeler l\'atelier.' : 'Où en est sa voiture, et le détail des travaux, sans appeler le garage.' },
  { clip: 'client-message', format: 'mobile', cuts: [[0.3, 99, 1.9]],
    kicker: 'Messages', title: 'Une question ? Il vous écrit', sub: 'La discussion reste attachée au rendez-vous, vous êtes prévenu.' },
  { clip: 'devis-client', format: 'mobile', cuts: [[0.3, 99, 1.4]],
    kicker: 'Devis', title: 'Il accepte et signe du bout du doigt', sub: 'Plus besoin de passer à l\'atelier pour donner son accord.' },
  { clip: 'client-factures', format: 'mobile', cuts: [[0.3, 99, 1.45]],
    kicker: 'Documents', title: 'Ses factures, toujours à portée de main', sub: 'Devis, ordres de réparation et factures, à consulter ou télécharger en PDF.' },
  { clip: 'portail', format: 'mobile', cuts: [[0.3, 99, 1]],
    kicker: 'Carnet de santé', title: b ? 'Ce qu\'il faut surveiller sur son vélo' : 'Ce qu\'il faut surveiller sur sa voiture', sub: 'Les points relevés à l\'inspection. Une bonne raison de revenir chez vous.' },
  { card: 'outro', lines: ['Mon Petit <span>Atelier</span>', 'Des clients mieux informés, moins de coups de fil', 'monpetitatelier.app'], duration: 4 },
];

const FILMS = {
  presentation: bike ? BIKE_FILM : CAR_FILM,
  reservation: BOOKING_FILM(bike),
  commercial: COMMERCIAL_FILM(bike),
  client: CLIENT_FILM(bike),
};
const filmName = process.env.FILM || 'presentation';
const FILM = FILMS[filmName];
if (!FILM) throw new Error(`FILM inconnu : ${filmName} (presentation, reservation, commercial ou client)`);
// Préfixe des fichiers intermédiaires, pour que deux films ne s'écrasent pas
const TAG = `${filmName === 'presentation' ? '' : filmName + '-'}${bike ? 'velo-' : ''}`;
const SEG = resolve(OUT, TAG ? `segments-${TAG.replace(/-$/, '')}` : 'segments');
mkdirSync(SEG, { recursive: true });

const ff = (args) => execFileSync('ffmpeg', ['-y', '-loglevel', 'error', ...args], { stdio: 'inherit' });
const probe = (f) => parseFloat(execFileSync('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', f]).toString());

// 1. Habillage
const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: W, height: H }, deviceScaleFactor: 1 });
const page = await ctx.newPage();
async function renderPng(html, file) {
  await page.setContent(html, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.screenshot({ path: file, omitBackground: true });
}
await renderPng(frameHtml('desktop'), resolve(GFX, 'frame-desktop.png'));
await renderPng(frameHtml('mobile'), resolve(GFX, 'frame-mobile.png'));
for (const [i, s] of FILM.entries()) {
  if (s.clip) await renderPng(captionHtml(s.format, s), resolve(GFX, `caption-${TAG}${i}.png`));
}
// Cartons animés
for (const [i, s] of FILM.entries()) {
  if (!s.card) continue;
  await page.setContent('<html><body style="background:#F4EFE7"></body></html>');
  const stop = await startRecording(page, resolve(OUT, 'frames', `card-${TAG}${i}`), { width: W, height: H });
  await page.setContent(cardHtml({ logoPath: resolve(here, '../front/src/assets/images/logo.png'), lines: s.lines, kind: s.card }), { waitUntil: 'networkidle' });
  await page.waitForTimeout(s.duration * 1000);
  await stop(resolve(GFX, `card-${TAG}${i}.mp4`));
}
await browser.close();

// 2. Un segment par plan, en 1920×1080
const segments = [];
for (const [i, s] of FILM.entries()) {
  const out = resolve(SEG, `${String(i).padStart(2, '0')}.mp4`);
  if (s.card) {
    const src = resolve(GFX, `card-${TAG}${i}.mp4`);
    const len = probe(src);
    ff(['-ss', String(Math.max(0, len - s.duration)), '-i', src, '-t', String(s.duration), '-vf', `fps=${FPS},format=yuv420p`, '-c:v', 'libx264', '-crf', '16', out]);
  } else {
    const src = resolve(CLIPS, `${s.clip}.mp4`);
    if (!existsSync(src)) throw new Error(`plan manquant : ${src} (lancer record.mjs)`);
    const len = probe(src);
    const L = LAYOUT[s.format].screen;
    const parts = s.cuts.map(([a, b, speed]) => [a, Math.min(b, len), speed]).filter(([a, b]) => b > a);
    const chain = parts.map(([a, b, speed], k) => `[0:v]trim=${a}:${b},setpts=(PTS-STARTPTS)/${speed}[p${k}]`).join(';');
    const concat = `${parts.map((_, k) => `[p${k}]`).join('')}concat=n=${parts.length}:v=1:a=0,fps=${FPS},scale=${L.w}:${L.h}:flags=lanczos[v]`;
    const filter = `${chain};${concat};` +
      `color=c=#F4EFE7:s=${W}x${H}:r=${FPS}[bg];[bg][v]overlay=${L.x}:${L.y}:shortest=1[a];` +
      `[a][1:v]overlay=0:0:shortest=1[b];` +
      `[2:v]format=rgba,fade=in:st=0.25:d=0.6:alpha=1[cap];[b][cap]overlay=shortest=1:x=0:y='if(lt(t,0.25),24,if(lt(t,0.85),24*(1-(t-0.25)/0.6),0))'[o];[o]format=yuv420p`;
    ff(['-i', src, '-loop', '1', '-i', resolve(GFX, `frame-${s.format}.png`), '-loop', '1', '-i', resolve(GFX, `caption-${TAG}${i}.png`),
      '-filter_complex', filter, '-shortest', '-c:v', 'libx264', '-crf', '16', '-preset', 'medium', '-r', String(FPS), out]);
  }
  segments.push(out);
  console.log(`✅ plan ${i} — ${probe(out).toFixed(1)} s`);
}

// 3. Enchaînement en fondus
const durations = segments.map(probe);
let filter = '', last = '[0:v]', offset = 0;
for (let k = 1; k < segments.length; k++) {
  offset += durations[k - 1] - FADE;
  const label = k === segments.length - 1 ? '[vout]' : `[x${k}]`;
  filter += `${last}[${k}:v]xfade=transition=fade:duration=${FADE}:offset=${offset.toFixed(3)}${label};`;
  last = label;
}
const total = durations.reduce((a, b) => a + b, 0) - FADE * (segments.length - 1);
const finalName = filmName === 'presentation'
  ? (bike ? 'mon-petit-atelier-velo.mp4' : 'mon-petit-atelier-presentation.mp4')
  : `mon-petit-atelier-${filmName}-${bike ? 'velo' : 'auto'}.mp4`;
const final = resolve(OUT, finalName);
const inputs = segments.flatMap(f => ['-i', f]);
const music = process.env.MUSIC;
if (music) {
  filter += `[${segments.length}:a]atrim=0:${total},afade=t=in:d=1,afade=t=out:st=${total - 2.5}:d=2.5,volume=${process.env.MUSIC_VOLUME || 0.8}[aout]`;
  ff([...inputs, '-i', music, '-filter_complex', filter, '-map', '[vout]', '-map', '[aout]', '-c:v', 'libx264', '-crf', '18', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', final]);
} else {
  ff([...inputs, '-filter_complex', filter.replace(/;$/, ''), '-map', '[vout]', '-c:v', 'libx264', '-crf', '18', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', final]);
}
console.log(`🎬 ${final} — ${total.toFixed(1)} s`);
