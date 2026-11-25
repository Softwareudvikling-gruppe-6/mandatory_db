package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "awards")
public class AwardDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer awardId;

    @Indexed(unique = true)
    private String name;

    private String organization;

    private Integer countryId;

    public AwardDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getAwardId() { return awardId; }
    public void setAwardId(Integer awardId) { this.awardId = awardId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getOrganization() { return organization; }
    public void setOrganization(String organization) { this.organization = organization; }
    public Integer getCountryId() { return countryId; }
    public void setCountryId(Integer countryId) { this.countryId = countryId; }
}
