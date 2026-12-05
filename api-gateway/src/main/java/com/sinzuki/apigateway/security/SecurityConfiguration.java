package com.sinzuki.apigateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfiguration {
    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
            @Value("${API_DOCS_ENABLED:false}") boolean apiDocsEnabled) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(authorize -> {
                    if (apiDocsEnabled) {
                        authorize.pathMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/swagger-config",
                                "/openapi/books", "/openapi/employees", "/openapi/borrowings", "/openapi/users").permitAll();
                    }
                    authorize
                        .pathMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/books", "/api/v1/books/**")
                        .hasAnyRole("USER", "ADMIN")
                        .pathMatchers("/api/v1/books", "/api/v1/books/**").hasRole("ADMIN")
                        .pathMatchers("/api/v1/employees", "/api/v1/employees/**").hasRole("ADMIN")
                        .pathMatchers("/api/v1/borrowings", "/api/v1/borrowings/**")
                        .hasAnyRole("USER", "ADMIN")
                        .pathMatchers("/api/v1/notifications", "/api/v1/notifications/**")
                        .hasAnyRole("USER", "ADMIN")
                        .pathMatchers("/api/v1/users/me").hasAnyRole("USER", "ADMIN")
                        .anyExchange().denyAll();
                })
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter())
                        ))
                )
                .build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfiguration::keycloakAuthorities);
        return converter;
    }

    private static Collection<GrantedAuthority> keycloakAuthorities(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
