package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "WatchlistMovie")
public class WatchlistMovie {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("watchlistId")
    @JoinColumn(name = "watchlist_id")
    private Watchlist watchlist;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @Column(name = "added_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime addedAt;

    protected WatchlistMovie() {
    }

    public WatchlistMovie(Watchlist watchlist, Movie movie) {
        this.watchlist = watchlist;
        this.movie = movie;
        this.id = new Id(watchlist.getWatchlistId(), movie.getMovieId());
    }

    public Id getId() { return id; }
    public Watchlist getWatchlist() { return watchlist; }
    public Movie getMovie() { return movie; }
    public LocalDateTime getAddedAt() { return addedAt; }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "watchlist_id")
        private Integer watchlistId;

        @Column(name = "movie_id")
        private Integer movieId;

        protected Id() {
        }

        public Id(final Integer watchlistId, final Integer movieId) {
            this.watchlistId = watchlistId;
            this.movieId = movieId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(watchlistId, id.watchlistId)
                    && Objects.equals(movieId, id.movieId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(watchlistId, movieId);
        }
    }
}
