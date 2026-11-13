# Atelier de démonstration « Garage des Tilleuls »

Jeu de données fait pour présenter Mon Petit Atelier à un garagiste, et pour les captures et la
vidéo. Il raconte une journée d'atelier cohérente : chaque client a une histoire, chaque montant
est calculé depuis ses lignes, chaque facture payée a ses règlements, et chaque ligne de la carte
« À traiter aujourd'hui » a une cause qu'on peut montrer.

Toutes les dates sont **relatives au jour du chargement** : le jeu est juste quel que soit le jour
de la démo. Le recharger la veille ou le matin même (voir plus bas).

## Comptes

Mot de passe : `Test1234!` (hors production ; en production, celui de `SEED_PASSWORD`).

| Compte | Rôle | Pour montrer |
|---|---|---|
| `demo@monpetitatelier.fr` | Gérant, Julien Lemoine | Tout le back-office |
| `demo.meca@monpetitatelier.fr` | Mécanicien, Karim Haddad | La vue atelier, sans les montants |
| `camille.durand@example.com` | Cliente | L'espace client : suivi, devis à accepter, carnet de santé |

Page publique de réservation : `/garage/garage-des-tilleuls`.

## Ce que contient le jeu

| Client | Véhicule | Situation | Où ça se voit |
|---|---|---|---|
| Camille Durand (espace client) | Peugeot 3008 GH-482-PL | Sur le pont aujourd'hui. PV d'entrée (rayure, jante frottée), inspection 4 vert / 2 orange / 2 rouge, devis de 541,20 € envoyé ce matin, 3 messages échangés. Deux passages précédents facturés, dont une inspection il y a 70 jours | Vue journée, fiche OR, fiche véhicule (carnet de santé, kilométrages), espace client |
| Bruno Lefèvre | Renault Clio IV | Embrayage terminé il y a 4 jours, **pas facturé** (789,60 €) | « À traiter » (urgent) |
| Transports Caradec (société, SIREN et n° de TVA) | Renault Master, Citroën Jumpy | Facture échue depuis 10 jours, acompte de 400 € reçu, **reste 408,20 €**. Une autre facture réglée par virement. Note interne importante sur la fiche | « À traiter », fiche facture, fiche client |
| Hélène Morvan | Toyota Yaris hybride | En attente d'un compresseur de clim, **livraison prévue hier** | « À traiter » (urgent), fiche OR |
| Antoine Girard | Volkswagen Golf VII | Devis **révisé** (le premier est remplacé), envoyé il y a 6 jours, **expire dans 2 jours** | « À traiter », fiche devis (« Remplace … ») |
| Sarah Benoît | Dacia Sandero | Réservation en ligne pour demain matin, **à confirmer** | « À traiter », agenda |
| Emma Rousseau | Renault Captur | Devis **signé en ligne** il y a 3 jours, pose planifiée | Fiche devis (signature), agenda |
| Julie Robin | Fiat 500 | Vidange ce matin | Vue journée |
| Lucas Fontaine | Skoda Octavia | Nouveau client, diagnostic cet après-midi | Vue journée |
| Marc Le Gall | Citroën C4 Picasso | Client fidèle, deux factures réglées (chèque, CB) | Historique |
| Paul Tanguy | Ford Focus | **Lapin** la semaine dernière, contrôle technique dépassé | Agenda, filtres véhicules |

S'y ajoutent : 8 prestations réservables (avec catégorie), 10 articles de catalogue, horaires
(lun-ven 8h-12h / 14h-18h, deux postes, samedi matin), une dizaine de RDV sur la semaine en cours
et la suivante, 3 mois de factures pour le tableau de bord, des notifications non lues. L'atelier
a toutes ses mentions légales (SIRET, TVA, RCS, médiateur, IBAN) : on peut émettre une facture et
télécharger le PDF Factur-X sans rien régler avant.

## Scénario de présentation (15 minutes environ)

1. **Connexion gérant** (`demo@…`). Le tableau de bord ouvre sur « À traiter aujourd'hui » :
   cinq urgences, chacune cliquable. C'est le point d'entrée du discours : « l'outil vous dit par
   quoi commencer ».
