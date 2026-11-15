#!/bin/bash
set -euo pipefail

: "${MYSQL_HOST:?MYSQL_HOST is required}"
: "${MYSQL_DATABASE:?MYSQL_DATABASE is required}"
: "${MYSQL_USER:?MYSQL_USER is required}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD is required}"
: "${BACKUP_RETENTION_DAYS:=14}"

if [[ ! "$BACKUP_RETENTION_DAYS" =~ ^[1-9][0-9]*$ ]]; then
    printf 'BACKUP_RETENTION_DAYS must be a positive integer\n' >&2
    exit 2
fi

umask 077
mkdir -p /backups
if ! chmod 700 /backups 2>/dev/null; then
    printf 'could not set backup directory permissions. check the host folder permissions\n' >&2
fi

timestamp=$(date -u +%Y%m%dT%H%M%SZ)
backup_file="/backups/mandatory_db_${timestamp}.sql.gz"
temporary_file="${backup_file}.tmp.$$"
trap 'rm -f "$temporary_file"' EXIT HUP INT TERM

mysqldump \
    --host="$MYSQL_HOST" \
    --user="$MYSQL_USER" \
    --password="$MYSQL_PASSWORD" \
    --single-transaction \
    --set-gtid-purged=OFF \
    --skip-lock-tables \
    --routines \
    --events \
    --triggers \
    --no-tablespaces \
    "$MYSQL_DATABASE" \
    | gzip --stdout > "$temporary_file"

if ! chmod 600 "$temporary_file" 2>/dev/null; then
    printf 'could not set backup file permissions. check the host folder permissions\n' >&2
fi
mv "$temporary_file" "$backup_file"
trap - EXIT HUP INT TERM

find /backups -type f -name 'mandatory_db_*.sql.gz' \
    -mtime "+$((BACKUP_RETENTION_DAYS - 1))" -exec rm -f {} +

printf 'database backup created: %s\n' "$backup_file"
