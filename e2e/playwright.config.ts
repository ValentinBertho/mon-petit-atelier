import { defineConfig, devices } from '@playwright/test';

/**
 * Parcours de bout en bout sur l'application réelle : API Spring Boot + base PostgreSQL peuplée
 * par le DataSeeder, front Angular servi par `ng serve`.
 *
 * Les deux serveurs sont lancés à part (cf. README du dossier) ; on ne fait qu'attendre qu'ils
 * répondent. Les URL sont réglables pour viser un autre environnement.
 */
const FRONT_URL = process.env.E2E_FRONT_URL ?? 'http://localhost:4200';

export default defineConfig({
  testDir: './tests',
  // Les parcours écrivent dans la même base (clients, factures, RDV) : en série, ils restent
  // lisibles quand l'un échoue, et ne se disputent pas les créneaux de réservation.
  workers: 1,
  fullyParallel: false,
  retries: process.env.CI ? 1 : 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: FRONT_URL,
    locale: 'fr-FR',
    timezoneId: 'Europe/Paris',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'desktop', use: { ...devices['Desktop Chrome'], viewport: { width: 1366, height: 900 } } },
  ],
});
