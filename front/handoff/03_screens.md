# Vague 3 — Écrans phares

**Objectif** : refaire chaque écran hifi en touchant uniquement son dossier `front/src/app/features/<feature>/`. Les Vagues 1+2 ont déjà fait 70% du job.

> **Une PR par écran.** Tu peux les faire dans l'ordre que tu veux ; le plus impactant pour l'utilisateur est **dashboard** puis **appointment-calendar**.
>
> **Mise à jour** : 8 écrans supplémentaires ont été ajoutés au lot (sections 8 à 15) — site vitrine public, tunnel de réservation en ligne en 4 étapes, et 2 écrans desktop complémentaires (CRM clients + création RDV avec mini-Gantt). Les sections 1-7 restent prioritaires ; le bloc public peut être traité en parallèle car il vit dans des features distinctes (`public/`, `booking/`).

Pour chaque écran, regarde la maquette de référence côte à côte : `00_design_reference/Mon Petit Atelier.html` (ouvre dans un navigateur, l'écran est focalisable plein-écran depuis le canvas).

---

## 1. Dashboard — `features/dashboard/dashboard.component.{ts,html,scss}`

**Référence** : `screens-1.jsx` → `ScreenDashboard` (mobile) + `screens-desktop.jsx` → `DesktopDashboard` (desktop).

### Mobile

1. **Top bar** (greeting) : avatar utilisateur + "Mardi 14 mai / Bonjour Marc" + bell.
2. **Hero card "Aujourd'hui"** (`.card-night`) :
   - Eyebrow orange "AUJOURD'HUI"
   - Date format éditorial : "14" en display-lg + "mai 2026" en colonne
   - Météo à droite (Paris, 18°, Ensoleillé) — depuis une API libre ou en dur
   - Séparateur night-line + 3 métriques : rendez-vous / au pont / occupation (%) + bouton flèche
3. **Stats row** : 2 tiles côte à côte — "CA semaine" (avec trend +12%) + "Ordres ouverts".
4. **Section "Prochains rendez-vous"** : 3 cards avec rail temporel à gauche, statut pill, plaque mono, service en display, client+véhicule en muted.
5. **Section "En atelier"** : cards avec progression (barre orange, ambre si pièces attendues).

### Desktop

1. **Hero card pleine largeur** côté gauche + colonne stats à droite (grid 1.4fr 1fr).
2. **Bas** : 2 cards en grid 1.4fr 1fr — "Prochains rendez-vous" (liste éditoriale) + "En atelier" (progressions).

### Données

Les services existants `DashboardService`, `AppointmentService`, `RepairOrderService` ont déjà les bons endpoints. Ajoute si besoin :
- `dashboardService.getTodayMetrics()` → `{ rdvCount, bayOccupancyPct, freeBays, expectedRevenue }`
- `dashboardService.getWeeklyRevenue()` → `Array<{ date, amount }>` pour le sparkline

### Sparkline

Composant standalone `<app-sparkline [data]="weeklyRevenue" />` — SVG inline, ~280×40, gradient orange. Voir `screens-desktop.jsx` → `SparkLine`.

---

## 2. Appointment Calendar — `features/appointments/appointment-calendar/`

**Référence** : `screens-2.jsx` → `ScreenCalendar` (mobile) + `screens-desktop.jsx` → `DesktopCalendar` (desktop).

### Mobile (vue jour)

1. **Header** : "Semaine 20 / Mai 2026" + nav < aujourd'hui >.
2. **Week strip** : 7 jours, jour actif en `var(--ink)` foncé, jours off (dim/lun fermé) en hachuré.
3. **Day header** : "Mercredi 14" + count + toggle Jour/Sem./Mois.
4. **Timeline horaire** : gutter heures à gauche (mono), colonnes pour 2 baies (pont 1 / pont 2), créneaux placés en `position: absolute` avec hauteur proportionnelle, déjeuner hachuré, ligne "now" orange avec dot.

### Desktop (vue semaine)

Grid 7 colonnes × 11 heures. Mêmes principes que mobile mais étalé.

### Implémentation conseillée

- Garder le component standalone Angular existant + signaux.
- Le calcul `toY(time)` peut être un pipe pur : `{{ '14:30' | timeToY:hourHeight }}`.
- Pour le drag-to-create (à mettre en backlog) : on en parle après cette PR.

---

## 3. Appointment Detail — `features/appointments/appointment-detail/`

**Référence** : `screens-2.jsx` → `ScreenAppointmentDetail`.

Structure :
1. **Hero `.card-night`** : eyebrow "Mercredi 14 mai · 09h30" + marque/modèle/année en titre éditorial + pill "Confirmé".
   - Silhouette voiture SVG (composant réutilisable, voir section "Composants illustratifs" plus bas).
   - Grid 3 colonnes en bas : Immat. (mono), Km (mono), Énergie.
2. **Ticket prestation** (`.ticket`) : titre service + 3 stats inline (Durée, Pont, Forfait).
3. **Section divider perforée** (`.ticket-dash`).
4. **Bloc client** : avatar lg, nom, téléphone mono, boutons phone + msg.
5. **Bloc mécano assigné** : avatar sm + nom + bouton "Modifier".
6. **Note client** (card orange-wash) si présente.
7. **Actions sticky** : "Annuler" (ghost) + "Démarrer l'OR" (orange).

---

## 4. Vehicle Detail — `features/vehicles/vehicle-detail/`

**Référence** : `screens-3.jsx` → `ScreenVehicle`.

Structure :
1. **Hero `.card-night`** : marque + modèle + variante + KmGauge circulaire à droite (composant à créer).
   - Silhouette voiture SVG.
   - Grid 2×2 : Immat. / VIN / Mise en circulation / Prochain CT.
2. **Alert prochain entretien** (card orange-wash) si applicable.
3. **Bloc propriétaire** (card simple cliquable).
4. **Carnet d'entretien** (frise verticale) : ligne verticale ` --line` + dots colorés (dot orange pour l'événement le plus récent), cards à droite avec date, kilométrage mono, mécanicien (avatar tone), prix.

