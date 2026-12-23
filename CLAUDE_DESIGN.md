# CLAUDE_DESIGN.md — Système de design Mon Petit Atelier

> Référence permanente du design system frontend.  
> À fournir en complément de `CLAUDE.md` pour toute tâche UI/frontend.  
> Toutes les valeurs sont extraites directement du code source — aucune approximation.

---

## 0. Charte du 23/12/2026 (prime sur les valeurs plus bas quand elles diffèrent)

Issue de l'audit de design du 22/12 (propositions D1 à D20). `front/src/styles.scss` porte ces valeurs.

| Sujet | Règle |
|---|---|
| Polices | Bricolage Grotesque pour les titres de page et les grands chiffres ; Geist pour tout le reste, chiffres en `tabular-nums` (classe `.mono` = Geist à chasse fixe). JetBrains Mono **seulement** pour plaques, n° de série, VIN, SIRET. Poppins et Inter retirées |
| Tailles | 12, 13, 14, 16, 20, 28, 40 px. Corps 14 px sur ordinateur, 16 px sur téléphone. Interligne 1,45 (texte), 1,1 à 1,15 (titres). Libellés en minuscules, jamais de capitales espacées |
| Orange `#E8531A` | Bouton principal, élément actif, focus. Texte orange : `--orange-text` `#B83A0A`. Jamais pour un prix, une heure, un numéro |
| États | Bleu `--info` sur `--info-bg` = en cours / sur le pont ; ambre `--warning` `#8A5A0B` sur `#FBEDD4` = en attente ; vert = terminé, payé, accepté ; rouge = en retard, refusé ; neutre `--neutral-ink` sur `--neutral-bg` = brouillon, envoyé, annulé. Pas de violet |
| Espacements | Marges de page 16 px sur téléphone, 28 à 32 px sur ordinateur ; contenu 1 240 px au plus. Les fiches n'ajoutent pas de marge à celle du shell |
| Rayons | 4 (petits éléments), 8 (boutons, champs), 12 (blocs), 16 (fenêtres) |
| Ombres | Aucune sur ce qui est posé (blocs, cartes, boutons). `--shadow-pop` seulement pour ce qui flotte (fenêtre, menu, barre fixe). Pas de halo orange |
| Boutons | Principal (orange), secondaire (blanc bordé), discret. 40 px, 44 à 48 px sur téléphone. Un seul principal par écran ; sur téléphone, barre du bas à deux boutons au plus + « Plus » |
| Mouvement | 120 à 200 ms, `cubic-bezier(.32,.72,0,1)`, coupé sous `prefers-reduced-motion` |
| Contenu | Aucun emoji. Icône seulement si elle aide (pas dans les titres de bloc ni les chiffres). Chargement en lignes grises (`<app-spinner [center]="true">` les dessine), compteurs « – » tant qu'ils chargent |
| Composants | `<app-plate>` (plaque à bande « F », ou n° de série pointillé pour un vélo), `<app-vehicle-icon>` (voiture, moto, utilitaire, vélo), logo vélo `assets/images/logo-velo.svg` |

**Exception : la page publique d'un garage** (`/garage/:slug`, « Ma page » pour ce qu'elle imprime). C'est la page du garage, pas
la nôtre : ses boutons et ses liens prennent la couleur de son enseigne (`--gp-accent`, `--gp-on-accent`, texte par `readable()`).
Le tunnel de réservation reste à l'orange. La façade est dessinée par `core/facade/facade.mjs` : jamais d'image retouchée à côté, un
nouveau bâtiment ou une nouvelle enseigne s'ajoute là. Quatre polices d'enseigne, réservées à l'enseigne : Big Shoulders Display,
Limelight, Yellowtail, Bricolage Grotesque.

---

## 1. Identité visuelle

| Élément | Valeur |
|---|---|
| Couleur primaire | `#E8531A` (orange chaud) |
| Couleur sombre | `#14110E` (night) |
| Fond de page | `#F4EFE7` (crème chaud) |
| Typographie display | Bricolage Grotesque |
| Typographie UI | Geist |
| Typographie mono | JetBrains Mono |
| Ton général | Artisanal, chaleureux, épuré — atelier premium |

**Règle absolue** : pas de couleurs codées en dur dans les SCSS des composants. Toujours utiliser les variables CSS du design system (ex. `var(--orange)`, `var(--ink-3)`, etc.).

---

## 2. Tokens CSS — Variables `--*`

Toutes les variables sont définies dans `front/src/styles.scss` sur `:root`.

### 2.1 Surfaces

