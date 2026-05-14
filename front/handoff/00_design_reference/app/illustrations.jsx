// Illustrations & primitive components

// ── Stylized side-view car silhouette ─────────────────────────────────
function CarSide({ width = 280, color = '#E8531A', tint = '#FCE4D5', body = '#15110D', accent = '#FFF4EC' }) {
  return (
    <svg viewBox="0 0 320 130" width={width} style={{ display: 'block' }}>
      {/* shadow */}
      <ellipse cx="160" cy="118" rx="125" ry="6" fill={body} opacity="0.12"/>
      {/* body */}
      <path d="M30 95 C 32 80, 42 76, 56 76 L 86 76 L 105 50 C 112 42, 122 38, 134 38 L 208 38 C 220 38, 232 42, 244 50 L 268 70 L 286 74 C 296 76, 302 84, 302 92 L 302 100 C 302 104, 298 107, 294 107 L 250 107"
        fill={color} stroke={body} strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round"/>
      <path d="M30 95 L 30 100 C 30 104, 34 107, 38 107 L 70 107" fill={color} stroke={body} strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round"/>
      {/* windows */}
      <path d="M115 55 L 127 45 C 132 42, 138 41, 144 41 L 173 41 L 173 72 L 113 72 Z" fill={accent} stroke={body} strokeWidth="2" strokeLinejoin="round"/>
      <path d="M178 41 L 204 41 C 212 41, 222 44, 232 50 L 244 60 L 244 72 L 178 72 Z" fill={accent} stroke={body} strokeWidth="2" strokeLinejoin="round"/>
      <line x1="175.5" y1="42" x2="175.5" y2="72" stroke={body} strokeWidth="2"/>
      {/* door line */}
      <line x1="160" y1="76" x2="160" y2="100" stroke={body} strokeWidth="1.5" opacity="0.5"/>
      {/* handle */}
      <line x1="125" y1="82" x2="140" y2="82" stroke={body} strokeWidth="2" strokeLinecap="round"/>
      <line x1="186" y1="82" x2="201" y2="82" stroke={body} strokeWidth="2" strokeLinecap="round"/>
      {/* headlight */}
      <path d="M286 80 L 300 84 L 300 92 L 286 92 Z" fill={tint} stroke={body} strokeWidth="1.5"/>
      {/* tail */}
      <rect x="32" y="83" width="10" height="9" rx="2" fill={tint} stroke={body} strokeWidth="1.5"/>
      {/* wheels */}
      <g>
        <circle cx="85" cy="107" r="15" fill={body}/>
        <circle cx="85" cy="107" r="9" fill={tint}/>
        <circle cx="85" cy="107" r="3" fill={body}/>
      </g>
      <g>
        <circle cx="245" cy="107" r="15" fill={body}/>
        <circle cx="245" cy="107" r="9" fill={tint}/>
        <circle cx="245" cy="107" r="3" fill={body}/>
      </g>
    </svg>
  );
}

