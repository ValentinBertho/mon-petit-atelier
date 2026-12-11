/** Petits calculs d'affichage de la page « Croissance », isolés pour être testés. */

/** Part en pour cent arrondie, ou null si le dénominateur est nul. */
export function share(part: number, whole: number): number | null {
  if (!whole) return null;
  return Math.round((100 * part) / whole);
}

/** Hauteur relative (0 à 100) de chaque barre de la répartition des notes. */
export function barHeights(distribution: number[]): number[] {
  const max = Math.max(0, ...distribution);
  return distribution.map(n => (max === 0 ? 0 : Math.round((100 * n) / max)));
}

/** Couleur d'une note NPS : détracteur (0-6), passif (7-8), promoteur (9-10). */
export function npsGroup(score: number): 'detractor' | 'passive' | 'promoter' {
  if (score >= 9) return 'promoter';
  if (score >= 7) return 'passive';
  return 'detractor';
}
