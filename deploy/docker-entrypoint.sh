#!/bin/sh
# Avvio del container Orbita.
# - PORT (Render, Heroku...) diventa la porta del server; altrimenti 8080.
# - DATABASE_URL nel formato postgres(ql)://utente:password@host:porta/db (Render) viene
#   tradotto in DB_URL, DB_USER e DB_PASSWORD, se questi non sono gia' impostati.
set -eu

if [ -n "${DATABASE_URL:-}" ] && [ -z "${DB_URL:-}" ]; then
  rest="${DATABASE_URL#*://}"
  credentials="${rest%%@*}"
  location="${rest#*@}"
  export DB_USER="${DB_USER:-${credentials%%:*}}"
  export DB_PASSWORD="${DB_PASSWORD:-${credentials#*:}}"
  export DB_URL="jdbc:postgresql://${location}"
fi

exec java ${JAVA_OPTS:-} -Dserver.port="${PORT:-8080}" -jar /app/app.jar "$@"
