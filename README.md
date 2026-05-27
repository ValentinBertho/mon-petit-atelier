# Mon Petit Atelier

> Plateforme SaaS de gestion complète pour ateliers indépendants (auto, moto, cycle) — v0.36.0

Rendez-vous en ligne, ordres de réparation, rapports d'inspection, devis, factures PDF, portail client self-service, export comptable FEC et tableau de bord en temps réel.

---

## Sommaire

- [Présentation](#présentation)
- [Fonctionnalités](#fonctionnalités)
- [Stack technique](#stack-technique)
- [Architecture](#architecture)
- [Démarrage rapide](#démarrage-rapide)
- [Variables d'environnement](#variables-denvironnement)
- [Structure du projet](#structure-du-projet)
- [Système de modules (briques SaaS)](#système-de-modules-briques-saas)
- [API](#api)
- [Rôles et permissions](#rôles-et-permissions)
- [Conformité légale et RGPD](#conformité-légale-et-rgpd)
- [Documentation](#documentation)

---

## Présentation

**Mon Petit Atelier** est une application web SaaS destinée aux gérants d'ateliers indépendants : garages automobiles, ateliers moto et ateliers vélo/cycle. Elle centralise toutes les opérations du quotidien : prise de rendez-vous en ligne, suivi des véhicules et de leur historique, rapport d'inspection technique, création de devis et factures PDF conformes, gestion des ordres de réparation, PV de réception véhicule, export comptable FEC, et communication client automatisée par e-mail et notifications push.

L'application est commercialisée par **briques fonctionnelles** activables indépendamment :
- **Module Prise de RDV** : agenda, rendez-vous en ligne, vue journée, rappels automatiques
- **Module Commercial** : devis, ordres de réparation, factures, avoirs, catalogue pièces, templates

Les clients disposent de leur propre portail sécurisé (accès par lien magique, sans mot de passe) pour consulter leurs rendez-vous, signer électroniquement leurs devis, accéder à leurs factures et visualiser leurs rapports d'inspection.

---

## Fonctionnalités

### Gestion de l'atelier
- Multi-atelier : un compte admin peut gérer plusieurs établissements
- Types d'atelier : automobile, moto, cycle (vélo/VAE), multi-activité
- Système de modules SaaS : activation/désactivation des briques par atelier depuis l'admin
- Catalogue de services personnalisable avec tarifs
- Jours de fermeture exceptionnels et plages de disponibilités configurables
- Logo atelier uploadé (stockage local ou S3-compatible) affiché dans tous les PDF
- Page vitrine publique : contacts cliquables, horaires, bouton "Réserver" par prestation, QR code
- Vue journée de l'atelier : synthèse des RDV du jour et des OR actifs

### Clients et véhicules
- Fiche client complète avec consentement RGPD granulaire (5 types), opt-out email, archivage per-atelier
- Déduplication automatique à la création (par e-mail ou plaque d'immatriculation)
- Archivage soft-delete par atelier (les autres ateliers du client ne sont pas affectés)
- Suppression/anonymisation RGPD : données personnelles effacées, documents comptables conservés
- Historique véhicule unifié : timeline chronologique OR + RDV + factures
- PV de réception véhicule : checklist standardisée (extérieur, vitrages, pneumatiques, intérieur, équipements) avec photos et notation par item
- Chiffrement au repos AES-256-GCM : VIN, plaques d'immatriculation, IBAN, BIC
- Portail client : connexion par lien magique, mise à jour du profil, historique complet
- Suppression de véhicule par le client depuis son portail

### Rendez-vous (module BOOKING)
- Réservation en ligne 24h/24 via lien public ou QR code, sans création de compte
- Vue semaine avec grille horaire 8h-19h et positionnement visuel des RDV
- Disponibilités temps réel calculées dynamiquement
- Rappels automatiques par e-mail (J-1, H-2) et SMS (optionnel)
- Messagerie intégrée atelier ↔ client avec bulles de conversation
- Confirmation, annulation, et suivi de statut en temps réel
- Drag-drop pour replanifier (vue semaine desktop)

### Devis (module COMMERCIAL)
- Création depuis un OR, un RDV ou à la volée
- PDF professionnel avec logo atelier, QR code portail client et mentions légales conformes
- Signature électronique légale (IP, user-agent, horodatage) capturée à l'acceptation
- Statuts : `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED`
- Verrouillage automatique après envoi
- Duplication d'un devis en un clic
- Génération de devis directement depuis un rapport d'inspection
- Mentions légales : garantie de conformité (L217-3), médiateur consommation (L612-1), droit de rétractation (L221-28)

### Facturation (module COMMERCIAL)
- Conversion devis ou OR → facture en un clic
- Statuts : `DRAFT → ISSUED → PAID / PARTIALLY_PAID / OVERDUE / CANCELLED`
- Enregistrement d'un acompte avec calcul du solde restant
- Avoirs (avoir total, partiel ou libre) avec liaison à la facture d'origine
- PDF professionnel avec QR code de paiement et mentions légales conformes
- **Export FEC comptable** (Fichier des Écritures Comptables) conforme DGFiP : journal des ventes + journal de banque, format pipe-delimited, montants en notation française
- Export CSV du journal des ventes
- Suivi des impayés : indicateur visuel J+X sur les factures en retard
- Relances automatiques échelonnées : J+3, J+7, J+14, J+30 (configurables)
- Tableau de bord financier : CA du mois, en attente, déjà encaissé
- Mentions légales : pénalités de retard, indemnité 40€ recouvrement, escompte (L441-10), TVA intracommunautaire

### Ordres de réparation (module COMMERCIAL)
- Création depuis un RDV ou à la volée
- Suivi des pièces (catalogue), de la main-d'œuvre et des totaux HT/TTC
- Application de templates de prestations pré-configurés
- Duplication d'OR en un clic
- Statuts : `OPEN → IN_PROGRESS → WAITING_PARTS → COMPLETED / CANCELLED`
- Annulation douce (soft-cancel)
- PV de réception véhicule lié
- Aperçu PDF inline (overlay iframe) sans téléchargement
- Mentions légales : garantie 2 ans (L217-3), restitution des pièces (L224-70), médiateur consommation

### Rapport d'inspection
- Mode flashcard item par item (plein écran, validation GREEN / ORANGE / RED / NA)
- Photos par item uploadées depuis l'appareil (stockage S3 ou local)
- Rapport PDF professionnel généré et envoyé automatiquement au client par e-mail
- Liaison directe à un ou plusieurs articles du catalogue de pièces
- Génération de devis en un clic depuis le rapport d'inspection
- Consultation du rapport dans le portail client (PDF + liste des items)

### Recherche globale (Cmd+K)
- Palette de commande accessible via `Cmd+K` (Mac) / `Ctrl+K` (Windows/Linux)
- Recherche unifiée : clients, véhicules (par plaque normalisée), OR, devis, factures
- Navigation directe vers la fiche correspondante
- Recherche par plaque normalisée (strip non-alphanumérique, insensible à la casse et aux tirets)

### Notifications et communications
- **E-mails clients** : confirmation RDV, rappel, annulation, envoi de devis, véhicule prêt, facture émise, facture payée, devis accepté/refusé, nouveau message, rapport d'inspection, relance entretien périodique, relances impayés échelonnées
- **Push notifications atelier** (WebPush VAPID) : nouveau RDV, devis refusé, facture payée, nouveau message, devis expiré, nouveau client
- File d'attente des e-mails avec retry automatique (jusqu'à 3 tentatives, toutes les 60 s)
- Opt-out email RGPD par lien de désinscription
- Journal des 50 derniers e-mails envoyés dans les paramètres
- Envoi de test pour chaque template e-mail

### Paramètres et automatisations
- Activation/désactivation des e-mails automatiques par type
- Délai de rappel RDV configurable
- Toggle relance entretien périodique + seuil de jours
- Relances impayés : toggles J+3, J+7, J+14, J+30
- Gestion des templates d'OR réutilisables
- Journal des notifications avec statut, tentatives et sujet

### Portail client
- Accès sans mot de passe par lien magique (token à usage unique)
- Stat-cards cliquables vers chaque section (RDV, OR, devis, factures)
- Aperçu PDF inline pour factures, devis et OR
- Consultation du rapport d'inspection avec items colorés et PDF téléchargeable
- Signature électronique des devis
- Mise à jour du profil, gestion des véhicules, préférences RGPD granulaires
- Export JSON des données personnelles (Article 20 RGPD)

### Pages publiques
- Landing page marketing complète (hero, fonctionnalités, FAQ, support)
- Page CGU (`/cgu`) et politique de confidentialité
- Formulaire d'inscription professionnel avec validation (`/inscription`)
- Bouton FAB "Support" flottant dans l'application

### Administration
- Gestion des utilisateurs et des ateliers (CRUD)
- Gestion des modules SaaS par atelier (toggles BOOKING / COMMERCIAL)
- Workflow d'approbation des demandes de création d'atelier
- Statistiques plateforme globales (ateliers, utilisateurs, OR, devis, factures, RDV)
- Journal des communications email (par atelier, stats mensuelles sur 6 mois)
- Réinitialisation de la base (environnement de démonstration, protégée par mot de passe)

### Sécurité
- Authentification JWT HS512 (access 1h + refresh 7j avec rotation)
- Token blacklist serveur-side (table `token_blacklist`, nettoyage horaire)
- Cookie httpOnly pour le JWT (dual header+cookie)
- Rate limiting par IP : auth (5/min), upload (10/min), réservation (10/min), public (30/min)
- Chiffrement AES-256-GCM au repos (VIN, plaques, IBAN, BIC)
- Headers de sécurité HTTP (CSP, HSTS, X-Frame-Options, Referrer-Policy, Permissions-Policy)
- Validation VAPID/FIELD_ENCRYPTION_KEY au démarrage en profil prod
- Race condition protection : `@Transactional(isolation = SERIALIZABLE)` sur création RDV, `@Lock(PESSIMISTIC_WRITE)` sur séquences devis/factures/OR
- Sentry : monitoring erreurs backend et frontend
- Spring Actuator : endpoints health, metrics, loggers (sécurisés)
- Uploads : images uniquement, 5 Mo max

---

## Stack technique

| Couche | Technologie | Version |
|--------|-------------|---------|
| Backend | Spring Boot | 3.2.2 |
| Langage backend | Java | 21 |
| Frontend | Angular (standalone components) | 17.3 |
| Langage frontend | TypeScript | 5.4 |
| Base de données | PostgreSQL | 14+ |
| Migrations DB | Liquibase (YAML) | — |
| Authentification | JWT HS512 + Magic Links | — |
| Mapping objet | MapStruct + Lombok | — |
| PDF | OpenHtmlToPDF (Thymeleaf templates) | 1.0.10 |
| QR Code | ZXing | 3.5.3 |
| E-mail | Resend (via Spring Mail SMTP) | — |
| SMS | Twilio | 10.1.0 |
| Push notifications | WebPush VAPID (`nl.martijndwars:web-push`) | 5.1.1 |
| Stockage fichiers | Local filesystem ou S3-compatible | — |
| Documentation API | Springdoc OpenAPI / Swagger | 2.3.0 |
| Monitoring erreurs | Sentry (backend + frontend) | 8.x |
| Déploiement frontend | Vercel | — |
| Déploiement backend | Docker / Docker Compose | — |

---

## Architecture

```
mon-petit-atelier/
├── back/
│   └── src/main/java/com/monpetitatelier/
│       ├── config/         # Configuration Spring (Security, CORS, intercepteurs modules)
│       ├── controller/     # ~25 contrôleurs REST
│       ├── service/        # Logique métier (~28 services)
│       ├── entity/         # Entités JPA (25+ tables, héritent de BaseEntity)
│       ├── repository/     # Spring Data JPA repositories
│       ├── dto/            # Request / Response DTOs (séparés)
│       ├── security/       # JWT, filtres, UserDetails, @RequiresModule, GarageAccessValidator
│       ├── scheduler/      # Tâches planifiées (rappels, file d'e-mails, expirations, RGPD)
│       └── exception/      # GlobalExceptionHandler, exceptions métier
│
│   └── src/main/resources/
│       ├── db/changelog/changes/   # Migrations Liquibase (001 → 049)
│       └── templates/pdf/          # Templates HTML Thymeleaf pour génération PDF
│
├── front/
│   └── src/app/
│       ├── core/           # Services Angular, modèles, guards, intercepteurs
│       ├── features/       # Modules fonctionnels (14 dossiers)
│       └── shared/         # Composants UI réutilisables
│
└── docs/                   # Documentation projet
```

### Modules Angular (features/)

| Module | Description |
|--------|-------------|
| `auth` | Connexion, inscription, reset mot de passe |
| `dashboard` | Tableau de bord adaptatif + vue journée |
| `clients` | Gestion des clients, archivage, RGPD |
| `vehicles` | Gestion des véhicules, historique unifié, PV de réception |
| `appointments` | Rendez-vous, messagerie, agenda semaine/jour/liste |
| `quotes` | Devis, signature électronique, PDF |
| `invoices` | Factures, acomptes, export FEC/CSV, suivi impayés |
| `repair-orders` | OR, rapport d'inspection, templates |
| `client-portal` | Espace client self-service complet |
| `settings` | Paramètres atelier, automatisations, journal |
| `admin` | Interface d'administration plateforme + gestion modules |
| `notifications` | Centre de notifications push |
| `mechanic` | Vue dédiée mécanicien |
| `owner` | Vue dédiée propriétaire |

### Composants partagés (shared/components/)

`toast` · `searchable-select` · `modal` · `spinner` · `badge` · `card` · `stat-card` · `empty-state` · `internal-notes` · `command-palette` · `confirm-dialog` · `skeleton-list` · `skeleton-card` · `pwa-install-banner` · `cookie-banner`

---

## Démarrage rapide

### Prérequis

- Java 21+
- Node.js 18+ / npm 9+
- PostgreSQL 14+
- (Optionnel) Docker & Docker Compose

### Avec Docker Compose

```bash
git clone <url-du-repo>
cd mon-petit-atelier
cp .env.example .env        # renseigner les variables (voir ci-dessous)
docker-compose up -d
```

Frontend : `http://localhost:4200` — API : `http://localhost:8080/api`

### Sans Docker

**Backend :**
```bash
cd back
./mvnw spring-boot:run
```

**Frontend :**
```bash
cd front
npm install
ng serve
```

---

## Variables d'environnement

### Base de données

| Variable | Description | Défaut |
|----------|-------------|--------|
| `SPRING_DATASOURCE_URL` | URL JDBC PostgreSQL | `jdbc:postgresql://localhost:5432/monpetitatelier` |
| `SPRING_DATASOURCE_USERNAME` | Utilisateur BDD | `postgres` |
| `SPRING_DATASOURCE_PASSWORD` | Mot de passe BDD | — |

### Sécurité

| Variable | Description | Défaut |
|----------|-------------|--------|
| `JWT_SECRET` | Clé secrète JWT HS512 (min 64 caractères, validé au démarrage en prod) | `default-dev-secret…` |
| `FIELD_ENCRYPTION_KEY` | Clé AES-256 (64 hex) pour chiffrement VIN/plaques/IBAN | — |
| `CORS_ORIGINS` | Origines CORS autorisées | `http://localhost:4200` |
| `FRONTEND_URL` | URL publique du frontend | `http://localhost:4200` |

### E-mail (Resend)

| Variable | Description | Défaut |
|----------|-------------|--------|
| `MAIL_ENABLED` | Activer l'envoi d'e-mails | `false` |
| `RESEND_API_KEY` | Clé API Resend | — |
| `MAIL_FROM` | Adresse expéditrice | `noreply@monpetitatelier.com` |

### Push notifications (WebPush VAPID)

| Variable | Description |
|----------|-------------|
| `VAPID_PUBLIC_KEY` | Clé publique VAPID |
| `VAPID_PRIVATE_KEY` | Clé privée VAPID |

### Stockage fichiers

| Variable | Description | Défaut |
|----------|-------------|--------|
| `STORAGE_TYPE` | `local` ou `s3` | `local` |
| `UPLOAD_DIR` | Dossier local (si `local`) | `uploads` |
| `S3_ENDPOINT` | URL endpoint S3 (AWS, Cloudflare R2, MinIO) | — |
| `S3_BUCKET` | Nom du bucket | — |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` | Credentials S3 | — |

### SMS (Twilio, optionnel)

| Variable | Description |
|----------|-------------|
| `SMS_ENABLED` | Activer les SMS (`false` par défaut) |
| `TWILIO_ACCOUNT_SID` / `TWILIO_AUTH_TOKEN` / `TWILIO_FROM_NUMBER` | Credentials Twilio |

### Monitoring (Sentry, optionnel)

| Variable | Description |
|----------|-------------|
| `SENTRY_DSN` | DSN Sentry backend (frontend : `environment.sentryDsn`) |

---

## Système de modules (briques SaaS)

L'application est vendue par briques activables indépendamment par atelier :

| Module | Slug | Fonctionnalités |
|--------|------|-----------------|
| **Prise de RDV** | `BOOKING` | Agenda, RDV en ligne, vue journée/semaine, rappels, page vitrine |
| **Commercial** | `COMMERCIAL` | Devis, OR, factures, avoirs, catalogue pièces, templates OR, rapport d'inspection, export FEC |

**Socle commun** (toujours actif) : Dashboard, Clients, Véhicules, Paramètres, Notifications, RGPD, Portail client.

### Architecture technique
- Table `garage_modules` avec activation par atelier
- Annotation `@RequiresModule` + `ModuleAccessInterceptor` côté backend (HTTP 403 si désactivé)
- `ModuleService` côté frontend : sidebar, dashboard, paramètres s'adaptent dynamiquement
- Gestion admin : toggles visuels par atelier dans le panneau d'administration

---

## Structure du projet

### Backend — principaux contrôleurs

| Contrôleur | Préfixe route | Module requis |
|------------|---------------|---------------|
| `AuthController` | `/auth` | — |
| `PublicController` | `/public` | — |
| `ClientController` | `/garages/{id}/clients` | — |
| `VehicleController` | `/garages/{id}/vehicles` | — |
| `AppointmentController` | `/garages/{id}/appointments` | BOOKING |
| `QuoteController` | `/garages/{id}/quotes` | COMMERCIAL |
| `InvoiceController` | `/garages/{id}/invoices` | COMMERCIAL |
| `RepairOrderController` | `/garages/{id}/repair-orders` | COMMERCIAL |
| `InspectionReportController` | `/garages/{id}/repair-orders/{id}/inspection` | COMMERCIAL |
| `RepairOrderTemplateController` | `/garages/{id}/repair-order-templates` | COMMERCIAL |
| `WorkshopCatalogController` | `/garages/{id}/catalog-items` | COMMERCIAL |
| `VehicleReceptionController` | `/garages/{id}/vehicle-receptions` | — |
| `DashboardController` | `/garages/{id}/dashboard` | — |
| `GarageController` | `/garages` | — |
| `ClientPortalController` | `/client-portal` | — |
| `AdminController` | `/admin` | — (ADMIN only) |

### Statuts métier

| Entité | Cycle de vie |
|--------|-------------|
| `Appointment` | `PENDING → CONFIRMED → IN_PROGRESS → COMPLETED / CANCELLED` |
| `Quote` | `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED` |
| `Invoice` | `DRAFT → ISSUED → PAID / PARTIALLY_PAID / OVERDUE / CANCELLED` |
| `RepairOrder` | `OPEN → IN_PROGRESS → WAITING_PARTS → COMPLETED / CANCELLED` |

### Migrations Liquibase

49 migrations numérotées dans `back/src/main/resources/db/changelog/changes/` (001 → 049). Chaque changement de schéma fait l'objet d'un fichier YAML distinct, référencé dans `db.changelog-master.yaml`.

---

## API

**Authentification :** `Authorization: Bearer <jwt>` sur toutes les routes sauf `/public/**` et `/auth/**`.

**Codes de retour notables :**

| Code | Cas |
|------|-----|
| `200` | Lecture ou mise à jour |
| `201` | Création |
| `204` | Suppression |
| `400` | Validation échouée |
| `403` | Accès refusé (rôle insuffisant, module désactivé, ou ressource d'un autre atelier) |
| `404` | Ressource introuvable |
| `409` | Conflit (contrainte d'intégrité, modification concurrente) |
| `429` | Rate limit dépassé |

**Documentation Swagger :** `http://localhost:8080/api/swagger-ui.html`

---

## Rôles et permissions

| Rôle | Description |
|------|-------------|
| `ADMIN` | Supervision plateforme, gestion ateliers/modules, statistiques globales |
| `GARAGE_OWNER` | Gestion complète de son atelier : clients, véhicules, OR, devis, factures, paramètres |
| `MECHANIC` | Accès aux rendez-vous et ordres de réparation de son atelier |
| `CLIENT` | Portail self-service uniquement (via magic link, sans mot de passe) |

---

## Conformité légale et RGPD

### Conformité facturation française
| Obligation | Implémentation |
|------------|----------------|
| Export FEC (art. L47 A-I LPF) | `GET /garages/{id}/exports/fec` — fichier pipe-delimited conforme DGFiP |
| Mentions légales factures | Pénalités de retard, indemnité recouvrement 40€, escompte (L441-10), TVA intracommunautaire |
| Mentions légales devis | Garantie conformité (L217-3), médiateur (L612-1), rétractation (L221-28) |
| Mentions légales OR | Garantie 2 ans, restitution pièces (L224-70), médiateur consommation |
| Numérotation séquentielle | Séquences atomiques per-garage (PostgreSQL `INSERT ON CONFLICT`) |
| Conservation des factures | `@PreRemove` empêche la suppression physique (L123-22 Code de commerce) |

### RGPD
| Fonctionnalité | Implémentation |
|----------------|----------------|
| Consentement granulaire | 5 types : emails transactionnels, marketing, push, SMS, analytics + date/IP/user-agent |
| Registre des consentements | Table `consent_history` + PDF téléchargeable |
| Droit à l'oubli (Art. 17) | `GdprService.anonymizeClient()` : anonymisation complète, suppression fichiers |
| Portabilité (Art. 20) | Export JSON des données personnelles depuis le portail client |
| Retrait consentement (Art. 7) | Reset global des consentements depuis le portail |
| Opt-out e-mail | Lien de désinscription dans chaque email |
| Rétention automatique | Scheduler quotidien 01h30 : purge des données expirées |
| Conservation comptable | Devis, factures et OR conservés avec client anonymisé |
| Chiffrement au repos | AES-256-GCM sur VIN, plaques, IBAN, BIC |

---

## Documentation

| Fichier | Contenu |
|---------|---------|
| `docs/GUIDE-ONBOARDING-ATELIER.html` | Guide de démarrage pour le gérant |
| `docs/GUIDE-UTILISATION-ATELIER.html` | Manuel d'utilisation complet |
| `docs/PRESENTATION-CLIENT.html` | Présentation commerciale |
| `docs/02-FICHE-FONCTIONNALITES.md` | Liste exhaustive des fonctionnalités |
| `docs/03-SPECIFICATIONS-TECHNIQUES.md` | Spécifications techniques détaillées |
| `CLAUDE.md` | Référence persistante pour les sessions de développement IA |

---

## Licence

Projet privé — tous droits réservés.
Contact : Valentin BERTHO — valentin.bertho@gmail.com
