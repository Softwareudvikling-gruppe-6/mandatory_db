package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import java.util.Optional;

public interface PersonRepository {

    Optional<PersonDocument> randomPerson();

    void fillEmpty(PersonDocument fields);
}
