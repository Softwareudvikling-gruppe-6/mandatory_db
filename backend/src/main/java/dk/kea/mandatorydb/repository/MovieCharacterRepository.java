package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mysql.model.MovieCharacter;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieCharacterRepository extends JpaRepository<MovieCharacter, Integer> {
}
