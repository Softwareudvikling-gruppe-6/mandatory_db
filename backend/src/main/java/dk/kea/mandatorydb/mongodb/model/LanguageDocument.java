package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class LanguageDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer languageId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private String languageCode;

  public Integer getLanguageId() {
    return languageId;
  }

  public void setLanguageId(Integer languageId) {
    this.languageId = languageId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getLanguageCode() {
    return languageCode;
  }

  public void setLanguageCode(String languageCode) {
    this.languageCode = languageCode;
  }
}
