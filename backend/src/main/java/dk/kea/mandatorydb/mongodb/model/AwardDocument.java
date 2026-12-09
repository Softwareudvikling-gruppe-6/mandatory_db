package dk.kea.mandatorydb.mongodb.model;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A document in "awards". The nominations are embedded because they are listed per award and year.
 * A nomination references its movie and person by ID.
 */
@Document(collection = "awards")
public record AwardDocument(
        @Id @Schema(nullable = false) Integer awardId,
        String name,
        String organization,
        Integer countryId,
        MovieDocument.Country country,
        @ArraySchema(minItems = 1) List<Nomination> nominations) {

    public record Nomination(
            Integer nominationId,
            Integer awardId,
            Integer movieId,
            Integer personId,
            @Schema(minLength = 1, maxLength = 150, nullable = true) String category,
            @Schema(minimum = "1900", maximum = "2100", nullable = true) Integer awardYear,
            Boolean isWinner) {
    }
}
