package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.neo4j.Neo4jNumericIdAllocator;
import dk.kea.mandatorydb.neo4j.model.MovieNode;
import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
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
    public List<MovieGenreResponse> findMoviesByGenre(String genre, int size, long offset) {
        return movieRepository.findMoviesByGenre(genre, size, offset).stream()
                .map(movie -> new MovieGenreResponse(
                        movie.getMovieId(), movie.getTitle(), movie.getReleaseDate(), genre))
                .toList();
    }

    @Override
    public double averageRating(int movieId) {
        Map<String, Object> result = ratingsForMovie(movieId);
        return roundedAverage(result.get("average_rating")).doubleValue();
    }

    @Override
    public List<MovieDetailsResponse> movieDetails(int movieId) {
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
    public List<MovieRatingResponse> ratingsOverview(int size, long offset) {
        return neo4jClient.query("""
                MATCH (movie:Movie)
                OPTIONAL MATCH (:User)-[rating:RATED]->(movie)
                RETURN movie.movieId AS movie_id, movie.title AS title,
                       avg(rating.score) AS average_rating, count(rating) AS number_of_ratings
                ORDER BY movie_id SKIP $offset LIMIT $size
                """)
                .bind(offset).to("offset").bind(size).to("size")
                .fetch().all().stream()
                .map(result -> new MovieRatingResponse(Math.toIntExact((Long) result.get("movie_id")),
                        (String) result.get("title"), exactAverage(result.get("average_rating")),
                        (Long) result.get("number_of_ratings")))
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

    private MovieDetailsResponse toDetailsRow(Map<String, Object> result) {
        Long runtime = (Long) result.get("runtime_minutes");
        return new MovieDetailsResponse(Math.toIntExact((Long) result.get("movie_id")),
                (String) result.get("title"), (String) result.get("original_title"),
                (String) result.get("description"), (LocalDate) result.get("release_date"),
                runtime == null ? null : Math.toIntExact(runtime), (String) result.get("age_rating"),
                centsToAmount(result.get("budget_cents")), centsToAmount(result.get("revenue_cents")),
                roundedAverage(result.get("average_rating")), (Long) result.get("number_of_ratings"));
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
