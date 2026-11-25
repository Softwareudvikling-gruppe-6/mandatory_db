package dk.kea.mandatorydb.model;

public record LoginAccount(
        int userId,
        String username,
        String email,
        String role,
        String passwordHash
) {
}