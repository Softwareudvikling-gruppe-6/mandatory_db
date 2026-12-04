package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.rating.AverageRatingResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MovieService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("movieId", "title", "releaseDate", "runtimeMinutes");

    private final MovieRepository movieRepository;

    public MovieService(final MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    public AverageRatingResponse getAverageRating(final int movieId) {
        validateMovieId(movieId);
        return new AverageRatingResponse(movieRepository.averageRating(movieId));
    }

    public List<MovieDetailsResponse> getMovieDetails(final int movieId) {
        validateMovieId(movieId);
        return movieRepository.movieDetails(movieId);
    }

    public List<MovieGenreResponse> getMoviesByGenre(final String genre, final int page, final int size) {
        if (genre == null || genre.isBlank() || genre.trim().length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Genre must contain between 1 and 50 characters");
        }
        return movieRepository.findMoviesByGenre(genre.trim(), size, getPageOffset(page, size));
    }

    public List<MovieRatingResponse> getMovieRatings(final int page, final int size) {
        return movieRepository.ratingsOverview(size, getPageOffset(page, size));
    }

    public MovieResponse createMovie(final MovieRequest movieRequest) {
        validateMovieRequest(movieRequest);
        return movieRepository.create(movieRequest);
    }

    public MovieResponse getMovie(final int movieId) {
        validateMovieId(movieId);
        return movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
    }

    public Page<MovieResponse> getMovies(
            final int page,
            final int size,
            final String title,
            final Integer year,
            final String sortBy,
            final String direction) {
        validateMovieQuery(page, size, year, sortBy, direction);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.fromString(direction), sortBy).and(Sort.by("movieId")));
        return movieRepository.findMovies(title, year, pageable);
    }

    public MovieResponse updateMovie(final int movieId, final MovieRequest movieRequest) {
        validateMovieRequest(movieRequest);
        validateMovieId(movieId);
        return movieRepository.update(movieId, movieRequest)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
    }

    public void deleteMovie(final int movieId) {
        validateMovieId(movieId);
        if (!movieRepository.delete(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
    }

    private static void validateMovieQuery(final int page, final int size, final Integer year, final String sortBy, final String direction) {
        getPageOffset(page, size);
        if (year != null && (year < 1 || year > 9999)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid release year");
        } else if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sorting field");
        } else if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sorting direction must be asc or desc");
        }
    }

    private static long getPageOffset(final int page, final int size) {
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be 0 or greater");
        }
        if (size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Size must be between 1 and 100");
        }
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page offset is too large");
        }
        return (long) page * size;
    }

    private static void validateMovieId(final int movieId) {
        if (movieId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie ID must be positive");
        }
    }

    private static void validateMovieRequest(final MovieRequest movieRequest) {
        if (movieRequest == null || movieRequest.title() == null || movieRequest.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie title cannot be empty");
        } else if (movieRequest.title().trim().length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie title cannot exceed 200 characters");
        } else if (movieRequest.runtimeMinutes() != null && movieRequest.runtimeMinutes() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie runtime must be positive");
        }
    }
}
