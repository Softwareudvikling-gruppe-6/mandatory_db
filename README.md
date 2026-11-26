# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

```sh
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8081
  MySQL: `localhost:3308` (root / `123456`, app / `app`, database `mandatory_db`)




## Automated swagger:

we currently autmate generation of swagger docs, by using the `springdoc-openapi-starter-webmvc-ap`

this scans the backend serv iec for any  `@RestController` and then adds them to the swagger service.


## Migrations:

we use flywheel fromthe spring boot framework, it allows us to do stuff like this:

```sql
CREATE TABLE user_account (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY
);
```


## starting the backups

look at [database security](docs/database-security.md) for documentation on how it works.

start automatic backups on any operating system:

```sh
docker compose --profile backup up -d --build db-backup-scheduler
```

the scheduler creates a backup at startup and every 24 hours. docker must be running and the computer awake. backups are kept for 14 days.

stop automatic backups with:

```sh
docker compose --profile backup stop db-backup-scheduler
```

to restore a backup, confirm that you intend to replace the database contents.

```powershell
.\scripts\restore-db.ps1 -BackupFile mandatory_db_YYYYMMDDTHHMMSSZ.sql.gz -Confirm
```

## Backend tests

With Java 26 and Maven installed, compile production and test sources with:

```sh
mvn -B -ntp -f backend/pom.xml test-compile
```

Run database-free authentication service regression tests with:

```sh
mvn -B -ntp -f backend/pom.xml -Dtest=AuthServiceTest test
```

The nine MySQL integration tests cover movie persistence, filtering, sorting,
pagination, the runtime constraint, registration, password hashing, duplicates,
login and account banning. They explicitly select the `mysql` profile, with
`demo-auth` also enabled for authentication tests. They run only when
`RUN_DB_INTEGRATION_TESTS=true`; otherwise Maven reports them as skipped.

Run them against the dedicated disposable MySQL database with Docker running:

```sh
docker compose -p mandatory-db-integration -f docker-compose.integration.yml run --rm integration-tests
docker compose -p mandatory-db-integration -f docker-compose.integration.yml down
```

This configuration enables the test flag, uses a temporary database without
published ports, and leaves the development database volumes untouched. These
tests do not establish MongoDB/Neo4j persistence equivalence; see the remaining
work in [the domain-model documentation](docs/nosql-data-models.md).

