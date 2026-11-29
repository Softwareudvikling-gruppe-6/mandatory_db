package dk.kea.mandatorydb.dto.awardnomination;

public record AwardNominationRequest(
        Integer awardId,
        String category,
        Integer awardYear,
        Integer movieId,
        Integer personId,
        Boolean winner) {
}
