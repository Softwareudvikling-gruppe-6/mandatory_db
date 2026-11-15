#!/bin/bash
set -euo pipefail

: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD is required}"
: "${APP_DB_PASSWORD:?APP_DB_PASSWORD is required}"
: "${MIGRATION_DB_PASSWORD:?MIGRATION_DB_PASSWORD is required}"
: "${BACKUP_DB_PASSWORD:?BACKUP_DB_PASSWORD is required}"
: "${MYSQL_HOST:=mysql}"

validate_secret() {
    local name=$1
    local value=$2

    if [[ ${#value} -lt 32 || ! "$value" =~ ^[[:xdigit:]]+$ ]]; then
        printf '%s must be at least 32 hexadecimal characters\n' "$name" >&2
        exit 2
    fi
}

if [[ "$MYSQL_ROOT_PASSWORD" != "123456" ]]; then
    validate_secret MYSQL_ROOT_PASSWORD "$MYSQL_ROOT_PASSWORD"
fi
validate_secret APP_DB_PASSWORD "$APP_DB_PASSWORD"
validate_secret MIGRATION_DB_PASSWORD "$MIGRATION_DB_PASSWORD"
validate_secret BACKUP_DB_PASSWORD "$BACKUP_DB_PASSWORD"

root_connection_password=
for candidate in "${MYSQL_ROOT_CURRENT_PASSWORD:-}" "$MYSQL_ROOT_PASSWORD"; do
    [[ -n "$candidate" ]] || continue
    if MYSQL_PWD="$candidate" mysql --host="$MYSQL_HOST" --user=root --execute='SELECT 1' >/dev/null 2>&1; then
        root_connection_password=$candidate
        break
    fi
done

if [[ -z "$root_connection_password" ]]; then
    printf 'could not connect as root. check MYSQL_ROOT_CURRENT_PASSWORD in .env\n' >&2
    exit 1
fi

MYSQL_PWD="$root_connection_password" mysql \
    --host="$MYSQL_HOST" \
    --user=root \
    --database=mandatory_db <<SQL
CREATE USER IF NOT EXISTS 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
ALTER USER 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON mandatory_db.* TO 'app'@'%';

CREATE USER IF NOT EXISTS 'app_migrator'@'%' IDENTIFIED BY '${MIGRATION_DB_PASSWORD}';
ALTER USER 'app_migrator'@'%' IDENTIFIED BY '${MIGRATION_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_migrator'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, DROP, REFERENCES, INDEX, ALTER,
    CREATE VIEW, SHOW VIEW, TRIGGER, CREATE ROUTINE, ALTER ROUTINE, EXECUTE, EVENT
    ON mandatory_db.* TO 'app_migrator'@'%';

CREATE USER IF NOT EXISTS 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}';
ALTER USER 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_backup'@'%';
GRANT SELECT ON *.* TO 'app_backup'@'%';
GRANT SHOW VIEW, TRIGGER, EVENT ON mandatory_db.* TO 'app_backup'@'%';

ALTER USER 'root'@'localhost' IDENTIFIED BY '${MYSQL_ROOT_PASSWORD}';
ALTER USER 'root'@'%' IDENTIFIED BY '${MYSQL_ROOT_PASSWORD}';
SQL

printf 'database users configured with separate application, migration, and backup privileges\n'
