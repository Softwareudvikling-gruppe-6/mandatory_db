package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.health.HealthResponse;
import dk.kea.mandatorydb.service.HealthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final HealthService healthService;

    public HealthController(final HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return healthService.health();
    }
}
