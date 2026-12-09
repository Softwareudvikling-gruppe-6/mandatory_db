package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class DataGenerateService {
    private final OpenRouter openRouter;
    private final DataGenerateRepository repository;
    private final ObjectMapper mapper = new ObjectMapper();

    public DataGenerateService(OpenRouter openRouter, DataGenerateRepository repository) {
        this.openRouter = openRouter;
        this.repository = repository;
    }

    public void generate() throws Exception {
        repository.save(mapper.readTree(openRouter.movieDocuments()));
    }

    public void enrich() throws Exception {
        List<Map<String, Object>> people = repository.peopleWithPlaceholderBiography();
        if (people.isEmpty()) {
            return;
        }
        repository.saveBiographies(mapper.readTree(openRouter.biographies(people)));
    }
}
