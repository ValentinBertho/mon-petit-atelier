#!/usr/bin/env bash
#
# Génère une paire de clés VAPID (P-256) pour les notifications push.
#
# Ces clés ne doivent JAMAIS être committées : elles sont injectées via les variables
# d'environnement VAPID_PUBLIC_KEY et VAPID_PRIVATE_KEY.
#
# Usage :  ./back/scripts/generate-vapid-keys.sh
#
# Note : changer de paire invalide tous les abonnements push existants. Les navigateurs
# devront se réabonner (l'app le fait automatiquement à la prochaine connexion).

set -euo pipefail

command -v openssl >/dev/null || { echo "openssl est requis" >&2; exit 1; }

TMP_PEM="$(mktemp)"
trap 'rm -f "$TMP_PEM"' EXIT

openssl ecparam -name prime256v1 -genkey -noout -out "$TMP_PEM" 2>/dev/null

b64url() { base64 | tr -d '\n' | tr '+/' '-_' | tr -d '='; }

PRIVATE_KEY="$(openssl ec -in "$TMP_PEM" -outform DER 2>/dev/null | tail -c +8 | head -c 32 | b64url)"
PUBLIC_KEY="$(openssl ec -in "$TMP_PEM" -pubout -outform DER 2>/dev/null | tail -c 65 | b64url)"

cat <<EOF

Paire VAPID générée. À définir comme variables d'environnement du backend :

VAPID_PUBLIC_KEY=${PUBLIC_KEY}
VAPID_PRIVATE_KEY=${PRIVATE_KEY}

La clé publique doit également être exposée au frontend pour l'abonnement push.

EOF
