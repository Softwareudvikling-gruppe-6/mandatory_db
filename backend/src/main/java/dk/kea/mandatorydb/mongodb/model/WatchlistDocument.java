package dk.kea.mandatorydb.mongodb.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class WatchlistDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer watchlistId;

  @Field(write = Field.Write.ALWAYS)
  private Integer userId;

  @Field(write = Field.Write.ALWAYS)
  private String name;

  @Field(write = Field.Write.ALWAYS)
  private String description;

  @Field(write = Field.Write.ALWAYS)
  private Boolean isPublic;

  @Field(write = Field.Write.ALWAYS)
  private LocalDateTime createdAt;

  @Field(write = Field.Write.ALWAYS)
  private List<EmbeddedMovie> movies = new ArrayList<>();

  public Integer getWatchlistId() {
    return watchlistId;
  }

  public void setWatchlistId(Integer watchlistId) {
    this.watchlistId = watchlistId;
  }

  public Integer getUserId() {
    return userId;
  }

  public void setUserId(Integer userId) {
    this.userId = userId;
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

  public List<EmbeddedMovie> getMovies() {
    return movies;
  }

  public void setMovies(List<EmbeddedMovie> movies) {
    this.movies = movies;
  }

  /** The enclosing watchlist supplies watchlistId for this membership. */
  public record EmbeddedMovie(Integer movieId, LocalDateTime addedAt) {}
}
