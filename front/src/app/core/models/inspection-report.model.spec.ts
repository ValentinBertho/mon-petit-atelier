import { defaultInspectionItems, inspectionCategoriesFor } from './inspection-report.model';
import { servicePresetsFor } from './service-presets';

describe('Points d\'inspection et prestations par activité', () => {
  it('propose des points de vélo, sans huile moteur ni pare-brise', () => {
    const labels = defaultInspectionItems(true).map(i => i.label.toLowerCase());
    expect(labels.some(l => l.includes('chaîne'))).toBeTrue();
    expect(labels.some(l => l.includes('huile') || l.includes('pare-brise'))).toBeFalse();
    expect(defaultInspectionItems(false).some(i => i.label === 'Pare-brise')).toBeTrue();
  });

  it('retire la batterie d\'un vélo musculaire, la garde si le type est inconnu', () => {
    expect(defaultInspectionItems(true, false).some(i => i.category === 'BATTERY')).toBeFalse();
    expect(defaultInspectionItems(true, true).some(i => i.category === 'BATTERY')).toBeTrue();
    expect(defaultInspectionItems(true).some(i => i.category === 'BATTERY')).toBeTrue();
  });

  it('adapte les catégories et les prestations de départ au vélo', () => {
    const bikeCats = inspectionCategoriesFor(true).map(c => c.value);
    expect(bikeCats).toContain('DRIVETRAIN');
    expect(bikeCats).not.toContain('WINDSHIELD');
    expect(inspectionCategoriesFor(false).map(c => c.value)).not.toContain('DRIVETRAIN');

    expect(servicePresetsFor('CYCLE').some(p => p.name.startsWith('Vidange'))).toBeFalse();
    expect(servicePresetsFor('AUTO').some(p => p.name.startsWith('Vidange'))).toBeTrue();
    expect(servicePresetsFor('MULTI').length).toBe(servicePresetsFor('AUTO').length + servicePresetsFor('CYCLE').length);
  });
});
