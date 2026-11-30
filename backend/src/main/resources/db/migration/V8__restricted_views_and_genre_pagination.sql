-- Public projections exclude account credentials and movie financial information.
CREATE SQL SECURITY DEFINER VIEW PublicAppUsers AS
SELECT
    user_id,
    username,
    created_at,
    is_active
FROM AppUser;

CREATE SQL SECURITY DEFINER VIEW PublicMovieCatalog AS
SELECT
    movie_id,
    title,
    original_title,
    description,
    release_date,
    runtime_minutes,
    age_rating,
    franchise_id
FROM Movie;

-- Retain GetMoviesByGenre for compatibility; the API uses this bounded procedure instead.
CREATE PROCEDURE GetMoviesByGenrePage(IN p_genre_name VARCHAR(50), IN p_size INT, IN p_offset BIGINT)
    SELECT
        m.movie_id,
        m.title,
        m.release_date,
        g.name AS genre
    FROM Movie m
    INNER JOIN MovieGenre mg
        ON m.movie_id = mg.movie_id
    INNER JOIN Genre g
        ON mg.genre_id = g.genre_id
    WHERE g.name = p_genre_name
    ORDER BY m.release_date, m.movie_id
    LIMIT p_size OFFSET p_offset;
