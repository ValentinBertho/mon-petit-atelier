import { barHeights, npsGroup, share } from './growth-calc';

describe('growth-calc', () => {
  it('calcule une part sans diviser par zéro', () => {
    expect(share(1, 4)).toBe(25);
    expect(share(0, 0)).toBeNull();
  });

  it('met la plus haute barre à 100', () => {
    expect(barHeights([0, 2, 4])).toEqual([0, 50, 100]);
    expect(barHeights([0, 0])).toEqual([0, 0]);
  });

  it('classe les notes comme le NPS', () => {
    expect(npsGroup(6)).toBe('detractor');
    expect(npsGroup(8)).toBe('passive');
    expect(npsGroup(9)).toBe('promoter');
  });
});
