CREATE USER IF NOT EXISTS 'backend_runtime'@'%' IDENTIFIED BY 'local_runtime_only_2026'; -- Account used by the running Spring Boot backend.
CREATE USER IF NOT EXISTS 'database_admin'@'%' IDENTIFIED BY 'local_admin_only_2026'; -- Administrator for the mandatory_db database.
CREATE USER IF NOT EXISTS 'database_readonly'@'%' IDENTIFIED BY 'local_read_only_2026'; -- Account that can read all database tables.
CREATE USER IF NOT EXISTS 'database_restricted'@'%' IDENTIFIED BY 'local_restricted_only_2026'; -- Account that can only read approved public information.

REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'backend_runtime'@'%';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_admin'@'%';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_readonly'@'%';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'database_restricted'@'%';

CREATE OR REPLACE SQL SECURITY DEFINER VIEW mandatory_db.PublicAppUsers AS
SELECT user_id, username, created_at, is_active FROM mandatory_db.AppUser;

CREATE OR REPLACE SQL SECURITY DEFINER VIEW mandatory_db.PublicMovieCatalog AS
SELECT movie_id, title, original_title, description, release_date, runtime_minutes, age_rating FROM mandatory_db.Movie;

GRANT SELECT, INSERT, UPDATE, DELETE ON mandatory_db.Movie TO 'backend_runtime'@'%'; -- Movie CRUD is implemented by the current backend.
GRANT SELECT ON mandatory_db.MovieRatings TO 'backend_runtime'@'%'; -- Required by GET /movies/ratings.
GRANT EXECUTE ON FUNCTION mandatory_db.GetAverageRating TO 'backend_runtime'@'%'; -- Required by GET /movies/{id}/average-rating.
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMovieDetails TO 'backend_runtime'@'%'; -- Required by GET /movies/{id}/details.
GRANT EXECUTE ON PROCEDURE mandatory_db.GetMoviesByGenre TO 'backend_runtime'@'%'; -- Required by GET /movies/genre/{genre}.

GRANT ALL PRIVILEGES ON mandatory_db.* TO 'database_admin'@'%' WITH GRANT OPTION; -- Full administration of this database, including delegating database privileges.

GRANT SELECT ON mandatory_db.* TO 'database_readonly'@'%'; -- Read every table and view without write permissions.

GRANT SELECT ON mandatory_db.PublicAppUsers TO 'database_restricted'@'%'; -- Public user fields without email or password_hash.
GRANT SELECT ON mandatory_db.PublicMovieCatalog TO 'database_restricted'@'%'; -- Public movie fields without budget or revenue.
GRANT SELECT ON mandatory_db.Genre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieGenre TO 'database_restricted'@'%';
GRANT SELECT ON mandatory_db.MovieRatings TO 'database_restricted'@'%';