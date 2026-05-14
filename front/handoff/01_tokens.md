# Vague 1 — Tokens

**Objectif** : Tout le visuel de l'app change en 1 commit sans toucher aux composants. On remplace uniquement le contenu de `:root` dans `front/src/styles.scss`.

## Stratégie

Le code existant utilise déjà des CSS variables (`var(--primary)`, `var(--bg)`, etc.). On **garde les mêmes noms** mais on change les valeurs. On ajoute aussi de nouveaux tokens pour le système éditorial (display font, ink scale, night surfaces).

## Imports à ajouter (au top de `styles.scss`)

```scss
@import url('https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,400;12..96,500;12..96,600;12..96,700;12..96,800&display=swap');
@import url('https://fonts.googleapis.com/css2?family=Geist:wght@300;400;500;600;700&display=swap');
@import url('https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@400;500;600&display=swap');
```

⚠️ **Garde** les imports Inter + Poppins existants pendant la Vague 1 (zero-régression). Tu les supprimes en Vague 2.

## Remplacement de `:root`

Remplace tout le bloc `:root` dans `front/src/styles.scss` par :

```scss
:root {
  /* ── Surfaces ──────────────────────────────────────────────────── */
  --canvas:        #F4EFE7;   /* page background (was --bg) */
  --paper:         #FBF7F1;   /* default surface */
  --paper-2:       #FFFFFF;   /* raised */
  --paper-sunk:    #EFE9DF;   /* sunken */

  /* Compat aliases — keep existing component names working */
  --bg:             var(--canvas);
  --bg-raised:      var(--paper-2);
  --bg-sunken:      var(--paper-sunk);
  --bg-overlay:     rgba(20, 17, 14, 0.48);

  /* ── Ink (text) ────────────────────────────────────────────────── */
  --ink:           #15110D;
  --ink-2:         #4A3F36;
  --ink-3:         #847569;
  --ink-4:         #B8A99B;

  --text:           var(--ink);
  --text-secondary: var(--ink-2);
  --text-muted:     var(--ink-3);
  --text-inverse:   #FFFFFF;
  --text-on-primary:#FFFFFF;

  /* ── Lines ─────────────────────────────────────────────────────── */
  --line:           #E5DCCE;
  --line-strong:    #D2C5B2;
  --border:         var(--line);
  --border-strong:  var(--line-strong);

  /* ── Brand — Forge orange (kept, but resharped) ────────────────── */
  --primary:        #E8531A;
  --primary-hover:  #B83A0A;
  --primary-light:  #FCE4D5;
  --primary-wash:   #FFF4EC;
  --primary-ring:   rgba(232, 83, 26, 0.22);
  --primary-glow:   0 0 0 4px rgba(232, 83, 26, 0.12);

  --orange:         var(--primary);
  --orange-deep:    var(--primary-hover);
  --orange-tint:    var(--primary-light);
  --orange-wash:    var(--primary-wash);
  --orange-ink:     #6B1F05;

  --secondary:      var(--primary-hover);
  --secondary-hover:#9A2F08;
  --secondary-light:#FCE4D5;

  /* ── Accent — replace amber with our warm amber ────────────────── */
  --accent:         #C97A0F;
  --accent-hover:   #A35F08;
  --accent-light:   #FBEDD4;

  /* ── Night surfaces (hero cards, premium accents) ──────────────── */
  --night:          #14110E;
  --night-2:        #1F1A15;
  --night-line:     rgba(255, 247, 235, 0.10);
  --night-text:     #F6EFE2;
  --night-text-2:   #B5A99A;

  /* ── Status — warm-harmonized ──────────────────────────────────── */
  --success:        #2D6A4F;
  --success-bg:     #DEEEDF;
  --success-text:   #1B4332;
  --success-border: #95D5B2;

  --warning:        #C97A0F;
  --warning-bg:     #FBEDD4;
  --warning-text:   #7A4A09;
  --warning-border: #F4C57F;

  --danger:         #B2382A;
  --danger-bg:      #F8DCD7;
  --danger-text:    #7A1F14;
  --danger-border:  #ECA89E;

  --info:           #2F5D86;
  --info-bg:        #D8E4EF;
  --info-text:      #1E3F5F;
  --info-border:    #9EB8D2;

  /* ── Sidebar — keep dark but with our warm-black ───────────────── */
  --sidebar-bg:           var(--paper-2);   /* now LIGHT — see note below */
  --sidebar-surface:      var(--paper);
  --sidebar-border:       var(--line);
  --sidebar-text:         var(--ink-2);
  --sidebar-hover:        var(--paper-sunk);
  --sidebar-active-bg:    var(--orange-wash);
  --sidebar-active-color: var(--orange-deep);
  --sidebar-active-indicator: var(--orange);

  /* ── Shadows — warm-tinted ─────────────────────────────────────── */
  --shadow-xs:     0 1px 1px rgba(40,25,10,0.04);
  --shadow-sm:     0 1px 2px rgba(40,25,10,0.05), 0 1px 4px rgba(40,25,10,0.04);
  --shadow:        0 4px 14px -4px rgba(40,25,10,0.10), 0 2px 6px -2px rgba(40,25,10,0.05);
  --shadow-md:     0 16px 36px -10px rgba(30,18,8,0.16), 0 6px 14px -6px rgba(30,18,8,0.08);
  --shadow-lg:     0 24px 48px -12px rgba(30,18,8,0.20);
  --shadow-night:  0 24px 60px -16px rgba(20,17,14,0.45);
  --shadow-colored: 0 10px 30px -8px rgba(232,83,26,0.42);
  --shadow-inset:  inset 0 1px 3px rgba(40,25,10,0.06);

  /* ── Radii — slightly more generous ────────────────────────────── */
  --radius-xs:   6px;
  --radius-sm:   10px;
  --radius:      14px;
  --radius-md:   14px;     /* was 10px — bumped for premium feel */
  --radius-lg:   20px;     /* was 14px */
  --radius-xl:   28px;     /* was 18px */
  --radius-2xl:  36px;
  --radius-full: 9999px;

  /* ── Spacing — unchanged (4px grid) ────────────────────────────── */
  --sp-1:   4px;
  --sp-2:   8px;
  --sp-3:   12px;
  --sp-4:   16px;
  --sp-5:   20px;
  --sp-6:   24px;
  --sp-8:   32px;
  --sp-10:  40px;
  --sp-12:  48px;
  --sp-16:  64px;

  /* ── Typography scale — kept compatible ────────────────────────── */
  --text-xs:    0.75rem;
  --text-sm:    0.8125rem;
  --text-base:  0.875rem;
  --text-md:    0.9375rem;
  --text-lg:    1.0625rem;
  --text-xl:    1.25rem;
  --text-2xl:   1.5rem;
  --text-3xl:   2rem;

  /* ── New: type families ────────────────────────────────────────── */
  --font-display: 'Bricolage Grotesque', 'Poppins', system-ui, sans-serif;
  --font-ui:      'Geist', 'Inter', system-ui, sans-serif;
  --font-mono:    'JetBrains Mono', ui-monospace, monospace;

  /* ── Easing — refined ──────────────────────────────────────────── */
  --ease:          cubic-bezier(0.32, 0.72, 0, 1);
  --ease-spring:   cubic-bezier(0.34, 1.4, 0.64, 1);
  --ease-out:      cubic-bezier(0, 0, 0.2, 1);
  --duration-fast: 110ms;
  --duration:      180ms;
  --duration-slow: 280ms;
  --duration-enter: 320ms;
}
```

