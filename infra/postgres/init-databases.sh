#!/bin/sh
# Database per service: one database and one user for each service (docs/05-datenmodell.md).
set -eu

create_database() {
  service="$1"
  password="$2"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<SQL
CREATE USER ${service} WITH PASSWORD '${password}';
CREATE DATABASE ${service}_db OWNER ${service};
SQL
}

create_database auth "$AUTH_DB_PASSWORD"
create_database catalog "$CATALOG_DB_PASSWORD"
create_database claim "$CLAIM_DB_PASSWORD"
create_database notification "$NOTIFICATION_DB_PASSWORD"
