# Mon Petit Atelier - Fiche Fonctionnalités Détaillée

## 📋 Table des matières

1. [Gestion des rendez-vous](#1-gestion-des-rendez-vous)
2. [Gestion clients](#2-gestion-clients)
3. [Gestion des véhicules](#3-gestion-des-véhicules)
4. [Devis](#4-devis)
5. [Ordres de réparation](#5-ordres-de-réparation)
6. [Facturation](#6-facturation)
7. [Catalogue de services](#7-catalogue-de-services)
8. [Disponibilités et planning](#8-disponibilités-et-planning)
9. [Communication](#9-communication)
10. [Espace client](#10-espace-client)
11. [Multi-ateliers](#11-multi-ateliers)
12. [Tableau de bord et statistiques](#12-tableau-de-bord-et-statistiques)
13. [Administration](#13-administration)

---

## 1. Gestion des rendez-vous

### 1.1 Prise de rendez-vous en ligne (côté client)

#### Widget de réservation public

- **Accès sans compte** : Prise de rendez-vous sans création de compte obligatoire
- **Formulaire en 5 étapes** :
  1. **Informations client** : Prénom, nom, email, téléphone
  2. **Véhicule** : Immatriculation, marque, modèle, carburant, année
  3. **Service** : Sélection parmi le catalogue du garage
  4. **Créneau** : Choix du jour et de l'heure parmi les disponibilités
  5. **Confirmation** : Récapitulatif et validation

#### Calcul intelligent des créneaux

- **Durée adaptée** : Créneaux générés en fonction de la durée du service choisi
- **Disponibilités réelles** : Uniquement les horaires d'ouverture configurés
- **Jours fériés** : Exclusion automatique des jours de fermeture
- **Évitement des chevauchements** : Pas de double réservation possible
- **Vue calendaire** : Visualisation simple des jours disponibles

#### Confirmation instantanée

- **Email de confirmation** : Envoyé automatiquement au client
- **Récapitulatif détaillé** : Date, heure, service, coordonnées du garage
- **Instructions** : Message personnalisable par le garage

### 1.2 Gestion des rendez-vous (côté garage)

#### Visualisation

- **Vue calendrier** : Planning journalier/hebdomadaire
- **Vue liste** : Tous les rendez-vous avec filtres
- **Filtres avancés** :
  - Par statut (en attente, confirmé, en cours, terminé, annulé)
  - Par date (aujourd'hui, cette semaine, plage personnalisée)
  - Par mécanicien assigné
  - Par client ou véhicule

#### Détails d'un rendez-vous

- **Informations client** : Nom, contact, historique
- **Véhicule** : Immatriculation, caractéristiques, historique d'entretien
- **Service réservé** : Description, durée estimée, tarif
- **Notes** :
  - Notes du client (saisies lors de la réservation)
  - Notes internes du garage (non visibles par le client)

#### Workflow de statut

```
PENDING (En attente)
    ↓ [Confirmer]
CONFIRMED (Confirmé)
    ↓ [Démarrer]
IN_PROGRESS (En cours)
    ↓ [Terminer]
COMPLETED (Terminé)

Possibilité d'annuler à tout moment → CANCELLED
```

#### Actions disponibles

- **Confirmer** : Valider un rendez-vous en attente
- **Démarrer** : Marquer le début de l'intervention
- **Terminer** : Clôturer l'intervention
- **Annuler** : Avec raison optionnelle
- **Modifier** : Changer la date, l'heure ou le service
- **Créer un ordre de réparation** : Directement depuis le rendez-vous

#### Notifications automatiques

- **Au client** :
  - Confirmation de réservation
  - Rappel 24h avant
  - Changement de statut
  - Annulation
- **Au garage** :
  - Nouvelle réservation
  - Rendez-vous du jour
  - Rendez-vous en retard

---

## 2. Gestion clients

### 2.1 Base de données clients

#### Fiche client complète

**Informations personnelles** :

- Civilité, prénom, nom
- Email (unique)
- Téléphone fixe et mobile
- Date de naissance

**Adresse** :

- Rue, complément d'adresse
- Code postal, ville
- Pays

**Préférences** :

- Canal de communication préféré (email, SMS, téléphone)
- Langue
- Acceptation marketing

**Conformité RGPD** :

- Date de consentement
- Possibilité de retrait
- Export des données personnelles
- Droit à l'oubli

#### Historique client

- **Tous les rendez-vous** : Passés et à venir
- **Tous les véhicules** : Parc automobile complet
- **Ordres de réparation** : Interventions réalisées
- **Devis** : En cours et acceptés/refusés
- **Factures** : Avec statut de paiement
- **Notes internes** : Commentaires du garage (non visibles par le client)

### 2.2 Opérations sur les clients

#### Création de client

- **Formulaire complet** avec validation
- **Détection de doublons** : Alerte si email ou téléphone existe déjà
- **Association automatique** au garage
- **Possibilité de créer un compte** : Pour accès à l'espace client

#### Recherche et filtres

- **Recherche textuelle** : Par nom, prénom, email, téléphone
- **Filtres** :
  - Clients actifs/inactifs
  - Dernière visite (< 6 mois, > 1 an, etc.)
  - Garage d'appartenance (multi-ateliers)
  - Chiffre d'affaires généré
- **Tri** : Par nom, date de création, dernière visite

#### Import/Export

- **Import CSV** : Pour migration depuis autre logiciel
- **Export Excel** : Liste de clients avec critères
- **Export RGPD** : Données complètes d'un client

---

## 3. Gestion des véhicules

### 3.1 Fiche véhicule

#### Identification

- **Immatriculation** : Format français ou international
- **N° de série/Châssis** : Pour identification unique
- **VIN (Vehicle Identification Number)** : 17 caractères

#### Caractéristiques techniques

- **Marque** : Peugeot, Renault, BMW, etc.
- **Modèle** : 208, Clio, X5, etc.
- **Année de mise en circulation**
- **Type de carburant** :
  - Essence
  - Diesel
  - Électrique
  - Hybride
  - GPL
  - E85
- **Kilométrage actuel**

#### Suivi d'entretien

- **Date du prochain contrôle technique**
- **Date de la prochaine révision**
- **Alertes automatiques** : Notifications avant échéance

#### Propriétaire et garage

- **Lien au client** : Propriétaire du véhicule
- **Garage de rattachement** : Pour multi-ateliers
- **Historique** : Tous les rendez-vous et interventions

### 3.2 Opérations sur les véhicules

- **Ajout** : Depuis la fiche client ou de manière indépendante
- **Modification** : Mise à jour des informations et kilométrage
- **Recherche** : Par immatriculation, VIN, marque/modèle

---

## 4. Devis

### 4.1 Création de devis

#### En-tête

- **N° de devis** : Généré automatiquement
- **Date d'émission**
- **Client** : Sélection depuis la base
- **Véhicule** : Associé au client
- **Lien optionnel** : Rendez-vous

#### Corps du devis - Lignes de détail

**Ligne main-d'œuvre** :

- Description de l'intervention
- Nombre d'heures
- Taux horaire
- Montant HT

**Ligne pièce** :

- Désignation de la pièce
- Référence fournisseur
- Quantité
- Prix unitaire HT
- Montant HT

#### Totaux automatiques

- **Total HT** : Somme de toutes les lignes
- **TVA** : 20% (configurable par ligne si nécessaire)
- **Total TTC** : Montant final

#### Conditions

- **Validité du devis** : Durée (30 jours par défaut)
- **Conditions de paiement** : À la commande, à réception, etc.
- **Garanties** : Texte personnalisable
- **Mentions légales** : Ajoutées automatiquement

### 4.2 Gestion des devis

#### Statuts

- **DRAFT (Brouillon)** : En cours de rédaction
- **SENT (Envoyé)** : Transmis au client
- **ACCEPTED (Accepté)** : Validé par le client
- **REFUSED (Refusé)** : Décliné par le client
- **EXPIRED (Expiré)** : Date de validité dépassée

#### Actions

- **Envoyer par email** : PDF généré et envoyé au client
- **Télécharger PDF** : Export professionnel
- **Dupliquer** : Créer un nouveau devis sur base existante
- **Transformer en ordre de réparation** : Après acceptation
- **Transformer en facture** : Directement si aucune OR
- **Annuler** : Marquer comme non valide

#### Suivi

- **Liste des devis** : Avec filtres par statut et date
- **Alertes** : Devis en attente de réponse > 7 jours
- **Taux d'acceptation** : Statistiques globales

### 4.3 Validation client (Espace client)

- **Consultation en ligne** : PDF intégré
- **Acceptation en un clic** : Signature électronique simple
- **Refus avec commentaire** : Feedback au garage
- **Historique** : Tous les devis reçus

---

## 5. Ordres de réparation

### 5.1 Création d'ordre de réparation (OR)

#### Origine

- **Manuel** : Création directe
- **Depuis un rendez-vous** : Pré-remplissage automatique
- **Depuis un devis accepté** : Reprise des lignes

#### En-tête

- **N° d'ordre** : Unique et séquentiel
- **Date de création**
- **Client et véhicule**
- **Mécanicien assigné**
- **Date de début prévue**
- **Date de fin estimée**

#### Détail des travaux

**Lignes de main-d'œuvre** :

- Description de l'opération
- Temps estimé vs temps réel
- Taux horaire
- Montant

**Lignes de pièces** :

- Désignation et référence
- Fournisseur
- Quantité commandée vs utilisée
- Prix unitaire et total

#### Observations

- **Constat initial** : État du véhicule à l'arrivée
- **Travaux effectués** : Description détaillée
- **Recommandations** : Points d'attention pour le client
- **Photos** : Possibilité d'ajouter des images (à venir)

### 5.2 Workflow d'ordre de réparation

```
DRAFT (Brouillon)
    ↓
IN_PROGRESS (En cours)
    ↓
WAITING_PARTS (Attente pièces) [optionnel]
    ↓
COMPLETED (Terminé)
    ↓
INVOICED (Facturé)
```

#### Actions par statut

**DRAFT** :

- Modifier les lignes
- Assigner un mécanicien
- Passer en cours

**IN_PROGRESS** :

- Ajouter/modifier des lignes
- Noter le temps passé réel
- Mettre en attente pièces
- Marquer comme terminé

**WAITING_PARTS** :

- Enregistrer réception des pièces
- Reprendre les travaux

**COMPLETED** :

- Générer un devis récapitulatif
- Créer une facture
- Envoyer au client

**INVOICED** :

- Consultation uniquement
- Lien vers la facture

### 5.3 Suivi et reporting

- **Liste des OR** : Filtres par statut, date, mécanicien
- **OR en cours** : Dashboard temps réel
- **OR en retard** : Alertes si dépassement date estimée
- **Temps moyen** : Statistiques par type d'intervention
- **Export PDF** : Document professionnel avec logo garage

---

## 6. Facturation

### 6.1 Création de facture

#### Origine

- **Depuis un ordre de réparation** : Facturation après intervention
- **Depuis un devis accepté** : Facturation directe
- **Manuelle** : Pour prestations diverses

#### Structure

**En-tête** :

- **N° de facture** : Unique et conforme (séquence annuelle)
- **Date d'émission**
- **Date d'échéance** : +30 jours par défaut
- **Coordonnées garage** : Raison sociale, SIRET, adresse, TVA intracommunautaire
- **Coordonnées client** : Facturation et livraison si différente

**Corps** :

- Reprise des lignes OR ou devis
- Description, quantité, prix unitaire HT, TVA, montant TTC
- Totaux : HT par taux de TVA, montant TVA, TTC

**Pied** :

- Conditions de paiement
- Moyens de paiement acceptés
- Pénalités de retard
- Mentions légales obligatoires

### 6.2 Gestion des factures

#### Statuts

- **DRAFT (Brouillon)** : En préparation
- **ISSUED (Émise)** : Envoyée au client
- **PAID (Payée)** : Encaissée
- **OVERDUE (Impayée)** : Échéance dépassée
- **CANCELLED (Annulée)** : Avoir émis

#### Actions

- **Émettre** : Enregistrer et envoyer
- **Envoyer par email** : PDF joint
- **Marquer comme payée** : Enregistrer paiement
- **Créer un avoir** : En cas d'annulation partielle/totale
- **Relancer** : Email automatique de relance
- **Exporter en comptabilité** : Format compatible expert-comptable

#### Suivi financier

- **Chiffre d'affaires** : Par période, par garage
- **Impayés** : Liste et montant total
- **Taux de recouvrement** : Délai moyen de paiement
- **Export comptable** : CSV ou FEC (Fichier des Écritures Comptables)

---

## 7. Catalogue de services

### 7.1 Configuration du catalogue

#### Par garage

- **Nom du service** : "Vidange", "Révision complète", "Changement plaquettes"
- **Description** : Détail de la prestation
- **Durée estimée** : En minutes (ex: 60 min)
- **Prix indicatif** : Montant HT (affiché au client lors de la réservation)
- **Catégorie** : Entretien, Réparation, Carrosserie, Pneumatiques, etc.
- **Type de véhicule** : Auto, Moto, Les deux
- **Actif/Inactif** : Masquer sans supprimer

### 7.2 Utilisation

- **Réservation en ligne** : Client sélectionne parmi services actifs
- **Calcul de créneaux** : Durée utilisée pour générer les disponibilités
- **Pré-remplissage** : OR et devis créés automatiquement depuis un RDV
- **Statistiques** : Services les plus demandés

---

## 8. Disponibilités et planning

### 8.1 Disponibilités hebdomadaires

#### Configuration par jour de la semaine

Pour chaque jour (Lundi à Dimanche) :

- **Actif/Inactif** : Garage ouvert ou fermé
- **Heure d'ouverture** : Ex: 08h00
- **Heure de fermeture** : Ex: 18h00
- **Durée des créneaux** : Ex: 30 minutes
- **Pause déjeuner** : Ex: 12h00-14h00 (exclusion automatique)

#### Exemple de configuration

```
Lundi    : 08:00 - 12:00 et 14:00 - 18:00 (créneaux de 30 min)
Mardi    : 08:00 - 12:00 et 14:00 - 18:00
Mercredi : 08:00 - 12:00 (fermé l'après-midi)
Jeudi    : 08:00 - 12:00 et 14:00 - 18:00
Vendredi : 08:00 - 12:00 et 14:00 - 17:00
Samedi   : 09:00 - 12:00
Dimanche : Fermé
```

### 8.2 Jours de fermeture exceptionnelle

#### Gestion des fermetures

- **Date de fermeture** : Jour spécifique
- **Raison** : Congés, jour férié, formation, maintenance, etc.
- **Validation** : Impossible de réserver sur ces dates

#### Jours fériés

- **Import automatique** : Jours fériés français
- **Personnalisable** : Ajout/suppression manuel

#### Alertes

- **Rendez-vous existants** : Avertissement si fermeture créée avec RDV planifiés
- **Clients informés** : Notification automatique en cas de changement

---

## 9. Communication

### 9.1 Messagerie par rendez-vous

#### Interface

- **Fil de conversation** : Comme un chat
- **Participants** : Client et garage
- **Contexte** : Lié à un rendez-vous spécifique

#### Fonctionnalités

- **Envoi de messages** : Texte simple
- **Notifications** :
  - Email au destinataire si non connecté
  - Badge "non lu" sur l'interface
- **Historique** : Conservation de tous les échanges
- **Horodatage** : Date et heure de chaque message

#### Cas d'usage

- Questions avant le rendez-vous
- Demande de pièces complémentaires
- Information sur l'avancement
- Validation d'un diagnostic
- Récupération du véhicule

### 9.2 Notifications système

#### Types de notifications

**Pour les clients** :

- Confirmation de rendez-vous
- Rappel 24h avant
- Changement de statut (en cours, terminé)
- Devis prêt
- Facture disponible
- Nouveau message du garage

**Pour le garage** :

- Nouvelle réservation en ligne
- Nouveau message client
- Devis accepté/refusé
- Échéance de facture dépassée

#### Canaux

- **In-app** : Notification dans l'interface
- **Email** : Envoi automatique
- **SMS** : À activer (intégration Twilio/Vonage)

---

## 10. Espace client

### 10.1 Accès

#### Connexion

- **Email + mot de passe**
- **Récupération de mot de passe** : Par email
- **Création de compte** :
  - Depuis la réservation en ligne
  - Invitation par le garage

### 10.2 Dashboard client

#### Vue d'ensemble

- **Prochain rendez-vous** : Date, heure, garage, service
- **Rendez-vous passés** : Historique avec statut
- **Réparations en cours** : Suivi temps réel
- **Factures impayées** : Montant et échéance
- **Messages non lus** : Nombre de conversations actives

### 10.3 Mes véhicules

- **Liste de mes véhicules** : Immatriculation, marque, modèle
- **Fiche véhicule** :
  - Informations techniques
  - Historique d'interventions
  - Prochaines échéances (CT, révision)
- **Ajout de véhicule** : Formulaire simplifié

### 10.4 Mes rendez-vous

- **À venir** : Liste avec possibilité d'annulation
- **Passés** : Historique avec détails de l'intervention
- **Messagerie** : Accès direct aux conversations

### 10.5 Mes documents

#### Devis

- **Liste** : Tous les devis reçus avec statut
- **Consultation PDF** : En ligne ou téléchargement
- **Action** : Accepter ou refuser

#### Factures

- **Liste** : Toutes les factures avec statut de paiement
- **Téléchargement PDF** : Pour comptabilité personnelle
- **Paiement en ligne** : À venir (Stripe/PayPlug)

#### Ordres de réparation

- **Consultation** : Détail des travaux effectués
- **Validation** : Signature électronique de réception

### 10.6 Recherche de garage

- **Recherche géographique** : Par ville ou code postal
- **Filtres** :
  - Type de garage (Auto/Moto)
  - Services proposés
  - Distance
- **Fiche garage** : Services, horaires, coordonnées
- **Réservation directe** : Depuis la recherche

---

## 11. Multi-ateliers

### 11.1 Architecture

#### Organisation

- **Compte principal** : Un compte pour gérer plusieurs garages
- **Garages indépendants** : Chaque garage a sa propre configuration
- **Données partagées** : Clients peuvent être associés à plusieurs garages

#### Isolation des données

- **Séparation stricte** : Rendez-vous, OR, factures isolés par garage
- **Permissions** : Utilisateurs peuvent avoir accès à 1 ou plusieurs garages

### 11.2 Gestion centralisée

#### Dashboard consolidé

- **Vue multi-sites** : Statistiques agrégées
- **Comparaison** : Performance entre garages
- **Export global** : Données de tous les établissements

#### Administration

- **Création de garage** :
  - Informations (nom, SIRET, adresse)
  - Type (Auto/Moto)
  - Logo
  - Slug pour URL publique (ex: mon-garage-paris)
- **Configuration par garage** :
  - Catalogue de services
  - Disponibilités
  - Équipe
  - Paramètres spécifiques

### 11.3 Équipes

#### Utilisateurs multi-sites

- **Garage owner** : Accès à tous les garages
- **Mécanicien** : Affecté à un ou plusieurs garages
- **Admin système** : Gestion globale

#### Affectation

- **Par défaut** : Garage principal
- **Sélecteur de garage** : Switch entre établissements dans l'interface

---

## 12. Tableau de bord et statistiques

### 12.1 Dashboard garage

#### KPIs temps réel

- **Rendez-vous aujourd'hui** : Nombre et liste
- **Rendez-vous cette semaine** : Calendrier
- **Total clients** : Nombre de clients actifs
- **Total véhicules** : Parc automobile géré
- **Ordres de réparation en cours** : Nombre
- **Devis en attente** : À valider ou envoyer
- **Factures impayées** : Montant total

#### Graphiques

- **Évolution des rendez-vous** : Par semaine/mois
- **CA mensuel** : Factures payées
- **Taux d'occupation** : Créneaux réservés vs disponibles
- **Services populaires** : Top 10

### 12.2 Rapports

#### Financiers

- **Chiffre d'affaires** : Par période, par garage
- **Impayés** : Liste et relances
- **Devis en attente** : Taux de conversion

#### Opérationnels

- **Taux de remplissage** : Planning occupé
- **Temps moyen par service** : Optimisation
- **Clients récurrents** : Fidélisation
- **Nouveaux clients** : Acquisition

#### Export

- **Excel** : Tous les rapports
- **PDF** : Pour présentation
- **Comptabilité** : Format FEC

---

## 13. Administration

### 13.1 Gestion des utilisateurs

#### Rôles

- **ADMIN** : Accès total, gestion système
- **GARAGE_OWNER** : Gestion d'un ou plusieurs garages
- **MECHANIC** : Utilisation opérationnelle
- **CLIENT** : Espace client uniquement

#### Actions

- **Créer un utilisateur** : Email, nom, rôle
- **Modifier** : Informations et permissions
- **Désactiver** : Suppression logique sans perte de données
- **Réinitialiser mot de passe** : Pour support

### 13.2 Paramètres généraux

#### Garage

- **Informations légales** : SIRET, TVA intracommunautaire
- **Coordonnées** : Adresse, téléphone, email
- **Logo** : Upload d'image
- **Conditions générales** : Textes personnalisés

#### Notifications

- **Templates d'emails** : Personnalisation des messages automatiques
- **Configuration SMTP** : Serveur d'envoi
- **SMS** : Intégration API (Twilio, etc.)

#### Facturation

- **Numérotation** : Préfixe et format
- **Mentions légales** : Pied de facture
- **Moyens de paiement** : Espèces, CB, virement, chèque

#### Intégrations

- **API externe** : Clés d'accès
- **Comptabilité** : Export automatique
- **Calendrier** : Google Calendar sync (à venir)

---

## ✅ Résumé des fonctionnalités

| Module                   | Fonctionnalités clés               | Statut       |
| ------------------------ | ---------------------------------- | ------------ |
| **Rendez-vous**          | Prise en ligne, planning, workflow | ✅ Production |
| **Clients**              | Base de données, historique, RGPD  | ✅ Production |
| **Véhicules**            | Fiche complète, suivi entretien    | ✅ Production |
| **Devis**                | Création, PDF, validation client   | ✅ Production |
| **Ordres de réparation** | Workflow complet, PDF              | ✅ Production |
| **Facturation**          | Émission, paiement, relances       | ✅ Production |
| **Catalogue**            | Services personnalisables          | ✅ Production |
| **Disponibilités**       | Planning hebdomadaire, fermetures  | ✅ Production |
| **Communication**        | Messagerie, notifications          | ✅ Production |
| **Espace client**        | Portail self-service complet       | ✅ Production |
| **Multi-ateliers**       | Gestion centralisée                | ✅ Production |
| **Dashboard**            | Statistiques et KPIs               | ✅ Production |
| **Administration**       | Utilisateurs, paramètres           | ✅ Production |
| **Paiement en ligne**    | Stripe/PayPlug                     | 🔄 Roadmap   |
| **Stock pièces**         | Gestion d'inventaire               | 🔄 Roadmap   |

---

**Mon Petit Atelier** - Solution complète pour moderniser votre garage
