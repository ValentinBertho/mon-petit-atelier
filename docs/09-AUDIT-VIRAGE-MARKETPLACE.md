# Audit — virage marketplace de mise en relation

> Que manque-t-il pour transformer Mon Petit Atelier, logiciel de gestion vendu à des garages,
> en marketplace automobiliste ↔ atelier sur le modèle Doctolib ?
>
> Audit réalisé sur le code de la branche `main` (v0.54.0 / frontend 1.54.0, migrations 001 → 058).
> Toutes les affirmations sont adossées à un fichier et une ligne. Aucun fichier n'a été modifié.

---

## 1. Verdict en une page

**Le produit est à ~25 % du chemin.** Et les 75 % restants ne sont pas majoritairement du
développement.

Décomposition par brique cible (§2 du cahier des charges) :

| Brique | Avancement | Commentaire |
|---|---|---|
| 1. Découverte | **10 %** | Aucune coordonnée géographique sur `Garage`, aucune taxonomie de prestations, aucun index public, SPA non indexable |
| 2. Disponibilité comparée | **5 %** | Le calcul de créneau est correct mais mono-atelier, non caché, ~35 requêtes SQL par atelier et par jour |
| 3. Compte automobiliste | **55 %** | **Le vrai acquis.** `client_garages` + `Client.user` OneToOne font déjà une identité portable. Mais le véhicule, lui, reste scopé garage |
| 4. Réservation | **65 %** | Tunnel OTP + hold + SERIALIZABLE + retry : c'est du bon travail, réutilisable presque tel quel |
| 5. Confiance / avis | **0 %** | Rien. Pas une table, pas un champ |
| 6. Économie à deux faces | **5 %** | `subscriptionPlan` est un `String` libre. Zéro ligne de code de paiement dans tout le dépôt |

**Ce qui manque est, par ordre décroissant de difficulté : la distribution, la conformité, puis le
développement.** C'est l'inverse de l'intuition d'un développeur.

- **Distribution.** Une marketplace ne vaut que par son trafic entrant. Aujourd'hui l'application
  est une SPA Angular servie par une réécriture catch-all vers `index.html`
  (`front/vercel.json`), sans SSR ni prerender (`front/angular.json` déclare le builder
  `@angular-devkit/build-angular:application` avec une seule cible `browser`, aucune cible
  `server`). Les fiches d'atelier ne sont pas indexables en l'état. Le `robots.txt` annonce même un
  `Sitemap: https://monpetitelatelier.fr/sitemap.xml` — fichier qui n'existe nulle part dans le
  dépôt (et dont le domaine annoncé comporte une coquille : `monpetitelatelier` vs
  `monpetitatelier`). Le canal d'acquisition n°1 de ce type de produit est donc à zéro, et le
  réparer coûte une refonte de la chaîne de déploiement, pas une fonctionnalité.
- **Conformité.** Le virage fait passer l'éditeur de **sous-traitant** (posture explicite du DPA,
  `front/src/app/public/legal/dpa.component.html` §5 : « le Sous-traitant s'engage à ne traiter les
  données que sur instruction documentée du Responsable du traitement ») à **responsable de
  traitement** pour les données automobilistes. Ce n'est pas un amendement, c'est un autre contrat,
  une autre politique de confidentialité, un autre registre, et un statut d'opérateur de plateforme
  en ligne avec ses obligations de transparence du classement. Si en plus il y a encaissement pour
  compte de tiers, on entre dans le périmètre DSP2.
- **Développement.** C'est la partie la moins effrayante : le tunnel de réservation, l'identité
  client et le calcul de créneau existent et sont solidement écrits. Ce qu'il faut ajouter
  (géocodage, index de recherche, avis, cache de disponibilités) est du travail connu.

**Est-ce le bon virage ?** La réponse honnête est nuancée, et elle tient en un point.

Ce n'est **pas** une évolution du produit actuel : c'est un second produit, avec ses propres
utilisateurs, son propre modèle de données (des objets qui n'appartiennent à aucun garage), son
propre statut juridique et son propre moteur d'acquisition. Le SaaS ne « devient » pas une
marketplace ; il devient le **back-office fournisseur** d'une marketplace qu'il faut construire à
côté. Croire à une continuité est l'erreur qui fera dériver le projet.

En revanche, la séquence « SaaS d'abord, marketplace ensuite » est ici **structurellement solide**,
pour une raison rare : les ateliers ont déjà une raison d'être présents (le logiciel), indépendante
du volume de leads. C'est exactement l'amorçage de Doctolib, et c'est le seul actif qui vaille
vraiment dans ce dossier. Il ne sera exploitable que si la base d'ateliers est **dense sur une
zone**, pas éparpillée — voir §9.

---

## 2. Ce qui est déjà là et sert directement

| Brique | Actif existant | Preuve dans le code | Ce qu'il faut en faire |
|---|---|---|---|
| Compte automobiliste | Table de liaison `client_garages` : un client appartient à N ateliers | `entity/Client.java:129-136` ; migration `004-migrate-client-to-many-to-many.yaml` | **Fondation réelle** (voir §4.1). La conserver, corriger les 3 endroits qui la trahissent |
| Compte automobiliste | Un `User` ↔ un `Client` unique, résolu par `findByUserId` | `entity/Client.java:148-150` ; `ClientPortalController.java` (`getClientByUser` → `clientRepository.findByUserId`) | L'identité est déjà globale, pas per-garage. Base du compte marketplace |
| Compte automobiliste | Réconciliation par e-mail à l'inscription au comptoir : un client existant est rattaché au nouveau garage plutôt que dupliqué | `service/ClientService.java:52-68` (cas 1 « déjà dans ce garage », cas 2 « existe ailleurs → ajout du garage ») | Excellente logique, à conserver. À réécrire en SQL (aujourd'hui en mémoire, cf. §4.1) |
| Réservation | Tunnel public complet : sélection prestation → créneau → véhicule → client → OTP e-mail → confirmation | `controller/PublicController.java:161-300` ; `front/src/app/public/booking/step-*` | Réutilisable **tel quel** comme dernière étape du parcours marketplace |
| Réservation | Hold de créneau à durée limitée avec OTP haché (BCrypt), 10 min, 5 tentatives | `service/SlotReservationService.java:24-26,50-70` | Réutilisable tel quel. Le hold protège déjà contre la réservation fantôme |
| Réservation | Anti-double-réservation correct : `@Transactional(SERIALIZABLE)` invoqué via un bean dédié + retry sur SQLState 40001 | `service/BookingRetryService.java:13-61` ; `controller/PublicController.java:216-221` (`Propagation.NOT_SUPPORTED`) | Réutilisable. Le commentaire d'en-tête documente précisément le piège du proxy Spring |
| Réservation | Capacité multi-baies par créneau | `entity/Availability.java:31-33` ; `service/AppointmentService.java:78,86-88` | Réutilisable. Interdit une contrainte d'exclusion GiST, comme documenté (`BookingRetryService.java:27-30`) |
| Découverte | Fiche publique d'atelier avec balises SEO et JSON-LD `schema.org/AutoRepair` (horaires inclus) | `front/src/app/public/garage-page/garage-page.component.ts:94-160` | Le contenu est bon. Il est injecté côté client — c'est le rendu qu'il faut changer, pas le balisage |
| Découverte | Route publique de fiche par slug + garde `active` + garde module `BOOKING` | `controller/PublicController.java:69,85,123-133` ; `GaragePublicResponse.bookingEnabled` | Modèle de garde à généraliser (l'endpoint portail équivalent ne l'a pas, cf. §4.4) |
| Confiance | Statut `NO_SHOW` distinct de `CANCELLED`, avec le raisonnement documenté | `entity/enums/AppointmentStatus.java:11-16` | **Socle de l'avis vérifié** : un avis s'adosse à un RDV `COMPLETED`, un acompte se déclenche sur un historique de `NO_SHOW` |
| Confiance | Préavis d'annulation client paramétrable, refus sur RDV `IN_PROGRESS` | `entity/AutomationSettings.java:41` ; migration `057-client-cancellation-notice.yaml` | Réutilisable comme socle de la politique d'annulation plateforme |
| Économie | Modules activables par atelier avec interception HTTP | `entity/GarageModuleEntity.java:10-35` ; `security/RequiresModule.java`, `security/ModuleAccessInterceptor.java` ; migration `046-garage-modules.yaml` | **Embryon d'offre commerciale par brique** (voir §6) — mais pas de facturation derrière |
| Back-office | Usurpation admin encadrée (jeton 30 min, non renouvelable, garde-fou sur les actions sortantes, audit) | `service/ImpersonationService.java` ; `security/ImpersonationGuardInterceptor.java` | Outil de support à deux faces déjà en place — rare à ce stade |
| Back-office | Suppression forcée d'atelier avec aperçu d'impact et confirmation par nom exact | `service/GarageForceDeleteService.java` ; `controller/AdminController.java:373-425` | Réutilisable pour le retrait d'un atelier de la plateforme |
| Conformité | Consentements granulaires (5 types) + `ConsentHistory` avec IP et user-agent | `entity/Client.java:92-126` ; migrations `038`, `041` | Base légale du partage inter-ateliers à construire **dessus**, pas à côté |
| Conformité | Désinscription e-mail honorée sur toutes les familles de relances | v0.53.0, `EmailService` / `ReminderScheduler` | À conserver ; la prospection plateforme s'y adossera |

---

