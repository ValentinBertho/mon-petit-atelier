# Proposition de simplification du workflow UX

## Constat
Aujourd'hui, l'application expose beaucoup de boutons d'action et de changements d'états (RDV, devis, OR, factures), ce qui crée:
- une charge cognitive élevée;
- des hésitations sur la « prochaine bonne action »;
- des risques d'erreur (mauvais statut, clic redondant).

## Objectif
Passer d'une logique « beaucoup d'actions possibles partout » à une logique **guidée par étape**, où l'utilisateur voit:
1. l'état courant;
2. l'action principale recommandée;
3. les actions secondaires, regroupées et moins visibles.

---

## 1) Repenser le workflow autour d'un parcours unique

## Parcours cible (atelier)
1. **Créer / recevoir un RDV**
2. **Qualifier** (informations client + véhicule + besoin)
3. **Préparer** (devis si nécessaire)
4. **Exécuter** (ordre de réparation)
5. **Clôturer & facturer**
6. **Suivi client** (feedback, rappel, prochain entretien)

### Principe UX associé
- Une fiche = **1 action principale** en haut à droite.
- Les autres actions sont dans un menu « Plus d'actions ».
- Les changements d'états manuels sont limités: l'état évolue automatiquement après l'action principale.

---

## 2) Réduire les statuts visibles (sans perdre la traçabilité)

### RDV (version simplifiée)
- `À traiter`
- `Planifié`
- `En atelier`
- `Terminé`
- `Annulé`

### Mapping avec statuts existants
- `PENDING` → `À traiter`
- `CONFIRMED` → `Planifié`
- `IN_PROGRESS` → `En atelier`
- `COMPLETED` → `Terminé`
- `CANCELLED` → `Annulé`

> Garder les statuts techniques en base si nécessaire, mais n'afficher à l'écran que les statuts métier simplifiés.

---

## 3) Écrans: proposition concrète de simplification

## A. Liste des rendez-vous
- Afficher seulement:
  - client,
  - véhicule,
  - date/heure,
  - statut simplifié,
  - **bouton principal contextuel**.
- Bouton principal selon statut:
  - `À traiter` → **Planifier**
  - `Planifié` → **Démarrer**
  - `En atelier` → **Clôturer**
- Actions secondaires (`Modifier`, `Annuler`, `Assigner`) dans menu `⋯`.

## B. Détail d'un rendez-vous
- Ajouter un bandeau « **Prochaine étape** » avec CTA unique.
- Regrouper les blocs « options » dans des accordéons fermés par défaut:
  - Informations avancées
  - Historique
  - Notes internes

## C. Devis / OR / Facture
- Mettre en place un **stepper horizontal unique** sur chaque écran:
  - `Diagnostic` → `Devis` → `Validation client` → `Intervention` → `Facture`
- Désactiver les boutons non pertinents à l'étape courante (au lieu de tous les afficher).

## D. Espace client
- Remplacer la multiplicité de CTA par 2 blocs:
  - **Action immédiate** (ex: signer le devis, payer la facture)
  - **Actions secondaires** (historique, téléchargement PDF, messages)

---

## 4) Règles UX globales pour réduire la friction

1. **Un seul bouton primaire par vue** (couleur d'accent).
2. **Maximum 3 actions visibles** avant menu secondaire.
3. **Libellés orientés action** (`Planifier`, `Démarrer`, `Clôturer`) au lieu de statuts techniques.
4. **Confirmations seulement pour actions irréversibles** (annulation, suppression).
5. **Auto-save** sur les formulaires longs + feedback discret « Enregistré ».
6. **Pré-remplissage intelligent** (client/véhicule/services récents).

---

## 5) Plan de mise en œuvre (itératif)

## Sprint 1 (quick wins)
- Introduire le bandeau « Prochaine étape » sur RDV détail.
- Transformer les actions secondaires en menu `⋯`.
- Harmoniser les libellés de statuts côté UI.

## Sprint 2
- Ajouter le stepper commun RDV → devis → OR → facture.
- Réduire les CTA visibles sur listes + fiches.

## Sprint 3
- Automatiser davantage les transitions d'état via actions métier.
- Mesurer les gains (temps moyen de traitement, taux d'erreur, clics par tâche).

---

## 6) KPIs de validation
- Temps moyen pour traiter un RDV.
- Nombre moyen de clics pour passer de RDV à facture.
- Taux d'annulation / retour arrière.
- Taux d'utilisation des menus secondaires.
- Satisfaction utilisateurs (score interne atelier).

---

## Résultat attendu
Une interface plus fluide, avec moins de boutons concurrents, une progression plus claire entre les étapes métier, et une réduction des erreurs de manipulation.
