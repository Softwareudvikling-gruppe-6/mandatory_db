# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

Three API processes run at once. Port 8080 is a reverse proxy: `/mysql`, `/mongodb`, and `/neo4j`. See [docs/exam-three-apis.md](docs/exam-three-apis.md).

Copy `.env.example` to `.env` and replace all password placeholders with distinct random hexadecimal strings of at least 32 characters before starting. On Windows, the verification script can generate these automatically and start the development environment in a separate Compose project:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-07-08.ps1 -Start
```

For a regular development startup after configuring `.env`:

```sh
cp .env.example .env
docker compose up -d --build
```

- API: http://localhost:8080/mysql , http://localhost:8080/mongodb , http://localhost:8080/neo4j
- Swagger UI: http://localhost:8081
- MySQL: `127.0.0.1:3308`, database `mandatory_db`
  - Administrator: `database_admin`, password from `ADMIN_DB_PASSWORD` in `.env`
  - Application: `app`, password from `APP_DB_PASSWORD` in `.env`

Replace the placeholder passwords in `.env` before starting Compose. The application, backup, administrator, read-only and restricted passwords must each be at least 32 hexadecimal characters.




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
docker compose --profile migration run --rm --build migrator-mongo
```

Look for `OK` next to all 23 table counts. You can run the command again with the same data without creating duplicates.

To find a movie in MongoDB Compass, connect to `mongodb://127.0.0.1:27017/?directConnection=true` and open `mandatory_db` → `movies`. Replace `<MOVIE TITLE>` in the filter `{ "title": "<MOVIE TITLE>" }` with a title from your data.

### Migrate MySQL data to Neo4j

Set `NEO4J_PASSWORD` in `.env`, and run the migrator from the project directory.

```sh
docker compose --profile migration-neo4j run --rm --build migrator-neo4j
```

Look for `OK` next to all 23 table counts and a final line with the number of verified nodes and relationships. You can run the command again with the same data without creating duplicates.

To see a movie and its relationships, open Neo4j Browser at `http://localhost:7474` and sign in as `neo4j` with your `NEO4J_PASSWORD`. Replace `<MOVIE TITLE>` with a title from your data and run this query.

```cypher
MATCH (movie:Movie {title: '<MOVIE TITLE>'})
OPTIONAL MATCH (movie)-[r]-(connectedNode)
RETURN movie, r, connectedNode
```

## Running the API on MongoDB or Neo4j

`docker compose up` starts three API processes. Nginx on port 8080 routes by prefix:

| Prefix | Process | Database |
|---|---|---|
| `/mysql` | `backend` | MySQL |
| `/mongodb` | `backend-mongodb` | MongoDB |
| `/neo4j` | `backend-neo4j` | Neo4j |

MongoDB and Neo4j still get their data from the migrator. A write on one prefix is not visible on the others.

Swagger UI at http://localhost:8081 has a dropdown for MySQL, MongoDB, and Neo4j. Login cookies stay on the prefix you selected.

```sh
curl http://localhost:8080/mysql/health
curl http://localhost:8080/mongodb/health
curl http://localhost:8080/neo4j/health
```

Copy MySQL into the other two databases once:

```sh
docker compose --profile migration run --rm --build migrator-mongo
docker compose --profile migration-neo4j run --rm --build migrator-neo4j
```

`curl http://localhost:8080/mysql/movies/1` returns Blade Runner. The same path under `/mongodb` and `/neo4j` does too, after those migrators have run.
- To look at the data itself, use MongoDB Compass or Neo4j Browser as described in
  [Migrator setup](#migrator-setup).

`POST /generate` (OpenRouter) is on MySQL and MongoDB. `POST /enrich` is only on MySQL. On MongoDB and Neo4j, the
daily job that removes rated movies from their owner's watchlists runs inside the
backend instead of as a MySQL event.

### Import again

The migrator copies MySQL into MongoDB or Neo4j and then checks that the two match
exactly. Run it again only if nothing was created or changed through the API on
MongoDB or Neo4j. It overwrites the copied data with the MySQL version, so changes
made through the API can be lost, and it stops with an error when it finds data
that does not exist in MySQL. To start over, delete the database's data and import
again. This only deletes the MongoDB or Neo4j data,
MySQL is not touched. The volume names start with `COMPOSE_PROJECT_NAME` from
`.env`, which is `mandatory_db` by default.

MongoDB:

```sh
docker compose rm -sf mongo backend-mongodb
docker volume rm mandatory_db_mongo_data
docker compose up -d
docker compose --profile migration run --rm migrator-mongo
```

Neo4j:

```sh
docker compose rm -sf neo4j backend-neo4j
docker volume rm mandatory_db_neo4j_data
docker compose --profile migration-neo4j run --rm migrator-neo4j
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
