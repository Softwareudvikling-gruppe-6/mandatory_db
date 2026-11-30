package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.rating.AverageRatingResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.repository.MovieRepository;
import dk.kea.mandatorydb.repository.MovieQueryRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
public class MovieService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("movieId", "title", "releaseDate", "runtimeMinutes");

    private final MovieRepository movieRepository;
    private final MovieQueryRepository movieQueryRepository;

    public MovieService(final MovieRepository movieRepository, final MovieQueryRepository movieQueryRepository) {
        this.movieRepository = movieRepository;
        this.movieQueryRepository = movieQueryRepository;
    }

    public AverageRatingResponse getAverageRating(final int movieId) {
        validateMovieId(movieId);
        return new AverageRatingResponse(movieQueryRepository.getAverageRating(movieId));
    }

    public List<MovieDetailsResponse> getMovieDetails(final int movieId) {
        validateMovieId(movieId);
        return movieQueryRepository.getMovieDetails(movieId);
    }

    public List<MovieGenreResponse> getMoviesByGenre(final String genre, final int page, final int size) {
        if (genre == null || genre.isBlank() || genre.trim().length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Genre must contain between 1 and 50 characters");
        }
        return movieQueryRepository.getMoviesByGenre(genre.trim(), size, getPageOffset(page, size));
    }

    public List<MovieRatingResponse> getMovieRatings(final int page, final int size) {
        return movieQueryRepository.getMovieRatings(size, getPageOffset(page, size));
    }

    @Transactional
    public MovieResponse createMovie(final MovieRequest movieRequest) {
        validateMovieRequest(movieRequest);
        final Movie movie = new Movie(movieRequest.title().trim(), movieRequest.description(), movieRequest.releaseDate(), movieRequest.runtimeMinutes());
        return toMovieResponse(movieRepository.save(movie));
    }

    public MovieResponse getMovie(final int movieId) {
        return toMovieResponse(findMovie(movieId));
    }

    public Page<MovieResponse> getMovies(final int page, final int size, final String title, final Integer year, final String sortBy, final String direction) {
        validateMovieQuery(page, size, year, sortBy, direction);

        final Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(direction), sortBy).and(Sort.by("movieId")));
        final boolean hasTitleFilter = title != null && !title.isBlank();
        final LocalDate startDate = year == null ? null : LocalDate.of(year, 1, 1);
        final LocalDate endDate = year == null ? null : LocalDate.of(year, 12, 31);
        final Page<Movie> movies;

        if (hasTitleFilter && year != null) {
            movies = movieRepository.findByTitleContainingIgnoreCaseAndReleaseDateBetween(title.trim(), startDate, endDate, pageable);
        } else if (hasTitleFilter) {
            movies = movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        } else if (year != null) {
            movies = movieRepository.findByReleaseDateBetween(startDate, endDate, pageable);
        } else {
            movies = movieRepository.findAll(pageable);
        }

        return movies.map(MovieService::toMovieResponse);
    }

    @Transactional
    public MovieResponse updateMovie(final int movieId, final MovieRequest movieRequest) {
        validateMovieRequest(movieRequest);
        final Movie movie = findMovie(movieId);
        movie.setTitle(movieRequest.title().trim());
        movie.setDescription(movieRequest.description());
        movie.setReleaseDate(movieRequest.releaseDate());
        movie.setRuntimeMinutes(movieRequest.runtimeMinutes());
        return toMovieResponse(movieRepository.save(movie));
    }

    @Transactional
    public void deleteMovie(final int movieId) {
        final Movie movie = findMovie(movieId);
        movieRepository.delete(movie);
    }

    private Movie findMovie(final int movieId) {
        validateMovieId(movieId);
        return movieRepository.findById(movieId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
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

    private static MovieResponse toMovieResponse(final Movie movie) {
        return new MovieResponse(movie.getMovieId(), movie.getTitle(), movie.getDescription(), movie.getReleaseDate(), movie.getRuntimeMinutes());
    }
}
