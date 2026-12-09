package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class EnrichService {
    private static final String PLACEHOLDER_BIOGRAPHY = "Fictional film industry professional.";

    private final OpenRouter openRouter;
    private final PersonRepository people;

    public EnrichService(OpenRouter openRouter, PersonRepository people) {
        this.openRouter = openRouter;
        this.people = people;
    }

    public void enrich() throws Exception {
        PersonDocument stored = people.randomPerson(PLACEHOLDER_BIOGRAPHY).orElse(null);
        if (stored == null) {
            return;
        }
        PersonDocument model = new ObjectMapper().readValue(
                openRouter.person(stored), PersonDocument.class);
        people.fillEmpty(new PersonDocument(
                stored.personId(),
                empty(stored.firstName(), model.firstName()),
                empty(stored.lastName(), model.lastName()),
                date(stored.birthDate(), model.birthDate()),
                date(stored.deathDate(), model.deathDate()),
                empty(stored.biography(), model.biography())));
    }

    private static String empty(String stored, String model) {
        if (stored != null && !stored.isBlank()) {
            return null;
        }
        if (model == null || model.isBlank()) {
            return null;
        }
        return model;
    }

    private static String date(String stored, String model) {
        String value = empty(stored, model);
        if (value != null) {
            LocalDate.parse(value);
        }
        return value;
    }
}
