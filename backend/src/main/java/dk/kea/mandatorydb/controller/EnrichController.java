package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.service.EnrichService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EnrichController {
    private final EnrichService enrichService;

    public EnrichController(EnrichService enrichService) {
        this.enrichService = enrichService;
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        enrichService.enrich();
    }
}
