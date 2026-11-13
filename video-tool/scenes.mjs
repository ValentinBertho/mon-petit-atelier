// Les plans, dans l'ordre du film. `format` : desktop (fenêtre de navigateur) ou mobile (téléphone).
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
