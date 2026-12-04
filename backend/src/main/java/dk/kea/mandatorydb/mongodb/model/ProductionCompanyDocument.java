package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class ProductionCompanyDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer companyId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private Integer foundedYear;

  @Field(write = Field.Write.ALWAYS)
  private Integer countryId;

  @Field(write = Field.Write.ALWAYS)
  private CountryDocument country;

  public Integer getCompanyId() {
    return companyId;
  }

  public void setCompanyId(Integer companyId) {
    this.companyId = companyId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Integer getFoundedYear() {
    return foundedYear;
  }

  public void setFoundedYear(Integer foundedYear) {
    this.foundedYear = foundedYear;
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
}
