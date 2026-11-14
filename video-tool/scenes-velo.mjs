// Les plans de la vidéo « atelier vélo », tournés sur l'Atelier Rayon Vert (VARIANT=velo).
import { scenes as carScenes, readOtp, nextWorkingDay, saveBookedEmail } from './scenes.mjs';

const carScene = (name) => carScenes.find(s => s.name === name);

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
      await h.moveTo('#anonBikeType');
      await page.selectOption('#anonBikeType', 'CITY');
      await h.sleep(300);
      await h.type('#anonBrand', 'Gazelle', { delay: 45 });
      await h.type('#anonModel', 'Ultimate C8', { delay: 45 });
      const serial = `GZ${100000 + Math.floor(Math.random() * 900000)}`;
      await h.type('#anonSerial', serial, { delay: 45 });
      await h.click('button[type=submit]');
      await h.settle(300);
      await h.type('#firstName', 'Chloé', { delay: 40 });
      await h.type('#lastName', 'Bernard', { delay: 40 });
      const email = `chloe.bernard.${Date.now().toString(36)}@example.com`;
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
      const chloe = page.locator('.dash-attention__item', { hasText: 'Chloé' }).first();
      await chloe.evaluate(el => el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
      await h.sleep(700);
      await h.click(chloe, { after: 300 });
      await h.settle(800);
      await h.click(page.locator('.apdt-primary-action'), { after: 300 });
      const ok = page.getByRole('button', { name: /^Confirmer$/ }).last();
      if (await ok.isVisible().catch(() => false)) await h.click(ok, { after: 300 });
      await h.settle(1500);
    },
  },
  {
    // Julien arrive pour sa crevaison : PV d'entrée sur le téléphone, sans kilométrage ni carburant
    name: 'reception',
    format: 'mobile',
    async prepare({ page, config, login, h, api }) {
      await login(config.owner);
      const { get, garageId } = await api(config.owner);
      const vehicles = await get(`garages/${garageId}/vehicles?size=100`);
      const bike = (vehicles.content || vehicles).find(v => JSON.stringify(v).includes('Riverside'));
      await page.goto(`${config.base}/vehicles/${bike.id}/reception?type=ENTRY`);
      await h.settle(1200);
    },
    async play({ page, h }) {
      await h.sleep(600);
      await h.click(page.getByRole('button', { name: /Suivant/ }), { after: 500 });
      await h.settle(300);
      await h.click(page.locator('.category-header', { hasText: 'Roues' }), { after: 400 });
      const tyre = page.locator('.checklist-item', { hasText: 'Pneu AR' });
      await tyre.scrollIntoViewIfNeeded();
      await h.click(tyre.getByRole('button', { name: 'Endommagé' }), { after: 300 });
      await h.type(tyre.locator('input[type=text]'), 'Crevaison, pneu à plat', { delay: 45 });
      await h.sleep(400);
      await h.click(page.getByRole('button', { name: /Suivant/ }), { after: 600 });
      await h.settle(300);
      await h.scroll(300, { duration: 900 });
      await h.sleep(400);
      await h.click(page.locator('.btn-submit'), { after: 300 });
      await page.waitForURL(u => !u.toString().includes('/reception?'), { timeout: 15000 });
      await h.settle(1400);
    },
  },
  {
    ...carScene('inspection'),
    async prepare({ page, config, login, h, api }) {
      await login(config.owner);
      const { get, garageId } = await api(config.owner);
      const orders = await get(`garages/${garageId}/repair-orders?size=100`);
      const list = (orders.content || orders).filter(o => o.status === 'IN_PROGRESS');
      const or = list.find(o => JSON.stringify(o).includes('Moustache')) || list[0];
      await page.goto(`${config.base}/repair-orders/${or.id}/inspection`);
      await h.settle(1200);
    },
  },
  carScene('devis-client'),
  carScene('facture'),
  carScene('portail'),
  // Plans des vidéos courtes « réservation » et « devis et factures »
  carScene('agenda'),
  carScene('lien-reservation'),
  carScene('email-confirmation'),
  { ...carScene('devis'), client: 'Yanis Cherif' },
  carScene('paiement'),
  // Plans de la vidéo « espace client »
  carScene('client-accueil'),
  carScene('client-suivi'),
  { ...carScene('client-message'), message: 'Merci ! Je peux passer récupérer le vélo vers 18 h ?' },
  carScene('client-factures'),
];
