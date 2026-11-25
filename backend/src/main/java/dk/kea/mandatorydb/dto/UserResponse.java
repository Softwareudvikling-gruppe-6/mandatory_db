package dk.kea.mandatorydb.dto;

public record UserResponse(
        int userId,
        String username,
        String email,
        String role
) {
}