# Vague 2 — Atomes partagés

**Objectif** : refaire les classes utilitaires globales dans `front/src/styles.scss` (`.btn`, `.card`, `.badge`, etc.) ainsi que la sidebar/topbar/bottom-nav du `AppComponent`. Aucun feature module n'est touché — ils héritent automatiquement.

## Référence visuelle

Toutes les valeurs précises sont dans `00_design_reference/app/styles.css`. Voici le résumé.

## 1. Buttons (`.btn`, `.btn-primary`, etc.)

Le nouveau style :
- **Hauteur** : 48px (était 40px). `btn-sm` = 36px, `btn-lg` = 56px.
- **Border-radius** : `var(--radius-full)` — boutons pilule (gros changement de personnalité).
- **Font** : `var(--font-ui)`, 15px, weight 600.
- **Padding** : 0 22px horizontal.

```scss
.btn {
  display: inline-flex;
  align-items: center; justify-content: center; gap: 8px;
  height: 48px; padding: 0 22px;
  border-radius: var(--radius-full);
  font-family: var(--font-ui);
  font-size: 15px; font-weight: 600;
  letter-spacing: -0.005em;
  transition: transform 120ms var(--ease), background 160ms var(--ease), box-shadow 160ms var(--ease);
  &:active:not(:disabled) { transform: scale(0.97); }
}

.btn-primary {  /* orange */
  background: var(--orange);
  color: #fff;
  box-shadow: var(--shadow-colored), inset 0 1px 0 rgba(255,255,255,0.18);
  &:hover { background: var(--orange-deep); }
}

.btn-secondary {  /* now: warm-black "night" button */
  background: var(--night);
  color: var(--night-text);
  &:hover { background: var(--night-2); }
}

.btn-ghost {  /* now: hairline-bordered transparent */
  background: transparent;
  color: var(--ink);
  border: 1.5px solid var(--line-strong);
  &:hover { background: var(--paper); }
}

.btn-sm { height: 36px; padding: 0 14px; font-size: 13px; }
.btn-lg { height: 56px; padding: 0 28px; font-size: 16px; }
```

## 2. Cards (`.card`)

```scss
.card {
  background: var(--paper-2);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);   /* 20px now */
  padding: 20px;
}
```

Ajoute deux variantes nouvelles :

```scss
.card-night {
  background: var(--night);
  color: var(--night-text);
  border-radius: var(--radius-xl);   /* 28px */
  border: none;
  position: relative;
  overflow: hidden;
}

/* "Ticket" — receipt-style card */
.ticket {
  background: var(--paper-2);
  border-radius: var(--radius-lg);
  border: 1px solid var(--line);
}
.ticket-dash {
  border-top: 1.5px dashed var(--line-strong);
  position: relative;
  &::before, &::after {
    content: ''; position: absolute; top: -10px;
    width: 18px; height: 18px; border-radius: 50%;
    background: var(--canvas);
    border: 1px solid var(--line);
  }
  &::before { left: -10px; }
  &::after  { right: -10px; }
}
```

## 3. Badges (`.badge-*`)

Le badge actuel est "uppercase + pill + dot". Le nouveau garde l'idée mais avec :
- **Couleurs réharmonisées** (vert sauge au lieu de vert vif, etc.)
- **Pas de uppercase** (sauf cas particulier) — plus éditorial, moins agressif.

```scss
.badge {
  display: inline-flex; align-items: center; gap: 6px;
  height: 24px; padding: 0 10px;
  border-radius: var(--radius-full);
  font-size: 11.5px; font-weight: 600;
  letter-spacing: -0.005em;
  text-transform: none;     /* ← was uppercase */
  border: none;             /* ← was 1px solid */
  white-space: nowrap;
  &::before {
    content: ''; width: 6px; height: 6px; border-radius: 50%;
    background: currentColor;
  }
}
.badge-confirmed, .badge-CONFIRMED, .badge-completed, .badge-COMPLETED, .badge-paid, .badge-PAID, .badge-accepted, .badge-ACCEPTED, .badge-invoiced, .badge-INVOICED {
  background: var(--success-bg); color: var(--success-text);
}
.badge-pending, .badge-PENDING, .badge-waiting-parts, .badge-waiting_parts, .badge-WAITING_PARTS, .badge-partially-paid, .badge-PARTIALLY_PAID {
  background: var(--warning-bg); color: var(--warning-text);
}
.badge-cancelled, .badge-CANCELLED, .badge-refused, .badge-REFUSED, .badge-overdue, .badge-OVERDUE {
  background: var(--danger-bg); color: var(--danger-text);
}
.badge-in-progress, .badge-in_progress, .badge-IN_PROGRESS, .badge-issued, .badge-ISSUED {
  background: var(--info-bg); color: var(--info-text);
}
.badge-sent, .badge-SENT, .badge-CREDIT_NOTE {
  background: #ECDDEC; color: #6B3A6B;   /* plum */
}
.badge-draft, .badge-DRAFT, .badge-expired, .badge-EXPIRED {
  background: var(--paper-sunk); color: var(--ink-2);
}
```

