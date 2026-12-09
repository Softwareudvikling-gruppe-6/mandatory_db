package dk.kea.mandatorydb.integration;

import static org.assertj.core.api.Assertions.assertThat;

import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.GenerateService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.WatchlistService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** A real OpenRouter batch, read back from the database the subclass profile starts. */
@SpringBootTest
public abstract class AbstractGenerateIntegrationTest {
    @Autowired GenerateService generate;
    @Autowired MovieService movies;
    @Autowired UserRepository users;
    @Autowired WatchlistService watchlists;

    @Test
    @EnabledIfEnvironmentVariable(named = "OPENROUTER_API_KEY", matches = ".+")
    void generatedMovieAndWatchlistAgree() throws Exception {
        String email = generate.generate();
        int userId = users.findActiveByEmail(email).orElseThrow().userId();
        var listed = watchlists.getMyWatchlists(userId, 0, 5).getFirst().movies().getFirst();
        var movie = movies.getMovie(listed.movieId());
        assertThat(listed).extracting("movieId", "title")
                .containsExactly(movie.movieId(), movie.title());
        assertThat(movie.title()).isNotBlank();
        assertThat(movie.description()).isNotBlank();
        assertThat(movie.releaseDate().toString()).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(movie.runtimeMinutes()).isGreaterThanOrEqualTo(1);
    }
}
