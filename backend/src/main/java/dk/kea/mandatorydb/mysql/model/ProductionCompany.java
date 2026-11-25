package dk.kea.mandatorydb.mysql.model;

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
}
