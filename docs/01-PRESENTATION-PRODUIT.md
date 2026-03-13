# Mon Petit Atelier - Présentation Produit

## Vue d'ensemble

**Mon Petit Atelier** est une plateforme SaaS professionnelle de gestion complète pour garages automobiles et ateliers de réparation cycle. 

Notre solution permet aux professionnels de l'automobile de digitaliser l'ensemble de leurs opérations, de la prise de rendez-vous en ligne jusqu'à la facturation, tout en offrant une expérience client moderne et transparente.

## Problématiques résolues

### Pour les garages :

- **Gestion manuelle chronophage** : Calendriers papier, appels téléphoniques constants, organisation complexe
- **Perte de clientèle** : Difficulté pour les clients de prendre rendez-vous en dehors des heures d'ouverture
- **Suivi administratif complexe** : Gestion des devis, ordres de réparation, factures dispersés
- **Communication inefficace** : Échanges par téléphone, manque de traçabilité
- ### Pour les clients :

- **Prise de rendez-vous laborieuse** : Obligation d'appeler pendant les heures ouvrées
- **Manque de transparence** : Difficulté à suivre l'avancement des réparations
- **Documents dispersés** : Devis et factures perdus, historique difficile à retrouver
- **Communication limitée** : Pas de canal direct avec le garage

## Solution apportée

Mon Petit Atelier est une **plateforme tout-en-un** qui centralise :

### 🗓️ Prise de rendez-vous intelligente

- Système de réservation en ligne 24/7 avec calcul automatique des créneaux disponibles
- Gestion des disponibilités par atelier et par mécanicien
- Prise en compte des jours de fermeture et des congés
- Évite les doubles réservations grâce à la synchronisation temps réel

### 👥 Gestion clients complète

- Base de données clients centralisée avec historique complet
- Fiche client détaillée avec informations de contact et préférences
- Historique des véhicules et interventions
- Recherche rapide par nom, téléphone ou email

### 🚗 Parc automobile

- Gestion des véhicules clients avec toutes les spécifications techniques
- Suivi des échéances : contrôle technique, révisions
- Historique des interventions par véhicule
- Support AUTO et MOTO

### 📋 Cycle documentaire professionnel

**Devis → Ordre de réparation → Facture**

- Création de devis détaillés avec lignes main-d'œuvre et pièces
- Génération d'ordres de réparation avec suivi du statut
- Facturation automatique avec calcul TVA
- Export PDF professionnel de tous les documents
- Traçabilité complète de la chaîne documentaire

### 💬 Communication intégrée

- Messagerie intégrée par rendez-vous
- Notifications automatiques par email/SMS
- Historique des échanges sauvegardé
- Transparence totale pour le client

### 📊 Tableau de bord temps réel

- Rendez-vous du jour et de la semaine
- Statistiques clients et véhicules
- Devis et ordres en attente
- Suivi des facturations

### 🔐 Espace client dédié

Portail self-service pour les clients :

- Consultation des rendez-vous passés et à venir
- Accès aux devis, factures et ordres de réparation
- Gestion de leurs véhicules
- Messagerie directe avec le garage
- Validation en ligne des devis

## Architecture technique

### Backend robuste

- **Java 21** avec Spring Boot 3 pour la fiabilité et la performance
- **PostgreSQL** pour la persistance des données
- **API REST** sécurisée avec authentification JWT
- **iText7** pour la génération de PDF professionnels
- **Liquibase** pour la gestion des migrations de base de données

### Frontend moderne

- **Angular 17** pour une interface utilisateur fluide et réactive
- **TypeScript** pour la robustesse du code
- **Design responsive** adapté mobile, tablette, desktop
- **Progressive Web App** pour une expérience native

### Infrastructure

- **Docker** pour un déploiement simplifié
- **Scalable** et prêt pour le cloud
- **Sécurisé** avec chiffrement des données sensibles
- **Sauvegarde automatique** des données

## Modèle de déploiement

### SaaS Multi-tenant

- Un seul déploiement pour tous les clients
- Isolation des données par garage
- Mises à jour automatiques sans interruption
- Haute disponibilité garantie

### Public cible

### Garages automobiles

- Garages indépendants de toutes tailles (1 à 5 employés)
  
  
  
  ### Ateliers cycle

- Ateliers indépendants
  
  

## Avantages concurrentiels

### ✅ Solution complète

Contrairement aux solutions partielles, Mon Petit Atelier couvre **100% du cycle de vie** d'une intervention, de la prise de rendez-vous à la facturation.

### ✅ Expérience client supérieure

Portail client dédié offrant autonomie et transparence.

### ✅ Documents professionnels

Génération automatique de PDF aux normes françaises (mentions légales, TVA, SIRET).

### ✅ Communication intégrée

Messagerie et notifications dans la plateforme, pas besoin d'outils externes.

### ✅ Technologie moderne

Stack technique récent garantissant évolutivité, sécurité et performance.

### ✅ Simplicité d'utilisation

Interface intuitive ne nécessitant aucune formation technique approfondie.

## Conformité et sécurité

- **RGPD** : Conforme aux réglementations européennes sur la protection des données personnelles
  - Consentement explicite et gestion des préférences de communication par canal (email, SMS)
  - Droit d'accès, de rectification et d'effacement des données (droit à l'oubli)
  - Pseudonymisation des données sensibles
  - Journalisation des accès et des modifications
- **Authentification sécurisée** : JSON Web Tokens (JWT) avec rotation des clés et délai d'expiration
- **Chiffrement** : Communications chiffrées en transit (HTTPS/TLS) et données sensibles chiffrées en base
- **Rate limiting** : Protection contre les attaques par force brute et les abus d'API
- **Isolation des données** : Strict cloisonnement multi-tenant — aucun garage n'accède aux données d'un autre
- **Mots de passe** : Hachage BCrypt, validation de complexité, changement sécurisé avec vérification de l'ancien mot de passe
- **Logs et traçabilité** : Corrélation des erreurs par ID de corrélation, journalisation structurée pour audit

---

## Conclusion

**Mon Petit Atelier** répond à un besoin concret et mal adressé : offrir aux garages indépendants un outil numérique complet, abordable et simple d'usage, à la hauteur de ce que les grandes franchises utilisent depuis des années.

En couvrant l'intégralité du parcours — du premier contact client à la clôture de la facture — la plateforme supprime les frictions administratives pour permettre aux professionnels de se concentrer sur leur cœur de métier : **la réparation automobile**.

Pour en savoir plus :
- [Fiche fonctionnalités détaillée](./02-FICHE-FONCTIONNALITES.md)
- [Spécifications techniques](./03-SPECIFICATIONS-TECHNIQUES.md)
- [Roadmap produit](./04-ROADMAP.md)
- [Présentation commerciale](./05-PRESENTATION-COMMERCIALE.md)
- [Guide d'onboarding](./06-GUIDE-ONBOARDING.md)
