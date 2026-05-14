// Mobile screens — Mon Petit Atelier
// Each screen is a self-contained component that fills the iOS device frame.

// ── Top bar (greeting / page title) ──────────────────────────────────
function TopBar({ left, title, right }) {
  return (
    <div className="app-top">
      <div className="app-top-left">{left}</div>
      {title && <div style={{ fontFamily: 'var(--f-display)', fontSize: 17, fontWeight: 600, letterSpacing: '-0.02em' }}>{title}</div>}
      <div className="row gap-2">{right}</div>
    </div>
  );
}

// ── Bottom nav (mobile) ──────────────────────────────────────────────
function BottomNav({ active = 'home' }) {
  const items = [
    { k: 'home', icon: 'home', label: 'Accueil' },
    { k: 'cal',  icon: 'cal',  label: 'Planning' },
    { k: 'fab',  icon: 'plus', label: '' },
    { k: 'day',  icon: 'day',  label: 'Aujourd\'hui' },
    { k: 'menu', icon: 'menu', label: 'Menu' },
  ];
  return (
    <nav className="bnav">
      {items.map(it => {
        if (it.k === 'fab') {
          return (
            <div key="fab" className="bnav-fab">
              <I.plus/>
            </div>
          );
        }
        const Ic = I[it.icon];
        return (
          <button key={it.k} className={`bnav-item ${active === it.k ? 'active' : ''}`}>
            <Ic/>
            <span>{it.label}</span>
          </button>
        );
      })}
    </nav>
  );
}

// =====================================================================
// LOGIN
// =====================================================================
function ScreenLogin() {
  return (
    <div className="mpa-shell" style={{ background: '#F4EFE7', position: 'relative', overflow: 'hidden' }}>
      <BlueprintBg/>

      <div style={{ position: 'relative', flex: 1, display: 'flex', flexDirection: 'column', padding: '24px 28px 32px' }}>
        {/* Brand mark */}
        <div className="row gap-3" style={{ marginBottom: 60 }}>
          <div style={{
            width: 36, height: 36, borderRadius: 10,
            background: 'var(--night)', color: 'var(--orange)',
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            fontFamily: 'var(--f-display)', fontWeight: 800, fontSize: 18,
          }}>m</div>
          <div className="col" style={{ gap: 0 }}>
            <div style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600, letterSpacing: '-0.01em' }}>Mon Petit Atelier</div>
            <div style={{ fontSize: 10.5, color: 'var(--ink-3)', letterSpacing: '0.05em', textTransform: 'uppercase', fontWeight: 500 }}>Gestion d'atelier</div>
          </div>
        </div>

        {/* Hero copy */}
        <div style={{ marginTop: 'auto' }}>
          <div className="label-eyebrow" style={{ marginBottom: 18, color: 'var(--orange-deep)' }}>
            <span style={{ display: 'inline-block', width: 18, height: 1.5, background: 'var(--orange-deep)', marginRight: 8, verticalAlign: 'middle' }}/>
            v1.24
          </div>
          <h1 className="display-lg" style={{ marginBottom: 14 }}>
            Bon retour<br/>
            à l'atelier<span style={{ color: 'var(--orange)' }}>.</span>
          </h1>
          <p style={{ fontSize: 15, color: 'var(--ink-2)', lineHeight: 1.5, maxWidth: 280 }}>
            Vos rendez-vous, vos clients et vos véhicules dans un seul outil.
          </p>
        </div>

        {/* Form */}
        <div className="col gap-3" style={{ marginTop: 36 }}>
          <Input label="Adresse e-mail" value="marc@atelier-saintdenis.fr"/>
          <Input label="Mot de passe" value="••••••••••" type="password" trailing={<span style={{ fontSize: 12, color: 'var(--ink-3)', fontWeight: 500 }}>Oublié&nbsp;?</span>}/>
        </div>

        <button className="btn btn-orange btn-lg" style={{ width: '100%', marginTop: 28 }}>
          Se connecter
          <I.arrow size={18}/>
        </button>

        <div style={{ textAlign: 'center', marginTop: 22, fontSize: 13, color: 'var(--ink-3)' }}>
          Pas encore membre ?  <a style={{ color: 'var(--ink)', fontWeight: 600 }}>Demander un accès</a>
        </div>
      </div>
    </div>
  );
}

function Input({ label, value, type='text', trailing }) {
  return (
    <div style={{
      background: 'rgba(255,255,255,0.7)',
      backdropFilter: 'blur(8px)',
      border: '1.5px solid var(--line)',
      borderRadius: 14,
      padding: '10px 16px',
    }}>
      <div className="row between" style={{ marginBottom: 2 }}>
        <span style={{ fontSize: 11, color: 'var(--ink-3)', fontWeight: 500, letterSpacing: '0.02em' }}>{label}</span>
        {trailing}
      </div>
      <div style={{ fontSize: 15, color: 'var(--ink)', fontFamily: type === 'password' ? 'var(--f-mono)' : 'var(--f-ui)', letterSpacing: type === 'password' ? '0.1em' : 0 }}>
        {value}
      </div>
    </div>
  );
}