### Composant à créer : `<app-km-gauge>`

```ts
@Component({
  selector: 'app-km-gauge',
  standalone: true,
  template: `
    <div class="km-gauge" [style.width.px]="size" [style.height.px]="size">
      <svg [attr.viewBox]="'0 0 '+size+' '+size">
        <circle [attr.cx]="size/2" [attr.cy]="size/2" [attr.r]="radius" class="km-gauge-track"/>
        <circle [attr.cx]="size/2" [attr.cy]="size/2" [attr.r]="radius" class="km-gauge-fill"
          [attr.stroke-dasharray]="circ" [attr.stroke-dashoffset]="offset"/>
      </svg>
      <div class="km-gauge-text">
        <span class="km-gauge-value">{{ (value/1000).toFixed(0) }}k</span>
        <span class="km-gauge-unit">km</span>
      </div>
    </div>
  `,
})
export class KmGaugeComponent { /* inputs: value, pct, size */ }
```

---

## 5. Repair Order Detail — `features/repair-orders/repair-order-detail/`

**Référence** : `screens-3.jsx` → `ScreenRepairOrder`.

L'écran phare : **schéma top-down de la voiture avec zones colorées par état d'inspection**.

Structure :
1. **Header** : "OR · 2026-0451" + camera (ajout photo) + more.
2. **Vehicle compact card** : mini-silhouette + marque/modèle + plaque + propriétaire + pill statut.
3. **Section inspection** :
   - Card avec **`<app-car-schematic>` à gauche** (SVG top-down) + légende (OK/À prévoir/Urgent counts) + bouton "Rapport PDF" à droite.
4. **Items list** : pour chaque point d'inspection, card avec icône carrée colorée (huile, freins, batterie…) + titre + note + pill statut.
5. **Card totaux** : pièces / main d'œuvre / total TTC.
6. **Actions** : "Sauvegarder" + "Envoyer le devis".

### Composant à créer : `<app-car-schematic [zones]="…">`

Voir `00_design_reference/app/illustrations.jsx` → `CarTop`. C'est un SVG paramétré.

`zones` est un objet : `{ engine: 'ok'|'warn'|'bad', brakes_fl, brakes_fr, brakes_rl, brakes_rr, battery, exhaust }`.

C'est l'effet "wow" principal de la refonte — soigne-le.

### Modèle inspection

L'existant `inspection-report.component` a déjà des items typés. Ajoute un champ `zone: 'engine' | 'brakes_fl' | …` au model pour permettre le mapping vers le schéma.

---

## 6. Invoice Detail — `features/invoices/invoice-detail/`

**Référence** : `screens-3.jsx` → `ScreenInvoice`.

Carte "ticket signé" :
1. **Perf edge** au-dessus (composant `<app-perf-edge>`).
2. **Header ticket** : logo + atelier name + eyebrow "Facture" + numéro mono `F-2026-0142` + pill statut Payée/En attente.
3. **Grid dates** : Émise le / Échéance / Client.
4. **Lignes** : table sobre, désignation / Qté mono / Prix HT mono.
5. **Totaux** : HT / TVA / **Total TTC** en gros chiffres display (28px, weight 700).
6. **Ticket-dash** + QR signature + texte "Signature numérique horodatée".
7. **Actions** : Dupliquer + Télécharger PDF (`.btn-secondary` style night).

