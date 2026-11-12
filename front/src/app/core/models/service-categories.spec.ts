import { SERVICE_CATEGORIES, serviceCategoriesFor, serviceCategoryLabel } from './service-categories';

describe('service-categories', () => {
  it('ne propose à un atelier vélo que les catégories qui le concernent', () => {
    const codes = serviceCategoriesFor('CYCLE').map(c => c.code);
    expect(codes).toContain('DRIVETRAIN');
    expect(codes).not.toContain('AIR_CONDITIONING');
    expect(codes).not.toContain('TIMING_BELT');
  });

  it('propose tout à un atelier multi-activité ou sans type', () => {
    expect(serviceCategoriesFor('MULTI').length).toBe(SERVICE_CATEGORIES.length);
    expect(serviceCategoriesFor(undefined).length).toBe(SERVICE_CATEGORIES.length);
  });

  it('donne le libellé français, ou rien pour une prestation sans catégorie', () => {
    expect(serviceCategoryLabel('BRAKES')).toBe('Freinage');
    expect(serviceCategoryLabel(null)).toBe('');
  });
});
