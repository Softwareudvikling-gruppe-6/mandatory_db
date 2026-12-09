package dk.kea.mandatorydb.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

final class CurrentUser {

    private CurrentUser() {
    }

    static int id(Authentication authentication) {
        return Integer.parseInt(((Jwt) authentication.getPrincipal()).getSubject());
    }

    static Integer idOrNull(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Integer.parseInt(jwt.getSubject());
        }
        return null;
    }
}
