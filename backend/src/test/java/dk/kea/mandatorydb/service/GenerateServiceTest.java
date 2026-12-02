package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GenerateServiceTest {
    @Test
    void unknownIdIsAbsent() throws Exception {
        var node = new ObjectMapper().readTree("{\"person_id\":12}");
        assertThat(GenerateService.linked(Map.of(1, "known"), node, "person_id")).isNull();
    }
}
