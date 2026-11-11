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
//   DEMO_PASSWORD (def. Test1234!)
//   OWNER_EMAIL / ADMIN_EMAIL / CYCLE_EMAIL / CLIENT_EMAIL
// =============================================================================

import { chromium, devices } from 'playwright';
import { fileURLToPath } from 'url';
import { dirname, resolve } from 'path';
import { mkdirSync } from 'fs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const OUT = resolve(__dirname, '../front/public-docs/captures');
mkdirSync(OUT, { recursive: true });

const BASE = process.env.BASE_URL || 'http://localhost:4200';
const PASSWORD = process.env.DEMO_PASSWORD || 'Test1234!';
const EMAILS = {
  owner: process.env.OWNER_EMAIL || 'pierre.martin@monpetitatelier.fr',
  admin: process.env.ADMIN_EMAIL || 'admin@monpetitatelier.fr',
  cycle: process.env.CYCLE_EMAIL || 'cycle@test.com',
  client: process.env.CLIENT_EMAIL || 'marie.dupont@email.fr',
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

// Va sur une liste, clique le 1er lien vers un détail, capture
async function captureFirstDetail(ctx, { file, listPath, hrefContains }) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}${listPath}`, { waitUntil: 'domcontentloaded' });
  await settle(page);
  const link = page.locator(`a[href*="${hrefContains}"]`).first();
  await link.waitFor({ state: 'visible', timeout: 8000 });
  await link.click();
  await settle(page);
  await shot(page, file);
  await page.close();
}

// Récupère le 1er id d'un type d'entité depuis sa liste
async function firstId(ctx, listPath, hrefContains) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}${listPath}`, { waitUntil: 'domcontentloaded' });
  await settle(page);
  const href = await page.locator(`a[href*="${hrefContains}"]`).first().getAttribute('href');
  await page.close();
  const m = href && href.match(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i);
  return m ? m[0] : null;
}

async function newContext(browser, { mobile = false } = {}) {
  return browser.newContext(mobile ? { ...MOBILE } : { viewport: DESKTOP });
}

async function login(ctx, email) {
  const page = await ctx.newPage();
  await page.goto(`${BASE}/login`, { waitUntil: 'domcontentloaded' });
  await page.fill('#login-email', email);
  await page.fill('#login-password', PASSWORD);
  await page.click('.login-submit');
  await page.waitForURL((u) => !u.pathname.endsWith('/login'), { timeout: 20000 }).catch(() => {});
  await settle(page);
  await page.close();
}

// ── Main ─────────────────────────────────────────────────────────────────────
const browser = await chromium.launch();

console.log(`\n📸 Captures vers ${OUT}\n   App : ${BASE}\n`);

// --- Public (sans authentification) ---
console.log('• Pages publiques');
{
  const ctx = await newContext(browser);
  await safe('02-login', () => captureRoute(ctx, route('02-login.png', '/login')));
  await safe('00-inscription', () => captureRoute(ctx, route('00-inscription.png', '/inscription')));
  await safe('01-hero', () => captureRoute(ctx, route('01-hero.png', '/')));
  await ctx.close();
}

// --- Garage owner (atelier AUTO) ---
console.log('• Espace propriétaire (atelier auto)');
const owner = await newContext(browser);
await login(owner, EMAILS.owner);
{
  // Lien public du garage (slug récupéré via l'API avec le token du owner)
  let slug = null;
  await safe('slug', async () => {
    const tmp = await owner.newPage();
    await tmp.goto(`${BASE}/dashboard`, { waitUntil: 'domcontentloaded' });
    const user = JSON.parse(await tmp.evaluate(() => localStorage.getItem('auth_user')));
    const token = await tmp.evaluate(() => localStorage.getItem('auth_token'));
    const res = await tmp.request.get(`${BASE}/api/garages/${user.garageId}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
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
    route('11-settings-hours.png', '/settings/closure-days'),
    route('11-settings-mechanics.png', '/settings/mechanics'),
    route('11-settings-automations.png', '/settings/automations'),
  ]) {
    await safe(r.file, () => captureRoute(owner, r));
  }

  // Détails (clic sur le 1er élément de la liste)
  await safe('04-appointments-detail', () => captureFirstDetail(owner, { file: '04-appointments-detail.png', listPath: '/appointments/list', hrefContains: '/appointments/' }));
  await safe('05-client-detail', () => captureFirstDetail(owner, { file: '05-client-detail.png', listPath: '/clients', hrefContains: '/clients/' }));
  await safe('06-vehicle-detail', () => captureFirstDetail(owner, { file: '06-vehicle-detail.png', listPath: '/vehicles', hrefContains: '/vehicles/' }));
  await safe('07-or-detail', () => captureFirstDetail(owner, { file: '07-or-detail.png', listPath: '/repair-orders', hrefContains: '/repair-orders/' }));
  await safe('08-quote-detail', () => captureFirstDetail(owner, { file: '08-quote-detail.png', listPath: '/quotes', hrefContains: '/quotes/' }));
  await safe('08-invoice-detail', () => captureFirstDetail(owner, { file: '08-invoice-detail.png', listPath: '/invoices', hrefContains: '/invoices/' }));

  // Rapport d'inspection + PV réception AUTO (via l'id du 1er véhicule / OR)
  await safe('07-or-inspection', async () => {
    const id = await firstId(owner, '/repair-orders', '/repair-orders/');
    if (!id) throw new Error('aucun OR');
    await captureRoute(owner, route('07-or-inspection.png', `/repair-orders/${id}/inspection`));
  });
  await safe('06-reception-auto', async () => {
    const id = await firstId(owner, '/vehicles', '/vehicles/');
    if (!id) throw new Error('aucun véhicule');
    await captureRoute(owner, route('06-reception-auto.png', `/vehicles/${id}/reception`));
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
}

// --- Atelier CYCLE (PV réception cycle) ---
console.log('• Espace propriétaire (atelier cycle)');
await safe('06-reception-cycle', async () => {
  const ctx = await newContext(browser);
  await login(ctx, EMAILS.cycle);
  const id = await firstId(ctx, '/vehicles', '/vehicles/');
  if (!id) throw new Error('aucun véhicule cycle');
  await captureRoute(ctx, route('06-reception-cycle.png', `/vehicles/${id}/reception`));
  await ctx.close();
});

// --- Administration plateforme ---
console.log('• Administration');
{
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
}

// --- Portail client ---
console.log('• Portail client');
await safe('portail', async () => {
  const ctx = await newContext(browser);
  await login(ctx, EMAILS.client);
  await captureRoute(ctx, route('09-portal-home.png', '/mon-espace'));
  await captureRoute(ctx, route('09-portal-documents.png', '/mon-espace/documents'));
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
    const id = await firstId(m, '/vehicles', '/vehicles/');
    if (!id) throw new Error('aucun véhicule');
    await captureRoute(m, route('13-mobile-reception.png', `/vehicles/${id}/reception`));
  });
  await m.close();
}

await owner.close();
await browser.close();

console.log(`\n✨ Terminé — ${pass} capture(s), ${skip} ignorée(s).`);
console.log('   Captures à faire à la main (interactions/PDF) : voir docs/captures/CAPTURES-A-REALISER.md');
console.log('   → 03-accueil-rapide, 08-invoice-actions, 06-reception-moto, 10-garage-qr,');
console.log('     07-or-pdf / 08-quote-pdf / 08-invoice-pdf, 02-first-connection, onboarding wizard.\n');
