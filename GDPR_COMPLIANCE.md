# Conformité RGPD - Mon Petit Atelier

## Vue d'ensemble

Cette documentation décrit les fonctionnalités mises en place pour assurer la conformité au Règlement Général sur la Protection des Données (RGPD).

## Fonctionnalités implémentées

### 1. Gestion des Consentements (Art. 7 RGPD)

#### Consentement initial
- ✅ Date de consentement tracée automatiquement lors de la création du compte
- ✅ Consentement explicite pour le traitement des données personnelles
- ✅ Horodatage du consentement dans la base de données

#### Consentement marketing
- ✅ Opt-in explicite pour les communications marketing
- ✅ Case à cocher séparée pour le marketing
- ✅ Horodatage du consentement marketing
- ✅ Possibilité de retirer le consentement à tout moment

#### Retrait du consentement
- ✅ Bouton dédié dans l'interface utilisateur
- ✅ Horodatage du retrait de consentement
- ✅ Impact immédiat sur les communications

**Endpoint:** `POST /api/client-portal/gdpr/withdraw-consent`

### 2. Droit d'accès (Art. 15 & 20 RGPD)

Les clients peuvent télécharger l'intégralité de leurs données personnelles au format JSON, incluant :

- ✅ Informations personnelles (nom, prénom, email, téléphone, adresse)
- ✅ Historique complet des consentements RGPD
- ✅ Préférences de communication
- ✅ Véhicules enregistrés
- ✅ Historique des rendez-vous
- ✅ Garages associés
- ✅ Informations de compte utilisateur
- ✅ Métadonnées de l'export (date, responsable de traitement)

**Endpoint:** `GET /api/client-portal/gdpr/export`

**Format:** JSON structuré et lisible

### 3. Droit à l'effacement / Droit à l'oubli (Art. 17 RGPD)

Deux mécanismes selon les obligations légales :

#### Anonymisation (cas par défaut)
Quand des données doivent être conservées pour obligations légales :
- ✅ Remplacement des données personnelles par des identifiants anonymes
- ✅ Conservation de l'historique transactionnel (requis légalement)
- ✅ Email remplacé par `ANONYMIZED_xxxxx@anonymized.local`
- ✅ Nom/Prénom remplacés par "Anonymisé"
- ✅ Suppression des coordonnées (téléphone, adresse)
- ✅ Flag `anonymized` activé
- ✅ Déconnexion du compte utilisateur
- ✅ Désactivation du compte utilisateur

#### Suppression complète
Uniquement si aucun historique transactionnel :
- ✅ Suppression du compte utilisateur
- ✅ Suppression des véhicules associés
- ✅ Suppression de toutes les données client

**Endpoint:** `DELETE /api/client-portal/gdpr/delete-account`

**Sécurité:** Confirmation obligatoire en tapant "SUPPRIMER"

### 4. Préférences de communication

#### Canal de communication préféré
Quatre options disponibles :
- 📧 **Email** - Communications par email
- 💬 **SMS** - Communications par SMS
- 📞 **Téléphone** - Communications téléphoniques
- 🔕 **Aucun** - Urgences uniquement

**Champ DB:** `preferred_communication_channel` (ENUM)

#### Interface utilisateur
- ✅ Sélection visuelle avec icônes
- ✅ Sauvegarde automatique des préférences
- ✅ Feedback immédiat à l'utilisateur

**Endpoint:** `PUT /api/client-portal/preferences`

### 5. Traçabilité RGPD

Tous les événements RGPD sont horodatés :

| Champ                         | Description                          | Article RGPD |
|-------------------------------|--------------------------------------|--------------|
| `consent_date`                | Date du consentement initial         | Art. 7       |
| `consent_withdrawn_date`      | Date du retrait de consentement      | Art. 7       |
| `marketing_consent`           | Booléen : consentement marketing     | Art. 6       |
| `marketing_consent_date`      | Date du consentement marketing       | Art. 7       |
| `data_retention_until`        | Date limite de conservation          | Art. 5       |
| `anonymized`                  | Flag d'anonymisation                 | Art. 17      |

### 6. Sécurité et Intégrité (Art. 32 RGPD)

- ✅ Authentification requise pour accès aux données
- ✅ Vérification de propriété des données (client_id)
- ✅ Tokens sécurisés pour actions sensibles
- ✅ Logs des actions RGPD critiques
- ✅ Transactions atomiques pour éviter les états incohérents
- ✅ Mots de passe hashés avec BCrypt

## Base de données

### Migration Liquibase

**Fichier:** `008-add-gdpr-fields-to-clients.yaml`

Ajout de 8 nouveaux champs à la table `clients` :
- `consent_date` (timestamp)
- `consent_withdrawn_date` (timestamp)
- `marketing_consent` (boolean, default false)
- `marketing_consent_date` (timestamp)
- `preferred_communication_channel` (varchar(20), default 'EMAIL')
- `data_retention_until` (timestamp)
- `anonymized` (boolean, default false)

**Index créés :**
- `idx_clients_anonymized` - Pour requêtes de nettoyage
- `idx_clients_marketing_consent` - Pour filtrage marketing

## Architecture Backend

### Services

