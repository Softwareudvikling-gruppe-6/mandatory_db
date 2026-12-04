package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import java.util.List;
import dk.kea.mandatorydb.repository.CastRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CastingService {
    private final CastRepository store;

    public CastingService(CastRepository store) {
        this.store = store;
    }

    public CastCreditResponse addCredit(int movieId, CastCreditRequest request) {
        validateRequest(request);
        return store.addCredit(movieId, request);
    }

    public CastCreditResponse updateBillingOrder(int movieId, int characterId, int personId, BillingOrderRequest request) {
        if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Billing order request is required");
        validateBillingOrder(request.billingOrder());
        return store.updateBillingOrder(movieId, characterId, personId, request);
    }

    public void deleteCredit(int movieId, int characterId, int personId) {
        store.deleteCredit(movieId, characterId, personId);
    }

    public List<CastCreditResponse> getCast(int movieId, int page, int size) {
        Pagination.of(page, size);
        return store.getCast(movieId, page, size);
    }

    private static void validateRequest(CastCreditRequest request) {
        if (request == null || request.personId() == null || request.characterId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Person and character IDs are required");
        }
        validateBillingOrder(request.billingOrder());
    }

    private static void validateBillingOrder(Integer billingOrder) {
        if (billingOrder != null && billingOrder < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Billing order must be a positive integer");
        }
    }

}
