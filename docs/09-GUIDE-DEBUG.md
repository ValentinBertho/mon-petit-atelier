# Mémo — Déboguer Mon Petit Atelier

Deux façons de travailler :

| Voie | Quand l'utiliser |
|------|------------------|
| **Docker** | reproduire un bug tel qu'il se produit « en vrai », sans rien installer |
| **IDE** (IntelliJ + VS Code) | développer au quotidien : points d'arrêt, rechargement à chaud |

> Le front ne se débogue **jamais** depuis l'image Docker : nginx y sert un bundle
> minifié sans *source maps*. Backend dans Docker + front en local est un mélange
> parfaitement valable.

---

## 1. Repères communs

### Où regarder en premier

| Question | Commande / URL |
|----------|----------------|
| Les services tournent-ils ? | `docker compose ps` |
| Le backend est-il vivant ? | `curl http://localhost:8081/api/actuator/health` → `{"status":"UP"}` |
| Que dit le backend ? | `docker compose logs -f backend` |
| Que renvoie l'API ? | `http://localhost:8081/api/swagger-ui.html` |
| Que contient la base ? | `docker compose exec postgres psql -U postgres -d mon_petit_atelier` |

### Lire une erreur 500

Toute erreur non gérée renvoie un `correlationId` au client :

```json
{ "status": 500, "message": "Une erreur inattendue s'est produite.",
  "correlationId": "f2738e37-bf60-4254-baad-cc5ab6e78e9f" }
```

La stack trace complète est dans les logs sous ce même identifiant :

```bash
docker compose logs backend | grep f2738e37-bf60-4254-baad-cc5ab6e78e9f
```

### Niveaux de log

Par défaut : `com.monpetitatelier` à INFO, tout le reste à WARN, SQL Hibernate coupé.

