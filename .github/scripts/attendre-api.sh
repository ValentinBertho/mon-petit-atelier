#!/usr/bin/env bash
#
# Attend que l'API réponde sur son endpoint de santé, ou échoue en affichant le journal.
#
# Usage : ./.github/scripts/attendre-api.sh <fichier-journal> [url-sante] [tentatives]
#
# Le port 8080 et le context-path /api viennent de back/src/main/resources/application.yml
# (server.port / server.servlet.context-path). Le 8081 du README est la redirection Docker,
# pas le port de la JVM.
#
# Le démarrage inclut l'application des migrations Liquibase puis, sur une base vierge, le
# seeding : compter en dizaines de secondes, pas en secondes.

set -uo pipefail

JOURNAL="${1:?fichier journal attendu}"
URL_SANTE="${2:-http://localhost:8080/api/actuator/health}"
TENTATIVES="${3:-90}"

echo "Attente de $URL_SANTE (jusqu'à $((TENTATIVES * 2)) s)…"

for i in $(seq 1 "$TENTATIVES"); do
  if curl -sf "$URL_SANTE" > /dev/null 2>&1; then
    echo "✅ API disponible après $((i * 2)) s."
    exit 0
  fi

  # Si le processus java a rendu l'âme, inutile d'attendre la fin du délai : la cause
  # est dans le journal, et c'est elle qu'il faut montrer.
  if ! pgrep -f 'mon-petit-atelier.*\.jar' > /dev/null 2>&1; then
    echo "❌ L'application s'est arrêtée avant d'être disponible :"
    tail -n 120 "$JOURNAL" 2>/dev/null || true
    exit 1
  fi

  sleep 2
done

echo "❌ L'API n'a pas répondu dans le délai imparti :"
tail -n 120 "$JOURNAL" 2>/dev/null || true
exit 1
