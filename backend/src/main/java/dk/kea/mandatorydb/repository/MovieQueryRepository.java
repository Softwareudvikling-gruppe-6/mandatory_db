package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class MovieQueryRepository {

    private static final String MOVIE_ID = "movie_id";
    private static final String TITLE = "title";

    private final JdbcTemplate jdbc;

    public MovieQueryRepository(final JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Double getAverageRating(final int movieId) {
        return jdbc.queryForObject(
                "SELECT GetAverageRating(?)",
                Double.class,
                movieId
        );
    }

    public List<MovieDetailsResponse> getMovieDetails(final int movieId) {
        return jdbc.query(
                "CALL GetMovieDetails(?)",
                (rs, rowNum) -> new MovieDetailsResponse(
                        rs.getObject(MOVIE_ID, Integer.class),
                        rs.getString(TITLE),
                        rs.getString("original_title"),
                        rs.getString("description"),
                        rs.getObject("release_date", LocalDate.class),
                        rs.getObject("runtime_minutes", Integer.class),
                        rs.getString("age_rating"),
                        rs.getBigDecimal("budget"),
                        rs.getBigDecimal("revenue"),
                        rs.getBigDecimal("average_rating"),
                        rs.getLong("number_of_ratings")
                ),
                movieId
        );
    }

    public List<MovieGenreResponse> getMoviesByGenre(final String genre, final int size, final long offset) {
        return jdbc.query(
                "CALL GetMoviesByGenrePage(?, ?, ?)",
                (rs, rowNum) -> new MovieGenreResponse(
                        rs.getObject(MOVIE_ID, Integer.class),
                        rs.getString(TITLE),
                        rs.getObject("release_date", LocalDate.class),
                        rs.getString("genre")
                ),
                genre, size, offset
        );
    }

    public List<MovieRatingResponse> getMovieRatings(final int size, final long offset) {
        return jdbc.query(
                "SELECT movie_id, title, average_rating, number_of_ratings FROM MovieRatings ORDER BY movie_id LIMIT ? OFFSET ?",
                (rs, rowNum) -> new MovieRatingResponse(
                        rs.getObject(MOVIE_ID, Integer.class),
                        rs.getString(TITLE),
                        rs.getBigDecimal("average_rating"),
                        rs.getLong("number_of_ratings")
                ),
                size, offset
        );
    }
}
