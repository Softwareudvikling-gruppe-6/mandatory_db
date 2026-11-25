package dk.kea.mandatorydb.mongodb.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Movie associations are embedded or reference independent documents by their
 * original numeric IDs. Genre names remain available for existing API queries.
 * The enclosing movie supplies movieId for every embedded association.
 */
@Document(collection = "movies")
@CompoundIndex(name = "movie_title_release_idx", def = "{'title': 1, 'releaseDate': 1}")
public class MovieDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer movieId;

    @Indexed
    private String title;

    private String originalTitle;
    private String description;
    private LocalDate releaseDate;
    private Integer runtimeMinutes;
    private String ageRating;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal budget;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal revenue;
    private Integer franchiseId;
    @Indexed
    private List<String> genres = new ArrayList<>();
    private List<EmbeddedRating> ratings = new ArrayList<>();
    private List<Integer> genreIds = new ArrayList<>();
    private List<Integer> productionCompanyIds = new ArrayList<>();
    private List<Integer> countryIds = new ArrayList<>();
    private List<EmbeddedCredit> credits = new ArrayList<>();
    private List<EmbeddedCasting> castings = new ArrayList<>();
    private List<EmbeddedLanguage> languages = new ArrayList<>();
    private List<EmbeddedMovieRelation> relatedMovies = new ArrayList<>();

    public MovieDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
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
    public BigDecimal getBudget() { return budget; }
    public void setBudget(BigDecimal budget) { this.budget = budget; }
    public BigDecimal getRevenue() { return revenue; }
    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    public Integer getFranchiseId() { return franchiseId; }
    public void setFranchiseId(Integer franchiseId) { this.franchiseId = franchiseId; }
    public List<String> getGenres() { return genres; }
    public void setGenres(List<String> genres) { this.genres = genres; }
    public List<EmbeddedRating> getRatings() { return ratings; }
    public void setRatings(List<EmbeddedRating> ratings) { this.ratings = ratings; }

    public List<Integer> getGenreIds() { return genreIds; }
    public void setGenreIds(List<Integer> genreIds) { this.genreIds = genreIds; }
    public List<Integer> getProductionCompanyIds() { return productionCompanyIds; }
    public void setProductionCompanyIds(List<Integer> productionCompanyIds) { this.productionCompanyIds = productionCompanyIds; }
    public List<Integer> getCountryIds() { return countryIds; }
    public void setCountryIds(List<Integer> countryIds) { this.countryIds = countryIds; }
    public List<EmbeddedCredit> getCredits() { return credits; }
    public void setCredits(List<EmbeddedCredit> credits) { this.credits = credits; }
    public List<EmbeddedCasting> getCastings() { return castings; }
    public void setCastings(List<EmbeddedCasting> castings) { this.castings = castings; }
    public List<EmbeddedLanguage> getLanguages() { return languages; }
    public void setLanguages(List<EmbeddedLanguage> languages) { this.languages = languages; }
    public List<EmbeddedMovieRelation> getRelatedMovies() { return relatedMovies; }
    public void setRelatedMovies(List<EmbeddedMovieRelation> relatedMovies) { this.relatedMovies = relatedMovies; }

    public record EmbeddedRating(Integer userId,
            @Field(targetType = FieldType.DECIMAL128) BigDecimal score,
            Integer ratingId, LocalDateTime createdAt) {

        /** Retains construction compatibility with compact legacy ratings. */
        public EmbeddedRating(Integer userId, BigDecimal score) {
            this(userId, score, null, null);
        }
    }

    /** Identity within a movie is (personId, roleType), allowing multiple roles. */
    public record EmbeddedCredit(Integer personId, MoviePersonRole roleType) {
    }

    /** Identity within a movie is (characterId, personId). */
    public record EmbeddedCasting(Integer characterId, Integer personId, Integer billingOrder) {
    }

    public record EmbeddedLanguage(Integer languageId, Boolean isOriginalLanguage) {
    }

    /** Directed from this movie; identity is (relatedMovieId, relationType). */
    public record EmbeddedMovieRelation(Integer relatedMovieId, MovieRelationType relationType) {
    }

    public enum MoviePersonRole {
        DIRECTOR, WRITER, PRODUCER, COMPOSER, CINEMATOGRAPHER
    }

    public enum MovieRelationType {
        SEQUEL, PREQUEL, REMAKE, SPIN_OFF
    }
}
