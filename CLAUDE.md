# CLAUDE.md — Référence persistante du projet Mon Petit Atelier

> Ce fichier sert de contexte permanent pour les sessions de développement assistées par IA.
> Il doit être fourni en début de session pour que l'assistant soit immédiatement opérationnel.

---

## 1. Contexte du projet

### Description

**Mon Petit Atelier** est une application SaaS B2B de gestion complète pour garages automobiles indépendants. Elle centralise toutes les opérations du quotidien du garagiste : rendez-vous en ligne, ordres de réparation (OR), devis, facturation PDF, gestion des clients et véhicules, portail client self-service, et communications automatisées par e-mail.

### Objectifs principaux

- Remplacer les outils fragmentés (Excel, papier, agenda physique) par une solution unique et moderne
- Permettre aux clients de réserver en ligne 24h/24 via lien public ou QR code
- Automatiser les communications (rappels, confirmations, devis, factures)
- Fournir un tableau de bord financier en temps réel au gérant
- Respecter le RGPD (consentement, droit à l'oubli, anonymisation)

### Cible utilisateur

- **Propriétaire de garage** (rôle `GARAGE_OWNER`) : utilisateur principal, gère tout depuis le back-office
- **Mécanicien** (rôle `MECHANIC`) : accès limité à sa vue de travail quotidien
- **Client du garage** : accès via portail client sécurisé (lien magique, pas de mot de passe)
- **Admin plateforme** (rôle `ADMIN`) : supervision globale, gestion des garages

### Stack technique

| Couche | Technologie | Version |
|---|---|---|
| Backend | Spring Boot | 3.2.2 |
| Langage backend | Java | 21 |
| Frontend | Angular (standalone components) | 21.2 |
| Langage frontend | TypeScript | 5.9 |
| Base de données | PostgreSQL | 14+ |
| Migrations DB | Liquibase (YAML) | — |
| Authentification | JWT HS512 + Magic Links | — |
| PDF | iTextPDF + OpenHtmlToPDF | 7.2.5 / 1.0.10 |
| E-mail | Resend (via Spring Mail SMTP) | — |
| Documentation API | Springdoc OpenAPI / Swagger | 2.3.0 |
| Déploiement frontend | Vercel | — |
| Déploiement backend | Docker / Docker Compose | — |
| ORM | Spring Data JPA + Hibernate | — |
| Mapping | MapStruct + Lombok | — |

### Architecture

```
mon-petit-atelier/
├── back/src/main/java/com/monpetitatelier/
│   ├── controller/     # ~20 contrôleurs REST
│   ├── service/        # Logique métier (~24 services)
│   ├── entity/         # Entités JPA (23 tables, héritent de BaseEntity)
│   ├── repository/     # Spring Data JPA repositories
│   ├── dto/            # Request / Response DTOs (séparés)
│   ├── security/       # JWT, filtres Spring Security, UserDetails
│   ├── scheduler/      # Tâches planifiées (rappels, expirations)
│   └── exception/      # GlobalExceptionHandler, exceptions métier
│
├── back/src/main/resources/
│   └── db/changelog/changes/  # Migrations Liquibase (001 → 017+)
│
├── front/src/app/
│   ├── core/           # Services Angular, modèles, guards, intercepteurs
│   ├── features/       # Modules fonctionnels (14 dossiers)
│   └── shared/         # Composants UI réutilisables
│
└── docs/               # Documentation projet
```

### Modules Angular (features/)

`auth`, `dashboard`, `clients`, `vehicles`, `appointments`, `quotes`, `invoices`, `repair-orders`, `client-portal`, `settings`, `admin`, `notifications`, `mechanic`, `owner`

### Composants partagés (shared/components/)

`toast`, `searchable-select`, `modal`, `spinner`, `badge`, `card`, `stat-card`, `empty-state`, `internal-notes`, `pwa-install-banner`, `cookie-banner`

---

## 2. Principes de développement

### Conventions backend (Java / Spring Boot)

- **Entités** : toujours hériter de `BaseEntity` (contient `id`, `createdAt`, `updatedAt`) — ne pas redéclarer ces champs dans l'entité
- **Migrations Liquibase** : chaque nouvelle table ou colonne = un nouveau fichier YAML numéroté dans `changes/`. Déclarer `createdAt` et `updatedAt` explicitement dans le changeset si la table les utilise. Ne pas oublier d'ajouter l'include dans `db.changelog-master.yaml`
- **DTOs** : toujours annoter les Request DTOs avec `@JsonIgnoreProperties(ignoreUnknown = true)` pour éviter les erreurs 400 si le front envoie des champs supplémentaires
- **Lombok** : utiliser `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` sur les entités et DTOs
- **Validation** : utiliser les annotations Jakarta (`@NotBlank`, `@NotNull`, `@Min`, `@Email`) sur les Request DTOs, activées par `@Valid` dans le contrôleur
- **Sécurité** : toutes les routes sont sécurisées par JWT sauf les routes publiques explicites (`/public/**`, `/auth/**`)
- **Emails** : les templates HTML sont des Java text blocks dans `EmailService.java` — un redémarrage du serveur est nécessaire après modification pour que les changements prennent effet
- **Statuts métier** : utiliser des enums Java pour tous les statuts (`QuoteStatus`, `AppointmentStatus`, `InvoiceStatus`, etc.)

### Conventions frontend (Angular / TypeScript)

- **Standalone components** : tous les composants Angular sont `standalone: true` — toujours déclarer les dépendances dans le tableau `imports[]` du composant
- **Injection de dépendances** : utiliser le pattern `inject()` (pas le constructeur) : `private service = inject(MyService)`
- **Formulaires** : `ReactiveFormsModule` pour les formulaires complexes, `FormsModule` pour les bindings simples (`ngModel`)
- **Gestion d'état** : pas de state manager global (pas de NgRx). Les composants chargent leurs données en `ngOnInit()` via leurs services
- **Toast notifications** : toute action utilisateur (création, mise à jour, suppression, erreur) doit afficher un toast via `ToastService.success()` / `ToastService.error()`. Ne jamais utiliser `alert()` ou `confirm()` sauf pour les confirmations de suppression
- **Dropdown client** : utiliser `SearchableSelectComponent` (`app-searchable-select`) pour toute sélection de client dans les formulaires
- **Styles** : SCSS par composant (`.component.scss`). Pas de styles globaux sauf `styles.scss`

### Style de code général

- **Lisibilité avant performance** : code clair et explicite > code compact illisible
- **Pas d'over-engineering** : ne pas créer d'abstractions pour un usage unique. Trois lignes similaires valent mieux qu'une abstraction prématurée
- **Pas de features fantômes** : implémenter exactement ce qui est demandé, pas plus
- **Pas de commentaires évidents** : commenter uniquement ce qui n'est pas auto-explicite
- **Nommage en anglais** dans le code (variables, méthodes, classes), **libellés en français** dans l'UI

---

## 3. Façon de collaborer

### Style de réponse

- **Concis par défaut** : répondre directement, sans préambule ni récapitulatif inutile. Aller droit au but
- **Détaillé si demandé** : si la question est complexe ou si je demande une explication, fournir contexte + raisonnement
- **Code toujours complet** : si du code est fourni, il doit être immédiatement utilisable, pas pseudo-code
- **Pas de répétition** : ne pas reformuler ma demande avant de répondre

### Proposer des améliorations

- **Signaler** (sans forcer) si une approche demandée crée un problème technique, une dette, ou un risque de sécurité
- **Proposer une alternative** uniquement si elle est clairement supérieure et que la différence est significative
- **Ne pas refactoriser** le code autour de ce qui est demandé sauf si explicitement sollicité

### Structure des réponses

- Pour les implémentations : **code d'abord**, explication courte ensuite si nécessaire
- Pour les bugs : **cause identifiée → correctif** (pas de longue théorie)
- Pour les migrations/configurations : indiquer clairement les fichiers touchés et l'ordre d'exécution si pertinent
- Utiliser des chemins de fichiers précis (`path/to/file.ts:ligne`) pour référencer le code

---

## 4. Règles spécifiques

### Toujours faire

- Utiliser `ToastService` pour tout feedback utilisateur (succès et erreur)
- Annoter les DTOs backend avec `@JsonIgnoreProperties(ignoreUnknown = true)`
- Créer un nouveau fichier de migration Liquibase pour chaque changement de schéma
- Ajouter l'include du nouveau changeset dans `db.changelog-master.yaml`
- Vérifier que `BaseEntity` n'est pas redéclaré dans les nouveaux changesets Liquibase
- Déclarer tous les imports dans le tableau `imports[]` des standalone components Angular
- Utiliser `inject()` pour l'injection de dépendances Angular
- **Incrémenter la version à chaque session de développement** : `front/package.json` (semver `MAJOR.MINOR.PATCH`) et `back/pom.xml` (`MAJOR.MINOR.PATCH-SNAPSHOT`) — et mettre à jour la section "État actuel" dans ce fichier

### Ne jamais faire

- Utiliser `alert()` ou `confirm()` pour les notifications (sauf les `confirm()` de suppression)
- Créer des composants Angular avec `standalone: false`
- Modifier le schéma de base de données directement — toujours passer par Liquibase
- Ajouter des dépendances npm ou Maven sans le mentionner explicitement
- Ignorer les statuts métier — vérifier les transitions d'état autorisées dans les services
- Envoyer des données sensibles (JWT, mots de passe) dans des logs

### Conventions de nommage importantes

| Élément | Convention |
|---|---|
| Entités JPA | `PascalCase`, suffixe descriptif (ex: `GarageService`, `WorkshopCatalogItem`) |
| DTOs Request | `XxxRequest.java` |
| DTOs Response | `XxxResponse.java` |
| Services Angular | `xxx.service.ts` dans `core/services/` |
| Composants Angular | `xxx.component.ts/html/scss` dans `features/xxx/` |
| Enums Java | `SCREAMING_SNAKE_CASE` |
| Migrations Liquibase | `NNN-description-courte.yaml` (numéro à 3 chiffres) |

### Gestion des statuts métier

| Entité | Statuts | Transitions autorisées |
|---|---|---|
| `Quote` | `DRAFT → SENT → ACCEPTED / REFUSED / EXPIRED` | Modification uniquement en `DRAFT` |
| `Appointment` | `PENDING → CONFIRMED → COMPLETED / CANCELLED` | — |
| `Invoice` | `DRAFT → SENT → PAID / CANCELLED` | — |
| `RepairOrder` | `OPEN → IN_PROGRESS → COMPLETED / CANCELLED` | — |

---

## 5. Contexte évolutif

> Cette section est mise à jour au fil du temps pour refléter l'état actuel du projet.

### État actuel (décembre 2026 — v0.113.1 / frontend 1.113.1)

- Application fonctionnelle en production (Vercel + Docker)
- Migrations Liquibase appliquées (001 → 093, le 047 est volontairement absent)
- Toutes les fonctionnalités core implémentées
- **Préparation bêta ouverte** : vagues 0 et 1 livrées, plus les correctifs bloquants issus de
  l'audit produit (`docs/08-AUDIT-PRODUIT-UX-METIER.md`). Reste à traiter avant ouverture :
  régénérer la paire VAPID (la clé publique est aussi écrite dans
  `push-notification.service.ts`), corriger le secret `S3_ENDPOINT` des sauvegardes
- Vagues 2 et 3 toujours à traiter (vue journée, multi-établissement)

### Dernières évolutions significatives

- **Quatre défauts du ré-audit du 26/12 (v0.113.1 / frontend 1.113.1)** :
  - FIX : dans « Ma page », l'aperçu collant recouvrait « À partager, à imprimer » en bas de page. Un élément
    collant s'arrête au bord de toute la grille, pas de sa ligne : ce bloc est sorti de `.mp-grid`
  - FIX : la fiche facture affichait « Signature numérique horodatée » près d'un QR code qui ne contenait que
    le numéro. Encadré retiré (écran seulement, le PDF n'a jamais porté cette mention)
  - FIX : une page quittée avant la fin de la réponse (`ClientAbortException`) comptait comme une erreur 500 dans
    `server_errors` et pouvait déclencher l'alerte d'incident
  - FIX : « Aujourd'hui » débordait de son bouton sur téléphone (planning du mécanicien et des mécaniciens)
  - TESTS : `ClientAbortTest` (2), `my-page.component.spec.ts` (+1). Aucune migration, aucune dépendance ajoutée

- **Attestation du logiciel de caisse générée par l'application (v0.113.0 / frontend 1.113.0)** :
  - CONTEXTE : la loi de finances 2026 (art. 125, depuis le 21/02/2026) a rétabli l'attestation individuelle de
    l'éditeur (modèle BOI-LETTRE-000242). Anne a demandé le 26/12 de tout préparer, SIREN donné plus tard
  - PAGE (`features/settings/cash-attestation/`, `/settings/encaissements/attestation`, gérant) : les deux volets
    du modèle sur une page A4 à imprimer. Volet 1 : éditeur (`core/legal/publisher.ts`, nouveaux champs
    `signatory`, `signatoryTitle`, `signatureCity`, `signatureImage`), version du module et date de mise sur le
    marché (`core/legal/cash-module.ts`), périmètre couvert et non couvert. Volet 2 : fiche de l'atelier, date
    d'ouverture de son journal ; l'atelier signe
  - CACHÉE tant que `canIssueCashAttestation()` est faux (société et signataire non renseignés) : aujourd'hui
    rien n'apparaît aux ateliers. Version du module sans date dans `CASH_MODULE_RELEASES` : rien de proposé
  - API : `CashJournalResponse.moduleVersion` (`CashJournalService.MODULE_VERSION`)
  - TESTS : `cash-attestation.component.spec.ts` (3), `CashJournalTest` (+1 assertion). Aucune migration,
    aucune dépendance ajoutée. Texte à comparer avec le PDF officiel avant la première remise

- **Fiabilité de l'audit du 26/12 : rappels réparés, doublons, alerte, hors ligne (v0.112.0 / frontend 1.112.0)** :
  - CONTEXTE : audit concurrents et fiabilité du 26/12 (`/mnt/project-files/audit-concurrents-26-12/`), points 0, 1, 3, 4, 7
    et 8 choisis par Anne le 26/12
  - FIX (point 0) : **les rappels de contrôle technique, d'entretien et d'expiration de devis échouaient chaque jour en
    production depuis au moins le 27/11** (`LazyInitializationException` sur le client : `ReminderScheduler` lisait hors
    transaction, `open-in-view` coupé). Chaque élément est relu et traité dans sa propre transaction (`runInTransaction`),
    un échec n'arrête plus la boucle. `ReminderTransactionTest` (vraie base H2) reproduisait l'erreur ; les tests simulés ne la
    voyaient pas. Au premier passage, les véhicules dont l'échéance est dans la fenêtre reçoivent leur rappel (rattrapage)
  - ALERTE (point 3) : un échec de tâche planifiée est inscrit dans `server_errors` (statut 0, méthode `TACHE`, route = nom
    de la tâche en français, `ServerErrorRecorder.TASK_METHOD`). `ErrorAlertService` envoie l'e-mail dès le premier échec de
    tâche (« Tâche planifiée en échec ») ; le seuil des erreurs 500 ne les compte pas. Le cockpit les compte dans les erreurs
  - DOUBLONS (point 1) : `DuplicateSubmissionFilter` (après Spring Security) sur les `POST` et `PATCH` sous `/garages/`,
    hors envoi de fichiers : empreinte SHA-256 du compte, de la méthode, de l'adresse et du contenu. Le même envoi dans les
    30 s reçoit la réponse du premier (en-tête `X-Duplicate-Submission`), et attend s'il est en cours. Seules les réponses
    2xx en JSON sont gardées. Table `request_replays` (migration 092), purgée après un jour. Vérifié : deux accueils rapides
    simultanés = un client, un OR ; deux acomptes identiques = un règlement. **Limite voulue** : deux règlements identiques
    (même montant, même mode) saisis à moins de 30 s d'écart n'en font qu'un
  - CONFORMITÉ (point 4) : coordonnées de l'éditeur dans un seul fichier, `front/src/app/core/legal/publisher.ts`, lu par les
    mentions légales, la politique de confidentialité et l'accord de sous-traitance (champ vide = ligne absente). Date de mise
    sur le marché du module d'encaissement (22/12/2026) reportée dans `docs/technique/encaissements.md`. **Reste** : forme,
    SIREN, adresse, n° de TVA après l'immatriculation, puis signer l'attestation
  - SIMPLICITÉ (point 7) : trois réglages lus nulle part supprimés (migration 093 : `appointment_confirmation_email`,
    `appointment_cancellation_suggest_slots`, `quote_auto_send_on_creation`). Relances d'impayé : un seul interrupteur
    (les quatre colonnes restent). Paramètres : modèles de messages, d'OR et de contrôle repliés sous « Avancé »
  - HORS LIGNE (point 8) : `dataGroups` retirés de `ngsw-config.json` (leurs adresses n'étaient pas celles de l'API). Les OR
    en cours (liste, page 1, et fiches ouvertes) sont copiés dans `localStorage` (`mpa-offline-or:<atelier>`, la journée
    seulement, effacés à la déconnexion, `core/offline-repair-orders.ts`) et relus en lecture seule quand le réseau manque
    (bandeau « Pas de réseau : copie de 14:32 »)
  - TESTS : `ReminderTransactionTest` (3), `DuplicateSubmissionTest` (4), `ErrorAlertQueryTest` (+1), `offline-repair-orders.spec.ts`
    (3), `repair-order.service.spec.ts` (2). 709 tests backend, 164 front. Aucune dépendance ajoutée

- **La devanture : la façade dessinée de chaque garage (v0.111.0 / frontend 1.111.0)** :
  - CONTEXTE : lot 2 (P6 à P9) de l'audit de la page publique du 23/12, choisi par Anne le 23/12
  - DESSIN (`core/facade/facade.mjs`, module JavaScript sans dépendance, typé par `facade.d.mts`) : le même code sert à la page, à
    « Ma page », aux impressions, à la landing **et à la fonction Vercel**. 3 bâtiments, 4 enseignes, 1 à 3 portes, vitrine pour un
    atelier vélo, toits selon la région. Rien de réglé : `defaultFacade` propose toujours la même façade au même nom et code postal.
    La largeur des enseignes vient de tables de chasses (pas de mesure dans le navigateur) : changer de police = refaire la table
  - PAGE DU GARAGE : façade (ou photo) en tête, portes selon les horaires, nuit selon l'heure de Paris (`core/facade/sky.ts`),
    guirlande du 1er décembre au 6 janvier, ardoise « Prochaine place » (prestation la plus courte). Boutons à la couleur de
    l'enseigne : exception voulue à l'orange, cette page seulement (`CLAUDE_DESIGN.md`)
  - « MA PAGE » (`features/my-page/`, `/ma-page`, gérant) : façade ou photo, logo, présentation, certifications, lien et QR code, avec
    aperçu en direct. Ces champs ont quitté Paramètres > Informations. `PUT /garages/{id}/public-page` (`OWNER_OF_GARAGE`) :
    contrairement à `PUT /garages/{id}`, un champ vide efface. Impressions A4 : affiche du comptoir et panneau de prix
    (`/ma-page/imprimer/affiche|prix`), ce dernier avec le taux horaire et sa base de calcul (arrêté du 27 mars 1987)
  - LIEN PARTAGÉ : `front/api/garage-image.js` rend la façade en PNG 1200×630 (`/api/garage-image?slug=…&v=…`, `v` change avec le
    dessin, polices dans `api/_fonts`). La photo passe avant. En cas d'échec : image de Mon Petit Atelier
  - LANDING : « Voyez votre garage en ligne, avant de vous inscrire » (`landing/your-garage.component`, `/#votre-garage`), puis
    `/inscription?nom=…&type=…` prérempli. Rien n'est envoyé ni enregistré avant l'inscription
  - MODÈLE : migration 091, `garages.facade_*` (`Facade`, `@Embeddable`), couleurs contrôlées en `#RRGGBB`
  - DÉPENDANCE AJOUTÉE (front, fonction Vercel seulement) : `@resvg/resvg-js` 2.6.2 (MPL-2.0), SVG vers PNG. Polices ajoutées (OFL et
    Apache 2.0) : Big Shoulders Display, Limelight, Yellowtail
  - TESTS : `PublicPageTest` (5), `facade.spec.ts` (8), `my-page.component.spec.ts` (4), `garage-page.component.spec.ts` (4),
    `api/_garage-image.test.js` (2). 701 tests backend, 159 front, 10 `test:api`, 6 parcours e2e
  - LIMITES : image partagée pas vue dans un vrai WhatsApp ; panneau de prix à relire par chaque garage (la loi ne se limite pas à
    ces lignes)

- **Page publique et réservation réparées (v0.110.0 / frontend 1.110.0)** :
  - CONTEXTE : lot 1 (P1 à P5) de l'audit de la page publique du 23/12, choisi par Anne le 23/12
    (« Réparer, puis la façade dessinée »). Lot 2 (façade dessinée, P6 à P9) à suivre
  - CLIENT CONNU : une plaque déjà au garage sous un autre e-mail (ou sans e-mail) faisait refuser la
    réservation (409), et le second essai disait « déjà confirmée » sans rendez-vous. Le rendez-vous est
    pris (`OnlineBookingService`, page publique et espace client), le véhicule reste sur sa fiche et la
    personne ne revoit que ce qu'elle a tapé (`appointments.declared_vehicle`)
  - RAPPROCHEMENT : `<app-booking-match>` sur la fiche du rendez-vous (« Déjà client chez vous ? », même
    véhicule ou même téléphone). Le gérant réunit les fiches ou passe le véhicule au nouveau
    propriétaire (`BookingMatchService`, `/appointments/{id}/client-match`). Jamais d'office. Deux
    fiches avec des factures émises ne se réunissent pas. Nouvelle table avec un `client_id` :
    l'ajouter à `CLIENT_TABLES`
  - RIEN NE SE PERD : saisie gardée une heure (`localStorage` `mpa-booking:<slug>`, coordonnées retirées
    une fois le rendez-vous pris), bandeau « Reprendre » sur la page du garage. Confirmation rejouable
    (`slot_reservations.appointment_id`), 5 essais de code, code expiré redemandé sans ressaisie (410).
    Le bouton de l'e-mail remplit le code, même sur un autre appareil (`/book/otp#t=…&c=…`, retiré de
    l'adresse par le script en tête d'`index.html`)
  - HORAIRES VRAIS (`core/opening-hours.ts`) : ouvert ou fermé en ce moment, fermetures à venir.
    **Un atelier est fermé les jours fériés**, sauf ceux cochés dans Paramètres > Fermetures
    (`garages.worked_holidays`, `util/PublicHoliday`) : aucun créneau n'y est proposé. Sans place libre :
    téléphone du garage
  - GOOGLE, WHATSAPP : `front/api/garage-page.js` (fonction Vercel, robots seulement, par
    `vercel.json`) remplace le bloc `<!-- seo -->` d'`index.html` par le nom, la ville, le métier, l'image
    et les horaires du garage. Garages au sitemap (`/sitemap-garages.xml`), hors essais et démonstration.
    `vercel.json` existe à la racine et dans `front/` : les garder identiques
  - PAGE LÉGÈRE : 43 fichiers et 448 Ko au lieu de 160 et 979. Carte Google remplacée par « Itinéraire »,
    polices servies par le site (`assets/fonts`, licences OFL), `core/area-preloading.ts` ne précharge que
    l'espace de la personne. Impression en deux pages
  - MODÈLE : migration 090. Politique de confidentialité mise à jour
  - TESTS : `OnlineBookingTest` (8), `BookingMatchTest` (6), `npm run test:api` (7, en CI), cinq nouvelles specs front.
    694 tests backend, 142 front, 6 parcours e2e. Aucune dépendance ajoutée
  - LIMITES : pas vérifié sur un vrai iPhone ni dans un vrai aperçu WhatsApp. Un atelier `MULTI` demande
    toujours une plaque pour un vélo en réservation en ligne

- **Nouveau design, les 20 changements de l'audit (v0.109.0 / frontend 1.109.0)** :
  - CONTEXTE : audit de design du 22/12 (rapport et maquettes, propositions D1 à D20), Anne a demandé
    le 23/12 « Fais tous les changements puis fusionne ». Charte : section 0 de `CLAUDE_DESIGN.md`
  - CHARTE (`styles.scss`, plus de 60 SCSS) : Bricolage/Geist seules (Poppins et Inter retirées), sept
    tailles, gris Tailwind remplacés par les couleurs du thème, ombres retirées des blocs
    (`--shadow-pop` pour ce qui flotte), rayons 4/8/12/16, boutons 40 px (secondaire blanc bordé), cinq
    couleurs d'état (« En cours » bleu partout, « Envoyé » et « Annulé » neutres, plus de violet), orange
    réservé à l'action (36 prix, heures, numéros repassés en encre), capitales espacées retirées
  - ACCUEIL : « L'atelier aujourd'hui » en trois colonnes « À l'accueil / Sur le pont / Prêt à rendre ».
    `GET /dashboard/day-overview` renvoie aussi `readyRepairOrders` (OR terminés depuis moins de
    7 jours, pas facturés). Un seul bouton principal (« Accueil rapide »), compteurs « – » au chargement
  - COMPOSANTS : `<app-plate>` et `<app-vehicle-icon>` (listes de véhicules, fiche client, espace
    client), logo vélo pour un atelier `CYCLE`, page 404 (`public/not-found`, avant : renvoi vers la
    connexion), chargement en lignes grises à la place des 52 roues de page
  - TEXTES : 84 emojis retirés, « Mode flashcard » → « Point par point », accords (« 3 réparations »),
    « ENTRÉE » → « Entrée », « v1.26 » retiré de la connexion, notifications typées par un mot
  - TÉLÉPHONE : marges de 16 px sur les fiches (48 avant), inspection : deux boutons + « Plus », « + »
    de la barre du bas en encre. Ordinateur : onglets de statut à zéro masqués, agenda semaine sans
    seconde bande de jours
  - ESPACE CLIENT : menu clair comme l'atelier, plus de bloc noir « Vue d'ensemble ». ADMIN : ateliers
    en tableau avec menu « … »
  - SITE PUBLIC : landing sans halo, pastille ni sur-titres, bande finale orange pleine, logo et nom
    sur téléphone, logo du pied de page en couleur. Page du garage : en-tête simple ou **photo de
    l'atelier** (migration 089 `garages.cover_photo_url`, Paramètres > Informations, envoyée réduite
    par `uploadPhoto`), tarifs en tableau avec pictogramme par catégorie, bandeau « Confirmation
    immédiate » retiré (faux sans confirmation d'office)
  - TESTS : `plate.component.spec.ts` (3), 122 tests front, suite backend au vert. Captures après :
    dossier du projet `audit-design-22-12/apres/`. Aucune dépendance ajoutée

- **Devis d'inspection : la case décochée compte (v0.108.1 / frontend 1.108.1)** :
  - CONTEXTE : défaut relevé en v0.108, correction choisie par Anne le 22/12
  - FIX : **décocher « Inclure dans le devis » était sans effet** : `generateQuoteFromReport` reprenait tout
    point orange ou rouge. Il faut désormais orange ou rouge **et** la case cochée (400 sinon, dit avant à
    l'écran). Passer un point écarté d'orange à rouge ne le recoche plus. Il reste dans le rapport du client
  - FIX : sur téléphone, **« Devis en un clic » et « PDF » étaient hors de l'écran** (cinq boutons sur une
    rangée fixe) : la barre passe sur deux rangées
  - FIX : **un second devis sur un OR bloquait la liste des OR et la fiche de l'OR** (erreur 500 : le lien
    n'admettait qu'un devis par OR). Cas courant : devis d'origine puis devis d'inspection. Même défaut pour
    une facture annulée puis refaite. `findForRepairOrder` / `findForQuote` : le plus récent non annulé ;
    la facture d'un OR rappelle d'abord le devis accepté (`findForInvoicing`)
  - DÉMO : les points orange et rouges du seed sont cochés ; ceux d'une base déjà peuplée ne le sont pas
  - TESTS : `InspectionQuoteTest` (3), `LinkedDocumentLookupTest` (3, H2), `inspection-report.component.spec.ts` (+2). Aucune migration, aucune
    dépendance ajoutée

- **Photos pendant l'inspection, saisie gardée (v0.108.0 / frontend 1.108.0)** :
  - CONTEXTE : reste du chantier 2 de l'audit du 22/12, choisi par Anne le 22/12. En plein écran, on ne
    pouvait pas photographier, et une page rechargée perdait toute l'inspection
  - PHOTO (`inspection-report.component`, zone commune liste / plein écran) : envoi en arrière-plan, on
    passe au point suivant ; envoi refusé = « Renvoyer » sans reprendre la photo. L'enregistrement
    attend les photos en cours. `FileUploadService.uploadPhoto` réduit à 1 600 px en JPEG avant l'envoi
    (`core/photo-shrink.ts`, aussi pour le PV de réception) : plus de refus au-delà de 5 Mo, plus de
    position GPS. Le logo passe toujours par `upload`. Quota `/upload` : 10 → 30 par minute et par IP
  - SAISIE GARDÉE (`InspectionDraftService`, `localStorage` `mpa-inspection:<compte>:<OR>`) : à chaque
    changement, 7 jours, effacée à l'enregistrement, rien en « voir en tant que ». Rouvre le plein
    écran au même point dans les 30 minutes. Rapport enregistré ailleurs entre-temps (identifiants des
    points changés) : l'utilisateur choisit
  - FIX : « Terminer » enregistre (il disait « Inspection terminée ! » sans rien enregistrer) ; l'envoi au
    client, le devis et le PDF partent de ce qui est à l'écran ; un rapport qui ne charge pas affiche
    « Réessayer » au lieu d'une grille vide qui écrasait l'existant ; un point orange corrigé en
    vert n'est plus ajouté au devis
  - LIMITES : une photo en cours d'envoi quand la page se ferme est perdue ; la saisie n'est visible que
    sur l'appareil
  - TESTS : `inspection-report.component.spec.ts` (10), `photo-shrink.spec.ts` (3),
    `RateLimitingFilterTest` (+1). Aucune migration, aucune dépendance ajoutée

