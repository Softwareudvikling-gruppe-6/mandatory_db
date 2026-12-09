package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.service.DataGenerateService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class GenerateController {
    private final DataGenerateService dataGenerateService;

    public GenerateController(DataGenerateService dataGenerateService) {
        this.dataGenerateService = dataGenerateService;
    }

    @PostMapping("/generate")
    public void generate() throws Exception {
        dataGenerateService.generate();
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        dataGenerateService.enrich();
    }
}
