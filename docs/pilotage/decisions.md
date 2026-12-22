# Décisions

Les choix structurants, avec leur raison. Une ligne par décision ; ajouter en haut.

| Date | Décision | Pourquoi |
|---|---|---|
| 22/12/2026 | Encaissements : attestation individuelle de l'éditeur plutôt qu'une certification par un organisme | La loi du 19/02/2026 l'autorise de nouveau ; une certification est payante et chaque année |
| 23/11/2026 | Doc interne en MkDocs, lue en local, jamais publiée sans protection | Contient audits, roadmap et choix commerciaux |
| 14/11/2026 | Validation des nouveaux ateliers à la main par Anne | Bêta accompagnée, pas de libre-service |
| 14/11/2026 | Anti-robot maison (champ piège, temps mini, 1 demande par adresse et par 24 h), pas de captcha | Pas de service tiers ni de compte Cloudflare |
| 13/11/2026 | Guides publics : une page par guide avec sélecteur auto / vélo, moto = version auto | Lecteurs manuels, sur téléphone |
| 13/11/2026 | Démo vélo sur un 5e atelier « Atelier Rayon Vert » | L'essai sans inscription a besoin d'un scénario rejouable |
| 12/11/2026 | Essai sans inscription = un atelier jetable par visiteur, effacé après 24 h | Un compte démo partagé servirait de relais d'e-mails |
| 12/11/2026 | Pas d'annuaire public avant ~10 ateliers par zone ; données préparées, accord décoché par défaut | Un annuaire vide fait fuir |
| 12/11/2026 | Aucun prix affiché sur la landing tant que le prix n'est pas décidé | — |
| 11/11/2026 | Jeton de session uniquement en cookie httpOnly ; front et API sur le même site | Sécurité (XSS) |
| 11/11/2026 | 2FA pour les admins seulement | Les gérants ne veulent rien de complexe |
| 11/11/2026 | Relance du carnet de santé désactivée par défaut | Le gérant l'active lui-même |
| 10/11/2026 | Une fiche client par atelier, reliée au même compte portail | Les notes et coordonnées d'un atelier fuyaient chez l'autre |
| 10/11/2026 | Une PR par sujet, toujours depuis `main` ; fusion seulement à la demande d'Anne | Éviter les conflits et garder la main |
| — | Hébergement : front Vercel, API et base Railway (Amsterdam) ; dire « hébergé en Europe », pas « en France » | Exactitude des pages légales |