// =====================================================================
// DASHBOARD
// =====================================================================
function ScreenDashboard() {
  return (
    <div className="mpa-shell" style={{ position: 'relative' }}>
      <TopBar
        left={<>
          <Av initials="MD" tone={6}/>
          <div className="app-top-greet">
            <small>Mardi 14 mai</small>
            <strong>Bonjour Marc</strong>
          </div>
        </>}
        right={<>
          <button className="btn-icon btn-icon-sm" style={{ position: 'relative' }}>
            <I.bell size={18}/>
            <span style={{ position: 'absolute', top: 4, right: 4, width: 8, height: 8, borderRadius: '50%', background: 'var(--orange)', border: '2px solid var(--paper-2)' }}/>
          </button>
        </>}
      />

      <div className="mpa-content">
        {/* Hero card — Aujourd'hui */}
        <div style={{ padding: '8px 18px 0' }}>
          <div className="card-night" style={{ padding: '22px 22px 20px', position: 'relative' }}>
            {/* subtle blueprint pattern overlay */}
            <svg style={{ position: 'absolute', right: -20, top: -20, opacity: 0.06 }} width="180" height="180" viewBox="0 0 180 180">
              <circle cx="90" cy="90" r="85" fill="none" stroke="#F6EFE2" strokeWidth="0.8"/>
              <circle cx="90" cy="90" r="55" fill="none" stroke="#F6EFE2" strokeWidth="0.8"/>
              <circle cx="90" cy="90" r="25" fill="none" stroke="#F6EFE2" strokeWidth="0.8"/>
            </svg>

            <div className="row between" style={{ position: 'relative' }}>
              <div>
                <div className="label-eyebrow" style={{ color: 'var(--orange)' }}>Aujourd'hui</div>
                <div style={{ display: 'flex', alignItems: 'baseline', gap: 8, marginTop: 6 }}>
                  <span className="display-lg" style={{ color: '#fff', fontWeight: 700 }}>14</span>
                  <div className="col" style={{ gap: 0 }}>
                    <span style={{ fontSize: 14, fontFamily: 'var(--f-display)', fontWeight: 600 }}>mai</span>
                    <span style={{ fontSize: 11, color: 'var(--night-text-2)' }}>2026</span>
                  </div>
                </div>
              </div>
              <div className="col gap-1" style={{ textAlign: 'right' }}>
                <span style={{ fontSize: 11, color: 'var(--night-text-2)', textTransform: 'uppercase', letterSpacing: '0.12em', fontWeight: 600 }}>Paris</span>
                <span style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 600 }}>18°</span>
                <span style={{ fontSize: 11, color: 'var(--night-text-2)' }}>Ensoleillé</span>
              </div>
            </div>

            <div style={{ height: 1, background: 'var(--night-line)', margin: '20px 0 16px' }}/>

            {/* Today metrics */}
            <div className="row between" style={{ gap: 16 }}>
              <div className="col" style={{ gap: 2 }}>
                <span style={{ fontFamily: 'var(--f-display)', fontSize: 26, fontWeight: 700 }}>7</span>
                <span style={{ fontSize: 11, color: 'var(--night-text-2)' }}>rendez-vous</span>
              </div>
              <div className="col" style={{ gap: 2 }}>
                <span style={{ fontFamily: 'var(--f-display)', fontSize: 26, fontWeight: 700 }}>4</span>
                <span style={{ fontSize: 11, color: 'var(--night-text-2)' }}>au pont</span>
              </div>
              <div className="col" style={{ gap: 2 }}>
                <span style={{ fontFamily: 'var(--f-display)', fontSize: 26, fontWeight: 700, color: 'var(--orange)' }}>92<span style={{ fontSize: 14, opacity: 0.7 }}>%</span></span>
                <span style={{ fontSize: 11, color: 'var(--night-text-2)' }}>occupation</span>
              </div>
              <button className="btn-icon btn-icon-night btn-icon-sm" style={{ alignSelf: 'center' }}>
                <I.arrow size={16}/>
              </button>
            </div>
          </div>
        </div>

        {/* Stats row — 2 tiles, sharp */}
        <div className="row gap-3" style={{ padding: '14px 18px 0' }}>
          <StatTile label="CA semaine" value="3 840 €" sub="+12 % vs sem. dern." trend="up"/>
          <StatTile label="Ordres ouverts" value="11" sub="3 en attente pièces"/>
        </div>

        {/* Section: Prochains RDV */}
        <div className="section-title">
          <h3>Prochains rendez-vous</h3>
          <a className="row gap-1" style={{ alignItems: 'center' }}>Tout voir <I.chev size={12}/></a>
        </div>

        <div className="col gap-3" style={{ padding: '0 18px' }}>
          <ApptCard time="09:30" duration="1h30" client="Camille Roux" vehicle="Peugeot 308 GT Line" plate="AB-123-CD" service="Vidange + filtres" status="confirmed" color="#E8531A"/>
          <ApptCard time="11:00" duration="45 min" client="Yanis Bencheikh" vehicle="Renault Clio V" plate="EZ-554-PA" service="Géométrie" status="confirmed" color="#2F5D86"/>
          <ApptCard time="14:00" duration="2h" client="Sofia Martins" vehicle="Citroën C3" plate="GG-902-RT" service="Plaquettes + disques AV" status="pending" color="#C97A0F"/>
        </div>

        {/* Section: En atelier */}
        <div className="section-title">
          <h3>En atelier</h3>
          <a>3 véhicules</a>
        </div>

        <div className="col gap-3" style={{ padding: '0 18px 24px' }}>
          <WorkshopCard
            client="Jean-Marc Léonard" vehicle="BMW Série 3 320d" mech="Yanis" mechTone={3}
            progress={0.7} step="Embrayage" eta="Livraison 16:00"
          />
          <WorkshopCard
            client="Élise Tournier" vehicle="VW Golf 8 GTI" mech="Sofia" mechTone={4}
            progress={0.35} step="Distribution" eta="J+2 — pièce attendue"
            waiting
          />
        </div>
      </div>

      <BottomNav active="home"/>
    </div>
  );
}

