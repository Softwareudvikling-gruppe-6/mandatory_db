package dk.kea.mandatorydb.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.auth.BanRequest;
import dk.kea.mandatorydb.dto.auth.CsrfResponse;
import dk.kea.mandatorydb.dto.auth.LoginRequest;
import dk.kea.mandatorydb.dto.auth.RegisterRequest;
import dk.kea.mandatorydb.dto.auth.UserResponse;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.AuthService;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles({"demo-auth", "mysql"})
@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class AuthIntegrationTest {

    private static final String REGISTER = "/api/auth/register";
    private static final String LOGIN = "/api/auth/login";
    private static final String LOGOUT = "/api/auth/logout";
    private static final String ME = "/api/auth/me";
    private static final String ADMIN = "/api/auth/admin";
    private static final String BAN = "/api/auth/admin/ban";
    private static final String CSRF = "/api/auth/csrf";

    @Autowired
    AuthService service;

    @Autowired
    UserRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder encoder;

    @LocalServerPort
    int port;

    private final ObjectMapper mapper = new ObjectMapper();

    private final String username = "it-" + UUID.randomUUID();
    private final String email = username + "@example.test";

    private final String adminUsername = "it-" + UUID.randomUUID();
    private final String adminEmail =
            adminUsername + "@example.test";

    private final String password = "IntegrationPassword123";

    private final CookieManager cookies =
            new CookieManager(null, CookiePolicy.ACCEPT_ALL);

    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(cookies)
            .build();

    @AfterEach
    void cleanup() throws SQLException {
        SecurityContextHolder.clearContext();

        try {
            try (var connection = DriverManager.getConnection(
                    required("SPRING_DATASOURCE_URL"),
                    "database_admin",
                    required("ADMIN_DB_PASSWORD")
            );
                 var statement = connection.prepareStatement(
                         "DELETE FROM AppUser WHERE email IN (?, ?)"
                 )) {

                statement.setString(1, email);
                statement.setString(2, adminEmail);
                statement.executeUpdate();
            }
        } finally {
            client.close();
        }
    }

    @Test
    void registrationPersistsUserAndHashedPassword()
            throws Exception {

        register();

        var account = repository.findActiveByEmail(email)
                .orElseThrow();

        assertThat(account.username()).isEqualTo(username);

        assertThat(account.role()).isEqualTo("USER");

        assertThat(account.passwordHash())
                .isNotEqualTo(password);

        assertThat(encoder.matches(
                password, account.passwordHash()
        )).isTrue();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM AppUser WHERE email = ?",
                Integer.class,
                email
        )).isEqualTo(1);
    }

    @Test
    void duplicateRegistrationReturnsConflict()
            throws Exception {

        register();

        var response = post(
                REGISTER,
                new RegisterRequest(username, email, password)
        );

        assertThat(response.statusCode()).isEqualTo(409);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM AppUser WHERE email = ?",
                Integer.class,
                email
        )).isEqualTo(1);
    }

    @Test
    void loginUsesPersistedCredentials()
            throws Exception {

        register();

        var loginResponse = post(
                LOGIN,
                new LoginRequest(email, password)
        );

        assertThat(loginResponse.statusCode()).isEqualTo(200);

        var user = mapper.readValue(
                loginResponse.body(),
                UserResponse.class
        );

        var account = repository.findActiveByEmail(email)
                .orElseThrow();

        assertThat(user.userId()).isEqualTo(account.userId());

        assertThat(user.email()).isEqualTo(email);

        assertThat(user.username()).isEqualTo(username);

        assertThat(user.role()).isEqualTo("USER");

        var wrongPassword = post(
                LOGIN,
                new LoginRequest(email, "wrong")
        );

        assertThat(wrongPassword.statusCode()).isEqualTo(401);
    }

    @Test
    void banningDisablesAccountAndPreventsLogin()
            throws Exception {

        register();

        int id = repository.findActiveByEmail(email)
                .orElseThrow()
                .userId();

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        try {
            assertThat(repository.deactivateByEmail(email, id)).isFalse();
            assertThat(repository.deactivateByEmail(email, -1)).isTrue();
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(repository.findActiveByEmail(email))
                .isEmpty();

        assertThat(jdbc.queryForObject(
                "SELECT is_active FROM AppUser WHERE email = ?",
                Boolean.class,
                email
        )).isFalse();

        assertThatThrownBy(() -> service.login(
                new LoginRequest(email, password),
                new MockHttpServletRequest(),
                new MockHttpServletResponse()
        )).isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(
                        exception.getStatusCode().value()
                ).isEqualTo(401)
        );
    }

    @Test
    void anonymousUserCannotAccessProtectedEndpoints()
            throws Exception {

        assertThat(get(ME).statusCode()).isEqualTo(401);

        assertThat(get(ADMIN).statusCode()).isEqualTo(401);
    }

    @Test
    void authenticatedSessionPersistsAcrossRequests()
            throws Exception {

        register();
        login(email);

        var firstResponse = get(ME);
        var secondResponse = get(ME);

        assertThat(firstResponse.statusCode()).isEqualTo(200);

        assertThat(secondResponse.statusCode()).isEqualTo(200);

        var firstUser = mapper.readValue(
                firstResponse.body(),
                UserResponse.class
        );

        var secondUser = mapper.readValue(
                secondResponse.body(),
                UserResponse.class
        );

        assertThat(firstUser.email()).isEqualTo(email);

        assertThat(firstUser.role()).isEqualTo("USER");

        assertThat(secondUser).isEqualTo(firstUser);

        assertThat(sessionId()).isNotBlank();
    }

    @Test
    void logoutInvalidatesAuthenticatedSession()
            throws Exception {

        register();
        login(email);

        assertThat(get(ME).statusCode()).isEqualTo(200);

        var response = post(LOGOUT, null);

        assertThat(response.statusCode()).isEqualTo(204);

        assertThat(get(ME).statusCode()).isEqualTo(401);
    }

    @Test
    void requestsWithoutCsrfTokenAreRejected()
            throws Exception {

        var request = HttpRequest.newBuilder()
                .uri(uri(REGISTER))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(
                                new RegisterRequest(
                                        username, email, password
                                )
                        )
                ))
                .build();

        var response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(403);

        assertThat(repository.findActiveByEmail(email))
                .isEmpty();
    }

    @Test
    void regularUserCannotAccessAdministratorEndpoints()
            throws Exception {

        register();
        login(email);

        assertThat(get(ADMIN).statusCode()).isEqualTo(403);

        var response = post(
                BAN,
                new BanRequest(adminEmail)
        );

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void administratorCanAccessAdminEndpointAndBanUser()
            throws Exception {

        register();
        registerAdministrator();

        login(adminEmail);

        var adminResponse = get(ADMIN);

        assertThat(adminResponse.statusCode()).isEqualTo(200);

        var admin = mapper.readValue(
                adminResponse.body(),
                UserResponse.class
        );

        assertThat(admin.email()).isEqualTo(adminEmail);

        assertThat(admin.role()).isEqualTo("ADMIN");

        var banResponse = post(
                BAN,
                new BanRequest(email)
        );

        assertThat(banResponse.statusCode()).isEqualTo(204);

        assertThat(repository.findActiveByEmail(email))
                .isEmpty();

        assertThat(jdbc.queryForObject(
                "SELECT is_active FROM AppUser WHERE email = ?",
                Boolean.class,
                email
        )).isFalse();

        assertThat(post(LOGOUT, null).statusCode())
                .isEqualTo(204);

        var bannedLogin = post(
                LOGIN,
                new LoginRequest(email, password)
        );

        assertThat(bannedLogin.statusCode()).isEqualTo(401);
    }

    @Test
    void loginChangesExistingSessionId()
            throws Exception {

        register();
        login(email);

        String originalSessionId = sessionId();

        login(email);

        String newSessionId = sessionId();

        assertThat(newSessionId)
                .isNotBlank()
                .isNotEqualTo(originalSessionId);

        assertThat(get(ME).statusCode()).isEqualTo(200);
    }

    @Test
    void invalidRegistrationRequestsAreRejected()
            throws Exception {

        assertThat(post(
                REGISTER,
                new RegisterRequest("   ", email, password)
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(
                        "a".repeat(51), email, password
                )
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(username, "   ", password)
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(
                        username, "a".repeat(151), password
                )
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(username, email, "   ")
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(
                        username, email, "a".repeat(73)
                )
        ).statusCode()).isEqualTo(400);

        assertThat(post(
                REGISTER,
                new RegisterRequest(
                        username, email, "æ".repeat(37)
                )
        ).statusCode()).isEqualTo(400);

        assertThat(repository.findActiveByEmail(email))
                .isEmpty();
    }

    private void register() throws Exception {
        var response = post(
                REGISTER,
                new RegisterRequest(username, email, password)
        );

        assertThat(response.statusCode()).isEqualTo(201);
    }

    private void registerAdministrator() throws Exception {
        var response = post(
                REGISTER,
                new RegisterRequest(
                        adminUsername, adminEmail, password
                )
        );

        assertThat(response.statusCode()).isEqualTo(201);

        try (var connection = DriverManager.getConnection(
                required("SPRING_DATASOURCE_URL"),
                "database_admin",
                required("ADMIN_DB_PASSWORD")
        );
             var statement = connection.prepareStatement(
                     """
                     UPDATE AppUser
                     SET app_role = 'ADMIN'
                     WHERE email = ?
                     """
             )) {

            statement.setString(1, adminEmail);

            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
    }

    private void login(String loginEmail) throws Exception {
        var response = post(
                LOGIN,
                new LoginRequest(loginEmail, password)
        );

        assertThat(response.statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> get(String path)
            throws Exception {

        var request = HttpRequest.newBuilder()
                .uri(uri(path))
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private HttpResponse<String> post(
            String path,
            Object body
    ) throws Exception {

        var csrfResponse = get(CSRF);

        assertThat(csrfResponse.statusCode()).isEqualTo(200);

        var csrf = mapper.readValue(
                csrfResponse.body(),
                CsrfResponse.class
        );

        var publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(body)
                );

        var request = HttpRequest.newBuilder()
                .uri(uri(path))
                .header("Content-Type", "application/json")
                .header(csrf.headerName(), csrf.token())
                .POST(publisher)
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private String sessionId() {
        return cookies.getCookieStore()
                .getCookies()
                .stream()
                .filter(cookie ->
                        "jwt".equals(cookie.getName())
                )
                .map(java.net.HttpCookie::getValue)
                .findFirst()
                .orElseThrow();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String required(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing environment variable: " + name
            );
        }

        return value;
    }
}