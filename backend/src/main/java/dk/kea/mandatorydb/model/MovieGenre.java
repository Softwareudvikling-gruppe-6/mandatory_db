package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieGenre")
public class MovieGenre {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("genreId")
    @JoinColumn(name = "genre_id")
    private Genre genre;

    protected MovieGenre() {
    }

    public MovieGenre(Movie movie, Genre genre) {
        this.movie = movie;
        this.genre = genre;
        this.id = new Id(movie.getMovieId(), genre.getGenreId());
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "genre_id")
        private Integer genreId;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer genreId) {
            this.movieId = movieId;
            this.genreId = genreId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(genreId, id.genreId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, genreId);
        }
    }
}
