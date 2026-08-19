# Audit produit / UX / métier — Mon Petit Atelier

*Audit réalisé à partir du code source (back Spring Boot + front Angular), août 2026, v0.52.0 / front 1.52.0.*
*Aucune proposition ci-dessous n'est générique : chacune est reliée à des entités, endpoints ou écrans qui existent déjà.*

---

## 1. Verdict produit

**Mon Petit Atelier est aujourd'hui un excellent logiciel de gestion. Ce n'est pas encore un assistant d'atelier.**

Le produit fait tourner correctement toute la chaîne RDV → réception → inspection → OR → devis → facture → règlement. La couche documentaire et comptable est nettement au-dessus de ce qu'on trouve chez les concurrents à ce prix : séquences de numérotation atomiques par garage, journal de règlements, avoirs partiels, export FEC, garde-fous légaux (SIRET, médiateur, art. 293 B, rétention 10 ans), chiffrement au repos. C'est du travail sérieux et il est fait.

Le problème n'est pas ce qui manque. **Le problème est que l'application sait beaucoup de choses et n'en dit presque rien.**

Trois symptômes, tous vérifiables dans le code :

1. **Le tableau de bord compte, il ne priorise pas.** `DashboardResponse` renvoie 15 chiffres (`todayAppointments`, `pendingQuotes`, `overdueAmount`…). Aucun ne dit *quoi faire*. `overdueAmount` est un montant sans liste cliquable derrière.
2. **Un OR terminé disparaît de l'écran.** `DashboardController.getDayOverview` ne remonte que `DRAFT`, `IN_PROGRESS`, `WAITING_PARTS` (ligne 84). Un véhicule réparé, non récupéré et non facturé n'apparaît nulle part. C'est de l'argent qui dort, invisible.
3. **Les constats d'inspection meurent avec le devis.** `InspectionReportService.generateQuoteFromReport` transforme les points ORANGE/RED en lignes de devis. Si le client refuse ou laisse expirer, **plus rien ne subsiste**. Aucune table ne garde la mémoire « ce véhicule a des plaquettes en fin de vie depuis mars ».

C'est là que se joue la différence entre « un logiciel de plus » et « je ne peux plus m'en passer ». Le produit accumule déjà la matière première (inspections, photos, kilométrages, historique). Il ne la restitue pas.

**La bonne nouvelle : presque tout ce qui suit se construit en combinant l'existant, pas en ajoutant des modules.**

---

## 2. Forces actuelles

| Force | Preuve dans le code |
|---|---|
| **Chaîne documentaire complète et réversible** | `from-appointment`, `from-quote`, `from-repair-order` existent sur OR, devis et factures. Rien n'est un cul-de-sac. |
| **Conformité facturation au-dessus du marché** | `InvoiceService.issueInvoice` bloque sans SIRET ni médiateur ; `@PreRemove` interdit la suppression d'une facture émise ; `invoice_sequences` en `INSERT … ON CONFLICT` ; `FecExportService` ; avoirs FULL/PARTIAL/FREE. |
| **Vérité comptable au règlement** | `InvoicePayment` (migration 056) : plusieurs versements datés par facture, récap caisse recalculé depuis le journal, écriture FEC par règlement. Beaucoup de DMS ne savent pas faire ça. |
| **Réservation en ligne robuste** | Holds `SlotReservation` + OTP + `BookingRetryService` en SERIALIZABLE avec retry 40001 + `maxConcurrentAppointments`. La double réservation est réellement fermée. |
| **PV de réception avec photos** | `VehicleReception` / `VehicleReceptionItem`, checklist adaptée AUTO/MOTO/CYCLE, PDF dédié. C'est un vrai différenciateur litige. |
| **Moto et cycle traités en natif** | `VehicleType`, `GarageType` (AUTO/MOTO/CYCLE/MULTI), checklist de réception par type. Les concurrents auto ne font pas ça. |
| **Automatisations réellement idempotentes** | `ReminderDedupService` (réserve-puis-envoie, contrainte UNIQUE) + ShedLock sur tous les `@Scheduled` + file `EmailQueue` avec retry et dead-letter. |
| **Modularité SaaS** | `GarageModule` BOOKING / COMMERCIAL + `@RequiresModule` : un atelier peut n'acheter que l'agenda. Bon levier commercial. |
| **Design mobile assumé** | Bottom-nav, FAB, mode flashcard d'inspection, PWA. Le produit est pensé pour être utilisé debout, pas assis. |

---

## 3. Principales faiblesses / opportunités

Classées par coût pour l'utilisateur, pas par difficulté.

### 3.1 La mémoire du véhicule n'existe pas

