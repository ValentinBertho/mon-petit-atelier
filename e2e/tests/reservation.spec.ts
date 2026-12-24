import { expect, test } from '@playwright/test';
import { GARAGE_SLUG, OWNER, apiAs, skipCookieNotice, unique, waitForEmail } from './helpers';

test.describe('Client : réservation en ligne depuis la page publique', () => {
  test('choisit une prestation et un créneau, confirme par code e-mail, le RDV arrive chez le garage', async ({ page }) => {
    const id = unique();
    const email = `resa-${id}@exemple.test`;
    await skipCookieNotice(page);

    await page.goto(`/garage/${GARAGE_SLUG}`);
    await page.getByRole('button', { name: 'Prendre rendez-vous' }).first().click();
    await expect(page).toHaveURL(new RegExp(`/garage/${GARAGE_SLUG}/book$`));

    // Prestation
    await page.locator('.svc-card').first().click();
    await expect(page).toHaveURL(/\/book\/slot$/);

    // Créneau : les premiers créneaux libres sont proposés d'entrée, sans choisir de date
    const firstSlots = page.locator('.first-grid .nearest-btn');
    await expect(firstSlots.first(), 'au moins un créneau libre proposé').toBeVisible();
    await firstSlots.last().click();
    await page.getByRole('button', { name: /Continuer|Suivant/ }).click();

    // Véhicule
    await expect(page).toHaveURL(/\/book\/vehicle$/);
    await page.locator('#registrationNumber').fill(`EE-${id.slice(-3).toUpperCase().replace(/[^A-Z0-9]/g, 'X').padEnd(3, 'X')}-ZZ`);
    await page.locator('#vehicleBrand').fill('Peugeot');
    await page.locator('#vehicleModel').fill('208');
    await page.locator('button[type=submit]').click();

    // Coordonnées
    await expect(page).toHaveURL(/\/book\/client$/);
    await page.locator('#firstName').fill('Inès');
    await page.locator('#lastName').fill(`Resa${id}`);
    await page.locator('#email').fill(email);
    await page.locator('#phone').fill('06 98 76 54 32');
    await page.locator('input[name=rgpdConsent]').check();
    await page.locator('button[type=submit]').click();

    // Code reçu par e-mail
    await expect(page).toHaveURL(/\/book\/otp$/);
    const html = await waitForEmail(email, /code|confirm/i);
    const code = html.match(/class="otp-code">\s*(\d{6})/)?.[1];
    expect(code, 'code à 6 chiffres dans l\'e-mail').toBeTruthy();
    // Au retour de la messagerie, le téléphone a souvent rechargé la page
    await page.reload();
    await page.locator('#otpInput').fill(code!);
    await page.getByRole('button', { name: 'Confirmer le rendez-vous' }).click();

    // L'atelier de démonstration confirme lui-même ses RDV : c'est une demande, pas encore un RDV confirmé
    await expect(page.getByRole('heading', { name: 'Demande envoyée' })).toBeVisible();

    // Côté garage : le RDV existe, au nom de la cliente
    const { api, garageId } = await apiAs(OWNER);
    const clients = await (await api.get(`garages/${garageId}/clients/search?q=Resa${id}`)).json();
    expect(clients.length).toBe(1);
    const appointments = await (await api.get(`garages/${garageId}/appointments?size=200`)).json();
    const list = Array.isArray(appointments) ? appointments : appointments.content;
    expect(list.some((a: any) => a.clientId === clients[0].id || a.clientName?.includes(`Resa${id}`))).toBeTruthy();
    await api.dispose();

    // Espace client : le lien de l'e-mail de réservation ouvre la session, sans mot de passe, et le RDV y figure
    const booking = await waitForEmail(email, /Demande de rendez-vous reçue/);
    const magicLink = booking.match(/href="([^"]*\/magic-link\?token=[^"]+)"/)?.[1];
    expect(magicLink, 'lien magique dans l\'e-mail de réservation').toBeTruthy();
    await page.goto(new URL(magicLink!).pathname + new URL(magicLink!).search);
    await expect(page).toHaveURL(/\/mon-espace/);
    await page.goto('/mon-espace/rendez-vous');
    const row = page.getByRole('row', { name: /Peugeot 208/ });
    await expect(row).toBeVisible();
    await expect(row).toContainText('À confirmer');
  });
});
