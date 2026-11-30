package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.auth.*;
import dk.kea.mandatorydb.repository.AuthRepository;
import dk.kea.mandatorydb.service.AuthService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("demo-auth")
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION_TESTS", matches = "true")
class AuthIntegrationTest {
    @Autowired AuthService service;
    @Autowired AuthRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    private final String username = "it-" + UUID.randomUUID();
    private final String email = username + "@example.test";
    private final String password = "IntegrationPassword123";

    private void register() { service.register(new RegisterRequest(username, email, password)); }
    @AfterEach void cleanup() {
        SecurityContextHolder.clearContext();
        // Spring rolls back each test transaction; the runtime account cannot delete users.
    }

    @Test void registrationPersistsUserAndHashedPassword() {
        register();
        var account = repository.findActiveAccountByEmail(email).orElseThrow();
        assertThat(account.username()).isEqualTo(username);
        assertThat(account.role()).isEqualTo("USER");
        assertThat(account.passwordHash()).isNotEqualTo(password);
        assertThat(encoder.matches(password, account.passwordHash())).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM AppUser WHERE email = ?", Integer.class, email)).isEqualTo(1);
    }

    @Test void duplicateRegistrationReturnsConflict() {
        register();
        assertThatThrownBy(this::register).isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(409));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM AppUser WHERE email = ?", Integer.class, email)).isEqualTo(1);
    }

    @Test void loginUsesPersistedCredentials() {
        register();
        var response = service.login(new LoginRequest(email, password), new MockHttpServletRequest(), new MockHttpServletResponse());
        assertThat(response.userId()).isEqualTo(repository.findActiveAccountByEmail(email).orElseThrow().userId());
        assertThat(response.email()).isEqualTo(email);
        assertThatThrownBy(() -> service.login(new LoginRequest(email, "wrong"), new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(401));
    }

    @Test void banningDisablesAccountAndPreventsLogin() {
        register();
        int id = repository.findActiveAccountByEmail(email).orElseThrow().userId();
        assertThat(repository.banUser(email, id)).isZero();
        assertThat(repository.banUser(email, -1)).isEqualTo(1);
        assertThat(repository.findActiveAccountByEmail(email)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT is_active FROM AppUser WHERE email = ?", Boolean.class, email)).isFalse();
        assertThatThrownBy(() -> service.login(new LoginRequest(email, password), new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(401));
    }
}