- `InspectionReportItem` porte statut, notes, photo, et des liens catalogue (`catalogItemIds`) — donc un prix immédiat. Mais **aucun champ ne dit si le point a été traité**. Un devis refusé efface l'information.
- `RepairOrder.mileageAtEntry` / `mileageAtExit` et `VehicleReception.mileage` sont saisis à chaque passage, mais **écrasent** `vehicle.mileage` (`RepairOrderService.updateVehicleFromOrder`). L'historique kilométrique est présent en base (dates de création des OR et PV) mais **jamais reconstitué**. Impossible de calculer un km/an, donc impossible d'anticiper quoi que ce soit.
- `vehicle.nextServiceDate` est une date saisie à la main, sans intervalle kilométrique.

### 3.2 Les rappels d'échéance ratent silencieusement leur cible

`ReminderScheduler.sendMaintenanceReminders` et `sendMotReminders` bouclent sur `daysLeft = 1..31` mais font `if (settings.getMaintenanceReminderDaysBefore() != daysLeft) continue;` avec `findByNextServiceDate(targetDate)` en **égalité stricte de date**.

Conséquence : un véhicule dont la prochaine révision est fixée à 20 jours (cas courant quand on la saisit à la clôture d'un OR) **ne recevra jamais de rappel**, puisque le seul jour où le scheduler le regarde est J-30. Le garage croit l'automatisation active. Elle ne l'est pas pour une partie de son parc.

### 3.3 Deux systèmes de messages, dont un qui n'existe pas vraiment

- `AppointmentMessage` : persisté, bidirectionnel, visible dans le portail, notifié. Bien.
- `POST /repair-orders/{id}/message`, `/quotes/{id}/message`, `/invoices/{id}/message` : envoient un e-mail et **ne stockent rien**. Pas de trace, pas de réponse possible, invisible dans le portail.

Un client qui arrive sans RDV (le cas le plus fréquent en atelier) n'a **aucun fil de discussion**, jamais.

### 3.4 Le mécanicien n'a pas de produit

`/mechanic/mon-planning` affiche une liste de RDV. C'est tout. Ses **OR assignés** (`RepairOrder.mechanic`) ne lui sont remontés nulle part. Et la sidebar (`app.component.html`) lui donne exactement le même menu qu'au gérant — Clients, Véhicules, OR, Devis, **Factures** — moins les paramètres. Le mécanicien navigue dans le logiciel du patron.

### 3.5 « En attente de pièces » ne contient aucune information

`WAITING_PARTS` est un simple libellé. Pas de pièce, pas de fournisseur, pas de date prévue, pas de relance. Un véhicule peut y rester trois semaines sans que rien ne le signale. C'est le statut où les ateliers perdent le plus de temps et de crédibilité client.

### 3.6 Un devis accepté ne déclenche rien

`notifyGarageQuoteAccepted` envoie une notification. Ensuite le gérant doit : ouvrir le devis, créer l'OR, retrouver le client, lui proposer un créneau, saisir le RDV. **Cinq actions manuelles après le seul moment où le client a dit oui** — celui où il faut aller vite.

Et le client ne peut accepter que **tout ou rien** : `updateQuoteStatus` n'accepte que `ACCEPTED` / `REFUSED`. Or un atelier négocie ligne par ligne (« je fais les plaquettes, la distribution attendra »). Aujourd'hui ce cas oblige à refaire un devis.

### 3.7 Les photos ne parviennent jamais au client sur le web

`ClientPortalController.getInspectionReport` construit la réponse item par item avec `category`, `label`, `status`, `notes` — **`photoUrl` est omis**. Les photos n'existent que dans le PDF, en vignettes de 80×60 px (`inspection-report.html`). L'atelier prend des photos et le client, en pratique, ne les voit pas. C'est l'argument de confiance le plus fort du produit, désactivé.

### 3.8 Doubles saisies identifiées

| Donnée | Saisie 1 | Saisie 2 | Saisie 3 |
|---|---|---|---|
| Kilométrage | PV de réception | OR (`mileageAtEntry`) | Clôture (`mileageAtExit`) + fiche véhicule |
| Prochaine révision | Clôture d'OR | Fiche véhicule | — |
| Constat d'usure | Item d'inspection | Ligne de devis | Ligne d'OR |
| Description travaux | Devis | OR | Facture |

Aucune de ces reprises n'est proposée automatiquement, sauf devis→OR→facture.

### 3.9 Un reliquat dangereux : `ReminderService`

`ReminderService.preview/dispatch` est un vestige MVP encore branché sur le tableau de bord (bouton « envoyer les rappels »). Il :
- duplique ce que fait `ReminderScheduler`, **sans `ReminderDedupService`** → double envoi possible ;
- appelle `emailService.sendEmail` directement, donc **court-circuite `canEmailClient()`** → envoi à des clients en `emailOptOut`, risque RGPD et réputation d'expéditeur ;
- envoie du HTML brut `<p>message</p>`, sans template.

À supprimer et remplacer (voir proposition n°2, qui reprend l'emplacement).

### 3.10 Angles morts financiers

- Pas de **paiement en ligne**. Le portail affiche les factures impayées et ne permet rien d'autre que de les regarder. Quatre e-mails de relance (J+3/7/14/30) sont le seul levier.
- Pas de **marge**. Les lignes portent un prix de vente, jamais un prix d'achat. Impossible de dire à un gérant quelle prestation lui rapporte.
- `signedAt` / `signatureIp` ne sont renseignés que par `QuoteController` (parcours magic-link). L'acceptation depuis le portail client — le parcours principal — **ne les enregistre pas**. Faiblesse probatoire sur le chemin le plus utilisé.

---

## 4. Top 10 des évolutions

Ordonné par rapport valeur / effort réel dans ce dépôt.

| # | Nom | Complexité | Impact |
|---|---|---|---|
| 1 | **Le Carnet de santé du véhicule** — les points reportés ne s'effacent plus | Moyenne | **Fort** |
| 2 | **Aujourd'hui** — la file d'attention qui remplace le tableau de bord | Moyenne | **Fort** |
| 3 | **Le devis qui se valide ligne par ligne** + replanification en un clic | Moyenne | **Fort** |
| 4 | **Kilométrage vivant** — échéances calculées, plus saisies | Faible/Moyenne | **Fort** |
| 5 | **Mode atelier** — le vrai écran du mécanicien | Faible | **Fort** |
| 6 | **Attente pièces qui parle** — quelle pièce, quand, et la relance auto | Faible | **Fort** |
| 7 | **Le compte-rendu de fin d'intervention** — une page, des photos, la suite | Faible/Moyenne | **Fort** |
| 8 | **Paiement en ligne** depuis le portail + QR sur la facture | Moyenne | **Fort** |
| 9 | **Un seul fil par véhicule** — unification de la messagerie | Moyenne | Moyen |
| 10 | **Catalogue qui apprend** — fin de la ressaisie des lignes | Faible | Moyen |

---

## 5. Les 3 fonctionnalités « Wahou » que je construirais en premier

### 🥇 1 — Le Carnet de santé du véhicule

**Problème.** Chaque inspection produit des points orange et rouges. Aujourd'hui ils deviennent des lignes de devis, et si le devis n'est pas signé, **l'information disparaît**. Le garage réinspecte à zéro six mois plus tard, le client ne se souvient de rien, et le chiffre d'affaires part chez le concurrent qui, lui, s'en souviendra.

**Expérience.**
- *Gérant / mécanicien* — sur la fiche véhicule, sur la fiche OR, et au moment de créer un RDV, un encart sobre :
  > **3 points relevés et non traités**
  > 🔴 Plaquettes AR — relevé le 12/03 à 87 400 km · *photo* · devis refusé
  > 🟠 Amortisseurs AV — relevé le 12/03 · *photo*
  > 🟠 Filtre habitacle — relevé le 12/03
  > `[ Ajouter à cet OR ]` `[ Faire un devis ]`

  Un clic : les lignes sont créées, tarifées, prêtes. Les `catalogItemIds` sont déjà là.
- *Client (portail)* — la même liste, avec **la photo prise par le mécanicien**, la date, le kilométrage, et un bouton `Faire faire`. Pas de discours commercial : la photo de son propre disque suffit.
- *Automatique* — un point rouge non traité depuis 60 jours remonte dans « Aujourd'hui » (proposition 2).

**Intelligence métier.** `InspectionReportItem` (statut, notes, `photoUrl`, `catalogItemIds`) + statut du devis généré + `mileageAtEntry` de l'OR porteur + historique des OR du véhicule pour marquer un point comme traité.

**Valeur.** C'est du chiffre d'affaires déjà identifié et abandonné faute de mémoire. Un atelier qui relance ses points orange à six mois convertit sans prospection.

**Effet wahou.** Le client ouvre son espace et voit **la photo de son propre véhicule** avec « on avait vu ça en mars ». Personne ne fait ça aujourd'hui dans le segment indépendant.

**Différenciation.** Les DMS concurrents stockent les inspections comme des PDF morts. Faire de l'inspection un **backlog vivant par véhicule** est difficile à copier : ce n'est pas une feature, c'est un modèle de données que les concurrents n'ont pas.

**Complexité : moyenne.** Migration 058 : deux colonnes sur `inspection_report_items` (`resolved_at`, `resolved_by_repair_order_id`). Une requête `findUnresolvedByVehicle` (jointure via `inspection_reports → repair_orders → vehicle`). Un service, trois insertions d'UI, un bloc dans le portail. **Aucun nouvel écran.**

**Priorité : impact fort.**

---

### 🥈 2 — « Aujourd'hui » : la file d'attention

**Problème.** Le gérant ouvre l'application et voit des compteurs. Il doit encore décider seul de ce qui mérite son attention — donc il ouvre trois listes, il en oublie une, et il finit par gérer son atelier avec des post-it.

**Expérience.** Le tableau de bord ne s'ouvre plus sur des KPI mais sur **une liste ordonnée d'actions, chacune avec un bouton**. Rien d'autre. Les chiffres passent en second plan.

> **Aujourd'hui — 6 choses méritent votre attention**
>
> 🚗 **2 véhicules terminés, non récupérés** (Peugeot 208 depuis 3 j, Yamaha MT-07 depuis 5 j) → `Prévenir` · `Facturer`
> 🔧 **1 OR en attente de pièces depuis 6 jours** — OR-20260814-0002 → `Où en est la pièce ?`
> 📄 **3 devis sans réponse depuis 5 jours** — 1 840 € en jeu → `Relancer les 3`
> 💶 **1 240 € impayés**, dont une facture à 45 jours → `Relancer`
> 📅 **2 RDV demain non confirmés** → `Confirmer`
> 🛠️ **4 contrôles techniques sous 30 j sans RDV pris** → `Proposer un créneau`

**Intelligence métier.** Que des requêtes **déjà écrites ou triviales** : `findUnpaidSentOn`, `findByStatusAndValidUntil`, `countByGarageIdAndNextMotDateBetween`, `countVehiclesWithoutRecentVisit` (déjà implémentée, utilisée seulement dans un e-mail hebdomadaire que personne ne lit), OR `COMPLETED` sans facture liée, RDV `PENDING` à J+1.

**Valeur.** C'est la transformation d'un outil de consultation en outil de traitement. La métrique de succès devient « combien de lignes le gérant a soldées aujourd'hui », pas « combien d'écrans il a ouverts ».

**Effet wahou.** L'application dit *« le véhicule de Mme Renaud est prêt depuis mardi, personne ne l'a prévenue »*. Un gérant qui lit ça une fois ne referme plus l'application.

**Différenciation.** C'est l'inverse exact du réflexe des DMS, qui ajoutent des tableaux de bord. Ici on en **retire** un. Un concurrent qui a construit son produit autour de menus ne peut pas pivoter là-dessus sans tout refaire.

**Complexité : moyenne.** Un endpoint `GET /garages/{id}/dashboard/attention` renvoyant une liste typée `{severity, kind, label, count, amount, actionRoute}`, un composant liste, et **la suppression de `ReminderService`** (dont il reprend l'emplacement et corrige les défauts : dedup, respect du consentement, templates).

**Priorité : impact fort.**

---

### 🥉 3 — Le devis qui se valide ligne par ligne, et qui replanifie tout seul

**Problème.** Deux ruptures au moment le plus rentable du parcours :
1. Le client ne peut pas dire « ça oui, ça non ». Il refuse le tout, ou il appelle — donc il appelle.
2. Quand il accepte, l'atelier reçoit une notification et doit tout enchaîner à la main : créer l'OR, rappeler pour un créneau, saisir le RDV.

**Expérience.**
- *Client* — chaque ligne du devis porte une case, un court « pourquoi » (repris des notes de l'item d'inspection) et, quand elle existe, **la photo**. Il coche, le total se met à jour en direct, il signe une fois.
- *Refus partiel* — les lignes décochées **retombent automatiquement dans le carnet de santé** (proposition 1). Rien ne se perd, et personne n'a rien à ressaisir.
- *Garage* — notification : *« Devis DE-2026-0031 accepté partiellement — 320 € sur 780 € »*, avec **un seul bouton** : `Créer l'OR et proposer un créneau`. L'OR est créé depuis les lignes acceptées (`POST /repair-orders/from-quote/{id}` existe), et le client reçoit les 3 prochains créneaux compatibles (`AppointmentService.getNearestAvailableSlots` existe **et n'est utilisé nulle part ailleurs**).

**Intelligence métier.** `QuoteLine`, lien item d'inspection → ligne, `getNearestAvailableSlots`, conversion `from-quote`, durée de `GarageService`.

**Valeur.** Le devis partiel est la réalité de tous les ateliers ; aucun logiciel du segment ne le gère proprement. Et raccourcir « oui » → « créneau posé » de cinq actions à une, c'est du taux de transformation direct.

**Effet wahou.** Le client accepte à 21 h depuis son canapé, coche deux lignes sur quatre, choisit son créneau, et l'atelier trouve l'OR prêt le lendemain matin. **Zéro appel téléphonique.**

**Différenciation.** Combine trois briques que MPA a déjà et que les concurrents n'ont pas ensemble : signature électronique, réservation en ligne avec capacité, et inspection photo.

**Complexité : moyenne/forte.** Migration : `quote_lines.accepted` (booléen). Endpoint d'acceptation partielle (extension de `updateQuoteStatus`, **avec au passage la correction de `signedAt` / `signatureIp` manquants sur ce chemin**). Adaptation de `from-quote` pour ne reprendre que les lignes acceptées. UI portail. Toutes les briques existent.

**Priorité : impact fort.**

---

### Les 7 autres, en bref

**4. Kilométrage vivant.** Reconstituer la courbe kilométrique à partir de `RepairOrder.mileageAtEntry/Exit` et `VehicleReception.mileage` (les dates sont déjà là), en déduire un km/an réel, et calculer la prochaine échéance **au premier des deux seuils : date ou kilométrage**. Corrige au passage le bug d'égalité stricte de `sendMaintenanceReminders` / `sendMotReminders`, qui laisse des véhicules sans aucun rappel. Affichage : une jauge et une phrase — *« ~14 200 km/an · prochaine révision estimée mi-novembre »*. **Faible/moyenne · fort.**

**5. Mode atelier.** « Mon planning » devient « Mon atelier » : mes OR du jour dans l'ordre, avec ce qu'il y a à faire, **les mots du client** (`Appointment.clientNotes`, aujourd'hui jamais montrés au mécanicien), les photos du PV de réception, les points reportés connus, et trois gros boutons — *Démarrer* / *Attente pièces* / *Terminé*. Et on retire Factures et Devis de sa navigation. **Faible · fort.** *(Réutilise `RepairOrder.mechanic`, déjà en base et déjà affecté.)*

**6. Attente pièces qui parle.** Trois champs sur l'OR : pièce attendue, fournisseur, date prévue. À la date prévue, une ligne dans « Aujourd'hui ». Le client est informé **une fois** (« pièce prévue le 22 »), et à la réception un clic propose un créneau. **Faible · fort.**

**7. Le compte-rendu de fin d'intervention.** Au passage en `COMPLETED`, une page unique côté client : *voilà ce qu'on a fait · voilà les photos · voilà ce qu'on a vu et qui peut attendre · votre prochaine échéance*. Aujourd'hui l'information existe mais est éclatée en trois PDF, et **les photos n'atteignent jamais le web** (`photoUrl` absent de la réponse portail). **Faible/moyenne · fort.**

**8. Paiement en ligne.** Lien de paiement dans le portail et QR sur le PDF de facture. Le journal `InvoicePayment` accepte déjà un règlement daté avec méthode — un webhook appelant `applyDeposit` suffit côté modèle. **Moyenne · fort.**

**9. Un seul fil par véhicule.** Fusionner `AppointmentMessage` et les trois endpoints `/message` en un fil rattaché au **véhicule**, visible dans le portail, avec repli SMS. Un client sans RDV a enfin un fil. **Moyenne · moyen.**

**10. Catalogue qui apprend.** Une ligne libre saisie trois fois à prix voisin → *« l'ajouter au catalogue ? »*. Un article catalogue dont le prix facturé réel s'écarte du `defaultPriceHt` → signalé. Et sur le formulaire d'OR, les 5 prestations les plus facturées en chips. **Faible · moyen.**

---

## 6. Différenciation face aux logiciels concurrents

### Ce que les concurrents font mieux aujourd'hui

| Domaine | Réalité |
|---|---|
| **Catalogue technique** | TecDoc / TecAlliance : identification des pièces par VIN, temps barémés constructeur. C'est leur vraie barrière. |
| **Commande fournisseur** | Connexion directe Autodistribution, Alliance, Groupauto depuis l'OR. |
| **Stock** | Inventaire valorisé, seuils, mouvements. |
| **Comptabilité** | Connecteurs Sage / Cegid / EBP natifs. |
| **Ancienneté** | Réseau de revendeurs, formation terrain, habitudes de 15 ans. |

### Ce que Mon Petit Atelier fait déjà mieux

- **La réservation en ligne.** Page publique par slug, QR code, OTP, holds, capacité multi-baies. Chez la plupart des concurrents c'est un module payant, mal fait, ou inexistant.
- **Le portail client.** Devis signable, factures, OR, PV de réception, préférences RGPD granulaires. Rare et incomplet ailleurs.
- **La conformité facturation prête à l'emploi.** Médiateur, franchise 293 B, FEC, avoirs partiels, séquences par garage, blocage de suppression légale. Chez les concurrents, c'est souvent un paramétrage que le garage rate.
- **Le PV de réception photo.** Protection litige réelle. Peu répandu dans le segment indépendant.
- **Moto et cycle en natif.** Les DMS auto traitent la moto comme une auto plus petite. Ici c'est typé jusqu'à la checklist de réception.
- **La lisibilité mobile.** Le produit se tient debout, dans l'atelier. La quasi-totalité des concurrents sont des logiciels de comptoir.

### Les irritants classiques du secteur — et où en est MPA

| Irritant | MPA |
|---|---|
| Interface 2005, 40 champs par écran | ✅ Évité |
| Installation, licence poste, VPN | ✅ Évité (web + PWA) |
| Facture non conforme sans le savoir | ✅ Bloqué à la source |
| Double saisie devis → OR → facture | ✅ Résolu |
| Double saisie kilométrage et constats | ❌ **Toujours présent** |
| « Où en est ma voiture ? » au téléphone | ⚠️ Portail existant, mais aucune notification proactive de progression |
| Devis oubliés | ⚠️ Relance auto J+2 uniquement, invisible dans l'app |
| Pièces en attente sans suivi | ❌ **Non traité** |
| Véhicules finis non récupérés | ❌ **Invisible** |

### Ce qu'il ne faut **pas** copier

- **La gestion de stock valorisée (FIFO/LIFO/CUMP)** telle que prévue en Q3 2026 dans la roadmap actuelle. Un atelier de 1 à 5 personnes ne fait pas d'inventaire tournant : il achète à la commande. Une simple **référence de pièce + fournisseur + date prévue** sur l'OR (proposition 6) couvre 90 % du besoin pour 5 % de l'effort. Le reste est un puits sans fond qui alourdira chaque écran.
- **Les connecteurs Sage / Cegid / QuickBooks.** L'export FEC existe déjà et suffit à l'expert-comptable d'un indépendant.
- **Le wallet client, le paiement 3x/4x.** Panier moyen trop faible, complexité réglementaire disproportionnée.
- **Les widgets de tableau de bord personnalisables.** C'est exactement le contraire de la direction produit à prendre : demander à l'utilisateur de configurer ce que l'application devrait décider.
- **Un chatbot IA.** Aucun gérant d'atelier ne veut converser avec son logiciel. Il veut une liste courte et juste.

### « Pourquoi un gérant choisirait Mon Petit Atelier ? »

> Parce que c'est le seul qui est prêt le jour de l'installation, qui tient dans une poche, et qui produit des factures que son comptable ne lui renverra pas — et parce qu'il peut prendre des RDV en ligne dès le premier soir, sans module supplémentaire.

### « Pourquoi, après 6 mois, ne pourrait-il plus revenir en arrière ? »

**Parce que le logiciel connaîtra son parc mieux que lui.**

Au bout de six mois, l'application détient : les points d'usure relevés et non traités sur 200 véhicules, avec photos et dates ; la courbe kilométrique réelle de chacun ; ce que chaque client accepte et refuse ; qui paie et qui ne paie pas ; qui pose des lapins.

Excel et l'ancien DMS gardent les factures. Mon Petit Atelier garde **la connaissance du parc**. Et cette connaissance ne se saisit pas : elle se constitue toute seule, pendant que le mécanicien fait son travail. C'est le seul avantage véritablement difficile à reproduire — un concurrent peut copier un écran en un mois, il ne peut pas copier deux ans d'historique d'inspections.

---

## 7. Le potentiel du portail client

Le portail est aujourd'hui **complet mais passif** : cinq compteurs, des listes, des PDF. Il informe. Il ne rassure pas, il ne fait pas décider, il n'évite pas les appels.

**Le principe directeur : ne pas donner plus d'informations, donner la bonne au bon moment.**

### Cinq changements qui transforment le portail en avantage concurrentiel

**a) La photo doit arriver.**
`photoUrl` est simplement absent de la réponse `getInspectionReport` du portail. Une ligne de code. La photo de son propre disque de frein fait plus pour la confiance que dix e-mails. C'est le meilleur rapport valeur/effort de tout l'audit.

**b) Le « pourquoi » avant le « combien ».**
Sur un devis, le client voit un montant. Il devrait voir, ligne par ligne : la photo, le constat du mécanicien (`InspectionReportItem.notes`, déjà saisi), et le niveau d'urgence (🔴 à faire / 🟠 peut attendre). Les données existent, elles ne sont pas transmises. Un client qui comprend valide vite ; un client qui ne comprend pas appelle, puis compare.

**c) Trois états, pas quinze.**
Le suivi de réparation actuel affiche un stepper à quatre étapes calqué sur les statuts internes. Un client veut savoir trois choses : *on a commencé* / *on attend une pièce, prévue le 22* / *c'est prêt, venez quand vous voulez avant 18 h*. Chaque changement d'état pousse une notification. C'est ce qui supprime réellement les appels.

