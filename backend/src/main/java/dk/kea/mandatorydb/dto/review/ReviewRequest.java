package dk.kea.mandatorydb.dto.review;

public record ReviewRequest(String title, String reviewText, Boolean containsSpoilers) {
}
