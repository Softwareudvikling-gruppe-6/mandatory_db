package dk.kea.mandatorydb.dto.review;

import java.time.LocalDateTime;

public record ReviewResponse(
        Integer reviewId,
        Integer movieId,
        String username,
        String title,
        String reviewText,
        Boolean containsSpoilers,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
