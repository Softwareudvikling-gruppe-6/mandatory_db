package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.auth.*;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.user.UserData;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("demo-auth")
public class AuthService {

    private final UserRepository userRepository;
    private final JwtEncoder jwtEncoder;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            final UserRepository userRepository,
            final PasswordEncoder passwordEncoder,
            @Value("${jwt.secret}") final String secret) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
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
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                .subject(Integer.toString(user.userId()))
                .claim("username", user.username())
                .claim("email", user.email())
                .claim("role", user.role())
                .id(UUID.randomUUID().toString())
                .expiresAt(Instant.now().plus(Duration.ofHours(8)))
                .build())).getTokenValue();
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("jwt", token)
                .httpOnly(true).path("/").maxAge(Duration.ofHours(8)).build().toString());
        return user;
    }

    public UserResponse me(final Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        return new UserResponse(Integer.parseInt(jwt.getSubject()),
                jwt.getClaim("username"), jwt.getClaim("email"), jwt.getClaim("role"));
    }

    public void ban(
            final BanRequest body,
            final Authentication authentication) {

        String email = validateEmail(body.email());

        UserResponse admin = me(authentication);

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

        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("jwt", "")
                .httpOnly(true).path("/").maxAge(0).build().toString());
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
