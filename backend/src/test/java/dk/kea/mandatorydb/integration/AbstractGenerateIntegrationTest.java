package dk.kea.mandatorydb.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.GenerateService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.OpenRouter;
import dk.kea.mandatorydb.service.WatchlistService;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** One fixed batch, read back from whichever database the subclass profile starts. */
@SpringBootTest
public abstract class AbstractGenerateIntegrationTest {
    @MockitoBean OpenRouter openRouter;
    @Autowired GenerateService generate;
    @Autowired MovieService movies;
    @Autowired UserRepository users;
    @Autowired WatchlistService watchlists;

    @Test
    void generatedMovieAndWatchlistMatchTheBatch() throws Exception {
        String mark = UUID.randomUUID().toString().substring(0, 12);
        String title = "Gen " + mark;
        String username = "g" + mark;
        String email = username + "@example.test";
        when(openRouter.movieDocuments()).thenReturn(
                new ObjectMapper().writeValueAsString(batch(title, username, email)));
        generate.generate();
        var movie = movies.getMovies(0, 5, title, null, "title", "asc").getContent().getFirst();
        assertThat(movie).extracting("title", "description", "releaseDate", "runtimeMinutes")
                .containsExactly(title, "Fixed film", LocalDate.parse("2019-04-02"), 118);
        int userId = users.findActiveByEmail(email).orElseThrow().userId();
        assertThat(watchlists.getMyWatchlists(userId, 0, 5).getFirst().movies())
                .singleElement()
                .extracting("movieId", "title")
                .containsExactly(movie.movieId(), title);
    }

    private static OpenRouter.Batch batch(String title, String username, String email) {
        var movie = new MovieDocument(1, title, null, "Fixed film", "2019-04-02", 118, null,
                null, null, null, List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), null);
        var user = new UserDocument(1, username, email, "hash", null, true, null, List.of(
                new UserDocument.Watchlist(1, 1, "Mine", "Films", false, null, List.of())),
                List.of(), List.of());
        return new OpenRouter.Batch(List.of(movie), List.of(user),
                new AwardDocument(1, "Prize", null, null, null, List.of()),
                List.of(new PersonDocument(1, "Ada", "Lovelace", null, null, null)));
    }
}
