// Image d'un garage dans les liens partagés (WhatsApp, Google, SMS) : sa façade, telle que la dessine sa page.
// Une photo de l'atelier, quand il en a mis une, passe avant : voir garage-page.js.

const { readdirSync } = require('node:fs');
const { join } = require('node:path');
const { Resvg } = require('@resvg/resvg-js');

const API = process.env.GARAGE_API_URL || 'https://api.monpetitatelier.app/api';
const FONTS = join(__dirname, '_fonts');
const fontFiles = readdirSync(FONTS).filter(file => file.endsWith('.ttf')).map(file => join(FONTS, file));

module.exports = async (req, res) => {
  try {
    const answer = await fetch(`${API}/public/garages/${encodeURIComponent(String(req.query.slug ?? ''))}`, { signal: AbortSignal.timeout(5000) });
    if (!answer.ok) throw new Error(`API : ${answer.status}`);
    const { facadeSvg } = await import('../src/app/core/facade/facade.mjs');
    // Toujours de jour et portes ouvertes : l'image reste des semaines dans une conversation.
    const svg = facadeSvg(await answer.json(), { width: 1200, height: 630, margin: 20, air: 20, foot: 46, open: true });
    const png = new Resvg(svg, { font: { fontFiles, loadSystemFonts: false, defaultFontFamily: 'Geist' } }).render().asPng();
    res.statusCode = 200;
    res.setHeader('Content-Type', 'image/png');
    // L'adresse change avec la façade (paramètre « v »).
    res.setHeader('Cache-Control', 'public, max-age=86400, s-maxage=604800');
    res.end(png);
  } catch (error) {
    console.error('Image du garage impossible à dessiner', error);
    res.statusCode = 302;
    res.setHeader('Location', '/assets/images/og-image.jpg');
    res.setHeader('Cache-Control', 'no-store');
    res.end();
  }
};
