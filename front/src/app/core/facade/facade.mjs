// La façade d'un garage, dessinée d'après son nom, son adresse et ses horaires. Rend du SVG, sans image ni
// dépendance : le même fichier sert à l'application et à l'image du lien partagé (front/api/garage-image.js).

const INK = '#1B1612';
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const rgb = a =>
  '#' +
  a
    .map(v =>
      Math.max(0, Math.min(255, Math.round(v)))
        .toString(16)
        .padStart(2, '0')
    )
    .join('');
const mix = (a, b, t) => {
  const x = hex(a),
    y = hex(b);
  return rgb(x.map((v, i) => v + (y[i] - v) * t));
};
const mul = (a, b) => {
  const x = hex(a),
    y = hex(b);
  return rgb(x.map((v, i) => (v * y[i]) / 255));
};
const lum = h => {
  const [r, g, b] = hex(h);
  return (r * 299 + g * 587 + b * 114) / 255000;
};
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

const CANAL = '13 84 83 06 04 30 34 11 66 09 31 81 82 32 47 46 40 64 65 33 24 17 16 26 07 85 20'.split(' ');
const PLATE_T = '67 68 57 54 88 90 70 25 39 21 71 01 69 42 89 58 18 36 10 51 52 55 03'.split(' ');
const dept = cp =>
  String(cp || '')
    .trim()
    .slice(0, 2) || '44';
const roofFor = cp => (CANAL.includes(dept(cp)) ? 'canal' : PLATE_T.includes(dept(cp)) ? 'tuile' : 'ardoise');

/** Largeurs des lettres d'une enseigne, en centièmes de sa taille : aucun navigateur à interroger, et le même
 *  dessin sur la page, sur l'affiche et dans l'image partagée. */
const LETTERS = ' !"#$%&\'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~ÀÂÇÈÉÊËÎÏÔÙÛÜŒàâçèéêëîïôùûüœ’';
export const SIGN_FONTS = {
  PAINTED: {
    family: "'Big Shoulders Display'",
    weight: 800,
    uppercase: true,
    spacing: 0.02,
    capHeight: 0.74,
    widths:
      '22 24 37 69 44 64 58 19 28 28 25 51 24 41 24 39 47 26 46 47 48 48 47 45 47 47 24 24 53 49 53 44 67 44 44 46 46 38 38 46 46 22 42 46 37 69 51 46 44 46 44 44 38 45 46 73 44 43 39 33 39 33 41 66 26 44 46 43 46 43 31 47 47 22 22 42 22 72 47 45 46 46 32 41 32 47 41 71 39 42 37 36 22 36 52 44 44 46 38 38 38 38 22 22 46 45 45 45 64 44 44 43 43 43 43 43 22 22 45 47 47 47 68 24'
  },
  DECO: {
    family: "'Limelight'",
    weight: 400,
    uppercase: true,
    spacing: 0.03,
    capHeight: 0.72,
    widths:
      '22 41 43 46 56 78 69 21 46 46 37 50 33 36 33 33 66 48 61 63 72 61 68 60 67 67 33 33 46 50 46 45 94 66 73 70 77 58 57 79 71 40 56 71 54 94 75 82 74 80 73 58 60 77 62 96 64 64 58 45 33 45 46 43 28 69 74 55 73 63 41 58 73 37 39 64 37 108 73 64 74 73 47 50 47 73 52 80 53 52 55 46 22 46 59 66 66 70 58 58 58 58 40 40 82 77 77 77 115 69 69 55 63 63 63 63 37 37 64 73 73 73 104 31'
  },
  NEON: {
    family: "'Yellowtail'",
    weight: 400,
    uppercase: false,
    spacing: 0,
    capHeight: 0.62,
    widths:
      '21 33 34 54 43 67 45 19 37 37 37 42 24 32 23 38 43 23 38 41 44 39 41 34 40 40 34 34 34 43 34 54 72 59 68 57 78 60 58 63 75 28 64 72 72 77 65 64 72 68 73 67 57 74 67 90 59 67 61 37 38 37 50 38 40 41 37 36 41 32 36 42 39 20 22 37 26 61 39 37 39 41 35 37 21 40 36 55 37 39 36 44 38 44 39 59 59 57 60 60 60 60 28 28 64 74 74 74 108 41 41 36 32 32 32 32 20 20 37 40 40 40 56 15'
  },
  MODERN: {
    family: "'Bricolage Grotesque'",
    weight: 800,
    uppercase: false,
    spacing: -0.02,
    capHeight: 0.7,
    widths:
      '22 30 38 63 65 99 75 19 33 33 46 53 21 36 25 36 67 36 61 61 64 62 66 52 66 66 26 24 53 53 53 42 100 71 69 68 70 63 60 73 73 30 38 70 51 96 79 72 65 73 69 66 58 73 68 100 72 66 58 33 36 33 58 54 28 60 65 57 65 59 41 61 64 29 29 60 28 96 64 61 65 65 45 55 41 63 58 88 59 61 54 35 28 35 53 71 71 68 63 63 63 63 30 30 72 73 73 73 100 60 60 57 59 59 59 59 29 29 61 63 63 63 97 22'
  }
};
Object.values(SIGN_FONTS).forEach(font => {
  font.widths = font.widths.split(' ').map(Number);
});

const textWidth = (text, font, size) => [...text].reduce((sum, letter) => sum + (font.widths[LETTERS.indexOf(letter)] ?? 60) / 100, 0) * size;

