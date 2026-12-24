# Mon Petit Atelier - Fiche Fonctionnalités Détaillée

> État au 12 novembre 2026 — backend v0.79.0 · frontend v1.79.0. Ne figure ici que ce qui est
> disponible dans l'application. Les évolutions envisagées sont listées à la fin, à part.

## 📋 Table des matières

1. [Rendez-vous](#1-rendez-vous)
2. [Clients](#2-clients)
3. [Véhicules](#3-véhicules)
4. [Devis](#4-devis)
5. [Ordres de réparation](#5-ordres-de-réparation)
6. [Facturation](#6-facturation)
7. [Tableau de bord et pilotage](#7-tableau-de-bord-et-pilotage)
8. [Communications](#8-communications)
9. [Espace client](#9-espace-client)
10. [Paramètres](#10-paramètres)
11. [Équipe et droits](#11-équipe-et-droits)
12. [Administration de la plateforme](#12-administration-de-la-plateforme)
13. [Sécurité et conformité](#13-sécurité-et-conformité)
14. [Modules et organisation](#14-modules-et-organisation)

---

## 1. Rendez-vous

*Module « Prise de RDV » (`BOOKING`).*

### 1.1 Réservation en ligne (côté client)

- Page publique de l'atelier (`/garage/<slug>`) : prestations, horaires, contacts cliquables, bouton « Réserver » par prestation. En haut, la façade du garage dessinée à partir de son nom, son adresse et ses horaires, ou sa photo
- « Ma page » (`/ma-page`, gérant) : façade, logo, présentation, lien, QR code, affiche du comptoir et panneau de prix à imprimer
- Parcours : prestation → créneau → véhicule → coordonnées → **code reçu par e-mail** → confirmation
- Créneaux calculés selon les horaires (une ou deux plages par jour), les fermetures, la durée de la prestation et le nombre de RDV simultanés acceptés
- Réservation protégée contre les doubles réservations (transaction sérialisable, créneau réservé le temps du parcours)
- Sans compte : la fiche client et le véhicule sont créés dans l'atelier, avec un lien de bienvenue vers l'espace client
- Atelier désactivé ou sans module Agenda : la page renvoie vers le téléphone de l'atelier

### 1.2 Agenda (côté atelier)

- Vue semaine (grille horaire), vue jour, vue liste (par défaut sur mobile)
- Glisser-déposer pour déplacer un RDV (ordinateur, statuts « En attente » et « Confirmé »), par pas de 15 min
- RDV qui se recouvrent affichés côte à côte
- Création manuelle, pré-remplie depuis la fiche client ou véhicule
- Affectation à un mécanicien
- Statuts : `PENDING → CONFIRMED → IN_PROGRESS → COMPLETED`, `CANCELLED`, `NO_SHOW` (« Non présenté », possible une fois l'heure passée, sans message au client)
- Actions : confirmer, démarrer, clôturer, annuler (motif), créer un OR, faire un PV d'entrée
- Messagerie atelier ↔ client par rendez-vous
- Annulation par le client depuis son espace : refusée sous 24 h ou une fois le RDV en cours

### 1.3 Vue journée

- RDV du jour et OR actifs sur une page
- **Récap caisse** : règlements encaissés dans la journée par mode de paiement (réservé au gérant)

---

## 2. Clients

- Fiche : coordonnées, adresse, notes internes, consentements, désinscription des e-mails
- **Import** (gérant) : fichier Excel (.xlsx) ou CSV, 5 Mo et 5 000 lignes au plus. Colonnes reconnues d'après leur titre et modifiables, relecture avant d'enregistrer, clients connus jamais modifiés, aucun message envoyé, import annulable (les fiches déjà utilisées sont gardées)
- **Client professionnel** : raison sociale, SIREN (9 chiffres), n° de TVA intracommunautaire
- Onglets : véhicules, OR, devis, factures (factures masquées au mécanicien)
- Actions rapides : nouveau RDV, nouvel OR, pré-remplis
- Recherche paginée par nom, e-mail, téléphone
- **Une fiche par atelier** : la même personne chez deux ateliers a deux fiches, reliées à un même compte d'espace client. Notes, coordonnées et documents ne passent jamais d'un atelier à l'autre
- Même e-mail dans le même atelier : la fiche existante est reprise (pas de doublon)
- Archivage (masqué des listes, historique conservé)
- Effacement RGPD : données personnelles anonymisées, photos supprimées, devis / OR / factures conservés

---

## 3. Véhicules

- Types : auto, moto, vélo
- Fiche : immatriculation, marque, modèle, année, carburant, kilométrage, VIN, prochain CT, prochaine révision
- Liste paginée, recherche serveur (plaque, VIN, marque, modèle, client)
- Timeline : OR, RDV et factures dans l'ordre chronologique (sans factures ni montants pour le mécanicien)
- **Carnet de santé** :
  - points d'inspection orange / rouge suivis d'une inspection à l'autre (rapprochés par catégorie et libellé), avec la date depuis laquelle ils sont signalés, jusqu'à ce qu'une inspection les revoie verts ou que l'atelier clique « Traité » (note facultative)
  - historique de kilométrage (entrée / sortie des OR, PV de réception), relevé inférieur au précédent signalé, kilométrage annuel estimé à partir de trois mois de relevés
  - relance facultative du client 60 jours après l'inspection si des points restent ouverts et qu'il n'est pas revenu
- **PV de réception** à l'entrée et à la sortie : checklist adaptée au type de véhicule, mode « Tout OK » puis exceptions, photos, lié à l'OR et au RDV
- Plaque et VIN chiffrés en base

---

## 4. Devis

*Module « Commercial » (`COMMERCIAL`).*

- Création à la volée, depuis un RDV, un OR ou un rapport d'inspection
- Lignes main-d'œuvre et pièces, tarifs de l'atelier, modèles réutilisables, TVA par ligne
- PDF à l'en-tête de l'atelier, mentions légales (garantie de conformité, médiateur, rétractation), QR code
- Envoi par e-mail ; acceptation ou refus en ligne par le client avec **signature électronique** (date, IP, navigateur)
- Statuts : `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED`, `CANCELLED` ; modifiable seulement en brouillon ; seul un devis envoyé peut être accepté
- **Révision** d'un devis envoyé, refusé ou expiré : nouveau brouillon numéroté, l'ancien est annulé, liens « Remplace » / « Remplacé par »
- Duplication ; conversion en OR ou en facture (devis accepté)
- Relance automatique du client à J+2 sans réponse
- Numérotation `DEV-AAAAMMJJ-NNNN`, propre à chaque atelier

---

## 5. Ordres de réparation

- Création depuis un RDV, un devis accepté, l'accueil rapide (nom, téléphone, véhicule, demande, puis « Commencer » ou « Devis ») ou à la volée
- Lignes main-d'œuvre et pièces, modèles de prestations, duplication
- Statuts : `DRAFT → IN_PROGRESS → WAITING_PARTS → COMPLETED → INVOICED`, `CANCELLED`
- **Pièce attendue** : pièce, fournisseur, date prévue ; date dépassée en rouge ; date visible du client (pas la référence ni le fournisseur)
- **Rapport d'inspection** : mode flashcard plein écran, vert / orange / rouge / non applicable, photo par point, tarifs liés, devis généré depuis le rapport, PDF envoyé au client
- Clôture : kilométrage de sortie, prochaine révision, e-mail « Véhicule prêt » (et SMS si activé)
- PDF, aperçu intégré
- Numérotation `OR-AAAAMMJJ-NNNN`, propre à chaque atelier

---

## 6. Facturation

*Réservée au gérant.*

- Création depuis un OR terminé, un devis accepté ou à la volée ; brouillon modifiable, puis **émission** (numéro définitif `FA-AAAAMM-NNNN`, avoirs `AV-…`)
- Émission refusée sans SIRET ; médiateur de la consommation manquant signalé, sans bloquer
- Nature de l'opération (biens, services, les deux) ; échéance à J+30 par défaut
- Statuts : `DRAFT → ISSUED → PARTIALLY_PAID → PAID`, `OVERDUE`, `CANCELLED` ; facture émise non modifiable ni supprimable
- **Règlements** : plusieurs versements par facture, chacun avec montant, mode (espèces, CB, chèque, virement) et date d'encaissement ; « Marquer payée », acompte, solde ; échéancier sur la fiche ; un règlement saisi par erreur s'annule avec un motif, sans disparaître
- **Journal des encaissements** (Paramètres > Encaissements) : totaux d'une période, contrôle, archive annuelle. Voir [Encaissements](technique/encaissements.md)
- **Avoirs** total ou partiel, liés à la facture d'origine
- **Factur-X** : toute facture ou tout avoir émis est un PDF/A-3B qui embarque le XML EN 16931, construit sur les montants enregistrés
  - client professionnel : SIREN et n° de TVA
  - TVA sur les débits, franchise en base (mention art. 293 B)
  - un atelier qui facture la TVA sans n° de TVA garde un PDF simple
- **Relances d'impayés** automatiques à J+3, J+7, J+14, J+30 (paliers activables)
- **Export FEC** (journal des ventes et de banque, une écriture par règlement à sa date) et journal des ventes CSV
- Mentions légales : pénalités de retard, indemnité de 40 €, escompte, TVA intracommunautaire, IBAN / BIC, QR code

---

## 7. Tableau de bord et pilotage

- **« À traiter aujourd'hui »** (urgent d'abord, chaque ligne ouvre sa fiche) :
  - pièce en retard sur sa date prévue (urgent) ou attendue aujourd'hui
  - OR « Pièces attendues » sans date depuis 3 jours
  - travaux terminés non facturés (urgent à 3 jours)
  - devis envoyé qui expire sous 3 jours (urgent) ou sans réponse depuis 5 jours
  - facture échue impayée (urgent au-delà de 30 jours)
  - RDV à confirmer (urgent s'il a lieu sous 24 h)
- Indicateurs : RDV du jour, OR en cours, devis en attente, chiffre d'affaires, facturé, encaissé, impayés (montants masqués au mécanicien)
- Prochains RDV, actions rapides, lien de réservation
- Recherche globale (`Ctrl+K` / `Cmd+K`) : clients, véhicules (plaque normalisée), OR, devis, factures
- Journal d'activité de l'atelier (gérant) : devis, factures, règlements, OR, clients, véhicules, RGPD, annuaire ; filtre par catégorie ; conservé 6 ans

---

## 8. Communications

### 8.1 E-mails au client

| E-mail | Déclencheur |
|---|---|
| Code de réservation | Réservation en ligne |
| Confirmation de RDV | Création ou confirmation |
| Rappels | Veille et 2 h avant |
| Annulation | Annulation par l'atelier |
| Nouveau message | Message de l'atelier |
| Devis | Envoi ; relance à J+2 |
| Rapport d'inspection (PDF) | Envoi depuis l'OR |
| Véhicule prêt | Clôture de l'OR |
| Facture émise, facture payée | Émission, règlement |
| Relances d'impayé | J+3, J+7, J+14, J+30 |
| Rappel CT, rappel d'entretien | Avant l'échéance, selon le préavis de l'atelier |
| Points d'inspection à suivre | 60 jours après l'inspection (désactivé par défaut) |

- Rappels et relances avec lien de désinscription ; aucun envoi non contractuel vers un client désinscrit
- File d'envoi avec 3 tentatives ; un rappel par échéance (pas de doublon)
- E-mail de test pour chaque modèle

### 8.2 SMS (Twilio, facultatif)

Confirmation de RDV, rappel J-1, véhicule prêt, chacun avec son interrupteur.

### 8.3 Notifications de l'atelier

Dans l'application et en notification push : nouveau RDV, annulation par le client, devis accepté / refusé / expiré, facture payée, nouveau message, nouveau client.

---

## 9. Espace client

- Accès par lien magique (à usage unique) depuis les e-mails, sans mot de passe
- Quatre entrées : Accueil, Mes rendez-vous, Mes documents, Mon profil
- RDV (annulation jusqu'à 24 h avant), suivi des réparations avec date prévue d'une pièce attendue
- Devis à accepter ou refuser, factures et avoirs, rapports d'inspection, PV de réception, aperçu PDF
- Véhicules avec les **points à suivre** des rapports envoyés
- Messagerie avec l'atelier
- Réservation chez un autre atelier de l'annuaire (ateliers qui ont donné leur accord) : une fiche est créée dans ce nouvel atelier
- Préférences : canal préféré, 5 consentements, export JSON, retrait des consentements, suppression du compte

---

## 10. Paramètres

*Réservés au gérant.*

| Section | Contenu |
|---|---|
| Informations | Identité, adresse (position calculée, « Adresse localisée sur la carte »), type d'activité, mentions légales (SIRET, forme juridique, TVA, franchise, TVA sur les débits), **annuaire** (accord, décoché par défaut), médiateur, IBAN / BIC |
| Tarifs | Une seule liste de prix : forfaits, pièces, main d'œuvre. Prix saisi TTC ou HT, TVA, actif / inactif ; « Proposer en rendez-vous » avec durée et catégorie facultative. Le prix du rendez-vous arrive au devis, à l'OR et à la facture |
| Mécaniciens | Ajout (e-mail pour choisir le mot de passe), désactivation, suppression |
| Messages | Messages types pour la messagerie |
| Templates OR / Devis | Modèles de lignes réutilisables |
| Template contrôle | Points du rapport d'inspection |
| Horaires | Une ou deux plages par jour, durée de créneau, RDV simultanés |
| Fermetures | Dates de fermeture exceptionnelle |
| Automatisations | Rappels, relances d'impayés, entretien périodique, relance des points d'inspection, SMS, e-mails de test |
| RGPD | Registre des traitements (PDF) |
| Journal d'activité | Voir § 7 |

À la première connexion, un **assistant de démarrage** demande trois champs (nom, type d'atelier, SIRET facultatif) et prépare le reste : prestations courantes, taux horaire, horaires du lundi au vendredi. « Régler les détails d'abord » ouvre les écrans un par un.

---

## 11. Équipe et droits

| Rôle | Accès |
|---|---|
| Gérant (`GARAGE_OWNER`) | Tout son atelier |
| Mécanicien (`MECHANIC`) | Agenda, OR, inspections, PV, clients, véhicules. Ni factures, ni récap caisse, ni montants, ni paramètres |
| Client (`CLIENT`) | Son espace uniquement |
| Admin plateforme (`ADMIN`) | Supervision de tous les ateliers |

- Un mécanicien désactivé ne peut plus se connecter, ses sessions sont refusées
- Planning des mécaniciens et demandes en attente pour le gérant ; « Mon planning » pour le mécanicien

---

## 12. Administration de la plateforme

- Tableau de bord global, ateliers, utilisateurs, demandes d'ouverture d'atelier (validation), journal, communications
- Activation des modules par atelier
- « Voir en tant que » : session d'observation de 30 min sur un compte non admin, actions sortantes bloquées, journalisée
- Suppression forcée d'un atelier (confirmation par son nom exact)
- Double authentification obligatoire (application TOTP)

---

## 13. Sécurité et conformité

- Session dans un cookie httpOnly, renouvelée automatiquement (7 jours sans usage = reconnexion)
- Verrouillage 15 min après 5 mots de passe faux ; changement de mot de passe = autres sessions fermées
- Chiffrement en base : plaque, VIN, IBAN, BIC
- Limitation de débit sur la connexion, les envois de fichiers, la réservation et les routes publiques
- Envois de fichiers : images seulement, 5 Mo
- Journal d'audit : actions métier 6 ans, connexions 1 an ; pas de donnée personnelle dans le journal
- RGPD : consentements datés avec preuve, registre, export, effacement, purge de rétention
- Sauvegarde chiffrée chaque nuit, test de restauration mensuel

---

## 14. Modules et organisation

| Module | Contenu |
|---|---|
| Socle (toujours actif) | Tableau de bord, clients, véhicules, paramètres, notifications, RGPD, espace client |
| Prise de RDV (`BOOKING`) | Agenda, réservation en ligne, vue journée, rappels, page publique |
| Commercial (`COMMERCIAL`) | Devis, OR, factures, avoirs, catalogue, modèles, inspection, FEC |

Chaque atelier est indépendant : ses données, sa numérotation, ses réglages.

---

## Évolutions envisagées (non disponibles)

- Page publique d'annuaire par ville ou rayon et par catégorie de prestation, quand une zone comptera assez d'ateliers listés
- Transmission des factures par une plateforme agréée (réforme 2027)
- Rappel automatique et message client à la date prévue d'une pièce attendue
- Paiement en ligne, gestion de stock
