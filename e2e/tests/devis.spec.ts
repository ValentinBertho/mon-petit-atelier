import { expect, test } from '@playwright/test';
import { OWNER, apiAs, login, unique, waitForEmail } from './helpers';

test.describe('Devis : du garage à l\'accord du client', () => {
  test('le gérant envoie un devis, le client l\'ouvre depuis l\'e-mail et l\'accepte', async ({ page, browser }) => {
    const lastName = `Devis${unique()}`;
    const email = `${lastName.toLowerCase()}@exemple.test`;

    // Client préparé par l'API : ce parcours porte sur le devis, la fiche client est couverte ailleurs
    const { api, garageId } = await apiAs(OWNER);
    const created = await api.post(`garages/${garageId}/clients`, {
      data: { firstName: 'Sacha', lastName, email, phone: '0611223344', consentGiven: true },
    });
    expect(created.ok()).toBeTruthy();

    await login(page, OWNER);
    await page.goto('/quotes/new');
    const clientSearch = page.getByRole('textbox', { name: 'Rechercher un client…' });
    await clientSearch.click();
    await clientSearch.fill(lastName);
    await page.locator('.ss-item', { hasText: lastName }).first().dispatchEvent('mousedown');

    const description = page.locator('[formcontrolname="description"]').filter({ visible: true });
    if ((await description.count()) === 0) {
      await page.getByRole('button', { name: /Ajouter une ligne/ }).filter({ visible: true }).first().click();
    }
    await description.first().fill('Remplacement plaquettes avant');
    const line = description.first().locator('xpath=ancestor::*[.//input[@formcontrolname="unitPriceHt"]][1]');
    await line.locator('[formcontrolname="quantity"]').fill('1');
    await line.locator('[formcontrolname="unitPriceHt"]').fill('120');

    await page.getByRole('button', { name: 'Créer le devis' }).filter({ visible: true }).first().click();
    // Après création, l'écran revient à la liste : on retrouve le devis par son client
    await expect(page).toHaveURL(/\/quotes(\/[0-9a-f-]{36})?$/);
    const quotes = await (await api.get(`garages/${garageId}/quotes?size=100`)).json();
    const quoteId = (quotes.content ?? quotes).find((q: any) => JSON.stringify(q).includes(lastName))?.id;
    expect(quoteId, 'devis créé pour ce client').toBeTruthy();
    await page.goto(`/quotes/${quoteId}`);

    await page.getByRole('button', { name: 'Envoyer le devis' }).first().click();
    const confirm = page.getByRole('button', { name: /Confirmer|Envoyer$|Oui/ }).filter({ visible: true });
    if (await confirm.count()) {
      await confirm.last().click();
    }

    // Le client, dans un autre navigateur, suit le lien de l'e-mail
    const html = await waitForEmail(email, /devis/i);
    const link = html.match(/href="(https?:\/\/[^"]*\/magic-link\?token=[^"]+)"/)?.[1];
    expect(link, 'lien vers le devis dans l\'e-mail').toBeTruthy();
    const clientContext = await browser.newContext();
    const clientPage = await clientContext.newPage();
    await clientPage.addInitScript(() => localStorage.setItem('cookiesNoticeAck', new Date().toISOString()));
    await clientPage.goto(link!.replace(/^https?:\/\/[^/]+/, ''));
    await expect(clientPage).toHaveURL(/\/mon-espace/);
    if (!/\/mon-espace\/devis\//.test(clientPage.url())) {
      await clientPage.goto(`/mon-espace/devis/${quoteId}`);
    }
    await clientPage.getByRole('button', { name: /Accepter et signer/ }).click();
    await clientPage.getByRole('button', { name: 'Accepter sans signer' }).click();
    await expect(clientPage.getByText(/Accepté/i).first()).toBeVisible();
    await clientContext.close();

    // Côté garage
    const quote = await (await api.get(`garages/${garageId}/quotes/${quoteId}`)).json();
    expect(quote.status).toBe('ACCEPTED');
    await api.dispose();
  });
});
