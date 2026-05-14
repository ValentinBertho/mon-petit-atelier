# Prompts Claude Code — Vague 3 (Écrans phares)

> **Une conversation Claude Code par écran.** Ne tente pas tout en une fois. L'ordre recommandé : dashboard → appointment-calendar → appointment-detail → vehicle-detail → repair-order-detail → invoice-detail → login.

---

## Template universel (à adapter par écran)

```
Hello Claude. Vague 3 d'une refonte UI Angular 17. Les Vagues 1 (tokens) et 2 (atomes) sont mergées.

Je veux refaire l'écran : **<NOM_ECRAN>**.

## Lecture obligatoire avant de commencer

1. `handoff/03_screens.md` — section <NUM>. <NOM_ECRAN>.
2. `handoff/00_design_reference/Mon Petit Atelier.html` (et les .jsx du dossier app/ qui contiennent les screens de référence). C'est la source de vérité visuelle.

## Périmètre strict

Tu modifies uniquement :
- `src/app/features/<DOSSIER_FEATURE>/...`
- Et éventuellement des composants partagés dans `src/app/shared/illustrations/` (à créer la première fois — `app-car-side`, `app-car-top`, `app-km-gauge`, `app-sparkline`, `app-blueprint-bg`, `app-stat-tile`, `app-perf-edge`).

**Tu ne touches ni à `styles.scss` ni à `app.component.*`.**

## Étapes

1. Lis le code existant de la feature avant de toucher quoi que ce soit.
2. Identifie les services Angular utilisés et les données disponibles.
3. Si des données manquent (ex. occupation du pont pour le dashboard), **propose** d'ajouter une méthode au service mais **demande-moi avant de modifier le service**.
4. Refais le template (.html) et le style (.scss) du composant. Le .ts reste autant que possible identique.
5. Crée les composants illustratifs partagés dont tu as besoin (référence : `handoff/00_design_reference/app/illustrations.jsx`).
6. Test responsive (mobile, tablette, desktop).
7. États vides, loading, erreur gérés avec les patterns existants.
8. Lance `ng build` + vérifie visuellement avec `ng serve`.

## Contraintes

- Pas de couleurs hardcodées — utilise `var(--orange)`, `var(--ink)`, etc.
- Pas de pixel sizes pour la typo — utilise les classes globales `.display-lg`, `.h1`, `.h2`, `.label-eyebrow`, `.mono`, etc. (les ajouter à `styles.scss` si elles n'y sont pas — propose-le-moi d'abord).
- Garde les méthodes / @Input / @Output existants pour ne pas casser les composants parents.

## Done quand

- Visuel match la maquette à ~95%.
- `ng build` passe, aucune erreur de typage.
- États vides / loading / erreur fonctionnels.
- Tu m'as donné un récap des composants partagés créés.
```

---

## Variantes par écran (ce qu'il faut remplir)

### A. Dashboard
- `<NOM_ECRAN>` = Tableau de bord (Dashboard)
- `<DOSSIER_FEATURE>` = `dashboard`
- `<NUM>` = 1
- Composants partagés à créer pour cette PR : `app-stat-tile`, `app-sparkline`, `app-car-side` (utilisé dans la card "En atelier" optionnellement).

### B. Appointment Calendar
- `<NOM_ECRAN>` = Planning rendez-vous
- `<DOSSIER_FEATURE>` = `appointments/appointment-calendar`
- `<NUM>` = 2
- Important : la logique de placement par heure → fais un pipe pur `timeToY`.

### C. Appointment Detail
- `<NOM_ECRAN>` = Détail rendez-vous (format ticket)
- `<DOSSIER_FEATURE>` = `appointments/appointment-detail`
- `<NUM>` = 3
- Composant : `app-car-side` (silhouette véhicule).

### D. Vehicle Detail
- `<NOM_ECRAN>` = Fiche véhicule + carnet d'entretien
- `<DOSSIER_FEATURE>` = `vehicles/vehicle-detail`
- `<NUM>` = 4
- Composants : `app-km-gauge`, `app-car-side`.

### E. Repair Order Detail
- `<NOM_ECRAN>` = Ordre de réparation + inspection
- `<DOSSIER_FEATURE>` = `repair-orders/repair-order-detail` (et `inspection-report` qui partagent du modèle)
- `<NUM>` = 5
- Composant clé : `app-car-top` (schéma top-down) — c'est l'écran "wow", soigne-le.

