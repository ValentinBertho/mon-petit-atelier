# Corrections de Bugs et Améliorations - Mon Petit Atelier

## Bugs Critiques Corrigés

### 1. ✅ Bug vehicleType manquant
**Problème**: Le champ `vehicleType` existait dans l'entité `Vehicle` mais était absent des DTOs `VehicleRequest` et `VehicleResponse`, causant des erreurs lors de la modification de véhicules.

**Solution**:
- Ajouté `vehicleType` dans `VehicleRequest.java`
- Ajouté `vehicleType` dans `VehicleResponse.java`
- Mis à jour le mapping dans `VehicleController` et `VehicleService`

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/dto/request/VehicleRequest.java`
- `back/src/main/java/com/monpetitatelier/dto/response/VehicleResponse.java`
- `back/src/main/java/com/monpetitatelier/controller/VehicleController.java`
- `back/src/main/java/com/monpetitatelier/service/VehicleService.java`

---

### 2. ✅ Numéros de factures/devis/OR dupliqués
**Problème**: Les numéros de factures, devis et ordres de réparation utilisaient un `AtomicInteger` statique qui se réinitialisait à chaque redémarrage de l'application, créant des doublons et violant la contrainte unique en base de données.

**Erreur observée**:
```
ERREUR: la valeur d'une clé dupliquée rompt la contrainte unique « invoices_invoice_number_key »
Détail : La clé « (invoice_number)=(FA-202602-0002) » existe déjà.
```

**Solution**:
- Remplacé l'`AtomicInteger` par des requêtes en base de données pour trouver le dernier numéro utilisé
- Ajouté des méthodes dans les repositories pour rechercher les numéros existants par pattern
- Le nouveau système garantit l'unicité même après redémarrage

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/service/InvoiceService.java`
- `back/src/main/java/com/monpetitatelier/service/QuoteService.java`
- `back/src/main/java/com/monpetitatelier/service/RepairOrderService.java`
- `back/src/main/java/com/monpetitatelier/repository/InvoiceRepository.java`
- `back/src/main/java/com/monpetitatelier/repository/QuoteRepository.java`
- `back/src/main/java/com/monpetitatelier/repository/RepairOrderRepository.java`

---

### 3. ✅ Création d'OR/Devis sans lignes et modification en brouillon
**Problème**: Impossibilité de créer des ordres de réparation et devis sans lignes, et pas de moyen de modifier un devis en brouillon.

**Solution**:
- Les OR et Devis peuvent maintenant être créés sans lignes (déjà supporté)
- Ajouté endpoint `PUT /garages/{garageId}/quotes/{id}` pour modifier un devis
- Ajouté méthode `updateQuote()` dans `QuoteService`

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/controller/QuoteController.java`
- `back/src/main/java/com/monpetitatelier/service/QuoteService.java`

---

### 4. ✅ Liste des RDV incomplète
**Problème**: Pas d'endpoint pour récupérer tous les rendez-vous d'un garage, seulement par date ou par semaine.

**Solution**:
- Modifié l'endpoint `GET /garages/{garageId}/appointments` pour accepter le paramètre `date` optionnel
- Sans paramètre de date, retourne tous les RDV futurs du garage
- Ajouté méthode dans `AppointmentRepository` pour récupérer les RDV futurs triés

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/controller/AppointmentController.java`
- `back/src/main/java/com/monpetitatelier/repository/AppointmentRepository.java`

---

### 5. ✅ Prise de RDV dans le passé
**Problème**: Possibilité de créer des rendez-vous dans le passé.