**d) Un devis qui se négocie sans téléphone.**
Cases à cocher par ligne (proposition 3), total en direct, signature unique, et — s'il y a un doute — un bouton `Poser une question` qui ouvre le fil (proposition 9) plutôt qu'un appel à 11 h en pleine intervention.

**e) L'après-passage.**
Aujourd'hui, une fois la facture payée, le portail n'a plus rien à dire. Il devrait porter : *« Prochaine révision estimée mi-novembre, vers 92 000 km »* et *« 2 points signalés en mars n'ont pas été traités »* — avec, à chaque fois, un bouton `Prendre RDV` qui atterrit directement sur le tunnel de réservation existant.

**Résultat visé.** Le portail cesse d'être une archive et devient le canal par lequel le client revient. C'est aussi le meilleur levier de rétention pour l'atelier : un client qui a son historique quelque part y reste.

---

## 8. La vision « copilote de l'atelier »

**Ce que ce n'est pas.** Un chatbot. Un score. Une IA générative sur les données du garage.

**Ce que c'est.** Une seule règle produit :

> À tout moment, l'application sait dire **ce qui mérite l'attention maintenant**, et pour chaque chose, elle propose **une action en un clic**. Le reste se tait.

Un atelier réel, c'est le téléphone qui sonne, un client qui arrive sans prévenir, une pièce qui n'est pas livrée, un devis en suspens et un véhicule prêt que personne n'a réclamé. Le gérant ne manque pas d'informations : il manque de **hiérarchie**. Un logiciel qui l'aide, c'est un logiciel qui trie à sa place.

