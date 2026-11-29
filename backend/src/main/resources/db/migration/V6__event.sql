CREATE EVENT IF NOT EXISTS cleanup_watched_movies
ON SCHEDULE EVERY 1 DAY
DO
    DELETE wm
    FROM WatchlistMovie wm
    INNER JOIN Watchlist w
        ON wm.watchlist_id = w.watchlist_id
    INNER JOIN Rating r
        ON w.user_id = r.user_id
        AND wm.movie_id = r.movie_id;
