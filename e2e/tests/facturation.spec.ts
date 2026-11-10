import { expect, test } from '@playwright/test';
import { OWNER, apiAs, login, unique } from './helpers';

test.describe('Gérant : du client à la facture émise', () => {
  test('crée un client, lui facture une prestation, émet la facture et télécharge le PDF', async ({ page }) => {
    const lastName = `Bout${unique()}`;
    await login(page, OWNER);

    // Client
    await page.goto('/clients/new');
    await page.locator('#firstName').fill('Camille');
    await page.locator('#lastName').fill(lastName);
    await page.locator('#email').fill(`${lastName.toLowerCase()}@exemple.test`);
    await page.locator('#phone').fill('06 12 34 56 78');
    await page.getByRole('button', { name: /Créer|Enregistrer/ }).last().click();
    await expect(page.getByText(lastName).first()).toBeVisible();

    // Facture
    await page.goto('/invoices/new');
    const clientSearch = page.getByRole('textbox', { name: 'Rechercher un client…' });
    await clientSearch.click();
    await clientSearch.fill(lastName);
    await page.locator('.ss-item', { hasText: lastName }).first().dispatchEvent('mousedown');
    await expect(page.locator('.qf-client-card')).toContainText(lastName);

    const description = page.getByPlaceholder('Description de la prestation ou pièce…').filter({ visible: true });
    if ((await description.count()) === 0) {
      await page.getByRole('button', { name: /Ajouter une ligne/ }).filter({ visible: true }).first().click();
    }
    await description.first().fill('Vidange et filtre à huile');
    const line = page.locator('[formarrayname="lines"] [formcontrolname="description"]').filter({ visible: true }).first()
      .locator('xpath=ancestor::*[.//input[@formcontrolname="unitPriceHt"]][1]');
    await line.locator('[formcontrolname="quantity"]').fill('1');
    await line.locator('[formcontrolname="unitPriceHt"]').fill('89.90');

    await page.getByRole('button', { name: 'Créer la facture' }).filter({ visible: true }).first().click();
    await expect(page).toHaveURL(/\/invoices\/[0-9a-f-]{36}$/);
    await expect(page.getByText(lastName).first()).toBeVisible();

    // Émission : numéro attribué, statut émis
    await page.getByRole('button', { name: /Émettre la facture/ }).first().click();
    const confirm = page.getByRole('button', { name: /Confirmer|Émettre|Oui/ }).filter({ visible: true });
    if (await confirm.count()) {
      await confirm.last().click();
    }
    await expect(page.getByText(/FA-\d{6}-\d{4}/).first()).toBeVisible();

    // PDF : on le récupère par l'API, comme le fait le bouton, et on vérifie que c'est bien un PDF
    const invoiceId = page.url().split('/').pop()!;
    const { api, garageId } = await apiAs(OWNER);
    const pdf = await api.get(`garages/${garageId}/invoices/${invoiceId}/pdf`);
    expect(pdf.status()).toBe(200);
    expect(pdf.headers()['content-type']).toContain('application/pdf');
    expect((await pdf.body()).subarray(0, 5).toString()).toBe('%PDF-');
    await api.dispose();
  });
});
