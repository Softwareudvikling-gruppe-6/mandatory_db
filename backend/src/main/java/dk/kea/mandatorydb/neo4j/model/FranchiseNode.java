package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("Franchise")
public class FranchiseNode {

    @Id
    private Integer franchiseId;

    private String name;
    private String description;

    public FranchiseNode() {
    }

    public Integer getFranchiseId() { return franchiseId; }
    public void setFranchiseId(Integer franchiseId) { this.franchiseId = franchiseId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
