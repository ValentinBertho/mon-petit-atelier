// =============================================================================
// Génération automatique des captures de documentation.
//
//   1. Lancer l'app en local :   docker compose up --build
//   2. cd captures-tool && npm install
//   3. npm run capture
//
// Les PNG sont écrits dans ../front/public-docs/captures/ aux noms attendus par les docs.
// Chaque capture est isolée (try/catch) : une erreur n'interrompt pas le reste.
//
// Variables d'env optionnelles :
//   BASE_URL (def. http://localhost:4200)
//   API_URL  (def. BASE_URL + /api ; mettre http://localhost:8080/api avec `ng serve`)
//   DEMO_PASSWORD (def. Test1234!)
//   OWNER_EMAIL / ADMIN_EMAIL / CYCLE_EMAIL / CLIENT_EMAIL / BIKE_EMAIL / BIKE_CLIENT_EMAIL
//   ONLY=velo : seulement les captures de l'atelier vélo de démonstration (velo-*.png)
// =============================================================================

import { chromium, devices } from 'playwright';
import { fileURLToPath } from 'url';
import { dirname, resolve } from 'path';
import { mkdirSync, mkdtempSync, writeFileSync, renameSync, rmSync } from 'fs';
import { tmpdir } from 'os';
import { execFileSync } from 'child_process';

const __dirname = dirname(fileURLToPath(import.meta.url));
const OUT = resolve(__dirname, '../front/public-docs/captures');
mkdirSync(OUT, { recursive: true });

const BASE = process.env.BASE_URL || 'http://localhost:4200';
const API = process.env.API_URL || `${BASE}/api`;
const PASSWORD = process.env.DEMO_PASSWORD || 'Test1234!';
const EMAILS = {
  owner: process.env.OWNER_EMAIL || 'demo@monpetitatelier.fr',
  admin: process.env.ADMIN_EMAIL || 'admin@monpetitatelier.fr',
  cycle: process.env.CYCLE_EMAIL || 'cycle@test.com',
  bike: process.env.BIKE_EMAIL || 'demo.velo@monpetitatelier.fr',
  bikeClient: process.env.BIKE_CLIENT_EMAIL || 'lea.martin@example.com',
  client: process.env.CLIENT_EMAIL || 'camille.durand@example.com',
};

const DESKTOP = { width: 1440, height: 900 };
const MOBILE = devices['iPhone 13'];

let pass = 0, skip = 0;

// ── Helpers ──────────────────────────────────────────────────────────────────
async function settle(page) {
  await page.waitForLoadState('networkidle').catch(() => {});
  await page.waitForTimeout(900); // laisser les animations/chargements finir
}

async function shot(page, file) {
  await page.screenshot({ path: resolve(OUT, file), animations: 'disabled' });
  console.log(`  ✅ ${file}`);
  pass++;
}

// Capture d'un seul élément de la page (carte, section)
async function shotElement(locator, file) {
  await locator.waitFor({ state: 'visible', timeout: 8000 });
  await locator.scrollIntoViewIfNeeded();
  await locator.screenshot({ path: resolve(OUT, file), animations: 'disabled' });
  console.log(`  ✅ ${file}`);
  pass++;
}

// Capture de la zone verticale comprise entre deux éléments (sur toute la largeur du premier)
async function shotBetween(page, from, to, file, padding = 12) {
  await from.waitFor({ state: 'visible', timeout: 8000 });
  await from.scrollIntoViewIfNeeded();
  const a = await from.boundingBox();
  const b = await to.boundingBox();
  const parent = await from.locator('xpath=..').boundingBox();
  const x = Math.max(0, parent.x - padding);
  const y = Math.max(0, a.y - padding);
  await page.screenshot({
    path: resolve(OUT, file),
    animations: 'disabled',
    clip: { x, y, width: parent.width + padding * 2, height: b.y - a.y },
  });
  console.log(`  ✅ ${file}`);
  pass++;
}

