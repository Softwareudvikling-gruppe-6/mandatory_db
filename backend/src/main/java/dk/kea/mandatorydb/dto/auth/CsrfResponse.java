package dk.kea.mandatorydb.dto.auth;

public record CsrfResponse(String headerName, String token) {
}
