package dk.kea.mandatorydb.dto;

public record RegisterRequest(
        String username,
        String email,
        String password
) {
}