package dk.kea.mandatorydb.dto;

public record ReviewRequest(String title, String reviewText, Boolean containsSpoilers) {
}
