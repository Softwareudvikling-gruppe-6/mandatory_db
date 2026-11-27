CREATE VIEW MovieRatings AS
SELECT
    m.movie_id,
    m.title,
    AVG(r.score) AS average_rating,
    COUNT(r.rating_id) AS number_of_ratings
FROM Movie m
LEFT JOIN Rating r
    ON m.movie_id = r.movie_id
GROUP BY
    m.movie_id,
    m.title;

    /* skriv følgende: SELECT * FROM MovieRatings;
    */
