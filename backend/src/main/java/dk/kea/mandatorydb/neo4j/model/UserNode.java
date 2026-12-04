package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/** Complete source-identified AppUser graph node. */
@Node("AppUser")
public class UserNode {

  @Id private Integer userId;

  private String username;
  private String email;
  private String passwordHash;

  @org.springframework.data.neo4j.core.schema.Property("appRole")
  private String role;

  @org.springframework.data.neo4j.core.schema.Property("isActive")
  private Boolean active;

  private LocalDateTime createdAt;

  @Relationship(type = "RATED", direction = Relationship.Direction.OUTGOING)
  private Set<RatingRelationship> ratings = new LinkedHashSet<>();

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

  public Set<RatingRelationship> getRatings() {
    return ratings;
  }

  public void setRatings(Set<RatingRelationship> ratings) {
    this.ratings = ratings;
  }
}