**À chaud, sans redémarrage** (jeton d'un compte `ADMIN`) :

```bash
TOKEN=$(curl -s -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@monpetitatelier.fr","password":"Test1234!"}' | jq -r .token)

# Voir les requêtes SQL
curl -X POST http://localhost:8081/api/actuator/loggers/org.hibernate.SQL \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"configuredLevel":"DEBUG"}'

# Tout le code applicatif en DEBUG
curl -X POST http://localhost:8081/api/actuator/loggers/com.monpetitatelier \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"configuredLevel":"DEBUG"}'

# Revenir en arrière : {"configuredLevel":"OFF"} ou {"configuredLevel":"INFO"}
```

Au démarrage, la variable `LOGGING_LEVEL_COM_MONPETITATELIER=DEBUG` fait la même chose.

### Pièges maison

| Symptôme | Explication |
|----------|-------------|
| `SELECT registration_number` renvoie `ENC:f83kFhU…` | plaque, VIN, IBAN et BIC sont chiffrés au repos (AES-256-GCM). Passer par l'API, pas par SQL |
| Une tâche planifiée ne part jamais | verrou ShedLock resté posé : `SELECT * FROM shedlock;`, supprimer la ligne concernée |
| `Validation Failed … checksum` au démarrage | un changeset Liquibase déjà appliqué a été modifié. Ne jamais éditer un changeset passé : en créer un nouveau |
| Un e-mail ne part pas | `MAIL_ENABLED=false` par défaut en local. La file est visible dans `email_queue` |
| Modification d'un template e-mail sans effet | ce sont des *text blocks* Java compilés au démarrage → recompiler |
| 403 « module non activé » | l'atelier n'a pas le module : `SELECT * FROM garage_modules;` |

---

## 2. Déboguer via Docker

### Étape 1 — démarrer avec le port de débogage ouvert

```bash
docker compose -f docker-compose.yml -f docker-compose.debug.yml up -d --build
```

La surcouche `docker-compose.debug.yml` ajoute au backend :
- l'agent JDWP sur le port **5005** (via `JAVA_TOOL_OPTIONS`, sans modifier le Dockerfile) ;
- les logs applicatifs en `DEBUG`.

### Étape 2 — vérifier que le débogueur écoute

```bash
docker compose logs backend | grep "Listening for transport"
# Listening for transport dt_socket at address: 5005
```

### Étape 3 — attacher l'IDE

**IntelliJ** — `Run` ▸ `Edit Configurations…` ▸ `+` ▸ **Remote JVM Debug**

| Champ | Valeur |
|-------|--------|
| Debugger mode | `Attach to remote JVM` |
| Host / Port | `localhost` / `5005` |
| Use module classpath | `mon-petit-atelier` |

Lancer la configuration : la console affiche `Connected to the target VM`. Poser les
points d'arrêt normalement dans `back/src/main/java`.

**VS Code** — extension *Extension Pack for Java*, puis `.vscode/launch.json` :

```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "type": "java",
      "name": "Attacher au backend Docker",
      "request": "attach",
      "hostName": "localhost",
      "port": 5005,
      "projectName": "mon-petit-atelier"
    }
  ]
}
```

### Étape 4 — déboguer le démarrage

Pour arrêter l'application avant qu'elle ne démarre (utile pour un bug de configuration
ou de migration), passer `suspend=y` dans `docker-compose.debug.yml` :

```yaml
JAVA_TOOL_OPTIONS: "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=0.0.0.0:5005"
```

Le conteneur attend l'attachement du débogueur avant de continuer. Le healthcheck du
backend échouera tant que personne n'est attaché, donc le conteneur `frontend` ne
démarrera pas : normal.

### Étape 5 — inspecter en direct

```bash
docker compose exec backend sh                 # shell dans le conteneur
docker compose exec backend ls -la /app/uploads
docker compose exec postgres psql -U postgres -d mon_petit_atelier
docker compose logs -f --tail=100 backend      # logs en continu
docker compose restart backend                 # redémarrer sans reconstruire
```

Après toute modification de code : `docker compose up --build -d backend` — l'image
embarque le jar compilé, elle ne monte pas les sources.

### Étape 6 — repartir propre

```bash
docker compose down -v && \
docker compose -f docker-compose.yml -f docker-compose.debug.yml up -d --build
```

---

## 3. Déboguer via l'IDE (sans Docker)

Cycle de développement plus rapide : rechargement à chaud côté front, redémarrage en
quelques secondes côté back.

### Étape 0 — la base de données

Le plus simple : ne lancer que PostgreSQL dans Docker, et garder le reste en local.

```bash
docker compose up -d postgres
```

### Backend — IntelliJ IDEA

1. `File` ▸ `Open…` ▸ sélectionner le dossier **`back`** (pas la racine du dépôt) —
   IntelliJ détecte le `pom.xml` et importe le projet Maven.
2. Attendre la fin de l'indexation, puis vérifier `File` ▸ `Project Structure` ▸ SDK = **Java 21**.
3. Ouvrir `MonPetitAtelierApplication.java`, cliquer sur la flèche verte à côté de la
   classe ▸ **Debug 'MonPetitAtelierApplication'**.
4. `Run` ▸ `Edit Configurations…` sur la configuration créée, et renseigner les variables
   d'environnement (champ *Environment variables*) :

```
SPRING_PROFILES_ACTIVE=dev;DATABASE_URL=jdbc:postgresql://localhost:5432/mon_petit_atelier;DATABASE_USERNAME=postgres;DATABASE_PASSWORD=postgres;JWT_SECRET=dev-local-secret-please-change-in-production-min-256-bits-long!!;FIELD_ENCRYPTION_KEY=0000000000000000000000000000000000000000000000000000000000000000;MAIL_ENABLED=false
```

> Les valeurs par défaut du profil `dev` suffisent si la base est en local avec le
> couple `postgres` / `postgres` — dans ce cas seules `JWT_SECRET` et
> `FIELD_ENCRYPTION_KEY` méritent d'être fixées, sans quoi les plaques resteront en clair.

L'API écoute alors sur **8080** (et non 8081 comme en Docker).

Réflexes utiles :
- **Points d'arrêt conditionnels** : clic droit sur la pastille ▸ `Condition`, par ex.
  `garageId.equals(UUID.fromString("…"))`.
- **Evaluate Expression** (`Alt+F8`) pour interroger l'état sans relancer.
- **Onglet Debug ▸ Threads** pour les bugs de concurrence (réservation de créneaux,
  séquences de numérotation).
- `mvn test -Dtest=InvoicePaymentServiceTest` pour rejouer un test seul (`Debug` depuis
  la marge sur la méthode fonctionne aussi).

### Backend — VS Code

1. Installer *Extension Pack for Java*.
2. Ouvrir la **racine du dépôt** (l'extension Java détecte `back/pom.xml` toute seule ;
   c'est aussi ce qui permet de déboguer le front dans la même fenêtre).
3. `.vscode/launch.json` :

```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "type": "java",
      "name": "Backend (dev)",
      "request": "launch",
      "mainClass": "com.monpetitatelier.MonPetitAtelierApplication",
      "projectName": "mon-petit-atelier",
      "env": {
        "SPRING_PROFILES_ACTIVE": "dev",
        "DATABASE_URL": "jdbc:postgresql://localhost:5432/mon_petit_atelier",
        "DATABASE_USERNAME": "postgres",
        "DATABASE_PASSWORD": "postgres",
        "JWT_SECRET": "dev-local-secret-please-change-in-production-min-256-bits-long!!",
        "FIELD_ENCRYPTION_KEY": "0000000000000000000000000000000000000000000000000000000000000000",
        "MAIL_ENABLED": "false"
      }
    }
  ]
}
```

4. `F5` pour démarrer en mode débogage.

### Frontend — VS Code

```bash
cd front
npm ci        # une seule fois
npm start     # http://localhost:4200, source maps activées
```

`npm start` utilise `src/environments/environment.ts`, qui pointe sur
`http://localhost:8080/api` — donc **le backend lancé en local**, pas celui de Docker
(publié sur 8081). Pour viser le backend Docker, changer `apiUrl` en
`http://localhost:8081/api` : `CORS_ORIGINS` autorise déjà `http://localhost:4200`.

`.vscode/launch.json` (à fusionner avec la configuration Java ci-dessus) :

```json
{
  "type": "chrome",
  "name": "Front (ng serve)",
  "request": "launch",
  "url": "http://localhost:4200",
  "webRoot": "${workspaceFolder}/front"
}
```

Réflexes utiles :
- Points d'arrêt directement dans les `.ts` — les *source maps* sont générées par
  `ng serve`.
- Onglet **Network** des DevTools : vérifier que l'appel part bien sur `/api/...` et
  lire le corps de la réponse d'erreur (le backend renvoie toujours `message` et `path`).
- `debugger;` dans un composant reste le moyen le plus rapide d'arrêter l'exécution.
- Un `403` sur un écran devis / OR / facture / agenda vient presque toujours des modules
  (`ModuleAccessInterceptor`), pas des droits utilisateur.

### Frontend — IntelliJ IDEA Ultimate

`Run` ▸ `Edit Configurations…` ▸ `+` ▸ **JavaScript Debug**, URL `http://localhost:4200`,
`npm start` lancé à côté dans un terminal. Les points d'arrêt fonctionnent dans les `.ts`.

---

## 4. Aide-mémoire des ports

| Port | Service | Contexte |
|------|---------|----------|
| 4200 | Front | Docker (nginx) **ou** `npm start` |
| 8080 | API | backend lancé en local (IDE / `mvn spring-boot:run`) |
| 8081 | API | backend Docker (mappé sur 8080 dans le conteneur) |
| 5005 | Débogueur JVM | Docker, avec `docker-compose.debug.yml` |
| 5432 | PostgreSQL | Docker ou local |

Ne pas faire tourner le backend Docker **et** le backend IDE en même temps sur la même
base sans y penser : les deux appliquent Liquibase et les deux planificateurs
s'exécutent (ShedLock limite les doublons, mais pas la confusion).