- **Encaissements en règle (v0.107.0 / frontend 1.107.0)** :
  - CONTEXTE : première partie du chantier 4 de l'audit du 22/12, choisi par Anne le 22/12 (« Se mettre en
    règle »). Un logiciel qui enregistre des règlements de particuliers doit les rendre inaltérables
    (art. 286, I-3° bis du CGI). Détail et sources : `docs/technique/encaissements.md`
  - JOURNAL (`service/cash/`, migration 088) : `cash_records`, une ligne par facture émise, avoir,
    règlement, annulation et archive, scellée par un SHA-256 qui dépend de la précédente, sans nom de
    client. `CashJournalService.prepare` **avant** toute modification, puis `recordInvoice` /
    `recordPayment` dans la même transaction. L'existant est repris à la première écriture ou lecture
  - BASE : un déclencheur PostgreSQL refuse UPDATE et DELETE sur `cash_records` et `invoice_payments`.
    Seul `CashJournalPurge.allowDeletion` (transaction en cours, suppression seulement) l'ouvre :
    suppression d'atelier, RAZ, essais échus, purge à 6 ans
  - RÈGLEMENT : le mode est obligatoire, deux décimales au plus. Une erreur s'annule avec un motif par une
    ligne inverse (`POST /invoices/{id}/payments/{paymentId}/cancel`, gérant), une seule fois.
    `PAID` et `PARTIALLY_PAID` ne s'atteignent et ne se quittent que par des règlements
  - ÉCRAN : Paramètres > « Encaissements » (`settings/cash-journal/`, lien `?onglet=encaissements`) :
    totaux, contrôle, archive zip. API `/garages/{id}/cash-journal` et `/archives`, `OWNER_OF_GARAGE`.
    « À traiter » : `CASH_ARCHIVE_DUE` tant que l'année passée n'est pas archivée (pas en franchise)
  - SUPPRIMER UN ATELIER réel garde son journal 6 ans ; atelier d'essai ou de démonstration : effacé
  - `CashJournalService.MODULE_VERSION` : à augmenter seulement si une règle ou le contenu scellé
    change, une nouvelle attestation est alors due. **Aucune attestation n'est signée** : elle attend la
    société de l'éditeur
  - LIMITES : un remboursement après avoir n'est pas un règlement enregistré ; la chaîne peut être
    recalculée par qui a tous les droits sur la base, l'archive gardée par l'atelier est la preuve
  - TESTS : `CashJournalTest` (12, H2), `FecExportServiceTest` (+1), gardes du gérant (+2), transitions
    de facture réécrites, `cash-journal.component.spec.ts` (4). Aucune dépendance ajoutée

- **Arriver avec ses clients (v0.106.0 / frontend 1.106.0)** :
  - CONTEXTE : chantier 5 de l'audit du 22/12, choisi par Anne le 22/12. Un atelier devait ressaisir
    ses clients un par un, et l'assistant demandait quatre écrans avant de commencer
  - IMPORT (`features/clients/client-import/`, `/clients/import`, gérant) : fichier .xlsx ou CSV
    (5 Mo, 5 000 lignes), relu avant d'enregistrer : comptes, premiers clients, contenu de chaque
    colonne modifiable, lignes à vérifier. Rien n'est écrit avant le dernier bouton, tout ou rien
  - API : `/garages/{id}/client-imports` (GET, POST, `/preview`, `/{id}/cancel`), `OWNER_OF_GARAGE`.
    `service/clientimport/` : `ImportTable` (feuille, ligne de titres, colonnes), `RowReader` (une
    ligne → client et véhicule), `ImportPlan` (doublons), `util/SpreadsheetReader` (zip + StAX, sans
    dépendance, taille décompressée bornée, .xls refusé). Le même plan sert à la relecture et à l'import
  - RÈGLES : un client connu n'est jamais modifié, seul son nouveau véhicule est ajouté. Aucun e-mail,
    aucun compte d'espace client ouvert. Les rappels de contrôle technique à venir sont annoncés.
    « Contrôle technique » seul n'est pas reconnu (dernier ou prochain ?). Annuler retire les fiches
    jamais utilisées. Le fichier n'est pas conservé
  - MODÈLE : migration 087, `client_imports`, `clients.import_id`, `vehicles.import_id`
  - DÉMARRAGE : nom, type, SIRET (facultatif, réclamé ensuite par « À traiter »), et le reste est
    préparé et affiché. Les anciens écrans restent sous « Régler les détails d'abord ». Réessayer ou
    recharger ne crée rien en double, des horaires déjà saisis sont gardés
  - ESSAI : proposé sur l'écran « Demande envoyée » si `DEMO_SANDBOX_ENABLED` (coupé par défaut)
  - FIX : **l'assistant décalait les jours d'ouverture d'un jour** (lundi enregistré mardi) : il envoyait
    un nombre, lu par l'API comme un rang à partir de lundi = 0. Toujours envoyer le nom du jour. Les
    ateliers déjà ouverts ne sont pas corrigés (un mardi-samedi peut être voulu) : horaires à vérifier
  - FIX : un SIRET laissé vide était enregistré `''` sous une contrainte unique : le second atelier dans
    ce cas ne pouvait plus enregistrer sa fiche (409). Vide = `null`
  - TESTS : `ClientImportTest` (10, H2), `GarageTypeChangeTest` (+1), gardes du gérant (+4),
    `client-import.model.spec.ts` (3), `client-import.component.spec.ts` (3),
    `onboarding-wizard.component.spec.ts` (4). Aucune dépendance ajoutée

- **Une seule liste de prix (v0.105.0 / frontend 1.105.0)** :
  - CONTEXTE : reste du chantier 2 de l'audit du 22/12, choisi par Anne le 22/12. Prestations des
    rendez-vous (TTC) et catalogue des documents (HT) étaient deux listes, et une prestation à 65 €
    arrivait à 0 € dans l'OR
  - MODÈLE : tout est dans `garage_services` (entité `GarageService`) : `estimated_price` (TTC),
    `price_ht`, `tva_rate`, `line_type` (`OTHER` = forfait), `bookable` ; `duration_minutes`
    facultatif. Toujours poser le prix par `priceFromTtc` / `priceFromHt` : l'autre en découle.
    `WorkshopCatalogItem` n'existe plus
  - MIGRATION 086 : identifiants conservés, prix TTC des prestations inchangés. Même nom et même prix
    TTC : fondus (liens d'inspection suivis) ; prix différents : les deux lignes restent, l'écran les
    signale. Ancienne table gardée sous `workshop_catalog_items_before_086` (à supprimer plus tard)
  - API : `/garages/{id}/catalog-items` est la liste complète, sans module exigé, écriture réservée au
    gérant (le mécanicien pouvait écrire). `priceTtc` prime sur `defaultPriceHt`. `/services` ne rend
    que les lignes réservables. Une ligne utilisée par un rendez-vous ne se supprime pas (409)
  - PRIX REPRIS (`AppointmentPriceService`) : devis et OR créés depuis un rendez-vous, accueil rapide
    compris. Un devis signé pour ce rendez-vous l'emporte et est rattaché à l'OR. Prestation sans prix :
    aucune ligne, « Sur devis » affiché au client
  - ÉCRAN : Paramètres > « Tarifs » (`settings/price-list/`, lien `?onglet=tarifs`) remplace « Services »
    et « Catalogue » ; prix saisi TTC ou HT
  - FIX : « Désactiver » un service n'avait aucun effet. FIX : modifier un OR transformait toute ligne
    de main d'œuvre en « Main d'œuvre » et n'en gardait qu'une (les autres étaient perdues)
  - TESTS : `AppointmentPriceServiceTest` (5), `WorkshopCatalogServiceTest` (4), gardes du gérant (+3),
    `price-list.spec.ts` (2), `price-list.component.spec.ts` (3). Aucune dépendance ajoutée

- **Accueillir un client plus vite (v0.104.0 / frontend 1.104.0)** :
  - CONTEXTE : chantier 3 de l'audit du 22/12, choisi par Anne le 22/12. Créer un client, son véhicule
    et un document demandait 13 à 18 champs, et une saisie recommencée créait un second client
  - ACCUEIL RAPIDE (`features/dashboard/counter-intake/`) : nom, téléphone, véhicule, demande, puis
    « Devis » ou « Commencer » (OR en cours, sans e-mail au client). Client connu proposé pendant la
    frappe, avec ses véhicules et son rendez-vous du jour, rattaché et démarré ; OR déjà ouvert pour
    ce rendez-vous : on y va. Véhicule en texte libre (`parseVehicleText` : « AB-123-CD Peugeot
    208 ») ; plaque exigée pour une auto, marque pour un vélo, choix Auto / Vélo chez un `MULTI`
  - API : `POST /garages/{id}/counter-intakes` (`CounterIntakeService`, module COMMERCIAL), une seule
    transaction : un refus ne laisse ni client ni véhicule. `GET /clients/lookup?q=` et
    `GET /clients/known?name=&phone=&plate=` (`ClientLookupService`, en Java : plaques chiffrées)
  - PAS DE DOUBLON : `<app-known-clients>` avant toute création de client en ligne (accueil, RDV,
    devis, OR) : même plaque, sinon même téléphone, sinon même nom. Plaque d'un autre client : fiche
    existante obligatoire. Client et véhicule créés sont gardés si la suite échoue
  - NOUVEAU RDV : heures passées plus proposées (réservation en ligne comprise), à l'heure de Paris
    (`util/WorkshopClock`, le serveur est en UTC). « Confirmer » toujours actif, dit ce qui manque ;
    entier sur téléphone. Créneaux rechargés après un refus. Seul véhicule du client présélectionné.
    Case « confirmation SMS » (sans effet) et bouton « Ajouter une prestation » (inactif) retirés
  - DEMANDE : `quotes.client_request_message` aussi pour l'accueil (affichée sur la fiche et le
    formulaire, pas sur le PDF) ; « Travaux demandés » (`description`) enfin affiché sur la fiche OR
  - FIX : `POST /vehicles` acceptait le client d'un autre atelier et `GET /vehicles/client/{id}`
    renvoyait ses véhicules. FIX : un atelier ouvert jusqu'à 23 h 30 ou plus faisait boucler sans fin
    le calcul des créneaux (`LocalTime` repasse à 00:00)
  - TESTS : `ClientLookupTest` (4, H2), `CounterIntakeServiceTest` (5), `PastSlotTest` (1) ; front :
    `counter-intake.model.spec.ts` (6), `counter-intake.component.spec.ts` (7),
    `appointment-new.component.spec.ts` (3). Aucune migration, aucune dépendance ajoutée

- **Ne plus oublier de facturer (v0.103.0 / frontend 1.103.0)** :
  - CONTEXTE : première partie du chantier 2 de l'audit du 22/12, choisie par Anne le 22/12. Un
    rendez-vous terminé sans OR n'alertait personne, et un devis signé n'apparaissait nulle part sur
    l'accueil. Restent du chantier 2 : liste de prix unique, photos de l'inspection plein écran
  - RENDEZ-VOUS SANS OR : bouton « Facturer et encaisser » sur le rendez-vous terminé (fiche, agenda,
    liste, « À traiter »), fenêtre `<app-appointment-billing>` : prestation et prix **TTC** préremplis
    et modifiables, puis mode de règlement. Un devis signé au plus tard le jour de la visite est
    facturé à la place. « Faire une facture détaillée » ouvre `/invoices/new?appointmentId=`
  - « RIEN À FACTURER » : `PATCH /appointments/{id}/billing-waived?waived=` (gérant), réversible
  - « À TRAITER » : `APPOINTMENT_TO_INVOICE` (dès le lendemain, urgent à 3 jours, sur 30 jours),
    `APPOINTMENT_INVOICE_DRAFT` (facture restée en brouillon), tous deux gérant seulement ;
    `QUOTE_TO_START` (devis signé sans OR ni facture, urgent à 3 jours, sur 60 jours ; montant masqué au
    mécanicien ; absent si un rendez-vous est à venir ou en cours avec ce client)
  - PAS DE FAUSSE ALERTE : un OR ou une facture saisi à part pour le même client dans les 7 jours est
    tenu pour celui du rendez-vous (limite : client à plusieurs véhicules). Un atelier qui n'a jamais
    facturé ici et cumule plus de 5 rendez-vous à facturer n'est pas alerté
  - PAS DE DOUBLE FACTURE : `InvoiceService.getBillableAppointment` (409 si OR actif ou facture
    existante, 400 si pas terminé ou autre client)
  - MODÈLE : migration 085, `invoices.appointment_id` (`ON DELETE SET NULL`),
    `appointments.billing_waived_at`. Une facture tirée d'un devis garde aussi son rendez-vous
  - FIX : **un devis révisé fait depuis un rendez-vous cassait la fiche du rendez-vous et l'agenda**
    (erreur 500, deux devis pour le même rendez-vous) : on lit le plus récent. Idem pour un OR annulé
    puis refait. `QuoteResponse.signedAt` n'était jamais renvoyé (« Accepté et signé le… » absent)
  - TESTS : `UnbilledWorkQueryTest` (8, H2), `AppointmentBillingTest` (4), `AttentionServiceTest`
    (+4), `appointment-billing.spec.ts` (3). Aucune dépendance ajoutée

- **Audit produit du 22/12, chantier 1 : réparer la confiance (v0.102.0 / frontend 1.102.0)** :
  - CONTEXTE : audit produit demandé par Anne le 22/12 (un gérant seul, souvent interrompu, doit
    adopter l'outil sans formation). Cinq chantiers proposés, le premier validé le 22/12
  - MÉDIATEUR : il **ne bloque plus l'émission** d'une facture (seul le SIRET la bloque encore ;
    remplace la règle de la v0.49). « À traiter » affiche « SIRET à renseigner » (urgent) ou
    « Médiateur de la consommation à renseigner » (`LEGAL_INFO_MISSING`, gérant et module COMMERCIAL
    seulement), lien `/settings/garage?champ=legal` qui place le curseur dans le champ. La fenêtre
    « Facturer et encaisser » le dit avant de créer la facture ; sans SIRET elle ne propose plus de
    régler
  - FIX : **chaque ligne s'affichait deux fois sur ordinateur** (tableau et carte) dans les
    formulaires de devis, facture et OR : une règle `.lines-list { display: flex }` redéclarée plus
    bas annulait le `display: none`. Prix unitaire lisible en entier (1258.50), y compris sur
    téléphone dans l'OR ; bouton « Créer la facture » de la colonne de droite plus écrasé
  - FIX : **« Devis envoyé » s'affichait même sans adresse e-mail.** `POST /quotes/{id}/send-email` et
    l'émission ou l'envoi d'une facture renvoient `emailDelivery` (`SENT`, `NO_ADDRESS`, `FAILED`,
    enum `EmailDelivery`), et le toast dit ce qui s'est passé (`core/models/email-delivery.model.ts`).
    Client sans adresse : « Marquer comme remis au client ». « Renvoyer par e-mail » dans « Plus »
  - FIX : **le mécanicien choisi à la création d'un RDV n'était pas enregistré** (seule la
    modification le lisait). 404 s'il est d'un autre atelier
  - TÉLÉPHONE : numéro du client cliquable sur les lignes « À traiter » et la fiche devis
    (`AttentionItemResponse.clientPhone`, `QuoteResponse.clientPhone`)
  - PWA : la pop-up d'installation ne s'ouvre plus que sur les accueils (`isInstallPromptPage` :
    `/dashboard`, `/jour`, `/mechanic/mon-planning`, `/mon-espace`), jamais devant un devis à signer
  - TESTS : `AppointmentMechanicTest` (2), `QuoteEmailDeliveryTest` (3), `AttentionServiceTest` (+2),
    `email-delivery.model.spec.ts`, spec de la pop-up étendue. Aucune migration, aucune dépendance
    ajoutée

- **Croissance et robustesse dans l'admin, lot 3 (v0.101.0 / frontend 1.101.0)** :
  - CONTEXTE : lot 3 (dernier) du plan « Admin hub de pilotage » d'Anne du 10/12, validé le 11/12
    après la fusion du lot 2 (PR #137)
  - PAGE `/admin/croissance` (menu « Croissance »), cinq blocs chargés et en échec chacun à part
    (`/admin/growth/**`, ADMIN) : origine des inscriptions, essais, avis des gérants, versions,
    historique hebdomadaire
  - ORIGINE : question facultative « Comment nous avez-vous connus ? » sur `/inscription`
    (`util/SignupSource`, clés fixes, précision si « Autre ») et `?source=` lu sur la landing
    (valeur seule, gardée dans `localStorage` `mpa-source`, jamais le referrer). Tableau par origine
    et par campagne : demandes, ateliers ouverts (gérant de même e-mail), actifs à 30 jours (activité
    entre J+24 et J+30, sur les ateliers ouverts depuis 30 jours)
  - ESSAIS : `demo_trials`, une ligne anonyme par essai gardée après l'effacement de l'atelier d'essai
    (`used` = au moins une action métier journalisée dans l'atelier d'essai, hors `AUTH:*` ; les dates
    des documents d'exemple sont relatives à la journée et ne disent rien). Jeton aléatoire renvoyé par
    `POST /auth/demo` (`AuthResponse.trialToken`), gardé dans `mpa-trial`, renvoyé avec la demande
    d'atelier (gardé seulement s'il existe). Entonnoir 90 jours : essais, utilisés, demandes, actifs
  - AVIS (NPS) : carte `<app-nps-prompt>` pour le gérant (atelier de 30 jours, puis tous les 90 jours
    après une réponse ou « Plus tard », jamais en essai ni en « voir en tant que », 20 s après
    l'arrivée). `GET /nps/prompt`, `POST /nps`, `POST /nps/dismiss` (`NpsService`). Admin : score,
    répartition 0-10, commentaires
  - RELANCES AUTOMATIQUES (`FollowUpAutomationService`, 10 h 15) : jamais connecté à 3 j, démarrage
    non terminé à 7 j, inactif depuis 14 j. **Coupées par défaut**, une case par règle sur
    `/admin/suivi` (renommé « Réglages du suivi »), modèle du lot 2 au choix, envoi par la messagerie,
    une seule fois par atelier et par règle (`admin_follow_up_sends`, unique, réservé avant l'envoi),
    seulement les ateliers entrés dans la situation depuis moins de 30 jours. Journal sur la page
  - HISTORIQUE : `admin_kpi_weekly`, les six indicateurs du cockpit figés chaque lundi 6 h 30
    (`KpiHistoryService`, semaine lundi-dimanche, 12 semaines rattrapées au premier passage,
    `CockpitKpiService.seriesAt`). Export CSV (point-virgule, décimales à la virgule)
  - VERSIONS : en-tête `X-App-Version` (version de `package.json`, `core/app-version.ts`, ajouté par
    `authInterceptor` sur les appels à l'API), relevé par `AppVersionInterceptor` (pas en « voir en
    tant que », une écriture par compte et par jour) dans `users.app_version` /
    `app_version_seen_at`. Répartition sur 90 jours, membres d'atelier restés sur une ancienne
    version (vus en 30 jours) ; clients comptés seulement
  - ALERTE D'INCIDENT (`ErrorAlertService`, toutes les 5 min) : e-mail à `ADMIN_NOTIFICATION_EMAIL`
    quand les erreurs 500 sur 10 min atteignent le seuil (10 par défaut, réglable 1-1000) ou qu'une
    tâche planifiée est en retard. Une par heure au plus. Routes en modèle seulement. Réglages dans
    `admin_settings`
  - TÂCHES : `runAutomaticFollowUps`, `freezeWeeklyKpis`, `sendErrorAlerts`
    (`AdminGrowthScheduler`), ajoutées à la santé du cockpit (21 tâches suivies). Purge à 2 ans de
    `nps_responses` et `demo_trials` dans `purgeOldLogs`
  - MODÈLE : migration 084. Politique de confidentialité mise à jour (origine, essais, avis,
    version, e-mails de suivi automatiques, historique agrégé)
  - TESTS : `SignupSourceTest` (1), `GrowthCalculationsTest` (3), `GrowthServiceTest` (2, H2),
    `NpsServiceTest` (3), `FollowUpAutomationTest` (3, H2), `KpiHistoryServiceTest` (2),
    `ErrorAlertServiceTest` (3), `AdminFollowUpGuardTest` étendu ; front : `signup-source.spec.ts`
    (2), `growth-calc.spec.ts` (3), `nps-prompt.component.spec.ts` (3). Aucune dépendance ajoutée
    (`resolveJsonModule` activé dans `tsconfig.json`)

- **Suivi des ateliers dans l'admin, lot 2 (v0.100.0 / frontend 1.100.0)** :
  - CONTEXTE : lot 2 (relation client) du plan « Admin hub de pilotage » d'Anne du 10/12, validé
    après la fusion du lot 1 (PR #136). Lot 3 (croissance) reste à valider
  - FICHE ATELIER : onglet « Suivi » (par défaut) sur `/admin/garages/{id}`, six blocs chargés et en
    échec chacun à part : santé du compte, étiquettes, rappels, e-mail type, notes, vie du compte
  - SCORE (`AccountHealthService`, calculé à la lecture, rien de stocké) sur 100 : activité 7 j
    (20), documents 30 j (20), démarrage terminé (15), réservation en ligne prête (15), mentions
    légales (10), aucun e-mail en échec 30 j (10), aucun retour ouvert (10). Une source illisible
    est retirée et nommée, le score est ramené sur ce qui a pu être lu. Liste des ateliers triée par
    score croissant (pastille, filtre par étiquette, autres tris)
  - VIE DU COMPTE : ouverture, demande, première connexion, premier RDV / devis / OR / facture /
    réservation en ligne, démarrage terminé (`GARAGE:ONBOARDING_COMPLETED`, nouveau), modules changés
    (`ADMIN:GARAGE_MODULE_CHANGED`, nouveau, sans `garage_id` pour rester hors du journal du
    gérant), notes, rappels faits, e-mails envoyés et reçus, retours
  - E-MAILS TYPES : cinq modèles (bienvenue, aide au démarrage, « on ne vous voit plus », avis,
    nouveautés), champs `{prenom}` `{atelier}` `{ville}` `{lien}`, modifiables dans « Modèles et
    étiquettes » (`/admin/suivi`). Envoi par la messagerie (`AdminInboxService.start`) : tracé dans
    la conversation, destinataire relu côté serveur (gérant, sinon e-mail de l'atelier)
  - RETOURS : « Signaler un bug / Poser une question » est stocké (`user_feedback`, route en modèle
    `RouteTemplate`), alerte à `ADMIN_NOTIFICATION_EMAIL`, page `/admin/retours` (Nouveaux, En
    cours, Traités), réponse par la messagerie. Ancienne adresse Gmail en dur retirée
  - SIGNAUX DU COCKPIT : rappel échu (urgent à 3 j de retard), retours à lire
  - MODÈLE : migration 083 (`admin_garage_notes`, `admin_tags`, `admin_garage_tags`,
    `admin_garage_reminders`, `admin_email_templates`, `user_feedback`), tout en `ON DELETE
    CASCADE` sur l'atelier. Purge des retours traités à 2 ans dans `purgeOldLogs`. API
    `/admin/accounts/**`, `/admin/tags`, `/admin/email-templates`, `/admin/feedback` (ADMIN).
    Politique de confidentialité mise à jour
  - FRONT : les blocs admin qui affichent leur propre erreur ne déclenchent plus de toast global
    (`SELF_REPORTING_PATTERNS` de l'intercepteur, après le renouvellement de session)
  - TESTS : `AccountHealthTest` (2, H2), `AccountScoreTest` (3), `AccountFollowUpServiceTest` (4),
    `FeedbackServiceTest` (3), `AdminFollowUpGuardTest` (1), `account-follow-up.component.spec.ts`
    (3), intercepteur (+1). Vérifié sur PostgreSQL 16 : migration sur base peuplée, gérant refusé,
    e-mail type envoyé au gérant malgré un destinataire injecté, retour stocké avec sa route en
    modèle puis répondu. Aucune dépendance ajoutée

- **Cockpit de l'admin, lot 1 (v0.99.0 / frontend 1.99.0)** :
  - CONTEXTE : demande d'Anne du 10/12 : l'admin doit dire le matin si tout va bien, ce qui
    progresse et qui contacter. Audit et 3 lots (Claude Doc « Admin hub de pilotage »), validés un
    par un ; lot 1 = cockpit. Lots 2 (relation client) et 3 (croissance) restent à valider
  - ÉCRAN : `/admin/dashboard` (menu « Cockpit ») remplace l'ancien tableau de bord (totaux
    cumulés). Quatre blocs, **un appel chacun** (`/admin/cockpit/health|kpis|signals|feed`) ; un bloc
    en erreur affiche « Bloc indisponible · Réessayer », jamais un zéro (avant : `catchError(() =>
    of([]))`). La zone de RAZ reste en bas
  - SANTÉ : API et base, erreurs serveur 24 h, 18 tâches planifiées (dernier passage lu dans
    `shedlock`, en retard au-delà de 15 min ; pas de retard si le serveur a démarré après l'heure,
    `ScheduledTaskMonitor`), e-mails (échecs, bloqués, dernier envoi), réception des réponses,
    géocodage. Une vérification impossible est « inconnue », pas verte
  - INDICATEURS (7 jours glissants, écart, courbe 12 semaines, cible réglable
    `admin_kpi_targets`) : ateliers actifs, demandes d'atelier, ateliers démarrés (premier
    RDV/devis/OR/facture), RDV réservés en ligne, montant facturé TTC, erreurs serveur (cible = max).
    **Ateliers d'essai (`demo`) et du seed (`DatabaseResetService.TEST_GARAGE_SLUGS`) exclus
    partout** (`CockpitScope`). Chaque indicateur est calculé à part, hors transaction (sur
    PostgreSQL une requête en échec ferait tomber les suivantes)
  - SIGNAUX : demande en attente > 24 h (urgente > 72 h), atelier jamais connecté à 3 j, atelier
    silencieux depuis 14 j, démarrage non terminé à 7 j, e-mails en échec, messages non lus, tâche en
    retard, pic d'erreurs (≥ 10 en 1 h). Une source illisible est nommée (« Non vérifié : … »)
  - FIL 48 H : journal d'audit en phrases regroupées par atelier (`FeedPhrasebook` : seule
    l'action est lue, jamais le détail ni l'IP), demandes d'atelier, ateliers ouverts, erreurs par
    route ; filtres par catégorie
  - NOUVELLES DONNÉES : migration 081 `server_errors` (réponses 500 : code, méthode, route en
    modèle `RouteTemplate`, type d'exception, corrélation ; ni message ni paramètre ; purge 90 j,
    écrit par `GlobalExceptionHandler` via `ServerErrorRecorder`) et `staff_activity_days` (un jour
    d'activité par gérant ou mécanicien, `StaffActivityInterceptor`, jamais en « voir en tant
    que » ; purge 400 j). Migration 082 `admin_kpi_targets` et `appointments.booked_online`
    (réservation publique et espace client ; les RDV antérieurs restent à false, la courbe affiche
    « Suivi depuis le … »). Purges dans `purgeOldLogs`. Politique de confidentialité mise à jour
  - TESTS : `CockpitKpiTest` (4, H2), `CockpitBlockIsolationTest` (2), `ScheduledTaskMonitorTest`
    (5), `CockpitTextTest` (3), `cockpit-kpi.spec.ts` (3). 529 tests backend, 50 front. Vérifié sur
    PostgreSQL 16 : erreur 500 réelle enregistrée avec sa route en modèle, jour d'activité inséré
    une seule fois, captures bureau, téléphone et bloc en erreur. Aucune dépendance ajoutée

- **Messagerie de l'équipe dans l'espace admin (v0.98.0 / frontend 1.98.0)** :
  - CONTEXTE : demande d'Anne du 10/12 (une demande d'atelier, PARINI MOTORS, avant toute
    communication) : répondre aux demandes, ateliers et clients depuis l'adresse Mon Petit Atelier
    plutôt que depuis sa boîte personnelle
  - ÉCRAN : `/admin/messagerie` (menu « Messagerie », pastille des non lus). Liste des conversations
    (boîte de réception, non lus, archivés, recherche) et fil à droite ; une colonne à la fois sur
    téléphone. « Nouveau message » cherche une demande, un atelier, un compte, ou accepte une adresse
    libre. Boutons « Écrire » sur les demandes d'atelier, la fiche d'un atelier (et ses clients) et la
    liste des utilisateurs : ils reprennent la conversation en cours avec ce contact s'il y en a une.
    Archiver, marquer non lu, supprimer (confirmation). L'e-mail « Nouvelle demande d'atelier » a un
    bouton « Répondre depuis la messagerie »
  - ENVOI : `EmailService.sendDirect` (synchrone, inscrit dans la file d'e-mails), depuis
    `ADMIN_INBOX_FROM` (défaut `MAIL_FROM`), gabarit commun, signature « prénom · L'équipe Mon Petit
    Atelier ». Destinataire relu depuis la fiche liée, jamais pris du formulaire. Un envoi refusé
    reste dans le fil, marqué « non envoyé », texte récupérable
  - RÉCEPTION : chaque conversation a son adresse de réponse `r-<jeton>@ADMIN_INBOX_REPLY_DOMAIN`.
    Webhook Resend `email.received` sur `POST /public/webhooks/resend/inbound` (signature Svix
    vérifiée à la main, `util/WebhookSignature`, ±5 min ; hors limiteur de débit), corps relu par
    `GET /emails/receiving/{id}`, citation retirée, rangé une seule fois (`provider_message_id`
    unique). Sinon rattaché à la dernière conversation de l'expéditeur, sinon nouvelle conversation
    (liée à la demande ou au compte de cette adresse). Les e-mails venant de la plateforme sont
    ignorés (pas de boucle). Alerte à `ADMIN_NOTIFICATION_EMAIL` à chaque réponse. Pièces jointes :
    nom seulement. Mise en place (DNS, webhook) : `docs/technique/exploitation.md`
  - MODÈLE : migration 080, `admin_conversations` / `admin_messages` (liens vers demande, atelier,
    compte en `ON DELETE SET NULL`). API `/admin/inbox/**` (rôle ADMIN, fermée pendant un « voir en
    tant que »), journal d'audit `ADMIN:INBOX_*`
  - TESTS : `AdminInboxServiceTest` (5), `WebhookSignatureTest` (2). Vérifié sur PostgreSQL 16 avec
    un faux Resend : envoi avec adresse de réponse, webhook non signé 401, réponse rangée et citation
    retirée, rejeu ignoré, alerte envoyée, captures bureau et téléphone. Aucune dépendance ajoutée

- **Minutes GitHub Actions divisées, écrans préchargés (v0.97.1 / frontend 1.97.1)** :
  - CONTEXTE : le 27/11, GitHub prévient qu'il reste 10 % des 2 000 minutes Actions du mois (dépôt
    privé, remise à zéro le 1er), et Anne trouve les changements d'écran lents
  - CI EN DOUBLE : `ci.yml` se lançait sur le push d'une branche `claude/**` **et** sur sa PR :
    chaque push d'une PR ouverte coûtait deux CI complètes (≈ 2 × 8 min facturées). Elle ne se
    lance plus que sur les PR et sur `main` (que Railway attend avant de déployer). Un changement
    limité à `docs/`, aux `.md`, à MkDocs, `video-tool/` ou `captures-tool/` ne la relance pas
  - NOCTURNE : ≈ 23 min facturées chaque nuit, même sans aucun changement. Nouveau job
    `changements` : les jobs longs ne tournent que si `main` a reçu un commit dans les 26 h (ou
    lancement manuel) ; l'audit des CVE tourne toutes les nuits. Le bilan affiche ce job
  - LENTEUR, CE QUI A ÉTÉ MESURÉ : l'API de production répond en 15 ms (médiane) et 50 à 200 ms
    pour les écrans de la session d'Anne (journaux HTTP de Railway, 27/11 au matin) ; le flux SSE
    compte pour les « 30 000 ms ». En local (build de prod, réseau à 150 ms, processeur ralenti
    4×), la première visite d'un écran prenait 560 à 770 ms : surtout le téléchargement du code de
    l'écran. `withPreloading(PreloadAllModules)` charge le code de tous les écrans en arrière-plan
    après le démarrage : 170 à 380 ms (agenda : 840 ms, rendu de la grille)
  - À SAVOIR : après plus d'une heure sans utilisation, le premier écran attend le renouvellement
    de session (401, `/auth/refresh`, puis rejeu) : environ 1,5 s vu en production. Inchangé
  - Aucune migration, aucune dépendance ajoutée. 47 tests front

- **Second audit approfondi du 26/11, lots A à D (v0.97.0 / frontend 1.97.0)** :
  - CONTEXTE : audit approfondi demandé par Anne le 26/11 (rapport Claude Doc), quatre lots faits
    d'un coup à sa demande, une PR, un commit par lot. Migrations 078 et 079
  - LOT A, CE QUE LE CLIENT NE DOIT PAS VOIR : l'espace client n'affiche plus les notes internes
    de l'OR ni celles du véhicule (et ne permet plus au client d'écrire dans ces dernières), le PDF
    de l'OR non plus. Devis brouillon ou annulé et facture brouillon introuvables (404) depuis
    l'espace client, PDF compris. Plus de note automatique (« Facture créée à partir de l'OR… »,
    « Devis suite au rendez-vous… ») imprimée sur les documents. Rapport d'inspection absent : 204
  - LOT B, L'ARGENT QUI S'ÉCHAPPE : **un devis complémentaire accepté n'entrait jamais dans l'OR**
    (travaux faits, facture tirée de l'OR sans eux). `quotes.complementary` (devis issu d'une
    inspection) : accepté, ses lignes rejoignent l'OR (`RepairOrderService.addAcceptedQuoteLines`,
    une seule fois, `lines_added_to_order_at`, audit `REPAIR_ORDER:QUOTE_LINES_ADDED`) ; OR déjà
    facturé ou annulé → « À traiter » : « Devis accepté hors de l'OR : à facturer à part ». Un devis
    fait depuis les lignes de l'OR n'est pas rajouté. **Une demande de devis du client se perdait**
    parmi les brouillons : `requested_by_client` + `client_request_message` (sortis des notes),
    notification « Demande de devis », ligne « À traiter » (urgente à 2 jours), page « Demandes en
    attente » filtrée sur elles, « Demande envoyée » côté client. Acceptation et refus depuis l'espace
    client notifiés à l'atelier ; **raison du refus** facultative (`refusal_reason`, 500 car.),
    affichée sur la fiche devis. Inspection : points « À vérifier » (`UNCHECKED`) par défaut au lieu
    de verts, « x / N points vérifiés », bouton « Tout le reste en bon état », envoi au client
    refusé tant qu'il en reste (400)
  - LOT C, DES AUTOMATISATIONS QUI DISENT VRAI : les relances d'impayé J+7 et J+30 n'étaient jamais
    enregistrées (absentes du DTO). « E-mail à l'atelier quand un client annule » lu. « Envoyer la
    facture à l'émission » lu : `POST /invoices/{id}/issue` envoie l'e-mail selon le réglage,
    `?notify=false` pour « Finaliser sans envoyer ». Rappel J-1 d'un RDV pas encore confirmé :
    « vous avez demandé un rendez-vous… pas encore confirmé ». **L'e-mail de « créneaux
    alternatifs » après annulation proposait les heures des RDV déjà pris par d'autres clients** :
    supprimé, l'espace client propose « Reprendre rendez-vous » vers la page de réservation.
    Interrupteurs sans effet retirés de l'écran (e-mail de confirmation, créneaux alternatifs, envoi
    du devis à la création) ; plus de « DRAFT → SENT » ni de noms de variables Twilio à l'écran
  - LOT D, NAVIGATION ET TÉLÉPHONE : une notification de l'atelier ouvre la fiche concernée
    (`notifications.link_type` / `link_id`, migration 079 ; anciennes notifications sans lien).
    Loupe de recherche dans l'en-tête (ouvre la palette, comme Ctrl+K). Fiche client : onglet RDV
    (`GET /appointments?clientId=`), « Reste à payer » (gérant) et nombre de RDV manqués, bouton
    « Nouveau devis » (client prérempli), téléphone et e-mail plus répétés. Création d'un client :
    avertissement si le téléphone est déjà celui d'une fiche (formats confondus). Mécanicien :
    « Mon planning » filtre par identifiant (`AuthResponse.userId`, repli sur le nom pour un profil
    mémorisé avant) et commence par « Mes OR en cours » ; tableau de bord : « Mes OR en cours » d'abord.
    Fiche OR sur téléphone : action principale collée en bas, lignes en cartes. Barre du bas : « OR »
    (ou « Clients ») remplace « Ma journée », qui doublait « Planning ». Vue journée : récap caisse
    en bas. Libellés par `StatusLabelPipe` (« DRAFT 50 % », statuts du véhicule, RDV `PENDING`
    « À confirmer ») ; fiche RDV : « Confirmer le rendez-vous », étape « RDV à confirmer » / « RDV
    confirmé » cochée seulement une fois confirmé
  - TESTS : `AcceptedQuoteLinesTest` (4), `AttentionServiceTest` (+2), `notification.model.spec.ts`
    (2). 500 → 508 tests backend, 45 → 47 front. Aucune dépendance ajoutée
  - NON FAIT (finitions de l'audit) : « Confirmation immédiate » et prix TTC « à partir de » sur la
    page publique, horaires qui répètent le nom du jour

- **Audit ergonomie du 25/11, lot 4 : comptoir et agenda plus rapides (v0.96.0 / frontend 1.96.0)** :
  - CONTEXTE : lot 4 (dernier) de l'audit ergonomie et prise de RDV du 25/11
  - FACTURER ET ENCAISSER : sur un OR terminé, le bouton principal ouvre une fenêtre avec le montant
    TTC et quatre gros boutons (Carte, Espèces, Chèque, Virement) ou « Émettre, payé plus tard » :
    facture créée, émise (numéro, e-mail au client) puis réglée en un geste. Une étape refusée
    (mentions légales manquantes) laisse sur la facture créée avec le message de l'API. « Préparer la
    facture sans l'émettre » garde l'ancien chemin. Règlement par `PATCH /invoices/{id}/deposit` du
    total ; la fiche facture dit « Réglé » au lieu d'« Acompte versé » quand elle est payée
  - « À TRAITER » : bouton « Confirmer » dans la ligne d'un RDV à confirmer, « Facturer » (gérant)
    dans celle d'un OR à facturer, qui ouvre l'OR avec la fenêtre de facturation (`?facturer=1`)
  - CATALOGUE : `<app-catalog-picker>` (recherche sans accents ni casse, Entrée ajoute le premier
    résultat) remplace la liste déroulante + bouton « + » sans libellé sur les formulaires de devis,
    de facture et d'OR
  - DEVIS : après « Créer le devis », la fiche s'ouvre (« Envoyer le devis » en bouton principal).
    Listes de devis, factures et OR triées du plus récent au plus ancien (`createdAt` desc, avant :
    ordre de la base)
  - VÉHICULE UNIQUE : un client qui n'a qu'un véhicule le voit présélectionné (devis, OR)
  - ACCUEIL RAPIDE : plaque connue avec un RDV du jour → « RDV à 14:00 · Diagnostic : l'OR y sera
    rattaché » (`RepairOrderRequest.appointmentId` désormais lu à la création, `vehicleId` ajouté au
    RDV de la vue journée). Plaque inconnue → « Nouveau client, plaque reprise » (formulaire OR en
    nouveau client et nouveau véhicule, plaque ou n° de série prérempli)
  - AGENDA TÉLÉPHONE : l'onglet « Liste » n'affiche plus la grille au-dessus ; titre sur sa ligne au
    lieu d'être coupé ; nom du client sur chaque bloc (avant : prestation seule sur les RDV courts) ;
    RDV à confirmer en bordure pointillée orange et « · à confirmer »
  - SIGNATURE (espace client) : « Signer et accepter le devis » en grand, « Effacer » sur la zone de
    signature, « Accepter sans signer » en lien discret
  - TESTS : `catalog-picker.component.spec.ts` (2). 43 → 45 tests front, 500 backend. Vérifié sur
    PostgreSQL 16 : devis par la recherche catalogue puis fiche ouverte, « Facturer » depuis « À
    traiter » → carte → facture émise et payée, « Confirmer » depuis « À traiter », OR de l'accueil
    rapide rattaché au RDV de 14 h, plaque inconnue reprise, agenda téléphone. Aucune migration,
    aucune dépendance ajoutée

- **Audit ergonomie du 25/11, lot 3 : réserver vite, déplacer sans appeler (v0.95.0 / frontend 1.95.0)** :
  - CONTEXTE : lot 3 de l'audit ergonomie et prise de RDV du 25/11 (lots 1 et 2 : v0.93.0, v0.94.0)
  - CRÉNEAUX : l'étape « Créneau » de la réservation affiche d'entrée les six premiers créneaux libres
    (`nearest-slots` à partir d'aujourd'hui) et une bande de 14 jours ; le champ date passe sous
    « Une autre date ». Avant, il fallait choisir une date au hasard et réessayer
  - LIEN D'ACCÈS : le bouton « Voir, déplacer ou annuler » des e-mails de réservation, de confirmation
    et du rappel J-1 est un lien magique `VIEW_APPOINTMENT` (`MagicLinkService.createAppointmentAccessLink`,
    valable jusqu'à 2 jours après le RDV, au moins 72 h) : il ouvre la fiche du RDV sans mot de passe.
    Un lien déjà utilisé avec une session client ouverte mène à l'espace client
  - « RECEVOIR UN LIEN » : page `/acces-client` (et état « Ce lien a déjà servi ou a expiré » de
    `/magic-link`) : le client saisit son e-mail, `POST /public/client-access` envoie un lien `WELCOME`
    de 24 h. Toujours 204 (la réponse ne dit pas si l'adresse est cliente), un lien au plus toutes les
    2 minutes par fiche, 5 appels par minute et par IP. Lien « Client d'un atelier ? » sur la connexion
  - DÉPLACER : bouton « Déplacer » sur la fiche RDV de l'espace client (RDV à confirmer ou confirmé,
    même préavis que l'annulation). `POST /client-portal/appointments/{id}/reschedule` : 409 si le
    créneau n'est plus proposé, le RDV redevient « à confirmer » (sauf confirmation d'office),
    notification à l'atelier, e-mail « Rendez-vous déplacé » avec le .ics (même UID)
  - MOINS D'E-MAILS : une réservation en ligne n'envoie plus que le code et l'e-mail de réservation
    (plus de « Bienvenue sur votre espace client » : `ClientService.createClient(…, false)`)
  - TESTS : 43 front, backend au vert. Vérifié sur PostgreSQL 16, téléphone 390 px : premiers
    créneaux sans choisir de date, 2 e-mails à la réservation, lien de l'e-mail → fiche du RDV,
    déplacement → toast et e-mail « déplacé », lien réutilisé → page « déjà servi » → nouveau lien
    reçu → espace client. Aucune migration, aucune dépendance ajoutée
  - À SAVOIR : le front vérifie le préavis à 24 h en dur (`canCancel`), le serveur applique le réglage
    `clientCancellationNoticeHours` de l'atelier (antérieur, inchangé)

- **Audit ergonomie du 25/11, lot 2 : une réservation qui dit vrai (v0.94.0 / frontend 1.94.0)** :
  - CONTEXTE : lot 2 de l'audit ergonomie et prise de RDV du 25/11 (lot 1 : v0.93.0, migration 076)
  - FIX : **l'écran et l'e-mail de réservation disaient « confirmé » alors que le RDV restait « à
    confirmer ».** L'écran de fin dit « Demande envoyée » (le créneau est réservé, l'atelier
    confirme, un e-mail suivra) ou « Rendez-vous confirmé » selon le statut renvoyé par l'API.
    E-mail `EmailService.sendBookingEmail(Appointment)` : « Demande de rendez-vous reçue » ou
    « Rendez-vous confirmé », avec adresse (lien Maps), téléphone de l'atelier, prix indicatif et
    le fichier `rendez-vous.ics` en pièce jointe (`util/CalendarInvite`, heure de Paris en UTC).
    Même e-mail quand l'atelier confirme depuis l'agenda. Le SMS « RDV confirmé » ne part plus
    pour un RDV à confirmer (il part à la confirmation, la clé d'idempotence n'est plus consommée
    avant)
  - CONFIRMATION D'OFFICE : `automation_settings.booking_auto_confirm` (migration 077, désactivé
    par défaut), interrupteur « Confirmer d'office les réservations en ligne » dans Paramètres >
    Automatisations. Activé, la réservation publique et celle de l'espace client créent le RDV en
    `CONFIRMED` (`AppointmentService.createAppointment` ne force plus `PENDING` dans ce cas)
  - ÉCRAN DE FIN : adresse, téléphone, prix indicatif, bouton « Ajouter à mon agenda » (.ics fait
    dans le navigateur, `TZID=Europe/Paris`), « Voir mes rendez-vous » pour un client connecté
  - FIX : **l'espace client n'affichait jamais « Prendre RDV »** : le front lisait
    `dashboard.garage`, l'API renvoie `garages`. Un atelier : nom, « Prendre RDV » et « Appeler
    l'atelier » ; plusieurs : le bouton mène à « Mes ateliers »
  - ESPACE CLIENT, MOTS DU CLIENT : RDV `PENDING` « À confirmer » (« À confirmer par l'atelier »
    sur la fiche, au lieu de « À traiter »), devis `SENT` « À valider » (au lieu de « Envoyé »),
    colonnes « Total HT » retirées des listes de devis et de factures (montant TTC seul)
  - E-MAILS : sur téléphone, les lignes des cartes d'information (libellé / valeur) passent l'une
    sous l'autre ; la valeur tenait sur trois centimètres (tous les e-mails)
  - BANDEAU COOKIES : une ligne et un bouton « OK », 8 % de la hauteur d'un téléphone au lieu
    d'environ 40 %
  - TESTS : `CalendarInviteTest` (2). 498 → 500 tests backend, 43 front. Vérifié sur PostgreSQL 16
    sur téléphone (390 px) : réservation → « Demande envoyée », e-mail « reçue » avec .ics, RDV
    `PENDING` ; confirmation depuis l'agenda → e-mail « confirmé » avec .ics ; confirmation
    d'office → RDV `CONFIRMED` et écran « Rendez-vous confirmé » ; espace client de Camille :
    « Prendre RDV » et « Appeler l'atelier ». Aucune dépendance ajoutée
  - À SAVOIR : l'interrupteur « E-mail de confirmation » des automatisations n'est lu nulle part
    (antérieur, inchangé)

