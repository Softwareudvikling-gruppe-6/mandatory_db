package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.service.RatingService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class RatingController {
    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @PostMapping("/movies/{movieId}/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    public RatingResponse createRating(@PathVariable int movieId, @RequestBody RatingRequest request, Authentication authentication) {
        return ratingService.createRating(movieId, CurrentUser.id(authentication), request);
    }

    @GetMapping("/movies/{movieId}/my-rating")
    public RatingResponse getMyRating(@PathVariable int movieId, Authentication authentication) {
        return ratingService.getMyRating(movieId, CurrentUser.id(authentication));
    }

    @PutMapping("/movies/{movieId}/my-rating")
    public RatingResponse updateMyRating(@PathVariable int movieId, @RequestBody RatingRequest request, Authentication authentication) {
        return ratingService.updateMyRating(movieId, CurrentUser.id(authentication), request);
    }

    @DeleteMapping("/movies/{movieId}/my-rating")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyRating(@PathVariable int movieId, Authentication authentication) {
        ratingService.deleteMyRating(movieId, CurrentUser.id(authentication));
    }
}
