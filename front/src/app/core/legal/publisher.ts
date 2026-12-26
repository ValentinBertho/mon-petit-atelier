/**
 * Éditeur de Mon Petit Atelier, tel qu'imprimé dans les mentions légales, la politique de
 * confidentialité et l'accord de sous-traitance.
 *
 * Les champs vides ne s'affichent pas. À compléter une fois la société immatriculée : c'est le
 * seul endroit à changer (art. 6-III de la loi du 21 juin 2004 pour les mentions obligatoires).
 */
export interface Publisher {
  name: string;
  /** « SAS », « EURL », « Entrepreneur individuel »… */
  legalForm: string;
  /** Pour une société seulement, en euros. */
  shareCapital: string;
  siren: string;
  /** « RCS de Vannes », ou « RNE » pour un entrepreneur individuel. */
  registry: string;
  vatNumber: string;
  address: string;
  publicationDirector: string;
  email: string;
}

export const PUBLISHER: Publisher = {
  name: 'Valentin Bertho',
  legalForm: '',
  shareCapital: '',
  siren: '',
  registry: '',
  vatNumber: '',
  address: '',
  publicationDirector: 'Valentin Bertho',
  email: 'valentin.bertho@gmail.com',
};

/** SIREN lisible : « 123 456 789 ». */
export function formatSiren(siren: string): string {
  return siren.replace(/\s/g, '').replace(/(\d{3})(?=\d)/g, '$1 ');
}