## Modifier `html, body`

```scss
html, body {
  font-family: var(--font-ui);                  /* was 'Inter'… */
  font-feature-settings: "ss01", "ss03", "cv11"; /* Geist stylistic alts */
  /* reste inchangé */
}

h1, h2, h3, h4, h5, h6 {
  font-family: var(--font-display);             /* was 'Poppins'… */
  letter-spacing: -0.025em;                     /* slightly tighter */
}
```

## Décision sur la sidebar

Le code actuel a une sidebar **sombre** (`--sidebar-bg: #18181B`). Le nouveau design la passe en **claire** (cohérent avec le reste).

**Recommandation** : passer en clair pour rester cohérent. Le mapping ci-dessus le fait déjà. Si tu veux conserver la sidebar sombre pour des raisons d'identité, repasse `--sidebar-bg` à `var(--night)` et `--sidebar-text` à `var(--night-text-2)`.

## Checklist visuelle post-Vague 1

À la fin de la Vague 1, lance `ng serve` et vérifie :

- [ ] Le fond global est ivoire chaud, pas gris froid
- [ ] Les boutons primaires sont oranges avec ombre chaude
- [ ] Les titres ont une typo display visible (Bricolage Grotesque)
- [ ] Le body text est en Geist (très subtilement différent d'Inter)
- [ ] Les cartes ont des coins plus arrondis (radius bumpé)
- [ ] Les badges/pills ont des couleurs plus chaudes (vert sauge au lieu de vert vif)
- [ ] La sidebar est claire avec accent orange (ou sombre si tu as gardé l'option)

**Aucun composant n'a été modifié.** Si quelque chose casse, c'est qu'un composant utilise des couleurs hardcodées au lieu des variables → c'est une bonne occasion de les remplacer par `var(--…)`.
