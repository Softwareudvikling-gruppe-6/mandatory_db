package dk.kea.mandatorydb.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;

import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.user.UserData;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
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

@RestController
@RequestMapping("/api/auth")
@Profile("demo-auth")
public class AuthController {

    private final UserRepository userRepository;
    private final HttpSessionSecurityContextRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(
            UserRepository userRepository,
            HttpSessionSecurityContextRepository repository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void register(@RequestBody RegisterRequest body) {
        String username = body.username() == null ? "" : body.username().strip();
        if (username.isEmpty() || username.length() > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Indtast et brugernavn på højst 50 tegn");
        }

        String email = validateEmail(body.email());
        String password = validatePassword(body.password());
        String passwordHash = passwordEncoder.encode(password);

        try {
            userRepository.register(username, email, passwordHash);
        } catch (DuplicateUserException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "E-mail eller brugernavn er allerede i brug",
                    exception);
        }
    }

    @PostMapping("/login")
    public UserResponse login(
            @RequestBody LoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        String email = validateEmail(body.email());
        String password = validatePassword(body.password());

        UserData userData = userRepository.findActiveByEmail(email).orElse(null);

        if (userData == null || !passwordEncoder.matches(password, userData.passwordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Forkert e-mail eller password");
        }

        UserResponse user = new UserResponse(
                userData.userId(), userData.username(), userData.email(), userData.role());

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

    @PostMapping("/admin/ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ban(@RequestBody BanRequest body, Authentication authentication) {
        String email = validateEmail(body.email());
        UserResponse admin = (UserResponse) authentication.getPrincipal();

        if (!userRepository.deactivateByEmail(email, admin.userId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Ingen aktiv konto, som du kan spærre, matcher e-mailen");
        }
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

    private static String validateEmail(String value) {
        String email = value == null ? "" : value.strip();

        if (email.isEmpty() || email.length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Indtast en e-mail på højst 150 tegn");
        }

        return email;
    }

    private static String validatePassword(String password) {
        if (password == null || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Indtast et password på højst 72 bytes");
        }

        return password;
    }

    public record CsrfResponse(String headerName, String token) {}

    public record RegisterRequest(String username, String email, String password) {}

    public record LoginRequest(String email, String password) {}

    public record BanRequest(String email) {}

    public record UserResponse(int userId, String username, String email, String role) {}

}