Le QR peut rester celui de `angularx-qrcode` que tu as déjà dans tes deps — encadre-le simplement dans le wrapper papier prévu.

---

## 7. Login — `features/auth/login/`

**Référence** : `screens-1.jsx` → `ScreenLogin`.

Plein écran clair avec :
1. **Fond blueprint** : SVG pattern + dessin technique cercles concentriques léger (`<app-blueprint-bg>`).
2. **Brand mark** en haut.
3. **Hero** : "Bon retour à l'atelier." en display-lg (56px) — le mot "atelier." finit avec un point orange.
4. **Form** : 2 inputs custom flottants avec label en eyebrow et valeur en gros.
5. **CTA orange** plein largeur + lien "Demander un accès" en bas.

---

# Lot public — Site vitrine + Réservation en ligne

> **Nouveau périmètre** (sections 8-13). Ces écrans vivent dans deux features distinctes du codebase :
> - `front/src/app/public/` (ou `front/src/app/features/public-site/`) — site vitrine **public**, indexable par Google, sans auth, sans sidebar.
> - `front/src/app/features/booking/` — tunnel de réservation **public**, embarqué dans le site vitrine et accessible aussi via lien direct (`/r/<garage-slug>`).
>
> **Architecture** : router enfant `PublicShellComponent` qui n'a ni la `Sidebar` ni le `AuthGuard`. Le seul shell partagé avec le SaaS est `styles.scss` (tokens + atomes).
>
> **Tracking** : ces écrans doivent émettre des events analytics (`booking_started`, `booking_service_picked`, `booking_slot_picked`, `booking_confirmed`). On en reparle dans un ticket dédié.

## 8. Site vitrine — Desktop — `public/landing/`

**Référence** : `screens-public.jsx` → `PublicVitrineDesktop`.

Structure (top → bottom) :
1. **Nav** : brand (logo + nom de l'atelier + sous-titre `Garage indépendant · Paris 18ᵉ`), liens (L'atelier, Services, Avis, Contact), téléphone mono à droite, CTA orange "Prendre rendez-vous".
2. **Hero** : grid 1.05fr/1fr. Eyebrow orange `Depuis 2008 · Indépendant`, h1 ~88px "Mécanique, sans détour." (le point orange), paragraphe, 2 CTAs, ligne de 3 stats (`2 350+ révisions`, `4,8 / 5 Avis Google`, `Ouvert 8h-19h`). Côté droit : `card-night` avec `<app-car-side>` + une petite "quote card" flottante en bas-gauche.
3. **Info bar** : grid 4 colonnes — Aujourd'hui (horaires, pill verte "Ouvert"), Adresse, Téléphone, Urgences.
4. **Services** : grid 3 colonnes × 2 lignes. Voir `<app-service-card>` (à créer). Première card a `feature=true` (fond `--orange-wash`, icône inversée, pill "Populaire").
5. **Reviews** : fond `--paper-sunk` plein largeur, 3 cards de témoignages avec quote en display-md, avatar + nom + véhicule, étoiles à droite.
6. **CTA final** : section centrée, h2 display ~64px.
7. **Footer** : brand small + mention "Site propulsé par Mon Petit Atelier".

### Composant à créer : `<app-service-card>`

Inputs : `icon: string`, `name: string`, `price: string`, `time: string`, `sub: string`, `feature?: boolean`.

### Données

Le contenu de la vitrine vient d'un `GarageProfile` (à créer côté API). Les services sont d'abord en dur dans `SERVICE_LIST` (cf. `screens-public.jsx`), à terme servis par `CatalogService.getPublicServices(garageSlug)`.

## 9. Site vitrine — Mobile

**Référence** : `screens-public.jsx` → `PublicVitrineMobile`.

Même page, layout mobile-first. Particularités :
- **Sticky bottom CTA** "Prendre rendez-vous" — `position: fixed`, fond `rgba(251,247,241,0.95)` avec backdrop-blur, padding bas pour safe-area iOS.
- Services réduits à 4 + lien "Voir tous les services".
- Reviews : une seule carte mise en avant + count d'avis.
- Hero h1 ~44px (vs 88px desktop).

## 10. Booking · Étape 1 — Service — `booking/steps/service/`

**Référence** : `screens-public.jsx` → `BookingStep1`.

