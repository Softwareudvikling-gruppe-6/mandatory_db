# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

Copy `.env.example` to `.env` and replace all password placeholders with distinct random hexadecimal strings of at least 32 characters before starting. On Windows, the verification script can generate these automatically and start the development environment in a separate Compose project:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-07-08.ps1 -Start
```

For a regular development startup after configuring `.env`:

```sh
cp .env.example .env
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8081
- MySQL: `127.0.0.1:3308`, database `mandatory_db`
  - Administrator: `database_admin`, password from `ADMIN_DB_PASSWORD` in `.env`
  - Application: `app`, password from `APP_DB_PASSWORD` in `.env`

Replace the placeholder passwords in `.env` before starting Compose. The application, migration, backup, administrator, read-only and restricted passwords must each be at least 32 hexadecimal characters.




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


## Migrator setup

### Migrate MySQL data to MongoDB

Complete the one-time [local setup](#local-setup), then run the migrator from the project directory.

```sh
docker compose run --rm --build migrator-mongo
```

Look for `OK` next to all 23 table counts. You can run the command again with the same data without creating duplicates.

To find a movie in MongoDB Compass, connect to `mongodb://127.0.0.1:27017` and open `mandatory_db` → `movies`. Replace `<MOVIE TITLE>` in the filter `{ "title": "<MOVIE TITLE>" }` with a title from your data.

### Migrate MySQL data to Neo4j

Set `NEO4J_PASSWORD` in `.env`, and run the migrator from the project directory.

```sh
docker compose run --rm --build migrator-neo4j
```

Look for `OK` next to all 23 table counts and a final line with the number of verified nodes and relationships. You can run the command again with the same data without creating duplicates.

To see a movie and its relationships, open Neo4j Browser at `http://localhost:7474` and sign in as `neo4j` with your `NEO4J_PASSWORD`. Replace `<MOVIE TITLE>` with a title from your data and run this query.

```cypher
MATCH (movie:Movie {title: '<MOVIE TITLE>'})
OPTIONAL MATCH (movie)-[r]-(connectedNode)
RETURN movie, r, connectedNode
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


## Pagination

Movie collections, movie reviews, personal reviews, cast credits, award nominations and personal watchlists accept `page` (default 0) and `size` (default 10, maximum 100). Watchlist responses include the first 10 movies as a preview; `GET /watchlists/{watchlistId}?page=1&size=10` pages through the movies in that watchlist.
