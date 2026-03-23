/**
 * Script de test de montée en charge — Mon Petit Atelier
 *
 * Usage:
 *   k6 run load-tests/load-test.js
 *   k6 run --env BASE_URL=https://api.monpetitatelier.com load-tests/load-test.js
 *   k6 run --env BASE_URL=https://api.monpetitatelier.com --env OWNER_EMAIL=owner@garage.fr --env OWNER_PASSWORD=secret load-tests/load-test.js
 *
 * Installation k6 :
 *   brew install k6                   (macOS)
 *   sudo apt install k6               (Debian/Ubuntu)
 *   choco install k6                  (Windows)
 *   docker run -i grafana/k6 run -    (Docker, passer le script sur stdin)
 *
 * Scénarios couverts :
 *   1. smoke       — 1 VU, 1 min  : vérifie que l'API répond
 *   2. load        — 50 VU, 5 min : charge nominale
 *   3. stress      — montée à 100 VU puis redescente
 *   4. spike       — pic soudain à 200 VU pendant 30 s
 *   5. public      — endpoints publics (réservation en ligne)
 *
 * Seuils (thresholds) :
 *   - 95% des requêtes < 500 ms
 *   - 99% des requêtes < 1500 ms
 *   - Taux d'erreur HTTP < 1%
 */

import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// ─── Configuration ────────────────────────────────────────────────────────────

const BASE_URL     = __ENV.BASE_URL      || 'http://localhost:8080/api';
const OWNER_EMAIL  = __ENV.OWNER_EMAIL   || 'owner@test.com';
const OWNER_PASS   = __ENV.OWNER_PASSWORD || 'password123';
const GARAGE_SLUG  = __ENV.GARAGE_SLUG   || 'mon-garage-test';

// ─── Métriques custom ─────────────────────────────────────────────────────────

const errorRate    = new Rate('http_errors');
const loginLatency = new Trend('login_latency_ms');
const pdfLatency   = new Trend('pdf_generation_latency_ms');

// ─── Scénarios ────────────────────────────────────────────────────────────────

export const options = {
  scenarios: {
    // 1. Smoke — 1 utilisateur, vérifie juste que ça répond
    smoke: {
      executor: 'constant-vus',
      vus: 1,
      duration: '1m',
      tags: { scenario: 'smoke' },
      env: { SCENARIO: 'smoke' },
    },

    // 2. Charge nominale — 50 utilisateurs authentifiés pendant 5 min
    load: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '1m', target: 50 },   // montée progressive
        { duration: '3m', target: 50 },   // palier nominal
        { duration: '1m', target: 0 },    // descente
      ],
      tags: { scenario: 'load' },
      env: { SCENARIO: 'load' },
      startTime: '1m30s',                 // démarre après le smoke
    },

    // 3. Stress — montée jusqu'à 100 VU pour trouver la limite
    stress: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '2m', target: 100 },
        { duration: '5m', target: 100 },
        { duration: '2m', target: 0 },
      ],
      tags: { scenario: 'stress' },
      env: { SCENARIO: 'stress' },
      startTime: '8m',
    },

    // 4. Spike — pic soudain simulant un pic de réservations
    spike: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '10s', target: 200 },  // pic brutal
        { duration: '30s', target: 200 },  // maintenu 30 s
        { duration: '20s', target: 0 },    // retour rapide
      ],
      tags: { scenario: 'spike' },
      env: { SCENARIO: 'spike' },
      startTime: '19m',
    },

    // 5. Public — endpoint de réservation publique (sans auth)
    public_booking: {
      executor: 'constant-arrival-rate',
      rate: 10,                            // 10 requêtes/s
      timeUnit: '1s',
      duration: '3m',
      preAllocatedVUs: 20,
      maxVUs: 50,
      tags: { scenario: 'public' },
      env: { SCENARIO: 'public' },
      startTime: '1m',
    },
  },

  thresholds: {
    // Latence globale
    http_req_duration: ['p(95)<500', 'p(99)<1500'],
    // Taux d'erreurs HTTP 4xx/5xx
    http_req_failed: ['rate<0.01'],
    // Erreurs custom
    http_errors: ['rate<0.01'],
    // Login ne doit jamais dépasser 1s au p99
    login_latency_ms: ['p(99)<1000'],
    // Génération PDF : acceptable jusqu'à 3s au p95
    pdf_generation_latency_ms: ['p(95)<3000'],
  },
};

