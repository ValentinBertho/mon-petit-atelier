# Mon Petit Atelier

> Plateforme SaaS de gestion complète pour ateliers indépendants (auto, moto, cycle) — backend v0.79.0 · frontend v1.79.0 (bêta)

Rendez-vous en ligne, ordres de réparation, rapports d'inspection, devis, factures PDF, portail client self-service, export comptable FEC et tableau de bord en temps réel.

---

## Sommaire

- [Présentation](#présentation)
- [Fonctionnalités](#fonctionnalités)
- [Stack technique](#stack-technique)
- [Architecture](#architecture)
- [Démarrage rapide (Docker)](#démarrage-rapide-docker)
- [Lancement sans Docker](#lancement-sans-docker)
- [Déboguer](#déboguer)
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

Production : front sur <https://www.monpetitatelier.app>, API sur `api.monpetitatelier.app`.

---

## Fonctionnalités

### Gestion de l'atelier
- Multi-atelier : chaque atelier est cloisonné (ses propres fiches clients, ses propres numérotations) ; l'admin plateforme les supervise tous
- Types d'atelier : automobile, moto, cycle (vélo/VAE), multi-activité
- Système de modules SaaS : activation/désactivation des briques par atelier depuis l'admin
- Catalogue de services personnalisable avec tarifs
- Jours de fermeture exceptionnels et plages de disponibilités configurables
- Logo atelier uploadé (stockage local ou S3-compatible) affiché dans tous les PDF
- Page vitrine publique : contacts cliquables, horaires, bouton "Réserver" par prestation, QR code
- Vue journée de l'atelier : synthèse des RDV du jour et des OR actifs, récap caisse par mode de paiement
- Carte « À traiter aujourd'hui » en tête du tableau de bord : pièce en retard, travaux terminés non facturés, devis qui expire ou sans réponse, facture échue, RDV à confirmer (urgent d'abord)
- Annuaire des ateliers (préparation) : case d'accord « Apparaître dans l'annuaire », décochée par défaut ; position GPS calculée depuis l'adresse (Base Adresse Nationale) ; catégorie facultative sur chaque prestation. Aucune page publique d'annuaire pour l'instant

### Clients et véhicules
- Fiche client complète avec consentement RGPD granulaire (5 types), opt-out email, archivage
- **Une fiche par atelier** : la même personne cliente de deux ateliers a deux fiches distinctes, reliées au même compte portail ; notes et coordonnées ne fuient jamais d'un atelier à l'autre
- Client professionnel : raison sociale, SIREN, n° de TVA (repris sur les factures)
- Déduplication à la création (même e-mail dans le même atelier = fiche existante)
- Suppression/anonymisation RGPD : données personnelles effacées, documents comptables conservés
- Historique véhicule unifié : timeline chronologique OR + RDV + factures
- **Carnet de santé** : points d'inspection orange/rouge suivis d'une visite à l'autre jusqu'à résolution, historique de kilométrage (relevé incohérent signalé, kilométrage annuel estimé), relance client facultative 60 jours après l'inspection
- PV de réception véhicule : checklist standardisée (extérieur, vitrages, pneumatiques, intérieur, équipements) avec photos et notation par item
- Chiffrement au repos AES-256-GCM : VIN, plaques d'immatriculation, IBAN, BIC
- Portail client : connexion par lien magique, mise à jour du profil, historique complet
- Suppression de véhicule par le client depuis son portail

### Rendez-vous (module BOOKING)
- Réservation en ligne 24h/24 via lien public ou QR code, sans création de compte
- Vue semaine avec grille horaire 8h-19h et positionnement visuel des RDV
- Disponibilités temps réel calculées dynamiquement
- Confirmation de la réservation en ligne par code envoyé par e-mail
- Rappels automatiques par e-mail (J-1, H-2) et SMS (optionnel)
- Statut « Non présenté » distinct de l'annulation ; annulation client refusée sous 24 h ou une fois le RDV en cours
- Messagerie intégrée atelier ↔ client avec bulles de conversation
- Confirmation, annulation, et suivi de statut en temps réel
- Drag-drop pour replanifier (vue semaine desktop), RDV simultanés affichés côte à côte

### Devis (module COMMERCIAL)
- Création depuis un OR, un RDV ou à la volée
- PDF professionnel avec logo atelier, QR code portail client et mentions légales conformes
- Signature électronique légale (IP, user-agent, horodatage) capturée à l'acceptation
- Statuts : `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED`
- Verrouillage automatique après envoi
- Duplication d'un devis en un clic
- Révision d'un devis envoyé, refusé ou expiré : nouveau brouillon numéroté, l'ancien est annulé, liens « Remplace / Remplacé par »
- Génération de devis directement depuis un rapport d'inspection
- Mentions légales : garantie de conformité (L217-3), médiateur consommation (L612-1), droit de rétractation (L221-28)

### Facturation (module COMMERCIAL)
- Conversion devis ou OR → facture en un clic
- Statuts : `DRAFT → ISSUED → PAID / PARTIALLY_PAID / OVERDUE / CANCELLED`
- Journal des règlements (`invoice_payments`) : plusieurs versements par facture, chacun daté et avec son mode ; acompte, solde, « Marquer payée »
- Avoirs (avoir total, partiel ou libre) avec liaison à la facture d'origine
- PDF professionnel avec QR code de paiement et mentions légales conformes
- **Factur-X** : chaque facture et avoir émis est un PDF/A-3 qui embarque le XML EN 16931 (`factur-x.xml`), lisible par les logiciels comptables. Mentions de la réforme 2027 : SIREN et n° de TVA du client professionnel, catégorie de l'opération, option TVA sur les débits
- **Export FEC comptable** (Fichier des Écritures Comptables) conforme DGFiP : journal des ventes + journal de banque, format pipe-delimited, montants en notation française
- Export CSV du journal des ventes
- Suivi des impayés : indicateur visuel J+X sur les factures en retard
- Relances automatiques échelonnées : J+3, J+7, J+14, J+30 (configurables)
- Tableau de bord financier : CA du mois, en attente, déjà encaissé (masqué au mécanicien)
- Mentions légales : pénalités de retard, indemnité 40€ recouvrement, escompte (L441-10), TVA intracommunautaire

### Ordres de réparation (module COMMERCIAL)
- Création depuis un RDV ou à la volée
- Suivi des pièces (catalogue), de la main-d'œuvre et des totaux HT/TTC
- Application de templates de prestations pré-configurés
- Duplication d'OR en un clic
- Statuts : `DRAFT → IN_PROGRESS → WAITING_PARTS → COMPLETED → INVOICED`, ou `CANCELLED`
- Pièce attendue : pièce, fournisseur, date prévue (date dépassée signalée, date visible du client)
- Clôture avec kilométrage de sortie, prochaine révision et e-mail « Véhicule prêt »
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
- **E-mails clients** : code de réservation, confirmation RDV, rappels J-1 et H-2, annulation, envoi de devis, relance de devis J+2, véhicule prêt, facture émise, facture payée, devis accepté/refusé, nouveau message, rapport d'inspection, rappels CT et entretien périodique, relance des points d'inspection à suivre, relances impayés échelonnées
- **SMS** (Twilio, facultatif) : confirmation de RDV, rappel J-1, véhicule prêt
- **Push notifications atelier** (WebPush VAPID) : nouveau RDV, devis refusé, facture payée, nouveau message, devis expiré, nouveau client
- File d'attente des e-mails avec retry automatique (jusqu'à 3 tentatives, toutes les 60 s)
- Lien de désinscription dans les rappels et relances (page `/desinscription`, confirmation par `POST`) ; les envois non contractuels ne partent jamais vers un client désinscrit
- Journal des 50 derniers e-mails envoyés dans les paramètres
- Envoi de test pour chaque template e-mail

### Paramètres et automatisations
- Activation/désactivation des e-mails automatiques par type
- Délai de rappel RDV configurable
- Toggle relance entretien périodique + seuil de jours, relance des points d'inspection (désactivée par défaut)
- Relances impayés : toggles J+3, J+7, J+14, J+30
- Gestion des templates d'OR réutilisables
- Journal des notifications avec statut, tentatives et sujet
- Journal d'activité de l'atelier (devis, factures, règlements, OR, clients, véhicules, RGPD), conservé 6 ans, réservé au gérant

### Portail client
- Accès sans mot de passe par lien magique (token à usage unique)
- Stat-cards cliquables vers chaque section (RDV, OR, devis, factures)
- Aperçu PDF inline pour factures, devis et OR
- Consultation du rapport d'inspection avec items colorés et PDF téléchargeable
- Points à suivre affichés sur la carte de chaque véhicule (rapports envoyés au client seulement)
- Suivi de l'OR avec date prévue d'une pièce attendue
- Signature électronique des devis
- Mise à jour du profil, gestion des véhicules, préférences RGPD granulaires
- Export JSON des données personnelles (Article 20 RGPD)

### Pages publiques
- Landing page marketing complète (hero, fonctionnalités, FAQ, support)
- Page CGU (`/cgu`) et politique de confidentialité
- Formulaire d'inscription professionnel avec validation (`/inscription`)
- Bouton FAB "Support" flottant dans l'application

### Administration
- Gestion des utilisateurs et des ateliers (CRUD, suppression forcée d'un atelier avec confirmation par son nom)
- « Voir en tant que » : session d'observation de 30 min sur un compte non admin, actions sortantes bloquées, tout est journalisé
- Gestion des modules SaaS par atelier (toggles BOOKING / COMMERCIAL)
- Workflow d'approbation des demandes de création d'atelier
- Statistiques plateforme globales (ateliers, utilisateurs, OR, devis, factures, RDV)
- Journal des communications email (par atelier, stats mensuelles sur 6 mois)
- Réinitialisation de la base (environnement de démonstration, protégée par mot de passe)

### Sécurité
- Authentification JWT HS512 dans un cookie httpOnly (`SameSite=Strict`) : aucun jeton dans `localStorage`. Accès 1 h, renouvelé automatiquement par le cookie `refresh_token` (7 j, rotation à chaque usage) : une session reste ouverte tant que l'application sert au moins une fois par semaine
- **Double authentification (TOTP) des comptes ADMIN** ; gérants, mécaniciens et clients se connectent au mot de passe seul
- Verrouillage du compte 15 min après 5 mots de passe faux ; changement de mot de passe = sessions ouvertes fermées ; compte désactivé = connexion et renouvellement refusés
- Token blacklist serveur-side (table `token_blacklist`, nettoyage horaire)
- Rôles contrôlés côté serveur : le mécanicien n'a ni factures, ni paramètres, ni montants
- Rate limiting par IP : auth (5/min), upload (10/min), réservation (10/min), public (30/min)
- Chiffrement AES-256-GCM au repos (VIN, plaques, IBAN, BIC)
- Headers de sécurité HTTP (CSP, HSTS, X-Frame-Options, Referrer-Policy, Permissions-Policy)
- Validation VAPID/FIELD_ENCRYPTION_KEY au démarrage en profil prod
- Race condition protection : `@Transactional(isolation = SERIALIZABLE)` sur création RDV, `@Lock(PESSIMISTIC_WRITE)` sur séquences devis/factures/OR
- Sentry : monitoring erreurs backend et frontend
- Spring Actuator : endpoints health, metrics, loggers (sécurisés)
- Uploads : images uniquement (format détecté par signature), 5 Mo max ; logo des PDF lu seulement depuis le dossier d'envoi
- E-mails et téléphones masqués dans les journaux applicatifs

---

## Stack technique

| Couche | Technologie | Version |
|--------|-------------|---------|
| Backend | Spring Boot | 3.2.2 |
| Langage backend | Java | 21 |
| Frontend | Angular (standalone components) | 21.2 |
| Langage frontend | TypeScript | 5.9 |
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
| Monitoring erreurs | Sentry (backend 7.x, frontend 10.x) | — |
| Tests de bout en bout | Playwright (dossier `e2e/`) | 1.63 |
| Déploiement frontend | Vercel | — |
| Déploiement backend | Docker / Docker Compose | — |

---

## Architecture

```
mon-petit-atelier/
├── back/
│   └── src/main/java/com/monpetitatelier/
│       ├── config/         # Configuration Spring (Security, CORS, intercepteurs modules)
│       ├── controller/     # 28 contrôleurs REST
│       ├── service/        # Logique métier (~28 services)
│       ├── entity/         # Entités JPA (25+ tables, héritent de BaseEntity)
│       ├── repository/     # Spring Data JPA repositories
│       ├── dto/            # Request / Response DTOs (séparés)
│       ├── security/       # JWT, filtres, UserDetails, @RequiresModule, GarageAccessValidator
│       ├── scheduler/      # Tâches planifiées (rappels, file d'e-mails, expirations, RGPD)
│       └── exception/      # GlobalExceptionHandler, exceptions métier
│
│   └── src/main/resources/
│       ├── db/changelog/changes/   # Migrations Liquibase (001 → 072, 047 absent)
│       └── templates/pdf/          # Templates HTML Thymeleaf pour génération PDF
│
├── front/
│   ├── public-docs/        # Guides HTML publiés sous /docs (+ captures)
│   └── src/app/
│       ├── core/           # Services Angular, modèles, guards, intercepteurs
│       ├── features/       # Modules fonctionnels (14 dossiers)
│       └── shared/         # Composants UI réutilisables
│
├── e2e/                    # Parcours de bout en bout Playwright
├── captures-tool/          # Génération des captures des guides publiés
└── docs/                   # Documentation interne
```

### Modules Angular (features/)

| Module | Description |
|--------|-------------|
| `auth` | Connexion, inscription, reset mot de passe |
| `dashboard` | Tableau de bord adaptatif, « À traiter aujourd'hui », vue journée |
| `clients` | Gestion des clients, archivage, RGPD |
| `vehicles` | Gestion des véhicules, historique unifié, carnet de santé, PV de réception |
| `appointments` | Rendez-vous, messagerie, agenda semaine/jour/liste |
| `quotes` | Devis, signature électronique, PDF |
| `invoices` | Factures, acomptes, export FEC/CSV, suivi impayés |
| `repair-orders` | OR, rapport d'inspection, templates |
| `client-portal` | Espace client self-service complet |
| `settings` | Paramètres atelier, automatisations, journal des e-mails, journal d'activité |
| `admin` | Interface d'administration plateforme + gestion modules |
| `notifications` | Centre de notifications push |
| `mechanic` | Vue dédiée mécanicien |
| `owner` | Vue dédiée propriétaire |

### Composants partagés (shared/components/)

`toast` · `searchable-select` · `modal` · `spinner` · `badge` · `card` · `stat-card` · `empty-state` · `internal-notes` · `command-palette` · `confirm-dialog` · `skeleton-list` · `skeleton-card` · `pwa-install-banner` · `cookie-banner`

---

## Démarrage rapide (Docker)

C'est la voie recommandée : **aucune** installation de Java, Node ou PostgreSQL n'est
nécessaire, et **aucun fichier `.env` n'est à créer**. Tout ce dont la stack locale a besoin
est déjà dans `docker-compose.yml`.

### Prérequis

| Outil | Version | Vérification |
|-------|---------|--------------|
| Docker Engine | 20.10+ | `docker --version` |
| Docker Compose v2 | 2.0+ | `docker compose version` |

Docker Desktop (macOS / Windows) embarque les deux. Sur Linux, installer `docker-ce` et le
plugin `docker-compose-plugin`.

Prévoir de la marge sur le disque : le build télécharge ~160 Mo de dépendances Maven et
~440 Mo de dépendances npm dans des couches intermédiaires, et produit un jar de ~110 Mo.
Compter **2 à 3 Go** au total pour les trois images.

Les ports **4200**, **8081** et **5432** doivent être libres sur la machine.

### Lancement

```bash
git clone <url-du-repo>
cd mon-petit-atelier
docker compose up --build
```

Le premier build est long — il télécharge les dépendances Maven puis npm avant de compiler le
jar Spring Boot et le bundle Angular. Compter une dizaine de minutes selon la connexion et la
machine. Les builds suivants sont bien plus courts grâce au cache Docker.

Ajouter `-d` pour rendre la main (`docker compose up --build -d`), puis suivre les logs avec
`docker compose logs -f`.

### Accès

| Service | URL | Détail |
|---------|-----|--------|
| Application | <http://localhost:4200> | nginx sert le bundle Angular et proxifie `/api` vers le backend |
| API (accès direct) | <http://localhost:8081/api> | utile pour `curl` / Postman |
| Swagger UI | <http://localhost:8081/api/swagger-ui.html> | documentation interactive de l'API |
| Santé du backend | <http://localhost:8081/api/actuator/health> | doit répondre `{"status":"UP"}` |
| PostgreSQL | `localhost:5432` | base `mon_petit_atelier`, `postgres` / `postgres` |

Le front appelle l'API en **URL relative** (`/api`, configuration Angular `docker`) : c'est
nginx qui relaie vers le conteneur `backend`. Il n'y a donc ni CORS ni port à configurer côté
navigateur — et **le port 8081 n'a pas besoin d'être ouvert** pour que l'application marche.

### Comptes de démonstration

Au premier démarrage sur une base vide, le backend applique les migrations Liquibase puis
injecte un jeu de données de démonstration (4 ateliers, avec leurs comptes, clients, véhicules,
rendez-vous, devis, OR et factures, dates relatives au jour du démarrage). Les deux modules
`BOOKING` et `COMMERCIAL` sont activés sur tous les ateliers.

**Mot de passe commun : `Test1234!`**

| Compte | Rôle |
|--------|------|
| `pierre.martin@monpetitatelier.fr` | `GARAGE_OWNER` — Garage Martin & Fils (atelier auto le plus fourni) |
| `francois.dupont@monpetitatelier.fr` | `GARAGE_OWNER` — Auto Service Dupont |
| `cycle@test.com` | `GARAGE_OWNER` — L'Atelier du Cycle |
| `lucas.bernard@monpetitatelier.fr` | `MECHANIC` — Garage Martin & Fils |
| `admin@monpetitatelier.fr` | `ADMIN` plateforme (double authentification : associer une application TOTP à la première connexion) |
| `marie.dupont@email.fr` | `CLIENT` — espace client (`/mon-espace`) |
| `demo@monpetitatelier.fr` | `GARAGE_OWNER` — Garage des Tilleuls, l'atelier de présentation |
| `camille.durand@example.com` | `CLIENT` — espace client de la démo (devis à accepter) |

Le **Garage des Tilleuls** est fait pour présenter l'outil à un atelier : une journée cohérente,
dates relatives au jour du chargement. Contenu et scénario de présentation :
[`docs/10-ATELIER-DE-DEMONSTRATION.md`](docs/10-ATELIER-DE-DEMONSTRATION.md). C'est aussi
l'atelier utilisé pour les captures des guides (`captures-tool/`).

Les ateliers de démonstration sont créés avec l'onboarding terminé : la connexion ouvre
directement le tableau de bord. Un atelier réel, lui, passe par l'assistant de démarrage
(SIRET, prestations, horaires, lien public) à sa première connexion.

Pour parcourir les écrans d'administration sans application TOTP, démarrer le backend avec
`ADMIN_MFA_ENABLED=false` (jamais en production).

### Commandes Docker utiles

```bash
docker compose up --build          # construire puis démarrer (premier lancement)
docker compose up -d               # démarrer en arrière-plan (images déjà construites)
docker compose ps                  # état et santé des 3 conteneurs
docker compose logs -f backend     # suivre les logs du backend (idem frontend / postgres)
docker compose stop                # arrêter sans rien supprimer
docker compose start               # redémarrer après un stop
docker compose restart backend     # redémarrer un seul service
docker compose down                # arrêter et supprimer les conteneurs (les données restent)
docker compose down -v             # ... et supprimer les volumes → base et uploads remis à zéro
docker compose build --no-cache backend   # reconstruire une image en ignorant le cache
docker compose exec backend sh     # ouvrir un shell dans le conteneur backend
```

Après une modification du code, il faut reconstruire l'image concernée : les images embarquent
le code compilé, elles ne montent pas les sources.

```bash
docker compose up --build -d backend    # ou frontend
```

### Base de données

Les migrations **Liquibase s'appliquent automatiquement au démarrage du backend** : il n'y a
aucune commande de migration à lancer. Le schéma est décrit dans
`back/src/main/resources/db/changelog/` et Hibernate est en `ddl-auto: none` — le schéma ne
vient jamais des entités JPA.

```bash
# Ouvrir un psql dans le conteneur
docker compose exec postgres psql -U postgres -d mon_petit_atelier

# Sauvegarder / restaurer
docker compose exec postgres pg_dump -U postgres mon_petit_atelier > sauvegarde.sql
docker compose exec -T postgres psql -U postgres -d mon_petit_atelier < sauvegarde.sql

# Repartir d'une base vierge (données de démo réinjectées au prochain démarrage)
docker compose down -v && docker compose up -d
```

> `docker compose down -v` supprime aussi le volume `backend_uploads` (logos d'atelier et
> photos d'inspection). Utiliser `docker compose down` seul pour ne toucher à rien.

### Ce qui n'est pas actif dans la stack Docker locale

Volontairement, pour que le lancement ne dépende d'aucun compte tiers :

| Fonctionnalité | État | Pour l'activer |
|----------------|------|----------------|
| E-mails (Resend) | désactivés (`MAIL_ENABLED=false`) | `MAIL_ENABLED=true` + `RESEND_API_KEY` dans le bloc `environment` du service `backend` |
| SMS (Twilio) | désactivés | `SMS_ENABLED=true` + les 3 variables `TWILIO_*` |
| Notifications push (VAPID) | inactives (aucune clé) | générer une paire avec `back/scripts/generate-vapid-keys.sh`, puis `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` |
| Sentry | inactif | `SENTRY_DSN` (backend) et `sentryDsn` dans `front/src/environments/environment.prod.ts` |
| Stockage fichiers | disque local, volume `backend_uploads` | `STORAGE_TYPE=s3` + les variables `S3_*` |

Aucune de ces intégrations n'est nécessaire pour parcourir l'application.

### Problèmes courants

| Symptôme | Cause | Solution |
|----------|-------|----------|
| `bind: address already in use` sur 4200 / 8081 / 5432 | un service occupe déjà le port (souvent un PostgreSQL local sur 5432) | arrêter le service, ou changer la partie gauche du mapping dans `docker-compose.yml` (ex. `"5433:5432"`) |
| Le conteneur `frontend` ne démarre pas | il attend que `backend` soit *healthy* (`depends_on: condition: service_healthy`) | patienter ; le backend met 30 à 60 s à démarrer. Vérifier avec `docker compose ps` et `docker compose logs backend` |
| `backend` en boucle de redémarrage, logs `Connection refused` | PostgreSQL pas encore prêt | normalement géré par le healthcheck ; sinon `docker compose restart backend` |
| Build frontend très lent ou qui échoue sur des binaires natifs | un `front/node_modules` construit sur la machine hôte partait dans l'image | `front/.dockerignore` l'exclut désormais ; en cas de doute, `docker compose build --no-cache frontend` |
| Connexion refusée (429) après plusieurs essais | verrouillage du compte : 15 min après 5 mots de passe faux | patienter, ou `UPDATE users SET failed_login_attempts = 0, locked_until = NULL WHERE email = '…';` |
| Écran de connexion OK mais 403 « module non activé » | ateliers créés sans modules (base seedée avant le correctif) | `docker compose down -v && docker compose up -d` pour réinjecter les données de démonstration |
| Modification de code sans effet | les images embarquent le code compilé | `docker compose up --build -d <service>` |
| Modification d'un template e-mail sans effet | les gabarits sont des *text blocks* Java compilés au démarrage | reconstruire le backend |
| Plus d'espace disque après plusieurs builds | couches d'images intermédiaires | `docker system prune -f` |

---

## Lancement sans Docker

Utile pour développer avec rechargement à chaud. Il faut alors installer soi-même :

| Outil | Version |
|-------|---------|
| Java (JDK) | 21 |
| Maven | 3.9+ |
| Node.js | 18+ (testé en 22) |
| PostgreSQL | 14+ (testé en 16) |

> Le dépôt ne contient **pas** de wrapper Maven (`mvnw` est dans `.gitignore`) : utiliser la
> commande `mvn` installée sur le poste.

**1. Base de données**

```bash
createdb mon_petit_atelier      # ou : psql -c 'CREATE DATABASE mon_petit_atelier;'
```

Ou uniquement PostgreSQL via Docker, en gardant le reste en local :

```bash
docker compose up -d postgres
```

**2. Backend** (port 8080, contexte `/api`)

```bash
cd back
mvn spring-boot:run
```

Valeurs par défaut du profil `dev` : `jdbc:postgresql://localhost:5432/mon_petit_atelier`,
utilisateur `postgres`. Pour d'autres identifiants :

```bash
DATABASE_URL=jdbc:postgresql://localhost:5432/mon_petit_atelier \
DATABASE_USERNAME=postgres DATABASE_PASSWORD=postgres \
mvn spring-boot:run
```

Autres commandes utiles : `mvn test` (tests unitaires et d'intégration), `mvn package -DskipTests`.
Les parcours de bout en bout (Playwright) sont dans `e2e/`, voir [e2e/README.md](e2e/README.md).

**3. Frontend** (port 4200)

```bash
cd front
npm ci
npm start        # équivalent de `ng serve` sans CLI Angular globale
```

En mode `ng serve`, le front utilise `front/src/environments/environment.ts`, qui pointe sur
`http://localhost:8080/api` — c'est-à-dire le **backend lancé en local**, pas celui de Docker
(publié sur 8081). Pour faire tourner le front en local contre le backend Docker, il faut soit
publier le backend sur 8080 dans `docker-compose.yml`, soit modifier `apiUrl` dans
`environment.ts`. `CORS_ORIGINS` autorise déjà `http://localhost:4200`.

---

## Déboguer

`docs/09-GUIDE-DEBUG.md` est le mémo complet : points d'arrêt via Docker, via IntelliJ et
via VS Code, niveaux de log, lecture d'une erreur 500, pièges maison.

En bref, pour attacher un débogueur au backend qui tourne dans Docker :

```bash
docker compose -f docker-compose.yml -f docker-compose.debug.yml up -d --build
```

Le port **5005** est alors ouvert (agent JDWP) et les logs applicatifs passent en `DEBUG`.
Il ne reste qu'à créer une configuration *Remote JVM Debug* sur `localhost:5005`.

Le front, lui, se débogue en local (`cd front && npm start`) : l'image Docker sert un
bundle minifié sans *source maps*.

---

## Variables d'environnement

**La stack Docker locale n'en demande aucune** : `docker-compose.yml` fixe lui-même tout ce
qu'il faut, avec des secrets de développement volontairement inoffensifs.

`.env.example` documente la configuration d'un **déploiement** (production ou PaaS type Railway
/ Render) — il n'est pas lu par `docker compose`, qui n'utilise aucune interpolation `${...}`.
Copier `.env.example` en `.env` n'a donc **aucun effet** sur le lancement local, et n'est pas
une étape de ce guide.

### Base de données

| Variable | Description | Défaut |
|----------|-------------|--------|
| `DATABASE_URL` | URL JDBC PostgreSQL (profil `dev`) | `jdbc:postgresql://localhost:5432/mon_petit_atelier` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | Identifiants (profil `dev`) | `postgres` / `password` |
| `JDBC_DATABASE_URL`, `PGUSER`, `PGPASSWORD` | Équivalents du profil `prod` — **obligatoires** | — |

### Sécurité

| Variable | Description | Défaut |
|----------|-------------|--------|
| `JWT_SECRET` | Clé de signature JWT HS512 (≥ 256 bits). En `prod`, le démarrage échoue si la valeur par défaut est conservée | `default-dev-secret…` |
| `FIELD_ENCRYPTION_KEY` | Clé AES-256, **exactement 64 caractères hexadécimaux** (`openssl rand -hex 32`), pour chiffrer VIN / plaque / IBAN / BIC. En `prod`, absente ou mal formée = démarrage refusé | — |
| `JWT_IMPERSONATION_EXPIRATION_MS` | Durée d'une session admin « voir en tant que » | `1800000` (30 min) |
| `ADMIN_MFA_ENABLED` | Double authentification (application TOTP) exigée des comptes ADMIN. Ne pas désactiver en production | `true` |
| `ADMIN_MFA_ISSUER` | Nom affiché dans l'application d'authentification | `Mon Petit Atelier` |
| `CORS_ORIGINS` | Origines autorisées, séparées par des virgules | `http://localhost:4200` |
| `FRONTEND_URL` | URL publique du front (liens des e-mails). Requise en `prod` | `http://localhost:4200` |

### E-mail (Resend), SMS (Twilio), Push, Stockage, Monitoring

| Variable | Description | Défaut |
|----------|-------------|--------|
| `MAIL_ENABLED` / `RESEND_API_KEY` / `MAIL_FROM` | Envoi d'e-mails transactionnels | `false` / — / `noreply@monpetitatelier.com` |
| `SMS_ENABLED` / `TWILIO_ACCOUNT_SID` / `TWILIO_AUTH_TOKEN` / `TWILIO_FROM_NUMBER` | SMS de confirmation, rappel J-1 et véhicule prêt | `false` |
| `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` / `PUSH_SUBJECT` | WebPush. Sans clés, les notifications push sont inactives (et le démarrage échoue en `prod`) | — |
| `STORAGE_TYPE` / `UPLOAD_DIR` / `S3_*` | `local` (disque) ou `s3` (AWS, Cloudflare R2, MinIO…) | `local` / `uploads` |
| `SENTRY_DSN` | Monitoring d'erreurs backend (front : `environment.prod.ts`) | — |
| `APP_FEATURES_SEED_ENABLED` / `SEED_PASSWORD` | Jeu de démonstration. `true` hors prod ; en prod, exige `SEED_PASSWORD` et crée aussi deux comptes `ADMIN` plateforme | `true` (hors prod) |
| `APP_FEATURES_DB_RESET_ENABLED` / `APP_ADMIN_DB_RESET_PASSWORD` | Endpoint de réinitialisation. **À laisser à `false` en production** | `false` |
| `GEOCODING_ENABLED` / `GEOCODING_BASE_URL` | Position GPS des ateliers depuis leur adresse (Géoplateforme IGN, sans clé). Le serveur doit pouvoir joindre `data.geopf.fr` | `true` |
| `AUDIT_RETENTION_YEARS` / `AUDIT_LOGIN_RETENTION_DAYS` | Conservation du journal d'audit : actions métier / traces de connexion | `6` / `365` |
| `RATE_LIMIT_ENABLED` | Limiteur de débit par IP. À ne couper que pour un test de charge | `true` |
| `DEMO_SANDBOX_ENABLED` | Bouton « Essayer sans inscription » de la landing : un atelier d'essai par visiteur (copie du Garage des Tilleuls), sans aucun envoi réel, supprimé au bout de `DEMO_SANDBOX_LIFETIME_HOURS` (24). Limites : `DEMO_SANDBOX_MAX_PER_IP` (3 par jour) et `DEMO_SANDBOX_MAX_ACTIVE` (200) | `false` |
| `ADMIN_NOTIFICATION_EMAIL` | Adresse prévenue à chaque demande d'ouverture d'atelier (formulaire d'inscription). Vide : aucune alerte | `valentin.bertho@gmail.com` |

La liste complète et commentée se trouve dans `.env.example`.

### Exploitation : sauvegardes et surveillance

**Sauvegardes** (`.github/workflows/backup-db.yml`) : chaque nuit, la base est sauvegardée (format
`pg_dump` custom, contrôle des tables), chiffrée (gpg AES-256) et envoyée sur Backblaze B2, avec
les fichiers envoyés (photos, logos) quand le stockage est S3. Le 1ᵉʳ de chaque mois, la dernière
sauvegarde est restaurée dans un PostgreSQL vierge et interrogée. Tout échec ouvre une issue
« Sauvegarde en échec ». Secrets GitHub : `DATABASE_URL`, `B2_KEY_ID`, `B2_APPLICATION_KEY`,
`B2_BUCKET`, `B2_ENDPOINT`, `BACKUP_PASSPHRASE` et, en stockage S3, `S3_ENDPOINT`, `S3_BUCKET`,
`S3_ACCESS_KEY`, `S3_SECRET_KEY`. **Conserver `BACKUP_PASSPHRASE` aussi hors de GitHub** (gestionnaire
de mots de passe) : sans elle, aucune archive ne se relit.

Restaurer à la main :

```bash
gpg --decrypt base-AAAA-MM-JJ.dump.gpg > base.dump
pg_restore --no-owner --no-privileges -d "$DATABASE_URL" base.dump
```

**Surveillance de disponibilité** : à configurer chez un service externe (BetterStack Uptime, qui
reçoit déjà les journaux) — une sonde par minute sur `https://<api>/api/actuator/health` (doit
répondre 200 et `"status":"UP"`) et une sur la page d'accueil du front. GitHub Actions ne convient
pas : ses déclenchements planifiés ont des heures de retard.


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
| `GarageActivityController` | `/garages/{id}/activity` | — (gérant) |
| `MechanicController` | `/garages/{id}/mechanics` | — (gérant) |
| `ClientPortalController` | `/client-portal` | — |
| `AdminController` | `/admin` | — (ADMIN only) |

### Statuts métier

| Entité | Cycle de vie |
|--------|-------------|
| `Appointment` | `PENDING → CONFIRMED → IN_PROGRESS → COMPLETED / CANCELLED / NO_SHOW` |
| `Quote` | `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED / CANCELLED` |
| `Invoice` | `DRAFT → ISSUED → PAID / PARTIALLY_PAID / OVERDUE / CANCELLED` |
| `RepairOrder` | `DRAFT → IN_PROGRESS → WAITING_PARTS → COMPLETED → INVOICED`, ou `CANCELLED` |

### Migrations Liquibase

Migrations numérotées dans `back/src/main/resources/db/changelog/changes/` (001 → 072, le 047 est volontairement absent). Chaque changement de schéma fait l'objet d'un fichier YAML distinct, référencé dans `db.changelog-master.yaml`.

---

## API

**Authentification :** le front s'appuie sur le seul cookie httpOnly `jwt` (et `refresh_token` pour `POST /auth/refresh`). L'en-tête `Authorization: Bearer <jwt>` reste accepté pour les clients d'API, les tests e2e et le test de charge : le jeton est aussi renvoyé dans le corps de la réponse de connexion. Toutes les routes sont authentifiées sauf `/public/**` et les routes publiques de `/auth/**`.

**Codes de retour notables :**

| Code | Cas |
|------|-----|
| `200` | Lecture ou mise à jour |
| `201` | Création |
| `204` | Suppression |
| `400` | Validation échouée |
| `401` | Non authentifié, session expirée, code de double authentification refusé |
| `403` | Accès refusé (rôle insuffisant, module désactivé, ou ressource d'un autre atelier) |
| `404` | Ressource introuvable |
| `409` | Conflit (contrainte d'intégrité, modification concurrente) |
| `429` | Rate limit dépassé, ou compte verrouillé (en-tête `Retry-After`) |

**Documentation Swagger :** `http://localhost:8081/api/swagger-ui.html` avec la stack Docker, `http://localhost:8080/api/swagger-ui.html` avec un backend lancé en local.

---

## Rôles et permissions

| Rôle | Description |
|------|-------------|
| `ADMIN` | Supervision plateforme, gestion ateliers/modules, statistiques globales, « voir en tant que ». Double authentification obligatoire |
| `GARAGE_OWNER` | Gestion complète de son atelier : clients, véhicules, OR, devis, factures, paramètres, mécaniciens, journal d'activité |
| `MECHANIC` | Rendez-vous, OR, inspections, PV de réception, clients et véhicules de son atelier. Ni factures, ni paramètres, ni montants (API : 403 ou valeurs `null`) |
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
| Facture électronique | PDF/A-3B Factur-X, profil EN 16931, pour toute facture et tout avoir émis ; mentions 2027 (SIREN/TVA du client, catégorie d'opération, TVA sur les débits). Transmission par plateforme agréée : hors périmètre |
| Médiateur de la consommation (L616-1) | Exigé pour émettre une facture |
| Franchise en base de TVA (293 B CGI) | TVA masquée sur les PDF, mention ajoutée |
| Journal d'audit | Actions métier conservées 6 ans, traces de connexion 1 an |

### RGPD
| Fonctionnalité | Implémentation |
|----------------|----------------|
| Consentement granulaire | 5 types : emails transactionnels, marketing, push, SMS, analytics + date/IP/user-agent |
| Registre des consentements | Table `consent_history` + PDF téléchargeable |
| Droit à l'oubli (Art. 17) | `GdprService.anonymizeClient()` : anonymisation complète, suppression fichiers |
| Portabilité (Art. 20) | Export JSON des données personnelles depuis le portail client |
| Retrait consentement (Art. 7) | Reset global des consentements depuis le portail |
| Opt-out e-mail | Lien de désinscription dans chaque rappel et relance, honoré par tous les envois non contractuels |
| Rétention automatique | Scheduler quotidien 01h30 : purge des données expirées |
| Conservation comptable | Devis, factures et OR conservés avec client anonymisé |
| Chiffrement au repos | AES-256-GCM sur VIN, plaques, IBAN, BIC |

---

## Documentation

### Publié avec l'application

Ces guides et leurs captures sont copiés dans le build front (`front/angular.json` → `assets`)
et servis sous `/docs`. Ils sont donc **publiquement accessibles** : n'y mettre aucune information interne.

| Fichier | Contenu |
|---------|---------|
| `front/public-docs/onboarding.html` | Guide de démarrage pour le gérant (lié depuis le tableau de bord) |
| `front/public-docs/guide.html` | Manuel d'utilisation complet (lié depuis le tableau de bord) |
| `front/public-docs/presentation.html` | Présentation produit (liée depuis l'écran de connexion) |
| `front/public-docs/demarrage.html` | Mémo de démarrage de deux pages A4, à laisser à un atelier après une démonstration (bouton « Imprimer / PDF ») |
| `front/public-docs/captures/` | Captures utilisées par les trois guides, régénérées par `captures-tool/` (`captures/README.md` : la liste des captures utilisées, à ne pas dépasser) |
| `front/public-docs/shared/` | Feuille de style et script communs aux guides |

### Interne au dépôt

| Fichier | Contenu |
|---------|---------|
| `CLAUDE.md` | Référence persistante pour les sessions de développement IA — tient l'historique des versions |
| `CLAUDE_DESIGN.md` | Design system frontend : tokens CSS, composants, règles UI |
| `docs/01-PRESENTATION-PRODUIT.md` | Vue d'ensemble produit |
| `docs/02-FICHE-FONCTIONNALITES.md` | Liste exhaustive des fonctionnalités |
| `docs/03-SPECIFICATIONS-TECHNIQUES.md` | Spécifications techniques détaillées |
| `docs/05-PRESENTATION-COMMERCIALE.md` | Argumentaire commercial |
| `docs/06-GUIDE-ONBOARDING.md` | Parcours de prise en main du gérant |
| `docs/08-AUDIT-PRODUIT-UX-METIER.md` | Audit produit / UX / métier dérivé du code (août 2026, historique : la plupart des points sont traités) |
| `docs/09-GUIDE-DEBUG.md` | Mémo de débogage : Docker, IntelliJ, VS Code |
| `e2e/README.md` | Parcours de bout en bout Playwright : lancement et mode d'emploi |
| `captures-tool/README.md` | Régénération des captures des guides publiés |
| `docs/BROCHURE-COMMERCIALE.md` | Brochure illustrée (source des captures : `docs/CAPTURES PRODUIT/`) |

Ces documents forment aussi un site MkDocs privé, avec la roadmap, les décisions, les audits et la
fiche d'exploitation (`docs/pilotage/`, `docs/technique/`). Lecture en local uniquement :

```bash
pip install -r mkdocs-requirements.txt
mkdocs serve   # http://127.0.0.1:8000
```

---

## Licence

Projet privé — tous droits réservés.
Contact : Valentin BERTHO — valentin.bertho@gmail.com