#### `GdprService`
Service dédié aux opérations RGPD :
- `exportClientData(UUID clientId)` - Export complet des données
- `withdrawConsent(UUID clientId)` - Retrait du consentement
- `updateMarketingConsent(UUID clientId, boolean consent)` - MAJ consentement marketing
- `anonymizeClient(UUID clientId)` - Anonymisation
- `deleteClientAccount(UUID clientId)` - Suppression complète

#### Endpoints dans `ClientPortalController`

| Méthode | Endpoint                                | Description                    | Article RGPD |
|---------|-----------------------------------------|--------------------------------|--------------|
| GET     | `/client-portal/gdpr/export`            | Export données personnelles    | Art. 15, 20  |
| POST    | `/client-portal/gdpr/withdraw-consent`  | Retrait consentement          | Art. 7       |
| DELETE  | `/client-portal/gdpr/delete-account`    | Droit à l'oubli               | Art. 17      |
| GET     | `/client-portal/preferences`            | Consulter préférences         | -            |
| PUT     | `/client-portal/preferences`            | Modifier préférences          | Art. 21      |

### Enums

#### `CommunicationChannel`
```java
public enum CommunicationChannel {
    EMAIL,    // Communications par email
    SMS,      // Communications par SMS
    PHONE,    // Communications téléphoniques
    NONE      // Aucune communication (urgences uniquement)
}
```

## Frontend

### Page des préférences

**Route:** `/mon-espace/preferences`

**Composant:** `PortalPreferencesComponent`

**Sections :**
1. Préférences de communication
   - Sélection du canal préféré (radio buttons visuels)
   - Opt-in/out marketing (checkbox)

2. Vos droits RGPD
   - Droit d'accès : Export des données
   - Retrait du consentement
   - Droit à l'oubli : Suppression du compte

3. Historique des consentements
   - Affichage des dates de consentement
   - Traçabilité complète

**Sécurités UX :**
- ⚠️ Confirmation requise pour suppression de compte
- ⚠️ Saisie manuelle de "SUPPRIMER" obligatoire
- ⚠️ Avertissements clairs sur l'irréversibilité
- ✓ Messages de succès/erreur explicites

## Processus de booking

### Tracking automatique du consentement

Lors de la prise de rendez-vous via le formulaire public :
1. ✅ Si `consent_date` est NULL → horodatage automatique
2. ✅ Consentement implicite pour le traitement des données de RDV
3. ✅ Email de première connexion envoyé (si nouveau compte)
4. ✅ Email de confirmation de RDV

## Obligations légales

### Conservation des données

**Principe :** Les données transactionnelles doivent être conservées pour obligations comptables et fiscales (Art. L123-22 Code de commerce).

**Implémentation :**
- Factures, devis, ordres de réparation : Conservation obligatoire 10 ans
- Rendez-vous historiques : Anonymisation plutôt que suppression
- Données personnelles : Suppression/anonymisation après retrait du consentement

### Registre des traitements

Les traitements suivants sont implémentés :

1. **Gestion des clients**
   - Finalité : Gestion de la relation client
   - Base légale : Consentement (Art. 6.1.a)
   - Durée : Jusqu'au retrait du consentement

2. **Marketing**
   - Finalité : Envoi d'offres promotionnelles
   - Base légale : Consentement explicite (Art. 6.1.a)
   - Durée : Jusqu'au retrait du consentement

3. **Comptabilité**
   - Finalité : Obligations comptables et fiscales
   - Base légale : Obligation légale (Art. 6.1.c)
   - Durée : 10 ans minimum

## Messages utilisateur

### Textes conformes RGPD

✅ **Consentement marketing :**
> "J'accepte de recevoir des offres promotionnelles et des actualités"
> "Vous pouvez retirer votre consentement à tout moment"

✅ **Droit à l'oubli :**
> "Vos données personnelles seront anonymisées ou supprimées"
> "Votre historique sera préservé pour des raisons légales mais anonymisé"

✅ **Export de données :**
> "Téléchargez une copie de toutes vos données personnelles au format JSON"

## Tests recommandés

### Scénarios à tester

1. ✅ Export des données → Vérifier complétude du JSON
2. ✅ Retrait du consentement → Vérifier horodatage
3. ✅ Suppression compte avec RDV → Vérifier anonymisation
4. ✅ Suppression compte sans RDV → Vérifier suppression complète
5. ✅ Modification préférences → Vérifier sauvegarde
6. ✅ Opt-in/out marketing → Vérifier dates de consentement

## Checklist de conformité

- [x] Art. 5 - Principes de traitement (minimisation, exactitude, limitation)
- [x] Art. 6 - Base légale (consentement + obligation légale)
- [x] Art. 7 - Consentement (retrait facilité)
- [x] Art. 15 - Droit d'accès
- [x] Art. 17 - Droit à l'effacement
- [x] Art. 20 - Portabilité des données
- [x] Art. 21 - Droit d'opposition (opt-out marketing)
- [x] Art. 32 - Sécurité du traitement

## Contact DPO

Pour toute question relative au RGPD :
- **Email:** dpo@monpetitatelier.com (à configurer)
- **Adresse:** [À compléter]

## Changelog

- **v1.0** (2026-02-13) - Implémentation initiale complète du système RGPD
  - Ajout des champs de consentement
  - Implémentation des droits RGPD (accès, effacement, portabilité)
  - Interface utilisateur des préférences
  - Documentation de conformité

---

**Dernière mise à jour :** 13 février 2026
**Responsable :** Équipe technique Mon Petit Atelier
