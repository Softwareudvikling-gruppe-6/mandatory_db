package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

@Entity
@Table(name = "MovieCharacter")
public class MovieCharacter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "character_id")
    private Integer characterId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    protected MovieCharacter() {
    }

    public MovieCharacter(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public Integer getCharacterId() {
        return characterId;
    }
}
