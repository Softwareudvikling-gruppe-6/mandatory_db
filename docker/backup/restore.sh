#!/bin/bash
set -euo pipefail

: "${MYSQL_HOST:?MYSQL_HOST is required}"
: "${MYSQL_DATABASE:?MYSQL_DATABASE is required}"
: "${MYSQL_USER:?MYSQL_USER is required}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD is required}"

if [[ "$#" -ne 2 || "$2" != "--confirm" ]]; then
    printf 'usage: restore.sh <backup-file-name> --confirm\n' >&2
    exit 2
fi

backup_name=$1
if [[ "$backup_name" == */* || "$backup_name" == *..* || "$backup_name" != mandatory_db_*.sql.gz ]]; then
    printf 'provide only a valid backup file name from /backups\n' >&2
    exit 2
fi

backup_file="/backups/$backup_name"
if [[ ! -f "$backup_file" ]]; then
    printf 'backup file not found: %s\n' "$backup_file" >&2
    exit 1
fi

printf 'restoring %s into %s; existing database objects may be replaced\n' "$backup_name" "$MYSQL_DATABASE" >&2
gzip --decompress --stdout "$backup_file" \
    | mysql \
        --host="$MYSQL_HOST" \
        --user="$MYSQL_USER" \
        --password="$MYSQL_PASSWORD" \
        --database="$MYSQL_DATABASE"

printf 'database restore completed\n'
