package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** Complete source-identified Watchlist graph node. */
@Node("Watchlist")
public class WatchlistNode {

  @Id private Integer watchlistId;

  @Relationship(type = "OWNS", direction = Relationship.Direction.INCOMING)
  private UserNode user;

  private String name;

  private String description;

  private Boolean isPublic;

  private LocalDateTime createdAt;

  @Relationship(type = "CONTAINS", direction = Relationship.Direction.OUTGOING)
  private Set<WatchlistMovieRelationship> movies = new LinkedHashSet<>();

  public Integer getWatchlistId() {
    return watchlistId;
  }

  public void setWatchlistId(Integer watchlistId) {
    this.watchlistId = watchlistId;
  }

  public UserNode getUser() {
    return user;
  }

  public void setUser(UserNode user) {
    this.user = user;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public Boolean getIsPublic() {
    return isPublic;
  }

  public void setIsPublic(Boolean isPublic) {
    this.isPublic = isPublic;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public Set<WatchlistMovieRelationship> getMovies() {
    return movies;
  }

  public void setMovies(Set<WatchlistMovieRelationship> movies) {
    this.movies = movies;
  }
}
