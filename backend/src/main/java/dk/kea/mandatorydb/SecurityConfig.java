package dk.kea.mandatorydb;

import jakarta.servlet.DispatcherType;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    private static final String API_DOCS_PATTERN = "/v3/api-docs/**";
    private static final String AWARD_NOMINATIONS_PATTERN = "/award-nominations/*";
    private static final String ADMIN_ROLE = "ADMIN";

    @Bean
    public HttpSessionSecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            HttpSessionSecurityContextRepository repository) {

        var swaggerCors = new CorsConfiguration();
        swaggerCors.setAllowedOriginPatterns(List.of("http://*:8081"));
        swaggerCors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        swaggerCors.setAllowedHeaders(List.of("Accept", "Content-Type", "X-XSRF-TOKEN"));
        swaggerCors.setAllowCredentials(true);

        var corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", swaggerCors);
        corsSource.registerCorsConfiguration(API_DOCS_PATTERN, swaggerCors);

        var csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);

        return http
                .securityMatcher("/**")
                .cors(cors -> cors.configurationSource(corsSource))
                .securityContext(context -> context.securityContextRepository(repository))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(new CookieCsrfTokenRepository())
                        .csrfTokenRequestHandler(csrfHandler))
                .logout(logout -> logout.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        (request, response, exception) -> response.setStatus(401)))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                "/swagger-ui.html", "/swagger-ui/**", API_DOCS_PATTERN)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET, "/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/watchlists").authenticated()
                        .requestMatchers(HttpMethod.GET, "/watchlists/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/movies/*/my-rating").authenticated()
                        .requestMatchers(HttpMethod.GET, "/movies/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/reviews").authenticated()
                        .requestMatchers(HttpMethod.GET, "/reviews/*").permitAll()
                        .requestMatchers(HttpMethod.GET, AWARD_NOMINATIONS_PATTERN).permitAll()
                        .requestMatchers(HttpMethod.GET, "/awards/*/nominations").permitAll()
                        .requestMatchers(HttpMethod.POST, "/award-nominations").hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.PUT, AWARD_NOMINATIONS_PATTERN).hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.DELETE, AWARD_NOMINATIONS_PATTERN).hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.POST, "/movies/*/cast").hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.PUT, "/movies/*/cast/*/*").hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.DELETE, "/movies/*/cast/*/*").hasRole(ADMIN_ROLE)
                        .requestMatchers(
                                HttpMethod.POST, "/api/auth/register", "/api/auth/login")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/admin").hasRole(ADMIN_ROLE)
                        .requestMatchers(HttpMethod.POST, "/api/auth/admin/ban").hasRole(ADMIN_ROLE)
                        .anyRequest().authenticated())
                .build();
    }
}