# Mon Petit Atelier - Spécifications Techniques

> État au 12 novembre 2026 — backend v0.79.0 · frontend v1.79.0. Ce document décrit ce que fait le
> code. En cas de doute, la référence reste le code lui-même, les migrations Liquibase pour le
> schéma, et `CLAUDE.md` pour l'historique des évolutions.

## Table des matières

1. [Architecture](#1-architecture)
2. [Stack technique](#2-stack-technique)
3. [Backend](#3-backend)
4. [Modèle de données](#4-modèle-de-données)
5. [API REST](#5-api-rest)
6. [Frontend](#6-frontend)
7. [Sécurité](#7-sécurité)
8. [Tâches planifiées](#8-tâches-planifiées)
9. [Documents PDF et Factur-X](#9-documents-pdf-et-factur-x)
10. [Déploiement, CI et exploitation](#10-déploiement-ci-et-exploitation)
11. [Règles métier](#11-règles-métier)

---

## 1. Architecture

Monolithe modulaire : une API REST Spring Boot sans état, une application Angular (SPA, installable en PWA), une base PostgreSQL.

```
 Navigateur (back-office, espace client, pages publiques)
        │  HTTPS, cookie de session httpOnly
        ▼
 www.monpetitatelier.app  (Vercel : bundle Angular + guides /docs)
        │  appels XHR vers l'API (même site)
        ▼
 api.monpetitatelier.app/api  (Spring Boot, conteneur Docker)
        │
        ├── PostgreSQL (Liquibase)
        ├── Resend (API HTTP e-mail) · Twilio (SMS, facultatif) · WebPush (VAPID)
        ├── Stockage fichiers : disque local ou S3
        └── Géoplateforme IGN (géocodage des adresses d'atelier)
```

Le front et l'API doivent être sur **le même site** : le cookie de session est `SameSite=Strict`.

---

## 2. Stack technique

| Couche | Technologie | Version |
|---|---|---|
| Langage backend | Java | 21 |
| Framework | Spring Boot (Web, Security, Data JPA, Validation, Actuator) | 3.2.2 |
| Base | PostgreSQL | 14+ (testé en 16) |
| Migrations | Liquibase (YAML) | — |
| Mapping | MapStruct + Lombok | — |
| PDF | OpenHtmlToPDF (gabarits Thymeleaf) + PDFBox pour Factur-X | 1.0.10 |
| QR code, TOTP | ZXing ; TOTP RFC 6238 écrit à la main (`util/Totp`) | 3.5.3 |
| Verrous de tâches | ShedLock | — |
| Documentation API | Springdoc OpenAPI | 2.3.0 |
| Frontend | Angular (standalone components, zone.js) | 21.2 |
| Langage frontend | TypeScript | 5.9 |
| CDK | `@angular/cdk` | 21.2 |
| Monitoring | Sentry (backend 7.x, frontend 10.x), BetterStack (journaux) | — |
| Tests | JUnit 5 + H2 (tranches JPA), Karma (front), Playwright (e2e) | — |

---

## 3. Backend

Package racine `com.monpetitatelier` :

| Package | Rôle |
|---|---|
| `controller` | 28 contrôleurs REST, préfixe de contexte `/api` |
| `service` | Logique métier, transitions de statut, numérotation, notifications |
| `entity` | Entités JPA, toutes héritent de `BaseEntity` (`id` UUID, `createdAt`, `updatedAt`) |
| `repository` | Spring Data JPA ; chargement scopé par atelier (`findByIdAndGarageId`) |
| `dto` | `XxxRequest` (annotés `@JsonIgnoreProperties(ignoreUnknown = true)`) et `XxxResponse` |
| `security` | Filtre JWT, `GarageAccessValidator`, `@RequiresModule`, garde-fou d'usurpation |
| `scheduler` | Tâches planifiées (§ 8) |
| `util` | `AuthCookies`, `Totp`, `LogMask`, `ImageFormat`, `AuditAction`… |
| `exception` | `GlobalExceptionHandler` (identifiant de corrélation sur les 500) |

Principes :

- Toute route qui porte un `garageId` a un `@PreAuthorize` qui appelle `garageAccessValidator.hasAccess` avec ce `garageId` (vérifié par `GarageScopedEndpointGuardTest`). Les routes réservées au gérant utilisent `GarageAccessValidator.OWNER_OF_GARAGE`
- Un objet est toujours chargé avec son atelier : une ressource d'un autre atelier répond 404
- Le module requis est déclaré par `@RequiresModule` et vérifié par `ModuleAccessInterceptor` (403 si inactif)
- Les e-mails sont des *text blocks* dans `EmailService` (redémarrage nécessaire après modification)

---

## 4. Modèle de données

Le schéma vient exclusivement de Liquibase (`back/src/main/resources/db/changelog/changes/`, 001 → 072, le 047 est volontairement absent). Hibernate est en `ddl-auto: none`.

Entités principales :

| Domaine | Entités |
|---|---|
| Atelier | `Garage` (position GPS, accord annuaire), `GarageModuleEntity`, `GarageService` (catégorie facultative), `Availability`, `ClosureDay`, `AutomationSettings`, `WorkshopCatalogItem`, `WorkshopCreationRequest` |
| Comptes | `User` (rôle, verrouillage, TOTP), `MagicLink`, `VerificationToken`, `TokenBlacklist`, `PushSubscription` |
| Clients | `Client` (une fiche par atelier via `client_garages`, compte portail partagé), `ConsentHistory`, `InternalNote` |
| Véhicules | `Vehicle`, `VehicleReception`, `VehicleReceptionItem` |
| Agenda | `Appointment`, `AppointmentMessage`, `SlotReservation` |
| Documents | `Quote` / `QuoteLine` (`revision_of_id`), `RepairOrder` / `RepairOrderLine` (pièce attendue), `RepairOrderTemplate`, `Invoice` / `InvoiceLine` (`@Version`), `InvoicePayment`, `QuoteSequence` |
| Inspection | `InspectionTemplate`, `InspectionReport`, `InspectionReportItem` (résolution pour le carnet de santé) |
| Communication | `EmailQueue`, `Notification`, `ReminderHistory` (unicité = un rappel par échéance) |
| Traçabilité | `AuditLog` (`garage_id`) |

Contraintes notables :

- Numéros de devis, OR et factures uniques **par atelier** (index partiels)
- Une fiche client appartient à un seul atelier (`uq_client_garages_client`)
- Plaque, VIN, IBAN, BIC chiffrés en AES-256-GCM (`EncryptedStringConverter`, clé `FIELD_ENCRYPTION_KEY`) : aucune recherche SQL sur ces colonnes, le filtrage se fait en Java après déchiffrement

---

## 5. API REST

- Base : `/api` (ex. `https://api.monpetitatelier.app/api/garages/{garageId}/quotes`)
- Ressources d'atelier sous `/garages/{garageId}/…`, espace client sous `/client-portal/…`, pages publiques sous `/public/…`, administration sous `/admin/…`
- Listes paginées (`page`, `size`, réponse `Page` Spring : `content`, `totalElements`…)
- Documentation interactive : `/api/swagger-ui.html`

### 5.1 Authentification

| Route | Rôle |
|---|---|
| `POST /auth/login` | Pose les cookies `jwt` (1 h) et `refresh_token` (7 j). Pour un ADMIN : ni jeton ni cookie, seulement `mfaRequired` et un `mfaToken` |
| `POST /auth/mfa/setup`, `POST /auth/mfa/verify` | Double authentification des admins (TOTP) |
| `POST /auth/refresh` | Nouveau couple de jetons, rotation du refresh token |
| `POST /auth/logout` | Révocation (liste noire) et effacement des cookies |
| `GET /auth/me` | Profil de l'appelant |
| `POST /auth/sse-token` | Jeton éphémère (30 s, usage unique) pour le flux SSE de notifications |
| `GET /public/magic-link/auth` | Connexion par lien magique (pose les cookies) |

Le jeton est aussi renvoyé dans le corps de la réponse de connexion et accepté dans l'en-tête `Authorization: Bearer`, pour les clients d'API, les tests e2e et le test de charge. Le front ne s'en sert pas.

### 5.2 Codes de retour

`200` lecture / mise à jour, `201` création, `204` suppression, `400` validation, `401` non authentifié, `403` rôle, module ou atelier refusé, `404` introuvable (y compris la ressource d'un autre atelier), `405` méthode, `409` conflit (contrainte, version, transition interdite), `413` fichier trop gros, `429` débit dépassé ou compte verrouillé (`Retry-After`).

---

## 6. Frontend

- `front/src/app/core` : services, modèles, gardes (`authGuard`, `garageOwnerGuard`, `landingGuard`…), intercepteurs
- `front/src/app/features` : un dossier par domaine (auth, dashboard, appointments, clients, vehicles, quotes, invoices, repair-orders, client-portal, settings, admin, notifications, mechanic, owner, onboarding)
- `front/src/app/shared` : composants réutilisables (toast, searchable-select, modal, confirm-dialog, skeletons…), `StatusLabelPipe`
- `front/src/app/public` : landing, inscription, CGU / mentions / DPA, page atelier et tunnel de réservation, désinscription
- Pas de gestionnaire d'état global : chaque composant charge ses données dans `ngOnInit()` via `inject()`

Intercepteurs :

- `authInterceptor` : ajoute `withCredentials` à chaque requête. Aucun jeton n'est lu ni stocké par le script ; `localStorage` ne garde que le profil (`auth_user`)
- `errorInterceptor` : sur un 401, appelle une seule fois `POST /auth/refresh` (partagé entre requêtes concurrentes) et rejoue l'appel ; second 401 → session refermée et toast. Les 403 relaient le message serveur

Guides publiés : `front/public-docs/` (copiés sous `/docs`, publics).

---

## 7. Sécurité

- **Session** : JWT HS512 en cookie httpOnly, `Secure`, `SameSite=Strict` ; renouvellement automatique ; liste noire à la déconnexion
- **Comptes** : BCrypt ; verrouillage 15 min après 5 échecs (le mot de passe n'est même pas vérifié pendant le verrou) ; `credentials_changed_at` invalide les jetons antérieurs à un changement de mot de passe ; compte désactivé refusé partout
- **Admins** : TOTP obligatoire (`ADMIN_MFA_ENABLED`), secret chiffré, un code ne sert qu'une fois ; « voir en tant que » limité à 30 min, sans refresh, actions sortantes bloquées
- **Rôles** : le mécanicien n'a ni factures, ni paramètres ; les montants lui sont renvoyés à `null` (`canSeeFinance`)
- **Débit** : `RateLimitingFilter` par IP (connexion 5/min, envoi de fichiers 10/min, réservation 10/min, public 30/min)
- **Fichiers** : images seulement, type détecté par signature, 5 Mo ; `/uploads/**` ne sert que des images ; logo des PDF lu uniquement depuis le dossier d'envoi
- **En-têtes** : CSP, HSTS, `X-Frame-Options: DENY`, Referrer-Policy, Permissions-Policy (API et front)
- **Journaux** : e-mails et téléphones masqués (`LogMask`) ; aucun jeton journalisé
- **Démarrage en production refusé** si `JWT_SECRET` est la valeur par défaut ou si `FIELD_ENCRYPTION_KEY` / les clés VAPID manquent

---

## 8. Tâches planifiées

Toutes protégées par ShedLock (une seule instance les exécute).

| Heure | Tâche |
|---|---|
| Toutes les minutes | File d'e-mails (3 tentatives) |
| Toutes les 10 min | Créneaux réservés expirés |
| HH:23 | Géocodage des ateliers sans position (20 par passage) |
| HH:55 | Rappel de RDV 2 h avant |
| 01:30 | Purge RGPD des données arrivées à échéance |
| 02:00 | Purge du journal d'audit (6 ans métier, 1 an connexions) |
| 07:00 | Factures passées en retard |
| 08:00 | Rappel de RDV la veille (e-mail, SMS) |
| 08:30 | Relances d'impayés J+3 / J+7 / J+14 / J+30 |
| 09:00 | Devis qui expirent ; devis expirés signalés à l'atelier |
| 09:30 | Relance de devis à J+2 |
| 10:00 | Rappels de contrôle technique |
| 10:30 | Rappels d'entretien périodique |
| 10:45 | Relance des points d'inspection à suivre (si activée) |
| Lundi 08:00 | Rapport hebdomadaire aux ateliers |

Les rappels passent par `ReminderDedupService` (réservation de la clé avant envoi) et par `canEmailClient` (désinscription).

---

## 9. Documents PDF et Factur-X

- Gabarits HTML Thymeleaf dans `back/src/main/resources/templates/pdf/` : devis, OR, facture, avoir, rapport d'inspection, PV de réception
- Rendu par OpenHtmlToPDF ; logo de l'atelier, mentions légales, QR code
- Facture ou avoir **émis** : PDF/A-3B avec `factur-x.xml` en pièce jointe (`FacturXService` pour le XML CII EN 16931, `FacturXPdfAssembler` pour l'assemblage), polices Liberation Sans incorporées, profil sRGB. Le XML reprend les montants enregistrés, jamais recalculés
- Exceptions : brouillon = PDF simple ; atelier qui facture la TVA sans n° de TVA = PDF simple (le XML serait rejeté)
- Fichiers validés avec Mustang CLI

---

## 10. Déploiement, CI et exploitation

- **Front** : Vercel, en-têtes de sécurité dans `vercel.json`
- **API** : image Docker (`back/Dockerfile`), profil `prod`
- **Local** : `docker compose up --build` (PostgreSQL, API sur 8081, front nginx sur 4200), voir le README
- **CI** (`.github/workflows/ci.yml`, à chaque PR) : build et tests backend + démarrage réel sur PostgreSQL (valide les migrations), tests Karma et build de production du front, parcours Playwright de bout en bout
- **Nocturne** (`nocturne.yml`) : suite rejouée dans un ordre aléatoire, migrations sur base déjà peuplée, audit de dépendances (Trivy, npm audit), test de charge k6
- **Sauvegardes** (`backup-db.yml`) : `pg_dump` chiffré par gpg vers Backblaze B2 chaque nuit, test de restauration mensuel
- **Observabilité** : Sentry, journaux BetterStack, `/api/actuator/health`

---

## 11. Règles métier

### 11.1 Statuts

| Entité | Cycle |
|---|---|
| `Appointment` | `PENDING → CONFIRMED → IN_PROGRESS → COMPLETED`, `CANCELLED`, `NO_SHOW` |
| `Quote` | `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED`, `CANCELLED` (modifiable seulement en `DRAFT`, acceptable seulement en `SENT`) |
| `RepairOrder` | `DRAFT → IN_PROGRESS ⇄ WAITING_PARTS → COMPLETED → INVOICED`, `CANCELLED` (`INVOICED` et `CANCELLED` terminaux) |
| `Invoice` | `DRAFT → ISSUED → PARTIALLY_PAID → PAID`, `OVERDUE`, `CANCELLED` (une facture émise ne revient jamais en brouillon) |

Les transitions sont contrôlées par des cartes explicites dans les services ; une transition interdite répond 409.

### 11.2 Numérotation

| Document | Format | Séquence |
|---|---|---|
| Devis | `DEV-AAAAMMJJ-NNNN` | par atelier et par jour |
| OR | `OR-AAAAMMJJ-NNNN` | par atelier et par jour |
| Facture | `FA-AAAAMM-NNNN` | par atelier, attribuée à l'émission |
| Avoir | `AV-AAAAMM-NNNN` | par atelier, attribuée à l'émission |

### 11.3 Créneaux de réservation

Pour une date et une prestation : plages d'ouverture du jour (une ou deux), découpées selon la durée de créneau, moins les fermetures, moins les créneaux où le nombre de RDV actifs (et de créneaux réservés en cours de parcours) atteint `maxConcurrentAppointments`. La création du RDV se fait en transaction sérialisable avec reprise sur conflit.

### 11.4 Règlements

Chaque versement est une ligne `invoice_payments` (montant, mode, date d'encaissement). Le statut de la facture et le reste à payer en découlent ; le récap caisse et le FEC lisent ce journal.
