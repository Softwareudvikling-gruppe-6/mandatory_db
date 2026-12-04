package dk.kea.mandatorydb.mongodb.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/** Canonical movieAudit root; its numeric SQL identifier is BSON _id. */
@Document(collection = "movieAudit")
public class MovieAuditDocument {

  @Id private Long auditId;

  @Field(write = Field.Write.ALWAYS)
  private Integer movieId;

  @Field(write = Field.Write.ALWAYS)
  private String actionType;

  @Field(write = Field.Write.ALWAYS)
  private String changedBy;

  @Field(write = Field.Write.ALWAYS)
  private LocalDateTime changedAt;

  @Field(write = Field.Write.ALWAYS)
  private String oldDataJson;

  @Field(write = Field.Write.ALWAYS)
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
