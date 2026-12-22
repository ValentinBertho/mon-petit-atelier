# Audits et rapports

Les rapports complets sont des documents Claude (accès avec le compte d'Anne). Résumé ici.

## Audit produit · 22/12/2026 (v0.101.0)

[Rapport](https://claude.ai/artifact/FPa91yZ4xcd351NpKSBd9f). Question : un gérant seul, souvent
interrompu, adopterait-il l'outil sans formation ? Verdict : le chemin du rendez-vous à la facture
payée est bien pensé, mais pas sans aide aujourd'hui. Cinq chantiers : 1 réparer la confiance
(validé, v0.102.0), 2 ne plus perdre ni retaper un travail, 3 refaire le comptoir et le
rendez-vous, 4 être en règle, 5 arriver avec ses clients. Du chantier 2,
la facturation des rendez-vous et les devis signés sont faits (v0.103.0). La liste de prix unique aussi (v0.105.0). Le chantier 3 est fait (v0.104.0), le chantier 5 aussi (v0.106.0). **Le reste n'est pas arbitré.**

## Audit pré-production · 10/11/2026 (v0.65.0)

[Rapport](https://claude.ai/artifact/ALMfPCX7aX3Thpkxd8ackx). Verdict : pas prêt pour plusieurs
ateliers réels (design 6,5 · UX 6 · fonctionnalités 7,5 · technique 6 · sécurité 4). Bloquants :
comptes désactivés qui se connectaient, mécanicien capable de désactiver n'importe quel compte,
horaires d'un concurrent modifiables, fiche client partagée entre ateliers, mécanicien avec les
droits du patron. **Tous corrigés** (PR #92 à #97, puis #98 à #104).

!!! tip "Règle qui en découle"
    Toute route d'écriture charge par `findByIdAndGarageId` et vérifie le rôle, avec un test
    « l'atelier A ne modifie pas un objet de B ».

## Ré-audit avant bêta · 14/11/2026 (v0.88.0)

[Rapport](https://claude.ai/artifact/BuJgsx1EWh3nn4k66uAR7y). Verdict : oui pour une bêta
accompagnée (5 à 10 ateliers). Défauts d'inscription trouvés et corrigés en PR #120 et #121.
[Liste priorisée pour une bêta ouverte](https://claude.ai/artifact/GzzJWPeco3TJHLqDUCessY) :
reprise dans la [roadmap](roadmap.md).

## Analyse de marché et abonnements · 13/11/2026

[Rapport](https://claude.ai/artifact/2shaofHSYZpawsR4hbhG4X). Cible : garage indépendant sans
enseigne, 1 à 5 personnes (~25 000), puis ateliers vélo. Concurrents petits garages : Vroomly
19/39 € HT, Kwixéo 22/59, AutoProGestion 29/59, Garage Connect 39. Plans proposés, **non validés**.

## Autres documents

- [Plan de l'annuaire des ateliers](https://claude.ai/artifact/HP1EV8BoSpWLaAcq8XmZgs) (12/11)
- [Kit de communication](https://claude.ai/artifact/KxBGfbTVrGdm4VBamhL6m8) (14/11)
- [Audit produit / UX / métier d'août 2026](../08-AUDIT-PRODUIT-UX-METIER.md) (historique)
