package com.orderservice.orderservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Security configuration for the Order Service.
 * Configures OAuth2 Resource Server with JWT validation via Keycloak.
 *
 * Authorization strategy:
 * - All order endpoints require authentication (orders are user-specific)
 * - GET /api/orders/status/{status} requires staff/manager/admin role
 * - PATCH /api/orders/{id}/status requires staff/manager/admin role
 * - POST /api/orders and POST /api/orders/{id}/cancel require authentication
 * - GET /api/orders/{id} and GET /api/orders/user/{userId} require authentication
 * - Health/info actuator endpoints are public
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthConverter jwtAuthConverter;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Disable CSRF - stateless REST API using JWT
                .csrf(csrf -> csrf.disable())

                // Use the existing CORS configuration from WebConfig
                .cors(cors -> cors.configurationSource(corsConfigurationSource))

                // Stateless session management - no server-side sessions
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Endpoint authorization rules
                .authorizeHttpRequests(auth -> auth
                        // Public endpoints - health checks
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/info").permitAll()

                        // Staff/Manager/Admin only - query orders by status & update status
                        .requestMatchers(HttpMethod.GET, "/api/orders/status/**").hasAnyRole("staff", "manager", "admin")
                        .requestMatchers(HttpMethod.PATCH, "/api/orders/*/status").hasAnyRole("staff", "manager", "admin")

                        // Authenticated - create orders, cancel orders, view own orders
                        .requestMatchers(HttpMethod.POST, "/api/orders").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/orders/*/cancel").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/orders/**").authenticated()

                        // All other requests require authentication
                        .anyRequest().authenticated()
                )

                // OAuth2 Resource Server - validate JWT tokens from Keycloak
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtAuthConverter)
                        )
                );

        return http.build();
    }
}
