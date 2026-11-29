package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.health.HealthResponse;
import dk.kea.mandatorydb.repository.HealthRepository;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final HealthRepository healthRepository;

    public HealthService(final HealthRepository healthRepository) {
        this.healthRepository = healthRepository;
    }

    public HealthResponse health() {
        return new HealthResponse("ok", healthRepository.checkDatabase());
    }
}
