package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

@Node("ProductionCompany")
public class ProductionCompanyNode {

    @Id
    private Integer companyId;

    private String name;

    private Integer foundedYear;

    @Relationship(type = "IN_COUNTRY", direction = Relationship.Direction.OUTGOING)
    private CountryNode country;

    public ProductionCompanyNode() {
    }

    public Integer getCompanyId() { return companyId; }
    public void setCompanyId(Integer companyId) { this.companyId = companyId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getFoundedYear() { return foundedYear; }
    public void setFoundedYear(Integer foundedYear) { this.foundedYear = foundedYear; }
    public CountryNode getCountry() { return country; }
    public void setCountry(CountryNode country) { this.country = country; }
}
