package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Person;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaPersonRepository extends JpaRepository<Person, Integer> {
}
