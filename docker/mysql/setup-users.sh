#!/bin/bash
set -euo pipefail

: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD is required}"
: "${APP_DB_PASSWORD:?APP_DB_PASSWORD is required}"
: "${MIGRATION_DB_PASSWORD:?MIGRATION_DB_PASSWORD is required}"
: "${BACKUP_DB_PASSWORD:?BACKUP_DB_PASSWORD is required}"
: "${ADMIN_DB_PASSWORD:?ADMIN_DB_PASSWORD is required}"
: "${READONLY_DB_PASSWORD:?READONLY_DB_PASSWORD is required}"
: "${RESTRICTED_DB_PASSWORD:?RESTRICTED_DB_PASSWORD is required}"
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
validate_secret ADMIN_DB_PASSWORD "$ADMIN_DB_PASSWORD"
validate_secret READONLY_DB_PASSWORD "$READONLY_DB_PASSWORD"
validate_secret RESTRICTED_DB_PASSWORD "$RESTRICTED_DB_PASSWORD"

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

# Object-level grants require the tables, views and routines created by Flyway.
if [[ "${1:-accounts}" == "privileges" ]]; then
    MYSQL_PWD="$root_connection_password" mysql --host="$MYSQL_HOST" --user=root --database=mandatory_db < /setup/grant-runtime.sql
    printf 'database object privileges configured\n'
    exit 0
fi

MYSQL_PWD="$root_connection_password" mysql \
    --host="$MYSQL_HOST" \
    --user=root \
    --database=mandatory_db <<SQL

CREATE USER IF NOT EXISTS 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
ALTER USER 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app'@'%';

-- Runtime object privileges are assigned by the post-migration service.

CREATE USER IF NOT EXISTS 'database_admin'@'%' IDENTIFIED BY '${ADMIN_DB_PASSWORD}';
ALTER USER 'database_admin'@'%' IDENTIFIED BY '${ADMIN_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_admin'@'%';
GRANT ALL PRIVILEGES ON mandatory_db.* TO 'database_admin'@'%' WITH GRANT OPTION;

CREATE USER IF NOT EXISTS 'database_readonly'@'%' IDENTIFIED BY '${READONLY_DB_PASSWORD}';
ALTER USER 'database_readonly'@'%' IDENTIFIED BY '${READONLY_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_readonly'@'%';
GRANT SELECT ON mandatory_db.* TO 'database_readonly'@'%';

CREATE USER IF NOT EXISTS 'database_restricted'@'%' IDENTIFIED BY '${RESTRICTED_DB_PASSWORD}';
ALTER USER 'database_restricted'@'%' IDENTIFIED BY '${RESTRICTED_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_restricted'@'%';

CREATE USER IF NOT EXISTS 'app_migrator'@'%' IDENTIFIED BY '${MIGRATION_DB_PASSWORD}';
ALTER USER 'app_migrator'@'%' IDENTIFIED BY '${MIGRATION_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_migrator'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, DROP, REFERENCES, INDEX, ALTER,
    CREATE VIEW, SHOW VIEW, TRIGGER, CREATE ROUTINE, ALTER ROUTINE, EXECUTE, EVENT,
    CREATE TEMPORARY TABLES
    ON mandatory_db.* TO 'app_migrator'@'%';

CREATE USER IF NOT EXISTS 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}';
ALTER USER 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_backup'@'%';
GRANT SELECT ON *.* TO 'app_backup'@'%';
GRANT SHOW VIEW, TRIGGER, EVENT ON mandatory_db.* TO 'app_backup'@'%';

ALTER USER 'root'@'localhost' IDENTIFIED BY '${MYSQL_ROOT_PASSWORD}';
ALTER USER 'root'@'%' IDENTIFIED BY '${MYSQL_ROOT_PASSWORD}';

SQL

printf 'database accounts configured; object privileges follow migrations\n'