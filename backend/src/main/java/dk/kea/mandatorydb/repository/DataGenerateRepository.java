package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.util.List;

/** Stores generated document records. Each database profile has one implementation. */
public interface DataGenerateRepository {
    String PLACEHOLDER_BIOGRAPHY = "Fictional film industry professional.";

    record Batch(List<MovieDocument> movies, List<UserDocument> users, AwardDocument awards,
                 List<PersonDocument> people) {
    }

    void save(Batch batch);

    List<PersonDocument> peopleWithPlaceholderBiography();

    void saveBiographies(List<PersonDocument> people);
}
