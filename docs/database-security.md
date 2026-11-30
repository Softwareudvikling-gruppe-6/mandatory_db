# database security

## user and privileges
the project uses separate mysql accounts:

- `app` is used by the backend. It has CRUD privileges on `Movie`, `Rating`, `Review`, `Watchlist`, `MovieCharacterCasting` and `AwardNomination`; read/insert/delete and membership-key update privileges on `WatchlistMovie`; read access to `Person`, `MovieCharacter`, `Award` and `MovieRatings`; and execute access to the three routines used by the API. Selected `AppUser` columns support authentication and ORM reads. Registration uses the database default USER role; only account status can be updated by the runtime account. It cannot directly read or modify the audit log or change account roles.
- `database_admin` has full privileges on `mandatory_db`, including the grant option for that schema.
- `database_readonly` can read all tables and views in `mandatory_db` but cannot write.
- `database_restricted` can only read public views and selected catalog tables; it cannot read account emails, password hashes, movie financial fields or audit records.
- `app_migrator` is used by flyway. its schema-level privileges let it create and update database objects.
- manual restore uses the root account so stored objects can keep their original `DEFINER`.
- `app_backup` is read-only. mysqldump needs global `select` to include stored routines, so this account can read schemas on this mysql server but cannot change them.
- root credentials are used by the setup service and manual restores. the mysql port is bound to the local computer.

credentials are stored in the local `.env` file, which is ignored by git. the setup service creates accounts, the dedicated Flyway service migrates the schema, and the privileges service applies object-specific grants before the backend starts. Hibernate schema validation is disabled for the restricted runtime account; Flyway owns schema changes. on an existing database, set `MYSQL_ROOT_CURRENT_PASSWORD` to the current root password once so the setup service can switch to `MYSQL_ROOT_PASSWORD` without deleting the data volume.

## sql injection

the application keeps query structure separate from user input:

- spring data jpa binds repository method values as parameters.
- jdbc calls to `GetAverageRating`, `GetMovieDetails`, and `GetMoviesByGenrePage` use `?` placeholders.
- movie sorting only accepts the fields in `MovieService.SORTABLE_FIELDS`.
- `allowMultiQueries=false` blocks multiple sql statements in one jdbc call. separate calls and statements inside stored procedures still work.

parameter binding and the sort allowlist are the primary protections. do not build sql or jpql by joining user input into a query.

## backups

the scheduler runs `mysqldump` and compresses the result with gzip. the resulting `.sql.gz` file is not encrypted. this is intended for the project's test data and local development.

the backup container sets restrictive permissions on macos and linux. on windows, the `backups` folder inherits its access control list from the project folder, so keep the project under your user account and restrict access to that folder. the repository ignores `backups/`.

the scheduler creates a backup when it starts and every 24 hours. it requires docker to be running and the computer to be awake. it retains successful backups for 14 days. use the restore service to practice recovery and confirm the expected tables and data are present.

note: the files are NOT encrypted.

## auditing and transactions

The `MovieAudit` table records movie insert, update and delete operations through AFTER triggers. JSON snapshots include all movie fields other than the separately stored ID. Audit records remain after movie deletion because there is no foreign key to Movie. The recorded `USER()` identifies the database connection account, not the authenticated web user. Movie writes and audit inserts are atomic in InnoDB; rollback removes both. The backend's existing transactional movie service methods are unchanged.

Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-07-08.ps1 -ProjectName mandatory_db_final -Start` from the repository root to generate missing local credentials, start a separate Compose project, and verify access controls, pagination, auditing and rollback. Existing pre-security database volumes may have older Flyway checksums and object definers: do not repair or delete them automatically. Use a separate fresh volume for verification.
