# Database security

## Users and privileges

The MySQL database uses separate accounts, each with only the privileges it needs (least privilege). All accounts are created in [`V11__database_users_and_privileges.sql`](../backend/src/main/resources/db/migration/V11__database_users_and_privileges.sql) and [`V12__app_admin_user.sql`](../backend/src/main/resources/db/migration/V12__app_admin_user.sql). Their passwords are Flyway placeholders filled in from `.env`.

| Account | Used by | Privileges |
|---|---|---|
| `app` | The backend, for anonymous users and users with the `USER` role | See below |
| `app_admin` | The backend, for users with the `ADMIN` role | The same as `app`, plus full CRUD on `MovieCharacterCasting` and `AwardNomination` and `UPDATE (is_active)` on `AppUser` |
| `database_admin` | People administering the database | All privileges on `mandatory_db`, with grant option |
| `database_readonly` | The migrator | `SELECT` on all tables and views in `mandatory_db` |
| `database_restricted` | Read access without personal or financial data | `SELECT` on the views `PublicAppUsers`, `PublicMovieCatalog` and `MovieRatings` and the tables `Genre` and `MovieGenre` |
| `app_backup` | The backup container | Global `SELECT` plus `SHOW VIEW`, `TRIGGER` and `EVENT` on `mandatory_db` |
| `root` | Flyway at backend startup and manual restores | Everything |

`app` has:

- `SELECT`, `INSERT`, `UPDATE` and `DELETE` on `Movie`, `Rating`, `Review` and `Watchlist`
- `SELECT`, `INSERT` and `DELETE` on `WatchlistMovie`, and `UPDATE` on its `movie_id` column only
- `SELECT` and `DELETE` on `MovieCharacterCasting` and `AwardNomination`
- `SELECT` and `INSERT` on `Person`, `Award` and `MoviePerson`
- `SELECT` on `MovieCharacter` and the view `MovieRatings`
- `SELECT` on selected `AppUser` columns, and `INSERT` on `username`, `email`, `password_hash` and `is_active` for registration
- `EXECUTE` on `GetAverageRating`, `GetMovieDetails` and `GetMoviesByGenrePage`

### How the backend chooses the account

[`RoleDataSource`](../backend/src/main/java/dk/kea/mandatorydb/mysql/RoleDataSource.java) opens each database connection as `app_admin` when the logged-in user has the `ADMIN` role, and as `app` otherwise. An ordinary user can therefore not create or change cast and award nominations or ban accounts, even if the API had a bug: the database itself refuses it.

Neither `app` nor `app_admin` can change `app_role` or read or change the audit table `MovieAudit`. New users always get the default role `USER`. Only `database_admin` can make a user an admin.

### Views for restricted access

`PublicAppUsers` and `PublicMovieCatalog` ([`V8`](../backend/src/main/resources/db/migration/V8__restricted_views_and_genre_pagination.sql)) are `SQL SECURITY DEFINER` views. `database_restricted` can read them without having access to the tables behind them, so it never sees email addresses, password hashes, movie budgets and revenue, or audit records.

### Credentials and network access

- All passwords are stored in the local `.env` file, which Git ignores. `.env.example` contains only placeholders.
- MySQL, MongoDB and Neo4j only listen on `127.0.0.1`, so they cannot be reached from other computers.
- Neo4j requires a password (`NEO4J_PASSWORD`). The local MongoDB runs without authentication and relies on only being reachable from the local computer.
- Application users' passwords are stored as BCrypt hashes, never in plain text.

## SQL injection

User input is never joined into a query string:

- **MySQL:** Spring Data JPA binds repository values as parameters. JDBC calls to `GetAverageRating`, `GetMovieDetails` and `GetMoviesByGenrePage` use `?` placeholders. The connection uses `allowMultiQueries=false`, so one call cannot run several statements.
- **MongoDB:** Queries are built with the driver's `Filters` and `Sorts` builders, not from JSON strings.
- **Neo4j:** Cypher queries pass values as parameters (`$movieId`, `$name` and so on).
- **Sorting:** Only the fields `movieId`, `title`, `releaseDate` and `runtimeMinutes` are accepted (`MovieService.SORTABLE_FIELDS`, and a fixed list in `Neo4jMovieRepository`).

## Backups

The `db-backup-scheduler` container ([`docker/backup/`](../docker/backup/)) logs in as `app_backup`. It runs `mysqldump` with routines, triggers and events and compresses the result with gzip. It makes a backup when it starts and then every 24 hours, as long as Docker is running and the computer is awake. Backups are kept for 14 days in the `backups/` folder, which Git ignores. The backups cover MySQL only. MongoDB and Neo4j can be recreated from MySQL with the migrator.

On macOS and Linux the container restricts the backup files to their owner. On Windows the `backups` folder inherits its permissions from the project folder, so keep the project in your own user folder.

The backup files are **not encrypted**. This is acceptable for the project's test data, but not for real personal data.

A restore uses `root`, so stored procedures, views and triggers keep their original `DEFINER`. The restore script only accepts a file name from `backups/` and requires `--confirm`, because it replaces the database contents.

## Auditing and transactions

The `MovieAudit` table ([`V9`](../backend/src/main/resources/db/migration/V9__movie_auditing.sql)) records every insert, update and delete on `Movie` through `AFTER` triggers:

- The old and new values are stored as JSON snapshots.
- `changed_by` contains `USER()`, which identifies the database account (`app` or `app_admin`), not the logged-in web user.
- There is no foreign key to `Movie`, so the audit records remain after a movie is deleted.
- The trigger runs in the same InnoDB transaction as the movie change. If the change is rolled back, the audit record is rolled back too.

## Verification

On Windows, this script generates any missing passwords, starts a separate Compose project with fresh volumes and checks access control, pagination, auditing and rollback:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-07-08.ps1 -ProjectName mandatory_db_final -Start
```

Use a fresh volume for verification. Older database volumes may have outdated Flyway checksums and object definers, and the script does not repair or delete them.
