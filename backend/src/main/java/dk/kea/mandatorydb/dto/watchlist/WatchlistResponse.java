package dk.kea.mandatorydb.dto.watchlist;

import java.time.LocalDateTime;
import java.util.List;

public record WatchlistResponse(
        Integer watchlistId,
        String name,
        String description,
        Boolean isPublic,
        LocalDateTime createdAt,
        List<WatchlistMovieResponse> movies) {
}