2. **Vue journée** : trois rendez-vous, dont Camille en cours.
3. **OR de Camille** : le PV d'entrée (dommages notés à l'arrivée, avec le client), puis le rapport
   d'inspection vert / orange / rouge, et le devis qui en découle, déjà envoyé.
4. **Fiche du véhicule** : le carnet de santé. Les plaquettes étaient « à surveiller » il y a
   70 jours, elles sont maintenant « attention requise » : l'outil s'en souvient pour le garagiste.
5. **Côté client**, dans une fenêtre de navigation privée : `camille.durand@example.com` →
   Mes documents → le devis → Accepter. Retour côté gérant : le devis est accepté.
6. **Facturer Bruno** depuis « À traiter » : Générer la facture → Finaliser → PDF. Le PDF est un
   Factur-X, prêt pour la facture électronique obligatoire.
7. **Transports Caradec** : facture échue avec un acompte, « Solder la facture ». Le récap caisse
   de la vue journée compte l'encaissement.
8. **Antoine** : le devis révisé et son lien vers l'ancien. **Hélène** : la pièce attendue.
9. **Agenda** : confirmer la réservation en ligne de Sarah, déplacer un RDV à la souris.
10. **Mécanicien** (`demo.meca@…`) : même atelier, sans chiffre d'affaires ni factures.
11. **Page publique** `/garage/garage-des-tilleuls` : ce que voit un client qui réserve.

Les étapes 5 à 9 modifient les données. Pour rejouer la démo, recharger le jeu.

## Atelier vélo « Atelier Rayon Vert »

Même principe pour démontrer à un atelier vélo (`Identity.bikeShowcase()` dans
`ShowcaseGarageSeeder`, slug `atelier-rayon-vert`, Nantes). Vélos sans plaque ni kilométrage,
identifiés par marque et n° de série.

| Compte | Rôle |
|---|---|
| `demo.velo@monpetitatelier.fr` | Gérante, Élodie Garnier |
| `demo.velo.meca@monpetitatelier.fr` | Mécanicien cycles, Hugo Perrin |
| `lea.martin@example.com` | Cliente avec espace client |

Mot de passe : celui du seed (`Test1234!` hors production).

- **Léa Martin**, vélo électrique Moustache : révision du jour en cours, PV d'entrée, inspection
  vélo (plaquettes arrière et pneu arrière en rouge, éclairage en orange, batterie et moteur au
  vert), devis envoyé à accepter depuis l'espace client. Carnet de santé : deux points relevés
  « à surveiller » il y a 70 jours et passés au rouge.
- **À traiter aujourd'hui** : pièce en retard sur le vélo cargo de Thomas Riou (capteur de
  couple), transmission de Nadia Bensaïd terminée mais pas facturée, réservation en ligne de
  Manon Tessier à confirmer, devis de Vincent Hamon (VTT) qui expire, facture échue des Coursiers
  Nantais (client professionnel, flotte de vélos cargo) avec un acompte.
- Devis signé en ligne (Inès Lambert, VAE), lapin (Olivier Caron), crevaison cet après-midi.

Scénario conseillé : le même que ci-dessus, en partant de Léa. Mémo à laisser après la démo :
`/docs/demarrage-velo.html`. Captures : `front/public-docs/captures/velo-*.png`
(`ONLY=velo npm run capture` dans `captures-tool/`).

L'essai sans inscription de la landing propose les deux : « garage auto » ou « atelier vélo »
(`POST /auth/demo` avec `{"garageType":"CYCLE"}`).

## Charger ou recharger le jeu

Le jeu est créé par le `DataSeeder` (`app.features.seed-enabled`), en même temps que les trois
ateliers historiques, **uniquement sur une base vide**.

- **En local (Docker)** : `docker compose down -v && docker compose up -d`. Les dates repartent
  du jour.
- **Sans tout effacer** : tableau de bord admin → « Réinitialisation base de données » (compte `admin@…`, nécessite
  `APP_FEATURES_DB_RESET_ENABLED=true` et le mot de passe `APP_ADMIN_DB_RESET_PASSWORD`). Seuls les
  cinq ateliers de démonstration et leurs comptes sont supprimés puis recréés.

Les adresses des clients sont en `example.com` (domaine réservé) et les téléphones dans les plages
fictives de l'ARCEP : une relance automatique partie d'une instance de démo n'atteint personne.
