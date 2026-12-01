package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieLanguage")
public class MovieLanguage {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("languageId")
    @JoinColumn(name = "language_id")
    private Language language;

    @Column(name = "is_original_language", nullable = false)
    private Boolean originalLanguage;

    protected MovieLanguage() {
    }

    public MovieLanguage(Movie movie, Language language, boolean originalLanguage) {
        this.movie = movie;
        this.language = language;
        this.originalLanguage = originalLanguage;
        this.id = new Id(movie.getMovieId(), language.getLanguageId());
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "language_id")
        private Integer languageId;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer languageId) {
            this.movieId = movieId;
            this.languageId = languageId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(languageId, id.languageId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, languageId);
        }
    }
}
