package dk.kea.mandatorydb.mongodb.model;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/** Canonical awards root; its numeric SQL identifier is BSON _id. */
@Document(collection = "awards")
public class AwardDocument {

  @Id private Integer awardId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private String organization;

  @Field(write = Field.Write.ALWAYS)
  private Integer countryId;

  @Field(write = Field.Write.ALWAYS)
  private CountryDocument country;

  @Field(write = Field.Write.ALWAYS)
  private List<AwardNominationDocument> nominations = new ArrayList<>();

  public Integer getAwardId() {
    return awardId;
  }

  public void setAwardId(Integer awardId) {
    this.awardId = awardId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getOrganization() {
    return organization;
  }

  public void setOrganization(String organization) {
    this.organization = organization;
  }

  public Integer getCountryId() {
    return countryId;
  }

  public void setCountryId(Integer countryId) {
    this.countryId = countryId;
  }

  public CountryDocument getCountry() {
    return country;
  }

  public void setCountry(CountryDocument country) {
    this.country = country;
  }

  public List<AwardNominationDocument> getNominations() {
    return nominations;
  }

  public void setNominations(List<AwardNominationDocument> nominations) {
    this.nominations = nominations;
  }
}
