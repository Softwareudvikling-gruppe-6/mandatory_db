package dk.kea.mandatorydb.dto.rating;

import java.math.BigDecimal;

public record RatingRequest(BigDecimal score) {
}
