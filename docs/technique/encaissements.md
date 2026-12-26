# Encaissements

## Ce que dit la loi

Un logiciel qui enregistre des règlements de clients particuliers doit garantir quatre choses :
inaltérabilité, sécurisation, conservation, archivage (article 286, I-3° bis du CGI). L'atelier doit
pouvoir le prouver par un certificat, ou par une **attestation individuelle de l'éditeur**, de nouveau
admise depuis la loi n° 2026-103 du 19/02/2026 (art. 125). Sans justificatif : 7 500 € d'amende pour l'atelier.

Pas concernés : un atelier en franchise en base de TVA, ou qui ne facture que des professionnels.

Sources : [doctrine BOI-TVA-DECLA-30-10-30](https://bofip.impots.gouv.fr/export/pdf/376826),
[actualité BOFiP](https://bofip.impots.gouv.fr/bofip/15035-PGP.html/ACTU-2026-00073),
[economie.gouv.fr](https://www.economie.gouv.fr/entreprises/gerer-son-entreprise-au-quotidien/gerer-sa-comptabilite-et-ses-demarches/ce-quil-faut-savoir-sur-la-certification-des-logiciels-de-caisse).

## Comment l'outil y répond

| Condition | Dans l'outil |
|---|---|
| Inaltérabilité | `cash_records` et `invoice_payments` n'acceptent que des ajouts : un déclencheur PostgreSQL refuse toute modification ou suppression. Une erreur se corrige par une ligne inverse, avec motif |
| Sécurisation | Chaque ligne porte une empreinte SHA-256 calculée sur son contenu et sur l'empreinte précédente. L'écran Encaissements recalcule tout et compare avec les factures et règlements en base |
| Conservation | 6 ans, ligne à ligne. La suppression d'un atelier réel garde son journal, purgé ensuite |
| Archivage | Zip téléchargeable (CSV et notice en français), dont l'empreinte est inscrite au journal. Rappel chaque année dans « À traiter » |

Les clôtures journalières, mensuelles et annuelles ne sont pas exigées d'un logiciel de facturation s'il
sait donner le chiffre d'affaires d'une période (§ 170) : c'est l'écran Encaissements, et
`totaux.csv` dans l'archive.

Le contenu scellé ne comprend aucun nom de client.

## Limites connues

- L'argent rendu à un client après un avoir n'est pas enregistré comme un règlement.
- Quelqu'un qui a tous les droits sur la base peut retirer le déclencheur et recalculer la chaîne.
  L'archive gardée par l'atelier est la preuve extérieure.
- Les opérations d'avant la version 0.107 sont reprises telles qu'elles étaient à l'ouverture du
  journal, et marquées « Reprise ».

## Version du module

`CashJournalService.MODULE_VERSION` vaut `1`. L'augmenter seulement si une règle d'enregistrement, le
contenu scellé ou le calcul des empreintes change. Une version majeure demande une **nouvelle attestation
pour chaque atelier** ; le reste de l'application peut évoluer sans.

## L'attestation : ce qu'il reste à faire

Le modèle officiel est la lettre BOI-LETTRE-000242 (version du 25/03/2026). L'éditeur remplit le premier volet,
l'atelier le second. Elle est nominative : une par atelier.

| À remplir | Valeur |
|---|---|
| Éditeur : nom, forme, adresse, SIREN, signataire | **À compléter après l'immatriculation**, puis reporter dans `front/src/app/core/legal/publisher.ts` (mentions légales, confidentialité, sous-traitance) |
| Logiciel | Mon Petit Atelier, module d'encaissement |
| Version | 1 |
| Date de mise sur le marché de cette version | 22/12/2026 (v0.107.0) |
| Atelier : nom, adresse, SIRET, date de début d'utilisation | Fiche de l'atelier |

### Générée par l'application

Paramètres > Encaissements > « Voir l'attestation » (`/settings/encaissements/attestation`,
`features/settings/cash-attestation/`) imprime le modèle prérempli sur une page A4 : volet 1 avec l'éditeur
(`core/legal/publisher.ts`), la version du module (renvoyée par l'API, `moduleVersion`) et sa date de mise sur
le marché (`core/legal/cash-module.ts`, `CASH_MODULE_RELEASES`), volet 2 avec la fiche de l'atelier et la date
d'ouverture de son journal (date d'acquisition et de début d'utilisation). L'atelier signe le volet 2.

- Le bouton reste caché tant que `canIssueCashAttestation()` est faux : nom, forme, SIREN, adresse,
  signataire, qualité et ville de `publisher.ts` doivent être remplis.
- `signatureImage` (facultatif) : signature scannée sous `assets/`. Vide, une place est laissée pour signer.
- Nouvelle version du module : ajouter sa date dans `CASH_MODULE_RELEASES`, sinon l'attestation n'est plus
  proposée (« vient de changer de version »).
- Texte construit sur la structure du modèle du 25/03/2026 : à comparer avec le PDF officiel avant la
  première remise.

À décider avant de signer : faire relire ce dossier par un expert-comptable ou un avocat fiscaliste. Une
fausse attestation est un délit (3 ans de prison et 45 000 €), et elle engage la personne qui signe.
