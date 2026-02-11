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
   - ✏️ Type de garage : Automobile ou Moto

3. **Uploadez votre logo**
   - Format : PNG ou JPG
   - Dimensions recommandées : 300x300 pixels
   - Poids max : 2 MB
   - Il apparaîtra sur tous vos documents PDF

4. **Personnalisez votre URL publique**
   - Slug : `mon-garage-lyon` (exemple)
   - Votre page publique sera : `monpetitatelier.fr/public/mon-garage-lyon`

5. Cliquez sur **Enregistrer**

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

#### 2.2 Services recommandés pour démarrer
Voici une liste de services courants à ajouter :

**Entretien courant** :
- Vidange simple (30 min - 49€)
- Vidange complète (60 min - 79€)
- Révision 15 000 km (90 min - 150€)
- Révision 30 000 km (120 min - 250€)

**Freinage** :
- Plaquettes avant (60 min - 120€)
- Plaquettes arrière (60 min - 110€)
- Disques + plaquettes AV (90 min - 280€)

**Pneumatiques** :
- Montage 4 pneus (60 min - 80€)
- Permutation des roues (30 min - 30€)
- Géométrie + équilibrage (45 min - 60€)

**Diagnostic** :
- Diagnostic électronique (30 min - 50€)
- Contrôle avant CT (45 min - 60€)

💡 **Astuce** : Vous pourrez ajouter d'autres services au fur et à mesure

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

💡 **Astuce** : Les jours fériés français sont pré-chargés, vous pouvez les supprimer si vous êtes ouvert

---

### ✅ Étape 4 : Créer vos premiers utilisateurs (5 minutes)