// ── Top-down car schematic (for inspection report) ─────────────────────
function CarTop({ width = 240, zones = {} }) {
  // zones: { engine: 'ok'|'warn'|'bad', brakes_fl, brakes_fr, ... }
  const COLOR = { ok: '#2D6A4F', warn: '#C97A0F', bad: '#B2382A', _: 'transparent' };
  const Z = (k) => COLOR[zones[k] || '_'];
  const body = '#15110D';
  const bodyFill = '#FBF7F1';
  return (
    <svg viewBox="0 0 200 360" width={width} style={{ display: 'block' }}>
      {/* shadow */}
      <ellipse cx="100" cy="346" rx="80" ry="6" fill={body} opacity="0.10"/>
      {/* car outline (top-down) */}
      <path d="M40 40 C 40 22, 56 12, 100 12 C 144 12, 160 22, 160 40 L 160 320 C 160 338, 144 348, 100 348 C 56 348, 40 338, 40 320 Z"
        fill={bodyFill} stroke={body} strokeWidth="2.5"/>
      {/* windshield */}
      <path d="M52 56 L 100 80 L 148 56 L 148 78 C 148 86, 130 92, 100 92 C 70 92, 52 86, 52 78 Z"
        fill="#EFE9DF" stroke={body} strokeWidth="1.5" strokeLinejoin="round"/>
      {/* roof */}
      <rect x="56" y="100" width="88" height="160" rx="6" fill="#EFE9DF" stroke={body} strokeWidth="1.5"/>
      {/* rear window */}
      <path d="M52 290 L 100 268 L 148 290 L 148 268 C 148 262, 130 256, 100 256 C 70 256, 52 262, 52 268 Z"
        fill="#EFE9DF" stroke={body} strokeWidth="1.5" strokeLinejoin="round"/>
      {/* wing mirrors */}
      <rect x="32" y="72" width="10" height="8" rx="2" fill={body}/>
      <rect x="158" y="72" width="10" height="8" rx="2" fill={body}/>
      {/* center line */}
      <line x1="100" y1="100" x2="100" y2="260" stroke={body} strokeWidth="0.5" strokeDasharray="3 4" opacity="0.4"/>
      {/* wheel pads */}
      <rect x="34" y="70" width="14" height="44" rx="3" fill={body} opacity="0.85"/>
      <rect x="152" y="70" width="14" height="44" rx="3" fill={body} opacity="0.85"/>
      <rect x="34" y="248" width="14" height="44" rx="3" fill={body} opacity="0.85"/>
      <rect x="152" y="248" width="14" height="44" rx="3" fill={body} opacity="0.85"/>

      {/* Zone indicators */}
      {/* engine (front center) */}
      <ZoneDot cx={100} cy={42} color={Z('engine')} label="Moteur" pos="t"/>
      {/* brakes FL/FR */}
      <ZoneDot cx={41} cy={92} color={Z('brakes_fl')} label="" />
      <ZoneDot cx={159} cy={92} color={Z('brakes_fr')} label="" />
      {/* brakes RL/RR */}
      <ZoneDot cx={41} cy={270} color={Z('brakes_rl')} label="" />
      <ZoneDot cx={159} cy={270} color={Z('brakes_rr')} label="" />
      {/* battery */}
      <ZoneDot cx={72} cy={50} color={Z('battery')} label="" />
      {/* exhaust (rear) */}
      <ZoneDot cx={100} cy={322} color={Z('exhaust')} label="Échap." pos="b"/>
    </svg>
  );
}

function ZoneDot({ cx, cy, color, label, pos }) {
  if (!color || color === 'transparent') return null;
  return (
    <g>
      <circle cx={cx} cy={cy} r="11" fill="#fff" stroke={color} strokeWidth="2.5"/>
      <circle cx={cx} cy={cy} r="5" fill={color}/>
      {label && (
        <text x={cx} y={pos === 't' ? cy - 18 : cy + 24}
          textAnchor="middle"
          style={{ font: '600 9px Geist, sans-serif', fill: '#15110D', textTransform: 'uppercase', letterSpacing: '0.08em' }}>
          {label}
        </text>
      )}
    </g>
  );
}

// ── Tonal pill / badge ────────────────────────────────────────────────
function Pill({ tone = 'soft', children, dot }) {
  return (
    <span className={`pill pill-${tone}`}>
      {dot && <span className="pill-dot" style={{ background: 'currentColor' }}/>}
      {children}
    </span>
  );
}

// ── Avatar ─────────────────────────────────────────────────────────────
function Av({ initials = 'CR', tone = 1, size }) {
  const cls = `av av-${tone} ${size === 'lg' ? 'av-lg' : size === 'sm' ? 'av-sm' : ''}`;
  return <span className={cls}>{initials}</span>;
}

// ── Empty receipt edge — small decorative notch row ───────────────────
function PerfEdge({ color = 'var(--canvas)', count = 12 }) {
  return (
    <div style={{ display: 'flex', justifyContent: 'space-between', padding: '0 4px', height: 8, marginTop: -4 }}>
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} style={{ width: 12, height: 8, borderRadius: '0 0 12px 12px', background: color }}/>
      ))}
    </div>
  );
}

