package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.dto.MovieResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Persistence operations required by the shared movie service. */
public interface MovieRepository {

    MovieResponse create(MovieRequest request);

    Optional<MovieResponse> findById(int movieId);

    Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable);

    Optional<MovieResponse> update(int movieId, MovieRequest request);

    boolean delete(int movieId);

    List<Map<String, Object>> findMoviesByGenre(String genre);

    double averageRating(int movieId);

    List<Map<String, Object>> movieDetails(int movieId);

    List<Map<String, Object>> ratingsOverview();
}