Structure :
1. **`BookingShell`** : header compact (close + brand + back), barre de progression 4 segments.
2. **Title** display-md "Quel service ?".
3. **Liste de cards** radio-style : icône carrée colorée à gauche, nom + sub, prix + durée à droite, indicateur radio (rond avec check). L'item sélectionné a `--orange-wash` + bordure 1.5px orange + icône orange inversée.
4. **Item "Autre prestation"** : card dashed avec icon `+`, texte libre (ouvre un textarea à la sélection).
5. **CTA sticky bottom** "Continuer".

### Composant à créer : `<app-booking-shell>`

Inputs : `step: 1|2|3|4`, `title: string`, `subtitle?: string`, `ctaLabel?: string`, `secondary?: string`, `hideFooter?: boolean`. Wrapping component qui structure header + progress + content + sticky footer.

## 11. Booking · Étape 2 — Créneau — `booking/steps/slot/`

**Référence** : `screens-public.jsx` → `BookingStep2`.

Structure :
1. Week strip horizontal scrollable (chips jours, badge "complet" ou nombre de créneaux libres).
2. Day header + count + pill "1 sélectionné".
3. Sections "Matinée" / "Après-midi" — grid 3 colonnes de slot chips. Slot pris = barré, dashed, opacity 0.45.
4. Info bloc orange-wash "Comptez 1h30 sur place — salle d'attente avec café, Wifi `atelier-saint-denis`".

### API à appeler

`bookingService.getAvailableSlots(garageSlug, serviceId, weekStart)` → `Array<{ date, taken: string[], free: string[] }>`. La logique côté front se contente d'afficher ce qui revient.

## 12. Booking · Étape 3 — Coordonnées + véhicule — `booking/steps/vehicle/`

**Référence** : `screens-public.jsx` → `BookingStep3`.

Structure :
1. **Plate input** : grand input avec le visuel d'une vraie plaque française (bande bleue F à gauche, bande bleue 75 à droite, contenu mono 26px centré). À soigner — c'est le moment "wow" de l'étape.
2. **Card véhicule reconnu** : `<app-car-side>` en miniature + marque/modèle + millésime/km + check vert si la plaque a matché en base ANTS.
3. Lien "Ce n'est pas mon véhicule →" pour réinitialiser.
4. Section "Vos coordonnées" : 3 inputs (nom, téléphone mono, email).
5. Checkbox SMS pré-cochée.
6. Mention conditions de réservation + "Aucune carte demandée".

### API

Tenter une recherche `vehicleLookup(plate)` qui appelle SIV/ANTS (via un proxy backend pour ne pas exposer la clé). Si pas de match → afficher un mini-form (marque/modèle/année/carburant).

## 13. Booking · Confirmation — `booking/steps/confirm/`

**Référence** : `screens-public.jsx` → `BookingConfirm`.

