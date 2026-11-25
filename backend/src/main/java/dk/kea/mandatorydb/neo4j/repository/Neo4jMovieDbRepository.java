package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.neo4j.model.MovieNode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;

public interface Neo4jMovieDbRepository extends Neo4jRepository<MovieNode, Integer> {

    Page<MovieNode> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<MovieNode> findByReleaseDateBetween(LocalDate start, LocalDate end, Pageable pageable);

    Page<MovieNode> findByTitleContainingIgnoreCaseAndReleaseDateBetween(
            String title, LocalDate start, LocalDate end, Pageable pageable);

    @Query("MATCH (movie:Movie)-[:HAS_GENRE]->(genre:Genre {name: $genre}) "
            + "RETURN movie ORDER BY movie.releaseDate ASC, movie.movieId ASC SKIP $offset LIMIT $size")
    List<MovieNode> findMoviesByGenre(String genre, int size, long offset);
}
