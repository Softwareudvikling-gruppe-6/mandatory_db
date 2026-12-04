package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/** Source attributes carried by a graph relationship. */
@RelationshipProperties
public class RatingRelationship {

  @Id @GeneratedValue private Long id;

  // Original SQL rating_id, separate from Neo4j's generated relationship id.
  private Integer ratingId;
  private Double score;
  private LocalDateTime createdAt;

  @TargetNode private MovieNode movie;

  public Long getId() {
    return id;
  }

  public Integer getRatingId() {
    return ratingId;
  }

  public void setRatingId(Integer ratingId) {
    this.ratingId = ratingId;
  }

  public Double getScore() {
    return score;
  }

  public void setScore(Double score) {
    this.score = score;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public MovieNode getMovie() {
    return movie;
  }

  public void setMovie(MovieNode movie) {
    this.movie = movie;
  }
}
