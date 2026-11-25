package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieCharacterCasting")
public class MovieCharacterCasting {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("characterId")
    @JoinColumn(name = "character_id")
    private MovieCharacter character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("personId")
    @JoinColumn(name = "person_id")
    private Person person;

    @Column(name = "billing_order")
    private Integer billingOrder;

    protected MovieCharacterCasting() {
    }

    public MovieCharacterCasting(Movie movie, MovieCharacter character, Person person, Integer billingOrder) {
        this.id = new Id(movie.getMovieId(), character.getCharacterId(), person.getPersonId());
        this.movie = movie;
        this.character = character;
        this.person = person;
        this.billingOrder = billingOrder;
    }

    public Id getId() { return id; }
    public Movie getMovie() { return movie; }
    public MovieCharacter getCharacter() { return character; }
    public Person getPerson() { return person; }
    public Integer getBillingOrder() { return billingOrder; }

    public void setBillingOrder(Integer billingOrder) { this.billingOrder = billingOrder; }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "character_id")
        private Integer characterId;

        @Column(name = "person_id")
        private Integer personId;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer characterId, final Integer personId) {
            this.movieId = movieId;
            this.characterId = characterId;
            this.personId = personId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(characterId, id.characterId)
                    && Objects.equals(personId, id.personId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, characterId, personId);
        }
    }
}
