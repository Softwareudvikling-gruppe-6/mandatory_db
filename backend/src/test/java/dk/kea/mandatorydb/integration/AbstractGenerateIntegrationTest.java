package dk.kea.mandatorydb.integration;

import static org.assertj.core.api.Assertions.assertThat;

import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.GenerateService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.OpenRouter;
import dk.kea.mandatorydb.service.WatchlistService;
import java.time.LocalDate;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** A real OpenRouter batch, read back from the database the subclass profile starts. */
@SpringBootTest
public abstract class AbstractGenerateIntegrationTest {
    @Autowired GenerateService generate;
    @Autowired OpenRouter openRouter;
    @Autowired MovieService movies;
    @Autowired UserRepository users;
    @Autowired WatchlistService watchlists;

    @Test
    @EnabledIfEnvironmentVariable(named = "OPENROUTER_API_KEY", matches = ".+")
    void generatedMovieAndWatchlistAgree() throws Exception {
        var before = movieIds();
        try {
            String email = generate.generate(openRouter.movieDocuments());
            int userId = users.findActiveByEmail(email).orElseThrow().userId();
            var listed = watchlists.getMyWatchlists(userId, 0, 5).getFirst().movies().getFirst();
            var movie = movies.getMovie(listed.movieId());
            assertThat(listed.movieId()).isEqualTo(movie.movieId());
            assertThat(listed.title()).isEqualTo(movie.title());
            assertThat(movie.title()).isNotBlank();
            assertThat(movie.description()).isNotBlank();
            assertThat(LocalDate.parse(movie.releaseDate().toString()))
                    .isEqualTo(movie.releaseDate());
            assertThat(movie.runtimeMinutes()).isGreaterThanOrEqualTo(1);
        } finally {
            var created = movieIds();
            created.removeAll(before);
            created.forEach(movies::deleteMovie);
        }
    }

    private HashSet<Integer> movieIds() {
        var ids = new HashSet<Integer>();
        for (int page = 0; ; page++) {
            var rows = movies.getMovies(page, 100, null, null, "movieId", "asc").getContent();
            rows.forEach(row -> ids.add(row.movieId()));
            if (rows.size() < 100) {
                return ids;
            }
        }
    }
}
