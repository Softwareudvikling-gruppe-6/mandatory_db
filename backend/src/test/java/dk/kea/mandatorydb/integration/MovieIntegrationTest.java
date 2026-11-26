package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.dto.MovieResponse;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.mysql.model.Movie;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION_TESTS", matches = "true")
class MovieIntegrationTest {

    @Autowired MovieService service;
    @Autowired JpaMovieRepository repository;
    @Autowired JdbcTemplate jdbc;

    private final String prefix = "IT-" + UUID.randomUUID();

    private MovieResponse create(String suffix, int year) {
        return service.createMovie(
                new MovieRequest(prefix + suffix, "Integration test",
                        LocalDate.of(year, 5, 1), 120)
        );
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM Movie WHERE title LIKE ?", prefix + "%");
    }

    @Test
    void createAndReadMovie() {
        var created = create(" Alpha", 2020);

        assertThat(created.movieId()).isPositive();

        assertThat(jdbc.queryForObject(
                "SELECT title FROM Movie WHERE movie_id = ?",
                String.class, created.movieId()))
                .isEqualTo(created.title());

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

        var updated = service.updateMovie(original.movieId(), request);

        assertThat(service.getMovie(original.movieId())).isEqualTo(updated);
        assertThat(updated.title()).isEqualTo(request.title());
        assertThat(updated.description()).isEqualTo(request.description());
        assertThat(updated.releaseDate()).isEqualTo(request.releaseDate());
        assertThat(updated.runtimeMinutes()).isEqualTo(request.runtimeMinutes());

        assertThat(jdbc.queryForObject(
                "SELECT runtime_minutes FROM Movie WHERE movie_id = ?",
                Integer.class, original.movieId()))
                .isEqualTo(95);
    }

    @Test
    void deleteRemovesMovieAndSubsequentReadReturns404() {
        var movie = create(" Delete", 2020);
        var movieId = movie.movieId();

        service.deleteMovie(movieId);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE movie_id = ?",
                Integer.class, movieId))
                .isZero();

        assertThatThrownBy(() -> service.getMovie(movieId))
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(404)
                );
    }

    @Test
    void titleYearSortingAndPagination() {
        var b = create(" Beta", 2020);
        var a = create(" Alpha", 2020);
        var c = create(" Gamma", 2021);

        var first = service.getMovies(
                0, 1, prefix.toLowerCase(java.util.Locale.ROOT),
                2020, "title", "asc"
        );

        var second = service.getMovies(
                1, 1, prefix, 2020, "title", "asc"
        );

        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(first.getContent()).containsExactly(a);
        assertThat(second.getContent()).containsExactly(b);

        assertThat(service.getMovies(
                0, 10, prefix, null, "title", "desc").getContent())
                .containsExactly(c, b, a);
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
                Integer.class, prefix + " Invalid"))
                .isZero();
    }
}
