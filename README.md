# Mandatory Database project

A movie database (movies, people, cast, genres, ratings, reviews, watchlists and award nominations) implemented in three database systems:

- **MySQL**: the relational source database, created and filled by SQL scripts that run automatically.
- **MongoDB**: a document database with the same data.
- **Neo4j**: a graph database with the same data.

A Spring Boot REST API (CRUD application) runs once for each database. A migrator application copies all data from MySQL to MongoDB and Neo4j.

## How the code is organized

```text
backend/                                   CRUD application (Spring Boot REST API), shared by all three databases
  src/main/java/dk/kea/mandatorydb/
    controller/, service/, dto/            REST endpoints and business logic (same for all databases)
    repository/                            Repository interfaces
    mysql/                                 MySQL implementation (JPA and JDBC)
    mongodb/                               MongoDB implementation
    neo4j/                                 Neo4j implementation (Cypher)
  src/main/resources/db/migration/         Relational database scripts (run in order by Flyway)
  src/main/resources/db/fixtures/v10/      CSV test data loaded by V10__extended_test_data.sql
  src/test/                                Integration tests
migrator/                                  Migration application: MySQL → MongoDB / Neo4j
docker/                                    Reverse proxy, Swagger UI and MySQL backup containers
docs/                                      Extra documentation
scripts/                                   Helper scripts (backup restore, verification)
terraform/, .github/workflows/             Cloud deployment and CI (not needed to run locally)
docker-compose.yml                         Starts the whole system locally
```

The database is chosen with a Spring profile. `docker-compose.yml` starts the same backend three times: `backend` (profile `mysql`), `backend-mongodb` (profile `mongodb`) and `backend-neo4j` (profile `neo4j`).

### Relational database scripts

| Script | Content |
|---|---|
| `V1__init.sql` | Tables, primary and foreign keys (`ON DELETE CASCADE` / `SET NULL`), indexes, `UNIQUE` and `CHECK` constraints |
| `V2__test_data.sql`, `V10__extended_test_data.sql` | Test data |
| `V3__views.sql` | View `MovieRatings` |
| `V4__functions_and_procedures.sql` | Function `GetAverageRating`, procedures `GetMovieDetails` and `GetMoviesByGenre` |
| `V5__review_updated_at_trigger.sql` | Trigger `review_before_update` |
| `V6__event.sql` | Event `cleanup_watched_movies` (daily) |
| `V7__add_app_user_role.sql` | User roles (`USER` / `ADMIN`) |
| `V8__restricted_views_and_genre_pagination.sql` | Views `PublicMovieCatalog` and `PublicAppUsers`, procedure `GetMoviesByGenrePage` |
| `V9__movie_auditing.sql` | Table `MovieAudit` and triggers `movie_after_insert/update/delete` |
| `V11__database_users_and_privileges.sql`, `V12__app_admin_user.sql` | Database users and privileges, see [docs/database-security.md](docs/database-security.md) |

## Local setup

### Prerequisites

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (or Docker Engine with Docker Compose v2)
- Git
- Free ports: 3308, 7474, 7687, 8080, 8081 and 27017

Java and Maven are not needed: everything is built in Docker.

### 1. Get the code and configure passwords

```sh
git clone https://github.com/Softwareudvikling-gruppe-6/mandatory_db.git
cd mandatory_db
cp .env.example .env
```

Open `.env` and replace every `replace_with_...` value and the empty `NEO4J_PASSWORD` with its own random value of at least 32 characters, for example from `openssl rand -hex 32`. Set `NEO4J_PASSWORD` before the first start: Neo4j only reads it when its volume is empty. `OPENROUTER_API_KEY` is optional and only used by `POST /generate` and `POST /enrich`.

### 2. Start the system and create MySQL

```sh
docker compose up -d --build
```

The first build takes a few minutes. When the MySQL backend starts, Flyway runs `V1`–`V12` and creates the whole MySQL database with test data, views, procedures, triggers, the event and the database users. MongoDB and Neo4j start empty.

### 3. Import MongoDB and Neo4j

Use **one** of these options.

**Option A: migrate from MySQL**

```sh
docker compose --profile migration run --rm --build migrator-mongo
docker compose --profile migration-neo4j run --rm --build migrator-neo4j
```

Each migrator prints `OK` next to all 23 tables. The Neo4j migrator ends with `Neo4j verified 2254 nodes and 5285 relationships`.

**Option B: import the dump files**

