-- Application and operational accounts. Passwords are Flyway placeholders from the environment.

CREATE USER IF NOT EXISTS 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
ALTER USER 'app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app'@'%';

CREATE USER IF NOT EXISTS 'database_admin'@'%' IDENTIFIED BY '${ADMIN_DB_PASSWORD}';
ALTER USER 'database_admin'@'%' IDENTIFIED BY '${ADMIN_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_admin'@'%';
GRANT ALL PRIVILEGES ON mandatory_db.* TO 'database_admin'@'%' WITH GRANT OPTION;

CREATE USER IF NOT EXISTS 'database_readonly'@'%' IDENTIFIED BY '${READONLY_DB_PASSWORD}';
ALTER USER 'database_readonly'@'%' IDENTIFIED BY '${READONLY_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_readonly'@'%';
GRANT SELECT ON mandatory_db.* TO 'database_readonly'@'%';

CREATE USER IF NOT EXISTS 'database_restricted'@'%' IDENTIFIED BY '${RESTRICTED_DB_PASSWORD}';
ALTER USER 'database_restricted'@'%' IDENTIFIED BY '${RESTRICTED_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_restricted'@'%';

CREATE USER IF NOT EXISTS 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}';
ALTER USER 'app_backup'@'%' IDENTIFIED BY '${BACKUP_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_backup'@'%';
GRANT SELECT ON *.* TO 'app_backup'@'%';
GRANT SHOW VIEW, TRIGGER, EVENT ON mandatory_db.* TO 'app_backup'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Movie TO 'app'@'%';
GRANT SELECT (user_id, username, email, password_hash, app_role, is_active, created_at) ON mandatory_db.AppUser TO 'app'@'%';
GRANT INSERT (username, email, password_hash, is_active) ON mandatory_db.AppUser TO 'app'@'%';
GRANT UPDATE (is_active) ON mandatory_db.AppUser TO 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Rating TO 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Review TO 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Watchlist TO 'app'@'%';
GRANT SELECT, INSERT, DELETE ON mandatory_db.WatchlistMovie TO 'app'@'%';
GRANT UPDATE (movie_id) ON mandatory_db.WatchlistMovie TO 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.MovieCharacterCasting TO 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.AwardNomination TO 'app'@'%';
GRANT SELECT, INSERT ON mandatory_db.Person TO 'app'@'%';
GRANT SELECT, INSERT ON mandatory_db.Award TO 'app'@'%';
GRANT SELECT, INSERT ON mandatory_db.MoviePerson TO 'app'@'%';
GRANT SELECT ON mandatory_db.MovieCharacter TO 'app'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'app'@'%';
GRANT EXECUTE ON FUNCTION mandatory_db.GetAverageRating TO 'app'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMovieDetails TO 'app'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMoviesByGenrePage TO 'app'@'%';

GRANT SELECT ON mandatory_db.PublicAppUsers TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.PublicMovieCatalog TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.Genre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieGenre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'database_restricted'@'%';