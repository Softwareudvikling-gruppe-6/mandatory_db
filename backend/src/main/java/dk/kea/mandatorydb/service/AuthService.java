package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.auth.*;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.user.UserData;

import java.nio.charset.StandardCharsets;
import java.util.List;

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
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("demo-auth")
public class AuthService {

    private final UserRepository userRepository;
    private final HttpSessionSecurityContextRepository securityContextRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            final UserRepository userRepository,
            final HttpSessionSecurityContextRepository securityContextRepository,
            final PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.securityContextRepository = securityContextRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public void register(final RegisterRequest body) {

        String username = body.username() == null
                ? "" : body.username().strip();

        if (username.isEmpty() || username.length() > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Indtast et brugernavn på højst 50 tegn"
            );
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
                    exception
            );
        }
    }

    public UserResponse login(
            final LoginRequest body,
            final HttpServletRequest request,
            final HttpServletResponse response) {

        String email = validateEmail(body.email());
        String password = validatePassword(body.password());

        UserData account = userRepository
                .findActiveByEmail(email)
                .orElse(null);

        if (account == null ||
                !passwordEncoder.matches(password, account.passwordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Forkert e-mail eller password"
            );
        }

        UserResponse user = toUserResponse(account);

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of(new SimpleGrantedAuthority(
                                "ROLE_" + user.role()
                        ))
                );

        var context = SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
                context, request, response
        );

        return user;
    }

    public UserResponse me(final Authentication authentication) {
        return (UserResponse) authentication.getPrincipal();
    }

    public void ban(
            final BanRequest body,
            final Authentication authentication) {

        String email = validateEmail(body.email());

        UserResponse admin =
                (UserResponse) authentication.getPrincipal();

        boolean updated = userRepository.deactivateByEmail(email, admin.userId());

        if (!updated) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Ingen aktiv konto, som du kan spærre, matcher e-mailen"
            );
        }
    }

    public void logout(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Authentication authentication) {

        var logoutHandler = new SecurityContextLogoutHandler();

        logoutHandler.setSecurityContextRepository(
                securityContextRepository
        );

        logoutHandler.logout(request, response, authentication);
    }

    private static String validateEmail(String value) {

        String email = value == null ? "" : value.strip();

        if (email.isEmpty() || email.length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Indtast en e-mail på højst 150 tegn"
            );
        }

        return email;
    }

    private static String validatePassword(String password) {

        if (password == null || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Indtast et password på højst 72 bytes"
            );
        }

        return password;
    }

    private static UserResponse toUserResponse(UserData account) {

        return new UserResponse(
                account.userId(),
                account.username(),
                account.email(),
                account.role()
        );
    }
}
