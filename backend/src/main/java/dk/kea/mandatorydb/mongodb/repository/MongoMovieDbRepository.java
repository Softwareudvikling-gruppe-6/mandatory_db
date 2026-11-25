package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

public interface MongoMovieDbRepository extends MongoRepository<MovieDocument, String> {

    Optional<MovieDocument> findByMovieId(int movieId);

    MovieDocument findFirstByOrderByMovieIdDesc();

    Page<MovieDocument> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    @Query("{ 'releaseDate': { '$gte': ?0, '$lte': ?1 } }")
    Page<MovieDocument> findByReleaseDateBetween(LocalDate start, LocalDate end, Pageable pageable);

    @Query("{ 'title': { '$regex': ?0, '$options': 'i' }, 'releaseDate': { '$gte': ?1, '$lte': ?2 } }")
    Page<MovieDocument> findByTitleContainingIgnoreCaseAndReleaseDateBetween(
            String title, LocalDate start, LocalDate end, Pageable pageable);

    List<MovieDocument> findByGenresContainingOrderByReleaseDateAscMovieIdAsc(String genre, Pageable pageable);
}
