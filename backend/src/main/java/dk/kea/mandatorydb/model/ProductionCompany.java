package dk.kea.mandatorydb.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ProductionCompany")
public class ProductionCompany {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "company_id")
    private Integer companyId;

    @Column(name = "name", nullable = false, length = 150, unique = true)
    private String name;

    @Column(name = "founded_year")
    private Integer foundedYear;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private Country country;

    protected ProductionCompany() {
    }

    public ProductionCompany(String name, Integer foundedYear, Country country) {
        this.name = name;
        this.foundedYear = foundedYear;
        this.country = country;
    }

    public Integer getCompanyId() {
        return companyId;
    }
}
