package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.service.WatchlistService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/watchlists")
public class WatchlistController {
    private final WatchlistService watchlistService;

    public WatchlistController(WatchlistService watchlistService) {
        this.watchlistService = watchlistService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WatchlistResponse createWatchlist(@RequestBody WatchlistRequest request, Authentication authentication) {
        return watchlistService.createWatchlist(CurrentUser.id(authentication), request);
    }

    @GetMapping
    public List<WatchlistResponse> getMyWatchlists(final Authentication authentication, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return watchlistService.getMyWatchlists(CurrentUser.id(authentication), page, size);
    }

    @GetMapping("/{watchlistId}")
    public WatchlistResponse getWatchlist(@PathVariable final int watchlistId, final Authentication authentication, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        Integer userId = CurrentUser.idOrNull(authentication);
        return watchlistService.getWatchlist(watchlistId, userId, page, size);
    }

    @PutMapping("/{watchlistId}")
    public WatchlistResponse updateWatchlist(@PathVariable int watchlistId, @RequestBody WatchlistRequest request, Authentication authentication) {
        return watchlistService.updateWatchlist(watchlistId, CurrentUser.id(authentication), request);
    }

    @DeleteMapping("/{watchlistId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWatchlist(@PathVariable int watchlistId, Authentication authentication) {
        watchlistService.deleteWatchlist(watchlistId, CurrentUser.id(authentication));
    }

    @PutMapping("/{watchlistId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMovie(@PathVariable int watchlistId, @PathVariable int movieId, Authentication authentication) {
        watchlistService.addMovie(watchlistId, movieId, CurrentUser.id(authentication));
    }

    @DeleteMapping("/{watchlistId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMovie(@PathVariable int watchlistId, @PathVariable int movieId, Authentication authentication) {
        watchlistService.removeMovie(watchlistId, movieId, CurrentUser.id(authentication));
    }
}