```css
--canvas:      #F4EFE7   /* fond de page (body) */
--paper:       #FBF7F1   /* surface par défaut */
--paper-2:     #FFFFFF   /* surface surélevée (cartes, inputs) */
--paper-sunk:  #EFE9DF   /* surface enfoncée (sunken wells) */

/* Alias */
--bg:          var(--canvas)
--bg-raised:   var(--paper-2)
--bg-sunken:   var(--paper-sunk)
--bg-overlay:  rgba(20, 17, 14, 0.48)
```

### 2.2 Texte (Ink)

```css
--ink:   #15110D   /* texte principal */
--ink-2: #4A3F36   /* secondaire */
--ink-3: #847569   /* muted */
--ink-4: #B8A99B   /* très léger, placeholders */

/* Alias */
--text:           var(--ink)
--text-secondary: var(--ink-2)
--text-muted:     var(--ink-3)
--text-inverse:   #FFFFFF
--text-on-primary:#FFFFFF
```

### 2.3 Bordures & Lignes

```css
--line:        #E5DCCE   /* bord par défaut */
--line-strong: #D2C5B2   /* bord accentué */

/* Alias */
--border:        var(--line)
--border-strong: var(--line-strong)
```

### 2.4 Couleurs de marque (Orange)

```css
--primary:       #E8531A
--primary-hover: #B83A0A
--primary-light: #FCE4D5   /* wash léger */
--primary-wash:  #FFF4EC   /* wash très léger */
--primary-ring:  rgba(232, 83, 26, 0.22)
--primary-glow:  0 0 0 4px rgba(232, 83, 26, 0.12)

/* Alias sémantiques */
--orange:      var(--primary)
--orange-deep: var(--primary-hover)
--orange-tint: var(--primary-light)
--orange-wash: var(--primary-wash)
--orange-ink:  #6B1F05   /* texte orange foncé */
```

### 2.5 Accent (Ambre chaud)

```css
--accent:       #C97A0F
--accent-hover: #A35F08
--accent-light: #FBEDD4
```

### 2.6 Surfaces sombres (Night)

```css
--night:      #14110E
--night-2:    #1F1A15
--night-line: rgba(255, 247, 235, 0.10)
--night-text: #F6EFE2
--night-text-2:#B5A99A
```

Utilisés pour les hero cards sombres (`.card-night`), la sidebar en thème sombre, etc.

### 2.7 Statuts

```css
/* Succès (vert) */
--success:        #2D6A4F
--success-bg:     #DEEEDF
--success-text:   #1B4332
--success-border: #95D5B2

/* Avertissement (ambre) */
--warning:        #C97A0F
--warning-bg:     #FBEDD4
--warning-text:   #7A4A09
--warning-border: #F4C57F

/* Danger (rouge) */
--danger:         #B2382A
--danger-bg:      #F8DCD7
--danger-text:    #7A1F14
--danger-border:  #ECA89E

/* Info (bleu) */
--info:           #2F5D86
--info-bg:        #D8E4EF
--info-text:      #1E3F5F
--info-border:    #9EB8D2
```

### 2.8 Ombres

```css
--shadow-xs:      0 1px 1px rgba(40,25,10,0.04)
--shadow-sm:      0 1px 2px rgba(40,25,10,0.05), 0 1px 4px rgba(40,25,10,0.04)
--shadow:         0 4px 14px -4px rgba(40,25,10,0.10), 0 2px 6px -2px rgba(40,25,10,0.05)
--shadow-md:      0 16px 36px -10px rgba(30,18,8,0.16), 0 6px 14px -6px rgba(30,18,8,0.08)
--shadow-lg:      0 24px 48px -12px rgba(30,18,8,0.20)
--shadow-night:   0 24px 60px -16px rgba(20,17,14,0.45)
--shadow-colored: 0 10px 30px -8px rgba(232,83,26,0.42)
--shadow-inset:   inset 0 1px 3px rgba(40,25,10,0.06)
```

### 2.9 Border Radius

```css
--radius-xs:   6px
--radius-sm:   10px
--radius:      14px    /* alias: --radius-md */
--radius-md:   14px
--radius-lg:   20px
--radius-xl:   28px
--radius-2xl:  36px
--radius-full: 9999px  /* pilules, avatars ronds */
```

### 2.10 Espacement (grille de 4px)

```css
--sp-1:  4px
--sp-2:  8px
--sp-3:  12px
--sp-4:  16px
--sp-5:  20px
--sp-6:  24px
--sp-8:  32px
--sp-10: 40px
--sp-12: 48px
--sp-16: 64px
```