// ── Blueprint background — subtle technical grid (for login) ──────────
function BlueprintBg() {
  return (
    <svg viewBox="0 0 400 800" style={{ position: 'absolute', inset: 0, width: '100%', height: '100%' }}>
      <defs>
        <pattern id="bp-grid" width="24" height="24" patternUnits="userSpaceOnUse">
          <path d="M24 0H0V24" fill="none" stroke="#15110D" strokeWidth="0.4" opacity="0.06"/>
        </pattern>
      </defs>
      <rect width="400" height="800" fill="url(#bp-grid)"/>
      {/* large piston/wrench technical drawing */}
      <g transform="translate(50, 400)" fill="none" stroke="#15110D" strokeWidth="0.7" opacity="0.10">
        <circle cx="150" cy="100" r="120"/>
        <circle cx="150" cy="100" r="70"/>
        <circle cx="150" cy="100" r="40"/>
        <line x1="0" y1="100" x2="300" y2="100"/>
        <line x1="150" y1="-20" x2="150" y2="220"/>
        <path d="M40 30 L 260 30 L 260 50 L 40 50 Z"/>
        <text x="280" y="100" style={{ font: '600 10px JetBrains Mono', letterSpacing: '0.08em' }} fill="#15110D" opacity="0.5">Ø 120</text>
      </g>
    </svg>
  );
}

// ── Stat tile ──────────────────────────────────────────────────────────
function StatTile({ label, value, sub, trend, tone = 'paper' }) {
  return (
    <div style={{
      background: tone === 'night' ? 'var(--night)' : 'var(--paper-2)',
      color: tone === 'night' ? 'var(--night-text)' : 'var(--ink)',
      border: tone === 'night' ? 'none' : '1px solid var(--line)',
      borderRadius: 'var(--r-lg)',
      padding: '14px 14px 16px',
      flex: 1, minWidth: 0,
      display: 'flex', flexDirection: 'column', justifyContent: 'space-between',
      gap: 12, minHeight: 96,
    }}>
      <div className="label-eyebrow" style={{ color: tone === 'night' ? 'var(--night-text-2)' : 'var(--ink-3)' }}>
        {label}
      </div>
      <div>
        <div className="display-sm tnum" style={{ fontFamily: 'var(--f-display)' }}>{value}</div>
        {sub && <div style={{ fontSize: 11.5, color: tone === 'night' ? 'var(--night-text-2)' : 'var(--ink-3)', marginTop: 2 }}>
          {trend && <span style={{ color: trend === 'up' ? 'var(--green)' : 'var(--red)', fontWeight: 600, marginRight: 6 }}>
            {trend === 'up' ? '↑' : '↓'} </span>}
          {sub}
        </div>}
      </div>
    </div>
  );
}

// ── KM gauge — circular indicator (for vehicle hero) ─────────────────
function KmGauge({ value = 84500, pct = 0.55, size = 100 }) {
  const r = size / 2 - 8;
  const c = 2 * Math.PI * r;
  return (
    <div style={{ position: 'relative', width: size, height: size }}>
      <svg viewBox={`0 0 ${size} ${size}`} width={size} height={size} style={{ transform: 'rotate(-90deg)' }}>
        <circle cx={size/2} cy={size/2} r={r} stroke="var(--night-line)" strokeWidth="3" fill="none"/>
        <circle cx={size/2} cy={size/2} r={r} stroke="var(--orange)" strokeWidth="3"
          fill="none" strokeDasharray={c} strokeDashoffset={c * (1 - pct)} strokeLinecap="round"/>
      </svg>
      <div style={{
        position: 'absolute', inset: 0, display: 'flex', flexDirection: 'column',
        alignItems: 'center', justifyContent: 'center', textAlign: 'center'
      }}>
        <div style={{ fontFamily: 'var(--f-mono)', fontSize: 17, fontWeight: 600, letterSpacing: '-0.02em' }}>
          {(value/1000).toFixed(0)}k
        </div>
        <div style={{ fontSize: 9, color: 'var(--night-text-2)', textTransform: 'uppercase', letterSpacing: '0.12em' }}>
          km
        </div>
      </div>
    </div>
  );
}

Object.assign(window, { CarSide, CarTop, Pill, Av, PerfEdge, BlueprintBg, StatTile, KmGauge });
