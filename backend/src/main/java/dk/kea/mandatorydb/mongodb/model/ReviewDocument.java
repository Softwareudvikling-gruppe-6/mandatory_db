package dk.kea.mandatorydb.mongodb.model;

import java.time.LocalDateTime;
import org.springframework.data.mongodb.core.mapping.Field;

/** Embedded value or typed catalog value; never a separate MongoDB collection. */
public class ReviewDocument {

  @Field(write = Field.Write.ALWAYS)
  private Integer reviewId;

  private Integer userId;

  private Integer movieId;

  @Field(write = Field.Write.ALWAYS)
  private String title;

  @Field(write = Field.Write.ALWAYS)
  private String reviewText;

  @Field(write = Field.Write.ALWAYS)
  private LocalDateTime createdAt;

  @Field(write = Field.Write.ALWAYS)
  private LocalDateTime updatedAt;

  @Field(write = Field.Write.ALWAYS)
  private Boolean containsSpoilers;

  public Integer getReviewId() {
    return reviewId;
  }

  public void setReviewId(Integer reviewId) {
    this.reviewId = reviewId;
  }

  public Integer getUserId() {
    return userId;
  }

  public void setUserId(Integer userId) {
    this.userId = userId;
  }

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