## 4. Avatar (nouveau — `.avatar`)

Il n'existait que comme `<div class="user-avatar">` ad-hoc. Crée une vraie classe :

```scss
.avatar {
  display: inline-flex; align-items: center; justify-content: center;
  width: 36px; height: 36px; border-radius: 50%;
  font-family: var(--font-ui);
  font-size: 13px; font-weight: 600;
  background: var(--orange-tint);
  color: var(--orange-ink);
  border: 1.5px solid var(--paper-2);
  flex-shrink: 0;
}
.avatar-lg { width: 56px; height: 56px; font-size: 18px; }
.avatar-sm { width: 28px; height: 28px; font-size: 11px; }

/* Tone variants (warm palette) — apply per-user deterministically */
.avatar-1 { background: #F3DDC7; color: #6B3D14; }
.avatar-2 { background: #DEEEDF; color: var(--success); }
.avatar-3 { background: #D8E4EF; color: var(--info); }
.avatar-4 { background: #ECDDEC; color: #6B3A6B; }
.avatar-5 { background: #FBEDD4; color: var(--warning); }
.avatar-6 { background: var(--orange-tint); color: var(--orange-ink); }
```

Helper Angular pour assigner un tone stable par utilisateur :

```ts
// shared/utils/avatar-tone.ts
export function avatarTone(seed: string): 1|2|3|4|5|6 {
  let h = 0; for (let i = 0; i < seed.length; i++) h = ((h<<5)-h + seed.charCodeAt(i))|0;
  return ((Math.abs(h) % 6) + 1) as 1|2|3|4|5|6;
}
```

## 5. Sidebar (refonte dans `app.component.html` + `.scss`)

La structure HTML existante reste **identique**. Tu modifies juste les styles.

Changements clés :
- **Sidebar passe en clair** (background `var(--paper-2)`, texte `var(--ink-2)`).
- **Item actif** : fond `var(--orange-wash)`, texte `var(--orange-deep)`, indicateur orange à gauche (barre 3px).
- **Brand** : carré 36px arrondi 10px, fond `var(--night)`, lettre "m" en orange `var(--font-display)` 800.
- **User bloc** : avatar + nom + role uppercase tracking-wide, chevron à droite.

Voir `00_design_reference/app/screens-desktop.jsx` → composant `Sidebar`.

## 6. Top bar (header desktop)

- Hauteur ~74px.
- Titre éditorial (`var(--font-display)`, 22px, weight 700, tracking -0.025em).
- Search bar centrale 280px avec icône loupe + raccourci `⌘ K` en mono.
- Cloche notifs avec dot orange.

Voir `00_design_reference/app/screens-desktop.jsx` → composant `DesktopHeader`.

## 7. Bottom nav (mobile)

- Hauteur 88px (avec safe-area iOS).
- Glass-morphism léger : `backdrop-filter: blur(20px) saturate(180%)`, fond `rgba(251,247,241,0.85)`.
- FAB central : carré 52px arrondi 18px, fond orange, ombre orange.

Voir `00_design_reference/app/styles.css` → classes `.bnav`, `.bnav-item`, `.bnav-fab`.

## 8. Forms (`.form-control`, `.form-group`)

Update mineur :
- `border-radius` : `var(--radius)` (14px).
- `border` : 1.5px (déjà bon).
- `padding` : 11px 15px (un peu plus généreux).
- `font-size` : 15px (était 14px) — plus lisible sur mobile.

## 9. Status tabs (`.status-tab`)

- Garde la forme pill.
- Variante active : fond `var(--orange-wash)`, texte `var(--orange-deep)`, border `var(--orange-tint)`.

## Checklist Vague 2

- [ ] `front/src/styles.scss` — atomes mis à jour
- [ ] `app.component.scss` — sidebar/topbar/bottomnav
- [ ] `app.component.html` — strictement aucun changement de structure (tests E2E ne cassent pas)
- [ ] Avatar : créé `.avatar` + helper `avatarTone()` et remplacer les `<div class="user-avatar">` ad-hoc
- [ ] Test rapide sur 3 features au hasard : ça doit déjà ressembler aux mockups, sans avoir touché aux features.
