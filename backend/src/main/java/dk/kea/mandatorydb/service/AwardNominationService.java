package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardNominationRepository.Nomination;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Validation for award nominations. The active database supplies the AwardNominationRepository. */
@Service
public class AwardNominationService {
    private final AwardNominationRepository store;

    public AwardNominationService(AwardNominationRepository store) {
        this.store = store;
    }

    public AwardNominationResponse createNomination(AwardNominationRequest request) {
        return store.create(validateRequest(request));
    }

    public AwardNominationResponse updateNomination(int nominationId, AwardNominationRequest request) {
        return store.update(nominationId, validateRequest(request));
    }

    public void deleteNomination(int nominationId) {
        store.delete(nominationId);
    }

    public AwardNominationResponse getNomination(int nominationId) {
        return store.findById(nominationId);
    }

    public List<AwardNominationResponse> getAwardNominations(final int awardId, final int year, final int page, final int size) {
        validateYear(year);
        Pagination.of(page, size);
        return store.findByAwardAndYear(awardId, year, page, size);
    }

    private static Nomination validateRequest(AwardNominationRequest request) {
        if (request == null || request.awardId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award ID is required");
        }
        if ((request.movieId() == null && request.personId() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A movie, person, or both must be nominated");
        }
        if (request.category() == null || request.category().trim().isEmpty()
                || request.category().trim().length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category must contain 1 to 150 characters");
        }
        if (request.awardYear() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award year is required");
        }
        validateYear(request.awardYear());
        return new Nomination(request.awardId(), request.movieId(), request.personId(), request.category().trim(),
                request.awardYear(), Boolean.TRUE.equals(request.winner()));
    }

    private static void validateYear(int year) {
        if (year < 1900 || year > 2100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award year must be between 1900 and 2100");
        }
    }
}
