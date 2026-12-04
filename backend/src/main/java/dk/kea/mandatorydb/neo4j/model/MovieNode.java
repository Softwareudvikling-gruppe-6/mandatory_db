package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** Complete movie attributes and associations bound to the canonical migrator graph. */
@Node("Movie")
public class MovieNode {

  @Id private Integer movieId;

  private String title;
  private String originalTitle;
  private String description;
  private LocalDate releaseDate;
  private Integer runtimeMinutes;
  private String ageRating;

  @org.springframework.data.neo4j.core.schema.Property("budgetMinorUnits")
  private Long budgetCents;

  @org.springframework.data.neo4j.core.schema.Property("revenueMinorUnits")
  private Long revenueCents;

  @Relationship(type = "IN_GENRE", direction = Relationship.Direction.OUTGOING)
  private Set<GenreNode> genres = new LinkedHashSet<>();

  @Relationship(type = "PART_OF", direction = Relationship.Direction.OUTGOING)
  private FranchiseNode franchise;

  @Relationship(type = "DIRECTED", direction = Relationship.Direction.INCOMING)
  private Set<MoviePersonRelationship> directors = new LinkedHashSet<>();

  @Relationship(type = "WROTE", direction = Relationship.Direction.INCOMING)
  private Set<MoviePersonRelationship> writers = new LinkedHashSet<>();

  @Relationship(type = "PRODUCED", direction = Relationship.Direction.INCOMING)
  private Set<MoviePersonRelationship> producers = new LinkedHashSet<>();

  @Relationship(type = "COMPOSED_MUSIC_FOR", direction = Relationship.Direction.INCOMING)
  private Set<MoviePersonRelationship> composers = new LinkedHashSet<>();

  @Relationship(type = "SHOT", direction = Relationship.Direction.INCOMING)
  private Set<MoviePersonRelationship> cinematographers = new LinkedHashSet<>();

  @Relationship(type = "IN_MOVIE", direction = Relationship.Direction.INCOMING)
  private Set<CastingNode> castings = new LinkedHashSet<>();

  @Relationship(type = "PRODUCED", direction = Relationship.Direction.INCOMING)
  private Set<ProductionCompanyNode> productionCompanies = new LinkedHashSet<>();

  @Relationship(type = "ORIGINATES_FROM", direction = Relationship.Direction.OUTGOING)
  private Set<CountryNode> countries = new LinkedHashSet<>();

  @Relationship(type = "USES_LANGUAGE", direction = Relationship.Direction.OUTGOING)
  private Set<MovieLanguageRelationship> languages = new LinkedHashSet<>();

  @Relationship(type = "SEQUEL_TO", direction = Relationship.Direction.OUTGOING)
  private Set<MovieNode> sequelOf = new LinkedHashSet<>();

  @Relationship(type = "PREQUEL_TO", direction = Relationship.Direction.OUTGOING)
  private Set<MovieNode> prequelOf = new LinkedHashSet<>();

  @Relationship(type = "REMAKE_OF", direction = Relationship.Direction.OUTGOING)
  private Set<MovieNode> remakeOf = new LinkedHashSet<>();

  @Relationship(type = "SPIN_OFF_OF", direction = Relationship.Direction.OUTGOING)
  private Set<MovieNode> spinOffOf = new LinkedHashSet<>();

  public Integer getMovieId() {
    return movieId;
  }

