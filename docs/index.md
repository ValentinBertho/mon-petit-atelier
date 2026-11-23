# Mon Petit Atelier · doc interne

Documentation technique et de pilotage, **réservée à usage interne**. À ne pas confondre avec les
guides publics des ateliers (`front/public-docs/`, servis sous `www.monpetitatelier.app/docs/`).

!!! warning "Privé"
    Ce site n'est déployé nulle part. Il se lit en local depuis le dépôt (privé sur GitHub).
    Il contient des audits de sécurité, la roadmap et des choix commerciaux : ne pas le publier
    sans protection.

## Lire la doc

```bash
pip install -r mkdocs-requirements.txt   # une seule fois
mkdocs serve                              # puis http://127.0.0.1:8000
```

`mkdocs build` produit un site statique dans `site/` (ignoré par git).

## Par où commencer

| Je cherche… | Page |
|---|---|
| Ce qui reste à faire, dans quel ordre | [Roadmap](pilotage/roadmap.md) |
| Pourquoi on a choisi telle option | [Décisions](pilotage/decisions.md) |
| Les rapports d'audit et d'analyse | [Audits et rapports](pilotage/audits.md) |
| Comment l'appli est construite | [Spécifications techniques](03-SPECIFICATIONS-TECHNIQUES.md) |
| Ce qui tourne en production, les secrets à poser | [Exploitation](technique/exploitation.md) |
| Poser un point d'arrêt | [Guide de débogage](09-GUIDE-DEBUG.md) |

## Version

Backend **0.92.1** · frontend **1.92.1** (novembre 2026). Le journal détaillé des évolutions reste
dans `CLAUDE.md`, section « Dernières évolutions significatives ».
