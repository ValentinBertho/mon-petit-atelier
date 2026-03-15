# Mon Petit Atelier

Plateforme SaaS de gestion pour garages automobiles indépendants — rendez-vous en ligne, ordres de réparation, devis, factures, portail client et tableau de bord en temps réel.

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
- [Documentation](#documentation)

---

## Présentation

**Mon Petit Atelier** est une application web complète destinée aux gérants de garages automobiles indépendants. Elle centralise toutes les opérations du quotidien : prise de rendez-vous en ligne, suivi des véhicules, création de devis et factures PDF, gestion des ordres de réparation, et communication client automatisée par e-mail.

Les clients disposent de leur propre portail sécurisé pour consulter leurs rendez-vous, signer leurs devis et accéder à leurs factures.

---

## Fonctionnalités

### Gestion du garage
- Multi-garage : un compte admin peut gérer plusieurs établissements
- Types d'atelier : automobile, moto (CYCLE), utilitaires
- Catalogue de services personnalisable
- Jours de fermeture exceptionnels
- Plages de disponibilités configurables

### Clients et véhicules
- Fiche client avec gestion RGPD (consentement, droit à l'oubli, anonymisation)
- Déduplication automatique à la création (par e-mail ou plaque d'immatriculation)
- Archivage soft-delete — seul l'admin ou le client peuvent supprimer définitivement
- Portail client : connexion par lien magique, mise à jour du profil, historique complet

### Rendez-vous
- Réservation en ligne via lien public ou QR code
- Disponibilités temps réel, rappels automatiques par e-mail
- Messagerie intégrée entre le garage et le client

### Devis et facturation
- Devis PDF légaux avec signature électronique
- Conversion devis → facture en un clic
- Suivi du statut (brouillon, envoyé, accepté, refusé, payé)
- Tableau de bord financier : CA du mois, montants en attente de règlement

### Ordres de réparation
- Création depuis un rendez-vous ou à la volée
- Suivi des pièces et de la main-d'œuvre
- Conversion en facture

### Notifications et e-mails
- Envoi automatique à la création d'un compte client (lien de première connexion)
- Rappels de rendez-vous, confirmations, notifications de devis
- Provider e-mail : Resend (configurable)

### Administration
- Gestion des utilisateurs et des garages
- Demandes de création d'atelier (workflow d'approbation)
- Statistiques plateforme
- Journaux d'audit
- Réinitialisation de la base (environnement de démonstration)

---

## Stack technique

| Couche | Technologie | Version |
|--------|-------------|---------|
| Backend | Spring Boot | 3.2.2 |
| Langage backend | Java | 21 |
| Frontend | Angular | 17.3 |
| Langage frontend | TypeScript | 5.4 |
| Base de données | PostgreSQL | — |
| Migrations | Liquibase | — |
| Authentification | JWT (HS512) | — |
| PDF | iTextPDF + OpenHtmlToPDF | 7.2.5 / 1.0.10 |
| E-mail | Resend (via Spring Mail) | — |
| Documentation API | Springdoc OpenAPI (Swagger) | 2.3.0 |
| Build frontend | Angular CLI | 17.3 |
| Déploiement frontend | Vercel | — |
| Déploiement backend | Docker / Docker Compose | — |

---

## Architecture

```
mon-petit-atelier/
├── back/                   # API Spring Boot
│   └── src/main/java/com/monpetitatelier/
│       ├── controller/     # 20 contrôleurs REST
│       ├── service/        # Logique métier (24 services)
│       ├── entity/         # Entités JPA (23 tables)
│       ├── repository/     # Spring Data JPA
│       ├── dto/            # Request / Response DTOs
│       ├── security/       # JWT, filtres, UserDetails
│       ├── scheduler/      # Tâches planifiées (rappels, notifications)
│       └── exception/      # Gestion globale des erreurs
│
├── front/                  # Application Angular (standalone components)
│   └── src/app/
│       ├── core/           # Services, modèles, guards, intercepteurs
│       ├── features/       # Modules fonctionnels (14 dossiers)
│       └── shared/         # Composants UI réutilisables
│
└── docs/                   # Documentation (Markdown + HTML)
```

### Modules Angular

| Module | Description |
|--------|-------------|
| `auth` | Connexion, inscription, reset mot de passe |
| `dashboard` | Tableau de bord principal |
| `clients` | Gestion des clients |
| `vehicles` | Gestion des véhicules |
| `appointments` | Rendez-vous |
| `quotes` | Devis |
| `invoices` | Factures |
| `repair-orders` | Ordres de réparation |
| `client-portal` | Espace client self-service |
| `settings` | Paramètres du garage |
| `admin` | Interface d'administration |
| `notifications` | Centre de notifications |
| `mechanic` | Vues mécanicien |
| `owner` | Vues propriétaire |

---

## Démarrage rapide

### Prérequis

- Java 21+
- Node.js 18+ / npm 9+
- PostgreSQL 14+
- (Optionnel) Docker & Docker Compose

### Avec Docker Compose

```bash
# Cloner le dépôt
git clone <url-du-repo>
cd mon-petit-atelier

# Configurer les variables d'environnement (voir section suivante)
cp .env.example .env

# Démarrer l'ensemble (base de données + backend + frontend)
docker-compose up -d
```

L'application sera disponible sur `http://localhost:4200`, l'API sur `http://localhost:8080/api`.

### Sans Docker

**Backend :**

```bash
cd back
# Renseigner les variables d'environnement (voir ci-dessous)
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

| Variable | Description | Défaut |
|----------|-------------|--------|
| `SPRING_DATASOURCE_URL` | URL JDBC PostgreSQL | `jdbc:postgresql://localhost:5432/monpetitatelier` |
| `SPRING_DATASOURCE_USERNAME` | Utilisateur base de données | `postgres` |
| `SPRING_DATASOURCE_PASSWORD` | Mot de passe base de données | — |
| `JWT_SECRET` | Clé secrète JWT (HS512, ≥ 64 chars) | — |
| `JWT_EXPIRATION_MS` | Durée de vie du token en ms | `86400000` (24 h) |
| `CORS_ORIGINS` | Origines autorisées CORS | `http://localhost:4200` |
| `MAIL_ENABLED` | Activer l'envoi d'e-mails | `false` |
| `RESEND_API_KEY` | Clé API Resend | — |
| `MAIL_FROM` | Adresse expéditrice | — |
| `APP_BASE_URL` | URL publique de l'application | `http://localhost:4200` |

---

## Structure du projet

### Backend — principaux contrôleurs

| Contrôleur | Préfixe | Description |
|------------|---------|-------------|
| `AuthController` | `/api/auth` | Connexion, inscription, tokens |
| `PublicController` | `/api/public` | Réservation publique, vérification client |
| `ClientController` | `/api/garages/{id}/clients` | CRUD clients + archivage |
| `VehicleController` | `/api/garages/{id}/vehicles` | CRUD véhicules + archivage |
| `AppointmentController` | `/api/garages/{id}/appointments` | Rendez-vous |
| `QuoteController` | `/api/garages/{id}/quotes` | Devis |
| `InvoiceController` | `/api/garages/{id}/invoices` | Factures |
| `RepairOrderController` | `/api/garages/{id}/repair-orders` | Ordres de réparation |
| `DashboardController` | `/api/garages/{id}/dashboard` | Statistiques |
| `ClientPortalController` | `/api/client-portal` | Portail client |
| `AdminController` | `/api/admin` | Administration (ADMIN uniquement) |

### Documentation Swagger

Une fois le backend démarré, la documentation interactive est disponible sur :

```
http://localhost:8080/api/swagger-ui.html
```

---

## API

L'API suit les conventions REST :

- `GET` — lecture
- `POST` — création (retourne `201 Created`)
- `PUT` — mise à jour complète
- `PATCH` — mise à jour partielle (ex. archivage, restauration, changement de statut)
- `DELETE` — suppression définitive (réservée aux admins)

**Authentification :** Bearer token JWT dans l'en-tête `Authorization`.

**Codes de retour notables :**
- `200` sur une création si l'entité existait déjà (déduplication client/véhicule)
- `201` sur une création réelle
- `204` sur une suppression

---

## Rôles et permissions

| Rôle | Description |
|------|-------------|
| `ADMIN` | Accès total, gestion de la plateforme, suppression définitive |
| `GARAGE_OWNER` | Gestion complète de son garage |
| `MECHANIC` | Accès aux rendez-vous et ordres de réparation de son garage |
| `CLIENT` | Accès à son portail self-service uniquement |

### Règles d'archivage

- **Gérant / mécanicien** : peut **archiver** (soft delete) un client ou un véhicule. L'enregistrement est masqué des listes mais conservé en base.
- **Client** : peut archiver ses propres véhicules depuis son portail.
- **Admin** : peut **supprimer définitivement** et consulter/restaurer les archives.

---

## Documentation

| Fichier | Contenu |
|---------|---------|
| `docs/GUIDE-ONBOARDING-ATELIER.html` | Guide de démarrage pour le gérant |
| `docs/GUIDE-UTILISATION-ATELIER.html` | Manuel d'utilisation complet |
| `docs/PRESENTATION-CLIENT.html` | Présentation commerciale |
| `docs/POUR-TON-ATELIER.html` | Présentation personnelle (ton informel) |
| `docs/02-FICHE-FONCTIONNALITES.md` | Liste exhaustive des fonctionnalités |
| `docs/03-SPECIFICATIONS-TECHNIQUES.md` | Spécifications techniques détaillées |
| `docs/04-ROADMAP.md` | Feuille de route produit |
| `EMAIL_CONFIGURATION.md` | Configuration de l'envoi d'e-mails |
| `GDPR_COMPLIANCE.md` | Conformité RGPD |

---

## Licence

Projet privé — tous droits réservés.
