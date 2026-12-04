package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import java.util.List;

/** Each database has its own implementation. The service validates the request first. */
public interface AwardNominationRepository {
    AwardNominationResponse create(Nomination nomination);

    AwardNominationResponse update(int nominationId, Nomination nomination);

    void delete(int nominationId);

    AwardNominationResponse findById(int nominationId);

    List<AwardNominationResponse> findByAwardAndYear(int awardId, int year, int page, int size);

    /** A validated nomination. The category is trimmed and movieId or personId is set. */
    record Nomination(int awardId, Integer movieId, Integer personId, String category, int awardYear,
                      boolean winner) {
    }
}
