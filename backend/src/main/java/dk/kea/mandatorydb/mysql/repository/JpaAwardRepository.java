package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Award;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaAwardRepository extends JpaRepository<Award, Integer> {
}
