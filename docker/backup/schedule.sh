#!/bin/bash
set -uo pipefail

: "${BACKUP_INTERVAL_SECONDS:=86400}"

if [[ ! "$BACKUP_INTERVAL_SECONDS" =~ ^[1-9][0-9]*$ ]]; then
    printf 'BACKUP_INTERVAL_SECONDS must be a positive integer\n' >&2
    exit 2
fi

trap 'exit 0' INT TERM

printf 'backup scheduler started; interval: %s seconds\n' "$BACKUP_INTERVAL_SECONDS"

while true; do
    if ! /usr/local/bin/backup.sh; then
        printf 'scheduled backup failed; it will be retried after the interval\n' >&2
    fi
    sleep "$BACKUP_INTERVAL_SECONDS" &
    wait $!
done
