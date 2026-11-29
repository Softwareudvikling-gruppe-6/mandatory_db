# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

```sh
cp .env.example .env
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8081
- MySQL: `127.0.0.1:3308`, database `mandatory_db`
  - Admin: username `root`, password from `MYSQL_ROOT_PASSWORD` in `.env` (the example uses `123456`)
  - Application: username `app`, password from `APP_DB_PASSWORD` in `.env` (not `app`)

Replace the placeholder passwords in `.env` before starting Compose. The application, migration, and backup passwords must each be at least 32 hexadecimal characters.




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

