package dk.kea.mandatorydb.mongodb.model;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A document in "awards". The nominations are embedded because they are listed per award and year.
 * A nomination references its movie and person by ID.
 */
@Document(collection = "awards")
public record AwardDocument(
        @Id Integer awardId,
        String name,
        String organization,
        Integer countryId,
        MovieDocument.Country country,
        List<Nomination> nominations) {

    public record Nomination(Integer nominationId, Integer awardId, Integer movieId, Integer personId, String category,
                             Integer awardYear, Boolean isWinner) {
    }
}
