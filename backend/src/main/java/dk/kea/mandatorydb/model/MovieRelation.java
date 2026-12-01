package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieRelation")
public class MovieRelation {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("relatedMovieId")
    @JoinColumn(name = "related_movie_id")
    private Movie relatedMovie;

    protected MovieRelation() {
    }

    public MovieRelation(Movie movie, Movie relatedMovie, MovieRelationType relationType) {
        this.movie = movie;
        this.relatedMovie = relatedMovie;
        this.id = new Id(movie.getMovieId(), relatedMovie.getMovieId(), relationType);
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "related_movie_id")
        private Integer relatedMovieId;

        @Enumerated(EnumType.STRING)
        @Column(name = "relation_type", nullable = false,
                columnDefinition = "ENUM('SEQUEL','PREQUEL','REMAKE','SPIN_OFF')")
        private MovieRelationType relationType;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer relatedMovieId, final MovieRelationType relationType) {
            this.movieId = movieId;
            this.relatedMovieId = relatedMovieId;
            this.relationType = relationType;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(relatedMovieId, id.relatedMovieId)
                    && relationType == id.relationType;
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, relatedMovieId, relationType);
        }
    }
}
