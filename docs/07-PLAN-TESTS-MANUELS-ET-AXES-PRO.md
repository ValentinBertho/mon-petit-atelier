# Mon Petit Atelier — Plan de tests manuels/métier + axes d'amélioration pro

Ce document a 2 objectifs :
1. fournir un **plan de validation pré-production** pour sécuriser la mise en prod ;
2. fournir un **script de démonstration client** et une analyse des écarts pour rendre le produit plus indispensable.

---

## 1) Périmètre fonctionnel observé dans le code

Le périmètre actuellement câblé couvre notamment :
- un site public (landing, inscription, pages légales) ;
- un tunnel de réservation publique multi-étapes (service, créneau, véhicule, client, OTP, confirmation) ;
- un back-office garage (dashboard, clients, véhicules, rendez-vous, OR, devis, factures, paramètres) ;
- un portail client (`/mon-espace`) ;
- des espaces dédiés rôles owner, mechanic et admin.

Références principales :
- Routes front (toutes zones de l'app). 
- Contrôleurs et services back (métier, PDF, notifications, RGPD, audit).

---

## 2) Pré-requis avant campagne de tests manuels

### 2.1 Environnement de test recommandé
- 1 environnement de préprod connecté à une base dédiée.
- 1 compte par rôle : `ADMIN`, `GARAGE_OWNER`, `MECHANIC`, `CLIENT`.
- 1 garage paramétré (horaires, jours de fermeture, services catalogues, mécaniciens).
- SMTP de test actif + notifications push testables.

### 2.2 Jeux de données minimaux
- 5 clients avec profils variés (avec/sans email, consentement marketing oui/non).
- 8 véhicules (marques/carburants différents).
- 10 services atelier (durées variées).
- 1 devis en `DRAFT`, 1 en `SENT`, 1 en `ACCEPTED`.
- 1 facture `SENT`, 1 `PAID`, 1 `PARTIALLY_PAID`.

### 2.3 Règles d'exécution
- Exécuter les cas **dans l'ordre critique** : Auth > Réservation > Planning > Documents > Notifications > Portail client.
- Capturer pour chaque cas : date, testeur, résultat, bug, criticité.
- Exiger 0 bug bloquant/majeur avant go-live.

---

## 3) Scénarios de test manuel / métier (préprod)

> Format : **ID — Scénario — Étapes — Résultat attendu — Criticité**

## A. Authentification, rôles, sécurité d'accès

### T-AUTH-01 — Connexion garage owner
- Étapes : ouvrir `/login`, saisir identifiants valides GARAGE_OWNER.
- Attendu : connexion OK, redirection dashboard, menu métier visible.
- Criticité : Bloquant.

### T-AUTH-02 — Cloisonnement par rôle
- Étapes : se connecter en MECHANIC et tenter d'accéder à `/admin/dashboard` puis `/settings/garage`.
- Attendu : accès refusé/redirect ; seules pages autorisées accessibles.
- Criticité : Bloquant.

### T-AUTH-03 — Parcours mot de passe oublié
- Étapes : `/auth/forgot-password`, demander reset puis finaliser `/auth/reset-password`.
- Attendu : email reçu, token valide, nouveau mot de passe opérationnel.
- Criticité : Majeur.

### T-AUTH-04 — Anti brute-force basique
- Étapes : 6 tentatives de login invalides en < 60 sec depuis même IP.
- Attendu : blocage temporaire HTTP 429.
- Criticité : Majeur.

## B. Réservation publique (vitrine client)

### T-BOOK-01 — Réservation complète nominale
- Étapes : `/garage/:slug/book` > service > slot > véhicule > client > OTP > confirmation.
- Attendu : rendez-vous créé, statut initial cohérent, email de confirmation envoyé.
- Criticité : Bloquant.

### T-BOOK-02 — OTP invalide puis valide
- Étapes : tenter un code OTP erroné, puis le bon code.
- Attendu : refus puis validation ; aucune création tant que OTP non validé.
- Criticité : Majeur.

### T-BOOK-03 — Concurrence créneau (anti double booking)
- Étapes : ouvrir 2 sessions, tenter de confirmer le même créneau.
- Attendu : une réservation passe, l'autre est refusée proprement.
- Criticité : Bloquant.

### T-BOOK-04 — Créneau hors disponibilité
- Étapes : réserver un jour fermé / en dehors des horaires.
- Attendu : créneau non proposé ou refus explicite.
- Criticité : Bloquant.

## C. Rendez-vous et planning atelier

### T-APPT-01 — Workflow statut RDV
- Étapes : passer un RDV de `PENDING` -> `CONFIRMED` -> `IN_PROGRESS` -> `COMPLETED`.
- Attendu : transitions autorisées uniquement, historiques/notifications cohérents.
- Criticité : Bloquant.

### T-APPT-02 — Annulation avec raison
- Étapes : annuler un RDV confirmé, saisir motif.
- Attendu : statut `CANCELLED`, motif persistant, notification envoyée.
- Criticité : Majeur.

### T-APPT-03 — Filtres planning/liste
- Étapes : filtrer par statut, période, mécanicien ; comparer vue calendrier vs liste.
- Attendu : mêmes données métier selon filtre.
- Criticité : Majeur.

## D. Clients et véhicules

### T-CLT-01 — Création client + détection doublon
- Étapes : créer client puis retenter même email/téléphone.
- Attendu : doublon détecté, message clair.
- Criticité : Majeur.

### T-VEH-01 — Création véhicule rattaché client
- Étapes : créer véhicule depuis fiche client.
- Attendu : rattachement correct, visible dans client et véhicule detail.
- Criticité : Majeur.

### T-CLT-02 — RGPD client
- Étapes : export des données puis anonymisation/suppression (si process prévu).
- Attendu : conformité process + traces d'audit.
- Criticité : Bloquant.

## E. OR / Devis / Factures

### T-OR-01 — Création OR depuis rendez-vous
- Étapes : ouvrir détail RDV, créer OR.
- Attendu : OR pré-rempli client/véhicule/prestation.
- Criticité : Bloquant.

### T-QUO-01 — Cycle de vie devis
- Étapes : DRAFT -> SENT -> ACCEPTED/REFUSED.
- Attendu : transitions respectées ; verrouillage d'édition hors DRAFT.
- Criticité : Bloquant.

### T-INV-01 — Facture + acompte
- Étapes : créer facture, appliquer acompte, solder en paiement final.
- Attendu : montants TTC/solde exacts ; statut `PARTIALLY_PAID` puis `PAID`.
- Criticité : Bloquant.

### T-DOC-01 — Génération PDF
- Étapes : télécharger PDF devis/facture/OR (back-office + portail client).
- Attendu : PDF généré sans erreur, informations conformes.
- Criticité : Bloquant.

## F. Portail client

### T-PORTAL-01 — Connexion et consultation historique
- Étapes : accès `/mon-espace`, naviguer RDV, OR, devis, factures, véhicules.
- Attendu : données du client uniquement (isolation stricte).
- Criticité : Bloquant.

### T-PORTAL-02 — Changement mot de passe / préférences
- Étapes : modifier mot de passe, préférences profil/communication.
- Attendu : persistance correcte, retour UI explicite.
- Criticité : Majeur.

## G. Notifications et communications

### T-NOTIF-01 — Emails transactionnels clés
- Étapes : déclencher confirmation RDV, annulation, devis accepté/refusé, facture payée.
- Attendu : email reçu avec contenu correspondant à l'évènement.
- Criticité : Majeur.

### T-NOTIF-02 — Journal des notifications
- Étapes : ouvrir Paramètres > journal notifications.
- Attendu : statut SENT/FAILED, destinataire, sujet, tentatives visibles.
- Criticité : Mineur à majeur.

## H. Administration plateforme

### T-ADM-01 — Gestion utilisateurs
- Étapes : créer/éditer utilisateur admin.
- Attendu : rôles appliqués immédiatement ; accès conforme après reconnexion.
- Criticité : Bloquant.

### T-ADM-02 — Gestion garages + demandes atelier
- Étapes : traiter une demande atelier puis vérifier visibilité dans l'espace admin.
- Attendu : cycle de traitement cohérent et traçable.
- Criticité : Majeur.

## I. Robustesse et non-régression

### T-ROB-01 — Upload fichier invalide
- Étapes : tenter un format interdit / taille excessive.
- Attendu : refus contrôlé, message utilisateur exploitable.
- Criticité : Majeur.

### T-ROB-02 — Session expirée
- Étapes : attendre expiration JWT puis effectuer action métier.
- Attendu : déconnexion propre ou redirection login, sans écran bloqué.
- Criticité : Majeur.

### T-ROB-03 — Mobile responsive critique
- Étapes : exécuter parcours réservation + dashboard sur smartphone.
- Attendu : parcours faisable sans blocage UI.
- Criticité : Majeur.

---

## 4) Script de démonstration client (30-40 min)

### Segment 1 — “Avant / Après” (5 min)
- Problème métier : appels, agenda papier, oublis, devis/factures dispersés.
- Démo : vue dashboard + journée + alertes.

### Segment 2 — Acquisition client et réservation (8 min)
- Démo landing + page garage + réservation publique OTP.
- Message commercial : “vous captez des RDV même hors horaires d'ouverture”.

### Segment 3 — Exécution atelier (10 min)
- Démo planning, fiche RDV, passage en OR, rapport d'inspection.
- Message commercial : “moins d'allers-retours, meilleure traçabilité atelier”.

### Segment 4 — Chiffrage et encaissement (8 min)
- Démo devis (signature), facture, acompte, PDF.
- Message commercial : “cycle commercial complet et professionnel”.

### Segment 5 — Expérience client & fidélisation (6 min)
- Démo portail client, téléchargement docs, préférences, notifications.
- Message commercial : “relation client moderne et transparente”.

### Segment 6 — Gouvernance (3 min)
- Démo rôles, administration, logs/audit.
- Message commercial : “pilotage multi-utilisateurs sécurisé”.

---

## 5) Ce qu'il manque (ou à renforcer) pour un usage “pro” à grande échelle

Ci-dessous : analyse orientée produit + exploitation. Les points sont priorisés pour maximiser l'impact business.

## Priorité P0 (indispensable avant montée en charge)

1. **Suite de tests automatisés (backend + frontend + e2e)**
   - Constat : quasi absence de tests versionnés.
   - Risque : régressions silencieuses à chaque release.
   - Action : socle minimal (auth, booking, facture, permissions), exécution CI obligatoire.

2. **Pipeline CI/CD structuré avec quality gates**
   - Constat : pas de workflows CI visibles dans le repo.
   - Risque : livraison non reproductible, dette qualité.
   - Action : lint + tests + build + scan SAST + artefacts + déploiement contrôlé.

3. **Observabilité opérationnelle (logs corrélés, métriques, alerting)**
   - Constat : endpoints actuator exposés, mais pas de stack de supervision décrite côté repo.
   - Risque : MTTD/MTTR élevés en production.
   - Action : dashboards (latence, erreurs, emails failed, queue depth), alertes SLA.

4. **Plan de continuité / sauvegarde-restauration documenté et testé**
   - Constat : pas de procédure backup/restore explicitée dans la doc fournie.
   - Risque : perte de données ou reprise longue après incident.
   - Action : RPO/RTO cibles + tests de restauration trimestriels.

## Priorité P1 (fort levier de valeur commerciale)

5. **Paiement en ligne (lien de paiement) et rapprochement automatique**
   - Constat : gestion du paiement “métier” (méthode/date/acompte) présente, mais pas de passerelle de paiement.
   - Valeur : encaissement accéléré, moins d'impayés.

6. **Connecteurs comptables et export fiscal**
   - Objectif : export vers outils comptables (FEC/export journal ventes), réduction ressaisie.

7. **KPI business avancés et pilotage atelier**
   - Exemples : taux transformation devis, panier moyen, taux no-show, charge mécanicien, marge par service.

8. **Automations relation client**
   - Exemples : campagnes entretien périodique, relance devis non signé, relance facture impayée.

## Priorité P2 (différenciation et scalabilité)

9. **Mode multi-sites avancé (groupes de garages)**
   - Consolidation reporting, droits inter-sites, catalogue mutualisé.

10. **API partenaires + webhooks**
   - Intégrations DMS, télématique, comparateurs, CRM.

11. **SLA/SLO + statut public**
   - Professionnalise la confiance grands comptes.

12. **Traçabilité sécurité renforcée**
   - 2FA optionnelle pour comptes sensibles, gestion sessions actives, politiques mots de passe renforcées.

---

## 6) Backlog recommandé (90 jours)

### Vague 1 (Semaines 1-3)
- Mettre en place CI minimale + tests critiques.
- Créer tableau de bord d'exploitation (erreurs API, queue emails, latence).
- Écrire runbook incident + procédure sauvegarde/restauration.

### Vague 2 (Semaines 4-8)
- Ajouter paiement en ligne (acompte + solde).
- Ajouter KPI business “direction atelier”.
- Renforcer les parcours d'onboarding et import de données client.

### Vague 3 (Semaines 9-12)
- Connecteurs comptables/export.
- API webhooks partenaires.
- Durcissement sécurité (2FA optionnelle, politique session).

---

## 7) Checklist Go/No-Go production

### Qualité
- [ ] Aucun bug bloquant/majeur ouvert.
- [ ] Campagne manuelle complète exécutée et signée.
- [ ] Tests automatisés critiques verts.

### Exploitation
- [ ] Sauvegardes et restauration testées.
- [ ] Alerting opérationnel actif.
- [ ] Procédure incident et astreinte définies.

### Sécurité & conformité
- [ ] Vérification des droits par rôle validée.
- [ ] Flux RGPD validés (export/suppression/anonymisation).
- [ ] Revue sécurité auth et endpoints publics effectuée.

### Business
- [ ] Script de démo prêt avec jeu de données propre.
- [ ] Supports commerciaux alignés (captures, parcours, promesses).
- [ ] Plan d'onboarding client finalisé.

---

## 8) Conseils pratiques pour présenter l'application à des prospects

- Toujours démarrer par un **cas client concret** (“un garage de 3 ponts, 2 mécanos, 30 RDV/semaine”).
- Montrer d'abord le **gain temps** (prise de RDV en ligne + automatisations) puis le **gain cash** (devis/facture/acompte).
- Finir sur la **confiance** : portail client, traçabilité, rôles, conformité.
- Préparer 2 démos :
  - version “essentielle” 15 min (closing rapide) ;
  - version “décisionnaire” 40 min (fonctionnel + gouvernance + roadmap).
