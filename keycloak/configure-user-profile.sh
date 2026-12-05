#!/usr/bin/env bash
set -euo pipefail

export HOME=/tmp

/opt/keycloak/bin/kcadm.sh config credentials \
  --server http://keycloak:8080 \
  --realm master \
  --user "$KEYCLOAK_ADMIN_USER" \
  --password "$KEYCLOAK_ADMIN_PASSWORD" \
  --client admin-cli

/opt/keycloak/bin/kcadm.sh update realms/event-libris/users/profile \
  -f /config/event-libris-user-profile.json
