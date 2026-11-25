package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.service.CastingService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Profile("mysql")
public class CastingController {
    private final CastingService castingService;

    public CastingController(CastingService castingService) {
        this.castingService = castingService;
    }

    @GetMapping("/movies/{movieId}/cast")
    public List<CastCreditResponse> getCast(@PathVariable final int movieId, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return castingService.getCast(movieId, page, size);
    }

    @PostMapping("/movies/{movieId}/cast")
    @ResponseStatus(HttpStatus.CREATED)
    public CastCreditResponse addCredit(@PathVariable int movieId, @RequestBody CastCreditRequest request) {
        return castingService.addCredit(movieId, request);
    }

    @PutMapping("/movies/{movieId}/cast/{characterId}/{personId}")
    public CastCreditResponse updateBillingOrder(@PathVariable int movieId, @PathVariable int characterId,
                                                   @PathVariable int personId, @RequestBody BillingOrderRequest request) {
        return castingService.updateBillingOrder(movieId, characterId, personId, request);
    }

    @DeleteMapping("/movies/{movieId}/cast/{characterId}/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCredit(@PathVariable int movieId, @PathVariable int characterId, @PathVariable int personId) {
        castingService.deleteCredit(movieId, characterId, personId);
    }
}
