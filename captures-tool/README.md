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

## Comptes utilisés (données de démo)
| Rôle | Email | Mot de passe |
|---|---|---|
| Propriétaire (atelier auto) | `pierre.martin@monpetitatelier.fr` | `Test1234!` |
| Propriétaire (atelier cycle) | `cycle@test.com` | `Test1234!` |
| Admin plateforme | `admin@monpetitatelier.fr` | `Test1234!` |
| Client (portail) | `marie.dupont@email.fr` | `Test1234!` |

Surchargeable via variables d'env : `BASE_URL`, `DEMO_PASSWORD`,
`OWNER_EMAIL`, `ADMIN_EMAIL`, `CYCLE_EMAIL`, `CLIENT_EMAIL`.

## Ce que le script capture automatiquement (~40)
Login, inscription, landing, dashboard, vue journée + **récap caisse**, agenda
(liste/planning/form/détail), clients (liste/form/détail), véhicules
(liste/form/détail) + **PV de réception auto & cycle**, OR (liste/form/détail/
inspection), devis (liste/form/détail), factures (liste/détail), paramètres
(garage/dispos/horaires/mécaniciens/automatisations), page garage publique,
**administration** (dashboard/garages/détail clients+véhicules/users/demandes/
communications), **portail client** (accueil + documents), et le **mobile**
(dashboard/agenda/réception).

## À faire à la main (interactions complexes / PDF)
Le script ne déclenche pas ces captures (modales, exports PDF, zoom) — voir la
checklist `front/public-docs/captures/CAPTURES-A-REALISER.md` :
- `03-accueil-rapide.png` (modale Accueil rapide)
- `08-invoice-actions.png` (modales Payer/Acompte/Solder/Avoir)
- `06-reception-moto.png` (pas de véhicule moto dans le jeu de démo)
- `10-garage-qr.png` (zoom sur le QR)
- `07-or-pdf.png`, `08-quote-pdf.png`, `08-invoice-pdf.png` (exports PDF)
- `02-first-connection.png`, `00-onboarding-wizard-*.png` (parcours 1ʳᵉ connexion)

## Remarques
- Chaque capture est isolée : si un écran change de structure, seule cette
  capture est ignorée (log `SKIP`), le reste continue.
- Les captures « détail » cliquent le 1er élément de chaque liste ; vérifiez que
  les données de démo contiennent bien au moins un élément par section.
- Pour régénérer après une évolution produit : relancez simplement `npm run capture`.
