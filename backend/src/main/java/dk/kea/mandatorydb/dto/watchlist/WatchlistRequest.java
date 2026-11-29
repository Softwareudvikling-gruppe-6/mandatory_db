package dk.kea.mandatorydb.dto.watchlist;

public record WatchlistRequest(String name, String description, Boolean isPublic) {
}
