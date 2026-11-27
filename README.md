# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

Copy `.env.example` to `.env` and replace all password placeholders with distinct random hexadecimal strings of at least 32 characters before starting. On Windows, the verification script can generate these automatically and start the development environment in a separate Compose project:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-07-08.ps1 -Start
```

For a regular development startup after configuring `.env`:

```sh
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8081
  MySQL: `localhost:3308` (credentials in `.env`, database `mandatory_db`)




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

