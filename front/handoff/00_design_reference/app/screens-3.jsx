// Mobile screens 3 — Vehicle detail + Repair order + Invoice

// =====================================================================
// VEHICLE DETAIL — carnet d'entretien timeline
// =====================================================================
function ScreenVehicle() {
  const events = [
    { date: '14 mai 2026', title: 'Vidange + filtres', km: '84 500', mech: 'Yanis', tone: 3, price: '140 €', status: 'now' },
    { date: '02 mars 2026', title: 'Plaquettes AV', km: '82 100', mech: 'Sofia', tone: 4, price: '210 €' },
    { date: '14 nov 2025', title: 'Contrôle technique', km: '78 940', mech: 'CT externe', tone: 5, price: '85 €', tag: 'CT' },
    { date: '08 sept 2025', title: 'Pneus AV — Michelin', km: '76 220', mech: 'Yanis', tone: 3, price: '420 €' },
    { date: '14 mai 2025', title: 'Vidange annuelle', km: '70 540', mech: 'Yanis', tone: 3, price: '135 €' },
  ];

  return (
    <div className="mpa-shell">
      <TopBar
        left={<button className="btn-icon btn-icon-sm"><I.chevL size={18}/></button>}
        title="Véhicule"
        right={<>
          <button className="btn-icon btn-icon-sm"><I.share size={16}/></button>
          <button className="btn-icon btn-icon-sm"><I.more size={18}/></button>
        </>}
      />

      <div className="mpa-content">
        {/* Hero — vehicle ID card */}
        <div style={{ padding: '8px 18px 0' }}>
          <div className="card-night" style={{ padding: '20px 22px 22px', position: 'relative', overflow: 'hidden' }}>
            <svg style={{ position: 'absolute', inset: 0, opacity: 0.06 }} width="100%" height="100%">
              <defs><pattern id="g2" width="22" height="22" patternUnits="userSpaceOnUse"><circle cx="11" cy="11" r="0.7" fill="#F6EFE2"/></pattern></defs>
              <rect width="100%" height="100%" fill="url(#g2)"/>
            </svg>

            <div className="row between" style={{ position: 'relative' }}>
              <div>
                <span className="label-eyebrow" style={{ color: 'var(--orange)' }}>FR · Diesel · 2021</span>
                <h1 style={{ color: '#fff', fontFamily: 'var(--f-display)', fontSize: 26, fontWeight: 700, letterSpacing: '-0.03em', lineHeight: 1.05, marginTop: 4 }}>
                  Peugeot 308
                </h1>
                <div style={{ color: 'var(--night-text-2)', fontSize: 13.5, marginTop: 2 }}>GT Line — 1.5 BlueHDi</div>
              </div>
              <KmGauge value={84500} pct={0.55} size={84}/>
            </div>

            {/* Car */}
            <div style={{ position: 'relative', textAlign: 'center', margin: '4px 0' }}>
              <CarSide width={260} color="#3D5167" tint="#C9D4E0" body="#0A0907" accent="#E5DCCE"/>
            </div>

            {/* ID grid */}
            <div style={{
              position: 'relative',
              display: 'grid', gridTemplateColumns: '1fr 1fr',
              gap: '14px 22px',
              padding: '14px 0 0',
              borderTop: '1px solid var(--night-line)',
            }}>
              <IdField label="Immat." value="AB-123-CD"/>
              <IdField label="VIN" value="VF3LBYHZRMS123456" mono/>
              <IdField label="Mise en circulation" value="14/03/2021"/>
              <IdField label="Prochain CT" value="14/11/2027"/>
            </div>
          </div>
        </div>

        {/* Alert — prochain entretien */}
        <div style={{ padding: '14px 18px 0' }}>
          <div className="card" style={{
            background: 'var(--orange-wash)',
            borderColor: 'var(--orange-tint)',
            padding: '14px 16px',
            display: 'flex', alignItems: 'center', gap: 14,
          }}>
            <div style={{
              width: 40, height: 40, borderRadius: 12,
              background: 'var(--orange)', color: '#fff',
              display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0,
            }}>
              <I.spark size={20} sw={2}/>
            </div>
            <div className="grow">
              <div style={{ fontSize: 13, fontWeight: 600 }}>Distribution recommandée</div>
              <div style={{ fontSize: 11.5, color: 'var(--ink-3)' }}>Dans ~5 500 km · échéance constructeur</div>
            </div>
            <I.chev size={16} stroke="var(--orange-deep)"/>
          </div>
        </div>

        {/* Owner */}
        <div style={{ padding: '14px 18px 0' }}>
          <div className="card" style={{ padding: 14 }}>
            <div className="row between">
              <div className="row gap-3">
                <Av initials="CR" tone={6}/>
                <div className="col">
                  <span style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Propriétaire</span>
                  <span style={{ fontSize: 14, fontWeight: 600 }}>Camille Roux</span>
                </div>
              </div>
              <I.chev size={16} stroke="var(--ink-3)"/>
            </div>
          </div>
        </div>

        {/* Carnet */}
        <div className="section-title">
          <h3>Carnet d'entretien</h3>
          <a>2 480 € sur 12 mois</a>
        </div>

        <div style={{ padding: '0 18px 28px', position: 'relative' }}>
          {/* vertical line */}
          <div style={{
            position: 'absolute', top: 8, bottom: 8,
            left: 18 + 9 + 1, // padding + dot offset
            width: 1, background: 'var(--line)',
          }}/>

          <div className="col gap-3">
            {events.map((e, i) => (
              <div key={i} className="row gap-3" style={{ alignItems: 'flex-start' }}>
                <div style={{
                  width: 20, flexShrink: 0,
                  display: 'flex', justifyContent: 'center', paddingTop: 18,
                  position: 'relative', zIndex: 1,
                }}>
                  <div style={{
                    width: e.status === 'now' ? 14 : 10,
                    height: e.status === 'now' ? 14 : 10,
                    borderRadius: '50%',
                    background: e.status === 'now' ? 'var(--orange)' : 'var(--paper-2)',
                    border: `2px solid ${e.status === 'now' ? 'var(--orange)' : 'var(--line-strong)'}`,
                    boxShadow: e.status === 'now' ? '0 0 0 4px var(--orange-tint)' : 'none',
                  }}/>
                </div>
                <div className="card grow" style={{ padding: '12px 14px' }}>
                  <div className="row between" style={{ marginBottom: 4 }}>
                    <span style={{ fontSize: 11, color: 'var(--ink-3)', fontWeight: 500 }}>{e.date}</span>
                    <span className="mono" style={{ fontSize: 11, color: 'var(--ink-3)' }}>{e.km} km</span>
                  </div>
                  <div className="row between">
                    <div>
                      <div style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600, letterSpacing: '-0.01em' }}>{e.title}</div>
                      <div className="row gap-2" style={{ marginTop: 4 }}>
                        {e.tag && <Pill tone="blue">{e.tag}</Pill>}
                        <span className="row gap-1" style={{ fontSize: 11, color: 'var(--ink-3)' }}>
                          <Av initials={e.mech[0]} tone={e.tone} size="sm" style={{ width: 18, height: 18 }}/>
                          {e.mech}
                        </span>
                      </div>
                    </div>
                    <div style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600 }}>{e.price}</div>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      <BottomNav active="cal"/>
    </div>
  );
}

