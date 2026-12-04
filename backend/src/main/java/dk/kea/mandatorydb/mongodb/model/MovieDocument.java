package dk.kea.mandatorydb.mongodb.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Canonical movies root; its numeric SQL identifier is BSON _id. */
@Document(collection = "movies")
public class MovieDocument {

  @Id private Integer movieId;

  @Field(write = Field.Write.ALWAYS)
  private String title;

  @Field(write = Field.Write.ALWAYS)
  private String originalTitle;

  @Field(write = Field.Write.ALWAYS)
  private String description;

  @Field(write = Field.Write.ALWAYS)
  private LocalDate releaseDate;

  @Field(write = Field.Write.ALWAYS)
  private Integer runtimeMinutes;

  @Field(write = Field.Write.ALWAYS)
  private String ageRating;

  @Field(write = Field.Write.ALWAYS, targetType = FieldType.DECIMAL128)
  private BigDecimal budget;

  @Field(write = Field.Write.ALWAYS, targetType = FieldType.DECIMAL128)
  private BigDecimal revenue;

  @Field(write = Field.Write.ALWAYS)
  private FranchiseDocument franchise;

  @Field(write = Field.Write.ALWAYS)
  private List<GenreDocument> genres = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<CountryDocument> countries = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<EmbeddedLanguage> languages = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<ProductionCompanyDocument> productionCompanies = new ArrayList<>();

  @Field(value = "cast", write = Field.Write.ALWAYS)
  private List<EmbeddedCasting> castings = new ArrayList<>();

  @Field(value = "crew", write = Field.Write.ALWAYS)
  private List<EmbeddedCredit> credits = new ArrayList<>();

  @Field(value = "relations", write = Field.Write.ALWAYS)
  private List<EmbeddedMovieRelation> relatedMovies = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<AwardNominationDocument> awards = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<EmbeddedRating> ratings = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<ReviewDocument> reviews = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private RatingSummary ratingSummary;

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

  public BigDecimal getBudget() {
    return budget;
  }

  public void setBudget(BigDecimal budget) {
    this.budget = budget;
  }

  public BigDecimal getRevenue() {
    return revenue;
  }

  public void setRevenue(BigDecimal revenue) {
    this.revenue = revenue;
  }

  public FranchiseDocument getFranchise() {
    return franchise;
  }

  public void setFranchise(FranchiseDocument franchise) {
    this.franchise = franchise;
  }

  public List<GenreDocument> getGenres() {
    return genres;
  }

  public void setGenres(List<GenreDocument> genres) {
    this.genres = genres;
  }

  public List<CountryDocument> getCountries() {
    return countries;
  }

  public void setCountries(List<CountryDocument> countries) {
    this.countries = countries;
  }

  public List<EmbeddedLanguage> getLanguages() {
    return languages;
  }

  public void setLanguages(List<EmbeddedLanguage> languages) {
    this.languages = languages;
  }

  public List<ProductionCompanyDocument> getProductionCompanies() {
    return productionCompanies;
  }

  public void setProductionCompanies(List<ProductionCompanyDocument> productionCompanies) {
    this.productionCompanies = productionCompanies;
  }

  public List<EmbeddedCasting> getCastings() {
    return castings;
  }

  public void setCastings(List<EmbeddedCasting> castings) {
    this.castings = castings;
  }

  public List<EmbeddedCredit> getCredits() {
    return credits;
  }

  public void setCredits(List<EmbeddedCredit> credits) {
    this.credits = credits;
  }

  public List<EmbeddedMovieRelation> getRelatedMovies() {
    return relatedMovies;
  }

  public void setRelatedMovies(List<EmbeddedMovieRelation> relatedMovies) {
    this.relatedMovies = relatedMovies;
  }

  public List<AwardNominationDocument> getAwards() {
    return awards;
  }

  public void setAwards(List<AwardNominationDocument> awards) {
    this.awards = awards;
  }

  public List<EmbeddedRating> getRatings() {
    return ratings;
  }

  public void setRatings(List<EmbeddedRating> ratings) {
    this.ratings = ratings;
  }

  public List<ReviewDocument> getReviews() {
    return reviews;
  }

  public void setReviews(List<ReviewDocument> reviews) {
    this.reviews = reviews;
  }

  public RatingSummary getRatingSummary() {
    return ratingSummary;
  }

  public void setRatingSummary(RatingSummary ratingSummary) {
    this.ratingSummary = ratingSummary;
  }

  /** Movie-owned feedback: the enclosing movie supplies movieId. */
  public record EmbeddedRating(
      Integer userId,
      @Field(targetType = FieldType.DECIMAL128) BigDecimal score,
      Integer ratingId,
      LocalDateTime createdAt) {}

  /** Every SQL person identity survives the embedded name projection. */
  public record PersonReference(
      Integer personId, String firstName, @Field(write = Field.Write.ALWAYS) String lastName) {}

  /** Identity within a movie is (personId, roleType). */
  public record EmbeddedCredit(PersonReference person, MoviePersonRole roleType) {}

  /** Identity within a movie is (characterId, personId); billing order is optional. */
  public record EmbeddedCasting(
      PersonReference actor,
      MovieCharacterDocument character,
      @Field(write = Field.Write.ALWAYS) Integer billingOrder) {}

  /** A full language snapshot, including the association property. */
  public record EmbeddedLanguage(
      Integer languageId, String name, String languageCode, Boolean isOriginalLanguage) {}

  /** The enclosing movie is the directed source, not a symmetric relation. */
  public record EmbeddedMovieRelation(Integer relatedMovieId, MovieRelationType relationType) {}

  /** Cached aggregate emitted alongside the complete individual ratings. */
  public record RatingSummary(
      Integer count, @Field(targetType = FieldType.DECIMAL128) BigDecimal sum) {}

  /** SQL crew role discriminator. */
  public enum MoviePersonRole {
    DIRECTOR,
    WRITER,
    PRODUCER,
    COMPOSER,
    CINEMATOGRAPHER
  }

  /** SQL directed movie relation discriminator. */
  public enum MovieRelationType {
    SEQUEL,
    PREQUEL,
    REMAKE,
    SPIN_OFF
  }
}
