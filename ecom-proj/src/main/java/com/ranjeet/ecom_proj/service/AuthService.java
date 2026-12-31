package com.ranjeet.ecom_proj.service;

import com.ranjeet.ecom_proj.dto.Credentials;
import com.ranjeet.ecom_proj.model.Account;
import com.ranjeet.ecom_proj.model.Account.Role;
import com.ranjeet.ecom_proj.repo.AccountRepo;
import com.ranjeet.ecom_proj.security.JwtConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {
    public record RegisteredAccount(Long id, String email, Role role) {}
    public record AccessToken(String accessToken, String tokenType, long expiresIn, Role role) {}

    private final AccountRepo accounts;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder encoder;
    private final Duration ttl;

    public AuthService(AccountRepo accounts, PasswordEncoder passwords,
                       AuthenticationManager authenticationManager, JwtEncoder encoder,
                       @Value("${app.jwt.ttl}") Duration ttl) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.authenticationManager = authenticationManager;
        this.encoder = encoder;
        if (ttl.toSeconds() < 1) {
            throw new IllegalArgumentException("JWT lifetime must be at least one second");
        }
        this.ttl = ttl;
    }

    public RegisteredAccount register(Credentials input) {
        if (input.getPassword().length() < 12) {
            throw new IllegalArgumentException("Password must be at least 12 characters");
        }
        String email = input.getEmail().toLowerCase(Locale.ROOT);
        Account account = new Account(email, passwords.encode(input.getPassword()));
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            // The unique index also protects concurrent registrations.
            if (accounts.existsByEmail(email)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
            }
            throw ex;
        }
        return new RegisteredAccount(account.getId(), account.getEmail(), account.getRole());
    }

    public AccessToken login(Credentials input) {
        Authentication authenticated = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        input.getEmail().toLowerCase(Locale.ROOT), input.getPassword()));

        Role role = authenticated.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))
                ? Role.ADMIN : Role.CUSTOMER;
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .audience(List.of(JwtConfig.AUDIENCE))
                .subject(authenticated.getName())
                .claim("role", role.name())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, "Bearer", ttl.toSeconds(), role);
    }
}