L'écran "ticket" qui clôt le parcours :
1. **Check géant** dans cercle orange (animation d'entrée scale 0→1, spring).
2. h1 "Rendez-vous confirmé".
3. **Carte ticket** (réutiliser `.ticket` + `.ticket-dash`) :
   - Numéro de référence mono + pill verte "Confirmé"
   - Date display-lg ("15" en énorme) + mois + heure en orange-deep mono
   - Bloc Prestation (forfait + sub)
   - Bloc Véhicule (mini-car-side + nom + plaque mono)
   - Bloc Atelier (icon pin + adresse + lien "Itinéraire")
   - Second `ticket-dash`
   - **QR code** + texte "Présentez ce code à l'arrivée"
4. **Actions** : "Ajouter à mon agenda" (btn-night, génère .ics) + icône share. Liens secondaires : Modifier, Annuler, Appeler.

### QR

Utiliser `angularx-qrcode` déjà en dépendance. Le payload : URL signée `https://atelier-saint-denis.fr/r/<ref>` qui ouvre la confirmation côté staff.

---

# Lot cockpit — Compléments desktop

> Sections 14-15. Compléments au cockpit (Vague 3 sections 1-2).

## 14. Clients · CRM — Desktop — `clients/clients-list/`

**Référence** : `screens-internal.jsx` → `DesktopClients` + `ClientDetailRail`.

Layout split-view 1fr / 380px.

**Liste gauche** :
1. **Filter chips** : Tous · VIP · Nouveaux ce mois · À relancer · Impayés. Chip actif noir, badge count à droite.
2. **Bouton "Trier"** à droite (dropdown).
3. **Table** : Client (avatar + nom + tag VIP + dot live) / Véhicules (noms + plaques mono) / Dernière visite / CA total (mono tnum, aligné droite) / État (pill amber/red ou "—") / chevron.
4. Pagination simple.

**Rail droit** :
1. Header avec gros avatar + nom + tag VIP + sub.
2. 3 boutons (Appeler night, SMS ghost, RDV orange).
3. Section "Coordonnées" : phone, email, adresse.
4. Section "Activité" : 3 mini-stats (CA total, Visites, Ticket moyen).
5. Section "Véhicules" : cards mini avec car-side miniature + plaque mono.
6. Section "Historique récent" : frise verticale (réutilise le pattern carnet d'entretien).

### Composant à créer : `<app-client-card-mini>` pour les rows véhicules dans le rail.

## 15. Nouveau rendez-vous — Desktop — `appointments/appointment-new/`

**Référence** : `screens-internal.jsx` → `DesktopNewAppt` + `SlotPickerRail`.

Layout split 1fr / 460px.

**Form gauche** : 5 sections numérotées (01-05 mono orange) :
- **01 · Client** : card sélection avec ring orange (focus-ring 4px alpha) + bouton clear.
- **02 · Véhicule** : grid 3 cols — 2 véhicules du client (cards car-side) + 1 carte dashed "Nouveau véhicule".
- **03 · Prestation** : liste de prestations sélectionnées (cards orange-wash) + bouton "Ajouter une prestation" dashed.
- **04 · Affectation** : chips mécaniciens (avatar + nom, sélection ink/noir) + chips ponts (Pont 1, Pont 2).
- **05 · Note interne** : textarea simple.

**Rail droit** :
1. Eyebrow "Créneau" + h2 avec date + heure orange.
2. Week strip mini (5 jours).
3. **Mini-Gantt mécano** : grid 38px (gutter heures) / 1fr (timeline). Hauteur 38px par heure. Shade hachuré sur 12h-14h (lunch). RDV existants en cards `--paper-2`, RDV sélectionné en card orange pleine avec `--shadow-orange`. C'est le moment "wow" de cet écran.
4. **Récapitulatif** dans card-night : prestation / durée / forfait / total orange.
5. Checkbox SMS confirmation pré-cochée.

### Header

Custom (pas `<app-desktop-header>` standard) : breadcrumb "Rendez-vous › Nouveau" + actions à droite (Annuler ghost / Brouillon night / Confirmer orange).

### État de validation

Si client non choisi : section 01 surlignée rouge, CTA "Confirmer" disabled. Idem pour véhicule, prestation, créneau. Use a `formValid$` signal.

---

## Composants illustratifs réutilisables (à créer une fois)

À placer dans `front/src/app/shared/illustrations/`.

### `<app-car-side>` (silhouette voiture)
- Inputs : `width`, `color` (carrosserie), `tint`, `body`, `accent`.
- SVG inline, voir `illustrations.jsx` → `CarSide`.
- Tu peux dériver `color` automatiquement de la marque/couleur du véhicule en BDD (champ existe déjà sur `Vehicle` ?).

### `<app-car-top>` (schéma top-down)
- Input : `zones` (objet d'états).
- Voir `illustrations.jsx` → `CarTop`.

### `<app-blueprint-bg>`
- Pattern de grille + dessin technique léger.
- Voir `illustrations.jsx` → `BlueprintBg`.

### `<app-stat-tile>`
- Inputs : `label`, `value`, `sub?`, `trend?` ('up'|'down'), `tone?` ('paper'|'night').
- Voir `illustrations.jsx` → `StatTile`.

### `<app-km-gauge>` (cf. section 4).
### `<app-sparkline [data]>` (cf. section 1).

---

## Checklist Vague 3

Avant de marquer un écran "done" :
- [ ] La structure HTML matche la maquette de référence (tu peux pixel-comparer en plaçant ton browser à côté).
- [ ] Mobile et desktop sont testés.
- [ ] Les données réelles passent (pas juste le mockup).
- [ ] Les états vides, loading, erreur sont gérés (cherche les patterns existants `.empty-state`, `.loading`).
- [ ] Pas de hardcoded color — tout passe par `var(--…)`.
- [ ] Accessibilité de base : `aria-label` sur les `btn-icon`, focus visible, contraste suffisant.

## Bonus : ce qui n'est PAS dans cette PR mais à mettre en backlog

- Drag-to-create sur le calendrier
- Animation d'entrée des cards (stagger 60ms, slide-up 8px)
- Mode dark (la maquette est light only par choix, mais l'architecture des tokens le permet)
- Stories d'inspection (swipe entre les points façon Instagram)
- ~~Portail client + booking public~~ → **désormais inclus en sections 8-13** (cf. ci-dessus)