  public void setMovieId(Integer movieId) {
    this.movieId = movieId;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getOriginalTitle() {
    return originalTitle;
  }

  public void setOriginalTitle(String originalTitle) {
    this.originalTitle = originalTitle;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public LocalDate getReleaseDate() {
    return releaseDate;
  }

  public void setReleaseDate(LocalDate releaseDate) {
    this.releaseDate = releaseDate;
  }

  public Integer getRuntimeMinutes() {
    return runtimeMinutes;
  }

  public void setRuntimeMinutes(Integer runtimeMinutes) {
    this.runtimeMinutes = runtimeMinutes;
  }

  public String getAgeRating() {
    return ageRating;
  }

  public void setAgeRating(String ageRating) {
    this.ageRating = ageRating;
  }

  public Long getBudgetCents() {
    return budgetCents;
  }

  public void setBudgetCents(Long budgetCents) {
    this.budgetCents = budgetCents;
  }

  public Long getRevenueCents() {
    return revenueCents;
  }

  public void setRevenueCents(Long revenueCents) {
    this.revenueCents = revenueCents;
  }

  public Set<GenreNode> getGenres() {
    return genres;
  }

  public void setGenres(Set<GenreNode> genres) {
    this.genres = genres;
  }

  public FranchiseNode getFranchise() {
    return franchise;
  }

  public void setFranchise(FranchiseNode franchise) {
    this.franchise = franchise;
  }

  /** Combines typed edges without persisting a second generic credit relationship. */
  @org.springframework.data.annotation.Transient
  public Set<MoviePersonRelationship> getCredits() {
    Set<MoviePersonRelationship> result = new LinkedHashSet<>();
    addCredits(result, directors, MoviePersonRelationship.MoviePersonRole.DIRECTOR);
    addCredits(result, writers, MoviePersonRelationship.MoviePersonRole.WRITER);
    addCredits(result, producers, MoviePersonRelationship.MoviePersonRole.PRODUCER);
    addCredits(result, composers, MoviePersonRelationship.MoviePersonRole.COMPOSER);
    addCredits(result, cinematographers, MoviePersonRelationship.MoviePersonRole.CINEMATOGRAPHER);
    return result;
  }

  private static void addCredits(
      Set<MoviePersonRelationship> result,
      Set<MoviePersonRelationship> source,
      MoviePersonRelationship.MoviePersonRole role) {
    source.forEach(
        credit -> {
          credit.setRoleType(role);
          result.add(credit);
        });
  }

  /** Groups complete source credits into the canonical typed relationships. */
  public void setCredits(Set<MoviePersonRelationship> credits) {
    directors.clear();
    writers.clear();
    producers.clear();
    composers.clear();
    cinematographers.clear();
    for (MoviePersonRelationship credit : credits) {
      switch (java.util.Objects.requireNonNull(credit.getRoleType(), "Credit role is required")) {
        case DIRECTOR -> directors.add(credit);
        case WRITER -> writers.add(credit);
        case PRODUCER -> producers.add(credit);
        case COMPOSER -> composers.add(credit);
        case CINEMATOGRAPHER -> cinematographers.add(credit);
        default -> throw new IllegalArgumentException("Unsupported crew role");
      }
    }
  }

  public Set<CastingNode> getCastings() {
    return castings;
  }

  public void setCastings(Set<CastingNode> castings) {
    this.castings = castings;
  }

  public Set<ProductionCompanyNode> getProductionCompanies() {
    return productionCompanies;
  }

  public void setProductionCompanies(Set<ProductionCompanyNode> productionCompanies) {
    this.productionCompanies = productionCompanies;
  }

  public Set<CountryNode> getCountries() {
    return countries;
  }

  public void setCountries(Set<CountryNode> countries) {
    this.countries = countries;
  }

  public Set<MovieLanguageRelationship> getLanguages() {
    return languages;
  }

  public void setLanguages(Set<MovieLanguageRelationship> languages) {
    this.languages = languages;
  }

  public Set<MovieNode> getSequelOf() {
    return sequelOf;
  }

  public void setSequelOf(Set<MovieNode> sequelOf) {
    this.sequelOf = sequelOf;
  }

  public Set<MovieNode> getPrequelOf() {
    return prequelOf;
  }

  public void setPrequelOf(Set<MovieNode> prequelOf) {
    this.prequelOf = prequelOf;
  }

  public Set<MovieNode> getRemakeOf() {
    return remakeOf;
  }

  public void setRemakeOf(Set<MovieNode> remakeOf) {
    this.remakeOf = remakeOf;
  }

  public Set<MovieNode> getSpinOffOf() {
    return spinOffOf;
  }

  public void setSpinOffOf(Set<MovieNode> spinOffOf) {
    this.spinOffOf = spinOffOf;
  }
}
