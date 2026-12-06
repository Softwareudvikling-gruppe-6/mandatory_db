# Running the entire solution locally

This guide starts from an empty machine and ends with the API running on MySQL,
MongoDB or Neo4j, with the project's test data loaded in all three databases.

## What you need

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (includes Docker Compose)
- git

Everything else (MySQL, MongoDB, Neo4j, Java, Maven) runs in containers. Run all
commands from the root of the repository, in Terminal on macOS/Linux or PowerShell
on Windows.

## Repository layout

| Part | Location |
|---|---|
| MySQL: tables, keys, indexes, constraints | `backend/src/main/resources/db/migration/V1__init.sql` |
| MySQL: test data | `V2__test_data.sql`, `V10__extended_test_data.sql` and the CSV files in `backend/src/main/resources/db/fixtures/v10/` |
| MySQL: views, stored procedures, triggers, event | `V3`, `V4`, `V5`, `V6`, `V8` and `V9` in `backend/src/main/resources/db/migration/` |
| MySQL: users and privileges | `docker/mysql/setup-users.sh`, `docker/mysql/grant-runtime.sql` |
| CRUD application (Spring Boot, one API for all three databases) | `backend/`. Database code in `backend/src/main/java/dk/kea/mandatorydb/mysql`, `mongodb` and `neo4j` |
| Migrator (MySQL to MongoDB and Neo4j) | `migrator/` |
| MongoDB dump | `nosql/mongodb/mandatory_db.archive.gz` |
| Neo4j dump | `nosql/neo4j/neo4j.dump` |
| Containers and how they connect | `docker-compose.yml` |

## 1. Get the code and create `.env`

```sh
git clone https://github.com/Softwareudvikling-gruppe-6/mandatory_db.git
cd mandatory_db
cp .env.example .env
```

Open `.env` and set:

- The six `*_DB_PASSWORD` values. Each must be a different random hexadecimal
  string of at least 32 characters, for example from `openssl rand -hex 16`.
- `NEO4J_PASSWORD`, at least 8 characters. Neo4j saves it the first time it
  starts, so choose it before step 3.

## 2. Start MySQL and the API

```sh
docker compose up -d --build --wait
```

This creates the MySQL database with its users, tables, views, stored procedures,
triggers, event and test data (Flyway migrations V1 to V10). It also starts the
API on MySQL, Swagger UI and MongoDB.

Check that it works: http://localhost:8080/health shows `{"status":"ok","db":1}`.

## 3. Load MongoDB and Neo4j

There are two ways to get the test data into MongoDB and Neo4j. Both give the same
data.

- **A. Load the dumps** (recommended). Fast and does not need MySQL.
- **B. Run the migrators.** Copies the data from MySQL, as described in
  [Migrator setup](README.md#migrator-setup).

### A. Load the dumps

MongoDB:

```sh
docker compose cp nosql/mongodb/mandatory_db.archive.gz mongo:/tmp/mandatory_db.archive.gz
docker compose exec mongo mongorestore --archive=/tmp/mandatory_db.archive.gz --gzip --drop
```

The last line says `1240 document(s) restored successfully. 0 document(s) failed to restore.`
`--drop` replaces the collections, so the commands can be run again to reset MongoDB.

Neo4j must be stopped while a dump is loaded:

```sh
docker compose --profile neo4j stop neo4j backend-neo4j
docker compose --profile neo4j run --rm --no-deps -v ./nosql/neo4j:/dumps:ro neo4j neo4j-admin database load neo4j --from-path=/dumps --overwrite-destination=true
```

The output ends with `Done: 56 files ...`. If it says `Load failed for databases: 'neo4j'`,
Neo4j was still running. The load replaces all data in Neo4j, so it can also be
used to reset it.

### B. Run the migrators

```sh
docker compose run --rm --build migrator-mongo
docker compose run --rm --build migrator-neo4j
```

Each prints `OK` for all 23 MySQL tables. See [Import again](README.md#import-again)
if you have changed data through the API since the last import.

## 4. Run the API on MongoDB or Neo4j

All three backends use port 8080, so stop the MySQL backend first. MySQL itself is
not needed by the MongoDB and Neo4j backends.

MongoDB:

```sh
docker compose stop backend mysql
docker compose --profile mongodb up -d --build --wait backend-mongodb
```

Neo4j:

```sh
docker compose stop backend mysql
docker compose --profile neo4j up -d --build --wait backend-neo4j
```

Check http://localhost:8080/health again. To switch, stop the running backend and
start another one, see [Switch database](README.md#switch-database).

## 5. Try it

- **Swagger UI:** http://localhost:8081. Register a user with `POST /api/auth/register`,
  log in with `POST /api/auth/login`, and try the other endpoints. Swagger works
  with whichever backend runs on port 8080.
- **Without login:** http://localhost:8080/movies/1 and http://localhost:8080/movies/genre/Drama
- **MySQL:** `127.0.0.1:3308`, database `mandatory_db`, user `database_admin` with
  `ADMIN_DB_PASSWORD` from `.env`.
- **MongoDB Compass:** `mongodb://127.0.0.1:27017/?directConnection=true`, database
  `mandatory_db`. `directConnection=true` is needed because MongoDB runs as a
  replica set.
- **Neo4j Browser:** http://localhost:7474, user `neo4j` with `NEO4J_PASSWORD`
  from `.env`. Neo4j must be running (`docker compose --profile neo4j up -d neo4j`).
  For example:

  ```cypher
  MATCH (movie:Movie {title: 'Blade Runner'})
  OPTIONAL MATCH (movie)-[r]-(connectedNode)
  RETURN movie, r, connectedNode
  ```

## The dumps

| File | Contents | Load with |
|---|---|---|
| `nosql/mongodb/mandatory_db.archive.gz` | Database `mandatory_db`: 6 collections, 1240 documents, with indexes | `mongorestore` |
| `nosql/neo4j/neo4j.dump` | Database `neo4j`: 2254 nodes, 5285 relationships, with constraints and indexes | `neo4j-admin database load` |

The dumps were made from the data the migrators created from the MySQL test data
(V10), after the migrators had verified that MongoDB and Neo4j match MySQL exactly.
They contain only test data.

To make new dumps, for example after the test data has changed, load the data with
the migrators first and then run:

```sh
docker compose exec mongo mongodump --db=mandatory_db --excludeCollection=id_sequences --archive=/tmp/mandatory_db.archive.gz --gzip
docker compose cp mongo:/tmp/mandatory_db.archive.gz nosql/mongodb/mandatory_db.archive.gz
docker compose --profile neo4j stop neo4j backend-neo4j
docker compose --profile neo4j run --rm --no-deps -v ./nosql/neo4j:/dumps neo4j neo4j-admin database dump neo4j --to-path=/dumps --overwrite-destination=true
```

`id_sequences` is left out because the API recreates it. New IDs always continue
after the highest existing ID.

## Stop and clean up

Stop everything, keeping the data:

```sh
docker compose --profile "*" stop
```

Delete everything, including all data in MySQL, MongoDB and Neo4j:

```sh
docker compose --profile "*" down -v
```
