package com.orderservice.orderservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Converts Keycloak JWT tokens into Spring Security authentication objects.
 *
 * Keycloak stores realm roles in the "realm_access.roles" claim, e.g.:
 * {
 *   "realm_access": {
 *     "roles": ["user", "admin"]
 *   }
 * }
 *
 * This converter extracts those roles and maps them to Spring Security
 * GrantedAuthority objects with the "ROLE_" prefix (e.g., ROLE_admin),
 * enabling @hasRole("admin") and .hasRole("admin") checks.
 */
@Component
@Slf4j
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter jwtGrantedAuthoritiesConverter =
            new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        // Merge standard scope-based authorities with Keycloak realm roles
        Collection<GrantedAuthority> authorities = Stream.concat(
                jwtGrantedAuthoritiesConverter.convert(jwt).stream(),
                extractRealmRoles(jwt).stream()
        ).collect(Collectors.toSet());

        String principalName = getPrincipalName(jwt);

        log.debug("JWT authentication for principal '{}' with authorities: {}", principalName, authorities);

        return new JwtAuthenticationToken(jwt, authorities, principalName);
    }

    /**
     * Extracts realm roles from the Keycloak JWT "realm_access.roles" claim.
     */
    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");

        if (realmAccess == null || realmAccess.isEmpty()) {
            log.debug("No realm_access claim found in JWT");
            return Collections.emptySet();
        }

        Object rolesObj = realmAccess.get("roles");
        if (!(rolesObj instanceof Collection)) {
            log.debug("No roles found in realm_access claim");
            return Collections.emptySet();
        }

        Collection<String> roles = (Collection<String>) rolesObj;

        return roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toSet());
    }

    /**
     * Determines the principal name from the JWT.
     * Prefers "preferred_username", falls back to "sub" (Keycloak user UUID).
     */
    private String getPrincipalName(Jwt jwt) {
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        if (preferredUsername != null && !preferredUsername.isBlank()) {
            return preferredUsername;
        }
        return jwt.getSubject();
    }
}
