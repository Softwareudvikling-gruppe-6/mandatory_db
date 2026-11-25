package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.neo4j.Neo4jNumericIdAllocator;
import dk.kea.mandatorydb.neo4j.model.MovieNode;


import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.dto.MovieResponse;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jMovieRepository implements MovieRepository {

    private final Neo4jMovieDbRepository movieRepository;
    private final Neo4jClient neo4jClient;
    private final Neo4jNumericIdAllocator idAllocator;

    public Neo4jMovieRepository(
            Neo4jMovieDbRepository movieRepository,
            Neo4jClient neo4jClient,
            Neo4jNumericIdAllocator idAllocator) {
        this.movieRepository = movieRepository;
        this.neo4jClient = neo4jClient;
        this.idAllocator = idAllocator;
    }

    @Override
    public MovieResponse create(MovieRequest request) {
        MovieNode movie = new MovieNode();
        movie.setMovieId(idAllocator.next("movie", "Movie", "movieId"));
        applyEditableFields(movie, request);
        return toMovieResponse(movieRepository.save(movie));
    }

    @Override
    public Optional<MovieResponse> findById(int movieId) {
        return movieRepository.findById(movieId).map(Neo4jMovieRepository::toMovieResponse);
    }

    @Override
    public Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable) {
        boolean hasTitle = title != null && !title.isBlank();
        LocalDate start = year == null ? null : LocalDate.of(year, 1, 1);
        LocalDate end = year == null ? null : LocalDate.of(year, 12, 31);
        Page<MovieNode> movies;

        if (hasTitle && year != null) {
            movies = movieRepository.findByTitleContainingIgnoreCaseAndReleaseDateBetween(
                    title.trim(), start, end, pageable);
        } else if (hasTitle) {
            movies = movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        } else if (year != null) {
            movies = movieRepository.findByReleaseDateBetween(start, end, pageable);
        } else {
            movies = movieRepository.findAll(pageable);
        }
        return movies.map(Neo4jMovieRepository::toMovieResponse);
    }

    @Override
    public Optional<MovieResponse> update(int movieId, MovieRequest request) {
        boolean updated = neo4jClient.query("""
                MATCH (movie:Movie {movieId: $movieId})
                SET movie.title = $title,
                    movie.description = $description,
                    movie.releaseDate = $releaseDate,
                    movie.runtimeMinutes = $runtimeMinutes
                RETURN movie.movieId AS movieId
                """)
                .bind(movieId).to("movieId")
                .bind(request.title().trim()).to("title")
                .bind(request.description()).to("description")
                .bind(request.releaseDate()).to("releaseDate")
                .bind(request.runtimeMinutes()).to("runtimeMinutes")
                .fetch().one().isPresent();
        return updated ? movieRepository.findById(movieId).map(Neo4jMovieRepository::toMovieResponse) : Optional.empty();
    }

    @Override
    public boolean delete(int movieId) {
        boolean exists = movieRepository.existsById(movieId);
        if (exists) {
            neo4jClient.query("MATCH (movie:Movie {movieId: $movieId}) DETACH DELETE movie")
                    .bind(movieId).to("movieId").run();
        }
        return exists;
    }

    @Override
    public List<Map<String, Object>> findMoviesByGenre(String genre) {
        return movieRepository.findMoviesByGenre(genre).stream()
                .map(movie -> {
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("movie_id", movie.getMovieId());
                    row.put("title", movie.getTitle());
                    row.put("release_date", movie.getReleaseDate());
                    row.put("genre", genre);
                    return row;
                })
                .toList();
    }

    @Override
    public double averageRating(int movieId) {
        Map<String, Object> result = ratingsForMovie(movieId);
        return roundedAverage(result.get("average_rating")).doubleValue();
    }

    @Override
    public List<Map<String, Object>> movieDetails(int movieId) {
        return neo4jClient.query("""
                MATCH (movie:Movie {movieId: $movieId})
                OPTIONAL MATCH (:User)-[rating:RATED]->(movie)
                RETURN movie.movieId AS movie_id,
                       movie.title AS title,
                       movie.originalTitle AS original_title,
                       movie.description AS description,
                       movie.releaseDate AS release_date,
                       movie.runtimeMinutes AS runtime_minutes,
                       movie.ageRating AS age_rating,
                       movie.budgetCents AS budget_cents,
                       movie.revenueCents AS revenue_cents,
                       avg(rating.score) AS average_rating,
                       count(rating) AS number_of_ratings
                """)
                .bind(movieId).to("movieId")
                .fetch().all().stream()
                .map(this::toDetailsRow)
                .toList();
    }

    @Override
    public List<Map<String, Object>> ratingsOverview() {
        return neo4jClient.query("""
                MATCH (movie:Movie)
                OPTIONAL MATCH (:User)-[rating:RATED]->(movie)
                RETURN movie.movieId AS movie_id, movie.title AS title,
                       avg(rating.score) AS average_rating, count(rating) AS number_of_ratings
                """)
                .fetch().all().stream()
                .map(result -> {
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("movie_id", result.get("movie_id"));
                    row.put("title", result.get("title"));
                    row.put("average_rating", exactAverage(result.get("average_rating")));
                    row.put("number_of_ratings", result.get("number_of_ratings"));
                    return row;
                })
                .toList();
    }

    private Map<String, Object> ratingsForMovie(int movieId) {
        return neo4jClient.query("""
                MATCH (movie:Movie {movieId: $movieId})
                OPTIONAL MATCH (:User)-[rating:RATED]->(movie)
                RETURN avg(rating.score) AS average_rating
                """)
                .bind(movieId).to("movieId")
                .fetch().one().orElse(Map.of());
    }

    private Map<String, Object> toDetailsRow(Map<String, Object> result) {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("movie_id", result.get("movie_id"));
        row.put("title", result.get("title"));
        row.put("original_title", result.get("original_title"));
        row.put("description", result.get("description"));
        row.put("release_date", result.get("release_date"));
        row.put("runtime_minutes", result.get("runtime_minutes"));
        row.put("age_rating", result.get("age_rating"));
        row.put("budget", centsToAmount(result.get("budget_cents")));
        row.put("revenue", centsToAmount(result.get("revenue_cents")));
        row.put("average_rating", roundedAverage(result.get("average_rating")));
        row.put("number_of_ratings", result.get("number_of_ratings"));
        return row;
    }

    private static void applyEditableFields(MovieNode movie, MovieRequest request) {
        movie.setTitle(request.title().trim());
        movie.setDescription(request.description());
        movie.setReleaseDate(request.releaseDate());
        movie.setRuntimeMinutes(request.runtimeMinutes());
    }

    private static BigDecimal centsToAmount(Object cents) {
        return cents instanceof Number value ? BigDecimal.valueOf(value.longValue(), 2) : null;
    }

    private static BigDecimal exactAverage(Object value) {
        return value instanceof Number number ? new BigDecimal(number.toString()).stripTrailingZeros() : null;
    }

    private static BigDecimal roundedAverage(Object value) {
        BigDecimal average = exactAverage(value);
        return average == null ? BigDecimal.ZERO.setScale(1) : average.setScale(1, RoundingMode.HALF_UP);
    }

    private static MovieResponse toMovieResponse(MovieNode movie) {
        return new MovieResponse(movie.getMovieId(), movie.getTitle(), movie.getDescription(),
                movie.getReleaseDate(), movie.getRuntimeMinutes());
    }
}