## 3. Écarts par brique

### 3.1 Brique 1 — Découverte

**Existant.** Une fiche publique par atelier, adressée par slug (`front/src/app/app.routes.ts:176`,
`controller/PublicController.java:123`). Elle est correctement balisée : titre, description, Open
Graph, Twitter Card et JSON-LD `AutoRepair` avec `openingHoursSpecification`
(`garage-page.component.ts:94-160`). C'est tout.

**Ce qui casse à l'échelle.**

- **Aucune géolocalisation.** `Garage` porte `addressLine1`, `zipCode`, `city`
  (`entity/Garage.java:29-39`) et rien d'autre. Une recherche sur `grep -rn "latitude\|longitude\|postgis\|earthdistance"` dans
  `back/src/main/` ne ramène que la directive `Permissions-Policy: geolocation=()` de
  `config/SecurityConfig.java:83`. « 15 km autour de Vannes » est aujourd'hui inexprimable.
- **Aucune taxonomie de prestation.** `GarageService` est un nom libre, une durée et un prix
  estimé (`entity/GarageService.java:17-34`). Deux ateliers écrivent « Vidange », « Vidange +
  filtre », « Révision constructeur » : aucun moyen de les rapprocher. La recherche par type de
  prestation, promise en brique 1, n'a rien sur quoi s'appuyer. Une taxonomie plateforme
  (`service_categories` référentiel + `garage_services.category_id`) est un prérequis, pas un
  raffinement.
- **`GarageType`** existe (`AUTO`, `MOTO`, `CYCLE`, `MULTI`) et est le seul critère de filtre
  déjà exploitable.
- **La SPA n'est pas indexable.** `front/vercel.json` réécrit `/(.*)` vers `/index.html` ;
  `front/angular.json` n'a pas de cible `server`. Un crawler qui n'exécute pas JavaScript reçoit un
  squelette. Googlebot rend le JS, mais avec un budget de rendu différé et dégradé — ce qui est
  précisément fatal quand on veut 200 pages locales positionnées sur « garage + ville ».
- **Le `sitemap.xml` promis n'existe pas** (`find . -name "sitemap*"` → aucun résultat) et le
  domaine annoncé dans `front/src/robots.txt` contient une coquille (`monpetitelatelier.fr`).
- **Aucun index public consultable sans compte.** Aucune route `/public/garages` ne liste les
  ateliers ; `SecurityConfig.java:43-51` n'ouvre que `/auth/**`, `/public/**`, Swagger et les deux
  endpoints d'actuator, et `PublicController` ne contient pas de listing. La seule recherche
  existante est authentifiée — voir §3.3 et la fausse piste ci-dessous.

**Fausse piste : `GET /client-portal/garages/search`.** Ça ressemble à un moteur de recherche
d'ateliers. Ça n'en est pas un.

- Il est **authentifié** : `@PreAuthorize("hasRole('CLIENT')")` porte sur toute la classe
  (`controller/ClientPortalController.java:36`). Un automobiliste non connecté ne peut pas
  l'appeler.
- Il charge **toute la table en mémoire** : `garageRepository.findAll().stream()`
  (`ClientPortalController.java:706`), puis filtre en Java sur `name`/`city`/`garageType`. Le
  `GarageRepository` ne connaît d'ailleurs que `findByid` et `findBySlug` — aucun `Page`, aucune
  méthode de recherche.
- **Aucune pagination**, aucun tri, aucun critère géographique, **aucun filtre sur le module
  `BOOKING`** : un atelier qui a désactivé la réservation remonte quand même dans les résultats.
- Le tri final est celui de la base.

**Verdict : à remplacer, pas à faire évoluer.** Le besoin qu'il sert (« ajouter un atelier à mon
espace ») est différent du besoin marketplace (« trouver un atelier »). Le nouvel endpoint doit être
`GET /public/search` : non authentifié, paginé, indexé, géographique, filtrant sur `active = true`
**et** module `BOOKING` actif. L'endpoint portail peut ensuite l'appeler et se contenter de
soustraire les ateliers déjà rattachés — ce que le front fait déjà côté client
(`front/src/app/features/client-portal/portal-garages/portal-garages.component.ts:70-72`).

**Ce qui manque.** Géocodage à l'inscription et à chaque changement d'adresse ; colonnes
`latitude`/`longitude` sur `garages` ; requête de proximité ; taxonomie de prestations ; endpoint
public paginé ; sitemap généré ; rendu serveur des fiches.

**Effort : XL.** Ce qui le fait grossir n'est pas la recherche géographique (une journée avec
`earthdistance`) mais le rendu serveur : introduire SSR ou un prerender sur ~30 composants
standalone chargés en `loadComponent` change la chaîne de build et le mode de déploiement Vercel.

**Dépendances.** Le géocodage doit précéder la recherche ; la taxonomie doit précéder le filtre par
prestation ; le SSR est indépendant et peut avancer en parallèle.

---

### 3.2 Brique 2 — Disponibilité comparée

**Existant.** `AppointmentService.getAvailableSlots(garageId, date, serviceId)`
(`service/AppointmentService.java:50-98`) est correct et lisible. Il vérifie le jour de fermeture,
charge les plages de disponibilité du jour, récupère la durée de la prestation, puis balaie chaque
créneau candidat.

**Coût réel d'un appel, mesuré sur le code.** Pour un atelier, un jour, une prestation :

| Étape | Requêtes | Ligne |
|---|---|---|
| Jour de fermeture | 1 | `AppointmentService.java:52` |
| Plages de disponibilité | 1 | `:59-60` |
| Prestation (durée) | 1 | `:66` |
| **Par créneau candidat** : RDV confirmés qui chevauchent | 1 | `:86` (`countOverlapping`) |
| **Par créneau candidat** : holds actifs | 1 | `:87` (`countActiveHolds`) |

Une journée 8h–12h / 14h–18h en prestations de 30 min donne 16 créneaux candidats, donc
**3 + 32 = 35 requêtes SQL** pour un atelier et un jour. Le `LinkedHashMap` déduplique bien les
créneaux, mais **après** avoir déjà lancé les deux comptages (`:85-89` — le `containsKey` est
évalué avant, il évite les doublons de plages qui se chevauchent, pas le coût du balayage).

`getNearestAvailableSlots` (`:166-195`) appelle `getAvailableSlots` **une fois par jour d'offset**,
en avant et en arrière, sur une fenêtre par défaut de 30 jours (`PublicController.java:188`). Pire
cas pour un atelier sans disponibilité : **~60 appels, soit ~2 100 requêtes**, pour un seul atelier
et une seule prestation.

**Extrapolation.** Une requête marketplace type — « vidange, 15 km autour de Vannes, cette semaine »
— balaie N ateliers × 7 jours :

| Ateliers dans le rayon | Requêtes SQL par recherche | Verdict |
|---|---|---|
| 5 | ~1 200 | Déjà lent (quelques centaines de ms à plusieurs secondes) |
| 50 | ~12 000 | Injouable en synchrone |
| 500 | ~120 000 | Sans objet |

Et il n'y a **aucune couche de cache** dans le projet : `grep -rn "@Cacheable\|@EnableCaching\|redis\|caffeine"` sur
`back/src/main/java`, `back/pom.xml` et les `application*.yml` ne ramène rien.

**Ce qui manque : une table de créneaux précalculés.** Proposition concrète :

```
garage_slot_index
  garage_id        uuid    not null
  slot_start       timestamptz not null
  duration_minutes int     not null   -- granularité de base (ex. 15 ou 30 min)
  remaining        int     not null   -- maxConcurrent − (RDV non annulés + holds actifs)
  service_category text                -- issu de la taxonomie (§3.1), pas du nom libre
  primary key (garage_id, slot_start, duration_minutes)
  index (service_category, slot_start) include (garage_id, remaining)
```

La recherche devient alors : sélection des ateliers dans le rayon (une requête géographique), puis
**une seule** requête sur `garage_slot_index` filtrée par catégorie et fenêtre de dates, ordonnée
par `slot_start`. Deux requêtes au total, quelle que soit la densité.

**Invalidation.** Trois déclencheurs, tous déjà identifiables dans le code :

1. **Écriture d'un RDV** — création (`AppointmentService.createAppointment:196`), changement de
   statut, suppression, déplacement (le drag & drop de l'agenda passe par
   `PATCH .../appointments/{id}`). Recalcul ciblé de la journée concernée, dans la même transaction.
2. **Hold posé ou expiré** — `SlotReservationService.holdSlot` et le nettoyage périodique des
   `SlotReservation` (scheduler existant, toutes les 10 min). Le hold est une donnée à durée de vie
   de 10 minutes : plutôt que de l'indexer, le **soustraire à la lecture** (une requête `countActiveHolds`
   agrégée sur la fenêtre, pas par créneau) est plus simple et évite un cycle d'invalidation.
3. **Changement de paramétrage** — `Availability`, `ClosureDay`, `GarageService.durationMinutes`,
   activation/désactivation du module `BOOKING`, `garage.active`. Recalcul complet de l'horizon de
   l'atelier (60 à 90 jours), en tâche de fond.

Un recalcul nocturne de l'horizon glissant, via un `@Scheduled` protégé par ShedLock (le mécanisme
est déjà en place, migration `052-create-shedlock.yaml` et `ShedLockConfig`), sert de filet contre
les dérives d'invalidation.