### 2.11 Typographie

```css
/* Tailles */
--text-xs:   0.75rem    /* 12px */
--text-sm:   0.8125rem  /* 13px */
--text-base: 0.875rem   /* 14px */
--text-md:   0.9375rem  /* 15px */
--text-lg:   1.0625rem  /* 17px */
--text-xl:   1.25rem    /* 20px */
--text-2xl:  1.5rem     /* 24px */
--text-3xl:  2rem       /* 32px */

/* Familles */
--font-display: 'Bricolage Grotesque', Poppins, system-ui, sans-serif
--font-ui:      Geist, Inter, system-ui, sans-serif
--font-mono:    'JetBrains Mono', ui-monospace, monospace
```

### 2.12 Animation

```css
--ease:        cubic-bezier(0.32, 0.72, 0, 1)
--ease-spring: cubic-bezier(0.34, 1.4, 0.64, 1)
--ease-out:    cubic-bezier(0, 0, 0.2, 1)
--duration-fast:  110ms
--duration:       180ms
--duration-slow:  280ms
--duration-enter: 320ms
```

---

## 3. Classes utilitaires globales

Définies dans `front/src/styles.scss`. Disponibles partout sans import.

### 3.1 Boutons

```html
<!-- Base + variantes -->
<button class="btn btn-primary">Confirmer</button>
<button class="btn btn-secondary">Brouillon</button>
<button class="btn btn-ghost">Annuler</button>
<button class="btn btn-danger">Supprimer</button>
<button class="btn btn-danger-ghost">Annuler (destructif)</button>
<button class="btn btn-accent">Action accentuée</button>
<button class="btn btn-success">Valider</button>

<!-- Tailles -->
<button class="btn btn-sm btn-primary">Petit</button>
<button class="btn btn-lg btn-primary">Grand</button>
<button class="btn btn-xl btn-primary">XL (landing)</button>

<!-- Icône seul -->
<button class="btn-icon">…</button>
<button class="btn-icon btn-icon-sm">…</button>

<!-- Pleine largeur -->
<button class="btn btn-primary btn-block">Pleine largeur</button>
```

| Classe | Hauteur | Padding | Font-size |
|---|---|---|---|
| `.btn` | 48px | 0 22px | 14px |
| `.btn-sm` | 36px | 0 14px | 13px |
| `.btn-lg` | 56px | 0 28px | 16px |
| `.btn-xl` | 60px | 0 32px | 16px |
| `.btn-icon` | 44×44px | — | — |

**Important** : les boutons sont `display: inline-flex; align-items: center; gap: 6px`. L'icône SVG se place naturellement à l'intérieur.

### 3.2 Formulaires

```html
<div class="form-group">
  <label>Libellé <span class="required">*</span></label>
  <input type="text" class="form-control" placeholder="…" />
  <span class="form-hint">Texte d'aide</span>
  <span class="error-message">Message d'erreur</span>
</div>

<!-- 2 colonnes -->
<div class="form-row">
  <div class="form-group">…</div>
  <div class="form-group">…</div>
</div>

<!-- 3 colonnes -->
<div class="form-row-3">
  <div class="form-group">…</div>
  <div class="form-group">…</div>
  <div class="form-group">…</div>
</div>
```

`.form-control` s'applique sur `<input>`, `<textarea>`, `<select>`. Il gère automatiquement focus (ring orange), disabled, invalid.

### 3.3 Cartes

```html
<!-- Carte de base -->
<div class="card">Contenu</div>

<!-- Carte interactive (lien, bouton) -->
<div class="card card-hover card-interactive">…</div>

<!-- Carte sombre (hero RDV) -->
<div class="card card-night">…</div>

<!-- Ticket (bord pointillé bas) -->
<div class="ticket">…</div>
```

### 3.4 Badges de statut

```html
<span class="badge badge-confirmed">Confirmé</span>
<span class="badge badge-pending">En attente</span>
<span class="badge badge-completed">Terminé</span>
<span class="badge badge-cancelled">Annulé</span>
<span class="badge badge-in-progress">En cours</span>
<span class="badge badge-draft">Brouillon</span>
<span class="badge badge-sent">Envoyé</span>
<span class="badge badge-accepted">Accepté</span>
<span class="badge badge-refused">Refusé</span>
<span class="badge badge-expired">Expiré</span>
<span class="badge badge-paid">Payé</span>
<span class="badge badge-issued">Émise</span>
<span class="badge badge-overdue">En retard</span>
<span class="badge badge-partially-paid">Acompte versé</span>
<span class="badge badge-invoiced">Facturé</span>
<span class="badge badge-waiting-parts">Attente pièces</span>
```