### Les règles du copilote (toutes calculables sur l'existant)

| Signal détecté | Données utilisées | Action proposée |
|---|---|---|
| Véhicule terminé non récupéré | OR `COMPLETED` + `updatedAt` | Prévenir le client |
| Véhicule terminé non facturé | OR `COMPLETED` sans facture liée | Facturer en un clic |
| Pièce attendue en retard | OR `WAITING_PARTS` + date prévue | Relancer le fournisseur |
| Devis en sommeil | `Quote.SENT` + `sentAt` | Relancer / appeler |
| Devis expirant sous 3 jours et gros montant | `validUntil` + `totalTtc` | Appeler (pas relancer) |
| Impayé au-delà du seuil | `InvoicePayment` vs `totalTtc` + `dueDate` | Relancer |
| Client à risque de lapin | `AppointmentStatus.NO_SHOW` récurrent | Demander confirmation à la prise de RDV |
| Échéance CT/révision sans RDV | `nextMotDate` + km/an calculé | Proposer un créneau |
| Point rouge non traité > 60 j | `InspectionReportItem` non résolu | Relancer avec la photo |
| Client absent depuis 14 mois | `countVehiclesWithoutRecentVisit` (déjà écrite) | Campagne de retour |
| Journée en surcharge | RDV du jour vs `maxConcurrentAppointments` × durées | Alerter avant, pas après |

