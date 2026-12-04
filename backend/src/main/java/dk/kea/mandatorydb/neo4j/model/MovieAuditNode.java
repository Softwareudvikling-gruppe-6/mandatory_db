package dk.kea.mandatorydb.neo4j.model;

import java.time.LocalDateTime;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Historical movie identity is a property, including when the movie no longer exists. */
@Node("MovieAudit")
public class MovieAuditNode {
  @Id private Long auditId;
  private Integer movieId;
  private String actionType;
  private String changedBy;
  private LocalDateTime changedAt;
  private String oldDataJson;
  private String newDataJson;

  public Long getAuditId() {
    return auditId;
  }

  public void setAuditId(Long auditId) {
    this.auditId = auditId;
  }

  public Integer getMovieId() {
    return movieId;
  }

  public void setMovieId(Integer movieId) {
    this.movieId = movieId;
  }

  public String getActionType() {
    return actionType;
  }

  public void setActionType(String actionType) {
    this.actionType = actionType;
  }

  public String getChangedBy() {
    return changedBy;
  }

  public void setChangedBy(String changedBy) {
    this.changedBy = changedBy;
  }

  public LocalDateTime getChangedAt() {
    return changedAt;
  }

  public void setChangedAt(LocalDateTime changedAt) {
    this.changedAt = changedAt;
  }

  public String getOldDataJson() {
    return oldDataJson;
  }

  public void setOldDataJson(String oldDataJson) {
    this.oldDataJson = oldDataJson;
  }

  public String getNewDataJson() {
    return newDataJson;
  }

  public void setNewDataJson(String newDataJson) {
    this.newDataJson = newDataJson;
  }
}
