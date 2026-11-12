# Tests de bout en bout

Parcours critiques joués dans un vrai navigateur (Playwright, Chromium), sur l'application
complète : API Spring Boot, base PostgreSQL peuplée par le `DataSeeder`, front `ng serve`.

| Fichier | Parcours |
|---|---|
| `tests/facturation.spec.ts` | Le gérant crée un client, lui fait une facture, l'émet (numéro attribué) et récupère le PDF |
| `tests/reservation.spec.ts` | Un particulier réserve sur la page publique du garage, confirme avec le code reçu par e-mail, le RDV arrive chez le garage, puis il le retrouve dans son espace client via le lien de bienvenue |
| `tests/devis.spec.ts` | Le gérant crée et envoie un devis, le client l'ouvre depuis l'e-mail (autre navigateur) et l'accepte |
| `tests/droits-mecanicien.spec.ts` | Le mécanicien voit OR et RDV, pas les factures ni les paramètres (écran et API) |
| `tests/admin-double-authentification.spec.ts` | L'administrateur associe son application d'authentification à la première connexion, entre avec un code calculé par le test, et le même code est refusé à la connexion suivante |

Les e-mails ne partent pas : `mail-catcher.mjs` se fait passer pour l'API Resend
(`RESEND_BASE_URL`) et les tests y relisent le code de réservation et les liens magiques.

## Lancer en local

```bash
# 1. Faux service d'e-mail (port 4599)
node e2e/mail-catcher.mjs &

# 2. API, branchée sur le faux service d'e-mail
cd back && mvn -q -DskipTests package
MAIL_ENABLED=true RESEND_API_KEY=e2e RESEND_BASE_URL=http://localhost:4599 \
RATE_LIMIT_ENABLED=false SPRING_PROFILES_ACTIVE=dev \
java -jar target/mon-petit-atelier-*-SNAPSHOT.jar &

# 3. Front
cd front && npm start &

# 4. Tests
cd e2e && npm ci && npx playwright install chromium && npm test
```

`RATE_LIMIT_ENABLED=false` est nécessaire : les parcours enchaînent plus de 5 connexions par
minute depuis la même adresse. Les URL se règlent par `E2E_FRONT_URL`, `E2E_API_URL` et
`E2E_MAIL_CATCHER_URL`.

Les parcours créent leurs propres données (noms suffixés d'un identifiant unique) : ils peuvent
tourner plusieurs fois sur la même base. En CI, le job « Bout en bout (Playwright) » de
`.github/workflows/ci.yml` les joue à chaque PR ; en cas d'échec, traces et captures sont
publiées dans l'artefact `rapport-e2e`.
