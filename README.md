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

`docker-compose.yml` defines the five core services (`mysql`, `backend`, `mongo`, `neo4j`, `swagger`). Optional migrators, backups and CI tests use Compose profiles (`migration`, `migration-neo4j`, `backup`, `ci`) in the same file.

- API: http://localhost:8080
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

The same API runs on MySQL, MongoDB or Neo4j. Use one `backend` service and set
`APP_SPRING_PROFILES_ACTIVE` in `.env` (or for a single command, prefix the
variable) to pick the database:

| Database | `APP_SPRING_PROFILES_ACTIVE` |
|---|---|
| MySQL (default) | `demo-auth,mysql` |
| MongoDB | `demo-auth,mongodb` |
| Neo4j | `demo-auth,neo4j` |

Good to know:

- Endpoints, request and response bodies, status codes, sorting and pagination
  are the same on all three.
- MongoDB and Neo4j get their data from MySQL with the migrator. It is a one-time
  copy: after that each database has its own data, so what you create through the
  API on MongoDB is not in MySQL or Neo4j.
- All backends use port 8080, so run one at a time.

### Before the first run

Create `.env` as described at the top of this README. For Neo4j, also set
`NEO4J_PASSWORD` (at least 8 characters). Neo4j saves the password the first time
it starts, so if you change it later you have to reset the Neo4j data (see
[Import again](#import-again)).

### Start on MongoDB

Step 1: Build and start MySQL, MongoDB, the MySQL backend and Swagger

```sh
docker compose up -d --build
```

Step 2: Copy the MySQL data into MongoDB (first time only). It prints `OK` for each of the 23 tables.

```sh
docker compose --profile migration run --rm --build migrator-mongo
```

Step 3: Stop the MySQL backend and MySQL to free port 8080

```sh
docker compose stop backend mysql
```

Step 4: Build and start the API on MongoDB

```sh
APP_SPRING_PROFILES_ACTIVE=demo-auth,mongodb docker compose up -d --no-deps --build --wait backend
```

Step 5: Check the API. It prints `{"status":"ok","db":1}`.

```sh
curl http://localhost:8080/health
```

### Start on Neo4j

Step 1: Build and start MySQL, MongoDB, the MySQL backend and Swagger

```sh
docker compose up -d --build
```

Step 2: Copy the MySQL data into Neo4j (first time only). It ends with `Neo4j verified ... nodes and ... relationships`.

```sh
docker compose --profile migration-neo4j run --rm --build migrator-neo4j
```

Step 3: Stop the MySQL backend and MySQL to free port 8080

```sh
docker compose stop backend mysql
```

Step 4: Build and start the API on Neo4j

```sh
APP_SPRING_PROFILES_ACTIVE=demo-auth,neo4j docker compose up -d --no-deps --build --wait backend
```

Step 5: Check the API. It prints `{"status":"ok","db":1}`.

```sh
curl http://localhost:8080/health
```

### Check that it works

- `docker compose ps` shows `backend` as healthy with the profile you selected.
- `curl http://localhost:8080/movies/1` returns Blade Runner.
- Swagger UI at http://localhost:8081 talks to whichever backend runs on port
  8080. Register and log in there to try the endpoints that need a user.
- To look at the data itself, use MongoDB Compass or Neo4j Browser as described in
  [Migrator setup](#migrator-setup).

`POST /generate` (OpenRouter) is only available on MySQL. On MongoDB and Neo4j, the
daily job that removes rated movies from their owner's watchlists runs inside the
backend instead of as a MySQL event.

### Switch database

Step 1: Stop the MongoDB or Neo4j backend and Neo4j. Stopping a service that is not running does nothing.

```sh
docker compose stop backend neo4j
```

Step 2: Start the database you want to use.

- MySQL: start MySQL and the MySQL backend again, then check `/health` as above.

  ```sh
  docker compose up -d --wait
  ```

- MongoDB or Neo4j: follow [Start on MongoDB](#start-on-mongodb) or
  [Start on Neo4j](#start-on-neo4j). Skip step 2 if the data was already imported.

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
docker compose rm -sf mongo backend
docker volume rm mandatory_db_mongo_data
docker compose up -d
docker compose --profile migration run --rm migrator-mongo
```

Neo4j:

```sh
docker compose rm -sf neo4j backend
docker volume rm mandatory_db_neo4j_data
docker compose up -d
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
