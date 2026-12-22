import { APIRequestContext, Page, expect, request } from '@playwright/test';

export const API_URL = process.env.E2E_API_URL ?? 'http://localhost:8080/api';
export const PASSWORD = process.env.E2E_PASSWORD ?? 'Test1234!';

/** Comptes créés par le DataSeeder (back/src/main/java/.../config/DataSeeder.java). */
export const OWNER = 'pierre.martin@monpetitatelier.fr';
export const MECHANIC = 'lucas.bernard@monpetitatelier.fr';
export const GARAGE_SLUG = 'garage-martin-fils';

/** Suffixe unique : les parcours tournent sur une base partagée et ne se marchent pas dessus. */
export const unique = () => `${Date.now().toString(36)}${Math.floor(Math.random() * 1000)}`;

export async function login(page: Page, email: string, password = PASSWORD): Promise<void> {
  await skipCookieNotice(page);
  await page.goto('/login');
  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.locator('button[type=submit]').click();
  await expect(page).not.toHaveURL(/\/login/);
}

/** Le bandeau cookies recouvre le bas de page : on le marque comme lu avant le chargement. */
export async function skipCookieNotice(page: Page): Promise<void> {
  await page.addInitScript(() => localStorage.setItem('cookiesNoticeAck', new Date().toISOString()));
}

/** Client API authentifié, pour préparer des données ou vérifier un effet sans passer par l'écran. */
export async function apiAs(email: string): Promise<{ api: APIRequestContext; garageId: string }> {
  const anonymous = await request.newContext();
  const response = await anonymous.post(`${API_URL}/auth/login`, { data: { email, password: PASSWORD } });
  expect(response.ok(), `connexion API de ${email}`).toBeTruthy();
  const body = await response.json();
  await anonymous.dispose();
  const api = await request.newContext({
    baseURL: `${API_URL}/`,
    extraHTTPHeaders: { Authorization: `Bearer ${body.token}` },
  });
  return { api, garageId: body.garageId };
}

export const MAIL_CATCHER_URL = process.env.E2E_MAIL_CATCHER_URL ?? 'http://localhost:4599';

/** Attend l'e-mail envoyé à `to` dont le sujet correspond, et renvoie son HTML. */
export async function waitForEmail(to: string, subject: RegExp, timeoutMs = 20_000): Promise<string> {
  const context = await request.newContext();
  const deadline = Date.now() + timeoutMs;
  try {
    while (Date.now() < deadline) {
      const response = await context.get(`${MAIL_CATCHER_URL}/emails?to=${encodeURIComponent(to)}`);
      const emails: Array<{ subject: string; html: string }> = await response.json();
      const match = emails.reverse().find(e => subject.test(e.subject));
      if (match) return match.html;
      await new Promise(r => setTimeout(r, 500));
    }
  } finally {
    await context.dispose();
  }
  throw new Error(`Aucun e-mail « ${subject} » reçu par ${to}`);
}

/**
 * Le médiateur de la consommation doit figurer sur les factures (art. L616-1) ; son absence ne
 * bloque pas l'émission.
 * Le seed en renseigne un ; sur une base où il manquerait, on le saisit comme le ferait le gérant
 * dans Paramètres > Médiateur.
 */
export async function ensureMediator(api: APIRequestContext, garageId: string): Promise<void> {
  const garage = await (await api.get(`garages/${garageId}`)).json();
  if (garage.mediatorName) return;
  const response = await api.put(`garages/${garageId}`, {
    data: { ...garage, mediatorName: 'CM2C', mediatorUrl: 'https://www.cm2c.net' },
  });
  expect(response.ok(), 'saisie du médiateur').toBeTruthy();
}