function IdField({ label, value, mono }) {
  return (
    <div className="col" style={{ gap: 2 }}>
      <span style={{ fontSize: 10.5, color: 'var(--night-text-2)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>{label}</span>
      <span className={mono ? 'mono' : ''} style={{ fontSize: mono ? 12 : 13.5, color: '#fff', fontWeight: 600, letterSpacing: mono ? '0.02em' : '-0.005em', wordBreak: mono ? 'break-all' : 'normal' }}>{value}</span>
    </div>
  );
}

// =====================================================================
// REPAIR ORDER — Inspection schematic
// =====================================================================
function ScreenRepairOrder() {
  const inspections = [
    { icon: 'oil',     title: 'Niveau huile moteur',  status: 'ok',   note: '5W30 — 4.2L · plein', zone: 'engine' },
    { icon: 'brake',   title: 'Freins avant',          status: 'warn', note: 'Plaquettes à 3 mm · à prévoir', zone: 'brakes' },
    { icon: 'tire',    title: 'Pneumatiques',          status: 'ok',   note: '4 pneus — usure régulière' },
    { icon: 'battery', title: 'Batterie 12V',          status: 'bad',  note: '11.1V — remplacement urgent' },
    { icon: 'shield',  title: 'Suspension',            status: 'ok',   note: 'Amortisseurs OK' },
  ];

  return (
    <div className="mpa-shell">
      <TopBar
        left={<button className="btn-icon btn-icon-sm"><I.chevL size={18}/></button>}
        title="OR · 2026-0451"
        right={<>
          <button className="btn-icon btn-icon-sm"><I.cam size={16}/></button>
          <button className="btn-icon btn-icon-sm"><I.more size={18}/></button>
        </>}
      />

      <div className="mpa-content">
        {/* Vehicle compact card */}
        <div style={{ padding: '8px 18px 0' }}>
          <div className="card" style={{ padding: 14, display: 'flex', gap: 14, alignItems: 'center' }}>
            <div style={{ width: 70, flexShrink: 0 }}>
              <CarSide width={70} color="#7A5C3E" tint="#E8D9C7" body="#15110D" accent="#FBF7F1"/>
            </div>
            <div className="grow">
              <div style={{ fontFamily: 'var(--f-display)', fontSize: 14, fontWeight: 600, letterSpacing: '-0.01em' }}>BMW Série 3 320d</div>
              <div className="row gap-2" style={{ marginTop: 2 }}>
                <span className="mono" style={{ fontSize: 11.5, color: 'var(--ink-3)', fontWeight: 500 }}>FX-201-MM</span>
                <span style={{ fontSize: 11.5, color: 'var(--ink-4)' }}>·</span>
                <span style={{ fontSize: 11.5, color: 'var(--ink-3)' }}>Jean-Marc Léonard</span>
              </div>
            </div>
            <Pill tone="amber" dot>En cours</Pill>
          </div>
        </div>

        {/* Inspection schematic */}
        <div className="section-title">
          <h3>Inspection technique</h3>
          <span className="row gap-2">
            <Pill tone="green">3 OK</Pill>
            <Pill tone="amber">1 à prévoir</Pill>
            <Pill tone="red">1 urgent</Pill>
          </span>
        </div>

        <div style={{ padding: '0 18px 8px' }}>
          <div className="card" style={{ padding: '16px 16px 20px', display: 'flex', gap: 16, alignItems: 'center' }}>
            <CarTop width={140} zones={{
              engine: 'ok',
              brakes_fl: 'warn', brakes_fr: 'warn',
              brakes_rl: 'ok', brakes_rr: 'ok',
              battery: 'bad',
              exhaust: 'ok',
            }}/>
            <div className="col gap-3" style={{ flex: 1 }}>
              <LegendDot color="var(--green)" label="Conforme" sub="3 points"/>
              <LegendDot color="var(--amber)" label="À prévoir" sub="1 point"/>
              <LegendDot color="var(--red)" label="Urgent" sub="1 point"/>

              <button className="btn btn-night btn-sm" style={{ marginTop: 4 }}>
                <I.paper size={14}/>
                Rapport PDF
              </button>
            </div>
          </div>
        </div>

        {/* Items list */}
        <div className="col gap-2" style={{ padding: '14px 18px 0' }}>
          {inspections.map((it, i) => {
            const Ic = I[it.icon];
            const STATUS = {
              ok:   { color: 'var(--green)',  bg: 'var(--green-tint)',  label: 'OK' },
              warn: { color: 'var(--amber)',  bg: 'var(--amber-tint)',  label: 'À prévoir' },
              bad:  { color: 'var(--red)',    bg: 'var(--red-tint)',    label: 'Urgent' },
            }[it.status];
            return (
              <div key={i} className="card" style={{ padding: 14, display: 'flex', gap: 12, alignItems: 'center' }}>
                <div style={{
                  width: 38, height: 38, borderRadius: 11,
                  background: STATUS.bg, color: STATUS.color,
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                  flexShrink: 0,
                }}>
                  <Ic size={20} sw={1.7}/>
                </div>
                <div className="grow">
                  <div className="row between" style={{ marginBottom: 2 }}>
                    <span style={{ fontSize: 13.5, fontWeight: 600 }}>{it.title}</span>
                    <Pill tone={it.status === 'ok' ? 'green' : it.status === 'warn' ? 'amber' : 'red'} dot>{STATUS.label}</Pill>
                  </div>
                  <div style={{ fontSize: 11.5, color: 'var(--ink-3)' }}>{it.note}</div>
                </div>
              </div>
            );
          })}
        </div>

        {/* Totals */}
        <div style={{ padding: '20px 18px 0' }}>
          <div className="card" style={{ padding: 16 }}>
            <div className="row between" style={{ fontSize: 13, color: 'var(--ink-2)' }}>
              <span>Pièces (3)</span>
              <span className="mono" style={{ fontWeight: 500 }}>284,00</span>
            </div>
            <div className="row between" style={{ fontSize: 13, color: 'var(--ink-2)', marginTop: 6 }}>
              <span>Main d'œuvre (4h30)</span>
              <span className="mono" style={{ fontWeight: 500 }}>337,50</span>
            </div>
            <div style={{ height: 1, background: 'var(--line)', margin: '12px 0' }}/>
            <div className="row between" style={{ alignItems: 'baseline' }}>
              <span style={{ fontSize: 13, color: 'var(--ink-2)' }}>Total TTC</span>
              <span style={{ fontFamily: 'var(--f-display)', fontSize: 24, fontWeight: 700 }} className="tnum">621,50 <span style={{ fontSize: 14, color: 'var(--ink-3)' }}>€</span></span>
            </div>
          </div>
        </div>

        {/* Actions */}
        <div className="row gap-3" style={{ padding: '20px 18px 28px' }}>
          <button className="btn btn-ghost" style={{ flex: 1 }}>Sauvegarder</button>
          <button className="btn btn-orange" style={{ flex: 2 }}>
            Envoyer le devis
            <I.arrow size={16}/>
          </button>
        </div>
      </div>

      <BottomNav active="day"/>
    </div>
  );
}

function LegendDot({ color, label, sub }) {
  return (
    <div className="row gap-2" style={{ alignItems: 'center' }}>
      <div style={{ width: 10, height: 10, borderRadius: '50%', background: color, flexShrink: 0 }}/>
      <div className="col" style={{ gap: 0 }}>
        <span style={{ fontSize: 12, fontWeight: 600 }}>{label}</span>
        <span style={{ fontSize: 10.5, color: 'var(--ink-3)' }}>{sub}</span>
      </div>
    </div>
  );
}

// =====================================================================
// INVOICE — premium card with QR
// =====================================================================
function ScreenInvoice() {
  const lines = [
    { d: 'Vidange moteur 5W30',     qty: '1',   p: '95,00' },
    { d: 'Filtre à huile Mann',     qty: '1',   p: '24,00' },
    { d: 'Filtre habitacle',        qty: '1',   p: '21,00' },
    { d: 'Main d\'œuvre',           qty: '1.5', p: '112,50' },
  ];
  return (
    <div className="mpa-shell">
      <TopBar
        left={<button className="btn-icon btn-icon-sm"><I.chevL size={18}/></button>}
        title="Facture"
        right={<>
          <button className="btn-icon btn-icon-sm"><I.download size={16}/></button>
          <button className="btn-icon btn-icon-sm"><I.share size={16}/></button>
        </>}
      />

      <div className="mpa-content" style={{ paddingTop: 8 }}>
        {/* Premium ticket */}
        <div style={{ padding: '4px 18px 0' }}>
          <div style={{ position: 'relative' }}>
            {/* Top perforation */}
            <PerfEdge color="var(--canvas)" count={16}/>

            <div className="ticket" style={{
              borderRadius: '0 0 var(--r-lg) var(--r-lg)',
              borderTop: 'none',
              boxShadow: 'var(--shadow-md)',
              overflow: 'hidden',
            }}>
              {/* Header */}
              <div style={{ padding: '20px 22px 14px', borderBottom: '1px dashed var(--line-strong)' }}>
                <div className="row between">
                  <div>
                    <div className="row gap-2" style={{ marginBottom: 8 }}>
                      <div style={{
                        width: 22, height: 22, borderRadius: 6,
                        background: 'var(--night)', color: 'var(--orange)',
                        display: 'flex', alignItems: 'center', justifyContent: 'center',
                        fontFamily: 'var(--f-display)', fontWeight: 800, fontSize: 12,
                      }}>m</div>
                      <span style={{ fontSize: 12, fontWeight: 600, letterSpacing: '-0.005em' }}>Atelier Saint-Denis</span>
                    </div>
                    <span className="label-eyebrow">Facture</span>
                    <h1 className="mono" style={{ fontSize: 22, fontWeight: 600, letterSpacing: '0.02em', marginTop: 2 }}>F-2026-0142</h1>
                  </div>
                  <Pill tone="green" dot>Payée</Pill>
                </div>

                <div className="row gap-4" style={{ marginTop: 16 }}>
                  <div className="col" style={{ gap: 2 }}>
                    <span style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Émise le</span>
                    <span className="mono" style={{ fontSize: 12.5, fontWeight: 600 }}>14/05/2026</span>
                  </div>
                  <div className="col" style={{ gap: 2 }}>
                    <span style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Échéance</span>
                    <span className="mono" style={{ fontSize: 12.5, fontWeight: 600 }}>14/06/2026</span>
                  </div>
                  <div className="col grow" style={{ alignItems: 'flex-end', gap: 2 }}>
                    <span style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>Client</span>
                    <span style={{ fontSize: 12.5, fontWeight: 600 }}>Camille Roux</span>
                  </div>
                </div>
              </div>

              {/* Lines */}
              <div style={{ padding: '14px 22px' }}>
                <div className="row" style={{ fontSize: 10.5, color: 'var(--ink-3)', textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600, paddingBottom: 8, borderBottom: '1px solid var(--line)' }}>
                  <span className="grow">Désignation</span>
                  <span style={{ width: 36, textAlign: 'right' }}>Qté</span>
                  <span style={{ width: 72, textAlign: 'right' }}>Prix HT</span>
                </div>
                {lines.map((l, i) => (
                  <div key={i} className="row" style={{ padding: '10px 0', borderBottom: '1px solid var(--line)', fontSize: 13 }}>
                    <span className="grow">{l.d}</span>
                    <span className="mono" style={{ width: 36, textAlign: 'right', color: 'var(--ink-3)' }}>{l.qty}</span>
                    <span className="mono" style={{ width: 72, textAlign: 'right', fontWeight: 500 }}>{l.p}</span>
                  </div>
                ))}
              </div>

              {/* Totals */}
              <div style={{ padding: '8px 22px 18px' }}>
                <div className="row between" style={{ fontSize: 12.5, color: 'var(--ink-2)', marginTop: 6 }}>
                  <span>Total HT</span>
                  <span className="mono" style={{ fontWeight: 500 }}>252,50</span>
                </div>
                <div className="row between" style={{ fontSize: 12.5, color: 'var(--ink-2)', marginTop: 4 }}>
                  <span>TVA 20%</span>
                  <span className="mono" style={{ fontWeight: 500 }}>50,50</span>
                </div>
                <div className="row between" style={{ alignItems: 'baseline', marginTop: 14, paddingTop: 14, borderTop: '1.5px solid var(--ink)' }}>
                  <span style={{ fontSize: 13, fontWeight: 600 }}>Total TTC</span>
                  <span style={{ fontFamily: 'var(--f-display)', fontSize: 28, fontWeight: 700 }} className="tnum">303,00 <span style={{ fontSize: 14, color: 'var(--ink-3)', fontWeight: 600 }}>€</span></span>
                </div>
              </div>

              {/* QR */}
              <div className="ticket-dash"/>
              <div style={{ padding: '16px 22px 18px', display: 'flex', gap: 14, alignItems: 'center' }}>
                <QrPlaceholder/>
                <div className="grow">
                  <div style={{ fontSize: 12.5, fontWeight: 600, marginBottom: 2 }}>Scanner pour vérifier</div>
                  <div style={{ fontSize: 11, color: 'var(--ink-3)', lineHeight: 1.45 }}>
                    Signature numérique horodatée. Validation client le 14/05 à 17:42.
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="row gap-3" style={{ padding: '22px 18px 28px' }}>
          <button className="btn btn-ghost" style={{ flex: 1 }}>Dupliquer</button>
          <button className="btn btn-night" style={{ flex: 2 }}>
            <I.download size={16}/>
            Télécharger PDF
          </button>
        </div>
      </div>

      <BottomNav active="cal"/>
    </div>
  );
}

function QrPlaceholder({ size = 72 }) {
  // Stylized QR — generated grid + corners
  const cells = 11;
  const pattern = '11111110111110000001011101011010101110101101010111010001011101111110011111111000110101101111111001';
  return (
    <div style={{
      width: size, height: size, padding: 6,
      background: '#fff', border: '1px solid var(--line)', borderRadius: 8,
      flexShrink: 0,
    }}>
      <div style={{ position: 'relative', width: '100%', height: '100%' }}>
        <svg viewBox={`0 0 ${cells} ${cells}`} width="100%" height="100%">
          {/* random looking cells */}
          {Array.from({ length: cells * cells }).map((_, i) => {
            const x = i % cells; const y = Math.floor(i / cells);
            const cornerTL = x < 3 && y < 3;
            const cornerTR = x > cells - 4 && y < 3;
            const cornerBL = x < 3 && y > cells - 4;
            if (cornerTL || cornerTR || cornerBL) return null;
            const bit = pattern.charCodeAt((i * 7) % pattern.length) % 2;
            return bit ? <rect key={i} x={x} y={y} width="1" height="1" fill="#15110D"/> : null;
          })}
          {/* corners */}
          {[[0,0],[cells-3,0],[0,cells-3]].map(([cx, cy], i) => (
            <g key={i}>
              <rect x={cx} y={cy} width="3" height="3" fill="#15110D"/>
              <rect x={cx+0.6} y={cy+0.6} width="1.8" height="1.8" fill="#fff"/>
              <rect x={cx+1} y={cy+1} width="1" height="1" fill="#15110D"/>
            </g>
          ))}
        </svg>
      </div>
    </div>
  );
}

window.ScreenVehicle = ScreenVehicle;
window.ScreenRepairOrder = ScreenRepairOrder;
window.ScreenInvoice = ScreenInvoice;
