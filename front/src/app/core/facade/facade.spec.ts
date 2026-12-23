import { Facade, defaultFacade, facadeSvg, inkOn, readable, splitName } from './facade.mjs';
import { skyAt } from './sky';

describe('façade dessinée', () => {
  const garage = { name: 'Garage des Tilleuls', zipCode: '49000', addressLine1: '27 rue des Tilleuls', garageType: 'AUTO' };
  const facade: Facade = {
    building: 'TOWNHOUSE', sign: 'PAINTED', bays: 2, accent: '#C8401C', wall: '#EFE3CF', door: '#3E6E73', signText: null
  };
  const draw = (changes = {}) => {
    const svg = facadeSvg({ ...garage, facade, ...changes }, { width: 390, height: 460, open: true });
    return new DOMParser().parseFromString(svg, 'image/svg+xml').documentElement;
  };

  it('propose toujours la même façade au même garage, sans tenir compte des majuscules', () => {
    expect(defaultFacade({ ...garage, name: 'GARAGE  DES TILLEULS' })).toEqual(defaultFacade(garage));
    expect(defaultFacade({ ...garage, name: 'Garage du Port' })).not.toEqual(defaultFacade(garage));
    expect(defaultFacade({ ...garage, garageType: 'CYCLE' }).building).toBe('TOWNHOUSE');
  });

  it('dessine chaque bâtiment et chaque enseigne, pour chaque métier', () => {
    for (const building of ['TOWNHOUSE', 'BRICK_WORKSHOP', 'SHED'])
      for (const sign of ['PAINTED', 'DECO', 'NEON', 'MODERN'])
        for (const garageType of ['AUTO', 'MOTO', 'CYCLE', 'MULTI']) {
          const svg = facadeSvg({ ...garage, garageType, facade: { ...facade, building, sign } as Facade }, { width: 390, height: 460 });
          expect(svg).not.toMatch(/NaN|undefined/);
        }
  });

  it('peint le nom du garage sans sa forme juridique, ou le texte choisi', () => {
    expect(draw({ name: 'SARL Le Petit Garage' }).textContent).not.toContain('SARL');
    expect(draw({ facade: { ...facade, signText: 'Chez Paul' } }).textContent!.toLowerCase()).toContain('chez paul');
  });

  it('un nom écrit comme du code reste du texte', () => {
    const svg = draw({ name: '<img src=x onerror=alert(1)>"', addressLine1: '1 rue <script>' });
    expect(svg.querySelector('img, script, parsererror')).toBeNull();
  });

  it('dessine un garage qui n\'a que son nom', () => {
    expect(facadeSvg({ name: 'Garage' }, { width: 1200, height: 630 })).not.toMatch(/NaN|undefined|null/);
  });

  it('sépare le mot courant du nom propre', () => {
    expect(splitName('Garage des Tilleuls')).toEqual(['Garage des', 'Tilleuls']);
    expect(splitName('Rayon Vert')).toEqual(['', 'Rayon Vert']);
  });

  it('garde les boutons lisibles quelle que soit la couleur de l\'enseigne', () => {
    expect(inkOn('#1D4FA8')).toBe('#FFFFFF');
    expect(inkOn('#F2B632')).toBe('#15110D');
    expect(readable('#F2B632')).not.toBe('#F2B632');
  });
});

describe('ciel au-dessus de la façade', () => {
  it('suit l\'heure de Paris et la saison', () => {
    expect(skyAt(new Date('2026-12-23T16:30:00Z'))).toEqual({ night: true, garlands: true });
    expect(skyAt(new Date('2026-12-23T11:00:00Z')).night).toBeFalse();
    expect(skyAt(new Date('2026-07-10T18:30:00Z'))).toEqual({ night: false, garlands: false });
    expect(skyAt(new Date('2027-01-07T11:00:00Z')).garlands).toBeFalse();
  });
});
