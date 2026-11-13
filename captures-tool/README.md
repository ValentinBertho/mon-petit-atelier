# Outil de captures (Playwright)

Génère automatiquement la majorité des captures de `front/public-docs/captures/` à partir de
l'application lancée en local, avec les données de démo.

## Prérequis
1. Lancer l'application en local :
   ```bash
   docker compose up --build
   ```
   Attendre que le front réponde sur http://localhost:4200 (les données de démo
   sont injectées automatiquement au 1er démarrage).

2. Installer l'outil (une fois) :
   ```bash
   cd captures-tool
   npm install          # installe Playwright + le navigateur Chromium
   ```

## Lancer
```bash
npm run capture
```
Les PNG sont écrits dans `../front/public-docs/captures/` aux noms attendus par les 3 docs
HTML (`guide.html`, `presentation.html`, `onboarding.html`).

Avec `ng serve` (front sur 4200, API sur 8080) plutôt que Docker, indiquer l'API :
```bash
API_URL=http://localhost:8080/api npm run capture
```

## Comptes utilisés (données de démo)
| Rôle | Email | Mot de passe |
|---|---|---|
| Gérant (atelier de démonstration « Garage des Tilleuls ») | `demo@monpetitatelier.fr` | `Test1234!` |
| Gérant (atelier cycle) | `cycle@test.com` | `Test1234!` |
| Admin plateforme | `admin@monpetitatelier.fr` | `Test1234!` |
| Cliente (espace client) | `camille.durand@example.com` | `Test1234!` |

Surchargeable via variables d'env : `BASE_URL`, `API_URL`, `DEMO_PASSWORD`,
`OWNER_EMAIL`, `ADMIN_EMAIL`, `CYCLE_EMAIL`, `CLIENT_EMAIL`.

Le compte admin a une double authentification : pour capturer l'administration, démarrer l'API
avec `ADMIN_MFA_ENABLED=false` (sinon ces captures sont ignorées). Les captures `14-admin-*`
ne sont utilisées par aucun guide : **ne pas les committer**, le dossier `captures/` est public.

## Ce que le script capture automatiquement (~55)
Login, inscription, landing, dashboard + carte **« À traiter aujourd'hui »**, vue journée + **récap caisse**, agenda
(liste/planning/form/détail), clients (liste/form/détail), véhicules
(liste/form/détail) + **carnet de santé** + **PV de réception auto & cycle**, bloc
client professionnel, OR (liste/form/détail/inspection), devis (liste/form/détail),
factures (liste/détail), paramètres (garage/annuaire/services/horaires/fermetures/
mécaniciens/automatisations/journal d'activité), page garage publique,
**administration** (dashboard/garages/détail clients+véhicules/users/demandes/
communications), **espace client** (accueil, documents, véhicules), et le **mobile**
(dashboard/agenda/réception).

## Atelier vélo
`ONLY=velo npm run capture` ne refait que les 17 captures `velo-*.png` de l'atelier vélo de
démonstration « Atelier Rayon Vert » (`demo.velo@monpetitatelier.fr`, cliente
`lea.martin@example.com`) : tableau de bord, « À traiter », liste et fiche vélo, carnet de santé,
PV de réception, OR, inspection, PDF du devis, page publique, réservation sur téléphone
(étape « Votre vélo ») et espace client. Elles illustrent `demarrage-velo.html`.

## Captures plus délicates, désormais automatiques
- `03-accueil-rapide.png` : modale Accueil rapide, avec la plaque d'un véhicule du jeu de démo
- `08-invoice-actions.png` : modale de règlement d'une facture émise non soldée
- `10-garage-qr.png` : affiche de réservation avec son QR code (Paramètres > Informations)
- `07-or-pdf.png`, `08-quote-pdf.png`, `08-invoice-pdf.png` : 1re page du PDF renvoyé par l'API,
  convertie par `pdftoppm` (paquet `poppler-utils`, à installer s'il manque)
- `02-first-connection.png` : le jeton du lien d'activation est simulé
- `00-onboarding-wizard-1.png` : accueil de l'assistant, rejoué sur l'atelier de démonstration
  sans rien enregistrer (les étapes 2 à 4 ne sont pas capturées, aucun guide ne les montre)
- `11-settings-emails-log.png` : vide en local, puisqu'aucun e-mail n'y part

Reste à la main : `06-reception-moto.png` (pas de moto dans le jeu de démo).

## Remarques
- Chaque capture est isolée : si un écran change de structure, seule cette
  capture est ignorée (log `SKIP`), le reste continue.
- Les fiches détail sont choisies par l'API (statut le plus parlant) : les listes n'ont pas de liens.
- Locale `fr-FR`, fuseau Europe/Paris ; bandeau cookies et pop-up d'installation masqués.
- Le journal d'activité n'est rempli qu'après des actions réelles : sur une base fraîchement
  seedée il est vide, et sa capture n'est pas utilisée par les guides.
- Les captures « détail » cliquent le 1er élément de chaque liste ; vérifiez que
  les données de démo contiennent bien au moins un élément par section.
- Pour régénérer après une évolution produit : relancez simplement `npm run capture`.
