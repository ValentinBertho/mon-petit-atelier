# Vague 3 — Écrans phares

**Objectif** : refaire chaque écran hifi en touchant uniquement son dossier `front/src/app/features/<feature>/`. Les Vagues 1+2 ont déjà fait 70% du job.

> **Une PR par écran.** Tu peux les faire dans l'ordre que tu veux ; le plus impactant pour l'utilisateur est **dashboard** puis **appointment-calendar**.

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
- Portail client + booking public → repartira d'une discussion design avant de coder