Ou utiliser `<app-badge [variant]="'confirmed'">` pour déléguer au composant.

### 3.5 Avatars

```html
<!-- Taille par défaut (36px) -->
<span class="avatar avatar-1">AB</span>

<!-- Grande (56px) -->
<span class="avatar avatar-lg avatar-3">CD</span>

<!-- Petite (28px) -->
<span class="avatar avatar-sm avatar-5">EF</span>
```

6 variantes de couleur (`.avatar-1` → `.avatar-6`) à attribuer de façon déterministe (ex. `(index % 6) + 1`).

### 3.6 Typographie display

```html
<h1 class="display-lg">Titre héro</h1>          <!-- 56px, poids 700 -->
<h2 class="display-md">Titre section</h2>        <!-- 32px, poids 700 -->
<h3 class="display-sm">Sous-titre carte</h3>     <!-- 24px, poids 700 -->
<span class="label-eyebrow">CATÉGORIE</span>     <!-- 9.5px, majuscules, tracking large -->
<code class="mono">AB-123-CD</code>              <!-- JetBrains Mono, 0.875em -->
```

### 3.7 Alertes & feedback

```html
<div class="alert alert-success">Opération réussie.</div>
<div class="alert alert-warning">Attention, vérifiez.</div>
<div class="alert alert-danger">Erreur : {{ error }}</div>
<div class="alert alert-info">Information.</div>
```

### 3.8 Spinner

```html
<!-- Inline -->
<span class="spinner spinner-sm" aria-hidden="true"></span>

<!-- Centré dans la page -->
<div class="loading">
  <span class="spinner spinner-lg"></span>
</div>
```

### 3.9 Onglets de statut

```html
<div class="status-tabs">
  <button class="status-tab active">Tous <span class="tab-count">12</span></button>
  <button class="status-tab">Confirmés <span class="tab-count">5</span></button>
  <button class="status-tab">Annulés</button>
</div>
```

### 3.10 Utilitaires flex & espacement

```html
<div class="flex items-center justify-between gap-4">…</div>
<div class="flex flex-col gap-2">…</div>
<p class="mb-0">Sans marge bas</p>
<p class="text-muted text-sm">Texte petit et grisé</p>
<span class="text-right">…</span>
<p class="truncate">Texte qui se coupe avec ellipsis</p>
```

---

## 4. Composants partagés (`shared/components/`)

### 4.1 `<app-badge>`

```typescript
// Importer dans imports[]
BadgeComponent

// Utilisation
<app-badge variant="confirmed" />
<app-badge [variant]="getStatusVariant()" />
```

**Variants disponibles** : `pending` | `confirmed` | `in-progress` | `completed` | `cancelled` | `draft` | `sent` | `accepted` | `refused` | `expired` | `issued` | `paid` | `overdue` | `partially-paid` | `invoiced` | `waiting-parts` | `open` | `success` | `warning` | `danger` | `info` | `default`

### 4.2 `<app-card>`

```typescript
// @Input()
hover: boolean = false          // effet hover shadow + lift
interactive: boolean = false    // ring orange au hover
gradient: 'warm' | 'cool' | 'success' | null = null
padding: 'sm' | 'md' | 'lg' = 'md'   // 12px | 24px | 32px
noPadding: boolean = false
```

```html
<app-card [hover]="true" [interactive]="true">
  Contenu
</app-card>
```

### 4.3 `<app-spinner>`

```typescript
// @Input()
size: 'sm' | 'md' | 'lg' = 'md'
message?: string
center: boolean = false
```

```html
<app-spinner [center]="true" message="Chargement…" />
```

### 4.4 `<app-empty-state>`

```typescript
// @Input() / @Output()
title: string = 'Aucune donnée'
message: string = 'Commencez par créer un nouvel élément'
icon?: string              // emoji ou SVG string
actionLabel?: string       // libellé du bouton CTA
action = new EventEmitter<void>()
```

```html
<app-empty-state
  title="Aucun rendez-vous"
  message="Créez votre premier rendez-vous."
  actionLabel="Nouveau RDV"
  (action)="createAppointment()">
</app-empty-state>
```

### 4.5 `<app-modal>`

```typescript
// @Input() / @Output()
isOpen: boolean = false
title?: string
size: 'sm' | 'md' | 'lg' | 'xl' = 'md'
showCloseButton: boolean = true
closeOnBackdropClick: boolean = true
close = new EventEmitter<void>()
```

