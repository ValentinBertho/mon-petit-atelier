// Mobile screens 2 — Calendar + Appointment detail

// =====================================================================
// CALENDAR / Planning
// =====================================================================
function ScreenCalendar() {
  const days = [
    { d: 'Lun', n: 12, off: true },
    { d: 'Mar', n: 13 },
    { d: 'Mer', n: 14, active: true, today: true },
    { d: 'Jeu', n: 15 },
    { d: 'Ven', n: 16 },
    { d: 'Sam', n: 17 },
    { d: 'Dim', n: 18, off: true },
  ];

  // Appointments for the focused day, positioned by time
  const slots = [
    { time: '09:30', endTime: '11:00', client: 'Camille Roux', vehicle: 'Peugeot 308', service: 'Vidange + filtres', mech: 'Y', mechTone: 3, color: 'var(--orange)', bay: 1 },
    { time: '11:00', endTime: '11:45', client: 'Yanis B.', vehicle: 'Clio V', service: 'Géométrie', mech: 'S', mechTone: 4, color: 'var(--blue)', bay: 2 },
    { time: '14:00', endTime: '16:00', client: 'Sofia Martins', vehicle: 'Citroën C3', service: 'Plaquettes AV', mech: 'Y', mechTone: 3, color: 'var(--amber)', bay: 1 },
    { time: '16:30', endTime: '17:15', client: 'Léa Dumas', vehicle: 'DS3', service: 'Contrôle freinage', mech: 'S', mechTone: 4, color: 'var(--plum)', bay: 2 },
  ];

  // Hours 8 → 19
  const HOURS = Array.from({ length: 12 }, (_, i) => 8 + i);
  const HOUR_HEIGHT = 56;
  const toY = (t) => {
    const [h, m] = t.split(':').map(Number);
    return (h - 8) * HOUR_HEIGHT + (m / 60) * HOUR_HEIGHT;
  };

  return (
    <div className="mpa-shell">
      <TopBar
        title="Planning"
        left={<button className="btn-icon btn-icon-sm"><I.chevL size={18}/></button>}
        right={<>
          <button className="btn-icon btn-icon-sm"><I.search size={18}/></button>
          <button className="btn-icon btn-icon-sm"><I.filter size={18}/></button>
        </>}
      />

      {/* Month strip / context */}
      <div style={{ padding: '6px 18px 14px' }}>
        <div className="row between" style={{ marginBottom: 14 }}>
          <div className="col" style={{ gap: 2 }}>
            <span className="label-eyebrow">Semaine 20</span>
            <h2 style={{ fontFamily: 'var(--f-display)', fontSize: 22, fontWeight: 700, letterSpacing: '-0.03em' }}>Mai 2026</h2>
          </div>
          <div className="row gap-2">
            <button className="btn-icon btn-icon-sm"><I.chevL size={16}/></button>
            <button className="btn btn-ghost btn-sm" style={{ height: 32 }}>Aujourd'hui</button>
            <button className="btn-icon btn-icon-sm"><I.chev size={16}/></button>
          </div>
        </div>

        {/* Week strip */}
        <div className="row" style={{ gap: 6 }}>
          {days.map(d => (
            <button key={d.n} style={{
              flex: 1, padding: '10px 0',
              borderRadius: 14,
              background: d.active ? 'var(--ink)' : (d.off ? 'transparent' : 'var(--paper-2)'),
              color: d.active ? 'var(--paper)' : (d.off ? 'var(--ink-4)' : 'var(--ink)'),
              border: d.off ? '1px dashed var(--line)' : (d.active ? 'none' : '1px solid var(--line)'),
              display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 3,
              position: 'relative',
            }}>
              <span style={{ fontSize: 10.5, textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600, opacity: d.active ? 0.7 : 1 }}>{d.d}</span>
              <span style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 700 }}>{d.n}</span>
              {d.today && <div style={{ position: 'absolute', bottom: 6, width: 5, height: 5, borderRadius: '50%', background: 'var(--orange)' }}/>}
            </button>
          ))}
        </div>
      </div>

      <div className="mpa-content" style={{ paddingTop: 4 }}>
        {/* Day header */}
        <div className="row between" style={{ padding: '4px 18px 12px' }}>
          <div className="row gap-2">
            <h2 style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 600, letterSpacing: '-0.02em' }}>Mercredi 14</h2>
            <Pill tone="orange">4 RDV</Pill>
          </div>
          <div className="row gap-2">
            <SegToggle/>
          </div>
        </div>

        {/* Timeline */}
        <div style={{ display: 'flex', padding: '0 18px' }}>
          {/* Hour gutter */}
          <div style={{ width: 42, flexShrink: 0 }}>
            {HOURS.map(h => (
              <div key={h} style={{
                height: HOUR_HEIGHT,
                fontFamily: 'var(--f-mono)', fontSize: 10.5, color: 'var(--ink-3)',
                paddingTop: 0, textAlign: 'right', paddingRight: 10,
                lineHeight: '12px',
              }}>{h}:00</div>
            ))}
          </div>

          {/* Day column */}
          <div style={{ flex: 1, position: 'relative', minHeight: HOUR_HEIGHT * 12 }}>
            {/* Hour lines */}
            {HOURS.map((h, i) => (
              <div key={h} style={{
                position: 'absolute', left: 0, right: 0,
                top: i * HOUR_HEIGHT,
                borderTop: '1px solid var(--line)',
                height: 1,
              }}/>
            ))}

            {/* Lunch shaded */}
            <div style={{
              position: 'absolute', left: 0, right: 0,
              top: toY('12:00'), height: toY('14:00') - toY('12:00'),
              background: 'repeating-linear-gradient(135deg, transparent 0 6px, rgba(20,17,14,0.04) 6px 7px)',
              borderRadius: 6,
            }}>
              <span style={{ position: 'absolute', top: '50%', left: '50%', transform: 'translate(-50%, -50%)', fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.12em', fontWeight: 600 }}>Déjeuner</span>
            </div>

            {/* "Now" line */}
            <div style={{
              position: 'absolute', left: -50, right: 0,
              top: toY('10:48'),
              display: 'flex', alignItems: 'center', gap: 6,
              zIndex: 3,
            }}>
              <span style={{ fontFamily: 'var(--f-mono)', fontSize: 10, color: 'var(--orange)', fontWeight: 600, width: 44, textAlign: 'right' }}>10:48</span>
              <span style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--orange)' }}/>
              <span style={{ flex: 1, height: 1.5, background: 'var(--orange)' }}/>
            </div>

            {/* Appointments */}
            {slots.map((s, i) => {
              const top = toY(s.time);
              const height = toY(s.endTime) - toY(s.time);
              return (
                <div key={i} style={{
                  position: 'absolute',
                  left: s.bay === 1 ? 4 : '50%',
                  right: s.bay === 1 ? '50%' : 4,
                  top: top + 2, height: height - 4,
                  background: 'var(--paper-2)',
                  border: '1px solid var(--line)',
                  borderLeft: `3px solid ${s.color}`,
                  borderRadius: 10,
                  padding: '8px 10px',
                  display: 'flex', flexDirection: 'column', gap: 2,
                  overflow: 'hidden',
                  boxShadow: 'var(--shadow-xs)',
                }}>
                  <div className="row between">
                    <span style={{ fontFamily: 'var(--f-mono)', fontSize: 10, color: 'var(--ink-2)', fontWeight: 600 }}>{s.time}</span>
                    <Av initials={s.mech} tone={s.mechTone} size="sm"/>
                  </div>
                  <div style={{ fontSize: 12, fontWeight: 600, letterSpacing: '-0.01em', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{s.service}</div>
                  <div style={{ fontSize: 10.5, color: 'var(--ink-3)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{s.client}</div>
                </div>
              );
            })}
          </div>
        </div>

        <div style={{ height: 40 }}/>
      </div>

      <BottomNav active="cal"/>
    </div>
  );
}

function SegToggle() {
  const opts = ['Jour', 'Sem.', 'Mois'];
  return (
    <div style={{
      display: 'inline-flex', padding: 3,
      background: 'var(--paper-sunk)', borderRadius: 99,
      border: '1px solid var(--line)',
    }}>
      {opts.map((o, i) => (
        <button key={o} style={{
          padding: '5px 12px', borderRadius: 99,
          fontSize: 12, fontWeight: 600,
          background: i === 0 ? 'var(--paper-2)' : 'transparent',
          color: i === 0 ? 'var(--ink)' : 'var(--ink-3)',
          boxShadow: i === 0 ? 'var(--shadow-xs)' : 'none',
        }}>{o}</button>
      ))}
    </div>
  );
}

// =====================================================================
// APPOINTMENT DETAIL (ticket-style)
// =====================================================================
function ScreenAppointmentDetail() {
  return (
    <div className="mpa-shell">
      <TopBar
        left={<button className="btn-icon btn-icon-sm"><I.chevL size={18}/></button>}
        title="Rendez-vous"
        right={<>
          <button className="btn-icon btn-icon-sm"><I.share size={16}/></button>
          <button className="btn-icon btn-icon-sm"><I.more size={18}/></button>
        </>}
      />

      <div className="mpa-content">
        {/* Vehicle hero — midnight */}
        <div style={{ padding: '8px 18px 0' }}>
          <div className="card-night" style={{ padding: '18px 20px 22px', position: 'relative', overflow: 'hidden' }}>
            {/* faint grid */}
            <svg style={{ position: 'absolute', inset: 0, opacity: 0.08 }} width="100%" height="100%">
              <defs><pattern id="g1" width="20" height="20" patternUnits="userSpaceOnUse"><path d="M20 0H0V20" fill="none" stroke="#F6EFE2" strokeWidth="0.4"/></pattern></defs>
              <rect width="100%" height="100%" fill="url(#g1)"/>
            </svg>

            <div className="row between" style={{ position: 'relative' }}>
              <div>
                <span className="label-eyebrow" style={{ color: 'var(--orange)' }}>Mercredi 14 mai · 09h30</span>
                <h1 style={{ color: '#fff', fontFamily: 'var(--f-display)', fontSize: 28, fontWeight: 700, letterSpacing: '-0.025em', lineHeight: 1.05, marginTop: 6 }}>
                  Peugeot 308<br/>
                  <span style={{ fontWeight: 500, color: 'var(--night-text-2)' }}>GT Line 2021</span>
                </h1>
              </div>
              <Pill tone="green" dot>Confirmé</Pill>
            </div>

            {/* Car illustration */}
            <div style={{ position: 'relative', textAlign: 'center', marginTop: 14, marginBottom: 8 }}>
              <CarSide width={280} color="#E8531A" tint="#FCE4D5" body="#0A0907" accent="#FBF7F1"/>
            </div>

            <div className="row between" style={{ position: 'relative' }}>
              <div className="col" style={{ gap: 2 }}>
                <span style={{ fontSize: 10.5, color: 'var(--night-text-2)', letterSpacing: '0.08em', textTransform: 'uppercase', fontWeight: 600 }}>Immat.</span>
                <span className="mono" style={{ fontSize: 14, color: '#fff', fontWeight: 600, letterSpacing: '0.05em' }}>AB-123-CD</span>
              </div>
              <div className="col" style={{ gap: 2, alignItems: 'center' }}>
                <span style={{ fontSize: 10.5, color: 'var(--night-text-2)', letterSpacing: '0.08em', textTransform: 'uppercase', fontWeight: 600 }}>Km</span>
                <span className="mono" style={{ fontSize: 14, color: '#fff', fontWeight: 600 }}>84 500</span>
              </div>
              <div className="col" style={{ gap: 2, alignItems: 'flex-end' }}>
                <span style={{ fontSize: 10.5, color: 'var(--night-text-2)', letterSpacing: '0.08em', textTransform: 'uppercase', fontWeight: 600 }}>Énergie</span>
                <span className="mono" style={{ fontSize: 14, color: '#fff', fontWeight: 600 }}>Diesel</span>
              </div>
            </div>
          </div>
        </div>

        {/* Ticket — service details */}
        <div style={{ padding: '18px 18px 0' }}>
          <div className="ticket" style={{ overflow: 'hidden' }}>
            <div style={{ padding: '18px 20px 16px' }}>
              <span className="label-eyebrow">Prestation</span>
              <h2 className="display-sm" style={{ marginTop: 4 }}>Vidange + filtres</h2>
              <div className="row gap-4" style={{ marginTop: 14 }}>
                <div className="col gap-1">
                  <span style={{ fontSize: 11, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Durée</span>
                  <span style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 600 }}>1<span style={{ fontSize: 12, fontWeight: 500, color: 'var(--ink-3)', marginRight: 2 }}>h</span>30</span>
                </div>
                <div style={{ width: 1, background: 'var(--line)', alignSelf: 'stretch' }}/>
                <div className="col gap-1">
                  <span style={{ fontSize: 11, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Pont</span>
                  <span style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 600 }}>N° 1</span>
                </div>
                <div style={{ width: 1, background: 'var(--line)', alignSelf: 'stretch' }}/>
                <div className="col gap-1">
                  <span style={{ fontSize: 11, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Forfait</span>
                  <span style={{ fontFamily: 'var(--f-display)', fontSize: 18, fontWeight: 600 }}>140 €</span>
                </div>
              </div>
            </div>

            {/* perforated divider */}
            <div className="ticket-dash"/>

            {/* Client + mecanic */}
            <div style={{ padding: '18px 20px' }}>
              <div className="row between" style={{ marginBottom: 14 }}>
                <div className="row gap-3">
                  <Av initials="CR" tone={6} size="lg"/>
                  <div className="col" style={{ gap: 2 }}>
                    <div style={{ fontFamily: 'var(--f-display)', fontSize: 15, fontWeight: 600, letterSpacing: '-0.01em' }}>Camille Roux</div>
                    <div className="mono" style={{ fontSize: 11.5, color: 'var(--ink-3)', fontWeight: 500 }}>06 24 81 09 47</div>
                  </div>
                </div>
                <div className="row gap-2">
                  <button className="btn-icon btn-icon-sm"><I.phone size={16}/></button>
                  <button className="btn-icon btn-icon-sm"><I.msg size={16}/></button>
                </div>
              </div>

              <div style={{ height: 1, background: 'var(--line)', margin: '4px 0 14px' }}/>

              <div className="row between">
                <div className="col gap-1">
                  <span style={{ fontSize: 11, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Mécanicien assigné</span>
                  <div className="row gap-2" style={{ marginTop: 4, alignItems: 'center' }}>
                    <Av initials="YB" tone={3} size="sm"/>
                    <span style={{ fontSize: 13.5, fontWeight: 600 }}>Yanis Bencheikh</span>
                  </div>
                </div>
                <button className="btn btn-ghost btn-sm">Modifier</button>
              </div>
            </div>
          </div>
        </div>

        {/* Notes */}
        <div style={{ padding: '14px 18px 0' }}>
          <div className="card" style={{ background: 'var(--orange-wash)', borderColor: 'var(--orange-tint)' }}>
            <div className="row gap-2" style={{ marginBottom: 6 }}>
              <I.bookmark size={14} stroke="var(--orange-deep)"/>
              <span className="label-eyebrow" style={{ color: 'var(--orange-deep)' }}>Note client</span>
            </div>
            <p style={{ fontSize: 13.5, color: 'var(--ink-2)', lineHeight: 1.45 }}>
              Voyant orange "moteur" allumé depuis 3 jours. Préférerait récupérer le véhicule avant 18h si possible — école des enfants.
            </p>
          </div>
        </div>

        {/* Actions */}
        <div className="row gap-3" style={{ padding: '22px 18px 28px' }}>
          <button className="btn btn-ghost" style={{ flex: 1 }}>Annuler</button>
          <button className="btn btn-orange" style={{ flex: 2 }}>
            Démarrer l'OR
            <I.arrow size={16}/>
          </button>
        </div>
      </div>

      <BottomNav active="cal"/>
    </div>
  );
}

window.ScreenCalendar = ScreenCalendar;
window.ScreenAppointmentDetail = ScreenAppointmentDetail;
window.SegToggle = SegToggle;
