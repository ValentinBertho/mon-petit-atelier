import { expect, test } from '@playwright/test';
import { MECHANIC, apiAs, login } from './helpers';

test.describe('Mécanicien : son travail, sans la caisse ni les réglages', () => {
  test('voit les OR et les RDV, mais ni les factures ni les paramètres', async ({ page }) => {
    await login(page, MECHANIC);

    const nav = page.getByRole('navigation').first();
    await expect(nav.getByRole('link', { name: 'Ordres de réparation' })).toBeVisible();
    await expect(nav.getByRole('link', { name: 'Factures' })).toHaveCount(0);
    await expect(nav.getByRole('link', { name: 'Paramètres' })).toHaveCount(0);

    await page.goto('/repair-orders');
    await expect(page).toHaveURL(/\/repair-orders$/);

    // Saisie directe de l'adresse : le garde du routeur le renvoie ailleurs
    await page.goto('/invoices');
    await expect(page).not.toHaveURL(/\/invoices/);
    await page.goto('/settings/garage');
    await expect(page).not.toHaveURL(/\/settings/);
  });

  test("l'API refuse les factures et la fiche atelier au mécanicien", async () => {
    const { api, garageId } = await apiAs(MECHANIC);
    expect((await api.get(`garages/${garageId}/repair-orders`)).status()).toBe(200);
    expect((await api.get(`garages/${garageId}/invoices`)).status()).toBe(403);
    expect((await api.put(`garages/${garageId}`, { data: { name: 'Piraté' } })).status()).toBe(403);
    await api.dispose();
  });
});
