package dk.kea.mandatorydb.mongodb.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "watchlists")
@CompoundIndex(name = "watchlist_user_name_unique", def = "{'userId': 1, 'name': 1}", unique = true)
public class WatchlistDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer watchlistId;

    private Integer userId;

    private String name;

    private String description;

    private Boolean isPublic;

    private LocalDateTime createdAt;

    private List<EmbeddedMovie> movies = new ArrayList<>();

    public WatchlistDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getWatchlistId() { return watchlistId; }
    public void setWatchlistId(Integer watchlistId) { this.watchlistId = watchlistId; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getIsPublic() { return isPublic; }
    public void setIsPublic(Boolean isPublic) { this.isPublic = isPublic; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public List<EmbeddedMovie> getMovies() { return movies; }
    public void setMovies(List<EmbeddedMovie> movies) { this.movies = movies; }

    /** The enclosing watchlist supplies watchlistId for each membership. */
    public record EmbeddedMovie(Integer movieId, LocalDateTime addedAt) {
    }
}