/* « Garage des Tilleuls » : le mot courant en petit, le nom propre en grand. */
export function splitName(n) {
  n = (n || '').trim().replace(/\s+/g, ' ');
  const m = n.match(
    /^((?:l['’]\s?)?(?:garage|atelier|ateliers|carrosserie|cycles?|v[ée]los?|motos?|auto|autos|automobiles?|station)(?:\s+(?:auto|automobile|moto|m[ée]canique))?(?:\s+(?:de\s+l['’]|d['’]|(?:de\s+la|des|du|de)(?=\s)))?)\s*(.+)$/i
  );
  if (m && m[2].length > 1) return [m[1].trim(), m[2].trim()];
  return ['', n];
}

function scene(c, s = {}) {
  const night = !!s.night,
    open = !!s.open;
  const amb = '#7B8ABB';
  let inside = false;
  const A = h => (night && !inside ? mix(mul(h, amb), '#2B3A63', 0.16) : h); // couleur éclairée par le ciel, sauf dans l'atelier allumé
  const ln = night ? '#0D0F1A' : INK;
  const out = [],
    defs = [];
  let uid = 0;
  const id = p => `${s.uid || 'f'}-${p}${++uid}`;
  const R = (x, y, w, h, f = 'none', o = {}) =>
    `<rect x="${+x.toFixed(1)}" y="${+y.toFixed(1)}" width="${+Math.max(0, w).toFixed(1)}" height="${+Math.max(0, h).toFixed(1)}" fill="${f}"${o.rx ? ` rx="${o.rx}"` : ''}${o.sw === 0 ? '' : ` stroke="${o.st || ln}" stroke-width="${o.sw || 2.2}"`}${o.o ? ` opacity="${o.o}"` : ''}${o.x || ''}/>`;
  const P = (d, f = 'none', sw = 2.2, o = {}) =>
    `<path d="${d}" fill="${f}"${sw ? ` stroke="${o.st || ln}" stroke-width="${sw}" stroke-linejoin="round" stroke-linecap="round"` : ''}${o.o ? ` opacity="${o.o}"` : ''}${o.x || ''}/>`;
  const C = (x, y, r, f, sw = 2.2, o = {}) =>
    `<circle cx="${x}" cy="${y}" r="${r}" fill="${f}"${sw ? ` stroke="${o.st || ln}" stroke-width="${sw}"` : ''}${o.o ? ` opacity="${o.o}"` : ''}/>`;
  const T = (x, y, t, z, f, o = {}) =>
    `<text x="${x}" y="${y}" font-size="${z}" fill="${f}" text-anchor="${o.a || 'middle'}" font-family="${o.f || "'Bricolage Grotesque'"}, sans-serif" font-weight="${o.w || 700}"${o.ls ? ` letter-spacing="${o.ls}"` : ''}${o.x || ''}>${esc(t)}</text>`;
  const G = (t, body, x = '') => `<g transform="${t}"${x}>${body}</g>`;

  const { type } = c,
    bikeShop = type === 'CYCLE';
  const { wall, accent, door: doorC } = c;
  const n = c.bays;
  const { building, sign } = c;
  const roof = roofFor(c.zipCode);
  const pal = {
    wall: A(wall),
    wallD: A(mix(wall, '#5B4A3A', 0.2)),
    wallL: A(mix(wall, '#FFFFFF', 0.45)),
    stone: A(mix(wall, '#8C7B68', 0.32)),
    accent: A(accent),
    door: A(doorC),
    doorD: A(mix(doorC, '#1B1612', 0.22)),
    doorL: A(mix(doorC, '#FFFFFF', 0.22)),
    glass: night ? '#33436B' : '#BFD3D6',
    glassL: night ? '#465886' : '#DDEAE9',
    lit: '#FFD98A',
    litL: '#FFEBBE'
  };

  /* dimensions : base du mur à y = 0, axe de la façade à x = 0 */
  const dW = n === 1 ? 196 : n === 2 ? 164 : 150,
    dH = 172,
    gap = 20,
    off = n === 1 ? 182 : 154,
    pad = 26;
  const bw = bikeShop ? 500 : pad * 2 + n * dW + (n - 1) * gap + 24 + off;
  const L = -bw / 2,
    Rr = bw / 2;
  const GF = building === 'SHED' ? 322 : 282; // haut du rez-de-chaussée
  const top = building === 'TOWNHOUSE' ? 500 : building === 'BRICK_WORKSHOP' ? 384 : 338;

  /* ───────── ciel ───────── */
  const sky = [];
  const W2 = 1400;
  if (night) {
    [
      ['#263463', -1400, 1400 - top - 118],
      ['#344377', -top - 118, 62],
      ['#4F5788', -top - 56, 62],
      ['#77709A', -top + 6, 90],
      ['#A3869C', -top + 96, 110],
      ['#C49C9C', -top + 206, top - 200]
    ].forEach(([f, y, h]) => sky.push(`<rect x="${-W2}" y="${y}" width="${2 * W2}" height="${h + 1}" fill="${f}"/>`));
    for (let i = 0; i < 46; i++) {
      const x = ((i * 733) % 2600) - 1300,
        y = -top - 74 - ((i * 397) % 420);
      sky.push(`<circle cx="${x}" cy="${y}" r="${1 + (i % 3) * 0.5}" fill="#E9E4F2" opacity="${0.35 + (i % 4) * 0.15}"/>`);
    }
    sky.push(`<path d="M${bw / 2 - 178} ${-top - 70} a24 24 0 1 0 20 37 a20 20 0 1 1 -20 -37z" fill="#F6EFE2"/>`);
  } else {
    sky.push(`<rect x="${-W2}" y="-1000" width="${2 * W2}" height="1010" fill="#D3E4E6"/>`);
    const cloud = (x, y, k) =>
      `<path transform="translate(${x} ${y}) scale(${k})" d="M-70 0 C-86 0 -88 -20 -70 -22 C-70 -40 -44 -46 -34 -32 C-26 -56 12 -54 16 -32 C30 -46 56 -36 52 -20 C70 -22 74 0 56 0 Z" fill="#F7F3EA"/>`;
    sky.push(
      cloud(-bw / 2 + 40, -top - 62, 1),
      cloud(bw / 2 - 30, -top - 104, 0.72),
      cloud(-520, -470, 1.3),
      cloud(560, -520, 1.15),
      cloud(-900, -560, 1),
      cloud(960, -430, 1.2)
    );
  }

  /* ───────── fond : maisons et arbres plus pâles ───────── */
  const far = night ? '#3B486F' : '#B9CCCB',
    farL = night ? '#2A365C' : '#93ABAB';
  const bg = [];
  const tree = (x, y, r, f, st, sw = 1.4) =>
    `<path d="M${x} ${y} L${x} ${y - r * 1.5}" stroke="${st}" stroke-width="${sw * 3}" fill="none"/><circle cx="${x}" cy="${y - r * 2.1}" r="${r}" fill="${f}" stroke="${st}" stroke-width="${sw}"/><path d="M${x - r * 0.5} ${y - r * 2} q${r * 0.25} ${-r * 0.3} ${r * 0.5} 0 M${x + r * 0.05} ${y - r * 2.6} q${r * 0.25} ${-r * 0.3} ${r * 0.5} 0 M${x} ${y - r * 1.6} q${r * 0.25} ${-r * 0.3} ${r * 0.5} 0" fill="none" stroke="${st}" stroke-width="${sw}" stroke-linecap="round"/>`;
  [-1230, -1110, -960, -850, -700, 690, 820, 930, 1080, 1210].forEach((x, i) => bg.push(tree(x, -6, 46 + ((i * 17) % 26), far, farL)));
  bg.push(
    `<path d="M${bw / 2 + 330} 0 V-300 L${bw / 2 + 350} -390 L${bw / 2 + 370} -300 V0 Z" fill="${far}" stroke="${farL}" stroke-width="1.4"/><path d="M${bw / 2 + 350} -390 V-412 M${bw / 2 + 343} -404 H${bw / 2 + 357}" stroke="${farL}" stroke-width="2"/>`
  );

  const house = (x, w, h, rf, f, k = 0) => {
    const w1 = night ? mix(A(f), '#55608B', 0.35) : mix(f, '#D3E4E6', 0.28),
      l = night ? '#161B33' : '#6F6A62',
      r = [];
    const roofC = night ? mix(A(rf), '#33426F', 0.4) : mix(rf, '#D3E4E6', 0.3);
    r.push(
      `<path d="M${x - 10} ${-h} L${x + 16} ${-h - 62} H${x + w - 16} L${x + w + 10} ${-h} Z" fill="${roofC}" stroke="${l}" stroke-width="1.5" stroke-linejoin="round"/>`
    );
    r.push(`<rect x="${x + w * 0.2}" y="${-h - 84}" width="20" height="34" fill="${w1}" stroke="${l}" stroke-width="1.5"/>`);
    r.push(`<rect x="${x}" y="${-h}" width="${w}" height="${h}" fill="${w1}" stroke="${l}" stroke-width="1.5"/>`);
    const cols = Math.max(2, Math.floor(w / 76)),
      step = w / cols;
    for (let fl = 0; fl < 2; fl++)
      for (let i = 0; i < cols; i++) {
        const wx = x + step * (i + 0.5) - 17,
          wy = -h + 26 + fl * 118,
          lit = night && (i * 3 + fl * 5 + k) % 4 === 0;
        if (fl === 1 && i === k % cols) {
          r.push(
            `<rect x="${wx - 3}" y="-104" width="40" height="104" fill="${night ? mix(A('#6E8F86'), '#33426F', 0.3) : '#A9BDB5'}" stroke="${l}" stroke-width="1.5"/><circle cx="${wx + 29}" cy="-50" r="2" fill="${l}"/>`
          );
          continue;
        }
        if (h < 230 && fl === 1) {
          r.push(
            `<rect x="${wx}" y="-96" width="34" height="52" fill="${lit ? '#FFD98A' : night ? '#33436B' : '#C6D7D8'}" stroke="${l}" stroke-width="1.5"/>`
          );
          continue;
        }
        r.push(
          `<rect x="${wx}" y="${wy}" width="34" height="58" fill="${lit ? '#FFD98A' : night ? '#33436B' : '#C6D7D8'}" stroke="${l}" stroke-width="1.5"/><path d="M${wx + 17} ${wy} v58 M${wx} ${wy + 24} h34" stroke="${l}" stroke-width="1.2"/>`
        );
        r.push(
          `<rect x="${wx - 15}" y="${wy}" width="13" height="58" fill="${w1}" stroke="${l}" stroke-width="1.2"/><rect x="${wx + 36}" y="${wy}" width="13" height="58" fill="${w1}" stroke="${l}" stroke-width="1.2"/>`
        );
      }
    return r.join('');
  };
  const rc = roof === 'ardoise' ? '#6B7480' : roof === 'canal' ? '#D08A5C' : '#B9583A';
  const low = building === 'SHED';
  const nb = low
    ? [
        house(L - 330, 190, 210, rc, '#EDE3D2', 1),
        house(L - 640, 230, 236, rc, '#E3D6C4', 2),
        house(L - 960, 210, 214, rc, '#EFE8DA', 3),
        house(Rr + 150, 200, 214, rc, '#E9DECB', 2),
        house(Rr + 460, 230, 240, rc, '#EFE5D3', 5),
        house(Rr + 800, 220, 214, rc, '#E3D6C4', 1)
      ]
    : [
        house(L - 212, 212, 372, rc, '#E7D9C3', 1),
        house(L - 470, 250, 330, rc, '#F0E6D6', 2),
        house(L - 750, 270, 390, rc, '#DFD3C2', 3),
        house(L - 1010, 250, 340, rc, '#EFE5D3', 0),
        house(Rr, 230, 350, rc, '#EADFCB', 2),
        house(Rr + 238, 260, 396, rc, '#E3D6C4', 5),
        house(Rr + 506, 240, 336, rc, '#F0E8DA', 1),
        house(Rr + 754, 260, 380, rc, '#E7DCCB', 4)
      ];

  /* ───────── sol ───────── */
  const pave = night ? '#4A5276' : '#DDD3C2',
    kerb = night ? '#5D658B' : '#EDE5D7',
    road = night ? '#1A1D33' : '#3A342F';
  const ground = [
    `<rect x="${-W2}" y="0" width="${2 * W2}" height="34" fill="${pave}"/>`,
    `<path d="M${-W2} 0 H${W2}" stroke="${ln}" stroke-width="2.2"/>`
  ];
  for (let x = -W2; x < W2; x += 58) ground.push(`<path d="M${x} 1 l-9 25" stroke="${night ? '#363E60' : '#BFB3A0'}" stroke-width="1.3"/>`);
  ground.push(`<rect x="${-W2}" y="26" width="${2 * W2}" height="12" fill="${kerb}" stroke="${ln}" stroke-width="1.6"/>`);
  ground.push(`<rect x="${-W2}" y="38" width="${2 * W2}" height="400" fill="${road}"/>`);

  /* ───────── objets ───────── */
  const plate = (x, y, t, w = 60) => {
    const h = w * 0.235;
    return (
      R(x - w / 2, y - h / 2, w, h, '#FFFFFF', { rx: 2, sw: 1.4 }) +
      `<rect x="${x - w / 2 + 0.7}" y="${y - h / 2 + 0.7}" width="${w * 0.11}" height="${h - 1.4}" fill="#1F4FA8"/><rect x="${x + w / 2 - 0.7 - w * 0.11}" y="${y - h / 2 + 0.7}" width="${w * 0.11}" height="${h - 1.4}" fill="#1F4FA8"/>` +
      T(x + w / 2 - w * 0.063, y + h * 0.3, dept(c.zipCode), w * 0.075, '#FFFFFF', { f: "'Geist'", w: 700 }) +
      T(x, y + h * 0.31, t, w * 0.142, '#15110D', { f: "'JetBrains Mono'", w: 700 })
    );
  };

  /* voiture vue de derrière ; `by` = sol */
  const rear = (cx, by, col, pl, k = 1, up = false) => {
    const b = A(col),
      bd = A(mix(col, '#1B1612', 0.28)),
      bl = A(mix(col, '#FFFFFF', 0.28)),
      g = [];
    if (up) g.push(P('M-46 -14 H46 M-8 -14 V-6 H8 V-14', 'none', 5, { st: A('#5B5650') }), R(24, -12, 22, 8, A('#8A847B'), { rx: 3, sw: 1.6 }));
    g.push(R(-59, -28, 21, 28, A('#2A2622'), { rx: 5 }), R(38, -28, 21, 28, A('#2A2622'), { rx: 5 }));
    g.push(
      P(
        'M-65 -36 C-67 -54 -65 -64 -58 -72 L-47 -101 C-44 -109 -37 -112 -27 -112 L27 -112 C37 -112 44 -109 47 -101 L58 -72 C65 -64 67 -54 65 -36 L63 -20 C62 -15 59 -13 55 -13 L-55 -13 C-59 -13 -62 -15 -63 -20 Z',
        b
      )
    );
    g.push(P('M-57 -71 H57', 'none', 1.4, { st: bd }));
    g.push(
      P(
        'M-40 -100 C-38 -105 -34 -106 -28 -106 L28 -106 C34 -106 38 -105 40 -100 L49 -78 C50 -75 48 -73 45 -73 L-45 -73 C-48 -73 -50 -75 -49 -78 Z',
        night ? '#2A3860' : '#AFC6CC',
        1.8
      )
    );
    g.push(`<path d="M-24 -105 L-8 -105 L-26 -74 L-43 -74 Z" fill="#FFFFFF" opacity=".34"/>`);
    g.push(P('M4 -74 L24 -86', 'none', 1.8));
    g.push(
      P('M-64 -54 C-64 -62 -60 -67 -52 -68 L-39 -66 L-41 -53 Z', '#D2382A', 1.8),
      P('M64 -54 C64 -62 60 -67 52 -68 L39 -66 L41 -53 Z', '#D2382A', 1.8)
    );
    g.push(`<path d="M-60 -59 L-42 -60 L-42 -56 L-62 -55Z M60 -59 L42 -60 L42 -56 L62 -55Z" fill="#F6B45A"/>`);
    g.push(P('M-41 -52 L-37 -36 H37 L41 -52', 'none', 1.4, { st: bd }));
    g.push(C(0, -60, 4, bl, 1.4));
    g.push(P('M-64 -30 H64 L62 -20 C61 -15 59 -13 55 -13 L-55 -13 C-59 -13 -62 -15 -63 -20 Z', A('#3A342F'), 1.8));
    g.push(R(-54, -26, 15, 5, '#D2382A', { sw: 1 }), R(39, -26, 15, 5, '#D2382A', { sw: 1 }));
    if (pl) g.push(plate(0, -43, pl, 62));
    return G(`translate(${cx} ${by}) scale(${k})`, g.join(''));
  };

  /* mécanicien de dos, les bras levés sous la voiture */
  const mech = (cx, by, k = 1, armsUp = true) => {
    const bl = A('#2F5D86'),
      bd = A('#234766'),
      sk = A('#C98F6B'),
      g = [];
    const arm = d => P(d, 'none', 10.4) + P(d, 'none', 6.6, { st: bl });
    g.push(R(-14, -7, 13, 7, A('#2A2622'), { rx: 2, sw: 1.6 }), R(1, -7, 13, 7, A('#2A2622'), { rx: 2, sw: 1.6 }));
    if (armsUp) g.push(C(-17, -98, 3.6, sk, 1.6), C(17, -98, 3.6, sk, 1.6), arm('M-13 -64 L-21 -80 L-17 -94'), arm('M13 -64 L21 -80 L17 -94'));
    else if (armsUp === null)
      g.push(C(-37, -60, 3.6, sk, 1.6), C(-33, -48, 3.6, sk, 1.6), arm('M12 -64 L-4 -50 L-30 -49'), arm('M-12 -64 L-24 -58 L-34 -60'));
    else g.push(C(-19, -38, 3.6, sk, 1.6), C(19, -38, 3.6, sk, 1.6), arm('M-13 -64 L-19 -42'), arm('M13 -64 L19 -42'));
    g.push(P('M-14 -66 C-15 -50 -13 -42 -13 -36 L-13 -5 L-1 -5 L0 -30 L1 -5 L13 -5 L13 -36 C13 -42 15 -50 14 -66 C9 -71 -9 -71 -14 -66 Z', bl, 1.8));
    g.push(P('M-9 -69 L6 -44 M9 -69 L-6 -44 M-13 -43 H13', 'none', 1.5, { st: bd }));
    g.push(R(-3.5, -75, 7, 7, sk, { sw: 1.4 }), C(0, -80, 8.6, A('#4A3324'), 1.8), P('M-9 -81 C-9 -92 9 -92 9 -81 Z', A('#E8531A'), 1.8));
    return G(`translate(${cx} ${by}) scale(${k})`, g.join(''));
  };

  const tyres = (x, y, k = 1) =>
    G(
      `translate(${x} ${y}) scale(${k})`,
      [0, 1, 2]
        .map(
          i =>
            R(-29 + (i % 2) * 3, -16 * (i + 1), 58, 16, A('#2E2925'), { rx: 7, sw: 1.8 }) +
            `<path d="M${-20 + (i % 2) * 3} ${-16 * i - 12} v8 M${-10 + (i % 2) * 3} ${-16 * i - 12} v8 M${(i % 2) * 3} ${-16 * i - 12} v8 M${10 + (i % 2) * 3} ${-16 * i - 12} v8 M${20 + (i % 2) * 3} ${-16 * i - 12} v8" stroke="${A('#5B5650')}" stroke-width="1.6"/>`
        )
        .join('')
    );
  const cat = (x, y, k = 1) =>
    G(
      `translate(${x} ${y}) scale(${k})`,
      P('M-20 0 C-24 -12 -10 -19 4 -17 C16 -16 23 -8 22 0 Z', A('#E88A3C'), 1.8) +
        P('M22 0 C27 -2 26 -9 20 -9', 'none', 1.8) +
        P('M2 -17 L1 -10 M9 -16 L9 -9 M15 -13 L16 -7', 'none', 1.5, { st: A('#A9521B') }) +
        P('M-27 -4 C-29 -12 -26 -15 -26 -19 L-20 -14 L-14 -14 L-9 -19 C-8 -14 -6 -11 -8 -4 C-11 2 -24 2 -27 -4 Z', A('#E88A3C'), 1.8) +
        P('M-22 -7 q2 1.6 4 0 M-15 -7 q2 1.6 4 0', 'none', 1.3),
      ' class="cat"'
    );
  const laurel = (x, y, k = 1) =>
    G(
      `translate(${x} ${y}) scale(${k})`,
      P('M0 -22 V-60', 'none', 4.5, { st: A('#6B4A32') }) +
        C(0, -84, 28, A('#5E8A5A'), 2.2) +
        P('M-14 -88 q5 -6 10 0 M2 -98 q5 -6 10 0 M4 -78 q5 -6 10 0 M-10 -72 q5 -6 10 0 M-18 -76 q3 -4 6 0', 'none', 1.5, { st: A('#33573A') }) +
        P('M-17 -24 H17 L13 0 H-13 Z', A('#C46A3F')) +
        R(-19, -30, 38, 8, A('#D27E52'))
    );
  const lampOn = night;
  const goose = (x, y) =>
    P(`M${x} ${y} C${x} ${y - 24} ${x + 24} ${y - 26} ${x + 24} ${y - 10}`, 'none', 2.6) +
    P(`M${x + 10} ${y - 2} L${x + 38} ${y - 2} L${x + 31} ${y - 14} H${x + 17} Z`, A('#3A342F'), 1.8) +
    (lampOn ? `<ellipse cx="${x + 24}" cy="${y - 1}" rx="12" ry="3.4" fill="#FFF3D0"/>` : '');
  const boardA = (x, y) => {
    const l = s.slot || [];
    const day = l[1] || 'demain';
    return G(
      `translate(${x} ${y})`,
      P('M-38 0 L-32 -92 H32 L38 0 M-38 0 h6 M38 0 h-6', 'none', 3) +
        P('M-35 -10 L-30 -90 H30 L35 -10 Z', A('#26221E')) +
        P('M-31.5 -14 L-27 -86 H27 L31.5 -14 Z', 'none', 1.4, { st: A('#C9A46B') }) +
        T(0, -71, l[0] || 'Place libre', 6.7, '#E9DFCB', { f: "'Geist'", w: 500 }) +
        T(0, -52, day, Math.min(12.5, 95 / day.length), '#FFFFFF', { w: 700 }) +
        T(0, -29, l[2] || '8 h 30', 17.5, '#FFFFFF', { w: 800 }),
      ' class="slot-board"'
    );
  };

  /* vélo de profil ; `y` = sol */
  const bike = (x, y, k, col, elec = false) => {
    const w = r => C(0, 0, r, 'none', 3.4) + C(0, 0, r, 'none', 1.2, { st: A('#EDE5D7') });
    const sp = Array.from({ length: 10 }, (_, i) => {
      const a = (i * Math.PI) / 5;
      return `M0 0 L${(Math.cos(a) * 25).toFixed(1)} ${(Math.sin(a) * 25).toFixed(1)}`;
    }).join(' ');
    const f = A(col),
      tube = d => P(d, 'none', 6.4) + P(d, 'none', 3.4, { st: f });
    return G(
      `translate(${x} ${y}) scale(${k})`,
      G('translate(-44 -27)', P(sp, 'none', 0.8) + w(27) + C(0, 0, 4, A('#8A847B'), 1.4)) +
        G('translate(46 -27)', P(sp, 'none', 0.8) + w(27) + C(0, 0, 3, A('#8A847B'), 1.4)) +
        tube('M-44 -27 L-6 -27 L-20 -66 Z') +
        tube('M-18 -60 L30 -64 M-6 -27 L33 -56') +
        tube('M46 -27 L28 -74') +
        (elec ? P('M4 -36 L26 -53 L31 -46 L10 -29 Z', A('#26221E'), 1.6) : '') +
        C(-6, -27, 7, A('#CFC6B6'), 1.6) +
        P('M-6 -27 L2 -15 M-2 -15 h9', 'none', 2.6) +
        P('M-44 -23 H-5 M-44 -31 L-7 -33', 'none', 1.2) +
        P('M-20 -66 L-23 -77 M-34 -79 C-28 -82 -18 -80 -12 -77 C-16 -74 -28 -74 -34 -79 Z', A('#4A3324'), 2) +
        P('M28 -74 L26 -84 C32 -88 42 -86 44 -78', 'none', 3)
    );
  };

  /* moto de profil ; `by` = sol */
  const moto = (cx, by, col, k = 1) => {
    const f = A(col),
      dk = A('#26221E'),
      gr = A('#A9A296'),
      w = x => C(x, -24, 23, dk, 2.2) + C(x, -24, 13, A('#D9D2C4'), 1.8) + C(x, -24, 4, dk, 1.2);
    return G(
      `translate(${cx} ${by}) scale(${k})`,
      P('M-42 -24 L-10 -32', 'none', 7) +
        P('M-42 -24 L-10 -32', 'none', 3.6, { st: gr }) +
        w(-42) +
        w(44) +
        P('M44 -24 L28 -74', 'none', 7.4) +
        P('M44 -24 L28 -74', 'none', 4, { st: gr }) +
        P('M22 -46 C34 -52 58 -50 66 -34 L58 -36 C50 -46 38 -46 26 -40 Z', f, 1.8) +
        P('M-18 -52 H16 L18 -24 H-14 Z', gr, 2) +
        P('M-15 -45 H15 M-14 -39 H16 M-14 -33 H16', 'none', 1.3) +
        P('M8 -28 C-2 -18 -16 -16 -56 -20 L-56 -26 C-24 -24 -6 -26 2 -34 Z', A('#CFC8BB'), 1.8) +
        P('M-8 -52 C-10 -68 2 -78 18 -76 C28 -75 32 -68 30 -60 L24 -50 Z', f, 2.2) +
        P('M-52 -66 C-40 -62 -22 -60 -8 -62 L-6 -52 L-36 -54 C-44 -56 -50 -60 -52 -66 Z', dk, 2) +
        P('M28 -74 L16 -86', 'none', 4) +
        C(35, -68, 6.4, A('#FBEFCB'), 1.8)
    );
  };

  /* ───────── façade ───────── */
  const b = [];
  const stripes = (x, y, w, h, step, col, sw = 1) => {
    let d = '';
    for (let i = step; i < w; i += step) d += `M${(x + i).toFixed(1)} ${y} v${h} `;
    return `<path d="${d}" stroke="${col}" stroke-width="${sw}" fill="none"/>`;
  };
  const bricks = (x, y, w, h, col) => {
    let d = '';
    for (let r = 0; r < h / 11; r++)
      for (let q = 0; q < w / 26; q++)
        if ((r * 7 + q * 13 + r * q) % 9 < 2) d += `M${(x + q * 26 + (r % 2) * 13 + 3).toFixed(1)} ${(y + r * 11 + 5).toFixed(1)} h15 `;
    return `<path d="${d}" stroke="${col}" stroke-width="3" fill="none" opacity=".55"/>`;
  };

  if (building === 'TOWNHOUSE') {
    const ry = -422,
      rh = 78,
      rf = A(roof === 'ardoise' ? '#59626F' : roof === 'canal' ? '#D17B4A' : '#B4512F'),
      rl = A(roof === 'ardoise' ? '#434B57' : roof === 'canal' ? '#A95A30' : '#8C3C22');
    const chim = x =>
      R(x, ry - rh - 26, 34, 50, A('#B8694A')) +
      R(x - 4, ry - rh - 32, 42, 9, A('#D9C8AE')) +
      R(x + 5, ry - rh - 45, 9, 13, A('#C46A3F'), { sw: 1.8 }) +
      R(x + 20, ry - rh - 45, 9, 13, A('#C46A3F'), { sw: 1.8 });
    b.push(chim(L + 46), chim(Rr - 88));
    b.push(P(`M${L - 14} ${ry} L${L + 22} ${ry - rh} H${Rr - 22} L${Rr + 14} ${ry} Z`, rf));
    let d = '';
    for (let r = 1; r < 6; r++) {
      const y = ry - r * 13,
        ins = -14 + (r * 36) / 6;
      if (roof === 'ardoise') {
        d += `M${L + ins + 4} ${y} H${Rr - ins - 4} `;
        for (let x = L + ins + 12 + (r % 2) * 11; x < Rr - ins - 8; x += 22)
          if ((((Math.round(x / 22) * 3 + r * 5) % 7) + 7) % 7 > 2) d += `M${x.toFixed(1)} ${y} v13 `;
      } else for (let x = L + ins + 6; x < Rr - ins - 12; x += 15) d += `M${x.toFixed(1)} ${y} q7.5 ${roof === 'canal' ? 7 : 4.5} 15 0 `;
    }
    b.push(`<path d="${d}" fill="none" stroke="${rl}" stroke-width="1.3"/>`);
    /* lucarne */
    b.push(
      R(-24, ry - 60, 48, 52, pal.wallL),
      P(`M-32 ${ry - 58} L0 ${ry - 86} L32 ${ry - 58} Z`, rf),
      R(-14, ry - 48, 28, 34, night ? pal.lit : pal.glass, { sw: 1.8 }),
      P(`M0 ${ry - 48} v34 M-14 ${ry - 32} h28`, 'none', 1.5)
    );
    b.push(R(L, ry, bw, -ry, pal.wall), R(L - 10, ry - 4, bw + 20, 13, pal.wallL), R(L - 5, ry + 9, bw + 10, 6, pal.stone, { sw: 1.6 }));
    for (let i = 0, y = ry + 16; y < -30; i++, y += 24) {
      const w = i % 2 ? 17 : 26;
      b.push(R(L, y, w, 23, pal.wallL, { sw: 1.4 }), R(Rr - w, y, w, 23, pal.wallL, { sw: 1.4 }));
    }
    b.push(R(L, -GF, bw, 9, pal.wallL, { sw: 1.8 }));
    /* fenêtres de l'étage */
    const wn = bw > 640 ? 4 : 3,
      step = (bw - 120) / wn;
    for (let i = 0; i < wn; i++) {
      const x = L + 60 + step * (i + 0.5),
        y = ry + 34,
        lit = night && i !== 1,
        gl = lit ? pal.lit : pal.glass;
      b.push(R(x - 27, y - 4, 54, 92, pal.wallL, { sw: 1.8 }), R(x - 22, y, 44, 84, gl, { sw: 1.8 }));
      b.push(
        lit
          ? `<path d="M${x - 21} ${y + 1} h13 q-2 40 -13 60 z M${x + 21} ${y + 1} h-13 q2 40 13 60 z" fill="#FFF3D6"/>`
          : `<path d="M${x - 21} ${y + 1} h12 q-2 40 -12 62 z M${x + 21} ${y + 1} h-12 q2 40 12 62 z" fill="${A('#F7F3EA')}"/>`
      );
      b.push(P(`M${x} ${y} v84 M${x - 22} ${y + 28} h44`, 'none', 1.6), R(x - 32, y + 88, 64, 7, pal.wallL, { sw: 1.8 }));
      for (const sx of [x - 53, x + 28]) {
        b.push(R(sx, y - 2, 25, 88, pal.door, { sw: 1.8 }));
        let q = '';
        for (let k = 8; k < 84; k += 7) if (k < 38 || k > 46) q += `M${sx + 5} ${y - 2 + k} h15 `;
        b.push(`<path d="${q}" stroke="${pal.doorD}" stroke-width="1.5"/>`);
      }
      if (i === (wn > 3 ? 2 : 1)) {
        b.push(R(x - 30, y + 76, 60, 13, A('#C46A3F'), { sw: 1.8 }));
        for (let k = 0; k < 7; k++) b.push(C(x - 25 + k * 8.4, y + 73 - (k % 2) * 4, 5, A(k % 3 ? '#D2382A' : '#E98A78'), 1.4));
      }
    }
  } else if (building === 'BRICK_WORKSHOP') {
    const t = Math.max(3, Math.round(bw / 190)),
      w = bw / t;
    for (let i = 0; i < t; i++) {
      const x = L + i * w;
      b.push(P(`M${x} ${-GF} V${-GF - 96} L${x + w} ${-GF} Z`, pal.wall));
      b.push(
        P(`M${x - 3} ${-GF - 100} L${x + w + 4} ${-GF + 2}`, 'none', 7),
        P(`M${x - 3} ${-GF - 100} L${x + w + 4} ${-GF + 2}`, 'none', 3.4, { st: A('#7B8590') })
      );
      b.push(
        P(`M${x + 14} ${-GF - 12} V${-GF - 66} L${x + w * 0.55} ${-GF - 12} Z`, night ? pal.lit : pal.glass, 1.8),
        P(`M${x + 14 + w * 0.18} ${-GF - 12} V${-GF - 42}`, 'none', 1.5)
      );
    }
    b.push(R(L, -GF, bw, GF, pal.wall), bricks(L + 4, -GF + 4, bw - 8, GF - 44, pal.wallD), R(L, -GF, bw, 8, pal.wallL, { sw: 1.8 }));
    for (const x of [L, Rr - 22]) b.push(R(x, -GF, 22, GF, pal.stone, { sw: 1.8 }));
  } else {
    b.push(R(L, -GF, bw, GF, pal.wall), stripes(L, -GF + 20, bw, GF - 20, 11, pal.wallD, 1.1));
    b.push(R(L - 6, -GF - 8, bw + 12, 26, pal.accent), R(L - 6, -GF + 18, bw + 12, 5, pal.wallL, { sw: 1.6 }));
  }
  /* soubassement */
  b.push(R(L, -34, bw, 34, pal.stone));

  /* enseigne */
  const F = SIGN_FONTS[sign],
    [pre, main] = splitName(c.signText);
  const sH = building === 'SHED' ? 84 : 72,
    sY = building === 'SHED' ? -GF + 34 : -GF + 21,
    sX = L + 30,
    sW = bw - 60;
  const signBg = { PAINTED: accent, DECO: '#F6EAD2', NEON: '#26221E', MODERN: '#FFFFFF' }[sign];
  const inkOn = lum(signBg) > 0.62 ? '#1B1612' : '#FFF6E6';
  const txtC = sign === 'DECO' ? mix(accent, '#1B1612', lum(accent) > 0.6 ? 0.45 : 0.08) : sign === 'NEON' ? '#FFD9A6' : inkOn;
  const lit = h => (night ? mix(h, '#FFE9C0', 0.1) : h);
  b.push(R(sX, sY, sW, sH, lit(signBg), { rx: sign === 'MODERN' ? 6 : 2 }));
  if (sign === 'PAINTED') b.push(R(sX + 6, sY + 6, sW - 12, sH - 12, 'none', { sw: 1.6, st: txtC }));
  if (sign === 'NEON') b.push(R(sX + 6, sY + 6, sW - 12, sH - 12, 'none', { sw: 2, st: accent, rx: 8 }));
  const up = t => (F.uppercase ? t.toLocaleUpperCase('fr') : t);
  const mt = up(main);
  const inner = sW - (sign === 'DECO' ? 120 : 44);
  let z = ((sH * (pre ? 0.66 : 0.82)) / F.capHeight) * (sign === 'NEON' ? 0.84 : 0.86),
    mw = textWidth(mt, F, z) * (1 + F.spacing);

  /* mot courant sur la même ligne, à gauche du nom */
  let pz = Math.min(z * 0.52, 34),
    pw = pre ? textWidth(up(pre), F, pz) * (1 + F.spacing) + 12 : 0;
  if (pw + mw > inner) {
    const k = inner / (pw + mw);
    z *= k;
    mw *= k;
    pz *= k;
    pw *= k;
  }
  const stack = pre && z < sH * 0.5; // nom long : deux lignes
  const lampId = id('l');
  defs.push(
    `<linearGradient id="${lampId}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF0C2" stop-opacity=".62"/><stop offset="1" stop-color="#FFE7A8" stop-opacity="0"/></linearGradient>`
  );
  const lamps = bw > 640 ? [-0.32, 0, 0.32] : [-0.27, 0.27];
  if (night)
    lamps.forEach(k => {
      const x = k * bw - 24;
      b.push(`<path d="M${x + 14} ${sY + 1} L${x - 34} ${sY + sH - 1} H${x + 82} L${x + 34} ${sY + 1} Z" fill="url(#${lampId})"/>`);
    });
  const glow = night ? ` style="filter:drop-shadow(0 0 7px ${sign === 'NEON' ? accent : '#FFD98A'})"` : '';
  if (stack) {
    let z2 = (sH * 0.5) / F.capHeight,
      w2 = textWidth(mt, F, z2) * (1 + F.spacing);
    if (w2 > inner) z2 *= inner / w2;
    b.push(
      `<g${glow}>` +
        T(0, sY + sH * 0.36, up(pre), (Math.min(sH * 0.26, z2 * 0.55) / F.capHeight) * 0.8, txtC, { f: F.family, w: F.weight, ls: F.spacing * 14 }) +
        T(0, sY + sH * 0.52 + z2 * F.capHeight * 0.62, mt, z2, txtC, { f: F.family, w: F.weight, ls: F.spacing * z2 }) +
        '</g>'
    );
  } else {
    const x0 = -(pw + mw) / 2,
      by = sY + sH / 2 + (z * F.capHeight) / 2;
    b.push(
      `<g${glow}>` +
        (pre ? T(x0, by, up(pre), pz, txtC, { f: F.family, w: F.weight, a: 'start', ls: F.spacing * pz }) : '') +
        T(x0 + pw, by, mt, z, txtC, { f: F.family, w: F.weight, a: 'start', ls: F.spacing * z }) +
        '</g>'
    );
  }
  if (sign === 'DECO')
    for (const k of [-1, 1])
      for (let i = 0; i < 3; i++)
        b.push(P(`M${k * (sW / 2 - 14)} ${sY + sH / 2 - 14 + i * 14} H${k * (sW / 2 - 50 + i * 6)}`, 'none', 5, { st: lit(accent) }));
  /* lampes au-dessus de l'enseigne */
  lamps.forEach(k => b.push(goose(k * bw - 24, sY - 1)));

  /* enseigne drapeau */
  const word = { CYCLE: 'CYCLES', MOTO: 'MOTOS' }[type] || 'GARAGE';
  const fx = Rr + 6,
    fy = building === 'SHED' ? -GF - 118 : building === 'BRICK_WORKSHOP' ? -GF - 66 : -404,
    fh = 128;
  const blade =
    P(`M${fx - 14} ${fy + 20} H${fx + 4} M${fx - 14} ${fy + fh - 20} H${fx + 4}`, 'none', 4) +
    R(fx, fy, 30, fh, lit(sign === 'NEON' ? '#26221E' : accent), { rx: 4 }) +
    `<g${glow}>` +
    [...word]
      .map((ch, i) =>
        T(fx + 15, fy + 22 + i * 19.4, ch, 18, sign === 'NEON' ? '#FFD9A6' : lum(accent) > 0.62 ? '#1B1612' : '#FFF6E6', {
          f: "'Big Shoulders Display'",
          w: 800
        })
      )
      .join('') +
    '</g>';
  if (building !== 'SHED') b.push(blade);
  else
    b.push(
      P(`M${Rr - 18} ${-GF - 8} V${-GF - 60} M${Rr - 40} ${-GF - 8} V${-GF - 60}`, 'none', 4),
      R(Rr - 118, -GF - 62, 118, 36, lit(accent), { rx: 4 }),
      `<g${glow}>` +
        T(Rr - 59, -GF - 35, word, 26, lum(accent) > 0.62 ? '#1B1612' : '#FFF6E6', { f: "'Big Shoulders Display'", w: 800, ls: 2 }) +
        '</g>'
    );

  /* ───────── portes et rideaux ───────── */
  const roll = (x, w, h, slats) => {
    const cl = id('c');
    defs.push(`<clipPath id="${cl}"><rect x="${x}" y="${-h}" width="${w}" height="${h}"/></clipPath>`);
    const g = [];
    if (slats) {
      g.push(R(x, -h, w, h, A('#A9A296'), { sw: 0 }));
      for (let y = -h + 8; y < 0; y += 8) g.push(`<path d="M${x} ${y} h${w}" stroke="${A('#847D72')}" stroke-width="1.4"/>`);
      g.push(R(x, -10, w, 10, A('#6E675D'), { sw: 1.8 }));
    } else {
      const ph = h / 5;
      g.push(R(x, -h, w, h, pal.door, { sw: 0 }));
      for (let i = 0; i < 5; i++) {
        const y = -h + i * ph;
        g.push(R(x, y, w, ph, pal.door, { sw: 1.8 }));
        if (i === 1) {
          const k = w > 170 ? 4 : 3,
            ww = (w - 24) / k;
          for (let j = 0; j < k; j++)
            g.push(
              R(x + 12 + j * ww + 4, y + 7, ww - 8, ph - 14, pal.glass, { rx: 3, sw: 1.6 }) +
                `<path d="M${x + 12 + j * ww + 10} ${y + ph - 9} l10 ${-(ph - 18)}" stroke="${pal.glassL}" stroke-width="3"/>`
            );
        } else g.push(`<path d="M${x + 14} ${y + ph / 2} h${w - 28}" stroke="${pal.doorD}" stroke-width="1.5"/>`);
      }
      g.push(R(x + w / 2 - 12, -16, 24, 6, A('#3A342F'), { rx: 3, sw: 1.4 }));
    }
    const lift = slats ? h - 16 : h - 20;
    return `<g clip-path="url(#${cl})"><g class="roll" data-lift="${-lift}" transform="translate(0 ${open ? -lift : 0})">${g.join('')}</g></g>`;
  };

  if (!bikeShop) {
    for (let i = 0; i < n; i++) {
      const x = L + pad + i * (dW + gap),
        cx = x + dW / 2,
        cl = id('d');
      defs.push(`<clipPath id="${cl}"><rect x="${x}" y="${-dH}" width="${dW}" height="${dH}"/></clipPath>`);
      const wallI = night ? '#FFDD9C' : '#E6D3AE',
        sideI = night ? '#E9BE78' : '#CBB68E',
        floorI = night ? '#C79E67' : '#A99A83',
        g = [];
      g.push(
        `<rect x="${x}" y="${-dH}" width="${dW}" height="${dH}" fill="${sideI}"/>`,
        `<rect x="${x + 16}" y="${-dH}" width="${dW - 32}" height="${dH - 24}" fill="${wallI}"/>`,
        `<path d="M${x} 0 L${x + 16} -24 H${x + dW - 16} L${x + dW} 0Z" fill="${floorI}"/>`,
        `<path d="M${x + 16} ${-dH} V-24 H${x + dW - 16} V${-dH} M${x + 16} -24 L${x} 0 M${x + dW - 16} -24 L${x + dW} 0" fill="none" stroke="${INK}" stroke-width="1.3"/>`
      );
      g.push(`<rect x="${cx - 40}" y="${-dH + 24}" width="80" height="6" rx="3" fill="#FFFBEF" stroke="${INK}" stroke-width="1.3"/>`);
      if (type === 'MOTO' && i < 2) {
        const hL = (...a) => (night ? unA(() => moto(...a)) : moto(...a));
        if (i === 0) {
          const ty = 44;
          g.push(P(`M${cx - 40} -4 L${cx + 34} ${-ty} M${cx + 34} -4 L${cx - 40} ${-ty}`, 'none', 4.6, { st: '#48697F' }));
          g.push(R(cx - 62, -ty - 5, 118, 7, '#5F87A6', { sw: 1.7 }));
          g.push(hL(cx - 4, -ty - 5, '#C8462F', 0.86));
          g.push(mechLit(cx + 52, -3, 0.92, null));
        } else g.push(C(x + 40, -112, 15, 'none', 4), C(x + 76, -112, 15, 'none', 4), hL(cx, -3, '#2F6F7E', 1));
      } else if (i % 3 === 0) {
        /* pont élévateur */
        const up = 82,
          post = px => R(px, -dH + 40, 9, dH - 46, '#5F87A6', { sw: 1.7 }) + R(px - 5, -8, 19, 7, '#48697F', { sw: 1.6 });
        g.push(post(x + 20), post(x + dW - 29));
        g.push(
          `<g transform="translate(0 ${-up})">${R(x + 28, -7, dW - 56, 5, '#48697F', { sw: 1.5 })}${rearLit(cx, -3, '#3F7A8C', 'OU-VE-RT', 0.98, true)}</g>`,
          mechLit(cx + 6, -3, 0.8, true)
        );
      } else if (i % 3 === 1) {
        g.push(
          R(x + 24, -118, 40, 34, '#C9A46B', { sw: 1.5 }) +
            `<path d="M${x + 31} -112 v18 M${x + 39} -112 v14 M${x + 47} -112 v20 M${x + 55} -112 v12" stroke="${INK}" stroke-width="2.4" stroke-linecap="round"/>`
        );
        g.push(
          rearLit(cx, -3, '#C8462F', '', 0.94, false),
          `<g class="feet">${R(cx - 15, -17, 12, 17, '#2F5D86', { rx: 5, sw: 1.6 })}${R(cx + 3, -17, 12, 17, '#2F5D86', { rx: 5, sw: 1.6 })}${R(cx - 14, -13, 10, 13, '#D9CDB8', { rx: 4.5, sw: 1.5 })}${R(cx + 4, -13, 10, 13, '#D9CDB8', { rx: 4.5, sw: 1.5 })}<path d="M${cx - 12} -9 h6 M${cx - 12} -5 h6 M${cx + 6} -9 h6 M${cx + 6} -5 h6" stroke="${INK}" stroke-width="1.2"/></g>`
        );
      } else {
        for (let r = 0; r < 2; r++)
          for (let q = 0; q < 3; q++)
            g.push(C(x + 38 + q * 30, -102 + r * 32, 14, '#2E2925', 1.6), C(x + 38 + q * 30, -102 + r * 32, 5.5, '#D9CDB8', 1.4));
        g.push(
          R(x + 22, -42, dW - 46, 7, '#B98A55', { sw: 1.7 }),
          R(x + 28, -35, 8, 33, '#8C6539', { sw: 1.5 }),
          R(x + dW - 40, -35, 8, 33, '#8C6539', { sw: 1.5 }),
          R(x + 62, -58, 34, 16, '#D2382A', { sw: 1.6 }),
          R(x + 74, -62, 10, 4, '#D2382A', { sw: 1.4 })
        );
      }
      b.push(`<g class="hall" clip-path="url(#${cl})">${g.join('')}</g>`);
      if (night && open) b.push(`<path d="M${x} 0 L${x - 8} 25 H${x + dW + 8} L${x + dW} 0 Z" fill="#FFDD9C" opacity=".5"/>`);
      b.push(roll(x, dW, dH, false));
      b.push(R(x, -dH, dW, dH, 'none', { sw: 2.4 }), R(x - 7, -dH - 8, dW + 14, 9, pal.wallL, { sw: 1.8 }));
    }
    /* bureau */
    const ox = Rr - pad - off + 6,
      dx = ox + (n === 1 ? 14 : 4);
    b.push(
      R(dx, -136, 62, 136, pal.door),
      R(dx + 9, -126, 44, 66, open ? (night ? pal.lit : pal.glassL) : night ? '#2A3860' : pal.glass, { sw: 1.8 }),
      P(`M${dx + 9} -44 h44 v30 h-44 z`, 'none', 1.6, { st: pal.doorD }),
      C(dx + 54, -52, 3, A('#E9DFCB'), 1.4)
    );
    const lab = open ? 'OUVERT' : 'FERMÉ';
    b.push(
      P(`M${dx + 18} -112 L${dx + 31} -122 L${dx + 44} -112`, 'none', 1.3),
      R(dx + 12, -112, 38, 15, open ? '#2D6A4F' : '#B2382A', { sw: 1.6, rx: 2 }),
      T(dx + 31, -101.2, lab, 9, '#FFFFFF', { f: "'Geist'", w: 700, ls: 0.4 })
    );
    b.push(R(dx - 7, -4, 76, 5, pal.wallL, { sw: 1.6 }));
    const wx = dx + 76,
      ww = Rr - pad - wx + 8;
    if (ww > 40) {
      const gl = open ? (night ? pal.lit : pal.glassL) : pal.glass;
      b.push(R(wx, -124, ww, 66, gl));
      if (open) {
        let q = '';
        for (let y = -118; y < -96; y += 5) q += `M${wx + 3} ${y} h${ww - 6} `;
        b.push(`<path d="${q}" stroke="${night ? '#D9A553' : '#9FB4B5'}" stroke-width="1.6"/>`);
      }
      b.push(P(`M${wx + ww / 2} -124 v66`, 'none', 1.6), R(wx - 5, -58, ww + 10, 7, pal.wallL, { sw: 1.8 }));
    }
  } else {
    /* vitrine vélo : rideau de fer, store rayé, porte vitrée */
    const x = L + 26,
      w = 318,
      h = 158,
      cl = id('v');
    defs.push(`<clipPath id="${cl}"><rect x="${x}" y="${-h}" width="${w}" height="${h - 30}"/></clipPath>`);
    const g = [
      `<rect x="${x}" y="${-h}" width="${w}" height="${h}" fill="${night ? '#FFDD9C' : '#E9DCC0'}"/>`,
      `<path d="M${x} -46 H${x + w}" stroke="${INK}" stroke-width="1.3"/>`,
      `<rect x="${x}" y="-46" width="${w}" height="20" fill="${night ? '#D9A965' : '#C9B28A'}"/>`
    ];
    g.push(
      `<path d="M${x + 12} ${-h + 20} H${x + w - 12}" stroke="${INK}" stroke-width="3"/>`,
      `<path d="M${x + 60} ${-h + 20} v10 M${x + 104} ${-h + 20} v10" stroke="${INK}" stroke-width="2"/>`
    );
    g.push(open ? '' : bikeLit(x + 84, -34, 1, accent, true), bikeLit(x + 226, -34, 1, '#2F6F7E', false));
    for (let q = 0; q < 3; q++) g.push(C(x + 292, -h + 40 + q * 26, 11, 'none', 3), C(x + 292, -h + 40 + q * 26, 6, 'none', 1.2));
    b.push(
      R(x - 8, -h - 6, w + 16, h + 6, pal.door),
      `<g clip-path="url(#${cl})">${g.join('')}</g>`,
      `<path d="M${x + w * 0.36} -32 L${x + w * 0.5} ${-h + 4} h22 L${x + w * 0.36 + 22} -32 Z" fill="#FFFFFF" opacity=".2"/>`
    );
    b.push(
      R(x, -h, w, h - 30, 'none'),
      P(`M${x + w / 2} ${-h} V-30`, 'none', 2.2),
      P(`M${x + 14} -20 h${w / 2 - 28} v10 h-${w / 2 - 28} z M${x + w / 2 + 14} -20 h${w / 2 - 28} v10 h-${w / 2 - 28} z`, 'none', 1.5, {
        st: pal.doorD
      })
    );
    b.push(roll(x, w, h, true));
    const dx = x + w + 22,
      dw = 78;
    b.push(
      R(dx, -146, dw, 146, pal.door),
      R(dx + 10, -136, dw - 20, 100, open ? (night ? pal.lit : pal.glassL) : night ? '#2A3860' : pal.glass, { sw: 1.8 }),
      C(dx + dw - 14, -60, 3, A('#E9DFCB'), 1.4),
      R(dx + 10, -28, dw - 20, 18, 'none', { sw: 1.5, st: pal.doorD })
    );
    b.push(
      P(`M${dx + 25} -112 L${dx + 39} -124 L${dx + 53} -112`, 'none', 1.3),
      R(dx + 18, -112, 42, 16, open ? '#2D6A4F' : '#B2382A', { sw: 1.6, rx: 2 }),
      T(dx + 39, -100.4, open ? 'OUVERT' : 'FERMÉ', 9.6, '#FFFFFF', { f: "'Geist'", w: 700, ls: 0.4 })
    );
    b.push(R(dx - 6, -4, dw + 12, 5, pal.wallL, { sw: 1.6 }));
    /* store */
    const k = 12,
      aw = (w + 28) / k,
      ax = x - 14,
      ay = -GF + 97;
    let aws = '';
    for (let i = 0; i < k; i++) {
      const f = i % 2 ? A('#FBF4E4') : pal.accent;
      aws += P(`M${ax + i * aw} ${ay} h${aw} l0 26 a${aw / 2} 9 0 0 1 ${-aw} 0 z`, f, 1.6);
    }
    b.push(open ? aws : '');
  }

  function rearLit(...a) {
    return night ? unA(() => rear(...a)) : rear(...a);
  }
  function mechLit(...a) {
    return night ? unA(() => mech(...a)) : mech(...a);
  }
  function bikeLit(...a) {
    return night ? unA(() => bike(...a)) : bike(...a);
  }
  function unA(f) {
    inside = true;
    const r = f();
    inside = false;
    return r;
  }

  /* plaque de rue et numéro, l'un à côté de l'autre */
  if (c.street) {
    const st = c.street.trim(),
      m = st.match(/^(rue|avenue|av\.?|boulevard|bd|place|route|chemin|impasse|allée|quai|zone artisanale|za|zi)\b\s*(.*)$/i),
      a = m ? m[1] : '',
      q = m ? m[2] : st;
    const w = Math.max(64, Math.min(bikeShop ? 96 : 112, q.length * 6.6 + 18)),
      px = bikeShop ? Rr - 30 - w : Rr - 22 - w,
      py = bikeShop ? -178 : -164;
    const e = (x, w2) =>
      R(x, py, w2, 23, '#1F4FA8', { rx: 2, sw: 1.7 }) + R(x + 2.2, py + 2.2, w2 - 4.4, 18.6, 'none', { sw: 1, st: '#FFFFFF', rx: 1 });
    b.push(
      e(px, w),
      T(px + w / 2, py + 9.4, a, 6, '#FFFFFF', { f: "'Geist'", w: 500 }),
      T(px + w / 2, py + 18.2, q, Math.min(9.6, (w - 12) / (q.length * 0.56)), '#FFFFFF', { f: "'Geist'", w: 700 })
    );
    if (c.streetNumber)
      b.push(e(px - 30, 26), T(px - 17, py + 16, c.streetNumber, String(c.streetNumber).length > 2 ? 9 : 12, '#FFFFFF', { f: "'Geist'", w: 700 }));
  }

  /* guirlande de fin d'année */
  if (s.garlands) {
    const y0 = sY + sH + 5,
      k = Math.round(bw / 74),
      w = (bw - 20) / k,
      cols = ['#E8531A', '#F2B632', '#2D8A6A', '#D2382A', '#3F7CC0'];
    let d = `M${L + 10} ${y0}`,
      bl = '';
    for (let i = 0; i < k; i++) {
      const x = L + 10 + i * w;
      d += ` Q${x + w / 2} ${y0 + 20} ${x + w} ${y0}`;
      for (let j = 1; j < 4; j++) {
        const t = j / 4,
          bx = x + w * t,
          by = y0 + 20 * 2 * t * (1 - t) + 4,
          f = cols[(i * 3 + j) % 5];
        bl +=
          (night ? `<circle cx="${bx}" cy="${by}" r="9" fill="${f}" opacity=".28"/>` : '') +
          `<circle class="bulb" style="animation-delay:${((i * 3 + j) % 5) * 0.35}s" cx="${bx}" cy="${by}" r="3.7" fill="${night ? mix(f, '#FFFFFF', 0.25) : f}" stroke="${ln}" stroke-width="1.2"/>`;
      }
    }
    b.push(P(d, 'none', 1.5), bl);
  }

  /* ───────── trottoir ───────── */
  const pr = [];
  if (!bikeShop) {
    const ox = Rr - pad - off;
    pr.push(tyres(L + 6, 18, 0.92), cat(L + 8, 18 - 44, 0.86));
    pr.push(laurel(Rr + 4, 14, 0.84));
    if (s.slot) pr.push(boardA(Rr - 62, 22));
  } else {
    pr.push(laurel(L + 4, 14, 0.84));
    if (open)
      pr.push(
        G(`translate(${L + 96} 20)`, P('M0 0 V-92 M-20 0 H20', 'none', 5) + P('M0 0 V-92', 'none', 2, { st: A('#E8531A') })),
        bike(L + 108, -34, 0.98, '#C8462F'),
        mech(L + 196, 18, 1.02, null)
      );
    if (s.slot) pr.push(boardA(Rr - 24, 22));
    pr.push(cat(L + 312, 17, 0.95));
  }

  out.push(
    `<g class="sky">${sky.join('')}</g><g>${bg.join('')}</g><g>${nb.join('')}</g>`,
    ground.join(''),
    `<g>${b.join('')}</g><g>${pr.join('')}</g>`
  );
  return { svg: `<defs>${defs.join('')}</defs>` + out.join(''), bw, top, L, R: Rr };
}

/** Ce que le gérant peut choisir dans « Ma page ». */
export const BUILDINGS = { TOWNHOUSE: 'Maison de ville', BRICK_WORKSHOP: 'Atelier en briques', SHED: 'Hangar' };
export const SIGNS = { PAINTED: 'Peinte', DECO: 'Années 30', NEON: 'Néon', MODERN: 'Moderne' };
export const ACCENTS = {
  '#C8401C': 'Rouge',
  '#1F4FA8': 'Bleu',
  '#2D6A4F': 'Vert',
  '#26221E': 'Noir',
  '#7E2433': 'Bordeaux',
  '#E3AE36': 'Jaune',
  '#2F6F7E': 'Canard'
};
export const WALLS = {
  '#EFE3CF': 'Crème',
  '#F7F3EA': 'Blanc',
  '#E6CB9D': 'Sable',
  '#DDAE96': 'Rose',
  '#C9714B': 'Brique',
  '#CDD2CE': 'Gris',
  '#B5C6CA': 'Bleu gris'
};
export const DOORS = {
  '#3E6E73': 'Canard',
  '#2D6A4F': 'Vert',
  '#1F4FA8': 'Bleu',
  '#8C5A34': 'Bois',
  '#2B2A2A': 'Noir',
  '#F4F1EA': 'Blanc',
  '#B8402A': 'Rouge'
};

/** Façade proposée à un garage qui n'a rien réglé : toujours la même pour le même nom et le même code postal. */
export function defaultFacade({ name, zipCode, garageType }) {
  let seed = 0;
  for (const letter of `${name ?? ''}${zipCode ?? ''}`.toLowerCase().replace(/\s+/g, ' ').trim()) seed = (seed * 31 + letter.codePointAt(0)) >>> 0;
  const pick = (choices, step) => Object.keys(choices)[Math.floor(seed / step) % Object.keys(choices).length];
  return {
    building: garageType === 'CYCLE' ? 'TOWNHOUSE' : pick(BUILDINGS, 1),
    sign: pick(SIGNS, 3),
    bays: garageType === 'MOTO' ? 1 : 2,
    accent: pick(ACCENTS, 13),
    wall: pick(WALLS, 97),
    door: pick(DOORS, 701),
    signText: null
  };
}

/** « SARL Garage du Port » : personne ne peint sa forme juridique sur sa façade. */
const withoutLegalForm = name => (name ?? '').replace(/^(?:SARL|SASU?|EURL|EIRL|EI|SNC|SA)\s+(?=\S)|\s+(?:SARL|SASU?|EURL|EIRL|SNC)$/g, '');

/** Ce qu'il faut pour dessiner un garage, tel que l'API le renvoie. */
function configOf(garage) {
  const facade = garage.facade ?? defaultFacade(garage);
  const [, streetNumber, street] = (garage.addressLine1 ?? '').trim().match(/^(\d{1,4}\s?(?:bis|ter|[a-d])?)[\s,]+(.+)$/i) ?? [
    null,
    '',
    garage.addressLine1 ?? ''
  ];
  return { ...facade, type: garage.garageType, zipCode: garage.zipCode, signText: facade.signText || withoutLegalForm(garage.name), streetNumber, street };
}

/**
 * Le dessin complet, cadré pour remplir `width` × `height` : la façade tient toute la largeur d'un téléphone,
 * la rue apparaît sur un écran large. `id` distingue deux dessins d'une même page.
 */
export function facadeSvg(garage, { width, height, id = 'f', margin = 74, air = 70, foot = 58, ...state }) {
  const drawing = scene(configOf(garage), { ...state, uid: id });
  let w = drawing.bw + margin;
  let h = (w * height) / width;
  const needed = drawing.top + air + foot;
  if (h < needed) {
    h = needed;
    w = (h * width) / height;
  }
  const viewBox = [8 - w / 2, foot - h, w, h].map(v => v.toFixed(1)).join(' ');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${viewBox}" width="${width}" height="${height}" preserveAspectRatio="xMidYMax slice" aria-hidden="true">${drawing.svg}</svg>`;
}

/** Couleur de texte lisible sur l'enseigne (WCAG : 4,5 pour 1). */
export const inkOn = color => (contrast(color, '#FFFFFF') >= 4.5 ? '#FFFFFF' : '#15110D');

/** La couleur de l'enseigne, assombrie jusqu'à se lire sur le fond clair de la page. */
export function readable(color) {
  let result = color;
  while (contrast(result, '#F4EFE7') < 4.5) result = mix(result, '#15110D', 0.08);
  return result;
}

function contrast(a, b) {
  const luminance = color => {
    const [r, g, b] = hex(color).map(v => ((v /= 255) <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  };
  const [dark, light] = [luminance(a), luminance(b)].sort((x, y) => x - y);
  return (light + 0.05) / (dark + 0.05);
}
