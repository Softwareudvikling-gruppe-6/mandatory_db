package dk.kea.mandatorydb.mongodb.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * MongoDB movie shape: genres and compact ratings are embedded because the
 * current API reads them with a movie and genre filtering is a common query.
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

    public record EmbeddedRating(Integer userId,
            @Field(targetType = FieldType.DECIMAL128) BigDecimal score) {
    }
}
