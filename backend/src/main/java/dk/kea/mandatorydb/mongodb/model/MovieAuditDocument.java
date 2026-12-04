package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A document in "movieAudit". It is a separate collection with a plain movieId, so the history stays
 * when the movie is deleted.
 */
@Document(collection = "movieAudit")
public record MovieAuditDocument(
        @Id Long auditId,
        Integer movieId,
        String actionType,
        String changedBy,
        String changedAt,
        String oldDataJson,
        String newDataJson) {
}
