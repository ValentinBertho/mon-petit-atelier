# Nouvelles Fonctionnalités Backend - Mon Petit Atelier

## 🎯 Vue d'ensemble

Ce document détaille toutes les nouvelles fonctionnalités backend ajoutées pour compléter l'application Mon Petit Atelier.

---

## 1. ✅ Gestion Administrative des Garages

### Endpoints Admin Garages

**Nouveaux endpoints** (`/admin/garages`):

- `GET /admin/garages` - Liste tous les garages
- `GET /admin/garages/{id}` - Détails d'un garage
- `POST /admin/garages` - Créer un nouveau garage
- `PUT /admin/garages/{id}` - Mettre à jour un garage
- `PATCH /admin/garages/{id}/toggle-active` - Activer/désactiver un garage
- `DELETE /admin/garages/{id}` - Supprimer un garage

### Caractéristiques

- Génération automatique de slug unique à partir du nom
- Validation complète des données
- Gestion des doublons de slug avec incrémentation automatique
- Préservation des relations avec les utilisateurs

### Fichiers créés/modifiés

- `back/src/main/java/com/monpetitatelier/dto/request/CreateGarageRequest.java` ✨ NOUVEAU
- `back/src/main/java/com/monpetitatelier/controller/AdminController.java` 🔧 MODIFIÉ

---

## 2. ✅ Création Automatique d'Utilisateur lors de la Prise de RDV

### Fonctionnalité

Permet à des **utilisateurs non authentifiés** de prendre rendez-vous. Le système crée automatiquement:

1. Un compte utilisateur avec mot de passe temporaire
2. Un profil client lié au compte
3. Le véhicule si non existant
4. Le rendez-vous

### Endpoint Public

**`POST /public/garages/{garageId}/appointments`**

Accepte un `PublicAppointmentRequest` contenant:
- Informations du client (nom, email, téléphone, adresse)
- Informations du véhicule (immatriculation, marque, modèle)
- Détails du rendez-vous (service, date/heure)
- **Consentement RGPD**

### Logique Intelligente

- ✅ Détecte les clients existants par email
- ✅ Réutilise les véhicules existants par immatriculation
- ✅ Crée un compte utilisateur seulement si nécessaire
- ✅ Génère un mot de passe temporaire sécurisé (12 caractères)
- ✅ Associe automatiquement le client au garage
- ✅ Valide la disponibilité du créneau
- ✅ Empêche les RDV dans le passé

### Fichiers créés

- `back/src/main/java/com/monpetitatelier/dto/request/PublicAppointmentRequest.java` ✨
- `back/src/main/java/com/monpetitatelier/service/PublicAppointmentService.java` ✨
- `back/src/main/java/com/monpetitatelier/controller/PublicAppointmentController.java` ✨

### TODO pour production

- [ ] Envoyer un email de bienvenue avec le mot de passe temporaire
- [ ] Ajouter un lien "définir mon mot de passe" dans l'email
- [ ] Implémenter la fonctionnalité "mot de passe oublié"

---

## 3. ✅ Compatibilité RGPD Complète

### Endpoints RGPD (`/gdpr`)

#### 3.1 Export des Données Personnelles
**`GET /gdpr/export`**

Implémente **Article 15 - Droit d'accès** du RGPD.

Exporte toutes les données personnelles au format JSON:
- Informations du compte utilisateur
- Profil client
- Véhicules
- Rendez-vous
- Ordres de réparation
- Devis
- Factures

Format de réponse:
```json
{
  "user": { ... },
  "client": { ... },
  "vehicles": [ ... ],
  "appointments": [ ... ],
  "repairOrders": [ ... ],
  "quotes": [ ... ],
  "invoices": [ ... ],
  "exportDate": "2024-02-12T10:30:00"
}
```

Le fichier est téléchargeable directement (`personal-data-export.json`).

#### 3.2 Gestion du Consentement
**`PATCH /gdpr/consent`**

Implémente **Article 7 - Conditions du consentement** du RGPD.

Permet à l'utilisateur de:
- Donner son consentement pour le traitement des données
- Retirer son consentement à tout moment

```json
{
  "consentGiven": true/false
}
```

#### 3.3 Suppression de Compte
**`DELETE /gdpr/account`**

Implémente **Article 17 - Droit à l'effacement** du RGPD.

**Note importante**: Suppression par **anonymisation** plutôt que suppression physique pour:
- Maintenir l'intégrité référentielle
- Préserver l'historique comptable (factures, devis)
- Respecter les obligations légales de conservation

Données anonymisées:
- Email → `deleted-{uuid}@deleted.local`
- Nom → `Deleted User`
- Téléphone → NULL
- Adresse → NULL
- Compte désactivé

