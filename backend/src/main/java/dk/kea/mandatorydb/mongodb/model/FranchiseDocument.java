package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "franchises")
public class FranchiseDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer franchiseId;

    @Indexed(unique = true)
    private String name;

    private String description;

    public FranchiseDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getFranchiseId() { return franchiseId; }
    public void setFranchiseId(Integer franchiseId) { this.franchiseId = franchiseId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
