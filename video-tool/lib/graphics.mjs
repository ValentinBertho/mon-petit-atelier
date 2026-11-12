// Habillage de la vidéo, dessiné en HTML puis photographié par Playwright :
// cadres (fenêtre de navigateur, téléphone) percés à l'endroit de l'écran, et textes.
import { readFileSync } from 'fs';

export const W = 1920, H = 1080;
export const LAYOUT = {
  desktop: { screen: { x: 260, y: 240, w: 1400, h: 788 }, radius: 14, bar: 44 },
  mobile: { screen: { x: 1214, y: 88, w: 530, h: 903 }, radius: 52, bezel: 16 },
};

const FONTS = `<link href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,500;12..96,700;12..96,800&family=Geist:wght@400;500;600&display=swap" rel="stylesheet">`;
const BASE_CSS = `
  *{margin:0;padding:0;box-sizing:border-box}
  html,body{width:${W}px;height:${H}px;overflow:hidden;background:transparent}
  :root{--orange:#E8531A;--ink:#15110D;--ink2:#4A3F36;--canvas:#F4EFE7}
  .display{font-family:'Bricolage Grotesque',sans-serif}
  .ui{font-family:Geist,sans-serif}`;

const BG_SVG = `
  <radialGradient id="g1" cx="12%" cy="8%" r="60%"><stop offset="0" stop-color="#FBD9C4"/><stop offset="1" stop-color="#F4EFE7" stop-opacity="0"/></radialGradient>
  <radialGradient id="g2" cx="95%" cy="100%" r="55%"><stop offset="0" stop-color="#F7C9AD"/><stop offset="1" stop-color="#F4EFE7" stop-opacity="0"/></radialGradient>`;

function holePath(x, y, w, h, r) {
  return `M0 0H${W}V${H}H0Z M${x + r} ${y}H${x + w - r}A${r} ${r} 0 0 1 ${x + w} ${y + r}V${y + h - r}A${r} ${r} 0 0 1 ${x + w - r} ${y + h}H${x + r}A${r} ${r} 0 0 1 ${x} ${y + h - r}V${y + r}A${r} ${r} 0 0 1 ${x + r} ${y}Z`;
}

export function frameHtml(format, url = 'monpetitatelier.app') {
  const L = LAYOUT[format];
  const s = L.screen;
  let device, holeR, outer;
  if (format === 'desktop') {
    outer = { x: s.x, y: s.y - L.bar, w: s.w, h: s.h + L.bar, r: L.radius };
    holeR = 0;
    device = `
      <path d="${holePath(outer.x, outer.y, outer.w, outer.h, outer.r)}" fill="none"/>
      <rect x="${outer.x}" y="${outer.y}" width="${outer.w}" height="${L.bar + 2}" rx="${L.radius}" fill="#FFFFFF"/>
      <rect x="${outer.x}" y="${outer.y + L.bar - 1}" width="${outer.w}" height="1" fill="#E7DED3"/>
      <circle cx="${outer.x + 26}" cy="${outer.y + 22}" r="7" fill="#F26B5B"/><circle cx="${outer.x + 50}" cy="${outer.y + 22}" r="7" fill="#F5BE4F"/><circle cx="${outer.x + 74}" cy="${outer.y + 22}" r="7" fill="#5DC461"/>
      <rect x="${outer.x + outer.w / 2 - 230}" y="${outer.y + 9}" width="460" height="26" rx="13" fill="#F4EFE7"/>
      <text x="${outer.x + outer.w / 2}" y="${outer.y + 27}" text-anchor="middle" font-family="Geist" font-size="15" fill="#4A3F36">🔒 ${url}</text>`;
  } else {
    const b = L.bezel;
    outer = { x: s.x - b, y: s.y - b, w: s.w + 2 * b, h: s.h + 2 * b, r: L.radius + b };
    holeR = L.radius;
    device = `
      <path fill-rule="evenodd" fill="#15110D" d="M${outer.x + outer.r} ${outer.y}H${outer.x + outer.w - outer.r}A${outer.r} ${outer.r} 0 0 1 ${outer.x + outer.w} ${outer.y + outer.r}V${outer.y + outer.h - outer.r}A${outer.r} ${outer.r} 0 0 1 ${outer.x + outer.w - outer.r} ${outer.y + outer.h}H${outer.x + outer.r}A${outer.r} ${outer.r} 0 0 1 ${outer.x} ${outer.y + outer.h - outer.r}V${outer.y + outer.r}A${outer.r} ${outer.r} 0 0 1 ${outer.x + outer.r} ${outer.y}Z ${holePath(s.x, s.y, s.w, s.h, holeR).split('Z ')[1]}"/>
      <rect x="${outer.x + outer.w / 2 - 55}" y="${s.y + 10}" width="110" height="30" rx="15" fill="#15110D"/>`;
  }
  // Fond troué à l'endroit de l'écran ; ombre portée de l'appareil masquée hors de l'écran
  return `<!doctype html><html><head><meta charset="utf-8">${FONTS}<style>${BASE_CSS}</style></head><body>
  <svg width="${W}" height="${H}" xmlns="http://www.w3.org/2000/svg">
    <defs>${BG_SVG}
      <filter id="sh" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="28"/></filter>
      <mask id="m"><rect width="${W}" height="${H}" fill="#fff"/><rect x="${s.x}" y="${s.y}" width="${s.w}" height="${s.h}" rx="${holeR}" fill="#000"/></mask>
    </defs>
    <g mask="url(#m)">
      <rect width="${W}" height="${H}" fill="#F4EFE7"/><rect width="${W}" height="${H}" fill="url(#g1)"/><rect width="${W}" height="${H}" fill="url(#g2)"/>
      <rect x="${outer.x}" y="${outer.y + 24}" width="${outer.w}" height="${outer.h}" rx="${outer.r}" fill="#5A3A22" opacity=".28" filter="url(#sh)"/>
      ${device}
    </g>
  </svg></body></html>`;
}