#### 4.1 Ajouter les membres de votre équipe
1. Allez dans **Administration** → **Utilisateurs**
2. Cliquez sur **+ Nouvel utilisateur**
3. Renseignez :
   - 👤 Prénom et nom
   - 📧 Email (sera utilisé pour la connexion)
   - 🔐 Mot de passe temporaire (l'utilisateur pourra le changer)
   - 🎭 Rôle :
     - **GARAGE_OWNER** : Accès complet, administration
     - **MECHANIC** : Utilisation opérationnelle (RDV, clients, OR, factures)
     - **CLIENT** : Accès espace client uniquement (ne pas utiliser pour votre équipe)

4. Cliquez sur **Créer**

**Email automatique** : L'utilisateur reçoit un email avec ses identifiants et un lien de connexion

#### 4.2 Rôles recommandés
- **Gérant** → GARAGE_OWNER
- **Chef d'atelier** → GARAGE_OWNER ou MECHANIC
- **Mécaniciens** → MECHANIC
- **Secrétariat** → MECHANIC (accès limité possible dans une prochaine version)

---

### ✅ Étape 5 : Tester la réservation en ligne (5 minutes)

#### 5.1 Accéder à votre page publique
1. Votre URL publique : `https://app.monpetitatelier.fr/public/booking/[votre-slug]`
2. Ouvrez cette URL dans un nouvel onglet (mode navigation privée recommandé)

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

2. 📊 **Importez vos clients existants**
   - Allez dans **Clients** → **Importer**
   - Téléchargez le modèle CSV
   - Remplissez et uploadez (ou demandez notre aide)

3. 📚 **Explorez les fonctionnalités avancées**
   - Créez un devis et transformez-le en facture
   - Testez la messagerie avec un client
   - Explorez les statistiques du dashboard

4. 🎓 **Réservez votre formation personnalisée**
   - 2h en visio pour maîtriser toutes les fonctionnalités
   - Inclus dans votre abonnement
   - Contactez support@monpetitatelier.fr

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
**R :** Actuellement, non. Les clients doivent vous contacter. Cette fonctionnalité sera ajoutée prochainement (Q2 2026).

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

### Q : Puis-je importer ma base clients existante ?
**R :** Oui !
1. **Clients** → **Importer**
2. Téléchargez le modèle CSV
3. Remplissez le fichier (colonnes : prénom, nom, email, téléphone, etc.)
4. Uploadez le fichier
5. Les clients sont créés automatiquement

💡 **Aide disponible** : Contactez-nous, nous pouvons le faire pour vous gratuitement.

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
**R :** Actuellement, les templates d'emails sont standardisés. La personnalisation sera disponible dans une prochaine version (Q2 2026).

💡 **Workaround** : Ajoutez un message personnalisé dans les notes du rendez-vous, visible par le client.

---

## 🏢 Multi-ateliers

### Q : Comment ajouter un deuxième garage ?
**R :**
1. **Administration** → **Garages**
2. **+ Nouveau garage**
3. Renseignez les informations (nom, SIRET, adresse, etc.)
4. Configurez les services et disponibilités
5. Créez des utilisateurs spécifiques ou partagés

💡 **Plan requis** : Disponible à partir du plan Premium (5 garages max) ou Enterprise (illimité)

### Q : Un client peut-il réserver dans plusieurs de mes garages ?
**R :** Oui ! Les clients sont automatiquement partagés entre vos garages. Ils apparaissent dans la base de tous vos établissements.

### Q : Comment voir les stats globales de tous mes garages ?
**R :**
1. Sélecteur de garage (en haut à gauche) → **Vue consolidée**
2. Le dashboard affiche les statistiques agrégées de tous vos garages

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
- **Connecteurs directs** : En développement (Sage, Cegid, QuickBooks) - Q2 2026

💡 **Actuellement** : Exportez vos factures en FEC et importez dans votre logiciel.

### Q : Y a-t-il une application mobile ?
**R :** Pas encore. Applications mobiles natives prévues pour Q2 2027.

💡 **Actuellement** : Le site web est responsive et fonctionne parfaitement sur mobile/tablette.

---

## 🔔 Notifications

### Q : Je ne reçois pas les notifications par email, pourquoi ?
**R :** Vérifiez :
1. Vos **spams/courrier indésirable**
2. Que votre email est correct dans **Mon profil**
3. Que les notifications sont activées : **Paramètres** → **Notifications**

💡 **Si le problème persiste** : Contactez le support (voir section 3)

### Q : Puis-je recevoir des notifications par SMS ?
**R :** Cette fonctionnalité sera disponible prochainement (Q2 2026) avec intégration Twilio/Vonage.

---

# 3. Guide support

## 📞 Contacter le support

### 🎯 Nos engagements

| Plan | Canal | Délai de réponse | Disponibilité |
|------|-------|------------------|---------------|
| **Starter** | Email | 24h ouvrées | Lun-Ven 9h-18h |
| **Professional** | Email + Téléphone | 8h ouvrées | Lun-Ven 9h-19h |
| **Premium** | Email + Téléphone + Chat | 4h ouvrées | 7j/7 9h-20h |
| **Enterprise** | Tous + Account Manager | 1h | 24/7 |

---

## 📧 Support par email

**Adresse** : support@monpetitatelier.fr

### Quand utiliser l'email ?
- Questions générales
- Demandes de fonctionnalités
- Problèmes non urgents
- Demandes d'import de données

### Comment rédiger un bon ticket ?

✅ **Bon exemple** :
```
Objet : [Factures] Erreur lors de la génération PDF

Bonjour,

Lorsque je tente de télécharger la facture FACT-2026-0042,
j'obtiens une erreur "Impossible de générer le PDF".

- Garage : Mon Garage Auto (ID: 12345)
- Facture concernée : FACT-2026-0042
- Client : Dupont Jean
- Navigateur : Chrome 120 sur Windows 11
- Capture d'écran : jointe

Merci de votre aide.

Cordialement,
Pierre Martin
```

❌ **Mauvais exemple** :
```
Objet : Problème

Ça marche pas. Aidez-moi svp.
```

### Informations utiles à fournir
- 🏢 Nom de votre garage
- 🔢 ID de l'élément concerné (facture, devis, rendez-vous)
- 🖥️ Navigateur et système d'exploitation
- 📸 Capture d'écran si erreur visuelle
- 🕐 Date et heure du problème

---

## ☎️ Support par téléphone

**Numéro** : +33 (0)1 XX XX XX XX

### Horaires
- **Professional** : Lun-Ven 9h-19h
- **Premium** : 7j/7 9h-20h
- **Enterprise** : 24/7

### Préparez votre appel
Avant d'appeler, ayez sous la main :
- ✅ Votre adresse email de connexion
- ✅ Nom de votre garage
- ✅ Description du problème
- ✅ Idéalement, soyez devant votre ordinateur

### Que faire si nous ne répondons pas ?
- Laissez un message vocal avec vos coordonnées
- Envoyez un email à support@monpetitatelier.fr
- Nous vous rappellerons sous 4h (plan Premium) ou 24h (plan Professional)

---

## 💬 Support par chat en direct

**Disponible sur** : [app.monpetitatelier.fr](https://app.monpetitatelier.fr) (icône en bas à droite)

### Horaires
- **Premium & Enterprise** : Lun-Ven 9h-19h

### Quand utiliser le chat ?
- Questions rapides (< 5 min)
- Problème bloquant en cours d'utilisation
- Besoin d'assistance en temps réel

💡 **Astuce** : Le chat est idéal pour des questions comme "Comment faire X ?" ou "Où trouver Y ?"

---

## 🎓 Centre d'aide & Ressources

### Documentation en ligne
📚 **Base de connaissance** : [help.monpetitatelier.fr](https://help.monpetitatelier.fr)

Contenu disponible :
- Guides détaillés par fonctionnalité
- Tutoriels vidéos (15 capsules de 2-3 min)
- FAQ complète
- Résolution de problèmes courants

### Vidéos tutoriels
🎥 **YouTube** : [Mon Petit Atelier - Tutoriels](https://youtube.com/@monpetitatelier)

Playlists :
- Prise en main rapide (5 vidéos - 15 min total)
- Fonctionnalités avancées (10 vidéos)
- Astuces et bonnes pratiques (série continue)

### Webinaires mensuels
🖥️ **Sessions live** : Tous les 1er jeudi du mois à 14h

- Présentation des nouvelles fonctionnalités
- Démo en direct
- Questions-réponses en live
- Rediffusion disponible

**Inscription** : [monpetitatelier.fr/webinaires](https://monpetitatelier.fr/webinaires)

---

## 🐛 Signaler un bug

### Procédure
1. Vérifiez que c'est bien un bug et non un problème de configuration
2. Consultez la FAQ pour voir si c'est un problème connu
3. Si c'est un bug confirmé, signalez-le :

**Par email** : bugs@monpetitatelier.fr

**Informations à fournir** :
```
Titre court du bug : "Impossible de sauvegarder un devis"

Description détaillée :
- Qu'avez-vous fait ?
- Qu'attendiez-vous ?
- Que s'est-il passé à la place ?

Reproduire le bug :
1. Aller dans Devis → Nouveau
2. Remplir les champs
3. Cliquer sur Enregistrer
4. → Erreur "Internal Server Error"

Informations système :
- Navigateur : Chrome 120
- OS : Windows 11
- Date/heure : 15/01/2026 à 14h32

Captures d'écran : jointes
```

### Suivi de votre ticket
Vous recevrez :
1. **Confirmation** : Accusé de réception immédiat
2. **Analyse** : Réponse sous 24h avec diagnostic
3. **Résolution** : Correctif déployé (délai selon gravité)
4. **Notification** : Email quand le bug est corrigé

---

## 💡 Demander une fonctionnalité

### Vous avez une idée pour améliorer Mon Petit Atelier ?

**Proposez-la !** : features@monpetitatelier.fr

Ou votez sur notre board public :
🗳️ **ProductBoard** : [feedback.monpetitatelier.fr](https://feedback.monpetitatelier.fr)

### Votre demande sera :
1. ✅ Examinée par l'équipe produit
2. ✅ Priorisée selon les votes de la communauté
3. ✅ Intégrée dans la roadmap si validée
4. ✅ Vous serez notifié de son développement

### Les plus demandées (actuellement)
1. 🥇 Paiement en ligne (156 votes) - Q2 2026 ✅
2. 🥈 Gestion stock pièces (127 votes) - Q3 2026 ✅
3. 🥉 Intégration Google Calendar (87 votes) - Q1 2026 ✅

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

---

## 🛠️ Maintenance & Mises à jour

### Quand ont lieu les maintenances ?
- **Maintenance préventive** : Dimanche 2h-4h du matin (1x/mois)
- **Mises à jour** : En continu sans interruption (architecture zero-downtime)

### Suis-je prévenu ?
- **Maintenance planifiée** : Email 7 jours avant + bannière sur l'app
- **Incident** : Status page en temps réel → [status.monpetitatelier.fr](https://status.monpetitatelier.fr)

### Comment savoir si le service est disponible ?
📊 **Status page** : [status.monpetitatelier.fr](https://status.monpetitatelier.fr)

Affiche en temps réel :
- ✅ Opérationnel
- ⚠️ Dégradé
- ❌ Indisponible

Vous pouvez vous abonner aux notifications (email/SMS).

---

## 📚 Formation avancée

### Formation personnalisée incluse

**Durée** : 2 heures en visio
**Contenu** : Adapté à vos besoins
**Réservation** : formation@monpetitatelier.fr

**Au programme** :
1. Tour complet de toutes les fonctionnalités
2. Configuration optimale pour votre garage
3. Bonnes pratiques et astuces
4. Import de vos données existantes (si besoin)
5. Questions-réponses

### Formation sur site (Premium & Enterprise)

**Durée** : Demi-journée ou journée complète
**Contenu** : Formation de toute votre équipe
**Tarif** : Inclus plan Enterprise, sur devis pour Premium

---

## 🌟 Communauté

### Rejoignez les autres garages !

**Discord** : [discord.gg/monpetitatelier](https://discord.gg/monpetitatelier)
- Canal #entraide
- Canal #suggestions
- Canal #annonces

**Forum** : [community.monpetitatelier.fr](https://community.monpetitatelier.fr)
- Posez vos questions
- Partagez vos astuces
- Découvrez des cas d'usage

**Réseaux sociaux** :
- LinkedIn : /company/monpetitatelier
- Facebook : /monpetitatelierFR (groupe privé utilisateurs)

---

## 📞 Récapitulatif des contacts

| Besoin | Contact | Délai |
|--------|---------|-------|
| **Support technique** | support@monpetitatelier.fr | 4-24h selon plan |
| **Téléphone** | +33 (0)1 XX XX XX XX | Selon plan |
| **Chat** | Sur l'app (Premium/Enterprise) | Temps réel |
| **Signaler un bug** | bugs@monpetitatelier.fr | 24h |
| **Demande de fonctionnalité** | features@monpetitatelier.fr | Variable |
| **Formation** | formation@monpetitatelier.fr | À planifier |
| **Commercial** | contact@monpetitatelier.fr | 24-48h |
| **Account Manager** | (Enterprise uniquement) | 4h |

---

## ✅ Checklist de lancement

**Avant de communiquer votre lien de réservation aux clients, vérifiez :**

- [ ] ✅ Informations du garage complètes (SIRET, adresse, téléphone)
- [ ] ✅ Logo uploadé
- [ ] ✅ Au moins 5 services créés
- [ ] ✅ Disponibilités configurées pour toute la semaine
- [ ] ✅ Jours de fermeture ajoutés (congés prévus)
- [ ] ✅ Au moins 1 utilisateur créé (vous + équipe)
- [ ] ✅ Test de réservation effectué avec succès
- [ ] ✅ Email de confirmation reçu et vérifié
- [ ] ✅ Widget intégré sur votre site (si applicable)
- [ ] ✅ Formation initiale suivie
- [ ] ✅ Documentation consultée

---

**🎉 Vous êtes prêt ! Bon lancement avec Mon Petit Atelier !**

---

**Besoin d'aide ?** Notre équipe est là pour vous accompagner à chaque étape.

📧 support@monpetitatelier.fr | ☎️ +33 (0)1 XX XX XX XX

---

*Guide d'onboarding v1.0 - Janvier 2026*
