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
  /** Représentant légal qui signe l'attestation de logiciel de caisse : « Prénom NOM ». */
  signatory: string;
  /** Sa qualité : « Président », « Gérant », « Entrepreneur individuel »… */
  signatoryTitle: string;
  /** Ville du « Fait à » de l'attestation. */
  signatureCity: string;
  /**
   * Signature scannée (image sous `assets/`), imprimée sur l'attestation. Vide : l'attestation
   * s'imprime avec une place pour signer à la main.
   */
  signatureImage: string;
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
  signatory: '',
  signatoryTitle: '',
  signatureCity: '',
  signatureImage: '',
};

/** SIREN lisible : « 123 456 789 ». */
export function formatSiren(siren: string): string {
  return siren.replace(/\s/g, '').replace(/(\d{3})(?=\d)/g, '$1 ');
}

/**
 * L'attestation de logiciel de caisse engage l'éditeur : elle n'est proposée aux ateliers que
 * lorsque la société et son signataire sont renseignés.
 */
export function canIssueCashAttestation(publisher: Publisher = PUBLISHER): boolean {
  return [publisher.name, publisher.legalForm, publisher.siren, publisher.address, publisher.signatory,
    publisher.signatoryTitle, publisher.signatureCity].every(field => field.trim() !== '');
}
