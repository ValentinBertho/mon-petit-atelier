# Roadmap

État au 23 novembre 2026 (v0.92.1). Établie à partir de `CLAUDE.md`, des audits du 10 et du
14 novembre et des issues GitHub. À tenir à jour à chaque décision.

## Fait

- [x] Toutes les fonctionnalités cœur (RDV en ligne, OR, devis, factures PDF, espace client, FEC)
- [x] Audit pré-production du 10/11 : lots 1 à 4 fusionnés (cloisonnement entre ateliers, fiche
      client par atelier, exploitation, accessibilité)
- [x] Journal d'audit 6 ans, 2FA des admins, carnet de santé, Factur-X, tests e2e (11/11)
- [x] Sessions renouvelées, « À traiter aujourd'hui » (12/11)
- [x] Landing avec vidéo, essai sans inscription (derrière `DEMO_SANDBOX_ENABLED`)
- [x] Partie atelier vélo complète (lots 1 à 4, 13/11)
- [x] Guides publics réécrits auto / vélo, six vidéos courtes placées (13-15/11)
- [x] Inscription réparée, type d'atelier, anti-robot (14/11)
- [x] Assistant de démarrage prérempli (v0.92.0)
- [x] Messagerie de l'équipe dans l'admin, depuis l'adresse Mon Petit Atelier (v0.98.0, 10/12)
- [x] Admin, lot 1 « Cockpit » : santé, six indicateurs avec tendance et cible, signaux à traiter, fil des 48 h (v0.99.0, 10/12)
- [x] Admin, lot 2 « Suivi des ateliers » : score de santé, notes, étiquettes, rappels, e-mails types depuis la fiche, vie du compte, retours des utilisateurs (v0.100.0, 10/12)
- [x] Admin, lot 3 « Croissance et robustesse » : origine des inscriptions, conversion des essais, avis des gérants (NPS), relances automatiques coupées par défaut, historique hebdomadaire et export CSV, versions installées, alerte d'incident par e-mail (v0.101.0, 11/12)
- [x] Audit produit du 22/12, chantier 1 « Réparer la confiance » : médiateur qui ne bloque plus la facture, lignes en double, devis « envoyé » sans e-mail, mécanicien du RDV, numéro du client, pop-up d'installation (v0.102.0)
- [x] Audit produit du 22/12, chantier 2 (première partie) : facturer un rendez-vous terminé sans OR, devis signés sur l'accueil (v0.103.0)
- [x] Audit produit du 22/12, chantier 3 : accueil au comptoir en quatre champs, client connu reconnu, rendez-vous sans heures passées ni fiche en double (v0.104.0)
- [x] Audit produit du 22/12, chantier 2 (seconde partie) : une seule liste de prix, prix du rendez-vous repris au devis, à l'OR et à la facture (v0.105.0)
- [x] Audit produit du 22/12, chantier 5 : import du fichier clients et véhicules, démarrage en trois champs, essai proposé après l'inscription (v0.106.0)
- [x] Audit produit du 22/12, chantier 4 (première partie) : encaissements infalsifiables, correction d'un règlement, archive annuelle (v0.107.0)
- [x] Audit produit du 22/12, reste du chantier 2 : photos pendant l'inspection plein écran, saisie interrompue gardée (v0.108.0)
- [x] Devis d'inspection : un point décoché n'est plus repris dans le devis (v0.108.1)

## Avant d'ouvrir la bêta au plus grand nombre

- [ ] Régénérer la paire VAPID (clé publique aussi en dur dans `push-notification.service.ts`)
- [ ] Associer la 2FA des deux comptes admin dès le déploiement
- [ ] Mentions légales : forme juridique, SIRET, adresse de l'éditeur (attend l'immatriculation)
- [ ] Attestation d'encaissement à signer et remettre à chaque atelier (attend l'immatriculation, voir [Encaissements](../technique/encaissements.md))
- [ ] Support sur une adresse dédiée plutôt que la messagerie personnelle (messagerie admin livrée : reste le MX `reponses.` et le webhook Resend, voir Exploitation)
- [ ] Sonde de disponibilité à la minute (BetterStack sur `/api/actuator/health`) et alertes
- [ ] Vérifier `ADMIN_NOTIFICATION_EMAIL` dans Railway
- [ ] Fermer l'issue #96 « Sauvegarde en échec » si les sauvegardes passent bien
- [ ] Décider de la règle de fin de gratuité (aucun paiement dans l'appli aujourd'hui)

## Ensuite, à arbitrer

| Sujet | Où en est-on |
|---|---|
| Prix après la bêta | Proposé : Solo 19 / Atelier 39 / Atelier+ 59 € HT, offre Fondateurs. **Non tranché** |
| Page de prix et paiement d'abonnement | Dépend du prix |
| Recherche par plaque (SIV) | Reportée : pas de source gratuite |
| Transmission e-facture (plateforme agréée) | Obligatoire en émission pour les PME au 01/09/2027 ; le fichier Factur-X est prêt |
| Annuaire public des ateliers (étape 3) | Seulement quand une zone compte une dizaine d'ateliers listés |
| Vue journée (vague 2), multi-établissement (vague 3) | À traiter |
| Captcha Turnstile | Seulement si du spam arrive (compte Cloudflare requis) |
| Suivi de pièce attendue (rappel, message client) | Proposé, pas demandé |
| Faire tester par de vrais ateliers vélo | Conseillé |
| CSP stricte (`script-src`) sur le front | À éprouver sur une prévisualisation Vercel |