- **Audit ergonomie du 25/11, lot 1 : argent et envois (v0.93.0 / frontend 1.93.0)** :
  - CONTEXTE : audit ergonomie et prise de RDV demandé par Anne le 25/11 (rapport Claude Doc), quatre
    lots validés, une PR par lot. Lot 1 = ce qui fait perdre de l'argent ou laisse croire à un envoi
  - FIX : **une demi-heure de main d'œuvre était facturée 0 €.** `quantity` était un entier sur
    `quote_lines`, `repair_order_lines`, `invoice_lines` et `repair_order_template_lines` : 0,5 h
    enregistré 0. Migration 076 : `NUMERIC(10,2)`. Entités, DTO et `MoneyMath.lineHt` en
    `BigDecimal`, deux décimales au plus (`@Digits`, 400 au-delà ; `@Valid` ajouté sur les lignes
    des devis et des OR, qui n'étaient pas validées). PDF « 0,5 », Factur-X `BilledQuantity` 0.5.
    Front : `min 0.01`, pas de 0,01, affichage `number:'1.0-2'`
  - FIX : **« Envoyer » dans la liste des devis n'envoyait rien** : il passait le devis en `SENT`
    sans e-mail. Il appelle maintenant `POST /quotes/{id}/send-email`, comme la fiche
  - FIX : **« Marquer payée » était refusé** (liste et fiche facture) : le contrôleur passait la
    facture en `PAID` avant d'enregistrer le règlement, que `applyDeposit` refusait alors (« Un
    règlement ne peut être enregistré que sur une facture émise… »). `PATCH status=PAID` passe
    désormais directement par `settleInvoice`, qui contrôle la transition
  - LISTE DES FACTURES : « Marquer payée » demande le mode et la date d'encaissement (avant :
    aucun mode, donc absent du récap caisse par mode)
  - FORMULAIRE OR : bouton « Créer l'ordre de réparation » de la colonne de droite écrasé à 21 px
    (`flex: 1` dans une colonne) ; récap de droite HT et TVA sans la main d'œuvre (HT 0, TTC 27) ;
    taux horaire 45 € codé en dur, remplacé par l'article « Main d'œuvre » du catalogue (taux et
    TVA), sinon `defaultLaborRateFor` (60 € auto, 45 € vélo). Sous-totaux du tableau renommés
    « Pièces HT / TTC »
  - COMPTEURS : l'en-tête des listes devis, factures et OR compte comme l'onglet « Tous » (annulés
    exclus) quand la liste tient sur une page. Agenda : « OR actifs » compte aussi les brouillons,
    comme la vue journée
  - TESTS : `MoneyMathLineTest` (2). 498 → 500 tests backend, 43 front. Vérifié sur PostgreSQL 16 :
    migration sur base peuplée, OR 0,5 h → 30 € HT, 0,555 refusé en 400, devis 1,5 h (PDF « 1,5 »),
    facture 0,5 h émise (Factur-X 0.5) puis soldée en espèces à la date saisie, envoi du devis depuis
    la liste reçu par le faux Resend. Aucune dépendance ajoutée

- **Doc interne en MkDocs, lue en local (v0.92.1 / frontend 1.92.1)** :
  - CONTEXTE : demande d'Anne du 23/11, une doc technique et de pilotage pour elle seule, distincte
    des guides publics (`front/public-docs/`)
  - SITE : `mkdocs.yml` à la racine (thème Material, en français), source = `docs/`. Lecture :
    `pip install -r mkdocs-requirements.txt` puis `mkdocs serve`. `site/` ignoré par git.
    **Déployé nulle part** : le dépôt est privé, et rien de `docs/` n'est servi par l'application
  - PAGES NOUVELLES : `pilotage/roadmap.md`, `pilotage/decisions.md`, `pilotage/audits.md` (résumés
    et liens des rapports), `technique/exploitation.md` (hébergement, variables, gestes ponctuels),
    `technique/ecrire-la-doc.md`. Les documents existants de `docs/` sont rangés dans le menu
  - RETOUCHES : brochure lisible par MkDocs (chemins d'images encodés, `markdown` sur le bloc
    centré, image `or-form.png` inexistante retirée), lien vers le README en URL GitHub
  - RÈGLE : `mkdocs build --strict` doit passer. Aucune dépendance de l'application ajoutée
    (MkDocs 1.6.1 et mkdocs-material, outillage local seulement)

- **Assistant de démarrage : réglages de base préremplis (v0.92.0 / frontend 1.92.0)** :
  - CONTEXTE : demande d'Anne du 14/11, « les choses de base, rien de plus ». Déjà en place avant :
    TVA 20 % (taux 20 / 10 / 5,5 / 0), relances automatiques actives par défaut, modules Agenda et
    Devis/Factures, type d'atelier, nom, ville, téléphone et e-mail repris de la demande, horaires
    lun-ven 8 h-18 h proposés, modèle d'inspection et modèles de messages par défaut
  - PRESTATIONS : les quatre plus courantes sont cochées d'avance (auto : vidange, révision,
    freins, pneus ; vélo : révision, révision VAE, crevaison, freins). `preselected` dans
    `service-presets.ts`. Revenir à l'étape puis repartir ne recrée plus les prestations déjà créées
  - MAIN D'ŒUVRE : taux horaire proposé à l'étape Prestations (60 € HT auto/moto, 45 € vélo,
    `defaultLaborRateFor`), ajouté au catalogue en ligne « Main d'œuvre (heure) » `LABOR` au taux
    de TVA par défaut. Champ vidé = rien d'ajouté
  - HORAIRES : « Fermé entre midi et deux » (12 h-14 h, activé par défaut) : chaque jour devient
    deux plages (`splitForLunchBreak`), donc pas de RDV en ligne à midi
  - MÉDIATEUR : champs facultatifs à l'étape Infos atelier. Sans médiateur, aucune facture ne peut
    être émise ; l'atelier le découvrait au comptoir. Pas de valeur préremplie (dépend de l'adhésion)
  - Front seulement. TESTS : `service-presets.spec.ts` (3), `split-lunch-break.spec.ts` (3).
    37 → 43 tests front. Aucune migration, aucune dépendance ajoutée

- **Vidéos placées dans les guides, l'appli et l'espace client (v0.91.0 / frontend 1.91.0)** :
  - FICHIERS : les six vidéos courtes sont servies sous `/media/` (`front/src/media/{reservation,commercial,client}-{auto,velo}.mp4`,
    remuxées en faststart, 1080p, 4 à 4,7 Mo), affiches `assets/video/<nom>-poster.jpg` (premier carton, 25 Ko).
    Toujours `preload="none"` : rien n'est téléchargé avant le clic
  - GUIDES : nouvelle page `/docs/videos.html` (les quatre vidéos, sélecteur auto / vélo, ancres `#reservation`,
    `#devis-factures`, `#espace-client`), lien « Vidéos » dans la barre des guides (tient sur une ligne sur téléphone).
    Guide : réservation au chapitre « Les rendez-vous », devis et factures à « Le devis », espace client à « Le client
    chez lui ». Démarrage : réservation à « Faire connaître son lien ». Présentation : lien vers la page. Les mémos
    `demarrage*.html` pointent vers la page Vidéos. Une seule vidéo joue à la fois (`guides.js`). Ajoutée au sitemap
  - APPLI : composant partagé `<app-video-help video="reservation|commercial|client" [bike]>` (bouton « Voir en vidéo ·
    48 s », fenêtre avec la vidéo, la balise `<video>` n'existe que fenêtre ouverte). Placé à côté de l'affiche QR
    (Paramètres), sur les listes de devis et de factures vides, et sur l'accueil de l'espace client (version vélo si
    tous les ateliers du client sont `CYCLE`). Lien « Vidéos » à côté de « Prise en main » sur le tableau de bord
  - LANDING : la grande vidéo reste seule ; un lien « Plus de vidéos » sous elle mène à la page Vidéos
  - Aucune migration, aucune dépendance ajoutée

- **Vidéos courtes de l'espace client, TVA d'une facture de l'espace client (v0.90.1 / frontend 1.90.1)** :
  - VIDÉOS : « L'espace client », vu par le client sur téléphone, en version garage auto (Camille
    Durand, Garage des Tilleuls) et atelier vélo (Léa Martin, Atelier Rayon Vert), 47 à 48 s, sans
    son : accueil, suivi d'une réparation, message au garage, devis signé, factures, carnet de santé.
    `video-tool/` : `FILM=client` (`CLIENT_FILM`), nouveaux plans `client-accueil`, `client-suivi`,
    `client-message`, `client-factures`. Fichiers non commités : dossier partagé du projet,
    `video/mon-petit-atelier-client-{auto,velo}.mp4`. Landing inchangée
  - FIX : la ligne « TVA » du détail d'une facture dans l'espace client restait vide :
    `GET /client-portal/invoices/{id}` ne renvoyait pas `totalTva`
  - Aucune migration, aucune dépendance ajoutée

- **Type d'atelier à l'inscription et anti-robot des formulaires publics (v0.90.0 / frontend 1.90.0)** :
  - CONTEXTE : liste « bêta ouverte à tous » du 14/11. Anne garde la validation des ateliers à la main
  - INSCRIPTION : le formulaire `/inscription` demande le type d'atelier (garage auto, moto, vélo, auto
    et vélo), gardé dans `workshop_creation_requests.garage_type` (migration 075) et repris à la
    création de l'atelier quand l'admin valide. Affiché dans la liste admin des demandes et dans l'alerte
    e-mail à l'équipe. Une demande sans type (ancienne page, appel direct) reste un garage auto ; type
    inconnu → 400. `GarageType.label()` (repris par `Garage.getActivityLabel()`)
  - ANTI-ROBOT (`util/BotCheck`, sans service tiers ni dépendance) : champ piège invisible `website` et
    temps de remplissage `fillMs` (moins de 3 s = robot) sur la demande d'atelier et le formulaire de
    contact d'un atelier. Un robot reçoit la même réponse qu'un humain, rien n'est enregistré ni envoyé.
    Un `fillMs` absent est accepté (page restée en cache pendant un déploiement). Demande d'atelier :
    format de l'e-mail et longueur des champs contrôlés (400), et **une seule demande par adresse sur
    24 h** (les suivantes répondent 201 sans e-mail) : une adresse saisie en boucle ne reçoit pas un
    accusé à chaque fois
  - LIMITE : un robot qui appelle l'API directement passe le champ piège et le temps ; restent les
    limites par IP et par adresse. Un captcha (Cloudflare Turnstile) demanderait un compte Cloudflare
  - SUPPR : l'ancienne page `/demander-atelier` (`request-workshop`, liée nulle part, sans CGU ni DPA)
    redirige vers `/inscription`
  - TESTS : `WorkshopRequestFormTest` (6), `BotCheckTest` (1), `WorkshopRequestApprovalTest` vérifie le
    type repris. 491 → 498 tests backend, 37 front. Vérifié sur PostgreSQL 16 : demande vélo → atelier
    créé en `CYCLE`, doublon, champ piège, envoi trop rapide ignorés sans e-mail. Aucune dépendance ajoutée

- **Quatre vidéos courtes par module, solde d'une facture avec acompte réparé (v0.89.1 / frontend 1.89.1)** :
  - VIDÉOS : « Réservation en ligne » et « Devis et factures », chacune en version garage auto
    (Garage des Tilleuls) et atelier vélo (Atelier Rayon Vert), 46 à 48 s, sans son. Pour les guides,
    les e-mails de prospection et les réseaux ; la landing garde les vidéos d'ensemble.
    `video-tool/` : `FILM=reservation|commercial` dans `build.mjs` (`BOOKING_FILM`,
    `COMMERCIAL_FILM`), nouveaux plans `lien-reservation` (adresse et affiche QR code, adresse de
    production affichée), `email-confirmation` (l'e-mail reçu par le client), `devis` (devis créé
    depuis le catalogue puis envoyé), `paiement` (solde d'une facture avec acompte). Fichiers non
    commités : dossier partagé du projet, `video/mon-petit-atelier-{reservation,commercial}-{auto,velo}.mp4`
  - FIX : **« Solder la facture » échouait sur une facture avec acompte** dès que la soustraction
    tombait mal en JavaScript (808,20 − 400 = 408,20000000000005, refusé par l'API comme dépassant
    le reste à payer ; toast « Erreur lors du solde de la facture »). Reste arrondi au centime dans
    `invoice-detail.component.ts`
  - FIX : bouton « Créer le devis » de la colonne de droite écrasé à la hauteur de son texte
    (`flex: 1` dans une colonne) ; icône de téléphone remplacée par une coche sur « Créer le devis »
    et « Créer la facture »
  - À SAVOIR : le formulaire de devis dessine une voiture sur la carte d'un vélo (visible dans la
    vidéo vélo). Inchangé
  - Aucune migration, aucune dépendance ajoutée

- **Inscription d'un atelier réparée (v0.89.0 / frontend 1.89.0)** :
  - CONTEXTE : défauts trouvés au ré-audit avant bêta du 14/11, reproduits en local
  - FIX : **l'e-mail de bienvenue ne partait jamais à la validation d'une demande d'atelier.**
    `AdminController` appelait `AuthService.sendFirstConnectionEmail(String)`, en `REQUIRES_NEW` :
    le compte tout juste créé n'était pas encore en base pour cette transaction (« User not found »),
    et l'écran admin ne le signalait pas. Jeton et e-mail sont désormais faits dans la transaction de
    la validation (comme pour un mécanicien) ; un envoi en échec n'annule pas l'ouverture de l'atelier
    et reste dans la file d'e-mails
  - SEC : **valider une demande faite avec une adresse déjà connue déplaçait ce compte** (gérant d'un
    autre atelier, client, admin) dans le nouvel atelier, en GARAGE_OWNER. La validation est
    refusée en 409 si un compte existe pour cette adresse (casse ignorée,
    `UserRepository.existsByEmailIgnoreCase`). `createOrUpdateOwnerFromWorkshopRequest` devient
    `createOwnerFromWorkshopRequest`
  - E-MAILS : à chaque demande du formulaire public, accusé de réception au garagiste
    (`sendWorkshopRequestReceivedEmail`) et alerte à l'équipe (`sendWorkshopRequestAdminNotification`,
    lien vers `/admin/workshop-requests`), champs échappés. Adresse : `ADMIN_NOTIFICATION_EMAIL`
    (`app.admin.notification-email`, défaut l'adresse de contact). Un échec d'envoi ne perd pas la demande
  - FRONT : l'admin (liste des demandes et tableau de bord) affiche un toast : atelier ouvert et
    e-mail parti, e-mail non parti (renvoyer vers « Mot de passe oublié »), ou le message du 409
  - TESTS : `WorkshopRequestApprovalTest` (3), `WorkshopRequestNotificationTest` (3). 485 → 491 tests
    backend. Vérifié en local sur PostgreSQL 16 : demande → deux e-mails, validation → e-mail de
    bienvenue, mot de passe choisi par son lien, connexion ; demandes avec l'adresse d'un gérant et
    d'un admin refusées, comptes inchangés. Aucune migration, aucune dépendance ajoutée

- **Guides publiés réécrits, version auto et version vélo (v0.88.0 / frontend 1.88.0)** :
  - GUIDES : `presentation.html`, `onboarding.html` et `guide.html` réécrits pour des lecteurs
    manuels : 7 400 → environ 2 500 mots. Le guide suit une journée d'atelier (le matin, rendez-vous,
    arrivée du client, atelier, devis, facture, client chez lui, suivi, réglages, souci) ; une tâche =
    un titre, des étapes numérotées, une capture. Décor éditorial (folio, éditions, carnets) retiré
  - AUTO / VÉLO : chaque page a un sélecteur « Garage auto / Atelier vélo » (`<html data-v>`,
    éléments `data-only="auto|velo"`, `shared/guides.css` et `shared/guides.js`), mémorisé
    (`localStorage` `mpa-guide-version`), lien direct `?atelier=velo` (ou `#velo`). La moto suit la
    version auto. Les liens « Prise en main » et « Guide utilisateur » du tableau de bord ouvrent la
    bonne version. La présentation lit la vidéo auto ou vélo. `shared/atelier.js` supprimé (inutilisé)
  - CAPTURES : 5 captures vélo ajoutées à `captures-tool` (`velo-planning`, `velo-formulaire`,
    `velo-prestations`, `velo-accueil-rapide`, `velo-facture-pdf`). 58 captures qu'aucun guide
    n'utilisait retirées ; `captures/README.md` liste celles qui servent
  - FIX : **le type d'atelier n'était jamais enregistré.** `PUT /garages/{id}` ignorait `garageType`
    (le builder pose AUTO par défaut) et `GarageResponse` ne le renvoyait pas : le sélecteur « Type
    d'activité » des Paramètres revenait toujours à « Garage automobile », et un atelier ouvert par
    une demande d'inscription (toujours créé en AUTO) ne pouvait devenir atelier vélo que par l'admin.
    `GarageManagementService.setGarageType` (400 si inconnu), `GarageResponse.garageType`
  - ASSISTANT : « Type d'atelier » à l'étape Infos atelier ; les prestations proposées à l'étape
    suivante en dépendent. `AuthService.updateGarageType` met le profil à jour : menus et libellés
    vélo sans reconnexion (aussi après un changement dans les Paramètres)
  - TESTS : `GarageTypeChangeTest` (3). 482 → 485 tests backend, 37 front. Aucune migration, aucune
    dépendance ajoutée

