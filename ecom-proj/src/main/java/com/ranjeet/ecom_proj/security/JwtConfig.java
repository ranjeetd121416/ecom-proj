package com.ranjeet.ecom_proj.security;

import com.ranjeet.ecom_proj.model.Account.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

@Configuration
public class JwtConfig {
    public static final String ISSUER = "urn:ecom-proj:auth";
    public static final String AUDIENCE = "ecom-products";

    @Bean
    SecretKey jwtSigningKey(@Value("${app.jwt.secret}") String encodedSecret) {
        byte[] key = Base64.getDecoder().decode(encodedSecret);
        if (key.length != 32) {
            throw new IllegalArgumentException("ECOM_JWT_SECRET must be 32 random bytes encoded as Base64");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(
                timestamps,
                new JwtIssuerValidator(ISSUER),
                new JwtAudienceValidator(AUDIENCE),
                new JwtClaimValidator<String>("sub", email -> email != null && !email.isBlank()),
                new JwtClaimValidator<Object>("role", role ->
                        Role.CUSTOMER.name().equals(role) || Role.ADMIN.name().equals(role)))));
        return decoder;
    }
}