```html
<app-modal [isOpen]="showModal" title="Confirmation" (close)="showModal = false">
  <p>Êtes-vous sûr ?</p>
  <div slot="footer">
    <button class="btn btn-ghost btn-sm" (click)="showModal = false">Annuler</button>
    <button class="btn btn-danger btn-sm" (click)="confirm()">Supprimer</button>
  </div>
</app-modal>
```

### 4.6 `<app-searchable-select>`

```typescript
// Interface SelectOption
interface SelectOption { id: string; label: string; }

// @Input() / @Output()
options: SelectOption[]
value: string = ''
placeholder: string = 'Rechercher…'
valueChange = new EventEmitter<string>()
```

```html
<app-searchable-select
  [options]="clientOptions"
  [value]="form.get('clientId')?.value || ''"
  placeholder="Rechercher un client…"
  (valueChange)="onClientSelected($event)">
</app-searchable-select>
```

Toujours utiliser ce composant pour les listes de clients dans les formulaires (jamais un `<select>` natif).

### 4.7 `<app-internal-notes>`

```typescript
// @Input()
entityType: string   // ex: 'APPOINTMENT', 'REPAIR_ORDER', 'QUOTE'
entityId: string
```

```html
<app-internal-notes entityType="APPOINTMENT" [entityId]="appointment.id" />
```

Gère lui-même le CRUD des notes internes (ajout, modification, suppression, marquage important).

### 4.8 `ToastService`

```typescript
// Injection
private toastService = inject(ToastService);

// Méthodes
this.toastService.success('Devis créé avec succès.');
this.toastService.error('Erreur : ' + err.message);
this.toastService.warning('Champs incomplets.');
this.toastService.info('Traitement en cours…');

// Durée personnalisée (ms, défaut: 5000)
this.toastService.success('Copié !', 2000);
```

**Règle** : toute action utilisateur (création, mise à jour, suppression, erreur API) doit déclencher un toast. Ne jamais utiliser `alert()`.

---

## 5. Illustration `<app-car-side>`

```typescript
// Importer dans imports[]
CarSideComponent

// @Input() — toutes avec des valeurs par défaut
width: number | string = 280   // largeur SVG en pixels
color = '#E8531A'              // carrosserie (body fill)
tint  = '#FCE4D5'              // jantes, feux (primary-light)
body  = '#0A0907'              // contours, roues (dark)
accent= '#FBF7F1'              // vitres (paper-2)
```

**Exemples d'usage**

```html
<!-- Hero card sombre (fiche RDV) -->
<app-car-side [width]="300" color="#E8531A" tint="#FCE4D5" body="#0A0907" accent="#FBF7F1"/>

<!-- Grille véhicules (formulaires) — adapté au thème clair -->
<app-car-side [width]="90"
  color="var(--orange-tint)"
  body="var(--ink)"
  accent="var(--paper-2)"
  tint="var(--line-strong)">
</app-car-side>

<!-- CRM Rail véhicule -->
<app-car-side [width]="160"
  color="var(--orange)"
  tint="var(--orange-tint)"
  body="var(--ink)"
  accent="var(--paper-2)">
</app-car-side>
```

Toujours utiliser des variables CSS pour les couleurs — pas de hex hardcodé dans les templates.

---

## 6. Patterns de layout récurrents

### 6.1 CRM Split-View (Liste + Rail)

Utilisé par : CRM Clients, CRM Véhicules.

```
┌─────────────────────────────────┬───────────────┐
│  Topbar (titre + actions)       │               │
├─────────────────────────────────┤               │
│  Search + filters + sort        │  Rail 380px   │
├─────────────────────────────────┤  (slide-in)   │
│  Table desktop / Cards mobile   │               │
│  (flex: 1)                      │               │
└─────────────────────────────────┴───────────────┘
```

**Structure HTML** :
```html
<div class="crm-root">
  <div class="crm-topbar">…</div>
  <div class="crm-search">…</div>
  <div class="crm-toolbar"><!-- filter chips + sort dropdown --></div>
  <div class="crm-body" [class.crm-body--rail-open]="!!selectedItem">
    <div class="crm-list">
      <!-- table desktop -->
      <table class="crm-table">…</table>
      <!-- cards mobile -->
      <div class="crm-cards">…</div>
    </div>
    <aside class="crm-rail" [class.crm-rail--open]="!!selectedItem">
      <!-- détail de l'élément sélectionné -->
    </aside>
  </div>
</div>
```

