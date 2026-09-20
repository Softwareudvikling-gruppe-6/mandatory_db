package dk.kea.mandatorydb;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/movies")
public class MovieController {

    private final JdbcTemplate jdbc;

    public MovieController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/{id}/average-rating")
    public Double getAverageRating(@PathVariable int id) {
        return jdbc.queryForObject(
            "SELECT GetAverageRating(?)",
            Double.class,
            id
        );
    }

    @GetMapping("/{id}/details")
    public List<Map<String, Object>> getMovieDetails(@PathVariable int id) {
        return jdbc.queryForList(
            "CALL GetMovieDetails(?)",
            id
        );
    }

    @GetMapping("/genre/{genre}")
    public List<Map<String, Object>> getMoviesByGenre(@PathVariable String genre) {
        return jdbc.queryForList(
            "CALL GetMoviesByGenre(?)",
            genre
        );
    }

    @GetMapping("/ratings")
    public List<Map<String, Object>> getMovieRatings() {
        return jdbc.queryForList(
            "SELECT * FROM MovieRatings"
        );
    }
}