// ─── Helpers ──────────────────────────────────────────────────────────────────

function headers(token) {
  const h = { 'Content-Type': 'application/json' };
  if (token) h['Authorization'] = `Bearer ${token}`;
  return h;
}

function ok(res, label) {
  const passed = check(res, {
    [`${label} — status 2xx`]: (r) => r.status >= 200 && r.status < 300,
    [`${label} — body non vide`]: (r) => r.body && r.body.length > 0,
  });
  errorRate.add(!passed);
  return passed;
}

// ─── Authentification ─────────────────────────────────────────────────────────

function login() {
  const start = Date.now();
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email: OWNER_EMAIL, password: OWNER_PASS }),
    { headers: headers(), tags: { name: 'auth/login' } }
  );
  loginLatency.add(Date.now() - start);

  const passed = check(res, {
    'login — status 200': (r) => r.status === 200,
    'login — token présent': (r) => {
      try { return !!JSON.parse(r.body).token; } catch { return false; }
    },
  });
  errorRate.add(!passed);

  if (!passed) return null;
  return JSON.parse(res.body).token;
}

// ─── Flux principal (utilisateur authentifié) ────────────────────────────────

function authenticatedFlow(token) {
  const h = { headers: headers(token) };

  // Dashboard
  group('Dashboard', () => {
    const res = http.get(`${BASE_URL}/dashboard`, { ...h, tags: { name: 'dashboard' } });
    ok(res, 'dashboard');
    sleep(0.5);
  });

  // Liste des clients
  group('Clients', () => {
    const res = http.get(`${BASE_URL}/clients?page=0&size=20`, { ...h, tags: { name: 'clients/list' } });
    ok(res, 'clients/list');
    sleep(0.3);
  });

  // Liste des rendez-vous
  group('Rendez-vous', () => {
    const res = http.get(`${BASE_URL}/appointments?page=0&size=20`, { ...h, tags: { name: 'appointments/list' } });
    ok(res, 'appointments/list');
    sleep(0.3);
  });

  // Liste des devis
  group('Devis', () => {
    const list = http.get(`${BASE_URL}/quotes?page=0&size=10`, { ...h, tags: { name: 'quotes/list' } });
    ok(list, 'quotes/list');

    // Téléchargement PDF d'un devis si la liste n'est pas vide
    try {
      const quotes = JSON.parse(list.body);
      const items = quotes.content || quotes;
      if (Array.isArray(items) && items.length > 0) {
        const quoteId = items[0].id;
        const start = Date.now();
        const pdf = http.get(`${BASE_URL}/quotes/${quoteId}/pdf`, {
          ...h,
          tags: { name: 'quotes/pdf' },
          responseType: 'binary',
        });
        pdfLatency.add(Date.now() - start);
        check(pdf, {
          'quote/pdf — status 200': (r) => r.status === 200,
          'quote/pdf — content-type PDF': (r) =>
            (r.headers['Content-Type'] || '').includes('pdf'),
        });
      }
    } catch { /* liste vide ou format inattendu */ }
    sleep(0.5);
  });

  // Liste des factures
  group('Factures', () => {
    const list = http.get(`${BASE_URL}/invoices?page=0&size=10`, { ...h, tags: { name: 'invoices/list' } });
    ok(list, 'invoices/list');

    // Téléchargement PDF d'une facture
    try {
      const invoices = JSON.parse(list.body);
      const items = invoices.content || invoices;
      if (Array.isArray(items) && items.length > 0) {
        const invoiceId = items[0].id;
        const start = Date.now();
        const pdf = http.get(`${BASE_URL}/invoices/${invoiceId}/pdf`, {
          ...h,
          tags: { name: 'invoices/pdf' },
          responseType: 'binary',
        });
        pdfLatency.add(Date.now() - start);
        check(pdf, {
          'invoice/pdf — status 200': (r) => r.status === 200,
          'invoice/pdf — content-type PDF': (r) =>
            (r.headers['Content-Type'] || '').includes('pdf'),
        });
      }
    } catch { /* liste vide ou format inattendu */ }
    sleep(0.5);
  });

  // Ordres de réparation
  group('Ordres de réparation', () => {
    const res = http.get(`${BASE_URL}/repair-orders?page=0&size=10`, { ...h, tags: { name: 'repair-orders/list' } });
    ok(res, 'repair-orders/list');
    sleep(0.3);
  });

  // Véhicules
  group('Véhicules', () => {
    const res = http.get(`${BASE_URL}/vehicles?page=0&size=20`, { ...h, tags: { name: 'vehicles/list' } });
    ok(res, 'vehicles/list');
    sleep(0.3);
  });
}

