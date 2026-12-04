package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.neo4j.driver.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Updates only set the four fields of MovieRequest, so the money, genres, crew and film relations from
 * the migrator are kept.
 */
@Repository
@Profile("neo4j")
public class Neo4jMovieRepository implements MovieRepository {

    static final String CHANGED_BY = "app@backend-neo4j";

    private static final String MOVIE_FIELDS = "m.movieId AS movieId, m.title AS title, m.description AS description, "
            + "m.releaseDate AS releaseDate, m.runtimeMinutes AS runtimeMinutes";
    private static final String FILTER = """
            MATCH (m:Movie)
            WHERE ($title IS NULL OR toLower(m.title) CONTAINS toLower($title))
              AND ($start IS NULL OR (m.releaseDate >= $start AND m.releaseDate <= $end))
            """;

    private final Neo4jSupport neo4j;
    private final JsonMapper json;

    public Neo4jMovieRepository(Neo4jSupport neo4j, JsonMapper json) {
        this.neo4j = neo4j;
        this.json = json;
    }

    @Override
    public MovieResponse create(MovieRequest request) {
        return neo4j.write(tx -> {
            long movieId = neo4j.nextId(tx, Sequence.MOVIE);
            // A null value leaves the property out, which is how the migrator stores NULL.
            Record movie = tx.run("CREATE (m:Movie {movieId: $id, title: $title, description: $description, "
                            + "releaseDate: $releaseDate, runtimeMinutes: $runtimeMinutes}) RETURN " + MOVIE_FIELDS,
                    params("id", movieId, "title", request.title().trim(), "description", request.description(),
                            "releaseDate", request.releaseDate(), "runtimeMinutes", request.runtimeMinutes())).single();
            audit(tx, movieId, "INSERT", null, snapshot(tx, movieId));
            return toResponse(movie);
        });
    }

    @Override
    public Optional<MovieResponse> findById(int movieId) {
        return neo4j.read(tx -> tx.run("MATCH (m:Movie {movieId: $id}) RETURN " + MOVIE_FIELDS, Map.of("id", movieId))
                .list(Neo4jMovieRepository::toResponse)).stream().findFirst();
    }

