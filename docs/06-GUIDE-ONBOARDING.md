# Mon Petit Atelier - Guide d'Onboarding Client

Bienvenue dans **Mon Petit Atelier** ! 🎉

Ce guide vous accompagne pour démarrer rapidement et réussir votre transformation digitale.

---

## 📑 Table des matières

1. [Démarrage rapide en 30 minutes](#1-démarrage-rapide-en-30-minutes)
2. [Questions fréquentes des garages](#2-questions-fréquentes-des-garages)
3. [Guide support](#3-guide-support)

---

# 1. Démarrage rapide en 30 minutes

## ⏱️ Votre checklist pour être opérationnel

### ✅ Étape 1 : Configuration du garage (10 minutes)

#### 1.1 Connexion à votre compte

1. Rendez-vous sur [app.monpetitatelier.fr](https://app.monpetitatelier.fr)
2. Connectez-vous avec vos identifiants reçus par email
3. **Changez votre mot de passe** lors de la première connexion

#### 1.2 Compléter les informations du garage

1. Allez dans **Paramètres** → **Mon garage**

2. Renseignez :
   
   - ✏️ Nom commercial du garage
   - ✏️ SIRET (obligatoire pour les factures)
   - ✏️ Adresse complète
   - ✏️ Téléphone principal
   - ✏️ Email de contact
   - ✏️ Description courte (visible par les clients)
   - ✏️ Type de garage : Automobile ou Cycle

3. **Uploadez votre logo**
   
   - Format : PNG ou JPG
   - Dimensions recommandées : 300x300 pixels
   - Poids max : 2 MB
   - Il apparaîtra sur tous vos documents PDF

4. Cliquez sur **Enregistrer**

---

### ✅ Étape 2 : Créer votre catalogue de services (10 minutes)

#### 2.1 Ajouter vos services

1. Allez dans **Paramètres** → **Services**
2. Cliquez sur **+ Nouveau service**
3. Pour chaque service, renseignez :
   - 🔧 **Nom** : Ex: "Vidange complète"
   - 📝 **Description** : Ex: "Vidange moteur + filtre à huile + contrôle général"
   - ⏰ **Durée** : Ex: 60 minutes (utilisé pour le calcul des créneaux)
   - 💰 **Prix indicatif** : Ex: 79.90€ (affiché lors de la réservation)

---

### ✅ Étape 3 : Configurer vos disponibilités (5 minutes)

#### 3.1 Définir vos horaires d'ouverture

1. Allez dans **Paramètres** → **Disponibilités**
2. Pour chaque jour de la semaine, configurez :
   - ✅ **Actif** : Cochez si vous êtes ouvert
   - ⏰ **Horaire matin** : Ex: 08:00 - 12:00
   - ⏰ **Horaire après-midi** : Ex: 14:00 - 18:00
   - ⏱️ **Durée des créneaux** : 30 minutes (recommandé)

**Exemple de configuration** :

```
Lundi    : 08:00-12:00 | 14:00-18:00 | Créneaux 30 min ✅
Mardi    : 08:00-12:00 | 14:00-18:00 | Créneaux 30 min ✅
Mercredi : 08:00-12:00 | Fermé        | Créneaux 30 min ✅
Jeudi    : 08:00-12:00 | 14:00-18:00 | Créneaux 30 min ✅
Vendredi : 08:00-12:00 | 14:00-18:00 | Créneaux 30 min ✅
Samedi   : 09:00-12:00 | Fermé        | Créneaux 30 min ✅
Dimanche : Fermé        | Fermé        | ❌
```

3. Cliquez sur **Enregistrer**

#### 3.2 Ajouter les fermetures exceptionnelles

1. Allez dans **Paramètres** → **Jours de fermeture**
2. Ajoutez vos congés prévus :
   - 📅 Date de fermeture
   - 📝 Raison : "Congés d'été", "Formation", "Jour férié"
3. Ces dates seront automatiquement exclues de la réservation en ligne

---

### ✅ Étape 4 : Tester la réservation en ligne (5 minutes)

#### 5.1 Accéder à votre page publique

1. Votre URL publique : `https://app.monpetitatelier.fr/public/booking/[votre-slug]`
2. Ouvrez cette URL dans un nouvel onglet 

#### 5.2 Faire un test de réservation

1. Remplissez le formulaire :
   
   - **Étape 1** : Informations client (utilisez un email de test)
   - **Étape 2** : Véhicule (immatriculation fictive : AA-123-BB)
   - **Étape 3** : Sélectionnez un service
   - **Étape 4** : Choisissez un créneau disponible
   - **Étape 5** : Validez

2. Vérifiez :
   
   - ✅ Email de confirmation reçu
   - ✅ Rendez-vous visible dans votre interface garage
   - ✅ Client et véhicule créés automatiquement

3. **Supprimez ce rendez-vous test** pour ne pas encombrer votre planning

#### 5.3 Intégrer le widget sur votre site

Si vous avez un site web, intégrez le bouton de réservation :

**Code HTML à copier** (disponible dans Paramètres → Intégration) :

```html
<a href="https://app.monpetitatelier.fr/public/booking/votre-slug"
   class="btn-rdv"
   target="_blank">
   📅 Prendre rendez-vous
</a>
```

Ou utilisez l'iframe pour intégration complète :

```html
<iframe src="https://app.monpetitatelier.fr/public/booking/votre-slug"
        width="100%"
        height="800px"
        frameborder="0">
</iframe>
```

---

## 🎉 Félicitations !

### Votre garage est prêt à recevoir des réservations en ligne !

**Prochaines étapes recommandées** :

1. 📲 **Communiquez l'info à vos clients**
   
   - Email à votre base clients
   - Post sur vos réseaux sociaux
   - Affichette en atelier

2. 📚 **Explorez les fonctionnalités avancées**
   
   - Créez un devis et transformez-le en facture
   - Testez la messagerie avec un client
   - Explorez les statistiques du dashboard

3. 🎓 **Réservez votre formation personnalisée**

---

# 2. Questions fréquentes des garages

## 🔐 Compte & Sécurité

### Q : Comment changer mon mot de passe ?

**R :** Allez dans **Mon profil** (icône en haut à droite) → **Sécurité** → **Changer le mot de passe**

### Q : J'ai oublié mon mot de passe, comment le récupérer ?

**R :** Sur la page de connexion, cliquez sur **Mot de passe oublié**. Vous recevrez un email avec un lien de réinitialisation valide 1 heure.

### Q : Mes données sont-elles sécurisées ?

**R :** Oui. Nous utilisons :

- Chiffrement SSL/TLS (256-bit)
- Hébergement en France (data centers certifiés)
- Sauvegardes quotidiennes (rétention 30 jours)
- Conformité RGPD stricte
- Authentification sécurisée (JWT)

### Q : Qui peut voir les données de mon garage ?

**R :** Seuls les utilisateurs que vous créez ont accès à vos données. Chaque garage est totalement isolé. Nos équipes techniques n'accèdent à vos données qu'avec votre autorisation explicite pour du support.

---

## 📅 Rendez-vous & Planning

### Q : Un client a réservé en ligne, dois-je confirmer ?

**R :** Le rendez-vous est en statut **PENDING** (en attente). Vous devez :

1. Vérifier les informations
2. Cliquer sur **Confirmer**
3. Le client reçoit automatiquement un email de confirmation

💡 **Option** : Vous pouvez activer la confirmation automatique dans Paramètres → Réservation

### Q : Comment annuler un rendez-vous ?

**R :**

1. Ouvrez le rendez-vous
2. Cliquez sur **Annuler**
3. Saisissez une raison (optionnel)
4. Le client est notifié par email automatiquement

### Q : Puis-je modifier l'heure d'un rendez-vous ?

**R :** Oui. Ouvrez le rendez-vous → **Modifier** → Changez la date/heure → **Enregistrer**. Le client reçoit une notification du changement.

### Q : Comment bloquer un créneau pour une intervention longue ?

**R :** Créez un rendez-vous manuellement :

1. **Rendez-vous** → **+ Nouveau**
2. Sélectionnez client et véhicule
3. Choisissez l'heure de début et de fin (peut dépasser la durée d'un service standard)
4. Le créneau sera bloqué pour la réservation en ligne

### Q : Puis-je assigner un rendez-vous à un mécanicien spécifique ?

**R :** Oui. Ouvrez le rendez-vous → **Assigner un mécanicien** → Sélectionnez dans la liste → **Enregistrer**

### Q : Les clients peuvent-ils annuler en ligne ?

**R :** Actuellement, non. Les clients doivent vous contacter. Cette fonctionnalité sera ajoutée prochainement.

---

## 👥 Clients & Véhicules

### Q : Comment créer un client manuellement ?

**R :**

1. **Clients** → **+ Nouveau client**
2. Remplissez le formulaire (email et téléphone sont obligatoires)
3. Cliquez sur **Enregistrer**

### Q : Comment ajouter un véhicule à un client existant ?

**R :**

1. Ouvrez la fiche client
2. Section **Véhicules** → **+ Ajouter un véhicule**
3. Renseignez immatriculation, marque, modèle, etc.
4. Cliquez sur **Enregistrer**

### Q : Un client a plusieurs véhicules, comment gérer ?

**R :** Un client peut avoir autant de véhicules que nécessaire. Lors de la prise de rendez-vous, vous sélectionnez le véhicule concerné.

### Q : Comment rechercher un client ?

**R :**

- Dans **Clients**, utilisez la barre de recherche
- Recherche par : nom, prénom, email, téléphone
- Les résultats s'affichent en temps réel

### Q : Comment supprimer un client ?

**R :**

1. Ouvrez la fiche client
2. Cliquez sur **Supprimer**
3. **Attention** : La suppression est définitive. Les rendez-vous passés seront anonymisés (conformité RGPD).

💡 **Alternative** : Marquez le client comme "inactif" pour le masquer sans supprimer l'historique.

---

## 📄 Devis, Ordres de Réparation & Factures

### Q : Comment créer un devis ?

**R :**

1. **Devis** → **+ Nouveau devis**
2. Sélectionnez client et véhicule
3. Ajoutez des lignes :
   - **Main-d'œuvre** : Description, nombre d'heures, taux horaire
   - **Pièces** : Désignation, quantité, prix unitaire
4. Les totaux HT, TVA, TTC se calculent automatiquement
5. Cliquez sur **Enregistrer**

### Q : Comment envoyer un devis au client ?

**R :**

1. Ouvrez le devis
2. Cliquez sur **Envoyer par email**
3. Vérifiez l'adresse email du client
4. Le PDF est généré et envoyé automatiquement
5. Le statut passe à **SENT** (Envoyé)

### Q : Le client peut-il accepter le devis en ligne ?

**R :** Oui ! Si le client a un compte sur l'espace client :

1. Il reçoit une notification
2. Il consulte le devis en PDF
3. Il clique sur **Accepter** ou **Refuser**
4. Vous êtes notifié immédiatement

### Q : Comment transformer un devis en ordre de réparation ?

**R :**

1. Ouvrez le devis accepté
2. Cliquez sur **Créer un ordre de réparation**
3. L'OR est pré-rempli avec les lignes du devis
4. Vous pouvez modifier/ajouter des lignes pendant l'intervention

### Q : Comment créer un ordre de réparation depuis un rendez-vous ?

**R :**

1. Ouvrez le rendez-vous (statut **IN_PROGRESS** ou **COMPLETED**)
2. Cliquez sur **Créer un ordre de réparation**
3. L'OR est pré-rempli avec :
   - Client et véhicule
   - Service réservé (ligne main-d'œuvre)
4. Ajoutez les pièces utilisées
5. Enregistrez

### Q : Comment suivre l'avancement d'une réparation ?

**R :** Les ordres de réparation ont plusieurs statuts :

- **DRAFT** : Brouillon (en cours de rédaction)
- **IN_PROGRESS** : En cours (travaux commencés)
- **WAITING_PARTS** : En attente de pièces
- **COMPLETED** : Terminé (prêt à facturer)
- **INVOICED** : Facturé

Changez le statut au fur et à mesure de l'avancement.

### Q : Comment facturer un ordre de réparation ?

**R :**

1. Ouvrez l'OR avec statut **COMPLETED**
2. Cliquez sur **Créer une facture**
3. La facture est générée avec toutes les lignes de l'OR
4. Vérifiez et cliquez sur **Émettre**
5. Le numéro de facture est attribué automatiquement
6. L'OR passe en statut **INVOICED**

### Q : Le numéro de facture est-il conforme à la législation ?

**R :** Oui. Nous générons des numéros de facture conformes à la réglementation française :

- Séquence unique et chronologique
- Format : FACT-2026-0001
- Aucun trou dans la numérotation
- Mentions légales obligatoires incluses (SIRET, TVA, etc.)

### Q : Comment marquer une facture comme payée ?

**R :**

1. Ouvrez la facture
2. Cliquez sur **Marquer comme payée**
3. Saisissez la date et le moyen de paiement (Espèces, CB, Virement, Chèque)
4. Le statut passe à **PAID**

### Q : Comment gérer les factures impayées ?

**R :**

1. Tableau de bord → Vous voyez le nombre de factures **OVERDUE** (échéance dépassée)
2. **Factures** → Filtrer par statut "Impayé"
3. Ouvrez une facture impayée → **Envoyer une relance** (email automatique)
4. Possibilité de relancer à J+30, J+60, etc.

---

## ⚙️ Paramètres & Configuration

### Q : Comment changer mon logo ?

**R :** **Paramètres** → **Mon garage** → Section Logo → **Changer** → Uploadez une image → **Enregistrer**

### Q : Comment modifier mes horaires d'ouverture ?

**R :** **Paramètres** → **Disponibilités** → Modifiez les horaires → **Enregistrer**

💡 **Note** : Les rendez-vous déjà pris ne sont pas affectés. Seuls les nouveaux créneaux disponibles changent.

### Q : Comment ajouter un jour de fermeture (congés) ?

**R :**

1. **Paramètres** → **Jours de fermeture**
2. **+ Ajouter une fermeture**
3. Sélectionnez la date et saisissez la raison
4. Cliquez sur **Enregistrer**

⚠️ **Alerte** : Si des RDV sont déjà pris à cette date, vous serez prévenu. Vous devrez les déplacer manuellement.

### Q : Comment personnaliser les emails envoyés aux clients ?

**R :** Actuellement, les templates d'emails sont standardisés. La personnalisation sera disponible dans une prochaine version.

---

## 💬 Communication

### Q : Comment envoyer un message à un client ?

**R :**

1. Ouvrez un rendez-vous lié au client
2. Onglet **Messages**
3. Tapez votre message → **Envoyer**
4. Le client reçoit une notification email (s'il n'est pas connecté)

### Q : Le client peut-il répondre ?

**R :** Oui. Depuis son espace client, il voit le message et peut répondre. Vous recevez une notification.

### Q : Les messages sont-ils sauvegardés ?

**R :** Oui, tous les échanges sont conservés dans l'historique du rendez-vous.

---

## 📊 Statistiques & Reporting

### Q : Quelles statistiques puis-je consulter ?

**R :** Le dashboard affiche :

- Rendez-vous du jour et de la semaine
- Nombre total de clients
- Nombre de véhicules
- Ordres de réparation en cours
- Devis en attente
- Factures impayées (montant)

### Q : Puis-je exporter mes données ?

**R :** Oui :

- **Clients** : Export Excel avec filtres
- **Factures** : Export comptable FEC (pour expert-comptable)
- **Rapports** : Export PDF de différents rapports

### Q : Comment voir l'évolution de mon chiffre d'affaires ?

**R :**

1. **Rapports** → **Financier**
2. Sélectionnez la période (mois, trimestre, année)
3. Visualisez les graphiques et tableaux
4. Exportez en Excel ou PDF

---

## 🔌 Intégrations

### Q : Puis-je connecter Mon Petit Atelier à mon logiciel de comptabilité ?

**R :**

- **Export FEC** : Disponible (format standard français)

💡 **Actuellement** : Exportez vos factures en FEC et importez dans votre logiciel.

### Q : Y a-t-il une application mobile ?

**R :** Pas encore.

💡 **Actuellement** : Le site web est responsive et fonctionne parfaitement sur mobile/tablette.

---

## 🔔 Notifications

### Q : Je ne reçois pas les notifications par email, pourquoi ?

**R :** Vérifiez :

1. Vos **spams/courrier indésirable**
2. Que votre email est correct dans **Mon profil**
3. Que les notifications sont activées : **Paramètres** → **Notifications**

### Q : Puis-je recevoir des notifications par SMS ?

**R :** Cette fonctionnalité sera disponible prochainement avec intégration Twilio.

---



## 🆘 Problèmes courants & Solutions

### 🔐 Problème : Je ne peux pas me connecter

**Solutions** :

1. Vérifiez que votre email est correct (pas d'espace avant/après)
2. Vérifiez Caps Lock (majuscules)
3. Cliquez sur **Mot de passe oublié** pour réinitialiser
4. Videz le cache de votre navigateur (Ctrl+Shift+Suppr)
5. Essayez un autre navigateur (Chrome, Firefox, Edge)

### 📅 Problème : Aucun créneau n'est disponible pour la réservation

**Causes possibles** :

1. Vérifiez que les **Disponibilités** sont configurées
2. Vérifiez qu'il n'y a pas de **Jour de fermeture** sur toutes les dates
3. Vérifiez que le **Service** a une durée définie
4. Vérifiez que des créneaux ne sont pas tous déjà réservés

**Solution** : **Paramètres** → **Disponibilités** → Configurez au moins un jour actif

### 📄 Problème : Le PDF ne se génère pas

**Solutions** :

1. Vérifiez que votre **logo** n'est pas trop lourd (< 2 MB)
2. Vérifiez que le **SIRET** est renseigné (obligatoire pour factures)
3. Essayez avec un autre navigateur
4. Contactez le support si le problème persiste

### 💳 Problème : Le client dit ne pas avoir reçu l'email

**Solutions** :

1. Vérifiez que l'**email du client** est correct
2. Demandez-lui de vérifier ses **spams**
3. Renvoyez l'email depuis la plateforme : Ouvrir l'élément → **Renvoyer par email**
4. Téléchargez le PDF et envoyez-le manuellement

*Guide d'onboarding v1.0 - Janvier 2026*
