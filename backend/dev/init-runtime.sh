#!/bin/sh
# Executed once by the official PostgreSQL image on a fresh dev volume.
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" --set ON_ERROR_STOP=1 <<'SQL'
\getenv runtime_password BANKGUARD_DB_PASSWORD
CREATE ROLE bankguard_runtime LOGIN PASSWORD :'runtime_password';
SQL
