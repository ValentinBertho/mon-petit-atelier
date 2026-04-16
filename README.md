# Mon Petit Atelier

> Plateforme SaaS de gestion complète pour garages automobiles indépendants — v0.19.0

Rendez-vous en ligne, ordres de réparation, rapports d'inspection, devis, factures PDF, portail client self-service et tableau de bord en temps réel.

---

## Sommaire

- [Présentation](#présentation)
- [Fonctionnalités](#fonctionnalités)
- [Stack technique](#stack-technique)
- [Architecture](#architecture)
- [Démarrage rapide](#démarrage-rapide)
- [Variables d'environnement](#variables-denvironnement)
- [Structure du projet](#structure-du-projet)
- [API](#api)
- [Rôles et permissions](#rôles-et-permissions)
- [Conformité RGPD](#conformité-rgpd)
- [Documentation](#documentation)

---

## Présentation

**Mon Petit Atelier** est une application web complète destinée aux gérants de garages automobiles indépendants. Elle centralise toutes les opérations du quotidien : prise de rendez-vous en ligne, suivi des véhicules et de leur historique, rapport d'inspection technique, création de devis et factures PDF, gestion des ordres de réparation, et communication client automatisée par e-mail et notifications push.

Les clients disposent de leur propre portail sécurisé (accès par lien magique, sans mot de passe) pour consulter leurs rendez-vous, signer électroniquement leurs devis, accéder à leurs factures et visualiser leurs rapports d'inspection.

---

## Fonctionnalités

### Gestion du garage
- Multi-garage : un compte admin peut gérer plusieurs établissements
- Types d'atelier : automobile, moto, utilitaires
- Catalogue de services personnalisable avec tarifs
- Jours de fermeture exceptionnels et plages de disponibilités configurables
- Logo garage uploadé (stockage local ou S3-compatible) affiché dans tous les PDF
- Page vitrine publique : contacts cliquables, horaires, bouton "Réserver" par prestation, QR code
- Vue journée du garage : synthèse des RDV du jour et des OR actifs

### Clients et véhicules
- Fiche client complète avec consentement RGPD, opt-out email, archivage per-garage
- Déduplication automatique à la création (par e-mail ou plaque d'immatriculation)
- Archivage soft-delete par garage (les autres garages du client ne sont pas affectés)
- Suppression/anonymisation RGPD : données personnelles effacées, documents comptables conservés
- Historique véhicule unifié : timeline chronologique OR + RDV + factures
- Portail client : connexion par lien magique, mise à jour du profil, historique complet
- Suppression de véhicule par le client depuis son portail

### Rendez-vous
- Réservation en ligne 24h/24 via lien public ou QR code, sans création de compte
- Disponibilités temps réel calculées dynamiquement
- Rappels automatiques par e-mail (J-1 ou délai configurable)
- Messagerie intégrée garage ↔ client avec bulles de conversation
- Confirmation, annulation, et suivi de statut en temps réel

### Devis
- Création depuis un OR, un RDV ou à la volée
- PDF professionnel avec logo garage et QR code portail client
- Signature électronique légale (IP, user-agent, horodatage) capturée à l'acceptation
- Statuts : `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED`
- Verrouillage automatique après envoi (plus modifiable en `SENT` / `REFUSED` / `EXPIRED`)
- Duplication d'un devis en un clic (quel que soit le statut)
- Génération de devis directement depuis un rapport d'inspection

### Facturation
- Conversion devis ou OR → facture en un clic
- Statuts : `DRAFT → SENT → PAID / PARTIALLY_PAID / CANCELLED`
- Enregistrement d'un acompte avec calcul du solde restant
- PDF professionnel avec QR code de paiement
- Tableau de bord financier : CA du mois, en attente, déjà encaissé

### Ordres de réparation
- Création depuis un RDV ou à la volée
- Suivi des pièces (catalogue), de la main-d'œuvre et des totaux HT/TTC
- Application de templates de prestations pré-configurés
- Duplication d'OR en un clic
- Statuts : `OPEN → IN_PROGRESS → WAITING_PARTS → COMPLETED / CANCELLED`
- Annulation douce (soft-cancel) : visible dans l'onglet "Annulé", masqué du filtre "Tous"
- Aperçu PDF inline (overlay iframe) sans téléchargement

### Rapport d'inspection
- Mode flashcard item par item (plein écran, validation GREEN / ORANGE / RED / NA)
- Photos par item uploadées depuis l'appareil (stockage S3 ou local)
- Rapport PDF professionnel généré et envoyé automatiquement au client par e-mail
- Liaison directe à un ou plusieurs articles du catalogue de pièces
- Génération de devis en un clic depuis le rapport d'inspection
- Consultation du rapport dans le portail client (PDF + liste des items)

### Notifications et communications
- **E-mails clients** : confirmation RDV, rappel, annulation, envoi de devis, véhicule prêt, facture émise, facture payée, devis accepté/refusé, nouveau message, rapport d'inspection, relance entretien périodique
- **Push notifications garage** (WebPush VAPID) : nouveau RDV, devis refusé, facture payée, nouveau message, devis expiré, nouveau client
- File d'attente des e-mails avec retry automatique (jusqu'à 3 tentatives, toutes les 60 s)
- Opt-out email RGPD par lien de désinscription (`/public/unsubscribe?token=xxx`)
- Journal des 50 derniers e-mails envoyés dans les paramètres
- Envoi de test pour chaque template e-mail directement depuis les paramètres

### Paramètres et automatisations
- Activation/désactivation des e-mails automatiques
- Délai de rappel RDV configurable
- Toggle relance entretien périodique + seuil de jours avant la date prévue
- Gestion des templates d'OR réutilisables
- Journal des notifications avec statut, tentatives et sujet

### Portail client
- Accès sans mot de passe par lien magique (token à usage unique)
- Stat-cards cliquables vers chaque section (RDV, OR, devis, factures)
- Aperçu PDF inline pour factures, devis et OR
- Consultation du rapport d'inspection avec items colorés et PDF téléchargeable
- Signature électronique des devis
- Mise à jour du profil et gestion des véhicules

### Pages publiques
- Landing page marketing complète (hero, fonctionnalités, FAQ, support)
- Page CGU (`/cgu`)
- Formulaire d'inscription professionnel avec validation (`/inscription`)
- Bouton FAB "Support" flottant dans l'application → e-mail pré-rempli

### Administration
- Gestion des utilisateurs et des garages (CRUD)
- Workflow d'approbation des demandes de création d'atelier
- Statistiques plateforme globales
- Réinitialisation de la base (environnement de démonstration)

### Sécurité et monitoring
- Authentification JWT HS512 (access + refresh token, 30 jours)
- Rate limiting par IP : auth (5/min), upload (10/min), réservation (10/min), public (30/min)
- Sentry : monitoring des erreurs backend et frontend avec profiling
- Spring Actuator : endpoints health, metrics, loggers (sécurisés)
- Tous les uploads validés : images uniquement, 5 Mo max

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
| PDF | iTextPDF + OpenHtmlToPDF | 7.2.5 / 1.0.10 |
| Templates PDF/e-mail | Thymeleaf | — |
| QR Code | ZXing | 3.5.3 |
| E-mail | Resend (via Spring Mail SMTP) | — |
| SMS | Twilio | 10.1.0 |
| Push notifications | WebPush VAPID (`nl.martijndwars:web-push`) | 5.1.1 |
| Stockage fichiers | Local filesystem ou S3-compatible (AWS, Cloudflare R2, MinIO) | — |
| Documentation API | Springdoc OpenAPI / Swagger | 2.3.0 |
| Monitoring erreurs | Sentry (backend + frontend) | 8.x |
| Build frontend | Angular CLI | 17.3 |
| Déploiement frontend | Vercel | — |
| Déploiement backend | Docker / Docker Compose | — |

---

## Architecture

```
mon-petit-atelier/
├── back/
│   └── src/main/java/com/monpetitatelier/
│       ├── controller/     # Contrôleurs REST
│       ├── service/        # Logique métier
│       ├── entity/         # Entités JPA (héritent de BaseEntity)
│       ├── repository/     # Spring Data JPA repositories
│       ├── dto/            # Request / Response DTOs (séparés)
│       ├── security/       # JWT, filtres Spring Security, UserDetails
│       ├── scheduler/      # Tâches planifiées (rappels, file d'e-mails, expirations)
│       └── exception/      # GlobalExceptionHandler, exceptions métier
│
│   └── src/main/resources/
│       ├── db/changelog/changes/   # Migrations Liquibase (001 → 034+)
│       └── templates/pdf/          # Templates HTML pour génération PDF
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
| `dashboard` | Tableau de bord + vue journée |
| `clients` | Gestion des clients, archivage, RGPD |
| `vehicles` | Gestion des véhicules, historique unifié |
| `appointments` | Rendez-vous, messagerie, agenda |
| `quotes` | Devis, signature électronique, PDF |
| `invoices` | Factures, acomptes, PDF |
| `repair-orders` | OR, rapport d'inspection, templates |
| `client-portal` | Espace client self-service complet |
| `settings` | Paramètres garage, automatisations, journal |
| `admin` | Interface d'administration plateforme |
| `notifications` | Centre de notifications push |
| `mechanic` | Vue dédiée mécanicien |
| `owner` | Vue dédiée propriétaire |

### Composants partagés (shared/components/)

`toast` · `searchable-select` · `modal` · `spinner` · `badge` · `card` · `stat-card` · `empty-state` · `internal-notes` · `pwa-install-banner` · `cookie-banner`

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
| `JWT_SECRET` | Clé secrète JWT HS512 (≥ 64 caractères) | `default-dev-secret…` |
| `CORS_ORIGINS` | Origines CORS autorisées | `http://localhost:4200` |
| `FRONTEND_URL` | URL publique du frontend | `http://localhost:4200` |

### E-mail (Resend)

| Variable | Description | Défaut |
|----------|-------------|--------|
| `MAIL_ENABLED` | Activer l'envoi d'e-mails | `false` |
| `MAIL_PROVIDER` | Provider (`resend`) | `resend` |
| `RESEND_API_KEY` | Clé API Resend | — |
| `MAIL_FROM` | Adresse expéditrice | `noreply@monpetitatelier.com` |
| `MAIL_FROM_NAME` | Nom d'expéditeur | `Mon Petit Atelier` |

### Push notifications (WebPush VAPID)

| Variable | Description |
|----------|-------------|
| `VAPID_PUBLIC_KEY` | Clé publique VAPID (générer avec `web-push generate-vapid-keys`) |
| `VAPID_PRIVATE_KEY` | Clé privée VAPID |
| `PUSH_SUBJECT` | Subject VAPID (ex: `mailto:admin@monpetitatelier.com`) |

### Stockage fichiers

Par défaut, les fichiers (logos, photos d'inspection) sont stockés sur le disque local. Pour utiliser un stockage S3-compatible en production :

| Variable | Description | Défaut |
|----------|-------------|--------|
| `STORAGE_TYPE` | `local` ou `s3` | `local` |
| `UPLOAD_DIR` | Dossier local (si `local`) | `uploads` |
| `S3_ENDPOINT` | URL de l'endpoint S3 | — |
| `S3_BUCKET` | Nom du bucket | — |
| `S3_ACCESS_KEY` | Access Key ID | — |
| `S3_SECRET_KEY` | Secret Access Key | — |
| `S3_REGION` | Région (`auto` pour Cloudflare R2) | `auto` |
| `S3_PUBLIC_URL` | URL publique pour servir les fichiers | — |

Compatible avec : AWS S3, Cloudflare R2 (Railway Object Storage), MinIO.

### SMS (Twilio, optionnel)

| Variable | Description | Défaut |
|----------|-------------|--------|
| `SMS_ENABLED` | Activer les SMS | `false` |
| `TWILIO_ACCOUNT_SID` | SID du compte Twilio | — |
| `TWILIO_AUTH_TOKEN` | Token d'authentification Twilio | — |
| `TWILIO_FROM_NUMBER` | Numéro expéditeur | — |

### Monitoring (Sentry, optionnel)

| Variable | Description |
|----------|-------------|
| `SENTRY_DSN` | DSN Sentry backend |

Côté frontend, renseigner `sentryDsn` dans `environment.ts`.

---

## Structure du projet

### Backend — principaux contrôleurs

| Contrôleur | Préfixe route | Description |
|------------|---------------|-------------|
| `AuthController` | `/api/auth` | Connexion, inscription, refresh token |
| `PublicController` | `/api/public` | Réservation publique, désinscription e-mail, vitrine garage |
| `ClientController` | `/api/garages/{id}/clients` | CRUD clients, archivage, RGPD |
| `VehicleController` | `/api/garages/{id}/vehicles` | CRUD véhicules, archivage |
| `AppointmentController` | `/api/garages/{id}/appointments` | Rendez-vous, messagerie |
| `QuoteController` | `/api/garages/{id}/quotes` | Devis, envoi, duplication, PDF |
| `InvoiceController` | `/api/garages/{id}/invoices` | Factures, acompte, PDF |
| `RepairOrderController` | `/api/garages/{id}/repair-orders` | OR, rapport d'inspection, PDF |
| `DashboardController` | `/api/garages/{id}/dashboard` | Statistiques, vue journée |
| `GarageController` | `/api/garages` | Paramètres garage, logo, catalogue |
| `FileUploadController` | `/api/upload` | Upload d'images (logo, photos inspection) |
| `ClientPortalController` | `/api/client-portal` | Portail client (RDV, OR, devis, factures, rapports) |
| `NotificationController` | `/api/garages/{id}/notifications` | Notifications push, journal e-mails |
| `AdminController` | `/api/admin` | Administration plateforme (ADMIN uniquement) |
| `PushSubscriptionController` | `/api/push` | Abonnement WebPush VAPID |

### Statuts métier

| Entité | Cycle de vie |
|--------|-------------|
| `Appointment` | `PENDING → CONFIRMED → COMPLETED / CANCELLED` |
| `Quote` | `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED` |
| `Invoice` | `DRAFT → SENT → PAID / PARTIALLY_PAID / CANCELLED` |
| `RepairOrder` | `OPEN → IN_PROGRESS → WAITING_PARTS → COMPLETED / CANCELLED` |

### Migrations Liquibase

Les migrations sont numérotées dans `back/src/main/resources/db/changelog/changes/` (001 → 034+). Chaque changement de schéma fait l'objet d'un fichier YAML distinct.

---

## API

Conventions REST appliquées :

- `GET` — lecture
- `POST` — création (retourne `201 Created`)
- `PUT` — mise à jour complète
- `PATCH` — mise à jour partielle (archivage, changement de statut, acompte…)
- `DELETE` — suppression (définitive pour ADMIN, logique pour les autres rôles)

**Authentification :** `Authorization: Bearer <jwt>` sur toutes les routes sauf `/api/public/**`, `/api/auth/**` et `/api/client-portal/**` (ces dernières utilisent un token de portail).

**Codes de retour notables :**

| Code | Cas |
|------|-----|
| `200` | Lecture, ou création si l'entité existait déjà (déduplication) |
| `201` | Création réelle |
| `204` | Suppression |
| `400` | Validation échouée (champs manquants ou invalides) |
| `403` | Accès refusé (rôle insuffisant ou ressource d'un autre garage) |
| `404` | Ressource introuvable |
| `429` | Rate limit dépassé |

**Documentation interactive Swagger :**
```
http://localhost:8080/api/swagger-ui.html
```

---

## Rôles et permissions

| Rôle | Description |
|------|-------------|
| `ADMIN` | Accès total à la plateforme, suppression définitive, gestion de tous les garages |
| `GARAGE_OWNER` | Gestion complète de son garage : clients, véhicules, OR, devis, factures, paramètres |
| `MECHANIC` | Accès aux rendez-vous et ordres de réparation de son garage |
| `CLIENT` | Accès à son portail self-service uniquement (via magic link, sans mot de passe) |

### Règles d'archivage et de suppression

| Action | Qui peut le faire |
|--------|-------------------|
| Archiver un client (soft-delete par garage) | `GARAGE_OWNER`, `MECHANIC` — uniquement pour leur propre vue, les autres garages du client ne sont pas affectés |
| Archiver un véhicule | `GARAGE_OWNER`, `MECHANIC`, `CLIENT` (son propre véhicule) |
| Restaurer un client/véhicule archivé | `GARAGE_OWNER`, `ADMIN` |
| Supprimer définitivement un véhicule | `CLIENT` (depuis le portail), `ADMIN` |
| Anonymiser un client (RGPD) | `GARAGE_OWNER` via demande, `CLIENT` via portail |

---

## Conformité RGPD

| Fonctionnalité | Implémentation |
|----------------|----------------|
| Consentement | Champ `gdprConsent` + `gdprConsentDate` sur `Client` |
| Droit à l'oubli | `GdprService.anonymizeClient()` : nom → "Client Anonymisé", e-mail/téléphone effacés, véhicules supprimés, magic links supprimés, push subscriptions supprimées |
| Conservation comptable | Devis, factures et OR sont conservés mais référencent le client anonymisé |
| Opt-out e-mail | Champ `emailOptOut` + `unsubscribeToken` unique. Lien de désinscription dans chaque e-mail : `GET /public/unsubscribe?token=xxx` |
| Archivage per-garage | Un garage ne peut archiver un client que pour sa propre vue (`client_archived_garages`) |
| Portail client | Le client peut supprimer ses propres véhicules (`DELETE /client-portal/vehicles/{id}`) |

---

## Documentation

| Fichier | Contenu |
|---------|---------|
| `docs/GUIDE-ONBOARDING-ATELIER.html` | Guide de démarrage pour le gérant |
| `docs/GUIDE-UTILISATION-ATELIER.html` | Manuel d'utilisation complet |
| `docs/PRESENTATION-CLIENT.html` | Présentation commerciale |
| `docs/02-FICHE-FONCTIONNALITES.md` | Liste exhaustive des fonctionnalités |
| `docs/03-SPECIFICATIONS-TECHNIQUES.md` | Spécifications techniques détaillées |
| `docs/04-ROADMAP.md` | Feuille de route produit |
| `CLAUDE.md` | Référence persistante pour les sessions de développement IA |

---

## Licence

Projet privé — tous droits réservés.  
Contact : Valentin BERTHO — valentin.bertho@gmail.com
