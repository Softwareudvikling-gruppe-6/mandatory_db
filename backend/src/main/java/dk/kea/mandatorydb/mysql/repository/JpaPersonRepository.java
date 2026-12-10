package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Person;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface JpaPersonRepository extends JpaRepository<Person, Integer> {

    @Query(value = "SELECT * FROM Person ORDER BY RAND() LIMIT 1", nativeQuery = true)
    Optional<Person> findRandom();
}