// Ouvre un onglet des Paramètres (/settings/garage) par son libellé
async function openSettingsTab(ctx, label) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}/settings/garage`, { waitUntil: 'domcontentloaded' });
  await settle(page);
  await page.locator('.settings-nav-item', { hasText: label }).first().click();
  await settle(page);
  return page;
}

// PDF généré par l'API → PNG de la 1re page (outil pdftoppm, paquet poppler-utils)
async function pdfShot(ctx, url, file) {
  const res = await ctx.request.get(url);
  if (!res.ok()) throw new Error(`GET PDF → ${res.status()}`);
  const dir = mkdtempSync(resolve(tmpdir(), 'mpa-pdf-'));
  try {
    writeFileSync(resolve(dir, 'doc.pdf'), await res.body());
    execFileSync('pdftoppm', ['-png', '-f', '1', '-l', '1', '-singlefile', '-scale-to-x', '1000', '-scale-to-y', '-1',
      resolve(dir, 'doc.pdf'), resolve(dir, 'page')]);
    renameSync(resolve(dir, 'page.png'), resolve(OUT, file));
  } catch (e) {
    if (e.code === 'ENOENT') throw new Error('pdftoppm introuvable (installer poppler-utils)');
    throw e;
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
  console.log(`  ✅ ${file}`);
  pass++;
}

// Accueil de l'assistant de démarrage, rejoué sur un atelier déjà configuré : l'API est trompée
// pour dire « pas encore fait ». Les étapes suivantes ne sont pas capturées : dans la série complète,
// le bouton « Commencer » restait sans effet, et seul l'accueil sert aux guides.
async function onboardingShot(ctx, garageId) {
  const page = await ctx.newPage();
  await page.route(`${API}/garages/${garageId}`, async (r) => {
    if (r.request().method() !== 'GET') return r.abort();
    const res = await r.fetch();
    return r.fulfill({ response: res, json: { ...(await res.json()), onboardingCompleted: false } });
  });
  await page.goto(`${BASE}/onboarding`, { waitUntil: 'domcontentloaded' });
  await settle(page);
  await shot(page, '00-onboarding-wizard-1.png');
  await page.close();
}

async function safe(label, fn) {
  try {
    await fn();
  } catch (e) {
    console.log(`  ⏭️  SKIP ${label} — ${e.message.split('\n')[0]}`);
    skip++;
  }
}

// Capture d'une route simple
function route(file, path, { mobile = false } = {}) {
  return { file, path, mobile };
}

async function captureRoute(ctx, { file, path }) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}${path}`, { waitUntil: 'domcontentloaded' });
  await settle(page);
  await shot(page, file);
  await page.close();
}

// Les listes ne portent pas de liens <a> vers les fiches : les éléments à montrer sont choisis
// par l'API (la requête du contexte joint le cookie de session), en préférant un statut parlant.
async function apiItems(ctx, garageId, resource) {
  const sep = resource.includes('?') ? '&' : '?';
  const res = await ctx.request.get(`${API}/garages/${garageId}/${resource}${sep}page=0&size=100`);
  if (!res.ok()) throw new Error(`GET ${resource} → ${res.status()}`);
  const json = await res.json();
  return Array.isArray(json) ? json : json.content || [];
}

async function pickId(ctx, garageId, resource, preferredStatuses = []) {
  const items = await apiItems(ctx, garageId, resource);
  for (const status of preferredStatuses) {
    const hit = items.find((i) => i.status === status);
    if (hit) return hit.id;
  }
  if (!items.length) throw new Error(`aucun élément pour ${resource}`);
  return items[0].id;
}

async function garageIdOf(ctx) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
  const user = JSON.parse(await page.evaluate(() => localStorage.getItem('auth_user')));
  await page.close();
  return user.garageId;
}

async function newContext(browser, { mobile = false } = {}) {
  const ctx = await browser.newContext({
    ...(mobile ? MOBILE : { viewport: DESKTOP }),
    locale: 'fr-FR',
    timezoneId: 'Europe/Paris',
  });
  // Bandeau cookies et pop-up d'installation déjà vus : ils masqueraient le bas des écrans
  await ctx.addInitScript(() => {
    try {
      localStorage.setItem('cookiesNoticeAck', new Date().toISOString());
      localStorage.setItem('pwa_install_dismissed', Date.now().toString());
    } catch (e) { /* stockage indisponible */ }
  });
  return ctx;
}