**Breakpoints** : Desktop ≥ 1024px (table + rail), Mobile < 1024px (cards, pas de rail).

**Détection viewport** :
```typescript
isDesktop = true;

@HostListener('window:resize')
checkViewport() { this.isDesktop = window.innerWidth >= 1024; }
```

### 6.2 Formulaire 2 colonnes Desktop

Utilisé par : Nouveau Devis, Nouvel OR, Nouvelle Facture.

```
Desktop (≥ 1100px)           Mobile (< 1100px)
┌──────────┬──────────┐      ┌──────────────────┐
│          │ Sidebar  │      │                  │
│ Main     │ sticky   │      │ Main (full)      │
│ (1fr)    │ (300px)  │      │                  │
│          │          │      │ [boutons mobiles]│
└──────────┴──────────┘      └──────────────────┘
```

**Structure HTML** :
```html
<form [formGroup]="form">
<div class="qf-layout">
  <div class="qf-main">
    <!-- sections de formulaire -->
  </div>
  <aside class="qf-sidebar">
    <div class="qf-sidebar-card"><!-- totaux, récap --></div>
    <button type="submit" class="btn btn-primary w-full">Valider</button>
  </aside>
</div>
<!-- boutons visibles uniquement sur mobile -->
<div class="qf-actions qf-actions--mobile">
  <button type="submit" class="btn btn-primary qf-submit-btn">Valider</button>
</div>
</form>
```

**SCSS** (pattern à reproduire avec le préfixe du composant) :
```scss
@media (min-width: 1100px) {
  .qf-layout {
    display: grid;
    grid-template-columns: 1fr 300px;
    gap: 24px;
    align-items: start;
  }
  .qf-sidebar { position: sticky; top: 80px; }
  .qf-actions--mobile { display: none; }
}
@media (max-width: 1099px) {
  .qf-sidebar { display: none; }
}
```

### 6.3 Nouveau RDV — Split plein écran

```
┌─────────────────────────────────┬──────────────┐
│ Header (breadcrumb + actions)   │              │
├─────────────────────┬───────────┤ Rail 460px   │
│ Formulaire (1fr)    │ Calendrier│              │
│ - Client            │ / Gantt   │              │
│ - Véhicule          │           │              │
│ - Prestation        │ Récap     │              │
│ - Notes             │           │              │
└─────────────────────┴───────────┴──────────────┘
```

Classes : `.an-root`, `.an-header`, `.an-body` (grid 1fr 460px), `.an-form`, `.an-rail`, `.an-section`.

### 6.4 Page Détail (RDV, OR, Devis, Facture)

```
Desktop (≥ 1100px)                Mobile
┌────────────────────┬──────────┐  ┌────────────────┐
│ Hero card          │          │  │ Hero card      │
├────────────────────┤ Rail     │  │ Ticket         │
│ Ticket (infos)     │ 400px    │  │ Notes          │
│ Notes client       │ sticky   │  │ [collapsible]  │
│ Liens docs         │          │  │ Actions sticky │
│ Internal notes     │ Messagerie│  └────────────────┘
└────────────────────┴──────────┘
Plus d'actions (collapsible)
Barre d'actions sticky (bas)
```

Classes : `.appt-page` (max-width: min(1200px, 100% - 32px)), `.appt-layout` (grid 1fr 400px), `.appt-main`, `.appt-rail` (sticky, 400px), `.appt-actions` (barre sticky bas).

### 6.5 Carte client sélectionné (formulaires)

Remplace le `<app-searchable-select>` une fois le client choisi.

```html
<div class="qf-client-card">   <!-- ou rof-client-card -->
  <div class="qf-client-av">AB</div>
  <div class="qf-client-info">
    <span class="qf-client-name">Alice Berger</span>
    <span class="qf-client-meta">06 12 34 56 78</span>
    <span class="qf-client-meta">alice@email.fr</span>
  </div>
  <button type="button" class="qf-client-clear" (click)="clearClient()">×</button>
</div>
```

Style : fond `var(--orange-wash)`, bord 2px `var(--orange)`, ring `var(--primary-ring)`. Avatar gradient orange.

### 6.6 Grille véhicules (formulaires)

Remplace le `<select>` natif pour la sélection de véhicule.

