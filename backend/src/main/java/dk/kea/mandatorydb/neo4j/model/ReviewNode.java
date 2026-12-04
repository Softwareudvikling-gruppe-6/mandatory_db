package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** Complete source-identified Review graph node. */
@Node("Review")
public class ReviewNode {

  @Id private Integer reviewId;

  @Relationship(type = "WROTE", direction = Relationship.Direction.INCOMING)
  private UserNode user;

  @Relationship(type = "REVIEWS", direction = Relationship.Direction.OUTGOING)
  private MovieNode movie;

  private String title;

  private String reviewText;

  private LocalDateTime createdAt;

  private LocalDateTime updatedAt;

  private Boolean containsSpoilers;

  public Integer getReviewId() {
    return reviewId;
  }

  public void setReviewId(Integer reviewId) {
    this.reviewId = reviewId;
  }

  public UserNode getUser() {
    return user;
  }

  public void setUser(UserNode user) {
    this.user = user;
  }

  public MovieNode getMovie() {
    return movie;
  }

  public void setMovie(MovieNode movie) {
    this.movie = movie;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getReviewText() {
    return reviewText;
  }

  public void setReviewText(String reviewText) {
    this.reviewText = reviewText;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(LocalDateTime updatedAt) {
    this.updatedAt = updatedAt;
  }

  public Boolean getContainsSpoilers() {
    return containsSpoilers;
  }

  public void setContainsSpoilers(Boolean containsSpoilers) {
    this.containsSpoilers = containsSpoilers;
  }
}
