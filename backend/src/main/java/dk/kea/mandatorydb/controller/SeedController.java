package dk.kea.mandatorydb.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.repository.MovieRepository;
import dk.kea.mandatorydb.service.OpenRouter;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class SeedController {
    private final OpenRouter openRouter;
    private final MovieRepository movies;

    public SeedController(OpenRouter openRouter, MovieRepository movies) {
        this.openRouter = openRouter;
        this.movies = movies;
    }

    @PostMapping("/seed")
    public int seed(@RequestParam int count) throws Exception {
        if (count < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "count");
        String key = System.getenv("OPENROUTER_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("OPENROUTER_API_KEY");
        var mapper = new ObjectMapper();
        for (int i = 0; i < count; i++) {
            var movie = mapper.readTree(openRouter.movieDocuments(key, "One fake movie.")).path("movies");
            movies.save(new Movie(
                    movie.path("title").asText(),
                    movie.path("description").asText(null),
                    LocalDate.of(movie.path("release_year").asInt(2000), 1, 1),
                    movie.path("runtime_minutes").asInt(90)));
        }
        return count;
    }
}
