package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.MoviePerson;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MoviePersonRepository extends JpaRepository<MoviePerson, MoviePerson.Id> {
}
