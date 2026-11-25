package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.time.LocalDate;
import java.util.List;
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
    public List<MovieGenreResponse> findMoviesByGenre(String genre, int size, long offset) {
        return jdbc.query("CALL GetMoviesByGenrePage(?, ?, ?)", (rs, rowNum) -> new MovieGenreResponse(
                rs.getObject("movie_id", Integer.class), rs.getString("title"),
                rs.getObject("release_date", LocalDate.class), rs.getString("genre")), genre, size, offset);
    }

    @Override
    public double averageRating(int movieId) {
        return jdbc.queryForObject("SELECT GetAverageRating(?)", Double.class, movieId);
    }

    @Override
    public List<MovieDetailsResponse> movieDetails(int movieId) {
        return jdbc.query("CALL GetMovieDetails(?)", (rs, rowNum) -> new MovieDetailsResponse(
                rs.getObject("movie_id", Integer.class), rs.getString("title"),
                rs.getString("original_title"), rs.getString("description"),
                rs.getObject("release_date", LocalDate.class), rs.getObject("runtime_minutes", Integer.class),
                rs.getString("age_rating"), rs.getBigDecimal("budget"), rs.getBigDecimal("revenue"),
                rs.getBigDecimal("average_rating"), rs.getLong("number_of_ratings")), movieId);
    }

    @Override
    public List<MovieRatingResponse> ratingsOverview(int size, long offset) {
        return jdbc.query("SELECT movie_id, title, average_rating, number_of_ratings FROM MovieRatings ORDER BY movie_id LIMIT ? OFFSET ?", (rs, rowNum) -> new MovieRatingResponse(
                rs.getObject("movie_id", Integer.class), rs.getString("title"),
                rs.getBigDecimal("average_rating"), rs.getLong("number_of_ratings")), size, offset);
    }

    private static MovieResponse toMovieResponse(Movie movie) {
        return new MovieResponse(movie.getMovieId(), movie.getTitle(), movie.getDescription(),
                movie.getReleaseDate(), movie.getRuntimeMinutes());
    }
}