**Un principe de discipline : le copilote a le droit de se taire.** Une liste vide (« rien ne réclame votre attention ») est un excellent résultat, et c'est ce qui rend crédibles les jours où elle n'est pas vide. Le pire scénario est une liste toujours pleine de bruit : elle sera ignorée en trois semaines. Chaque règle doit être **désactivable individuellement**, et une ligne écartée deux fois ne doit plus revenir.

---

## 9. Roadmap recommandée

### 🔥 Quick wins — beaucoup de valeur, peu de développement

| Chantier | Effort réel dans ce dépôt |
|---|---|
| **Photos d'inspection dans le portail** | Ajouter `photoUrl` à `ClientPortalController.getInspectionReport` + affichage. **< 1 j.** |
| **Corriger les rappels CT/révision** | Passer de l'égalité stricte de date à `nextServiceDate <= today + daysBefore` non encore relancé, en s'appuyant sur `ReminderDedupService` déjà en place. **1 j.** |
| **Supprimer `ReminderService`** | Retirer le bouton du tableau de bord, la classe et l'endpoint. Supprime un risque de double envoi et de non-respect de `emailOptOut`. **1 j.** |
| **Remonter les OR `COMPLETED` dans la vue journée** | Une ligne dans le filtre de `getDayOverview`, plus une section « prêts à restituer ». **1 j.** |
| **Mode atelier (n°5)** | Nouveau chargement d'écran sur endpoints existants + filtrage de la sidebar. **3–4 j.** |
| **Attente pièces qui parle (n°6)** | 1 migration (3 colonnes), 1 modal, 1 règle dans « Aujourd'hui ». **3–4 j.** |
| **`signedAt` / `signatureIp` sur l'acceptation portail** | Alignement sur `QuoteController`. **0,5 j.** |
| **Catalogue qui apprend (n°10)** | Requête d'agrégation sur les lignes + suggestion. **3 j.** |

