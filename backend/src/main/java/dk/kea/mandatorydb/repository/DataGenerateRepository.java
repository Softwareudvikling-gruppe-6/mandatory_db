package dk.kea.mandatorydb.repository;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;

/** Stores a generated document and fills in placeholder biographies. Each database profile has one implementation. */
public interface DataGenerateRepository {
    String PLACEHOLDER_BIOGRAPHY = "Fictional film industry professional.";

    void save(JsonNode document);

    List<Map<String, Object>> peopleWithPlaceholderBiography();

    void saveBiographies(JsonNode document);
}
