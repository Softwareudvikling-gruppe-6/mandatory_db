# Three APIs at once (exam demo)

The product is **one codebase**, **three running API processes** — each process uses **one** database. That is different from one process choosing the database per HTTP request (that is not implemented).

| API | Port (local) | Port (production EC2) | Database |
|-----|----------------|------------------------|----------|
| MySQL | 8080 | 8080 | MySQL |
| MongoDB | 8082 | 8082 | MongoDB / DocumentDB |
| Neo4j | 8083 | 8083 | Neo4j |

Swagger UI on port **8081** is wired to **MySQL only** (`http://localhost:8080`). For MongoDB and Neo4j, call the API directly (curl, Postman, browser on `/health`).

## Local

```sh
cp .env.example .env   # fill passwords
docker compose up -d --build mysql mongo neo4j backend backend-mongodb backend-neo4j swagger
```

After MySQL has migrated and data exists, run both migrators once:

```sh
docker compose --profile migration run --rm migrator-mongo
docker compose --profile migration-neo4j run --rm migrator-neo4j
```

Check:

```sh
curl -s http://127.0.0.1:8080/health
curl -s http://127.0.0.1:8082/health
curl -s http://127.0.0.1:8083/health
```

Same movie id should match across the three (e.g. `curl http://127.0.0.1:8080/movies/1` vs `:8082` vs `:8083`).

## Production

Terraform starts **three** backend containers on the app instance (see `terraform/main.tf`). After deploy, run the **Migrate** workflow twice (`mongo` and `neo4j`) so DocumentDB and Aura have data.

Terraform outputs: `api_mysql_url`, `api_mongodb_url`, `api_neo4j_url`.

## What this does not do

- One URL that routes each request to a different engine.
- One JVM connected to all three stores for the same endpoint.

If examiners ask for that, it needs a new design (router layer or separate services with a gateway).