### 🚀 Gros différenciateurs

| Chantier | Effort |
|---|---|
| **Carnet de santé du véhicule (n°1)** | Migration + requête + service + 3 encarts + bloc portail. **2 semaines.** |
| **« Aujourd'hui » (n°2)** | Endpoint d'agrégation multi-règles + écran + réglages de bruit. **2 semaines.** |
| **Devis ligne par ligne + replanification (n°3)** | Migration + acceptation partielle + adaptation `from-quote` + UI portail + envoi de créneaux. **3 semaines.** |
| **Kilométrage vivant (n°4)** | Service de reconstitution + affichage + refonte des échéances. **1,5 semaine.** |
| **Compte-rendu de fin d'intervention (n°7)** | Agrégation + vue portail + e-mail. **1,5 semaine.** |
| **Paiement en ligne (n°8)** | Prestataire + webhook → `applyDeposit` + QR sur PDF + portail. **3 semaines** (dont conformité et tests). |

### 🧠 Vision long terme (12–24 mois)

- **Le carnet de santé qui suit le véhicule, pas le garage.** Un client qui déménage retrouve l'historique de sa voiture. À terme, un carnet d'entretien numérique transférable — argument massif à la revente du véhicule, et raison pour le client d'exiger un atelier équipé de MPA.
- **Des durées apprises.** Aujourd'hui `GarageService.durationMinutes` est déclaratif. En horodatant les transitions d'OR (`IN_PROGRESS` → `COMPLETED`), l'application apprend la durée réelle par type d'intervention, par mécanicien, et propose un planning qui tient — au lieu d'un planning théorique.
- **Marge par prestation.** Un prix d'achat optionnel sur les lignes `PART` suffit à répondre à la seule question stratégique que se pose un gérant : *qu'est-ce qui me rapporte vraiment ?* Aucun concurrent du segment ne la rend lisible.
- **Réseau d'ateliers.** Le multi-établissement figure déjà au backlog. Combiné au carnet de santé, il ouvre les groupements d'indépendants — un marché où les DMS traditionnels sont chers et rigides.

