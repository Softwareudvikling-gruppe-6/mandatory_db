package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** Complete source-identified Award graph node. */
@Node("Award")
public class AwardNode {

  @Id private Integer awardId;

  private String name;

  private String organization;

  @Relationship(type = "BASED_IN", direction = Relationship.Direction.OUTGOING)
  private CountryNode country;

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

  public CountryNode getCountry() {
    return country;
  }

  public void setCountry(CountryNode country) {
    this.country = country;
  }
}
