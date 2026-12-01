package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

@Entity
@Table(name = "Country")
public class Country {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "country_id")
    private Integer countryId;

    @Column(name = "name", nullable = false, length = 100, unique = true)
    private String name;

    @Column(name = "country_code", nullable = false, length = 2, unique = true, columnDefinition = "CHAR(2)")
    private String countryCode;

    protected Country() {
    }

    public Country(String name, String countryCode) {
        this.name = name;
        this.countryCode = countryCode;
    }

    public Integer getCountryId() {
        return countryId;
    }
}
