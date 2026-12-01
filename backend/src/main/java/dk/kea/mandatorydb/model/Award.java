package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

@Entity
@Table(name = "Award", uniqueConstraints = @UniqueConstraint(name = "uq_award_name", columnNames = "name"))
public class Award {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_id")
    private Integer awardId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "organization", length = 150)
    private String organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private Country country;

    protected Award() {
    }

    public Award(String name, String organization) {
        this.name = name;
        this.organization = organization;
    }

    public void setCountry(Country country) {
        this.country = country;
    }

    public Integer getAwardId() { return awardId; }
    public String getName() { return name; }
}
