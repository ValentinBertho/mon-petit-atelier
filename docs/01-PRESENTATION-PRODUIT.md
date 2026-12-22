# Mon Petit Atelier - Présentation Produit

> État au 12 novembre 2026 — backend v0.79.0 · frontend v1.79.0 · bêta

## Vue d'ensemble

**Mon Petit Atelier** est une application en ligne de gestion pour ateliers indépendants : garages automobiles, ateliers moto et ateliers vélo.

Elle remplace l'agenda papier, le tableur de factures et les documents éparpillés par un outil unique, accessible depuis un ordinateur, une tablette ou un téléphone, sans rien à installer. Elle couvre tout le parcours d'une intervention, de la réservation en ligne à la facture acquittée, et donne au client final un espace pour suivre ses rendez-vous, ses devis et ses factures.

Production : <https://www.monpetitatelier.app>

## Problématiques résolues

### Pour les ateliers

- **Gestion manuelle chronophage** : agenda papier, téléphone qui sonne pour chaque rendez-vous, documents faits à la main
- **Clients perdus** : impossible de réserver en dehors des heures d'ouverture
- **Suivi administratif éclaté** : devis, ordres de réparation et factures dans des outils différents
- **Impayés et oublis** : pas de relance automatique, pas de rappel de contrôle technique ou de révision
- **Réforme de la facture électronique** (septembre 2027) : des factures à produire dans un format structuré

### Pour les clients de l'atelier

- **Réservation laborieuse** : obligation d'appeler pendant les heures ouvrées
- **Manque de transparence** : difficile de suivre l'avancement d'une réparation
- **Documents perdus** : devis et factures introuvables au retour

## Ce que fait l'application

### 🗓️ Rendez-vous

- Réservation en ligne 24 h/24 par lien ou QR code, confirmée par un code envoyé par e-mail
- Créneaux calculés selon les horaires, les fermetures, la durée de la prestation et le nombre de rendez-vous simultanés acceptés
- Agenda semaine avec glisser-déposer, vue liste, vue journée
- Rappels automatiques la veille et 2 h avant (e-mail, SMS en option)
- Suivi des clients non présentés, distinct des annulations

### 👥 Clients et véhicules

- Fiche client complète, recherche instantanée, notes internes
- Clients professionnels : raison sociale, SIREN et n° de TVA repris sur les factures
- Fiche véhicule avec timeline des OR, rendez-vous et factures, échéances CT et révision
- **Carnet de santé** : les points relevés aux inspections sont suivis d'une visite à l'autre jusqu'à leur résolution, avec l'historique de kilométrage
- PV de réception à l'entrée et à la sortie, avec checklist adaptée à l'auto, la moto ou le vélo

### 📋 Devis, ordres de réparation, factures

- Devis en PDF, envoyés par e-mail, acceptés en ligne avec signature électronique ; révision d'un devis refusé ou expiré
- Ordres de réparation avec rapport d'inspection photo (vert / orange / rouge), suivi des pièces attendues, clôture avec e-mail « Véhicule prêt »
- Factures conformes : numérotation continue, mentions légales, acomptes et règlements multiples, avoirs
- **Factur-X** : chaque facture émise est un PDF qui embarque ses données au format de la réforme 2027
- Export comptable FEC et relances d'impayés automatiques

### 📊 Pilotage

- **« À traiter aujourd'hui »** en tête du tableau de bord : pièce en retard, travaux à facturer, devis sans réponse, impayés, rendez-vous à confirmer
- Chiffre d'affaires, encaissements, impayés, récap caisse de fin de journée
- Journal d'activité de l'atelier, conservé 6 ans

### 🔐 Espace client

- Accès par lien magique, sans mot de passe
- Rendez-vous, suivi des réparations, devis à accepter, factures, rapports d'inspection, PV de réception
- Points à surveiller affichés sur chaque véhicule
- Préférences de communication, export et suppression des données (RGPD)

### 👷 Équipe

- Comptes mécaniciens : agenda, OR, inspections, sans accès aux montants ni aux paramètres
- Désactivation immédiate d'un compte au départ d'un salarié

## Architecture technique

- **Backend** : Java 21, Spring Boot 3.2, PostgreSQL, migrations Liquibase, API REST
- **Frontend** : Angular 21, application installable sur téléphone (PWA)
- **Documents** : PDF générés par OpenHtmlToPDF, PDF/A-3 Factur-X pour les factures émises
- **Déploiement** : front sur Vercel, API en conteneur Docker

Le détail est dans [03-SPECIFICATIONS-TECHNIQUES.md](./03-SPECIFICATIONS-TECHNIQUES.md) et dans le [README](https://github.com/ValentinBertho/mon-petit-atelier/blob/main/README.md).

## Modèle

### SaaS multi-ateliers

- Un seul déploiement pour tous les ateliers, mis à jour sans intervention
- Chaque atelier a ses propres données : ses fiches clients, sa numérotation, son journal. Aucun atelier ne voit les données d'un autre
- Vendu par briques activables : **Prise de RDV** (agenda, réservation en ligne) et **Commercial** (devis, OR, factures)

### Public cible

- Garages automobiles indépendants (1 à 5 personnes)
- Ateliers moto
- Ateliers vélo et VAE

## Avantages

- **Complet** : tout le parcours d'une intervention, de la réservation au règlement
- **Prêt pour 2027** : factures au format Factur-X, mentions de la réforme déjà en place
- **Transparent pour le client** : espace en ligne, points à surveiller, suivi des réparations
- **Simple** : prise en main en 30 minutes avec l'assistant de démarrage

## Conformité et sécurité

- **RGPD** : consentements par canal, désinscription des e-mails, export et effacement des données, registre des traitements
- **Facturation** : numérotation continue par atelier, médiateur de la consommation repris sur la facture, factures émises non modifiables (correction par avoir), FEC
- **Comptes** : mot de passe haché, verrouillage après 5 essais, sessions fermées au changement de mot de passe, double authentification des administrateurs
- **Données** : plaques, VIN, IBAN et BIC chiffrés en base ; sauvegarde chiffrée chaque nuit avec test de restauration mensuel
- **Traçabilité** : journal d'activité des actions métier conservé 6 ans

---

Pour en savoir plus :
- [Fiche fonctionnalités détaillée](./02-FICHE-FONCTIONNALITES.md)
- [Spécifications techniques](./03-SPECIFICATIONS-TECHNIQUES.md)
- [Présentation commerciale](./05-PRESENTATION-COMMERCIALE.md)
- [Guide d'onboarding](./06-GUIDE-ONBOARDING.md)
