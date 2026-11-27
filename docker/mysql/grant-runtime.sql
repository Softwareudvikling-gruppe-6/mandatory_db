-- Apply after Flyway, when all referenced objects exist.
-- The application never receives schema-wide privileges or direct access to the audit table.
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Movie TO 'app'@'%';
GRANT SELECT (user_id, username, email, password_hash, app_role, is_active) ON mandatory_db.AppUser TO 'app'@'%';
GRANT INSERT (username, email, password_hash, app_role, is_active) ON mandatory_db.AppUser TO 'app'@'%';
GRANT UPDATE (is_active) ON mandatory_db.AppUser TO 'app'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'app'@'%';
GRANT EXECUTE ON FUNCTION mandatory_db.GetAverageRating TO 'app'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMovieDetails TO 'app'@'%';
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMoviesByGenrePage TO 'app'@'%';

REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.PublicAppUsers TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.PublicMovieCatalog TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.Genre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieGenre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'database_restricted'@'%';