- **Vidéo de présentation pour les ateliers vélo (v0.87.0 / frontend 1.87.0)** :
  - VIDÉO : 84 s, sans son, tournée sur l'« Atelier Rayon Vert » par `video-tool/`
    (`VARIANT=velo node record.mjs` puis `VARIANT=velo node build.mjs`, plans dans
    `scenes-velo.mjs`, textes dans `BIKE_FILM`) : réservation d'un vélo de ville sur téléphone,
    « À traiter aujourd'hui », PV d'entrée d'un vélo crevé, inspection du VAE de Léa, devis signé
    depuis l'espace client, facture, carnet de santé du vélo. Fichier
    `front/src/media/presentation-velo.mp4`, affiche `assets/video/presentation-velo-poster.jpg`
  - LANDING : sélecteur « Garage auto / Atelier vélo » au-dessus de la vidéo ; lien direct
    `monpetitatelier.app/#video-velo` (ouvre la vidéo vélo et y fait défiler). Le mémo
    `demarrage-velo.html` pointe dessus
  - VU AU TOURNAGE, CORRIGÉ : la bande de padding au-dessus de l'en-tête collant du PV de réception
    laissait voir la liste défiler ; l'en-tête de la fiche RDV coupait le libellé du véhicule au
    deuxième mot (« Gazelle Ultimate » / « C8 - n° de série… ») : coupé désormais avant la plaque
    ou le n° de série ; devis de l'espace client : 🚲 au lieu de 🚗 pour un vélo (champ `bike`)
  - SEED : le vélo de Julien Pagès (Atelier Rayon Vert) a un type (ville) et un n° de série
  - Aucune migration, aucune dépendance ajoutée. 482 tests backend, 37 front

- **Démo vélo : atelier « Atelier Rayon Vert », essai vélo, captures et mémo (v0.86.0 / frontend 1.86.0)** :
  - CONTEXTE : lot 4 (dernier) du plan « terminer la partie atelier vélo » (13/11)
  - DÉMO : 5e atelier du seed, « Atelier Rayon Vert » (`CYCLE`, Nantes, slug `atelier-rayon-vert`),
    créé par `ShowcaseGarageSeeder` avec `Identity.bikeShowcase()` (nouveau champ `bike` de
    `Identity`, scénario `seedBikeWorkshop`). Plutôt qu'enrichir « L'Atelier du Cycle », qui sert
    aux tests : l'essai sans inscription a besoin d'un scénario rejouable. 9 clients, 10 vélos sans
    plaque ni kilométrage, VAE en révision avec PV, inspection vélo rouge/orange et devis envoyé,
    carnet de santé, et une cause pour chaque ligne de « À traiter » (pièce de cargo en retard,
    transmission à facturer, réservation à confirmer, devis qui expire, facture échue d'un client
    pro). Comptes `demo.velo@monpetitatelier.fr`, `demo.velo.meca@monpetitatelier.fr`,
    `lea.martin@example.com`, ajoutés à la RAZ. Détail : `docs/10-ATELIER-DE-DEMONSTRATION.md`
  - ESSAI SANS INSCRIPTION : la landing propose « garage auto » ou « atelier vélo ».
    `POST /auth/demo` accepte un corps facultatif `{"garageType":"CYCLE"}` (`DemoSandboxRequest`) ;
    sans corps, garage auto comme avant
  - PDF : l'en-tête disait « Atelier automobile » pour tout le monde. `Garage.getActivityLabel()`
    (« Atelier vélo », « Atelier moto », « Atelier auto et vélo »). « Vélo concerné » /
    « Identification du vélo » sur devis, OR, PV et rapport d'inspection d'un vélo
  - PV DE RÉCEPTION : plus de kilométrage ni de niveau de carburant pour un vélo (saisie,
    récapitulatif, fiche du PV). Fiche OR : plus de silhouette de voiture pour un vélo. Espace
    client : « À surveiller sur ce vélo »
  - SUPPORTS : 12 captures `front/public-docs/captures/velo-*.png` (`ONLY=velo npm run capture`),
    mémo `front/public-docs/demarrage-velo.html` (servi sous `/docs/demarrage-velo.html`, ajouté
    au sitemap)
  - TESTS : `DemoSandboxServiceTest` (+1). 481 → 482 tests backend, 37 front. Vérifié sur
    PostgreSQL 16 : seed complet, « À traiter » (6 lignes), carnet de santé, numérotation sans
    collision, PDF devis/OR/PV/inspection, espace client de Léa, mécanicien 403 sur les factures,
    essai vélo et essai auto depuis la landing. Aucune migration, aucune dépendance ajoutée
  - RESTE : faire tester par un ou deux vrais ateliers vélo ; une page ou section vélo sur la landing

