package com.orderservice.orderservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;

/**
 * Custom JWT decoder configuration for handling Docker networking.
 *
 * In a Docker environment, the order_service reaches Keycloak via the internal
 * hostname (e.g., http://keycloak:8080), but tokens are issued with the external
 * issuer URI (e.g., http://localhost:8090/realms/restaurant-backend).
 *
 * This configuration:
 * 1. Fetches JWKS (public keys) from the internal URI (jwk-set-uri)
 * 2. Validates the "iss" claim against the external URI (issuer-uri)
 *
 * For local development (outside Docker), both URIs can point to localhost:8090.
 */
@Configuration
@Slf4j
public class JwtConfig {

    @Value("${keycloak.jwk-set-uri}")
    private String jwkSetUri;

    @Value("${keycloak.issuer-uri}")
    private String issuerUri;

    @Bean
    public JwtDecoder jwtDecoder() {
        log.info("Configuring JWT decoder - JWK Set URI: {}, Issuer URI: {}", jwkSetUri, issuerUri);

        // Build decoder that fetches public keys from the JWK Set URI
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

        // Validate issuer and timestamp claims
        OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(issuerUri);

        // Combine with timestamp validation
        OAuth2TokenValidator<Jwt> combinedValidator = new DelegatingOAuth2TokenValidator<>(issuerValidator);

        jwtDecoder.setJwtValidator(combinedValidator);

        return jwtDecoder;
    }
}