async function login(ctx, email) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}/login`, { waitUntil: 'domcontentloaded' });
  await page.fill('#login-email', email);
  await page.fill('#login-password', PASSWORD);
  await page.click('.login-submit');
  await page.waitForURL((u) => !u.pathname.endsWith('/login'), { timeout: 20000 }).catch(() => {});
  await settle(page);
  // Compte ADMIN : la double authentification demande un code TOTP après le mot de passe.
  const stillOnLogin = page.url().endsWith('/login');
  await page.close();
  if (stillOnLogin) {
    throw new Error(`connexion de ${email} non aboutie (compte admin : démarrer l'API avec ADMIN_MFA_ENABLED=false)`);
  }
}

// ── Main ─────────────────────────────────────────────────────────────────────
const browser = await chromium.launch();

console.log(`\n📸 Captures vers ${OUT}\n   App : ${BASE}\n`);

const ONLY_BIKE = process.env.ONLY === 'velo';
if (!ONLY_BIKE) {

// --- Public (sans authentification) ---
console.log('• Pages publiques');
{
  const ctx = await newContext(browser);
  await safe('02-login', () => captureRoute(ctx, route('02-login.png', '/login')));
  await safe('00-inscription', () => captureRoute(ctx, route('00-inscription.png', '/inscription')));
  await safe('01-hero', () => captureRoute(ctx, route('01-hero.png', '/')));
  // Première connexion : le lien reçu par e-mail porte un jeton, simulé ici
  await safe('02-first-connection', async () => {
    const page = await ctx.newPage();
    await page.route(`${API}/auth/validate-token/**`, (r) =>
      r.fulfill({ json: { valid: true, userFirstName: 'Julien', userEmail: 'julien@garage-des-tilleuls.fr' } }));
    await page.goto(`${BASE}/auth/first-connection?token=exemple`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shot(page, '02-first-connection.png');
    await page.close();
  });
  await ctx.close();
}

// --- Garage owner (atelier AUTO) ---
console.log('• Espace propriétaire (atelier auto)');
const owner = await newContext(browser);
await login(owner, EMAILS.owner);
{
  // Lien public du garage. Le jeton de session est dans un cookie httpOnly : la requête
  // passe par le contexte du navigateur, qui le joint d'office.
  let slug = null;
  await safe('slug', async () => {
    const tmp = await owner.newPage();
    await tmp.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    const user = JSON.parse(await tmp.evaluate(() => localStorage.getItem('auth_user')));
    const res = await owner.request.get(`${API}/garages/${user.garageId}`);
    if (!res.ok()) throw new Error(`GET /garages → ${res.status()}`);
    slug = (await res.json()).slug;
    await tmp.close();
  });

  for (const r of [
    route('03-dashboard.png', '/dashboard'),
    route('12-day-overview.png', '/jour'),
    route('04-appointments-list.png', '/appointments/list'),
    route('04-appointments-planning.png', '/appointments'),
    route('04-appointments-form.png', '/appointments/new'),
    route('05-clients-list.png', '/clients'),
    route('05-client-form.png', '/clients/new'),
    route('06-vehicle-list.png', '/vehicles'),
    route('06-vehicle-form.png', '/vehicles/new'),
    route('07-or-list.png', '/repair-orders'),
    route('07-or-form.png', '/repair-orders/new'),
    route('08-quotes-list.png', '/quotes'),
    route('08-quote-form.png', '/quotes/new'),
    route('08-invoice-list.png', '/invoices'),
    route('11-settings-garage.png', '/settings/garage'),
    route('11-settings-availabilities.png', '/settings/availabilities'),
    route('11-settings-hours.png', '/settings/availabilities'),
    route('11-settings-closures.png', '/settings/closure-days'),
    route('11-settings-mechanics.png', '/settings/mechanics'),
    route('11-settings-automations.png', '/settings/automations'),
  ]) {
    await safe(r.file, () => captureRoute(owner, r));
  }

  const garageId = await garageIdOf(owner);

  await safe('00-onboarding-wizard-1', () => onboardingShot(owner, garageId));

  // Fiches détail : un élément au statut le plus parlant
  const details = [
    ['04-appointments-detail.png', 'appointments', 'appointments?paginated=true', ['CONFIRMED', 'PENDING']],
    ['05-client-detail.png', 'clients', 'clients', []],
    ['06-vehicle-detail.png', 'vehicles', 'vehicles', []],
    ['07-or-detail.png', 'repair-orders', 'repair-orders', ['IN_PROGRESS', 'WAITING_PARTS', 'COMPLETED']],
    ['08-quote-detail.png', 'quotes', 'quotes', ['ACCEPTED', 'SENT']],
    ['08-invoice-detail.png', 'invoices', 'invoices', ['PARTIALLY_PAID', 'PAID', 'ISSUED']],
  ];
  for (const [file, path, resource, statuses] of details) {
    await safe(file, async () => {
      const id = await pickId(owner, garageId, resource, statuses);
      await captureRoute(owner, route(file, `/${path}/${id}`));
    });
  }

  // Rapport d'inspection + PV réception AUTO
  await safe('07-or-inspection', async () => {
    const id = await pickId(owner, garageId, 'repair-orders', ['IN_PROGRESS', 'WAITING_PARTS', 'COMPLETED']);
    await captureRoute(owner, route('07-or-inspection.png', `/repair-orders/${id}/inspection`));
  });
  await safe('06-reception-auto', async () => {
    const id = await pickId(owner, garageId, 'vehicles');
    await captureRoute(owner, route('06-reception-auto.png', `/vehicles/${id}/reception`));
  });

  // « À traiter aujourd'hui » (carte du tableau de bord)
  await safe('03-a-traiter', async () => {
    const page = await owner.newPage();
    await page.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shotElement(page.locator('.dash-attention').first(), '03-a-traiter.png');
    await page.close();
  });

  // Carnet de santé : véhicule qui a le plus de points à suivre
  await safe('06-vehicle-health', async () => {
    let best = null;
    for (const v of await apiItems(owner, garageId, 'vehicles')) {
      const res = await owner.request.get(`${API}/garages/${garageId}/vehicles/${v.id}/health`);
      if (!res.ok()) continue;
      const health = await res.json();
      const score = (health.openFindings || []).length * 10 + (health.mileageHistory || []).length;
      if ((health.openFindings || []).length && (!best || score > best.score)) best = { id: v.id, score };
    }
    if (!best) throw new Error('aucun véhicule avec des points à suivre');
    const page = await owner.newPage();
    await page.goto(`${BASE}/vehicles/${best.id}`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shotElement(page.locator('app-vehicle-health').first(), '06-vehicle-health.png');
    await page.close();
  });

  // Fiche client : bloc « Client professionnel » déplié
  await safe('05-client-pro', async () => {
    const page = await owner.newPage();
    await page.goto(`${BASE}/clients/new`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    const summary = page.locator('summary', { hasText: 'Client professionnel' }).first();
    await summary.click();
    await page.waitForTimeout(300);
    await shotElement(summary.locator('xpath=..'), '05-client-pro.png');
    await page.close();
  });

  // Paramètres : services, annuaire, journal d'activité
  await safe('11-settings-services', async () => {
    const page = await openSettingsTab(owner, 'Services');
    await shot(page, '11-settings-services.png');
    await page.close();
  });
  await safe('11-settings-annuaire', async () => {
    const page = await owner.newPage();
    await page.goto(`${BASE}/settings/garage`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    const from = page.locator('.form-section-title', { hasText: 'Annuaire des ateliers' }).first();
    const to = page.locator('.form-section-title', { hasText: 'Médiateur' }).first();
    await shotBetween(page, from, to, '11-settings-annuaire.png');
    await page.close();
  });
  await safe('11-settings-activity', async () => {
    const page = await openSettingsTab(owner, "Journal d'activité");
    await shot(page, '11-settings-activity.png');
    await page.close();
  });

  // Récap caisse (élément ciblé)
  await safe('12-recap-caisse', async () => {
    const page = await owner.newPage();
    await page.goto(`${BASE}/jour`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    const card = page.locator('.cash-card').first();
    await card.waitFor({ state: 'visible', timeout: 6000 });
    await card.screenshot({ path: resolve(OUT, '12-recap-caisse.png') });
    console.log('  ✅ 12-recap-caisse.png'); pass++;
    await page.close();
  });

  // Page publique du garage
  await safe('10-garage-page', async () => {
    if (!slug) throw new Error('slug indisponible');
    await captureRoute(owner, route('10-garage-page.png', `/garage/${slug}`));
  });

  // ── Captures autrefois faites à la main ──
  // Modale « Accueil rapide » : plaque d'un véhicule connu → client et véhicule retrouvés
  await safe('03-accueil-rapide', async () => {
    const plate = (await apiItems(owner, garageId, 'vehicles')).find((v) => v.registrationNumber)?.registrationNumber;
    if (!plate) throw new Error('aucune plaque');
    const page = await owner.newPage();
    await page.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await page.locator('button', { hasText: 'Accueil rapide' }).first().click();
    await page.fill('#quick-plate', plate);
    await page.locator('.quick-or-panel button.btn-primary').first().click();
    await settle(page);
    await shotElement(page.locator('.quick-or-panel').first(), '03-accueil-rapide.png');
    await page.close();
  });

  // Modale « Enregistrer le paiement » d'une facture émise non soldée
  await safe('08-invoice-actions', async () => {
    const id = await pickId(owner, garageId, 'invoices', ['PARTIALLY_PAID', 'ISSUED', 'SENT']);
    const page = await owner.newPage();
    await page.goto(`${BASE}/invoices/${id}`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await page.locator('.ord-primary-btn').first().click();
    await page.waitForTimeout(400);
    await shotElement(page.locator('.modal-content').first(), '08-invoice-actions.png');
    await page.close();
  });

  // Affiche de réservation avec son QR code (Paramètres > Informations)
  await safe('10-garage-qr', async () => {
    const page = await owner.newPage();
    await page.goto(`${BASE}/settings/garage`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shotElement(page.locator('.qr-section').first(), '10-garage-qr.png');
    await page.close();
  });

  // PDF (1re page) : facture émise, devis envoyé, OR en cours
  await safe('08-invoice-pdf', async () => {
    const id = await pickId(owner, garageId, 'invoices', ['PARTIALLY_PAID', 'PAID', 'ISSUED']);
    await pdfShot(owner, `${API}/garages/${garageId}/invoices/${id}/pdf`, '08-invoice-pdf.png');
  });
  await safe('08-quote-pdf', async () => {
    const id = await pickId(owner, garageId, 'quotes', ['SENT', 'ACCEPTED']);
    await pdfShot(owner, `${API}/garages/${garageId}/quotes/${id}/pdf`, '08-quote-pdf.png');
  });
  await safe('07-or-pdf', async () => {
    const id = await pickId(owner, garageId, 'repair-orders', ['IN_PROGRESS', 'COMPLETED']);
    await pdfShot(owner, `${API}/garages/${garageId}/repair-orders/${id}/pdf`, '07-or-pdf.png');
  });

  // Paramètres > Journal des e-mails
  await safe('11-settings-emails-log', async () => {
    const page = await openSettingsTab(owner, 'Journal des e-mails');
    await shot(page, '11-settings-emails-log.png');
    await page.close();
  });
}

// --- Atelier CYCLE (PV réception cycle) ---
console.log('• Espace propriétaire (atelier cycle)');
await safe('06-reception-cycle', async () => {
  const ctx = await newContext(browser);
  await login(ctx, EMAILS.cycle);
  const id = await pickId(ctx, await garageIdOf(ctx), 'vehicles');
  await captureRoute(ctx, route('06-reception-cycle.png', `/vehicles/${id}/reception`));
  await ctx.close();
});

// --- Administration plateforme ---
console.log('• Administration');
await safe('administration', async () => {
  const admin = await newContext(browser);
  await login(admin, EMAILS.admin);
  for (const r of [
    route('14-admin-dashboard.png', '/admin/dashboard'),
    route('14-admin-garages.png', '/admin/garages'),
    route('14-admin-users.png', '/admin/users'),
    route('14-admin-workshop-requests.png', '/admin/workshop-requests'),
    route('14-admin-communications.png', '/admin/communications'),
  ]) {
    await safe(r.file, () => captureRoute(admin, r));
  }
  // Détail garage (Gérer) → onglets Clients / Véhicules
  await safe('14-admin-garage-clients/vehicles', async () => {
    const page = await admin.newPage();
    await page.goto(`${BASE}/admin/garages`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await page.locator('a[href*="/admin/garages/"]').first().click(); // bouton "Gérer"
    await settle(page);
    await page.screenshot({ path: resolve(OUT, '14-admin-garage-clients.png') });
    console.log('  ✅ 14-admin-garage-clients.png'); pass++;
    const vehTab = page.getByRole('button', { name: /v[ée]hicule/i }).first();
    await vehTab.click();
    await settle(page);
    await page.screenshot({ path: resolve(OUT, '14-admin-garage-vehicles.png') });
    console.log('  ✅ 14-admin-garage-vehicles.png'); pass++;
    await page.close();
  });
  await admin.close();
});

// --- Portail client ---
console.log('• Portail client');
await safe('portail', async () => {
  const ctx = await newContext(browser);
  await login(ctx, EMAILS.client);
  await captureRoute(ctx, route('09-portal-home.png', '/mon-espace'));
  await captureRoute(ctx, route('09-portal-documents.png', '/mon-espace/documents'));
  await captureRoute(ctx, route('09-portal-vehicles.png', '/mon-espace/vehicules'));
  await ctx.close();
});

// --- Mobile ---
console.log('• Mobile');
{
  const m = await newContext(browser, { mobile: true });
  await login(m, EMAILS.owner);
  await safe('13-mobile-dashboard', () => captureRoute(m, route('13-mobile-dashboard.png', '/dashboard')));
  await safe('13-mobile-appointments', () => captureRoute(m, route('13-mobile-appointments.png', '/appointments/list')));
  await safe('13-mobile-reception', async () => {
    const id = await pickId(m, await garageIdOf(m), 'vehicles');
    await captureRoute(m, route('13-mobile-reception.png', `/vehicles/${id}/reception`));
  });
  await m.close();
}

await owner.close();
}

// --- Atelier vélo de démonstration « Atelier Rayon Vert » ---
console.log('• Atelier vélo de démonstration');
{
  const ctx = await newContext(browser);
  await login(ctx, EMAILS.bike);
  const garageId = await garageIdOf(ctx);
  const vehicles = await apiItems(ctx, garageId, 'vehicles');
  const lea = vehicles.find((v) => v.brand === 'Moustache') || vehicles[0];

  await safe('velo-dashboard', () => captureRoute(ctx, route('velo-dashboard.png', '/dashboard')));
  await safe('velo-a-traiter', async () => {
    const page = await ctx.newPage();
    await page.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shotElement(page.locator('.dash-attention').first(), 'velo-a-traiter.png');
    await page.close();
  });
  await safe('velo-liste', () => captureRoute(ctx, route('velo-liste.png', '/vehicles')));
  await safe('velo-fiche', () => captureRoute(ctx, route('velo-fiche.png', `/vehicles/${lea.id}`)));
  await safe('velo-carnet-sante', async () => {
    const page = await ctx.newPage();
    await page.goto(`${BASE}/vehicles/${lea.id}`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await shotElement(page.locator('app-vehicle-health').first(), 'velo-carnet-sante.png');
    await page.close();
  });
  await safe('velo-reception', () => captureRoute(ctx, route('velo-reception.png', `/vehicles/${lea.id}/reception`)));
  await safe('velo-or / velo-inspection', async () => {
    const id = await pickId(ctx, garageId, 'repair-orders', ['IN_PROGRESS']);
    await captureRoute(ctx, route('velo-or-detail.png', `/repair-orders/${id}`));
    await captureRoute(ctx, route('velo-inspection.png', `/repair-orders/${id}/inspection`));
  });
  await safe('velo-devis-pdf', async () => {
    const id = await pickId(ctx, garageId, 'quotes', ['SENT']);
    await pdfShot(ctx, `${API}/garages/${garageId}/quotes/${id}/pdf`, 'velo-devis-pdf.png');
  });
  // Pour les guides (version vélo) : planning, création d'un vélo, prestations, accueil rapide, facture
  await safe('velo-planning', () => captureRoute(ctx, route('velo-planning.png', '/appointments')));
  await safe('velo-formulaire', () => captureRoute(ctx, route('velo-formulaire.png', '/vehicles/new')));
  await safe('velo-prestations', async () => {
    const page = await openSettingsTab(ctx, 'Services');
    await shot(page, 'velo-prestations.png');
    await page.close();
  });
  await safe('velo-accueil-rapide', async () => {
    const page = await ctx.newPage();
    await page.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await page.locator('button', { hasText: 'Accueil rapide' }).first().click();
    await page.fill('#quick-plate', lea.brand);
    await page.locator('.quick-or-panel button.btn-primary').first().click();
    await settle(page);
    await shotElement(page.locator('.quick-or-panel').first(), 'velo-accueil-rapide.png');
    await page.close();
  });
  await safe('velo-facture-pdf', async () => {
    const id = await pickId(ctx, garageId, 'invoices', ['PARTIALLY_PAID', 'PAID', 'ISSUED']);
    await pdfShot(ctx, `${API}/garages/${garageId}/invoices/${id}/pdf`, 'velo-facture-pdf.png');
  });
  await safe('velo-page-atelier', async () => {
    const res = await ctx.request.get(`${API}/garages/${garageId}`);
    await captureRoute(ctx, route('velo-page-atelier.png', `/garage/${(await res.json()).slug}`));
  });
  await ctx.close();

  // Réservation sur téléphone, jusqu'à l'étape « Votre vélo »
  await safe('velo-reservation-mobile', async () => {
    const m = await newContext(browser, { mobile: true });
    const slug = 'atelier-rayon-vert';
    const page = await m.newPage();
    await page.goto(`${BASE}/garage/${slug}/book`, { waitUntil: 'domcontentloaded' });
    await settle(page);
    await page.locator('.svc-card').first().click();
    await settle(page);
    const dateInput = page.locator('#date-input');
    for (let offset = 2; offset < 16; offset++) {
      const day = new Date();
      day.setDate(day.getDate() + offset);
      if (day.getDay() === 0) continue;
      await dateInput.fill(day.toISOString().slice(0, 10));
      await dateInput.dispatchEvent('change');
      await page.locator('.slots-grid, .no-slots').first().waitFor({ timeout: 8000 });
      if ((await page.locator('.slot-btn').count()) > 0) break;
    }
    await page.locator('.slot-btn').nth(2).click();
    await page.getByRole('button', { name: /Continuer|Suivant/ }).click();
    await page.waitForURL(/\/book\/vehicle$/, { timeout: 15000 });
    await settle(page);
    await page.locator('#anonBikeType').selectOption('ELECTRIC');
    await page.locator('#anonBrand').fill('Gazelle');
    await page.locator('#anonModel').fill('Ultimate C380');
    await shot(page, 'velo-reservation-mobile.png');
    await m.close();
  });

  // Espace client de Léa : son vélo et les points à suivre
  await safe('velo-espace-client', async () => {
    const c = await newContext(browser, { mobile: true });
    await login(c, EMAILS.bikeClient);
    await captureRoute(c, route('velo-espace-client.png', '/mon-espace/vehicules'));
    await c.close();
  });
}

await browser.close();

console.log(`\n✨ Terminé — ${pass} capture(s), ${skip} ignorée(s).`);
console.log('   Reste à faire à la main : 06-reception-moto (pas de moto dans le jeu de démo).\n');
