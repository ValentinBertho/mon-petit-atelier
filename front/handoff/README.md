# Handoff — Refonte UI Mon Petit Atelier

> **Audience**: Claude Code (ou tout dev qui implémente la refonte dans le codebase Angular existant).

## Ce que contient ce dossier

```
handoff/
├── README.md                          ← ce fichier (stratégie + ordre de travail)
├── 00_design_reference/               ← maquettes HTML/JSX (référence visuelle, pas du code à coller)
│   ├── Mon Petit Atelier.html
│   └── app/
│       ├── styles.css                 ← source de vérité pour les tokens
│       ├── icons.jsx
│       ├── illustrations.jsx
│       ├── screens-1.jsx              ← Login + Dashboard mobile
│       ├── screens-2.jsx              ← Calendar + Appointment detail
│       ├── screens-3.jsx              ← Vehicle + Repair order + Invoice
│       ├── screens-desktop.jsx
│       ├── screens-public.jsx         ← Vitrine + tunnel de booking (NEW)
│       └── screens-internal.jsx       ← Clients CRM + Nouveau RDV (NEW)
├── 01_tokens.md                       ← Mapping tokens existants → nouveaux (Vague 1)
├── 02_components.md                   ← Spécifications des composants atomiques (Vague 2)
├── 03_screens.md                      ← Spécifications écran par écran (Vague 3)
└── prompts/
    ├── wave-1-tokens.md               ← Prompt Claude Code prêt à coller
    ├── wave-2-atoms.md
    └── wave-3-screens.md
```

## À propos des fichiers de design

Les fichiers de `00_design_reference/` sont des **maquettes HTML/React de référence**. **Ne les copie pas**. Ton job est de **recréer ces designs dans le codebase Angular 17 existant** (`front/`) en respectant ses patterns établis : standalone components, SCSS, signals/RxJS, services, guards, etc.

**Fidélité** : Hi-fi. Couleurs, typo, espacements, ombres sont définitifs. Reprends-les à la valeur près depuis `app/styles.css`.

---

## Stratégie : 3 vagues séquentielles

> ⚠️ **Ne refais pas tout d'un coup.** Le codebase a ~70 features et fonctionne. Une migration "big bang" casserait tout. On migre par vagues, chaque vague est mergeable indépendamment.

### Vague 1 — Tokens (1 PR · ~2h · zéro risque)

Tout passe par CSS variables. Tu remplaces le contenu de `:root` dans `front/src/styles.scss` par la nouvelle palette **en gardant les noms de variables existants** (`--primary`, `--bg`, etc.). L'app entière change de visuel en 1 commit sans toucher aux composants.

**Livrable** : ~80% du visuel est déjà fait. Voir `01_tokens.md`.

### Vague 2 — Atomes partagés (1-2 PR · ~1 jour)

Tu refais les composants atomiques utilisés partout : boutons, badges, cards, avatars, pills, sidebar, top bar, bottom nav. Ils existent déjà sous forme de classes CSS dans `styles.scss` (`.btn`, `.badge`, `.card`, etc.) → tu modifies juste leur rendu.

**Livrable** : sans toucher aux 70 features, elles "héritent" du nouveau look via les classes partagées. Voir `02_components.md`.

### Vague 3 — Écrans phares (PR par écran)

Refonte feature par feature des **15 écrans hifi** :
- **Produit interne (1-7)** : dashboard, calendar, appointment-detail, vehicle-detail, repair-order-detail, invoice-detail, login.
- **Public — site vitrine + booking (8-13)** : vitrine desktop, vitrine mobile, booking step 1 (service), booking step 2 (créneau), booking step 3 (coordonnées), booking confirmation.
- **Cockpit (suite) (14-15)** : Clients CRM (split-view), Nouveau RDV (avec mini-Gantt mécano).

Chaque PR ne touche qu'un dossier `front/src/app/features/<feature>/` (ou `public/` / `booking/` pour le lot public).

Les autres écrans (settings, admin, client portal…) héritent déjà des Vagues 1+2, donc ils ne sont pas urgents — tu les referas au fil de l'eau.

**Livrable** : voir `03_screens.md`.

---

## Comment utiliser les prompts

Dans `prompts/`, il y a un prompt prêt à coller dans Claude Code pour chaque vague. **N'essaie pas de tout faire en une seule conversation** — tu vas saturer le contexte. Une conversation par vague.

Suggestion :
1. Ouvre Claude Code à la racine de `front/`
2. Copie-colle le contenu de `prompts/wave-1-tokens.md`, laisse-le faire, review, merge
3. Idem pour vague 2
4. Pour vague 3, fais **un prompt par écran** (ils sont déjà découpés)

## Direction artistique en 1 paragraphe

Light only. Trois familles typo : **Bricolage Grotesque** (titres, chiffres), **Geist** (UI), **JetBrains Mono** (immat/VIN/montants). Palette ivoire chaud + noir-moteur + orange brûlé (#E8531A conservé). Pas de gris froid, jamais. Hero cards "midnight" (`#14110E`) pour les moments forts (jour J, identité véhicule). Ticket perforé pour les documents (RDV, factures). Schéma véhicule top-down pour les inspections. Frise verticale pour le carnet d'entretien.
