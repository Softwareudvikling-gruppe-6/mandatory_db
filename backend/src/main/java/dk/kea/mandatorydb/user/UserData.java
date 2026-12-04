package dk.kea.mandatorydb.user;

public record UserData(int userId, String username, String email, String passwordHash, String role, boolean active) {
}
