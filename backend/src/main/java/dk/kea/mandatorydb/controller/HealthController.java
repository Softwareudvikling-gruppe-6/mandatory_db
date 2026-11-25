package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final DatabaseHealthRepository databaseHealthRepository;

    public HealthController(DatabaseHealthRepository databaseHealthRepository) {
        this.databaseHealthRepository = databaseHealthRepository;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        databaseHealthRepository.checkConnection();
        return Map.of("status", "ok", "db", 1);
    }
}
