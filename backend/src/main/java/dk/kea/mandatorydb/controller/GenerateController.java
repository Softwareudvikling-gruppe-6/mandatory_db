package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.service.GenerateService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenerateController {
    private final GenerateService generateService;

    public GenerateController(GenerateService generateService) {
        this.generateService = generateService;
    }

    @PostMapping(path = "/generate", consumes = MediaType.TEXT_PLAIN_VALUE)
    public void generate(@RequestBody String prompt) throws Exception {
        generateService.generate(prompt);
    }
}