export function captionHtml(format, { kicker, title, sub }) {
  const pos = format === 'desktop'
    ? `left:260px;top:44px;width:1400px;`
    : `left:170px;top:50%;transform:translateY(-50%);width:900px;`;
  const size = format === 'desktop' ? { k: 20, t: 58, s: 26 } : { k: 24, t: 84, s: 34 };
  return `<!doctype html><html><head><meta charset="utf-8">${FONTS}<style>${BASE_CSS}
    .c{position:absolute;${pos}}
    .k{font-size:${size.k}px;font-weight:600;letter-spacing:.14em;text-transform:uppercase;color:var(--orange);margin-bottom:${format === 'desktop' ? 6 : 18}px}
    .t{font-size:${size.t}px;font-weight:800;line-height:1.05;color:var(--ink);letter-spacing:-.02em}
    .s{font-size:${size.s}px;line-height:1.35;color:var(--ink2);margin-top:${format === 'desktop' ? 8 : 24}px;max-width:${format === 'desktop' ? 1440 : 820}px}
    ${format === 'desktop' ? '.row{display:flex;align-items:baseline;gap:28px}.s{margin-top:0}' : ''}
  </style></head><body><div class="c">
    <div class="k ui">${kicker}</div>
    ${format === 'desktop'
      ? `<div class="t display">${title}</div><div class="s ui">${sub}</div>`
      : `<div class="t display">${title}</div><div class="s ui">${sub}</div>`}
  </div></body></html>`;
}

// Cartons animés d'ouverture et de fin (enregistrés comme les autres plans)
export function cardHtml({ logoPath, lines, kind }) {
  const logo = `data:image/png;base64,${readFileSync(logoPath).toString('base64')}`;
  const [a, b, c] = lines;
  return `<!doctype html><html><head><meta charset="utf-8">${FONTS}<style>${BASE_CSS}
    body{background:${kind === 'outro' ? '#15110D' : '#F4EFE7'}}
    .glow{position:absolute;inset:0;background:radial-gradient(60% 70% at 15% 10%, ${kind === 'outro' ? 'rgba(232,83,26,.35)' : '#FBD9C4'}, transparent 70%),radial-gradient(55% 60% at 95% 100%, ${kind === 'outro' ? 'rgba(232,83,26,.25)' : '#F7C9AD'}, transparent 70%)}
    .wrap{position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center}
    img{width:190px;height:190px;border-radius:44px;box-shadow:0 30px 60px rgba(90,58,34,.25);opacity:0;transform:scale(.6) rotate(-8deg);animation:pop .8s cubic-bezier(.2,1.4,.4,1) .15s forwards}
    .a{font-size:104px;font-weight:800;letter-spacing:-.03em;color:${kind === 'outro' ? '#fff' : 'var(--ink)'};margin-top:36px}
    .b{font-size:40px;color:${kind === 'outro' ? '#E9DFD3' : 'var(--ink2)'};margin-top:14px}
    .cc{margin-top:34px;font-size:30px;font-weight:600;color:#fff;background:var(--orange);padding:14px 34px;border-radius:999px}
    .a,.b,.cc{opacity:0;transform:translateY(30px);animation:up .7s cubic-bezier(.2,.9,.3,1) forwards}
    .a{animation-delay:.55s}.b{animation-delay:.85s}.cc{animation-delay:1.15s}
    .a span{color:var(--orange)}
    @keyframes pop{to{opacity:1;transform:none}}
    @keyframes up{to{opacity:1;transform:none}}
  </style></head><body><div class="glow"></div><div class="wrap">
    <img src="${logo}">
    <div class="a display">${a}</div>
    <div class="b ui">${b}</div>
    ${c ? `<div class="cc ui">${c}</div>` : ''}
  </div></body></html>`;
}
