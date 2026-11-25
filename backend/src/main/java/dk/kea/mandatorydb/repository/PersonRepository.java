package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mysql.model.Person;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonRepository extends JpaRepository<Person, Integer> {
}
