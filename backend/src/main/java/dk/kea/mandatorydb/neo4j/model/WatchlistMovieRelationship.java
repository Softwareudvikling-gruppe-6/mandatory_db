package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/** Source attributes carried by a graph relationship. */
@RelationshipProperties
public class WatchlistMovieRelationship {

  @Id @GeneratedValue private Long id;

  private LocalDateTime addedAt;

  @TargetNode private MovieNode movie;

  public Long getId() {
    return id;
  }

  public LocalDateTime getAddedAt() {
    return addedAt;
  }

  public void setAddedAt(LocalDateTime addedAt) {
    this.addedAt = addedAt;
  }

  public MovieNode getMovie() {
    return movie;
  }

  public void setMovie(MovieNode movie) {
    this.movie = movie;
  }
}
