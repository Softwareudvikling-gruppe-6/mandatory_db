package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class GenreDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer genreId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private String description;

  public Integer getGenreId() {
    return genreId;
  }

  public void setGenreId(Integer genreId) {
    this.genreId = genreId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }
}
