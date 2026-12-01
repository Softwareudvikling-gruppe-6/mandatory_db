package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

@Entity
@Table(name = "Language")
public class Language {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "language_id")
    private Integer languageId;

    @Column(name = "name", nullable = false, length = 100, unique = true)
    private String name;

    @Column(name = "language_code", nullable = false, length = 10, unique = true)
    private String languageCode;

    protected Language() {
    }

    public Language(String name, String languageCode) {
        this.name = name;
        this.languageCode = languageCode;
    }

    public Integer getLanguageId() {
        return languageId;
    }
}