function ApptCard({ time, duration, client, vehicle, plate, service, status, color }) {
  const STATUS = {
    confirmed: { tone: 'green', label: 'Confirmé' },
    pending:   { tone: 'amber', label: 'À confirmer' },
  };
  const s = STATUS[status];
  return (
    <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
      <div style={{ display: 'flex', alignItems: 'stretch' }}>
        {/* Time rail */}
        <div style={{
          width: 70, flexShrink: 0,
          background: 'var(--paper-sunk)',
          borderRight: '1px solid var(--line)',
          padding: '14px 0',
          display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
          gap: 2,
        }}>
          <div style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 700, letterSpacing: '-0.03em' }}>{time}</div>
          <div style={{ fontSize: 10, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>{duration}</div>
          {/* color marker */}
          <div style={{ width: 22, height: 3, borderRadius: 2, background: color, marginTop: 8 }}/>
        </div>

        {/* Body */}
        <div style={{ flex: 1, padding: '14px 16px', minWidth: 0 }}>
          <div className="row between" style={{ marginBottom: 8 }}>
            <Pill tone={s.tone} dot>{s.label}</Pill>
            <span className="mono" style={{ fontSize: 11, color: 'var(--ink-3)', fontWeight: 500 }}>{plate}</span>
          </div>
          <div style={{ fontFamily: 'var(--f-display)', fontSize: 15, fontWeight: 600, letterSpacing: '-0.01em' }} className="truncate">
            {service}
          </div>
          <div style={{ fontSize: 12.5, color: 'var(--ink-3)', marginTop: 2 }} className="truncate">
            {client} · {vehicle}
          </div>
        </div>
      </div>
    </div>
  );
}

function WorkshopCard({ client, vehicle, mech, mechTone, progress, step, eta, waiting }) {
  return (
    <div className="card" style={{ padding: 16 }}>
      <div className="row between" style={{ marginBottom: 12 }}>
        <div className="col gap-1">
          <div style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600, letterSpacing: '-0.01em' }}>{vehicle}</div>
          <div style={{ fontSize: 11.5, color: 'var(--ink-3)' }}>{client}</div>
        </div>
        <div className="row gap-2">
          {waiting && <Pill tone="amber" dot>Pièces</Pill>}
          <Av initials={mech[0]} tone={mechTone} size="sm"/>
        </div>
      </div>
      {/* Progress */}
      <div style={{ marginTop: 6 }}>
        <div className="row between" style={{ marginBottom: 6, fontSize: 11.5 }}>
          <span style={{ color: 'var(--ink-2)', fontWeight: 500 }}>{step}</span>
          <span className="mono" style={{ color: 'var(--ink-3)' }}>{Math.round(progress*100)}%</span>
        </div>
        <div style={{ height: 5, background: 'var(--paper-sunk)', borderRadius: 99 }}>
          <div style={{
            height: '100%', width: `${progress*100}%`,
            background: waiting ? 'var(--amber)' : 'var(--orange)',
            borderRadius: 99,
            backgroundImage: waiting ? 'linear-gradient(90deg, var(--amber) 50%, var(--amber-tint) 50%)' : 'none',
            backgroundSize: '8px 100%',
          }}/>
        </div>
        <div style={{ fontSize: 11.5, color: 'var(--ink-3)', marginTop: 8 }}>{eta}</div>
      </div>
    </div>
  );
}

window.ScreenLogin = ScreenLogin;
window.ScreenDashboard = ScreenDashboard;
window.TopBar = TopBar;
window.BottomNav = BottomNav;
