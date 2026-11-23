# database security

## user and privileges
the project uses separate mysql accounts:

- `app` is used by the backend and has select, insert, update, delete, and execute privileges on `mandatory_db`.
- `app_migrator` is used by flyway. its schema-level privileges let it create and update database objects.
- manual restore uses the root account so stored objects can keep their original `DEFINER`.
- `app_backup` is read-only. mysqldump needs global `select` to include stored routines, so this account can read schemas on this mysql server but cannot change them.
- root credentials are used by the setup service and manual restores. the mysql port is bound to the local computer.

credentials are stored in the local `.env` file, which is ignored by git. the setup service configures the accounts when compose starts. on an existing database, set `MYSQL_ROOT_CURRENT_PASSWORD` to the current root password once so the setup service can switch to `MYSQL_ROOT_PASSWORD` without deleting the data volume.

## sql injection

the application keeps query structure separate from user input:

- spring data jpa binds repository method values as parameters.
- jdbc calls to `GetAverageRating`, `GetMovieDetails`, and `GetMoviesByGenre` use `?` placeholders.
- movie sorting only accepts the fields in `MovieService.SORTABLE_FIELDS`.
- `allowMultiQueries=false` blocks multiple sql statements in one jdbc call. separate calls and statements inside stored procedures still work.

parameter binding and the sort allowlist are the primary protections. do not build sql or jpql by joining user input into a query.

## backups

the scheduler runs `mysqldump` and compresses the result with gzip. the resulting `.sql.gz` file is not encrypted. this is intended for the project's test data and local development.

the backup container sets restrictive permissions on macos and linux. on windows, the `backups` folder inherits its access control list from the project folder, so keep the project under your user account and restrict access to that folder. the repository ignores `backups/`.

the scheduler creates a backup when it starts and every 24 hours. it requires docker to be running and the computer to be awake. it retains successful backups for 14 days. use the restore service to practice recovery and confirm the expected tables and data are present.

note: the files are NOT encrypted.
