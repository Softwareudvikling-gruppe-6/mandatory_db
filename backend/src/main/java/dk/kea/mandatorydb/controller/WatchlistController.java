package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.auth.UserResponse;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.service.WatchlistService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Profile("mysql")
@RequestMapping("/watchlists")
public class WatchlistController {
    private final WatchlistService watchlistService;

    public WatchlistController(WatchlistService watchlistService) {
        this.watchlistService = watchlistService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WatchlistResponse createWatchlist(@RequestBody WatchlistRequest request, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return watchlistService.createWatchlist(user.userId(), request);
    }

    @GetMapping
    public List<WatchlistResponse> getMyWatchlists(final Authentication authentication, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return watchlistService.getMyWatchlists(user.userId(), page, size);
    }

    @GetMapping("/{watchlistId}")
    public WatchlistResponse getWatchlist(@PathVariable final int watchlistId, final Authentication authentication, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        Integer userId = authentication != null && authentication.getPrincipal() instanceof UserResponse user
                ? user.userId() : null;
        return watchlistService.getWatchlist(watchlistId, userId, page, size);
    }

    @PutMapping("/{watchlistId}")
    public WatchlistResponse updateWatchlist(@PathVariable int watchlistId, @RequestBody WatchlistRequest request, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return watchlistService.updateWatchlist(watchlistId, user.userId(), request);
    }

    @DeleteMapping("/{watchlistId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWatchlist(@PathVariable int watchlistId, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        watchlistService.deleteWatchlist(watchlistId, user.userId());
    }

    @PutMapping("/{watchlistId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMovie(@PathVariable int watchlistId, @PathVariable int movieId, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        watchlistService.addMovie(watchlistId, movieId, user.userId());
    }

    @DeleteMapping("/{watchlistId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMovie(@PathVariable int watchlistId, @PathVariable int movieId, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        watchlistService.removeMovie(watchlistId, movieId, user.userId());
    }
}