### Conformité RGPD

| Article RGPD | Fonctionnalité | Status |
|--------------|----------------|---------|
| Article 7 | Consentement | ✅ |
| Article 15 | Droit d'accès | ✅ |
| Article 17 | Droit à l'effacement | ✅ |
| Article 20 | Portabilité | ✅ (via export JSON) |

### Fichier créé

- `back/src/main/java/com/monpetitatelier/controller/GdprController.java` ✨

---

## 4. ✅ Pré-remplissage des Données Client pour RDV

### Endpoint

**`GET /auth/client-profile`**

Retourne le profil complet du client authentifié pour pré-remplir les formulaires de prise de RDV.

### Données retournées

```json
{
  "hasProfile": true,
  "clientId": "uuid",
  "firstName": "Jean",
  "lastName": "Dupont",
  "email": "jean@example.com",
  "phone": "0612345678",
  "addressLine1": "123 Rue Example",
  "zipCode": "75001",
  "city": "Paris",
  "consentGiven": true,
  "vehicles": [
    {
      "id": "uuid",
      "registrationNumber": "AB-123-CD",
      "brand": "Renault",
      "model": "Clio",
      "year": 2020,
      "fuelType": "Essence",
      "display": "Renault Clio (AB-123-CD)"
    }
  ]
}
```

Si l'utilisateur n'a pas de profil client:
```json
{
  "hasProfile": false,
  "email": "user@example.com",
  "firstName": "User",
  "lastName": "Name",
  "phone": "0612345678"
}
```

### Utilisation Frontend

```typescript
// Au chargement du formulaire de RDV
this.authService.getClientProfile().subscribe(profile => {
  if (profile.hasProfile) {
    this.form.patchValue({
      firstName: profile.firstName,
      lastName: profile.lastName,
      email: profile.email,
      phone: profile.phone,
      addressLine1: profile.addressLine1,
      zipCode: profile.zipCode,
      city: profile.city
    });

    // Pré-sélectionner un véhicule si disponible
    this.vehicles = profile.vehicles;
  }
});
```

### Fichier modifié

- `back/src/main/java/com/monpetitatelier/controller/AuthController.java` 🔧

---

## 📋 Récapitulatif des Endpoints

### Admin
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/admin/garages` | Liste tous les garages |
| GET | `/admin/garages/{id}` | Détails d'un garage |
| POST | `/admin/garages` | Créer un garage |
| PUT | `/admin/garages/{id}` | Modifier un garage |
| PATCH | `/admin/garages/{id}/toggle-active` | Activer/désactiver |
| DELETE | `/admin/garages/{id}` | Supprimer un garage |

### Public
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/public/garages/{garageId}/appointments` | Prendre RDV (non authentifié) |

### RGPD
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/gdpr/export` | Exporter toutes les données personnelles |
| PATCH | `/gdpr/consent` | Mettre à jour le consentement |
| DELETE | `/gdpr/account` | Supprimer/anonymiser le compte |

### Auth
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/auth/client-profile` | Obtenir le profil client complet |

---

## 🔐 Sécurité

- ✅ Tous les endpoints admin nécessitent le rôle `ADMIN`
- ✅ Endpoints RGPD nécessitent l'authentification
- ✅ Endpoint public `/public/garages/{garageId}/appointments` accessible sans authentification
- ✅ Validation stricte des données d'entrée avec `@Valid`
- ✅ Mot de passe temporaire généré de manière sécurisée (12 caractères, alphanumériques + spéciaux)
- ✅ Anonymisation plutôt que suppression pour conformité légale

---

## 🚀 Prochaines Étapes

### Backend
- [ ] Implémenter l'envoi d'emails (bienvenue, mot de passe temporaire, confirmations)
- [ ] Ajouter rate limiting sur l'endpoint public de prise de RDV
- [ ] Implémenter "mot de passe oublié"
- [ ] Ajouter logs d'audit pour les actions RGPD

### Frontend (À venir)
- [ ] Interface admin pour gestion des garages
- [ ] Formulaire public de prise de RDV
- [ ] Page RGPD dans l'espace client
- [ ] Modernisation complète du design
- [ ] Dashboard mécanicien moderne
- [ ] Calendrier de RDV interactif

---

## 📚 Références

- [RGPD - Texte officiel](https://www.cnil.fr/fr/reglement-europeen-protection-donnees)
- [Article 7 - Consentement](https://www.privacy-regulation.eu/fr/7.htm)
- [Article 15 - Droit d'accès](https://www.privacy-regulation.eu/fr/15.htm)
- [Article 17 - Droit à l'effacement](https://www.privacy-regulation.eu/fr/17.htm)
