/**
 * Module d'encaissement tel que décrit dans l'attestation de l'éditeur (BOI-LETTRE-000242).
 * Le détail des règles est dans `docs/technique/encaissements.md`.
 */
export const CASH_MODULE = {
  software: 'Mon Petit Atelier, logiciel de gestion d\'atelier en ligne',
  covered: [
    'Émission des factures et des avoirs, numérotés sans rupture',
    'Enregistrement des règlements des clients, avec leur mode et leur date',
    'Annulation d\'un règlement par une écriture inverse motivée',
    'Journal des encaissements scellé, contrôle de sa chaîne d\'empreintes et archives périodiques',
  ],
  notCovered: [
    'Remboursement d\'un client après un avoir',
    'Prise de rendez-vous, devis, ordres de réparation et autres fonctions de gestion sans règlement',
  ],
};

/**
 * Date de mise sur le marché de chaque version du module (`CashJournalService.MODULE_VERSION`).
 * Une nouvelle version doit être ajoutée ici : sans date connue, aucune attestation n'est proposée.
 */
export const CASH_MODULE_RELEASES: Record<string, string> = {
  '1': '2026-12-22',
};
