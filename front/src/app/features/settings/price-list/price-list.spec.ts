import { WorkshopCatalogItem } from '../../../core/models/garage.model';
import { duplicateNames, htFromTtc, ttcFromHt } from './price-list';

const item = (name: string, active = true) => ({ name, active } as WorkshopCatalogItem);

describe('Liste de prix', () => {
  it('calcule HT et TTC avec les arrondis de l\'API', () => {
    expect(htFromTtc(65, 20)).toBe(54.17);
    expect(ttcFromHt(54.17, 20)).toBe(65);
    expect(ttcFromHt(8, 5.5)).toBe(8.44);
    expect(htFromTtc(45, 0)).toBe(45);
  });

  it('signale un nom présent deux fois, sans compter les lignes désactivées', () => {
    expect(duplicateNames([item('Vidange'), item(' vidange '), item('Freins'), item('Freins', false)])).toEqual(['Vidange']);
  });
});