**Conciliation avec le hold + OTP + SERIALIZABLE.** C'est le point le plus délicat, et il est
**moins grave qu'il n'y paraît** : l'index précalculé n'est qu'un **filtre d'affichage**. Le
verrouillage réel reste inchangé. La séquence marketplace correcte est :

1. La recherche lit `garage_slot_index` — c'est approximatif et assumé, exactement comme
   l'affichage d'un catalogue e-commerce.
2. Le clic sur un créneau appelle `POST /public/garages/{slug}/hold`, qui revérifie la disponibilité
   réelle (`AppointmentService.isSlotAvailable`, `:135-158`) et pose le hold. **C'est là que la
   vérité est établie**, pas dans la recherche.
3. La confirmation OTP passe par `BookingRetryService.createWithRetry`
   (`PublicController.java:270-279`), qui garde son `SERIALIZABLE` + retry.

Une seule vigilance : le hold est aujourd'hui posé **avant** la saisie de l'e-mail dans le tunnel
public. Depuis un moteur de recherche, l'automobiliste comparera plusieurs ateliers et cliquera
plusieurs créneaux. Avec un hold de 10 minutes et des visiteurs anonymes, un atelier populaire peut
se retrouver artificiellement plein. Il faudra soit raccourcir le hold à 2-3 minutes tant que l'OTP
n'est pas demandé, soit limiter les holds simultanés par IP (le `RateLimitingFilter` a déjà un
bucket `public-booking` à 10/min, `security/RateLimitingFilter.java:97,105`).

**Effort : L.** Ce qui le fait grossir : l'invalidation doit être branchée sur **tous** les chemins
d'écriture de RDV et de paramétrage, y compris les moins évidents (drag & drop de l'agenda, RAZ
admin, suppression forcée d'atelier) — un chemin oublié produit des créneaux fantômes, c'est-à-dire
le pire défaut possible pour une marketplace de réservation.

**Dépendances.** Nécessite la taxonomie de prestations (§3.1) pour être requêtable par besoin.

---

### 3.3 Brique 3 — Compte automobiliste unique

**C'est ici que se trouve le vrai acquis du dossier, et sa vraie faille.**

#### L'acquis : `client_garages` est une fondation réelle, pas une illusion

Trois éléments convergent et le confirment :

1. La liaison M2M existe et a été migrée proprement : la colonne `clients.garage_id` a été
   **supprimée**, pas conservée en doublon (migration `004-migrate-client-to-many-to-many.yaml`,
   changesets `004-migrate-existing-client-garage-relations` puis `004-remove-garage-id-from-clients`).
   Il n'y a donc pas de rattachement « principal » résiduel qui trahirait le modèle.
2. `Client.user` est un `OneToOne` (`entity/Client.java:148-150`) et le portail résout le client par
   `clientRepository.findByUserId(principal.getId())`. **Un compte = un client, pas un client par
   atelier.** L'identité est déjà globale.
3. La réconciliation par e-mail fonctionne dans les deux sens. Un atelier qui crée un client déjà
   connu de la plateforme ne le duplique pas : il est rattaché (`service/ClientService.java:59-67`).
   Un automobiliste qui réserve chez un nouvel atelier voit le garage ajouté à son compte
   (`PublicController.java:348-353` → `ClientService.associateGarageToClient`, `service/ClientService.java:178-190`).

L'archivage par atelier est cohérent avec ce modèle : `client_archived_garages` (migration
`032-per-garage-client-archiving.yaml`) et un `NOT EXISTS` sur `archivedByGarages` dans les
requêtes (`repository/ClientRepository.java:21-23,29-31`). Un atelier archive pour sa propre vue
sans affecter les autres. C'est exactement le bon comportement.

#### Ce qui casse en premier quand on s'appuie dessus

**1. Le véhicule, lui, n'est pas partagé — il est dupliqué.**

`Vehicle` porte un `garage_id` **non nul** (`entity/Vehicle.java:71-73` ; migration
`001-create-tables.yaml`, colonne `garage_id` avec `nullable: false`). Un même véhicule chez deux
ateliers = **deux lignes**, deux historiques kilométriques, deux dates de contrôle technique, deux
échéances de révision. Le code le confirme à trois endroits :

- `PublicController.java:236-262` : réservation publique, `findByGarageAndPlate(garage.getId(), …)`
  puis création d'un nouveau `Vehicle` avec `.garage(garage)` si absent **de ce garage-là**.
- `ClientPortalController.java` (`resolveVehicle`) : même logique depuis le portail — le véhicule
  est recréé pour l'atelier cible.
- `ClientPortalController.java:161` : quand le client crée un véhicule depuis son espace, le garage
  est choisi par `client.getGarages().stream().findFirst()` — **le premier élément d'un `HashSet`**,
  c'est-à-dire un garage arbitraire et non déterministe. Le même défaut existe pour la demande de
  devis (`:1283`).

C'est l'ironie du dossier : le client est multi-atelier depuis la migration 004, mais son véhicule
ne l'est pas. Or dans une marketplace, **c'est le véhicule qui porte la valeur** (l'historique
d'entretien, l'argument de rétention).

**2. La déduplication par plaque est doublement bloquée.**

- Elle est **en mémoire** : `VehicleService.findByGarageAndPlate` charge
  `vehicleRepository.findByGarageId(garageId)` puis filtre en Java après normalisation
  (`service/VehicleService.java:116-124`). À l'échelle d'un atelier c'est acceptable ; à l'échelle
  de la plateforme, c'est un chargement de toute la table.
- Elle est **impossible en SQL** : la plaque est chiffrée en AES-256-GCM avec un **IV aléatoire par
  écriture** (`security/EncryptedStringConverter.java:72-73`, `new SecureRandom().nextBytes(iv)`).
  Deux enregistrements de `AA-123-BB` produisent deux ciphertexts différents. Aucun index d'égalité,
  aucune contrainte d'unicité, aucun `WHERE plate = ?` n'est possible. C'est un choix de sécurité
  correct, mais il ferme la porte à la dédup à l'échelle. Voir §4 (décision D4) pour la sortie.

**3. La même personne créée deux fois sans e-mail.** La réconciliation repose entièrement sur
l'e-mail (`ClientService.java:52-68`) — or `clients.email` est **nullable** (migration
`001-create-tables.yaml`, colonne `email` sans contrainte) et indexé **non unique** (migration
`041-consent-history-and-indexes.yaml`, `createIndex: idx_clients_email`). Un atelier qui saisit un
client au comptoir sans e-mail crée systématiquement un doublon. `findByPhone` existe dans le
repository (`repository/ClientRepository.java:73`) et est utilisée dans un autre chemin
(`ClientService.java:228-231`) mais pas dans `createClient`. Une marketplace a besoin d'une clé de
réconciliation stable : e-mail vérifié **ou** téléphone vérifié.

**4. La recherche de client est un scan complet de table.** `ClientService.findByEmail`
(`service/ClientService.java:171-175`) fait `clientRepository.findAll().stream().filter(...)`. Cette
méthode est appelée **à chaque confirmation de réservation publique**
(`PublicController.java:350`). À 100 000 clients, chaque réservation charge 100 000 entités JPA en
mémoire. `findByEmailAndGarageId` (`:165-169`) a le même défaut à l'échelle d'un atelier. Un
`findByEmailIgnoreCase` existe pourtant déjà, scopé garage
(`repository/ClientRepository.java:66`) : il manque simplement sa variante globale. **C'est le
correctif le moins cher et le plus rentable de tout cet audit.**

**5. Le RGPD n'est pas scopé.** `GdprService.anonymizeClient` (`service/GdprService.java:247`) est
global : il anonymise le `Client`, **supprime tous ses véhicules** (`vehicleRepository.findByClientId(clientId)`,
donc ceux de tous les ateliers), efface les photos d'inspection et anonymise les messages. Un client
qui exerce son droit à l'effacement chez l'atelier A efface aussi ses données chez l'atelier B — et
l'atelier B, qui est aujourd'hui **responsable de traitement** au sens du DPA, n'a rien demandé et
peut avoir des obligations de conservation comptable. Le virage marketplace rend ce point
bloquant, pas seulement inélégant.

**6. Le rôle `CLIENT` n'est pas un compte de plein exercice.** Deux constats :

- `GarageAccessValidator.hasAccess` (`security/GarageAccessValidator.java:17-24`) autorise si le
  rôle est `ADMIN` **ou** si `user.getGarage().getId()` correspond. Or `User.garage` est un
  `ManyToOne` **unique** (`entity/User.java:38-40`). Un `CLIENT` a `garage = null` : il n'a accès à
  **aucune** route scopée garage, ce qui est correct — mais confirme que le modèle de rôles est
  construit pour du personnel d'atelier, pas pour un utilisateur de plateforme.
- Surtout : **`POST /auth/register` crée un `User` sans créer de `Client`.**
  `controller/AuthController.java:57-83` appelle `authService.register(..., UserRole.CLIENT)`
  (`service/AuthService.java:46-64`) qui ne crée qu'une ligne `users`. Aucun `Client` n'est
  instancié. Or **tous** les endpoints du portail passent par `getClientByUser` →
  `clientRepository.findByUserId(...).orElseThrow(ResourceNotFoundException)`. Un automobiliste qui
  s'inscrit spontanément obtient donc un compte qui **404 sur chaque page de son espace**.

  Le seul chemin qui produit un compte fonctionnel est le tunnel de réservation
  (`PublicController.handleClientAuthentication`, `:366-441`) ou la création par un atelier
  (`ClientService.java:80-95`). Autrement dit : **aujourd'hui, on n'existe sur la plateforme que
  parce qu'un atelier vous y a fait entrer.** C'est l'exact inverse du modèle cible, et c'est un
  bug de production dès maintenant, indépendamment du virage marketplace.

