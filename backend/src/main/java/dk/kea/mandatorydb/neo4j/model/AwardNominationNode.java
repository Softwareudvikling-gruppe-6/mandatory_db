package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** A nomination may refer to a movie, a person, or both. */
@Node("AwardNomination")
public class AwardNominationNode {

  @Id private Integer nominationId;

  @Relationship(type = "FOR_AWARD", direction = Relationship.Direction.OUTGOING)
  private AwardNode award;

  @Relationship(type = "NOMINATED_MOVIE", direction = Relationship.Direction.OUTGOING)
  private MovieNode movie;

  @Relationship(type = "NOMINATED_PERSON", direction = Relationship.Direction.OUTGOING)
  private PersonNode person;

  private String category;

  private Integer awardYear;

  @org.springframework.data.neo4j.core.schema.Property("isWinner")
  private Boolean winner;

  public Integer getNominationId() {
    return nominationId;
  }

  public void setNominationId(Integer nominationId) {
    this.nominationId = nominationId;
  }

  public AwardNode getAward() {
    return award;
  }

  public void setAward(AwardNode award) {
    this.award = award;
  }

  public MovieNode getMovie() {
    return movie;
  }

  public void setMovie(MovieNode movie) {
    this.movie = movie;
  }

  public PersonNode getPerson() {
    return person;
  }

  public void setPerson(PersonNode person) {
    this.person = person;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public Integer getAwardYear() {
    return awardYear;
  }

  public void setAwardYear(Integer awardYear) {
    this.awardYear = awardYear;
  }

  public Boolean getWinner() {
    return winner;
  }

  public void setWinner(Boolean winner) {
    this.winner = winner;
  }
}
