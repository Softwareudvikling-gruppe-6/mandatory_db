package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "movie_characters")
public class MovieCharacterDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer characterId;

    private String name;

    private String description;

    public MovieCharacterDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getCharacterId() { return characterId; }
    public void setCharacterId(Integer characterId) { this.characterId = characterId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
