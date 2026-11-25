package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

@Node("Movie")
public class MovieNode {

    @Id
    private Integer movieId;

    private String title;
    private String originalTitle;
    private String description;
    private LocalDate releaseDate;
    private Integer runtimeMinutes;
    private String ageRating;
    private Long budgetCents;
    private Long revenueCents;

    @Relationship(type = "HAS_GENRE", direction = Relationship.Direction.OUTGOING)
    private Set<GenreNode> genres = new LinkedHashSet<>();

    @Relationship(type = "IN_FRANCHISE", direction = Relationship.Direction.OUTGOING)
    private FranchiseNode franchise;

    @Relationship(type = "HAS_CREDIT", direction = Relationship.Direction.OUTGOING)
    private Set<MoviePersonRelationship> credits = new LinkedHashSet<>();

    @Relationship(type = "CAST_IN", direction = Relationship.Direction.INCOMING)
    private Set<CastingNode> castings = new LinkedHashSet<>();

    @Relationship(type = "PRODUCED_BY", direction = Relationship.Direction.OUTGOING)
    private Set<ProductionCompanyNode> productionCompanies = new LinkedHashSet<>();

    @Relationship(type = "HAS_COUNTRY", direction = Relationship.Direction.OUTGOING)
    private Set<CountryNode> countries = new LinkedHashSet<>();

    @Relationship(type = "HAS_LANGUAGE", direction = Relationship.Direction.OUTGOING)
    private Set<MovieLanguageRelationship> languages = new LinkedHashSet<>();

    @Relationship(type = "SEQUEL_OF", direction = Relationship.Direction.OUTGOING)
    private Set<MovieNode> sequelOf = new LinkedHashSet<>();

    @Relationship(type = "PREQUEL_OF", direction = Relationship.Direction.OUTGOING)
    private Set<MovieNode> prequelOf = new LinkedHashSet<>();

    @Relationship(type = "REMAKE_OF", direction = Relationship.Direction.OUTGOING)
    private Set<MovieNode> remakeOf = new LinkedHashSet<>();

    @Relationship(type = "SPIN_OFF_OF", direction = Relationship.Direction.OUTGOING)
    private Set<MovieNode> spinOffOf = new LinkedHashSet<>();

    public MovieNode() {
    }

    public Integer getMovieId() { return movieId; }
    public void setMovieId(Integer movieId) { this.movieId = movieId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOriginalTitle() { return originalTitle; }
    public void setOriginalTitle(String originalTitle) { this.originalTitle = originalTitle; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }
    public Integer getRuntimeMinutes() { return runtimeMinutes; }
    public void setRuntimeMinutes(Integer runtimeMinutes) { this.runtimeMinutes = runtimeMinutes; }
    public String getAgeRating() { return ageRating; }
    public void setAgeRating(String ageRating) { this.ageRating = ageRating; }
    public Long getBudgetCents() { return budgetCents; }
    public void setBudgetCents(Long budgetCents) { this.budgetCents = budgetCents; }
    public Long getRevenueCents() { return revenueCents; }
    public void setRevenueCents(Long revenueCents) { this.revenueCents = revenueCents; }
    public Set<GenreNode> getGenres() { return genres; }
    public void setGenres(Set<GenreNode> genres) { this.genres = genres; }
    public FranchiseNode getFranchise() { return franchise; }
    public void setFranchise(FranchiseNode franchise) { this.franchise = franchise; }
    public Set<MoviePersonRelationship> getCredits() { return credits; }
    public void setCredits(Set<MoviePersonRelationship> credits) { this.credits = credits; }
    public Set<CastingNode> getCastings() { return castings; }
    public void setCastings(Set<CastingNode> castings) { this.castings = castings; }
    public Set<ProductionCompanyNode> getProductionCompanies() { return productionCompanies; }
    public void setProductionCompanies(Set<ProductionCompanyNode> productionCompanies) { this.productionCompanies = productionCompanies; }
    public Set<CountryNode> getCountries() { return countries; }
    public void setCountries(Set<CountryNode> countries) { this.countries = countries; }
    public Set<MovieLanguageRelationship> getLanguages() { return languages; }
    public void setLanguages(Set<MovieLanguageRelationship> languages) { this.languages = languages; }
    public Set<MovieNode> getSequelOf() { return sequelOf; }
    public void setSequelOf(Set<MovieNode> sequelOf) { this.sequelOf = sequelOf; }
    public Set<MovieNode> getPrequelOf() { return prequelOf; }
    public void setPrequelOf(Set<MovieNode> prequelOf) { this.prequelOf = prequelOf; }
    public Set<MovieNode> getRemakeOf() { return remakeOf; }
    public void setRemakeOf(Set<MovieNode> remakeOf) { this.remakeOf = remakeOf; }
    public Set<MovieNode> getSpinOffOf() { return spinOffOf; }
    public void setSpinOffOf(Set<MovieNode> spinOffOf) { this.spinOffOf = spinOffOf; }
}
