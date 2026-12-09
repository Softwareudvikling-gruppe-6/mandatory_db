package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.service.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ReviewController {
    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/movies/{movieId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse publishReview(@PathVariable int movieId, @RequestBody ReviewRequest request, Authentication authentication) {
        return reviewService.publishReview(movieId, CurrentUser.id(authentication), request);
    }

    @GetMapping("/movies/{movieId}/reviews")
    public List<ReviewResponse> getMovieReviews(@PathVariable final int movieId, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return reviewService.getMovieReviews(movieId, page, size);
    }

    @GetMapping("/reviews")
    public List<ReviewResponse> getMyReviews(final Authentication authentication, @RequestParam(defaultValue = "0") final int page, @RequestParam(defaultValue = "10") final int size) {
        return reviewService.getMyReviews(CurrentUser.id(authentication), page, size);
    }

    @GetMapping("/reviews/{reviewId}")
    public ReviewResponse getReview(@PathVariable int reviewId) {
        return reviewService.getReview(reviewId);
    }

    @PutMapping("/reviews/{reviewId}")
    public ReviewResponse updateReview(@PathVariable int reviewId, @RequestBody ReviewRequest request, Authentication authentication) {
        return reviewService.updateReview(reviewId, CurrentUser.id(authentication), request);
    }

    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(@PathVariable int reviewId, Authentication authentication) {
        reviewService.deleteReview(reviewId, CurrentUser.id(authentication));
    }
}
