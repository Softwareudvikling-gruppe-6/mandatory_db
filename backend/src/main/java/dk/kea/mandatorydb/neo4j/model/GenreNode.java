package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("Genre")
public class GenreNode {

    @Id
    private Integer genreId;

    private String name;

    protected GenreNode() {
    }

    public Integer getGenreId() { return genreId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
