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


    public MovieNode() {
    }

    public Integer getMovieId() { return movieId; }
    public void setMovieId(Integer movieId) { this.movieId = movieId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOriginalTitle() { return originalTitle; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }
    public Integer getRuntimeMinutes() { return runtimeMinutes; }
    public void setRuntimeMinutes(Integer runtimeMinutes) { this.runtimeMinutes = runtimeMinutes; }
    public String getAgeRating() { return ageRating; }
    public Long getBudgetCents() { return budgetCents; }
    public Long getRevenueCents() { return revenueCents; }
    public Set<GenreNode> getGenres() { return genres; }
    public void setGenres(Set<GenreNode> genres) { this.genres = genres; }
    public FranchiseNode getFranchise() { return franchise; }
    public void setFranchise(FranchiseNode franchise) { this.franchise = franchise; }
}
