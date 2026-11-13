package dk.kea.mandatorydb.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@Profile("demo-auth")
public class AuthController {

    private final JdbcTemplate jdbc;
    private final HttpSessionSecurityContextRepository repository;

    public AuthController(JdbcTemplate jdbc, HttpSessionSecurityContextRepository repository) {
        this.jdbc = jdbc;
        this.repository = repository;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @PostMapping("/login")
    public UserResponse login(
            @RequestBody LoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        String email = body.email() == null ? "" : body.email().strip();
        if (email.isEmpty() || email.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indtast en e-mail");
        }

        UserResponse user = jdbc.query("""
                SELECT user_id, username, email, app_role
                FROM AppUser
                WHERE email = ? AND is_active = TRUE
                """, (rs, rowNum) -> new UserResponse(
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("app_role")
        ), email).stream().findFirst().orElseThrow(
                () -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Ukendt eller inaktiv bruger"));

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        repository.saveContext(context, request, response);

        return user;
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return (UserResponse) authentication.getPrincipal();
    }

    @GetMapping("/admin")
    public UserResponse admin(Authentication authentication) {
        return me(authentication);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {
        var logoutHandler = new SecurityContextLogoutHandler();
        logoutHandler.setSecurityContextRepository(repository);
        logoutHandler.logout(request, response, authentication);
    }

    public record CsrfResponse(String headerName, String token) {}
    public record LoginRequest(String email) {}
    public record UserResponse(int userId, String username, String email, String role) {}
}

