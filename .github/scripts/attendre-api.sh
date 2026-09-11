#!/usr/bin/env bash
#
# Attend que l'API soit réellement prête, ou échoue en affichant le journal.
#
# Usage : ./.github/scripts/attendre-api.sh <fichier-journal> [url-sante] [tentatives]
#
# Deux conditions, et non une seule :
#
#   1. /actuator/health répond 200 — le connecteur Tomcat accepte les requêtes ;
#   2. le journal porte la trace de l'ApplicationReadyEvent (StartupUrlsLogger).
#
# La seconde est indispensable. Spring Boot ouvre le connecteur pendant le refresh du
# contexte, donc AVANT d'exécuter les CommandLineRunner — le DataSeeder en est un.
# /actuator/health répond donc 200 alors que le seeding est encore en cours : la CI
# nocturne du 11/09 s'est connectée 500 ms trop tôt et a reçu « Bad credentials » sur un
# compte de démonstration pas encore inséré. L'ApplicationReadyEvent, lui, n'est publié
# qu'une fois tous les runners terminés : c'est le seul signal qui dit « seeding compris ».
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

# Émis par StartupUrlsLogger, qui écoute ApplicationReadyEvent (cf. back/src/main/java/
# com/monpetitatelier/config/StartupUrlsLogger.java). On vise le nom de la classe : il
# apparaît dans chaque ligne du bloc de démarrage et ne dépend d'aucun accent.
MARQUEUR_PRET='StartupUrlsLogger'

echo "Attente de $URL_SANTE puis de l'ApplicationReadyEvent (jusqu'à $((TENTATIVES * 2)) s)…"

sante_ok=0

for i in $(seq 1 "$TENTATIVES"); do
  if [ "$sante_ok" -eq 0 ] && curl -sf "$URL_SANTE" > /dev/null 2>&1; then
    sante_ok=1
    echo "· /actuator/health répond après $((i * 2)) s — attente de la fin des runners (seeding)…"
  fi

  if [ "$sante_ok" -eq 1 ] && grep -q "$MARQUEUR_PRET" "$JOURNAL" 2>/dev/null; then
    echo "✅ API prête après $((i * 2)) s (contexte démarré, runners terminés)."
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

if [ "$sante_ok" -eq 1 ]; then
  echo "❌ L'API répond mais n'a jamais publié l'ApplicationReadyEvent dans le délai imparti."
  echo "   Un runner de démarrage est bloqué, ou les logs applicatifs ne sortent plus"
  echo "   (cf. la régression logback-spring.xml de la v0.59)."
else
  echo "❌ L'API n'a pas répondu dans le délai imparti :"
fi

tail -n 120 "$JOURNAL" 2>/dev/null || true
exit 1
