#!/usr/bin/env bash
# Installe le client PostgreSQL de la version majeure demandée depuis le dépôt officiel
# (PGDG). Celui d'Ubuntu suit la version de la distribution : pg_dump refuse de sauvegarder
# un serveur plus récent que lui.
set -euo pipefail

major="${1:?version majeure attendue, ex. 17}"
codename=$(. /etc/os-release && echo "$VERSION_CODENAME")

sudo install -d /usr/share/postgresql-common/pgdg
sudo curl -fsSL --retry 5 --retry-all-errors -o /usr/share/postgresql-common/pgdg/apt.postgresql.org.asc \
  https://www.postgresql.org/media/keys/ACCC4CF8.asc
echo "deb [signed-by=/usr/share/postgresql-common/pgdg/apt.postgresql.org.asc] https://apt.postgresql.org/pub/repos/apt ${codename}-pgdg main" |
  sudo tee /etc/apt/sources.list.d/pgdg.list >/dev/null
sudo apt-get update -qq
sudo apt-get install -y -qq "postgresql-client-${major}"

# Plusieurs clients peuvent cohabiter : on place le bon en tête du PATH des étapes suivantes.
echo "/usr/lib/postgresql/${major}/bin" >> "$GITHUB_PATH"
"/usr/lib/postgresql/${major}/bin/pg_dump" --version
