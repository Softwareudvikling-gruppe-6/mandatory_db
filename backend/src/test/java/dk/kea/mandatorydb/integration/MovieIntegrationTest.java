package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.service.MovieService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class MovieIntegrationTest {

    @Autowired
    MovieService service;

    @Autowired
    JpaMovieRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @LocalServerPort
    int port;

    private final String prefix = "IT-" + UUID.randomUUID();

    private MovieResponse create(String suffix, int year) {
        return service.createMovie(
                new MovieRequest(
                        prefix + suffix,
                        "Integration test",
                        LocalDate.of(year, 5, 1),
                        120
                )
        );
    }

    @AfterEach
    void cleanup() {
        jdbc.update(
                "DELETE FROM Movie WHERE title LIKE ?",
                prefix + "%"
        );
    }

    @Test
    void createAndReadMovie() {
        var created = create(" Alpha", 2020);

        assertThat(created.movieId()).isPositive();

        assertThat(jdbc.queryForObject(
                "SELECT title FROM Movie WHERE movie_id = ?",
                String.class,
                created.movieId()
        )).isEqualTo(created.title());

        assertThat(service.getMovie(created.movieId()))
                .isEqualTo(created);
    }

    @Test
    void updatePersistsAllFields() {
        var original = create(" Old", 2020);

        var request = new MovieRequest(
                prefix + " Updated",
                "New description",
                LocalDate.of(2024, 2, 29),
                95
        );

        var updated = service.updateMovie(
                original.movieId(), request
        );

        assertThat(service.getMovie(original.movieId()))
                .isEqualTo(updated);

        assertThat(updated.title()).isEqualTo(request.title());

        assertThat(updated.description())
                .isEqualTo(request.description());

        assertThat(updated.releaseDate())
                .isEqualTo(request.releaseDate());

        assertThat(updated.runtimeMinutes())
                .isEqualTo(request.runtimeMinutes());

        assertThat(jdbc.queryForObject(
                "SELECT runtime_minutes FROM Movie WHERE movie_id = ?",
                Integer.class,
                original.movieId()
        )).isEqualTo(95);
    }

    @Test
    void deleteRemovesMovieAndSubsequentReadReturns404() {
        var movie = create(" Delete", 2020);

        service.deleteMovie(movie.movieId());

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE movie_id = ?",
                Integer.class,
                movie.movieId()
        )).isZero();

        assertStatus(
                () -> service.getMovie(movie.movieId()),
                404
        );
    }

    @Test
    void titleYearSortingAndPagination() {
        var b = create(" Beta", 2020);
        var a = create(" Alpha", 2020);
        var c = create(" Gamma", 2021);

        var first = service.getMovies(
                0,
                1,
                prefix.toLowerCase(Locale.ROOT),
                2020,
                "title",
                "asc"
        );

        var second = service.getMovies(
                1,
                1,
                prefix,
                2020,
                "title",
                "asc"
        );

        assertThat(first.getTotalElements()).isEqualTo(2);

        assertThat(first.getContent()).containsExactly(a);

        assertThat(second.getContent()).containsExactly(b);

        assertThat(service.getMovies(
                0, 10, prefix, null, "title", "desc"
        ).getContent()).containsExactly(c, b, a);
    }

    @Test
    void databaseRejectsInvalidRuntime() {
        var movie = new Movie(
                prefix + " Invalid",
                null,
                LocalDate.of(2020, 1, 1),
                -1
        );

        assertThatThrownBy(() -> repository.saveAndFlush(movie))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE title = ?",
                Integer.class,
                prefix + " Invalid"
        )).isZero();
    }

    @Test
    void movieDetailsReturnsPersistedMovieData() {
        var created = create(" Details", 2020);

        var details = service.getMovieDetails(created.movieId());

        assertThat(details).hasSize(1);

        var result = details.getFirst();

        assertThat(result.movieId())
                .isEqualTo(created.movieId());

        assertThat(result.title())
                .isEqualTo(created.title());

        assertThat(result.description())
                .isEqualTo(created.description());

        assertThat(result.releaseDate())
                .isEqualTo(created.releaseDate());

        assertThat(result.runtimeMinutes())
                .isEqualTo(created.runtimeMinutes());

        assertThat(result.numberOfRatings()).isZero();
    }

    @Test
    void movieRatingsViewReturnsPersistedMovie() {
        var created = create(" Ratings view", 2020);

        int offset = jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM MovieRatings
                WHERE movie_id < ?
                """,
                Integer.class,
                created.movieId()
        );

        var ratings = service.getMovieRatings(offset, 1);

        assertThat(ratings).hasSize(1);

        var result = ratings.getFirst();

        assertThat(result.movieId())
                .isEqualTo(created.movieId());

        assertThat(result.title())
                .isEqualTo(created.title());

        assertThat(result.numberOfRatings()).isZero();

        assertThat(result.averageRating()).isNull();
    }

    @Test
    void unknownGenreReturnsEmptyResults() {
        assertThat(service.getMoviesByGenre(
                UUID.randomUUID().toString(), 0, 10
        )).isEmpty();
    }

    @Test
    void updatingOrDeletingUnknownMovieReturnsNotFound() {
        var request = new MovieRequest(
                prefix + " Unknown",
                "Description",
                LocalDate.of(2020, 1, 1),
                120
        );

        assertStatus(
                () -> service.updateMovie(
                        Integer.MAX_VALUE, request
                ),
                404
        );

        assertStatus(
                () -> service.deleteMovie(Integer.MAX_VALUE),
                404
        );
    }

    @Test
    void invalidMovieRequestsAreRejected() {
        assertStatus(
                () -> service.createMovie(new MovieRequest(
                        "   ",
                        "Description",
                        LocalDate.of(2020, 1, 1),
                        120
                )),
                400
        );

        assertStatus(
                () -> service.createMovie(new MovieRequest(
                        "a".repeat(201),
                        "Description",
                        LocalDate.of(2020, 1, 1),
                        120
                )),
                400
        );

        assertStatus(
                () -> service.createMovie(new MovieRequest(
                        prefix + " Invalid runtime",
                        "Description",
                        LocalDate.of(2020, 1, 1),
                        0
                )),
                400
        );
    }

    @Test
    void invalidQueryParametersAreRejected() {
        assertStatus(
                () -> service.getMovies(
                        -1, 10, null, null, "title", "asc"
                ),
                400
        );

        assertStatus(
                () -> service.getMovies(
                        0, 101, null, null, "title", "asc"
                ),
                400
        );

        assertStatus(
                () -> service.getMovies(
                        0, 10, null, null, "invalid", "asc"
                ),
                400
        );

        assertStatus(
                () -> service.getMovies(
                        0, 10, null, null, "title", "invalid"
                ),
                400
        );

        assertStatus(
                () -> service.getMovies(
                        0, 10, null, 10000, "title", "asc"
                ),
                400
        );

        assertStatus(
                () -> service.getMovie(0),
                400
        );
    }

    @Test
    void movieEndpointReturnsPersistedMovieAndNotFound()
            throws Exception {

        var created = create(" HTTP", 2020);

        try (var client = HttpClient.newHttpClient()) {

            var request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://localhost:" + port
                                    + "/movies/" + created.movieId()
                    ))
                    .GET()
                    .build();

            var response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            assertThat(response.statusCode()).isEqualTo(200);

            assertThat(response.body())
                    .contains(created.title());

            var missingRequest = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://localhost:" + port
                                    + "/movies/" + Integer.MAX_VALUE
                    ))
                    .GET()
                    .build();

            var missingResponse = client.send(
                    missingRequest,
                    HttpResponse.BodyHandlers.ofString()
            );

            assertThat(missingResponse.statusCode())
                    .isEqualTo(404);
        }
    }

    private void assertStatus(Runnable action, int status) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        exception -> assertThat(
                                exception.getStatusCode().value()
                        ).isEqualTo(status)
                );
    }
}