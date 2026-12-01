package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieCountry")
public class MovieCountry {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("countryId")
    @JoinColumn(name = "country_id")
    private Country country;

    protected MovieCountry() {
    }

    public MovieCountry(Movie movie, Country country) {
        this.movie = movie;
        this.country = country;
        this.id = new Id(movie.getMovieId(), country.getCountryId());
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "country_id")
        private Integer countryId;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer countryId) {
            this.movieId = movieId;
            this.countryId = countryId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(countryId, id.countryId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, countryId);
        }
    }
}
