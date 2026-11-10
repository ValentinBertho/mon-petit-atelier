import { StatusLabelPipe } from './status-label.pipe';

describe('StatusLabelPipe', () => {
  const pipe = new StatusLabelPipe();

  it('traduit les statuts qui partaient bruts à l\'écran', () => {
    expect(pipe.transform('ISSUED')).toBe('Émise');
    expect(pipe.transform('INVOICED')).toBe('Facturé');
    expect(pipe.transform('WAITING_PARTS')).toBe('Pièces attendues');
    expect(pipe.transform('APPROVED')).toBe('Approuvée');
  });

  it('traduit les rôles', () => {
    expect(pipe.transform('GARAGE_OWNER')).toBe('Gérant');
    expect(pipe.transform('MECHANIC')).toBe('Mécanicien');
  });

  it('affiche un tiret pour une valeur absente', () => {
    expect(pipe.transform(null)).toBe('—');
  });
});
