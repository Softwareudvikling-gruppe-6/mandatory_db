-- FUNCTION: GetAverageRating
-- Returnerer gennemsnitsratingen for en bestemt film.
-- Hvis filmen ikke har ratings, returneres 0.
/*
DELIMITER //

CREATE FUNCTION GetAverageRating(p_movie_id INT)
RETURNS DECIMAL(3,1)
DETERMINISTIC
READS SQL DATA
BEGIN
    DECLARE avg_rating DECIMAL(3,1);

    SELECT AVG(score)
    INTO avg_rating
    FROM Rating
    WHERE movie_id = p_movie_id;

    RETURN IFNULL(avg_rating, 0.0);
END //

DELIMITER ;


-- PROCEDURE: GetMovieDetails
-- Henter information om en film sammen med
-- gennemsnitsrating og antal ratings.

DELIMITER //

CREATE PROCEDURE GetMovieDetails(IN p_movie_id INT)
BEGIN
    SELECT
        m.movie_id,
        m.title,
        m.original_title,
        m.description,
        m.release_date,
        m.runtime_minutes,
        m.age_rating,
        m.budget,
        m.revenue,
        GetAverageRating(m.movie_id) AS average_rating,
        COUNT(r.rating_id) AS number_of_ratings
    FROM Movie m

    LEFT JOIN Rating r
        ON m.movie_id = r.movie_id

    WHERE m.movie_id = p_movie_id

    GROUP BY
        m.movie_id,
        m.title,
        m.original_title,
        m.description,
        m.release_date,
        m.runtime_minutes,
        m.age_rating,
        m.budget,
        m.revenue;
END //

DELIMITER ;


-- PROCEDURE: GetMoviesByGenre
-- Henter alle film inden for en bestemt genre.

DELIMITER //

CREATE PROCEDURE GetMoviesByGenre(IN p_genre_name VARCHAR(50))
BEGIN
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

    ORDER BY m.release_date;
END //

DELIMITER ;
*/

/*
I kan teste dem sådan:

SELECT GetAverageRating(1);
CALL GetMovieDetails(1);
CALL GetMoviesByGenre('Drama');

GetAverageRating(...) = function
GetMovieDetails(...) = stored procedure
GetMoviesByGenre(...) = ekstra stored procedure, som viser JOIN

*/


-- =====================================================
-- FUNCTION: GetAverageRating
-- Returnerer gennemsnitsratingen for en bestemt film.
-- Hvis filmen ikke har ratings, returneres 0.
-- =====================================================

DROP FUNCTION IF EXISTS GetAverageRating;

DELIMITER //

CREATE FUNCTION GetAverageRating(p_movie_id INT)
RETURNS DECIMAL(3,1)
DETERMINISTIC
READS SQL DATA
BEGIN
    DECLARE avg_rating DECIMAL(3,1);

    SELECT AVG(score)
    INTO avg_rating
    FROM Rating
    WHERE movie_id = p_movie_id;

    RETURN COALESCE(avg_rating, 0.0);
END //

DELIMITER ;


-- =====================================================
-- PROCEDURE: GetMovieDetails
-- Henter information om en film sammen med
-- gennemsnitsrating og antal ratings.
-- =====================================================

DROP PROCEDURE IF EXISTS GetMovieDetails;

DELIMITER //

CREATE PROCEDURE GetMovieDetails(IN p_movie_id INT)
BEGIN
    SELECT
        m.movie_id,
        m.title,
        m.original_title,
        m.description,
        m.release_date,
        m.runtime_minutes,
        m.age_rating,
        m.budget,
        m.revenue,
        GetAverageRating(m.movie_id) AS average_rating,
        COUNT(r.rating_id) AS number_of_ratings
    FROM Movie m
    LEFT JOIN Rating r
        ON m.movie_id = r.movie_id
    WHERE m.movie_id = p_movie_id
    GROUP BY
        m.movie_id,
        m.title,
        m.original_title,
        m.description,
        m.release_date,
        m.runtime_minutes,
        m.age_rating,
        m.budget,
        m.revenue;
END //

DELIMITER ;


-- =====================================================
-- PROCEDURE: GetMoviesByGenre
-- Henter alle film inden for en bestemt genre.
-- =====================================================

DROP PROCEDURE IF EXISTS GetMoviesByGenre;

DELIMITER //

CREATE PROCEDURE GetMoviesByGenre(IN p_genre_name VARCHAR(50))
BEGIN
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
    ORDER BY m.release_date;
END //

DELIMITER ;
