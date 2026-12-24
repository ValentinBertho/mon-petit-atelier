// La page d'un garage, telle que la lisent Google, WhatsApp et les autres robots : vercel.json leur
// réserve cette route. Ils n'exécutent pas l'application, et présentaient chaque garage sous le nom,
// l'image et la publicité de Mon Petit Atelier. Les visiteurs reçoivent index.html comme avant.

const { createHash } = require('node:crypto');

const SITE = 'https://www.monpetitatelier.app';
const API = process.env.GARAGE_API_URL || 'https://api.monpetitatelier.app/api';

/** Métier affiché et type schema.org. Les mêmes noms qu'à l'écran : garage-page.component.ts. */
const ACTIVITIES = {
  AUTO: ['Garage automobile', 'AutoRepair'],
  MOTO: ['Atelier moto', 'MotorcycleRepair'],
  CYCLE: ['Atelier vélo', 'BikeStore'],
  MULTI: ['Garage auto et vélo', 'AutoRepair']
};

module.exports = async (req, res) => {
  const slug = String(req.query.slug ?? '');
  const [index, answer] = await Promise.all([
    get(`${siteOf(req)}/index.html`),
    get(`${API}/public/garages/${encodeURIComponent(slug)}`)
  ]);
  if (!index?.ok) {
    res.statusCode = 503;
    res.end('Page indisponible, réessayez dans un instant.');
    return;
  }

  let status = 503;
  let tags = null;
  if (answer?.ok) {
    status = 200;
    tags = garageTags(JSON.parse(answer.body));
  } else if (answer?.status === 404) {
    status = 404;
    tags = '<title>Garage introuvable</title>\n  <meta name="robots" content="noindex">';
  }

  res.statusCode = status;
  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  // En panne, le robot repassera : rien n'est gardé.
  res.setHeader('Cache-Control', status === 200 ? 'public, s-maxage=600, stale-while-revalidate=86400' : 'no-store');
  res.end(tags ? index.body.replace(/<!-- seo -->[\s\S]*<!-- \/seo -->/, () => tags) : index.body);
};

function siteOf(req) {
  const host = req.headers.host;
  return `${host.startsWith('localhost') ? 'http' : 'https'}://${host}`;
}

/** Réponse lue en entier, `null` si rien n'est revenu en cinq secondes. */
async function get(url) {
  try {
    const response = await fetch(url, { signal: AbortSignal.timeout(5000) });
    return { ok: response.ok, status: response.status, body: await response.text() };
  } catch {
    return null;
  }
}

function garageTags(garage) {
  const [activity, type] = ACTIVITIES[garage.garageType] ?? ['Atelier', 'LocalBusiness'];
  const url = `${SITE}/garage/${encodeURIComponent(garage.slug)}`;
  const title = `${garage.name} · ${activity}${garage.city ? ` à ${garage.city}` : ''}`;
  const description = garage.description ? shorten(garage.description, 160) : describe(garage);
  const cover = garage.coverPhotoUrl ? new URL(garage.coverPhotoUrl, API).href : drawingUrl(garage);
  // Google veut une vraie image de l'établissement : la photo ou le logo, pas le dessin.
  const picture = garage.coverPhotoUrl || garage.logoUrl;

  const tags = [
    `<title>${escape(title)}</title>`,
    meta('name', 'description', description),
    meta('name', 'robots', garage.indexable ? 'index, follow' : 'noindex'),
    `<link rel="canonical" href="${escape(url)}">`,
    meta('property', 'og:type', 'website'),
    meta('property', 'og:locale', 'fr_FR'),
    meta('property', 'og:url', url),
    meta('property', 'og:title', title),
    meta('property', 'og:description', description),
    meta('property', 'og:image', cover),
    !garage.coverPhotoUrl && meta('property', 'og:image:width', '1200'),
    !garage.coverPhotoUrl && meta('property', 'og:image:height', '630'),
    meta('property', 'og:image:alt', garage.name),
    meta('name', 'twitter:card', 'summary_large_image'),
    `<script type="application/ld+json">${JSON.stringify(business(garage, type, url, description, picture && new URL(picture, API).href)).replace(/</g, '\\u003c')}</script>`
  ];
  return tags.filter(Boolean).join('\n  ');
}

/** L'adresse change dès que le dessin change : les messageries gardent longtemps l'image d'une adresse. */
function drawingUrl({ slug, name, addressLine1, zipCode, garageType, facade }) {
  const version = createHash('sha256').update(JSON.stringify([name, addressLine1, zipCode, garageType, facade])).digest('hex').slice(0, 8);
  return `${SITE}/api/garage-image?slug=${encodeURIComponent(slug)}&v=${version}`;
}

/** Rien que ce que l'atelier propose : ni « devis gratuit », ni rendez-vous en ligne s'il n'en prend pas. */
function describe(garage) {
  const services = (garage.services ?? []).filter(s => s.active).slice(0, 3)
    .map(s => s.estimatedPrice == null ? s.name : `${s.name} ${price(s.estimatedPrice)}`);
  return [
    garage.bookingEnabled ? 'Rendez-vous en ligne, 24 h sur 24.' : '',
    services.length ? `${services.join(', ')}.` : '',
    address(garage) ? `${address(garage)}.` : ''
  ].filter(Boolean).join(' ');
}

function business(garage, type, url, description, image) {
  return {
    '@context': 'https://schema.org',
    '@type': type,
    name: garage.name,
    url,
    description,
    telephone: garage.phone || undefined,
    image: image || undefined,
    address: garage.addressLine1 ? {
      '@type': 'PostalAddress',
      streetAddress: garage.addressLine1,
      postalCode: garage.zipCode,
      addressLocality: garage.city,
      addressCountry: 'FR'
    } : undefined,
    openingHoursSpecification: (garage.availabilities ?? []).filter(a => a.active).map(a => ({
      '@type': 'OpeningHoursSpecification',
      dayOfWeek: a.dayOfWeek.charAt(0) + a.dayOfWeek.slice(1).toLowerCase(),
      opens: a.startTime.slice(0, 5),
      closes: a.endTime.slice(0, 5)
    })),
    // 00:00 à 00:00 : fermé toute la journée, pour Google.
    specialOpeningHoursSpecification: (garage.upcomingClosures ?? []).map(closure => ({
      '@type': 'OpeningHoursSpecification',
      validFrom: closure.date,
      validThrough: closure.date,
      opens: '00:00',
      closes: '00:00'
    }))
  };
}

function address(garage) {
  return [garage.addressLine1, [garage.zipCode, garage.city].filter(Boolean).join(' ')].filter(Boolean).join(', ');
}

/** 79 €, 79,50 € */
function price(amount) {
  return `${Number.isInteger(amount) ? amount : amount.toFixed(2).replace('.', ',')} €`;
}

/** Coupe entre deux mots. */
function shorten(text, max) {
  const line = text.replace(/\s+/g, ' ').trim();
  return line.length <= max ? line : `${line.slice(0, max).replace(/\s+\S*$/, '')}…`;
}

function meta(attribute, name, content) {
  return `<meta ${attribute}="${name}" content="${escape(content)}">`;
}

function escape(text) {
  return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
