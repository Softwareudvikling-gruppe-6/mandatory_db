package dk.kea.mandatorydb.dto;

import com.fasterxml.jackson.annotation.JsonValue;

public record AverageRatingResponse(Double averageRating) {

    @JsonValue
    public Double averageRating() {
        return averageRating;
    }
}