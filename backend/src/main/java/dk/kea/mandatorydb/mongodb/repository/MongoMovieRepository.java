package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.MongoNumericIdAllocator;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;


import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.dto.MovieResponse;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoMovieRepository implements MovieRepository {

    private final MongoMovieDbRepository movieRepository;
    private final MongoNumericIdAllocator idAllocator;
    private final MongoTemplate mongoTemplate;

    public MongoMovieRepository(
            MongoMovieDbRepository movieRepository,
            MongoNumericIdAllocator idAllocator,
            MongoTemplate mongoTemplate) {
        this.movieRepository = movieRepository;
        this.idAllocator = idAllocator;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public MovieResponse create(MovieRequest request) {
        MovieDocument movie = new MovieDocument();
        MovieDocument highest = movieRepository.findFirstByOrderByMovieIdDesc();
        int maxId = highest == null || highest.getMovieId() == null ? 0 : highest.getMovieId();
        movie.setMovieId(idAllocator.next("movie", maxId));
        applyEditableFields(movie, request);
        return toMovieResponse(movieRepository.save(movie));
    }

    @Override
    public Optional<MovieResponse> findById(int movieId) {
        return movieRepository.findByMovieId(movieId).map(MongoMovieRepository::toMovieResponse);
    }

    @Override
    public Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable) {
        boolean hasTitle = title != null && !title.isBlank();
        LocalDate start = year == null ? null : LocalDate.of(year, 1, 1);
        LocalDate end = year == null ? null : LocalDate.of(year, 12, 31);
        Page<MovieDocument> movies;

        if (hasTitle && year != null) {
            movies = movieRepository.findByTitleContainingIgnoreCaseAndReleaseDateBetween(
                    Pattern.quote(title.trim()), start, end, pageable);
        } else if (hasTitle) {
            movies = movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        } else if (year != null) {
            movies = movieRepository.findByReleaseDateBetween(start, end, pageable);
        } else {
            movies = movieRepository.findAll(pageable);
        }

        return movies.map(MongoMovieRepository::toMovieResponse);
    }

    @Override
    public Optional<MovieResponse> update(int movieId, MovieRequest request) {
        Update update = new Update()
                .set("title", request.title().trim())
                .set("description", request.description())
                .set("releaseDate", request.releaseDate())
                .set("runtimeMinutes", request.runtimeMinutes());
        var result = mongoTemplate.updateFirst(
                Query.query(Criteria.where("movieId").is(movieId)), update, MovieDocument.class);
        return result.getMatchedCount() == 0
                ? Optional.empty()
                : movieRepository.findByMovieId(movieId).map(MongoMovieRepository::toMovieResponse);
    }

    @Override
    public boolean delete(int movieId) {
        Optional<MovieDocument> movie = movieRepository.findByMovieId(movieId);
        movie.ifPresent(movieRepository::delete);
        return movie.isPresent();
    }

    @Override
    public List<Map<String, Object>> findMoviesByGenre(String genre) {
        return movieRepository.findByGenresContainingOrderByReleaseDateAsc(genre).stream()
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
        MovieDocument movie = movieRepository.findByMovieId(movieId).orElse(null);
        return roundedAverage(movie).doubleValue();
    }

    @Override
    public List<Map<String, Object>> movieDetails(int movieId) {
        return movieRepository.findByMovieId(movieId).map(movie -> {
            List<Map<String, Object>> result = new java.util.ArrayList<>();
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("movie_id", movie.getMovieId());
            row.put("title", movie.getTitle());
            row.put("original_title", movie.getOriginalTitle());
            row.put("description", movie.getDescription());
            row.put("release_date", movie.getReleaseDate());
            row.put("runtime_minutes", movie.getRuntimeMinutes());
            row.put("age_rating", movie.getAgeRating());
            row.put("budget", movie.getBudget());
            row.put("revenue", movie.getRevenue());
            row.put("average_rating", roundedAverage(movie));
            row.put("number_of_ratings", ratingCount(movie));
            result.add(row);
            return result;
        }).orElseGet(List::of);
    }

    @Override
    public List<Map<String, Object>> ratingsOverview() {
        AggregationOperation projectRatings = context -> new Document("$project", new Document("_id", 0)
                .append("movie_id", "$movieId")
                .append("title", "$title")
                .append("ratings", new Document("$ifNull", Arrays.asList("$ratings", List.of())))
                .append("number_of_ratings", new Document("$size", new Document("$ifNull", Arrays.asList("$ratings", List.of())))));
        AggregationOperation calculateAverage = context -> new Document("$project", new Document("_id", 0)
                .append("movie_id", 1)
                .append("title", 1)
                .append("number_of_ratings", 1)
                .append("average_rating", new Document("$cond", Arrays.asList(
                        new Document("$eq", List.of("$number_of_ratings", 0)),
                        null,
                        new Document("$avg", "$ratings.score")))));

        return mongoTemplate.aggregate(
                        Aggregation.newAggregation(projectRatings, calculateAverage),
                        "movies",
                        Document.class)
                .getMappedResults().stream().map(result -> {
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("movie_id", result.get("movie_id"));
            row.put("title", result.get("title"));
            row.put("average_rating", toBigDecimal(result.get("average_rating")));
            row.put("number_of_ratings", result.get("number_of_ratings"));
            return row;
        }).toList();
    }

    private static void applyEditableFields(MovieDocument movie, MovieRequest request) {
        movie.setTitle(request.title().trim());
        movie.setDescription(request.description());
        movie.setReleaseDate(request.releaseDate());
        movie.setRuntimeMinutes(request.runtimeMinutes());
    }

    private static MovieResponse toMovieResponse(MovieDocument movie) {
        return new MovieResponse(movie.getMovieId(), movie.getTitle(), movie.getDescription(),
                movie.getReleaseDate(), movie.getRuntimeMinutes());
    }

    private static int ratingCount(MovieDocument movie) {
        return movie == null || movie.getRatings() == null ? 0 : movie.getRatings().size();
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value instanceof Decimal128 decimal) {
            return decimal.bigDecimalValue();
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        return null;
    }

    private static BigDecimal exactAverage(MovieDocument movie) {
        if (ratingCount(movie) == 0) {
            return null;
        }
        BigDecimal sum = movie.getRatings().stream()
                .map(MovieDocument.EmbeddedRating::score)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(ratingCount(movie)), MathContext.DECIMAL64).stripTrailingZeros();
    }

    private static BigDecimal roundedAverage(MovieDocument movie) {
        BigDecimal average = exactAverage(movie);
        return average == null ? BigDecimal.ZERO.setScale(1)
                : average.setScale(1, RoundingMode.HALF_UP);
    }
}
