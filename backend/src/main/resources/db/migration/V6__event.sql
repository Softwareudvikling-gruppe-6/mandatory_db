CREATE EVENT IF NOT EXISTS cleanup_watched_movies
ON SCHEDULE EVERY 1 DAY
DO
    DELETE wm
    FROM WatchlistMovie wm
    JOIN Watchlist w 
        ON wm.watchlist_id = w.watchlist_id
    JOIN Rating r
        ON r.user_id = w.user_id
       AND r.movie_id = wm.movie_id;