// ─── Flux public (réservation en ligne sans auth) ─────────────────────────────

function publicFlow() {
  group('Page vitrine publique', () => {
    const res = http.get(
      `${BASE_URL}/public/garage/${GARAGE_SLUG}`,
      { tags: { name: 'public/garage' } }
    );
    ok(res, 'public/garage');
    sleep(0.2);
  });

  group('Disponibilités publiques', () => {
    const today = new Date().toISOString().split('T')[0];
    const res = http.get(
      `${BASE_URL}/public/garage/${GARAGE_SLUG}/availabilities?date=${today}`,
      { tags: { name: 'public/availabilities' } }
    );
    // 200 ou 404 si le garage n'existe pas en test — les deux sont acceptables
    check(res, { 'public/availabilities — réponse': (r) => r.status < 500 });
    sleep(0.2);
  });
}

// ─── Point d'entrée principal ─────────────────────────────────────────────────

export default function () {
  const scenario = __ENV.SCENARIO || 'smoke';

  if (scenario === 'public') {
    publicFlow();
    sleep(1);
    return;
  }

  // Flux authentifié (smoke, load, stress, spike)
  const token = login();
  if (!token) {
    sleep(2);
    return;
  }

  authenticatedFlow(token);

  // Pause réaliste entre les actions (1–3 s)
  sleep(1 + Math.random() * 2);
}

// ─── Setup (optionnel) — exécuté une seule fois avant le test ─────────────────

export function setup() {
  console.log(`\n🚀 Test démarré sur : ${BASE_URL}`);
  console.log(`   Compte owner    : ${OWNER_EMAIL}`);
  console.log(`   Slug garage     : ${GARAGE_SLUG}\n`);

  // Vérifie que l'API est joignable
  const res = http.get(`${BASE_URL}/auth/me`, {
    headers: { 'Content-Type': 'application/json' },
  });
  if (res.status === 401) {
    console.log('✅ API joignable (401 attendu sans token)');
  } else if (res.status === 0) {
    console.error('❌ API inaccessible — vérifie BASE_URL');
  }
}

// ─── Teardown — résumé après le test ──────────────────────────────────────────

export function teardown(data) {
  console.log('\n📊 Test terminé. Consultez le rapport ci-dessus.');
  console.log('   Métriques clés à analyser :');
  console.log('   • http_req_duration   — latence globale');
  console.log('   • login_latency_ms    — temps de connexion');
  console.log('   • pdf_generation_latency_ms — génération PDF');
  console.log('   • http_req_failed     — taux d\'erreurs\n');
}
