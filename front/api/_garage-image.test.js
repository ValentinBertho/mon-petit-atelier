// Lancé par « npm run test:api », comme _garage-page.test.js.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const handler = require('./garage-image');

async function draw(answer) {
  global.fetch = async () => answer;
  const res = { headers: {}, setHeader(name, value) { this.headers[name] = value; }, end(body) { this.body = body; } };
  await handler({ query: { slug: 'garage-des-tilleuls' } }, res);
  return res;
}

test('dessine la façade, même si le garage n\'a rien réglé', async () => {
  const res = await draw(new Response(JSON.stringify({ name: 'Garage <Côté> & Fils', zipCode: '49000', garageType: 'AUTO' })));
  assert.equal(res.statusCode, 200);
  assert.equal(res.headers['Content-Type'], 'image/png');
  assert.deepEqual([res.body.readUInt32BE(16), res.body.readUInt32BE(20)], [1200, 630]);
  // Une image vide pèserait quelques kilo-octets.
  assert.ok(res.body.length > 40_000);
});

test('garage inconnu : l\'image de Mon Petit Atelier, sans rien garder', async t => {
  t.mock.method(console, 'error', () => {});
  const res = await draw(new Response('{}', { status: 404 }));
  assert.equal(res.statusCode, 302);
  assert.equal(res.headers['Location'], '/assets/images/og-image.jpg');
  assert.equal(res.headers['Cache-Control'], 'no-store');
});
