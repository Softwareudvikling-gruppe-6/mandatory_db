package dk.kea.mandatorydb.dto.auth;

public record UserResponse(
        int userId,
        String username,
        String email,
        String role
) {
}