- **Ateliers vélo au quotidien : inspection, prestations de départ, e-mails (v0.85.0 / frontend 1.85.0)** :
  - CONTEXTE : lot 3 du plan « terminer la partie atelier vélo » (13/11)
  - INSPECTION : trois catégories vélo dans `InspectionItemCategory` (`DRIVETRAIN` « Transmission »,
    `WHEELS` « Roues », `FRAME` « Cadre et direction »), aucune migration (colonne `VARCHAR(30)`).
    Points par défaut et catégories proposées selon le véhicule (`defaultInspectionItems`,
    `inspectionCategoriesFor` dans `inspection-report.model.ts`) : pneus, roues, freins, chaîne,
    cassette, dérailleurs, câbles, cadre, direction, pédalier, éclairage, batterie et moteur (retirés
    pour un vélo dont le type est connu et n'est pas électrique). Un vélo reçu par un atelier qui
    n'est pas `CYCLE` prend ces points plutôt que le modèle auto de l'atelier.
    `RepairOrderResponse.vehicleType` / `bikeType` pour le savoir. Paramètres > modèle d'inspection :
    points et catégories vélo pour un atelier vélo. Libellés des nouvelles catégories dans le PDF,
    le carnet de santé et les icônes de la fiche OR
  - PRESTATIONS DE DÉPART : l'assistant de démarrage propose des prestations vélo à un atelier vélo
    (révision, révision VAE, crevaison, freins, plaquettes, vitesses, chaîne, dévoilage), auto et
    vélo à un atelier multi-activité (`core/models/service-presets.ts`). La catégorie de prestation
    est désormais posée à la création
  - E-MAILS ET SMS : « vélo » au lieu de « véhicule » pour un vélo (statut d'OR, rapport
    d'inspection, rappel d'entretien, carnet de santé, message de l'atelier, SMS véhicule prêt) :
    paramètre `boolean bike` sur les méthodes d'`EmailService` concernées. Aucun rappel de CT pour un
    vélo (`ReminderScheduler.sendMotReminders`). Le SMS « prêt » ne dit plus « Votre véhicule votre
    véhicule » quand marque et modèle manquent
  - NON FAIT (lot 4) : atelier vélo de démo, essai sans inscription vélo, captures
  - TESTS : `DueDateReminderSchedulerTest` (+1, vélo sans rappel CT), `inspection-report.model.spec.ts`
    (3). 480 → 481 tests backend, 34 → 37 front. Aucune migration, aucune dépendance ajoutée

- **Ateliers vélo utilisables : vélo sans plaque, réservation, documents (v0.84.0 / frontend 1.84.0)** :
  - CONTEXTE : lots 1 et 2 du plan « terminer la partie atelier vélo » (13/11). Avant, créer un
    vélo depuis le back-office partait en 400 (`VehicleRequest.registrationNumber` en
    `@NotBlank`), la réservation en ligne exigeait une immatriculation et enregistrait le vélo
    comme une auto, et un atelier multi-activité ne pouvait pas enregistrer de vélo
  - IDENTIFICATION : `VehicleService.validateIdentification` — une auto exige sa plaque, un vélo
    sa marque **ou** son numéro de série. `resolveVehicleType(garage, demandé)` : vélo pour un
    atelier `CYCLE`, au choix pour `MULTI`, auto sinon (moto comprise, pas de type `MOTO`).
    Appliqué au back-office et à l'espace client. Doublons d'un vélo par numéro de série (casse,
    espaces, tirets ignorés), jamais sans numéro ; 409 si le numéro existe déjà dans l'atelier
  - TYPE DE VÉLO : enum `BikeType` (`ROAD`, `MOUNTAIN`, `CITY`, `ELECTRIC`, `CARGO`, `OTHER`),
    facultatif, colonne `vehicles.bike_type` (migration 074). Libellés : `BikeType.label()` et
    `core/models/bike-types.ts`
  - RÉSERVATION : `GaragePublicResponse.garageType`. Chez un atelier vélo, l'étape « Votre
    vélo » demande type, marque, modèle et n° de série facultatif (au moins type, marque ou
    n° de série). `slot_reservations.serial_number` / `bike_type` (migration 074) les gardent
    jusqu'au code. Le vélo est créé en `CYCLE` ; un n° de série connu sous un autre client n'est
    pas rattaché (RDV sans vélo). Client connecté : seuls ses vélos sont proposés
  - LIBELLÉS : `Vehicle.getDisplayLabel()` donne « Marque Modèle - n° de série X » pour un vélo
    (repris par les listes, e-mails, OR, devis, factures, PV). `getIdentifier()` /
    `getIdentifierLabel()` : les PDF (devis, OR, inspection, PV) impriment « N° de série » et plus
    de kilométrage pour un vélo. `AuthResponse.garageType` → `AuthService.isBikeWorkshop()` : menu
    « Vélos », liste sans kilométrage ni CT, fiche vélo (n° de série, type, sans illustration de
    voiture ni compteur), formulaires en ligne (devis, OR, RDV, fiche client) avec type et n° de
    série, OR sans kilométrage, accueil rapide par n° de série, marque ou client. La recherche
    « par plaque » trouve aussi un n° de série. L'astérisque trompeur « Kilométrage à l'entrée »
    de l'OR est retiré pour tous
  - ESPACE CLIENT : type de vélo, `alert()` remplacés par des toasts
  - SESSION : `garageType` n'arrive qu'à la connexion suivante ; avant, le front garde les
    libellés auto (la fiche véhicule relit la fiche atelier en repli)
  - NON FAIT (lots 3 et 4) : inspection par défaut et catégories vélo, catalogue de départ,
    textes des e-mails (« Votre véhicule est prêt »), démo vélo, essai sans inscription vélo
  - TESTS : `BikeVehicleTest` (7), `bike-types.spec.ts` (3). 472 → 480 tests backend, 31 → 34 front.
    Vérifié sur PostgreSQL 16 : vélo créé sans plaque, doublon par n° de série, 400 sans marque ni
    n° de série, réservation publique complète sur « L'Atelier du Cycle » (vélo créé en `CYCLE`),
    les 6 parcours e2e toujours au vert. Aucune dépendance ajoutée

- **Essai sans inscription : un atelier jetable par visiteur (v0.83.0 / frontend 1.83.0)** :
  - PARCOURS : lien « Essayer sans inscription » sous les boutons du haut de la landing, affiché
    seulement si `GET /auth/demo` répond `enabled`. `POST /auth/demo` crée une copie du Garage des
    Tilleuls (`ShowcaseGarageSeeder.seed(password, Identity)`, slug `essai-…`, SIRET fictif en
    `000…` avec clé de Luhn) et ouvre la session du gérant (cookies comme une connexion). Bandeau
    noir permanent `<app-demo-banner>` (« Atelier d'essai… Effacé vendredi à 23 h 42 », bouton
    « Créer mon vrai atelier »)
  - CLOISONNEMENT : chaque essai est un atelier à part (`garages.demo`, `demo_expires_at`,
    migration 073), invisible des autres visiteurs. Comptes en `@essai.monpetitatelier.invalid`
    (`util/DemoSandbox`), mot de passe aléatoire jamais communiqué, adresse non modifiable
  - AUCUN ENVOI RÉEL (`DemoSandboxGuard`) : un e-mail est simulé (écrit dans `email_queue` en
    `SENT` avec « Envoi simulé (atelier d'essai) ») s'il part d'une session d'essai (drapeau de fil
    posé par `JwtAuthenticationFilter`, recopié dans les tâches `@Async` par un `TaskDecorator`),
    s'il est rattaché à un atelier d'essai, s'il vise le domaine réservé, ou si son destinataire
    n'est connu que d'ateliers d'essai (relances planifiées, mot de passe oublié). Un vrai client
    d'un vrai atelier dont un visiteur a recopié l'adresse continue de recevoir ses e-mails. SMS
    et push coupés aussi. Réservation publique refusée sur un atelier d'essai (400, vitrine
    `bookingEnabled: false`), formulaire de contact ignoré, ni annuaire ni géocodage
  - LIMITES : 3 essais par IP et par jour (en mémoire), 200 ateliers d'essai actifs au plus
    (429 au-delà). `DemoSandboxCleanupScheduler` (toutes les 15 min, ShedLock) supprime les essais
    échus par `GarageForceDeleteService`, journal d'audit compris
  - CONFIG : `DEMO_SANDBOX_ENABLED` (**`false` par défaut, partout**), `DEMO_SANDBOX_LIFETIME_HOURS`
    (24), `DEMO_SANDBOX_MAX_PER_IP` (3), `DEMO_SANDBOX_MAX_ACTIVE` (200). `ShowcaseGarageSeeder`
    n'est plus conditionné au seed (il ne fait rien tant qu'on ne l'appelle pas) ; l'alignement des
    compteurs de numérotation passe dans `DocumentSequenceSync`
  - TESTS : `DemoSandboxGuardTest` (5, H2), `DemoSandboxServiceTest` (5). 460 → 472 tests backend.
    Vérifié sur PostgreSQL 16 : essai créé, « À traiter » rempli, client à adresse réelle créé et
    devis envoyé (simulés tous les deux), numéro de devis sans collision, réservation 400, essai
    échu supprimé avec son compte d'espace client et son journal
  - Aucune dépendance ajoutée

- **Supports de présentation complétés (v0.82.0 / frontend 1.82.0)** :
  - MÉMO : `front/public-docs/demarrage.html` (servi sous `/docs/demarrage.html`), deux pages A4 à
    laisser à un atelier après une démo : ce qu'il a vu, ouvrir son atelier, la première semaine,
    les questions fréquentes (prix de la bêta, hébergement, mécaniciens, moto/vélo, 2027), liens
    vidéo / guide / support. Bouton « Imprimer / PDF ». Ajouté au `sitemap.xml`
  - JOURNAL DES E-MAILS : enfin relié à un menu, Paramètres > Conformité > « Journal des e-mails »
    (onglet de `garage-settings`, qui importait déjà le composant). La route
    `/settings/notifications-log` reste
  - PDF : le badge de statut des factures, devis et OR imprimait le nom de l'enum
    (« PARTIALLY_PAID », « PAID »). Libellés français dans `PdfGeneratorService`
    (`invoiceStatusLabel`, avoir au masculin), test `PdfStatusLabelTest`
  - CAPTURES : `captures-tool/capture.mjs` fait désormais les captures qui restaient à la main
    (modales Accueil rapide et règlement, QR code, PDF via `pdftoppm`, première connexion, accueil
    de l'assistant de démarrage), toutes sur le Garage des Tilleuls. Reste à la main :
    `06-reception-moto.png`
  - FAQ des guides alignée sur la landing : « Combien ça coûte ? » (bêta gratuite, préavis de
    30 jours) et « Où sont hébergées mes données ? » (Amsterdam, Railway) dans `guide.html` et
    `docs/06-GUIDE-ONBOARDING.md`
  - Aucune migration, aucune dépendance ajoutée

- **Vidéo de présentation v2 (v0.81.1 / frontend 1.81.1)** : plans retournés sur la base de
  démonstration corrigée (la tuile « Factures impayées » affichait 0 € dans la v1), 78 s au lieu
  de 82. `front/src/media/presentation.mp4` remplacé (faststart), durée annoncée sur la landing
  passée à « 1 min 18 ». Affiche inchangée (premier plan identique)

- **Landing page refaite autour de la vidéo de présentation (v0.81.0 / frontend 1.81.0)** :
  - LANDING : la vidéo (78 s depuis la v0.81.1, sans son) remplace le faux tableau de bord du haut de page. Lecture
    au clic seulement (`preload="none"`), affiche tirée du premier plan, bouton « Voir la vidéo »
    dans le hero et lien « Vidéo » dans le menu. Lien direct à partager :
    `monpetitatelier.app/#video` (défilement géré par le composant). Textes alignés sur l'outil
    actuel : « bêta ouverte, gratuite » au lieu d'« essai gratuit », six fonctionnalités (dont
    « À traiter aujourd'hui », inspection sur téléphone, devis signés, Factur-X), bandeau
    « Facture électronique 2027 », trois étapes de démarrage, FAQ de 2 à 6 questions (prix,
    moto/vélo, mécaniciens, facture électronique)
  - VIDÉO : fichier dans `front/src/media/presentation.mp4`, servi sous `/media/`, **hors de
    `/assets/`** pour que le service worker ne la mette pas en cache (il ne gère pas les requêtes
    partielles, ce qui casse la lecture sur Safari). Pour publier une nouvelle version : remplacer
    ce fichier, et `front/src/assets/video/presentation-poster.jpg` si le premier plan change
  - FIX : les icônes des cartes de fonctionnalités n'apparaissaient pas (le sanitizer d'Angular
    retirait les `<svg>` passés par `[innerHTML]`). `bypassSecurityTrustHtml` sur ces constantes
  - PARTAGE : balises Open Graph en URL absolues (les réseaux ignoraient le chemin relatif),
    image 1200×630 `assets/images/og-image.jpg`, `og:video`, `canonical`, données structurées
    `SoftwareApplication`. Titre et description de la page revus pour le référencement
  - SEO : `robots.txt` pointait vers un sitemap sur un domaine faux (`monpetitelatelier.fr`) ;
    `sitemap.xml` ajouté (accueil, inscription, docs publiées, pages légales)
  - CORRIGÉ : la page d'inscription disait « Données hébergées en France » (serveurs à Amsterdam),
    la politique de confidentialité nommait un « prestataire en France/UE » au lieu de Railway.
    « Atelier moto » ajouté au type d'activité des Paramètres (l'enum, les catégories et la
    réception le géraient déjà)
  - Aucune migration, aucune dépendance ajoutée

- **Vidéo de présentation tournée et montée par script (v0.80.0 / frontend 1.80.0)** :
  - OUTIL : dossier `video-tool/` (mode d'emploi dans son README). `record.mjs` joue 7 plans dans
    Chromium sur l'atelier « Garage des Tilleuls » (réservation sur téléphone, tableau de bord,
    agenda, inspection, devis signé par la cliente, facture, espace client) avec un curseur
    visible ; `build.mjs` monte ≈ 80 s en 1080p (cadres navigateur / téléphone, textes, cartons,
    fondus, musique facultative). Captures CDP en boucle plutôt que le screencast, qui ne rend
    pas le `deviceScaleFactor`. Aucune dépendance ajoutée (Playwright et ffmpeg de l'environnement)
  - FIX : l'en-tête du tunnel de réservation affichait le **slug** de l'atelier
    (« garage-des-tilleuls ») à partir de l'étape 2 : nom mémorisé dans `BookingState.garageName`
  - FIX : en mode flashcard de l'inspection sur téléphone, la barre de navigation du bas
    (z-index 300) recouvrait « Suivant » : un point orange ou rouge bloquait la suite. Overlay à 400
  - FIX : sur téléphone, le bloc « Votre réponse » (Accepter et signer / Refuser) d'un devis de
    l'espace client était masqué ; l'action n'était accessible que par le bouton flottant
    « télécharger ». Il reste visible

- **Sentry front, hébergeur dans les pages légales, sauvegardes plus parlantes (v0.79.1 / frontend 1.79.1)** :
  - SENTRY : DSN du projet front renseigné dans `environment.prod.ts` (organisation hébergée en
    UE, `ingest.de.sentry.io`). Le DSN n'est pas un secret. Le back avait déjà `SENTRY_DSN`
  - LÉGAL : Railway Corp. (548 Market St PMB 68956, San Francisco) nommé comme hébergeur du
    serveur et de la base, serveurs à Amsterdam, dans les mentions légales, la politique de
    confidentialité et le DPA (sous-traitant ultérieur). Sentry précisé « données dans l'UE ».
    Toujours absents faute d'immatriculation : forme juridique, SIRET, adresse de l'éditeur
  - SAUVEGARDES : l'étape des fichiers envoyés échouait sur « Could not connect to the endpoint
    URL » sans dire pourquoi (valeurs masquées). Elle dit maintenant si `S3_ENDPOINT` n'a pas de
    `https://`, est une adresse interne, ou est injoignable. Cause probable à corriger dans les
    secrets GitHub, pas dans le code

- **Documentation à jour et nouvelles captures (v0.79.0 / frontend 1.79.0)** :
  - DOCS PUBLIÉES (`front/public-docs/`) : `guide.html`, `onboarding.html` et `presentation.html`
    alignés sur l'outil actuel (« À traiter aujourd'hui », carnet de santé, client professionnel,
    Factur-X, révision de devis, pièce attendue, non-présenté, code de réservation, annuaire,
    droits du mécanicien, verrouillage et double authentification). Nouveau chapitre 12
    « Équipe & sécurité » du guide. Les trois liens morts vers `docs/index.html` pointent vers
    `presentation.html`
  - CAPTURES : une quarantaine regénérées sur l'atelier de démonstration « Garage des Tilleuls »
    par `captures-tool/capture.mjs` (session par cookie, identifiants lus par l'API, locale fr-FR,
    bandeaux cookies et PWA masqués). Les captures admin (`14-admin-*`) ne sont **jamais**
    commitées : `front/public-docs/` est servi publiquement
  - DOCS INTERNES : README, `docs/01` à `06` et la brochure réécrits ou corrigés ; plusieurs
    affirmations fausses retirées (`/api/v1`, Angular Material, cache, iframe d'intégration
    bloquée par `X-Frame-Options`, offre commerciale expirée)
  - À SAVOIR : le délai d'annulation client (24 h) n'est pas réglable dans
    l'interface. Aucun code applicatif modifié

- **Atelier de démonstration « Garage des Tilleuls » (v0.78.0 / frontend 1.78.0)** :
  - DÉMO : 4e atelier du seed (`ShowcaseGarageSeeder`, appelé en fin de `DataSeeder.seedData`),
    fait pour présenter l'outil à un garagiste, et pour les captures et la vidéo. Une journée
    cohérente, dates relatives au chargement : véhicule sur le pont avec PV d'entrée, inspection
    vert/orange/rouge et devis envoyé à accepter depuis l'espace client ; carnet de santé
    (inspection envoyée il y a 70 jours, points rouverts) ; et une cause visible pour chaque ligne
    de « À traiter » (à facturer, pièce en retard, RDV en ligne à confirmer, devis révisé qui
    expire, facture échue avec acompte). Montants calculés depuis les lignes (`MoneyMath`),
    règlements dans `invoice_payments`, client professionnel (SIREN, TVA), mentions légales
    complètes (Factur-X sans réglage préalable). Comptes `demo@monpetitatelier.fr` (gérant),
    `demo.meca@monpetitatelier.fr`, `camille.durand@example.com` (cliente). Adresses clients en
    `example.com`, téléphones dans les plages fictives ARCEP. Scénario et contenu :
    `docs/10-ATELIER-DE-DEMONSTRATION.md`. Ajouté aux slugs et comptes de la RAZ
  - CORRIGÉ (seed) : les numéros posés en dur ne passaient pas par `invoice_sequences`,
    `quote_sequences`, `repair_order_sequences` : le premier document créé à la main le même mois
    (factures) ou le même jour (devis, OR) repartait de 0001 et tombait en 409.
    `DataSeeder.syncDocumentSequences` aligne les compteurs sur les numéros existants
  - CORRIGÉ (seed) : les trois ateliers historiques n'avaient pas de médiateur, donc toute
    émission de facture était refusée en démo (art. L616-1). CM2C renseigné
  - CORRIGÉ (prod) : **aucun IBAN ni BIC ne pouvait être enregistré dès que le chiffrement au
    repos est actif.** Chiffrés (« ENC: » + base64), un IBAN occupe 80 caractères et un BIC 52,
    pour des colonnes de 50 et 20 (migration 031, antérieure au chiffrement). Migration 072 : les
    deux colonnes passent à 255
  - VÉRIFIÉ sur PostgreSQL 16 : base vierge et RAZ admin, signaux « À traiter » attendus,
    carnet de santé, devis accepté depuis l'espace client, facture émise et PDF Factur-X,
    numérotation sans collision (atelier de démo et Garage Martin), mécanicien 403 sur les
    factures. 460 tests backend au vert. Aucune dépendance ajoutée

- **Préparation de l'annuaire des ateliers (v0.77.0 / frontend 1.77.0)** :
  - CONTEXTE : une place de marché façon Doctolib (trouver un atelier par prestation ou par
    proximité) est repoussée tant qu'il n'y a pas assez d'ateliers par zone : un annuaire vide fait
    fuir. Ce lot prépare les données, **sans aucune page publique nouvelle**
  - ACCORD : case « Apparaître dans l'annuaire Mon Petit Atelier » dans Paramètres > Informations,
    **décochée par défaut** (`garages.directory_listed`, datée par `directory_listed_at`), passée
    par `PUT /garages/{id}` (`directoryListed`, absent = inchangé). Journal d'activité
    `GARAGE:DIRECTORY_LISTED` / `_UNLISTED` (nouvelle catégorie `GARAGE` du filtre)
  - CORRIGÉ : la recherche d'ateliers du portail client (`GET /client-portal/garages/search`)
    listait **tous les ateliers actifs**, e-mail et téléphone compris, sans leur accord, et les
    chargeait tous en mémoire (`findAll`). Requête en base (`GarageRepository.searchDirectory`) :
    seuls les ateliers actifs, avec le module Agenda, **qui ont coché la case**. Conséquence : la
    liste est vide après déploiement tant qu'aucun atelier n'a coché
  - POSITION : `garages.latitude` / `longitude` / `geocoded_at`, calculées depuis l'adresse par
    `GeocodingService` (Base Adresse Nationale via la Géoplateforme IGN, `data.geopf.fr/geocodage`,
    gratuit, sans clé ; seule l'adresse est envoyée). Résultat écarté sous un score de 0,5.
    Déclenché après chaque changement d'adresse (`GarageAddressChangedEvent`, après commit, en
    tâche de fond : un échec ne bloque jamais l'enregistrement ; l'ancienne position est effacée).
    Rattrapage horaire (`GarageGeocodingScheduler`, HH:23, 20 ateliers, ShedLock) des ateliers sans
    position ; adresse introuvable retentée une fois par jour. Paramètres affiche « Adresse
    localisée sur la carte » ou « introuvable ». Config : `GEOCODING_ENABLED` (true),
    `GEOCODING_BASE_URL`. **Le serveur de production doit pouvoir appeler `data.geopf.fr`**
  - CATÉGORIE : `garage_services.category`, enum `ServiceCategory` (15 valeurs, une par
    prestation, facultative ; valeur inconnue → 400). Libellés et filtrage par type d'atelier dans
    `core/models/service-categories.ts` (un atelier vélo ne voit pas « Climatisation »). Renvoyée
    aussi par la vitrine publique, qui ne l'affiche pas encore. Le nom reste libre
  - MIGRATIONS : 070 (position + accord), 071 (catégorie). Aucune dépendance ajoutée
  - TESTS : `GeocodingServiceTest` (4, faux service HTTP local), `GarageLocationServiceTest` (4),
    `GarageDirectoryListingTest` (6), `GarageDirectoryTest` (3, H2), `service-categories.spec.ts`
    (3). 443 → 460 tests backend, 28 → 31 front. Vérifié sur PostgreSQL 16 : migrations sur une
    base peuplée par la v0.76, recherche vide puis atelier listé après accord, catégorie posée,
    retirée, refusée en 400, mécanicien 403 sur la fiche atelier, géocodage réel contre un faux
    service (position enregistrée) et service injoignable (simple WARN)
  - ÉTAPE SUIVANTE (non faite) : page publique par ville ou rayon + catégorie, renvoyant vers les
    pages de réservation existantes, quand une zone compte une dizaine d'ateliers listés
  - À SAVOIR : le sélecteur « Type d'activité » des Paramètres ne propose pas `MOTO` (l'enum le
    connaît). Inchangé ici

- **Sessions qui durent, « À traiter aujourd'hui », parcours admin en e2e (v0.76.0 / frontend 1.76.0)** :
  - SESSIONS : le front renouvelle la session tout seul. Sur un 401, `errorInterceptor` appelle
    `POST /auth/refresh` (cookie `refresh_token`, 7 jours, rotation à chaque usage) puis rejoue
    l'appel ; l'utilisateur ne voit rien. Plusieurs appels en échec en même temps partagent un seul
    renouvellement (`AuthService.refreshSession`). L'appel est rejoué même si le renouvellement
    échoue : un autre onglet a pu renouveler entre-temps. Second 401 → session refermée et toast,
    comme avant. Conséquence : une session reste ouverte tant que l'application est utilisée au
    moins une fois par semaine ; fermée au bout de 7 jours sans usage. Les sessions « voir en tant
    que » n'ont pas de refresh token : toujours 30 minutes. Aucun changement côté API
  - À TRAITER : `GET /garages/{g}/dashboard/attention` (`AttentionService`) et carte « À traiter
    aujourd'hui » en haut du tableau de bord, triée urgent d'abord puis le plus ancien, chaque ligne
    ouvrant la fiche concernée (5 lignes, « Tout afficher »). Signaux : pièce en retard sur sa date
    prévue (urgent) ou attendue aujourd'hui ; OR « Pièces attendues » sans date depuis 3 jours ;
    travaux terminés non facturés (urgent à 3 jours) ; devis envoyé qui expire sous 3 jours
    (urgent) ou sans réponse depuis 5 jours ; facture échue impayée (urgent au-delà de 30 jours,
    reste à payer affiché) ; RDV à confirmer (urgent s'il a lieu sous 24 h). Calculé à la lecture,
    rien de stocké, aucune notification. **Le mécanicien** ne reçoit ni « à facturer », ni
    impayés, ni montant de devis (`canSeeFinance`). La carte est absente quand il n'y a rien
  - À SAVOIR : « terminé le » et « en attente depuis le » sont datés par la dernière modification
    de l'OR (il n'a pas de date de changement de statut) : une note ajoutée ensuite décale la date
  - E2E : `admin-double-authentification.spec.ts` — le mot de passe seul n'ouvre aucune session
    (API), association de l'application à la première connexion, code TOTP calculé par le test,
    page admin, puis seconde connexion où le code déjà utilisé est refusé et le suivant accepté.
    Compte `admin@test.com`. La clé est gardée dans le dossier temporaire pour qu'une relance sur
    la même base puisse se reconnecter. 5 → 6 parcours
  - TESTS : `AttentionServiceTest` (8), `error.interceptor.spec.ts` (3). 435 → 443 tests backend,
    25 → 28 tests front. Aucune migration, aucune dépendance ajoutée

- **Correctifs avant bêta, trois ajouts métier et Angular 21 (v0.75.0 / frontend 1.75.0)** :
  - RGPD : **le lien de désinscription des e-mails de relance était vide.** `unsubscribe_token`
    n'était jamais généré. Il l'est désormais à la création de chaque fiche (`Client.@PrePersist`),
    et la migration 067 en donne un aux fiches existantes. Le lien ouvre la page publique
    `/desinscription` du front, qui confirme par `POST /public/unsubscribe` (204, ou 404 si le
    jeton est inconnu). L'ancien `GET` est supprimé : les antivirus et aperçus de messagerie qui
    visitent les liens auraient désinscrit le client à son insu
  - SEC : **le jeton de session n'est plus dans `localStorage`.** Le front ne mémorise que le
    profil (`auth_user`, sans `token` ni `refreshToken`), n'ajoute plus d'en-tête `Authorization`
    et s'appuie sur le seul cookie httpOnly. `isLoggedIn()` = un profil est mémorisé ; cookie
    expiré → 401 → session refermée par l'intercepteur, comme avant. Le lien magique pose
    désormais les cookies (`util/AuthCookies`), la déconnexion efface aussi `refresh_token`.
    L'API renvoie toujours le jeton dans le corps (tests e2e, test de charge, clients d'API).
    **Condition : le front et l'API doivent être sur le même site** (`www.monpetitatelier.app` et
    `api.monpetitatelier.app` : oui). Une prévisualisation `*.vercel.app` branchée sur l'API de
    production ne peut plus se connecter (cookie `SameSite=Strict`)
  - SEC : le mécanicien ne reçoit plus les montants. `GET /dashboard` lui renvoie `null` pour le
    chiffre d'affaires, le facturé, l'encaissé et les impayés ; l'historique d'un véhicule ne
    contient plus ni factures ni montant des OR (`GarageAccessValidator.canSeeFinance`)
  - SEC : le portail client ne pouvait accepter ou refuser qu'un devis `SENT` en théorie ; en
    pratique le statut n'était pas vérifié (brouillon, annulé, expiré acceptables). 409 désormais
  - CARNET DE SANTÉ, ESPACE CLIENT : les points à suivre apparaissent sur la carte du véhicule
    (« Mes véhicules »), avec un lien vers le rapport. Seuls les points d'un rapport **envoyé au
    client** sont montrés, et seulement s'ils sont encore ouverts pour l'atelier
    (`VehicleHealthService.getFindingsSharedWithClient`)
  - PIÈCE ATTENDUE : trois champs facultatifs sur l'OR (migration 068 : `awaited_part`,
    `part_supplier`, `part_expected_date`), saisis sur la fiche d'un OR « Pièces attendues »
    (`PATCH /repair-orders/{id}/awaited-part`, ouvert au mécanicien). Date dépassée signalée en
    rouge. Le client voit la date prévue dans son suivi, pas la référence ni le fournisseur.
    NON FAIT : pas de rappel automatique à la date prévue, pas d'e-mail au client
  - RÉVISION DE DEVIS : « Réviser » sur un devis envoyé, refusé ou expiré
    (`POST /quotes/{id}/revise`) crée un brouillon aux mêmes lignes, avec son propre numéro, relié
    à l'ancien (migration 069, `quotes.revision_of_id`). L'ancien passe `CANCELLED` : le client ne
    peut plus l'accepter. Un devis ne se révise qu'une fois (on révise ensuite la révision). Liens
    « Remplace … » / « Remplacé par … » sur les deux fiches
  - ANGULAR 17 → 21 : `npm audit` sur les dépendances de production passe de 11 « high » à
    **0 vulnérabilité**. Les migrations automatiques de mise en forme (flux de contrôle,
    `CommonModule`) n'ont **pas** été appliquées : elles réécrivaient 80 fichiers sans rien changer
    au comportement. Changements nécessaires seulement : `provideZoneChangeDetection()` dans
    `main.ts` (Angular 21 est sans zone par défaut, l'application reste avec zone.js),
    `moduleResolution: bundler`, `QRCodeModule` → `QRCodeComponent`. Node 22 en CI
  - DÉPENDANCES (front) : `@angular/*` et CLI 17.3 → 21.2, `@angular/cdk` 21.2, TypeScript
    5.4 → 5.9, zone.js 0.14 → 0.15, `angularx-qrcode` 17 → 21, `@sentry/angular` 8 → 10 (la v8 ne
    couvre pas Angular 21). Aucune dépendance nouvelle, aucune côté Maven
  - DOCS PUBLIÉES DÉPLACÉES : Angular 21 refuse un asset hors du dossier du projet (`../docs`).
    `guide.html`, `onboarding.html`, `presentation.html`, `captures/` et `shared/` passent de
    `docs/` à `front/public-docs/`, toujours servis sous `/docs/…`. Le montage `./docs` dans
    nginx (docker-compose) n'a plus lieu d'être et est retiré
  - BUDGET : seuil d'erreur des styles de composant porté de 20 à 22 ko (`app.component.scss` et
    l'agenda dépassaient de 22 et 303 octets avec le nouveau compilateur)
  - TESTS : `UnsubscribeTokenTest` (1, H2), `FinanceVisibilityTest` (1), `QuoteRevisionTest` (5),
    `VehicleHealthServiceTest` (+2). 423 → 434 tests backend, 25 tests front, les 5 parcours e2e
    au vert sur Angular 21 avec la session par cookie seul. Vérifié sur PostgreSQL 16 :
    migrations 067 à 069, désinscription 204/404, révision, pièce attendue, montants masqués
  - À SAVOIR : les sessions durent toujours 1 h (durée du cookie), le front n'appelle pas
    `/auth/refresh`. Inchangé par ce lot

- **Tests de bout en bout des parcours critiques (v0.74.0 / frontend 1.74.0)** :
  - E2E : dossier `e2e/` (Playwright 1.63, Chromium), joué sur l'application complète : API,
    PostgreSQL peuplé par le `DataSeeder`, front `ng serve`. Quatre fichiers, cinq tests :
    facturation (client → facture → émission → PDF), réservation publique (prestation, créneau,
    véhicule, coordonnées, **code reçu par e-mail**, RDV visible du garage, puis espace client
    ouvert par le lien de bienvenue), devis (création, envoi, **acceptation par le client depuis
    l'e-mail**, dans un second navigateur), droits du mécanicien (menus, gardes du routeur, 403
    de l'API sur les factures et la fiche atelier)
  - E-MAILS : `e2e/mail-catcher.mjs` se fait passer pour l'API Resend (`RESEND_BASE_URL`) ;
    les tests y relisent le code de réservation et les liens magiques. Rien ne part, aucune
    modification du code applicatif
  - CI : job « Bout en bout (Playwright) » dans `ci.yml`, à chaque PR (~10 min). Traces et
    captures publiées dans l'artefact `rapport-e2e` en cas d'échec. Les parcours créent leurs
    données (suffixe unique) et tournent en série (`workers: 1`) sur la même base
  - DÉPENDANCE : `@playwright/test` 1.63.0, **devDependency du seul dossier `e2e/`** (ni le
    front ni l'API n'en dépendent). Mode d'emploi : `e2e/README.md`
  - À AJOUTER : le parcours admin, avec sa double authentification

- **Facture électronique : Factur-X et mentions de la réforme (v0.73.0 / frontend 1.73.0)** :
  - FACTUR-X : une facture ou un avoir **émis** (numéro attribué) est désormais un **PDF/A-3B**
    qui embarque `factur-x.xml`, au format UN/CEFACT CII, profil **EN 16931**
    (`FacturXService` pour le XML, `FacturXPdfAssembler` pour la pièce jointe, `/AF`
    « Data » et les métadonnées XMP avec le schéma d'extension Factur-X). Un brouillon reste un
    PDF simple. Le XML reprend les montants enregistrés ligne à ligne, jamais recalculés : le PDF
    et le XML ne peuvent pas diverger. Avoir : type 381, montants positifs, référence à la facture
    d'origine. Franchise en base : catégorie E, `VATEX-FR-FRANCHISE`. IBAN/BIC en moyen de
    paiement 58 quand ils sont renseignés
  - LIMITE VOULUE : un atelier qui **facture la TVA sans n° de TVA intracommunautaire** garde un
    PDF simple (journalisé en INFO) : son XML serait rejeté (BR-S-02). L'aide du champ dans
    Paramètres le dit. Un atelier en franchise sans n° de TVA est identifié par son SIREN (schéma
    FC, BR-E-02)
  - POLICES : PDF/A interdit les polices non incorporées. Liberation Sans 2.1.5 (SIL OFL 1.1,
    `resources/fonts/liberation/` avec sa licence, 1,6 Mo) remplace Helvetica/Arial dans le
    seul rendu PDF/A, à métriques identiques. Profil de couleur sRGB du JDK. **Aucune dépendance
    Maven ajoutée** : PDFBox vient déjà d'openhtmltopdf
  - MENTIONS (obligatoires pour les PME au 1er septembre 2027) : **SIREN et n° de TVA du client**
    professionnel (et sa raison sociale), **catégorie de l'opération** (biens, services, les
    deux ; `MIXED` par défaut, choix « Nature de l'opération » sur le formulaire de facture,
    reprise sur l'avoir), **option pour la TVA sur les débits** (case dans Paramètres > Mentions
    légales, imprimée sur la facture et portée dans le XML, `DueDateTypeCode` 5). L'adresse de
    livraison, quatrième mention, ne s'applique pas : le véhicule est rendu à l'atelier
  - MODÈLE : migration 066 — `clients.company_name`, `clients.siren`, `clients.vat_number`,
    `invoices.operation_category` (défaut `MIXED`), `garages.vat_on_debits` (défaut `false`)
  - FRONT : bloc repliable « Client professionnel (société) » sur la fiche client (SIREN à
    9 chiffres, n° de TVA, espaces retirés à l'envoi)
  - TESTS : `FacturXServiceTest` (6) et `FacturXInvoicePdfTest` (4, gabarit réel rendu). Fichiers
    validés avec Mustang CLI 2.16.2 (PDF/A-3 + règles EN 16931) : facture, avoir, franchise, TVA
    sur les débits, et de bout en bout sur PostgreSQL 16 (facture et avoir émis par l'API)
  - HORS PÉRIMÈTRE : la **transmission** via une plateforme agréée (obligatoire en émission pour
    les PME au 1er septembre 2027, payante) et l'e-reporting. La réception est le fait de la
    plateforme agréée de chaque garage. Le fichier Factur-X produit ici est ce qu'une plateforme
    attend

- **Carnet de santé du véhicule (v0.72.0 / frontend 1.72.0)** :
  - SUIVI : un point d'inspection relevé ORANGE (« À surveiller ») ou ROUGE (« Attention requise »)
    reste ouvert tant qu'une inspection suivante ne l'a pas revu VERT et que l'atelier ne l'a pas
    marqué traité. Les points sont rapprochés d'une inspection à l'autre par catégorie et libellé
    (casse et espaces ignorés) ; « depuis le » est la date de la première inspection d'affilée où
    le point était hors du vert. Un point traité qu'une inspection signale de nouveau rouvre avec
    une nouvelle date. Calcul à la lecture (`VehicleHealthService.openFindings`), rien de dénormalisé
  - KILOMÉTRAGE : historique reconstitué depuis l'entrée et la sortie des OR et les PV de
    réception, trié par date, doublons retirés, relevé **inférieur à un relevé précédent signalé**
    (erreur de saisie ou compteur changé). Kilométrage annuel estimé si les relevés couvrent au
    moins trois mois. L'OR n'ayant pas de date de clôture, la sortie est datée par sa dernière
    modification
  - API : `GET /garages/{g}/vehicles/{v}/health` et
    `PATCH /garages/{g}/vehicles/{v}/health/findings/{itemId}/resolve` (note facultative).
    Ouvert au mécanicien comme le reste de la fiche véhicule. Le point est chargé par atelier et
    par véhicule (`InspectionReportItemRepository.findForVehicle`) : 404 depuis un autre atelier.
    Journal d'audit `VEHICLE:HEALTH_FINDING_RESOLVED`
  - RELANCE : `VehicleHealthReminderScheduler` (10:45) écrit au client **60 jours après une
    inspection** si des points relevés restent ouverts, une seule fois par inspection (clé
    `HEALTH_<rapport>`), et seulement si le client n'est pas revenu (aucun OR plus récent sur le
    véhicule, aucun RDV à venir) ni désinscrit (`canEmailClient`, lien de désinscription). Seules
    les inspections de 60 à 120 jours sont regardées : activer la fonction ne relance pas tout
    l'historique. Interrupteur « Relance des points d'inspection à suivre » dans Paramètres >
    Automatisations > Entretien périodique, **désactivé par défaut** : le gérant
    l'active lui-même
  - MIGRATION 065 : `inspection_report_items.resolved_at` / `resolution_note`,
    `automation_settings.health_reminder_enabled`
  - FRONT : section « Carnet de santé » sur la fiche véhicule (`vehicle-health.component`), au-dessus
    des PV de réception : points à suivre (rouges d'abord) avec lien vers l'OR et bouton « Traité »,
    puis les cinq derniers relevés de kilométrage (« Afficher les N relevés »)
  - NON FAIT : pas d'affichage dans le portail client, pas de rapprochement automatique entre un
    point et une ligne d'OR qui l'aurait traité (le garage clique « Traité »)
  - TESTS : `VehicleHealthServiceTest` (6), `VehicleHealthIsolationTest` (3, H2),
    `VehicleHealthReminderSchedulerTest` (4), `vehicle-health.component.spec.ts` (2). Vérifié sur
    PostgreSQL 16 : 200 pour l'atelier et le mécanicien, 403/404 depuis un autre atelier, point
    traité retiré du carnet

- **Double authentification des administrateurs plateforme (v0.71.0 / frontend 1.71.0)** :
  - PÉRIMÈTRE : **comptes ADMIN seulement**, choix produit. Gérants, mécaniciens et clients se
    connectent toujours avec le seul mot de passe. Le rôle ADMIN voit tous les ateliers, peut
    supprimer un garage et remettre la base à zéro : son mot de passe ne suffit plus
  - CONNEXION : pour un admin, `POST /auth/login` ne renvoie ni jeton ni cookie, seulement
    `mfaRequired`, `mfaSetupRequired` et un `mfaToken` (JWT de type `mfa`, 5 min). À la première
    connexion, `POST /auth/mfa/setup` génère le secret et le QR code (zxing, déjà présent) ;
    `POST /auth/mfa/verify` vérifie le code à 6 chiffres et ouvre la session comme le login.
    Le `mfaToken` est refusé par le filtre JWT et par `/auth/refresh`, et blacklisté après usage
  - TOTP : RFC 6238 écrit à la main (`util/Totp`, HMAC-SHA1, 30 s, ±1 pas de tolérance), **aucune
    dépendance ajoutée**. Secret chiffré au repos (`EncryptedStringConverter`), dernier pas accepté
    mémorisé : un code ne sert qu'une fois. Migration 064 : `users.totp_secret`,
    `users.totp_enabled`, `users.totp_last_step`
  - VERROU : les codes faux comptent dans le même compteur que les mots de passe faux (5 → 15 min).
    Un mot de passe correct ne remet plus ce compteur à zéro tant que le code n'est pas validé,
    sinon un attaquant connaissant le mot de passe pourrait enchaîner les essais de code.
    `/auth/mfa/verify` rejoint le quota « sensible » du limiteur (5/min par IP)
  - LIEN MAGIQUE : une fiche client reliée au compte d'un admin (même e-mail) n'ouvre plus de
    session ADMIN par lien magique (403) — c'était un contournement du mot de passe
  - AUDIT : `AUTH:MFA_CHALLENGE`, `AUTH:MFA_ENROLLED`, `AUTH:MFA_FAILED`, et la connexion réussie
    précise « double authentification »
  - FRONT : la page de connexion enchaîne une seconde étape (QR code et clé à saisir à la première
    fois, puis champ code `autocomplete="one-time-code"`), bouton « Revenir à l'identifiant »
  - CONFIG : `ADMIN_MFA_ENABLED` (`true` par défaut, partout), `ADMIN_MFA_ISSUER`
  - PERTE DU TÉLÉPHONE : pas de codes de secours. Réinitialisation par SQL, l'admin réassocie une
    application à sa connexion suivante :
    `UPDATE users SET totp_secret = NULL, totp_enabled = false, totp_last_step = NULL WHERE email = '…';`
  - LIMITE CONNUE : avant sa première association, quiconque connaît le mot de passe d'un admin
    peut associer sa propre application. Associer les deux comptes admin dès le déploiement
  - TESTS : `TotpTest` (5, vecteurs de la RFC 6238), `AdminMfaServiceTest` (7), `AdminLoginMfaTest`
    (3 — admin sans session après le mot de passe, gérant inchangé, jeton `mfa` ni accès ni
    refresh), `login.component.spec.ts` (3). Vérifié sur PostgreSQL 16 : gérant connecté en une
    étape, admin 0 cookie puis 200 après le code, code faux 401, rejeu 401, réassociation 409

- **Journal d'audit conservé 6 ans et consultable par le gérant (v0.70.0 / frontend 1.70.0)** :
  - RÉTENTION : `purgeOldLogs` effaçait `audit_logs` au-delà de **90 jours**, bien avant la durée
    de conservation des pièces qu'il trace. Désormais les actions métier (devis, factures,
    règlements, OR, clients, véhicules, RGPD) sont gardées **6 ans** (`app.audit.retention-years`,
    `AUDIT_RETENTION_YEARS`, délai de reprise fiscale) et les traces de connexion `AUTH:*`, qui
    portent surtout des adresses IP, **1 an** (`app.audit.login-retention-days`,
    `AUDIT_LOGIN_RETENTION_DAYS`, recommandation CNIL)
  - MODÈLE : colonne `audit_logs.garage_id` + index `(garage_id, created_at)` (migration 063).
    `AuditLogService.logCurrentUser(garageId, …)` / `log(garageId, …)` rattachent l'entrée à
    l'atelier ; tous les appels métier (devis, factures, OR, clients, véhicules, portail client,
    RGPD) passent l'atelier. La migration reprend l'atelier des entrées existantes depuis le
    suffixe `garage=<uuid>` de leur détail (ateliers encore existants seulement)
  - GÉRANT : `GET /garages/{garageId}/activity` (`OWNER_OF_GARAGE`, paginé, filtre `category`
    parmi QUOTE, INVOICE, CREDIT_NOTE, REPAIR_ORDER, CLIENT, VEHICLE, GDPR) et onglet
    Paramètres > Conformité > « Journal d'activité » (`activity-log.component`). L'adresse IP
    n'est pas exposée au gérant, et le suffixe technique `— garage=…` est retiré du détail.
    Mécanicien et autre atelier : 403
  - TESTS : `AuditLogRetentionTest` (3, H2) — règlement de 5 ans conservé, de 7 ans purgé,
    connexion de plus d'un an purgée, journal cloisonné par atelier. `OwnerOnlyEndpointGuardTest`
    étendu à la nouvelle route. `GdprAnonymizationAuditTest` aligné sur les nouvelles signatures.
    Vérifié sur PostgreSQL 16 : migration et reprise sur la base existante, 200 pour le gérant,
    403 pour le mécanicien et pour le gérant d'un autre atelier
  - LIMITE : l'effacement RGPD d'un compte vide toujours ses propres entrées (`deleteByUserId`),
    y compris l'acceptation d'un devis depuis le portail. Inchangé, c'est le choix fait en v0.63

- **Lot 4 de l'audit pré-production : finitions visuelles et accessibilité (v0.69.0 / frontend 1.69.0)** :
  - AGENDA : deux RDV au même créneau se chevauchaient (vue Jour et vue Semaine). Ils sont posés
    côte à côte en colonnes (`appointment-lanes.ts`, `computeLanes`) : chaque groupe de RDV qui se
    recouvrent partage la largeur, un RDV isolé garde toute la colonne. Les blocs sont focalisables
    au clavier (Tab, Entrée / Espace ouvre le détail)
  - LIBELLÉS : `StatusLabelPipe` couvre désormais `ISSUED`, `INVOICED`, `APPROVED`, `REJECTED` et
    les rôles (`GARAGE_OWNER` → « Gérant »). Le rôle sous le nom dans la sidebar et le statut des
    demandes d'atelier côté admin s'affichaient en anglais brut. La fiche client réutilise le pipe
    (sa table locale ignorait `ISSUED`, `WAITING_PARTS`, `INVOICED`…). Liste des OR : `DRAFT` sans
    libellé. Accents rétablis dans le portail client (« Attente pieces », « Termine », « Payee »…),
    l'admin, l'inscription, les mécaniciens et plusieurs messages d'erreur
  - CONTRASTE : `--ink-3` passe de `#847569` (3,9:1 sur le fond de page, sous le seuil AA) à
    `#6A5C50` (≥ 5:1 partout), `--ink-4` de `#B8A99B` (2:1, illisible) à `#776A5E` (≥ 4,5:1 sur
    canvas et paper). Le blanc sur l'orange de marque `#E8531A` reste à 3,7:1 : suffisant pour les
    gros boutons en gras, pas pour du texte courant — non modifié, c'est la couleur de la charte
  - CLAVIER : les cartes et lignes de liste cliquables (RDV, devis, factures, OR, clients,
    véhicules, notifications, portail) portent `tabindex="0"` et répondent à Entrée / Espace, avec
    un contour de focus visible (règle globale dans `styles.scss`)
  - MOBILE : un seul bouton « Créer » par écran. Le « + » central de la barre du bas devient
    contextuel (`AppComponent.mobileCreateAction`) : nouveau devis sur Devis, nouvelle facture,
    nouvel OR, nouveau client, nouveau véhicule, sinon nouveau RDV. Les boutons flottants propres
    aux listes (`.list-fab`) sont supprimés et le bouton « Nouveau … » de l'en-tête est masqué sous
    768 px. Sans le module Agenda, le « + » n'apparaît que sur les listes où il a un sens
  - CHARTE : bandeau cookies (violet `#667eea`) et tuiles du tableau de bord admin (dégradés
    violet / rose / cyan) passés aux jetons de la charte. Pages d'inscription : halos indigo
    remplacés par l'orange. Un seul logo : `assets/images/logo.png` (classe globale `.app-logo`)
    remplace les marques dessinées en SVG (clé, cube, pastille vide) de l'oubli et la
    réinitialisation du mot de passe, l'inscription, la première connexion, le portail client et
    l'assistant de démarrage
  - DÉMO : les ateliers de démonstration n'ouvrent plus l'assistant de démarrage à chaque
    connexion. Le seeder les crée `onboardingCompleted = true` ; migration 062 pour les bases déjà
    peuplées, scopée aux trois slugs de démonstration
  - TESTS : `appointment-lanes.spec.ts` (4) et `status-label.pipe.spec.ts` (3). 13 → 20 tests front

- **Lot 3 de l'audit pré-production : fiabiliser l'exploitation (v0.68.0 / frontend 1.68.0)** :
  - SEC : **le logo d'atelier permettait de lire n'importe quel fichier du serveur et d'appeler
    n'importe quelle adresse.** `garage.logoUrl` est un texte libre saisi par le propriétaire, que
    `PdfGeneratorService` relisait pour les PDF : `/api/uploads/../../…` sortait du dossier
    d'envoi, et une URL `http(s)://` était téléchargée sans contrôle (adresses internes comprises).
    `UploadedImageReader` n'accepte plus qu'un nom de fichier simple (UUID + extension) sous la
    base locale ou l'URL publique S3, lu dans le dossier d'envoi ou sur S3 (sans redirection,
    5 Mo max), et vérifie que c'est une image par sa signature
  - SEC : **un fichier envoyé pouvait devenir une page web.** Le contenu était bien contrôlé
    (signature d'image), mais l'extension stockée venait du nom envoyé : un PNG valide nommé
    `page.html` était servi en `text/html` sur le domaine de l'API, où la CSP autorise les scripts
    inline. L'extension et le type viennent désormais du format détecté (`util/ImageFormat`), et
    `/uploads/**` ne sert plus que `.jpg/.jpeg/.png/.gif/.webp` (fichiers anciens compris)
  - SEC : en-têtes de sécurité sur le front (`vercel.json` à la racine et dans `front/`, et
    `nginx.conf`) : HSTS, nosniff, `X-Frame-Options: DENY`, Referrer-Policy, Permissions-Policy et
    une CSP **structurelle** (`object-src 'none'; base-uri 'self'; frame-ancestors 'none';
    form-action 'self'`). Les balises `<meta http-equiv>` de `index.html` (ignorées par les
    navigateurs pour ces en-têtes) sont retirées. Une CSP restreignant `script-src` reste à
    faire : elle doit être éprouvée sur un déploiement de prévisualisation (Vercel Analytics,
    Sentry, CSS critique inline d'Angular)
  - SEC : **verrouillage temporaire du compte** après 5 mots de passe faux consécutifs, pendant
    15 minutes (`LoginAttemptService`, migration 061 : `users.failed_login_attempts`,
    `users.locked_until`). Le limiteur de débit compte par IP : changer d'adresse donnait des essais
    illimités sur un compte. Pendant le verrou, le mot de passe n'est même pas vérifié ; réponse
    429 avec `Retry-After`, message affiché sur la page de connexion. Les sessions ouvertes ne sont
    pas touchées. Réglable par `app.security.login.max-attempts` / `lock-minutes`
  - API : une route ou un fichier inconnu répond **404** (et non 500) ; méthode non autorisée 405,
    paramètre manquant ou illisible 400, fichier trop gros 413
  - RGPD : e-mails et téléphones **masqués dans les journaux** (`util/LogMask` :
    `m***@email.fr`, `***78`) — les journaux partent chez BetterStack et survivent à
    l'effacement RGPD. Le jeton de session de réservation n'est plus journalisé. Le corps des
    e-mails non envoyés (liens magiques) n'est écrit que hors prod (`app.mail.log-content`)
  - OPS : **sauvegardes refaites** (`.github/workflows/backup-db.yml`). L'ancienne version faisait
    `pg_dump | gzip` sans `pipefail` : un pg_dump en échec produisait une archive vide envoyée comme
    réussie, puis le nettoyage effaçait les sauvegardes de plus de 30 jours. Désormais : client
    PostgreSQL 17 (PGDG), format custom, contrôle des tables dans l'archive, chiffrement gpg
    AES-256 (`BACKUP_PASSPHRASE`), relecture de la taille sur B2, nettoyage seulement après
    succès, fichiers envoyés sauvegardés si stockage S3 (avertissement sinon), **test de
    restauration mensuel** dans un PostgreSQL vierge, et issue « Sauvegarde en échec » ouverte à
    chaque échec. Cron décalé à 02:17 UTC
  - TESTS : `UploadedImageReaderTest` (5), `StaticResourceConfigTest` (2),
    `FileUploadControllerTest` (2), `LoginLockoutTest` (4), `AuthServiceLockoutTest` (2),
    `LogMaskTest` (2)
  - À FAIRE (côté exploitation) : créer le secret `BACKUP_PASSPHRASE` (et `S3_*` si stockage S3) ;
    configurer une sonde de disponibilité à la minute chez BetterStack sur `/api/actuator/health`
  - RESTE DU LOT 3, PR suivante : jeton de session hors de `localStorage` (cookie httpOnly seul)
    et double authentification pour les admins et propriétaires d'atelier

- **Lot 2 de l'audit pré-production : une fiche client par atelier (v0.67.0 / frontend 1.67.0)** :
  - BLOQUANT : **la fiche client était partagée entre ateliers.** Un client connu de deux ateliers
    n'avait qu'une ligne `clients`, rattachée aux deux par `client_garages` : le garage B lisait les
    notes internes, l'adresse et le téléphone saisis par A, et changer l'e-mail chez B le changeait
    chez A. Il suffisait que B saisisse l'e-mail du client pour que la fiche de A lui soit rattachée
  - MODÈLE : une fiche appartient à **un seul atelier** — contrainte `uq_client_garages_client`
    (migration 060). La table `client_garages` est conservée pour ne pas réécrire les requêtes, mais
    ne contient plus qu'une ligne par fiche. La même personne chez deux ateliers a deux fiches,
    reliées au **même compte portail** : `Client.user` passe de `@OneToOne` à `@ManyToOne`
  - MIGRATION 060 : chaque fiche partagée est scindée. La ligne d'origine reste à l'atelier qui a
    travaillé le premier avec le client (premier véhicule, RDV, devis, OR ou facture) ; les autres
    reçoivent une copie, et leurs véhicules, RDV, devis, OR, factures, PV de réception, notes
    internes, liens magiques et archivage y sont rebasculés. `clients.notes` reste sur la ligne
    d'origine (on ne sait pas quel atelier l'a écrite), l'historique de consentement est dupliqué,
    `unsubscribe_token` n'est pas copié. Vérifiée sur une copie de la base de démonstration
  - BACK : `ClientService.createClient` ne rattache plus une fiche d'un autre atelier — elle crée la
    fiche de cet atelier avec ce que l'atelier a saisi, reliée au compte portail existant. Un e-mail
    déjà connu **dans le même atelier** (fiche archivée comprise) renvoie la fiche existante.
    `associateGarageToClient` et `findByEmail` (recherche globale) sont supprimés
  - BACK : la réservation publique passe par `createClient` et ne rattache plus la fiche d'un autre
    atelier. `POST /public/check` est **supprimé** : route publique, inutilisée par le front, qui
    renvoyait l'identifiant de la fiche de n'importe quel e-mail, téléphone ou plaque
  - PORTAIL : `ClientPortalController` réunit les fiches de la personne (`PortalClient`) : listes,
    tableau de bord et contrôles d'appartenance portent sur toutes ses fiches. Les coordonnées,
    préférences et consentements modifiés par la personne s'appliquent à chacune. Réserver chez un
    nouvel atelier crée sa fiche dans cet atelier (coordonnées et consentements repris, jamais les
    notes) et y déclare le véhicule choisi. Demande de devis : le véhicule doit appartenir à la fiche
    de l'atelier visé — il était accepté jusqu'ici sans contrôle
  - RGPD : effacer la fiche d'un atelier (purge de rétention, admin) ne désactive plus le compte
    portail si la personne garde une fiche active ailleurs. L'auto-suppression depuis le portail ou
    `/gdpr/account` efface toutes ses fiches ; l'export les contient toutes
  - SEED : Claire Monfort a désormais deux fiches (Martin, Dupont) et un compte portail
    `fleet@monfort-logistique.fr`, ajouté à la liste de la RAZ
  - TESTS : `ClientRecordSeparationTest` (4, base H2) — même e-mail chez un second atelier = fiche
    distincte sur le même compte, modifications cloisonnées, fiche de l'autre atelier introuvable,
    e-mail déjà connu dans l'atelier = fiche existante. `GdprAnonymizationAuditTest` étendu (3 → 4).
    Vérifié de bout en bout sur PostgreSQL 16 : migration sur la base du lot 1, puis API réelle
  - CONNU, NON CORRIGÉ : `unsubscribe_token` n'est jamais généré (aucun appel à
    `setUnsubscribeToken` hors anonymisation) : le lien de désinscription des e-mails de relance est
    donc vide. Antérieur à ce lot

- **Lot 1 de l'audit pré-production : failles d'autorisation fermées (v0.66.0 / frontend 1.66.0)** :
  - BLOQUANT : **les comptes désactivés se connectaient toujours.** `UserPrincipal.isEnabled()`
    renvoyait `true` en dur : désactiver un mécanicien parti ou un compte depuis l'admin n'avait
    aucun effet (connexion 200). Le principal reflète désormais `users.enabled`, le filtre JWT
    ignore le jeton d'un compte désactivé et `/auth/refresh` refuse de le prolonger
  - SEC : **un changement de mot de passe ferme les sessions ouvertes.** Colonne
    `users.credentials_changed_at` (migration 059), datée par `User.setPassword` sur un compte
    existant (la création ne révoque rien). Tout jeton dont le `iat` précède cette date est refusé,
    à la seconde près (le `iat` d'un JWT est tronqué à la seconde)
  - SEC : les échecs d'authentification (`AuthenticationException`) répondent **401** avec un
    message unique, au lieu de tomber dans le gestionnaire générique en 500. Le message ne distingue
    pas un compte désactivé, pour ne pas révéler qu'il existe
  - BLOQUANT : **n'importe quel utilisateur d'atelier pouvait désactiver ou supprimer n'importe quel
    compte de la plateforme** — son patron, le propriétaire d'un autre atelier, un ADMIN — via
    `MechanicController`, qui chargeait par `findById`. Chargement par
    `findByIdAndGarageIdAndRole(id, garageId, MECHANIC)`, et création / désactivation / suppression
    réservées au propriétaire
  - BLOQUANT : **un atelier pouvait supprimer les horaires d'un concurrent.** Les identifiants
    d'horaires sont publiés par `GET /public/garages/{slug}` ; `AvailabilityService` et
    `ClosureDayService` chargeaient par `findById`. Tout passe par `findByIdAndGarageId`. Même
    correctif pour la prestation d'une réservation (`getServiceById(serviceId, garageId)`, et un
    créneau réservé chez A ne peut plus être confirmé sur la page de B) et pour les articles de
    catalogue lus par `InspectionReportService`
  - SEC : **le mécanicien avait les droits du patron.** `GarageAccessValidator.hasAccess` ne
    regarde que l'atelier. Nouvelle expression `GarageAccessValidator.OWNER_OF_GARAGE`
    (`hasAnyRole('GARAGE_OWNER','ADMIN')` + `hasAccess`) sur : tout `InvoiceController` (lecture
    comprise), factures d'un client, récap caisse, horaires et fermetures, automatisations,
    templates d'OR, gestion des mécaniciens, fiche atelier, prestations, modèle d'inspection, fin
    d'onboarding. La recherche globale n'inclut plus les factures pour un mécanicien
  - FRONT : pour le mécanicien, l'entrée « Factures », la tuile « Factures impayées », l'onglet
    Factures de la fiche client, le récap caisse, « Générer la facture » sur l'OR et « Convertir »
    sur le devis sont masqués ; `/invoices` et `/settings` passent derrière `garageOwnerGuard`.
    `AuthService.isGarageOwner()` centralise le test
  - TESTS : `CrossGarageWriteIsolationTest` (5, base H2) — horaires, fermetures, prestation et
    mécanicien d'un autre atelier hors d'atteinte, l'atelier propriétaire y accède bien.
    `OwnerOnlyEndpointGuardTest` (21) — chaque route réservée au propriétaire porte le contrôle de
    rôle, et toute route de `InvoiceController`. `AccountRevocationTest` (7). 323 → 356 tests
    backend. Vérifié de bout en bout sur PostgreSQL 16 avec les comptes du seed : les attaques de
    l'audit répondent 403/404/401, le travail normal du mécanicien (OR, RDV) reste en 200
  - CONNU, NON CORRIGÉ : `GET /dashboard` renvoie encore `overdueAmount` au mécanicien (tuile
    masquée côté front) et l'historique du véhicule liste les factures. La fiche client partagée
    entre ateliers est traitée au lot 2

- **Installation de Trivy fiabilisée dans la CI nocturne (v0.65.0 / frontend 1.65.0)** :
  - CI : le run #55 a échoué à « Installation de Trivy » (curl, code 6 : hôte non résolu) sans
    aucune CVE en cause, entraînant le « Bilan nocturne » au rouge. L'étape faisait
    `curl install.sh | sh` depuis la branche `main` de Trivy : dernière version au fil de l'eau,
    aucun réessai, script non vérifié
  - CI : version figée (`TRIVY_VERSION`) et archive vérifiée par **empreinte SHA-256**
    (`TRIVY_SHA256`), téléchargée avec `curl --retry 5 --retry-all-errors` (qui rejoue aussi les
    échecs DNS), binaire mis en cache par `actions/cache`. Monter de version = changer les deux
    variables, l'empreinte se lit dans `trivy_<version>_checksums.txt` de la release
  - CI : bases de vulnérabilités (générale + index Java) téléchargées dans une étape dédiée, trois
    essais chacune, depuis `mirror.gcr.io` puis GHCR en repli ; les scans passent ensuite en
    `--skip-db-update --skip-java-db-update`. Bases volontairement **non mises en cache** :
    ~3 Go, elles évinceraient les caches Maven et npm du quota de 10 Go

- **Pop-up d'aide à l'installation PWA sur mobile (v0.64.0 / frontend 1.64.0)** :
  - UX : `<app-pwa-install-banner>` devient une pop-up modale (fond assombri, feuille en bas
    d'écran) qui explique pas à pas comment ajouter l'app à l'écran d'accueil pour l'utiliser en
    plein écran. Affichée **uniquement sur mobile** hors mode installé, 2,5 s après l'arrivée sur
    la page, et masquée 7 jours après « Plus tard », un clic sur le fond ou Échap (clé
    `pwa_install_dismissed`, inchangée)
  - iOS (iPhone, et iPad qui se présente comme un Mac) : aucune API d'installation — deux étapes
    illustrées, bouton **Partager** (barre du navigateur ou menu « ··· ») puis « Sur l'écran
    d'accueil ». L'ancien bandeau affichait un chevron à la place de l'icône Partager
  - Android : bouton « Installer l'application » qui ouvre l'invite native quand le navigateur a
    émis `beforeinstallprompt` ; sinon (Firefox, Samsung Internet…) deux étapes via le menu du
    navigateur. Fermeture automatique sur `appinstalled`
  - CHANGE : plus rien n'est affiché sur desktop — `beforeinstallprompt` y est laissé au
    navigateur, qui propose l'installation dans sa barre d'adresse
  - TESTS : `pwa-install-banner.component.spec.ts` (5) — détection iPhone, iPad « Mac » tactile,
    Android, Mac et PC de bureau ignorés

- **Journal d'audit élargi aux actions métier + capture d'IP réparée (v0.63.0 / frontend 1.63.0)** :
  - BLOQUANT (observabilité) : **toutes les entrées d'audit partaient sans adresse IP.**
    `AuditLogService.log` portait `@Async`, et `resolveIp()` lisait `RequestContextHolder` **sur le
    fil de tâche**, où les attributs de requête ne sont pas propagés — `getRequestAttributes()`
    renvoyait `null`, le `catch` le transformait en `null` silencieux. La colonne étant facultative,
    rien ne l'a jamais signalé. Le service est scindé : `AuditLogService` reste synchrone et capture
    l'IP et le principal côté appelant, `AuditLogWriter` (`@Async` + `REQUIRES_NEW`) ne fait plus que
    l'écriture — un rollback métier n'efface toujours pas la trace
  - AUDIT : le journal ne couvrait que la connexion, l'usurpation admin et la RAZ. Il couvre
    désormais **l'argent et les données personnelles** : devis (création, duplication, envoi,
    acceptation, refus, annulation, suppression), factures (brouillon avec son origine OR/devis,
    émission, annulation, **chaque règlement** avec montant, mode et date d'encaissement,
    transitions, avoir), OR (création, clôture, facturation, annulation, suppression), clients
    (création, rattachement à un second atelier, modification, archivage), véhicules (création,
    modification, archivage, suppression définitive), RGPD (export, consentements, anonymisation,
    désinscription e-mail). Vocabulaire centralisé dans `util/AuditAction`
  - AUDIT : **aucune donnée personnelle n'entre dans `audit_logs`** — la table n'est pas chiffrée au
    repos et survit à l'anonymisation du client. Une modification de fiche journalise les *noms des
    champs* touchés (« e-mail, téléphone »), jamais leur contenu ; un véhicule est identifié par
    marque/modèle, jamais par sa plaque ni son VIN, tous deux chiffrés au repos
  - RGPD : l'entrée `GDPR:CLIENT_ANONYMIZED` est écrite **après** le `deleteByUserId` qui vide le
    journal du compte effacé, sinon elle disparaîtrait avec lui. Quand c'est le client qui demande
    sa propre suppression, elle est posée **sans acteur nommé** — la nommer réinscrirait dans
    `audit_logs` l'identité qu'on vient d'en retirer. Un effacement déclenché par l'atelier, par un
    admin ou par la purge de rétention nomme son origine
  - COUVERTURE : l'acceptation d'un devis **depuis le portail client** passe par
    `ClientPortalController` et non par `QuoteService` ; l'entrée y est posée explicitement, sinon
    le chemin le plus emprunté par les clients serait resté muet
  - USURPATION : pendant une session « voir en tant que », l'acteur journalisé reste l'utilisateur
    observé — c'est avec ses droits que l'action passe — et le détail nomme l'admin réel
  - CONNU, NON CORRIGÉ : `purgeOldLogs` efface `audit_logs` au-delà de **90 jours**. Les entrées
    comptables nouvellement journalisées disparaissent donc au bout de trois mois, bien avant les
    durées de conservation applicables aux pièces qu'elles tracent. Seuil à revoir (variable de
    configuration à prévoir) avant de s'appuyer sur ce journal pour un litige
  - CONNU, NON CORRIGÉ : le journal reste **réservé à l'ADMIN plateforme** (`GET /admin/audit-logs`).
    `audit_logs` ne porte pas de `garage_id` : un propriétaire ne peut pas consulter l'activité de
    son propre atelier. Une colonne `garage_id` (migration) et un écran dans les Paramètres sont le
    prolongement naturel
  - TESTS : `AuditLogServiceTest` (8) — IP lue à l'appel et non à l'écriture (le cas de la
    régression), repli sur l'adresse de socket, acteur résolu depuis le `SecurityContext`, admin
    réel nommé en usurpation, entrée anonyme hors session, détail tronqué à la longueur de colonne,
    échec d'écriture absorbé. `GdprAnonymizationAuditTest` (3) — auto-suppression, effacement par un
    tiers, purge de rétention. 312 → 323 tests backend

- **CI nocturne réparée — elle ne tournait ni la nuit, ni jusqu'au bout (v0.62.0 / frontend 1.62.0)** :
  - CI, HORAIRE : le premier run planifié à `0 3 * * *` est parti à **07:55 UTC, près de 5 h en
    retard**. GitHub met les déclenchements planifiés dans une file partagée qui déborde au début
    de chaque heure, où se concentrent les crons en « minute 0 ». Passage à `37 1 * * *` : minute
    décalée, et heure assez tôt pour absorber un retard d'une heure ou deux sans déborder sur la
    matinée. Aucun horaire n'est garanti pour l'événement `schedule` — seule la probabilité change
  - BLOQUANT (CI) : **le benchmark se connectait avant la fin du seeding.**
    `attendre-api.sh` n'attendait que `/actuator/health`, or Spring Boot ouvre le connecteur
    Tomcat pendant le refresh du contexte, donc **avant** d'exécuter les `CommandLineRunner` —
    et `DataSeeder` en est un. La santé répondait 200 alors que `pierre.martin@…` n'était pas
    encore inséré : `Bad credentials`, puis un `KeyError: 'token'` côté script. Le script attend
    désormais aussi la trace de l'`ApplicationReadyEvent` (`StartupUrlsLogger`), publié une fois
    tous les runners terminés — le seul signal qui dise « seeding compris ». Mesuré sur le run
    fautif : 0,86 s de fenêtre entre les deux, la CI s'y est glissée
  - BLOQUANT (API) : **`GET /auth/me` répondait 500, jamais 401.** Même défaut que le
    `/auth/sse-token` de la v0.56 : la route tombe sous le motif public `/auth/**`, le filtre JWT
    est sauté, le `SecurityContext` reste vide et `@AuthenticationPrincipal UserDetails` arrive à
    `null` — NPE. Trois autres routes étaient dans le même cas : `/auth/client-profile`,
    `/auth/change-password`, `/auth/profile`. Le front ne les appelle pas (il passe par
    `/client-portal/profile`), d'où leur passage inaperçu jusqu'à ce que la chauffe du benchmark
    appelle `/auth/me`. Les quatre rejoignent `AUTHENTICATED_PATHS` et les `requestMatchers`
    authentifiés de `SecurityConfig`. À noter : `load-test.js` documentait déjà le comportement
    attendu (« 401 attendu sans token ») que l'API n'honorait pas
  - BLOQUANT (CI) : **le test de charge mesurait le limiteur de débit, pas l'application.**
    `RateLimitingFilter` compte par IP (5 connexions/min, 30 requêtes publiques/min) ; sous k6,
    les VU partagent l'adresse du runner. Relevé du premier essai complet : **2 063 réponses 429
    sur 2 324 requêtes**, 88 % de taux d'erreur, seuil `http_req_failed: rate<0.01` dépassé sans
    qu'aucune régression n'existe. Nouvel interrupteur `app.rate-limit.enabled`
    (`RATE_LIMIT_ENABLED`, **`true` partout par défaut**, y compris en développement), posé à
    `false` sur la seule instance éphémère du benchmark. Le démarrage le signale par un WARN :
    désactivé, il n'y a plus de protection contre le bourrage d'identifiants
  - CI : la chauffe de la JVM vérifie chaque appel sur son code HTTP et affiche le corps de la
    réponse en cas d'échec. C'est ce qui a fait apparaître le 500 de `/auth/me` : le
    `KeyError: 'token'` d'origine ne disait ni quelle requête avait échoué, ni pourquoi
  - VÉRIFIÉ de bout en bout sur une instance réelle (PostgreSQL 16 + jar + k6) : profil `ci`
    **100 % de checks (15 844), 0,00 % d'erreurs, tous les seuils au vert, k6 en code 0**, là où
    le même profil sortait à 18 % de checks avant correctifs
  - TESTS : `RateLimitingFilterTest` (4) — 6ᵉ connexion refusée en 429, quota levé une fois
    l'interrupteur à `false`, routes sans quota inchangées. `SseTokenEndpointAuthenticationTest`
    étendu (5 → 9) aux quatre routes `/auth/**` qui s'exécutent au nom de l'appelant.
    304 → 312 tests backend

- **CI nocturne + test de charge réparé (v0.61.0 / frontend 1.61.0)** :
  - CI : `.github/workflows/nocturne.yml` — exécution quotidienne à 03:00 UTC et déclenchement
    manuel. Six jobs, chacun avec son `timeout-minutes`, plus un job « bilan » qui donne le
    verdict unique du matin. Le workflow n'échoue que sur une vraie régression : ordre de tests,
    migration non idempotente, seuil de latence dépassé ou CVE bloquante
  - CI : **rejeu de la suite backend sous ordre d'exécution aléatoire** (`ClassOrderer$Random` /
    `MethodOrderer$Random`, 3 graines dérivées du numéro de run, donc rejouables en local). Les
    304 tests tournent toujours dans le même ordre en PR : un test qui ne passe que parce qu'un
    autre l'a précédé y reste invisible. Le job `robustesse` rejoue 10 fois les 8 classes qui
    portent le cloisonnement inter-ateliers, les transitions comptables et l'invariant de
    requêtes SQL (251 tests). Un garde-fou vérifie que ces classes existent toujours — Surefire
    ne signale l'absence d'une classe que si **aucune** de celles demandées n'existe, si bien
    qu'un simple renommage sortirait l'une d'elles de la couverture sans faire rougir le nocturne
  - CI : **migrations éprouvées sur base déjà peuplée.** La CI de PR démarre l'application une
    fois sur une base vierge ; elle ne dit donc rien du cas réel d'un déploiement. Le nocturne
    démarre deux fois sur le même PostgreSQL et vérifie qu'aucun changeset n'est rejoué
    (92 changesets, stables au second démarrage) — c'est là que se voient une migration non
    idempotente ou un checksum modifié après coup
  - CI : audit de dépendances — Trivy sur les 223 JAR réellement embarqués (résolus par Maven,
    transitives comprises, périmètre `runtime`) et `npm audit` sur le verrou du front.
    **Seuil bloquant à CRITICAL, pas HIGH** : les dépendances de production du front comptent
    déjà 11 vulnérabilités « high » dont la correction impose de passer d'Angular 17 à
    Angular 21. Bloquer sur « high » rendrait le nocturne rouge en permanence. Les « high » sont
    relevées et affichées dans le résumé ; le seuil se resserre par l'entrée
    `severite_bloquante` une fois la dette traitée
  - CI : suite Karma rejouée 5 fois — `notification.service.spec.ts` éprouve le repli exponentiel
    du flux SSE (1 s → 16 s), des tests à minuteries donc exposés au faux positif intermittent
  - BLOQUANT (outillage) : **`load-tests/load-test.js` ne pouvait pas passer.** Toutes ses URL
    authentifiées (`/dashboard`, `/clients`, `/quotes`, `/invoices`, `/repair-orders`,
    `/vehicles`, `/appointments`) omettaient le préfixe `/garages/{garageId}` que portent les
    `@RequestMapping` des contrôleurs, et le flux public visait `/public/garage/{slug}`
    (singulier) au lieu de `/public/garages/{slug}` — cette dernière renvoyant un **500**, pas
    même un 404. Avec un seuil `http_req_failed: rate<0.01`, le test échouait à tous les coups
    sans désigner la moindre régression. `login()` récupère désormais le `garageId` de
    l'`AuthResponse` et préfixe les routes ; le flux public lit un `serviceId` sur la vitrine
    pour appeler `/slots`, dont c'est un paramètre requis. Vérifié de bout en bout sur une
    instance réelle : les 7 routes métier, les 2 PDF et les 2 routes publiques répondent 200
  - LOAD : profil d'exécution sélectionnable (`--env K6_PROFILE=ci|full`). `full` conserve à
    l'identique les cinq scénarios et les seuils de production (~20 min) ; `ci` (~5 min) tient
    sur un runner GitHub à 2 cœurs qui héberge à la fois PostgreSQL, l'application et k6 —
    y monter à 100 ou 200 VU mesurerait la saturation du runner, pas le code. Le **taux d'erreur
    reste au même seuil** dans les deux profils : une 4xx/5xx est un défaut, pas un effet du
    matériel. Seules les latences sont desserrées
  - LOAD : identifiants par défaut alignés sur le `DataSeeder`
    (`pierre.martin@monpetitatelier.fr` / `garage-martin-fils`) — les précédents
    (`owner@test.com`, `mon-garage-test`) ne correspondaient à aucune donnée du dépôt
  - CI : `.github/scripts/attendre-api.sh` — attente de l'API mutualisée par les trois jobs qui
    démarrent l'application, avec sortie immédiate et journal affiché si le processus meurt avant
    d'être disponible, plutôt que d'attendre l'expiration du délai

