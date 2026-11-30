package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.dto.rating.AverageRatingResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.service.MovieService;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/movies")
public final class MovieController {

    private final MovieService movieService;

    public MovieController(final MovieService movieService) {
        this.movieService = movieService;
    }

    @GetMapping("/{id}/average-rating")
    public AverageRatingResponse getAverageRating(@PathVariable final int id) {
        return movieService.getAverageRating(id);
    }

    @GetMapping("/{id}/details")
    public List<MovieDetailsResponse> getMovieDetails(@PathVariable final int id) {
        return movieService.getMovieDetails(id);
    }

    @GetMapping("/genre/{genre}")
    public List<MovieGenreResponse> getMoviesByGenre(@PathVariable final String genre, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return movieService.getMoviesByGenre(genre, page, size);
    }

    @GetMapping("/ratings")
    public List<MovieRatingResponse> getMovieRatings(@RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return movieService.getMovieRatings(page, size);
    }

    @GetMapping
    public Page<MovieResponse> getMovies(@RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size, @RequestParam(required = false) final String title, @RequestParam(required = false) final Integer year, @RequestParam(defaultValue = "title") final String sortBy, @RequestParam(defaultValue = "asc") final String direction) {
        return movieService.getMovies(page, size, title, year, sortBy, direction);
    }

    @GetMapping("/{movieId}")
    public MovieResponse getMovie(@PathVariable final int movieId) {
        return movieService.getMovie(movieId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse createMovie(@RequestBody final MovieRequest movieRequest) {
        return movieService.createMovie(movieRequest);
    }

    @PutMapping("/{movieId}")
    public MovieResponse updateMovie(@PathVariable final int movieId, @RequestBody final MovieRequest movieRequest) {
        return movieService.updateMovie(movieId, movieRequest);
    }

    @DeleteMapping("/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMovie(@PathVariable final int movieId) {
        movieService.deleteMovie(movieId);
    }
}
