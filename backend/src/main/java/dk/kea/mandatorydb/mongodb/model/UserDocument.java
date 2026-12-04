package dk.kea.mandatorydb.mongodb.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Canonical users root; its numeric SQL identifier is BSON _id. */
@Document(collection = "users")
public class UserDocument {

  @Id private Integer userId;

  @Field(write = Field.Write.ALWAYS)
  private String username;

  @Field(write = Field.Write.ALWAYS)
  private String email;

  @Field(write = Field.Write.ALWAYS)
  private String passwordHash;

  @Field(value = "appRole", write = Field.Write.ALWAYS)
  private String role;

  @Field(value = "isActive", write = Field.Write.ALWAYS)
  private Boolean active;

  @Field(write = Field.Write.ALWAYS)
  private LocalDateTime createdAt;

  @Field(write = Field.Write.ALWAYS)
  private List<WatchlistDocument> watchlists = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<EmbeddedRating> ratings = new ArrayList<>();

  @Field(write = Field.Write.ALWAYS)
  private List<ReviewDocument> reviews = new ArrayList<>();

  public Integer getUserId() {
    return userId;
  }

  public void setUserId(Integer userId) {
    this.userId = userId;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  public String getRole() {
    return role;
  }

  public void setRole(String role) {
    this.role = role;
  }

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean active) {
    this.active = active;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public List<WatchlistDocument> getWatchlists() {
    return watchlists;
  }

  public void setWatchlists(List<WatchlistDocument> watchlists) {
    this.watchlists = watchlists;
  }

  public List<EmbeddedRating> getRatings() {
    return ratings;
  }

  public void setRatings(List<EmbeddedRating> ratings) {
    this.ratings = ratings;
  }

  public List<ReviewDocument> getReviews() {
    return reviews;
  }

  public void setReviews(List<ReviewDocument> reviews) {
    this.reviews = reviews;
  }

  /** User-owned feedback: the enclosing user supplies userId. */
  public record EmbeddedRating(
      Integer movieId,
      @Field(targetType = FieldType.DECIMAL128) BigDecimal score,
      Integer ratingId,
      LocalDateTime createdAt) {}
}
