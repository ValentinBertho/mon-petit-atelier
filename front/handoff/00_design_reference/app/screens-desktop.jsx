// Desktop screens — sidebar + main content
// Designed at 1280×800 working area

// ── Sidebar ───────────────────────────────────────────────────────────
function Sidebar({ active = 'home' }) {
  const groups = [
    { label: 'Menu', items: [
      { k: 'home',  icon: 'home',    label: 'Tableau de bord' },
      { k: 'cal',   icon: 'cal',     label: 'Rendez-vous', badge: 7 },
      { k: 'cli',   icon: 'users',   label: 'Clients' },
      { k: 'veh',   icon: 'car',     label: 'Véhicules' },
    ]},
    { label: 'Documents', items: [
      { k: 'or',    icon: 'wrench',  label: 'Ordres de réparation', badge: 11 },
      { k: 'dev',   icon: 'doc',     label: 'Devis' },
      { k: 'fac',   icon: 'receipt', label: 'Factures' },
    ]},
    { label: 'Atelier', items: [
      { k: 'mecs',  icon: 'users',   label: 'Planning mécanos' },
      { k: 'set',   icon: 'settings',label: 'Paramètres' },
    ]},
  ];

  return (
    <aside style={{
      width: 256, flexShrink: 0,
      background: 'var(--paper-2)',
      borderRight: '1px solid var(--line)',
      display: 'flex', flexDirection: 'column',
      height: '100%',
    }}>
      {/* Brand */}
      <div style={{ padding: '20px 18px 18px', borderBottom: '1px solid var(--line)' }}>
        <div className="row gap-3" style={{ alignItems: 'center' }}>
          <div style={{
            width: 36, height: 36, borderRadius: 10,
            background: 'var(--night)', color: 'var(--orange)',
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            fontFamily: 'var(--f-display)', fontWeight: 800, fontSize: 18,
          }}>m</div>
          <div className="col" style={{ gap: 0 }}>
            <div style={{ fontFamily: 'var(--f-display)', fontSize: 14.5, fontWeight: 600, letterSpacing: '-0.01em' }}>Mon Petit Atelier</div>
            <div style={{ fontSize: 10.5, color: 'var(--ink-3)', letterSpacing: '0.04em', textTransform: 'uppercase', fontWeight: 500 }}>Atelier Saint-Denis</div>
          </div>
        </div>
      </div>

      {/* Nav */}
      <nav style={{ flex: 1, padding: '14px 12px', overflowY: 'auto' }}>
        {groups.map((g, gi) => (
          <div key={gi} style={{ marginBottom: 16 }}>
            <div className="label-eyebrow" style={{ padding: '6px 10px 8px', fontSize: 10 }}>{g.label}</div>
            <div className="col" style={{ gap: 2 }}>
              {g.items.map(it => {
                const Ic = I[it.icon];
                const isActive = it.k === active;
                return (
                  <button key={it.k} style={{
                    display: 'flex', alignItems: 'center', gap: 11,
                    padding: '9px 10px',
                    borderRadius: 10,
                    textAlign: 'left',
                    background: isActive ? 'var(--orange-wash)' : 'transparent',
                    color: isActive ? 'var(--orange-deep)' : 'var(--ink-2)',
                    fontSize: 13, fontWeight: isActive ? 600 : 500,
                    position: 'relative',
                  }}>
                    {isActive && <span style={{ position: 'absolute', left: 0, top: 8, bottom: 8, width: 3, borderRadius: 2, background: 'var(--orange)' }}/>}
                    <Ic size={17} sw={isActive ? 2 : 1.7}/>
                    <span className="grow">{it.label}</span>
                    {it.badge && (
                      <span style={{
                        background: isActive ? 'var(--orange)' : 'var(--paper-sunk)',
                        color: isActive ? '#fff' : 'var(--ink-3)',
                        fontSize: 10.5, fontWeight: 600, padding: '1px 7px', borderRadius: 99,
                      }}>{it.badge}</span>
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        ))}
      </nav>

      {/* User */}
      <div style={{ padding: 14, borderTop: '1px solid var(--line)' }}>
        <div className="row gap-3" style={{ padding: '8px 6px', alignItems: 'center' }}>
          <Av initials="MD" tone={6}/>
          <div className="col grow" style={{ gap: 0, minWidth: 0 }}>
            <span style={{ fontSize: 13, fontWeight: 600, letterSpacing: '-0.005em' }} className="truncate">Marc Dubreuil</span>
            <span style={{ fontSize: 10.5, color: 'var(--ink-3)', letterSpacing: '0.04em', textTransform: 'uppercase', fontWeight: 500 }}>Propriétaire</span>
          </div>
          <I.chevD size={14} stroke="var(--ink-3)"/>
        </div>
      </div>
    </aside>
  );
}

// ── Top bar (desktop) ────────────────────────────────────────────────
function DesktopHeader({ title, subtitle, actions }) {
  return (
    <header style={{
      display: 'flex', alignItems: 'center',
      padding: '18px 32px',
      borderBottom: '1px solid var(--line)',
      background: 'var(--paper-2)',
      gap: 24,
    }}>
      <div className="col grow" style={{ gap: 2 }}>
        <h1 style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 700, letterSpacing: '-0.025em' }}>{title}</h1>
        {subtitle && <span style={{ fontSize: 12.5, color: 'var(--ink-3)' }}>{subtitle}</span>}
      </div>

      {/* Search */}
      <div style={{
        display: 'flex', alignItems: 'center', gap: 8,
        padding: '7px 14px',
        background: 'var(--paper)',
        border: '1px solid var(--line)',
        borderRadius: 10,
        width: 280,
      }}>
        <I.search size={15} stroke="var(--ink-3)"/>
        <span style={{ flex: 1, fontSize: 12.5, color: 'var(--ink-4)' }}>Rechercher un client, un véhicule…</span>
        <span style={{
          fontSize: 10.5, padding: '2px 6px', borderRadius: 5,
          background: 'var(--paper-sunk)', color: 'var(--ink-3)', fontWeight: 600,
          fontFamily: 'var(--f-mono)',
        }}>⌘ K</span>
      </div>

      {actions}
      <button className="btn-icon btn-icon-sm" style={{ position: 'relative' }}>
        <I.bell size={16}/>
        <span style={{ position: 'absolute', top: 4, right: 4, width: 8, height: 8, borderRadius: '50%', background: 'var(--orange)', border: '2px solid var(--paper-2)' }}/>
      </button>
    </header>
  );
}

// =====================================================================
// DESKTOP — Dashboard
// =====================================================================
function DesktopDashboard() {
  return (
    <div className="app-d" style={{ display: 'flex', height: '100%', background: 'var(--canvas)' }}>
      <Sidebar active="home"/>
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0 }}>
        <DesktopHeader
          title="Bonjour Marc"
          subtitle="Mercredi 14 mai 2026 · 7 rendez-vous aujourd'hui"
          actions={
            <button className="btn btn-orange btn-sm" style={{ height: 38 }}>
              <I.plus size={15} sw={2.2}/>
              Nouveau rendez-vous
            </button>
          }
        />

        <main style={{ flex: 1, padding: 32, overflowY: 'auto' }}>
          {/* Top row — hero + stats */}
          <div style={{ display: 'grid', gridTemplateColumns: '1.4fr 1fr', gap: 18, marginBottom: 18 }}>
            {/* Hero today */}
            <div className="card-night" style={{ padding: '28px 32px', position: 'relative', overflow: 'hidden', minHeight: 220 }}>
              <svg style={{ position: 'absolute', right: -40, top: -40, opacity: 0.06 }} width="320" height="320" viewBox="0 0 320 320">
                <circle cx="160" cy="160" r="155" fill="none" stroke="#F6EFE2" strokeWidth="1"/>
                <circle cx="160" cy="160" r="105" fill="none" stroke="#F6EFE2" strokeWidth="1"/>
                <circle cx="160" cy="160" r="55"  fill="none" stroke="#F6EFE2" strokeWidth="1"/>
              </svg>
              <div style={{ position: 'relative' }}>
                <div className="row between" style={{ marginBottom: 22 }}>
                  <span className="label-eyebrow" style={{ color: 'var(--orange)' }}>Aujourd'hui</span>
                  <span style={{ fontSize: 11.5, color: 'var(--night-text-2)', fontWeight: 500 }}>Paris · 18° ensoleillé</span>
                </div>

                <div className="row gap-4" style={{ alignItems: 'baseline' }}>
                  <span className="display" style={{ fontSize: 84, fontWeight: 700, letterSpacing: '-0.05em', lineHeight: 0.92, color: '#fff' }}>14</span>
                  <div className="col" style={{ gap: 6 }}>
                    <span style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 600, color: '#fff' }}>mai 2026</span>
                    <span style={{ fontSize: 13, color: 'var(--night-text-2)' }}>Semaine 20 · mercredi</span>
                  </div>
                </div>

                <div className="row" style={{ marginTop: 28, gap: 36, alignItems: 'flex-end' }}>
                  <NightMetric value="7" label="Rendez-vous"/>
                  <NightMetric value="4" label="Au pont" sub="2 places libres"/>
                  <NightMetric value="92%" label="Occupation" accent/>
                  <NightMetric value="1 240€" label="CA prévu"/>
                </div>
              </div>
            </div>

            {/* Right column — stats */}
            <div className="col gap-3">
              <div className="card" style={{ padding: 18 }}>
                <div className="row between" style={{ marginBottom: 6 }}>
                  <span className="label-eyebrow">CA semaine</span>
                  <Pill tone="green">+12 %</Pill>
                </div>
                <div className="display-md tnum" style={{ marginBottom: 8 }}>3 840 €</div>
                <SparkLine/>
              </div>

              <div className="card" style={{ padding: 18 }}>
                <div className="row gap-3" style={{ alignItems: 'flex-start' }}>
                  <div style={{ flex: 1 }}>
                    <span className="label-eyebrow">Ordres ouverts</span>
                    <div className="display-md tnum" style={{ marginTop: 6 }}>11</div>
                    <div className="row gap-2" style={{ marginTop: 8 }}>
                      <Pill tone="green">8 en cours</Pill>
                      <Pill tone="amber">3 pièces</Pill>
                    </div>
                  </div>
                  <button className="btn-icon btn-icon-sm"><I.arrow size={14}/></button>
                </div>
              </div>
            </div>
          </div>

          {/* Bottom row — schedule + workshop */}
          <div style={{ display: 'grid', gridTemplateColumns: '1.4fr 1fr', gap: 18 }}>
            {/* Schedule */}
            <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
              <div style={{ padding: '18px 22px 14px', borderBottom: '1px solid var(--line)' }} className="row between">
                <div>
                  <h2 style={{ fontFamily: 'var(--f-display)', fontSize: 17, fontWeight: 600, letterSpacing: '-0.02em' }}>Prochains rendez-vous</h2>
                  <span style={{ fontSize: 11.5, color: 'var(--ink-3)' }}>5 RDV restants aujourd'hui</span>
                </div>
                <a style={{ fontSize: 12.5, color: 'var(--ink-3)', fontWeight: 500 }} className="row gap-1">Voir le planning <I.chev size={12}/></a>
              </div>
              <div className="col">
                {[
                  { time: '09:30', dur: '1h30', client: 'Camille Roux', vehicle: 'Peugeot 308 GT Line', plate: 'AB-123-CD', service: 'Vidange + filtres', status: 'live', mech: 'YB', mechTone: 3, color: '#E8531A' },
                  { time: '11:00', dur: '45 min', client: 'Yanis Bencheikh', vehicle: 'Renault Clio V', plate: 'EZ-554-PA', service: 'Géométrie', status: 'confirmed', mech: 'SM', mechTone: 4, color: '#2F5D86' },
                  { time: '14:00', dur: '2h', client: 'Sofia Martins', vehicle: 'Citroën C3', plate: 'GG-902-RT', service: 'Plaquettes + disques AV', status: 'pending', mech: 'YB', mechTone: 3, color: '#C97A0F' },
                  { time: '16:30', dur: '45 min', client: 'Léa Dumas', vehicle: 'DS 3 Crossback', plate: 'BX-447-LM', service: 'Contrôle freinage', status: 'confirmed', mech: 'SM', mechTone: 4, color: '#6B3A6B' },
                ].map((r, i) => (
                  <div key={i} style={{
                    display: 'grid', gridTemplateColumns: 'auto 1fr auto auto',
                    gap: 16, padding: '14px 22px',
                    borderTop: i > 0 ? '1px solid var(--line)' : 'none',
                    alignItems: 'center',
                  }}>
                    <div className="col" style={{ alignItems: 'center', gap: 2, width: 56 }}>
                      <span style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 700, letterSpacing: '-0.025em' }}>{r.time}</span>
                      <span style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>{r.dur}</span>
                      <div style={{ width: 18, height: 2.5, borderRadius: 2, background: r.color, marginTop: 4 }}/>
                    </div>
                    <div className="col grow" style={{ minWidth: 0 }}>
                      <div className="row gap-2" style={{ marginBottom: 2 }}>
                        <span style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600 }} className="truncate">{r.service}</span>
                        {r.status === 'live' && <Pill tone="orange" dot>En live</Pill>}
                        {r.status === 'pending' && <Pill tone="amber" dot>À confirmer</Pill>}
                      </div>
                      <span style={{ fontSize: 12, color: 'var(--ink-3)' }} className="truncate">
                        {r.client} · {r.vehicle} · <span className="mono">{r.plate}</span>
                      </span>
                    </div>
                    <Av initials={r.mech} tone={r.mechTone} size="sm"/>
                    <I.chev size={14} stroke="var(--ink-3)"/>
                  </div>
                ))}
              </div>
            </div>

            {/* Workshop */}
            <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
              <div style={{ padding: '18px 22px 14px', borderBottom: '1px solid var(--line)' }} className="row between">
                <h2 style={{ fontFamily: 'var(--f-display)', fontSize: 17, fontWeight: 600, letterSpacing: '-0.02em' }}>En atelier</h2>
                <Pill tone="soft">3 véhicules</Pill>
              </div>
              <div className="col gap-2" style={{ padding: 14 }}>
                {[
                  { client: 'Jean-Marc Léonard', vehicle: 'BMW 320d', mech: 'Y', mechTone: 3, progress: 0.72, step: 'Embrayage' },
                  { client: 'Élise Tournier', vehicle: 'VW Golf 8 GTI', mech: 'S', mechTone: 4, progress: 0.35, step: 'Pièce attendue', wait: true },
                  { client: 'Hugo Pereira', vehicle: 'Tesla Model 3', mech: 'Y', mechTone: 3, progress: 0.95, step: 'Finition' },
                ].map((w, i) => (
                  <div key={i} style={{ padding: 14, borderRadius: 12, background: 'var(--paper)' }}>
                    <div className="row between" style={{ marginBottom: 8 }}>
                      <div className="col">
                        <span style={{ fontFamily: 'var(--f-display)', fontSize: 13.5, fontWeight: 600 }}>{w.vehicle}</span>
                        <span style={{ fontSize: 11, color: 'var(--ink-3)' }}>{w.client}</span>
                      </div>
                      <Av initials={w.mech} tone={w.mechTone} size="sm"/>
                    </div>
                    <div className="row between" style={{ marginBottom: 5, fontSize: 11 }}>
                      <span style={{ color: 'var(--ink-2)', fontWeight: 500 }}>{w.step}</span>
                      <span className="mono" style={{ color: 'var(--ink-3)' }}>{Math.round(w.progress*100)}%</span>
                    </div>
                    <div style={{ height: 4, background: 'var(--paper-sunk)', borderRadius: 99 }}>
                      <div style={{ height: '100%', width: `${w.progress*100}%`, background: w.wait ? 'var(--amber)' : 'var(--orange)', borderRadius: 99 }}/>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </main>
      </div>
    </div>
  );
}

function NightMetric({ value, label, sub, accent }) {
  return (
    <div className="col" style={{ gap: 4 }}>
      <span style={{ fontFamily: 'var(--f-display)', fontSize: 32, fontWeight: 700, letterSpacing: '-0.03em', color: accent ? 'var(--orange)' : '#fff', lineHeight: 1 }} className="tnum">
        {value}
      </span>
      <span style={{ fontSize: 11, color: 'var(--night-text-2)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>{label}</span>
      {sub && <span style={{ fontSize: 10.5, color: 'var(--night-text-2)', marginTop: -2 }}>{sub}</span>}
    </div>
  );
}

function SparkLine() {
  const pts = [22, 28, 24, 36, 30, 42, 38, 50, 46, 58];
  const max = 60;
  const w = 280, h = 40;
  const path = pts.map((v, i) => `${i === 0 ? 'M' : 'L'} ${(i / (pts.length - 1)) * w} ${h - (v / max) * h}`).join(' ');
  const area = path + ` L ${w} ${h} L 0 ${h} Z`;
  return (
    <svg viewBox={`0 0 ${w} ${h}`} width="100%" height={h} preserveAspectRatio="none">
      <defs>
        <linearGradient id="sl-fill" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#E8531A" stopOpacity="0.18"/>
          <stop offset="100%" stopColor="#E8531A" stopOpacity="0"/>
        </linearGradient>
      </defs>
      <path d={area} fill="url(#sl-fill)"/>
      <path d={path} fill="none" stroke="var(--orange)" strokeWidth="1.8" strokeLinecap="round"/>
      <circle cx={w} cy={h - (pts[pts.length-1] / max) * h} r="3.5" fill="var(--orange)" stroke="#fff" strokeWidth="2"/>
    </svg>
  );
}

// =====================================================================
// DESKTOP — Calendar week view
// =====================================================================
function DesktopCalendar() {
  const days = [
    { d: 'Lun', n: 12, off: true },
    { d: 'Mar', n: 13 },
    { d: 'Mer', n: 14, today: true },
    { d: 'Jeu', n: 15 },
    { d: 'Ven', n: 16 },
    { d: 'Sam', n: 17 },
    { d: 'Dim', n: 18, off: true },
  ];
  const HOURS = Array.from({ length: 11 }, (_, i) => 8 + i);
  const HOUR_HEIGHT = 60;
  const toY = (t) => {
    const [h, m] = t.split(':').map(Number);
    return (h - 8) * HOUR_HEIGHT + (m / 60) * HOUR_HEIGHT;
  };
  // appointments: day index 1..6 corresponding to days[]
  const appts = [
    { day: 1, time: '09:00', end: '10:00', service: 'Diagnostic', client: 'M. Laurent', color: '#2F5D86', mech: 'SM', mechTone: 4 },
    { day: 1, time: '11:00', end: '12:30', service: 'Vidange', client: 'L. Dumas', color: '#E8531A', mech: 'YB', mechTone: 3 },
    { day: 2, time: '09:30', end: '11:00', service: 'Vidange + filtres', client: 'C. Roux · 308 GT', color: '#E8531A', mech: 'YB', mechTone: 3, primary: true },
    { day: 2, time: '11:00', end: '11:45', service: 'Géométrie', client: 'Y. Bencheikh · Clio V', color: '#2F5D86', mech: 'SM', mechTone: 4 },
    { day: 2, time: '14:00', end: '16:00', service: 'Plaquettes AV', client: 'S. Martins · C3', color: '#C97A0F', mech: 'YB', mechTone: 3 },
    { day: 2, time: '16:30', end: '17:15', service: 'Contrôle freinage', client: 'L. Dumas · DS 3', color: '#6B3A6B', mech: 'SM', mechTone: 4 },
    { day: 3, time: '08:30', end: '11:30', service: 'Distribution', client: 'E. Tournier · Golf 8', color: '#B83A0A', mech: 'YB', mechTone: 3 },
    { day: 3, time: '14:00', end: '15:00', service: 'Climatisation', client: 'H. Pereira · Model 3', color: '#2D6A4F', mech: 'SM', mechTone: 4 },
    { day: 4, time: '09:00', end: '10:30', service: 'Pneus AR', client: 'F. Bouchard · 208', color: '#2F5D86', mech: 'YB', mechTone: 3 },
    { day: 4, time: '11:00', end: '12:00', service: 'CT après contrôle', client: 'A. Mercier · C4', color: '#6B3A6B', mech: 'SM', mechTone: 4 },
    { day: 4, time: '14:30', end: '17:00', service: 'Embrayage', client: 'J.-M. Léonard · BMW 320d', color: '#B83A0A', mech: 'YB', mechTone: 3 },
    { day: 5, time: '09:00', end: '10:00', service: 'Diagnostic OBD', client: 'P. Rocher', color: '#2D6A4F', mech: 'SM', mechTone: 4 },
    { day: 5, time: '14:00', end: '15:30', service: 'Vidange', client: 'N. Allard', color: '#E8531A', mech: 'YB', mechTone: 3 },
  ];
  const nowY = toY('10:48');

  return (
    <div className="app-d" style={{ display: 'flex', height: '100%', background: 'var(--canvas)' }}>
      <Sidebar active="cal"/>
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0 }}>
        <DesktopHeader
          title="Planning · Semaine 20"
          subtitle="Du 12 au 18 mai 2026 · 23 rendez-vous"
          actions={<>
            <SegToggle/>
            <button className="btn btn-orange btn-sm" style={{ height: 38 }}>
              <I.plus size={15} sw={2.2}/>
              Nouveau RDV
            </button>
          </>}
        />

        <div style={{ flex: 1, padding: '20px 32px 32px', overflow: 'auto' }}>
          {/* Week header */}
          <div style={{
            display: 'grid', gridTemplateColumns: '70px repeat(7, 1fr)',
            background: 'var(--paper-2)',
            border: '1px solid var(--line)',
            borderRadius: '14px 14px 0 0',
            borderBottom: 'none',
          }}>
            <div/>
            {days.map((d, i) => (
              <div key={i} style={{
                padding: '14px 12px 12px',
                borderLeft: '1px solid var(--line)',
                background: d.today ? 'var(--orange-wash)' : 'transparent',
                position: 'relative',
              }}>
                <div className="row between" style={{ alignItems: 'baseline' }}>
                  <div className="col" style={{ gap: 2 }}>
                    <span style={{ fontSize: 10.5, color: d.today ? 'var(--orange-deep)' : 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>{d.d}</span>
                    <span style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 700, letterSpacing: '-0.025em', color: d.today ? 'var(--orange-deep)' : (d.off ? 'var(--ink-4)' : 'var(--ink)') }}>{d.n}</span>
                  </div>
                  {d.today && <Pill tone="orange">4 RDV</Pill>}
                </div>
              </div>
            ))}
          </div>

          {/* Grid */}
          <div style={{
            display: 'grid', gridTemplateColumns: '70px repeat(7, 1fr)',
            background: 'var(--paper-2)',
            border: '1px solid var(--line)',
            borderRadius: '0 0 14px 14px',
            position: 'relative',
          }}>
            {/* Hour gutter */}
            <div>
              {HOURS.map(h => (
                <div key={h} style={{ height: HOUR_HEIGHT, position: 'relative' }}>
                  <span style={{ position: 'absolute', top: -7, right: 10, fontFamily: 'var(--f-mono)', fontSize: 10.5, color: 'var(--ink-3)' }}>{String(h).padStart(2, '0')}:00</span>
                </div>
              ))}
            </div>

            {/* 7 day columns */}
            {days.map((d, di) => (
              <div key={di} style={{
                borderLeft: '1px solid var(--line)',
                position: 'relative',
                background: d.off ? 'repeating-linear-gradient(135deg, transparent 0 6px, rgba(20,17,14,0.03) 6px 7px)' : 'transparent',
              }}>
                {/* Hour lines */}
                {HOURS.map((h, i) => (
                  <div key={h} style={{
                    height: HOUR_HEIGHT,
                    borderTop: i === 0 ? 'none' : '1px solid var(--line)',
                  }}/>
                ))}
                {/* Half-hour mark */}
                {HOURS.map((h, i) => (
                  <div key={`half-${h}`} style={{
                    position: 'absolute', left: 0, right: 0,
                    top: i * HOUR_HEIGHT + HOUR_HEIGHT/2,
                    height: 1,
                    background: 'var(--line)', opacity: 0.4,
                  }}/>
                ))}

                {/* Lunch shade */}
                <div style={{
                  position: 'absolute', left: 0, right: 0,
                  top: toY('12:00'), height: toY('14:00') - toY('12:00'),
                  background: 'repeating-linear-gradient(135deg, transparent 0 6px, rgba(20,17,14,0.04) 6px 7px)',
                }}/>

                {/* Appts for this day */}
                {appts.filter(a => a.day === di).map((a, i) => (
                  <div key={i} style={{
                    position: 'absolute', left: 4, right: 4,
                    top: toY(a.time) + 1, height: toY(a.end) - toY(a.time) - 2,
                    background: 'var(--paper-2)',
                    border: '1px solid var(--line)',
                    borderLeft: `3px solid ${a.color}`,
                    borderRadius: 8,
                    padding: '6px 8px',
                    overflow: 'hidden',
                    boxShadow: a.primary ? '0 6px 20px rgba(232,83,26,0.18)' : 'var(--shadow-xs)',
                  }}>
                    <div className="row between" style={{ marginBottom: 2 }}>
                      <span style={{ fontFamily: 'var(--f-mono)', fontSize: 9.5, color: 'var(--ink-2)', fontWeight: 600 }}>{a.time}</span>
                      <Av initials={a.mech} tone={a.mechTone} size="sm" style={{ width: 16, height: 16, fontSize: 9 }}/>
                    </div>
                    <div style={{ fontSize: 11, fontWeight: 600, letterSpacing: '-0.005em', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{a.service}</div>
                    <div style={{ fontSize: 10, color: 'var(--ink-3)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{a.client}</div>
                  </div>
                ))}

                {/* now line for today */}
                {d.today && (
                  <div style={{ position: 'absolute', left: 0, right: 0, top: nowY, zIndex: 3 }}>
                    <div style={{ height: 1.5, background: 'var(--orange)', position: 'relative' }}>
                      <div style={{ position: 'absolute', left: -4, top: -3, width: 8, height: 8, borderRadius: '50%', background: 'var(--orange)' }}/>
                    </div>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

window.DesktopDashboard = DesktopDashboard;
window.DesktopCalendar = DesktopCalendar;
