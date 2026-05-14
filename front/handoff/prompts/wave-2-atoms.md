# Prompt Claude Code — Vague 2 (Atomes)

> Colle ce bloc dans une **nouvelle conversation Claude Code** ouverte à la racine de `front/`, après avoir mergé la Vague 1.

---

Hello Claude. Vague 2 d'une refonte UI. La Vague 1 (tokens) est mergée. Maintenant je veux refaire les **composants atomiques** partagés.

## Périmètre

Tu modifies **uniquement** :
- `src/styles.scss` (classes utilitaires : `.btn`, `.card`, `.badge`, `.form-control`, `.status-tab`, etc. + ajout `.avatar`, `.card-night`, `.ticket`).
- `src/app/app.component.scss` (sidebar, top header, bottom nav).
- `src/app/app.component.html` **uniquement** si une structure manquante l'exige (en pratique : non).
- Création d'un helper `src/app/shared/utils/avatar-tone.ts`.

**Tu ne touches à aucun fichier dans `features/`, `public/`, `core/`.**

## Étapes

1. Lis `handoff/02_components.md` — tout y est, valeurs précises incluses.
2. Lis aussi `handoff/00_design_reference/app/styles.css` pour les valeurs exactes (c'est la source de vérité).
3. Modifie `src/styles.scss` selon le mapping. Garde la rétro-compat : les noms de classes existants (`.btn-primary`, `.badge-pending`, etc.) doivent continuer à exister et fonctionner.
4. Refais le styling de la sidebar dans `app.component.scss` :
   - Sidebar **claire** maintenant : background `var(--paper-2)`, border-right `var(--line)`.
   - Brand block en haut : carré 36×36 arrondi 10px fond `var(--night)`, lettre "m" en orange display-bold.
   - Items : padding 9px 10px, gap 11px, radius 10px.
   - Item actif : fond `var(--orange-wash)`, texte `var(--orange-deep)`, indicateur vertical orange 3px à gauche.
   - User bloc en bas avec avatar tone + nom + role uppercase + chevron.
5. Refais la **bottom nav mobile** (`.bnav`) avec glass-morphism léger + FAB orange central.
6. Refais le **top header** desktop : titre éditorial display 22px + search bar centrale 280px avec `⌘ K` en mono + bell avec dot orange.
7. Crée `src/app/shared/utils/avatar-tone.ts` avec la fonction `avatarTone(seed: string): 1..6` (cf. doc).
8. Cherche dans le code toutes les occurrences de `.user-avatar` (probablement dans `app.component.html` et quelques composants) et **propose-moi** la migration vers `.avatar.avatar-{tone}` — ne le fais pas tant que je n'ai pas validé.
9. Lance `ng build`, vérifie qu'il passe.

## Contraintes

- **Aucune feature ne doit casser.** Tu n'as pas le droit de modifier un fichier dans `features/`.
- Les noms de classes existants doivent rester fonctionnels (rétro-compat) — pas de breaking change.
- Si tu vois qu'une feature override une classe globale d'une manière qui va casser visuellement, **liste-la dans le récap**, ne la corrige pas — je m'en occuperai en Vague 3.

## Done quand

- `ng build` passe.
- Tu m'as donné :
  - La liste des fichiers modifiés (devrait être 2-3).
  - La liste des features qui overrident des classes globales (à surveiller en Vague 3).
  - Le message de commit.
- Lance `ng serve` et confirme visuellement sur 3-4 features au hasard que rien ne casse.
