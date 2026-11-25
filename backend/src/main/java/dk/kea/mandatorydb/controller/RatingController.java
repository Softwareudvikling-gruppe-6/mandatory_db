package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.dto.auth.UserResponse;
import dk.kea.mandatorydb.service.RatingService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
public class RatingController {
    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @PostMapping("/movies/{movieId}/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    public RatingResponse createRating(@PathVariable int movieId, @RequestBody RatingRequest request, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return ratingService.createRating(movieId, user.userId(), request);
    }

    @GetMapping("/movies/{movieId}/my-rating")
    public RatingResponse getMyRating(@PathVariable int movieId, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return ratingService.getMyRating(movieId, user.userId());
    }

    @PutMapping("/movies/{movieId}/my-rating")
    public RatingResponse updateMyRating(@PathVariable int movieId, @RequestBody RatingRequest request, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        return ratingService.updateMyRating(movieId, user.userId(), request);
    }

    @DeleteMapping("/movies/{movieId}/my-rating")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyRating(@PathVariable int movieId, Authentication authentication) {
        UserResponse user = (UserResponse) authentication.getPrincipal();
        ratingService.deleteMyRating(movieId, user.userId());
    }
}
