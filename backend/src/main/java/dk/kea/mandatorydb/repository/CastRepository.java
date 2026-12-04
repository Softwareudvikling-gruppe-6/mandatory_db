package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import java.util.List;

public interface CastRepository {
    CastCreditResponse addCredit(int movieId, CastCreditRequest request);
    CastCreditResponse updateBillingOrder(int movieId, int characterId, int personId, BillingOrderRequest request);
    void deleteCredit(int movieId, int characterId, int personId);
    List<CastCreditResponse> getCast(int movieId, int page, int size);
}
