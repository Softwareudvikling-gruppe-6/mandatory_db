package dk.kea.mandatorydb.mongodb.model;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A document in "people". Movies copy only the name, so the full person lives here. */
@Document(collection = "people")
public record PersonDocument(
        @Id @Schema(nullable = false) Integer personId,
        String firstName,
        String lastName,
        String birthDate,
        String deathDate,
        String biography) {
}
