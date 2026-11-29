package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.Award;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AwardRepository extends JpaRepository<Award, Integer> {
}
