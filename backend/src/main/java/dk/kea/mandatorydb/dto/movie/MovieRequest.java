package dk.kea.mandatorydb.dto.movie;

import java.time.LocalDate;

public record MovieRequest(String title, String description, LocalDate releaseDate, Integer runtimeMinutes) {
}
