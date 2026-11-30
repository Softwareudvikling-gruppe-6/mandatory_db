package dk.kea.mandatorydb.dto.auth;

public record RegisterRequest(
        String username,
        String email,
        String password
) {
}