Put the dump files in the project as `dumps/mongodb/mandatory_db.archive.gz` and `dumps/neo4j/neo4j.dump`, then run:

```sh
# MongoDB
docker compose cp dumps/mongodb/mandatory_db.archive.gz mongo:/tmp/mandatory_db.archive.gz
docker compose exec mongo mongorestore --drop --gzip --archive=/tmp/mandatory_db.archive.gz

# Neo4j (Neo4j Community can only load a dump while the database is stopped)
docker compose stop backend-neo4j neo4j
docker compose run --rm --no-deps -v ./dumps/neo4j:/dumps neo4j neo4j-admin database load neo4j --from-path=/dumps --overwrite-destination=true
docker compose up -d
```

Both options replace any data already in MongoDB or Neo4j. MySQL is not touched.

### 4. Check that everything works

```sh
curl http://localhost:8080/mysql/health        # {"status":"ok","db":1}
curl http://localhost:8080/mongodb/health
curl http://localhost:8080/neo4j/health
curl http://localhost:8080/neo4j/movies/1      # Blade Runner (also under /mysql and /mongodb)
```

## Using the system

| What | Where |
|---|---|
| REST API | http://localhost:8080/mysql, http://localhost:8080/mongodb and http://localhost:8080/neo4j |
| Swagger UI | http://localhost:8081: choose MySQL, MongoDB or Neo4j in the dropdown at the top |
| MySQL | `127.0.0.1:3308`, database `mandatory_db`, user `database_admin` with `ADMIN_DB_PASSWORD` |
| MongoDB | `mongodb://127.0.0.1:27017/?directConnection=true`, database `mandatory_db` (for example in MongoDB Compass) |
| Neo4j Browser | http://localhost:7474, user `neo4j` with `NEO4J_PASSWORD` |

The three APIs share no data: a change made through `/mongodb` is not visible under `/mysql` or `/neo4j`.

### Logging in

Reading movies, reviews and award nominations needs no login. Ratings, reviews, watchlists, movie changes and `/generate` need a user. Create one in Swagger UI with `POST /api/auth/register` and log in with `POST /api/auth/login`. The login is stored in a cookie for the selected database, and Swagger UI adds the CSRF token by itself.

Deleting movies and managing cast and award nominations requires an admin. Make your user an admin in the database you use, then log in again:

```sh
# MySQL (asks for ADMIN_DB_PASSWORD)
docker compose exec mysql mysql -u database_admin -p mandatory_db -e "UPDATE AppUser SET app_role = 'ADMIN' WHERE email = 'you@example.com';"

# MongoDB
docker compose exec mongo mongosh mandatory_db --eval 'db.users.updateOne({ email: "you@example.com" }, { $set: { appRole: "ADMIN" } })'

# Neo4j (replace <NEO4J_PASSWORD>)
docker compose exec neo4j cypher-shell -u neo4j -p <NEO4J_PASSWORD> "MATCH (u:AppUser {email: 'you@example.com'}) SET u.appRole = 'ADMIN'"
```

### Pagination

Movie lists, reviews, cast credits, award nominations and watchlists accept `page` (default 0) and `size` (default 10, maximum 100). A watchlist response includes its first 10 movies; `GET /watchlists/{watchlistId}?page=1&size=10` pages through the rest.

### Scheduled cleanup

The MySQL event `cleanup_watched_movies` runs once a day and removes movies from a user's watchlists when that user has rated them. MongoDB and Neo4j have no events, so the same cleanup runs as a daily scheduled job in `backend-mongodb` and `backend-neo4j`.

## Starting over

To reset one database, delete its volume and import again. The volume names start with `COMPOSE_PROJECT_NAME` from `.env` (`mandatory_db` by default).

```sh
docker compose down
docker volume rm mandatory_db_mongo_data      # or mandatory_db_neo4j_data / mandatory_db_mysql_data
docker compose up -d --build
```

After resetting MongoDB or Neo4j, repeat [step 3](#3-import-mongodb-and-neo4j). MySQL is created again automatically.

## MySQL backups

Automatic backups (one at startup, then every 24 hours, kept for 14 days in `backups/`):

```sh
docker compose --profile backup up -d --build db-backup-scheduler
docker compose --profile backup stop db-backup-scheduler      # stop again
```

Restore a backup. This replaces the database contents:

```sh
docker compose --profile backup run --rm db-restore mandatory_db_YYYYMMDDTHHMMSSZ.sql.gz --confirm
```

See [docs/database-security.md](docs/database-security.md) for users, privileges, SQL injection protection, backups and auditing.
