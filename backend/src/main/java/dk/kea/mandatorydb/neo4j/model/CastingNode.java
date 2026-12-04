package dk.kea.mandatorydb.neo4j.model;

import java.util.Objects;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** A ternary casting identified by movieId:characterId:personId. */
@Node("Casting")
public class CastingNode {

  @Id
  @org.springframework.data.neo4j.core.schema.Property("castingKey")
  private String castingId;

  @Relationship(type = "IN_MOVIE", direction = Relationship.Direction.OUTGOING)
  private MovieNode movie;

  @Relationship(type = "AS_CHARACTER", direction = Relationship.Direction.OUTGOING)
  private MovieCharacterNode character;

  @Relationship(type = "HAS_CASTING", direction = Relationship.Direction.INCOMING)
  private PersonNode person;

  private Integer billingOrder;

  /** Creates an unpopulated casting for the graph mapper. */
  public CastingNode() {}

  /** Creates a casting with the complete movie:character:person source identity. */
  public CastingNode(
      MovieNode movie, MovieCharacterNode character, PersonNode person, Integer billingOrder) {
    this.movie = Objects.requireNonNull(movie);
    this.character = Objects.requireNonNull(character);
    this.person = Objects.requireNonNull(person);
    this.castingId =
        Objects.requireNonNull(movie.getMovieId())
            + ":"
            + Objects.requireNonNull(character.getCharacterId())
            + ":"
            + Objects.requireNonNull(person.getPersonId());
    this.billingOrder = billingOrder;
  }

  public String getCastingId() {
    return castingId;
  }

  public void setCastingId(String castingId) {
    this.castingId = castingId;
  }

  public MovieNode getMovie() {
    return movie;
  }

  public void setMovie(MovieNode movie) {
    this.movie = movie;
  }

  public MovieCharacterNode getCharacter() {
    return character;
  }

  public void setCharacter(MovieCharacterNode character) {
    this.character = character;
  }

  public PersonNode getPerson() {
    return person;
  }

  public void setPerson(PersonNode person) {
    this.person = person;
  }

  public Integer getBillingOrder() {
    return billingOrder;
  }

  public void setBillingOrder(Integer billingOrder) {
    this.billingOrder = billingOrder;
  }
}
