package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "Movie")
public class Movie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "movie_id")
    private Integer movieId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "original_title", length = 200)
    private String originalTitle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Column(name = "runtime_minutes")
    private Integer runtimeMinutes;

    @Column(name = "age_rating", length = 10)
    private String ageRating;

    @Column(name = "budget", precision = 15, scale = 2)
    private BigDecimal budget;

    @Column(name = "revenue", precision = 15, scale = 2)
    private BigDecimal revenue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "franchise_id")
    private Franchise franchise;

    protected Movie() {
    }

    public Movie(final String title, final String description, final LocalDate releaseDate, final Integer runtimeMinutes) {
        this.title = title;
        this.description = description;
        this.releaseDate = releaseDate;
        this.runtimeMinutes = runtimeMinutes;
    }

    public Integer getMovieId() {
        return movieId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(final String title) {
        this.title = title;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(final String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        this.description = description;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(final LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Integer getRuntimeMinutes() {
        return runtimeMinutes;
    }

    public void setRuntimeMinutes(final Integer runtimeMinutes) {
        this.runtimeMinutes = runtimeMinutes;
    }

    public String getAgeRating() {
        return ageRating;
    }

    public void setAgeRating(final String ageRating) {
        this.ageRating = ageRating;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public void setBudget(final BigDecimal budget) {
        this.budget = budget;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public void setRevenue(final BigDecimal revenue) {
        this.revenue = revenue;
    }

    public Franchise getFranchise() {
        return franchise;
    }

    public void setFranchise(final Franchise franchise) {
        this.franchise = franchise;
    }
}