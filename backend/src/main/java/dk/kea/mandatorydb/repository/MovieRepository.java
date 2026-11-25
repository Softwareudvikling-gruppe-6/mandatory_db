package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import java.util.List;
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

    List<MovieGenreResponse> findMoviesByGenre(String genre, int size, long offset);

    double averageRating(int movieId);

    List<MovieDetailsResponse> movieDetails(int movieId);

    List<MovieRatingResponse> ratingsOverview(int size, long offset);
}
