package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class FranchiseDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer franchiseId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private String description;

  public Integer getFranchiseId() {
    return franchiseId;
  }

  public void setFranchiseId(Integer franchiseId) {
    this.franchiseId = franchiseId;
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
