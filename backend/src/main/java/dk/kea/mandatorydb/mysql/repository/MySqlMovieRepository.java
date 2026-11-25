package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.dto.MovieResponse;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("mysql")
public class MySqlMovieRepository implements MovieRepository {

    private final JpaMovieRepository movieRepository;
    private final JdbcTemplate jdbc;

    public MySqlMovieRepository(JpaMovieRepository movieRepository, JdbcTemplate jdbc) {
        this.movieRepository = movieRepository;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public MovieResponse create(MovieRequest request) {
        Movie movie = new Movie(
                request.title().trim(), request.description(), request.releaseDate(), request.runtimeMinutes());
        return toMovieResponse(movieRepository.save(movie));
    }

    @Override
    public Optional<MovieResponse> findById(int movieId) {
        return movieRepository.findById(movieId).map(MySqlMovieRepository::toMovieResponse);
    }

    @Override
    public Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable) {
        boolean hasTitle = title != null && !title.isBlank();
        LocalDate startDate = year == null ? null : LocalDate.of(year, 1, 1);
        LocalDate endDate = year == null ? null : LocalDate.of(year, 12, 31);
        Page<Movie> movies;

        if (hasTitle && year != null) {
            movies = movieRepository.findByTitleContainingIgnoreCaseAndReleaseDateBetween(
                    title.trim(), startDate, endDate, pageable);
        } else if (hasTitle) {
            movies = movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        } else if (year != null) {
            movies = movieRepository.findByReleaseDateBetween(startDate, endDate, pageable);
        } else {
            movies = movieRepository.findAll(pageable);
        }

        return movies.map(MySqlMovieRepository::toMovieResponse);
    }

    @Override
    @Transactional
    public Optional<MovieResponse> update(int movieId, MovieRequest request) {
        return movieRepository.findById(movieId).map(movie -> {
            movie.setTitle(request.title().trim());
            movie.setDescription(request.description());
            movie.setReleaseDate(request.releaseDate());
            movie.setRuntimeMinutes(request.runtimeMinutes());
            return toMovieResponse(movieRepository.save(movie));
        });
    }

    @Override
    @Transactional
    public boolean delete(int movieId) {
        Optional<Movie> movie = movieRepository.findById(movieId);
        movie.ifPresent(movieRepository::delete);
        return movie.isPresent();
    }

    @Override
    public List<Map<String, Object>> findMoviesByGenre(String genre) {
        return jdbc.queryForList("CALL GetMoviesByGenre(?)", genre);
    }

    @Override
    public double averageRating(int movieId) {
        return jdbc.queryForObject("SELECT GetAverageRating(?)", Double.class, movieId);
    }

    @Override
    public List<Map<String, Object>> movieDetails(int movieId) {
        return jdbc.queryForList("CALL GetMovieDetails(?)", movieId);
    }

    @Override
    public List<Map<String, Object>> ratingsOverview() {
        return jdbc.queryForList("SELECT * FROM MovieRatings");
    }

    private static MovieResponse toMovieResponse(Movie movie) {
        return new MovieResponse(movie.getMovieId(), movie.getTitle(), movie.getDescription(),
                movie.getReleaseDate(), movie.getRuntimeMinutes());
    }
}
