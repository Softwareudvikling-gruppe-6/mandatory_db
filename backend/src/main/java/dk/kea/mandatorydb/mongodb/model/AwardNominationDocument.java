package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class AwardNominationDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer nominationId;

  @Field(write = Field.Write.ALWAYS)
  private Integer awardId;

  @Field(write = Field.Write.ALWAYS)
  private Integer movieId;

  @Field(write = Field.Write.ALWAYS)
  private Integer personId;

  @Field(write = Field.Write.ALWAYS)
  private String category;

  @Field(write = Field.Write.ALWAYS)
  private Integer awardYear;

  @Field(value = "isWinner", write = Field.Write.ALWAYS)
  private Boolean winner;

  private String awardName;

  public Integer getNominationId() {
    return nominationId;
  }

  public void setNominationId(Integer nominationId) {
    this.nominationId = nominationId;
  }

  public Integer getAwardId() {
    return awardId;
  }

  public void setAwardId(Integer awardId) {
    this.awardId = awardId;
  }

  public Integer getMovieId() {
    return movieId;
  }

  public void setMovieId(Integer movieId) {
    this.movieId = movieId;
  }

  public Integer getPersonId() {
    return personId;
  }

  public void setPersonId(Integer personId) {
    this.personId = personId;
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

  public String getAwardName() {
    return awardName;
  }

  public void setAwardName(String awardName) {
    this.awardName = awardName;
  }
}
