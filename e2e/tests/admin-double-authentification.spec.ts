import { createHmac } from 'node:crypto';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { Page, expect, request, test } from '@playwright/test';
import { API_URL, PASSWORD, skipCookieNotice } from './helpers';

/** Second compte ADMIN du DataSeeder : le premier reste libre pour les essais à la main. */
const ADMIN = 'admin@test.com';

/**
 * La clé n'est montrée qu'à la première connexion. On la garde de côté pour qu'une seconde
 * exécution sur la même base (nouvel essai en CI, relance en local) puisse encore se connecter.
 */
const STATE_FILE = join(tmpdir(), 'mpa-e2e-admin-totp.json');
type TotpState = { secret: string; lastStep: number };
const saveState = (state: TotpState) => writeFileSync(STATE_FILE, JSON.stringify(state));

/** Code TOTP (RFC 6238 : HMAC-SHA1, pas de 30 s, 6 chiffres), comme une application d'authentification. */
function totp(base32Secret: string, step: number): string {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const char of base32Secret.replace(/[\s=]/g, '').toUpperCase()) {
    bits += alphabet.indexOf(char).toString(2).padStart(5, '0');
  }
  const key = Buffer.from((bits.match(/.{8}/g) ?? []).map(byte => parseInt(byte, 2)));
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(step));
  const hash = createHmac('sha1', key).update(counter).digest();
  const offset = hash[hash.length - 1] & 0x0f;
  return ((hash.readUInt32BE(offset) & 0x7fffffff) % 1_000_000).toString().padStart(6, '0');
}

const currentStep = () => Math.floor(Date.now() / 30_000);

/** Attend que `step` entre dans la fenêtre acceptée par le serveur (pas courant ± 1). */
async function waitForStep(step: number): Promise<void> {
  await expect.poll(currentStep, { timeout: 70_000, intervals: [1_000] }).toBeGreaterThanOrEqual(step - 1);
}

async function submitPassword(page: Page): Promise<void> {
  await skipCookieNotice(page);
  await page.goto('/login');
  await page.locator('input[type=email]').fill(ADMIN);
  await page.locator('input[type=password]').fill(PASSWORD);
  await page.locator('button[type=submit]').click();
  await expect(page.getByLabel('Code de vérification')).toBeVisible();
}

async function submitCode(page: Page, code: string): Promise<void> {
  await page.getByLabel('Code de vérification').fill(code);
  await page.getByRole('button', { name: 'Valider le code' }).click();
}

test.describe('Administrateur : le mot de passe ne suffit pas', () => {
  test('associe son application, entre avec un code, et un code ne sert qu\'une fois', async ({ page, browser }) => {
    test.setTimeout(180_000);
    // Le mot de passe seul n'ouvre aucune session : ni jeton ni cookie.
    const anonymous = await request.newContext();
    const passwordOnly = await anonymous.post(`${API_URL}/auth/login`, { data: { email: ADMIN, password: PASSWORD } });
    const body = await passwordOnly.json();
    expect(body.mfaRequired).toBe(true);
    expect(body.token ?? null).toBeNull();
    expect(passwordOnly.headers()['set-cookie'] ?? '').not.toContain('jwt=');
    await anonymous.dispose();

    // Première connexion : l'écran montre la clé à saisir dans l'application
    await submitPassword(page);
    let state: TotpState;
    if (await page.locator('.mfa-secret').isVisible()) {
      state = { secret: (await page.locator('.mfa-secret').innerText()).trim(), lastStep: 0 };
    } else {
      expect(existsSync(STATE_FILE), 'compte déjà associé par une exécution précédente : clé introuvable').toBeTruthy();
      state = JSON.parse(readFileSync(STATE_FILE, 'utf8'));
    }
    const secret = state.secret;

    // Un pas déjà utilisé (par une exécution précédente) est refusé : on prend le premier libre.
    // Le serveur accepte le pas courant et ses deux voisins.
    const firstStep = Math.max(currentStep(), state.lastStep + 1);
    await waitForStep(firstStep);
    saveState({ secret, lastStep: firstStep });
    await submitCode(page, totp(secret, firstStep));
    await expect(page).toHaveURL(/\/admin\/dashboard/);
    await expect(page.getByRole('heading', { name: 'Tableau de bord administrateur' })).toBeVisible();

    await page.goto('/admin/garages');
    await expect(page.getByText('Garage Martin').first()).toBeVisible();

    // Connexion suivante, autre navigateur : plus de clé affichée, seulement le code
    const second = await (await browser.newContext()).newPage();
    await submitPassword(second);
    await expect(second.locator('.mfa-secret')).toHaveCount(0);

    // Le code qui vient de servir est refusé
    await submitCode(second, totp(secret, firstStep));
    await expect(second.getByRole('alert')).toContainText('Code incorrect');
    await expect(second).toHaveURL(/\/login/);

    // Le code suivant ouvre la session (on attend qu'il entre dans la fenêtre acceptée)
    const nextStep = firstStep + 1;
    await waitForStep(nextStep);
    saveState({ secret, lastStep: nextStep });
    await submitCode(second, totp(secret, nextStep));
    await expect(second).toHaveURL(/\/admin\/dashboard/);
    await second.context().close();
  });
});
