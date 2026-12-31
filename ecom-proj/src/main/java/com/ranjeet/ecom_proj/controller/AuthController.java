package com.ranjeet.ecom_proj.controller;

import com.ranjeet.ecom_proj.dto.Credentials;
import com.ranjeet.ecom_proj.response.ApiResponse;
import com.ranjeet.ecom_proj.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthService.RegisteredAccount>> register(
            @Valid @RequestBody Credentials input) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(HttpStatus.CREATED, "Account created", auth.register(input)));
    }

    @PostMapping("/login")
    public ApiResponse<AuthService.AccessToken> login(@Valid @RequestBody Credentials input) {
        return ApiResponse.of(HttpStatus.OK, "Login successful", auth.login(input));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, String>> me(JwtAuthenticationToken authentication) {
        return ApiResponse.of(HttpStatus.OK, "Current account", Map.of(
                "email", authentication.getName(),
                "role", authentication.getToken().getClaimAsString("role")));
    }
}
