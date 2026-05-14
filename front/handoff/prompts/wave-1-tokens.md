# Prompt Claude Code — Vague 1 (Tokens)

> Colle ce bloc entier dans une **nouvelle conversation Claude Code** ouverte à la racine de `front/`.

---

Hello Claude. Je veux appliquer la **Vague 1** d'une refonte UI de mon app Angular 17.

Le but : remplacer **uniquement** les design tokens dans `src/styles.scss` pour appliquer la nouvelle palette/typo. **Ne touche à aucun composant**, ne touche pas aux fichiers `.html` ou aux `.scss` des features. C'est volontaire : on veut une PR à 1 fichier qui change ~80% du visuel sans risquer de régression fonctionnelle.

## Étapes

1. Lis `handoff/01_tokens.md` qui contient le mapping complet et la décision sur la sidebar.
2. Modifie `src/styles.scss` :
   - Ajoute les 3 `@import url('...')` Google Fonts en haut du fichier (Bricolage Grotesque, Geist, JetBrains Mono).
   - **Garde** les imports Inter/Poppins existants pendant cette vague.
   - Remplace **intégralement** le bloc `:root { ... }` par celui spécifié dans `handoff/01_tokens.md`.
   - Modifie `html, body` pour utiliser `font-family: var(--font-ui)` et `font-feature-settings`.
   - Modifie le sélecteur `h1, h2, h3, h4, h5, h6` pour utiliser `font-family: var(--font-display)` et `letter-spacing: -0.025em`.
3. Lance `ng build` pour vérifier qu'il n'y a aucune erreur.
4. Affiche-moi un diff résumé.

## Contraintes

- **Ne renomme aucune variable existante**. Le mapping conserve tous les noms (`--primary`, `--bg`, `--text`, etc.) et ajoute juste les nouveaux (`--canvas`, `--ink`, `--night`, `--font-display`, etc.).
- **N'ajoute pas** de classes utilitaires nouvelles (`.display`, `.h1`, `.mono`, etc.) à cette étape — c'est pour la Vague 2.
- **Ne touche pas** à `app.component.scss` ni à aucun composant.
- Si tu vois des couleurs hardcodées (`#fff`, `#000`, `#E8531A`) ailleurs dans `styles.scss`, **ne les remplace pas dans cette PR** — note-les juste dans le message de commit.

## Done quand

- `ng build` passe sans erreur.
- `git diff` ne montre que `src/styles.scss` modifié.
- Tu m'as donné le message de commit suggéré + la liste des hardcodes repérés.
