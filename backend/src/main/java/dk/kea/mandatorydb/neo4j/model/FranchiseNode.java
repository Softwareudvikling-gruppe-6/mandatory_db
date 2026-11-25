package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("Franchise")
public class FranchiseNode {

    @Id
    private Integer franchiseId;

    private String name;
    private String description;

    protected FranchiseNode() {
    }

    public Integer getFranchiseId() { return franchiseId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
}