```html
<div class="qf-vehicle-grid">   <!-- ou rof-vehicle-grid -->
  <button class="qf-vehicle-card" [class.qf-vehicle-card--selected]="isVehicleSelected(v)"
    *ngFor="let v of vehicles" (click)="selectVehicle(v)">
    <div class="qf-vehicle-car">
      <app-car-side [width]="90" color="var(--orange-tint)" body="var(--ink)"
        accent="var(--paper-2)" tint="var(--line-strong)">
      </app-car-side>
    </div>
    <div class="qf-vehicle-info">
      <span class="qf-vehicle-name">{{ getVehicleLabel(v) }}</span>
      <span class="qf-vehicle-plate mono">{{ v.registrationNumber }}</span>
    </div>
    <div class="qf-vehicle-check" *ngIf="isVehicleSelected(v)">✓</div>
  </button>

  <!-- Carte dashed "Nouveau" -->
  <button class="qf-vehicle-card qf-vehicle-card--new"
    [class.qf-vehicle-card--selected]="vehicleMode === 'new'"
    (click)="setVehicleMode('new')">
    <svg>…+…</svg>
    <span>Nouveau véhicule</span>
  </button>
</div>
```

Grille : `grid-template-columns: repeat(auto-fill, minmax(130px, 1fr))`. Sélection : bord orange + wash + ring.

### 6.7 Section collapsible "Plus d'actions"

Utilisé en bas des pages de détail (RDV, OR, Devis).

```html
<details class="collapsible-section">
  <summary class="collapsible-summary">
    <!-- icône -->
    Plus d'actions
    <svg class="collapsible-chevron">…</svg>
  </summary>
  <div class="collapsible-body extra-actions">
    <button class="btn btn-ghost btn-sm" (click)="editItem()">Modifier</button>
    <button class="btn btn-danger-ghost btn-sm" (click)="cancel()">Annuler</button>
  </div>
</details>

<!-- Barre d'actions principale (sticky bas) -->
<div class="appt-actions">
  <button class="btn btn-ghost appt-action-secondary">Action secondaire</button>
  <button class="btn btn-primary appt-action-primary">Action principale →</button>
</div>
```

---

## 7. Icônes

**Système** : SVG inline uniquement — pas d'icon font, pas de sprite.

**Règles** :
- Toujours `aria-hidden="true"` sur les SVG décoratifs
- Attributs systématiques : `fill="none"`, `stroke="currentColor"`, `stroke-linecap="round"`, `stroke-linejoin="round"`
- Épaisseur standard : `stroke-width="2"` (UI) ou `stroke-width="2.5"` (boutons)
- Taille standard dans les boutons : `width="16" height="16"` ou `width="18" height="18"`

**Icônes fréquentes** (à copier telles quelles) :

```html
<!-- Flèche retour -->
<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
  <polyline points="15 18 9 12 15 6"/>
</svg>

<!-- Flèche droite -->
<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
  <line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/>
</svg>

<!-- Chevron bas (accordéon) -->
<svg class="collapsible-chevron" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
  <polyline points="6 9 12 15 18 9"/>
</svg>

<!-- Croix (fermer) -->
<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
  <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
</svg>

<!-- Check (valider) -->
<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
  <polyline points="20 6 9 17 4 12"/>
</svg>

<!-- Plus -->
<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
  <line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>
</svg>

<!-- Personne (client) -->
<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round">
  <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>
</svg>

<!-- Outil / clé (logo app) -->
<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
  <path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>
</svg>

<!-- Message -->
<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
  <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
</svg>

<!-- Points horizontaux (more actions) -->
<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
  <circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/>
</svg>
```

---

## 8. Breakpoints

| Breakpoint | Valeur | Usage |
|---|---|---|
| Desktop large | ≥ 1100px | Layout 2 colonnes formulaires, sidebar sticky |
| Desktop | ≥ 1024px | CRM split-view (table + rail) |
| Tablet | ≤ 768px | Simplification des layouts, grilles 1 col |
| Mobile | ≤ 640px | Overrides spécifiques mobile |
| Petit mobile | ≤ 480px | Grilles 1 col forcées |

**Patron SCSS** :
```scss
// Mobile-first : écrire les styles de base pour mobile, puis surcharger
.mon-composant {
  display: flex;
  flex-direction: column;

  @media (min-width: 1024px) {
    flex-direction: row;
  }
}
```

---

## 9. Conventions SCSS par composant

### Préfixes de classes

Chaque composant a son propre préfixe pour éviter les collisions :

| Composant | Préfixe |
|---|---|
| Quote form | `qf-` |
| Repair-order form | `rof-` |
| Invoice form | `qf-` (partagé avec quote form) |
| Appointment new | `an-` |
| CRM clients | `crm-` |
| CRM véhicules | `crm-` |
| Dashboard | `dash-` |
| Login | `login-` |
| Appointment detail | `appt-` / `ticket-` / `hero-` |
| OR detail | `or-` |
| Quote detail | `qd-` |

