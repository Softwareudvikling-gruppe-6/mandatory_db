package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import java.util.Optional;

public interface PersonRepository {

    Optional<PersonDocument> randomPerson(String excludedBiography);

    void fillEmpty(PersonDocument fields);
}
