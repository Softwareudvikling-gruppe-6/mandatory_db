package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MoviePerson")
public class MoviePerson {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("personId")
    @JoinColumn(name = "person_id")
    private Person person;

    protected MoviePerson() {
    }

    public MoviePerson(Movie movie, Person person, MoviePersonRole role) {
        this.movie = movie;
        this.person = person;
        this.id = new Id(movie.getMovieId(), person.getPersonId(), role);
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "person_id")
        private Integer personId;

        @Enumerated(EnumType.STRING)
        @Column(name = "role_type", nullable = false,
                columnDefinition = "ENUM('DIRECTOR','WRITER','PRODUCER','COMPOSER','CINEMATOGRAPHER')")
        private MoviePersonRole roleType;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer personId, final MoviePersonRole roleType) {
            this.movieId = movieId;
            this.personId = personId;
            this.roleType = roleType;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(personId, id.personId)
                    && roleType == id.roleType;
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, personId, roleType);
        }
    }
}
