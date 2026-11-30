package dk.kea.mandatorydb.dto.awardnomination;

public record AwardNominationResponse(
        Integer nominationId,
        Integer awardId,
        String awardName,
        String category,
        Integer awardYear,
        Boolean winner,
        Integer movieId,
        String movieTitle,
        Integer personId,
        String personFirstName,
        String personLastName) {
}
