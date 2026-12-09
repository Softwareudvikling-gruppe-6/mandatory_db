# Three APIs behind one proxy

`docker compose up` starts three API processes and one nginx process.

| URL | Process | Database |
|-----|---------|----------|
| http://localhost:8080/mysql/ | `backend` | MySQL |
| http://localhost:8080/mongodb/ | `backend-mongodb` | MongoDB |
| http://localhost:8080/neo4j/ | `backend-neo4j` | Neo4j |

Swagger UI is http://localhost:8081. The top dropdown selects which of those three OpenAPI documents to call. Writes send the CSRF token to the same prefix.

The processes do not share a database. MongoDB and Neo4j are filled by the migrators.
