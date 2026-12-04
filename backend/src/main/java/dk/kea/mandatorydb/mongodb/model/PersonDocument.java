package dk.kea.mandatorydb.mongodb.model;

import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/** Canonical people root; its numeric SQL identifier is BSON _id. */
@Document(collection = "people")
public class PersonDocument {

  @Id private Integer personId;

  @Field(write = Field.Write.ALWAYS)
  private String firstName;

  @Field(write = Field.Write.ALWAYS)
  private String lastName;

  @Field(write = Field.Write.ALWAYS)
  private LocalDate birthDate;

  @Field(write = Field.Write.ALWAYS)
  private LocalDate deathDate;

  @Field(write = Field.Write.ALWAYS)
  private String biography;

  public Integer getPersonId() {
    return personId;
  }

  public void setPersonId(Integer personId) {
    this.personId = personId;
  }

  public String getFirstName() {
    return firstName;
  }

  public void setFirstName(String firstName) {
    this.firstName = firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public void setLastName(String lastName) {
    this.lastName = lastName;
  }

  public LocalDate getBirthDate() {
    return birthDate;
  }

  public void setBirthDate(LocalDate birthDate) {
    this.birthDate = birthDate;
  }

  public LocalDate getDeathDate() {
    return deathDate;
  }

  public void setDeathDate(LocalDate deathDate) {
    this.deathDate = deathDate;
  }

  public String getBiography() {
    return biography;
  }

  public void setBiography(String biography) {
    this.biography = biography;
  }
}
