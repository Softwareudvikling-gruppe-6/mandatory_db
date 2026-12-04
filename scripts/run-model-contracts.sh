#!/bin/sh
# Invoked inside a disposable Java 26 Maven container by verify-domain-models.ps1.
set -u
mode=${1:-unit}
source_root=${SOURCE_ROOT:-/source}
report_root=${REPORT_ROOT:-/reports}
work=/tmp/domain-model-verification
mkdir -p "$work/backend" "$work/migrator" "$report_root/$mode"
cp "$source_root/backend/pom.xml" "$work/backend/"
cp -R "$source_root/backend/src" "$work/backend/"
cp "$source_root/migrator/pom.xml" "$work/migrator/"
cp -R "$source_root/migrator/src" "$work/migrator/"
cd "$work/backend" || exit 1
case "$mode" in
  unit)
    mvn -B -ntp -Pmigration-contract \
      -Dtest=DomainModelIsolationTest,MongoMigrationContractTest,Neo4jMigrationContractTest test \
      > "$report_root/$mode.log" 2>&1
    result=$?
    ;;
  database)
    mvn -B -ntp -Pmigration-contract -Dtest=MigratorDatabaseContractTest test \
      > "$report_root/$mode.log" 2>&1
    result=$?
    ;;
  lint)
    mvn -B -ntp checkstyle:check > "$report_root/$mode.log" 2>&1
    result=$?
    ;;
  migrator)
    cd "$work/migrator" || exit 1
    mvn -B -ntp package > "$report_root/$mode.log" 2>&1
    result=$?
    ;;
  *) echo "Unknown verification mode: $mode" >&2; exit 2 ;;
esac
if [ -d target/surefire-reports ]; then
  cp -R target/surefire-reports "$report_root/$mode/"
fi
if [ -f target/checkstyle-result.xml ]; then
  cp target/checkstyle-result.xml "$report_root/$mode/"
fi
tail -50 "$report_root/$mode.log"
exit "$result"