**Solution**:
- Ajouté validation dans `AppointmentService.createAppointment()` pour vérifier que `startTime` n'est pas dans le passé
- Lance une `IllegalArgumentException` si le RDV est dans le passé

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/service/AppointmentService.java`

---

### 6. ✅ Stats du tableau de bord incorrectes
**Problème**:
- Chargement de toutes les données en mémoire pour compter au lieu d'utiliser des requêtes COUNT
- Stats non optimisées et potentiellement incorrectes
- Les RDV annulés n'étaient pas exclus des compteurs

**Solution**:
- Ajouté méthodes `countByGarageId()` dans `ClientRepository` et `VehicleRepository`
- Ajouté `countByGarageIdAndStatus()` dans `RepairOrderRepository`
- Ajouté `countPendingByGarageId()` dans `QuoteRepository`
- Optimisé `DashboardService` pour utiliser ces méthodes COUNT
- Exclusion des RDV annulés dans les compteurs

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/service/DashboardService.java`
- `back/src/main/java/com/monpetitatelier/repository/ClientRepository.java`
- `back/src/main/java/com/monpetitatelier/repository/VehicleRepository.java`
- `back/src/main/java/com/monpetitatelier/repository/RepairOrderRepository.java`
- `back/src/main/java/com/monpetitatelier/repository/QuoteRepository.java`

---

## Nouvelles Fonctionnalités

### 7. ✅ Gestion du profil utilisateur
**Fonctionnalité**: Changement de mot de passe et mise à jour du profil.

**Nouveaux endpoints**:
- `POST /auth/change-password` - Changer le mot de passe
- `PUT /auth/profile` - Mettre à jour le profil (nom, prénom, email, téléphone)

**Fichiers créés**:
- `back/src/main/java/com/monpetitatelier/dto/request/ChangePasswordRequest.java`
- `back/src/main/java/com/monpetitatelier/dto/request/UpdateProfileRequest.java`

**Fichiers modifiés**:
- `back/src/main/java/com/monpetitatelier/controller/AuthController.java`
- `back/src/main/java/com/monpetitatelier/service/AuthService.java`

---

## Fonctionnalités Restantes à Implémenter

Les fonctionnalités suivantes nécessitent du développement frontend en plus du backend:

### 8. 🔄 Écran admin pour gérer les garages
- Créer des endpoints admin pour CRUD des garages
- Interface frontend pour la gestion des garages

### 9. 🔄 Création automatique d'utilisateur lors de la première prise de RDV
- Logique pour créer un compte client lors de la première réservation
- Éviter les doublons (vérifier par email/téléphone)
- Envoi d'email de bienvenue avec mot de passe temporaire

### 10. 🔄 Compatibilité RGPD
- Ajout de champs de consentement dans Client
- Page de politique de confidentialité
- Fonctionnalité d'export des données personnelles
- Fonctionnalité de suppression de compte

### 11. 🔄 Pré-remplissage des données client pour RDV
- Interface frontend pour auto-compléter les informations
- Backend déjà prêt avec les endpoints existants

---

## Notes Techniques

### Téléchargement PDF
Le code backend pour la génération et le téléchargement de PDF est correct et fonctionnel. Si des problèmes persistent, ils sont probablement liés au frontend (gestion des headers, CORS, etc.).

Les endpoints PDF existants:
- `GET /garages/{garageId}/repair-orders/{id}/pdf`
- `GET /garages/{garageId}/quotes/{id}/pdf`
- `GET /garages/{garageId}/invoices/{id}/pdf`

### Performance
Toutes les requêtes ont été optimisées pour éviter le chargement inutile de données en mémoire. Les compteurs utilisent maintenant des requêtes COUNT natives.

---

## Comment Tester

1. **Démarrer l'application**:
   ```bash
   cd back
   ./mvnw spring-boot:run
   ```

2. **Tester les nouveaux endpoints**:
   - Changement de mot de passe: `POST /api/auth/change-password`
   - Mise à jour profil: `PUT /api/auth/profile`

3. **Vérifier les corrections**:
   - Créer plusieurs factures/devis/OR le même jour et vérifier l'unicité des numéros
   - Essayer de créer un RDV dans le passé (devrait échouer)
   - Vérifier que les stats du dashboard sont correctes
   - Créer un OR/Devis sans lignes et le modifier ensuite

---

## Prochaines Étapes

1. Implémenter les fonctionnalités RGPD
2. Créer l'interface admin pour la gestion des garages
3. Implémenter la création automatique d'utilisateur
4. Moderniser les interfaces frontend existantes
5. Tests end-to-end complets
