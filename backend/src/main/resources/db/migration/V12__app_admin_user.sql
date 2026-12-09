-- Admin writes use app_admin. app keeps DELETE on the nomination and casting tables.

CREATE USER IF NOT EXISTS 'app_admin'@'%' IDENTIFIED BY '${APP_ADMIN_DB_PASSWORD}';
ALTER USER 'app_admin'@'%' IDENTIFIED BY '${APP_ADMIN_DB_PASSWORD}'; -- noqa: PRS
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app_admin'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Movie TO 'app_admin'@'%';
GRANT SELECT (user_id, username, email, password_hash, app_role, is_active, created_at) ON mandatory_db.AppUser TO 'app_admin'@'%';
GRANT INSERT (username, email, password_hash, is_active) ON mandatory_db.AppUser TO 'app_admin'@'%';
GRANT UPDATE (is_active) ON mandatory_db.AppUser TO 'app_admin'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Rating TO 'app_admin'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Review TO 'app_admin'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Watchlist TO 'app_admin'@'%';
GRANT SELECT, INSERT, DELETE ON mandatory_db.WatchlistMovie TO 'app_admin'@'%';
GRANT UPDATE (movie_id) ON mandatory_db.WatchlistMovie TO 'app_admin'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.MovieCharacterCasting TO 'app_admin'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.AwardNomination TO 'app_admin'@'%';
GRANT SELECT, INSERT ON mandatory_db.Person TO 'app_admin'@'%';
GRANT SELECT, INSERT ON mandatory_db.Award TO 'app_admin'@'%';
GRANT SELECT, INSERT ON mandatory_db.MoviePerson TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.MovieCharacter TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'app_admin'@'%';
GRANT EXECUTE ON FUNCTION mandatory_db.GetAverageRating TO 'app_admin'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMovieDetails TO 'app_admin'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMoviesByGenrePage TO 'app_admin'@'%';

REVOKE INSERT, UPDATE ON mandatory_db.MovieCharacterCasting FROM 'app'@'%';
REVOKE INSERT, UPDATE ON mandatory_db.AwardNomination FROM 'app'@'%';
REVOKE UPDATE (is_active) ON mandatory_db.AppUser FROM 'app'@'%';