- **Ménage documentaire + fin de la publication de la doc interne (v0.60.0 / frontend 1.60.0)** :
  - EXPOSITION : `front/angular.json` copiait `docs/**/*` dans le build sous `/docs`. **L'intégralité
    du dossier était donc servie publiquement en production** — dont l'audit produit, les
    spécifications techniques, le plan de tests et la roadmap. L'asset est restreint aux seuls
    fichiers réellement liés depuis l'app : `docs/*.html`, `docs/captures/*.png` et `docs/shared/`.
    Les documents internes restent dans le dépôt sans être déployés
  - SUPPR (racine) : `BUGFIXES.md`, `CORRECTIONS_SUMMARY.md`, `BACKEND_FEATURES.md`,
    `FRONTEND_MODERNIZATION_PLAN.md` — journaux de correctifs et plan de refonte de mai 2026,
    absorbés par la section « Dernières évolutions » de ce fichier et par l'historique git. La
    palette du plan de modernisation (`#FF6B35`) contredisait de surcroît le design system
    effectif (`#E8531A`, cf. `CLAUDE_DESIGN.md`)
  - SUPPR (racine) : `EMAIL_CONFIGURATION.md` — documentait `MAIL_HOST` / `MAIL_PORT` /
    `MAIL_USERNAME` / `MAIL_PASSWORD`, variables qui **n'existent plus nulle part** : l'envoi passe
    par l'API HTTP Resend (`MAIL_PROVIDER`, `RESEND_API_KEY`). Doc activement trompeuse, remplacée
    par le tableau « Variables d'environnement » du README
  - SUPPR (racine) : `GDPR_COMPLIANCE.md` — daté du 13 février 2026, décrivait le modèle à deux
    consentements de la migration 008 (remplacé par les 5 consentements granulaires de la 038) et
    affirmait que la suppression de compte se confirme en tapant « SUPPRIMER », alors qu'elle exige
    le mot de passe (BCrypt) depuis la v0.24. Couvert par le README § Conformité légale et RGPD
  - SUPPR (racine) : `CDC AUTO.txt` — cahier des charges d'origine, sans valeur opérationnelle
  - SUPPR (docs) : `04-ROADMAP.md` (annonçait la v1.0 pour le Q1 2026 et des objectifs de CA
    jusqu'en 2028 — sans rapport avec l'avancement réel, que ce fichier suit),
    `07-PLAN-TESTS-MANUELS-ET-AXES-PRO.md` (recouvert par `08-AUDIT-PRODUIT-UX-METIER.md`, dérivé
    du code, et par le filet de tests automatisés des v0.57-0.58),
    `07-SIMPLIFICATION-WORKFLOW.md` (proposition livrée en v0.30 : action principale mise en avant,
    actions secondaires dans le menu « … »). Les deux `07-` portaient au passage le même numéro
  - POIDS : `docs/` passe de 52 Mo à 17 Mo. `CAPTURES PRODUIT - Copie/` était **strictement
    identique** à `CAPTURES PRODUIT/` (18 Mo, vérifié par `diff -rq`) ; `CAPTURES PRODUIT/OLD/`
    (9,4 Mo, 70 fichiers) n'était référencé nulle part ; `BROCHURE-COMMERCIALE.pdf` (8,5 Mo) est
    régénérable depuis son `.md`. Les deux jeux de captures restants ont chacun leur usage :
    `docs/captures/` sert les trois guides HTML, `docs/CAPTURES PRODUIT/` sert la brochure
  - DOC : § Documentation du README scindé en « Publié avec l'application » et « Interne au
    dépôt », avec l'avertissement que le premier groupe est accessible publiquement
  - CONNU, NON CORRIGÉ : `guide.html`, `onboarding.html` et `presentation.html` pointent vers un
    `docs/index.html` (« Sommaire des carnets ») qui n'existe pas — trois liens en 404

- **Logs applicatifs réparés + mémo de débogage (v0.59.0 / frontend 1.59.0)** :
  - BLOQUANT (observabilité) : **aucun log applicatif n'était jamais émis.**
    `logback-spring.xml` imbriquait des `<springProfile>` **à l'intérieur** des `<logger>` et du
    `<root>`, ce que Spring Boot interdit explicitement (« `<springProfile>` elements cannot be
    nested within an `<appender>`, `<logger>` or `<root>` element »). Ces éléments étaient rejetés
    à la configuration : ni le `Started MonPetitAtelierApplication`, ni les logs du `DataSeeder`,
    ni les `[UNHANDLED_ERROR]` du `GlobalExceptionHandler` n'apparaissaient — le `correlationId`
    renvoyé au client sur une 500 ne correspondait donc à **aucune ligne de journal**, et
    `docker compose logs backend` ne montrait que la sortie brute de Liquibase. En production, les
    appenders BetterStack étaient cassés pour la même raison. Corrigé par duplication : un bloc
    `<springProfile>` complet par profil, au niveau racine. Vérifié sur base vierge — le démarrage,
    le seeding, le `correlationId` et le SQL Hibernate à chaud remontent tous
  - DOC : `docs/09-GUIDE-DEBUG.md` — mémo de débogage en deux voies. Docker (surcouche
    `docker-compose.debug.yml`, JDWP sur 5005, attachement IntelliJ / VS Code, `suspend=y` pour
    déboguer le démarrage) et IDE local (configurations IntelliJ et VS Code pour le back, `ng serve`
    et débogueur Chrome pour le front). Plus les réflexes transverses : lecture d'une 500 par
    `correlationId`, bascule des niveaux de log à chaud via `/actuator/loggers` (jeton ADMIN),
    aide-mémoire des ports, et les pièges maison (colonnes chiffrées illisibles en SQL, verrou
    ShedLock resté posé, checksum Liquibase, 403 de module)
  - DOCKER : `docker-compose.debug.yml` — surcouche à combiner avec `docker-compose.yml`. L'agent
    JDWP passe par `JAVA_TOOL_OPTIONS`, lu automatiquement par la JVM : l'`ENTRYPOINT` du
    Dockerfile n'a pas à être touché. Adresse `0.0.0.0:5005` et non `*:5005`, qui exige une pile
    IPv6 disponible

- **Performance des listes (v0.58.0 / frontend 1.58.0)** :
  - PERF : **N+1 sur les listes de devis et de factures.** `findByGarageId` ne préchargeait rien :
    chaque ligne rendue réveillait ensuite ses associations paresseuses une par une — client,
    véhicule, lignes du document. Mesuré sur 10 documents : **31 requêtes pour les devis, 21 pour
    les factures ; 1 après correctif** (liste complète), et 3 pour une page (requête principale,
    comptage de pagination, lot de lignes). Le coût est invisible sur les trois documents d'une
    démonstration et devient la lenteur principale des écrans Devis et Factures d'un atelier en
    activité
  - PERF : `@EntityGraph` sur les variantes `List` (recherche transverse, export FEC) avec la
    collection `lines`. Sur les variantes `Page`, seules les associations `@ManyToOne` entrent dans
    le graphe : y ajouter une collection forcerait Hibernate à tout charger puis à paginer **en
    mémoire**. Les lignes passent donc par `@BatchSize(50)` sur `Quote.lines` et `Invoice.lines` —
    une requête par page au lieu d'une par document
  - PERF : `GET /garages/{garageId}/vehicles` est paginé (`page` / `size`, `Page<VehicleResponse>`),
    comme les listes clients, devis, factures et OR. Le parc entier partait jusqu'ici dans une
    seule réponse. Le client de chaque véhicule est préchargé (12 → 3 requêtes pour 10 véhicules)
  - FRONT : liste des véhicules alignée sur la liste des clients — paginateur, compteur total
    renvoyé par le serveur, **recherche envoyée au serveur** (nouveau paramètre `q` sur
    `/vehicles/search`, élargi au VIN, à la marque, au modèle et au nom du client) pour qu'elle
    continue de porter sur tout le parc et non sur la page affichée
  - FRONT, LIMITE ASSUMÉE : les puces de filtre (CT dépassé / Entretien proche / Cette année) et le
    tri s'appliquent désormais à la **page chargée**, comme sur la liste des clients. Leurs badges
    de comptage sont retirés : un décompte limité à la page serait faux. Un filtrage et un tri
    entièrement serveur butent sur le chiffrement au repos — le tri par défaut est
    l'immatriculation, qui ne peut pas s'exprimer en SQL sans colonne dérivée, donc sans migration
  - TESTS : `ListQueryFanOutTest` (5) compte les requêtes SQL via les statistiques Hibernate et
    fixe un seuil **indépendant du nombre de documents** : c'est l'invariant qui compte, pas la
    valeur. `vehicle.service.spec.ts` (3) couvre la page demandée et la recherche serveur