---

## 10. Vision produit à 2 ans

> **Mon Petit Atelier n'est pas le logiciel qui fait le plus de choses. C'est celui qui sait, chaque matin, ce que l'atelier doit faire aujourd'hui — et qui s'en souvient six mois plus tard.**

Trois convictions pour tenir cette ligne :

**1. Chaque nouvelle fonctionnalité doit retirer une décision à l'utilisateur, pas lui en ajouter une.**
Test à appliquer systématiquement : si une fonctionnalité s'accompagne d'un nouveau paramètre, d'un nouvel onglet ou d'un nouveau champ obligatoire, elle est probablement mal conçue. Les six meilleures propositions de cet audit n'ajoutent **aucun écran de navigation** — elles enrichissent des écrans déjà ouverts tous les jours.

**2. La donnée saisie une fois doit resservir trois fois.**
Le kilométrage saisi au PV de réception doit alimenter l'OR, la courbe kilométrique et la prochaine échéance. La photo prise à l'inspection doit apparaître dans le devis, dans le portail et dans le carnet de santé. C'est le vrai moteur de la valeur — et c'est ce qui rend chaque saisie supportable pour le mécanicien.

**3. La barrière concurrentielle n'est pas fonctionnelle, elle est mémorielle.**
Un concurrent copie un écran en un mois. Il ne copie pas deux ans de constats d'usure photographiés, de courbes kilométriques et d'habitudes clients. **Tout ce qui accumule cette mémoire est prioritaire ; tout ce qui ne fait que l'afficher est secondaire.**

Si l'on ne devait retenir qu'une phrase de cet audit : **le produit a fini de construire son moteur, il doit maintenant construire sa mémoire.**
