# Écrire dans cette doc

- Une page = un fichier Markdown dans `docs/`. L'ajouter dans `nav` de `mkdocs.yml`.
- Une décision prise : une ligne en haut de [Décisions](../pilotage/decisions.md).
- Une tâche faite ou nouvelle : la [Roadmap](../pilotage/roadmap.md).
- Vérifier avant de committer : `mkdocs build --strict` (échoue sur un lien cassé).
- Les guides destinés aux ateliers ne vont **pas** ici mais dans `front/public-docs/`, qui est
  publié avec l'application.
- Rien dans `docs/` n'est servi par l'application : `angular.json` ne copie que
  `front/public-docs/`. Le garder ainsi.