    @Override
    public Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable) {
        boolean hasTitle = title != null && !title.isBlank();
        var params = params("title", hasTitle ? title.trim() : null,
                "start", year == null ? null : LocalDate.of(year, 1, 1),
                "end", year == null ? null : LocalDate.of(year, 12, 31),
                "skip", pageable.getOffset(), "limit", pageable.getPageSize());
        return neo4j.read(tx -> {
            long total = tx.run(FILTER + "RETURN count(m) AS total", params).single().get("total").asLong();
            List<MovieResponse> movies = tx.run(FILTER + "RETURN " + MOVIE_FIELDS + " ORDER BY "
                    + orderBy(pageable.getSort()) + " SKIP $skip LIMIT $limit", params)
                    .list(Neo4jMovieRepository::toResponse);
            return new PageImpl<>(movies, pageable, total);
        });
    }

    private static String orderBy(Sort sort) {
        var terms = new ArrayList<String>();
        for (Sort.Order order : sort) {
            String property = switch (order.getProperty()) {
                case "title" -> "toLower(m.title)";
                case "releaseDate" -> "m.releaseDate";
                case "runtimeMinutes" -> "m.runtimeMinutes";
                case "movieId" -> "m.movieId";
                default -> throw new IllegalArgumentException("Unsupported sort field " + order.getProperty());
            };
            terms.add(property + (order.isAscending() ? " ASC" : " DESC"));
        }
        return String.join(", ", terms);
    }

    @Override
    public Optional<MovieResponse> update(int movieId, MovieRequest request) {
        return neo4j.write(tx -> {
            String before = snapshot(tx, movieId);
            if (before == null) {
                return Optional.empty();
            }
            Record movie = tx.run("MATCH (m:Movie {movieId: $id}) "
                    + "SET m.title = $title, m.description = $description, "
                    + "m.releaseDate = $releaseDate, m.runtimeMinutes = $runtimeMinutes RETURN " + MOVIE_FIELDS,
                    params("id", movieId, "title", request.title().trim(), "description", request.description(),
                            "releaseDate", request.releaseDate(), "runtimeMinutes", request.runtimeMinutes())).single();
            String after = snapshot(tx, movieId);
            // Like the MySQL trigger, an update that changes nothing is not audited.
            if (!before.equals(after)) {
                audit(tx, movieId, "UPDATE", before, after);
            }
            return Optional.of(toResponse(movie));
        });
    }

    /**
     * Deletes the movie with its Review, Casting and AwardNomination nodes, which only exist for this
     * movie. DETACH DELETE removes all relationships, such as ratings and watchlist entries.
     */
    @Override
    public boolean delete(int movieId) {
        return neo4j.write(tx -> {
            String before = snapshot(tx, movieId);
            if (before == null) {
                return false;
            }
            tx.run("""
                    MATCH (m:Movie {movieId: $id})
                    OPTIONAL MATCH (review:Review)-[:REVIEWS]->(m)
                    OPTIONAL MATCH (casting:Casting)-[:IN_MOVIE]->(m)
                    OPTIONAL MATCH (nomination:AwardNomination)-[:NOMINATED_MOVIE]->(m)
                    WITH m, collect(DISTINCT review) + collect(DISTINCT casting) + collect(DISTINCT nomination) AS owned
                    FOREACH (node IN owned | DETACH DELETE node)
                    DETACH DELETE m
                    """, Map.of("id", movieId)).consume();
            audit(tx, movieId, "DELETE", before, null);
            return true;
        });
    }

    /** Uses the same JSON keys as the audit rows in MySQL. */
    private String snapshot(TransactionContext tx, long movieId) {
        var rows = tx.run("""
                MATCH (m:Movie {movieId: $id})
                OPTIONAL MATCH (m)-[:PART_OF]->(f:Franchise)
                RETURN m, f.franchiseId AS franchiseId
                """, Map.of("id", movieId)).list();
        if (rows.isEmpty()) {
            return null;
        }
        var movie = rows.getFirst().get("m");
        var data = new LinkedHashMap<String, Object>();
        data.put("title", movie.get("title").asObject());
        data.put("original_title", movie.get("originalTitle").asObject());
        data.put("description", movie.get("description").asObject());
        data.put("release_date", movie.get("releaseDate").isNull() ? null : movie.get("releaseDate").asLocalDate().toString());
        data.put("runtime_minutes", movie.get("runtimeMinutes").asObject());
        data.put("age_rating", movie.get("ageRating").asObject());
        data.put("budget", amount(movie.get("budgetMinorUnits")));
        data.put("revenue", amount(movie.get("revenueMinorUnits")));
        data.put("franchise_id", rows.getFirst().get("franchiseId").asObject());
        return json.writeValueAsString(data);
    }

    /**
     * MySQL writes audit rows with triggers. Here the audit node is written in the same transaction as
     * the change.
     */
    private void audit(TransactionContext tx, long movieId, String action, String before, String after) {
        long auditId = neo4j.nextId(tx, Sequence.MOVIE_AUDIT);
        tx.run("""
                CREATE (:MovieAudit {auditId: $auditId, movieId: $movieId, actionType: $action,
                    changedBy: $changedBy, changedAt: $changedAt, oldDataJson: $before, newDataJson: $after})
                """, params("auditId", auditId, "movieId", movieId, "action", action, "changedBy", CHANGED_BY,
                "changedAt", Neo4jSupport.now(), "before", before, "after", after)).consume();
    }

    @Override
    public List<MovieGenreResponse> findMoviesByGenre(String genre, int size, long offset) {
        return neo4j.read(tx -> tx.run("""
                MATCH (g:Genre) WHERE toLower(g.name) = toLower($genre)
                MATCH (m:Movie)-[:IN_GENRE]->(g)
                RETURN m.movieId AS movieId, m.title AS title, m.releaseDate AS releaseDate, g.name AS genre
                ORDER BY m.releaseDate, m.movieId
                SKIP $offset LIMIT $size
                """, Map.of("genre", genre, "offset", offset, "size", size))
                .list(row -> new MovieGenreResponse(row.get("movieId").asInt(), row.get("title").asString(),
                        date(row.get("releaseDate")), row.get("genre").asString())));
    }

    @Override
    public double averageRating(int movieId) {
        return neo4j.read(tx -> {
            var rows = tx.run("MATCH (m:Movie {movieId: $id}) OPTIONAL MATCH (:AppUser)-[r:RATED]->(m) "
                    + "RETURN avg(r.score) AS average", Map.of("id", movieId)).list();
            BigDecimal average = rows.isEmpty() ? null : rounded(rows.getFirst().get("average"));
            return average == null ? 0.0 : average.doubleValue();
        });
    }

    @Override
    public List<MovieDetailsResponse> movieDetails(int movieId) {
        return neo4j.read(tx -> tx.run("""
                MATCH (m:Movie {movieId: $id})
                OPTIONAL MATCH (:AppUser)-[r:RATED]->(m)
                RETURN m.movieId AS movieId, m.title AS title, m.originalTitle AS originalTitle,
                       m.description AS description, m.releaseDate AS releaseDate,
                       m.runtimeMinutes AS runtimeMinutes, m.ageRating AS ageRating,
                       m.budgetMinorUnits AS budget, m.revenueMinorUnits AS revenue,
                       count(r) AS count, avg(r.score) AS average
                """, Map.of("id", movieId))
                .list(row -> {
                    BigDecimal average = rounded(row.get("average"));
                    return new MovieDetailsResponse(row.get("movieId").asInt(), row.get("title").asString(),
                            Neo4jSupport.string(row, "originalTitle"), Neo4jSupport.string(row, "description"),
                            date(row.get("releaseDate")), Neo4jSupport.integer(row, "runtimeMinutes"),
                            Neo4jSupport.string(row, "ageRating"), amount(row.get("budget")), amount(row.get("revenue")),
                            average == null ? BigDecimal.valueOf(0, 1) : average, row.get("count").asLong());
                }));
    }

    /** Counterpart of the MovieRatings view in MySQL. */
    @Override
    public List<MovieRatingResponse> ratingsOverview(int size, long offset) {
        return neo4j.read(tx -> tx.run("""
                MATCH (m:Movie)
                WITH m ORDER BY m.movieId SKIP $offset LIMIT $size
                OPTIONAL MATCH (:AppUser)-[r:RATED]->(m)
                RETURN m.movieId AS movieId, m.title AS title, count(r) AS count, avg(r.score) AS average
                ORDER BY movieId
                """, Map.of("offset", offset, "size", size))
                .list(row -> new MovieRatingResponse(row.get("movieId").asInt(), row.get("title").asString(),
                        rounded(row.get("average")), row.get("count").asLong())));
    }

    private static BigDecimal rounded(Value average) {
        return average.isNull() ? null : BigDecimal.valueOf(average.asDouble()).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal amount(Value minorUnits) {
        return minorUnits.isNull() ? null : BigDecimal.valueOf(minorUnits.asLong(), 2);
    }

    private static LocalDate date(Value value) {
        return value.isNull() ? null : value.asLocalDate();
    }

    private static MovieResponse toResponse(Record row) {
        return new MovieResponse(row.get("movieId").asInt(), row.get("title").asString(),
                Neo4jSupport.string(row, "description"), date(row.get("releaseDate")),
                Neo4jSupport.integer(row, "runtimeMinutes"));
    }
}
