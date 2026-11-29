package dk.kea.mandatorydb.controller;

import dk.kea.mandatorydb.dto.auth.BanRequest;
import dk.kea.mandatorydb.dto.auth.CsrfResponse;
import dk.kea.mandatorydb.dto.auth.LoginRequest;
import dk.kea.mandatorydb.dto.auth.RegisterRequest;
import dk.kea.mandatorydb.dto.auth.UserResponse;
import dk.kea.mandatorydb.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Profile("demo-auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(
                csrfToken.getHeaderName(),
                csrfToken.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void register(@RequestBody RegisterRequest body) {
        authService.register(body);
    }

    @PostMapping("/login")
    public UserResponse login(
            @RequestBody LoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        return authService.login(body, request, response);
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return authService.me(authentication);
    }

    @GetMapping("/admin")
    public UserResponse admin(Authentication authentication) {
        return authService.me(authentication);
    }

    @PostMapping("/admin/ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ban(
            @RequestBody BanRequest body,
            Authentication authentication) {
        authService.ban(body, authentication);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {
        authService.logout(request, response, authentication);
    }
}
