package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.health.HealthResponse;
import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final DatabaseHealthRepository healthRepository;

    public HealthService(final DatabaseHealthRepository healthRepository) {
        this.healthRepository = healthRepository;
    }

    public HealthResponse health() {
        healthRepository.checkConnection();
        return new HealthResponse("ok", 1);
    }
}