- **Filet de tests sur l'argent et le cloisonnement (v0.57.0 / frontend 1.57.0)** :
  - CONSTAT : 9 fichiers de test pour 285 classes. Les tests ajoutés visent les parcours où une
    régression coûte de l'argent ou expose les données d'un autre atelier, pas un pourcentage.
    50 → 299 tests backend
  - SEC : **Trou de cloisonnement trouvé par le test, puis corrigé.**
    `POST /garages/{garageId}/automation-settings/test-email` portait un `@PreAuthorize` de
    **méthode** (`hasRole('GARAGE_OWNER')`) qui **remplace** celui de la classe : la route n'était
    plus scopée par `garageAccessValidator`, et tout propriétaire d'atelier pouvait la déclencher
    sur n'importe quel `garageId` — un relais d'envoi d'e-mails vers une adresse arbitraire.
    Le garde-fou est rappelé dans l'expression, comme le fait déjà `GarageController`
  - TESTS : `GarageScopedEndpointGuardTest` (143) — balaie tous les `@RestController` et exige,
    pour chacune des 142 routes portant un identifiant de garage, un `@PreAuthorize` qui passe
    **la variable de chemin de cette route** à `garageAccessValidator.hasAccess` (ou qui la
    réserve aux admins). Un balayage plutôt qu'un test par contrôleur : il couvre les routes qui
    n'existent pas encore, or c'est ainsi que les IDOR de la v0.41 étaient apparus
  - TESTS : `GarageAccessValidatorTest` (6) — la décision d'accès elle-même : propriétaire et
    mécanicien du garage A refusés sur le garage B, client sans portée, admin partout, compte
    inconnu et entrées manquantes refusés
  - TESTS : `GarageScopedLookupTest` (6) — deuxième ligne de défense : une ressource du garage A
    reste invisible via `findByIdAndGarageId` depuis le garage B (devis, OR, facture, véhicule,
    client par appartenance). Chaque cas vérifie d'abord que son propre atelier la voit, sinon le
    test ne prouverait rien
  - TESTS : `DocumentNumberingIsolationTest` (7) — régression de la migration 058, sur base réelle :
    deux garages obtiennent le même `DEV-…-0001` le même jour sans collision, et un même garage ne
    peut pas réutiliser un numéro. Vérifie aussi qu'aucune contrainte unique **globale** ne
    subsiste sur `quote_number` / `order_number` / `invoice_number`
  - TESTS : `DocumentStatusTransitionTest` (73) — **l'intégralité** du produit cartésien des statuts
    de facture et d'OR. Le tableau attendu est écrit à la main depuis les règles métier, pas dérivé
    des cartes de transitions des services, pour qu'une modification de celles-ci se voie
  - TESTS : `EmailOptOutTest` (9) — les trois familles d'envois non contractuels que
    `DueDateReminderSchedulerTest` ne couvrait pas (rappel RDV H-2, relance de devis J+2, relance
    d'impayé J+3 à J+30) : un client désinscrit n'en reçoit aucun, un client inscrit les reçoit
    avec son lien de désinscription. `canEmailClient` y tourne pour de vrai
    (`thenCallRealMethod`), pour que le test porte sur `emailOptOut` et non sur un booléen simulé
  - INFRA : tranche `@JpaSliceTest` — H2 en mode PostgreSQL, schéma dérivé du mapping Hibernate,
    Liquibase coupé (les changesets contiennent du SQL propre à PostgreSQL). Les contraintes que
    les migrations posent et qu'Hibernate ne génère pas sont recréées à l'identique par les tests
    qui en dépendent. La validation réelle des migrations reste le « boot smoke test » de la CI,
    sur PostgreSQL éphémère

- **Flux SSE de notifications réparé (v0.56.0 / frontend 1.56.0)** :
  - BLOQUANT : **Aucune notification temps réel ne parvenait jamais au navigateur.**
    `NotificationService.connectSse` ouvrait `/notifications/stream?token=<JWT>`, alors que depuis
    SEC-02 `JwtAuthenticationFilter` ne lit plus que `?sseToken=<jeton éphémère>` — 401, puis
    reconnexion automatique du navigateur avec le même paramètre, en boucle toutes les 30 s. Le
    front demande désormais un jeton à `POST /auth/sse-token` et ouvre l'`EventSource` avec
    `?sseToken=`
  - BLOQUANT (2ᵉ moitié du bug) : `POST /auth/sse-token` était lui-même inopérant. La route tombait
    sous le motif public `/auth/**` de `JwtAuthenticationFilter.PUBLIC_PATHS` : le filtre était
    sauté, le `SecurityContext` restait vide et `@AuthenticationPrincipal UserDetails` arrivait à
    `null` — NPE, HTTP 500. Nouvelle liste `AUTHENTICATED_PATHS` évaluée avant `PUBLIC_PATHS`, et
    `.requestMatchers("/auth/sse-token").authenticated()` placé avant `/auth/**` dans
    `SecurityConfig`. Le contrôleur répond 401 sur principal nul plutôt que de lever
  - FRONT : le jeton étant **à usage unique et valable 30 s**, la reconnexion automatique du
    navigateur rejouerait un jeton déjà consommé. `onerror` ferme donc le flux et repart d'un jeton
    neuf, avec **repli exponentiel borné** (1 s → 16 s, 5 tentatives) puis abandon : sans cette
    borne, un jeton systématiquement refusé produit une boucle de requêtes sans fin. Le compteur
    n'est remis à zéro que si le flux a tenu au moins 5 s — un serveur qui accepte puis raccroche
    aussitôt ne peut pas relancer la boucle. Le rafraîchissement périodique du compteur de non-lus
    assure le repli fonctionnel, sans toast : ce n'est pas une action utilisateur
  - FRONT : `/auth/sse-token` ajouté aux `SILENT_PATTERNS` de l'intercepteur d'erreurs — son échec
    est géré par le service, il n'a pas à déconnecter l'utilisateur ni à afficher un toast
  - TESTS : **premier filet de tests front du projet.** `karma.conf.js` ajouté (lanceur
    `ChromeHeadlessCI`, sans bac à sable pour les conteneurs) et `npm test` branché dans la CI —
    le job frontend ne faisait que le build. `notification.service.spec.ts` (5 tests) : URL
    `?sseToken=`, relais des notifications, jeton neuf à chaque reconnexion, abandon borné,
    silence après `disconnectSse()`
  - TESTS : `SseTokenEndpointAuthenticationTest` (5 tests) — la route de jeton est filtrée, les
    autres routes `/auth/**` restent publiques

- **Démarrage Docker vérifié de bout en bout (v0.55.0 / frontend 1.55.0)** :
  - BLOQUANT : **Les ateliers de démonstration sortaient du seeding sans aucun module.** La
    migration 046 n'active `BOOKING` / `COMMERCIAL` que pour les garages **déjà en base** au
    moment où elle passe ; sur une base vierge — exactement le cas d'un `docker compose up` sur
    un poste neuf — elle ne voit rien, et `DataSeeder` n'appelait jamais
    `initializeModulesForGarage`. Résultat : `garage_modules` vide, `activeModules: []` dans
    `AuthResponse`, `ModuleAccessInterceptor` en 403 sur agenda / devis / OR / factures, et
    sidebar amputée. Reproduit puis corrigé : le seeder active les deux modules sur les trois
    ateliers, comme le fait déjà `AdminController` à la création d'un garage
  - DOCKER : `front/.dockerignore` — le `COPY . .` du Dockerfile passe **après** `npm ci` : un
    `node_modules` présent sur la machine hôte écrasait celui de l'image (binaires natifs
    esbuild/sharp compilés pour l'OS de l'hôte → build cassé depuis macOS/Windows) et gonflait
    le contexte de build. `back/.dockerignore` exclut `target/`
  - DOCKER : volume nommé `backend_uploads` sur `/app/uploads` — `STORAGE_TYPE=local` écrit les
    logos d'atelier et les photos d'inspection dans le conteneur, ils disparaissaient à chaque
    `docker compose down`
  - DOCKER : `./docs` monté en lecture seule dans nginx. `angular.json` déclare `../docs` comme
    asset, mais ce dossier est **hors du contexte de build** du front (`./front`) : les liens
    « Guide », « Onboarding » et « Présentation » renvoyaient un 404 dans l'image Docker
  - DOC : README refondu — prérequis, procédure de clone à application fonctionnelle, comptes de
    démonstration, commandes `docker compose`, gestion de la base, tableau des problèmes courants,
    lancement sans Docker. Corrections de dérive : API sur **8081** (et non 8080), Swagger
    `/api/swagger-ui.html`, `mvn` et non `./mvnw` (le wrapper est gitignoré), `npm start` et non
    `ng serve`, 58 migrations, noms réels des guides HTML. Précision importante : **`.env` n'est
    pas lu par `docker compose`** (aucune interpolation `${...}` dans le fichier), copier
    `.env.example` en `.env` n'a donc aucun effet sur le lancement local
  - CONNU, NON CORRIGÉ : le flux SSE de notifications ne se connecte jamais.
    `NotificationService.connectSse` envoie `?token=<JWT>`, alors que depuis SEC-02
    `JwtAuthenticationFilter` lit `?sseToken=<jeton éphémère>` — 401 en boucle toutes les 30 s.
    Hors périmètre de l'audit Docker

- **« Voir en tant que » — usurpation admin pour le support (v0.54.0 / frontend 1.54.0)** :
  - ADMIN : `POST /admin/impersonate/{userId}` ouvre une session d'observation sur un utilisateur.
    Bouton « Voir en tant que » dans la liste admin des utilisateurs (masqué sur les comptes ADMIN
    et désactivés), avec confirmation explicite avant bascule
  - SÉCURITÉ : trois invariants portent la fonctionnalité. **On n'usurpe jamais un ADMIN** (sinon un
    compte compromis rebondit d'admin en admin et dilue la piste d'audit) ; le jeton est **court
    (30 min) et non renouvelable** — aucun refresh token n'est émis, et `/auth/refresh` n'accepte
    que les jetons de type refresh, donc une session oubliée s'éteint seule ; **le retour repasse
    par le serveur** (`POST /auth/stop-impersonation`), qui ré-émet un jeton après avoir revérifié
    que l'acteur existe, est actif et est toujours ADMIN — aucun jeton admin n'est conservé côté
    navigateur pendant la session
  - SÉCURITÉ : le claim `act` (acteur, cf. RFC 8693) porte l'admin réel dans le jeton.
    `JwtAuthenticationFilter` authentifie bien l'utilisateur cible avec SES droits, mais marque le
    `UserPrincipal` pour le garde-fou et l'audit
  - GARDE-FOU : `ImpersonationGuardInterceptor` (enregistré sur `/**`, ordre 0) refuse en 403 les
    actions **sortantes ou irréversibles** pendant une observation — envois e-mail/SMS au client
    (`/**/send-email`, `/**/message`, `/**/test-email`…), effacement RGPD, suppression forcée,
    changement de mot de passe, et tout `/admin/**`. Le reste passe, et **chaque requête non-GET
    est journalisée** (`ADMIN:IMPERSONATE_WRITE`) au nom de l'admin réel
  - AUDIT : `ADMIN:IMPERSONATE_START` / `_STOP` / `_BLOCKED` / `_WRITE` dans `audit_logs`
  - FRONT : `<app-impersonation-banner>` — bandeau rouge permanent (nom de l'utilisateur observé,
    compte à rebours, bouton « Revenir à mon compte »). Extrait en composant partagé plutôt
    qu'inline dans `app.component` : le shell était déjà à 500 octets du budget SCSS de 20 ko
  - FRONT : l'intercepteur d'erreurs relaie désormais le message serveur sur les 403, pour que le
    blocage explique sa raison au lieu d'un « Accès refusé » générique
  - CONFIG : `JWT_IMPERSONATION_EXPIRATION_MS` (défaut 1 800 000 = 30 min)
  - TESTS : `ImpersonationServiceTest` (6) et `ImpersonationGuardInterceptorTest` (6) — refus
    d'usurper un ADMIN ou un compte désactivé, absence de refresh token, acteur rétrogradé ou
    désactivé au retour, blocage des envois sortants et de `/admin/**`, journalisation des écritures

- **Correctifs bloquants avant bêta ouverte (v0.53.0 / frontend 1.53.0)** :
  - BLOQUANT : **Collision de numéros dès le 2ᵉ garage.** `quotes.quote_number` et
    `repair_orders.order_number` portaient une contrainte UNIQUE **globale** (migration 001) alors
    que les séquences sont scopées `(garage_id, date_key)` et repartent à 1 chaque jour pour chaque
    atelier. Deux garages créant leur premier devis le même jour obtenaient tous les deux
    `DEV-YYYYMMDD-0001`, et le second partait en 409. Le cas était déjà connu et corrigé pour les
    factures (migration 044) sans être étendu aux devis ni aux OR. Migration 058 : index uniques
    partiels `(numéro, garage_id)`. Le `unique = true` des `@Column` concernées est retiré — il
    décrivait une contrainte qui n'existe plus (`ddl-auto: none`, sans effet à l'exécution, mais
    trompeur à la lecture)
  - RGPD : **La désinscription e-mail n'était ni proposée ni honorée.**
    `EmailService.buildUnsubscribeLink` existait mais n'était appelé nulle part : aucun e-mail ne
    portait de lien de désinscription. Et `canEmailClient()` n'était utilisé que par
    `NotificationTriggerService` — le `ReminderScheduler` appelait `EmailService` en direct pour les
    relances d'impayés J+3/7/14/30, les rappels CT, les rappels de révision, la relance de devis J+2
    et le rappel RDV H-2. Un client passé par `/public/unsubscribe` (qui répond « Vous avez bien été
    désabonné ») continuait donc de recevoir ces cinq familles d'e-mails. Les cinq envois passent
    désormais par `canEmailClient` et portent le lien de désinscription, injecté dans le pied du
    gabarit via un placeholder `{{unsubscribe}}`. Les envois contractuels (facture émise, RDV
    confirmé, véhicule prêt) n'en portent pas — le placeholder est retiré centralement dans
    `sendEmailWithAttachment`, donc aucun jeton ne peut fuir dans un e-mail ni dans `email_queue`
  - FIX : **Rappels CT et révision qui ne partaient jamais.** `sendMotReminders` et
    `sendMaintenanceReminders` bouclaient sur 1 à 31 jours en **égalité stricte de date**
    (`findByNextMotDate(today + daysLeft)` + `if (daysBefore != daysLeft) continue`). Un véhicule
    dont l'échéance était saisie à moins de jours que le préavis configuré — le cas courant quand on
    la renseigne à la clôture d'un OR — n'était jamais rencontré. Passage à une fenêtre
    `BETWEEN today AND today + 90 j` filtrée par le préavis de chaque garage, avec clé d'idempotence
    ancrée sur la **date d'échéance** (`MOT_2027-03-15`) et non sur les jours restants : un rappel
    par véhicule et par échéance, un nouveau cycle dès que le garage repositionne la date.
    **NB : au premier passage après déploiement, les véhicules à échéance proche jamais relancés
    reçoivent leur rappel en une fois — c'est le rattrapage attendu**
  - SUPPR : `ReminderService` / `ReminderController` et le bouton « Envoyer tout » du tableau de
    bord. Ce vestige MVP dupliquait `ReminderScheduler` **sans** `ReminderDedupService` (double
    envoi possible), appelait `emailService.sendEmail` en direct — donc contournait `emailOptOut` —
    et envoyait du HTML brut `<p>message</p>`. Le service front et le SCSS orphelin sont retirés
  - LÉGAL : `signedAt` / `signatureIp` / `signatureUserAgent` sont désormais enregistrés à
    l'acceptation d'un devis **depuis le portail client** (`ClientPortalController`). Seul le
    parcours magic-link (`QuoteController`) les capturait, alors que le portail est le chemin le
    plus emprunté : les devis signés en ligne avaient une valeur probante moindre
  - DOC : Le commentaire de `application-prod.yml` affirmait que les comptes ADMIN plateforme ne
    sont jamais créés en production. C'est faux depuis la v0.51 : seeding activé, ils le sont aussi
    en prod. Le commentaire dit maintenant ce que le code fait, et rappelle la portée du rôle ADMIN
  - TESTS : `DueDateReminderSchedulerTest` (6 tests) — échéance plus proche que le préavis, échéance
    au-delà, respect de `emailOptOut`, clé d'idempotence ancrée sur la date d'échéance

- **PWA iOS : bande morte en bas d'écran + ouverture sur la connexion (frontend 1.52.0)** :
  - FIX : En mode installé, `apple-mobile-web-app-status-bar-style: black-translucent` fait
    dimensionner le viewport à (hauteur d'écran − barre de statut) tout en l'ancrant en haut de
    l'écran. Les 44 pt du bas devenaient inatteignables : `position: fixed; bottom: 0` (bottom-nav)
    s'arrêtait au-dessus du bord physique et une bande de fond restait visible sous la barre de
    navigation, sur toutes les pages. Mesuré sur capture iPhone 1125×2436 : fond de bottom-nav
    (#FBF7F1) de y=1986 à y=2303, puis 133 px (44 pt) de fond de page jusqu'en bas
  - CHANGE : Passage à `apple-mobile-web-app-status-bar-style: default` — iOS pose la barre de
    statut en bandeau système et donne à l'app un viewport correct qui descend jusqu'au bord bas
    (l'indicateur home reste géré par `env(safe-area-inset-bottom)`). `env(safe-area-inset-top)`
    passe à 0, donc l'en-tête mobile retrouve ses 50 px sans rembourrage sous la barre de statut :
    ~44 pt de contenu utile gagnés. Aucune règle CSS à toucher, tout est déjà piloté par `env()`
  - CHANGE : `theme-color` (meta + manifeste) passé de `#FF6B35` à `#FFFFFF` — c'est désormais la
    couleur du bandeau de statut, alignée sur le fond de l'en-tête de l'app. `background_color` du
    manifeste passé de `#f8fafc` (bleuté, hérité) à `#F4EFE7` (`--canvas`) pour l'écran de
    lancement
  - NB : iOS lit ces métadonnées au lancement de l'app installée. **Sur un iPhone où la PWA est
    déjà sur l'écran d'accueil, retirer puis réinstaller le raccourci** si l'ancien comportement
    persiste après mise à jour
  - UX : En mode installé, la racine `/` n'affiche plus la landing marketing mais la page de
    connexion (`landingGuard` + `PwaService.isStandalone`). En navigateur mobile ou desktop la
    landing reste inchangée (référencement, prospects). `publicOnlyGuard` reste en place sur
    `/inscription`
  - `.public-layout` passe en `100dvh` (fallback `100vh`) : le bas des pages publiques n'est plus
    masqué par la barre d'adresse mobile

- **Plaques « ENC: » à l'écran + sidebar repliable (v0.51.0 / frontend 1.51.0)** :
  - FIX : Les écrans affichaient le chiffré brut à la place de la plaque
    (« Citroën C3 Aircross - ENC:o35k+cLxT1XOr5Pv… ») sur le tableau de bord, la vue journée, les
    listes, les PDF et les e-mails. `EncryptedStringConverter.setFieldKey` ne faisait pas de `trim`
    sur `FIELD_ENCRYPTION_KEY` : un espace ou un `\n` résiduel (secret monté en fichier,
    `--env-file`) faisait échouer le contrôle de longueur, désactivait le déchiffrement et laissait
    remonter le `ENC:…`. La clé est désormais nettoyée et validée en `[0-9a-fA-F]{64}`, avec un log
    d'erreur explicite mentionnant la longueur reçue
  - FIX : `convertToDatabaseColumn` refuse de chiffrer une valeur déjà préfixée `ENC:`. Sans cette
    garde, une entité relue sans clé puis sauvegardée repartait en double chiffrement, illisible
    même après restauration de la clé
  - FIX : Le chiffré n'atteint plus jamais l'UI. `Vehicle.getRegistrationNumber()`/`getVin()` et
    `Garage.getIban()`/`getBic()` renvoient `null` quand la valeur est encore préfixée `ENC:`
    (Hibernate accède aux champs directement — la valeur en base reste intacte). Nouveau
    `Vehicle.getDisplayLabel()` (« Marque Modèle - AA-123-BB », plaque omise si illisible) utilisé
    par les ~14 endroits qui construisaient ce libellé à la main
  - NB : ces garde-fous empêchent l'affichage de garbage, mais une plaque chiffrée avec une clé
    perdue reste irrécupérable. **Vérifier que `FIELD_ENCRYPTION_KEY` est bien la clé d'origine,
    sans espace ni retour à la ligne**, sinon les valeurs concernées resteront vides
  - UX : Sidebar repliable sur desktop (68 px, icônes seules) via un bouton dans la barre du haut,
    état mémorisé en `localStorage` (`mpa.sidebarCollapsed`). Les intitulés de section deviennent
    un filet séparateur, chaque entrée porte un `title` servant d'infobulle. Sans effet ≤768px, où
    la sidebar est déjà un overlay piloté par la bottom-nav
  - TESTS : `EncryptedStringConverterTest` (6 tests) — clé espacée, clé mal formée, non-double
    chiffrement, chiffré conservé intact sans clé, masquage à l'affichage
  - FIX : `DataSeeder.run()` tournait hors transaction — `seedData()` porte `@Transactional` mais
    l'appel était une auto-invocation, qui court-circuite le proxy Spring.
    `entityManager.flush()` levait alors une `TransactionRequiredException` et le seeding s'arrêtait
    en cours de route, laissant la base à moitié peuplée ; le démarrage suivant sautait le seeding
    (`userRepository.count() > 0`) et l'application restait dans cet état. `run()` est désormais
    annotée : l'insertion est atomique. La RAZ n'était pas concernée, `DatabaseResetService`
    appelant `seedData()` via le bean proxifié
  - CHANGE : Les deux comptes ADMIN plateforme sont créés **aussi en production** quand le seeding
    est activé. En prod ils n'ont plus pour protection que la robustesse de `SEED_PASSWORD` — le
    rôle ADMIN donne accès aux données de tous les ateliers, à la suppression forcée de garage et à
    la RAZ. Le mot de passe n'est toujours pas journalisé ; seuls les e-mails le sont

- **Seeder de démonstration réactivable en production (v0.50.0)** :
  - Le `DataSeeder` n'est plus interdit en prod (`@Profile("!prod")`) mais conditionné à
    `app.features.seed-enabled` — `true` hors prod, `false` en prod. Permet de conserver un atelier
    vitrine et des entités de test en production quand c'est un choix, sans qu'il apparaisse par
    accident sur une base vierge
  - En prod, seeding activé : le mot de passe vient de `SEED_PASSWORD` (démarrage en échec s'il
    manque) et **les deux comptes ADMIN plateforme ne sont pas créés** — le rôle ADMIN donne accès
    aux données de tous les ateliers, y compris les vrais, à la suppression forcée de garage et à
    la RAZ. Le mot de passe n'est plus journalisé en prod
  - Rappel de l'existant, inchangé : la RAZ (`POST /admin/reset-database`, gardée par
    `APP_FEATURES_DB_RESET_ENABLED` + mot de passe de confirmation) ne supprime que les 3 garages
    de démonstration et leurs dépendances, scopés par `garage_id` — les ateliers réels ne sont
    jamais touchés. Toutes les dates du seed sont relatives à `LocalDate.now()`
  - `DatabaseResetService` supprime explicitement `invoice_payments` (table ajoutée en vague 1)

- **Vague 1 — vérité comptable et cohérence métier (v0.49.0 / frontend 1.50.0)** :
  - COMPTA : Table `invoice_payments` (migration 056) — jusqu'ici `Invoice` ne portait qu'un seul
    `paymentDate` et un seul `paymentMethod`, écrits par le versement qui soldait la facture. Une
    facture réglée en plusieurs fois perdait le détail. La migration reprend l'historique existant
    en deux passes (acomptes puis soldes), avec note « date estimée » quand la date exacte n'a
    jamais été stockée
  - COMPTA : Récap caisse recalculé depuis le journal des règlements. Il comptait le TTC entier de
    chaque facture `PAID` sur le mode du **dernier** versement : une facture de 1 000 € réglée
    700 € par virement puis 300 € en espèces affichait « 1 000 € ESPÈCES » le jour du solde, et
    l'acompte n'apparaissait nulle part le jour où il était encaissé
  - COMPTA : Export FEC — une écriture de banque par règlement, à sa date et son montant réels.
    Aucune écriture n'était générée tant que la facture n'était pas intégralement `PAID`, puis le
    TTC entier partait à la date du dernier versement
  - COMPTA : « Marquer payée » passe par `settleInvoice`, qui enregistre le reste à payer comme un
    règlement daté — ce flux, le plus courant, restait invisible de la comptabilité
  - COMPTA : Saisie de la date d'encaissement (chèque ou virement reçu un autre jour) et échéancier
    détaillé sur la fiche facture
  - LÉGAL : Le médiateur de la consommation est exigé à la finalisation d'une facture, au même
    titre que le SIRET. Le bloc du PDF étant conditionnel, une facture partait sans la mention
    obligatoire (art. L616-1) sans que le garage en soit averti
  - MÉTIER : Statut `NO_SHOW` sur les rendez-vous — le lapin était confondu avec une annulation
    prévenue, empêchant de le mesurer et de repérer un client récidiviste. Marquage possible
    uniquement après l'heure du créneau, sans notification au client
  - MÉTIER : L'annulation depuis le portail client est refusée sur un RDV `IN_PROGRESS` (véhicule
    déjà sur le pont) et soumise à un préavis paramétrable — `clientCancellationNoticeHours`,
    24 h par défaut (migration 057). Aucun délai n'était appliqué
  - MÉTIER : SIRET et horaires ne sont plus esquivables à l'onboarding. Sans SIRET la première
    facture est bloquée au comptoir ; sans horaires le lien de réservation et le QR code
    n'affichent aucun créneau. L'onboarding n'est plus marqué terminé si l'appel serveur échoue
  - SEC : Contrôle de propriétaire sur `markAsRead` (seul contrôleur sans garde) ; durée du JWT
    ramenée à 1 h pour s'aligner sur le cookie (8 h contre 1 h produisait des déconnexions
    inexpliquées) ; purge des buckets expirés du rate limiter
  - OPS : Sentry front n'est initialisé que si un DSN réel est fourni — un placeholder faisait
    échouer l'init en laissant croire que le monitoring était actif. **DSN à renseigner dans
    `environment.prod.ts` avant la bêta**
  - TESTS : Premier filet de régression (26 tests) sur les parcours qui touchent à l'argent et aux
    droits — règlements, transitions de facture, récap caisse, FEC, no-show, forçage du rôle à
    l'inscription

- **Vague 0 — prérequis bêta ouverte (v0.48.0 / frontend 1.49.0)** :
  - SEC : `POST /auth/register` (route publique) forçait le rôle envoyé dans le body —
    `{"role":"ADMIN"}` suffisait à obtenir un compte administrateur plateforme. Le rôle est
    désormais forcé à `CLIENT` côté serveur et le champ a disparu du DTO et du modèle front
  - SEC : `DataSeeder` n'était gardé que par `userRepository.count() > 0` : sur une base de
    production vierge il créait 3 garages de démonstration et deux comptes ADMIN au mot de passe
    public. Il est passé `@Profile("!prod")`. `DatabaseResetService` reçoit le seeder via un
    `ObjectProvider` pour ne pas casser le contexte prod
  - SEC : les clés VAPID avaient une valeur par défaut dans `application.yml` — clé privée donc
    publiée dans Git, et contrôle de démarrage inopérant (le champ n'était jamais vide). Défauts
    retirés, script `back/scripts/generate-vapid-keys.sh` ajouté. **Régénérer la paire et définir
    `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` avant le prochain déploiement**
  - SEC : `FIELD_ENCRYPTION_KEY` ne produisait qu'un `log.warn` en prod, alors qu'une clé absente
    ou mal formée désactive silencieusement le chiffrement au repos (VIN, plaque, IBAN, BIC en
    clair). Le démarrage en profil `prod` échoue désormais si la clé est absente ou n'est pas
    exactement 64 caractères hexadécimaux
  - MÉTIER : la réservation publique ignorait `garage.active` et le module `BOOKING`. Un atelier
    désactivé par l'admin continuait d'encaisser des réservations ; un atelier `BOOKING` désactivé
    créait des RDV que son propre agenda renvoyait en 403 — le client recevait pourtant sa
    confirmation. `PublicController` valide maintenant les deux sur les 7 routes publiques
    (`ModuleAccessInterceptor` ne peut pas les couvrir : elles sont adressées par slug, pas par
    `garageId`). `GaragePublicResponse.bookingEnabled` permet au front de masquer le tunnel de
    réservation et d'afficher un renvoi vers le téléphone de l'atelier

- **Intégration SMS complète — 3 scénarios (v0.47.0 / frontend 1.48.0)** :
  - BACK : Logique SMS centralisée dans `SmsService` (`sendAppointmentConfirmation`, `sendAppointmentReminderJ1`, `sendVehicleReady`) — chaque scénario vérifie l'activation globale serveur (`SMS_ENABLED`/Twilio), le toggle dédié dans les paramètres d'automatisation du garage et la présence d'un numéro client
  - BACK : **RDV confirmé** — SMS envoyé aussi quand le garage confirme un RDV (back-office, via `NotificationTriggerService.notifyAppointmentStatusChanged` à `CONFIRMED`), en plus de la réservation publique. Idempotence par `ReminderDedupService` (`SMS_CONFIRMATION`/`APPOINTMENT`) → pas de double SMS si réservation en ligne puis confirmation manuelle
  - BACK : **Rappel J-1** — inchangé côté planning (`ReminderScheduler` 08:00), refactorisé pour appeler `SmsService.sendAppointmentReminderJ1`
  - BACK : **Véhicule prêt** — nouveau toggle `smsVehicleReady` (migration 055) ; SMS envoyé quand un OR passe à `COMPLETED` (`notifyRepairOrderStatusChanged`), idempotent (`SMS_VEHICLE_READY`/`REPAIR_ORDER`)
  - FRONT : Paramètres > Automatisations — nouveau toggle « SMS véhicule prêt » dans la section SMS (visible si SMS activés)
  - CONFIG : Côté serveur, `SMS_ENABLED=true` + `TWILIO_ACCOUNT_SID` / `TWILIO_AUTH_TOKEN` / `TWILIO_FROM_NUMBER` requis (sinon les SMS sont logués et ignorés). Les SMS transactionnels sont gardés par les toggles garage, pas par le consentement marketing

- **Fix mobile PV de réception (frontend 1.47.1)** : sur mobile, la barre de navigation globale (`.bottom-nav`, fixe ~72px, z-index 300) recouvrait le pied de page collant du PV de réception → les boutons « Précédent / Suivant / Valider » étaient masqués. Le `.sticky-footer` est désormais relevé au-dessus de la bottom-nav (`bottom: calc(72px + safe-area)`) sous ≤768px, et le bas de page de la fiche est rallongé pour ne plus masquer le dernier champ

- **Suppression forcée d'un garage depuis l'admin (v0.46.0 / frontend 1.47.0)** :
  - BACK : `GarageForceDeleteService` supprime un garage et **toutes** ses données associées dans le bon ordre FK (mêmes tables que la RAZ scopée, y compris `garage_modules`, `vehicle_receptions`/`vehicle_reception_items`). Les clients ne sont supprimés que s'ils ne sont plus rattachés à aucun autre garage (les clients multi-ateliers perdent juste l'appartenance) ; les comptes staff du garage et les comptes CLIENT devenus orphelins sont supprimés
  - BACK : `GET /admin/garages/{id}/deletion-summary` (aperçu : nb clients/véhicules/RDV/OR/devis/factures/prestations/comptes) et `POST /admin/garages/{id}/force-delete` (exige `confirmationName` = nom exact du garage, sinon 400). Action journalisée (`ADMIN:GARAGE_FORCE_DELETE` avec acteur, IP et décompte). Contourne volontairement le `@PreRemove` JPA qui protège les factures émises
  - FRONT : Bouton « Supprimer » de la liste admin des garages ouvre désormais une **modale de suppression forcée** — avertissement irréversible, note si le garage est encore actif, aperçu des données impactées, et saisie obligatoire du **nom exact** du garage pour activer le bouton « Supprimer définitivement »
  - SÉCURITÉ : double garde nom-exact (front + revalidation back) + audit log ; l'ancien `DELETE /admin/garages/{id}` (échoue si données associées) est conservé