**Ce qui manque.** Un véhicule possédé par le client et non par l'atelier ; une clé de dédup
requêtable ; un consentement de partage inter-ateliers ; un RGPD scopé ; une inscription
autoportante.

**Effort : L.** Ce qui le fait grossir : la migration de propriété du véhicule
(`vehicles.garage_id` nullable puis fusion des doublons existants) est irréversible en pratique et
touche ~14 endroits qui construisent un libellé véhicule, plus le PV de réception, les rappels CT et
révision, et l'historique unifié.

---

### 3.4 Brique 4 — Réservation et transaction encadrées

**Existant, et il est bon.** Le tunnel public (`front/src/app/public/booking/step-*` →
`PublicController.java:161-300`) enchaîne prestation, créneau, véhicule, coordonnées, OTP e-mail,
confirmation — sans compte préalable. Le hold, l'OTP haché, le `SERIALIZABLE` et le retry sont en
place. Un compte `CLIENT` est créé silencieusement à la première réservation, avec un mot de passe
aléatoire et un e-mail de première connexion (`PublicController.java:410-431`).

**Le parcours survit-il à un compte automobiliste persistant ? Oui, avec deux ajustements.**

L'OTP de réservation joue aujourd'hui deux rôles : il vérifie l'e-mail **et** il protège le créneau
contre les réservations fantômes. Avec un compte persistant, le premier rôle disparaît pour un
utilisateur connecté (son e-mail est déjà vérifié) mais le second demeure. La bonne conclusion est
donc : **garder l'OTP pour les visiteurs anonymes, le sauter pour les connectés** — et non le
supprimer. Le chemin « connecté » existe déjà :
`POST /client-portal/garages/{slug}/book` (`ClientPortalController.java:1181-1249`) réserve sans OTP.

Le magic link (`entity/MagicLink.java`, `PublicController.java:318`) reste utile : c'est le moyen
d'ouvrir un document (devis, facture) depuis un e-mail sans friction. Il ne remplace pas le compte,
il l'accompagne.

**Ce qui casse à l'échelle.**

- **`POST /client-portal/garages/{slug}/book` contourne deux gardes et un verrou.** Comparé au
  chemin public :
  - Il fait `garageRepository.findBySlug(slug)` **sans vérifier `garage.isActive()` ni le module
    `BOOKING`** (`:1190-1191`), alors que le chemin public passe par `resolveBookableGarage` qui
    vérifie les deux (`PublicController.java:69,85`). Un atelier désactivé par l'admin, ou qui a
    coupé la réservation, encaisse quand même des RDV depuis le portail. C'est exactement la faille
    corrigée en v0.48.0 sur les 7 routes publiques — mais l'endpoint portail a été oublié.
  - Il **rattache automatiquement** le client à n'importe quel atelier interrogé par slug
    (`:1194-1197`), sans confirmation.
  - Il appelle `appointmentService.createAppointment` **directement depuis une méthode déjà
    `@Transactional`** (`:1182` et `:1224`). C'est le piège documenté mot pour mot dans
    `BookingRetryService.java:16-20` : Spring rejoint la transaction existante et **ignore
    silencieusement le `SERIALIZABLE`**. Le chemin portail n'a donc pas la protection anti-double-
    réservation du chemin public, et il n'a pas non plus le retry.

  Ces trois points sont à corriger **avant** tout virage marketplace : le chemin portail est
  aujourd'hui la version dégradée du chemin public, alors qu'il deviendrait le chemin principal.

- **Le hold est mono-atelier.** Depuis un comparateur, il faut soit ne pas poser de hold à
  l'affichage, soit gérer l'abandon (voir §3.2).

- **Aucun acompte, aucun paiement.** `grep -rni "stripe\|mangopay\|payment_intent\|paypal"` sur
  l'ensemble des sources Java, TypeScript, XML, JSON et YAML du dépôt ne ramène **qu'une entrée de
  financement dans `front/package-lock.json`**. Il n'y a strictement aucune intégration de paiement.
  L'acompte facture (`Invoice.depositAmount`, migration `028`) est un enregistrement comptable
  a posteriori, pas un encaissement.

- **Pas de politique de no-show exploitée.** Le statut existe (`AppointmentStatus.NO_SHOW`) et est
  marquable après l'heure du créneau, mais rien ne s'en sert : ni score client, ni acompte
  conditionnel, ni limitation de réservation.

**Ce qui manque.** Fusion d'un client comptoir et d'un compte marketplace (aujourd'hui la seule clé
est l'e-mail, et elle n'est pas vérifiée à la création comptoir) ; e-mail et téléphone vérifiés ;
inscription autoportante qui crée réellement un `Client` ; politique d'annulation plateforme
distincte de celle de l'atelier ; acompte.

**Effort : M** pour le parcours et l'identité, **XL** si on inclut le paiement en ligne (voir §4,
décision D6 et §5).

---

### 3.5 Brique 5 — Confiance, avis, qualité de service

