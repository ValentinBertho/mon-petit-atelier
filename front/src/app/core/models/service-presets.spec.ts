import { defaultLaborRateFor, servicePresetsFor } from './service-presets';

describe('servicePresetsFor', () => {
  it('coche d\'avance les quatre prestations auto les plus courantes', () => {
    const checked = servicePresetsFor('AUTO').filter(p => p.preselected).map(p => p.name);
    expect(checked).toEqual(['Vidange + filtre à huile', 'Révision complète', 'Freins (disques + plaquettes)', 'Changement pneumatiques']);
  });

  it('coche des prestations vélo pour un atelier vélo, jamais une vidange', () => {
    const checked = servicePresetsFor('CYCLE').filter(p => p.preselected).map(p => p.name);
    expect(checked).toContain('Réparation crevaison');
    expect(checked).not.toContain('Vidange + filtre à huile');
  });

  it('propose un taux horaire plus bas pour un atelier vélo', () => {
    expect(defaultLaborRateFor('AUTO')).toBe(60);
    expect(defaultLaborRateFor('CYCLE')).toBe(45);
  });
});