### F. Invoice Detail
- `<NOM_ECRAN>` = Facture (format ticket signé)
- `<DOSSIER_FEATURE>` = `invoices/invoice-detail`
- `<NUM>` = 6
- Composant : `app-perf-edge`. Le QR utilise `angularx-qrcode` déjà installé.

### G. Login
- `<NOM_ECRAN>` = Connexion
- `<DOSSIER_FEATURE>` = `auth/login`
- `<NUM>` = 7
- Composant : `app-blueprint-bg`. Garde la logique `AuthService` existante.

### H. Site vitrine (desktop + mobile) — *lot public*
- `<NOM_ECRAN>` = Site vitrine public
- `<DOSSIER_FEATURE>` = `public/landing` (nouveau module, pas sous `features/`)
- `<NUM>` = 8 (desktop) et 9 (mobile)
- Composants : `app-service-card`, réutilise `app-car-side`.
- **À faire en amont** : créer `PublicShellComponent` (router enfant sans sidebar, sans auth-guard).

### I. Booking — Étape 1 · Service — *lot public*
- `<NOM_ECRAN>` = Réservation · choix du service
- `<DOSSIER_FEATURE>` = `booking/steps/service`
- `<NUM>` = 10
- Composant clé : `app-booking-shell` (à créer en premier, réutilisé par les 4 étapes).

### J. Booking — Étape 2 · Créneau — *lot public*
- `<NOM_ECRAN>` = Réservation · choix du créneau
- `<DOSSIER_FEATURE>` = `booking/steps/slot`
- `<NUM>` = 11
- API à câbler : `bookingService.getAvailableSlots()`.

### K. Booking — Étape 3 · Coordonnées + véhicule — *lot public*
- `<NOM_ECRAN>` = Réservation · véhicule & contact
- `<DOSSIER_FEATURE>` = `booking/steps/vehicle`
- `<NUM>` = 12
- Particularité : le composant plaque française est à soigner.

### L. Booking — Confirmation — *lot public*
- `<NOM_ECRAN>` = Réservation · confirmation
- `<DOSSIER_FEATURE>` = `booking/steps/confirm`
- `<NUM>` = 13
- Composant : `angularx-qrcode` (déjà en dépendance). Animation check spring.

### M. Clients CRM — *desktop*
- `<NOM_ECRAN>` = Liste clients (CRM split-view)
- `<DOSSIER_FEATURE>` = `clients/clients-list`
- `<NUM>` = 14
- Composant : `app-client-card-mini` pour les véhicules du rail.

### N. Nouveau RDV — *desktop*
- `<NOM_ECRAN>` = Création de rendez-vous
- `<DOSSIER_FEATURE>` = `appointments/appointment-new`
- `<NUM>` = 15
- Composant clé : mini-Gantt mécano dans le rail droit (~38px / heure). Réutilise la logique `toY()` du planning hebdo.

---

## Conseil de méthode

**Ne lance pas 2 conversations en parallèle.** Chaque PR refait peut-être un composant partagé que la PR suivante va utiliser — il faut séquencer.

L'ordre optimal :
1. **Dashboard** (crée `app-stat-tile`, `app-sparkline`).
2. **Vehicle Detail** (crée `app-car-side`, `app-km-gauge`) — `app-car-side` sera réutilisé par Appointment Detail.
3. **Appointment Detail** (réutilise `app-car-side`).
4. **Appointment Calendar**.
5. **Repair Order Detail** (crée `app-car-top`).
6. **Invoice Detail** (crée `app-perf-edge`).
7. **Login** (crée `app-blueprint-bg`).
8. **Clients CRM** (split-view + frise historique).
9. **Nouveau RDV** (mini-Gantt — réutilise `toY()` du planning).

**Lot public** (peut tourner en parallèle si une autre personne reprend la main, car aucun fichier croise le SaaS) :

10. **PublicShell + Site vitrine desktop** (crée `app-service-card`, le router public).
11. **Site vitrine mobile** (réutilise tout).
12. **Booking shell + étape 1 service** (crée `app-booking-shell` réutilisé par 13/14/15).
13. **Booking étape 2 créneau** (câble `getAvailableSlots`).
14. **Booking étape 3 véhicule + coordonnées** (câble `vehicleLookup`).
15. **Booking confirmation** (anim check + QR `angularx-qrcode`).
