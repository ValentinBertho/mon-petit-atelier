// Les plans, dans l'ordre du film. `format` : desktop (fenêtre de navigateur) ou mobile (téléphone).
import { readFileSync, writeFileSync, mkdirSync } from 'fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';

// L'adresse du client qui réserve, gardée pour le plan « e-mail de confirmation »
const STATE_DIR = resolve(dirname(fileURLToPath(import.meta.url)), 'out');
export const saveBookedEmail = (config, email) => {
  mkdirSync(STATE_DIR, { recursive: true });
  writeFileSync(resolve(STATE_DIR, `reservation-${config.slug}.json`), JSON.stringify({ email }));
};
const bookedEmail = (config) => JSON.parse(readFileSync(resolve(STATE_DIR, `reservation-${config.slug}.json`), 'utf8')).email;
export const nextWorkingDay = (offset) => {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  while (d.getDay() === 0) d.setDate(d.getDate() + 1);
  return d.toISOString().slice(0, 10);
};

export const scenes = [
  {
    name: 'reservation',
    format: 'mobile',
    async prepare({ page, config, h }) {
      await page.goto(`${config.base}/garage/${config.slug}`);
      await h.settle(1200);
    },
    async play({ page, h, config }) {
      await h.scroll(260, { duration: 1100 });
      await h.sleep(500);
      await h.scroll(-260, { duration: 700 });
      await h.click(page.getByRole('button', { name: 'Prendre rendez-vous' }).first());
      await h.settle(500);
      await h.click(page.locator('.svc-card').first());
      await h.settle(400);
      // Premier jour ouvré qui propose un créneau
      for (let offset = 2; offset < 16; offset++) {
        await page.locator('#date-input').fill(nextWorkingDay(offset));
        await page.locator('#date-input').dispatchEvent('change');
        await page.locator('.slots-grid, .no-slots').first().waitFor();
        if (await page.locator('.slot-btn').count() >= 4) break;
      }
      await page.locator('#date-input').blur();
      await h.sleep(600);
      await h.click(page.locator('.slot-btn').nth(2));
      await h.click(page.getByRole('button', { name: /Continuer|Suivant/ }));
      await h.settle(300);
      const L = () => 'ABCDEFGHJKLMNPRSTVWXYZ'[Math.floor(Math.random() * 22)];
      const plate = `${L()}${L()}-${100 + Math.floor(Math.random() * 900)}-${L()}${L()}`;
      await h.type('#registrationNumber', plate, { delay: 45 });
      await h.type('#vehicleBrand', 'Renault', { delay: 45 });
      await h.type('#vehicleModel', 'Clio V', { delay: 45 });
      await h.click('button[type=submit]');
      await h.settle(300);
      await h.type('#firstName', 'Léa', { delay: 40 });
      await h.type('#lastName', 'Martin', { delay: 40 });
      const email = `lea.martin.${Date.now().toString(36)}@example.com`;
      saveBookedEmail(config, email);
      await h.type('#email', email, { delay: 20 });
      await h.type('#phone', '06 12 34 56 78', { delay: 35 });
      await h.click('input[name=rgpdConsent]');
      await h.click('button[type=submit]');
      await page.waitForURL(/\/book\/otp$/);
      await h.settle(300);
      const code = await readOtp(config, email);
      await h.type('#otpInput', code, { delay: 110 });
      await h.click(page.getByRole('button', { name: 'Confirmer le rendez-vous' }));
      await page.getByRole('heading', { name: 'Rendez-vous confirmé !' }).waitFor();
      await h.sleep(1600);
    },
  },
  {
    name: 'tableau-de-bord',
    format: 'desktop',
    async prepare({ page, config, login, h }) {
      await login(config.owner);
      await page.goto(`${config.base}/dashboard`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      const rows = page.locator('.dash-attention__item');
      await h.moveTo({ x: 700, y: 260 });
      for (let i = 0; i < 2; i++) { await h.moveTo(rows.nth(i), { duration: 500 }); await h.sleep(450); }
      await h.click(page.locator('.dash-attention__more'), { after: 500 });
      const lea = page.locator('.dash-attention__item', { hasText: 'Léa' }).first();
      await lea.evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
      await h.sleep(700);
      await h.click(lea, { after: 300 });
      await h.settle(800);
      await h.click(page.locator('.apdt-primary-action'), { after: 300 });
      const ok = page.getByRole('button', { name: /^Confirmer$/ }).last();
      if (await ok.isVisible().catch(() => false)) await h.click(ok, { after: 300 });
      await h.settle(1500);
    },
  },
  {
    name: 'agenda',
    format: 'desktop',
    async prepare({ page, config, login, h }) {
      await login(config.owner);
      await page.goto(`${config.base}/appointments`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      const all = page.locator('.wk-appt');
      const wide = [];
      for (let i = 0; i < await all.count(); i++) {
        const b = await all.nth(i).boundingBox();
        if (b && b.width > 90 && b.y > 150 && b.y + 30 < page.viewportSize().height) wide.push(all.nth(i));
      }
      await h.moveTo({ x: 900, y: 420 });
      for (const block of wide.slice(0, 3)) { await h.moveTo(block, { duration: 550 }); await h.sleep(400); }
      if (wide.length) await h.click(wide[wide.length > 1 ? 1 : 0], { after: 2000 });
    },
  },
  {
    name: 'inspection',
    format: 'mobile',
    async prepare({ page, config, login, h, api }) {
      await login(config.owner);
      const { get, garageId } = await api(config.owner);
      const orders = await get(`garages/${garageId}/repair-orders?size=100`);
      const or = (orders.content || orders).find(o => o.status === 'IN_PROGRESS');
      await page.goto(`${config.base}/repair-orders/${or.id}/inspection`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.click(page.getByRole('button', { name: /Mode flashcard/ }), { after: 700 });
      const label = { GREEN: /Bon état/, ORANGE: /Surveiller/, RED: /Attention/ };
      // On rejoue le constat déjà saisi dans le jeu de démonstration, point par point
      const current = () => page.evaluate(() => {
        const c = window.ng.getComponent(document.querySelector('app-inspection-report'));
        return c.flashcardMode ? { status: c.flashcardItem?.status, i: c.flashcardIndex, n: c.items.length } : null;
      });
      let last = -1;
      for (let guard = 0; guard < 30; guard++) {
        const st = await current();
        if (!st) break;
        if (guard && st.i === last) break;
        last = st.i;
        const status = st.status || 'GREEN';
        await h.click(page.locator('.flashcard-actions').getByRole('button', { name: label[status] }), { after: status === 'GREEN' ? 500 : 900 });
        if (status !== 'GREEN') await h.click(page.locator('.flashcard-nav button').last(), { after: 500 });
        else if ((await current())?.i === st.i) await h.click(page.locator('.flashcard-nav button').last(), { after: 500 });
      }
      await h.settle(400);
      await h.scroll(500, { duration: 1500 });
      await h.sleep(900);
    },
  },
  {
    name: 'devis-client',
    format: 'mobile',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace/devis`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.click(page.locator('.cp-q-card:has(.badge-SENT) a').first(), { after: 300 });
      await h.settle(700);
      await h.sleep(500);
      await h.click(page.locator('.cp-action-card .btn-success'), { after: 700 });
      const box = await page.locator('canvas').first().boundingBox();
      const pts = [];
      for (let i = 0; i <= 40; i++) {
        const t = i / 40;
        pts.push({ x: box.x + box.width * (0.15 + 0.7 * t), y: box.y + box.height * (0.55 - 0.25 * Math.sin(t * Math.PI * 3) * (1 - t * 0.5)) });
      }
      await h.moveTo(pts[0], { duration: 400 });
      await page.mouse.down();
      for (const p of pts) { await page.mouse.move(p.x, p.y); await h.sleep(18); }
      await page.mouse.up();
      await h.sleep(400);
      await h.click(page.getByRole('button', { name: 'Confirmer' }), { after: 1800 });
    },
  },
  {
    name: 'facture',
    format: 'desktop',
    async prepare({ page, config, login, h, api }) {
      await login(config.owner);
      const { get, garageId } = await api(config.owner);
      const orders = await get(`garages/${garageId}/repair-orders?size=100`);
      const or = (orders.content || orders).find(o => o.status === 'COMPLETED');
      await page.goto(`${config.base}/repair-orders/${or.id}`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.moveTo({ x: 700, y: 400 }, { duration: 600 });
      await h.click(page.getByRole('button', { name: /Créer la facture/ }), { after: 300 });
      await page.waitForURL(/\/invoices\//);
      await h.settle(900);
      await h.moveTo({ x: 1000, y: 420 }, { duration: 700 });
      await h.click(page.getByRole('button', { name: /Émettre la facture/ }), { after: 400 });
      const confirm = page.getByRole('button', { name: /Confirmer|Émettre|Oui/ }).last();
      if (await confirm.isVisible().catch(() => false)) await h.click(confirm, { after: 400 });
      await h.settle(2200);
    },
  },
  {
    name: 'portail',
    format: 'mobile',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace`);
      await h.settle(1200);
    },
    async play({ page, h, config }) {
      await h.scroll(450, { duration: 1400 });
      await h.sleep(500);
      await h.click(page.locator('a[href*="/mon-espace/vehicules"]').last(), { after: 300 });
      await h.settle(700);
      const health = page.locator('.cp-health').first();
      if (await health.count()) { await health.scrollIntoViewIfNeeded(); }
      await h.sleep(1800);
    },
  },
  {
    // Le lien de réservation et l'affiche QR code à imprimer, dans les Paramètres
    name: 'lien-reservation',
    format: 'desktop',
    async prepare({ page, config, login, h }) {
      await login(config.owner);
      await page.goto(`${config.base}/settings/garage`);
      await page.locator('.public-url-box').waitFor();
      // Tourné en local : on affiche (et on met dans le QR code) l'adresse de production
      await page.evaluate((slug) => {
        const c = window.ng.getComponent(document.querySelector('app-garage-settings'));
        Object.defineProperty(c, 'publicUrl', { get: () => `https://www.monpetitatelier.app/garage/${slug}` });
        window.ng.applyChanges(c);
      }, config.slug);
      await h.settle(900);
    },
    async play({ page, h }) {
      await page.locator('.public-url-box').evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
      await h.sleep(1000);
      await h.moveTo(page.locator('.public-url-value'), { duration: 700 });
      await h.sleep(500);
      await h.click(page.locator('.public-url-box button'), { after: 700 });
      await page.locator('.qr-poster-card').evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
      await h.sleep(1200);
      await h.moveTo(page.locator('.qr-poster-card__qr'), { duration: 700 });
      await h.sleep(700);
      await h.moveTo(page.getByRole('button', { name: /Télécharger l'affiche/ }), { duration: 600 });
      await h.sleep(900);
    },
  },
  {
    // Le client qui vient de réserver reçoit la confirmation du garage (e-mail lu dans le faux service d'e-mail)
    name: 'email-confirmation',
    format: 'mobile',
    async prepare({ page, config }) {
      const to = bookedEmail(config);
      let mail;
      for (let i = 0; i < 40 && !mail; i++) {
        const list = await (await fetch(`${config.mail}/emails?to=${encodeURIComponent(to)}`)).json();
        // Le dernier envoyé : celui de la confirmation par le garage
        mail = list.reverse().find(e => /^Confirmation de votre rendez-vous/.test(e.subject));
        if (!mail) await new Promise(r => setTimeout(r, 500));
      }
      if (!mail) throw new Error(`e-mail de confirmation introuvable pour ${to}`);
      await page.setContent(mail.html, { waitUntil: 'networkidle' });
      await page.waitForTimeout(500);
    },
    async play({ h }) {
      await h.sleep(1400);
      await h.scroll(380, { duration: 1600 });
      await h.sleep(1600);
    },
  },
  {
    // Un devis fait en quelques clics : client, véhicule, deux lignes du catalogue
    name: 'devis',
    format: 'desktop',
    client: 'Marc Le Gall',
    async prepare({ page, config, login, h }) {
      await login(config.owner);
      await page.goto(`${config.base}/quotes/new`);
      await page.locator('.ss-input').waitFor();
      await h.settle(900);
    },
    async play({ page, h }) {
      await h.type(page.locator('.ss-input'), this.client.split(' ').pop().slice(0, 4), { delay: 90 });
      await h.sleep(300);
      await h.click(page.locator('.ss-item', { hasText: this.client }).first(), { after: 500 });
      await page.locator('.qf-vehicle-card:not(.qf-vehicle-card--new)').first().waitFor();
      await h.click(page.locator('.qf-vehicle-card:not(.qf-vehicle-card--new)').first(), { after: 500 });
      const catalog = page.locator('select.catalog-select').last();
      await catalog.evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'start' }));
      await h.sleep(800);
      for (const n of [1, 2]) {
        await h.moveTo(catalog, { duration: 450 });
        await catalog.selectOption({ index: n });
        await h.sleep(300);
        await h.click(page.locator('.catalog-add-btn').last(), { after: 600 });
      }
      await h.scroll(250, { duration: 800 });
      await h.sleep(500);
      await h.click(page.locator('.qf-sidebar .qf-submit-btn'), { after: 300 });
      // Le devis enregistré apparaît en brouillon dans la liste : on l'ouvre et on l'envoie
      await page.waitForURL(/\/quotes$/);
      await h.settle(900);
      await h.click(page.locator('tr', { hasText: this.client }).filter({ hasText: 'Brouillon' }).first(), { after: 900 });
      await h.click(page.getByRole('button', { name: /^\s*Envoyer\s*$/ }).first(), { after: 300 });
      await h.settle(2200);
    },
  },
  {
    // La facture échue avec acompte : le reste est encaissé
    name: 'paiement',
    format: 'desktop',
    async prepare({ page, config, login, h, api }) {
      await login(config.owner);
      const { get, garageId } = await api(config.owner);
      const invoices = await get(`garages/${garageId}/invoices?size=100`);
      const inv = (invoices.content || invoices).find(i => i.status === 'PARTIALLY_PAID');
      await page.goto(`${config.base}/invoices/${inv.id}`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.moveTo({ x: 470, y: 520 }, { duration: 700 });
      await h.sleep(700);
      await h.click(page.getByRole('button', { name: /Solder la facture/ }), { after: 800 });
      const method = page.locator('select:visible').last();
      if (await method.isVisible().catch(() => false)) {
        await h.moveTo(method, { duration: 400 });
        const opts = await method.locator('option').allTextContents();
        const i = opts.findIndex(o => /Virement/i.test(o));
        if (i >= 0) await method.selectOption({ index: i });
        await h.sleep(500);
      }
      await h.click(page.getByRole('button', { name: 'Solder et marquer payée' }), { after: 400 });
      await h.settle(2200);
    },
  },

  // ── Plans de la vidéo « espace client », tournés sur téléphone avec le compte du client ──
  {
    name: 'client-accueil',
    format: 'mobile',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace`);
      await h.settle(1200);
    },
    async play({ h }) {
      await h.sleep(900);
      await h.scroll(420, { duration: 1500 });
      await h.sleep(700);
      await h.scroll(420, { duration: 1300 });
      await h.sleep(900);
    },
  },
  {
    // La réparation en cours : avancement et détail des travaux
    name: 'client-suivi',
    format: 'mobile',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace/reparations`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.sleep(500);
      await h.click(page.locator('a[href*="/mon-espace/reparations/"]').first(), { after: 300 });
      await page.waitForURL(/\/mon-espace\/reparations\/[0-9a-f-]{36}$/);
      await h.settle(1000);
      await h.moveTo({ x: 190, y: 420 }, { duration: 500 });
      await h.scroll(330, { duration: 1300 });
      await h.sleep(1000);
      await h.scroll(450, { duration: 1300 });
      await h.sleep(1000);
    },
  },
  {
    // Une question au garage, depuis la fiche du rendez-vous
    name: 'client-message',
    format: 'mobile',
    message: 'Merci ! Je peux passer récupérer la voiture vers 18 h ?',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace/rendez-vous`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.click(page.locator('.cp-apt-card').first(), { after: 300 });
      await page.waitForURL(/\/mon-espace\/rendez-vous\/[0-9a-f-]{36}$/);
      await h.settle(900);
      const box = page.locator('textarea').first();
      await box.evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
      await h.sleep(1200);
      await h.type(box, this.message, { delay: 40 });
      await h.click(page.getByRole('button', { name: 'Envoyer le message' }), { after: 400 });
      await h.settle(900);
      // Le message envoyé arrive en bas du fil, qui défile dans son propre cadre
      await page.locator('.cp-messages-container').evaluate(el => el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' }));
      await h.sleep(1600);
    },
  },
  {
    // Ses factures, toujours à portée de main
    name: 'client-factures',
    format: 'mobile',
    async prepare({ page, config, login, h }) {
      await login(config.client);
      await page.goto(`${config.base}/mon-espace/documents`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.sleep(500);
      await h.click(page.locator('.status-tab', { hasText: 'Factures' }), { after: 700 });
      await h.click(page.locator('a.cp-doc-row').first(), { after: 300 });
      await page.waitForURL(/\/mon-espace\/factures\/[0-9a-f-]{36}$/);
      await h.settle(1000);
      await h.moveTo({ x: 190, y: 420 }, { duration: 500 });
      await h.scroll(700, { duration: 1700 });
      await h.sleep(1300);
    },
  },
];

export async function readOtp(config, hint) {
  const match = (hint || '').match(/[\w.+-]+@example\.com/);
  const to = match?.[0];
  for (let i = 0; i < 40; i++) {
    const res = await fetch(`${config.mail}/emails${to ? `?to=${encodeURIComponent(to)}` : ''}`);
    const emails = await res.json();
    const html = emails.reverse().map(e => e.html).find(x => /otp-code/.test(x));
    const code = html?.match(/class="otp-code">\s*(\d{6})/)?.[1];
    if (code) return code;
    await new Promise(r => setTimeout(r, 500));
  }
  throw new Error('code de réservation introuvable');
}
