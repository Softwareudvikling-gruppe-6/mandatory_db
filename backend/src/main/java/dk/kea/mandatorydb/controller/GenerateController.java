package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.generate.GenerateRequest;
import dk.kea.mandatorydb.dto.generate.GenerateResponse;
import dk.kea.mandatorydb.service.GenerateService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenerateController {
    private final GenerateService generateService;

    public GenerateController(GenerateService generateService) {
        this.generateService = generateService;
    }

    @PostMapping("/generate")
    public GenerateResponse generate(@RequestBody GenerateRequest request) throws Exception {
        return generateService.generate(request);
    }
}
