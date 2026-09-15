# Mandatory Database project

Java backend, Swagger UI, and MySQL via Docker Compose.

```sh
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8081
- MySQL: `localhost:3308` (root / `123456`, app / `app`, database `mandatory_db`)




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