### Structure type d'un SCSS de composant

```scss
// ── Page wrapper ─────────────────────────────────────────────────────────────
.prefix-page {
  max-width: min(1200px, 100% - 32px);
  margin: 0 auto;
}

// ── Layout desktop ────────────────────────────────────────────────────────────
@media (min-width: 1100px) {
  .prefix-layout { … }
}

// ── Composants spécifiques ────────────────────────────────────────────────────
.prefix-card { … }
.prefix-header { … }

// ── Responsive mobile ─────────────────────────────────────────────────────────
@media (max-width: 768px) {
  .prefix-card { … }
}
```

### Règles absolues

1. **Jamais de couleur hex** dans les SCSS de composants — toujours `var(--orange)`, `var(--ink-3)`, etc.
2. **Jamais de `px` pour la typographie** — utiliser `var(--text-sm)`, `var(--text-md)`, etc.
3. **Jamais de `styles.scss` ou `app.component.*`** modifiés pour des besoins d'un composant
4. **Nesting SCSS** : utiliser `&` pour les variantes, modifiers BEM-like

---

## 10. Angular — conventions de composants

### Imports à déclarer systématiquement

```typescript
// Standalone component — tout doit être dans imports[]
imports: [
  CommonModule,          // *ngIf, *ngFor, DatePipe
  ReactiveFormsModule,   // [formGroup], formControlName
  FormsModule,           // [(ngModel)]
  RouterLink,            // routerLink
  CarSideComponent,      // illustration voiture
  SearchableSelectComponent,
  BadgeComponent,
  SpinnerComponent,
  // etc.
]
```

### Pattern d'injection de dépendances

```typescript
// ✅ Correct — utiliser inject()
private service = inject(MyService);

// ❌ Ne pas utiliser le constructeur
constructor(private service: MyService) {}
```

### Chargement des données

```typescript
ngOnInit(): void {
  const garageId = this.authService.getGarageId();
  if (!garageId) return;

  this.service.getData(garageId).subscribe({
    next: (data) => { this.data = data; this.loading = false; },
    error: (err) => { this.toastService.error('Erreur de chargement'); this.loading = false; }
  });
}
```

### Getters pour les options de select

```typescript
get clientOptions(): SelectOption[] {
  return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
}
```

### trackBy systématique

```typescript
trackById = (i: number, item: any) => item?.id ?? i;
trackByValue = (i: number, v: any) => v;
trackByIndex = (i: number) => i;
```

---

## 11. Anti-patterns à éviter

| ❌ À ne pas faire | ✅ À faire à la place |
|---|---|
| `color: #E8531A` dans SCSS | `color: var(--orange)` |
| `font-size: 13px` | `font-size: var(--text-sm)` |
| `alert('Erreur')` | `toastService.error('Erreur')` |
| `<select>` pour liste de clients | `<app-searchable-select>` |
| `<select>` pour liste de véhicules | Grille de cartes `.qf-vehicle-grid` |
| `standalone: false` | `standalone: true` toujours |
| `constructor(private x)` | `private x = inject(X)` |
| Modifier `styles.scss` pour un composant | SCSS du composant uniquement |
| Créer un badge HTML inline | `<app-badge [variant]="…">` |
| `display: block` sur spinner | `<app-spinner [center]="true">` |
| Hardcoder `Paris · 18°` | Ne jamais afficher de données fictives |

---

## 12. Checklist avant de soumettre une UI

- [ ] Les couleurs utilisent `var(--*)` — aucun hex hardcodé
- [ ] La typographie utilise `var(--text-*)` ou les classes globales
- [ ] Les toasts sont déclenchés sur toutes les actions utilisateur
- [ ] Les imports Angular sont déclarés dans `imports[]`
- [ ] `inject()` est utilisé pour toutes les dépendances
- [ ] Le layout est mobile-first avec le bon breakpoint
- [ ] Les `<select>` de clients sont remplacés par `<app-searchable-select>`
- [ ] Les `<select>` de véhicules sont remplacés par la grille de cartes
- [ ] Les icônes sont des SVG inline avec `aria-hidden="true"` sur les décoratifs
- [ ] Les versions sont incrémentées (`front/package.json` + `back/pom.xml`)

---

*Généré en mai 2026 — à mettre à jour dès qu'un nouveau pattern de layout ou composant partagé est introduit.*
