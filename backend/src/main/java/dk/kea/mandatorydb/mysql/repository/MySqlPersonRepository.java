package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("mysql")
public class MySqlPersonRepository implements PersonRepository {
    private final JpaPersonRepository people;

    public MySqlPersonRepository(JpaPersonRepository people) {
        this.people = people;
    }

    @Override
    public Optional<PersonDocument> randomPerson() {
        return people.findRandom().map(MySqlPersonRepository::document);
    }

    @Override
    @Transactional
    public int save(PersonDocument person) {
        if (person.personId() != null) {
            Person stored = people.findById(person.personId()).orElseThrow();
            stored.setFirstName(person.firstName());
            stored.setLastName(person.lastName());
            stored.setBirthDate(date(person.birthDate()));
            stored.setDeathDate(date(person.deathDate()));
            stored.setBiography(person.biography());
            people.save(stored);
            return person.personId();
        }
        Person stored = new Person(person.firstName(), person.lastName(), person.biography());
        stored.setBirthDate(date(person.birthDate()));
        stored.setDeathDate(date(person.deathDate()));
        return people.saveAndFlush(stored).getPersonId();
    }

    private static PersonDocument document(Person person) {
        return new PersonDocument(person.getPersonId(), person.getFirstName(), person.getLastName(),
                text(person.getBirthDate()), text(person.getDeathDate()), person.getBiography());
    }

    private static String text(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private static LocalDate date(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }
}
