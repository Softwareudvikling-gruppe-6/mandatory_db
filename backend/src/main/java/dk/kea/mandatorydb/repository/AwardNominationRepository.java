package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mysql.model.AwardNomination;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AwardNominationRepository extends JpaRepository<AwardNomination, Integer> {
    List<AwardNomination> findByAwardAwardIdAndAwardYearOrderByCategoryAscNominationIdAsc(Integer awardId, Integer awardYear, Pageable pageable);
}
