# Vidéo de présentation

Tourne et monte automatiquement la vidéo de présentation (≈ 80 s, MP4 1920×1080) à partir de
l'application lancée en local et de l'atelier de démonstration « Garage des Tilleuls »
(`docs/10-ATELIER-DE-DEMONSTRATION.md`).

| Fichier | Rôle |
|---|---|
| `scenes.mjs` | Les plans, dans l'ordre : ce que fait le « visiteur » dans l'application |
| `record.mjs` | Joue chaque plan dans Chromium et le filme (curseur visible, frappe humaine) |
| `build.mjs` | Le montage : textes à l'écran, cadres navigateur / téléphone, cartons, fondus, musique |
| `lib/` | Enregistreur (captures CDP à ~30 i/s), gestes, habillage HTML |

## Prérequis

- API, front (`npm start`) et faux service d'e-mail lancés comme pour les tests e2e
  (voir `e2e/README.md`) : le plan « réservation » lit le code de confirmation dans
  `e2e/mail-catcher.mjs`. `RATE_LIMIT_ENABLED=false` sur l'API.
- **Base fraîchement chargée** : les plans acceptent un devis, émettent une facture, confirment un
  RDV. Recharger le jeu de démonstration avant chaque tournage complet.
- Playwright (installé globalement dans l'environnement de développement) et `ffmpeg`.

## Lancer

```bash
cd video-tool
node record.mjs                 # tous les plans → out/clips/*.mp4
node record.mjs facture         # un seul plan (recharger la base si le plan modifie des données)
node build.mjs                  # → out/mon-petit-atelier-presentation.mp4
MUSIC=musique.mp3 node build.mjs   # avec une piste son (fondu d'entrée et de sortie)
```

## Version « atelier vélo »

`VARIANT=velo` tourne et monte la version pour les ateliers vélo (≈ 85 s), sur l'atelier de
démonstration « Atelier Rayon Vert » : plans dans `scenes-velo.mjs` (réservation d'un vélo,
« À traiter », PV d'entrée, inspection, devis signé par Léa, facture, carnet de santé dans
l'espace client), textes dans `BIKE_FILM` en tête de `build.mjs`.

```bash
VARIANT=velo node record.mjs    # → out/clips-velo/*.mp4
VARIANT=velo node build.mjs     # → out/mon-petit-atelier-velo.mp4
```

Publiée sur la landing sous `front/src/media/presentation-velo.mp4` (affiche :
`front/src/assets/video/presentation-velo-poster.jpg`), lien direct `monpetitatelier.app/#video-velo`.

L'ordre des plans de `record.mjs` compte : la réservation de Léa (premier plan) est confirmée
dans le plan « tableau de bord ».

Textes à l'écran, accélérations et durées des cartons : tableau `FILM` en tête de `build.mjs`.
Comptes et adresses : variables `BASE_URL`, `API_URL`, `MAIL_CATCHER_URL`, `OWNER_EMAIL`,
`CLIENT_EMAIL`, `GARAGE_SLUG`, `DEMO_PASSWORD`.