- **RAZ admin scopée aux données de test (v0.45.0 / frontend 1.46.0)** :
  - FIX : `DatabaseResetService` ne supprimait pas `garage_modules` (migration 046), `vehicle_receptions` ni `vehicle_reception_items` (migration 048) avant `DELETE FROM garages` → violation de contrainte d'intégrité (« Cette opération viole une contrainte d'intégrité des données »). Ces tables sont désormais traitées
  - CHANGE : La RAZ ne wipe plus toute la base. Elle ne supprime QUE les 3 garages de démonstration (slugs `garage-martin-fils`, `auto-service-dupont`, `atelier-du-cycle`) et leurs dépendances, scopés par `garage_id` (ou via le parent pour les tables filles). Les garages réels (issus d'une demande d'inscription) et leurs données ne sont plus touchés. `workshop_creation_requests`, `audit_logs`, `token_blacklist` et `shedlock` sont préservés
  - CHANGE : Les comptes de seed sont supprimés par email connu, les clients de test par appartenance à un garage de test (`client_garages`)
  - DATA : `DataSeeder` place désormais tous les RDV à venir sur les jours ouvrés (hors dimanche) de la **semaine en cours et de la semaine suivante**, à partir d'aujourd'hui (helper `upcoming(slots, index)`) → agenda de test toujours rempli sur 2 semaines quel que soit le jour de la RAZ. Le test de concurrence (2 RDV même créneau 14h) est conservé

- **Audit conformité légale + correctifs (v0.44.0 / frontend 1.45.0)** :
  - LÉGAL : Nouvelle page **DPA** (accord de sous-traitance art. 28 RGPD) à `/legal/dpa` (`public/legal/dpa.component`) — la case d'inscription pointe désormais vers un vrai document (avant : case acceptant un DPA inexistant). Liée depuis CGU §5 et les pieds de page légaux
  - LÉGAL : **Franchise en base de TVA** (art. 293 B du CGI) — champ `vatExempt` sur `Garage` (migration 054). Quand activé, les colonnes/totaux TVA sont masqués sur les PDF facture et devis, et la mention « TVA non applicable, art. 293 B du CGI » est ajoutée. Toggle dans Paramètres > Mentions légales
  - LÉGAL : **Médiateur de la consommation** (art. L616-1) — champs `mediatorName` / `mediatorUrl` sur `Garage` (migration 054), affichés sur devis/factures (remplace le « disponibles sur demande » non conforme). Champs dans Paramètres > Médiateur
  - LÉGAL : **Bandeau cookies** refondu — bandeau d'information « J'ai compris » (cookies strictement nécessaires) au lieu d'un faux choix Accepter/Refuser qui ne bloquait rien
  - LÉGAL : **Plancher de responsabilité** ajouté aux CGU §10 (plafond ≥ 500 €, exclusions dol/faute lourde/dommage corporel) — corrige le plafond à 0 € pendant la bêta gratuite
  - À FAIRE (dépend d'infos éditeur) : compléter SIRET / adresse / forme juridique dans mentions légales + politique de confidentialité, et nom/adresse de l'hébergeur backend dans le DPA (placeholders en place)

- **Audit sécurité/intégrité + features (v0.41.0 / frontend 1.42.0)** :
  - SEC : `GarageController` entièrement autorisé (`@PreAuthorize hasAccess` sur toutes les routes scoping `garageId`, création réservée ADMIN, services scopés, fin du fallback notification-log inter-garages) — corrige la fuite/écrasement IBAN
  - SEC : Module `Appointment` — `findByIdAndGarageId` partout (get/confirm/start/complete/cancel/update/delete + messages), affectation mécanicien validée sur le garage → fin de l'IDOR cross-tenant. Idem `VehicleReception` (vehicle/client scopés)
  - INTÉGRITÉ : Cartes de transitions de statut explicites sur `Invoice` et `RepairOrder` (rejet des transitions interdites ; INVOICED/CANCELLED terminaux ; facture émise non rétrogradable en DRAFT)
  - INTÉGRITÉ : Recherche/dé-doublonnage plaque en **Java** (`VehicleService.findByGarageAndPlate`) — la plaque est chiffrée au repos, les requêtes SQL tournaient sur le ciphertext. Suppression des 3 requêtes cassées
  - INTÉGRITÉ : `@Version` (verrou optimiste) sur `Invoice` (migration 050) → plus de lost-update acompte/paiement
  - INTÉGRITÉ : Contrainte UNIQUE `reminder_history` (migration 051) + `ReminderDedupService` (réserve-puis-envoie, REQUIRES_NEW) → fin des emails de relance en double
  - SEC : Échappement HTML des champs utilisateur dans les emails (nom, motif, message, info véhicule)
  - BOOKING : Refonte transactionnelle — `BookingRetryService` (bean dédié → vraie tx SERIALIZABLE) + retry sur conflit 40001, contrôleurs en `NOT_SUPPORTED`. Ferme la fenêtre de double-réservation
  - SCALE : ShedLock sur toutes les tâches `@Scheduled` (migration 052 + `ShedLockConfig`) ; dead-letter email (FAILED loggé en WARN)
  - FEATURE : Récap caisse de fin de journée — endpoint `GET /garages/{id}/dashboard/cash-closing` + carte sur la Vue journée (encaissements par mode de paiement)
  - FRONT : Portail client réduit à 4 entrées (Accueil / Mes rendez-vous / Mes documents / Mon profil) ; checklist de réception adaptée au type de véhicule (AUTO/MOTO/CYCLE)

- **PV de réception intégré au workflow OR et RDV** (v0.40.0 / frontend 1.41.0) :
  - FRONT : Section "PV de réception" discrète sur la fiche OR (en haut de la colonne principale, avant les lignes) — liste les PV liés (badges ENTRÉE/SORTIE, date, opérateur) avec boutons "+ Entrée" / "+ Sortie" (Sortie uniquement si OR `IN_PROGRESS` ou `COMPLETED`). CTA inline "Aucun PV de réception · Faire un PV d'entrée" si aucun PV
  - FRONT : Section "PV de réception" sur la fiche RDV (colonne principale, après les documents liés) — affiche les PV du véhicule créés à ±1 jour du RDV, avec bouton "+ Entrée" qui propage `repairOrderId` si le RDV a un OR lié
  - FRONT : Bouton "Faire un PV d'entrée" dans le slideover (desktop) et le modal détail (mobile) de l'agenda RDV — visible uniquement si statut `CONFIRMED` ou `IN_PROGRESS`, propage `repairOrderId` si présent
  - FRONT : `vehicle-reception.component` lit désormais le queryParam `type` (`ENTRY`/`EXIT`) pour pré-sélectionner le type. Après soumission : redirection vers la fiche OR si `repairOrderId` était fourni, sinon vers la fiche véhicule. Toast "PV enregistré"
  - Réutilise les endpoints existants : `GET /garages/{id}/vehicle-receptions/repair-order/{orId}`, `GET .../vehicle/{vehicleId}`, `POST .../vehicle-receptions` — aucune modification backend

- **Capacité multi-créneaux exposée dans les paramètres de disponibilité** (v0.38.0 / frontend 1.39.0) :
  - BACK : `AvailabilityRequest` et `AvailabilityResponse` exposent désormais `maxConcurrentAppointments` (validation `@Min(1) @Max(20)`)
  - BACK : `AvailabilityController` et `AvailabilityService.updateAvailability` propagent la valeur vers l'entité
  - BACK : Validation des réservations déjà câblée — `AppointmentService` respectait déjà `maxConcurrentAppointments` lors des holds et confirmations
  - FRONT : Champ "Simultanés" (input number 1-10, RDV) ajouté à côté du créneau dans `availability-settings` — texte d'aide expliquant qu'il représente le nombre de baies/mécaniciens
  - FRONT : Interface `Availability`, payload service et form model étendus pour `maxConcurrentAppointments`
  - L'affectation d'un mécanicien spécifique à un RDV (utile quand `maxConcurrentAppointments > 1`) est déjà supportée dans le formulaire et la fiche RDV existants

- **Drag & drop sur l'agenda hebdomadaire** (v0.37.0 / frontend 1.38.0) :
  - UX : Les blocs de RDV en vue Semaine sont déplaçables (HTML5 drag-and-drop natif, pas de nouvelle dépendance) — desktop/tablette ≥768px uniquement
  - UX : Seuls les statuts PENDING et CONFIRMED sont draggables (CANCELLED, COMPLETED, IN_PROGRESS verrouillés)
  - UX : Snap automatique sur intervalles de 15 minutes ; la durée du RDV est conservée (uniquement déplacement, pas de resize)
  - UX : Highlight orange de la colonne survolée + opacité réduite sur le bloc en cours de drag (cursor: grab/grabbing)
  - UX : `ConfirmDialogService` affiche l'ancienne et nouvelle date/heure avant la mise à jour
  - BACK : Réutilise l'endpoint existant `PATCH /garages/{id}/appointments/{id}` (champ `startTime`) — aucune modification backend

- **Système de modules (briques) SaaS** (v0.36.0 / frontend 1.37.0) :
  - ARCH : Table `garage_modules` (migration 046) — chaque garage a des modules activables indépendamment
  - ARCH : Enum `GarageModule` : `BOOKING` (agenda, RDV en ligne, vue journée) et `COMMERCIAL` (devis, OR, factures, catalogue, templates)
  - ARCH : Annotation `@RequiresModule` + `ModuleAccessInterceptor` — vérifie que le module est actif avant d'autoriser l'accès aux endpoints. Retourne HTTP 403 si module désactivé
  - ARCH : Controllers annotés : `AppointmentController` → BOOKING ; `QuoteController`, `InvoiceController`, `RepairOrderController`, `InspectionReportController`, `RepairOrderTemplateController`, `WorkshopCatalogController` → COMMERCIAL
  - BACK : `GarageModuleService` — gestion des modules (toggle, initialisation, vérification)
  - BACK : `AuthResponse` et `GarageResponse` incluent `activeModules` (liste des modules actifs)
  - BACK : Endpoints admin `GET /admin/garages/{id}/modules` et `PATCH /admin/garages/{id}/modules/{module}` pour la gestion par garage
  - BACK : Initialisation automatique de tous les modules lors de la création d'un garage (admin ou approbation de demande)
  - BACK : Seed migration — tous les garages existants reçoivent les 2 modules actifs (rétrocompatibilité)
  - FRONT : `ModuleService` — expose `hasBooking` / `hasCommercial`, charge les modules depuis `AuthResponse`
  - FRONT : Sidebar et bottom nav adaptatives — masquent les items selon les modules actifs
  - FRONT : Dashboard adaptatif — KPI et actions rapides conditionnés par module
  - FRONT : Paramètres — onglets Documents/Disponibilités masqués si module correspondant inactif
  - FRONT : Admin garages — panneau "Modules" avec toggles visuels par garage, labels et descriptions françaises
  - ENUM : `GarageType` enrichi avec `MOTO` (AUTO, MOTO, CYCLE, MULTI) — préparation Phase 2 multi-type ateliers

- **Layout 2 colonnes sur les fiches détail** (v0.34.0 / frontend 1.35.0) :
  - UX : `repair-order-detail` — grille 65/35 sur desktop (≥960px) : colonne principale (lignes OR, rapport d'inspection, notes) + sidebar (véhicule/client, km, liens documents, actions). En-tête full-width avec numéro OR + client + statut
  - UX : `invoice-detail` — grille 45/55 sur desktop : colonne gauche (infos client, récap paiement TTC/acompte/restant, actions) + colonne droite (rendu document HTML avec lignes, totaux, QR). En-tête full-width avec numéro + statut + liens documents
  - UX : `quote-detail` — grille 40/60 sur desktop : colonne gauche (infos client/véhicule, validité, signature électronique, actions) + colonne droite (rendu document HTML des lignes et totaux). En-tête full-width
  - Toutes les pages : `max-width: min(1100px, 100% - 32px)`, stack verticale sur mobile (≤768px)

- **Correctifs production** (v0.33.0 / frontend 1.34.0) :
  - FIX : Token expiré — intercepteur retourne `EMPTY` après logout+redirect sur 401 → plus d'écran d'erreurs, toast "Session expirée"
  - FIX : Pages détail OR/Facture/Devis — `max-width` passé de 480-560px à `min(960px, 100%-32px)` pour exploiter l'espace desktop
  - FIX : `.btn-icon` global — ajout `display:inline-flex` + centrage → icônes téléphone/profil correctement centrées dans les boutons circulaires (RDV détail)
  - FIX : Warnings Angular — `??` remplacé par `||` sur `totalTtc`, `?.length` → `.length` sur `lines` dans quote-detail et repair-order-detail

- **Audit UX mécanicien & améliorations workflow** (v0.32.0 / frontend 1.33.0) :
  - UX : Fiche client — refonte complète (hero card avec avatar, contacts chips, actions rapides, onglets Véhicules/OR/Devis/Factures avec statuts pills)
  - UX : Fiche client → boutons "Nouveau RDV" et "Nouvel OR" pré-remplissant le client via queryParams
  - UX : Fiche véhicule → boutons "Nouveau RDV" et "Nouvel OR" pré-remplissant client + véhicule
  - UX : Formulaire RDV et OR — lecture des queryParams `clientId` et `vehicleId` pour pré-sélection en création
  - UX : Liste RDV — colonne d'action inline (Planifier/Démarrer/Clôturer) remplace le chevron de navigation
  - UX : Modale clôture OR — champ "Kilométrage de sortie" + checkbox "Envoyer email Véhicule prêt au client"
  - DB : Migration 045 — colonne `mileage_at_exit` sur `repair_orders`

- **UX Phase 3 & correctifs backend** (v0.30.0 / frontend 1.31.0) :
  - UX : Fiche OR — suppression du schéma voiture, badge kilométrage repositionné, bouton "Démarrer les travaux" visible pour DRAFT et OPEN, dropdown "..." pour actions secondaires, modal de clôture avec champ prochaine révision
  - UX : Fiche devis — refonte actions sur le modèle OR/Facture (petits boutons carrés + dropdown "...")
  - UX : Formulaire RDV — suppression indicateurs d'étapes, section avancée repliable, SMS checkbox déplacée
  - UX : Formulaire devis — Notes dans un toggle repliable
  - UX : Fiche RDV — suppression illustration `.apdt-hero-car`
  - FIX : Dropdown "..." — fond opaque (`var(--paper-2)`) au lieu de `var(--surface)` non défini
  - FIX : Devis → OR — recalcul des totaux ligne (HT/TTC) depuis `unitPriceHt * qty` pour éviter les écarts d'arrondi
  - FIX : Numéro de facture dupliqué — contrainte unique globale `invoices_invoice_number_key` remplacée par index partiel per-garage (migration 044)
  - FIX : Recherche par plaque — `VehicleService.searchByPlate` filtre en Java après déchiffrement JPA (les JPQL tournaient sur le ciphertext AES-256-GCM)

- **Sécurité renforcée & améliorations UX** (v0.28.0 / frontend 1.29.0) :
  - SEC-01: `GarageAccessValidator` + `@PreAuthorize` sur tous les contrôleurs scoped par `garageId`
  - SEC-02: Tokens SSE éphémères (UUID 30s, single-use) — plus de JWT en query param
  - SEC-03: Headers HTTP sécurité (CSP, HSTS, X-Frame-Options, Referrer-Policy, Permissions-Policy)
  - SEC-04: JWT durée réduite (1h accès / 7j refresh) + endpoint `POST /auth/refresh` avec rotation du refresh token
  - SEC-05: Race condition `QuoteService.generateQuoteNumber()` corrigée — table `quote_sequences` + `@Lock(PESSIMISTIC_WRITE)`
  - UX-01: `StatusLabelPipe` (pipe pur standalone) mappant tous les statuts enum vers le français
  - UX-02: `ConfirmDialogService` + `ConfirmDialogComponent` — remplace les 22 `window.confirm()` natifs dans 20 fichiers
  - UX-03: Bouton FAB mobile sur les 4 pages de liste (RDV, devis, factures, OR)
  - UX-04: Pattern `takeUntil(destroy$)` ajouté sur les 5 composants prioritaires
  - UX-05: Sous-composants extraits : `<app-client-selector>`, `<app-vehicle-selector>`, `<app-line-items-editor>`
  - UX-06: Auto-save localStorage (debounce 2s) + bannière brouillon sur quote-form, invoice-form, repair-order-form
  - UX-07: `<app-skeleton-list>` et `<app-skeleton-card>` — composants shimmer pour remplacer les spinners
  - UX-08: Vue liste mobile par défaut sur l'agenda (<768px)

- **Correctifs sécurité & RGPD** (v0.24.0) : Suppression de compte RGPD sécurisée — `GdprController.deleteAccount` exige désormais une confirmation par mot de passe (BCrypt) avant anonymisation. Fichiers uploadés (photos d'inspection) supprimés physiquement (local ou S3) lors de l'anonymisation RGPD (`GdprService.anonymizeClient`). Journal de notifications corrigé : toutes les méthodes d'`EmailService` acceptent un `UUID garageId` en premier paramètre, propagé depuis `NotificationTriggerService` — les emails automatiques sont maintenant correctement associés au garage dans `EmailQueue`. Confirmation native avant annulation de RDV depuis l'agenda (évite les miss-clicks).

- **Audit sécurité & robustesse** (v0.23.0) : Race condition RDV corrigée (`@Transactional(isolation = SERIALIZABLE)` sur `createAppointment`). RGPD anonymisation complète (messages RDV anonymisés, audit logs supprimés). Validation secrets VAPID + FIELD_ENCRYPTION_KEY au démarrage prod. `/reset-database` bloqué en profil prod. JWT httpOnly cookie (login/logout + filtre dual header+cookie). CORS headers explicites + `Set-Cookie` exposé. Conversion devis→facture bloquée si statut != ACCEPTED. `@Transactional(readOnly=true)` sur `NotificationTriggerService`. Scheduler rétention RGPD (`purgeExpiredClientData` à 01h30). Scheduler nettoyage `SlotReservation` expirées (toutes les 10 min). Entité `ConsentHistory` (migration 041) + enregistrement automatique à chaque changement de consentement granulaire. Indexes manquants : `idx_clients_email`, `idx_appointments_status`, `idx_appointments_client_id`, `idx_appointments_garage_start` (migration 041). Portail client : JOIN FETCH sur les RDV (plus de N+1), paginator limite 100. Validation `VehicleRequest` : `@Pattern` plaque d'immatriculation + VIN 17 chars `[A-HJ-NPR-Z0-9]`. Timeout HTTP EmailService : connect 5s, request 10s. `GlobalExceptionHandler` : handlers `DataIntegrityViolationException` (409) et `ObjectOptimisticLockingFailureException` (409).

- **Sécurité et conformité facturation** (v0.22.0) : JWT secret validé au démarrage (exception en profil `prod` si clé par défaut). Blacklist de tokens JWT (migration 039, table `token_blacklist`, TTL = expiration du token, nettoyage horaire) — endpoint `POST /auth/logout` révoque le token serveur-side ; Angular appelle l'endpoint avant de vider localStorage. Endpoint `POST /admin/reset-database` désactivé par défaut (`APP_FEATURES_DB_RESET_ENABLED=false`) + mot de passe de confirmation + audit log. Chiffrement AES-256-GCM au repos pour VIN, immatriculation, IBAN, BIC via `EncryptedStringConverter` (clé `FIELD_ENCRYPTION_KEY` = 64 hex, graceful fallback plaintext si absente). `dueDate` auto-rempli à J+30 si non fourni lors de la finalisation d'une facture. `@PreRemove` sur `Invoice` empêche la suppression physique des factures émises/payées (L123-22 Code de commerce). Validation regex numéro TVA intracommunautaire (format `FR` + 2 car + 9 chiffres SIREN).

- **Consentement RGPD granulaire** (migration 038) : 5 consentements distincts (emails transactionnels, marketing, push, SMS, analytiques) avec date de chaque consentement, IP et user-agent de preuve. Portail client — page Préférences entièrement refaite : canal de communication préféré, toggles individuels par type de consentement, 3 droits RGPD (export JSON Article 20, retrait global Article 7, effacement compte Article 17). `GdprService.withdrawConsent` remet à zéro tous les consentements granulaires. Registre RGPD PDF déjà exposé via `GET /garages/{id}/rgpd-register` + onglet RGPD dans les Paramètres garage (déjà implémenté).

- **Corrections factures/avoirs** : création de facture depuis l'onglet factures corrigée (migration 037 rend `issue_date` nullable — les brouillons n'ont pas encore de date d'émission). Liens navigation facture ↔ avoir affichent "brouillon" pour les avoirs non encore émis. Boutons paiement/acompte/solder masqués sur les avoirs. Avoirs visibles dans le portail client avec onglet dédié + badge "Avoir". Factures/avoirs annulés masqués du filtre "Toutes" (uniquement dans l'onglet "Annulée").

- **Rapport d'inspection amélioré** : PDF professionnel généré et joint à l'email client (OpenHtmlToPdf, template `inspection-report.html` avec bandeau gradient bleu/orange, stats couleur, tableau par catégorie). Aperçu PDF inline depuis la fiche OR. Photos uploadables pour tous les statuts (plus seulement non-GREEN). Liaison devis : suppression du dropdown "Prestations", sélection multiple de pièces catalogue (`@ElementCollection` junction table `inspection_item_catalog_links`, migration 034). Après génération de devis depuis rapport, redirection automatique vers le devis créé.
- **Annulation douce (soft-cancel)** : statut `CANCELLED` ajouté à `QuoteStatus`. Bouton "Annuler le devis" sur la fiche devis (DRAFT/SENT) et "Annuler l'OR" sur la fiche OR (DRAFT/IN_PROGRESS/WAITING_PARTS). Les enregistrements annulés sont masqués du filtre "Tous" dans les listes — accessibles via l'onglet "Annulé".
- **Aperçu PDF portail client** : bouton "Aperçu PDF" sur les 3 pages détail du portail client (facture, devis, OR) — ouvre un overlay iframe comme dans le back-office.

- **RGPD complet** : `GdprService.anonymizeClient` supprime véhicules, magic links, push subscriptions, détache les notifications ; `deleteClientAccount` délègue à `anonymizeClient`. Endpoint `DELETE /client-portal/vehicles/{id}` pour suppression définitive d'un véhicule par le client. Devis/factures/OR conservés mais référencent le client anonymisé (obligation comptable).
- **Archivage client par atelier** : migration 032 `client_archived_garages`, archivage per-garage (un atelier ne peut qu'archiver un client pour sa propre vue ; les autres ateliers du même client ne sont pas affectés). Requêtes JPQL mises à jour dans `ClientRepository`.
- **Opt-out email corrigé** : `ClientResponse` inclut maintenant `emailOptOut` (le formulaire de modification chargeait toujours `false`). `NotificationTriggerService` utilise `canEmailClient()` systématiquement (invoice issued, OR status changed, appointment status, appointment reminder, quote expiration).
- **Messagerie mobile** : refonte complète de la section messagerie dans la fiche RDV — bulles de conversation, chips en défilement horizontal (plus de troncature), zone de composition compacte avec bouton d'envoi rond, auto-scroll vers le bas.

- **Système de notifications complet** : 7 nouveaux emails clients (annulation par le garage, devis accepté/refusé, véhicule prêt, facture payée, nouveau message, RDV confirmé) + 5 nouvelles push notifications garage (devis refusé, facture payée, nouveau message, devis expiré, nouveau client). `NotificationTriggerService` centralisé.
- **File d'emails (EmailQueue)** : table `email_queue` (migration 027) avec statuts PENDING/SENT/FAILED, retry jusqu'à 3 fois toutes les 60s via `ReminderScheduler.processEmailQueue`. `NotificationScheduler.java` supprimé (dupliquait sans idempotence).
- **Acompte sur facture** : statut `PARTIALLY_PAID` (migration 028), champ `depositAmount` sur `Invoice`, endpoint `PATCH /invoices/{id}/deposit`, UI "Enregistrer un acompte" dans la fiche facture avec solde restant calculé.
- **Signature électronique légale** : champs `signatureIp`, `signatureUserAgent`, `signedAt` sur `Quote` (migration 028), capturés à l'acceptation du devis. Affichage dans la fiche devis pour audit.
- **Opt-out email RGPD** : champ `emailOptOut` + `unsubscribeToken` sur `Client` (migration 028), toggle dans le formulaire client, endpoint GET `/public/unsubscribe?token=xxx`.
- **Journal des notifications** : onglet "Journal emails" dans Paramètres — liste les 50 derniers emails envoyés avec statut, destinataire, sujet, tentatives. Endpoint `GET /garages/{id}/notification-log`.
- **Test emails** : section dédiée dans Paramètres > Automatisations — 9 boutons par template (confirmation RDV, rappel, annulation, devis, facture, véhicule prêt, entretien…).
- **Layout UX** : modal overlay pour agenda, formulaires centrés max-width 760px, back button, detail pages centrées, portail client unifié, Vercel Analytics + Speed Insights.
- **Logo & identité visuelle** : logo `assets/images/logo.png` intégré dans la sidebar, la page de login, la landing, l'inscription. Thème couleur unifié sur toutes les pages publiques (primaire `#E8531A`, secondaire `#1E3A8A`). Contact : Valentin BERTHO / valentin.bertho@gmail.com
- **Support intégré** : section "Signaler un bug / Poser une question" sur la landing page (`#support`) + bouton FAB flottant `.support-fab` dans l'app — les deux ouvrent un email vers valentin.bertho@gmail.com
- **Landing simplifiée** : section pricing supprimée, badge "Beta", navigation mise à jour (Fonctionnalités / FAQ / Support)
- **Landing page publique** : page d'accueil marketing complète (`/`) avec hero, features grid, FAQ accordéon, footer — route `''` remplacée (n'est plus un redirect vers `/login`)
- **Page CGU** : conditions générales d'utilisation à `/cgu` (`public/legal/cgu.component.ts`), accessible depuis la landing et le footer
- **Page d'inscription** : formulaire professionnel à `/inscription` (`public/inscription/`) avec layout 2 colonnes, validation CGU, success screen — remplace le lien "Créer un compte" dans le login

### Anciennes évolutions

- **Verrouillage des devis** : un devis ne peut plus être modifié une fois en statut `SENT`, `REFUSED` ou `EXPIRED` (uniquement `DRAFT` est éditable)
- **SearchableSelectComponent** : composant de sélection avec filtre intégré (`app-searchable-select`), utilisé pour la sélection client dans les formulaires de RDV, devis et OR
- **Toast notifications** : `ToastService` intégré sur tous les écrans — toute action utilisateur déclenche un feedback visuel
- **Templates email HTML** : refonte des templates avec design professionnel (gradient, cartes, CTA), fichier `EmailService.java`
- **RGPD** : anonymisation et archivage soft-delete des clients et véhicules
- **Magic Links** : authentification du portail client sans mot de passe
- **Duplication de devis** : bouton "Dupliquer" disponible sur la fiche détail d'un devis (quel que soit son statut)
- **Portail client** : stat-cards cliquables vers les sections correspondantes ; items RDV liés à la fiche détail
- **Page vitrine garage** : refonte complète — bande de confiance, contacts cliquables (tel/mailto/maps), bouton "Réserver" par prestation, mise en valeur du jour courant dans les horaires, footer d'informations légales
- **Mode flashcard rapport d'inspection** : inspection item par item en mode plein écran, validation GREEN/ORANGE/RED, progression visible
- **Photos sur les items d'inspection** : capture photo depuis l'appareil, thumbnail dans l'item, envoyé avec le rapport
- **Push notifications** : VAPID WebPush backend (nl.martijndwars:web-push), migration 022 `push_subscriptions`, `PushNotificationService`, envoi lors de chaque `notifyGarageStaff`, abonnement automatique à la connexion
- **Historique véhicule unifié** : timeline consolidée (OR + RDV + factures) chronologique dans la fiche véhicule
- **Logo garage** : upload dans les paramètres, affiché dans les 3 templates PDF (facture, devis, OR)
- **Upload de fichiers** : `FileUploadController` (POST `/upload`), service statique, `FileUploadService` Angular
- **Duplication d'OR** : bouton "Dupliquer" disponible sur la fiche détail d'un OR (quel que soit son statut), crée un nouvel OR DRAFT avec les mêmes lignes
- **Templates de prestations** : entité `RepairOrderTemplate` + `RepairOrderTemplateLine`, gestion dans `Paramètres > Templates OR` (`/settings/or-templates`), application dans le formulaire OR via dropdown "Appliquer un template"
- **Relance entretien périodique** : scheduler quotidien à 10h30 (`sendMaintenanceReminders`) basé sur `vehicle.nextServiceDate`, configurable dans `Paramètres > Automatisations` (toggle + nombre de jours), email dédié `sendMaintenanceReminderEmail`
- **Vue journée du garage** : endpoint `GET /garages/{id}/dashboard/day-overview?date=YYYY-MM-DD` retournant RDV du jour + OR actifs, page Angular `/jour` accessible depuis le tableau de bord
- **Rate limiting** : `RateLimitingFilter` couvre auth (5/min), /upload (10/min), booking (10/min), public (30/min) — fenêtre glissante de 60 s en mémoire
- **Sentry** : monitoring erreurs backend (`sentry-spring-boot-starter-jakarta 7.8.0`) et frontend (`@sentry/angular 8`), DSN à configurer via `SENTRY_DSN` (back) et `environment.sentryDsn` (front)
- **Upload sécurisé** : limite 5 Mo par fichier (Spring multipart + guard explicite dans `FileUploadController`), seules les images acceptées

### Points d'attention connus

- Les modifications des templates email dans `EmailService.java` nécessitent un **redémarrage du serveur** Spring Boot pour prendre effet (text blocks compilés au démarrage)
- La table `magic_links` a un champ `updated_at` ajouté en migration 017 (correction d'un bug `BaseEntity`)
- Le frontend Angular est déployé sur Vercel ; le backend tourne dans Docker avec PostgreSQL

### Prochaines évolutions envisagées

_(à compléter au fil des sessions)_

---

*Dernière mise à jour : décembre 2026*
