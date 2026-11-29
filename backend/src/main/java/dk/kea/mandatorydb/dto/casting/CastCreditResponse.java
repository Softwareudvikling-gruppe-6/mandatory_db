package dk.kea.mandatorydb.dto.casting;

public record CastCreditResponse(
        Integer personId,
        String firstName,
        String lastName,
        Integer characterId,
        String characterName,
        Integer billingOrder) {
}
