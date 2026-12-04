package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

/**
 * The collation on MovieDocument applies to every query here, so titles are sorted without regard to
 * case.
 */
public interface MongoMovieDbRepository extends MongoRepository<MovieDocument, Integer> {

    /** Spring Data escapes the title, so user input is never read as a regular expression. */
    Page<MovieDocument> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    /** releaseDate is stored as an ISO string, so a string range selects one year. */
    @Query("{ 'releaseDate': { '$gte': ?0, '$lte': ?1 } }")
    Page<MovieDocument> findByReleaseDateBetween(String start, String end, Pageable pageable);

    @Query("{ 'title': { '$regex': ?0, '$options': 'i' }, 'releaseDate': { '$gte': ?1, '$lte': ?2 } }")
    Page<MovieDocument> findByTitleRegexAndReleaseDateBetween(String quotedTitle, String start, String end,
                                                               Pageable pageable);
}
