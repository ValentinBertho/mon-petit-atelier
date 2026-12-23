// Vercel ne publie pas un fichier dont le nom commence par « _ ». Lancé par « npm run test:api ».
const { test, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const handler = require('./garage-page');

const INDEX = readFileSync(join(__dirname, '../src/index.html'), 'utf8');
const GARAGE = {
  name: 'Garage "des Tilleuls" & <Fils>',
  slug: 'garage-des-tilleuls',
  garageType: 'AUTO',
  addressLine1: '12 rue des Tilleuls',
  zipCode: '49000',
  city: 'Angers',
  phone: '01 99 00 12 34',
  indexable: true,
  bookingEnabled: true,
  services: [
    { name: 'Vidange', estimatedPrice: 79, active: true },
    { name: 'Freins avant', estimatedPrice: 189.5, active: true },
    { name: 'Diagnostic', estimatedPrice: null, active: true }
  ],
  availabilities: [{ dayOfWeek: 'MONDAY', startTime: '08:00:00', endTime: '12:00:00', active: true }],
  upcomingClosures: [{ date: '2026-12-25', holiday: 'Noël' }]
};

let api;

beforeEach(() => {
  api = () => new Response(JSON.stringify(GARAGE));
  global.fetch = async url => url.endsWith('/index.html') ? new Response(INDEX) : api(url);
});

async function read(garage) {
  if (garage) api = () => new Response(JSON.stringify({ ...GARAGE, ...garage }));
  const res = { headers: {}, setHeader(name, value) { this.headers[name] = value; }, end(body) { this.body = body; } };
  await handler({ headers: { host: 'www.monpetitatelier.app' }, query: { slug: 'garage-des-tilleuls' } }, res);
  return res;
}

const content = (res, name) => res.body.match(new RegExp(`(?:name|property)="${name}" content="([^"]*)"`))?.[1];
const structured = res => JSON.parse(res.body.match(/<script type="application\/ld\+json">(.*?)<\/script>/s)[1]);

test('présente le garage, et plus Mon Petit Atelier', async () => {
  const res = await read();
  assert.equal(res.statusCode, 200);
  assert.match(res.body, /<title>Garage &quot;des Tilleuls&quot; &amp; &lt;Fils&gt; · Garage automobile à Angers<\/title>/);
  assert.equal(content(res, 'description'),
    'Rendez-vous en ligne, 24 h sur 24. Vidange 79 €, Freins avant 189,50 €, Diagnostic. 12 rue des Tilleuls, 49000 Angers.');
  assert.equal(content(res, 'og:url'), 'https://www.monpetitatelier.app/garage/garage-des-tilleuls');
  assert.match(res.body, /rel="canonical" href="https:\/\/www\.monpetitatelier\.app\/garage\/garage-des-tilleuls"/);
  const head = res.body.slice(0, res.body.indexOf('<!-- PWA -->'));
  assert.doesNotMatch(head, /og-image|presentation\.mp4|SoftwareApplication|bêta/);
  // Google exécute l'application : la page doit rester entière.
  assert.match(res.body, /<app-root>/);
});

test('donne à Google le métier, l\'adresse, les horaires et les fermetures', async () => {
  const business = structured(await read());
  assert.equal(business['@type'], 'AutoRepair');
  assert.equal(business.name, GARAGE.name);
  assert.equal(business.address.addressLocality, 'Angers');
  assert.deepEqual(business.openingHoursSpecification[0],
    { '@type': 'OpeningHoursSpecification', dayOfWeek: 'Monday', opens: '08:00', closes: '12:00' });
  assert.equal(business.specialOpeningHoursSpecification[0].validFrom, '2026-12-25');
});

test('un atelier vélo n\'est pas un garage automobile, et ne promet que ce qu\'il fait', async () => {
  const res = await read({ garageType: 'CYCLE', bookingEnabled: false, services: [] });
  assert.match(res.body, /· Atelier vélo à Angers</);
  assert.equal(structured(res)['@type'], 'BikeStore');
  assert.equal(content(res, 'description'), '12 rue des Tilleuls, 49000 Angers.');
});

test('montre la photo de l\'atelier, sinon sa façade dessinée', async () => {
  let res = await read({ coverPhotoUrl: 'https://photos.example.com/atelier.jpg', logoUrl: '/api/uploads/logo.png' });
  assert.equal(content(res, 'og:image'), 'https://photos.example.com/atelier.jpg');
  assert.equal(structured(res).image, 'https://photos.example.com/atelier.jpg');

  res = await read({ logoUrl: '/api/uploads/logo.png' });
  assert.match(content(res, 'og:image'), /^https:\/\/www\.monpetitatelier\.app\/api\/garage-image\?slug=garage-des-tilleuls&amp;v=\w{8}$/);
  assert.equal(content(res, 'twitter:card'), 'summary_large_image');
  assert.equal(structured(res).image, 'https://api.monpetitatelier.app/api/uploads/logo.png');
});

test('une façade modifiée change l\'adresse de l\'image', async () => {
  const facade = { building: 'SHED', sign: 'NEON', bays: 3, accent: '#C8401C', wall: '#EFE3CF', door: '#3E6E73', signText: null };
  const image = async garage => content(await read(garage), 'og:image');
  assert.equal(await image({ facade }), await image({ facade }));
  assert.notEqual(await image({ facade }), await image({ facade: { ...facade, sign: 'DECO' } }));
});

test('tient les démonstrations hors de Google', async () => {
  assert.equal(content(await read({ indexable: false }), 'robots'), 'noindex');
});

test('un texte saisi par le garage ne sort pas de sa balise', async () => {
  const res = await read({ description: '</script><script>alert(1)</script> $& "' });
  assert.doesNotMatch(res.body, /<script>alert/);
  assert.equal(structured(res).description, '</script><script>alert(1)</script> $& "');
});

test('garage inconnu : introuvable. API en panne : à relire plus tard, page intacte', async () => {
  api = () => new Response('{}', { status: 404 });
  let res = await read();
  assert.equal(res.statusCode, 404);
  assert.equal(content(res, 'robots'), 'noindex');

  api = () => { throw new Error('panne'); };
  res = await read();
  assert.equal(res.statusCode, 503);
  assert.equal(res.headers['Cache-Control'], 'no-store');
  assert.equal(res.body, INDEX);
});
