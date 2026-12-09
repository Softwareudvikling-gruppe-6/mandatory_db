package dk.kea.mandatorydb.controller;

import org.springframework.context.annotation.Profile;
import dk.kea.mandatorydb.service.GenerateService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("mysql")
public class GenerateController {
    private final GenerateService generateService;

    public GenerateController(GenerateService generateService) {
        this.generateService = generateService;
    }

    @PostMapping("/generate")
    public void generate() throws Exception {
        generateService.generate();
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        generateService.enrich();
    }
}
