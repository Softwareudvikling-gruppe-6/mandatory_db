package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.BanRequest;
import dk.kea.mandatorydb.dto.LoginRequest;
import dk.kea.mandatorydb.dto.RegisterRequest;
import dk.kea.mandatorydb.dto.UserResponse;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.user.UserData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final AuthService service = new AuthService(
            users, new HttpSessionSecurityContextRepository(), encoder);
    private final String email = "member@example.test";
    private final String password = "IntegrationPassword123";

    @BeforeEach
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrationUsesSharedRepositoryAndHashesPassword() {
        service.register(new RegisterRequest(" member ", " " + email + " ", password));

        var hash = ArgumentCaptor.forClass(String.class);
        verify(users).register(eq("member"), eq(email), hash.capture());
        assertThat(hash.getValue()).isNotEqualTo(password);
        assertThat(encoder.matches(password, hash.getValue())).isTrue();
    }

    @Test
    void sharedDuplicateUserExceptionBecomesConflict() {
        doThrow(new DuplicateUserException()).when(users)
                .register(eq("member"), eq(email), anyString());

        assertThatThrownBy(() -> service.register(new RegisterRequest("member", email, password)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void loginRotatesSessionAndPersistsPrincipalAndRole() {
        when(users.findActiveByEmail(email)).thenReturn(Optional.of(account()));
        var request = new MockHttpServletRequest();
        String oldSessionId = request.getSession().getId();

        var user = service.login(new LoginRequest(email, password), request, new MockHttpServletResponse());

        assertThat(user).isEqualTo(new UserResponse(42, "member", email, "USER"));
        assertThat(request.getSession().getId()).isNotEqualTo(oldSessionId);
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
        assertThat(service.me(authentication)).isEqualTo(user);
        var saved = (SecurityContext) request.getSession().getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(saved.getAuthentication().getPrincipal()).isEqualTo(user);
    }

    @Test
    void missingAccountAndWrongPasswordCannotAuthenticate() {
        when(users.findActiveByEmail(email)).thenReturn(Optional.empty());
        assertUnauthorized(password);

        when(users.findActiveByEmail(email)).thenReturn(Optional.of(account()));
        assertUnauthorized("wrong-password");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void banningUsesSharedRepositoryAndExcludesCurrentAdmin() {
        when(users.deactivateByEmail(email, 7)).thenReturn(true);

        service.ban(new BanRequest(email), admin());

        verify(users).deactivateByEmail(email, 7);
    }

    @Test
    void unsuccessfulBanBecomesNotFound() {
        when(users.deactivateByEmail(email, 7)).thenReturn(false);

        assertThatThrownBy(() -> service.ban(new BanRequest(email), admin()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void logoutInvalidatesSessionAndClearsAuthentication() {
        when(users.findActiveByEmail(email)).thenReturn(Optional.of(account()));
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        service.login(new LoginRequest(email, password), request, response);

        service.logout(request, response, SecurityContextHolder.getContext().getAuthentication());

        assertThat(request.getSession(false)).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private UserData account() {
        return new UserData(42, "member", email, encoder.encode(password), "USER", true);
    }

    private UsernamePasswordAuthenticationToken admin() {
        return UsernamePasswordAuthenticationToken.authenticated(
                new UserResponse(7, "admin", "admin@example.test", "ADMIN"), null, List.of());
    }

    private void assertUnauthorized(String attemptedPassword) {
        assertThatThrownBy(() -> service.login(new LoginRequest(email, attemptedPassword),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode().value()).isEqualTo(401));
    }
}
