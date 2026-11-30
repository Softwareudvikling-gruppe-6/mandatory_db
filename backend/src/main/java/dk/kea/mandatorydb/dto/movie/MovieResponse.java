package dk.kea.mandatorydb.dto.movie;

import java.time.LocalDate;

public record MovieResponse(Integer movieId, String title, String description, LocalDate releaseDate, Integer runtimeMinutes) {
}
