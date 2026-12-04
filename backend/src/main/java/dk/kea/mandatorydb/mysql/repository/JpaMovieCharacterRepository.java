package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.MovieCharacter;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaMovieCharacterRepository extends JpaRepository<MovieCharacter, Integer> {
}
