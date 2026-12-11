package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.BatchImportRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import org.springframework.stereotype.Service;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final PersonRepository people;
    private final BatchImportRepository batchImport;

    public GenerateService(OpenRouter openRouter, PersonRepository people, BatchImportRepository batchImport) {
        this.openRouter = openRouter;
        this.people = people;
        this.batchImport = batchImport;
    }

    public String generate() throws Exception {
        return generate(openRouter.movieDocuments());
    }

    public String generate(String documents) throws Exception {
        Batch batch = new ObjectMapper().readValue(documents, Batch.class);
        return batchImport.importBatch(batch);
    }

    public void enrich() throws Exception {
        var stored = people.randomPerson().orElse(null);
        if (stored == null) {
            return;
        }
        var model = new ObjectMapper().readValue(openRouter.person(stored), PersonDocument.class);
        people.save(new PersonDocument(stored.personId(),
                keep(stored.firstName(), model.firstName()),
                keep(stored.lastName(), model.lastName()),
                date(keep(stored.birthDate(), model.birthDate())),
                date(keep(stored.deathDate(), model.deathDate())),
                keep(stored.biography(), model.biography())));
    }

    private static String keep(String stored, String model) {
        if (stored != null && !stored.isBlank()) {
            return stored;
        }
        return model == null || model.isBlank() ? stored : model;
    }

    private static java.time.LocalDate parsed(String value) {
        return value == null || value.isBlank() ? null : java.time.LocalDate.parse(value);
    }

    private static String date(String value) {
        var day = parsed(value);
        return day == null ? null : day.toString();
    }
}