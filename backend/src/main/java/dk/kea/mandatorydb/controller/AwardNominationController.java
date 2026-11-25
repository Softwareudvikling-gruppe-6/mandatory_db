package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.service.AwardNominationService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Profile("mysql")
public class AwardNominationController {
    private final AwardNominationService nominationService;

    public AwardNominationController(AwardNominationService nominationService) {
        this.nominationService = nominationService;
    }

    @PostMapping("/award-nominations")
    @ResponseStatus(HttpStatus.CREATED)
    public AwardNominationResponse createNomination(@RequestBody AwardNominationRequest request) {
        return nominationService.createNomination(request);
    }

    @GetMapping("/award-nominations/{nominationId}")
    public AwardNominationResponse getNomination(@PathVariable int nominationId) {
        return nominationService.getNomination(nominationId);
    }

    @PutMapping("/award-nominations/{nominationId}")
    public AwardNominationResponse updateNomination(@PathVariable int nominationId, @RequestBody AwardNominationRequest request) {
        return nominationService.updateNomination(nominationId, request);
    }

    @DeleteMapping("/award-nominations/{nominationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNomination(@PathVariable int nominationId) {
        nominationService.deleteNomination(nominationId);
    }

    @GetMapping("/awards/{awardId}/nominations")
    public List<AwardNominationResponse> getAwardNominations(@PathVariable final int awardId, @RequestParam final int year, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return nominationService.getAwardNominations(awardId, year, page, size);
    }
}
