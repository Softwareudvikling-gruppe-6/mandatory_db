package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.MovieRequest;
import dk.kea.mandatorydb.dto.MovieResponse;
import dk.kea.mandatorydb.service.MovieService;
import java.util.List;
import java.util.Map;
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

    public MovieController(MovieService movieService) {
        this.movieService = movieService;
    }

    @GetMapping("/genre/{genre}")
    public List<Map<String, Object>> getMoviesByGenre(@PathVariable String genre) {
        return movieService.findMoviesByGenre(genre);
    }

    @GetMapping
    public Page<MovieResponse> getMovies(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "title") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        return movieService.getMovies(page, size, title, year, sortBy, direction);
    }

    @GetMapping("/{movieId}")
    public MovieResponse getMovie(@PathVariable int movieId) {
        return movieService.getMovie(movieId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse createMovie(@RequestBody MovieRequest movieRequest) {
        return movieService.createMovie(movieRequest);
    }

    @PutMapping("/{movieId}")
    public MovieResponse updateMovie(@PathVariable int movieId, @RequestBody MovieRequest movieRequest) {
        return movieService.updateMovie(movieId, movieRequest);
    }

    @DeleteMapping("/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMovie(@PathVariable int movieId) {
        movieService.deleteMovie(movieId);
    }

    @GetMapping("/{id}/average-rating")
    public Double getAverageRating(@PathVariable int id) {
        return movieService.averageRating(id);
    }

    @GetMapping("/{id}/details")
    public List<Map<String, Object>> getMovieDetails(@PathVariable int id) {
        return movieService.movieDetails(id);
    }

    @GetMapping("/ratings")
    public List<Map<String, Object>> getMovieRatings() {
        return movieService.ratingsOverview();
    }
}