**Existant : rien.** `grep -rni "review\|rating\|avis\|notation"` sur
`back/src/main/java/com/monpetitatelier/entity/` ne ramène que des faux positifs
(`CreationTimestamp`, un commentaire sur le préavis d'annulation). Aucune table, aucun champ,
aucun endpoint. Le champ `Garage.certifications` (`entity/Garage.java:112-113`) est une chaîne
libre saisie par l'atelier lui-même : c'est de l'auto-déclaration, pas de la confiance vérifiée.

**Modèle minimum viable, et ses garde-fous.**

```
reviews
  id                uuid       primary key
  appointment_id    uuid       not null unique   -- un avis par RDV, jamais deux
  garage_id         uuid       not null          -- dénormalisé, pour l'agrégat et le tri
  client_id         uuid       not null
  rating            smallint   not null check (rating between 1 and 5)
  comment           text                          -- nullable : une note seule est valide
  status            text       not null           -- PENDING / PUBLISHED / REJECTED
  published_at      timestamptz
  reply_text        text                          -- droit de réponse de l'atelier
  reply_at          timestamptz
  reported_at       timestamptz                   -- signalement
  created_at / updated_at

  index (garage_id, status, published_at desc)
```

Règles, chacune adossée à un mécanisme existant :

- **Rattachement à un RDV réellement honoré.** L'invitation à déposer un avis n'est envoyée que
  pour un `Appointment` en statut `COMPLETED` — jamais `CANCELLED`, jamais `NO_SHOW`
  (`entity/enums/AppointmentStatus.java`). L'unicité sur `appointment_id` interdit
  mécaniquement le multi-dépôt et la ferme de faux avis : pour poster, il faut un RDV, donc un
  créneau réellement consommé chez l'atelier.
- **Fenêtre de dépôt de 30 jours** après la date de fin du RDV. Au-delà, le lien expire. Passer par
  le `MagicLink` existant (`entity/MagicLink.java`, avec `expiresAt` et `used`) plutôt que de
  construire un second mécanisme de jeton.
- **Envoi de l'invitation** : un `@Scheduled` de plus dans `ReminderScheduler`, protégé par
  ShedLock (migration `052`) et idempotent via `ReminderDedupService` (migration `051`,
  contrainte unique sur `reminder_history`) — le couple `REVIEW_INVITE` / `APPOINTMENT` s'insère
  dans le schéma existant sans rien inventer.
- **Modération asynchrone**, pas bloquante : publication immédiate, dépublication sur signalement
  ou sur détection. Une modération a priori tue le taux de dépôt, une modération absente tue la
  crédibilité.
- **Droit de réponse** de l'atelier, publié sous l'avis, sans possibilité de modifier l'avis.
- **Agrégat dénormalisé sur `garages`** : `rating_avg numeric(2,1)`, `rating_count int`,
  recalculés à chaque publication ou dépublication. **Sans cela, chaque recherche fait un `AVG()`
  et un `COUNT()` par atelier candidat** — le même défaut structurel que le calcul de créneaux
  décrit en §3.2, et pour la même raison.
- **RGPD.** Un avis est une donnée personnelle. L'anonymisation d'un client
  (`GdprService.anonymizeClient`) doit **conserver l'avis en détachant l'auteur** (`client_id` mis à
  null, affichage « Utilisateur supprimé ») et non le supprimer : supprimer les avis à chaque
  effacement de compte donnerait à n'importe qui le moyen d'effacer un avis négatif en fermant son
  compte. Ce comportement doit être écrit dans la politique de confidentialité.
- **Loyauté (art. L111-7-2 du code de la consommation, norme AFNOR NF Z74-501, contrôles DGCCRF).**
  Afficher des avis engage la plateforme sur : la date de publication et celle de l'expérience, le
  fait que les avis soient vérifiés et par quel procédé, l'existence ou non d'une contrepartie,
  les motifs de refus de publication, le délai de conservation, et **les critères de classement par
  défaut**. Cette dernière obligation est structurante : si le tri par défaut mêle note, distance et
  — le jour où le modèle économique l'exige — mise en avant payante, **il faut le dire
  explicitement sur la page de résultats**. Ce n'est pas une mention en bas de CGU.

**Ce qui manque : tout.** Mais le socle (RDV honoré, magic link, dédup de rappels, ShedLock) est
là, ce qui divise le travail par deux.

**Effort : M.** Ce qui le fait grossir : la modération et le traitement des signalements sont du
travail d'exploitation quotidien, pas du développement — c'est le coût récurrent, pas le coût
initial, qu'il faut budgéter.

---

### 3.6 Brique 6 — Économie à deux faces

**Existant : quasi rien, et il faut être clair là-dessus.**

- `Garage.subscriptionPlan` est un `String` libre (`entity/Garage.java:65-66`). Les seules valeurs
  écrites dans le code sont `"PRO"` et `"STARTER"`, par le seeder (`config/DataSeeder.java:162,179,197`)
  et par l'approbation d'une demande d'atelier (`controller/AdminController.java:565`). Il est lu
  pour être affiché (`AdminController.java:625,643`, `GarageController.java:189`) et **jamais pour
  décider quoi que ce soit**. Il n'y a **aucun moteur d'abonnement** : ni période, ni échéance, ni
  état (actif / impayé / résilié), ni facture émise à l'atelier.
- **Aucun paiement en ligne nulle part** dans le dépôt (voir §3.4).
- Le seul mécanisme qui ressemble à une offre commerciale est le **système de modules** :
  `GarageModuleEntity` (`entity/GarageModuleEntity.java:10-35`, migration `046`), l'annotation
  `@RequiresModule` et l'`ModuleAccessInterceptor` qui renvoie 403 si le module est coupé.

**Le système de modules est-il un embryon de facturation à l'usage ? À moitié.**

Ce qu'il a : le découplage droit d'accès / atelier, la persistance (`enabled`, `enabled_at`),
l'interception HTTP, et une interface d'administration par atelier.

Ce qu'il n'a pas : **aucune notion de prix**, aucun état de paiement, aucun historique de
souscription (seul `enabled_at` est écrit, et il est écrasé à chaque réactivation —
`GarageModuleService.java:59-61`), aucune date de fin, aucune facturation. Et il n'a **pas de
cache** : `isModuleEnabled` (`:35-38`) fait un `exists` en base à chaque appel, donc à chaque
requête interceptée. C'est indolore avec 3 ateliers ; c'est une requête supplémentaire sur chaque
requête HTTP à 500.

C'est donc **un bon squelette de droits d'accès, pas un début de facturation**. Le transformer
demande une table `garage_subscriptions` (plan, prix, période, statut, date de prochaine échéance)
et un prestataire de paiement.

**Ce qui manque.** Tout le back-office marketplace : facturation des ateliers, suivi des leads
générés, attribution (quel RDV vient de la plateforme et lequel du site propre de l'atelier),
tableau de bord d'acquisition, gestion des litiges.

**Le suivi des leads est le prérequis oublié.** Aujourd'hui, `Appointment` ne porte **aucune trace
de son origine** (`entity/Appointment.java:22-63` : pas de champ `source`, `channel` ou `referrer`).
Impossible de distinguer un RDV pris depuis la fiche marketplace d'un RDV saisi au comptoir. Or
c'est la donnée qui conditionne **tout** modèle à la commission ou au lead payant, et c'est aussi la
seule preuve qu'on puisse opposer à un atelier qui conteste sa facture. Un champ
`appointments.source` (enum `MARKETPLACE` / `GARAGE_PAGE` / `BACKOFFICE` / `PORTAL`) est une
migration d'une heure — mais **elle doit être posée avant le premier RDV marketplace**, sinon
l'historique est perdu et il n'y a plus de référence pour mesurer quoi que ce soit. C'est la
décision la moins chère et la plus rentable de tout cet audit.

**Effort : XL** avec paiement, **S** pour le suivi de leads seul.

---

## 4. Impacts d'architecture structurants

Sept décisions coûteuses ou irréversibles. Elles sont ordonnées par coût du report croissant.

### D1 — Propriété du véhicule

**Options.**
- (a) *Statu quo* : `vehicles.garage_id NOT NULL`, un véhicule par atelier.
- (b) *Véhicule global* : `garage_id` supprimé, `vehicles` rattaché au seul `client_id`, chaque
  atelier voyant les véhicules des clients qui lui sont rattachés.
- (c) *Véhicule global + liaison* : `vehicles` rattaché au client, plus une table
  `vehicle_garages` portant les données propres à chaque atelier (kilométrage relevé, prochaine
  révision selon **son** plan d'entretien, notes internes).

**Recommandation : (c).** L'option (b) paraît simple mais fusionne des données qui ne sont
légitimement pas partagées : les notes internes de l'atelier A n'ont pas à être lisibles par
l'atelier B, et `nextServiceDate` dépend du plan d'entretien de l'atelier qui l'a posée. L'option
(c) fait du véhicule un objet du client (marque, modèle, VIN, plaque, année, type) et laisse à
chaque atelier son point de vue.

**Coût du report : très élevé et croissant.** Chaque jour d'exploitation multi-atelier crée des
doublons qu'il faudra fusionner à la main. Et la fusion est bloquée par D4 : sans clé de
rapprochement requêtable, on ne peut même pas identifier les doublons automatiquement.

### D2 — Nature du compte automobiliste

**Options.**
- (a) *Statu quo* : le compte naît d'une réservation ou de la saisie d'un atelier.
- (b) *Compte de plein exercice* : `POST /auth/register` crée le `User` **et** le `Client`, avec
  e-mail vérifié ; le rattachement à un atelier devient une conséquence de la réservation, pas une
  condition d'existence.

**Recommandation : (b), et immédiatement** — le bug actuel (compte inscrit → 404 sur tout le
portail, §3.3 point 6) existe déjà en production et n'a rien à voir avec la marketplace.

**Coût du report : faible techniquement** (une dizaine de lignes dans `AuthController.register`),
**élevé en produit** : tant que le compte dépend d'un atelier, il n'y a pas d'automobiliste sur la
plateforme, donc pas de marketplace.

### D3 — Scoping des données inter-ateliers

La question posée : *que voit l'atelier B de l'historique fait chez l'atelier A ?*

**Le code ne tranche pas cette question aujourd'hui, parce qu'elle ne se pose pas encore** — chaque
atelier ne voit que ses propres OR, devis et factures via `findByIdAndGarageId`. Il faut donc la
décider, elle n'a pas de réponse implicite à extraire.

**Recommandation.** Trois cercles, du plus au moins ouvert :
1. **Le véhicule** (identité, kilométrage, échéances CT/révision) : partagé par défaut entre les
   ateliers rattachés au client. C'est la valeur du compte unique.
2. **L'historique d'intervention** (« vidange faite le 12/03 chez un autre atelier ») : partagé
   **sur consentement explicite du client**, révocable, avec granularité par atelier. Le socle
   existe : les consentements granulaires (`entity/Client.java:92-126`) et `ConsentHistory` avec IP
   et user-agent (migration `041`) sont exactement le bon endroit pour ajouter un
   `historySharingConsent`.
3. **Les documents comptables** (devis, factures, OR détaillés) : **jamais partagés**. Ils
   contiennent les prix de l'atelier A, dont la divulgation à l'atelier B est un problème
   concurrentiel autant que juridique.

**Qui décide : le client**, pas l'atelier. C'est la conséquence directe du changement de statut
RGPD (§5).

**Coût du report : moyen.** Le décider tard n'invalide pas le schéma, mais chaque écran construit
entre-temps devra être repris.

### D4 — Indexation d'une donnée chiffrée (plaque, VIN)

**Le problème.** L'IV aléatoire (`EncryptedStringConverter.java:72-73`) rend le ciphertext
non déterministe. Aucune recherche, aucune dédup, aucune contrainte d'unicité à l'échelle de la
plateforme. La dédup actuelle charge toute la table en mémoire (`VehicleService.java:116-124`).

**Options.**

| Option | Principe | Sécurité | Verdict |
|---|---|---|---|
| Chiffrement déterministe (IV dérivé de la valeur) | Même plaque → même ciphertext | **Mauvais.** Révèle la fréquence, et le domaine des plaques est petit : le format SIV `AA-123-AA` fait ~2,7 × 10⁸ combinaisons, énumérables hors ligne avec la seule clé | À écarter |
| Colonne HMAC-SHA256 en clair d'index | `plate_hash = HMAC(pepper, normalize(plate))`, colonne indexée, ciphertext conservé pour la valeur | Fuite d'égalité (on sait que deux lignes portent la même plaque, sans savoir laquelle). Résistant à l'énumération **tant que le pepper reste hors base** | **Recommandé** |
| Recherche hors base (index chiffré dédié) | Moteur séparé | Coût opérationnel disproportionné pour ce besoin | À écarter |

**Recommandation : HMAC-SHA256 avec un pepper global**, stocké **hors de la base** — même mode de
distribution que `FIELD_ENCRYPTION_KEY` aujourd'hui (variable d'environnement / secret monté), et
avec les mêmes garde-fous de démarrage que ceux déjà en place (contrôle `[0-9a-fA-F]{64}`,
`EncryptedStringConverter.java:47-53`, et échec au démarrage en profil `prod`).

**Coût de sécurité, énoncé sans détour :** si le pepper fuit **avec** un dump de base, l'attaquant
retrouve toutes les plaques par énumération (quelques minutes sur GPU). C'est un cran en dessous de
l'état actuel. C'est le prix à payer pour une dédup à l'échelle, et c'est un prix acceptable **à
condition** que le pepper ne soit jamais stocké dans la même base ni dans le même dépôt — la
discipline est déjà en place pour la clé de chiffrement.

**Ce que le code ne permet pas de trancher :** le volume actuel de véhicules en production. Si la
base est encore petite (quelques milliers), la migration (déchiffrer, normaliser, calculer le HMAC,
écrire) se fait en une passe applicative sans fenêtre de maintenance. Il faudrait connaître ce
volume pour dimensionner l'opération — l'information n'est pas dans le dépôt.

**Coût du report : très élevé.** C'est le prérequis de D1. Sans clé de rapprochement, la fusion des
doublons de véhicules devient un travail manuel.

### D5 — Rendu serveur des pages publiques

**Options.**
- (a) *SSR complet* (Angular SSR / `@angular/ssr`) : rendu serveur pour toute l'application. Change
  le mode de déploiement (fonction serverless Vercel au lieu d'un hébergement statique), impose de
  vérifier chaque accès à `document`/`window` dans ~30 composants — le composant de fiche atelier en
  utilise déjà (`garage-page.component.ts` injecte `DOCUMENT` et manipule `document.location.href`
  et un `<script>` JSON-LD).
- (b) *Prerender ciblé* des seules routes publiques (`/`, `/garage/:slug`, la future recherche,
  les pages légales), généré au build à partir de la liste des ateliers. L'application connectée
  reste une SPA pure.
- (c) *Site public séparé* (générateur statique ou Next.js sur un sous-domaine ou un chemin dédié)
  consommant l'API existante, avec renvoi vers l'application pour le tunnel de réservation.

**Recommandation : (b) d'abord, (c) si le référencement devient le cœur du métier.** Le prerender
donne 80 % du bénéfice pour 20 % du coût et ne touche pas à l'application connectée. Sa limite
connue : les pages sont figées au build, il faut donc redéployer quand un atelier rejoint la
plateforme ou modifie sa fiche — acceptable jusqu'à quelques centaines d'ateliers, avec un
déploiement nocturne automatique.

**Coût du report : élevé mais linéaire.** Le référencement local se construit sur des mois. Chaque
mois sans page indexable est un mois d'ancienneté perdu, mais rien ne devient irrécupérable.

### D6 — Paiement et statut réglementaire

**Le seuil à ne pas franchir par inadvertance :** dès que la plateforme **encaisse pour le compte
de l'atelier**, elle exerce un service de paiement. Trois postures, et il faut choisir en
connaissance de cause.

| Posture | Ce que ça implique | Effort |
|---|---|---|
| **Pas d'encaissement** : la plateforme met en relation, le client paie l'atelier directement | Aucune obligation DSP2. Le revenu vient de l'abonnement ou du lead payant. **C'est le modèle iDGARAGES / Vroomly historique** | 0 |
| **Encaissement via un tiers agréé** (Stripe Connect, Mangopay) : les fonds ne transitent jamais par les comptes de l'éditeur | Le prestataire porte l'agrément. Restent à la charge de l'éditeur : le **KYC/KYB de chaque atelier** (SIRET, Kbis, IBAN, bénéficiaire effectif — refait à chaque changement), le séquestre jusqu'à la prestation, les remboursements, la gestion des litiges et des impayés, et la facturation de la commission | **XL** |
| **Encaissement en propre** | Statut d'établissement de paiement ou d'agent de PSP, avec l'agrément ACPR correspondant | Hors de portée d'un développeur solo |

**Recommandation : posture 1 en phase 1 et 2 ; posture 2 seulement si l'acompte s'avère
indispensable pour tenir le no-show** — et c'est une hypothèse à **mesurer** avant de la financer
(§8).

Ce qui est systématiquement sous-estimé dans la posture 2 : ce n'est pas l'intégration technique
(quelques jours avec Stripe Connect), c'est **l'onboarding KYB de chaque atelier**. Un atelier qui
n'a pas terminé son KYB ne peut pas être payé ; il faut donc un tunnel d'onboarding, des relances,
un état « en attente de vérification », et un support pour les rejets. C'est du travail de back-
office continu, et c'est ce qui fait passer l'effort de M à XL.

**Coût du report : faible.** C'est la seule décision de cette liste qu'il est **sain** de reporter :
la reporter est même la recommandation.

### D7 — Rate limiting et état partagé entre instances

`RateLimitingFilter` maintient sa fenêtre glissante dans une `ConcurrentHashMap` d'instance
(`security/RateLimitingFilter.java:35`). Il **ne tient pas sur plusieurs instances** : avec 3
répliques, la limite effective est triplée. Tant que le déploiement est mono-instance
(`docker-compose.yml`, un seul service `backend`), c'est correct. Le jour où le trafic public impose
de scaler horizontalement, la limite devient décorative — et c'est précisément le jour où elle sert.

**Recommandation.** Ne rien changer tant que le déploiement reste mono-instance. Le jour du scale
horizontal : soit déplacer la limite au niveau de l'edge (Vercel, Cloudflare, reverse proxy), soit
introduire un compteur partagé. La première option est la moins coûteuse et n'ajoute pas de
dépendance d'infrastructure.

**Coût du report : nul jusqu'au scale, immédiat au moment du scale.** À noter dans le runbook, pas à
traiter maintenant.

---

## 5. Conformité et juridique

| Obligation | Déclencheur | État actuel | Action |
|---|---|---|---|
| **Statut de responsable de traitement** pour les données automobilistes | Dès que le compte automobiliste existe indépendamment d'un atelier | Éditeur positionné en **sous-traitant** (`front/src/app/public/legal/dpa.component.html` §5 : « ne traiter les données que sur instruction documentée du Responsable du traitement ») | Nouvelle politique de confidentialité **côté automobiliste**, registre des traitements en tant que responsable, base légale de chaque traitement. Le DPA actuel **reste valable** pour la partie logiciel de gestion : il faut deux régimes coexistants, pas un remplacement |
| **Base légale du partage inter-ateliers** | Premier affichage à l'atelier B d'une donnée saisie chez A | Inexistante. `GdprService.anonymizeClient` (`service/GdprService.java:247`) est global, sans notion de portée | Consentement explicite, granulaire par atelier, révocable, journalisé — s'appuyer sur `ConsentHistory` (migration `041`) qui capture déjà IP et user-agent |
| **Droit à l'effacement d'un compte multi-atelier** | Première demande d'effacement d'un client rattaché à 2 ateliers | Effacement global : anonymise le client et **supprime tous ses véhicules**, chez tous les ateliers (`GdprService.java:247-275`) | Scoper l'effacement : rompre le lien avec la plateforme et avec les ateliers sans obligation de conservation, tout en préservant ce que la loi impose de conserver (factures : L123-22 du code de commerce, 10 ans — déjà protégé par le `@PreRemove` sur `Invoice`) |
| **Opérateur de plateforme en ligne** (art. L111-7 code de la consommation) | Mise en ligne du classement d'ateliers | Inexistant | Page dédiée aux critères de classement, accessible depuis les résultats de recherche. Si mise en avant payante : signalement explicite **sur chaque résultat concerné**, pas seulement dans les CGU |
| **Loyauté des avis** (art. L111-7-2, NF Z74-501) | Premier avis affiché | Inexistant | Publier : procédé de vérification (ici : adossement à un RDV `COMPLETED`), date de l'expérience et date de publication, motifs de refus, durée de conservation, absence de contrepartie |
| **CGU distinctes automobiliste / atelier** | Ouverture des comptes automobilistes | Un seul jeu de CGU, côté atelier (`front/src/app/public/legal/cgu.component.html`) | Deux contrats : conditions d'utilisation automobiliste (gratuité, rôle d'intermédiaire, responsabilité de la prestation qui incombe à l'atelier) et contrat d'intermédiation atelier (commission ou abonnement, obligations de tenue d'agenda, engagement de réponse) |
| **Contrat d'intermédiation / apporteur d'affaires** | Premier euro de commission | Inexistant | Rédaction. Point à trancher avec un conseil : la facturation d'une commission sur une prestation d'entretien n'est pas la même chose qu'un lead payant, ni fiscalement ni contractuellement |
| **Médiation de la consommation** (art. L616-1) | La plateforme devient elle-même professionnel vis-à-vis de l'automobiliste | Traité **côté atelier** : `Garage.mediatorName` / `mediatorUrl` (`entity/Garage.java:84-89`, migration `054`), exigé à la finalisation d'une facture depuis la v0.49.0 | L'éditeur doit désigner **son propre** médiateur pour la relation plateforme ↔ automobiliste, distinct de celui de chaque atelier |
| **Vérification de l'identité des ateliers** | Publication d'une fiche publique | Aucune : `createGarageFromWorkshopRequest` (`controller/AdminController.java:540-570`) crée un garage `active(true)` **sans SIRET, sans adresse, sans code postal** — `WorkshopCreationRequest` ne collecte que nom, contact, e-mail, téléphone, ville et message (`entity/WorkshopCreationRequest.java:19-45`) | Contrôle SIRET (API Sirene/INSEE, gratuite), vérification de l'adresse, et **fiche non publiée tant que la vérification n'est pas passée**. Aujourd'hui la fiche est publique dès l'approbation |
| **Prospection des ateliers** | Premier e-mail de démarchage | Non traité (le dispositif de désinscription existant, v0.53.0, vise les clients des ateliers) | La prospection B2B relève de l'intérêt légitime, mais impose l'information et l'opposition. Registre séparé de celui des clients d'atelier |
| **Régime DSP2** | Encaissement pour compte de tiers | Sans objet aujourd'hui (aucune ligne de paiement dans le dépôt) | Ne pas franchir ce seuil sans avoir arbitré D6 (§4) |

Deux points en suspens depuis l'audit précédent et qui deviennent bloquants ici, pas seulement
« à faire » : le **nom et l'adresse de l'hébergeur backend** (placeholder explicite dans le DPA
§6 : « [Nom et adresse de l'hébergeur à compléter avant mise en production] ») et les **mentions
légales de l'éditeur**. Une plateforme qui héberge des avis et classe des professionnels sans
mentions légales complètes est en infraction visible dès la première page.

---

## 6. Modèle économique

Trois scénarios. Les hypothèses de volume sont des ordres de grandeur à valider, pas des
projections.

### Scénario A — Abonnement enrichi (« la marketplace comme fonctionnalité du SaaS »)

L'atelier paie son abonnement logiciel ; la présence dans l'annuaire et la réception de RDV
entrants sont incluses, ou constituent un palier supérieur.

**Ce que ça exige techniquement.** Un vrai moteur d'abonnement, qui n'existe pas
(`subscriptionPlan` est un `String` décoratif, §3.6) : table `garage_subscriptions` avec plan,
prix, période, statut et échéance ; prélèvement récurrent (Stripe Billing suffit, pas besoin de
Connect) ; suspension automatique à l'impayé. **Le système de modules existant est le point d'appui
naturel** : `GarageModuleEntity` + `@RequiresModule` savent déjà couper un accès par atelier ; il
suffit d'y brancher l'état de l'abonnement plutôt qu'un interrupteur manuel.

**Avantages.** Aucun encaissement pour compte de tiers, donc aucune question DSP2. Revenu
prévisible. Aligné avec ce que les ateliers achètent déjà.

**Inconvénient.** Le revenu ne croît pas avec le volume de mises en relation. Si la marketplace
marche, on ne capte pas la valeur créée.

**Effort : M.**

### Scénario B — Lead payant

L'atelier paie par RDV entrant provenant de la plateforme (forfait par lead, ou palier mensuel de
volume).

**Ce que ça exige.** Le **suivi d'origine des RDV** (§3.6) : `appointments.source`, non négociable
et à poser avant le premier RDV marketplace. Plus une définition contractuelle de ce qu'est un lead
facturable (un RDV `CONFIRMED` ? honoré, c'est-à-dire `COMPLETED` ? un `NO_SHOW` est-il facturé ?),
un tableau de bord atelier montrant les leads du mois, et une procédure de contestation. Pas
d'encaissement pour compte de tiers : la plateforme facture son propre service.

**Avantages.** Revenu proportionnel à la valeur créée, sans question réglementaire de paiement.
Argument commercial facile : l'atelier ne paie que ce qu'il reçoit.

**Inconvénient.** **La désintermédiation devient un vrai sujet** — voir plus bas.

**Effort : M** (S pour le suivi de leads, M pour la facturation et la contestation).

### Scénario C — Commission sur la prestation payée en ligne

**Ce que ça exige.** Tout le scénario B, plus le paiement en ligne : Stripe Connect ou Mangopay,
KYB de chaque atelier, séquestre jusqu'à la prestation, remboursements, litiges (D6, §4).

**Le point qui tue ce scénario dans ce secteur :** le montant réel d'une intervention automobile
**n'est pas connu à la réservation**. On réserve « une révision », on repart avec une révision plus
deux plaquettes et un flexible. Un paiement en ligne au moment de la réservation ne peut donc porter
que sur un **acompte**, jamais sur la prestation. Et une commission sur un acompte de 30 € ne
finance pas un dispositif KYB. C'est ce qui distingue structurellement ce métier de la coiffure ou
de la restauration, où Treatwell et consorts encaissent le montant total.

**Effort : XL.**

### Recommandation

**Scénario A pour amorcer, avec le suivi d'origine des RDV posé dès maintenant (composant du
scénario B), et bascule vers B quand le volume de leads le justifie.**

Raisons :
1. Le scénario A capitalise sur le seul actif réel — les ateliers sont déjà là et paient déjà. Il
   ne demande aucune adhésion nouvelle.
2. `appointments.source` coûte une heure aujourd'hui et devient impossible à rattraper demain
   (§3.6). Le poser tout de suite laisse le scénario B ouvert **sans le financer**.
3. Le scénario C ne doit pas être financé avant d'avoir mesuré que le no-show est réellement un
   problème et que l'acompte le résout — l'acompte étant la seule justification économique du
   paiement en ligne dans ce métier.

### Désintermédiation : est-ce grave ici ?

**Moins que dans la plupart des marketplaces, et cela vaut la peine d'être compris précisément.**

Rien n'empêche techniquement un atelier et un client, une fois en relation, de se rappeler
directement — l'atelier voit le téléphone et l'e-mail du client dès le premier RDV, et c'est
normal : il en a besoin pour travailler.

Mais l'entretien automobile est un achat **peu fréquent et peu fidélisant** (1 à 3 visites par an,
avec un arbitrage prix qui revient à chaque fois). L'automobiliste revient sur un comparateur pour
la visite suivante s'il y trouve un avantage — exactement comme il rouvre un comparateur d'hôtels
alors qu'il connaît déjà l'hôtel. Le vrai risque n'est donc pas la désintermédiation d'un client
capté, c'est de ne jamais capter le premier.

Conséquence sur le modèle : cela **disqualifie la commission sur toute prestation ultérieure** (elle
serait invérifiable et perçue comme un péage), et cela **valide le lead payant** — on facture la
mise en relation initiale, mesurable et incontestable via `appointments.source`, et on n'essaie pas
de percevoir sur la relation qui suit.

---

## 7. Chiffrage et séquencement

Estimations en semaines-homme pour un développeur seul connaissant le code. Elles **excluent** la
rédaction juridique (un conseil externe est nécessaire pour les CGU, le contrat d'intermédiation et
la politique de confidentialité) et le travail commercial de recrutement d'ateliers.

### Phase 1 — Marketplace vitrine (~12 semaines-homme)

**Périmètre.**

| Lot | Contenu | Effort |
|---|---|---|
| Correctifs préalables | `AuthController.register` crée un `Client` (D2) ; `findByEmail` en SQL au lieu de `findAll()` en mémoire ; `bookAppointment` du portail : gardes `active` + module `BOOKING` + passage par `BookingRetryService` ; suppression des `getGarages().findFirst()` sur `HashSet` | 1 |
| `appointments.source` | Enum d'origine + renseignement sur les 4 chemins de création | 0,5 |
| Géocodage | Colonnes `latitude`/`longitude`, géocodage à la création et au changement d'adresse, rattrapage de l'existant | 1,5 |
| Recherche publique | `GET /public/search` : non authentifié, paginé, filtré (`active`, module `BOOKING`, type, rayon), trié par distance | 2 |
| Taxonomie de prestations | Référentiel de catégories + rattachement des `garage_services` existants (les ateliers doivent classer leur catalogue) | 1,5 |
| Front recherche | Page de résultats, carte, filtres, fiche enrichie | 2,5 |
| SEO | Prerender des routes publiques (D5, option b), génération du sitemap, correction du `robots.txt` | 2 |
| Vérification SIRET | Appel API Sirene à l'approbation, fiche non publiée tant que non vérifiée | 1 |

**Ce qui devient testable.** Le trafic organique et le taux de clic sur les fiches. C'est-à-dire :
*est-ce que quelqu'un cherche un garage sur cette plateforme ?*

**Critère de passage à la phase 2.** Un volume de recherches non nul et croissant depuis
l'acquisition organique **sur une zone unique**, avec un taux de clic vers la réservation
supérieur à ~10 %. Si le trafic ne vient pas, la phase 2 n'a pas d'objet — la phase 2 augmente la
conversion d'un trafic qui n'existerait pas.

### Phase 2 — Marketplace transactionnelle (~22 semaines-homme)

**Périmètre.**

| Lot | Contenu | Effort |
|---|---|---|
| Index de créneaux | Table `garage_slot_index`, invalidation sur tous les chemins d'écriture, recalcul ShedLock (§3.2) | 4 |
| Disponibilité comparée | Recherche multi-ateliers avec créneaux affichés côte à côte, réservation depuis les résultats | 2,5 |
| Véhicule global | Migration D1 option (c), fusion des doublons, reprise des ~14 usages du libellé véhicule | 4 |
| Index HMAC de plaque | D4 : colonne, migration, bascule de la dédup en SQL | 1,5 |
| Compte automobiliste | E-mail et téléphone vérifiés, fusion compte comptoir / compte marketplace, parcours d'inscription autonome | 3 |
| Avis | Modèle §3.5, invitation post-RDV, modération, droit de réponse, agrégat dénormalisé, page de transparence du classement | 4 |
| RGPD scopé | Consentement de partage inter-ateliers, effacement scopé (§5) | 2 |
| Politique de no-show | Score client sur `NO_SHOW`, politique d'annulation plateforme | 1 |

**Ce qui devient testable.** Le taux de conversion recherche → RDV honoré, et le no-show réel.
C'est-à-dire : *la mise en relation produit-elle de la valeur mesurable pour l'atelier ?*

**Critère de passage à la phase 3.** Un volume de RDV marketplace suffisant pour qu'un atelier
accepte de payer pour les recevoir — et la preuve, par `appointments.source`, qu'ils ne seraient pas
venus autrement.

### Phase 3 — Plateforme (~32 semaines-homme)

**Périmètre.** Moteur d'abonnement ou facturation des leads ; back-office marketplace (tableau de
bord d'acquisition, suivi des leads par atelier, contestation, litiges) ; support à deux faces ;
mise en avant payante et transparence associée ; et **seulement si la phase 2 a démontré que le
no-show le justifie** : acompte en ligne via Stripe Connect, KYB des ateliers, séquestre,
remboursements (D6).

**Ce qui devient testable.** Le modèle économique lui-même.

---

## 8. Le chemin le moins cher pour valider l'hypothèse

**Objectif : savoir en 6 à 8 semaines si des automobilistes cherchent un garage sur cette
plateforme.** L'hypothèse à tester n'est pas « sait-on construire une marketplace » (oui) mais
« existe-t-il une demande captable ».

### Ce qu'il faut construire

1. **Les correctifs préalables** (1 semaine). `register` qui crée un `Client`, `findByEmail` en SQL,
   les gardes manquantes sur `bookAppointment`, `appointments.source`. Ce lot est de toute façon à
   faire : il corrige des bugs de production existants.
2. **Une page de recherche sur une seule zone** (2 semaines). Latitude/longitude sur `garages`,
   géocodage manuel des ateliers de la zone (à 20 ateliers, un fichier CSV suffit — pas besoin
   d'intégrer un fournisseur de géocodage), `GET /public/search` avec rayon et type de véhicule,
   page de résultats listant les ateliers par distance.
3. **Le prochain créneau disponible par atelier, en lecture directe** (1 semaine). Sans index
   précalculé : appeler `getAvailableSlots` sur les 7 prochains jours pour les ateliers affichés,
   en limitant à 10 résultats par page. À 10 ateliers × 7 jours c'est ~2 500 requêtes par
   recherche — **c'est mauvais, et c'est acceptable en validation** : ce sera lent, mais on saura
   si quelqu'un clique avant d'avoir payé le prix de l'index. Mettre une trace de durée pour
   confirmer que le sujet est réel.
4. **Le prerender des pages publiques + le sitemap** (2 semaines). C'est le seul lot vraiment
   incompressible : sans indexation, aucun trafic organique, donc aucune mesure possible. Tout
   trafic payant fausserait le test.
5. **La mesure** (0,5 semaine). Recherches, filtres utilisés, clics sur fiche, clics « Réserver »,
   RDV créés avec `source = MARKETPLACE`. Sans cet instrument, les 6 semaines sont perdues.

**Total : ~6,5 semaines-homme.**

### Ce qu'il ne faut surtout pas construire

- **Pas de paiement, pas d'acompte.** Aucune information n'en sortira avant qu'il y ait du volume.
- **Pas d'avis.** Sans RDV honorés en volume, la page reste vide et donne un signal de plateforme
  morte — pire que pas d'avis du tout.
- **Pas de migration du véhicule global (D1).** C'est un chantier de 4 semaines qui n'a aucun effet
  sur la question posée. Il devient nécessaire quand un même automobiliste utilise deux ateliers de
  la plateforme — ce qui n'arrivera pas dans les 8 premières semaines.
- **Pas d'index HMAC (D4).** Même raison.
- **Pas de `garage_slot_index`.** L'optimisation prématurée classique : elle coûte 4 semaines pour
  rendre rapide une page que personne n'a encore visitée.
- **Pas de refonte du modèle de rôles ni du back-office marketplace.**
- **Pas de compte automobiliste enrichi.** Le tunnel de réservation OTP existant suffit : il crée
  déjà un compte.
- **Pas d'extension géographique.** Une zone, densément couverte. Voir §9.

Autrement dit : on construit **la découverte et sa mesure**, et on branche le résultat sur le tunnel
de réservation qui existe déjà. Tout le reste attend une réponse.

---

## 9. Risques et signaux d'arrêt

### Le risque principal : la densité, pas le produit

Une marketplace de proximité ne se juge pas au nombre d'ateliers, mais au nombre d'ateliers **dans
le rayon de recherche d'un utilisateur donné**. Vingt ateliers répartis sur toute la France, c'est
zéro marketplace : chaque recherche renvoie zéro ou un résultat, donc aucune comparaison possible,
donc aucune raison de revenir. Vingt ateliers sur une agglomération, c'est un produit.

**Seuil de départ raisonnable : 15 à 25 ateliers actifs dans un rayon de 20 km**, avec agenda
réellement tenu à jour. Cette dernière condition est aussi importante que la première : un atelier
présent mais dont les disponibilités sont fausses est **pire qu'un atelier absent**, parce qu'il
produit une déception attribuée à la plateforme.

C'est le point où la séquence « SaaS d'abord » peut échouer alors même qu'elle est la bonne
stratégie : si la base de garages clients est géographiquement dispersée, elle ne donne aucune
densité exploitable, et l'avantage d'amorçage supposé n'existe pas. **Ce que le dépôt ne permet pas
de savoir : la répartition géographique réelle des ateliers en production.** C'est la première
donnée à vérifier avant d'engager quoi que ce soit — avant même la phase 1. Si les ateliers actifs
sont dispersés sur dix départements, la question n'est pas « comment construire la marketplace »
mais « faut-il d'abord vendre le SaaS sur une seule zone ».

### Signaux d'arrêt

À observer pendant la phase 1. Chacun devrait faire renoncer, ou au minimum arrêter la dépense :

1. **Moins de 15 ateliers dans la zone de départ, ou agendas non tenus.** Vérifiable avant d'écrire
   une ligne : compter les ateliers actifs avec au moins une `Availability` active et des RDV
   récents. Si le compte n'y est pas, tout le reste est prématuré.
2. **Le trafic organique ne décolle pas après 3 mois de pages indexées.** Le référencement local est
   lent mais pas invisible : au bout d'un trimestre, on doit voir des impressions sur « garage +
   ville ». Zéro impression signifie que la concurrence (Google Business Profile, les annuaires
   installés) occupe tout l'espace et qu'il faudrait acheter le trafic — ce qui change le modèle
   économique du tout au tout.
3. **Les visiteurs cherchent mais ne réservent pas** (taux de clic vers la réservation < 5 %). Le
   diagnostic est alors soit un manque de choix (retour au signal 1), soit un manque de confiance —
   et la confiance se construit avec des avis, donc avec du volume qu'on n'a pas. C'est un cercle
   qui ne se casse pas par le développement.
4. **Les ateliers refusent les RDV entrants ou ne les honorent pas.** Un atelier qui ne veut pas de
   client nouveau ne se convertira pas en payant. Mesurable directement : taux de passage
   `PENDING` → `CONFIRMED` sur les RDV `source = MARKETPLACE`, comparé aux autres.
5. **Le RDV marketplace ne remplace pas un RDV téléphonique, il le déplace.** Si le volume total de
   RDV d'un atelier n'augmente pas alors que sa part marketplace croît, la plateforme ne crée
   aucune valeur — elle change juste le canal. Aucun atelier ne paiera pour cela, et c'est
   l'échec le plus difficile à voir parce que les métriques de la plateforme, elles, montent.
6. **Le temps de support par atelier dépasse la marge par atelier.** Une marketplace, c'est un
   support à deux faces. À un développeur seul, ce coût plafonne le nombre d'ateliers bien avant
   la technique.

### Le risque le moins visible

Construire la marketplace **dégrade le SaaS**. Les six briques ajoutent des objets, des écrans, des
questions de scoping et de conformité au produit qui, lui, fonctionne et se vend. Un développeur
seul qui passe six mois sur la marketplace ne fait pas les vagues 2 et 3 identifiées dans l'audit
précédent (N+1 sur les listes de devis et factures, pagination des véhicules, vue journée, référence
pièce, révision de devis, multi-établissement). Si la marketplace échoue et que le SaaS a pris six
mois de retard, la perte est double.

**La formulation honnête du choix : ce n'est pas « le SaaS ou la marketplace », c'est « six mois de
SaaS contre un pari sur la densité ». Et la densité, elle, se vérifie en une journée avec une
requête SQL sur la base de production — avant d'engager quoi que ce soit.**

---

## 10. Ce que cet audit ne peut pas trancher

Trois questions n'ont pas de réponse dans le code, et il serait malhonnête d'en inventer une :

1. **La répartition géographique et le nombre d'ateliers réellement actifs en production.** C'est
   la donnée la plus déterminante de tout ce document (§9). Elle s'obtient par une requête sur la
   base de production : ateliers `active = true`, module `BOOKING` activé, au moins une
   `Availability` active, au moins un RDV dans les 30 derniers jours, groupés par département.
2. **Le volume de véhicules et de clients en base.** Il conditionne le mode opératoire des
   migrations D1 et D4 (§4) : passe applicative en ligne ou fenêtre de maintenance.
3. **Ce que les ateliers clients pensent de recevoir des clients extérieurs.** Certains ateliers
   sont déjà pleins et ne veulent pas de nouveaux clients ; d'autres ne veulent pas de clients de
   passage. Cette information ne se trouve dans aucun code — elle s'obtient en appelant dix
   gérants, et c'est probablement la première chose à faire, avant même la requête SQL.

---

*Audit produit sur la base du code de `main` — v0.54.0 / frontend 1.54.0, migrations 001 à 058.*
*Document d'analyse : aucun fichier du dépôt n'a été modifié.*
